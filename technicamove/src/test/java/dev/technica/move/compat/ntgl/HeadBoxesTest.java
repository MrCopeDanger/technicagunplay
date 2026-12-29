package dev.technica.move.compat.ntgl;

import dev.technica.move.api.MovePhase;
import net.minecraft.world.phys.AABB;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class HeadBoxesTest {
    @Test
    void vanillaPosesKeepNtglsBox() {
        assertNull(HeadBoxes.forPhase(MovePhase.NONE, 0));
        assertNull(HeadBoxes.forPhase(MovePhase.AIR, 0));
    }

    @Test
    void slideHeadIsBehindAndHoldsTheEyes() {
        AABB b = HeadBoxes.forPhase(MovePhase.SLIDE, 0); // yaw 0 faces +z
        assertTrue(b.getCenter().z < 0);
        assertEquals(0, b.getCenter().x, 1e-4);
        assertEquals(0.9, b.maxY, 1e-9);
        assertTrue(b.minY < 0.7 && 0.7 < b.maxY);
    }

    @Test
    void diveAndProneHeadIsInFrontAndLow() {
        for (MovePhase p : new MovePhase[] {MovePhase.DIVE, MovePhase.PRONE}) {
            AABB b = HeadBoxes.forPhase(p, 90); // yaw 90 faces -x
            assertTrue(b.getCenter().x < -0.3);
            assertEquals(0, b.getCenter().z, 1e-4);
            assertTrue(b.minY >= 0 && b.maxY < 0.7);
            // NTGL ignores a headshot 0.5 or more in front of the body hit; the body is 0.3 deep.
            assertTrue(-b.minX - 0.3 < 0.5);
        }
    }
}
