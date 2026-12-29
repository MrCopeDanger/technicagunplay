package dev.technica.move.mixin;

import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import com.llamalad7.mixinextras.injector.ModifyReturnValue;
import dev.technica.move.movement.Lean;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.Vec3;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

/** A peeking player's eyes are beside the body, for everything that looks or aims from them. */
@Mixin(Entity.class)
abstract class EntityMixin {
    @ModifyReturnValue(method = "getEyePosition()Lnet/minecraft/world/phys/Vec3;", at = @At("RETURN"))
    private Vec3 technicamove$lean(Vec3 eyes) {
        return (Object) this instanceof Player player ? eyes.add(Lean.offset(player, 1)) : eyes;
    }

    @ModifyReturnValue(method = "getEyePosition(F)Lnet/minecraft/world/phys/Vec3;", at = @At("RETURN"))
    private Vec3 technicamove$lean(Vec3 eyes, float partial) {
        return (Object) this instanceof Player player ? eyes.add(Lean.offset(player, partial)) : eyes;
    }

    /** The suffocation check is wider than the room a peek leaves to the wall, so it stays with the body. */
    @ModifyExpressionValue(method = "isInWall", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/world/entity/Entity;getEyePosition()Lnet/minecraft/world/phys/Vec3;"))
    private Vec3 technicamove$bodyInWall(Vec3 eyes) {
        return (Object) this instanceof Player player ? eyes.subtract(Lean.offset(player, 1)) : eyes;
    }
}
