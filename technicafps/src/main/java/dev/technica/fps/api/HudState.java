package dev.technica.fps.api;

/**
 * What the server tells a player about their HUD.
 *
 * @param available the player may use the HUD: goggles, /hud or a server that gives it to everyone
 * @param active    the HUD is on
 * @param lockKeys  the shooter controls replace the normal ones while it is on
 */
public record HudState(boolean available, boolean active, boolean lockKeys) {
    public static final HudState NONE = new HudState(false, false, false);
}
