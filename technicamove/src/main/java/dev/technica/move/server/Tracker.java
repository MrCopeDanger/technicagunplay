package dev.technica.move.server;

import dev.technica.move.movement.TacSprint;
import net.minecraft.world.phys.Vec3;

/** What the server remembers about one player's recent motion. */
final class Tracker {
    /** Ticks a speed is averaged over. */
    static final int WINDOW = 10;
    private static final int SIZE = 64;

    private final Vec3[] positions = new Vec3[SIZE];
    private final double[] speeds = new double[SIZE];
    private int head;
    private int count;

    /** Raised every time the server overrules the client. States sent before the client heard of it are ignored. */
    int epoch;
    /** Ticks left without checks after a teleport or a push. */
    int grace;
    /** The push is still carrying the player through the air. */
    boolean pushed;
    /** The server's own count of the player's tac sprint, which may be off by some lag. */
    final TacSprint tacSprint = new TacSprint(10);
    /** Ticks in a row in which the client claimed a tac sprint without sprinting. */
    int notSprinting;
    int ticksSinceAirborne = 1000;
    int phaseTicks;
    double sprintSpeed;
    /** The snapshot changed since other players last heard of it. */
    boolean dirty;

    void tick(Vec3 pos, boolean onGround) {
        double speed = count == 0 ? 0 : pos.subtract(positions[head]).horizontalDistance();
        head = (head + 1) % SIZE;
        positions[head] = pos;
        speeds[head] = speed;
        if (count < SIZE) count++;
        ticksSinceAirborne = onGround ? ticksSinceAirborne + 1 : 0;
        phaseTicks++;
        if (grace > 0) grace--;
        else if (onGround) pushed = false;
    }

    void forgetMotion() {
        count = 0;
        ticksSinceAirborne = 1000;
        pushed = false;
    }

    /** Fastest tick lately, counting what already arrived since the last tick. */
    double recentMaxSpeed(Vec3 now) {
        double max = count == 0 ? 0 : now.subtract(positions[head]).horizontalDistance();
        for (int i = 0; i < Math.min(count - 1, WINDOW); i++) max = Math.max(max, speeds[at(i)]);
        return max;
    }

    /**
     * Ticks to average over: the window, stretched back over any silence just before it, because after a stall
     * the client's moves arrive all at once. 0 when there is not enough history.
     */
    int span() {
        if (count <= WINDOW) return 0;
        int n = WINDOW;
        while (n < count - 1 && speeds[at(n)] < 1e-4) n++;
        return n;
    }

    double averageSpeed(int span) {
        double sum = 0;
        for (int i = 0; i < span; i++) sum += speeds[at(i)];
        return sum / span;
    }

    Vec3 positionBefore(int span) {
        return positions[at(span)];
    }

    /** Blocks fallen over the last ticks. */
    double drop(int ticks) {
        return count == 0 ? 0 : positions[at(Math.min(ticks, count - 1))].y - positions[head].y;
    }

    private int at(int ticksAgo) {
        return Math.floorMod(head - ticksAgo, SIZE);
    }
}
