package dev.technica.fps.api;

import dev.technica.fps.server.ServerHud;
import net.minecraft.server.level.ServerPlayer;

/** Server side. For other mods, such as a match that gives everyone the HUD. */
public final class FpsApi {
    public static HudState get(ServerPlayer player) {
        return ServerHud.state(player);
    }

    /** Gives a player the HUD without goggles and turns it on, or takes that away and turns it off. */
    public static void setGranted(ServerPlayer player, boolean granted) {
        ServerHud.setGranted(player, granted);
    }

    /** Turns the HUD on or off. Returns false if the player has no HUD to turn on. */
    public static boolean setOn(ServerPlayer player, boolean on) {
        return ServerHud.setOn(player, on);
    }

    private FpsApi() {}
}
