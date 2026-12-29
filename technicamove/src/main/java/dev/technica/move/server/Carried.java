package dev.technica.move.server;

import dev.technica.move.TechnicaMove;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.neoforged.fml.ModList;

import java.lang.invoke.MethodHandle;
import java.lang.invoke.MethodHandles;
import java.lang.invoke.MethodType;

/** Is something else moving this player: a Create contraption or a Sable ship? Neither mod is required. */
final class Carried {
    private static final boolean CREATE = ModList.get().isLoaded("create");
    private static MethodHandle sableTracking = findSable();

    static boolean onShip(ServerPlayer player) {
        if (sableTracking == null) return false;
        try {
            return (Object) sableTracking.invoke((Entity) player) != null;
        } catch (Throwable e) {
            TechnicaMove.LOG.warn("Sable changed, players on ships may be corrected while sliding", e);
            sableTracking = null;
            return false;
        }
    }

    /** Looks through nearby entities, so ask only when a player is about to be corrected. */
    static boolean nearContraption(ServerPlayer player) {
        return CREATE && !player.level().getEntities(player, player.getBoundingBox().inflate(3), Carried::isContraption).isEmpty();
    }

    private static boolean isContraption(Entity entity) {
        for (Class<?> c = entity.getClass(); c != null; c = c.getSuperclass())
            if (c.getSimpleName().equals("AbstractContraptionEntity")) return true;
        return false;
    }

    private static MethodHandle findSable() {
        if (!ModList.get().isLoaded("sable")) return null;
        try {
            Class<?> companion = Class.forName("dev.ryanhcode.sable.companion.SableCompanion");
            Class<?> subLevel = Class.forName("dev.ryanhcode.sable.companion.SubLevelAccess");
            Object instance = companion.getField("INSTANCE").get(null);
            return MethodHandles.publicLookup()
                    .findVirtual(companion, "getTrackingSubLevel", MethodType.methodType(subLevel, Entity.class))
                    .bindTo(instance);
        } catch (ReflectiveOperationException | LinkageError e) {
            TechnicaMove.LOG.warn("Can't ask Sable about ships, players on them may be corrected while sliding", e);
            return null;
        }
    }

    private Carried() {}
}
