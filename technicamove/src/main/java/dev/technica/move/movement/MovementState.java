package dev.technica.move.movement;

import dev.technica.move.api.MovePhase;

/** Mutable state for one mover. Only MovementEngine changes it. */
public final class MovementState {
    public MovePhase phase = MovePhase.NONE;
    public int phaseTicks;
    public int cooldown;
    public int chainCount;
    /** Aimed in the air after a slide jump, so the next slide may chain. */
    public boolean chainPrimed;
    /** Ticks left after landing in which a slide still chains. */
    public int chainWindow;
    /** Ticks on the ground left on a queued slide press. It does not run down in the air or during the cooldown. */
    public int slideBuffer;
    /** Jump was tapped in the air: jump on landing, or out of the slide that was queued before it. */
    public boolean jumpQueued;
    /** The crouch key was let go before the queued slide began, so letting go must not end it. */
    public boolean slideCommitted;
    /** Ticks a slide has been off the ground while following a slope. */
    public int slideAirTicks;
    public boolean wasOnGround = true;

    public void reset() {
        phase = MovePhase.NONE;
        phaseTicks = cooldown = chainCount = chainWindow = slideBuffer = slideAirTicks = 0;
        chainPrimed = jumpQueued = slideCommitted = false;
        wasOnGround = true;
    }
}
