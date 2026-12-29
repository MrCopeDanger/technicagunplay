package dev.technica.move.compat.ntgl.mixin;

import com.nukateam.ntgl.common.foundation.entity.ProjectileEntity;
import dev.technica.move.movement.Lean;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.Vec3;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** NTGL starts bullets above the feet, not at the eyes. A peeking player shoots from where they look. */
@Mixin(ProjectileEntity.class)
abstract class ProjectileEntityMixin {
    @Inject(method = "setupStartPosition", at = @At("TAIL"))
    private void technicamove$lean(LivingEntity shooter, CallbackInfo ci) {
        if (!(shooter instanceof Player player)) return;
        Vec3 offset = Lean.offset(player, 1);
        if (offset == Vec3.ZERO) return;
        ProjectileEntity self = (ProjectileEntity) (Object) this;
        self.setPos(self.position().add(offset));
    }
}
