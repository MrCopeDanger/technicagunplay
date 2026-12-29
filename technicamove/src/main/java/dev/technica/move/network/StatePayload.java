package dev.technica.move.network;

import dev.technica.move.TechnicaMove;
import dev.technica.move.api.MovePhase;
import io.netty.handler.codec.DecoderException;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;

/** Client to server: the local player's state changed. The epoch is that of the last correction the client saw. */
record StatePayload(int epoch, MovePhase phase, int chainCount, boolean fallbackAiming, int lean, boolean tacSprint) implements CustomPacketPayload {
    static final Type<StatePayload> TYPE = new Type<>(TechnicaMove.id("state"));
    static final StreamCodec<FriendlyByteBuf, StatePayload> CODEC = StreamCodec.of((buf, p) -> {
        buf.writeVarInt(p.epoch);
        writePhase(buf, p.phase);
        buf.writeVarInt(p.chainCount);
        buf.writeBoolean(p.fallbackAiming);
        buf.writeByte(p.lean);
        buf.writeBoolean(p.tacSprint);
    }, buf -> new StatePayload(buf.readVarInt(), readPhase(buf), buf.readVarInt(), buf.readBoolean(), buf.readByte(), buf.readBoolean()));

    private static final MovePhase[] PHASES = MovePhase.values();

    static void writePhase(FriendlyByteBuf buf, MovePhase phase) {
        buf.writeByte(phase.ordinal());
    }

    static MovePhase readPhase(FriendlyByteBuf buf) {
        int i = buf.readUnsignedByte();
        if (i >= PHASES.length) throw new DecoderException("Unknown movement phase " + i);
        return PHASES[i];
    }

    @Override
    public Type<StatePayload> type() { return TYPE; }
}
