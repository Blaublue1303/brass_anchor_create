package io.github.blaublue1303.brassanchor.compat.sable;

import dev.ryanhcode.sable.api.sublevel.ServerSubLevelContainer;
import dev.ryanhcode.sable.api.sublevel.ticket.SubLevelLoadingTicketType;
import dev.ryanhcode.sable.sublevel.ServerSubLevel;
import io.github.blaublue1303.brassanchor.BrassAnchor;
import net.minecraft.core.BlockPos;

/**
 * Sable-Lade-Tickets fuer Schiffe. Die Ticket-API gibt es erst ab Sable 2.0.0.
 *
 * Diese Klasse wird nur angefasst, wenn {@link SableCompat#ticketsAvailable()} beim Start festgestellt hat, dass die
 * API vorhanden ist. Mit aelteren Sable-Versionen wird sie nie geladen und kann daher auch keinen
 * Absturz ausloesen.
 */
final class SableTickets {
    private static SubLevelLoadingTicketType<BlockPos> ticketType;

    private SableTickets() {}

    static void init() {
        ticketType = SubLevelLoadingTicketType.create(BrassAnchor.id("anchor"), BlockPos.CODEC);
    }

    static void add(ServerSubLevelContainer container, ServerSubLevel ship, BlockPos pos) {
        container.addForceLoadTicket(ship, ticketType, pos);
    }

    static void remove(ServerSubLevelContainer container, ServerSubLevel ship, BlockPos pos) {
        container.removeForceLoadTicket(ship, ticketType, pos);
    }
}
