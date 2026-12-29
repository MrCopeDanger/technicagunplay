package dev.technica.move.client;

import com.mojang.blaze3d.platform.InputConstants;
import dev.technica.move.TechnicaMove;
import dev.technica.move.api.MovementApi;
import dev.technica.move.network.MoveNetwork;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.ModContainer;
import net.neoforged.fml.common.Mod;
import net.neoforged.neoforge.client.event.ClientTickEvent;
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

    /** Vanilla's drop and inventory keys by default. While aiming they peek instead, see peekKeys. */
    public static final KeyMapping LEAN_LEFT = new KeyMapping("key.technicamove.lean_left",
            KeyConflictContext.IN_GAME, InputConstants.Type.KEYSYM, GLFW.GLFW_KEY_Q, CATEGORY);
    public static final KeyMapping LEAN_RIGHT = new KeyMapping("key.technicamove.lean_right",
            KeyConflictContext.IN_GAME, InputConstants.Type.KEYSYM, GLFW.GLFW_KEY_E, CATEGORY);

    static int leanInput() {
        return (LEAN_RIGHT.isDown() ? 1 : 0) - (LEAN_LEFT.isDown() ? 1 : 0);
    }

    /** Before vanilla handles its keys: aiming and pressing Q must not throw the gun away, nor E open the inventory. */
    private static void peekKeys(ClientTickEvent.Pre event) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.player == null || mc.screen != null || !MovementApi.isEnabled(mc.player) || !MovementApi.isAiming(mc.player)) return;
        for (KeyMapping vanilla : new KeyMapping[]{mc.options.keyDrop, mc.options.keyInventory}) {
            if (!vanilla.same(LEAN_LEFT) && !vanilla.same(LEAN_RIGHT)) continue;
            while (vanilla.consumeClick()) {}
        }
    }

    public TechnicaMoveClient(IEventBus modBus, ModContainer container) {
        modBus.addListener((RegisterKeyMappingsEvent e) -> {
            e.register(DIVE);
            e.register(DEBUG_HUD);
            e.register(LEAN_LEFT);
            e.register(LEAN_RIGHT);
        });
        modBus.addListener((RegisterGuiLayersEvent e) -> e.registerAboveAll(TechnicaMove.id("debug_hud"), new DebugHud()));

        MoveNetwork.setCorrectionListener(LocalMovement::onCorrection);

        NeoForge.EVENT_BUS.addListener(TechnicaMoveClient::peekKeys);
        // Last, so input changes by other mods are already in.
        NeoForge.EVENT_BUS.addListener(EventPriority.LOWEST, LocalMovement::onInput);
        NeoForge.EVENT_BUS.addListener(LocalMovement::onKey);
        // Even when a gun mod takes the click for itself.
        NeoForge.EVENT_BUS.addListener(EventPriority.HIGHEST, true, LocalMovement::onMouse);
        NeoForge.EVENT_BUS.addListener(LocalMovement::onPlayerTickEnd);
        NeoForge.EVENT_BUS.addListener(MoveVisuals::onClientTick);
        NeoForge.EVENT_BUS.addListener(MoveVisuals::onFov);
        // Last: NTGL sets the roll while a gun is held instead of adding to it.
        NeoForge.EVENT_BUS.addListener(EventPriority.LOWEST, MoveVisuals::onCamera);
    }
}
