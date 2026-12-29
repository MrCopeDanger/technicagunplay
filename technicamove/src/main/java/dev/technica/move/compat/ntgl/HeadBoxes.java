package dev.technica.move.compat.ntgl;

import dev.technica.move.api.MovePhase;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

import javax.annotation.Nullable;

/** Head positions for our poses, relative to the centre of the player's feet. No game state, so it can be tested. */
public final class HeadBoxes {
    /** An 8 pixel head at the 15/16 scale players are drawn at. */
    public static final double HEAD_SIZE = 0.5 * 0.9375;

    /** Slide: hitbox 0.9 high, eyes at 0.7. The body leans back, so the head is behind the feet. */
    public static final double SLIDE_HEAD_BOTTOM = 0.9 - HEAD_SIZE;
    public static final double SLIDE_HEAD_FORWARD = -0.35;

    /**
     * Dive and prone: flat on the stomach like the vanilla crawl, head in front and tilted up. The drawn head is
     * about 0.6 forward, but NTGL drops a headshot that lands 0.5 or more in front of the body hit. At 0.6 a shot
     * straight at the face would count as a body hit, so the box sits a little closer.
     */
    public static final double PRONE_HEAD_BOTTOM = 0.2;
    public static final double PRONE_HEAD_FORWARD = 0.5;

    /** Null when the phase keeps the vanilla poses and NTGL's own box is right. */
    @Nullable
    public static AABB forPhase(MovePhase phase, float bodyYaw) {
        return switch (phase) {
            case SLIDE -> head(SLIDE_HEAD_BOTTOM, SLIDE_HEAD_FORWARD, bodyYaw);
            case DIVE, PRONE -> head(PRONE_HEAD_BOTTOM, PRONE_HEAD_FORWARD, bodyYaw);
            case NONE, AIR -> null;
        };
    }

    private static AABB head(double bottom, double forward, float bodyYaw) {
        Vec3 offset = Vec3.directionFromRotation(0.0F, bodyYaw).scale(forward);
        double half = HEAD_SIZE / 2.0;
        return new AABB(-half, bottom, -half, half, bottom + HEAD_SIZE, half).move(offset.x, 0.0, offset.z);
    }

    private HeadBoxes() {}
}
