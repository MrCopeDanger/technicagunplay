package dev.technica.move.network;

import dev.technica.move.TechnicaMove;
import dev.technica.move.config.MoveConfig;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ClientPlayerNetworkEvent;

/** Drops the server's tuning when the client leaves. Never loaded on a dedicated server. */
@EventBusSubscriber(modid = TechnicaMove.ID, value = Dist.CLIENT)
final class ClientDisconnect {
    @SubscribeEvent
    static void onLogout(ClientPlayerNetworkEvent.LoggingOut event) {
        MoveConfig.setRemote(null);
    }

    private ClientDisconnect() {}
}
