package dev.technica.fps.client;

import net.minecraft.client.player.LocalPlayer;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.ItemStack;

/**
 * What the HUD shows about the gun in hand. Filled in by a gun mod's adapter.
 *
 * @param reserve    rounds in the inventory, -1 when unlimited
 * @param leftAmmo   rounds in the gun in the other hand, -1 without one
 * @param leftMax    -1 without one
 * @param canReload  not full, and there are rounds for it
 * @param shoots     false for a hammer, for example
 * @param reloadTime ticks a reload takes, 0 when not reloading
 */
public record GunInfo(int ammo, int maxAmmo, int reserve, int leftAmmo, int leftMax, boolean canReload, boolean leftCanReload, boolean shoots, Component mode, int reloadTime, boolean aiming) {
    public interface Source {
        /** Null when the player holds no gun this source knows. */
        GunInfo read(LocalPlayer player);

        /** A weapon to switch to. Grenades have their own buttons and don't count. */
        default boolean isGun(ItemStack stack) { return false; }

        /** Starts reloading the gun in hand, or the one in the other hand. */
        default void reload(LocalPlayer player, boolean other) {}

        /** Hotbar slot of a grenade that hurts, or of one that doesn't. -1 when there is none. */
        default int grenadeSlot(LocalPlayer player, boolean lethal) { return -1; }

        // Times of the grenade in hand, in ticks.
        default int grenadeDrawTicks(LocalPlayer player) { return 0; }
        default int grenadePinTicks(LocalPlayer player) { return 0; }
        default int grenadeThrowTicks(LocalPlayer player) { return 0; }
    }
}
