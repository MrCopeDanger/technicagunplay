package dev.technica.move.movement;

/**
 * The timer of a tac sprint: a short, faster sprint that uses up a charge. Pure. The client runs it for the local
 * player and the server runs its own for everyone, with some slack because messages do not arrive evenly.
 */
public final class TacSprint {
    /** Widest angle between the movement and the view. A forward diagonal is 45 degrees; the rest is for sticks. */
    private static final double MAX_ANGLE = Math.toRadians(50);
    /** Smallest charge that can start one, so a last bit of charge does not stutter. */
    static final double MIN_START = 0.2;
    private static final double EPS = 1e-9;

    private final int slackTicks;
    /** 1 is full. With slack it can go a little below 0, and that has to be recharged too. */
    private double charge = 1;
    private boolean active;

    /** @param slackTicks how much longer than the settings say it may last: 0 for the player's own timer */
    public TacSprint(int slackTicks) {
        this.slackTicks = slackTicks;
    }

    public boolean active() { return active; }
    public double charge() { return Math.max(0, charge); }

    public boolean start(MovementTuning t) {
        double slack = (double) slackTicks / t.tacSprintTicks() + (double) slackTicks / t.tacSprintRechargeTicks();
        if (!active && t.tacSprintEnabled() && charge >= MIN_START - slack - EPS && !empty(t)) active = true;
        return active;
    }

    /** Ends it early. The charge that is left stays. */
    public void stop() {
        active = false;
    }

    public void reset() {
        active = false;
        charge = 1;
    }

    /** One tick: uses the charge up or refills it. Returns whether this tick is still a tac sprint. */
    public boolean tick(MovementTuning t) {
        if (!t.tacSprintEnabled() || empty(t)) active = false;
        charge = active ? charge - 1.0 / t.tacSprintTicks() : Math.min(1, charge + 1.0 / t.tacSprintRechargeTicks());
        return active;
    }

    private boolean empty(MovementTuning t) {
        return charge <= EPS - (double) slackTicks / t.tacSprintTicks();
    }

    /** Mainly forward? */
    public static boolean forward(Vec2d wishDir, Vec2d facing) {
        double length = wishDir.length() * facing.length();
        return length > 1e-6 && wishDir.dot(facing) >= Math.cos(MAX_ANGLE) * length;
    }
}
