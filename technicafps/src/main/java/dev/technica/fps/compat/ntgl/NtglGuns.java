package dev.technica.fps.compat.ntgl;

import com.nukateam.ntgl.client.util.handler.AimingHandler;
import com.nukateam.ntgl.client.util.handler.ClientReloadHandler;
import com.nukateam.ntgl.common.foundation.item.interfaces.IWeapon;
import dev.technica.fps.server.Akimbo;
import net.minecraft.core.registries.BuiltInRegistries;
import net.neoforged.neoforge.client.event.RegisterItemDecorationsEvent;
import com.nukateam.ntgl.common.data.WeaponData;
import com.nukateam.ntgl.common.data.holders.AmmoHolder;
import com.nukateam.ntgl.common.data.holders.WeaponAction;
import com.nukateam.ntgl.common.data.holders.WeaponMode;
import net.minecraft.world.InteractionHand;
import com.nukateam.ntgl.common.event.GunFireEvent;
import com.nukateam.ntgl.common.foundation.init.ModSyncedDataKeys;
import com.nukateam.ntgl.common.foundation.item.StunGrenadeItem;
import com.nukateam.ntgl.common.foundation.item.interfaces.IThrowable;
import com.nukateam.ntgl.common.util.util.InventoryUtil;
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
        int ammo = WeaponStateHelper.getAmmoCount(data);
        int reserve = max > 0 ? reserve(player, data) : 0;
        // NTGL leaves the other gun alone unless both are one-handed.
        ItemStack other = player.getOffhandItem();
        WeaponData left = NtglAkimbo.oneHandedGun(player, stack) && NtglAkimbo.oneHandedGun(player, other) ? new WeaponData(other, player) : null;
        int leftAmmo = left == null ? -1 : WeaponStateHelper.getAmmoCount(left), leftMax = left == null ? -1 : WeaponModifierHelper.getMaxAmmo(left);
        int leftReserve = left == null ? 0 : reserve(player, left);
        boolean reloading = ModSyncedDataKeys.RELOADING_RIGHT.getValue(player), reloadingLeft = left != null && ModSyncedDataKeys.RELOADING_LEFT.getValue(player);
        var mode = WeaponStateHelper.getFireMode(data);
        return new GunInfo(ammo, max, reserve == 0 ? leftReserve : reserve, leftAmmo, leftMax,
                canReload(data, ammo, max, reserve), left != null && canReload(left, leftAmmo, leftMax, leftReserve),
                WeaponModifierHelper.getWeaponAction(data) == WeaponAction.SHOT,
                mode == null ? Component.empty() : mode.getDisplayName(),
                reloading || reloadingLeft ? Math.max(1, WeaponModifierHelper.getReloadTime(reloading ? data : left)) : 0,
                AimingHandler.get().isZooming());
    }

    @Override
    public boolean isGun(ItemStack stack) {
        return WeaponModifierHelper.isWeaponItem(stack) && !(stack.getItem() instanceof IThrowable);
    }

    private static boolean canReload(WeaponData data, int ammo, int max, int reserve) {
        return ammo < max && reserve != 0 && !WeaponStateHelper.isAmmoIgnored(data);
    }

    /** Rounds the player has for a gun, -1 when unlimited. Like NTGL, an empty gun may change to another type when its own has run out. */
    private static int reserve(LocalPlayer player, WeaponData data) {
        if (player.isCreative() || WeaponStateHelper.isAmmoIgnored(data)) return -1;
        int count = count(player, WeaponStateHelper.getCurrentAmmo(data));
        if (count > 0 || WeaponStateHelper.getAmmoCount(data) > 0) return count;
        for (AmmoHolder other : WeaponModifierHelper.getAmmoItems(data)) {
            count = count(player, other);
            if (count > 0) return count;
        }
        return 0;
    }

    private static int count(LocalPlayer player, AmmoHolder ammo) {
        if (ammo == null) return 0;
        int count = 0;
        var inventory = player.getInventory();
        for (int i = 0; i < inventory.getContainerSize(); i++) {
            ItemStack stack = inventory.getItem(i);
            if (ammo.isAcceptable(stack)) count += stack.getCount() * ammo.getValue(stack);
        }
        if (count > 0) return count;
        // NTGL also loads from a worn backpack, and only tells us about one stack in it.
        ItemStack stack = InventoryUtil.findPlayerAmmo(player, ammo).stack();
        return stack.isEmpty() ? 0 : stack.getCount() * ammo.getValue(stack);
    }

    @Override
    public void reload(LocalPlayer player, boolean other) {
        // NTGL's own order is the gun in hand first.
        if (other) ClientReloadHandler.get().setReloading(new WeaponData(player.getOffhandItem(), player).setWeaponMode(WeaponMode.PRIMARY), true, InteractionHand.OFF_HAND);
        else ClientReloadHandler.get().startReloading(WeaponMode.PRIMARY);
    }

    /** A "2" on the icon of a pair, like a stack has. */
    public static void decorate(RegisterItemDecorationsEvent event) {
        for (var item : BuiltInRegistries.ITEM) if (item instanceof IWeapon) event.register(item, (g, font, stack, x, y) -> {
            if (!stack.has(Akimbo.PAIR.get())) return false;
            g.pose().pushPose();
            g.pose().translate(0, 0, 200);
            g.drawString(font, "2", x + 17 - font.width("2"), y + 9, 0xFFFFFFFF, true);
            g.pose().popPose();
            return true;
        });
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
