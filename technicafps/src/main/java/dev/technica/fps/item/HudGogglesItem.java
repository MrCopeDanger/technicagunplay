package dev.technica.fps.item;

import dev.technica.fps.TechnicaFps;
import dev.technica.fps.compat.CuriosCompat;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;

/** Goes in the Curios head slot. Only without Curios does it take the helmet slot. */
public final class HudGogglesItem extends Item {
    public HudGogglesItem(Properties properties) {
        super(properties);
    }

    @Override
    public EquipmentSlot getEquipmentSlot(ItemStack stack) {
        return TechnicaFps.CURIOS ? null : EquipmentSlot.HEAD;
    }

    public static boolean isWearing(Player player) {
        return TechnicaFps.CURIOS ? CuriosCompat.isWearing(player)
                : player.getItemBySlot(EquipmentSlot.HEAD).is(FpsItems.HUD_GOGGLES);
    }
}
