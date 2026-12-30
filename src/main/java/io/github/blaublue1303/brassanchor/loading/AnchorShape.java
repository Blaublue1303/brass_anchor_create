package io.github.blaublue1303.brassanchor.loading;

import io.github.blaublue1303.brassanchor.AnchorConfig;
import it.unimi.dsi.fastutil.longs.LongIterator;
import it.unimi.dsi.fastutil.longs.LongOpenHashSet;
import it.unimi.dsi.fastutil.longs.LongSet;
import net.minecraft.world.level.ChunkPos;

import java.util.Arrays;
import java.util.Comparator;

/**
 * Die Form eines Ladebereichs als Liste von Chunk-Abstaenden (dx, dz) zum Chunk des Ankers, jeweils als
 * {@link ChunkPos#asLong(int, int)}. Der Messing-Anker hat ein Quadrat, der Karten-Anker eine freie Form.
 */
public final class AnchorShape {
    public static final long CENTER = ChunkPos.asLong(0, 0);

    private AnchorShape() {}

    public static long[] square(int radius) {
        long[] out = new long[(2 * radius + 1) * (2 * radius + 1)];
        int i = 0;
        for (int x = -radius; x <= radius; x++) {
            for (int z = -radius; z <= radius; z++) {
                out[i++] = ChunkPos.asLong(x, z);
            }
        }
        return out;
    }

    /**
     * Bringt eine Auswahl auf die erlaubten Grenzen: doppelte und zu weit entfernte Chunks fallen weg, der
     * eigene Chunk ist immer dabei, und bei zu vielen bleiben die naechstgelegenen.
     */
    public static long[] clamp(long[] offsets, int maxRadius, int maxChunks) {
        LongOpenHashSet set = new LongOpenHashSet();
        set.add(CENTER);
        for (long o : offsets) {
            if (Math.abs((long) ChunkPos.getX(o)) <= maxRadius && Math.abs((long) ChunkPos.getZ(o)) <= maxRadius) {
                set.add(o);
            }
        }
        return Arrays.stream(set.toLongArray()).boxed()
                .sorted(Comparator.<Long>comparingInt(o -> distance(o)).thenComparingLong(o -> o))
                .limit(Math.max(1, maxChunks))
                .mapToLong(Long::longValue)
                .toArray();
    }

    /** Auswahl eines Karten-Ankers in den Grenzen der Server-Config. */
    public static long[] clampChart(long[] offsets) {
        return clamp(offsets, AnchorConfig.chartMaxRadius(), AnchorConfig.chartMaxChunks());
    }

    private static int distance(long offset) {
        int x = ChunkPos.getX(offset);
        int z = ChunkPos.getZ(offset);
        return x * x + z * z;
    }

    /** Fuegt die acht Nachbarn des eigenen Chunks hinzu (bewegte Anker: der naechste Chunk ist schon geladen). */
    public static long[] withNeighbours(long[] offsets) {
        LongOpenHashSet set = new LongOpenHashSet(offsets);
        for (long o : square(1)) {
            set.add(o);
        }
        long[] out = set.toLongArray();
        Arrays.sort(out);
        return out;
    }

    /** Die Chunks der Form um den Chunk (cx, cz). */
    public static LongOpenHashSet at(int cx, int cz, long[] offsets) {
        LongOpenHashSet set = new LongOpenHashSet(offsets.length);
        for (long o : offsets) {
            set.add(ChunkPos.asLong(cx + ChunkPos.getX(o), cz + ChunkPos.getZ(o)));
        }
        return set;
    }

    /** Umkehrung von {@link #at}: die Form relativ zum Chunk (cx, cz). */
    public static long[] relative(LongSet chunks, int cx, int cz) {
        long[] out = new long[chunks.size()];
        int i = 0;
        for (LongIterator it = chunks.iterator(); it.hasNext(); ) {
            long c = it.nextLong();
            out[i++] = ChunkPos.asLong(ChunkPos.getX(c) - cx, ChunkPos.getZ(c) - cz);
        }
        return out;
    }
}
