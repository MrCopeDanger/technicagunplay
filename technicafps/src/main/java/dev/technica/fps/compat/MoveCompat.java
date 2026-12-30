package dev.technica.fps.compat;

import dev.technica.fps.client.PadControls;
import dev.technica.move.api.MovementApi;
import dev.technica.move.api.client.CrouchInput;

/** Client only, and only with technicamove installed. */
public final class MoveCompat {
    public static void init() {
        PadControls.setMoves(player -> MovementApi.get(player).enabled() ? MovementApi.get(player).phase().name() : null);
        CrouchInput.setHeldWhile(PadControls::active);
    }

    private MoveCompat() {}
}
