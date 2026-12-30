package dev.technica.fps.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import dev.technica.fps.FpsConfig;
import dev.technica.fps.mixin.KeyMappingAccessor;
import dev.technica.fps.network.FpsNetwork;
import dev.technica.fps.server.Melee;
import net.minecraft.Util;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.util.Mth;
import net.minecraft.world.InteractionHand;
import net.neoforged.neoforge.client.event.RenderHandEvent;

/** The melee key with a gun that has no melee attack, and the swing of the gun in first person. */
final class MeleeSwing {
    private static final long SWING_MS = 350;
    private static long start = -10_000;
    private static int cooldown;
    private static boolean pushed;

    /** With the HUD on, before the game handles its keys. */
    static void tick(LocalPlayer player) {
        if (cooldown > 0) cooldown--;
        KeyMapping key = KeyMappingAccessor.technicafps$all().get("key.ntgl.melee");
        if (key == null) return;
        // The gun mod only looks at whether the key is down, so the clicks are free to take.
        boolean pressed = false;
        while (key.consumeClick()) pressed = true;
        if (!pressed || cooldown > 0 || !Melee.canUse(player)) return;
        cooldown = FpsConfig.MELEE_COOLDOWN.get();
        start = Util.getMillis();
        player.swing(InteractionHand.MAIN_HAND);
        FpsNetwork.sendMelee();
    }

    /** The gun mod draws the gun from this event and cancels it, so the pose is set before it and taken back after. */
    static void beforeHand(RenderHandEvent event) {
        float t = (Util.getMillis() - start) / (float) SWING_MS;
        if (t >= 1 || event.getHand() != InteractionHand.MAIN_HAND) return;
        float s = Mth.sin(Mth.sqrt(t) * Mth.PI); // out fast, back slowly
        PoseStack pose = event.getPoseStack();
        pose.pushPose();
        pushed = true;
        // Small enough to keep the open end of the arm off the screen.
        pose.translate(-0.3F * s, 0.02F * s, -0.12F * s);
        pose.mulPose(Axis.YP.rotationDegrees(12 * s));
        pose.mulPose(Axis.ZP.rotationDegrees(20 * s));
    }

    static void afterHand(RenderHandEvent event) {
        if (!pushed) return;
        event.getPoseStack().popPose();
        pushed = false;
    }

    private MeleeSwing() {}
}
