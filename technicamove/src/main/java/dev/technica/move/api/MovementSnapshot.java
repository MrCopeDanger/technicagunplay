package dev.technica.move.api;

/**
 * Public, synced view of one player's movement.
 *
 * @param enabled        false when movement is switched off for this player
 * @param chainCount     slides chained so far, 0 when not chaining
 * @param fallbackAiming right click held with a technicamove:guns item; used by the fallback aim provider
 */
public record MovementSnapshot(boolean enabled, MovePhase phase, int chainCount, boolean fallbackAiming) {
    public static final MovementSnapshot IDLE = new MovementSnapshot(true, MovePhase.NONE, 0, false);

    public MovementSnapshot withPhase(MovePhase p, int chain) {
        return new MovementSnapshot(enabled, p, chain, fallbackAiming);
    }

    public MovementSnapshot withEnabled(boolean e) {
        return new MovementSnapshot(e, e ? phase : MovePhase.NONE, e ? chainCount : 0, fallbackAiming);
    }

    public MovementSnapshot withFallbackAiming(boolean a) {
        return new MovementSnapshot(enabled, phase, chainCount, a);
    }
}
