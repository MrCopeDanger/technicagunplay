package dev.technica.move.api;

import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;

/** Tells movement whether a player is aiming. Register through {@link MovementApi#registerAimProvider}. */
public interface AimProvider {
    boolean handles(ItemStack held);

    boolean isAiming(Player player);
}
