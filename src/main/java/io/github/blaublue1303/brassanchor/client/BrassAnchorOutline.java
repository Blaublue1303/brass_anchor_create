package io.github.blaublue1303.brassanchor.client;

import com.simibubi.create.content.equipment.goggles.GogglesItem;
import com.simibubi.create.content.equipment.wrench.WrenchItem;
import io.github.blaublue1303.brassanchor.BrassAnchor;
import io.github.blaublue1303.brassanchor.block.BrassAnchorBlockEntity;
import it.unimi.dsi.fastutil.longs.LongOpenHashSet;
import net.createmod.catnip.outliner.Outliner;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ClientTickEvent;

/**
 * Zeigt den Ladebereich als Rahmen im Create-Stil, solange man einen Anker ansieht und dabei die
 * Engineer's Goggles traegt oder den Schraubenschluessel haelt. Messingfarben, wenn er laedt, sonst grau.
 */
@EventBusSubscriber(modid = BrassAnchor.MOD_ID, value = Dist.CLIENT)
public final class BrassAnchorOutline {
    private static final Object KEY = new Object();
    private static final int LOADING = 0xD9A94E;
    private static final int IDLE = 0x7A7A7A;

    private BrassAnchorOutline() {}

    @SubscribeEvent
    public static void clientTick(ClientTickEvent.Post event) {
        Minecraft mc = Minecraft.getInstance();
        LocalPlayer player = mc.player;
        if (player == null || mc.level == null || !(mc.hitResult instanceof BlockHitResult hit)
                || hit.getType() != HitResult.Type.BLOCK
                || !(mc.level.getBlockEntity(hit.getBlockPos()) instanceof BrassAnchorBlockEntity anchor)) {
            return;
        }
        if (!GogglesItem.isWearingGoggles(player) && !(player.getMainHandItem().getItem() instanceof WrenchItem)) {
            return;
        }
        BlockPos pos = anchor.getBlockPos();
        // Auf Sable-Schiffen liegt der Block weit weg im Plot, dort waere der Rahmen an der falschen Stelle.
        if (pos.distToCenterSqr(player.position()) > 256 * 256) {
            return;
        }
        int color = anchor.isLoadingChunks() ? LOADING : IDLE;
        if (!anchor.isChart()) {
            Outliner.getInstance().showAABB(KEY, area(pos, anchor.getRadius())).colored(color).lineWidth(1 / 8f);
            return;
        }
        // Freie Form: nur die Kanten, hinter denen nicht mehr geladen wird
        LongOpenHashSet chunks = new LongOpenHashSet(anchor.displayOffsets());
        ChunkPos c = new ChunkPos(pos);
        double y = pos.getY() + 0.5;
        for (long o : chunks) {
            int dx = ChunkPos.getX(o);
            int dz = ChunkPos.getZ(o);
            double x0 = (c.x + dx) * 16;
            double z0 = (c.z + dz) * 16;
            if (!chunks.contains(ChunkPos.asLong(dx, dz - 1))) edge(o, 0, x0, z0, x0 + 16, z0, y, color);
            if (!chunks.contains(ChunkPos.asLong(dx, dz + 1))) edge(o, 1, x0, z0 + 16, x0 + 16, z0 + 16, y, color);
            if (!chunks.contains(ChunkPos.asLong(dx - 1, dz))) edge(o, 2, x0, z0, x0, z0 + 16, y, color);
            if (!chunks.contains(ChunkPos.asLong(dx + 1, dz))) edge(o, 3, x0 + 16, z0, x0 + 16, z0 + 16, y, color);
        }
    }

    private record Edge(long chunk, int side) {}

    private static void edge(long chunk, int side, double x0, double z0, double x1, double z1, double y, int color) {
        Outliner.getInstance().showLine(new Edge(chunk, side), new Vec3(x0, y, z0), new Vec3(x1, y, z1))
                .colored(color).lineWidth(1 / 8f);
    }

    /** Ein Block hoher Rahmen um alle geladenen Chunks, auf Hoehe des Ankers. */
    static AABB area(BlockPos pos, int radius) {
        ChunkPos c = new ChunkPos(pos);
        return new AABB((c.x - radius) * 16, pos.getY(), (c.z - radius) * 16,
                (c.x + radius + 1) * 16, pos.getY() + 1, (c.z + radius + 1) * 16);
    }
}
