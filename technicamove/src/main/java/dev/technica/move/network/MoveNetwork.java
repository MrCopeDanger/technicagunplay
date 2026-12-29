package dev.technica.move.network;

import dev.technica.move.api.MovePhase;
import net.neoforged.bus.api.IEventBus;

public final class MoveNetwork {
    public static void register(IEventBus modBus) {}
    /** Client only. Call when the local player's phase, chain count or fallback aiming changes. */
    public static void sendState(MovePhase phase, int chainCount, boolean fallbackAiming) {}
    private MoveNetwork() {}
}
