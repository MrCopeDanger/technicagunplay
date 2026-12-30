package dev.technica.fps.client;

import dev.technica.fps.FpsConfig;
import net.minecraft.client.player.LocalPlayer;

/**
 * Reloads the gun in hand, and with a gun in each hand both, one after the other. Starts by itself when they are empty.
 * It asks the gun mod directly: its reload key can open a menu that needs a mouse.
 */
final class Reload {
    /** Lets the last shot finish, and a gun that was just drawn come up. */
    private static final int DELAY = 6;
    /** Between the two guns, so the new ammo count has arrived. */
    private static final int NEXT = 3;
    /** A gun can refuse, so ask again now and then, but don't nag forever. */
    private static final int RETRY = 20, TRIES = 3;

    private static int slot = -1, wait, tries, rounds;
    private static boolean wanted;

    /** With the HUD on, after the gun was read. */
    static void tick(LocalPlayer player, GunInfo gun, boolean pressed) {
        int selected = player.getInventory().selected;
        if (selected != slot || gun == null || gun.maxAmmo() <= 0) {
            slot = selected;
            rounds = 0;
            reset();
            return;
        }
        // Firing calls it off.
        int before = rounds;
        rounds = gun.ammo() + Math.max(0, gun.leftAmmo());
        if (rounds < before) wanted = false;
        if (pressed) {
            wanted = true;
            wait = 0;
            tries = TRIES;
        }
        if (gun.reloadTime() > 0) {
            wait = NEXT;
            tries = TRIES;
            return;
        }
        boolean full = gun.ammo() >= gun.maxAmmo() && gun.leftAmmo() >= gun.leftMax();
        boolean empty = FpsConfig.AUTO_RELOAD.get() && rounds <= 0;
        if (full || gun.reserve() == 0 || PadControls.throwing() || !wanted && !empty) {
            reset();
            return;
        }
        if (tries == 0 || --wait > 0) return;
        wait = RETRY;
        tries--;
        wanted = true;
        ClientHud.guns().reload(player);
    }

    private static void reset() {
        wanted = false;
        wait = DELAY;
        tries = TRIES;
    }

    private Reload() {}
}
