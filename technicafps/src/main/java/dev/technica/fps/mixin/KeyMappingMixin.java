package dev.technica.fps.mixin;

import com.mojang.blaze3d.platform.InputConstants;
import dev.technica.fps.client.CombatKeys;
import net.minecraft.client.KeyMapping;
import net.neoforged.neoforge.client.extensions.IKeyMappingExtension;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * Every key and mouse button press goes through here before a mod or the game sees it as a key binding, so this is the
 * one place to swap the controls. No event covers it: NeoForge's input events come after the bindings were pressed.
 */
@Mixin(KeyMapping.class)
public abstract class KeyMappingMixin implements IKeyMappingExtension {
    @Inject(method = "click", at = @At("HEAD"), cancellable = true)
    private static void technicafps$click(InputConstants.Key key, CallbackInfo ci) {
        if (!CombatKeys.swapped()) return;
        CombatKeys.click(key);
        ci.cancel();
    }

    @Inject(method = "set", at = @At("HEAD"), cancellable = true)
    private static void technicafps$set(InputConstants.Key key, boolean down, CallbackInfo ci) {
        if (!CombatKeys.swapped()) return;
        CombatKeys.set(key, down);
        ci.cancel();
    }

    /** Minecraft re-reads held keys when a screen closes. */
    @Inject(method = "setAll", at = @At("HEAD"), cancellable = true)
    private static void technicafps$setAll(CallbackInfo ci) {
        if (!CombatKeys.swapped()) return;
        CombatKeys.setAll();
        ci.cancel();
    }

    // Mods also compare raw input events with a binding.

    @Inject(method = "matches", at = @At("HEAD"), cancellable = true)
    private void technicafps$matches(int key, int scan, CallbackInfoReturnable<Boolean> cir) {
        if (CombatKeys.swapped()) cir.setReturnValue(CombatKeys.presses(InputConstants.getKey(key, scan), technicafps$self()));
    }

    @Inject(method = "matchesMouse", at = @At("HEAD"), cancellable = true)
    private void technicafps$matchesMouse(int button, CallbackInfoReturnable<Boolean> cir) {
        if (CombatKeys.swapped())
            cir.setReturnValue(CombatKeys.presses(InputConstants.Type.MOUSE.getOrCreate(button), technicafps$self()));
    }

    /** NeoForge's default method, with the swap added. */
    @Override
    public boolean isActiveAndMatches(InputConstants.Key key) {
        if (CombatKeys.swapped()) return CombatKeys.presses(key, technicafps$self());
        return key != InputConstants.UNKNOWN && key.equals(getKey()) && getKeyConflictContext().isActive()
                && getKeyModifier().isActive(getKeyConflictContext());
    }

    /** The shooter controls reuse keys on purpose: don't show them as conflicts in the controls screen. */
    @Inject(method = "same", at = @At("HEAD"), cancellable = true)
    private void technicafps$same(KeyMapping other, CallbackInfoReturnable<Boolean> cir) {
        if (CombatKeys.isOurs(technicafps$self()) != CombatKeys.isOurs(other)) cir.setReturnValue(false);
    }

    private KeyMapping technicafps$self() {
        return (KeyMapping) (Object) this;
    }
}
