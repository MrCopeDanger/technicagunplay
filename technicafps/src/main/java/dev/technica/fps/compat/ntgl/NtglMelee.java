package dev.technica.fps.compat.ntgl;

import com.nukateam.ntgl.common.data.WeaponData;
import com.nukateam.ntgl.common.data.holders.WeaponAction;
import com.nukateam.ntgl.common.data.holders.WeaponMode;
import com.nukateam.ntgl.common.util.util.WeaponModifierHelper;
import dev.technica.fps.server.Melee;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;

/** Both sides, and only with NTGL installed. */
public final class NtglMelee {
    public static void init() {
        Melee.plainGun = NtglMelee::plainGun;
    }

    private static boolean plainGun(Player player) {
        ItemStack stack = player.getMainHandItem();
        if (!WeaponModifierHelper.isWeaponItem(stack)) return false;
        WeaponAction action = WeaponModifierHelper.getWeaponAction(data(stack, player, WeaponMode.PRIMARY));
        if (action == WeaponAction.MELEE || action == WeaponAction.THROW) return false;
        // A bayonet, for example, brings its own attack on the same key.
        WeaponData extra = data(stack, player, WeaponMode.ADDITIONAL);
        return !(WeaponModifierHelper.getWeaponModes(extra).containsKey(WeaponMode.ADDITIONAL) && WeaponModifierHelper.canMelee(extra));
    }

    private static WeaponData data(ItemStack stack, Player player, WeaponMode mode) {
        return new WeaponData(stack, player).setWeaponMode(mode);
    }

    private NtglMelee() {}
}
