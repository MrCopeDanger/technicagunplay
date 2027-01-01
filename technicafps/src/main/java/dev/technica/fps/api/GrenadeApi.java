package dev.technica.fps.api;

/** Client side. Lets another mod throw the grenade when its button is pressed, without it going through the hand first. */
public final class GrenadeApi {
    @FunctionalInterface
    public interface Thrower {
        /**
         * The button of a lethal or tactical grenade went down, on the keyboard or a controller.
         *
         * @return true when this was dealt with, false to take one out of the hotbar and throw that
         */
        boolean pressed(boolean lethal);
    }

    private static Thrower thrower = lethal -> false;

    /** One mod at a time. */
    public static void setThrower(Thrower by) { thrower = by; }
    public static Thrower thrower() { return thrower; }

    private GrenadeApi() {}
}
