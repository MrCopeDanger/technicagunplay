package dev.technica.fps.server;

import dev.technica.fps.FpsConfig;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.projectile.ProjectileUtil;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.phys.EntityHitResult;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.entity.player.AttackEntityEvent;

import java.util.Map;
import java.util.WeakHashMap;
import java.util.function.Predicate;

/** A hit with the gun itself, for guns that have no melee attack of their own. The server picks the target. */
public final class Melee {
    /** How far beside the target still counts, blocks. */
    private static final float FORGIVING = 0.3F;
    private static final Map<Player, Long> NEXT = new WeakHashMap<>();

    /** Whether the main hand holds a gun without its own melee. Set by a gun mod's adapter. */
    public static Predicate<Player> plainGun = p -> false;

    public static boolean canUse(Player player) {
        return FpsConfig.MELEE_DAMAGE.get() > 0 && player.isAlive() && !player.isSpectator() && plainGun.test(player);
    }

    /** The client asks. It says nothing about a target, so there is nothing to believe. */
    public static void swing(ServerPlayer player) {
        if (!ServerHud.state(player).active() || !canUse(player)) return;
        long now = player.level().getGameTime();
        if (now < NEXT.getOrDefault(player, 0L)) return;
        // One tick less than the client waits: packets don't arrive evenly.
        NEXT.put(player, now + FpsConfig.MELEE_COOLDOWN.get() - 1);

        Entity target = target(player);
        boolean hit = target != null && !NeoForge.EVENT_BUS.post(new AttackEntityEvent(player, target)).isCanceled();
        if (hit) {
            target.invulnerableTime = 0; // counts right after a bullet too
            hit = target.hurt(player.damageSources().playerAttack(player), FpsConfig.MELEE_DAMAGE.get().floatValue());
            if (hit && target instanceof LivingEntity living) {
                Vec3 look = player.getLookAngle();
                living.knockback(0.4, -look.x, -look.z);
            }
        }
        player.level().playSound(null, player.getX(), player.getY(), player.getZ(),
                hit ? SoundEvents.PLAYER_ATTACK_STRONG : SoundEvents.PLAYER_ATTACK_WEAK, SoundSource.PLAYERS, 1, 1);
    }

    private static Entity target(ServerPlayer player) {
        Vec3 eye = player.getEyePosition();
        Vec3 end = eye.add(player.getLookAngle().scale(FpsConfig.MELEE_RANGE.get()));
        end = player.level().clip(new ClipContext(eye, end, ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, player)).getLocation();
        EntityHitResult hit = ProjectileUtil.getEntityHitResult(player.level(), player, eye, end,
                player.getBoundingBox().expandTowards(end.subtract(eye)).inflate(1), e -> canHit(player, e), FORGIVING);
        return hit == null ? null : hit.getEntity();
    }

    private static boolean canHit(ServerPlayer player, Entity e) {
        if (e.isSpectator() || !e.isPickable() || !e.isAttackable() || e.isPassengerOfSameVehicle(player)) return false;
        return e instanceof Player other ? player.canHarmPlayer(other) : !player.isAlliedTo(e);
    }

    private Melee() {}
}
