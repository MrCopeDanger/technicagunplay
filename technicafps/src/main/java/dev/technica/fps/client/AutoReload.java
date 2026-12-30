package dev.technica.fps.client;

import dev.technica.fps.FpsConfig;
import dev.technica.fps.mixin.KeyMappingAccessor;
import net.minecraft.client.KeyMapping;

/** Presses reload when the gun in hand is empty and there is ammo for it. */
final class AutoReload {
    /** Lets the last shot finish, and a gun that was just drawn come up. */
    private static final int DELAY = 6;
    /** A gun can refuse, so ask again now and then, but don't nag forever. */
    private static final int RETRY = 20, TRIES = 3;

    private static int slot = -1, wait, tries;
    private static KeyMapping pressed;

    /** With the HUD on, after the gun was read. */
    static void tick(GunInfo gun, int selected) {
        if (pressed != null) release();
        boolean empty = FpsConfig.AUTO_RELOAD.get() && gun != null && gun.maxAmmo() > 0 && gun.ammo() <= 0
                && gun.reserve() != 0 && gun.reloadTime() == 0 && !PadControls.throwing();
        if (!empty || selected != slot) {
            slot = selected;
            wait = DELAY;
            // A reload that was cut short may be tried again.
            tries = TRIES;
            return;
        }
        if (tries == 0 || --wait > 0) return;
        wait = RETRY;
        tries--;
        KeyMapping key = KeyMappingAccessor.technicafps$all().get("key.ntgl.reload");
        if (key == null || key.isDown()) return;
        var clicks = (KeyMappingAccessor) key;
        clicks.technicafps$setClicks(clicks.technicafps$getClicks() + 1);
        key.setDown(true);
        pressed = key;
    }

    private static void release() {
        pressed.setDown(false);
        pressed = null;
    }

    private AutoReload() {}
}
