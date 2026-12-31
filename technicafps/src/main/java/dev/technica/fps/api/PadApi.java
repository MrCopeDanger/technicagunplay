package dev.technica.fps.api;

import dev.technica.fps.client.PadControls;

import java.util.function.BooleanSupplier;

/** Client side. Lets another mod use the controller's interact button, which is held in, while the shooter layout is on. */
public final class PadApi {
    /** What to show as the button. By place, so for both kinds of controller. */
    public static final String INTERACT = "X / \u25A1";

    /**
     * Holding interact does this instead of using what is under the crosshair. A tap still reloads. One mod at a time.
     *
     * @param there whether there is something to do right now
     */
    public static void setInteract(BooleanSupplier there, Runnable action) { PadControls.setInteract(there, action); }

    /** The player uses a controller with the shooter layout. */
    public static boolean active() { return PadControls.active(); }

    private PadApi() {}
}
