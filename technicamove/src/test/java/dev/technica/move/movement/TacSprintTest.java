package dev.technica.move.movement;

import static org.junit.jupiter.api.Assertions.*;

import org.junit.jupiter.api.Test;

class TacSprintTest {
    private final MovementTuning t = MovementTuning.DEFAULT;
    private final TacSprint tac = new TacSprint(0);

    private int run(TacSprint timer) {
        int ticks = 0;
        while (ticks < 10_000 && timer.tick(t)) ticks++;
        return ticks;
    }

    private void rest(TacSprint timer, int ticks) {
        for (int i = 0; i < ticks; i++) timer.tick(t);
    }

    @Test void nothingWithoutAStart() {
        rest(tac, 100);
        assertFalse(tac.active());
        assertEquals(1, tac.charge());
    }

    @Test void lastsAsLongAsTheSettingSays() {
        assertTrue(tac.start(t));
        assertEquals(t.tacSprintTicks(), run(tac));
        assertFalse(tac.active());
        assertFalse(tac.start(t));
    }

    @Test void rechargesFromEmpty() {
        tac.start(t);
        run(tac); // its last tick already refills
        rest(tac, t.tacSprintRechargeTicks() - 2);
        assertTrue(tac.charge() < 1);
        rest(tac, 1);
        assertEquals(1, tac.charge(), 1e-9);
        tac.start(t);
        assertEquals(t.tacSprintTicks(), run(tac));
    }

    @Test void partialUseRechargesInProportion() {
        tac.start(t);
        rest(tac, t.tacSprintTicks() / 2);
        tac.stop();
        assertEquals(0.5, tac.charge(), 1e-9);
        rest(tac, t.tacSprintRechargeTicks() / 2);
        assertEquals(1, tac.charge(), 1e-9);
    }

    @Test void needsSomeChargeToStart() {
        tac.start(t);
        run(tac);
        int waited = 1;
        while (!tac.start(t)) { tac.tick(t); waited++; }
        assertEquals(TacSprint.MIN_START * t.tacSprintRechargeTicks(), waited, 1);
    }

    /** The server's slack forgives lag, but asking again and again gains nothing in the long run. */
    @Test void slackIsNotFreeSprinting() {
        TacSprint server = new TacSprint(10);
        assertTrue(server.start(t));
        assertEquals(t.tacSprintTicks() + 10, run(server));
        assertFalse(server.start(t));
        int active = 0, total = 10_000;
        for (int i = 0; i < total; i++) {
            server.start(t);
            if (server.tick(t)) active++;
        }
        double fair = (double) t.tacSprintTicks() / (t.tacSprintTicks() + t.tacSprintRechargeTicks());
        assertEquals(fair, (double) active / total, 0.02);
    }

    @Test void mainlyForward() {
        Vec2d facing = new Vec2d(0, 1);
        assertTrue(TacSprint.forward(new Vec2d(0, 0.3), facing));
        assertTrue(TacSprint.forward(new Vec2d(1, 1).normalized(), facing));
        assertFalse(TacSprint.forward(new Vec2d(1, 0.5), facing));
        assertFalse(TacSprint.forward(new Vec2d(0, -1), facing));
        assertFalse(TacSprint.forward(Vec2d.ZERO, facing));
    }

    @Test void slideKeepsTacSpeedUpToTheSameCap() {
        Sim sim = new Sim();
        sim.t = MovementEngineTest.boost(1.1);
        sim.velocity = new Vec2d(1.25 * Sim.S, 0);
        sim.startSlide();
        assertEquals(1.25, sim.speed(), 1e-9);
        Sim fast = new Sim();
        fast.velocity = new Vec2d(2 * Sim.S, 0);
        fast.startSlide();
        assertEquals(t.maxHorizontalSpeed(), fast.speed(), 1e-9);
    }
}
