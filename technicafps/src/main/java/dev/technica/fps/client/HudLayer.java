package dev.technica.fps.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import dev.technica.fps.FpsConfig;
import net.minecraft.Util;
import net.minecraft.client.DeltaTracker;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.LayeredDraw;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.network.chat.Component;
import net.minecraft.util.Mth;
import net.minecraft.world.item.ItemStack;

/** Draws the whole HUD from plain rectangles and text: no textures. */
final class HudLayer implements LayeredDraw.Layer {
    private static final int WHITE = 0xFFFFFFFF, DIM = 0xFFA0A0A0, RED = 0xFFE04040;
    private static final String[] WINDS = {"S", "SW", "W", "NW", "N", "NE", "E", "SE"};
    private static final int MARGIN = 10;

    private final Minecraft mc = Minecraft.getInstance();
    private int accent, panel;

    @Override
    public void render(GuiGraphics g, DeltaTracker delta) {
        LocalPlayer player = mc.player;
        if (player == null || !ClientHud.state().active() || mc.options.hideGui) return;
        accent = 0xFF000000 | Integer.parseInt(FpsConfig.ACCENT.get(), 16);
        panel = (int) (FpsConfig.PANEL_OPACITY.get() * 255) << 24 | 0x101010;
        float scale = FpsConfig.SCALE.get().floatValue();
        int w = Math.round(g.guiWidth() / scale), h = Math.round(g.guiHeight() / scale);
        float partial = delta.getGameTimeDeltaPartialTick(true);

        if (FpsConfig.LOW_HEALTH_EDGES.get()) lowHealthEdges(g, player);
        PoseStack pose = g.pose();
        pose.pushPose();
        pose.scale(scale, scale, 1);
        if (FpsConfig.COMPASS.get()) compass(g, w, player.getViewYRot(partial));
        if (FpsConfig.HEALTH.get()) health(g, player, h);
        if (FpsConfig.WEAPON.get()) weapon(g, player, w, h);
        if (FpsConfig.SLOTS.get()) slots(g, player, w, h);
        pose.popPose();

        // Around the exact centre, or the crosshair would lie about where the shot goes.
        pose.pushPose();
        pose.translate(g.guiWidth() / 2F, g.guiHeight() / 2F, 0);
        pose.scale(scale, scale, 1);
        centre(g, pose, player, partial);
        pose.popPose();
    }

    private void compass(GuiGraphics g, int w, float yaw) {
        int half = 90, mid = w / 2;
        g.fill(mid - half, 6, mid + half, 20, panel);
        for (int deg = 0; deg < 360; deg += 15) {
            float off = Mth.wrapDegrees(deg - yaw);
            if (Math.abs(off) > 80) continue;
            int x = mid + Math.round(off * half / 90);
            if (deg % 45 == 0) {
                String s = WINDS[deg / 45];
                g.drawString(mc.font, s, x - mc.font.width(s) / 2, 9, deg % 90 == 0 ? WHITE : DIM, false);
            } else {
                g.fill(x, 12, x + 1, 16, DIM);
            }
        }
        g.fill(mid, 20, mid + 1, 23, accent);
    }

    private void health(GuiGraphics g, LocalPlayer p, int h) {
        float max = p.getMaxHealth(), hp = p.getHealth(), extra = p.getAbsorptionAmount();
        if (FpsConfig.HEALTH_ONLY_WHEN_HURT.get() && hp >= max) return;
        boolean needsFood = !p.isCreative();
        int x = MARGIN, y = h - MARGIN - 26, width = 110;
        g.fill(x, y, x + width, y + 26, panel);
        g.fill(x, y, x + 2, y + 26, accent);
        boolean low = hp <= max * 0.3F;
        text(g, String.valueOf(Mth.ceil((hp + extra) * 5)), x + 7, y + 4, 1.5F, low ? RED : WHITE);
        if (p.getArmorValue() > 0) right(g, "ARMOR " + p.getArmorValue(), x + width - 5, y + 7, DIM);
        bar(g, x + 7, y + 18, width - 12, 3, hp / max, low ? RED : WHITE);
        if (extra > 0) bar(g, x + 7, y + 18, width - 12, 1, extra / max, accent);
        if (needsFood) bar(g, x + 7, y + 22, width - 12, 1, p.getFoodData().getFoodLevel() / 20F, accent);
        if (p.getAirSupply() < p.getMaxAirSupply()) {
            g.fill(x, y - 8, x + width, y - 2, panel);
            bar(g, x + 7, y - 6, width - 12, 2, Math.max(0, p.getAirSupply()) / (float) p.getMaxAirSupply(), 0xFF60B0FF);
        }
    }

    private void weapon(GuiGraphics g, LocalPlayer p, int w, int h) {
        ItemStack held = p.getMainHandItem();
        if (held.isEmpty()) return;
        GunInfo gun = ClientHud.gun;
        Font font = mc.font;
        String name = held.getHoverName().getString();
        boolean loads = gun != null && gun.maxAmmo() > 0;
        // Left of the name: above it two ammo counts can need the room. Always room for either text, so the panel keeps its size.
        Component reloading = Component.translatable("technicafps.reloading");
        int modeWidth = loads ? Math.max(font.width(reloading), font.width(gun.mode())) * 3 / 4 + 6 : 0;
        int width = Math.max(110, font.width(name) + modeWidth + 14), x = w - MARGIN - width, y = h - MARGIN - 38, end = x + width - 7;
        g.fill(x, y, x + width, y + 38, panel);
        g.fill(x + width - 2, y, x + width, y + 38, accent);
        right(g, name, end, y + 27, WHITE);
        if (loads) {
            String reserve = gun.reserve() < 0 ? "\u221E" : String.valueOf(gun.reserve());
            right(g, reserve, end, y + 12, DIM);
            int left = end - font.width(reserve) - 5;
            String ammo = String.valueOf(gun.ammo());
            text(g, ammo, left - font.width(ammo) * 2, y + 6, 2, gun.ammo() * 4 <= gun.maxAmmo() ? RED : WHITE);
            if (gun.leftAmmo() >= 0) {
                left -= font.width(ammo) * 2 + 6;
                g.fill(left + 2, y + 7, left + 3, y + 19, DIM);
                String other = String.valueOf(gun.leftAmmo());
                text(g, other, left - 2 - font.width(other) * 2, y + 6, 2, gun.leftAmmo() * 4 <= gun.leftMax() ? RED : WHITE);
            }
            Component mode = gun.reloadTime() > 0 ? reloading : gun.mode();
            text(g, mode.getString(), x + 6, y + 28, 0.75F, accent);
            bar(g, x + 6, y + 23, width - 13, 1, gun.ammo() / (float) gun.maxAmmo(), WHITE);
        } else if (held.isDamageableItem()) {
            right(g, String.valueOf(held.getMaxDamage() - held.getDamageValue()), end, y + 8, DIM);
        } else if (held.getCount() > 1) {
            String count = String.valueOf(held.getCount());
            text(g, count, end - font.width(count) * 2, y + 6, 2, WHITE);
        }
    }

    /** Filled hotbar slots, above the weapon panel. */
    private void slots(GuiGraphics g, LocalPlayer p, int w, int h) {
        int x = w - MARGIN, y = h - MARGIN - 38 - 22;
        for (int i = 8; i >= 0; i--) {
            ItemStack stack = p.getInventory().getItem(i);
            boolean selected = p.getInventory().selected == i;
            if (stack.isEmpty() && !selected) continue;
            x -= 20;
            g.fill(x, y, x + 19, y + 19, panel);
            if (selected) g.fill(x, y + 18, x + 19, y + 19, accent);
            g.renderItem(stack, x + 1, y + 1);
            g.renderItemDecorations(mc.font, stack, x + 1, y + 1);
            g.pose().pushPose();
            g.pose().translate(0, 0, 200);
            text(g, String.valueOf(i + 1), x + 1, y + 1, 0.5F, selected ? WHITE : DIM);
            g.pose().popPose();
        }
    }

    private void centre(GuiGraphics g, PoseStack pose, LocalPlayer p, float partial) {
        long now = Util.getMillis();
        GunInfo gun = ClientHud.gun;
        boolean firstPerson = mc.options.getCameraType().isFirstPerson();
        if (FpsConfig.CROSSHAIR.get() && firstPerson && (gun == null || !gun.aiming())) {
            int gap = 2 + Math.round(Mth.lerp(partial, ClientHud.lastSpread, ClientHud.spread));
            for (int i = 0; i < 4; i++) spoke(g, pose, i * 90, gap, gap + 5, 1, WHITE);
            g.fill(0, 0, 1, 1, WHITE);
        }
        if (gun != null && gun.reloadTime() > 0) {
            float done = Math.min(1, (ClientHud.reloadTicks + partial) / gun.reloadTime());
            for (int i = 0; i < 40; i++) spoke(g, pose, i * 9, 14, 16, 2, i < done * 40 ? accent : 0x60FFFFFF);
        }
        if (FpsConfig.HIT_MARKERS.get()) {
            float kill = 1 - (now - ClientHud.killTime) / (float) ClientHud.KILL_MS;
            float hit = 1 - (now - ClientHud.hitTime) / (float) ClientHud.HIT_MS;
            if (kill > 0) for (int i = 0; i < 4; i++) spoke(g, pose, 45 + i * 90, 5, 13, 2, fade(RED, kill));
            else if (hit > 0) for (int i = 0; i < 4; i++) spoke(g, pose, 45 + i * 90, 5, 10, 1, fade(WHITE, hit));
        }
        if (FpsConfig.DAMAGE_DIRECTION.get()) for (ClientHud.Hurt hurt : ClientHud.HURTS) {
            float left = 1 - (now - hurt.time) / (float) ClientHud.HURT_MS;
            if (left <= 0) continue;
            float angle = Mth.wrapDegrees(hurt.yaw - p.getViewYRot(partial));
            for (int i = -10; i <= 10; i++) spoke(g, pose, angle + i * 2, 48, 52, 2, fade(RED, left));
        }
    }

    private void lowHealthEdges(GuiGraphics g, LocalPlayer p) {
        float missing = 1 - p.getHealth() / (p.getMaxHealth() * 0.3F);
        if (missing <= 0) return;
        int color = (int) ((0.25F + 0.35F * missing) * 255) << 24 | 0x900000;
        int w = g.guiWidth(), h = g.guiHeight(), depth = h / 5;
        g.fillGradient(0, 0, w, depth, color, 0x00900000);
        g.fillGradient(0, h - depth, w, h, 0x00900000, color);
    }

    /** A bar pointing away from the centre, clockwise from straight up. */
    private static void spoke(GuiGraphics g, PoseStack pose, float degrees, int from, int to, int width, int color) {
        pose.pushPose();
        // Half a pixel off, so an odd width is the same on all four sides.
        if (width % 2 == 1) pose.translate(0.5F, 0.5F, 0);
        pose.mulPose(Axis.ZP.rotationDegrees(degrees));
        pose.translate(-width / 2F, 0, 0);
        g.fill(0, -to, width, -from, color);
        pose.popPose();
    }

    private static void bar(GuiGraphics g, int x, int y, int width, int height, float part, int color) {
        g.fill(x, y, x + width, y + height, 0x50FFFFFF);
        g.fill(x, y, x + Math.round(width * Mth.clamp(part, 0, 1)), y + height, color);
    }

    private void text(GuiGraphics g, String s, int x, int y, float scale, int color) {
        g.pose().pushPose();
        g.pose().translate(x, y, 0);
        g.pose().scale(scale, scale, 1);
        g.drawString(mc.font, s, 0, 0, color, false);
        g.pose().popPose();
    }

    private void right(GuiGraphics g, String s, int x, int y, int color) {
        g.drawString(mc.font, s, x - mc.font.width(s), y, color, false);
    }

    private static int fade(int color, float alpha) {
        return Math.max(4, (int) (alpha * 255)) << 24 | color & 0xFFFFFF;
    }
}
