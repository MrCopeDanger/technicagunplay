package dev.technica.move.api;

public enum MovePhase {
    /** Vanilla walking, sprinting, jumping. */
    NONE,
    /** Sliding on the ground. */
    SLIDE,
    /** In the air carrying slide or slide jump momentum. */
    AIR,
    /** Dolphin dive, still in the air. */
    DIVE,
    /** Landed from a dive, recovering. */
    PRONE;

    public boolean isLow() {
        return this == SLIDE || this == DIVE || this == PRONE;
    }
}
