package dev.technica.fps.network;

import dev.technica.fps.TechnicaFps;
import dev.technica.fps.api.HudState;
import dev.technica.fps.server.Melee;
import dev.technica.fps.server.ServerHud;
import io.netty.buffer.ByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.network.PacketDistributor;
import net.neoforged.neoforge.network.event.RegisterPayloadHandlersEvent;

import java.util.function.Consumer;

/** Payloads. No client classes here: the client sets the listeners. */
public final class FpsNetwork {
    public static Consumer<HudState> onState = s -> {};
    /** True for a kill. */
    public static Consumer<Boolean> onHit = k -> {};
    /** World yaw towards the attacker, degrees. */
    public static Consumer<Float> onHurt = y -> {};

    private record State(HudState state) implements CustomPacketPayload {
        static final Type<State> TYPE = new Type<>(TechnicaFps.id("state"));
        static final StreamCodec<ByteBuf, State> CODEC = StreamCodec.composite(
                ByteBufCodecs.BOOL, p -> p.state.available(), ByteBufCodecs.BOOL, p -> p.state.active(),
                ByteBufCodecs.BOOL, p -> p.state.lockKeys(), (a, b, c) -> new State(new HudState(a, b, c)));
        @Override public Type<State> type() { return TYPE; }
    }

    private record Hit(boolean kill) implements CustomPacketPayload {
        static final Type<Hit> TYPE = new Type<>(TechnicaFps.id("hit"));
        static final StreamCodec<ByteBuf, Hit> CODEC = ByteBufCodecs.BOOL.map(Hit::new, Hit::kill);
        @Override public Type<Hit> type() { return TYPE; }
    }

    private record Hurt(float yaw) implements CustomPacketPayload {
        static final Type<Hurt> TYPE = new Type<>(TechnicaFps.id("hurt"));
        static final StreamCodec<ByteBuf, Hurt> CODEC = ByteBufCodecs.FLOAT.map(Hurt::new, Hurt::yaw);
        @Override public Type<Hurt> type() { return TYPE; }
    }

    /** The player pressed the HUD key. */
    private record Switch(boolean on) implements CustomPacketPayload {
        static final Type<Switch> TYPE = new Type<>(TechnicaFps.id("switch"));
        static final StreamCodec<ByteBuf, Switch> CODEC = ByteBufCodecs.BOOL.map(Switch::new, Switch::on);
        @Override public Type<Switch> type() { return TYPE; }
    }

    /** The player pressed melee with a gun that has none. */
    private record MeleeHit() implements CustomPacketPayload {
        static final MeleeHit INSTANCE = new MeleeHit();
        static final Type<MeleeHit> TYPE = new Type<>(TechnicaFps.id("melee"));
        static final StreamCodec<ByteBuf, MeleeHit> CODEC = StreamCodec.unit(INSTANCE);
        @Override public Type<MeleeHit> type() { return TYPE; }
    }

    public static void register(IEventBus modBus) {
        modBus.addListener(RegisterPayloadHandlersEvent.class, event -> event.registrar("2")
                .playToClient(State.TYPE, State.CODEC, (p, ctx) -> onState.accept(p.state))
                .playToClient(Hit.TYPE, Hit.CODEC, (p, ctx) -> onHit.accept(p.kill))
                .playToClient(Hurt.TYPE, Hurt.CODEC, (p, ctx) -> onHurt.accept(p.yaw))
                .playToServer(Switch.TYPE, Switch.CODEC, (p, ctx) -> {
                    if (ctx.player() instanceof ServerPlayer player) ServerHud.setOn(player, p.on);
                })
                .playToServer(MeleeHit.TYPE, MeleeHit.CODEC, (p, ctx) -> {
                    if (ctx.player() instanceof ServerPlayer player) Melee.swing(player);
                }));
    }

    /** Client only. */
    public static void sendSwitch(boolean on) {
        PacketDistributor.sendToServer(new Switch(on));
    }

    /** Client only. */
    public static void sendMelee() {
        PacketDistributor.sendToServer(MeleeHit.INSTANCE);
    }

    public static void sendState(ServerPlayer to, HudState state) { send(to, new State(state)); }
    public static void sendHit(ServerPlayer to, boolean kill) { send(to, new Hit(kill)); }
    public static void sendHurt(ServerPlayer to, float yaw) { send(to, new Hurt(yaw)); }

    private static void send(ServerPlayer to, CustomPacketPayload payload) {
        // Fake players, such as Create's deployers, have no channel.
        if (to.connection != null && to.connection.getConnection().channel() != null && to.connection.hasChannel(payload)) PacketDistributor.sendToPlayer(to, payload);
    }

    private FpsNetwork() {}
}
