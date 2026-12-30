package dev.technica.fps.compat.ntgl.mixin;

import com.nukateam.ntgl.common.network.ServerPlayHandler;
import net.minecraft.network.chat.Component;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.player.Player;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * NTGL's attachment screen for the gun in the off hand shows that gun's attachments but writes them to the one in the
 * main hand, so they are copied from one to the other. That screen stays closed.
 */
@Mixin(value = ServerPlayHandler.class, remap = false)
abstract class ServerPlayHandlerMixin {
    @Inject(method = "handleAttachments", at = @At("HEAD"), cancellable = true)
    private static void technicafps$mainHandOnly(Player player, InteractionHand hand, CallbackInfo ci) {
        if (hand != InteractionHand.OFF_HAND) return;
        player.displayClientMessage(Component.translatable("technicafps.pair.attachments"), true);
        ci.cancel();
    }
}
