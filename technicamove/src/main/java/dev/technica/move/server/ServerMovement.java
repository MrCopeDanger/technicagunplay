package dev.technica.move.server;

import net.minecraft.server.level.ServerPlayer;
import net.neoforged.bus.api.IEventBus;

public final class ServerMovement {
    public static void register(IEventBus modBus) {}
    public static void setEnabled(ServerPlayer player, boolean enabled) {}
    private ServerMovement() {}
}
