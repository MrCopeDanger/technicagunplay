package dev.technica.move.server;

import dev.technica.move.MoveAttachments;
import dev.technica.move.TechnicaMove;
import dev.technica.move.api.MovePhase;
import dev.technica.move.api.MovementEvent;
import dev.technica.move.api.MovementSnapshot;
import dev.technica.move.config.MoveConfig;
import dev.technica.move.movement.Lean;
import dev.technica.move.movement.MovementTuning;
import dev.technica.move.movement.MovementValidator;
import dev.technica.move.movement.PoseController;
import dev.technica.move.movement.SprintSpeed;
import dev.technica.move.network.MoveNetwork;
import net.minecraft.network.protocol.Packet;
import net.minecraft.network.protocol.game.ClientboundExplodePacket;
import net.minecraft.network.protocol.game.ClientboundPlayerPositionPacket;
import net.minecraft.network.protocol.game.ClientboundSetEntityMotionPacket;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.GameType;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.RegisterCommandsEvent;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.event.server.ServerStoppedEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

/** The server's view of everyone's movement: accepts or refuses what clients report. Server thread only. */
public final class ServerMovement {
    private static final int TELEPORT_GRACE = 10;
    private static final int PUSH_GRACE = 20;
    /** Ticks a phase may outlast its configured length, to allow for lag. */
    private static final int PHASE_SLACK = 40;
    /** Blocks a slide past its time limit must have dropped over the last PHASE_SLACK ticks. */
    private static final double MIN_DOWNHILL_DROP = 0.3;
    private static final int RECENTLY_AIRBORNE = 10;
    private static final int MAX_CHAIN = 9999;
    /** The sprint flag and the tac sprint travel in different packets, so they may disagree this long. */
    private static final int SPRINT_FLAG_SLACK = 5;
    /** Blocks per tick for each point of movement speed: vanilla sprint is 0.13 and 0.2806. */
    private static final double SPEED_PER_ATTRIBUTE = 0.2806 / 0.13;

    private static final Map<UUID, Tracker> TRACKERS = new HashMap<>();

    public static void register(IEventBus modBus) {
        IEventBus bus = NeoForge.EVENT_BUS;
        bus.addListener(PoseController::onSize);
        bus.addListener(Lean::onTick);
        bus.addListener(RegisterCommandsEvent.class, e -> MovementCommand.register(e.getDispatcher()));
        bus.addListener(ServerTickEvent.Post.class, e -> e.getServer().getPlayerList().getPlayers().forEach(ServerMovement::tick));
        bus.addListener(ServerStoppedEvent.class, e -> TRACKERS.clear());
        bus.addListener(PlayerEvent.PlayerLoggedInEvent.class, e -> {
            if (!(e.getEntity() instanceof ServerPlayer player)) return;
            MoveNetwork.sendTuning(player);
            restart(player);
        });
        bus.addListener(PlayerEvent.PlayerLoggedOutEvent.class, e -> TRACKERS.remove(e.getEntity().getUUID()));
        // Respawning makes a new entity. Only the on/off switch survives.
        bus.addListener(PlayerEvent.Clone.class, e -> e.getEntity().setData(MoveAttachments.SNAPSHOT,
                MovementSnapshot.IDLE.withEnabled(e.getOriginal().getData(MoveAttachments.SNAPSHOT).enabled())));
        bus.addListener(PlayerEvent.PlayerRespawnEvent.class, e -> {
            if (e.getEntity() instanceof ServerPlayer player) restart(player);
        });
        bus.addListener(PlayerEvent.PlayerChangedDimensionEvent.class, e -> {
            if (e.getEntity() instanceof ServerPlayer player) restart(player);
        });
        bus.addListener(PlayerEvent.StartTracking.class, e -> {
            if (e.getTarget() instanceof ServerPlayer target && e.getEntity() instanceof ServerPlayer viewer
                    && !target.getData(MoveAttachments.SNAPSHOT).equals(MovementSnapshot.IDLE))
                MoveNetwork.sendSnapshot(viewer, target, 0);
        });
    }

    public static void setEnabled(ServerPlayer player, boolean enabled) {
        MovementSnapshot now = player.getData(MoveAttachments.SNAPSHOT);
        if (now.enabled() != enabled) overrule(player, now.withEnabled(enabled));
    }

    public static void expectLaunch(ServerPlayer player) {
        Tracker tracker = tracker(player);
        tracker.pushed = true;
        tracker.grace = Math.max(tracker.grace, PUSH_GRACE);
    }

    /** New settings. The clients hear of them a moment later and must not be corrected for that. */
    public static void tuningChanged(MinecraftServer server) {
        for (ServerPlayer player : server.getPlayerList().getPlayers()) {
            Tracker tracker = tracker(player);
            tracker.grace = Math.max(tracker.grace, PUSH_GRACE);
            SprintSpeed.apply(player);
        }
        MoveNetwork.broadcastTuning(server);
    }

    /** A client reports its state. */
    public static void receive(ServerPlayer player, int epoch, MovePhase phase, int chain, boolean aiming, int lean,
                               boolean tacSprint) {
        Tracker tracker = tracker(player);
        MovementSnapshot now = player.getData(MoveAttachments.SNAPSHOT);
        if (now.fallbackAiming() != aiming) {
            now = now.withFallbackAiming(aiming);
            player.setData(MoveAttachments.SNAPSHOT, now);
            tracker.dirty = true;
        }
        if (epoch != tracker.epoch) return;
        if (phase == MovePhase.NONE && now.phase() == MovePhase.NONE && now.lean() != Integer.signum(lean)) {
            now = now.withLean(cannotMove(player) ? 0 : lean);
            player.setData(MoveAttachments.SNAPSHOT, now);
            tracker.dirty = true;
        }
        if (tacSprint != now.tacSprint()) {
            boolean allowed = !tacSprint || phase == MovePhase.NONE && now.phase() == MovePhase.NONE && now.enabled()
                    && player.isSprinting() && !cannotMove(player) && tracker.tacSprint.start(MoveConfig.tuning());
            if (!allowed) {
                TechnicaMove.LOG.debug("{}: refused a tac sprint", player.getScoreboardName());
                overrule(player, now.withPhase(MovePhase.NONE, 0));
                return;
            }
            if (!tacSprint) tracker.tacSprint.stop();
            now = now.withTacSprint(tacSprint);
            player.setData(MoveAttachments.SNAPSHOT, now);
            SprintSpeed.apply(player);
            tracker.dirty = true;
        }
        chain = phase == MovePhase.NONE ? 0 : Math.clamp(chain, 0, MAX_CHAIN);
        if (phase == now.phase() && chain == now.chainCount()) return;
        if (phase != MovePhase.NONE && (!now.enabled() || cannotMove(player))) {
            overrule(player, now.withPhase(MovePhase.NONE, 0));
            return;
        }
        if (!exempt(player, tracker)) {
            boolean allowed = MovementValidator.transitionAllowed(now.phase(), phase, now.chainCount(), chain,
                    tracker.recentMaxSpeed(player.position()), sprintSpeed(player, tracker),
                    !player.onGround() || tracker.ticksSinceAirborne <= RECENTLY_AIRBORNE, MoveConfig.tuning());
            if (!allowed && !carried(player)) {
                TechnicaMove.LOG.debug("{}: refused {} to {}", player.getScoreboardName(), now, phase);
                correct(player, tracker, player.position());
                return;
            }
        }
        change(player, tracker, now.withPhase(phase, chain).withLean(lean));
    }

    /** Called for every packet sent to a player: spots motion the client did not cause itself. */
    public static void onPacketSent(ServerPlayer player, Packet<?> packet) {
        boolean teleport = packet instanceof ClientboundPlayerPositionPacket;
        boolean push = packet instanceof ClientboundSetEntityMotionPacket motion && motion.getId() == player.getId()
                || packet instanceof ClientboundExplodePacket boom
                        && (boom.getKnockbackX() != 0 || boom.getKnockbackY() != 0 || boom.getKnockbackZ() != 0);
        if (!teleport && !push || !player.server.isSameThread()) return;
        Tracker tracker = TRACKERS.get(player.getUUID());
        if (tracker == null) return;
        if (teleport) tracker.forgetMotion();
        if (push) tracker.pushed = true;
        tracker.grace = Math.max(tracker.grace, teleport ? TELEPORT_GRACE : PUSH_GRACE);
    }

    private static void tick(ServerPlayer player) {
        Tracker tracker = tracker(player);
        tracker.tick(player.position(), player.onGround());
        sprintSpeed(player, tracker);
        tickTacSprint(player, tracker);
        SprintSpeed.apply(player);
        MovementSnapshot now = player.getData(MoveAttachments.SNAPSHOT);
        if (now.phase() != MovePhase.NONE) {
            if (cannotMove(player)) {
                overrule(player, now.withPhase(MovePhase.NONE, 0));
            } else if (Carried.onShip(player)) {
                tracker.grace = Math.max(tracker.grace, PUSH_GRACE);
            } else if (!exempt(player, tracker)) {
                check(player, tracker, now.phase());
            }
        }
        if (tracker.dirty) {
            tracker.dirty = false;
            MoveNetwork.sendSnapshotToTracking(player);
        }
    }

    /** Ends a tac sprint that the client should have ended itself. */
    private static void tickTacSprint(ServerPlayer player, Tracker tracker) {
        boolean running = tracker.tacSprint.tick(MoveConfig.tuning());
        MovementSnapshot now = player.getData(MoveAttachments.SNAPSHOT);
        if (!now.tacSprint()) return;
        tracker.notSprinting = player.isSprinting() ? 0 : tracker.notSprinting + 1;
        if (running && tracker.notSprinting <= SPRINT_FLAG_SLACK && !cannotMove(player)) return;
        TechnicaMove.LOG.debug("{}: tac sprint ended by the server", player.getScoreboardName());
        overrule(player, now);
    }

    private static void check(ServerPlayer player, Tracker tracker, MovePhase phase) {
        MovementTuning t = MoveConfig.tuning();
        int limit = switch (phase) {
            case SLIDE -> t.slideMaxTicks();
            default -> Integer.MAX_VALUE - PHASE_SLACK;
        };
        // A slide may go on for as long as it goes downhill.
        boolean overdue = tracker.phaseTicks > limit + PHASE_SLACK
                && !(phase == MovePhase.SLIDE && tracker.drop(PHASE_SLACK) > MIN_DOWNHILL_DROP);
        if (overdue) {
            TechnicaMove.LOG.debug("{}: stuck in {}", player.getScoreboardName(), phase);
            correct(player, tracker, player.position());
            return;
        }
        int span = tracker.span();
        if (span == 0) return;
        double speed = tracker.averageSpeed(span);
        double max = MovementValidator.maxAllowedSpeed(tracker.sprintSpeed, t);
        if (speed <= max || carried(player)) return;
        TechnicaMove.LOG.debug("{}: {} blocks per tick in {}, allowed {}", player.getScoreboardName(), speed, phase, max);
        correct(player, tracker, tracker.positionBefore(span));
    }

    /** Puts the player somewhere the server trusts, standing still, with movement reset. Never kicks. */
    private static void correct(ServerPlayer player, Tracker tracker, Vec3 to) {
        overrule(player, player.getData(MoveAttachments.SNAPSHOT).withPhase(MovePhase.NONE, 0));
        player.connection.teleport(to.x, to.y, to.z, player.getYRot(), player.getXRot());
        // Unlike other teleports this gives no grace, or a refused move would pass on the second try.
        tracker.forgetMotion();
        tracker.grace = 0;
    }

    /** Sets a state the client did not ask for, and tells it. Always ends a tac sprint. */
    private static void overrule(ServerPlayer player, MovementSnapshot next) {
        Tracker tracker = tracker(player);
        tracker.epoch++;
        tracker.tacSprint.stop();
        change(player, tracker, next.withTacSprint(false));
        MoveNetwork.sendSnapshot(player, player, tracker.epoch);
    }

    /** The client has a new player entity: start from nothing on both sides. */
    private static void restart(ServerPlayer player) {
        Tracker tracker = tracker(player);
        tracker.forgetMotion();
        tracker.grace = PUSH_GRACE;
        tracker.tacSprint.reset();
        overrule(player, player.getData(MoveAttachments.SNAPSHOT).withPhase(MovePhase.NONE, 0).withFallbackAiming(false));
    }

    private static void change(ServerPlayer player, Tracker tracker, MovementSnapshot next) {
        MovementSnapshot before = player.getData(MoveAttachments.SNAPSHOT);
        player.setData(MoveAttachments.SNAPSHOT, next);
        tracker.dirty = true;
        boolean chained = next.phase() == MovePhase.SLIDE && next.chainCount() > before.chainCount();
        boolean slideAgain = before.phase() == MovePhase.SLIDE && chained;
        if (before.phase() != next.phase() || slideAgain) tracker.phaseTicks = 0;
        PoseController.apply(player);
        SprintSpeed.apply(player);

        if (before.phase() == MovePhase.SLIDE && (next.phase() != MovePhase.SLIDE || slideAgain))
            NeoForge.EVENT_BUS.post(new MovementEvent.SlideEnd(player, before.chainCount()));
        if (next.phase() == MovePhase.SLIDE && (before.phase() != MovePhase.SLIDE || slideAgain)) {
            NeoForge.EVENT_BUS.post(new MovementEvent.SlideStart(player, next.chainCount()));
            if (chained) NeoForge.EVENT_BUS.post(new MovementEvent.Chain(player, next.chainCount()));
        }
        if (next.phase() == MovePhase.DIVE && before.phase() != MovePhase.DIVE)
            NeoForge.EVENT_BUS.post(new MovementEvent.Dive(player));
    }

    /** States in which our movement can't run at all. */
    private static boolean cannotMove(ServerPlayer player) {
        return player.isPassenger() || player.isFallFlying() || player.isSleeping() || player.isDeadOrDying()
                || player.getAbilities().flying || player.gameMode.getGameModeForPlayer() == GameType.SPECTATOR;
    }

    private static boolean exempt(ServerPlayer player, Tracker tracker) {
        return tracker.grace > 0 || tracker.pushed || player.isChangingDimension()
                || player.gameMode.getGameModeForPlayer() == GameType.CREATIVE;
    }

    private static boolean carried(ServerPlayer player) {
        return Carried.onShip(player) || Carried.nearContraption(player);
    }

    /** The player's normal sprint speed in blocks per tick, without tac sprint. Falls slowly, so losing a speed effect is no offence. */
    private static double sprintSpeed(ServerPlayer player, Tracker tracker) {
        double speed = SprintSpeed.attribute(player) * SPEED_PER_ATTRIBUTE;
        return tracker.sprintSpeed = Math.max(speed, tracker.sprintSpeed * 0.995);
    }

    private static Tracker tracker(ServerPlayer player) {
        return TRACKERS.computeIfAbsent(player.getUUID(), id -> new Tracker());
    }

    private ServerMovement() {}
}
