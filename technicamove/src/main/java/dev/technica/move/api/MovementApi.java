package dev.technica.move.api;

import dev.technica.move.MoveAttachments;
import dev.technica.move.compat.AimProviders;
import dev.technica.move.server.ServerMovement;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Player;

public final class MovementApi {
    public static MovementSnapshot get(Player player) {
        return player.getData(MoveAttachments.SNAPSHOT);
    }

    public static boolean isEnabled(Player player) {
        return get(player).enabled();
    }

    /** Server only. Switches movement on or off for one player and tells the clients. */
    public static void setEnabled(ServerPlayer player, boolean enabled) {
        ServerMovement.setEnabled(player, enabled);
    }

    /** Server only. Something else moved this player and lets go of them now: don't correct the speed they still have. */
    public static void expectLaunch(ServerPlayer player) {
        ServerMovement.expectLaunch(player);
    }

    public static boolean isAiming(Player player) {
        return AimProviders.isAiming(player);
    }

    /** Later registrations are asked first. The built in fallback is always asked last. */
    public static void registerAimProvider(AimProvider provider) {
        AimProviders.add(provider);
    }

    private MovementApi() {}
}
