package dev.technica.fps.client;

import dev.technica.fps.client.PadStance.Input;
import dev.technica.fps.client.PadStance.Phase;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class PadStanceTest {
    private final PadStance s = new PadStance();

    private void step(boolean button, boolean fast, boolean ground, Phase phase) {
        s.step(new Input(button, false, fast, ground, false, phase));
    }

    private void hold(int ticks) {
        for (int i = 0; i < ticks; i++) step(true, true, true, Phase.NONE);
    }

    @Test void crouchTogglesAtOnceWhenNotSprinting() {
        step(true, false, true, Phase.NONE);
        assertTrue(s.crouch);
        for (int i = 0; i < 30; i++) step(i < 10, false, true, Phase.NONE);
        assertTrue(s.crouch, "stays down after letting go");
        step(true, false, true, Phase.NONE);
        assertFalse(s.crouch);
    }

    @Test void jumpOrSprintStandsUp() {
        step(true, false, true, Phase.NONE);
        s.step(new Input(false, true, false, true, false, Phase.NONE));
        assertFalse(s.crouch);
    }

    @Test void tapSlidesAndStandsUpAfterwards() {
        hold(2);
        assertFalse(s.crouch, "still undecided");
        step(false, true, true, Phase.NONE);
        assertTrue(s.crouch);
        for (int i = 0; i < 20; i++) step(false, true, true, Phase.SLIDE);
        assertTrue(s.crouch);
        step(false, true, true, Phase.NONE);
        assertFalse(s.crouch);
    }

    @Test void secondPressEndsTheSlide() {
        hold(1);
        step(false, true, true, Phase.NONE);
        step(false, true, true, Phase.SLIDE);
        step(true, true, true, Phase.SLIDE);
        assertFalse(s.crouch);
    }

    @Test void tapInTheAirWaitsForTheLanding() {
        step(true, true, false, Phase.AIR);
        for (int i = 0; i < 40; i++) step(false, true, false, Phase.AIR);
        assertTrue(s.crouch);
        step(false, true, true, Phase.SLIDE);
        assertTrue(s.crouch);
    }

    @Test void refusedSlideIsACrouch() {
        hold(1);
        for (int i = 0; i < 30; i++) step(false, true, true, Phase.NONE);
        assertTrue(s.crouch);
    }

    @Test void holdJumpsThenDivesAndStaysProne() {
        hold(PadStance.HOLD);
        assertFalse(s.jump);
        hold(1);
        assertTrue(s.jump);
        assertFalse(s.crouch);
        step(true, true, false, Phase.NONE);
        assertTrue(s.divePressed && s.diveHeld);
        step(true, true, false, Phase.DIVE);
        assertFalse(s.divePressed, "one press only");
        for (int i = 0; i < 40; i++) step(false, true, true, Phase.PRONE);
        assertTrue(s.diveHeld, "prone until the next press");
        step(true, true, true, Phase.PRONE);
        assertFalse(s.diveHeld);
    }

    @Test void refusedDiveDoesNotJumpForever() {
        hold(40);
        assertFalse(s.jump);
    }

    @Test void plainSneakWhileFlying() {
        s.step(new Input(true, false, true, false, true, Phase.NONE));
        assertTrue(s.crouch);
        s.step(new Input(false, false, true, false, true, Phase.NONE));
        assertFalse(s.crouch);
    }
}
