package dev.technica.move.client;

import dev.technica.move.TechnicaMove;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.ModContainer;
import net.neoforged.fml.common.Mod;

@Mod(value = TechnicaMove.ID, dist = Dist.CLIENT)
public final class TechnicaMoveClient {
    public TechnicaMoveClient(IEventBus modBus, ModContainer container) {}
}
