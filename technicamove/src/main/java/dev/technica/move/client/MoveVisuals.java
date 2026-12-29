package dev.technica.move.client;

import dev.technica.move.api.MovePhase;
import dev.technica.move.api.MovementApi;
import dev.technica.move.movement.Lean;
import dev.technica.move.movement.SprintSpeed;
import net.minecraft.client.Minecraft;
import net.minecraft.client.model.HumanoidModel;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.BlockParticleOption;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.block.RenderShape;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.client.event.ComputeFovModifierEvent;
import net.neoforged.neoforge.client.event.ViewportEvent;

import java.util.Map;
import java.util.WeakHashMap;

/** What a slide or dive looks and sounds like, for every player, from their synced snapshot. */
public final class MoveVisuals {
    private static final float SLIDE_FOV = 0.06F;
    private static final float TAC_SPRINT_FOV = 0.06F;
    private static final float SLIDE_ROLL_DEGREES = 2.5F;
    /** Camera roll per block of peek. */
    private static final float LEAN_ROLL_DEGREES = 18;
    /** Share of the way to the target pose per tick. */
    private static final float BLEND = 0.4F;

    private static final class Anim {
        MovePhase phase = MovePhase.NONE;
        float slide, slideOld, dive, diveOld, tacSprint;

        float slide(float partial) { return Mth.lerp(partial, slideOld, slide); }
        float dive(float partial) { return Mth.lerp(partial, diveOld, dive); }
    }

    private static final Map<AbstractClientPlayer, Anim> ANIMS = new WeakHashMap<>();

    static void onClientTick(ClientTickEvent.Post event) {
        while (TechnicaMoveClient.DEBUG_HUD.consumeClick()) DebugHud.visible = !DebugHud.visible;
        Minecraft mc = Minecraft.getInstance();
        if (mc.level == null) {
            ANIMS.clear();
            return;
        }
        if (mc.isPaused()) return;
        for (AbstractClientPlayer player : mc.level.players()) {
            Anim a = ANIMS.computeIfAbsent(player, p -> new Anim());
            MovePhase phase = MovementApi.get(player).phase();
            a.slideOld = a.slide;
            a.diveOld = a.dive;
            a.slide = approach(a.slide, phase == MovePhase.SLIDE);
            a.dive = approach(a.dive, phase == MovePhase.DIVE || phase == MovePhase.PRONE);
            a.tacSprint = approach(a.tacSprint, MovementApi.get(player).tacSprint());
            if (phase == MovePhase.SLIDE) {
                if (a.phase != MovePhase.SLIDE) scrape(player);
                dust(player);
                player.bob *= 0.5F; // no walking bob while sliding
            }
            a.phase = phase;
        }
    }

    private static float approach(float value, boolean on) {
        float next = value + ((on ? 1 : 0) - value) * BLEND;
        return on ? (next > 0.98F ? 1 : next) : (next < 0.02F ? 0 : next);
    }

    private static void scrape(AbstractClientPlayer player) {
        float pitch = 1.2F + player.getRandom().nextFloat() * 0.2F;
        player.level().playLocalSound(player.getX(), player.getY(), player.getZ(),
                SoundEvents.BRUSH_GRAVEL, SoundSource.PLAYERS, 0.7F, pitch, false);
    }

    private static void dust(AbstractClientPlayer player) {
        BlockPos below = BlockPos.containing(player.getX(), player.getY() - 0.2, player.getZ());
        BlockState ground = player.level().getBlockState(below);
        if (ground.getRenderShape() == RenderShape.INVISIBLE) return;
        RandomSource r = player.getRandom();
        for (int i = 0; i < 3; i++) {
            player.level().addParticle(new BlockParticleOption(ParticleTypes.BLOCK, ground).setPos(below),
                    player.getX() + (r.nextDouble() - 0.5) * 0.6, player.getY() + 0.1, player.getZ() + (r.nextDouble() - 0.5) * 0.6,
                    (r.nextDouble() - 0.5) * 0.5, 0.8, (r.nextDouble() - 0.5) * 0.5);
        }
    }

    /** Both camera effects follow the "FOV Effects" accessibility slider; at 0 they are off. */
    private static float effectScale() {
        return Minecraft.getInstance().options.fovEffectScale().get().floatValue();
    }

    static void onFov(ComputeFovModifierEvent event) {
        Player player = event.getPlayer();
        float change = 0;
        double ours = SprintSpeed.factor(player);
        float walking = player.getAbilities().getWalkingSpeed();
        if (ours != 1 && walking > 0) {
            // Vanilla widens the view with the speed attribute. Leave our own part out: a sprint looks like a sprint.
            double speed = player.getAttributeValue(Attributes.MOVEMENT_SPEED) / walking;
            change = event.getFovModifier() * (float) ((speed / ours + 1) / (speed + 1) - 1);
        }
        Anim a = player instanceof AbstractClientPlayer p ? ANIMS.get(p) : null;
        if (a != null) change += SLIDE_FOV * a.slide + TAC_SPRINT_FOV * a.tacSprint;
        if (change != 0) event.setNewFovModifier(event.getNewFovModifier() + change * effectScale());
    }

    static void onCamera(ViewportEvent.ComputeCameraAngles event) {
        if (event.getCamera().isDetached() || !(event.getCamera().getEntity() instanceof AbstractClientPlayer player)) return;
        double lean = Lean.distance(player, (float) event.getPartialTick());
        if (lean != 0) event.setRoll(event.getRoll() + (float) lean * LEAN_ROLL_DEGREES * effectScale());
        Anim a = ANIMS.get(player);
        if (a == null) return;
        float slide = a.slide((float) event.getPartialTick());
        if (slide > 0) event.setRoll(event.getRoll() + SLIDE_ROLL_DEGREES * slide * effectScale());
    }

    /** We draw the pose ourselves, so vanilla's swim rotation must stay out of it. */
    public static boolean ownsPose(AbstractClientPlayer player) {
        Anim a = ANIMS.get(player);
        return MovementApi.get(player).phase().isLow() || a != null && (a.slide > 0 || a.dive > 0);
    }

    /**
     * Bends the finished vanilla pose. Model space: 16 units per block, y down with the ground at 24, facing -z.
     * Arms move with the shoulders but keep their angles when they hold or use something, so gun poses stay on target.
     */
    public static void pose(HumanoidModel<?> m, AbstractClientPlayer player, float ageInTicks) {
        // One model serves every player and vanilla never resets these two, so undo the last player's pose.
        m.body.z = 0;
        m.head.z = 0;
        m.body.x = m.head.x = 0;
        m.body.zRot = m.head.zRot = 0;
        m.hat.copyFrom(m.head);
        // First person arms are drawn through setupAnim with an age of exactly 0. They must not move.
        Anim a = ageInTicks == 0 ? null : ANIMS.get(player);
        if (a == null) return;
        float partial = Mth.clamp(ageInTicks - player.tickCount, 0, 1);
        double lean = Lean.distance(player, partial);
        if (lean != 0) lean(m, (float) lean);
        float slide = a.slide(partial), dive = a.dive(partial);
        if (slide > 0) {
            // Hips near the ground, torso leaned back, one leg out and one knee up. The head sits where the gun mod's
            // head box is (compat HeadBoxes): 0.35 blocks behind the feet, top at 0.9.
            torso(m, slide, -1.1F, 16.6F, 6.0F);
            leg(m.rightLeg, slide, 21.7F, -4.7F, -1.5F, 0.08F);
            leg(m.leftLeg, slide, 21.7F, -4.7F, -1.72F, -0.2F);
            freeArm(m.rightArm, m.rightArmPose, m.attackTime, slide, -0.95F, 0.35F);
            freeArm(m.leftArm, m.leftArmPose, m.attackTime, slide, -0.95F, -0.35F);
        }
        if (dive > 0) {
            // Flat on the belly, head up, arms forward. Head box: 0.5 in front of the feet, 0.2 to 0.67 high.
            torso(m, dive, Mth.HALF_PI, 20.8F, -8.5F);
            leg(m.rightLeg, dive, 20.8F, 3.5F, Mth.HALF_PI, 0.06F);
            leg(m.leftLeg, dive, 20.8F, 3.5F, Mth.HALF_PI, -0.06F);
            freeArm(m.rightArm, m.rightArmPose, m.attackTime, dive, -1.6F, 0.1F);
            freeArm(m.leftArm, m.leftArmPose, m.attackTime, dive, -1.6F, -0.1F);
        }
        if (slide > 0 || dive > 0 || lean != 0) m.hat.copyFrom(m.head);
    }

    /** Bends the upper body sideways from the hips so that the head is where the eyes and the head box are. */
    private static void lean(HumanoidModel<?> m, float blocks) {
        // Eyes are 16 units above the hips and one block is 16 units at 15/16 scale. The model's right is -x.
        float angle = -(float) Math.asin(Mth.clamp(blocks / 0.9375F, -0.9F, 0.9F));
        float x = 12 * Mth.sin(angle), y = 12 - 12 * Mth.cos(angle);
        m.body.x += x;
        m.body.y += y;
        m.body.zRot += angle;
        m.head.x += x;
        m.head.y += y;
        m.head.zRot += angle;
        for (ModelPart arm : new ModelPart[]{m.rightArm, m.leftArm}) {
            float side = arm.x, down = arm.y;
            arm.x = x + side * Mth.cos(angle) - down * Mth.sin(angle);
            arm.y = y + side * Mth.sin(angle) + down * Mth.cos(angle);
        }
    }

    private static void torso(HumanoidModel<?> m, float t, float lean, float neckY, float neckZ) {
        m.body.xRot = Mth.lerp(t, m.body.xRot, lean);
        m.body.y = Mth.lerp(t, m.body.y, neckY);
        m.body.z = Mth.lerp(t, m.body.z, neckZ);
        m.head.y = Mth.lerp(t, m.head.y, neckY);
        m.head.z = Mth.lerp(t, m.head.z, neckZ);
        // Shoulders sit two units down the torso.
        float shoulderY = neckY + 2 * Mth.cos(lean), shoulderZ = neckZ + 2 * Mth.sin(lean);
        for (ModelPart arm : new ModelPart[]{m.rightArm, m.leftArm}) {
            arm.y = Mth.lerp(t, arm.y, shoulderY);
            arm.z = Mth.lerp(t, arm.z, shoulderZ);
        }
    }

    private static void leg(ModelPart leg, float t, float y, float z, float xRot, float yRot) {
        leg.y = Mth.lerp(t, leg.y, y);
        leg.z = Mth.lerp(t, leg.z, z);
        leg.xRot = Mth.lerp(t, leg.xRot, xRot);
        leg.yRot = Mth.lerp(t, leg.yRot, yRot);
    }

    private static void freeArm(ModelPart arm, HumanoidModel.ArmPose pose, float attack, float t, float xRot, float zRot) {
        if (attack > 0 || pose != HumanoidModel.ArmPose.EMPTY && pose != HumanoidModel.ArmPose.ITEM) return;
        arm.xRot = Mth.lerp(t, arm.xRot, xRot);
        arm.zRot = Mth.lerp(t, arm.zRot, zRot);
    }

    private MoveVisuals() {}
}
