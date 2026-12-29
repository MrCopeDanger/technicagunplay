package dev.technica.move.config;

import dev.technica.move.movement.MovementTuning;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.ModContainer;

public final class MoveConfig {
    public static void register(IEventBus modBus, ModContainer container) {}
    /** Values in force: the server's own on the server, the synced ones on a client. */
    public static MovementTuning tuning() { return MovementTuning.DEFAULT; }
    private MoveConfig() {}
}
