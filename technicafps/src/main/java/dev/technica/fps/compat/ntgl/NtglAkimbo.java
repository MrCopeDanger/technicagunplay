package dev.technica.fps.compat.ntgl;

import com.nukateam.ntgl.common.data.WeaponData;
import com.nukateam.ntgl.common.data.holders.WeaponAction;
import com.nukateam.ntgl.common.data.holders.WeaponMode;
import com.nukateam.ntgl.common.util.util.WeaponModifierHelper;
import com.nukateam.ntgl.common.util.util.WeaponStateHelper;
import dev.technica.fps.TechnicaFps;
import dev.technica.fps.server.Akimbo;
import net.minecraft.core.registries.Registries;
import net.minecraft.tags.TagKey;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;

/** Both sides, and only with NTGL installed. */
public final class NtglAkimbo implements Akimbo.Guns {
    private static final TagKey<Item> PISTOLS = TagKey.create(Registries.ITEM, TechnicaFps.id("pistols"));

    @Override
    public boolean pistol(ItemStack stack) { return stack.is(PISTOLS); }

    @Override
    public boolean unloaded(Player player, ItemStack stack) {
        return WeaponStateHelper.getAmmoCount(data(player, stack)) <= 0;
    }

    @Override
    public boolean both(Player player, ItemStack main, ItemStack off) {
        return oneHandedGun(player, main) && oneHandedGun(player, off);
    }

    static boolean oneHandedGun(Player player, ItemStack stack) {
        if (!WeaponModifierHelper.isWeaponItem(stack)) return false;
        WeaponData data = data(player, stack);
        return WeaponModifierHelper.isOneHanded(data) && WeaponModifierHelper.getWeaponAction(data) == WeaponAction.SHOT;
    }

    private static WeaponData data(Player player, ItemStack stack) {
        return new WeaponData(stack, player).setWeaponMode(WeaponMode.PRIMARY);
    }
}
