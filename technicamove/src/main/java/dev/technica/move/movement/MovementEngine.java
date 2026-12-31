package dev.technica.move.movement;

import dev.technica.move.api.MovePhase;
import dev.technica.move.movement.MoveResult.Signal;

import java.util.EnumSet;

/** The movement rules. Pure: no Minecraft classes, so the client, the server and tests share it. */
public final class MovementEngine {
    /** A slide lasts at least this long, so a tapped crouch still slides. */
    static final int MIN_SLIDE_TICKS = 3;
    /** Drop per block that counts as clearly downhill. */
    static final double CLEAR_DOWNHILL = 0.1;
    /** Steps and stairs leave the slider airborne for a few ticks. On a slope that is still the same slide. */
    static final int SLOPE_AIR_TICKS = 6;
    /** Asking for a direction further away than this is braking, not steering. */
    private static final double MAX_STEER_ANGLE = Math.toRadians(135);
    private static final double TINY = 1e-3;

    public static MoveResult step(MovementState state, MoveInput in, MovementTuning t) {
        EnumSet<Signal> signals = EnumSet.noneOf(Signal.class);
        if (!in.canMove() || !(in.sprintSpeed() > 0)) {
            if (state.phase == MovePhase.SLIDE) signals.add(Signal.SLIDE_END);
            // There is no separate signal for a dive that never lands.
            if (state.phase == MovePhase.DIVE || state.phase == MovePhase.PRONE) signals.add(Signal.PRONE_END);
            state.reset();
            state.wasOnGround = in.onGround();
            return vanilla(signals);
        }
        if (state.cooldown > 0) state.cooldown--;
        // One extra because the buffer ticks down below: a press counts now and for slideBufferTicks more ticks.
        if (in.slidePressed()) {
            state.slideBuffer = t.slideBufferTicks() + 1;
            state.jumpQueued = false;
        }
        if (in.jumpTapped() && !in.onGround()) state.jumpQueued = true;
        state.phaseTicks++;

        MoveResult result = switch (state.phase) {
            case NONE -> none(state, in, t, signals);
            case SLIDE -> slide(state, in, t, signals);
            case AIR -> air(state, in, t, signals);
            case DIVE -> dive(state, in, t, signals);
            case PRONE -> prone(state, in, t, signals);
        };

        // A press in the air waits for the landing, and for the end of the cooldown.
        if (state.slideBuffer > 0 && in.onGround() && state.cooldown == 0) state.slideBuffer--;
        state.wasOnGround = in.onGround();
        return result;
    }

    /**
     * Something else let go of the player at speed, such as a zip line. They fly on as after a slide jump, and may slide on landing without
     * sprinting: that counts as one more slide of a chain.
     *
     * @param slide crouch was already pressed: slide as soon as they land
     */
    public static void launch(MovementState state, boolean slide, MovementTuning t) {
        state.reset();
        enter(state, MovePhase.AIR);
        state.chainPrimed = true;
        state.wasOnGround = false;
        if (slide) state.slideBuffer = t.slideBufferTicks() + 1;
    }

    private static MoveResult none(MovementState state, MoveInput in, MovementTuning t, EnumSet<Signal> signals) {
        if (!in.onGround()) return in.divePressed() ? startDive(state, in, t, signals) : vanilla(signals);
        if (canSlide(state, in, t, false)) return startSlide(state, in, t, false, signals);
        return groundJump(state, in, signals);
    }

    /** Leaves the ground to vanilla, with the jump that was queued in the air. A held key jumps by itself. */
    private static MoveResult groundJump(MovementState state, MoveInput in, EnumSet<Signal> signals) {
        boolean jump = state.jumpQueued && !in.jumpPressed();
        state.jumpQueued = false;
        return new MoveResult(null, Double.NaN, jump, signals);
    }

    private static MoveResult slide(MovementState state, MoveInput in, MovementTuning t, EnumSet<Signal> signals) {
        boolean clearlyDownhill = in.downhill() > CLEAR_DOWNHILL;
        state.slideAirTicks = in.onGround() ? 0 : state.slideAirTicks + 1;
        if (!in.onGround() && !(clearlyDownhill && state.slideAirTicks <= SLOPE_AIR_TICKS)) {
            endSlide(state, t, signals);
            enter(state, MovePhase.AIR);
            return air(state, in, t, signals);
        }
        double speed = in.velocity().length();
        // Needs a fresh press: a key held since before the slide would end it at once.
        if (in.onGround() && (in.jumpTapped() || state.jumpQueued && state.phaseTicks >= MIN_SLIDE_TICKS)) {
            endSlide(state, t, signals);
            return launch(state, in, t, signals);
        }
        if (in.slideHeld()) state.slideCommitted = false;

        double slope = in.downhill() < 0 || t.slopeBonus() ? t.slopeAccel() * in.downhill() * in.sprintSpeed() : 0;
        speed = speed * t.slideFriction() + slope;
        boolean timedOut = state.phaseTicks >= t.slideMaxTicks() && !clearlyDownhill;
        boolean released = !in.slideHeld() && !state.slideCommitted && state.phaseTicks >= MIN_SLIDE_TICKS;
        if (timedOut || released || speed < t.slideEndSpeed() * in.sprintSpeed()) {
            endSlide(state, t, signals);
            return toNone(state, signals);
        }
        return travel(move(steer(in.velocity(), in.wishDir(), t.slideSteerDegrees()), speed, in, t), signals);
    }

    /** Jump and carry the speed into phase AIR. */
    private static MoveResult launch(MovementState state, MoveInput in, MovementTuning t, EnumSet<Signal> signals) {
        state.jumpQueued = false;
        enter(state, MovePhase.AIR);
        double speed = in.velocity().length() * t.slideJumpRetention();
        return new MoveResult(move(in.velocity(), speed, in, t), Double.NaN, true, signals);
    }

    private static MoveResult air(MovementState state, MoveInput in, MovementTuning t, EnumSet<Signal> signals) {
        double speed = in.velocity().length();
        if (in.onGround()) return land(state, in, t, signals);

        state.chainWindow = 0;
        if (in.divePressed()) return startDive(state, in, t, signals);
        if (in.aiming()) state.chainPrimed = true;
        speed *= in.aiming() ? t.airDragWhileAiming() : t.airDrag();
        // A wall took the momentum. Give control back, or the player would hang in the air unable to move.
        if (speed < t.slideEndSpeed() * in.sprintSpeed()) return toNone(state, signals);
        return travel(move(steer(in.velocity(), in.wishDir(), t.airSteerDegrees()), speed, in, t), signals);
    }

    /** On the ground in phase AIR: the landing tick, or waiting in the chain window. */
    private static MoveResult land(MovementState state, MoveInput in, MovementTuning t, EnumSet<Signal> signals) {
        if (!state.chainPrimed) {
            if (canSlide(state, in, t, false)) return startSlide(state, in, t, false, signals);
            toNone(state, signals);
            return groundJump(state, in, signals);
        }
        if (canSlide(state, in, t, true)) return startSlide(state, in, t, true, signals);

        // The landing tick opens the window; later ticks use it up.
        state.chainWindow = state.chainWindow == 0 ? t.chainWindowTicks() : state.chainWindow - 1;
        boolean tooSlow = in.velocity().length() < t.slideMinStartSpeed() * in.sprintSpeed();
        if (state.chainWindow <= 0 || tooSlow || in.jumpPressed() || state.jumpQueued) {
            toNone(state, signals);
            return groundJump(state, in, signals);
        }
        return travel(move(in.velocity(), in.velocity().length(), in, t), signals);
    }

    private static MoveResult dive(MovementState state, MoveInput in, MovementTuning t, EnumSet<Signal> signals) {
        if (!in.onGround()) return travel(move(in.velocity(), in.velocity().length() * t.diveDrag(), in, t), signals);
        if (fastSlide(state, in, t)) return slideFromBelly(state, in, t, signals);
        if (state.jumpQueued) {
            signals.add(Signal.PRONE_END);
            return launch(state, in, t, signals);
        }
        enter(state, MovePhase.PRONE);
        signals.add(Signal.PRONE_START);
        return travel(move(in.velocity(), in.velocity().length() * t.proneFriction(), in, t), signals);
    }

    /** Slides on the belly, then crawls for as long as dive is held. */
    private static MoveResult prone(MovementState state, MoveInput in, MovementTuning t, EnumSet<Signal> signals) {
        if (!in.onGround()) return travel(move(in.velocity(), in.velocity().length() * t.diveDrag(), in, t), signals);
        if (fastSlide(state, in, t)) return slideFromBelly(state, in, t, signals);
        boolean jump = in.jumpTapped() || state.jumpQueued;
        if (state.phaseTicks >= t.proneRecoveryTicks() && (jump || !in.diveHeld())) {
            signals.add(Signal.PRONE_END);
            toNone(state, signals);
            state.jumpQueued = jump;
            return groundJump(state, in, signals);
        }
        double speed = in.velocity().length() * t.proneFriction();
        double crawl = t.proneCrawlSpeed() * in.sprintSpeed() * Math.min(1, in.wishDir().length());
        return speed > t.proneCrawlSpeed() * in.sprintSpeed()
                ? travel(move(steer(in.velocity(), in.wishDir(), t.airSteerDegrees()), speed, in, t), signals)
                : travel(move(in.wishDir(), crawl, in, t), signals);
    }

    /** A crouch press during a dive. The dive already took a sprint or a slide, so only the speed counts. */
    private static boolean fastSlide(MovementState state, MoveInput in, MovementTuning t) {
        return state.cooldown == 0 && canSlide(state, in, t, true);
    }

    private static MoveResult slideFromBelly(MovementState state, MoveInput in, MovementTuning t, EnumSet<Signal> signals) {
        signals.add(Signal.PRONE_END);
        return startSlide(state, in, t, false, signals);
    }

    /**
     * A chain doesn't need the sprint flag, because aiming in the air, which primes it, usually stops sprinting.
     * The speed check still applies.
     */
    private static boolean canSlide(MovementState state, MoveInput in, MovementTuning t, boolean chain) {
        return state.slideBuffer > 0
                && (chain || in.sprinting() && state.cooldown == 0)
                && in.velocity().length() >= t.slideMinStartSpeed() * in.sprintSpeed();
    }

    private static MoveResult startSlide(MovementState state, MoveInput in, MovementTuning t, boolean chain,
                                         EnumSet<Signal> signals) {
        double speed = Math.max(t.slideBoost() * in.sprintSpeed(), in.velocity().length());
        if (chain) {
            speed *= t.chainBoost();
            signals.add(Signal.CHAIN);
        }
        state.chainCount = chain ? state.chainCount + 1 : 0;
        state.slideBuffer = 0;
        state.slideAirTicks = 0;
        state.slideCommitted = !in.slideHeld();
        enter(state, MovePhase.SLIDE);
        signals.add(Signal.SLIDE_START);
        return travel(move(direction(in), speed, in, t), signals);
    }

    private static MoveResult startDive(MovementState state, MoveInput in, MovementTuning t, EnumSet<Signal> signals) {
        double speed = Math.max(t.diveBoost() * in.sprintSpeed(), in.velocity().length());
        state.chainCount = 0;
        state.slideBuffer = 0;
        state.jumpQueued = false;
        enter(state, MovePhase.DIVE);
        signals.add(Signal.DIVE);
        return new MoveResult(move(direction(in), speed, in, t), t.diveUpwardSpeed(), false, signals);
    }

    private static void endSlide(MovementState state, MovementTuning t, EnumSet<Signal> signals) {
        state.cooldown = t.slideCooldownTicks();
        signals.add(Signal.SLIDE_END);
    }

    private static MoveResult toNone(MovementState state, EnumSet<Signal> signals) {
        enter(state, MovePhase.NONE);
        state.chainCount = 0;
        return vanilla(signals);
    }

    private static void enter(MovementState state, MovePhase phase) {
        state.phase = phase;
        state.phaseTicks = 0;
        state.chainPrimed = false;
        state.chainWindow = 0;
    }

    private static MoveResult vanilla(EnumSet<Signal> signals) {
        return travel(null, signals);
    }

    private static MoveResult travel(Vec2d horizontal, EnumSet<Signal> signals) {
        return new MoveResult(horizontal, Double.NaN, false, signals);
    }

    /** Every speed this class hands out goes through here, so none can pass the cap. */
    private static Vec2d move(Vec2d direction, double speed, MoveInput in, MovementTuning t) {
        return direction.withLength(Math.min(speed, t.maxHorizontalSpeed() * in.sprintSpeed()));
    }

    private static Vec2d direction(MoveInput in) {
        if (in.velocity().length() > TINY) return in.velocity();
        return in.wishDir().length() > TINY ? in.wishDir() : in.facing();
    }

    /** Turns {@code from} toward {@code wish} by at most {@code maxDegrees}, less for a half-pushed stick. */
    private static Vec2d steer(Vec2d from, Vec2d wish, double maxDegrees) {
        if (from.length() < 1e-9 || wish.length() < TINY) return from;
        double angle = signedAngle(from, wish);
        if (Math.abs(angle) > MAX_STEER_ANGLE) return from;
        double max = Math.toRadians(maxDegrees) * Math.min(1, wish.length());
        double turn = Math.clamp(angle, -max, max);
        double cos = Math.cos(turn), sin = Math.sin(turn);
        return new Vec2d(from.x() * cos - from.z() * sin, from.x() * sin + from.z() * cos);
    }

    private static double signedAngle(Vec2d a, Vec2d b) {
        return Math.atan2(a.x() * b.z() - a.z() * b.x(), a.dot(b));
    }

    /** Speed multiplier of omni sprint for a wish direction against the facing: 1 forward, less sideways and backward. */
    public static double sprintMultiplier(Vec2d wishDir, Vec2d facing, MovementTuning t) {
        if (wishDir.length() < 1e-9 || facing.length() < 1e-9) return 1.0;
        double quarters = Math.abs(signedAngle(facing, wishDir)) / (Math.PI / 2);
        return quarters <= 1
                ? blend(1.0, t.sidewaysSprintMultiplier(), quarters)
                : blend(t.sidewaysSprintMultiplier(), t.backwardSprintMultiplier(), quarters - 1);
    }

    private static double blend(double a, double b, double x) {
        return a + (b - a) * (1 - Math.cos(Math.PI * x)) / 2;
    }

    private MovementEngine() {}
}
