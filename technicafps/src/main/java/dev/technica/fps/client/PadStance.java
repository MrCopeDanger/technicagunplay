package dev.technica.fps.client;

/**
 * What B / Circle does. Standing it crouches. While sprinting a tap slides and a hold dives, so nothing happens until
 * it is clear which one it is. Stepped once a tick and free of Minecraft, so it can be tested.
 */
final class PadStance {
    /** The movement mod's phases. */
    enum Phase {NONE, SLIDE, AIR, DIVE, PRONE}

    /**
     * @param stand  jump or sprint went down
     * @param fast   sprinting or carrying a slide's speed
     * @param direct flying, swimming or riding: the button is plain sneak
     */
    record Input(boolean button, boolean stand, boolean fast, boolean onGround, boolean direct, Phase phase) {}

    private enum Mode {STAND, CROUCH, SLIDE, JUMP_DIVE, DIVE}

    /** Held this many ticks, a press is a hold. */
    static final int HOLD = 4;
    /** Longest wait for a move to begin before it counts as refused. */
    static final int PATIENCE = 10;

    private Mode mode = Mode.STAND;
    private boolean wasDown, started;
    /** Ticks an undecided press has lasted, -1 when there is none. */
    private int pressed = -1;
    private int ticks;

    boolean crouch, jump, divePressed, diveHeld;

    void step(Input in) {
        boolean press = in.button && !wasDown;
        wasDown = in.button;
        jump = divePressed = false;
        if (in.direct) {
            enter(Mode.STAND);
            pressed = -1;
            crouch = in.button;
            diveHeld = false;
            return;
        }
        if (in.stand && (mode == Mode.CROUCH || mode == Mode.DIVE)) enter(Mode.STAND);
        if (press) switch (mode) {
            case STAND -> {
                if (in.fast) pressed = 0;
                else enter(Mode.CROUCH);
            }
            case CROUCH, SLIDE -> enter(Mode.STAND);
            case JUMP_DIVE, DIVE -> enter(Mode.CROUCH);
        }
        if (pressed >= 0) {
            if (!in.button) enter(Mode.SLIDE);
            else if (++pressed > HOLD) enter(Mode.JUMP_DIVE);
        }

        ticks++;
        switch (mode) {
            case SLIDE -> {
                if (in.phase == Phase.SLIDE) started = true;
                else if (started) enter(Mode.STAND);
                else if (!in.onGround) ticks = 0; // queued until the landing
                else if (ticks > PATIENCE) enter(Mode.CROUCH); // too slow to slide
            }
            case JUMP_DIVE -> {
                // A dive starts in the air.
                if (!in.onGround) {
                    enter(Mode.DIVE);
                    divePressed = true;
                } else if (ticks > PATIENCE) enter(Mode.STAND);
                else jump = true;
            }
            case DIVE -> {
                if (in.phase == Phase.DIVE || in.phase == Phase.PRONE) started = true;
                else if (started || ticks > PATIENCE) enter(Mode.STAND);
            }
            default -> {}
        }
        crouch = mode == Mode.CROUCH || mode == Mode.SLIDE;
        diveHeld = mode == Mode.DIVE;
    }

    private void enter(Mode next) {
        mode = next;
        ticks = 0;
        started = false;
        pressed = -1;
    }

    /** @param held the button is down already, and that press doesn't count */
    void reset(boolean held) {
        enter(Mode.STAND);
        wasDown = held;
        crouch = jump = divePressed = diveHeld = false;
    }
}
