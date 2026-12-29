package dev.technica.move.movement;

/**
 * One tick of input. Built by the client for players and by the server for bots.
 *
 * @param velocity      horizontal velocity the player really has (after collisions last tick)
 * @param wishDir       direction the stick or keys ask for in world space, length 0..1
 * @param facing        unit look direction, horizontal
 * @param sprintSpeed   this player's vanilla forward sprint speed in blocks per tick, about 0.2806
 * @param sprinting     player is sprinting
 * @param slidePressed  crouch went down this tick
 * @param slideHeld     crouch is held
 * @param jumpPressed   jump is held on a tick where a jump may start
 * @param jumpTapped    the jump key went down this tick, on the ground or not
 * @param divePressed   dive went down this tick
 * @param diveHeld      dive is held
 * @param downhill      drop of the ground along the velocity, blocks per block; negative is uphill
 * @param canMove       false when riding, swimming, flying, gliding or climbing
 */
public record MoveInput(
        Vec2d velocity, Vec2d wishDir, Vec2d facing, double sprintSpeed,
        boolean sprinting, boolean slidePressed, boolean slideHeld, boolean jumpPressed, boolean jumpTapped,
        boolean divePressed, boolean diveHeld,
        boolean aiming, boolean onGround, double downhill, boolean canMove) {}
