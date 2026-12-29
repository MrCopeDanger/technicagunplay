package dev.technica.move.api;

/**
 * Public, synced view of one player's movement.
 *
 * @param enabled        false when movement is switched off for this player
 * @param chainCount     slides chained so far, 0 when not chaining
 * @param fallbackAiming right click held with a technicamove:guns item; used by the fallback aim provider
 * @param lean           peeking: -1 left, 1 right, 0 not at all
 */
public record MovementSnapshot(boolean enabled, MovePhase phase, int chainCount, boolean fallbackAiming, int lean) {
    public static final MovementSnapshot IDLE = new MovementSnapshot(true, MovePhase.NONE, 0, false, 0);

    public MovementSnapshot withPhase(MovePhase p, int chain) {
        return new MovementSnapshot(enabled, p, chain, fallbackAiming, p == MovePhase.NONE ? lean : 0);
    }

    public MovementSnapshot withEnabled(boolean e) {
        return new MovementSnapshot(e, e ? phase : MovePhase.NONE, e ? chainCount : 0, fallbackAiming, e ? lean : 0);
    }

    public MovementSnapshot withFallbackAiming(boolean a) {
        return new MovementSnapshot(enabled, phase, chainCount, a, lean);
    }

    /** Only possible outside slides and dives. */
    public MovementSnapshot withLean(int l) {
        return new MovementSnapshot(enabled, phase, chainCount, fallbackAiming,
                enabled && phase == MovePhase.NONE ? Integer.signum(l) : 0);
    }
}
