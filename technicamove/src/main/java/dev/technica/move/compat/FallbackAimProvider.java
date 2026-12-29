package dev.technica.move.compat;

import dev.technica.move.TechnicaMove;
import dev.technica.move.api.AimProvider;
import dev.technica.move.api.MovementApi;
import dev.technica.move.compat.client.LocalAim;
import net.minecraft.core.registries.Registries;
import net.minecraft.tags.TagKey;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;

/** Right click held with an item in the technicamove:guns tag. */
public final class FallbackAimProvider implements AimProvider {
    public static final TagKey<Item> GUNS = TagKey.create(Registries.ITEM, TechnicaMove.id("guns"));

    @Override
    public boolean handles(ItemStack held) {
        return held.is(GUNS);
    }

    @Override
    public boolean isAiming(Player player) {
        // isLocalPlayer is only true on a client, so a dedicated server never loads LocalAim.
        if (player.isLocalPlayer()) return LocalAim.localFallbackAiming();
        return MovementApi.get(player).fallbackAiming();
    }
}
