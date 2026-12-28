package io.github.blaublue1303.brassanchor.command;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

import org.jetbrains.annotations.Nullable;

import com.mojang.authlib.GameProfile;
import com.mojang.brigadier.CommandDispatcher;
import com.mojang.brigadier.arguments.StringArgumentType;
import com.mojang.brigadier.exceptions.CommandSyntaxException;

import io.github.blaublue1303.brassanchor.AnchorConfig;
import io.github.blaublue1303.brassanchor.loading.AnchorManager;
import net.minecraft.ChatFormatting;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.commands.SharedSuggestionProvider;
import net.minecraft.commands.arguments.DimensionArgument;

import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.ClickEvent;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.HoverEvent;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;

/**
 * /brassanchor list [dimension &lt;id&gt; | owner &lt;name&gt;]: zeigt pro Dimension alle aktiven Anker (stehend,
 * auf Contraptions und Zuegen, auf Schiffen) mit Position und Besitzer. Mit einem Filter nur die Anker einer
 * Dimension oder eines Besitzers. {@code /brassanchor mine} zeigt jedem Spieler ohne OP-Rechte die eigenen Anker.
 * Ein Klick auf eine Position schlaegt einen Teleport-Befehl vor (OP-Level 2).
 */
public final class AnchorCommand {
    private static final int MAX_LINES = 20;

    private AnchorCommand() {}

    public static void register(CommandDispatcher<CommandSourceStack> dispatcher) {
        dispatcher.register(Commands.literal("brassanchor")
                .then(Commands.literal("mine")
                        .executes(ctx -> mine(ctx.getSource())))
                .then(Commands.literal("list")
                        .requires(src -> src.hasPermission(2))
                        .executes(ctx -> list(ctx.getSource(), null, null))
                        .then(Commands.literal("dimension")
                                .then(Commands.argument("dimension", DimensionArgument.dimension())
                                        .executes(ctx -> list(ctx.getSource(),
                                                DimensionArgument.getDimension(ctx, "dimension"), null))))
                        .then(Commands.literal("owner")
                                .then(Commands.argument("player", StringArgumentType.word())
                                        .suggests((ctx, builder) -> SharedSuggestionProvider.suggest(
                                                ctx.getSource().getOnlinePlayerNames(), builder))
                                        .executes(ctx -> listOwner(ctx.getSource(),
                                                StringArgumentType.getString(ctx, "player")))))));
    }

    private static int mine(CommandSourceStack src) throws CommandSyntaxException {
        ServerPlayer player = src.getPlayerOrException();
        int total = list(src, null, player.getUUID());
        int max = AnchorConfig.maxAnchorsPerPlayer();
        if (max > 0) {
            ServerLevel level = player.serverLevel();
            int used = AnchorManager.get(level).countOf(player.getUUID());
            src.sendSuccess(() -> Component.translatable("brassanchor.command.limit", used, max), false);
        }
        return total;
    }

    private static int listOwner(CommandSourceStack src, String name) {
        UUID owner = resolveOwner(src.getServer(), name);
        if (owner == null) {
            src.sendFailure(Component.translatable("brassanchor.command.unknown_player", name));
            return 0;
        }
        return list(src, null, owner);
    }

    /** Eine Zeile der Liste: Art des Ankers, Position und Besitzer. */
    private record Row(String kindKey, BlockPos pos, @Nullable UUID placer, @Nullable String name) {}

    private static int list(CommandSourceStack src, @Nullable ServerLevel only, @Nullable UUID owner) {
        MinecraftServer server = src.getServer();
        boolean filtered = owner != null;

        int total = 0;
        Iterable<ServerLevel> levels = only != null ? List.of(only) : server.getAllLevels();
        for (ServerLevel level : levels) {
            AnchorManager m = AnchorManager.get(level);
            List<Row> rows = new ArrayList<>();
            int standing = 0;
            int ships = 0;
            int moving = 0;
            for (BlockPos pos : m.staticPositions()) {
                UUID placer = m.placerAt(pos);
                if (matches(owner, placer)) {
                    rows.add(new Row("brassanchor.command.standing", pos, placer, m.nameAt(pos)));
                    standing++;
                }
            }
            for (BlockPos pos : m.sablePositions()) {
                UUID placer = m.placerAt(pos);
                if (matches(owner, placer)) {
                    rows.add(new Row("brassanchor.command.ship", pos, placer, m.nameAt(pos)));
                    ships++;
                }
            }
            for (AnchorManager.MovingInfo info : m.movingAnchors()) {
                if (matches(owner, info.placer())) {
                    BlockPos center = new BlockPos(info.chunkX() * 16 + 8, level.getSeaLevel(), info.chunkZ() * 16 + 8);
                    rows.add(new Row("brassanchor.command.moving", center, info.placer(), info.name()));
                    moving++;
                }
            }
            m.sleepingAnchors().forEach((pos, placer) -> {
                if (matches(owner, placer)) {
                    rows.add(new Row("brassanchor.command.paused", pos, placer, m.nameAt(pos)));
                }
            });
            if (rows.isEmpty()) {
                continue;
            }
            total += rows.size();
            String dim = level.dimension().location().toString();
            int standingN = standing;
            int movingN = moving;
            int shipsN = ships;
            if (filtered) {
                src.sendSuccess(() -> Component.translatable("brassanchor.command.level_filtered",
                        dim, standingN, movingN, shipsN).withStyle(ChatFormatting.GOLD), false);
            } else {
                int chunks = m.loadedChunkCount();
                src.sendSuccess(() -> Component.translatable("brassanchor.command.level",
                        dim, standingN, movingN, shipsN, chunks).withStyle(ChatFormatting.GOLD), false);
            }

            int[] shown = {0};
            for (Row row : rows) {
                if (!line(src, shown, () -> entry(dim, row, server, src.hasPermission(2)))) {
                    break;
                }
            }
        }
        if (total == 0) {
            src.sendSuccess(() -> Component.translatable(filtered
                    ? "brassanchor.command.none_filtered" : "brassanchor.command.none"), false);
        }
        return total;
    }

    /** Passt der Anker zum Besitzer-Filter? Ohne Filter passt jeder. */
    private static boolean matches(@Nullable UUID owner, @Nullable UUID placer) {
        return owner == null || owner.equals(placer);
    }

    /** Besitzer per Name: zuerst die Spieler, die gerade online sind, dann der Profil-Cache des Servers. */
    @Nullable
    private static UUID resolveOwner(MinecraftServer server, String name) {
        ServerPlayer online = server.getPlayerList().getPlayerByName(name);
        if (online != null) {
            return online.getUUID();
        }
        var cache = server.getProfileCache();
        return cache == null ? null : cache.get(name).map(GameProfile::getId).orElse(null);
    }

    /** Schreibt eine Zeile, solange das Limit nicht erreicht ist. */
    private static boolean line(CommandSourceStack src, int[] shown, java.util.function.Supplier<Component> text) {
        if (shown[0]++ >= MAX_LINES) {
            src.sendSuccess(() -> Component.literal("  ..."), false);
            return false;
        }
        src.sendSuccess(text, false);
        return true;
    }

    private static Component entry(String dim, Row row, MinecraftServer server, boolean teleport) {
        BlockPos pos = row.pos();
        String tp = "/execute in " + dim + " run tp @s " + pos.getX() + " " + (pos.getY() + 1) + " " + pos.getZ();
        MutableComponent coords = Component.literal(pos.toShortString()).withStyle(style -> !teleport ? style.withColor(ChatFormatting.AQUA) : style
                .withColor(ChatFormatting.AQUA)
                .withClickEvent(new ClickEvent(ClickEvent.Action.SUGGEST_COMMAND, tp))
                .withHoverEvent(new HoverEvent(HoverEvent.Action.SHOW_TEXT, Component.translatable("brassanchor.command.teleport"))));
        return Component.literal("  ").append(Component.translatable(row.kindKey()).withStyle(ChatFormatting.GRAY))
                .append(row.name() == null ? "" : " " + row.name()).append(" ").append(coords)
                .append(Component.literal(" " + ownerName(server, row.placer())).withStyle(ChatFormatting.DARK_GRAY));
    }

    private static String ownerName(MinecraftServer server, @Nullable UUID placer) {
        if (placer == null) {
            return "";
        }
        var cache = server.getProfileCache();
        String name = cache == null ? null : cache.get(placer).map(GameProfile::getName).orElse(null);
        return "(" + (name != null ? name : placer.toString().substring(0, 8)) + ")";
    }
}
