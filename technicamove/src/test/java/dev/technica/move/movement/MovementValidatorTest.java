package dev.technica.move.movement;

import static dev.technica.move.api.MovePhase.*;
import static dev.technica.move.movement.Sim.S;
import static org.junit.jupiter.api.Assertions.*;

import dev.technica.move.api.MovePhase;
import org.junit.jupiter.api.Test;

class MovementValidatorTest {
    private static boolean ok(MovePhase from, MovePhase to, int fromChain, int toChain, double speed, boolean air) {
        return MovementValidator.transitionAllowed(from, to, fromChain, toChain, speed * S, S, air, MovementTuning.DEFAULT);
    }

    @Test void slideNeedsSpeed() {
        assertTrue(ok(NONE, SLIDE, 0, 0, 1, false));
        assertTrue(ok(NONE, SLIDE, 0, 0, 0.7, false)); // tolerance
        assertFalse(ok(NONE, SLIDE, 0, 0, 0.5, false));
        assertFalse(ok(NONE, SLIDE, 0, 0, Double.NaN, false));
        assertTrue(ok(SLIDE, SLIDE, 2, 2, 0.5, false)); // already sliding
    }

    @Test void chainNeedsASlideAndAirBefore() {
        assertTrue(ok(AIR, SLIDE, 0, 1, 1.4, true));
        assertTrue(ok(SLIDE, SLIDE, 1, 2, 1.4, true)); // AIR missed
        assertFalse(ok(SLIDE, SLIDE, 1, 2, 1.4, false));
        assertFalse(ok(NONE, SLIDE, 0, 1, 1.4, true));
        assertFalse(ok(AIR, SLIDE, 0, 2, 1.4, true));
        assertFalse(ok(AIR, SLIDE, 1, 1, 1.4, true));
        assertFalse(ok(AIR, SLIDE, 0, -1, 1.4, true));
        assertTrue(ok(AIR, SLIDE, 4, 0, 1.4, true));
    }

    @Test void diveAndProne() {
        assertTrue(ok(NONE, DIVE, 0, 0, 1, true));
        assertTrue(ok(AIR, DIVE, 3, 0, 1, true));
        assertFalse(ok(NONE, DIVE, 0, 0, 1, false));
        assertFalse(ok(PRONE, DIVE, 0, 0, 1, true));
        assertTrue(ok(DIVE, PRONE, 0, 0, 1, true));
        for (MovePhase p : new MovePhase[] {NONE, SLIDE, AIR}) assertFalse(ok(p, PRONE, 0, 0, 1, true));
        assertTrue(ok(DIVE, SLIDE, 0, 0, 1, true));
        assertFalse(ok(DIVE, SLIDE, 0, 0, 0.3, true));
        assertTrue(ok(DIVE, AIR, 0, 0, 1, true));
        assertFalse(ok(PRONE, AIR, 0, 0, 0.3, true));
    }

    @Test void anyPhaseMayEnd() {
        for (MovePhase p : MovePhase.values()) assertTrue(ok(p, NONE, 2, 0, 0, false));
    }

    @Test void speedLimit() {
        assertEquals(1.6 * 1.15 * S, MovementValidator.maxAllowedSpeed(S, MovementTuning.DEFAULT), 1e-12);
    }
}
