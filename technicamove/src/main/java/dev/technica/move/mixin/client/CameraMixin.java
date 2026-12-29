package dev.technica.move.mixin.client;

import dev.technica.move.movement.Lean;
import net.minecraft.client.Camera;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.phys.Vec3;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** The first person view follows a peek. The camera works out its own position instead of asking for the eyes. */
@Mixin(Camera.class)
abstract class CameraMixin {
    @Shadow private Vec3 position;

    @Shadow protected abstract void setPosition(Vec3 pos);

    @Inject(method = "setup", at = @At("TAIL"))
    private void technicamove$lean(BlockGetter level, Entity entity, boolean detached, boolean mirrored, float partial,
                                   CallbackInfo ci) {
        if (detached || !(entity instanceof Player player)) return;
        Vec3 offset = Lean.offset(player, partial);
        if (offset != Vec3.ZERO) setPosition(position.add(offset));
    }
}
