package dev.technica.fps.gametest;

import com.mojang.authlib.GameProfile;
import dev.technica.fps.FpsConfig;
import dev.technica.fps.TechnicaFps;
import dev.technica.fps.api.FpsApi;
import dev.technica.fps.item.FpsItems;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.item.ItemStack;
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
