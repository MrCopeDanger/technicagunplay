package dev.technica.fps.compat.ntgl;

import com.nukateam.ntgl.client.util.handler.AimingHandler;
import com.nukateam.ntgl.common.data.WeaponData;
import com.nukateam.ntgl.common.data.holders.WeaponMode;
import com.nukateam.ntgl.common.event.GunFireEvent;
import com.nukateam.ntgl.common.foundation.init.ModSyncedDataKeys;
import com.nukateam.ntgl.common.foundation.item.StunGrenadeItem;
import com.nukateam.ntgl.common.foundation.item.interfaces.IThrowable;
import com.nukateam.ntgl.common.util.util.WeaponModifierHelper;
import com.nukateam.ntgl.common.util.util.WeaponStateHelper;
import dev.technica.fps.client.ClientHud;
import dev.technica.fps.client.GunInfo;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.common.NeoForge;

/** Client only, and only with NTGL installed. */
public final class NtglGuns implements GunInfo.Source {
    public NtglGuns() {
        NeoForge.EVENT_BUS.addListener((GunFireEvent.Post e) -> {
            if (e.getEntity() instanceof LocalPlayer) ClientHud.onShot();
        });
    }

    @Override
    public GunInfo read(LocalPlayer player) {
        ItemStack stack = player.getMainHandItem();
        if (!WeaponModifierHelper.isWeaponItem(stack)) return null;
        WeaponData data = new WeaponData(stack, player);
        int max = WeaponModifierHelper.getMaxAmmo(data);
        boolean unlimited = player.isCreative() || WeaponStateHelper.isAmmoIgnored(data);
        int reserve = 0;
        var holder = max > 0 ? WeaponStateHelper.getCurrentAmmo(data) : null;
        if (holder != null && !unlimited) {
            var inventory = player.getInventory();
            for (int i = 0; i < inventory.getContainerSize(); i++) {
                ItemStack s = inventory.getItem(i);
                if (holder.isAcceptable(s)) reserve += s.getCount() * holder.getValue(s);
            }
        }
        var mode = WeaponStateHelper.getFireMode(data);
        return new GunInfo(WeaponStateHelper.getAmmoCount(data), max, unlimited ? -1 : reserve,
                mode == null ? Component.empty() : mode.getDisplayName(),
                ModSyncedDataKeys.RELOADING_RIGHT.getValue(player) ? Math.max(1, WeaponModifierHelper.getReloadTime(data)) : 0,
                AimingHandler.get().isZooming());
    }

    private static WeaponData grenade(ItemStack stack, LocalPlayer player) {
        return new WeaponData(stack, player).setWeaponMode(WeaponMode.PRIMARY);
    }

    @Override
    public int grenadeSlot(LocalPlayer player, boolean lethal) {
        for (int i = 0; i < 9; i++) {
            ItemStack stack = player.getInventory().getItem(i);
            if (stack.getItem() instanceof IThrowable && WeaponModifierHelper.isThrowable(grenade(stack, player))
                    && stack.getItem() instanceof StunGrenadeItem != lethal) return i;
        }
        return -1;
    }

    @Override
    public int grenadeDrawTicks(LocalPlayer player) {
        return WeaponModifierHelper.getEquipTime(grenade(player.getMainHandItem(), player));
    }

    @Override
    public int grenadePinTicks(LocalPlayer player) {
        return WeaponModifierHelper.isThrowable(grenade(player.getMainHandItem(), player))
                ? WeaponModifierHelper.getPrepareTime(grenade(player.getMainHandItem(), player)) : 0;
    }

    /** 0 once the last one has left the hand. */
    @Override
    public int grenadeThrowTicks(LocalPlayer player) {
        return WeaponModifierHelper.isThrowable(grenade(player.getMainHandItem(), player))
                ? WeaponModifierHelper.getThrowTime(grenade(player.getMainHandItem(), player)) : 0;
    }
}
