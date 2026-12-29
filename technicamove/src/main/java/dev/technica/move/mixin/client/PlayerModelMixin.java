package dev.technica.move.mixin.client;

import dev.technica.move.client.MoveVisuals;
import net.minecraft.client.model.HumanoidModel;
import net.minecraft.client.model.PlayerModel;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.world.entity.LivingEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(PlayerModel.class)
abstract class PlayerModelMixin {
    /**
     * After the vanilla pose and before sleeves, trousers and jacket copy it. Gun mods that set arm angles at the end
     * of setupAnim still have the last word.
     */
    @Inject(method = "setupAnim(Lnet/minecraft/world/entity/LivingEntity;FFFFF)V",
            at = @At(value = "INVOKE", shift = At.Shift.AFTER,
                    target = "Lnet/minecraft/client/model/HumanoidModel;setupAnim(Lnet/minecraft/world/entity/LivingEntity;FFFFF)V"))
    private void technicamove$pose(LivingEntity entity, float limbSwing, float limbSwingAmount, float ageInTicks,
                                   float headYaw, float headPitch, CallbackInfo ci) {
        if (entity instanceof AbstractClientPlayer player) MoveVisuals.pose((HumanoidModel<?>) (Object) this, player, ageInTicks);
    }
}
