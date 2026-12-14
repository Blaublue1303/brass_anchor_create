package io.github.blaublue1303.brassanchor.command;

import java.util.UUID;

import org.jetbrains.annotations.Nullable;

import com.mojang.authlib.GameProfile;
import com.mojang.brigadier.CommandDispatcher;

import io.github.blaublue1303.brassanchor.loading.AnchorManager;
import net.minecraft.ChatFormatting;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.ClickEvent;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.HoverEvent;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;

/**
 * /brassanchor list: zeigt pro Dimension alle aktiven Anker (stehend, auf Contraptions und Zuegen, auf Schiffen)
 * mit Position und Besitzer. Ein Klick auf eine Position schlaegt einen Teleport-Befehl vor (OP-Level 2).
 */
public final class AnchorCommand {
    private static final int MAX_LINES = 20;

    private AnchorCommand() {}

    public static void register(CommandDispatcher<CommandSourceStack> dispatcher) {
        dispatcher.register(Commands.literal("brassanchor")
                .requires(src -> src.hasPermission(2))
                .then(Commands.literal("list").executes(ctx -> {
                    CommandSourceStack src = ctx.getSource();
                    MinecraftServer server = src.getServer();
                    int total = 0;
                    for (ServerLevel level : server.getAllLevels()) {
                        AnchorManager m = AnchorManager.get(level);
                        int anchors = m.staticCount() + m.sableCount() + m.movingCount();
                        if (anchors == 0) {
                            continue;
                        }
                        total += anchors;
                        String dim = level.dimension().location().toString();
                        src.sendSuccess(() -> Component.translatable("brassanchor.command.level",
                                dim, m.staticCount(), m.movingCount(),
                                m.sableCount(), m.loadedChunkCount()).withStyle(ChatFormatting.GOLD), false);

                        int[] shown = {0};
                        for (BlockPos pos : m.staticPositions()) {
                            if (!line(src, shown, () -> entry(server, dim, "brassanchor.command.standing", pos, m.placerAt(pos)))) {
                                break;
                            }
                        }
                        for (BlockPos pos : m.sablePositions()) {
                            if (!line(src, shown, () -> entry(server, dim, "brassanchor.command.ship", pos, m.placerAt(pos)))) {
                                break;
                            }
                        }
                        for (AnchorManager.MovingInfo info : m.movingAnchors()) {
                            BlockPos center = new BlockPos(info.chunkX() * 16 + 8, level.getSeaLevel(), info.chunkZ() * 16 + 8);
                            if (!line(src, shown, () -> entry(server, dim, "brassanchor.command.moving", center, info.placer()))) {
                                break;
                            }
                        }
                    }
                    if (total == 0) {
                        src.sendSuccess(() -> Component.translatable("brassanchor.command.none"), false);
                    }
                    return total;
                })));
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

    private static Component entry(MinecraftServer server, String dim, String kindKey, BlockPos pos, @Nullable UUID placer) {
        String tp = "/execute in " + dim + " run tp @s " + pos.getX() + " " + (pos.getY() + 1) + " " + pos.getZ();
        MutableComponent coords = Component.literal(pos.toShortString()).withStyle(style -> style
                .withColor(ChatFormatting.AQUA)
                .withClickEvent(new ClickEvent(ClickEvent.Action.SUGGEST_COMMAND, tp))
                .withHoverEvent(new HoverEvent(HoverEvent.Action.SHOW_TEXT, Component.translatable("brassanchor.command.teleport"))));
        return Component.literal("  ").append(Component.translatable(kindKey).withStyle(ChatFormatting.GRAY))
                .append(" ").append(coords)
                .append(Component.literal(" " + ownerName(server, placer)).withStyle(ChatFormatting.DARK_GRAY));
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
