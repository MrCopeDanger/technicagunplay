package dev.technica.move.movement;

import net.minecraft.world.entity.player.Player;

/** Applies the pose and hitbox for a player's current snapshot. Same code on client and server. */
public final class PoseController {
    /** Call on both sides whenever the snapshot attachment changes. */
    public static void apply(Player player) {}
    private PoseController() {}
}
