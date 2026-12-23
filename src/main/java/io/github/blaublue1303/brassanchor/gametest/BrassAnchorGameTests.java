package io.github.blaublue1303.brassanchor.gametest;

import java.util.UUID;

import io.github.blaublue1303.brassanchor.AnchorConfig;
import io.github.blaublue1303.brassanchor.BrassAnchor;
import io.github.blaublue1303.brassanchor.ModContent;
import io.github.blaublue1303.brassanchor.block.BrassAnchorBlock;
import io.github.blaublue1303.brassanchor.block.BrassAnchorBlockEntity;
import io.github.blaublue1303.brassanchor.loading.AnchorManager;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.block.Blocks;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/**
 * Automatische Tests, die in der CI auf einem Game-Test-Server laufen ({@code ./gradlew runGameTestServer}).
 * Sie laufen nur, wenn der Namespace {@code brassanchor} fuer Game-Tests freigeschaltet ist.
 * Mit KI-Unterstuetzung (Claude von Anthropic) erstellt.
 *
 * <p>Alle Tests laufen parallel in derselben Welt. Deshalb prueft jeder Test nur seine eigenen Anker
 * (per Position oder per eigenem Test-Spieler), nie globale Zaehler.
 */
@GameTestHolder(BrassAnchor.MOD_ID)
@PrefixGameTestTemplate(false)
public final class BrassAnchorGameTests {
    private static final String EMPTY = "empty";

    private BrassAnchorGameTests() {}

    private static BlockPos placeAnchor(GameTestHelper helper, BlockPos rel, UUID placer) {
        helper.setBlock(rel, ModContent.BRASS_ANCHOR.get().defaultBlockState());
        BlockPos abs = helper.absolutePos(rel);
        if (helper.getLevel().getBlockEntity(abs) instanceof BrassAnchorBlockEntity be) {
            be.setPlacer(placer);
        }
        AnchorManager.get(helper.getLevel()).requestUpdate(abs);
        return abs;
    }

    /** Ein platzierter Anker setzt Tickets fuer seinen Bereich, Abbauen entfernt sie wieder. */
    @GameTest(template = EMPTY, timeoutTicks = 60)
    public static void anchorLoadsAndUnloads(GameTestHelper helper) {
        BlockPos rel = new BlockPos(1, 1, 1);
        BlockPos abs = placeAnchor(helper, rel, UUID.randomUUID());
        AnchorManager manager = AnchorManager.get(helper.getLevel());
        helper.runAfterDelay(3, () -> {
            helper.assertTrue(manager.knowsStatic(abs), "anchor should be registered");
            helper.assertTrue(manager.loadedChunkCount() >= 9, "radius 1 should load at least 3x3 chunks");
            helper.setBlock(rel, Blocks.AIR);
            helper.runAfterDelay(3, () -> {
                helper.assertFalse(manager.knowsStatic(abs), "anchor should be gone after breaking it");
                helper.succeed();
            });
        });
    }

    /** Ein Redstone-Signal schaltet den Anker ab, ohne Signal laedt er wieder. */
    @GameTest(template = EMPTY, timeoutTicks = 60)
    public static void redstoneTurnsAnchorOff(GameTestHelper helper) {
        BlockPos rel = new BlockPos(1, 1, 1);
        BlockPos abs = placeAnchor(helper, rel, UUID.randomUUID());
        AnchorManager manager = AnchorManager.get(helper.getLevel());
        helper.runAfterDelay(3, () -> {
            helper.assertTrue(manager.knowsStatic(abs), "anchor should be registered");
            helper.setBlock(rel.east(), Blocks.REDSTONE_BLOCK);
            helper.runAfterDelay(3, () -> {
                helper.assertFalse(helper.getBlockState(rel).getValue(BrassAnchorBlock.ACTIVE), "anchor should be off");
                helper.assertFalse(manager.knowsStatic(abs), "anchor should release its chunks");
                helper.setBlock(rel.east(), Blocks.AIR);
                helper.runAfterDelay(3, () -> {
                    helper.assertTrue(manager.knowsStatic(abs), "anchor should load again");
                    helper.succeed();
                });
            });
        });
    }

    /** Die Chunk-Zahl im Goggles-Tooltip und im Status ist (2r+1)², fuer jeden Radius. */
    @GameTest(template = EMPTY, timeoutTicks = 20)
    public static void chunkCountIsSquareOfSideLength(GameTestHelper helper) {
        helper.assertTrue(BrassAnchorBlockEntity.chunkCount(0) == 1, "radius 0 loads 1 chunk");
        helper.assertTrue(BrassAnchorBlockEntity.chunkCount(1) == 9, "radius 1 loads 3x3 chunks");
        helper.assertTrue(BrassAnchorBlockEntity.chunkCount(2) == 25, "radius 2 loads 5x5 chunks");
        for (int r = 0; r <= 8; r++) {
            int side = BrassAnchorBlockEntity.sideLength(r);
            helper.assertTrue(BrassAnchorBlockEntity.chunkCount(r) == side * side, "chunk count must be side squared, radius " + r);
        }
        helper.succeed();
    }

    /** Die Option announceLimitToOwner ist standardmaessig an und laesst sich lesen und umschalten. */
    @GameTest(template = EMPTY, timeoutTicks = 20)
    public static void announceLimitConfigDefaultsOn(GameTestHelper helper) {
        helper.assertTrue(AnchorConfig.ANNOUNCE_LIMIT_TO_OWNER.getDefault(), "announceLimitToOwner should default to true");
        boolean before = AnchorConfig.announceLimitToOwner();
        AnchorConfig.ANNOUNCE_LIMIT_TO_OWNER.set(false);
        try {
            helper.assertFalse(AnchorConfig.announceLimitToOwner(), "setting false should turn the owner message off");
        } finally {
            AnchorConfig.ANNOUNCE_LIMIT_TO_OWNER.set(before);
        }
        helper.succeed();
    }

    /**
     * Limit pro Spieler: der zweite Anker desselben Spielers wartet und startet, sobald der erste weg ist.
     * Ein Contraption-Anker desselben Spielers zaehlt mit (B1) und darf dann ebenfalls nicht laden.
     */
    @GameTest(template = EMPTY, timeoutTicks = 100)
    public static void perPlayerLimitQueuesAnchors(GameTestHelper helper) {
        int before = AnchorConfig.MAX_ANCHORS_PER_PLAYER.get();
        AnchorConfig.MAX_ANCHORS_PER_PLAYER.set(1);
        UUID player = UUID.randomUUID();
        AnchorManager manager = AnchorManager.get(helper.getLevel());
        BlockPos first = placeAnchor(helper, new BlockPos(0, 1, 0), player);
        helper.runAfterDelay(3, () -> {
            BlockPos second = placeAnchor(helper, new BlockPos(2, 1, 2), player);
            helper.runAfterDelay(3, () -> {
                try {
                    helper.assertTrue(manager.knowsStatic(first), "first anchor should load");
                    helper.assertFalse(manager.knowsStatic(second), "second anchor should wait for the limit");
                    helper.assertTrue(((BrassAnchorBlockEntity) helper.getLevel().getBlockEntity(second)).isLimited(),
                            "second anchor should show the limit");
                    // Contraption-Anker desselben Spielers: zaehlt mit und wird abgelehnt
                    UUID contraption = UUID.randomUUID();
                    helper.assertFalse(manager.updateMoving(helper.getLevel(), contraption, ChunkPos.asLong(first), 1, false, player),
                            "contraption anchor should count towards the limit");
                    helper.assertFalse(manager.knowsMoving(contraption), "rejected contraption anchor must not load");
                } catch (RuntimeException e) {
                    AnchorConfig.MAX_ANCHORS_PER_PLAYER.set(before);
                    throw e;
                }
                helper.setBlock(new BlockPos(0, 1, 0), Blocks.AIR);
                helper.runAfterDelay(4, () -> {
                    AnchorConfig.MAX_ANCHORS_PER_PLAYER.set(before);
                    helper.assertTrue(manager.knowsStatic(second), "second anchor should start once the first is gone");
                    helper.succeed();
                });
            });
        });
    }

    /** requireOwnerOnline: der Anker eines abwesenden Spielers pausiert und startet wieder, wenn die Option aus ist. */
    @GameTest(template = EMPTY, timeoutTicks = 260, batch = "owner_online")
    public static void anchorPausesWhileOwnerIsOffline(GameTestHelper helper) {
        AnchorConfig.REQUIRE_OWNER_ONLINE.set(true);
        AnchorManager manager = AnchorManager.get(helper.getLevel());
        BlockPos abs = placeAnchor(helper, new BlockPos(1, 1, 1), UUID.randomUUID());
        helper.runAfterDelay(3, () -> {
            boolean paused = manager.knowsSleeping(abs) && !manager.knowsStatic(abs);
            int signal = helper.getBlockState(new BlockPos(1, 1, 1)).getAnalogOutputSignal(helper.getLevel(), abs);
            AnchorConfig.REQUIRE_OWNER_ONLINE.set(false);
            helper.assertTrue(paused, "anchor of an offline owner should pause");
            helper.assertTrue(signal == 0, "a paused anchor gives no comparator signal");
            helper.succeedWhen(() -> {
                helper.assertTrue(manager.knowsStatic(abs), "anchor should load again");
                helper.assertFalse(manager.knowsSleeping(abs), "anchor should no longer be paused");
            });
        });
    }

    /** Der Komparator liest Radius + 1, solange der Anker laedt. */
    @GameTest(template = EMPTY, timeoutTicks = 40)
    public static void comparatorReadsRadius(GameTestHelper helper) {
        BlockPos rel = new BlockPos(1, 1, 1);
        BlockPos abs = placeAnchor(helper, rel, UUID.randomUUID());
        helper.runAfterDelay(3, () -> {
            int signal = helper.getBlockState(rel).getAnalogOutputSignal(helper.getLevel(), abs);
            helper.assertTrue(signal == AnchorConfig.defaultRadius() + 1, "comparator should read radius + 1, got " + signal);
            helper.succeed();
        });
    }

    /** Ein Contraption-Anker, der verschwindet, macht Platz fuer einen wartenden stehenden Anker. */
    @GameTest(template = EMPTY, timeoutTicks = 60, batch = "contraption_slot")
    public static void removedContraptionAnchorWakesWaitingAnchor(GameTestHelper helper) {
        int before = AnchorConfig.MAX_ANCHORS_PER_PLAYER.get();
        AnchorConfig.MAX_ANCHORS_PER_PLAYER.set(1);
        UUID player = UUID.randomUUID();
        UUID contraption = UUID.randomUUID();
        AnchorManager manager = AnchorManager.get(helper.getLevel());
        BlockPos anchorRel = new BlockPos(1, 1, 1);
        manager.updateMoving(helper.getLevel(), contraption, ChunkPos.asLong(helper.absolutePos(anchorRel)), 1, false, player);
        BlockPos abs = placeAnchor(helper, anchorRel, player);
        helper.runAfterDelay(3, () -> {
            boolean waited = !manager.knowsStatic(abs);
            manager.removeMoving(helper.getLevel(), contraption);
            helper.runAfterDelay(3, () -> {
                boolean woke = manager.knowsStatic(abs);
                AnchorConfig.MAX_ANCHORS_PER_PLAYER.set(before);
                helper.assertTrue(waited, "anchor should wait while the contraption anchor uses the slot");
                helper.assertTrue(woke, "anchor should start once the contraption anchor is gone");
                helper.succeed();
            });
        });
    }
}
