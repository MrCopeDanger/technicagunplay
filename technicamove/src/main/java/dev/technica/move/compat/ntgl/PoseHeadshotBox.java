package dev.technica.move.compat.ntgl;

import com.nukateam.ntgl.common.util.interfaces.IHeadshotBox;
import dev.technica.move.api.MovementApi;
import dev.technica.move.movement.Lean;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.AABB;

import javax.annotation.Nullable;

/** Our head box while sliding, diving or prone. Everything else is left to the box NTGL registered. */
public final class PoseHeadshotBox<T extends Entity> implements IHeadshotBox<T> {
    @Nullable
    private static PoseHeadshotBox<?> cached;
    private final IHeadshotBox<T> original;

    private PoseHeadshotBox(IHeadshotBox<T> original) {
        this.original = original;
    }

    @SuppressWarnings("unchecked")
    public static <T extends Entity> IHeadshotBox<T> wrap(IHeadshotBox<T> original) {
        PoseHeadshotBox<?> box = cached;
        if (box == null || box.original != original) cached = box = new PoseHeadshotBox<>(original);
        return (IHeadshotBox<T>) box;
    }

    @Nullable
    @Override
    public AABB getHeadshotBox(T entity) {
        if (entity instanceof Player player) {
            AABB ours = HeadBoxes.forPhase(MovementApi.get(player).phase(), player.yBodyRot);
            if (ours != null) return ours;
            AABB standing = original.getHeadshotBox(entity);
            return standing == null ? null : standing.move(Lean.offset(player, 1));
        }
        return original.getHeadshotBox(entity);
    }
}
