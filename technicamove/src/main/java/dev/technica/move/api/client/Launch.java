package dev.technica.move.api.client;

import dev.technica.move.client.LocalMovement;
import net.minecraft.client.Minecraft;
import net.minecraft.world.phys.Vec3;

/**
 * For mods that carry the player and let go of them at speed, such as a zip line. Client only. The server has to expect it:
 * {@link dev.technica.move.api.MovementApi#expectLaunch}.
 */
public final class Launch {
    /**
     * Call it before the player's first tick on their own. They keep the horizontal speed, up to maxHorizontalSpeed, and can slide on landing.
     *
     * @param velocity blocks per tick
     * @param slide    crouch is already pressed: slide as soon as they land
     */
    public static void player(Vec3 velocity, boolean slide) {
        var player = Minecraft.getInstance().player;
        if (player != null) LocalMovement.launch(player, velocity, slide);
    }

    private Launch() {}
}
