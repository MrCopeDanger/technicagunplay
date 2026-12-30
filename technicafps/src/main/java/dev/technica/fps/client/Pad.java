package dev.technica.fps.client;

import java.util.Set;

/** A controller, filled in by a controller mod's adapter. Buttons have their Xbox names. */
public interface Pad {
    enum Button {A, B, X, Y, LB, RB, LS, RS, VIEW, LEFT, DOWN}

    /** Buttons held right now, null while the player isn't using a controller. */
    Set<Button> down();

    /** Ends a sneak that was toggled on with the normal controls. */
    void clearSneak();
}
