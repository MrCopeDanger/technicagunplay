package dev.technica.move.compat;

import dev.technica.move.api.AimProvider;
import net.minecraft.world.entity.player.Player;
import net.neoforged.bus.api.IEventBus;

public final class AimProviders {
    public static void register(IEventBus modBus) {}
    public static void add(AimProvider provider) {}
    public static boolean isAiming(Player player) { return false; }
    private AimProviders() {}
}
