package dev.technica.fps.server;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import dev.technica.fps.TechnicaFps;
import net.minecraft.core.UUIDUtil;
import net.minecraft.core.component.DataComponentType;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.ClickAction;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.component.ItemContainerContents;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.ItemStackedOnOtherEvent;
import net.neoforged.neoforge.event.entity.item.ItemTossEvent;
import net.neoforged.neoforge.event.entity.living.LivingDeathEvent;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;
import net.neoforged.neoforge.registries.DeferredRegister;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import java.util.function.Supplier;

/**
 * Two pistols that share a hotbar slot. The second one is a whole item kept inside the first, so each has its own ammo
 * and attachments. While the pair is in hand the second one is out, in the off hand.
 *
 * <p>The second pistol is only ever moved, never copied: it is inside its partner or in the off hand. If the two get
 * separated some other way, the marks come off and both are plain guns again.
 */
public final class Akimbo {
    /** @param second the other pistol, empty while it is in the off hand */
    public record Pair(UUID id, ItemContainerContents second) {
        static final Codec<Pair> CODEC = RecordCodecBuilder.create(i -> i.group(
                UUIDUtil.CODEC.fieldOf("id").forGetter(Pair::id),
                ItemContainerContents.CODEC.optionalFieldOf("second", ItemContainerContents.EMPTY).forGetter(Pair::second)
        ).apply(i, Pair::new));
        static final StreamCodec<RegistryFriendlyByteBuf, Pair> STREAM_CODEC = StreamCodec.composite(
                UUIDUtil.STREAM_CODEC, Pair::id, ItemContainerContents.STREAM_CODEC, Pair::second, Pair::new);

        static Pair of(UUID id, ItemStack second) {
            return new Pair(id, ItemContainerContents.fromItems(List.of(second)));
        }

        boolean out() { return second.copyOne().isEmpty(); }
    }

    /** What a gun mod has to tell us. */
    public interface Guns {
        /** Can be half of a pair. Some bigger guns count as one-handed too. */
        boolean pistol(ItemStack stack);
        boolean unloaded(Player player, ItemStack stack);
        /** These two can be held and fired together. */
        boolean both(Player player, ItemStack main, ItemStack off);
    }

    private static final DeferredRegister.DataComponents TYPES = DeferredRegister.createDataComponents(Registries.DATA_COMPONENT_TYPE, TechnicaFps.ID);
    /** On the pistol that stays in the hotbar. */
    public static final Supplier<DataComponentType<Pair>> PAIR = TYPES.registerComponentType("pair",
            b -> b.persistent(Pair.CODEC).networkSynchronized(Pair.STREAM_CODEC));
    /** On the pistol in the off hand: the pair it belongs to. */
    public static final Supplier<DataComponentType<UUID>> SECOND = TYPES.registerComponentType("second_of",
            b -> b.persistent(UUIDUtil.CODEC).networkSynchronized(UUIDUtil.STREAM_CODEC));

    /** Null without a gun mod: then nothing here does anything. */
    public static Guns guns;

    public static void register(IEventBus modBus) {
        TYPES.register(modBus);
        NeoForge.EVENT_BUS.addListener((PlayerTickEvent.Post e) -> {
            if (e.getEntity() instanceof ServerPlayer player && guns != null) tick(player);
        });
        // Before the inventory is dropped, so the pair drops as one.
        NeoForge.EVENT_BUS.addListener(EventPriority.HIGHEST, (LivingDeathEvent e) -> {
            if (e.getEntity() instanceof ServerPlayer player) putAway(player);
        });
        NeoForge.EVENT_BUS.addListener(EventPriority.HIGHEST, Akimbo::onToss);
        NeoForge.EVENT_BUS.addListener(Akimbo::onClick);
    }

    private static void tick(ServerPlayer player) {
        if (!player.isAlive() || player.isSpectator()) return;
        // In a chest or on a workbench the pair must be whole.
        boolean inMenu = player.containerMenu != player.inventoryMenu;
        ItemStack main = player.getMainHandItem(), off = player.getOffhandItem();
        UUID id = off.get(SECOND.get());
        if (id != null && (inMenu || !waitsFor(main, id) || !guns.both(player, main, off))) putAway(player);
        separate(player);
        if (inMenu) return;
        if (ServerHud.state(player).active()) link(player);
        takeOut(player);
    }

    private static boolean waitsFor(ItemStack stack, UUID id) {
        Pair pair = stack.get(PAIR.get());
        return pair != null && pair.id.equals(id) && pair.out();
    }

    private static boolean plain(ItemStack stack) {
        return !stack.isEmpty() && !stack.has(PAIR.get()) && !stack.has(SECOND.get());
    }

    /** Everything the player carries except the off hand. */
    private static List<ItemStack> carried(Player player) {
        List<ItemStack> all = new ArrayList<>(player.getInventory().items);
        all.add(player.containerMenu.getCarried());
        // The crafting grid.
        for (int i = 1; i <= 4; i++) all.add(player.inventoryMenu.getSlot(i).getItem());
        return all;
    }

    /** From the off hand back into its partner, wherever the player has that now. */
    private static void putAway(ServerPlayer player) {
        UUID id = player.getOffhandItem().get(SECOND.get());
        if (id == null) return;
        for (ItemStack stack : carried(player)) if (waitsFor(stack, id)) {
            putInto(player, stack, id);
            return;
        }
    }

    private static void putInto(ServerPlayer player, ItemStack partner, UUID id) {
        ItemStack second = player.getOffhandItem();
        player.getInventory().offhand.set(0, ItemStack.EMPTY);
        second.remove(SECOND.get());
        partner.set(PAIR.get(), Pair.of(id, second));
    }

    private static void takeOut(ServerPlayer player) {
        ItemStack main = player.getMainHandItem();
        Pair pair = main.get(PAIR.get());
        if (pair == null || !player.getOffhandItem().isEmpty()) return;
        ItemStack second = pair.second.copyOne();
        if (second.isEmpty() || !guns.both(player, main, second)) return;
        main.set(PAIR.get(), new Pair(pair.id, ItemContainerContents.EMPTY));
        second.set(SECOND.get(), pair.id);
        player.getInventory().offhand.set(0, second);
    }

    /** Takes the marks off guns whose partner is gone. */
    private static void separate(ServerPlayer player) {
        ItemStack off = player.getOffhandItem();
        UUID id = off.get(SECOND.get());
        boolean found = false;
        for (ItemStack stack : carried(player)) {
            stack.remove(SECOND.get());
            Pair pair = stack.get(PAIR.get());
            if (pair == null || !pair.out()) continue;
            if (!found && pair.id.equals(id)) found = true;
            else stack.remove(PAIR.get());
        }
        if (!found) off.remove(SECOND.get());
        Pair pair = off.get(PAIR.get());
        if (pair != null && pair.out()) off.remove(PAIR.get());
    }

    /** A pistol the player put in the off hand joins one in the hotbar: the same kind if there is one. */
    private static void link(ServerPlayer player) {
        ItemStack off = player.getOffhandItem();
        if (!plain(off) || !guns.pistol(off)) return;
        List<ItemStack> hotbar = new ArrayList<>();
        hotbar.add(player.getMainHandItem());
        hotbar.addAll(player.getInventory().items.subList(0, 9));
        hotbar.removeIf(s -> !plain(s) || !guns.pistol(s) || !guns.both(player, s, off));
        if (hotbar.isEmpty()) return;
        ItemStack partner = hotbar.stream().filter(s -> ItemStack.isSameItem(s, off)).findFirst().orElse(hotbar.getFirst());
        UUID id = UUID.randomUUID();
        partner.set(PAIR.get(), new Pair(id, ItemContainerContents.EMPTY));
        off.set(SECOND.get(), id);
        if (partner != player.getMainHandItem()) putInto(player, partner, id);
    }

    private static void onToss(ItemTossEvent event) {
        // Someone who left was saved with the second gun already, and only then drops what was on the cursor.
        if (!(event.getPlayer() instanceof ServerPlayer player) || player.hasDisconnected()) return;
        ItemStack tossed = event.getEntity().getItem();
        tossed.remove(SECOND.get());
        UUID id = player.getOffhandItem().get(SECOND.get());
        if (id != null && waitsFor(tossed, id)) putInto(player, tossed, id);
    }

    /** Left click a pistol onto the same one: a pair. Right click a pair with nothing in hand: take one out. Both sides. */
    private static void onClick(ItemStackedOnOtherEvent event) {
        if (guns == null) return;
        ItemStack held = event.getCarriedItem(), target = event.getStackedOnItem();
        Player player = event.getPlayer();
        Slot slot = event.getSlot();
        if (!slot.mayPickup(player) || !slot.mayPlace(target)) return;
        if (event.getClickAction() == ClickAction.PRIMARY) {
            if (!plain(held) || !plain(target) || !ItemStack.isSameItem(held, target) || held.getCount() != 1 || target.getCount() != 1
                    || !guns.pistol(held) || !guns.unloaded(player, held) || !guns.unloaded(player, target)
                    || !guns.both(player, target, held)) return;
            event.getCarriedSlotAccess().set(ItemStack.EMPTY);
            target.set(PAIR.get(), Pair.of(UUID.randomUUID(), held));
        } else {
            Pair pair = target.get(PAIR.get());
            if (pair == null || !held.isEmpty()) return;
            ItemStack second = pair.second.copyOne();
            if (second.isEmpty()) {
                second = player.getOffhandItem();
                if (!pair.id.equals(second.get(SECOND.get()))) return;
                player.getInventory().offhand.set(0, ItemStack.EMPTY);
                second.remove(SECOND.get());
            }
            target.remove(PAIR.get());
            event.getCarriedSlotAccess().set(second);
        }
        // Not setChanged: some modded containers only save what is set.
        slot.set(target);
        event.setCanceled(true);
    }

    private Akimbo() {}
}
