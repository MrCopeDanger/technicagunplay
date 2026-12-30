package dev.technica.fps.compat;

import dev.technica.fps.item.FpsItems;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import top.theillusivec4.curios.api.CuriosApi;
import top.theillusivec4.curios.api.SlotContext;
import top.theillusivec4.curios.api.type.capability.ICurioItem;

/** Only load this class when Curios is installed. The slot itself comes from data/curios and data/technicafps/curios. */
public final class CuriosCompat {
    public static void register() {
        CuriosApi.registerCurio(FpsItems.HUD_GOGGLES.get(), new ICurioItem() {
            @Override
            public boolean canEquipFromUse(SlotContext slot, ItemStack stack) {
                return true;
            }
        });
    }

    public static boolean isWearing(Player player) {
        return CuriosApi.getCuriosInventory(player)
                .flatMap(c -> c.findFirstCurio(s -> s.is(FpsItems.HUD_GOGGLES), "head")).isPresent();
    }

    private CuriosCompat() {}
}
