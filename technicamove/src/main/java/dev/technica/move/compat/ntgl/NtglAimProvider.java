package dev.technica.move.compat.ntgl;

import com.nukateam.ntgl.common.foundation.init.ModSyncedDataKeys;
import com.nukateam.ntgl.common.foundation.item.interfaces.IWeapon;
import dev.technica.move.api.AimProvider;
import dev.technica.move.compat.ntgl.client.NtglLocalAim;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;

final class NtglAimProvider implements AimProvider {
    @Override
    public boolean handles(ItemStack held) {
        return held.getItem() instanceof IWeapon;
    }

    @Override
    public boolean isAiming(Player player) {
        // The server echoes AIMING back to the shooter, so a quick re-aim is overwritten by a stale value for a
        // round trip. isLocalPlayer is only true on a client, so a server never loads NtglLocalAim.
        if (player.isLocalPlayer()) return NtglLocalAim.isAiming();
        return ModSyncedDataKeys.AIMING.getValue(player);
    }
}
