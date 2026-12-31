package dev.technica.move.movement;

import static dev.technica.move.api.MovePhase.*;
import static dev.technica.move.movement.Sim.S;
import static org.junit.jupiter.api.Assertions.*;

import dev.technica.move.movement.MoveResult.Signal;
import java.util.EnumSet;
import java.util.Random;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

class MovementEngineTest {
    private static final double EPS = 1e-9;
    private final Sim sim = new Sim();
    private final MovementTuning t = MovementTuning.DEFAULT;

    private static MovementTuning slope(boolean bonus, double accel) {
        return tuning(MovementTuning.DEFAULT.slideBoost(), bonus, accel);
    }

    static MovementTuning boost(double slideBoost) {
        return tuning(slideBoost, MovementTuning.DEFAULT.slopeBonus(), MovementTuning.DEFAULT.slopeAccel());
    }

    private static MovementTuning tuning(double slideBoost, boolean bonus, double accel) {
        MovementTuning d = MovementTuning.DEFAULT;
        return new MovementTuning(slideBoost, d.slideFriction(), d.slideMaxTicks(), d.slideCooldownTicks(),
                d.slideJumpRetention(), d.airDrag(), d.airDragWhileAiming(), d.chainWindowTicks(), d.chainBoost(),
                d.maxHorizontalSpeed(), d.sidewaysSprintMultiplier(), d.backwardSprintMultiplier(), bonus, accel,
                d.slideBufferTicks(), d.slideMinStartSpeed(), d.slideEndSpeed(), d.slideSteerDegrees(),
                d.airSteerDegrees(), d.diveBoost(), d.diveUpwardSpeed(), d.proneRecoveryTicks(), d.proneFriction(),
                d.slideHeight(), d.slideEyeHeight(), d.speedTolerance(),
                d.diveDrag(), d.proneCrawlSpeed(), d.leanDistance(),
                d.sprintSpeed(), d.tacSprintEnabled(), d.tacSprintSpeed(), d.tacSprintTicks(), d.tacSprintRechargeTicks());
    }

    // Slide

    @Test void idleIsVanilla() {
        MoveResult r = sim.step();
        assertNull(r.horizontal());
        assertTrue(Double.isNaN(r.setVerticalSpeed()));
        assertFalse(r.jump());
        assertTrue(r.signals().isEmpty());
    }

    @Test void slideBoostsThenSlows() {
        assertEquals(EnumSet.of(Signal.SLIDE_START), sim.startSlide().signals());
        assertEquals(1.45, sim.speed(), EPS);
        sim.step();
        assertEquals(1.45 * 0.96, sim.speed(), EPS);
        sim.step();
        assertEquals(1.45 * 0.96 * 0.96, sim.speed(), EPS);
    }

    @Test void slideFollowsVelocityNotFacing() {
        sim.velocity = new Vec2d(0, -S);
        sim.startSlide();
        assertEquals(0, sim.velocity.x(), EPS);
        assertEquals(-1.45 * S, sim.velocity.z(), EPS);
    }

    @Test void slideKeepsHigherSpeedAndCaps() {
        sim.velocity = new Vec2d(1.5 * S, 0);
        sim.startSlide();
        assertEquals(1.5, sim.speed(), EPS);
        Sim fast = new Sim();
        fast.velocity = new Vec2d(3 * S, 0);
        fast.startSlide();
        assertEquals(1.6, fast.speed(), EPS);
    }

    @Test void slideNeedsSprintSpeedAndGround() {
        sim.sprinting = false;
        sim.startSlide();
        assertEquals(NONE, sim.phase());

        Sim slow = new Sim();
        slow.velocity = new Vec2d(0.79 * S, 0);
        slow.startSlide();
        assertEquals(NONE, slow.phase());

        Sim air = new Sim();
        air.onGround = false;
        air.startSlide();
        assertEquals(NONE, air.phase());
    }

    @Test void slideLastsMaxTicksThenCoolsDown() {
        sim.startSlide();
        for (int i = 1; i < t.slideMaxTicks(); i++) { sim.step(); assertEquals(SLIDE, sim.phase()); }
        MoveResult end = sim.step();
        assertNull(end.horizontal());
        assertEquals(EnumSet.of(Signal.SLIDE_END), end.signals());
        sim.velocity = new Vec2d(S, 0);
        for (int i = 1; i < t.slideCooldownTicks(); i++) sim.step();
        assertEquals(1, sim.state.cooldown);
        sim.press = true;
        sim.step();
        assertEquals(SLIDE, sim.phase());
    }

    @Test void slideRefusedDuringCooldown() {
        sim.state.cooldown = t.slideCooldownTicks();
        sim.startSlide();
        assertEquals(NONE, sim.phase());
    }

    @Test void releaseEndsSlideAfterMinimum() {
        sim.startSlide();
        sim.held = false;
        for (int i = 1; i < MovementEngine.MIN_SLIDE_TICKS; i++) { sim.step(); assertEquals(SLIDE, sim.phase()); }
        assertTrue(sim.step().signals().contains(Signal.SLIDE_END));
        assertEquals(NONE, sim.phase());
    }

    @Test void slideSteeringIsLimited() {
        sim.startSlide();
        sim.wish = new Vec2d(0, 1);
        sim.step();
        assertEquals(3, Math.toDegrees(Math.atan2(sim.velocity.z(), sim.velocity.x())), 1e-6);
        assertEquals(1.45 * 0.96, sim.speed(), EPS);
        sim.wish = new Vec2d(-1, 0);
        sim.step();
        assertEquals(3, Math.toDegrees(Math.atan2(sim.velocity.z(), sim.velocity.x())), 1e-6);
    }

    @Test void wallStopsSlide() {
        sim.startSlide();
        sim.velocity = Vec2d.ZERO;
        MoveResult r = sim.step();
        assertNull(r.horizontal());
        assertEquals(NONE, sim.phase());
    }

    @Test void glancingWallDoesNotGiveSpeedBack() {
        sim.startSlide();
        sim.velocity = new Vec2d(0, 0.7 * S);
        sim.step();
        assertEquals(0.7 * 0.96, sim.speed(), EPS);
    }

    // Slope

    @Test void downhillAddsAndUphillSlows() {
        sim.t = slope(true, 0.03);
        sim.startSlide();
        sim.downhill = 1;
        sim.step();
        assertEquals(1.45 * 0.96 + 0.03, sim.speed(), EPS);
        Sim up = new Sim();
        up.t = slope(true, 0.03);
        up.startSlide();
        up.downhill = -1;
        up.step();
        assertEquals(1.45 * 0.96 - 0.03, up.speed(), EPS);
    }

    @Test void defaultTuningGainsSpeedOn45DegreeSlope() {
        sim.startSlide();
        double before = sim.speed();
        sim.downhill = 1;
        sim.step();
        assertTrue(sim.speed() > before);
    }

    @Test void slopeBonusOffStillSlowsUphill() {
        sim.t = slope(false, 0.03);
        sim.startSlide();
        sim.downhill = 1;
        sim.step();
        assertEquals(1.45 * 0.96, sim.speed(), EPS);
        sim.downhill = -1;
        sim.step();
        assertEquals(1.45 * 0.96 * 0.96 - 0.03, sim.speed(), EPS);
    }

    @Test void longDownhillSlideContinuesUpToCap() {
        sim.t = slope(true, 0.2);
        sim.startSlide();
        sim.downhill = 1;
        for (int i = 0; i < 60; i++) { sim.step(); assertTrue(sim.speed() <= 1.6 + EPS); }
        assertEquals(SLIDE, sim.phase());
        assertEquals(1.6, sim.speed(), EPS);
        sim.downhill = 0;
        sim.step();
        assertEquals(NONE, sim.phase());
    }

    @Test void steppingDownASlopeKeepsSliding() {
        sim.startSlide();
        sim.downhill = 0.5;
        sim.onGround = false;
        for (int i = 0; i < MovementEngine.SLOPE_AIR_TICKS; i++) { sim.step(); assertEquals(SLIDE, sim.phase()); }
        sim.step();
        assertEquals(AIR, sim.phase());
    }

    @Test void ledgeTurnsSlideIntoAir() {
        sim.startSlide();
        sim.onGround = false;
        MoveResult r = sim.step();
        assertEquals(AIR, sim.phase());
        assertEquals(EnumSet.of(Signal.SLIDE_END), r.signals());
        assertEquals(1.45 * 0.97, sim.speed(), EPS);
    }

    // Air and chain

    @Test void slideJumpKeepsMostSpeed() {
        sim.startSlide();
        MoveResult r = sim.slideJump();
        assertTrue(r.jump());
        assertEquals(AIR, sim.phase());
        assertEquals(1.45 * 0.95, sim.speed(), EPS);
    }

    @Test void aimingLowersDragAndPrimes() {
        sim.startSlide();
        sim.slideJump();
        double v = sim.speed();
        sim.step();
        assertEquals(v * 0.97, sim.speed(), EPS);
        assertFalse(sim.state.chainPrimed);
        sim.aiming = true;
        sim.step();
        assertEquals(v * 0.97 * 0.985, sim.speed(), EPS);
        sim.aiming = false;
        sim.step();
        assertTrue(sim.state.chainPrimed);
    }

    @Test void airSteeringIsLimited() {
        sim.startSlide();
        sim.slideJump();
        sim.wish = new Vec2d(0, -1);
        sim.step();
        assertEquals(-2, Math.toDegrees(Math.atan2(sim.velocity.z(), sim.velocity.x())), 1e-6);
    }

    @Test void primedLandingChains() {
        sim.airborne(true);
        sim.onGround = true;
        sim.sprinting = false; // aiming stopped the sprint
        sim.state.cooldown = 5;
        MoveResult r = sim.startSlide();
        assertEquals(EnumSet.of(Signal.CHAIN, Signal.SLIDE_START), r.signals());
        assertEquals(1, sim.state.chainCount);
        assertEquals(1.45 * 1.05, sim.speed(), EPS);
    }

    @Test void lastTickOfWindowChainsWithFullMomentum() {
        sim.airborne(true);
        sim.onGround = true;
        double v = sim.speed();
        for (int i = 0; i < t.chainWindowTicks(); i++) {
            assertNotNull(sim.step().horizontal());
            assertEquals(v, sim.speed(), EPS);
            assertEquals(t.chainWindowTicks() - i, sim.state.chainWindow);
        }
        assertTrue(sim.startSlide().signals().contains(Signal.CHAIN));
    }

    @Test void oneTickLateMissesTheChain() {
        sim.airborne(true);
        sim.onGround = true;
        for (int i = 0; i <= t.chainWindowTicks(); i++) sim.step();
        assertEquals(NONE, sim.phase());
        assertEquals(0, sim.state.chainCount);
        MoveResult r = sim.startSlide();
        assertEquals(EnumSet.of(Signal.SLIDE_START), r.signals());
        assertEquals(1.45, sim.speed(), EPS);
    }

    @Test void unprimedLandingIsNotAChain() {
        sim.airborne(false);
        sim.onGround = true;
        assertNull(sim.step().horizontal());
        assertEquals(NONE, sim.phase());

        Sim slides = new Sim().airborne(false);
        slides.onGround = true;
        assertEquals(EnumSet.of(Signal.SLIDE_START), slides.startSlide().signals());
        assertEquals(0, slides.state.chainCount);
    }

    @Test void aimingOnlyAfterLandingDoesNotPrime() {
        sim.airborne(false);
        sim.onGround = true;
        sim.aiming = true;
        assertFalse(sim.startSlide().signals().contains(Signal.CHAIN));
    }

    @ParameterizedTest @ValueSource(ints = {0, 1, 2, 3, 4})
    void pressAfterLandingCountsInsideTheWindow(int late) {
        sim.airborne(true);
        sim.onGround = true;
        for (int i = 0; i < late; i++) sim.step();
        sim.press = true;
        assertTrue(sim.step().signals().contains(Signal.CHAIN));
    }

    @ParameterizedTest @ValueSource(ints = {0, 1, 5, 12})
    void pressInTheAirWaitsForTheLanding(int early) {
        sim.airborne(true);
        sim.press = true;
        for (int i = 0; i < early; i++) sim.step();
        sim.onGround = true;
        assertTrue(sim.step().signals().contains(Signal.CHAIN));
    }

    @Test void tapInTheAirGivesAFullSlide() {
        sim.onGround = false;
        sim.press = true;
        for (int i = 0; i < 10; i++) sim.step();
        sim.onGround = true;
        sim.step();
        for (int i = 0; i < t.slideMaxTicks() - 1; i++) { assertEquals(SLIDE, sim.phase()); sim.step(); }
    }

    @Test void queuedSlideOutlastsTheCooldown() {
        sim.startSlide();
        sim.held = false;
        while (sim.phase() == SLIDE) sim.step();
        sim.velocity = new Vec2d(S, 0);
        sim.press = true;
        for (int i = 0; i < t.slideCooldownTicks(); i++) sim.step();
        assertEquals(SLIDE, sim.phase());
    }

    @Test void slowLandingDropsTheQueuedSlide() {
        sim.onGround = false;
        sim.press = sim.held = true;
        sim.step();
        sim.velocity = Vec2d.ZERO;
        sim.onGround = true;
        for (int i = 0; i <= t.slideBufferTicks(); i++) sim.step();
        assertEquals(NONE, sim.phase());
        assertEquals(0, sim.state.slideBuffer);
    }

    @Test void jumpTappedInTheAirJumpsOnLanding() {
        sim.onGround = false;
        sim.tap = true;
        for (int i = 0; i < 20; i++) assertFalse(sim.step().jump());
        sim.onGround = true;
        assertTrue(sim.step().jump());
        assertFalse(sim.step().jump());
    }

    @Test void slideThenJumpInTheAirDoesBoth() {
        sim.onGround = false;
        sim.press = true;
        sim.step();
        sim.tap = true;
        sim.step();
        sim.onGround = true;
        assertTrue(sim.step().signals().contains(Signal.SLIDE_START));
        boolean jumped = false;
        for (int i = 0; i < 4 && !jumped; i++) jumped = sim.step().jump();
        assertTrue(jumped);
        assertEquals(AIR, sim.phase());
    }

    @Test void slidePressReplacesAQueuedJump() {
        sim.onGround = false;
        sim.tap = true;
        sim.step();
        sim.press = sim.held = true;
        sim.step();
        sim.onGround = true;
        for (int i = 0; i < 6; i++) assertFalse(sim.step().jump());
        assertEquals(SLIDE, sim.phase());
    }

    @Test void bufferWorksForAnOrdinaryJump() {
        sim.onGround = false;
        sim.press = sim.held = true;
        sim.step();
        sim.onGround = true;
        assertTrue(sim.step().signals().contains(Signal.SLIDE_START));
    }

    @Test void wallInTheAirGivesControlBack() {
        sim.airborne(true);
        sim.velocity = Vec2d.ZERO;
        assertNull(sim.step().horizontal());
        assertEquals(NONE, sim.phase());
    }

    @Test void wallInChainWindowKillsTheChain() {
        sim.airborne(true);
        sim.onGround = true;
        sim.velocity = new Vec2d(0.3 * S, 0);
        MoveResult r = sim.startSlide();
        assertNull(r.horizontal());
        assertEquals(NONE, sim.phase());
    }

    @Test void endlessChainStaysUnderCap() {
        int chains = 0;
        for (int i = 0; i < 2000; i++) {
            if (sim.phase() == SLIDE) sim.jump = true;
            else if (sim.onGround) sim.press = sim.held = true;
            sim.aiming = !sim.onGround;
            if (sim.tick().signals().contains(Signal.CHAIN)) chains++;
            assertTrue(sim.speed() <= t.maxHorizontalSpeed() + EPS);
        }
        assertTrue(chains > 100);
        assertEquals(chains, sim.state.chainCount);
    }

    // Dive

    @Test void diveThenProneThenNone() {
        sim.onGround = false;
        sim.divePress = true;
        MoveResult r = sim.step();
        assertEquals(EnumSet.of(Signal.DIVE), r.signals());
        assertEquals(0.25, r.setVerticalSpeed(), EPS);
        assertEquals(1.2, sim.speed(), EPS);
        sim.divePress = true;
        assertTrue(sim.step().signals().isEmpty());
        assertEquals(DIVE, sim.phase());
        double v = sim.speed();
        sim.onGround = true;
        assertEquals(EnumSet.of(Signal.PRONE_START), sim.step().signals());
        assertEquals(v * t.proneFriction(), sim.speed(), EPS);
        for (int i = 1; i < t.proneRecoveryTicks(); i++) {
            sim.divePress = true;
            sim.step();
            assertEquals(PRONE, sim.phase());
        }
        r = sim.step();
        assertEquals(EnumSet.of(Signal.PRONE_END), r.signals());
        assertNull(r.horizontal());
        assertEquals(NONE, sim.phase());
    }

    @Test void crouchWhileStillFastSlidesOutOfProne() {
        land();
        sim.step();
        assertEquals(PRONE, sim.phase());
        assertEquals(EnumSet.of(Signal.PRONE_END, Signal.SLIDE_START), sim.startSlide().signals());
    }

    private void land() {
        sim.onGround = false;
        sim.divePress = true;
        sim.step();
        for (int i = 0; i < 9; i++) sim.step();
        sim.onGround = true;
    }

    @Test void diveKeepsItsMomentum() {
        land();
        assertTrue(sim.speed() > 1.1, "in the air");
        for (int i = 0; i < 5; i++) sim.step();
        assertTrue(sim.speed() > 0.8, "on the belly: " + sim.speed());
    }

    @Test void holdingDiveStaysProneAndCrawls() {
        sim.diveHeld = true;
        land();
        for (int i = 0; i < 200; i++) { sim.step(); assertEquals(PRONE, sim.phase()); }
        assertEquals(t.proneCrawlSpeed(), sim.speed(), EPS);
        sim.wish = new Vec2d(0, 1);
        sim.step();
        assertEquals(t.proneCrawlSpeed() * S, sim.velocity.z(), EPS);
        sim.wish = Vec2d.ZERO;
        sim.step();
        assertEquals(0, sim.speed(), EPS);
        sim.diveHeld = false;
        sim.step();
        assertEquals(NONE, sim.phase());
    }

    @Test void slideQueuedInADive() {
        sim.onGround = false;
        sim.divePress = true;
        sim.step();
        sim.press = true;
        sim.step();
        sim.onGround = true;
        assertEquals(EnumSet.of(Signal.PRONE_END, Signal.SLIDE_START), sim.step().signals());
        assertEquals(SLIDE, sim.phase());
    }

    @Test void jumpQueuedInADive() {
        sim.onGround = false;
        sim.divePress = true;
        sim.step();
        sim.tap = true;
        sim.step();
        sim.onGround = true;
        assertTrue(sim.step().jump());
        assertEquals(AIR, sim.phase());
    }

    @Test void diveNeedsAir() {
        sim.divePress = true;
        sim.step();
        assertEquals(NONE, sim.phase());
    }

    @Test void standingDiveGoesWhereYouLook() {
        sim.velocity = sim.wish = Vec2d.ZERO;
        sim.facing = new Vec2d(0, 1);
        sim.onGround = false;
        sim.divePress = true;
        sim.step();
        assertEquals(1.2 * S, sim.velocity.z(), EPS);
    }

    @Test void diveFromSlideJumpKeepsSpeedAndEndsChain() {
        sim.airborne(true);
        sim.state.chainCount = 3;
        sim.velocity = new Vec2d(1.4 * S, 0);
        sim.divePress = true;
        sim.step();
        assertEquals(1.4, sim.speed(), EPS);
        assertEquals(DIVE, sim.phase());
        assertEquals(0, sim.state.chainCount);
    }

    @Test void wallStopsDive() {
        sim.onGround = false;
        sim.divePress = true;
        sim.step();
        sim.velocity = Vec2d.ZERO;
        assertEquals(Vec2d.ZERO, sim.step().horizontal());
    }

    // Reset

    @Test void cannotMoveResetsWithEndSignals() {
        sim.startSlide();
        sim.canMove = false;
        MoveResult r = sim.step();
        assertNull(r.horizontal());
        assertEquals(EnumSet.of(Signal.SLIDE_END), r.signals());
        assertEquals(NONE, sim.phase());
        assertEquals(0, sim.state.cooldown);
        assertTrue(sim.step().signals().isEmpty());

        for (var phase : new dev.technica.move.api.MovePhase[] {DIVE, PRONE}) {
            sim.state.phase = phase;
            assertEquals(EnumSet.of(Signal.PRONE_END), sim.step().signals());
        }
        sim.state.phase = AIR;
        assertTrue(sim.step().signals().isEmpty());
        assertEquals(NONE, sim.phase());
    }

    // Omni sprint

    @Test void sprintMultiplierByAngle() {
        MovementTuning d = MovementTuning.DEFAULT;
        Vec2d f = new Vec2d(0, 1);
        assertEquals(1, MovementEngine.sprintMultiplier(f, f, d), EPS);
        assertEquals(1, MovementEngine.sprintMultiplier(Vec2d.ZERO, f, d), EPS);
        assertEquals(d.sidewaysSprintMultiplier(), MovementEngine.sprintMultiplier(new Vec2d(1, 0), f, d), EPS);
        assertEquals(d.sidewaysSprintMultiplier(), MovementEngine.sprintMultiplier(new Vec2d(-0.4, 0), f, d), EPS);
        assertEquals(0.85, MovementEngine.sprintMultiplier(new Vec2d(0, -1), f, d), EPS);
        double last = 1;
        for (int deg = 0; deg <= 180; deg++) {
            double a = Math.toRadians(deg);
            double m = MovementEngine.sprintMultiplier(new Vec2d(Math.sin(a) * 0.3, Math.cos(a) * 0.3), f, d);
            assertTrue(m <= last + EPS && last - m < 0.01, "jump at " + deg);
            last = m;
        }
    }

    /** Random input: whatever happens, output is finite, capped, and agrees with the phase and the validator. */
    @Test void randomInputHoldsInvariants() {
        Random rnd = new Random(7);
        double recent = 1;
        int sinceAir = 0;
        for (int i = 0; i < 200_000; i++) {
            double a = rnd.nextDouble() * Math.PI * 2;
            sim.wish = new Vec2d(Math.cos(a), Math.sin(a)).scale(rnd.nextDouble());
            sim.press = rnd.nextInt(6) == 0;
            sim.held = rnd.nextInt(10) != 0;
            sim.jump = sim.onGround && rnd.nextInt(6) == 0;
            sim.divePress = rnd.nextInt(60) == 0;
            sim.aiming = rnd.nextInt(3) == 0;
            sim.sprinting = rnd.nextInt(8) != 0;
            sim.canMove = rnd.nextInt(300) != 0;
            sim.downhill = rnd.nextDouble() - 0.5;
            if (rnd.nextInt(80) == 0) sim.velocity = sim.velocity.scale(rnd.nextDouble());
            sinceAir = sim.onGround ? sinceAir + 1 : 0;
            recent = Math.max(recent * 0.9, sim.velocity.length());
            var from = sim.phase();
            int chain = sim.state.chainCount;
            MoveResult r = sim.tick();
            assertEquals(sim.phase() == NONE, r.horizontal() == null);
            if (r.horizontal() != null) assertTrue(sim.speed() <= 1.6 + EPS);
            assertTrue(MovementValidator.transitionAllowed(from, sim.phase(), chain, sim.state.chainCount,
                    recent, S, sinceAir < 10, t), from + " " + chain + " -> " + sim.phase() + " " + sim.state.chainCount);
        }
    }

    /** Let go by a zip line: in the air, faster than a sprint, and not sprinting. */
    private static Sim launched(boolean crouch) {
        Sim sim = new Sim();
        sim.velocity = new Vec2d(1.6 * Sim.S, 0);
        sim.sprinting = false;
        sim.onGround = false;
        sim.y = 1;
        MovementEngine.launch(sim.state, crouch, sim.t);
        sim.held = crouch;
        return sim;
    }

    @Test void launchKeepsSpeedAndSlidesOnLanding() {
        Sim sim = launched(true);
        while (!sim.onGround) sim.tick();
        assertTrue(sim.speed() > 1.1, "speed in the air: " + sim.speed());
        assertTrue(sim.tick().signals().contains(Signal.SLIDE_START), "slides at once");
        assertEquals(SLIDE, sim.phase());
    }

    @Test void launchSlidesWhenCrouchIsPressedInTheAir() {
        Sim sim = launched(false);
        sim.tick();
        sim.press = sim.held = true;
        while (!sim.onGround) sim.tick();
        assertTrue(sim.tick().signals().contains(Signal.SLIDE_START));
    }

    @Test void launchWithoutCrouchJustLands() {
        Sim sim = launched(false);
        for (int i = 0; i < 40; i++) sim.tick();
        assertEquals(NONE, sim.phase());
    }
}
