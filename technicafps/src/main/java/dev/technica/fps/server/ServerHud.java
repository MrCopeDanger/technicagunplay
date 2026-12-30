package dev.technica.fps.server;

import com.mojang.serialization.Codec;
import dev.technica.fps.FpsConfig;
import dev.technica.fps.TechnicaFps;
import dev.technica.fps.api.HudState;
import dev.technica.fps.item.HudGogglesItem;
import dev.technica.fps.network.FpsNetwork;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.attachment.AttachmentType;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.entity.living.LivingDamageEvent;
import net.neoforged.neoforge.event.entity.living.LivingDeathEvent;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;
import net.neoforged.neoforge.registries.DeferredRegister;
import net.neoforged.neoforge.registries.NeoForgeRegistries;

import java.util.function.Supplier;

/** Decides who has the HUD. Goggles, config and gamemode can change at any time, so it is worked out every tick. */
public final class ServerHud {
    private static final DeferredRegister<AttachmentType<?>> TYPES =
            DeferredRegister.create(NeoForgeRegistries.Keys.ATTACHMENT_TYPES, TechnicaFps.ID);
    /** Given with /hud or the API: no goggles needed. */
    private static final Supplier<AttachmentType<Boolean>> GRANTED = saved("granted", false);
    /** The player's own switch. */
    private static final Supplier<AttachmentType<Boolean>> ON = saved("on", true);
    /** What the client was last told. */
    private static final Supplier<AttachmentType<HudState>> SENT =
            TYPES.register("sent", () -> AttachmentType.builder(() -> HudState.NONE).build());

    private static Supplier<AttachmentType<Boolean>> saved(String name, boolean initial) {
        return TYPES.register(name, () -> AttachmentType.builder(() -> initial).serialize(Codec.BOOL).copyOnDeath().build());
    }

    public static void register(IEventBus modBus) {
        TYPES.register(modBus);
        NeoForge.EVENT_BUS.addListener((PlayerTickEvent.Post e) -> {
            if (e.getEntity() instanceof ServerPlayer player) update(player);
        });
        NeoForge.EVENT_BUS.addListener(ServerHud::onDamage);
        NeoForge.EVENT_BUS.addListener(EventPriority.LOWEST, ServerHud::onDeath);
    }

    public static HudState state(ServerPlayer player) {
        return player.getData(SENT);
    }

    public static void setGranted(ServerPlayer player, boolean granted) {
        player.setData(GRANTED, granted);
        player.setData(ON, granted);
        update(player);
    }

    public static boolean setOn(ServerPlayer player, boolean on) {
        if (on && !available(player)) return false;
        player.setData(ON, on);
        update(player);
        return true;
    }

    private static boolean available(ServerPlayer player) {
        return FpsConfig.ACCESS.get() == FpsConfig.Access.EVERYONE || player.getData(GRANTED) || HudGogglesItem.isWearing(player);
    }

    private static void update(ServerPlayer player) {
        boolean first = !player.hasData(SENT);
        HudState before = player.getData(SENT);
        boolean available = available(player);
        // Putting the goggles on turns the HUD on. Logging in or respawning with them keeps the player's choice.
        if (available && !before.available() && !first) player.setData(ON, true);
        HudState now = new HudState(available,
                available && player.getData(ON) && player.isAlive() && !player.isSpectator(), FpsConfig.LOCK_KEYS.get());
        if (now.equals(before) && !first) return;
        player.setData(SENT, now);
        FpsNetwork.sendState(player, now);
    }

    private static void onDamage(LivingDamageEvent.Post event) {
        if (event.getNewDamage() <= 0) return;
        var source = event.getSource();
        if (source.getEntity() instanceof ServerPlayer attacker && attacker != event.getEntity() && state(attacker).active())
            FpsNetwork.sendHit(attacker, false);
        if (event.getEntity() instanceof ServerPlayer victim && state(victim).active() && source.getEntity() != victim) {
            // The shooter, not the bullet. Only the direction is sent, so a client can't read the position.
            Vec3 from = source.getEntity() != null ? source.getEntity().position() : source.getSourcePosition();
            if (from == null) return;
            Vec3 d = from.subtract(victim.position());
            if (d.horizontalDistanceSqr() > 1.0E-4)
                FpsNetwork.sendHurt(victim, (float) Math.toDegrees(Math.atan2(-d.x, d.z)));
        }
    }

    private static void onDeath(LivingDeathEvent event) {
        if (event.getSource().getEntity() instanceof ServerPlayer attacker && attacker != event.getEntity() && state(attacker).active())
            FpsNetwork.sendHit(attacker, true);
    }

    private ServerHud() {}
}
