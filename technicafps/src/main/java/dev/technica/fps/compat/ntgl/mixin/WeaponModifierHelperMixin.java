package dev.technica.fps.compat.ntgl.mixin;

import com.nukateam.ntgl.common.data.WeaponData;
import com.nukateam.ntgl.common.util.util.WeaponModifierHelper;
import com.nukateam.ntgl.common.util.util.WeaponStateHelper;
import dev.technica.fps.FpsConfig;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** Create: Gunsmithing's revolver belt loads its 12 rounds one a second. More rounds a step, so the animation still fits. */
@Mixin(value = WeaponModifierHelper.class, remap = false)
abstract class WeaponModifierHelperMixin {
    @Inject(method = "getReloadAmount", at = @At("RETURN"), cancellable = true)
    private static void technicafps$belt(WeaponData data, CallbackInfoReturnable<Integer> cir) {
        if (data.weapon != null && WeaponStateHelper.getAttachments(data.weapon).getCompound("cgs:chamber").getString("id").equals("cgs:round_belt"))
            cir.setReturnValue(Math.max(cir.getReturnValue(), FpsConfig.BELT_ROUNDS.get()));
    }
}
