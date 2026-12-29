package dev.technica.move;

import dev.technica.move.api.MovementSnapshot;
import dev.technica.move.movement.Lean;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.attachment.AttachmentType;
import net.neoforged.neoforge.registries.DeferredRegister;
import net.neoforged.neoforge.registries.NeoForgeRegistries;

import java.util.function.Supplier;

public final class MoveAttachments {
    private static final DeferredRegister<AttachmentType<?>> TYPES =
            DeferredRegister.create(NeoForgeRegistries.Keys.ATTACHMENT_TYPES, TechnicaMove.ID);

    /** What everyone may know about a player's movement. Never saved to disk. */
    public static final Supplier<AttachmentType<MovementSnapshot>> SNAPSHOT =
            TYPES.register("snapshot", () -> AttachmentType.builder(() -> MovementSnapshot.IDLE).build());

    /** True while the player's forced pose was set by us, so we never clear another mod's. */
    public static final Supplier<AttachmentType<Boolean>> OWNS_POSE =
            TYPES.register("owns_pose", () -> AttachmentType.builder(() -> false).build());

    /** Progress of a peek. Runs on both sides, never saved or sent. */
    public static final Supplier<AttachmentType<Lean>> LEAN =
            TYPES.register("lean", () -> AttachmentType.builder(() -> new Lean()).build());

    static void register(IEventBus modBus) {
        TYPES.register(modBus);
    }

    private MoveAttachments() {}
}
