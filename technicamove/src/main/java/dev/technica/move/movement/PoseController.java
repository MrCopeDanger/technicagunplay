package dev.technica.move.movement;

import dev.technica.move.MoveAttachments;
import dev.technica.move.api.MovePhase;
import dev.technica.move.config.MoveConfig;
import dev.technica.move.mixin.PlayerInvoker;
import net.minecraft.world.entity.EntityDimensions;
import net.minecraft.world.entity.Pose;
import net.minecraft.world.entity.player.Player;
import net.neoforged.neoforge.event.entity.EntityEvent;

/**
 * Applies the pose and hitbox for a player's current snapshot. Same code on client and server.
 * SLIDE is the crouching pose with its own size. DIVE and PRONE are the vanilla swimming pose.
 */
public final class PoseController {
    /** Call on both sides whenever the snapshot attachment changes. */
    public static void apply(Player player) {
        Pose pose = switch (player.getData(MoveAttachments.SNAPSHOT).phase()) {
            case SLIDE -> Pose.CROUCHING;
            case DIVE, PRONE -> Pose.SWIMMING;
            case NONE, AIR -> null;
        };
        if (pose != null) {
            player.setForcedPose(pose);
            player.setData(MoveAttachments.OWNS_POSE, true);
            player.setPose(pose);
        } else if (player.getData(MoveAttachments.OWNS_POSE)) {
            player.setData(MoveAttachments.OWNS_POSE, false);
            player.setForcedPose(null);
            // Vanilla picks the tallest pose that fits, so under a low ceiling the player crawls until there is room.
            // Does nothing for other clients' players: their pose is synced by the server.
            if (!player.isDeadOrDying()) ((PlayerInvoker) player).technicamove$updatePlayerPose();
        } else {
            return;
        }
        // The slide size depends on the phase, not only on the pose, so a pose change alone is not enough.
        player.refreshDimensions();
    }

    /** Registered on the game bus by ServerMovement, on both sides. */
    public static void onSize(EntityEvent.Size event) {
        // Also fires from the Entity constructor, so touch nothing before the phase is known to be SLIDE.
        if (!(event.getEntity() instanceof Player player) || !player.hasData(MoveAttachments.SNAPSHOT)
                || player.getData(MoveAttachments.SNAPSHOT).phase() != MovePhase.SLIDE
                || event.getPose() != Pose.CROUCHING && event.getPose() != Pose.STANDING) return;
        MovementTuning t = MoveConfig.tuning();
        float height = (float) t.slideHeight();
        float eyes = Math.min((float) t.slideEyeHeight(), height - 0.05F);
        event.setNewSize(EntityDimensions.scalable(event.getNewSize().width() / player.getScale(), height)
                .withEyeHeight(eyes).scale(player.getScale()));
    }

    private PoseController() {}
}
