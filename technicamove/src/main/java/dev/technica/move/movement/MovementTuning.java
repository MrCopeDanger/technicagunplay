package dev.technica.move.movement;

/** Every movement number. Speeds are multiples of sprint speed, times are ticks. sprintSpeed itself multiplies vanilla's. */
public record MovementTuning(
        double slideBoost, double slideFriction, int slideMaxTicks, int slideCooldownTicks,
        double slideJumpRetention, double airDrag, double airDragWhileAiming,
        int chainWindowTicks, double chainBoost, double maxHorizontalSpeed,
        double sidewaysSprintMultiplier, double backwardSprintMultiplier,
        boolean slopeBonus, double slopeAccel, int slideBufferTicks,
        double slideMinStartSpeed, double slideEndSpeed, double slideSteerDegrees, double airSteerDegrees,
        double diveBoost, double diveUpwardSpeed, int proneRecoveryTicks, double proneFriction,
        double slideHeight, double slideEyeHeight, double speedTolerance,
        double diveDrag, double proneCrawlSpeed, double leanDistance,
        double sprintSpeed, boolean tacSprintEnabled, double tacSprintSpeed, int tacSprintTicks, int tacSprintRechargeTicks) {

    public static final MovementTuning DEFAULT = new MovementTuning(
            1.45, 0.96, 16, 8,
            0.95, 0.97, 0.985,
            5, 1.05, 1.6,
            1.0, 0.85,
            true, 0.10, 3,
            0.8, 0.5, 3.0, 2.0,
            1.2, 0.25, 12, 0.94,
            0.9, 0.7, 0.15,
            0.995, 0.3, 0.45,
            1.0, true, 1.25, 60, 80);
}
