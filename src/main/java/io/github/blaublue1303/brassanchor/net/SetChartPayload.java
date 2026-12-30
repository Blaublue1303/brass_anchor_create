package io.github.blaublue1303.brassanchor.net;

import io.github.blaublue1303.brassanchor.BrassAnchor;
import net.minecraft.core.BlockPos;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;

import java.util.List;

/** Client an Server: neue Auswahl eines Karten-Ankers. */
public record SetChartPayload(BlockPos pos, List<Long> shape) implements CustomPacketPayload {
    public static final Type<SetChartPayload> TYPE = new Type<>(BrassAnchor.id("set_chart"));
    public static final StreamCodec<RegistryFriendlyByteBuf, SetChartPayload> CODEC = StreamCodec.composite(
            BlockPos.STREAM_CODEC, SetChartPayload::pos,
            ByteBufCodecs.VAR_LONG.apply(ByteBufCodecs.list(ChartNetwork.MAX_ENTRIES)), SetChartPayload::shape,
            SetChartPayload::new);

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }
}
