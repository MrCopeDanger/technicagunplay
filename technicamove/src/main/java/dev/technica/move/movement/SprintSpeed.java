package dev.technica.move.movement;

import dev.technica.move.MoveAttachments;
import dev.technica.move.TechnicaMove;
import dev.technica.move.api.MovePhase;
import dev.technica.move.api.MovementSnapshot;
import dev.technica.move.config.MoveConfig;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.ai.attributes.AttributeInstance;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.player.Player;

/**
 * The sprint speed setting and tac sprint as one modifier on the movement speed attribute, there only while sprinting.
 * The server puts it on every player. The client does the same for its own player each tick, without waiting for the
 * server. The modifier is transient, so it never reaches a save file.
 */
public final class SprintSpeed {
    public static final ResourceLocation ID = TechnicaMove.id("sprint_speed");
    private static final ResourceLocation VANILLA = ResourceLocation.withDefaultNamespace("sprinting");
    private static final double VANILLA_BONUS = 1.3;

    /** Puts the modifier on, changes it or takes it off, whatever the player's state asks for. */
    public static void apply(Player player) {
        AttributeInstance speed = player.getAttribute(Attributes.MOVEMENT_SPEED);
        if (speed == null) return;
        double amount = wanted(player) - 1;
        AttributeModifier now = speed.getModifier(ID);
        if (now == null ? amount == 0 : now.amount() == amount) return;
        if (amount == 0) speed.removeModifier(ID);
        else speed.addOrUpdateTransientModifier(
                new AttributeModifier(ID, amount, AttributeModifier.Operation.ADD_MULTIPLIED_TOTAL));
    }

    private static double wanted(Player player) {
        MovementSnapshot now = player.getData(MoveAttachments.SNAPSHOT);
        if (!now.enabled() || !player.isSprinting()) return 1;
        // Vanilla lets a sprint go on while sneaking. Sneaking speed is not ours to change. Slides borrow the pose.
        if (now.phase() == MovePhase.NONE && (player.isCrouching() || player.isVisuallyCrawling())) return 1;
        MovementTuning t = MoveConfig.tuning();
        return t.sprintSpeed() * (now.tacSprint() ? t.tacSprintSpeed() : 1);
    }

    /** What the modifier multiplies the speed by at this moment, 1 without it. */
    public static double factor(Player player) {
        AttributeInstance speed = player.getAttribute(Attributes.MOVEMENT_SPEED);
        AttributeModifier now = speed == null ? null : speed.getModifier(ID);
        return now == null ? 1 : 1 + now.amount();
    }

    /**
     * The attribute value of a normal sprint, whether the player is sprinting or not and without tac sprint. All other
     * speeds are multiples of this. Looks at the modifiers and not at the sprint flag: the two can disagree for a moment.
     */
    public static double attribute(Player player) {
        AttributeInstance speed = player.getAttribute(Attributes.MOVEMENT_SPEED);
        if (speed == null) return 0;
        double plain = speed.getValue() / factor(player);
        return plain * (speed.hasModifier(VANILLA) ? 1 : VANILLA_BONUS) * MoveConfig.tuning().sprintSpeed();
    }

    private SprintSpeed() {}
}
