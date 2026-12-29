package dev.technica.move.movement;

import java.util.EnumSet;

/**
 * @param horizontal   distance to travel this tick before collisions, or null to leave it to vanilla
 * @param setVerticalSpeed new vertical speed, or NaN to leave it alone
 * @param jump         do a normal vanilla jump now (the caller applies jump height)
 */
public record MoveResult(Vec2d horizontal, double setVerticalSpeed, boolean jump, EnumSet<Signal> signals) {
    public enum Signal { SLIDE_START, SLIDE_END, CHAIN, DIVE, PRONE_START, PRONE_END }
}
