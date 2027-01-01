package dev.technica.fps.client;

import dev.technica.fps.api.GrenadeApi;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.world.entity.player.Inventory;

/**
 * One button throws a grenade from the hotbar: takes it out, cooks it while the button is held, throws it and goes back to the gun.
 * The same for the keyboard and a controller. Another mod may do it instead, see GrenadeApi.
 */
final class Throwing {
    /** Drawing a grenade is timed by the server, so leave it some slack. */
    private static final int SLACK = 4;

    private enum Step {NONE, DRAW, COOK, THROW}

    private static Step step = Step.NONE;
    private static boolean lethal, attacking, lethalBefore, tacticalBefore;
    private static int ticks, slot, gunSlot;

    /** The grenade in hand is only visiting: "last weapon" must not remember it. */
    static boolean busy() { return step != Step.NONE; }

    static void tick(Minecraft mc, LocalPlayer player) {
        boolean on = CombatKeys.swapped();
        boolean lethalNow = on && (CombatKeys.LETHAL.isDown() || PadControls.lethal()), tacticalNow = on && (CombatKeys.TACTICAL.isDown() || PadControls.tactical());
        boolean lethalPressed = lethalNow && !lethalBefore, tacticalPressed = tacticalNow && !tacticalBefore;
        lethalBefore = lethalNow;
        tacticalBefore = tacticalNow;
        Inventory inventory = player.getInventory();
        if (busy() && (!on || inventory.selected != slot)) {
            // Picked something else meanwhile, or a menu opened.
            attack(mc, false);
            if (inventory.selected == slot) inventory.selected = gunSlot;
            step = Step.NONE;
        }
        GunInfo.Source guns = ClientHud.guns();
        ticks++;
        switch (step) {
            case NONE -> {
                if (!lethalPressed && !tacticalPressed) return;
                if (GrenadeApi.thrower().pressed(lethalPressed)) return;
                int found = guns.grenadeSlot(player, lethalPressed);
                if (found < 0) return;
                lethal = lethalPressed;
                gunSlot = inventory.selected;
                inventory.selected = slot = found;
                ticks = 0;
                step = Step.DRAW;
            }
            case DRAW -> {
                if (ticks < guns.grenadeDrawTicks(player) + SLACK) return;
                attack(mc, true);
                ticks = 0;
                step = Step.COOK;
            }
            case COOK -> {
                if (ticks < 2 || (lethal ? lethalNow : tacticalNow)) return;
                attack(mc, false);
                // Let go early, it still finishes pulling the pin first.
                ticks = Math.min(0, ticks - guns.grenadePinTicks(player));
                step = Step.THROW;
            }
            case THROW -> {
                if (ticks >= guns.grenadeThrowTicks(player) + SLACK) cancel(inventory);
            }
        }
    }

    static void cancel(Inventory inventory) {
        attack(Minecraft.getInstance(), false);
        if (inventory.selected == slot) inventory.selected = gunSlot;
        step = Step.NONE;
    }

    private static void attack(Minecraft mc, boolean on) {
        if (attacking == on) return;
        attacking = on;
        KeyMapping key = mc.options.keyAttack;
        key.setDown(on);
        if (!on) return;
        var clicks = (dev.technica.fps.mixin.KeyMappingAccessor) key;
        clicks.technicafps$setClicks(clicks.technicafps$getClicks() + 1);
    }

    private Throwing() {}
}
