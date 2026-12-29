package dev.technica.move.compat.ntgl.client;

import com.nukateam.ntgl.client.util.handler.AimingHandler;

/** Client only. */
public final class NtglLocalAim {
    /**
     * isZooming is the flag NTGL last sent to the server, updated in ClientTickEvent.Pre, so client and server
     * agree. AimingHandler.isAiming() looks nicer but writes to NTGL's own state every time it is called.
     */
    public static boolean isAiming() {
        return AimingHandler.get().isZooming();
    }

    private NtglLocalAim() {}
}
