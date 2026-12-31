package dev.technica.move.client;

import dev.technica.move.MoveAttachments;
import dev.technica.move.api.MovePhase;
import dev.technica.move.api.MovementApi;
import dev.technica.move.api.MovementEvent;
import dev.technica.move.api.MovementSnapshot;
import dev.technica.move.api.client.CrouchInput;
import dev.technica.move.compat.client.LocalAim;
import dev.technica.move.config.MoveConfig;
import dev.technica.move.movement.MoveInput;
import dev.technica.move.movement.MoveResult;
import dev.technica.move.movement.MovementEngine;
import dev.technica.move.movement.MovementState;
import dev.technica.move.movement.MovementTuning;
import dev.technica.move.movement.PoseController;
import dev.technica.move.movement.SprintSpeed;
import dev.technica.move.movement.TacSprint;
import dev.technica.move.movement.Vec2d;
import dev.technica.move.network.MoveNetwork;
import net.minecraft.client.Minecraft;
import net.minecraft.client.Options;
import net.minecraft.client.player.Input;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.client.event.InputEvent;
import net.neoforged.neoforge.client.event.MovementInputUpdateEvent;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;
import org.lwjgl.glfw.GLFW;

/** Runs the movement engine for the local player and applies what it says. */
public final class LocalMovement {
    /**
     * Vanilla ground walking settles at speed * 0.98 / (1 - 0.6 * 0.91) blocks per tick,
     * so 0.13 (sprinting) gives 0.2806.
     */
    private static final double SPEED_TO_BLOCKS = 0.98 / (1 - 0.6 * 0.91);
    /** Smaller velocity changes between two ticks are noise, not a hit or an explosion. */
    private static final double PUSH_THRESHOLD = 0.02;

    private static final MovementState STATE = new MovementState();
    private static final TacSprint TAC_SPRINT = new TacSprint(0);
    /** Repeats of a held sprint key since the last step. Vanilla counts them as clicks. */
    private static int sprintKeyRepeats;
    private static boolean sprintKeyWasDown, wasSprinting;
    /** Attack or use went down since the last step. A quick click is over before the key's state can show it. */
    private static boolean clicked;
    private static LocalPlayer owner;

    // Input as asked for this tick, without vanilla's sneak and item-use slowdown.
    private static float left, forward;
    private static boolean jumpHeld, jumpWasHeld, jumpTapped, crouchHeld, crouchWasHeld, crouchPressed;

    private static Vec2d wishDir = Vec2d.ZERO;
    private static boolean steppedThisTick;
    private static double startX, startZ;
    /** Real displacement of the last tick, after collisions. */
    private static Vec2d realVelocity = Vec2d.ZERO;
    private static Vec3 motionAtTickEnd = Vec3.ZERO;
    private static double sprintSpeed = 0.2806;

    static MovementState state() { return STATE; }
    static TacSprint tacSprint() { return TAC_SPRINT; }
    static Vec2d velocity() { return realVelocity; }
    static double sprintSpeed() { return sprintSpeed; }

    /** Runs right after the input was read. Vanilla has applied the sneak slowdown but not the item-use one. */
    static void onInput(MovementInputUpdateEvent event) {
        if (!(event.getEntity() instanceof LocalPlayer player)) return;
        claim(player);
        Input input = event.getInput();
        float scale = player.isMovingSlowly() ? (float) player.getAttributeValue(Attributes.SNEAKING_SPEED) : 1;
        left = scale > 1.0E-3F ? input.leftImpulse / scale : 0;
        forward = scale > 1.0E-3F ? input.forwardImpulse / scale : 0;
        jumpHeld = input.jumping;
        jumpTapped = jumpHeld && !jumpWasHeld;
        jumpWasHeld = jumpHeld;
        crouchHeld = input.shiftKeyDown;
        // With "toggle sneak" every press flips the key, so both edges are presses.
        boolean toggle = CrouchInput.toggles();
        crouchPressed = toggle ? crouchHeld != crouchWasHeld : crouchHeld && !crouchWasHeld;
        crouchWasHeld = crouchHeld;
    }

    /** Called from LocalPlayer.serverAiStep: impulses are set, jumping and travel come next. */
    public static void step(LocalPlayer player) {
        claim(player);
        steppedThisTick = true;
        startX = player.getX();
        startZ = player.getZ();

        boolean divePressed = false;
        while (TechnicaMoveClient.DIVE.consumeClick()) divePressed = true;

        MovementTuning tuning = MoveConfig.tuning();
        boolean canMove = canMove(player);
        float yaw = player.getYRot() * Mth.DEG_TO_RAD;
        double sin = Mth.sin(yaw), cos = Mth.cos(yaw);
        Vec2d wish = new Vec2d(left * cos - forward * sin, forward * cos + left * sin);
        wishDir = wish.length() > 1 ? wish.normalized() : wish;
        Vec2d facing = new Vec2d(-sin, cos);
        sprintSpeed = SprintSpeed.attribute(player) * SPEED_TO_BLOCKS;

        Vec2d velocity = currentVelocity(player);
        boolean toggledSlide = STATE.phase == MovePhase.SLIDE && !crouchPressed
                && CrouchInput.toggles();
        // The fallback provider reads this from the snapshot, so it has to be there before we ask.
        boolean fallbackAiming = LocalAim.localFallbackAiming();
        MovementSnapshot before = MovementApi.get(player);
        if (before.fallbackAiming() != fallbackAiming) {
            player.setData(MoveAttachments.SNAPSHOT, before.withFallbackAiming(fallbackAiming));
        }

        int chainBefore = STATE.chainCount;
        MovePhase phaseBefore = STATE.phase;
        double downhill = downhill(player, velocity);
        boolean aiming = MovementApi.isAiming(player);
        MoveResult result = MovementEngine.step(STATE, new MoveInput(
                velocity, wishDir, facing, sprintSpeed,
                wantsSprint(player), crouchPressed, crouchHeld || toggledSlide,
                jumpHeld && player.onGround(), jumpTapped, divePressed, TechnicaMoveClient.DIVE.isDown(),
                aiming, player.onGround(), downhill, canMove), tuning);

        if (phaseBefore != MovePhase.NONE && result.horizontal() == null && canMove) {
            // Hand the speed over to vanilla, which has already taken its ground friction off the motion.
            player.setDeltaMovement(velocity.x(), player.getDeltaMovement().y, velocity.z());
        }
        apply(player, result, facing, tuning, canMove);
        if (STATE.phase == MovePhase.SLIDE && downhill > 0 && result.horizontal() != null) {
            // Press the slide onto the slope, or it flies off the first step of a staircase.
            Vec3 v = player.getDeltaMovement();
            player.setDeltaMovement(v.x, Math.min(v.y, -downhill * result.horizontal().length() - 0.1), v.z);
        }
        tacSprint(player, tuning, canMove && !aiming && phaseBefore == MovePhase.NONE && STATE.phase == MovePhase.NONE
                && TacSprint.forward(wishDir, facing));
        publish(player, before, aiming && canMove ? TechnicaMoveClient.leanInput() : 0);
        SprintSpeed.apply(player); // travel comes next and uses it
        fireEvents(player, result, chainBefore);
    }

    static void onKey(InputEvent.Key event) {
        Options options = Minecraft.getInstance().options;
        int key = event.getKey(), scan = event.getScanCode();
        if (event.getAction() == GLFW.GLFW_REPEAT && options.keySprint.matches(key, scan)) sprintKeyRepeats++;
        if (event.getAction() == GLFW.GLFW_PRESS && (options.keyAttack.matches(key, scan) || options.keyUse.matches(key, scan)))
            clicked = true;
    }

    static void onMouse(InputEvent.MouseButton.Pre event) {
        Options options = Minecraft.getInstance().options;
        if (event.getAction() == GLFW.GLFW_PRESS
                && (options.keyAttack.matchesMouse(event.getButton()) || options.keyUse.matchesMouse(event.getButton())))
            clicked = true;
    }

    /** Pressing sprint while already sprinting starts it; anything that gets in the way of running ends it. */
    private static void tacSprint(LocalPlayer player, MovementTuning tuning, boolean canRun) {
        Options options = Minecraft.getInstance().options;
        // Clicks and not the key's state: with "toggle sprint", ours or Controlify's, a press may also switch it off.
        int presses = -sprintKeyRepeats;
        while (options.keySprint.consumeClick()) presses++;
        sprintKeyRepeats = 0;
        boolean using = clicked || player.isUsingItem() || options.keyUse.isDown() || options.keyAttack.isDown();
        clicked = false;

        // The sprint must be older than this press: the press that starts a sprint is not the second one.
        boolean running = canRun && player.isSprinting() && wasSprinting && !crouchHeld && !using
                && !(player.horizontalCollision && !player.minorHorizontalCollision);
        wasSprinting = player.isSprinting();
        if (!running) {
            TAC_SPRINT.stop();
        } else if (presses > 0 && !TAC_SPRINT.active() && TAC_SPRINT.start(tuning)
                && sprintKeyWasDown && !options.keySprint.isDown()) {
            options.keySprint.setDown(true); // the press switched a toggled sprint off: switch it on again
        }
        TAC_SPRINT.tick(tuning);
        sprintKeyWasDown = options.keySprint.isDown();
    }

    private static void apply(LocalPlayer player, MoveResult result, Vec2d facing, MovementTuning tuning, boolean canMove) {
        if (result.jump()) {
            // Vanilla's own jump: height, jump boost, stats and the jump event.
            player.jumpFromGround();
            player.setJumping(false);
        }
        Vec2d h = result.horizontal();
        if (h != null) {
            // With no impulse left, travel() moves by exactly this and applies friction only afterwards.
            // That friction never matters: next tick starts from the real displacement again.
            player.xxa = 0;
            player.zza = 0;
            player.setJumping(false);
            player.setDeltaMovement(h.x(), player.getDeltaMovement().y, h.z());
        } else if (canMove && player.isSprinting()) {
            // Omni sprint: the same speed on diagonals, less where the tuning says so.
            float length = Mth.sqrt(player.xxa * player.xxa + player.zza * player.zza);
            float scale = (float) MovementEngine.sprintMultiplier(wishDir, facing, tuning) / Math.max(1, length);
            player.xxa *= scale;
            player.zza *= scale;
        }
        if (!Double.isNaN(result.setVerticalSpeed())) {
            Vec3 v = player.getDeltaMovement();
            player.setDeltaMovement(v.x, result.setVerticalSpeed(), v.z);
            player.hasImpulse = true;
        }
    }

    /** Writes the engine state to the attachment and tells the server if anything changed. */
    private static void publish(LocalPlayer player, MovementSnapshot before, int lean) {
        MovementSnapshot now = MovementApi.get(player).withPhase(STATE.phase, STATE.chainCount).withLean(lean)
                .withTacSprint(TAC_SPRINT.active());
        if (now.equals(before)) return;
        player.setData(MoveAttachments.SNAPSHOT, now);
        PoseController.apply(player);
        MoveNetwork.sendState(now.phase(), now.chainCount(), now.fallbackAiming(), now.lean(), now.tacSprint());
    }

    private static void fireEvents(LocalPlayer player, MoveResult result, int chainBefore) {
        for (MoveResult.Signal signal : result.signals()) {
            MovementEvent event = switch (signal) {
                case SLIDE_START -> new MovementEvent.SlideStart(player, STATE.chainCount);
                case SLIDE_END -> new MovementEvent.SlideEnd(player, chainBefore);
                case CHAIN -> new MovementEvent.Chain(player, STATE.chainCount);
                case DIVE -> new MovementEvent.Dive(player);
                case PRONE_START, PRONE_END -> null;
            };
            if (event != null) NeoForge.EVENT_BUS.post(event);
        }
    }

    static void onPlayerTickEnd(PlayerTickEvent.Post event) {
        if (!(event.getEntity() instanceof LocalPlayer player) || player != owner) return;
        if (steppedThisTick) {
            realVelocity = new Vec2d(player.getX() - startX, player.getZ() - startZ);
        } else {
            // Dead, asleep or not ticking: vanilla skipped the input step, so no move may carry over.
            realVelocity = Vec2d.ZERO;
            if (STATE.phase != MovePhase.NONE || TAC_SPRINT.active()) {
                TAC_SPRINT.stop();
                MovementSnapshot before = MovementApi.get(player);
                STATE.reset();
                publish(player, before, 0);
            }
        }
        steppedThisTick = false;
        motionAtTickEnd = player.getDeltaMovement();
    }

    /**
     * Last tick's real displacement plus anything that pushed the player since: knockback arrives between ticks as a
     * new motion. A position correction from the server zeroes the motion, and then the momentum is gone too.
     */
    private static Vec2d currentVelocity(LocalPlayer player) {
        Vec3 motion = player.getDeltaMovement();
        double dx = motion.x - motionAtTickEnd.x, dz = motion.z - motionAtTickEnd.z;
        if (dx * dx + dz * dz < PUSH_THRESHOLD * PUSH_THRESHOLD) return realVelocity;
        if (motion.horizontalDistanceSqr() < 1.0E-8) return Vec2d.ZERO;
        return new Vec2d(realVelocity.x() + dx, realVelocity.z() + dz);
    }

    /** Sneaking and aiming can clear the vanilla flag while the player still asks for a sprint. */
    private static boolean wantsSprint(LocalPlayer player) {
        return player.isSprinting()
                || Minecraft.getInstance().options.keySprint.isDown() && wishDir.length() >= 0.8;
    }

    private static boolean canMove(LocalPlayer p) {
        return MovementApi.isEnabled(p) && onFoot(p) && Minecraft.getInstance().getCameraEntity() == p;
    }

    private static boolean onFoot(LocalPlayer p) {
        return !p.isPassenger() && !p.isSwimming() && !p.isInWater() && !p.isInLava() && !p.isInFluidType()
                && !p.getAbilities().flying && !p.isFallFlying() && !p.onClimbable() && !p.isSleeping()
                && !p.isSpectator() && !p.isAutoSpinAttack() && !p.noPhysics && p.isAlive();
    }

    /**
     * Drop of the ground along the velocity, blocks per block. Looks one and two blocks ahead and takes the gentler of
     * the two, so a single ledge or a cliff is not a slope but stairs and slab ramps are. Every sample is taken under a
     * point, never at the feet: on stairs the feet rest on the step behind, and a slide hops off each step.
     */
    private static double downhill(LocalPlayer player, Vec2d velocity) {
        if (velocity.length() < 0.05 || !player.onGround() && STATE.phase != MovePhase.SLIDE) return 0;
        double below = dropAt(player, player.getY(), Vec2d.ZERO, 3);
        if (Double.isNaN(below)) return 0;
        double ground = player.getY() - below;
        Vec2d dir = velocity.normalized();
        double first = dropAt(player, ground, dir, 1.6);
        if (Double.isNaN(first) || first == 0) return 0;
        double second = dropAt(player, ground - first, dir.scale(2), 1.6);
        if (Double.isNaN(second) || first * second <= 0) return 0;
        return Math.abs(first) < Math.abs(second) ? first : second;
    }

    private static double dropAt(LocalPlayer player, double groundY, Vec2d offset, double depth) {
        Vec3 from = new Vec3(player.getX() + offset.x(), groundY + 1.05, player.getZ() + offset.z());
        BlockHitResult hit = player.level().clip(new ClipContext(from, from.add(0, -1.05 - depth, 0),
                ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, player));
        if (hit.getType() == HitResult.Type.MISS || hit.isInside()) return Double.NaN;
        double drop = groundY - hit.getLocation().y;
        return Math.abs(drop) < 1.0E-3 ? 0 : drop;
    }

    /** See {@link dev.technica.move.api.client.Launch}. */
    public static void launch(LocalPlayer player, Vec3 velocity, boolean slide) {
        if (!MovementApi.isEnabled(player)) return;
        claim(player);
        MovementEngine.launch(STATE, slide, MoveConfig.tuning());
        player.setOnGround(false);
        player.setDeltaMovement(velocity);
        realVelocity = new Vec2d(velocity.x, velocity.z);
        motionAtTickEnd = velocity;
    }

    /** The server overruled us: rejected move, movement switched on or off, login or respawn. */
    static void onCorrection(MovementSnapshot snapshot) {
        if (!snapshot.tacSprint()) TAC_SPRINT.stop();
        if (STATE.phase == snapshot.phase()) return;
        STATE.reset();
        STATE.phase = snapshot.phase();
        STATE.chainCount = snapshot.chainCount();
    }

    private static void claim(LocalPlayer player) {
        if (owner == player) return;
        // New world, respawn or dimension change.
        owner = player;
        STATE.reset();
        TAC_SPRINT.reset();
        wasSprinting = false;
        realVelocity = wishDir = Vec2d.ZERO;
        motionAtTickEnd = Vec3.ZERO;
        steppedThisTick = false;
        crouchWasHeld = jumpWasHeld = true;
    }

    // ---- Questions asked by the mixins ----

    /** Our own moves are running or a slide is queued: crouch means "slide" and not "sneak". */
    public static boolean suppressesSneak(LocalPlayer player) {
        return player == owner && (STATE.phase != MovePhase.NONE || slideQueued(player));
    }

    /** Crouch went down in the air. The first tick counts too: the engine only hears of the press after vanilla did. */
    private static boolean slideQueued(LocalPlayer player) {
        return (STATE.slideBuffer > 0 || crouchPressed && !player.onGround()) && canMove(player);
    }

    /** Aiming, using an item or letting go of the stick must not end the sprint under a slide. */
    public static boolean keepsSprint(LocalPlayer player) {
        return player == owner && (STATE.phase == MovePhase.SLIDE || STATE.phase == MovePhase.AIR) && canMove(player);
    }

    public static boolean omniSprint(LocalPlayer player) {
        return canMove(player);
    }

    /** Yaw of the direction the player moves in, for the sprint jump boost. */
    public static float moveYaw(LocalPlayer player, float yaw) {
        if (player != owner || !canMove(player) || wishDir.length() < 1.0E-3) return yaw;
        return (float) Math.toDegrees(Math.atan2(-wishDir.x(), wishDir.z()));
    }

    private LocalMovement() {}
}
