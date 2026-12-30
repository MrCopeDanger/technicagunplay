package dev.technica.fps.gametest;

import com.mojang.authlib.GameProfile;
import dev.technica.fps.FpsConfig;
import dev.technica.fps.TechnicaFps;
import dev.technica.fps.api.FpsApi;
import dev.technica.fps.item.FpsItems;
import dev.technica.fps.server.Melee;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EquipmentSlot;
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
