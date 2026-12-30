package io.github.blaublue1303.brassanchor.net;

import io.github.blaublue1303.brassanchor.BrassAnchor;
import net.minecraft.core.BlockPos;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;

import java.util.List;

/**
 * Server an Client: Karte oeffnen.
 *
 * @param mapCenter Chunk, um den die Karte gezeichnet wird (bei Sable-Schiffen die Position in der Welt)
 */
public record OpenChartPayload(BlockPos pos, long mapCenter, List<Long> shape, int maxRadius, int maxChunks)
        implements CustomPacketPayload {
    public static final Type<OpenChartPayload> TYPE = new Type<>(BrassAnchor.id("open_chart"));
    public static final StreamCodec<RegistryFriendlyByteBuf, OpenChartPayload> CODEC = StreamCodec.composite(
            BlockPos.STREAM_CODEC, OpenChartPayload::pos,
            ByteBufCodecs.VAR_LONG, OpenChartPayload::mapCenter,
            ByteBufCodecs.VAR_LONG.apply(ByteBufCodecs.list(ChartNetwork.MAX_ENTRIES)), OpenChartPayload::shape,
            ByteBufCodecs.VAR_INT, OpenChartPayload::maxRadius,
            ByteBufCodecs.VAR_INT, OpenChartPayload::maxChunks,
            OpenChartPayload::new);

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }
}
