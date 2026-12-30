package dev.technica.fps.compat.ntgl.mixin;

import com.nukateam.ntgl.common.util.util.NbtUtils;
import net.minecraft.nbt.CompoundTag;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Redirect;

import java.util.Comparator;
import java.util.LinkedHashSet;
import java.util.Set;
import java.util.stream.Collectors;

/**
 * NTGL sends its lists to the client as a compound with the keys 0, 1, 2 and reads them back in whatever order the
 * compound has. Lithium and others change that order. The first ammo type and fire mode are the default ones, so a
 * client then looks for the wrong rounds.
 */
@Mixin(value = NbtUtils.class, remap = false)
abstract class NbtUtilsMixin {
    @Redirect(method = {"deserializeSet", "deserializeArray(Lnet/minecraft/nbt/CompoundTag;Ljava/util/function/Function;)Ljava/util/ArrayList;",
            "deserializeStringArrayList"}, at = @At(value = "INVOKE", target = "Lnet/minecraft/nbt/CompoundTag;getAllKeys()Ljava/util/Set;", remap = true))
    private static Set<String> technicafps$inOrder(CompoundTag tag) {
        // "2" before "10".
        return tag.getAllKeys().stream().sorted(Comparator.comparingInt(String::length).thenComparing(Comparator.naturalOrder()))
                .collect(Collectors.toCollection(LinkedHashSet::new));
    }
}
