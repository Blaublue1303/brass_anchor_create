package io.github.blaublue1303.brassanchor.loading;

import io.github.blaublue1303.brassanchor.AnchorConfig;
import io.github.blaublue1303.brassanchor.BrassAnchor;
import io.github.blaublue1303.brassanchor.block.BrassAnchorBlock;
import io.github.blaublue1303.brassanchor.block.BrassAnchorBlockEntity;
import io.github.blaublue1303.brassanchor.block.BrassAnchorBlockEntity.Pause;
import io.github.blaublue1303.brassanchor.compat.sable.SableCompat;
import it.unimi.dsi.fastutil.longs.LongIterator;
import it.unimi.dsi.fastutil.longs.LongOpenHashSet;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.saveddata.SavedData;

import java.util.HashMap;
import java.util.HashSet;
import java.util.Iterator;
import java.util.LinkedHashSet;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

import org.jetbrains.annotations.Nullable;

/**
 * Buchfuehrung aller Anker einer Dimension. Gespeichert wird nur, welcher Besitzer welche Chunks
 * haelt, damit nach einem Neustart verwaiste Tickets erkannt und Tickets exakt wieder entfernt
 * werden koennen.
 *
 * Alle Aenderungen laufen als Differenz: Es werden nur Chunks angefasst, die wirklich dazukommen
 * oder wegfallen.
 */
public final class AnchorManager extends SavedData {
    private static final String NAME = BrassAnchor.MOD_ID + "_anchors";
    /** Ein bewegter Anker, der so lange nicht mehr gemeldet hat, gilt als verwaist (60 s). */
    private static final long MOVING_TIMEOUT = 20 * 60;

    /** Stehende Anker: Position -> geladene Chunks. */
    private final Map<BlockPos, LongOpenHashSet> statics = new HashMap<>();
    /** Bewegte Anker: Besitzer-UUID -> Zustand. */
    private final Map<UUID, Moving> moving = new HashMap<>();

    /** Anker, deren Zustand im naechsten Tick neu ausgewertet wird (nicht gespeichert). */
    private final Set<BlockPos> pending = new LinkedHashSet<>();
    /** Anker, die wegen des Dimensions-Limits warten; werden neu geprueft, sobald Platz frei wird. */
    private final Set<BlockPos> limited = new HashSet<>();
    /** Anker auf Sable-Schiffen; wird von {@link SableCompat} verwaltet (nicht gespeichert). */
    public final Map<BlockPos, Object> sableAnchors = new HashMap<>();
    /** Wer einen stehenden oder Schiffs-Anker platziert hat (fuer das Limit pro Spieler). */
    private final Map<BlockPos, UUID> placers = new HashMap<>();

    /** Stehende Anker, die pausieren (Besitzer offline oder Dimension gesperrt). */
    private final Map<BlockPos, Sleeper> sleeping = new HashMap<>();
    /** Stand der Config, mit dem die Anker zuletzt bewertet wurden. */
    private int seenConfig = configGeneration;
    private static volatile int configGeneration;

    /** Die Server-Config wurde neu geladen: alle Anker neu bewerten. */
    public static void configChanged() {
        configGeneration++;
    }

    /** Seit welchem Tick ein Besitzer abwesend ist (fuer {@code offlineGraceMinutes}). */
    private final Map<UUID, Long> awaySince = new HashMap<>();
    /** Namen benannter stehender und Schiffs-Anker, fuer {@code /brassanchor list}. */
    private final Map<BlockPos, String> names = new HashMap<>();

    private record Sleeper(@Nullable UUID placer, long[] offsets, boolean chart) {}

    private static final class Moving {
        final LongOpenHashSet chunks = new LongOpenHashSet();
        long center = Long.MIN_VALUE;
        long[] offsets;
        long lastSeen = -1;
        /** Gehoert zu einem Anker auf einem Sable-Schiff (zaehlt dort, nicht als Contraption). */
        boolean ship;
        /** Spieler, der den Anker platziert hat (null bei alten Ankern). */
        @Nullable UUID placer;
        @Nullable String name;
    }

    /** Ein bewegter Anker fuer {@code /brassanchor list}. */
    public record MovingInfo(int chunkX, int chunkZ, @Nullable UUID placer, @Nullable String name) {}

    public static AnchorManager get(ServerLevel level) {
        return level.getDataStorage().computeIfAbsent(
                new SavedData.Factory<>(AnchorManager::new, AnchorManager::load, null), NAME);
    }

    // ------------------------------------------------------------------ Lebenszyklus der Bloecke

    /** Merkt einen Anker zur Auswertung im naechsten Tick vor (Platzieren, Laden, Redstone, Radius). */
    public void requestUpdate(BlockPos pos) {
        pending.add(pos.immutable());
    }

    /** Entfernt einen Anker sofort (Block abgebaut oder in eine Contraption/ein Schiff verschoben). */
    public void remove(ServerLevel level, BlockPos pos) {
        pending.remove(pos);
        limited.remove(pos);
        boolean freed = statics.containsKey(pos) || sableAnchors.containsKey(pos);
        if (sleeping.remove(pos) != null | names.remove(pos) != null) {
            setDirty();
        }
        removeStatic(level, pos);
        placers.remove(pos);
        if (BrassAnchor.isSableLoaded()) {
            SableCompat.unregister(level, this, pos);
        }
        if (freed) {
            wakeLimited();
        }
    }

    /** Ein Platz im Dimensions-Limit ist frei geworden: wartende Anker beim naechsten Tick neu pruefen. */
    public void wakeLimited() {
        if (!limited.isEmpty()) {
            pending.addAll(limited);
        }
    }

    public void tick(ServerLevel level) {
        if (seenConfig != configGeneration) {
            seenConfig = configGeneration;
            pending.addAll(statics.keySet());
            pending.addAll(limited);
            pending.addAll(sableAnchors.keySet());
            applyPauses(level);
        }
        long time = level.getGameTime();
        if (time % 100 == 0 && (AnchorConfig.requireOwnerOnline() || !sleeping.isEmpty())) {
            applyPauses(level);
        }
        if (!pending.isEmpty()) {
            processPending(level);
        }
        if (BrassAnchor.isSableLoaded() && !sableAnchors.isEmpty() && time % 10 == 0) {
            SableCompat.tick(level, this);
        }
        if (!moving.isEmpty() && time % 200 == 0) {
            expireMoving(level, time);
        }
        if ((!statics.isEmpty() || !sleeping.isEmpty()) && time % 6000 == 0) {
            verifyStatics(level);
        }
    }

    private void processPending(ServerLevel level) {
        BlockPos[] todo = pending.toArray(new BlockPos[0]);
        pending.clear();
        for (BlockPos pos : todo) {
            if (!level.isLoaded(pos)) {
                // Chunk ist schon wieder weg: nichts aendern, beim naechsten Laden meldet sich der Anker neu.
                continue;
            }
            BlockEntity be = level.getBlockEntity(pos);
            if (!(be instanceof BrassAnchorBlockEntity anchor)) {
                remove(level, pos);
                continue;
            }
            BlockState state = be.getBlockState();
            if (!state.getValue(BrassAnchorBlock.ACTIVE)) {
                remove(level, pos);
                anchor.setLimited(false);
                anchor.setPause(Pause.NONE);
                continue;
            }
            long[] offsets = anchor.offsets();
            UUID placer = anchor.getPlacer();
            String name = anchor.getCustomName() == null ? null : anchor.getCustomName().getString();
            if (name == null ? names.remove(pos) != null : !name.equals(names.put(pos, name))) {
                setDirty();
            }

            if (BrassAnchor.isSableLoaded() && AnchorConfig.sable() && SableCompat.isOnShip(level, pos)) {
                removeStatic(level, pos);
                if (sleeping.remove(pos) != null) {
                    setDirty();
                }
                if (isDimensionDisabled(level)) {
                    SableCompat.unregister(level, this, pos);
                    // In "limited" gemerkt, damit eine geaenderte Config ihn wieder weckt.
                    limited.add(pos);
                    anchor.setLimited(false);
                    anchor.setPause(Pause.DIMENSION_DISABLED);
                    continue;
                }
                anchor.setPause(Pause.NONE);
                boolean ok = isKnown(pos) || hasCapacity(placer);
                if (ok) {
                    rememberPlacer(pos, placer);
                    SableCompat.register(level, this, pos, offsets);
                }
                markLimited(level, anchor, pos, !ok);
                continue;
            }

            Pause pause = isDimensionDisabled(level) ? Pause.DIMENSION_DISABLED
                    : isOwnerAway(level, placer) ? Pause.OWNER_OFFLINE : Pause.NONE;
            if (pause != Pause.NONE) {
                sleep(level, pos, placer, offsets, anchor.isChart());
                limited.remove(pos);
                anchor.setLimited(false);
                anchor.setPause(pause);
                continue;
            }
            if (sleeping.remove(pos) != null) {
                setDirty();
            }
            anchor.setPause(Pause.NONE);

            boolean ok = isKnown(pos) || hasCapacity(placer);
            if (ok) {
                rememberPlacer(pos, placer);
                ChunkPos c = new ChunkPos(pos);
                setStatic(level, pos, AnchorShape.at(c.x, c.z, offsets));
            }
            markLimited(level, anchor, pos, !ok);
        }
    }

    private void markLimited(ServerLevel level, BrassAnchorBlockEntity anchor, BlockPos pos, boolean isLimited) {
        if (isLimited) {
            limited.add(pos.immutable());
        } else {
            limited.remove(pos);
        }
        boolean wasLimited = anchor.isLimited();
        anchor.setLimited(isLimited);
        if (wasLimited != isLimited) {
            announceToOwner(level, anchor.getPlacer(), pos, isLimited);
        }
    }

    /**
     * Hotbar-Meldung an den Besitzer, wenn sein Anker wegen eines Limits wartet oder wieder startet.
     * Nur fuer Besitzer, die gerade online sind, und nur, solange {@link AnchorConfig#announceLimitToOwner()} an ist.
     */
    private static void announceToOwner(ServerLevel level, @Nullable UUID owner, BlockPos pos, boolean isLimited) {
        if (owner == null || !AnchorConfig.announceLimitToOwner()) {
            return;
        }
        ServerPlayer player = level.getServer().getPlayerList().getPlayer(owner);
        if (player == null) {
            return;
        }
        if (isLimited) {
            player.displayClientMessage(Component.translatable("brassanchor.message.limited", pos.toShortString())
                    .withStyle(ChatFormatting.RED), true);
        } else {
            player.displayClientMessage(Component.translatable("brassanchor.message.resumed", pos.toShortString())
                    .withStyle(ChatFormatting.GREEN), true);
        }
    }

    // ------------------------------------------------------------------ Pausen: Besitzer offline, Dimension gesperrt

    private static boolean isDimensionDisabled(ServerLevel level) {
        return AnchorConfig.isDisabled(level.dimension().location());
    }

    /** Ist der Besitzer laenger als die Schonfrist abwesend? Immer nein ohne {@code requireOwnerOnline}. */
    private boolean isOwnerAway(ServerLevel level, @Nullable UUID owner) {
        if (owner == null || !AnchorConfig.requireOwnerOnline()) {
            return false;
        }
        if (level.getServer().getPlayerList().getPlayer(owner) != null) {
            if (awaySince.remove(owner) != null) {
                setDirty();
            }
            return false;
        }
        long time = level.getGameTime();
        Long since = awaySince.putIfAbsent(owner, time);
        if (since == null) {
            setDirty();
            since = time;
        }
        return time - since >= AnchorConfig.offlineGraceMinutes() * 60L * 20L;
    }

    private void sleep(ServerLevel level, BlockPos pos, @Nullable UUID placer, long[] offsets, boolean chart) {
        boolean freed = statics.containsKey(pos);
        removeStatic(level, pos);
        placers.remove(pos);
        sleeping.put(pos.immutable(), new Sleeper(placer, offsets, chart));
        setDirty();
        if (freed) {
            wakeLimited();
        }
    }

    /**
     * Alle 5 Sekunden und nach einer Config-Aenderung: Anker pausieren, deren Besitzer abwesend oder deren
     * Dimension gesperrt ist, und die anderen wieder starten. Das Aufwachen braucht keinen geladenen Chunk:
     * Position und Radius stehen in {@link #sleeping}.
     */
    private void applyPauses(ServerLevel level) {
        boolean disabled = isDimensionDisabled(level);
        for (BlockPos pos : statics.keySet().toArray(new BlockPos[0])) {
            UUID placer = placers.get(pos);
            if (disabled || isOwnerAway(level, placer)) {
                ChunkPos c = new ChunkPos(pos);
                long[] offsets = AnchorShape.relative(statics.get(pos), c.x, c.z);
                // Ein Quadrat ist fuer beide Ankerarten richtig; "chart" bestimmt nur die Grenzen beim Aufwachen
                boolean chart = level.isLoaded(pos) && level.getBlockEntity(pos) instanceof BrassAnchorBlockEntity be
                        ? be.isChart() : !isSquare(offsets);
                sleep(level, pos, placer, offsets, chart);
                if (level.isLoaded(pos)) {
                    pending.add(pos);
                }
            }
        }
        for (Map.Entry<UUID, Moving> e : new java.util.ArrayList<>(moving.entrySet())) {
            if (disabled || !e.getValue().ship && isOwnerAway(level, e.getValue().placer)) {
                removeMoving(level, e.getKey());
            }
        }
        if (disabled) {
            return;
        }
        for (Map.Entry<BlockPos, Sleeper> e : new java.util.ArrayList<>(sleeping.entrySet())) {
            Sleeper sleeper = e.getValue();
            if (isOwnerAway(level, sleeper.placer()) || !hasCapacity(sleeper.placer())) {
                continue;
            }
            BlockPos pos = e.getKey();
            sleeping.remove(pos);
            rememberPlacer(pos, sleeper.placer());
            ChunkPos c = new ChunkPos(pos);
            long[] offsets = sleeper.chart() ? AnchorShape.clampChart(sleeper.offsets())
                    : AnchorShape.clamp(sleeper.offsets(), AnchorConfig.maxRadius(), sleeper.offsets().length);
            setStatic(level, pos, AnchorShape.at(c.x, c.z, offsets));
            setDirty();
            // Ist der Chunk geladen, werden Zustand und Anzeige sofort nachgezogen, sonst beim Laden.
            pending.add(pos);
        }
    }

    private static boolean isSquare(long[] offsets) {
        int side = (int) Math.round(Math.sqrt(offsets.length));
        if (side * side != offsets.length || side % 2 == 0) {
            return false;
        }
        int r = side / 2;
        for (long o : offsets) {
            if (Math.abs(ChunkPos.getX(o)) > r || Math.abs(ChunkPos.getZ(o)) > r) {
                return false;
            }
        }
        return true;
    }

    /** Die Chunks eines stehenden Ankers (leer, wenn er nichts laedt). */
    public LongOpenHashSet chunksAt(BlockPos pos) {
        LongOpenHashSet chunks = statics.get(pos);
        return chunks == null ? new LongOpenHashSet() : new LongOpenHashSet(chunks);
    }

    public boolean knowsSleeping(BlockPos pos) {
        return sleeping.containsKey(pos);
    }

    /** Positionen und Besitzer der pausierten Anker. */
    public Map<BlockPos, UUID> sleepingAnchors() {
        Map<BlockPos, UUID> map = new HashMap<>();
        sleeping.forEach((pos, sleeper) -> map.put(pos, sleeper.placer()));
        return map;
    }

    private boolean isKnown(BlockPos pos) {
        return statics.containsKey(pos) || sableAnchors.containsKey(pos);
    }

    private void rememberPlacer(BlockPos pos, @Nullable UUID placer) {
        if (placer != null && !placer.equals(placers.put(pos.immutable(), placer))) {
            setDirty();
        }
    }

    /**
     * Darf noch ein Anker dazukommen? Gezaehlt werden stehende Anker, Anker auf Schiffen und (seit 0.2.0)
     * auch Anker auf Contraptions und Zuegen, sonst liesse sich das Limit ueber Contraptions umgehen.
     */
    private boolean hasCapacity(@Nullable UUID placer) {
        int max = AnchorConfig.maxAnchorsPerDimension();
        if (max > 0 && statics.size() + sableAnchors.size() + movingCount() >= max) {
            return false;
        }
        int perPlayer = AnchorConfig.maxAnchorsPerPlayer();
        return perPlayer <= 0 || placer == null || countOf(placer) < perPlayer;
    }

    /** Aktive Anker eines Spielers in dieser Dimension. */
    public int countOf(UUID placer) {
        int n = 0;
        for (Map.Entry<BlockPos, UUID> e : placers.entrySet()) {
            if (placer.equals(e.getValue()) && isKnown(e.getKey())) {
                n++;
            }
        }
        for (Moving m : moving.values()) {
            if (!m.ship && placer.equals(m.placer)) {
                n++;
            }
        }
        return n;
    }

    /** Alle 5 Minuten: Anker, deren Block auf unerwartetem Weg verschwunden ist, aufraeumen. */
    private void verifyStatics(ServerLevel level) {
        boolean freed = false;
        for (BlockPos pos : statics.keySet().toArray(new BlockPos[0])) {
            if (level.isLoaded(pos) && !(level.getBlockEntity(pos) instanceof BrassAnchorBlockEntity)) {
                removeStatic(level, pos);
                placers.remove(pos);
                freed = true;
            }
        }
        if (sleeping.keySet().removeIf(pos -> level.isLoaded(pos)
                && !(level.getBlockEntity(pos) instanceof BrassAnchorBlockEntity))) {
            setDirty();
        }
        limited.removeIf(pos -> level.isLoaded(pos) && !(level.getBlockEntity(pos) instanceof BrassAnchorBlockEntity));
        if (freed) {
            wakeLimited();
        }
    }

    // ------------------------------------------------------------------ stehende Anker

    private void setStatic(ServerLevel level, BlockPos pos, LongOpenHashSet wanted) {
        LongOpenHashSet current = statics.get(pos);
        if (current == null) {
            current = new LongOpenHashSet();
            statics.put(pos, current);
        }
        if (applyDiff(current, wanted, chunk -> AnchorTickets.force(level, pos, chunk, true),
                chunk -> AnchorTickets.force(level, pos, chunk, false))) {
            setDirty();
        }
        if (current.isEmpty()) {
            statics.remove(pos);
        }
    }

    private void removeStatic(ServerLevel level, BlockPos pos) {
        LongOpenHashSet current = statics.remove(pos);
        if (current != null) {
            for (LongIterator it = current.iterator(); it.hasNext(); ) {
                AnchorTickets.force(level, pos, it.nextLong(), false);
            }
            setDirty();
        }
    }

    public boolean knowsStatic(BlockPos pos) {
        return statics.containsKey(pos);
    }

    // ------------------------------------------------------------------ bewegte Anker

    /**
     * Setzt die Tickets eines bewegten Ankers auf ein Quadrat um {@code center}. Billig, wenn sich
     * nichts geaendert hat: dann wird nur der Zeitstempel erneuert.
     *
     * @return false, wenn ein neuer Contraption-Anker wegen eines Limits nicht laden darf
     */
    public boolean updateMoving(ServerLevel level, UUID owner, long center, int radius, boolean ship, @Nullable UUID placer) {
        return updateMoving(level, owner, center, AnchorShape.square(radius), ship, placer);
    }

    /** Wie oben, mit beliebiger Form (siehe {@link AnchorShape}). */
    public boolean updateMoving(ServerLevel level, UUID owner, long center, long[] offsets, boolean ship, @Nullable UUID placer) {
        if (isDimensionDisabled(level) || !ship && isOwnerAway(level, placer)) {
            removeMoving(level, owner);
            return false;
        }
        Moving m = moving.get(owner);
        if (m == null) {
            // Schiffs-Anker zaehlen schon ueber sableAnchors, Contraption-Anker hier.
            if (!ship && !hasCapacity(placer)) {
                return false;
            }
            m = new Moving();
            moving.put(owner, m);
        }
        m.lastSeen = level.getGameTime();
        m.ship = ship;
        if (placer != null) {
            m.placer = placer;
        }
        if (m.center == center && java.util.Arrays.equals(m.offsets, offsets)) {
            return true;
        }
        m.center = center;
        m.offsets = offsets;
        LongOpenHashSet wanted = AnchorShape.at(ChunkPos.getX(center), ChunkPos.getZ(center), offsets);
        if (applyDiff(m.chunks, wanted, chunk -> AnchorTickets.force(level, owner, chunk, true),
                chunk -> AnchorTickets.force(level, owner, chunk, false))) {
            setDirty();
        }
        return true;
    }

    /**
     * Lebenszeichen eines bewegten Ankers, der seinen Chunk nicht gewechselt hat.
     *
     * @return false, wenn der Anker nicht (mehr) bekannt ist und sich neu anmelden muss
     */
    public boolean touchMoving(ServerLevel level, UUID owner) {
        Moving m = moving.get(owner);
        if (m == null) {
            return false;
        }
        m.lastSeen = level.getGameTime();
        return true;
    }

    public void removeMoving(ServerLevel level, UUID owner) {
        Moving m = moving.remove(owner);
        if (m != null) {
            for (LongIterator it = m.chunks.iterator(); it.hasNext(); ) {
                AnchorTickets.force(level, owner, it.nextLong(), false);
            }
            setDirty();
            if (!m.ship) {
                wakeLimited();
            }
        }
    }

    /** Name eines Contraption-Ankers fuer die Liste. */
    public void setMovingName(UUID owner, @Nullable String name) {
        Moving m = moving.get(owner);
        if (m != null && !java.util.Objects.equals(m.name, name)) {
            m.name = name;
            setDirty();
        }
    }

    @Nullable
    public String nameAt(BlockPos pos) {
        return names.get(pos);
    }

    public boolean knowsMoving(UUID owner) {
        return moving.containsKey(owner);
    }

    private void expireMoving(ServerLevel level, long time) {
        Iterator<Map.Entry<UUID, Moving>> it = moving.entrySet().iterator();
        while (it.hasNext()) {
            Map.Entry<UUID, Moving> e = it.next();
            Moving m = e.getValue();
            if (m.lastSeen < 0) {
                // Frisch aus dem Speicher geladen: Gnadenfrist, bis die Contraption wieder tickt.
                m.lastSeen = time;
            } else if (time - m.lastSeen > MOVING_TIMEOUT) {
                for (LongIterator ci = m.chunks.iterator(); ci.hasNext(); ) {
                    AnchorTickets.force(level, e.getKey(), ci.nextLong(), false);
                }
                it.remove();
                setDirty();
                if (!m.ship) {
                    wakeLimited();
                }
            }
        }
    }

    // ------------------------------------------------------------------ Hilfen

    @FunctionalInterface
    private interface ChunkAction {
        void apply(long chunk);
    }

    /** Bringt {@code current} auf {@code wanted}. Gibt zurueck, ob sich etwas geaendert hat. */
    private static boolean applyDiff(LongOpenHashSet current, LongOpenHashSet wanted, ChunkAction add, ChunkAction remove) {
        boolean changed = false;
        // Erst neue Chunks setzen, dann alte loesen: so faellt ein Chunk, der in beiden liegt,
        // nie kurz aus dem geladenen Bereich.
        for (LongIterator it = wanted.iterator(); it.hasNext(); ) {
            long c = it.nextLong();
            if (current.add(c)) {
                add.apply(c);
                changed = true;
            }
        }
        for (LongIterator it = current.iterator(); it.hasNext(); ) {
            long c = it.nextLong();
            if (!wanted.contains(c)) {
                it.remove();
                remove.apply(c);
                changed = true;
            }
        }
        return changed;
    }

    // ------------------------------------------------------------------ Statistik (/brassanchor)

    public int staticCount() {
        return statics.size();
    }

    /** Anker auf Contraptions und Zuegen (ohne Sable-Schiffe, die zaehlt {@link #sableCount()}). */
    public int movingCount() {
        int n = 0;
        for (Moving m : moving.values()) {
            if (!m.ship) {
                n++;
            }
        }
        return n;
    }

    public int sableCount() {
        return sableAnchors.size();
    }

    public int loadedChunkCount() {
        LongOpenHashSet all = new LongOpenHashSet();
        statics.values().forEach(all::addAll);
        moving.values().forEach(m -> all.addAll(m.chunks));
        return all.size();
    }

    public Set<BlockPos> staticPositions() {
        return statics.keySet();
    }

    public Set<BlockPos> sablePositions() {
        return sableAnchors.keySet();
    }

    @Nullable
    public UUID placerAt(BlockPos pos) {
        return placers.get(pos);
    }

    /** Anker auf Contraptions und Zuegen mit ihrer aktuellen Position. */
    public java.util.List<MovingInfo> movingAnchors() {
        java.util.List<MovingInfo> list = new java.util.ArrayList<>();
        for (Moving m : moving.values()) {
            if (!m.ship && m.center != Long.MIN_VALUE) {
                list.add(new MovingInfo(ChunkPos.getX(m.center), ChunkPos.getZ(m.center), m.placer, m.name));
            }
        }
        return list;
    }

    // ------------------------------------------------------------------ Speichern

    private static AnchorManager load(CompoundTag tag, HolderLookup.Provider registries) {
        AnchorManager m = new AnchorManager();
        for (Tag t : tag.getList("Static", Tag.TAG_COMPOUND)) {
            CompoundTag c = (CompoundTag) t;
            LongOpenHashSet chunks = new LongOpenHashSet(c.getLongArray("Chunks"));
            if (!chunks.isEmpty()) {
                BlockPos pos = BlockPos.of(c.getLong("Pos"));
                m.statics.put(pos, chunks);
                if (c.hasUUID("Placer")) {
                    m.placers.put(pos, c.getUUID("Placer"));
                }
            }
        }
        for (Tag t : tag.getList("Sleeping", Tag.TAG_COMPOUND)) {
            CompoundTag c = (CompoundTag) t;
            // Bis 0.5.0 stand hier nur der Radius
            long[] offsets = c.contains("Offsets") ? c.getLongArray("Offsets") : AnchorShape.square(c.getInt("Radius"));
            m.sleeping.put(BlockPos.of(c.getLong("Pos")),
                    new Sleeper(c.hasUUID("Placer") ? c.getUUID("Placer") : null, offsets, c.getBoolean("Chart")));
        }
        for (Tag t : tag.getList("Names", Tag.TAG_COMPOUND)) {
            CompoundTag c = (CompoundTag) t;
            m.names.put(BlockPos.of(c.getLong("Pos")), c.getString("Name"));
        }
        for (Tag t : tag.getList("Away", Tag.TAG_COMPOUND)) {
            CompoundTag c = (CompoundTag) t;
            m.awaySince.put(c.getUUID("Id"), c.getLong("Since"));
        }
        for (Tag t : tag.getList("Moving", Tag.TAG_COMPOUND)) {
            CompoundTag c = (CompoundTag) t;
            Moving mv = new Moving();
            mv.chunks.addAll(new LongOpenHashSet(c.getLongArray("Chunks")));
            mv.ship = c.getBoolean("Ship");
            if (c.hasUUID("Placer")) {
                mv.placer = c.getUUID("Placer");
            }
            if (c.contains("Name")) {
                mv.name = c.getString("Name");
            }
            if (c.hasUUID("Id") && !mv.chunks.isEmpty()) {
                m.moving.put(c.getUUID("Id"), mv);
            }
        }
        return m;
    }

    @Override
    public CompoundTag save(CompoundTag tag, HolderLookup.Provider registries) {
        ListTag statics = new ListTag();
        this.statics.forEach((pos, chunks) -> {
            CompoundTag c = new CompoundTag();
            c.putLong("Pos", pos.asLong());
            c.putLongArray("Chunks", chunks.toLongArray());
            UUID placer = placers.get(pos);
            if (placer != null) {
                c.putUUID("Placer", placer);
            }
            statics.add(c);
        });
        tag.put("Static", statics);

        ListTag sleepers = new ListTag();
        sleeping.forEach((pos, sleeper) -> {
            CompoundTag c = new CompoundTag();
            c.putLong("Pos", pos.asLong());
            if (sleeper.placer() != null) {
                c.putUUID("Placer", sleeper.placer());
            }
            c.putLongArray("Offsets", sleeper.offsets());
            c.putBoolean("Chart", sleeper.chart());
            sleepers.add(c);
        });
        tag.put("Sleeping", sleepers);

        ListTag named = new ListTag();
        names.forEach((pos, name) -> {
            CompoundTag c = new CompoundTag();
            c.putLong("Pos", pos.asLong());
            c.putString("Name", name);
            named.add(c);
        });
        tag.put("Names", named);

        ListTag away = new ListTag();
        awaySince.forEach((id, since) -> {
            CompoundTag c = new CompoundTag();
            c.putUUID("Id", id);
            c.putLong("Since", since);
            away.add(c);
        });
        tag.put("Away", away);

        ListTag moving = new ListTag();
        this.moving.forEach((id, m) -> {
            CompoundTag c = new CompoundTag();
            c.putUUID("Id", id);
            c.putLongArray("Chunks", m.chunks.toLongArray());
            if (m.ship) {
                c.putBoolean("Ship", true);
            }
            if (m.placer != null) {
                c.putUUID("Placer", m.placer);
            }
            if (m.name != null) {
                c.putString("Name", m.name);
            }
            moving.add(c);
        });
        tag.put("Moving", moving);
        return tag;
    }
}
