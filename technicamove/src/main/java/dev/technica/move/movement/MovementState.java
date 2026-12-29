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
    /** Ticks left on a buffered slide press. */
    public int slideBuffer;
    public boolean wasOnGround = true;

    public void reset() {
        phase = MovePhase.NONE;
        phaseTicks = cooldown = chainCount = chainWindow = slideBuffer = 0;
        chainPrimed = false;
        wasOnGround = true;
    }
}
