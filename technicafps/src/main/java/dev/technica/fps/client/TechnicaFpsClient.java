package dev.technica.fps.client;

import dev.technica.fps.FpsConfig;
import dev.technica.fps.TechnicaFps;
import dev.technica.fps.compat.CuriosWorn;
import dev.technica.fps.compat.MoveCompat;
import dev.technica.fps.compat.controlify.ControlifyPad;
import dev.technica.fps.compat.ntgl.NtglGuns;
import dev.technica.fps.network.FpsNetwork;
import dev.technica.fps.server.Akimbo;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.ModContainer;
import net.neoforged.fml.ModList;
import net.neoforged.fml.common.Mod;
import net.neoforged.fml.event.lifecycle.FMLClientSetupEvent;
import net.neoforged.neoforge.client.event.ClientPlayerNetworkEvent;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.client.event.RegisterGuiLayersEvent;
import net.neoforged.neoforge.client.event.RenderGuiLayerEvent;
import net.neoforged.neoforge.client.gui.ConfigurationScreen;
import net.neoforged.neoforge.client.gui.IConfigScreenFactory;
import net.neoforged.neoforge.client.gui.VanillaGuiLayers;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.entity.player.ItemTooltipEvent;

@Mod(value = TechnicaFps.ID, dist = Dist.CLIENT)
public final class TechnicaFpsClient {
    public TechnicaFpsClient(IEventBus modBus, ModContainer container) {
        // Mods > Technica FPS > Config
        container.registerExtensionPoint(IConfigScreenFactory.class, ConfigurationScreen::new);

        modBus.addListener(CombatKeys::register);
        modBus.addListener((RegisterGuiLayersEvent e) -> e.registerAbove(VanillaGuiLayers.HOTBAR, TechnicaFps.id("hud"), new HudLayer()));
        modBus.addListener((FMLClientSetupEvent e) -> {
            if (ModList.get().isLoaded("ntgl")) e.enqueueWork(() -> ClientHud.setGuns(new NtglGuns()));
            if (ModList.get().isLoaded("controlify")) e.enqueueWork(() -> PadControls.setPad(new ControlifyPad()));
            if (TechnicaFps.CURIOS) e.enqueueWork(CuriosWorn::register);
            if (ModList.get().isLoaded("technicamove")) e.enqueueWork(MoveCompat::init);
        });

        if (ModList.get().isLoaded("ntgl")) modBus.addListener(NtglGuns::decorate);
        NeoForge.EVENT_BUS.addListener((ItemTooltipEvent e) -> {
            var guns = Akimbo.guns;
            if (guns == null) return;
            if (e.getItemStack().has(Akimbo.PAIR.get())) e.getToolTip().add(Component.translatable("technicafps.pair.split").withStyle(ChatFormatting.GRAY));
            else if (guns.pistol(e.getItemStack())) e.getToolTip().add(Component.translatable("technicafps.pair.make").withStyle(ChatFormatting.GRAY));
        });

        FpsNetwork.onState = ClientHud::onState;
        FpsNetwork.onHit = ClientHud::onHit;
        FpsNetwork.onHurt = ClientHud::onHurt;

        NeoForge.EVENT_BUS.addListener(EventPriority.HIGHEST, ClientHud::onTickStart);
        NeoForge.EVENT_BUS.addListener(ClientHud::onTickEnd);
        NeoForge.EVENT_BUS.addListener(EventPriority.HIGHEST, (ClientTickEvent.Post e) -> Reload.holdTriggers());
        NeoForge.EVENT_BUS.addListener(EventPriority.HIGH, PadControls::onInput);
        NeoForge.EVENT_BUS.addListener(EventPriority.HIGHEST, true, MeleeSwing::beforeHand);
        NeoForge.EVENT_BUS.addListener(EventPriority.LOWEST, true, MeleeSwing::afterHand);
        NeoForge.EVENT_BUS.addListener(EventPriority.HIGHEST, ClientHud::onScroll);
        NeoForge.EVENT_BUS.addListener((ClientPlayerNetworkEvent.LoggingOut e) -> ClientHud.reset());
        // First, before NTGL draws its own crosshair from the same event.
        NeoForge.EVENT_BUS.addListener(EventPriority.HIGHEST, (RenderGuiLayerEvent.Pre e) -> {
            if (!ClientHud.state().active()) return;
            // Its button hints are for the normal layout.
            if (e.getName().getNamespace().equals("controlify")) e.setCanceled(true);
            var hidden = FpsConfig.HIDDEN_LAYERS.get();
            if (hidden.contains(e.getName().toString()) || hidden.contains(e.getName().getNamespace() + ":*")) e.setCanceled(true);
        });
    }
}
