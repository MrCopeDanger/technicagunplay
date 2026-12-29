package dev.technica.move.client;

import com.mojang.blaze3d.platform.InputConstants;
import dev.technica.move.TechnicaMove;
import dev.technica.move.network.MoveNetwork;
import net.minecraft.client.KeyMapping;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.ModContainer;
import net.neoforged.fml.common.Mod;
import net.neoforged.neoforge.client.event.RegisterGuiLayersEvent;
import net.neoforged.neoforge.client.event.RegisterKeyMappingsEvent;
import net.neoforged.neoforge.client.settings.KeyConflictContext;
import net.neoforged.neoforge.common.NeoForge;
import org.lwjgl.glfw.GLFW;

@Mod(value = TechnicaMove.ID, dist = Dist.CLIENT)
public final class TechnicaMoveClient {
    private static final String CATEGORY = "key.categories.technicamove";

    /** Ordinary bindings, so Controlify lists them on its own. */
    public static final KeyMapping DIVE = new KeyMapping("key.technicamove.dive",
            KeyConflictContext.IN_GAME, InputConstants.Type.KEYSYM, GLFW.GLFW_KEY_C, CATEGORY);
    public static final KeyMapping DEBUG_HUD = new KeyMapping("key.technicamove.debug_hud",
            KeyConflictContext.IN_GAME, InputConstants.Type.KEYSYM, GLFW.GLFW_KEY_F6, CATEGORY);

    public TechnicaMoveClient(IEventBus modBus, ModContainer container) {
        modBus.addListener((RegisterKeyMappingsEvent e) -> {
            e.register(DIVE);
            e.register(DEBUG_HUD);
        });
        modBus.addListener((RegisterGuiLayersEvent e) -> e.registerAboveAll(TechnicaMove.id("debug_hud"), new DebugHud()));

        MoveNetwork.setCorrectionListener(LocalMovement::onCorrection);

        // Last, so input changes by other mods are already in.
        NeoForge.EVENT_BUS.addListener(EventPriority.LOWEST, LocalMovement::onInput);
        NeoForge.EVENT_BUS.addListener(LocalMovement::onPlayerTickEnd);
        NeoForge.EVENT_BUS.addListener(MoveVisuals::onClientTick);
        NeoForge.EVENT_BUS.addListener(MoveVisuals::onFov);
        NeoForge.EVENT_BUS.addListener(MoveVisuals::onCamera);
    }
}
