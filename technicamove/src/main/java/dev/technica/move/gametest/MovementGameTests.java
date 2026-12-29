package dev.technica.move.gametest;

import dev.technica.move.MoveAttachments;
import dev.technica.move.TechnicaMove;
import dev.technica.move.api.MovePhase;
import dev.technica.move.api.MovementApi;
import dev.technica.move.config.MoveConfig;
import dev.technica.move.movement.MovementTuning;
import dev.technica.move.movement.PoseController;
import dev.technica.move.server.ServerMovement;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/** Run with ./gradlew :technicamove:runGameTestServer. The arena is 7x5x7 with a stone floor; its top is y 2 in test coordinates. */
@GameTestHolder(TechnicaMove.ID)
@PrefixGameTestTemplate(false)
public final class MovementGameTests {
    private static final String ARENA = "arena";

    @GameTest(template = ARENA)
    public static void hitboxPerPhase(GameTestHelper h) {
        ServerPlayer p = player(h);
        force(p, MovePhase.SLIDE);
        size(h, p, 0.9, MoveConfig.tuning().slideEyeHeight());
        p.doTick();
        size(h, p, 0.9, MoveConfig.tuning().slideEyeHeight());
        force(p, MovePhase.DIVE);
        size(h, p, 0.6, 0.4);
        force(p, MovePhase.PRONE);
        size(h, p, 0.6, 0.4);
        force(p, MovePhase.AIR);
        size(h, p, 1.8, 1.62);
        force(p, MovePhase.SLIDE);
        force(p, MovePhase.NONE);
        size(h, p, 1.8, 1.62);
        done(h, p);
    }

    @GameTest(template = ARENA)
    public static void staysLowUnderCeiling(GameTestHelper h) {
        ServerPlayer p = player(h);
        BlockPos above = new BlockPos(3, 3, 3);
        h.setBlock(above, Blocks.STONE);
        force(p, MovePhase.SLIDE);
        force(p, MovePhase.NONE);
        size(h, p, 0.6, 0.4);
        h.setBlock(above, Blocks.AIR);
        p.doTick();
        size(h, p, 1.8, 1.62);
        done(h, p);
    }

    @GameTest(template = ARENA)
    public static void tuningSurvivesTheNetwork(GameTestHelper h) {
        h.assertTrue(MoveConfig.fromArray(MoveConfig.toArray(MovementTuning.DEFAULT)).equals(MovementTuning.DEFAULT), "tuning changed");
        h.succeed();
    }

    @GameTest(template = ARENA)
    public static void disablingResets(GameTestHelper h) {
        ServerPlayer p = player(h);
        force(p, MovePhase.SLIDE);
        MovementApi.setEnabled(p, false);
        h.assertFalse(MovementApi.isEnabled(p), "still enabled");
        h.assertTrue(MovementApi.get(p).phase() == MovePhase.NONE, "phase not reset");
        size(h, p, 1.8, 1.62);
        MovementApi.setEnabled(p, true);
        h.assertTrue(MovementApi.isEnabled(p), "not enabled again");
        done(h, p);
    }

    /** The first corrected state raises the epoch, so the test finds the current one by trying. */
    private static void report(ServerPlayer p, MovePhase phase) {
        for (int epoch = 0; epoch < 8; epoch++) ServerMovement.receive(p, epoch, phase, 0, false);
    }

    @GameTest(template = ARENA)
    public static void refusesSlideFromStandstill(GameTestHelper h) {
        ServerPlayer p = player(h);
        h.runAfterDelay(30, () -> {
            report(p, MovePhase.SLIDE);
            h.assertTrue(MovementApi.get(p).phase() == MovePhase.NONE, "slide without speed accepted");
            done(h, p);
        });
    }

    @GameTest(template = ARENA)
    public static void acceptsSlideFromSprint(GameTestHelper h) {
        ServerPlayer p = player(h);
        Vec3 start = p.position();
        for (int i = 1; i <= 8; i++) {
            int step = i;
            h.runAfterDelay(30 + i, () -> p.setPos(start.add(step * 0.28, 0, 0)));
        }
        h.runAfterDelay(39, () -> {
            report(p, MovePhase.SLIDE);
            h.assertTrue(MovementApi.get(p).phase() == MovePhase.SLIDE, "slide from sprint refused");
            size(h, p, 0.9, MoveConfig.tuning().slideEyeHeight());
            done(h, p);
        });
    }

    /** Shuttles back and forth: too fast is corrected, within the cap is not. */
    @GameTest(template = ARENA)
    public static void correctsSpeedOverCap(GameTestHelper h) {
        speed(h, 0.9, MovePhase.NONE);
    }

    @GameTest(template = ARENA)
    public static void allowsSpeedAtCap(GameTestHelper h) {
        speed(h, 0.28 * MoveConfig.tuning().maxHorizontalSpeed(), MovePhase.AIR);
    }

    private static void speed(GameTestHelper h, double perTick, MovePhase expected) {
        ServerPlayer p = player(h);
        Vec3 start = p.position();
        h.runAfterDelay(30, () -> force(p, MovePhase.AIR));
        for (int i = 0; i < 25; i++) {
            Vec3 to = start.add(i % 2 == 0 ? perTick : 0, 0, 0);
            h.runAfterDelay(31 + i, () -> p.setPos(to));
        }
        h.runAfterDelay(57, () -> {
            h.assertTrue(MovementApi.get(p).phase() == expected, "phase is " + MovementApi.get(p).phase());
            done(h, p);
        });
    }

    @SuppressWarnings("removal")
    private static ServerPlayer player(GameTestHelper h) {
        ServerPlayer p = h.makeMockServerPlayerInLevel();
        p.setGameMode(GameType.SURVIVAL);
        p.moveTo(h.absoluteVec(new Vec3(3.5, 2, 3.5)));
        p.setOnGround(true);
        return p;
    }

    private static void force(ServerPlayer p, MovePhase phase) {
        p.setData(MoveAttachments.SNAPSHOT, MovementApi.get(p).withPhase(phase, 0));
        PoseController.apply(p);
    }

    private static void size(GameTestHelper h, ServerPlayer p, double height, double eyes) {
        double box = p.getBoundingBox().getYsize();
        h.assertTrue(Math.abs(box - height) < 0.001 && Math.abs(p.getEyeHeight() - eyes) < 0.001,
                MovementApi.get(p).phase() + ": height " + box + " eyes " + p.getEyeHeight() + ", expected " + height + " and " + eyes);
    }

    private static void done(GameTestHelper h, ServerPlayer p) {
        p.server.getPlayerList().remove(p);
        h.succeed();
    }

    private MovementGameTests() {}
}
