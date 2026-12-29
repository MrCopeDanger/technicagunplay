package dev.technica.move.movement;

/** Horizontal vector in world space, blocks per tick. */
public record Vec2d(double x, double z) {
    public static final Vec2d ZERO = new Vec2d(0, 0);

    public double length() { return Math.sqrt(x * x + z * z); }
    public Vec2d scale(double s) { return new Vec2d(x * s, z * s); }
    public double dot(Vec2d o) { return x * o.x + z * o.z; }
    public Vec2d normalized() { double l = length(); return l < 1e-9 ? ZERO : scale(1 / l); }
    public Vec2d withLength(double l) { return normalized().scale(l); }
}
