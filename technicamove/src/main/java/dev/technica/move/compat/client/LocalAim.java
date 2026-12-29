package dev.technica.move.compat.client;

import dev.technica.move.compat.FallbackAimProvider;
import net.minecraft.client.Minecraft;

/** Client only. Never reference this from code a dedicated server runs. */
public final class LocalAim {
    /**
     * The local player's own answer for the fallback, read straight from the use key. The client driver calls
     * this once per client tick and sends the value to the server when it changes.
     */
    public static boolean localFallbackAiming() {
        Minecraft mc = Minecraft.getInstance();
        return mc.player != null && mc.screen == null && !mc.player.isSpectator()
                && mc.options.keyUse.isDown()
                && mc.player.getMainHandItem().is(FallbackAimProvider.GUNS);
    }

    private LocalAim() {}
}
