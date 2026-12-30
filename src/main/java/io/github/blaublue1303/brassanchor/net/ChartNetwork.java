package io.github.blaublue1303.brassanchor.net;

import io.github.blaublue1303.brassanchor.AnchorConfig;
import io.github.blaublue1303.brassanchor.BrassAnchor;
import io.github.blaublue1303.brassanchor.block.BrassAnchorBlockEntity;
import io.github.blaublue1303.brassanchor.compat.sable.SableCompat;
import io.github.blaublue1303.brassanchor.loading.AnchorManager;
import io.github.blaublue1303.brassanchor.loading.AnchorShape;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.level.ChunkPos;
import net.neoforged.neoforge.network.PacketDistributor;
import net.neoforged.neoforge.network.event.RegisterPayloadHandlersEvent;
import net.neoforged.neoforge.network.registration.PayloadRegistrar;

import java.util.Arrays;
import java.util.List;

/** Die zwei Pakete des Karten-Ankers. Der Server prueft jede Auswahl selbst. */
public final class ChartNetwork {
    /** 15x15 Chunks: mehr kann die groesste erlaubte Karte nicht zeigen. */
    static final int MAX_ENTRIES = 225;

    private ChartNetwork() {}

    public static void register(RegisterPayloadHandlersEvent event) {
        PayloadRegistrar registrar = event.registrar("1");
        registrar.playToClient(OpenChartPayload.TYPE, OpenChartPayload.CODEC,
                // Die Client-Klasse wird erst beim Aufruf geladen, also nie auf einem Server
                (payload, context) -> io.github.blaublue1303.brassanchor.client.ChartScreen.open(payload));
        registrar.playToServer(SetChartPayload.TYPE, SetChartPayload.CODEC, (payload, context) -> {
            if (context.player() instanceof ServerPlayer player) {
                apply(player, payload.pos(), payload.shape());
            }
        });
    }

    public static void open(ServerPlayer player, BrassAnchorBlockEntity anchor) {
        ServerLevel level = player.serverLevel();
        BlockPos pos = anchor.getBlockPos();
        long center = BrassAnchor.isSableLoaded() ? SableCompat.worldChunk(level, pos) : new ChunkPos(pos).toLong();
        PacketDistributor.sendToPlayer(player, new OpenChartPayload(pos, center,
                Arrays.stream(anchor.offsets()).boxed().toList(),
                AnchorConfig.chartMaxRadius(), AnchorConfig.chartMaxChunks()));
    }

    static void apply(ServerPlayer player, BlockPos pos, List<Long> shape) {
        ServerLevel level = player.serverLevel();
        if (!level.isLoaded(pos) || !player.canInteractWithBlock(pos, 4.0)
                || !(level.getBlockEntity(pos) instanceof BrassAnchorBlockEntity anchor)
                || !anchor.isChart() || !anchor.mayChange(player)) {
            return;
        }
        anchor.setShape(shape.stream().mapToLong(Long::longValue).toArray());
        AnchorManager.get(level).requestUpdate(pos);
        level.playSound(null, pos, SoundEvents.UI_CARTOGRAPHY_TABLE_TAKE_RESULT, SoundSource.BLOCKS, 0.8F, 1.0F);
    }
}
