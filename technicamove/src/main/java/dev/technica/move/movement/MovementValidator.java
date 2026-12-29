package dev.technica.move.movement;

import dev.technica.move.api.MovePhase;

/** Pure checks the server runs on the movement states a client reports. */
public final class MovementValidator {
    /**
     * Whether a client may go from one reported state to the next. A phase of a tick or two may be missing between them.
     *
     * @param recentMaxSpeed    highest horizontal speed over the last few ticks, blocks per tick
     * @param recentlyAirborne  the player was off the ground at some point in the last few ticks
     */
    public static boolean transitionAllowed(MovePhase from, MovePhase to, int fromChain, int toChain,
                                            double recentMaxSpeed, double sprintSpeed, boolean recentlyAirborne,
                                            MovementTuning t) {
        if (toChain < 0 || toChain > fromChain + 1) return false;
        boolean fastEnough = sprintSpeed > 0
                && recentMaxSpeed >= t.slideMinStartSpeed() * sprintSpeed * (1 - t.speedTolerance());
        return switch (to) {
            case NONE -> toChain <= fromChain;
            case SLIDE -> {
                if (from == MovePhase.SLIDE && toChain == fromChain) yield true;
                if (from == MovePhase.DIVE || !fastEnough) yield false;
                if (toChain == 0) yield true;
                // From SLIDE, the AIR between the two slides was missed.
                yield (from == MovePhase.AIR || from == MovePhase.SLIDE)
                        && toChain == fromChain + 1 && recentlyAirborne;
            }
            case AIR -> toChain <= fromChain && switch (from) {
                case SLIDE, AIR -> true;
                case NONE -> fastEnough; // a one-tick slide was missed
                case DIVE, PRONE -> false;
            };
            case DIVE -> toChain == 0
                    && (from == MovePhase.DIVE || from != MovePhase.PRONE && recentlyAirborne);
            case PRONE -> toChain == 0 && (from == MovePhase.DIVE || from == MovePhase.PRONE);
        };
    }

    /** Fastest horizontal speed the server accepts, blocks per tick. */
    public static double maxAllowedSpeed(double sprintSpeed, MovementTuning t) {
        return t.maxHorizontalSpeed() * sprintSpeed * (1 + t.speedTolerance());
    }

    private MovementValidator() {}
}
