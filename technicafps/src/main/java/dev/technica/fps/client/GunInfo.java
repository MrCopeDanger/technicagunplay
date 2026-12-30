package dev.technica.fps.client;

import net.minecraft.client.player.LocalPlayer;
import net.minecraft.network.chat.Component;

/**
 * What the HUD shows about the gun in hand. Filled in by a gun mod's adapter.
 *
 * @param reserve    rounds in the inventory, -1 when unlimited
 * @param reloadTime ticks a reload takes, 0 when not reloading
 */
public record GunInfo(int ammo, int maxAmmo, int reserve, Component mode, int reloadTime, boolean aiming) {
    public interface Source {
        /** Null when the player holds no gun this source knows. */
        GunInfo read(LocalPlayer player);
    }
}
