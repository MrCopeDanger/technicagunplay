package dev.technica.fps.client;

import com.mojang.blaze3d.platform.InputConstants;
import dev.technica.fps.FpsConfig;
import dev.technica.fps.TechnicaFps;
import dev.technica.fps.mixin.KeyMappingAccessor;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.neoforged.neoforge.client.event.RegisterKeyMappingsEvent;
import net.neoforged.neoforge.client.settings.IKeyConflictContext;
import net.neoforged.neoforge.client.settings.KeyConflictContext;
import org.lwjgl.glfw.GLFW;

import java.util.ArrayList;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Map;

/**
 * The shooter controls. While they are swapped in, a key presses the binding its action stands for, whatever key that
 * binding has, and every other binding is dead. The bindings themselves are never changed, so nothing has to be put
 * back, not even after a crash.
 */
public final class CombatKeys {
    /** Active only while swapped, and never in conflict with a normal binding. */
    private static final IKeyConflictContext CONTEXT = new IKeyConflictContext() {
        @Override public boolean isActive() { return swapped(); }
        @Override public boolean conflicts(IKeyConflictContext other) { return this == other; }
    };
    private static final String CATEGORY = "key.categories.technicafps.combat";

    /** @param target name of the binding it presses, null for our own actions. It may belong to a mod that isn't there */
    private record Action(KeyMapping key, String target) {}

    private static final List<Action> ACTIONS = new ArrayList<>();
    private static final Map<KeyMapping, Boolean> OURS = new IdentityHashMap<>();

    public static final KeyMapping TOGGLE = new KeyMapping("key.technicafps.toggle", KeyConflictContext.IN_GAME,
            InputConstants.Type.KEYSYM, GLFW.GLFW_KEY_GRAVE_ACCENT, "key.categories.technicafps");
    static final KeyMapping INTERACT, SWAP, LETHAL, TACTICAL, RELOAD;

    static {
        add("forward", GLFW.GLFW_KEY_W, "key.forward");
        add("back", GLFW.GLFW_KEY_S, "key.back");
        add("left", GLFW.GLFW_KEY_A, "key.left");
        add("right", GLFW.GLFW_KEY_D, "key.right");
        add("jump", GLFW.GLFW_KEY_SPACE, "key.jump");
        add("sprint", GLFW.GLFW_KEY_LEFT_SHIFT, "key.sprint");
        add("crouch", GLFW.GLFW_KEY_C, "key.sneak");
        add("dive", GLFW.GLFW_KEY_LEFT_CONTROL, "key.technicamove.dive");
        add("shoot", InputConstants.Type.MOUSE, GLFW.GLFW_MOUSE_BUTTON_LEFT, "key.attack");
        add("aim", InputConstants.Type.MOUSE, GLFW.GLFW_MOUSE_BUTTON_RIGHT, "key.use");
        RELOAD = add("reload", GLFW.GLFW_KEY_R, null);
        add("fire_mode", GLFW.GLFW_KEY_B, "key.ntgl.fire_select");
        add("melee", GLFW.GLFW_KEY_V, "key.ntgl.melee");
        add("alt_fire", GLFW.GLFW_KEY_LEFT_ALT, "key.ntgl.alt");
        add("ammo_type", GLFW.GLFW_KEY_N, "key.ntgl.ammo_select");
        add("inspect", GLFW.GLFW_KEY_I, "key.ntgl.inspect");
        add("attachments", GLFW.GLFW_KEY_Z, "key.ntgl.attachments");
        add("lean_left", GLFW.GLFW_KEY_Q, "key.technicamove.lean_left");
        add("lean_right", GLFW.GLFW_KEY_E, "key.technicamove.lean_right");
        INTERACT = add("interact", GLFW.GLFW_KEY_F, null);
        SWAP = add("swap", GLFW.GLFW_KEY_X, null);
        LETHAL = add("lethal", GLFW.GLFW_KEY_G, null);
        TACTICAL = add("tactical", GLFW.GLFW_KEY_H, null);
        for (int i = 1; i <= 5; i++) add("weapon_" + i, GLFW.GLFW_KEY_0 + i, "key.hotbar." + i);
        add("scoreboard", GLFW.GLFW_KEY_TAB, "key.playerlist");
    }

    private static KeyMapping add(String name, int key, String target) {
        return add(name, InputConstants.Type.KEYSYM, key, target);
    }

    private static KeyMapping add(String name, InputConstants.Type type, int key, String target) {
        KeyMapping mapping = new KeyMapping("key.technicafps." + name, CONTEXT, type, key, CATEGORY);
        ACTIONS.add(new Action(mapping, target));
        OURS.put(mapping, true);
        return mapping;
    }

    static void register(RegisterKeyMappingsEvent event) {
        event.register(TOGGLE);
        ACTIONS.forEach(a -> event.register(a.key));
    }

    /** Screens keep their normal keys, so chat and menus work as always. */
    public static boolean swapped() {
        Minecraft mc = Minecraft.getInstance();
        return ClientHud.state().active() && ClientHud.state().lockKeys() && mc != null && mc.screen == null && mc.player != null;
    }

    public static boolean isOurs(KeyMapping mapping) {
        return OURS.containsKey(mapping);
    }

    /** Everything a physical key presses right now. */
    private static List<KeyMapping> pressed(InputConstants.Key key) {
        if (key.equals(InputConstants.UNKNOWN)) return List.of();
        if (key.equals(TOGGLE.getKey())) return List.of(TOGGLE);
        List<KeyMapping> found = new ArrayList<>(1);
        boolean taken = false;
        for (Action a : ACTIONS) {
            if (!key.equals(a.key.getKey())) continue;
            taken = true;
            KeyMapping target = a.target == null ? a.key : KeyMappingAccessor.technicafps$all().get(a.target);
            if (target != null) found.add(target);
        }
        if (!taken) for (String name : FpsConfig.ALLOWED_KEYS.get()) {
            KeyMapping allowed = KeyMappingAccessor.technicafps$all().get(name);
            if (allowed != null && key.equals(allowed.getKey())) found.add(allowed);
        }
        return found;
    }

    public static boolean presses(InputConstants.Key key, KeyMapping mapping) {
        return pressed(key).contains(mapping);
    }

    public static void click(InputConstants.Key key) {
        for (KeyMapping m : pressed(key)) {
            var clicks = (KeyMappingAccessor) m;
            clicks.technicafps$setClicks(clicks.technicafps$getClicks() + 1);
        }
    }

    public static void set(InputConstants.Key key, boolean down) {
        for (KeyMapping m : pressed(key)) m.setDown(down);
    }

    /** Keyboard only, like vanilla: a mouse button held while a screen closes doesn't count as a new press. */
    public static void setAll() {
        long window = Minecraft.getInstance().getWindow().getWindow();
        for (Action a : ACTIONS) {
            InputConstants.Key key = a.key.getKey();
            if (key.getType() == InputConstants.Type.KEYSYM && !key.equals(InputConstants.UNKNOWN)
                    && InputConstants.isKeyDown(window, key.getValue())) set(key, true);
        }
    }

    /** Call after the controls were swapped in or out: a held key must not stay stuck on its old meaning. */
    static void onSwap() {
        KeyMapping.releaseAll();
        KeyMapping.resetToggleKeys();
        if (Minecraft.getInstance().screen == null) KeyMapping.setAll();
        TechnicaFps.LOG.debug("Shooter controls {}", swapped() ? "on" : "off");
    }

    private CombatKeys() {}
}
