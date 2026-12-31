package dev.technica.fps.client;

import dev.technica.fps.FpsConfig;
import dev.technica.fps.client.Pad.Button;
import dev.technica.fps.mixin.KeyMappingAccessor;
import dev.technica.fps.network.FpsNetwork;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.Input;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.phys.HitResult;
import net.neoforged.neoforge.client.event.MovementInputUpdateEvent;

import java.util.EnumSet;
import java.util.HashSet;
import java.util.Set;
import java.util.function.BooleanSupplier;
import java.util.function.Function;

/**
 * The controller half of the shooter controls. The controller mod keeps the sticks, triggers, jump, sprint and pause.
 * The other buttons need taps, holds or several steps, and are read here. They press the same bindings the keyboard does.
 */
public final class PadControls {
    /** Ticks both sticks are held in to switch the HUD. */
    private static final int TOGGLE_TICKS = 10;
    /** Ticks X is held to interact instead of reloading. */
    private static final int INTERACT_TICKS = 5;
    /** Drawing a grenade is timed by the server, so leave it some slack. */
    private static final int DRAW_SLACK = 4;

    private enum Grenade {NONE, DRAW, COOK, THROW}

    private static Pad pad;
    /** Name of the movement phase, null while technicamove is off for the player or not installed. */
    private static Function<LocalPlayer, String> moves = p -> null;

    private static boolean active, lingering;
    private static int toggleTicks;
    private static Set<Button> down = EnumSet.noneOf(Button.class), before = EnumSet.noneOf(Button.class);
    /** Held since before the layout took over. They count once they are let go. */
    private static final Set<Button> STALE = EnumSet.noneOf(Button.class);
    private static final Set<KeyMapping> HELD = new HashSet<>();
    private static final PadStance STANCE = new PadStance();
    private static int interactTicks = -1;
    /** Another mod's use for interact. */
    private static BooleanSupplier elseThere = () -> false;
    private static Runnable elseAction = () -> {};

    private static Grenade grenade = Grenade.NONE;
    private static Button grenadeButton;
    private static int grenadeTicks, grenadeSlot, gunSlot;

    public static void setPad(Pad p) { pad = p; }
    public static void setMoves(Function<LocalPlayer, String> source) { moves = source; }

    public static void setInteract(BooleanSupplier there, Runnable action) {
        elseThere = there;
        elseAction = action;
    }

    public static boolean swapped() {
        return CombatKeys.swapped() && FpsConfig.CONTROLLER_LAYOUT.get();
    }

    /** Buttons are on the shooter layout. The sticks that switched the HUD off stay on it until they are let go. */
    public static boolean buttonsSwapped() {
        return lingering || swapped();
    }

    /** The layout is on and a controller is in use. */
    public static boolean active() { return active; }

    static boolean usingPad() {
        return pad != null && pad.down() != null;
    }

    /** The grenade in hand is only visiting: "last weapon" must not remember it. */
    static boolean throwing() { return grenade != Grenade.NONE; }

    /** Before the game handles its keys. */
    static void tick(Minecraft mc, LocalPlayer player) {
        if (pad == null) return;
        Set<Button> now = pad.down();
        toggle(mc, now);

        if (now == null || !swapped()) {
            if (active) stop();
            return;
        }
        if (!active) {
            active = true;
            STALE.addAll(now);
            down.clear();
            STANCE.reset(false);
            if (player.input.shiftKeyDown) pad.clearSneak();
        }
        STALE.retainAll(now);
        before = down;
        down = EnumSet.noneOf(Button.class);
        down.addAll(now);
        down.removeAll(STALE);

        stance(player);
        reloadOrInteract(mc, player);
        if (pressed(Button.Y) && throwing()) endGrenade(player.getInventory());
        else if (pressed(Button.Y)) click(CombatKeys.SWAP);
        // Both sticks switch the HUD, so the right one is no melee while the left one is in.
        hold(key("key.ntgl.melee"), down.contains(Button.RS) && !down.contains(Button.LS));
        hold(key("key.ntgl.fire_select"), down.contains(Button.LEFT));
        hold(key("key.playerlist"), down.contains(Button.VIEW));
        if (pressed(Button.DOWN) && !throwing()) ClientHud.cycleSlot(1);
        grenade(mc, player);
    }

    private static void toggle(Minecraft mc, Set<Button> now) {
        boolean both = now != null && mc.screen == null && now.contains(Button.LS) && now.contains(Button.RS);
        toggleTicks = both ? toggleTicks + 1 : 0;
        lingering &= now != null && (now.contains(Button.LS) || now.contains(Button.RS));
        if (toggleTicks != TOGGLE_TICKS || !ClientHud.state().available()) return;
        lingering = swapped();
        FpsNetwork.sendSwitch(!ClientHud.state().active());
    }

    private static void stance(LocalPlayer player) {
        String name = moves.apply(player);
        PadStance.Phase phase = name == null ? PadStance.Phase.NONE : PadStance.Phase.valueOf(name);
        boolean fast = name != null && (player.isSprinting() || phase != PadStance.Phase.NONE);
        boolean direct = player.getAbilities().flying || player.isPassenger() || player.isInWater() || player.onClimbable();
        STANCE.step(new PadStance.Input(down.contains(Button.B), pressed(Button.A) || pressed(Button.LS), fast,
                player.onGround(), direct, phase));
        KeyMapping dive = key("key.technicamove.dive");
        if (dive == null) return;
        if (STANCE.divePressed) click(dive);
        dive.setDown(STANCE.diveHeld);
    }

    /** After the controller mod filled in the movement, before technicamove reads it. */
    static void onInput(MovementInputUpdateEvent event) {
        if (!active || event.getEntity() != Minecraft.getInstance().player) return;
        Input input = event.getInput();
        input.shiftKeyDown = STANCE.crouch;
        if (STANCE.jump) input.jumping = true;
    }

    /** A tap reloads, a hold interacts. With nothing there to interact with, both reload. */
    private static void reloadOrInteract(Minecraft mc, LocalPlayer player) {
        if (pressed(Button.X)) {
            if (elseThere.getAsBoolean()) interactTicks = 0;
            else if (ClientHud.gun == null) click(CombatKeys.INTERACT);
            else if (mc.hitResult == null || mc.hitResult.getType() == HitResult.Type.MISS) click(CombatKeys.RELOAD);
            else interactTicks = 0;
        }
        if (interactTicks < 0) return;
        if (!down.contains(Button.X)) {
            click(CombatKeys.RELOAD);
            interactTicks = -1;
        } else if (++interactTicks > INTERACT_TICKS) {
            if (elseThere.getAsBoolean()) elseAction.run();
            else if (!ClientHud.interact(mc, player)) click(CombatKeys.RELOAD);
            interactTicks = -1;
        }
    }

    /** Takes the grenade out, cooks it while the button is held, throws it and goes back to the gun. */
    private static void grenade(Minecraft mc, LocalPlayer player) {
        Inventory inventory = player.getInventory();
        KeyMapping attack = mc.options.keyAttack;
        GunInfo.Source guns = ClientHud.guns();
        if (grenade != Grenade.NONE && inventory.selected != grenadeSlot) {
            // Picked something else meanwhile.
            hold(attack, false);
            grenade = Grenade.NONE;
        }
        grenadeTicks++;
        switch (grenade) {
            case NONE -> {
                Button button = pressed(Button.RB) ? Button.RB : pressed(Button.LB) ? Button.LB : null;
                if (button == null) return;
                int slot = guns.grenadeSlot(player, button == Button.RB);
                if (slot < 0) return;
                grenadeButton = button;
                gunSlot = inventory.selected;
                inventory.selected = grenadeSlot = slot;
                grenadeTicks = 0;
                grenade = Grenade.DRAW;
            }
            case DRAW -> {
                if (grenadeTicks < guns.grenadeDrawTicks(player) + DRAW_SLACK) return;
                hold(attack, true);
                grenadeTicks = 0;
                grenade = Grenade.COOK;
            }
            case COOK -> {
                if (grenadeTicks < 2 || down.contains(grenadeButton)) return;
                hold(attack, false);
                // Let go early, it still finishes pulling the pin first.
                grenadeTicks = Math.min(0, grenadeTicks - guns.grenadePinTicks(player));
                grenade = Grenade.THROW;
            }
            case THROW -> {
                if (grenadeTicks >= guns.grenadeThrowTicks(player) + DRAW_SLACK) endGrenade(inventory);
            }
        }
    }

    private static void endGrenade(Inventory inventory) {
        hold(Minecraft.getInstance().options.keyAttack, false);
        if (inventory.selected == grenadeSlot) inventory.selected = gunSlot;
        grenade = Grenade.NONE;
    }

    private static boolean pressed(Button button) {
        return down.contains(button) && !before.contains(button);
    }

    private static KeyMapping key(String name) {
        return KeyMappingAccessor.technicafps$all().get(name);
    }

    private static void click(KeyMapping key) {
        var clicks = (KeyMappingAccessor) key;
        clicks.technicafps$setClicks(clicks.technicafps$getClicks() + 1);
    }

    private static void hold(KeyMapping key, boolean on) {
        if (key == null || !(on ? HELD.add(key) : HELD.remove(key))) return;
        key.setDown(on);
        if (on) click(key);
    }

    /** A menu opened, the HUD went off or the player took the mouse. */
    static void stop() {
        HELD.forEach(k -> k.setDown(false));
        HELD.clear();
        KeyMapping dive = key("key.technicamove.dive");
        if (dive != null && STANCE.diveHeld) dive.setDown(false);
        LocalPlayer player = Minecraft.getInstance().player;
        if (player != null && throwing()) endGrenade(player.getInventory());
        grenade = Grenade.NONE;
        STANCE.reset(false);
        STALE.clear();
        down.clear();
        interactTicks = -1;
        active = false;
    }

    private PadControls() {}
}
