package dev.technica.fps.client;

import dev.technica.fps.FpsConfig;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;

/**
 * Reloads the gun in hand, and with a gun in each hand both, the emptier one first. Starts by itself when one is empty,
 * or when an empty one's trigger is pulled. It asks the gun mod directly: its reload key can open a menu that needs a mouse.
 */
final class Reload {
    /** Lets the last shot finish, and a gun that was just drawn come up. */
    private static final int DELAY = 6;
    /** Between the two guns, so the new ammo count has arrived. */
    private static final int NEXT = 3;
    /** A gun can refuse, so ask again now and then, but don't nag forever. */
    private static final int RETRY = 20, TRIES = 3;

    private static int slot = -1, wait, tries, rounds;
    private static boolean wanted, pulled;
    /** Triggers that were pulled on an empty gun. They do nothing until they are let go or the gun is full. */
    private static boolean rightStuck, leftStuck;

    /** With the HUD on, after the gun was read. */
    static void tick(LocalPlayer player, GunInfo gun, boolean pressed) {
        int selected = player.getInventory().selected;
        if (selected != slot || gun == null || gun.maxAmmo() <= 0) {
            slot = selected;
            rounds = 0;
            pulled = false;
            reset();
            return;
        }
        // Firing calls it off.
        int before = rounds;
        rounds = gun.ammo() + Math.max(0, gun.leftAmmo());
        if (rounds < before) {
            wanted = false;
            wait = DELAY;
        }
        if (pressed || pulled) {
            wanted = true;
            wait = 0;
            tries = TRIES;
        }
        pulled = false;
        if (gun.reloadTime() > 0) {
            wait = NEXT;
            tries = TRIES;
            return;
        }
        boolean two = gun.leftAmmo() >= 0;
        boolean full = gun.ammo() >= gun.maxAmmo() && gun.leftAmmo() >= gun.leftMax();
        boolean empty = FpsConfig.AUTO_RELOAD.get() && (gun.ammo() <= 0 || two && gun.leftAmmo() <= 0);
        if (full || gun.reserve() == 0 || PadControls.throwing() || !wanted && !empty) {
            reset();
            return;
        }
        if (tries == 0 || --wait > 0) return;
        wait = RETRY;
        tries--;
        wanted = true;
        ClientHud.guns().reload(player, two && gun.leftAmmo() * gun.maxAmmo() < gun.ammo() * gun.leftMax());
    }

    /**
     * At the end of the tick, before the gun mod looks at the triggers. It stops a reload while a trigger is down, even
     * on an empty gun, so a trigger that was never let go would keep the gun empty.
     */
    static void holdTriggers() {
        GunInfo gun = ClientHud.gun;
        var options = Minecraft.getInstance().options;
        boolean on = ClientHud.state().active() && gun != null && gun.shoots() && gun.reserve() != 0 && !PadControls.throwing()
                && (FpsConfig.AUTO_RELOAD.get() || gun.reloadTime() > 0);
        rightStuck = on && stuck(options.keyAttack, rightStuck, gun.ammo(), gun.maxAmmo());
        leftStuck = on && gun.leftAmmo() >= 0 && stuck(options.keyUse, leftStuck, gun.leftAmmo(), gun.leftMax());
    }

    private static boolean stuck(KeyMapping trigger, boolean before, int ammo, int max) {
        if (!trigger.isDown() || (before ? ammo >= max : ammo > 0)) return false;
        trigger.setDown(false);
        if (!before && FpsConfig.AUTO_RELOAD.get()) pulled = true;
        return true;
    }

    private static void reset() {
        wanted = false;
        wait = DELAY;
        tries = TRIES;
    }

    private Reload() {}
}
