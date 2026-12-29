package dev.technica.move.compat;

import dev.technica.move.api.AimProvider;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import org.junit.jupiter.api.Test;
import org.slf4j.helpers.NOPLogger;

import static org.junit.jupiter.api.Assertions.*;

class AimRegistryTest {
    private static final class Fake implements AimProvider {
        final boolean handles, aiming;
        Throwable failure;
        int asked;

        Fake(boolean handles, boolean aiming) { this.handles = handles; this.aiming = aiming; }

        @Override public boolean handles(ItemStack held) { asked++; return handles; }

        @Override public boolean isAiming(Player player) {
            if (failure instanceof Error e) throw e;
            if (failure instanceof RuntimeException e) throw e;
            return aiming;
        }
    }

    private static AimRegistry registry(AimProvider fallback) {
        return new AimRegistry(fallback, NOPLogger.NOP_LOGGER);
    }

    @Test
    void laterRegistrationsAreAskedFirstAndFallbackLast() {
        AimRegistry r = registry(new Fake(true, true));
        assertTrue(r.isAiming(null, null));
        r.add(new Fake(true, false));
        assertFalse(r.isAiming(null, null));
        r.add(new Fake(true, true));
        assertTrue(r.isAiming(null, null));
    }

    @Test
    void providersThatDoNotHandleTheItemAreSkipped() {
        AimRegistry r = registry(new Fake(true, true));
        r.add(new Fake(false, false));
        assertTrue(r.isAiming(null, null));
    }

    @Test
    void fallbackMustHandleTheItem() {
        assertFalse(registry(new Fake(false, true)).isAiming(null, null));
    }

    @Test
    void brokenProviderIsDroppedAndTheNextOneAnswers() {
        for (Throwable t : new Throwable[] {new NoSuchMethodError("gone"), new NoClassDefFoundError("gone"), new IllegalStateException()}) {
            AimRegistry r = registry(new Fake(false, false));
            r.add(new Fake(true, true));
            Fake broken = new Fake(true, false);
            broken.failure = t;
            r.add(broken);
            assertTrue(r.isAiming(null, null));
            assertTrue(r.isAiming(null, null));
            assertEquals(1, broken.asked);
        }
    }

    @Test
    void brokenFallbackMeansNotAiming() {
        Fake broken = new Fake(true, true);
        broken.failure = new LinkageError();
        AimRegistry r = registry(broken);
        assertFalse(r.isAiming(null, null));
        assertFalse(r.isAiming(null, null));
        assertEquals(1, broken.asked);
    }
}
