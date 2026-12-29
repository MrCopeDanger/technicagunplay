package dev.technica.move.compat;

import dev.technica.move.TechnicaMove;
import dev.technica.move.api.AimProvider;
import dev.technica.move.compat.ntgl.NtglCompat;
import net.minecraft.world.entity.player.Player;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.ModList;

public final class AimProviders {
    private static final AimRegistry REGISTRY = new AimRegistry(new FallbackAimProvider(), TechnicaMove.LOG);

    public static void register(IEventBus modBus) {
        if (ModList.get().isLoaded("ntgl")) {
            // NtglCompat is the only door to NTGL classes, and it is only opened here.
            load("ntgl", () -> NtglCompat.init(modBus));
        }
    }

    public static void add(AimProvider provider) {
        REGISTRY.add(provider);
    }

    /** Looks at the main hand only: no gun mod we support aims with the off hand. */
    public static boolean isAiming(Player player) {
        return REGISTRY.isAiming(player.getMainHandItem(), player);
    }

    private static void load(String modId, Runnable init) {
        try {
            init.run();
        } catch (Throwable t) {
            TechnicaMove.LOG.error("Could not load the {} adapter, using the fallback", modId, t);
        }
    }

    private AimProviders() {}
}
