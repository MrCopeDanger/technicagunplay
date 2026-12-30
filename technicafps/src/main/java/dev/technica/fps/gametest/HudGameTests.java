package dev.technica.fps.gametest;

import com.mojang.authlib.GameProfile;
import dev.technica.fps.FpsConfig;
import dev.technica.fps.TechnicaFps;
import dev.technica.fps.api.FpsApi;
import dev.technica.fps.item.FpsItems;
import dev.technica.fps.server.Akimbo;
import dev.technica.fps.server.Melee;
import net.minecraft.core.component.DataComponents;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.ClickType;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.common.util.FakePlayer;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

import java.util.UUID;

/** Run with ./gradlew :technicafps:runGameTestServer. Curios isn't there, so the goggles go in the helmet slot. */
@GameTestHolder(TechnicaFps.ID)
@PrefixGameTestTemplate(false)
public final class HudGameTests {
    private static final String ARENA = "arena";

    @GameTest(template = ARENA)
    public static void gogglesTurnItOnAndOff(GameTestHelper h) {
        ServerPlayer p = player(h);
        expect(h, p, false, "without goggles");
        h.assertFalse(FpsApi.setOn(p, true), "turned on without goggles");
        wear(p, true);
        expect(h, p, true, "after putting goggles on");
        FpsApi.setOn(p, false);
        expect(h, p, false, "after switching off");
        wear(p, false);
        tick(p);
        wear(p, true);
        expect(h, p, true, "after putting them on again");
        wear(p, false);
        expect(h, p, false, "after taking goggles off");
        h.succeed();
    }

    @GameTest(template = ARENA)
    public static void grantNeedsNoGoggles(GameTestHelper h) {
        ServerPlayer p = player(h);
        FpsApi.setGranted(p, true);
        expect(h, p, true, "after a grant");
        FpsApi.setGranted(p, false);
        expect(h, p, false, "after taking it back");
        h.assertFalse(FpsApi.get(p).available(), "still available");
        h.succeed();
    }

    /** Alone in its batch: the setting counts for every player. */
    @GameTest(template = ARENA, batch = "everyone")
    public static void everyoneSetting(GameTestHelper h) {
        ServerPlayer p = player(h);
        FpsConfig.ACCESS.set(FpsConfig.Access.EVERYONE);
        try {
            expect(h, p, true, "with access for everyone");
        } finally {
            FpsConfig.ACCESS.set(FpsConfig.Access.GOGGLES);
        }
        expect(h, p, false, "after access went back to goggles");
        h.succeed();
    }

    /** A stick stands in for the gun. Alone in its batch: that counts for every player. */
    @GameTest(template = ARENA, batch = "melee")
    public static void meleeWithAnyGun(GameTestHelper h) {
        var guns = Melee.plainGun;
        Melee.plainGun = p -> p.getMainHandItem().is(Items.STICK);
        try {
            var golem = h.spawnWithNoFreeWill(EntityType.IRON_GOLEM, 2, 2, 4);
            float full = golem.getHealth(), damage = FpsConfig.MELEE_DAMAGE.get().floatValue();
            var target = golem.position();
            ServerPlayer p = attacker(h, target.add(0, 0, -2));
            Melee.swing(p);
            h.assertTrue(golem.getHealth() == full, "hit without the HUD");
            FpsApi.setGranted(p, true);
            Melee.swing(p);
            h.assertTrue(golem.getHealth() == full - damage, "no hit from 2 blocks away");
            Melee.swing(p);
            h.assertTrue(golem.getHealth() == full - damage, "no pause between hits");

            ServerPlayer far = attacker(h, target.add(0, 0, -4));
            FpsApi.setGranted(far, true);
            Melee.swing(far);
            h.assertTrue(golem.getHealth() == full - damage, "hit from 4 blocks away");

            ServerPlayer empty = attacker(h, target.add(0, 0, -2));
            FpsApi.setGranted(empty, true);
            empty.setItemInHand(InteractionHand.MAIN_HAND, ItemStack.EMPTY);
            Melee.swing(empty);
            h.assertTrue(golem.getHealth() == full - damage, "hit without a gun");

            for (int y = 2; y <= 4; y++) h.setBlock(2, y, 3, Blocks.STONE);
            ServerPlayer walled = attacker(h, target.add(0, 0, -2));
            FpsApi.setGranted(walled, true);
            Melee.swing(walled);
            h.assertTrue(golem.getHealth() == full - damage, "hit through a wall");
        } finally {
            Melee.plainGun = guns;
        }
        h.succeed();
    }

    /** Sticks stand in for pistols, and a named one is loaded. Alone in its batch: that counts for every player. */
    @GameTest(template = ARENA, batch = "akimbo")
    public static void akimbo(GameTestHelper h) {
        var guns = Akimbo.guns;
        Akimbo.guns = new Akimbo.Guns() {
            @Override public boolean pistol(ItemStack s) { return s.is(Items.STICK); }
            @Override public boolean unloaded(Player p, ItemStack s) { return !s.has(DataComponents.CUSTOM_NAME); }
            @Override public boolean both(Player p, ItemStack a, ItemStack b) { return (a.is(Items.STICK) || a.is(Items.BLAZE_ROD)) && b.is(Items.STICK); }
        };
        try {
            ServerPlayer p = player(h);
            var bag = p.getInventory();
            bag.setItem(0, gun("right"));
            bag.setItem(1, new ItemStack(Items.BOW));
            bag.offhand.set(0, gun("left"));
            tick(p);
            bag.selected = 1;
            tick(p);
            hands(h, p, "Bow", "nothing", "without the HUD a gun was moved", false);
            FpsApi.setGranted(p, true);
            tick(p);
            hands(h, p, "Bow", "nothing", "off hand gun not put away", true);
            guns(h, p, 1);
            bag.selected = 0;
            tick(p);
            hands(h, p, "right", "left", "off hand gun not taken out again", true);
            guns(h, p, 2);

            // Moved to another slot by hand: it follows.
            bag.setItem(5, bag.removeItemNoUpdate(0));
            tick(p);
            hands(h, p, "Air", "nothing", "left behind when its partner moved", true);
            bag.selected = 5;
            tick(p);
            hands(h, p, "right", "left", "not taken out in the new slot", true);

            // Dropped: both in one item.
            var dropped = p.drop(bag.removeFromSelected(true), true);
            h.assertTrue(p.getOffhandItem().isEmpty(), "left behind when its partner was dropped");
            bag.setItem(5, dropped.getItem().copy());
            dropped.discard();
            tick(p);
            hands(h, p, "right", "left", "lost by dropping", true);

            // Partner gone for good: a plain gun stays.
            ItemStack gone = bag.removeItemNoUpdate(5);
            tick(p);
            hands(h, p, "Air", "left", "lost with its partner", true);
            h.assertFalse(p.getOffhandItem().has(Akimbo.SECOND.get()), "still marked");
            bag.offhand.set(0, ItemStack.EMPTY);
            bag.setItem(5, gone);
            tick(p);
            hands(h, p, "right", "nothing", "copied", true);
            h.assertFalse(gone.has(Akimbo.PAIR.get()), "still marked as a pair");

            // By hand in the inventory. Hotbar slot 0 is menu slot 36.
            FpsApi.setGranted(p, false);
            bag.clearContent();
            bag.selected = 1;
            bag.setItem(0, new ItemStack(Items.STICK));
            var menu = p.inventoryMenu;
            menu.setCarried(gun("loaded"));
            menu.clicked(36, 0, ClickType.PICKUP, p);
            h.assertFalse(bag.getItem(0).has(Akimbo.PAIR.get()), "paired with a loaded gun");
            bag.setItem(0, new ItemStack(Items.STICK));
            menu.setCarried(new ItemStack(Items.STICK));
            menu.clicked(36, 0, ClickType.PICKUP, p);
            h.assertTrue(menu.getCarried().isEmpty(), "still on the cursor");
            guns(h, p, 1);
            menu.setCarried(new ItemStack(Items.STICK));
            menu.clicked(36, 0, ClickType.PICKUP, p);
            // They only trade places, like any two items.
            h.assertTrue(menu.getCarried().has(Akimbo.PAIR.get()) && !bag.getItem(0).has(Akimbo.PAIR.get()), "a third gun went in");
            menu.clicked(36, 0, ClickType.PICKUP, p);
            menu.setCarried(ItemStack.EMPTY);
            bag.selected = 0;
            tick(p);
            guns(h, p, 2);
            // Split while both are out.
            menu.clicked(36, 1, ClickType.PICKUP, p);
            tick(p);
            h.assertTrue(menu.getCarried().is(Items.STICK) && p.getOffhandItem().isEmpty() && bag.getItem(0).is(Items.STICK), "split went wrong");
            h.assertFalse(menu.getCarried().has(Akimbo.SECOND.get()) || bag.getItem(0).has(Akimbo.PAIR.get()), "marks left after a split");

            // A one-handed gun that is no pistol doesn't swallow one.
            bag.clearContent();
            menu.setCarried(ItemStack.EMPTY);
            FpsApi.setGranted(p, true);
            bag.setItem(0, new ItemStack(Items.BLAZE_ROD));
            bag.offhand.set(0, gun("left"));
            tick(p);
            h.assertFalse(bag.getItem(0).has(Akimbo.PAIR.get()) || p.getOffhandItem().isEmpty(), "paired with a gun that is no pistol");

            // Leaving with the pair on the cursor: the player is saved first, so the second gun stays with them.
            bag.clearContent();
            menu.setCarried(ItemStack.EMPTY);
            FpsApi.setGranted(p, true);
            bag.setItem(0, gun("right"));
            bag.offhand.set(0, gun("left"));
            tick(p);
            hands(h, p, "right", "left", "not a pair", true);
            ItemStack cursor = bag.removeItemNoUpdate(0);
            p.disconnect();
            dropped = p.drop(cursor, false);
            var pair = dropped.getItem().get(Akimbo.PAIR.get());
            h.assertTrue(p.getOffhandItem().is(Items.STICK), "second gun gone after leaving");
            h.assertTrue(pair == null || pair.second().copyOne().isEmpty(), "second gun copied by leaving");
            dropped.discard();
        } finally {
            Akimbo.guns = guns;
        }
        h.succeed();
    }

    private static ItemStack gun(String name) {
        ItemStack stack = new ItemStack(Items.STICK);
        stack.set(DataComponents.CUSTOM_NAME, Component.literal(name));
        return stack;
    }

    private static void hands(GameTestHelper h, ServerPlayer p, String main, String off, String wrong, boolean hud) {
        ItemStack o = p.getOffhandItem();
        String found = p.getMainHandItem().getHoverName().getString() + " and " + (o.isEmpty() ? "nothing" : o.getHoverName().getString());
        h.assertTrue(found.equals(main + " and " + (hud ? off : "left")), wrong + ": holds " + found);
    }

    /** Sticks in the inventory and the off hand, not counting those inside another. */
    private static void guns(GameTestHelper h, ServerPlayer p, int count) {
        h.assertTrue(p.getInventory().countItem(Items.STICK) == count, p.getInventory().countItem(Items.STICK) + " guns, not " + count);
    }

    /** Looks south, along positive z. */
    private static ServerPlayer attacker(GameTestHelper h, Vec3 at) {
        ServerPlayer p = player(h);
        p.moveTo(at.x, at.y, at.z, 0, 0);
        p.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(Items.STICK));
        return p;
    }

    private static ServerPlayer player(GameTestHelper h) {
        ServerPlayer p = new FakePlayer(h.getLevel(), new GameProfile(UUID.randomUUID(), "hudtest"));
        tick(p);
        return p;
    }

    private static void wear(ServerPlayer p, boolean on) {
        p.setItemSlot(EquipmentSlot.HEAD, on ? new ItemStack(FpsItems.HUD_GOGGLES.get()) : ItemStack.EMPTY);
    }

    private static void tick(ServerPlayer p) {
        NeoForge.EVENT_BUS.post(new PlayerTickEvent.Post(p));
    }

    private static void expect(GameTestHelper h, ServerPlayer p, boolean on, String when) {
        tick(p);
        h.assertTrue(FpsApi.get(p).active() == on, "HUD should be " + (on ? "on " : "off ") + when);
    }

    private HudGameTests() {}
}
