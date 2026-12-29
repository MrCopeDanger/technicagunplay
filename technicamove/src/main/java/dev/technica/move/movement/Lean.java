package dev.technica.move.movement;

import dev.technica.move.MoveAttachments;
import dev.technica.move.config.MoveConfig;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;

/**
 * Peeking round a corner: the eyes move sideways, the feet and the body hitbox stay. Runs the same on both sides, so
 * the view, the bullets and the head box agree. The direction comes from the snapshot.
 */
public final class Lean {
    /** Part of a full lean covered per tick. */
    private static final float STEP = 0.25F;
    /** Size of the free space the eyes need, so the camera never looks inside a block. */
    private static final double ROOM = 0.3;
    private static final double CHECK_STEP = 0.05;

    private float now, old;
    /** Sideways distance after walls, blocks. Positive is right. */
    private double offset, offsetOld;

    /** Registered on the game bus by ServerMovement, on both sides. */
    public static void onTick(PlayerTickEvent.Post event) {
        Player player = event.getEntity();
        int target = player.getData(MoveAttachments.SNAPSHOT).lean();
        // Most players never lean: don't give them any state.
        if (target == 0 && !player.hasData(MoveAttachments.LEAN)) return;
        Lean lean = player.getData(MoveAttachments.LEAN);
        lean.old = lean.now;
        lean.offsetOld = lean.offset;
        lean.now = Mth.approach(lean.now, target, STEP);
        lean.offset = lean.now == 0 ? 0 : clear(player, lean.now * MoveConfig.tuning().leanDistance());
    }

    /**
     * Goes sideways in small steps until something is in the way. A box and not a line, because the camera would see
     * into a corner that a line just misses.
     */
    private static double clear(Player player, double wanted) {
        Vec3 eyes = new Vec3(player.getX(), player.getEyeY(), player.getZ());
        Vec3 side = right(player.getYRot()).scale(Math.signum(wanted));
        double distance = Math.abs(wanted), free = 0;
        while (free < distance) {
            double next = Math.min(free + CHECK_STEP, distance);
            if (!player.level().noBlockCollision(player, AABB.ofSize(eyes.add(side.scale(next)), ROOM, ROOM, ROOM))) break;
            free = next;
        }
        return Math.copySign(free, wanted);
    }

    private static Vec3 right(float yaw) {
        float r = yaw * Mth.DEG_TO_RAD;
        return new Vec3(-Mth.cos(r), 0, -Mth.sin(r));
    }

    /** How far the eyes are from their normal place, in world space. */
    public static Vec3 offset(Player player, float partial) {
        double side = distance(player, partial);
        return side == 0 ? Vec3.ZERO : right(player.getViewYRot(partial)).scale(side);
    }

    /** Sideways distance of the eyes, blocks. Positive is right. */
    public static double distance(Player player, float partial) {
        if (!player.hasData(MoveAttachments.LEAN)) return 0;
        Lean lean = player.getData(MoveAttachments.LEAN);
        return Mth.lerp(partial, lean.offsetOld, lean.offset);
    }
}
