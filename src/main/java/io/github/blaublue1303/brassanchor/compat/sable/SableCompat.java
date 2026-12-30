package io.github.blaublue1303.brassanchor.compat.sable;

import dev.ryanhcode.sable.Sable;
import dev.ryanhcode.sable.api.sublevel.ServerSubLevelContainer;
import dev.ryanhcode.sable.api.sublevel.SubLevelContainer;
import dev.ryanhcode.sable.sublevel.ServerSubLevel;
import dev.ryanhcode.sable.sublevel.SubLevel;
import io.github.blaublue1303.brassanchor.BrassAnchor;
import io.github.blaublue1303.brassanchor.loading.AnchorManager;
import com.mojang.serialization.Codec;
import net.minecraft.core.BlockPos;
import net.minecraft.core.SectionPos;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.Mth;
import net.minecraft.world.level.ChunkPos;

import java.nio.ByteBuffer;
import java.util.Iterator;
import java.util.Map;
import java.util.UUID;

/**
 * Unterstuetzung fuer Sable (Physik-Schiffe, z. B. Create: Aeronautics).
 *
 * Diese Klasse wird nur geladen, wenn Sable installiert ist. Sie nutzt nur API, die es seit
 * Sable 1.0 gibt; alles Neuere liegt in eigenen Klassen und wird vorher geprueft.
 *
 * Ein Anker auf einem Schiff macht zwei Dinge:
 *  1. Er laedt per NeoForge-Ticket ein Quadrat mit dem eingestellten Radius um das Schiff, damit das
 *     Schiff selbst und Maschinen und Tiere in der Umgebung weiterlaufen. Das wird alle 10 Ticks
 *     nachgefuehrt. Das funktioniert mit jeder Sable-Version.
 *  2. Ab Sable 2.0 gibt er dem Schiff zusaetzlich ein Sable-Lade-Ticket ({@link SableTickets}). Damit
 *     haelt Sable das Schiff selbst geladen, auch ueber Server-Neustarts hinweg.
 *
 * Sollte eine kuenftige oder sehr alte Sable-Version trotzdem nicht passen, faengt jede Methode
 * Linkage-Fehler ab und schaltet nur die Sable-Unterstuetzung ab, statt das Spiel abstuerzen zu lassen.
 */
public final class SableCompat {
    /** true, wenn das installierte Sable Lade-Tickets kennt (ab 2.0.0). */
    private static boolean tickets;

    private SableCompat() {}

    private static final class ShipAnchor {
        UUID subLevelId;
        UUID owner;
        long[] offsets;
    }

    /**
     * Wird im Mod-Konstruktor aufgerufen. Gibt false zurueck, wenn Sable gar nicht nutzbar ist.
     * Der Ticket-Typ muss registriert sein, bevor Sable seine gespeicherten Tickets liest.
     */
    public static boolean init() {
        try {
            // Einmal die Grund-API anfassen, damit eine voellig fremde Sable-Version hier auffaellt.
            ClassLoader loader = SableCompat.class.getClassLoader();
            Class.forName("dev.ryanhcode.sable.Sable", false, loader);
            Class.forName("dev.ryanhcode.sable.api.sublevel.SubLevelContainer", false, loader);
        } catch (ReflectiveOperationException | LinkageError e) {
            BrassAnchor.LOGGER.warn("Sable gefunden, aber die API passt nicht. Anker auf Schiffen verhalten sich wie normale Anker.", e);
            return false;
        }
        if (ticketsAvailable()) {
            try {
                SableTickets.init();
                tickets = true;
            } catch (LinkageError | RuntimeException e) {
                BrassAnchor.LOGGER.warn("Sable-Lade-Tickets konnten nicht eingerichtet werden, nutze einfache Schiffs-Unterstuetzung", e);
            }
        }
        if (!tickets) {
            BrassAnchor.LOGGER.info("Aeltere Sable-Version (vor 2.0): Schiffe werden ueber die Chunks um das Schiff geladen gehalten");
        }
        return true;
    }

    public static boolean isOnShip(ServerLevel level, BlockPos pos) {
        try {
            return Sable.HELPER.getContaining(level, pos) instanceof ServerSubLevel;
        } catch (LinkageError e) {
            fail(e);
            return false;
        }
    }

    /** Der Chunk in der Welt, in dem der Block gerade ist (auf einem Schiff dessen Position). */
    public static long worldChunk(ServerLevel level, BlockPos pos) {
        try {
            if (Sable.HELPER.getContaining(level, pos) instanceof ServerSubLevel ship) {
                var position = ship.logicalPose().position();
                return ChunkPos.asLong(SectionPos.blockToSectionCoord(Mth.floor(position.x())),
                        SectionPos.blockToSectionCoord(Mth.floor(position.z())));
            }
        } catch (LinkageError e) {
            fail(e);
        }
        return new ChunkPos(pos).toLong();
    }

    public static void register(ServerLevel level, AnchorManager manager, BlockPos pos, long[] offsets) {
        try {
            doRegister(level, manager, pos, offsets);
        } catch (LinkageError e) {
            fail(e);
        }
    }

    public static void unregister(ServerLevel level, AnchorManager manager, BlockPos pos) {
        try {
            doUnregister(level, manager, pos);
        } catch (LinkageError e) {
            fail(e);
        }
    }

    /** Alle 10 Ticks: Umgebung der Schiffe nachfuehren. */
    public static void tick(ServerLevel level, AnchorManager manager) {
        try {
            doTick(level, manager);
        } catch (LinkageError e) {
            fail(e);
        }
    }

    /** Prueft ohne die Klassen zu laden, ob das installierte Sable Lade-Tickets kennt. */
    static boolean ticketsAvailable() {
        try {
            ClassLoader loader = SableCompat.class.getClassLoader();
            Class<?> type = Class.forName("dev.ryanhcode.sable.api.sublevel.ticket.SubLevelLoadingTicketType", false, loader);
            Class<?> container = Class.forName("dev.ryanhcode.sable.api.sublevel.ServerSubLevelContainer", false, loader);
            Class<?> ship = Class.forName("dev.ryanhcode.sable.sublevel.ServerSubLevel", false, loader);
            // Generischer Schluessel T wird zu Object
            container.getMethod("addForceLoadTicket", ship, type, Object.class);
            container.getMethod("removeForceLoadTicket", ship, type, Object.class);
            type.getMethod("create", ResourceLocation.class, Codec.class);
            return true;
        } catch (ReflectiveOperationException | LinkageError e) {
            return false;
        }
    }

    /** Sable passt nicht zu dieser Mod-Version: Sable-Teil abschalten, Rest laeuft weiter. */
    private static void fail(LinkageError e) {
        if (BrassAnchor.isSableLoaded()) {
            BrassAnchor.LOGGER.error("Sable-Unterstuetzung wegen inkompatibler Sable-Version abgeschaltet", e);
            BrassAnchor.disableSable();
        }
    }

    private static void doRegister(ServerLevel level, AnchorManager manager, BlockPos pos, long[] offsets) {
        if (!(Sable.HELPER.getContaining(level, pos) instanceof ServerSubLevel ship)) {
            return;
        }
        ServerSubLevelContainer container = SubLevelContainer.getContainer(level);
        if (container == null) {
            return;
        }
        ShipAnchor anchor = manager.sableAnchors.get(pos) instanceof ShipAnchor a ? a : null;
        if (anchor != null && !anchor.subLevelId.equals(ship.getUniqueId())) {
            unregister(level, manager, pos);
            anchor = null;
        }
        if (anchor == null) {
            anchor = new ShipAnchor();
            anchor.subLevelId = ship.getUniqueId();
            anchor.owner = ownerId(ship.getUniqueId(), pos);
            manager.sableAnchors.put(pos.immutable(), anchor);
        }
        anchor.offsets = offsets;
        if (tickets) {
            SableTickets.add(container, ship, pos.immutable());
        }
        updateSurroundings(level, manager, ship, anchor);
    }

    private static void doUnregister(ServerLevel level, AnchorManager manager, BlockPos pos) {
        if (!(manager.sableAnchors.remove(pos) instanceof ShipAnchor anchor)) {
            return;
        }
        manager.removeMoving(level, anchor.owner);
        ServerSubLevelContainer container = SubLevelContainer.getContainer(level);
        if (tickets && container != null && container.getSubLevel(anchor.subLevelId) instanceof ServerSubLevel ship) {
            SableTickets.remove(container, ship, pos);
        }
    }

    private static void doTick(ServerLevel level, AnchorManager manager) {
        ServerSubLevelContainer container = SubLevelContainer.getContainer(level);
        if (container == null) {
            return;
        }
        boolean freed = false;
        Iterator<Map.Entry<BlockPos, Object>> it = manager.sableAnchors.entrySet().iterator();
        while (it.hasNext()) {
            Map.Entry<BlockPos, Object> e = it.next();
            if (!(e.getValue() instanceof ShipAnchor anchor)) {
                continue;
            }
            SubLevel sub = container.getSubLevel(anchor.subLevelId);
            if (!(sub instanceof ServerSubLevel ship) || ship.isRemoved()) {
                // Schiff zerlegt oder entfernt: Der Block ist dann wieder in der Welt bzw. weg und
                // meldet sich ueber seinen Block-Entity selbst neu an.
                manager.removeMoving(level, anchor.owner);
                it.remove();
                freed = true;
                continue;
            }
            updateSurroundings(level, manager, ship, anchor);
        }
        if (freed) {
            manager.wakeLimited();
        }
    }

    private static void updateSurroundings(ServerLevel level, AnchorManager manager, ServerSubLevel ship, ShipAnchor anchor) {
        var position = ship.logicalPose().position();
        long chunk = ChunkPos.asLong(SectionPos.blockToSectionCoord(Mth.floor(position.x())),
                SectionPos.blockToSectionCoord(Mth.floor(position.z())));
        manager.updateMoving(level, anchor.owner, chunk, anchor.offsets, true, null);
    }

    private static UUID ownerId(UUID shipId, BlockPos pos) {
        ByteBuffer buf = ByteBuffer.allocate(25);
        buf.put((byte) 's');
        buf.putLong(shipId.getMostSignificantBits());
        buf.putLong(shipId.getLeastSignificantBits());
        buf.putLong(pos.asLong());
        return UUID.nameUUIDFromBytes(buf.array());
    }
}
