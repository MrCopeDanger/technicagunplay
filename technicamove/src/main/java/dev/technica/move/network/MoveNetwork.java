package dev.technica.move.network;

import dev.technica.move.MoveAttachments;
import dev.technica.move.api.MovePhase;
import dev.technica.move.api.MovementSnapshot;
import dev.technica.move.config.MoveConfig;
import dev.technica.move.movement.PoseController;
import dev.technica.move.server.ServerMovement;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Player;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.network.PacketDistributor;
import net.neoforged.neoforge.network.event.RegisterPayloadHandlersEvent;
import net.neoforged.neoforge.network.handling.IPayloadContext;

import java.util.function.Consumer;

/** Payloads. No client classes here: handlers reach the local player through the payload context. */
public final class MoveNetwork {
    private static Consumer<MovementSnapshot> correctionListener = s -> {};
    private static int clientEpoch;

    public static void register(IEventBus modBus) {
        modBus.addListener(RegisterPayloadHandlersEvent.class, event -> event.registrar("3")
                .playToServer(StatePayload.TYPE, StatePayload.CODEC, (p, ctx) -> {
                    if (ctx.player() instanceof ServerPlayer player)
                        ServerMovement.receive(player, p.epoch(), p.phase(), p.chainCount(), p.fallbackAiming(), p.lean(), p.tacSprint());
                })
                .playToClient(SnapshotPayload.TYPE, SnapshotPayload.CODEC, MoveNetwork::onSnapshot)
                .playToClient(TuningPayload.TYPE, TuningPayload.CODEC, (p, ctx) -> {
                    // In singleplayer the client already shares the server's values.
                    if (!ctx.connection().isMemoryConnection()) MoveConfig.setRemote(p.tuning());
                }));
    }

    /** Client only. Call when the local player's phase, chain count, fallback aiming, lean or tac sprint changes. */
    public static void sendState(MovePhase phase, int chainCount, boolean fallbackAiming, int lean, boolean tacSprint) {
        PacketDistributor.sendToServer(new StatePayload(clientEpoch, phase, chainCount, fallbackAiming, lean, tacSprint));
    }

    /**
     * Client only. Called on the main thread after the server overruled the local player's state (rejected move,
     * movement switched on or off, login, respawn). Reset the local MovementState to the given phase.
     */
    public static void setCorrectionListener(Consumer<MovementSnapshot> listener) {
        correctionListener = listener;
    }

    private static void onSnapshot(SnapshotPayload p, IPayloadContext ctx) {
        Player self = ctx.player();
        if (!(self.level().getEntity(p.entityId()) instanceof Player player)) return;
        MovementSnapshot next = p.snapshot();
        boolean local = player == self;
        if (local) {
            clientEpoch = p.epoch();
            // The client is the source of its own aiming.
            next = next.withFallbackAiming(player.getData(MoveAttachments.SNAPSHOT).fallbackAiming());
        }
        player.setData(MoveAttachments.SNAPSHOT, next);
        PoseController.apply(player);
        if (local) correctionListener.accept(next);
    }

    // Server side

    /** Tells one client about a player. To the player themself this overrules their own state. */
    public static void sendSnapshot(ServerPlayer to, ServerPlayer about, int epoch) {
        send(to, new SnapshotPayload(about.getId(), epoch, about.getData(MoveAttachments.SNAPSHOT)));
    }

    public static void sendSnapshotToTracking(ServerPlayer about) {
        var payload = new SnapshotPayload(about.getId(), 0, about.getData(MoveAttachments.SNAPSHOT));
        for (var seen : ((ServerLevel) about.level()).getChunkSource().chunkMap.getPlayersWatching(about))
            send(seen, payload);
    }

    public static void sendTuning(ServerPlayer to) {
        send(to, new TuningPayload(MoveConfig.tuning()));
    }

    public static void broadcastTuning(MinecraftServer server) {
        for (ServerPlayer player : server.getPlayerList().getPlayers()) sendTuning(player);
    }

    private static void send(ServerPlayer to, CustomPacketPayload payload) {
        // Fake and mock players have no channel.
        if (to.connection != null && to.connection.hasChannel(payload)) PacketDistributor.sendToPlayer(to, payload);
    }

    private MoveNetwork() {}
}
