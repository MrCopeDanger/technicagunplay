package dev.technica.move.movement;

import dev.technica.move.api.MovePhase;

/** A runner on a flat floor with vanilla jump and gravity numbers. Set the inputs, then tick. */
final class Sim {
    static final double S = 0.2806;
    static final Vec2d X = new Vec2d(1, 0);

    MovementTuning t = MovementTuning.DEFAULT;
    final MovementState state = new MovementState();
    Vec2d velocity = new Vec2d(S, 0), wish = X, facing = X;
    boolean sprinting = true, press, held, jump, tap, divePress, diveHeld, aiming, onGround = true, canMove = true;
    double downhill, y, vy, distance;
    int ticks;

    /** One engine step with the ground flag exactly as set. Presses last one tick. */
    MoveResult step() {
        MoveResult r = MovementEngine.step(state, new MoveInput(velocity, wish, facing, S, sprinting, press, held, jump,
                jump || tap, divePress, diveHeld, aiming, onGround, downhill, canMove), t);
        press = jump = tap = divePress = false;
        if (r.horizontal() != null) velocity = r.horizontal();
        return r;
    }

    /** One engine step plus rough vanilla physics. */
    MoveResult tick() {
        MoveResult r = step();
        if (r.horizontal() == null && onGround) velocity = X.scale(S + (velocity.length() - S) * 0.546);
        if (r.jump()) vy = 0.42;
        if (!Double.isNaN(r.setVerticalSpeed())) vy = r.setVerticalSpeed();
        y += vy;
        onGround = y <= 0;
        if (onGround) y = 0;
        vy = onGround ? 0 : (vy - 0.08) * 0.98;
        distance += velocity.length();
        ticks++;
        return r;
    }

    MoveResult startSlide() { press = held = true; return step(); }

    MoveResult slideJump() { jump = true; MoveResult r = step(); onGround = false; return r; }

    /** Slide, jump, and spend a few ticks in the air. */
    Sim airborne(boolean aim) {
        startSlide();
        slideJump();
        aiming = aim;
        for (int i = 0; i < 9; i++) step();
        aiming = false;
        return this;
    }

    double speed() { return velocity.length() / S; }
    MovePhase phase() { return state.phase; }
    double average() { return distance / ticks / S; }
}
