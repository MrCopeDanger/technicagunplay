package dev.technica.move.mixin;

import com.llamalad7.mixinextras.injector.ModifyReturnValue;
import dev.technica.move.MoveAttachments;
import dev.technica.move.api.MovePhase;
import dev.technica.move.movement.SprintSpeed;
import net.minecraft.world.entity.player.Player;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * Crouch is held during a slide. Without this the sneaking edge guard stops slides at ledges, and the server's replay
 * of the move disagrees with the client ("moved wrongly").
 */
@Mixin(Player.class)
abstract class PlayerMixin {
    @Inject(method = "isStayingOnGroundSurface", at = @At("HEAD"), cancellable = true)
    private void technicamove$slideOffEdges(CallbackInfoReturnable<Boolean> cir) {
        if (((Player) (Object) this).getData(MoveAttachments.SNAPSHOT).phase() != MovePhase.NONE) cir.setReturnValue(false);
    }

    /** Vanilla's speed in the air ignores the attribute, so a jump would throw a faster sprint away. */
    @ModifyReturnValue(method = "getFlyingSpeed", at = @At("RETURN"))
    private float technicamove$sprintInAir(float speed) {
        Player self = (Player) (Object) this;
        return self.isSprinting() && !self.getAbilities().flying ? speed * (float) SprintSpeed.factor(self) : speed;
    }
}
