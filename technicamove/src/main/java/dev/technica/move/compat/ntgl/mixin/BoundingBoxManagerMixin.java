package dev.technica.move.compat.ntgl.mixin;

import com.nukateam.ntgl.common.util.interfaces.IHeadshotBox;
import com.nukateam.ntgl.common.util.managers.BoundingBoxManager;
import dev.technica.move.compat.ntgl.PoseHeadshotBox;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * NTGL registers its player box in a static initialiser, and registerHeadshotBox is a putIfAbsent, so the API
 * can never replace it. Wrap the lookup for players instead.
 */
@Mixin(value = BoundingBoxManager.class, remap = false)
abstract class BoundingBoxManagerMixin {
    @Inject(method = "getHeadshotBoxes", at = @At("RETURN"), cancellable = true)
    private static <T extends Entity> void technicamove$poseBox(EntityType<T> type, CallbackInfoReturnable<IHeadshotBox<T>> cir) {
        if (type == EntityType.PLAYER && cir.getReturnValue() != null) {
            cir.setReturnValue(PoseHeadshotBox.wrap(cir.getReturnValue()));
        }
    }
}
