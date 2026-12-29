package dev.technica.move.movement;

import java.util.EnumSet;

/** The movement rules. Pure: no Minecraft classes, so the client, the server and tests share it. */
public final class MovementEngine {
    public static MoveResult step(MovementState state, MoveInput in, MovementTuning t) {
        return new MoveResult(null, Double.NaN, false, EnumSet.noneOf(MoveResult.Signal.class));
    }

    /** Speed multiplier of omni sprint for a wish direction against the facing: 1 forward, less sideways and backward. */
    public static double sprintMultiplier(Vec2d wishDir, Vec2d facing, MovementTuning t) {
        return 1.0;
    }

    private MovementEngine() {}
}
