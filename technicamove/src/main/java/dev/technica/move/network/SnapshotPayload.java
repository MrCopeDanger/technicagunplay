package dev.technica.move.network;

import dev.technica.move.TechnicaMove;
import dev.technica.move.api.MovementSnapshot;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;

/** Server to client: a player's current snapshot. To the player themself it is an order: take this state. */
record SnapshotPayload(int entityId, int epoch, MovementSnapshot snapshot) implements CustomPacketPayload {
    static final Type<SnapshotPayload> TYPE = new Type<>(TechnicaMove.id("snapshot"));
    static final StreamCodec<FriendlyByteBuf, SnapshotPayload> CODEC = StreamCodec.of((buf, p) -> {
        buf.writeVarInt(p.entityId);
        buf.writeVarInt(p.epoch);
        buf.writeBoolean(p.snapshot.enabled());
        StatePayload.writePhase(buf, p.snapshot.phase());
        buf.writeVarInt(p.snapshot.chainCount());
        buf.writeBoolean(p.snapshot.fallbackAiming());
        buf.writeByte(p.snapshot.lean());
        buf.writeBoolean(p.snapshot.tacSprint());
    }, buf -> new SnapshotPayload(buf.readVarInt(), buf.readVarInt(),
            new MovementSnapshot(buf.readBoolean(), StatePayload.readPhase(buf), buf.readVarInt(), buf.readBoolean(), buf.readByte(),
                    buf.readBoolean())));

    @Override
    public Type<SnapshotPayload> type() { return TYPE; }
}
