package dev.technica.move.mixin.client;

import com.llamalad7.mixinextras.injector.ModifyReturnValue;
import dev.technica.move.client.MoveVisuals;
import net.minecraft.client.model.PlayerModel;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.LivingEntityRenderer;
import net.minecraft.client.renderer.entity.player.PlayerRenderer;
import net.minecraft.world.phys.Vec3;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** A slide uses the crouching pose for its hitbox. It must not also look like sneaking. */
@Mixin(PlayerRenderer.class)
abstract class PlayerRendererMixin extends LivingEntityRenderer<AbstractClientPlayer, PlayerModel<AbstractClientPlayer>> {
    private PlayerRendererMixin(EntityRendererProvider.Context context) {
        super(context, null, 0);
    }

    @Inject(method = "setModelProperties", at = @At("TAIL"))
    private void technicamove$noSneakModel(AbstractClientPlayer player, CallbackInfo ci) {
        if (MoveVisuals.ownsPose(player)) getModel().crouching = false;
    }

    /** Vanilla draws sneaking players two pixels lower. */
    @ModifyReturnValue(method = "getRenderOffset(Lnet/minecraft/client/player/AbstractClientPlayer;F)Lnet/minecraft/world/phys/Vec3;", at = @At("RETURN"))
    private Vec3 technicamove$noSneakOffset(Vec3 offset, AbstractClientPlayer player) {
        return MoveVisuals.ownsPose(player) ? Vec3.ZERO : offset;
    }
}
