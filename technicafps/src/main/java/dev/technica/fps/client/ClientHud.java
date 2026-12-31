package dev.technica.fps.client;

import dev.technica.fps.TechnicaFps;
import dev.technica.fps.api.HudState;
import dev.technica.fps.network.FpsNetwork;
import net.minecraft.Util;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.network.chat.Component;
import net.minecraft.util.Mth;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.EntityHitResult;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.client.event.InputEvent;

import java.util.ArrayList;
import java.util.List;

/** The local player's HUD: its state from the server, our own actions and the short-lived effects. */
public final class ClientHud {
    static final long HIT_MS = 250, KILL_MS = 500, HURT_MS = 1000;

    /** A hit taken, by the world yaw it came from. */
    static final class Hurt {
        final float yaw;
        long time;
        Hurt(float yaw, long time) { this.yaw = yaw; this.time = time; }
    }

    private static HudState state = HudState.NONE;
    private static GunInfo.Source guns = p -> null;
    /** The gun in hand, read once a tick. */
    static GunInfo gun;
    static int reloadTicks;
    static float spread, lastSpread;
    static long hitTime = -10_000, killTime = -10_000;
    static final List<Hurt> HURTS = new ArrayList<>();
    private static final LastWeapon LAST = new LastWeapon();

    public static HudState state() { return state; }
    static void setGuns(GunInfo.Source source) { guns = source; }
    static GunInfo.Source guns() { return guns; }

    static void onState(HudState next) {
        HudState before = state;
        state = next;
        if (before.active() != next.active() || before.lockKeys() != next.lockKeys()) CombatKeys.onSwap();
        LocalPlayer player = Minecraft.getInstance().player;
        if (before.active() == next.active() || player == null) return;
        player.displayClientMessage(next.active() && PadControls.usingPad() ? Component.translatable("technicafps.on.controller")
                : next.active() ? Component.translatable("technicafps.on", CombatKeys.TOGGLE.getTranslatedKeyMessage())
                : Component.translatable("technicafps.off"), true);
    }

    /** Left the world: the next one starts clean. */
    static void reset() {
        PadControls.stop();
        state = HudState.NONE;
        HURTS.clear();
        LAST.reset();
        gun = null;
    }

    static void onHit(boolean kill) {
        if (kill) killTime = Util.getMillis();
        else hitTime = Util.getMillis();
    }

    static void onHurt(float yaw) {
        long now = Util.getMillis();
        HURTS.removeIf(h -> now - h.time > HURT_MS);
        for (Hurt h : HURTS) if (Math.abs(Mth.wrapDegrees(h.yaw - yaw)) < 20) {
            h.time = now;
            return;
        }
        HURTS.add(new Hurt(yaw, now));
    }

    public static void onShot() {
        spread = Math.min(spread + 3, 14);
    }

    /** Before the game handles its keys. */
    static void onTickStart(ClientTickEvent.Pre event) {
        Minecraft mc = Minecraft.getInstance();
        LocalPlayer player = mc.player;
        if (player == null) return;
        PadControls.tick(mc, player);
        Throwing.tick(mc, player);
        while (CombatKeys.TOGGLE.consumeClick()) if (state.available()) FpsNetwork.sendSwitch(!state.active());
        if (!state.active()) return;

        Inventory inventory = player.getInventory();
        while (CombatKeys.SWAP.consumeClick()) {
            inventory.selected = LAST.next(inventory.selected, i -> guns.isGun(inventory.getItem(i)), i -> !inventory.getItem(i).isEmpty());
        }
        while (CombatKeys.INTERACT.consumeClick()) interact(mc, player);

        MeleeSwing.tick(player);

        GunInfo before = gun;
        try {
            gun = guns.read(player);
        } catch (RuntimeException | LinkageError e) {
            TechnicaFps.LOG.error("The gun mod changed, its guns get no ammo counter", e);
            guns = p -> null;
            gun = null;
        }
        boolean reload = false;
        while (CombatKeys.RELOAD.consumeClick()) reload = true;
        Reload.tick(player, gun, reload);
        // Guns that load one round at a time start over with each round.
        boolean sameRound = gun != null && before != null && gun.ammo() == before.ammo() && gun.leftAmmo() == before.leftAmmo();
        reloadTicks = gun != null && gun.reloadTime() > 0 && sameRound ? reloadTicks + 1 : 0;

        lastSpread = spread;
        double speed = Math.hypot(player.getX() - player.xo, player.getZ() - player.zo);
        float rest = (float) Math.min(8, speed * 18) + (player.onGround() ? 0 : 3);
        spread += (rest - spread) * 0.35F;
    }

    static void onTickEnd(ClientTickEvent.Post event) {
        LocalPlayer player = Minecraft.getInstance().player;
        if (player == null || Throwing.busy()) return;
        Inventory inventory = player.getInventory();
        LAST.held(inventory.selected, i -> guns.isGun(inventory.getItem(i)));
    }

    /** What right click does to a block or entity, without aiming or using the thing in hand first. True if it did something. */
    static boolean interact(Minecraft mc, LocalPlayer player) {
        InteractionResult result = InteractionResult.PASS;
        if (mc.hitResult instanceof EntityHitResult hit) {
            result = mc.gameMode.interactAt(player, hit.getEntity(), hit, InteractionHand.MAIN_HAND);
            if (!result.consumesAction()) result = mc.gameMode.interact(player, hit.getEntity(), InteractionHand.MAIN_HAND);
        } else if (mc.hitResult instanceof BlockHitResult hit && hit.getType() == BlockHitResult.Type.BLOCK) {
            result = mc.gameMode.useItemOn(player, InteractionHand.MAIN_HAND, hit);
        }
        if (result.shouldSwing()) player.swing(InteractionHand.MAIN_HAND);
        return result.consumesAction();
    }

    /** The wheel goes through the filled hotbar slots only. */
    static void onScroll(InputEvent.MouseScrollingEvent event) {
        if (!CombatKeys.swapped()) return;
        event.setCanceled(true);
        int step = -(int) Math.signum(event.getScrollDeltaY());
        if (step != 0) cycleSlot(step);
    }

    /** To the next filled hotbar slot. */
    static void cycleSlot(int step) {
        Inventory inventory = Minecraft.getInstance().player.getInventory();
        for (int i = 1; i < 9; i++) {
            int next = Math.floorMod(inventory.selected + step * i, 9);
            if (inventory.getItem(next).isEmpty()) continue;
            inventory.selected = next;
            return;
        }
    }

    private ClientHud() {}
}
