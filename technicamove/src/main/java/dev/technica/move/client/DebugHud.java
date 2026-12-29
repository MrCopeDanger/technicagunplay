package dev.technica.move.client;

import dev.technica.move.movement.MovementState;
import net.minecraft.client.DeltaTracker;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.LayeredDraw;

import java.util.Locale;

/** Tuning readout, toggled with its own key. */
final class DebugHud implements LayeredDraw.Layer {
    static boolean visible;

    @Override
    public void render(GuiGraphics g, DeltaTracker delta) {
        Minecraft mc = Minecraft.getInstance();
        if (!visible || mc.player == null || mc.options.hideGui || mc.getDebugOverlay().showDebugScreen()) return;
        MovementState s = LocalMovement.state();
        double speed = LocalMovement.velocity().length();
        String[] lines = {
                String.format(Locale.ROOT, "speed %.4f b/t  %.0f%%", speed, 100 * speed / Math.max(1.0E-4, LocalMovement.sprintSpeed())),
                "phase " + s.phase + "  " + s.phaseTicks + "t" + (mc.player.isSprinting() ? "  sprint" : ""),
                "chain " + s.chainCount + (s.chainPrimed ? "  PRIMED" : ""),
                "window " + s.chainWindow + "t",
                "cooldown " + s.cooldown + "t",
                "next " + (s.slideBuffer > 0 ? s.jumpQueued ? "SLIDE JUMP" : "SLIDE" : s.jumpQueued ? "JUMP" : "-"),
        };
        int y = g.guiHeight() / 2 - lines.length * 5;
        for (String line : lines) {
            g.fill(4, y - 1, 8 + mc.font.width(line), y + 9, 0x80000000);
            g.drawString(mc.font, line, 6, y, 0xFFFFFFFF, false);
            y += 10;
        }
    }
}
