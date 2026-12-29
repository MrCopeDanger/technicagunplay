package dev.technica.move.network;

import dev.technica.move.TechnicaMove;
import dev.technica.move.config.MoveConfig;
import dev.technica.move.movement.MovementTuning;
import io.netty.handler.codec.DecoderException;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;

/** Server to client: the movement numbers in force. */
record TuningPayload(MovementTuning tuning) implements CustomPacketPayload {
    static final Type<TuningPayload> TYPE = new Type<>(TechnicaMove.id("tuning"));
    static final StreamCodec<FriendlyByteBuf, TuningPayload> CODEC = StreamCodec.of((buf, p) -> {
        double[] values = MoveConfig.toArray(p.tuning);
        buf.writeVarInt(values.length);
        for (double v : values) buf.writeDouble(v);
    }, buf -> {
        int n = buf.readVarInt();
        if (n != MovementTuning.class.getRecordComponents().length) throw new DecoderException("Different technicamove version");
        double[] values = new double[n];
        for (int i = 0; i < n; i++) values[i] = buf.readDouble();
        return new TuningPayload(MoveConfig.fromArray(values));
    });

    @Override
    public Type<TuningPayload> type() { return TYPE; }
}
