package dev.technica.move.compat;

import dev.technica.move.api.AimProvider;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import org.slf4j.Logger;

import java.util.List;
import java.util.concurrent.CopyOnWriteArrayList;

/**
 * Ordered list of aim providers. A provider that throws anything, including a linkage error from an updated
 * gun mod, is logged once and dropped, and the next one is asked.
 */
final class AimRegistry {
    private final List<AimProvider> providers = new CopyOnWriteArrayList<>();
    private final AimProvider fallback;
    private final Logger log;
    private volatile boolean fallbackFailed;

    AimRegistry(AimProvider fallback, Logger log) {
        this.fallback = fallback;
        this.log = log;
    }

    /** Later registrations are asked first. */
    void add(AimProvider provider) {
        providers.add(0, provider);
    }

    boolean isAiming(ItemStack held, Player player) {
        for (AimProvider provider : providers) {
            try {
                if (provider.handles(held)) return provider.isAiming(player);
            } catch (Throwable t) {
                // The client and server threads can both get here in singleplayer; only one of them logs.
                if (providers.remove(provider)) {
                    log.error("Aim provider {} failed and is now disabled", provider.getClass().getName(), t);
                }
            }
        }
        if (fallbackFailed) return false;
        try {
            return fallback.handles(held) && fallback.isAiming(player);
        } catch (Throwable t) {
            fallbackFailed = true;
            log.error("Fallback aim provider failed and is now disabled", t);
            return false;
        }
    }
}
