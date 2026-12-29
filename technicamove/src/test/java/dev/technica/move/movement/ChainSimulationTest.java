package dev.technica.move.movement;

import static org.junit.jupiter.api.Assertions.*;

import dev.technica.move.api.MovePhase;
import dev.technica.move.movement.MoveResult.Signal;
import org.junit.jupiter.api.Test;

/** Prints speeds as multiples of sprint speed so tuning problems are easy to see. */
class ChainSimulationTest {
    /** @param slideTicks how long to slide before jumping, or 0 to never jump */
    private static Sim run(int slides, int slideTicks, boolean aim, boolean print) {
        Sim sim = new Sim();
        int started = 0, slid = 0;
        while (sim.ticks < 1000) {
            boolean sliding = sim.phase() == MovePhase.SLIDE;
            if (started == slides && !sliding && sim.onGround) break; // the last slide has played out
            sim.jump = sliding && slideTicks > 0 && slid >= slideTicks;
            sim.press = !sliding && sim.onGround && sim.state.cooldown <= 1;
            sim.held = true;
            sim.aiming = aim && !sim.onGround;
            MoveResult r = sim.tick();
            if (r.signals().contains(Signal.SLIDE_START)) { started++; slid = 0; }
            slid++;
            if (print) System.out.printf("%3d %-5s chain=%d %.3f %s%n",
                    sim.ticks, sim.phase(), sim.state.chainCount, sim.speed(), r.signals());
        }
        return sim;
    }

    @Test void fiveSlideChain() {
        Sim chain = run(5, 6, true, true);
        System.out.printf("%-34s %.3f%n", "chain, 6-tick slides", chain.average());
        double quick = run(5, 1, true, false).average();
        double noAim = run(5, 6, false, false).average();
        double noAimQuick = run(5, 1, false, false).average();
        double spam = run(5, 0, false, false).average();
        System.out.printf("%-34s %.3f%n", "chain, 1-tick slides", quick);
        System.out.printf("%-34s %.3f%n", "slide jumps, no aim, 6-tick slides", noAim);
        System.out.printf("%-34s %.3f%n", "slide jumps, no aim, 1-tick slides", noAimQuick);
        System.out.printf("%-34s %.3f%n", "ground slide spam", spam);

        assertTrue(chain.average() > 1.0, "chaining beats sprinting");
        assertTrue(chain.average() > spam, "chaining beats slide spam");
        assertTrue(chain.average() > noAim && quick > noAimQuick, "aiming in the air pays off");
    }
}
