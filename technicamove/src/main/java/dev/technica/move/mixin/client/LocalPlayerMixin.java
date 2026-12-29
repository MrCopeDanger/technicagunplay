package dev.technica.move.mixin.client;

import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import com.llamalad7.mixinextras.injector.ModifyReturnValue;
import dev.technica.move.client.LocalMovement;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.Input;
import net.minecraft.client.player.LocalPlayer;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(LocalPlayer.class)
abstract class LocalPlayerMixin {
    @Shadow public Input input;
    @Shadow @Final protected Minecraft minecraft;

    /** The input has just become impulses; jumping and travel follow. */
    @Inject(method = "serverAiStep", at = @At("TAIL"))
    private void technicamove$step(CallbackInfo ci) {
        LocalMovement.step((LocalPlayer) (Object) this);
    }

    /** Crouch held during our moves is not sneaking: no pose, slowdown or edge stop, here or on the server. */
    @ModifyReturnValue(method = "isShiftKeyDown", at = @At("RETURN"))
    private boolean technicamove$noSneak(boolean sneaking) {
        return sneaking && !LocalMovement.suppressesSneak((LocalPlayer) (Object) this);
    }

    /** The low hitbox must not count as crawling either. */
    @ModifyReturnValue(method = "isMovingSlowly", at = @At("RETURN"))
    private boolean technicamove$noCrawl(boolean slow) {
        return slow && !LocalMovement.suppressesSneak((LocalPlayer) (Object) this);
    }

    /** With the sprint key down, sprint starts in any direction. Double tapping stays forward only. */
    @ModifyReturnValue(method = "hasEnoughImpulseToStartSprinting", at = @At("RETURN"))
    private boolean technicamove$startAnyDirection(boolean enough) {
        return enough || minecraft.options.keySprint.isDown() && technicamove$impulse() >= 0.8
                && LocalMovement.omniSprint((LocalPlayer) (Object) this);
    }

    /** Vanilla stops the sprint when there is no forward impulse. Any impulse will do. */
    @ModifyExpressionValue(method = "aiStep",
            at = @At(value = "INVOKE", target = "Lnet/minecraft/client/player/Input;hasForwardImpulse()Z"))
    private boolean technicamove$keepAnyDirection(boolean moving) {
        return moving || technicamove$impulse() > 1.0E-5 && LocalMovement.omniSprint((LocalPlayer) (Object) this);
    }

    private double technicamove$impulse() {
        return Math.hypot(input.leftImpulse, input.forwardImpulse);
    }
}
