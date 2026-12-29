package dev.technica.move;

import com.mojang.logging.LogUtils;
import dev.technica.move.compat.AimProviders;
import dev.technica.move.config.MoveConfig;
import dev.technica.move.network.MoveNetwork;
import dev.technica.move.server.ServerMovement;
import net.minecraft.resources.ResourceLocation;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.ModContainer;
import net.neoforged.fml.common.Mod;
import org.slf4j.Logger;

/** Common entry point. Client code starts from client.TechnicaMoveClient. */
@Mod(TechnicaMove.ID)
public final class TechnicaMove {
    public static final String ID = "technicamove";
    public static final Logger LOG = LogUtils.getLogger();

    public TechnicaMove(IEventBus modBus, ModContainer container) {
        MoveAttachments.register(modBus);
        MoveConfig.register(modBus, container);
        MoveNetwork.register(modBus);
        AimProviders.register(modBus);
        ServerMovement.register(modBus);
    }

    public static ResourceLocation id(String path) {
        return ResourceLocation.fromNamespaceAndPath(ID, path);
    }
}
