package dev.technica.fps.compat.controlify.mixin;

import dev.isxander.controlify.api.bind.InputBinding;
import dev.isxander.controlify.bindings.InputBindingImpl;
import dev.isxander.controlify.bindings.input.Input;
import dev.technica.fps.compat.controlify.ControlifyPad;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** Controlify asks this which button a binding is on, every tick. What the player saved is never changed. */
@Mixin(value = InputBindingImpl.class, remap = false)
public abstract class InputBindingImplMixin {
    @Inject(method = "boundInput", at = @At("RETURN"), cancellable = true)
    private void technicafps$boundInput(CallbackInfoReturnable<Input> cir) {
        Input saved = cir.getReturnValue();
        Input now = ControlifyPad.swap((InputBinding) this, saved);
        if (now != saved) cir.setReturnValue(now);
    }
}
