package io.github.blaublue1303.brassanchor.gametest;

import dev.ryanhcode.sable.api.SubLevelAssemblyHelper;
import dev.ryanhcode.sable.companion.math.BoundingBox3i;
import dev.ryanhcode.sable.sublevel.ServerSubLevel;
import io.github.blaublue1303.brassanchor.BrassAnchor;
import io.github.blaublue1303.brassanchor.ModContent;
import io.github.blaublue1303.brassanchor.block.BrassAnchorBlockEntity;
import io.github.blaublue1303.brassanchor.loading.AnchorManager;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.level.block.Blocks;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

/** Baut ein kleines Schiff mit Anker. Nur laden, wenn Sable installiert ist. */
final class SableShipTest {
    private SableShipTest() {}

    static boolean supported() {
        try {
            Class.forName("dev.ryanhcode.sable.api.sublevel.ticket.SubLevelLoadingTicketType", false,
                    SableShipTest.class.getClassLoader());
            return true;
        } catch (ClassNotFoundException e) {
            return false;
        }
    }

    static void run(GameTestHelper helper) {
        BlockPos deck = new BlockPos(1, 3, 1);
        helper.setBlock(deck, Blocks.IRON_BLOCK);
        helper.setBlock(deck.above(), ModContent.BRASS_ANCHOR.get().defaultBlockState());
        BlockPos deckAbs = helper.absolutePos(deck);
        BlockPos anchorAbs = deckAbs.above();
        UUID player = UUID.randomUUID();
        AnchorManager manager = AnchorManager.get(helper.getLevel());
        ((BrassAnchorBlockEntity) helper.getLevel().getBlockEntity(anchorAbs)).setPlacer(player);
        manager.requestUpdate(anchorAbs);
        ServerSubLevel[] ship = new ServerSubLevel[1];

        helper.runAfterDelay(3, () -> {
            helper.assertTrue(manager.knowsStatic(anchorAbs), "anchor should load before assembly");
            List<BlockPos> blocks = new ArrayList<>(List.of(deckAbs, anchorAbs));
            ship[0] = SubLevelAssemblyHelper.assembleBlocks(helper.getLevel(), deckAbs, blocks,
                    new BoundingBox3i(deckAbs, anchorAbs));
        });
        helper.runAfterDelay(30, () -> {
            helper.assertFalse(manager.knowsStatic(anchorAbs), "the old position must be released after assembly");
            List<BlockPos> onShip = manager.sablePositions().stream()
                    .filter(p -> player.equals(manager.placerAt(p))).toList();
            helper.assertTrue(onShip.size() == 1, "anchor should be registered on the ship, got " + onShip);
            helper.assertTrue(manager.countOf(player) == 1, "the ship anchor counts once, got " + manager.countOf(player));
            BrassAnchor.LOGGER.info("Sable ship test: anchor registered at {}", onShip.get(0));
            helper.getLevel().setBlock(onShip.get(0), Blocks.AIR.defaultBlockState(), 3);
        });
        helper.runAfterDelay(60, () -> {
            helper.assertTrue(manager.countOf(player) == 0, "breaking the anchor on the ship frees it");
            helper.succeed();
        });
    }
}
