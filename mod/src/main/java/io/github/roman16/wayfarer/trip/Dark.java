package io.github.roman16.wayfarer.trip;

import io.github.roman16.wayfarer.Wayfarer;
import io.netty.buffer.ByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;

public record Dark(int ticks, boolean elsewhere) implements CustomPacketPayload {
    public static final Type<Dark> TYPE = new Type<>(Wayfarer.id("dark"));
    public static final StreamCodec<ByteBuf, Dark> STREAM_CODEC = StreamCodec.composite(ByteBufCodecs.VAR_INT, Dark::ticks, ByteBufCodecs.BOOL, Dark::elsewhere, Dark::new);

    @Override
    public Type<Dark> type() {
        return TYPE;
    }
}
