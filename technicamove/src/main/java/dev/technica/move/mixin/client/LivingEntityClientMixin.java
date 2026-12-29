package dev.technica.move.mixin.client;

import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import com.llamalad7.mixinextras.injector.ModifyReturnValue;
import dev.technica.move.client.LocalMovement;
import dev.technica.move.client.MoveVisuals;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.world.entity.LivingEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Client players only. The class is shared with the integrated server, so everything checks the type first. */
@Mixin(LivingEntity.class)
abstract class LivingEntityClientMixin {
    /** Vanilla boosts a sprint jump towards the view. Boost it towards the movement instead. */
    @ModifyExpressionValue(method = "jumpFromGround",
            at = @At(value = "INVOKE", target = "Lnet/minecraft/world/entity/LivingEntity;getYRot()F"))
    private float technicamove$jumpWhereMoving(float yaw) {
        return (Object) this instanceof LocalPlayer player ? LocalMovement.moveYaw(player, yaw) : yaw;
    }

    /** Vanilla and gun mods stop the sprint for aiming or shooting. Not in the middle of a slide. */
    @Inject(method = "setSprinting", at = @At("HEAD"), cancellable = true)
    private void technicamove$keepSprint(boolean sprinting, CallbackInfo ci) {
        if (!sprinting && (Object) this instanceof LocalPlayer player && LocalMovement.keepsSprint(player)) ci.cancel();
    }

    /** Rendering only: the slide and dive poses replace the swim animation the low hitbox may bring. */
    @ModifyReturnValue(method = "getSwimAmount", at = @At("RETURN"))
    private float technicamove$noSwimAnimation(float amount) {
        return amount > 0 && (Object) this instanceof AbstractClientPlayer player && MoveVisuals.ownsPose(player) ? 0 : amount;
    }
}
