package dev.technica.fps;

import com.mojang.logging.LogUtils;
import dev.technica.fps.compat.CuriosCompat;
import dev.technica.fps.compat.ntgl.NtglAkimbo;
import dev.technica.fps.compat.ntgl.NtglMelee;
import dev.technica.fps.item.FpsItems;
import dev.technica.fps.network.FpsNetwork;
import dev.technica.fps.server.Akimbo;
import dev.technica.fps.server.HudCommand;
import dev.technica.fps.server.ServerHud;
import net.minecraft.resources.ResourceLocation;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.ModContainer;
import net.neoforged.fml.ModList;
import net.neoforged.fml.common.Mod;
import net.neoforged.fml.config.ModConfig;
import net.neoforged.fml.event.lifecycle.FMLCommonSetupEvent;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.RegisterCommandsEvent;
import org.slf4j.Logger;

/** Common entry point. Client code starts from client.TechnicaFpsClient. */
@Mod(TechnicaFps.ID)
public final class TechnicaFps {
    public static final String ID = "technicafps";
    public static final Logger LOG = LogUtils.getLogger();
    public static final boolean CURIOS = ModList.get().isLoaded("curios");

    public TechnicaFps(IEventBus modBus, ModContainer container) {
        container.registerConfig(ModConfig.Type.SERVER, FpsConfig.SERVER);
        container.registerConfig(ModConfig.Type.CLIENT, FpsConfig.CLIENT);
        FpsItems.register(modBus);
        FpsNetwork.register(modBus);
        ServerHud.register(modBus);
        Akimbo.register(modBus);
        NeoForge.EVENT_BUS.addListener((RegisterCommandsEvent e) -> HudCommand.register(e.getDispatcher()));
        if (ModList.get().isLoaded("ntgl")) modBus.addListener((FMLCommonSetupEvent e) -> e.enqueueWork(() -> {
            NtglMelee.init();
            Akimbo.guns = new NtglAkimbo();
        }));
        if (CURIOS) modBus.addListener((FMLCommonSetupEvent e) -> e.enqueueWork(CuriosCompat::register));
    }

    public static ResourceLocation id(String path) {
        return ResourceLocation.fromNamespaceAndPath(ID, path);
    }
}
