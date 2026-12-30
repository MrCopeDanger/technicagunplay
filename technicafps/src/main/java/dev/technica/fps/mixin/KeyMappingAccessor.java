package dev.technica.fps.mixin;

import net.minecraft.client.KeyMapping;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

import java.util.Map;

@Mixin(KeyMapping.class)
public interface KeyMappingAccessor {
    @Accessor("ALL")
    static Map<String, KeyMapping> technicafps$all() {
        throw new AssertionError();
    }

    @Accessor("clickCount")
    int technicafps$getClicks();

    @Accessor("clickCount")
    void technicafps$setClicks(int clicks);
}
