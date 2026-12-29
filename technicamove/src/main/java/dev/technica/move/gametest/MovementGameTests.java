package dev.technica.move.gametest;

import dev.technica.move.MoveAttachments;
import dev.technica.move.TechnicaMove;
import dev.technica.move.api.MovePhase;
import dev.technica.move.api.MovementApi;
import dev.technica.move.config.MoveConfig;
import dev.technica.move.movement.Lean;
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
import net.neoforged.neoforge.event.tick.PlayerTickEvent;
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

    /** Holding dive keeps a player prone for as long as they like; the server must not call that stuck. */
    @GameTest(template = ARENA, timeoutTicks = 200)
    public static void longProneIsAllowed(GameTestHelper h) {
        ServerPlayer p = player(h);
        h.runAfterDelay(30, () -> force(p, MovePhase.PRONE));
        h.runAfterDelay(150, () -> {
            h.assertTrue(MovementApi.get(p).phase() == MovePhase.PRONE, "pulled out of prone");
            done(h, p);
        });
    }

    /** The view and the shots move sideways, the body stays. A wall in the way shortens the peek. */
    @GameTest(template = ARENA)
    public static void peekMovesTheEyes(GameTestHelper h) {
        ServerPlayer p = player(h);
        p.setYRot(0); // looking south, so right is west
        Vec3 eyes = p.getEyePosition();
        var body = p.getBoundingBox();
        peek(p, 1);
        double full = MoveConfig.tuning().leanDistance();
        h.assertTrue(Math.abs(p.getEyePosition().x - (eyes.x - full)) < 0.01, "right: " + p.getEyePosition().subtract(eyes));
        h.assertTrue(p.getBoundingBox().equals(body), "the body moved");
        peek(p, -1);
        h.assertTrue(Math.abs(p.getEyePosition().x - (eyes.x + full)) < 0.01, "left: " + p.getEyePosition().subtract(eyes));
        h.setBlock(new BlockPos(4, 3, 3), Blocks.STONE); // half a block to the left
        peek(p, -1);
        double left = p.getEyePosition().x - eyes.x;
        h.assertTrue(left > 0.2 && left < 0.36, "through the wall: " + left);
        h.assertTrue(!p.isInWall(), "suffocates while peeking at a wall");
        peek(p, 0);
        h.assertTrue(p.getEyePosition().equals(eyes), "did not come back");
        peek(p, 1);
        force(p, MovePhase.SLIDE);
        h.assertTrue(MovementApi.get(p).lean() == 0, "peeking in a slide");
        done(h, p);
    }

    private static void peek(ServerPlayer p, int side) {
        p.setData(MoveAttachments.SNAPSHOT, MovementApi.get(p).withLean(side));
        for (int i = 0; i < 10; i++) Lean.onTick(new PlayerTickEvent.Post(p));
    }

    /** The first corrected state raises the epoch, so the test finds the current one by trying. */
    private static void report(ServerPlayer p, MovePhase phase) {
        for (int epoch = 0; epoch < 8; epoch++) ServerMovement.receive(p, epoch, phase, 0, false, 0);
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
