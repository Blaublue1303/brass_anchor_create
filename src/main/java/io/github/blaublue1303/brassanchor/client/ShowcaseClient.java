package io.github.blaublue1303.brassanchor.client;

import java.util.UUID;

import com.simibubi.create.AllBlocks;
import com.simibubi.create.AllItems;
import com.simibubi.create.content.contraptions.glue.SuperGlueEntity;

import io.github.blaublue1303.brassanchor.BrassAnchor;
import io.github.blaublue1303.brassanchor.ModContent;
import io.github.blaublue1303.brassanchor.block.BrassAnchorBlock;
import io.github.blaublue1303.brassanchor.block.BrassAnchorBlockEntity;
import io.github.blaublue1303.brassanchor.net.ChartNetwork;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.client.Minecraft;
import net.minecraft.client.Screenshot;
import net.minecraft.client.gui.screens.AccessibilityOnboardingScreen;
import net.minecraft.client.gui.screens.TitleScreen;
import net.minecraft.client.server.IntegratedServer;
import net.minecraft.client.tutorial.TutorialSteps;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.Registries;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.Difficulty;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.GameRules;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.LevelSettings;
import net.minecraft.world.level.WorldDataConfiguration;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.levelgen.WorldOptions;
import net.minecraft.world.level.levelgen.presets.WorldPresets;
import net.minecraft.world.phys.AABB;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.common.NeoForge;

/**
 * Takes real in-game pictures for the CurseForge page (dev only, run config {@code clientShowcase}, system property
 * {@value #PROPERTY}). Creates a flat creative world, builds a small scene with a standing Brass Anchor and one riding
 * on a turning Create bearing, takes screenshots into {@code screenshots/} of the game directory and closes the game.
 *
 * <p>Made with AI assistance (Claude by Anthropic).
 */
public final class ShowcaseClient {
    public static final String PROPERTY = "brassanchor.showcase";

    private enum Phase { WAIT_TITLE, LOADING_WORLD, WORLD, DONE }

    private static Phase phase = Phase.WAIT_TITLE;
    private static int ticks;
    private static volatile BlockPos standing;

    private ShowcaseClient() {
    }

    public static boolean enabled() {
        return Boolean.getBoolean(PROPERTY);
    }

    public static void register() {
        NeoForge.EVENT_BUS.addListener(ShowcaseClient::onClientTick);
    }

    private static void onClientTick(ClientTickEvent.Post event) {
        Minecraft mc = Minecraft.getInstance();
        ticks++;
        try {
            switch (phase) {
                case WAIT_TITLE -> {
                    boolean menu = mc.screen instanceof TitleScreen || mc.screen instanceof AccessibilityOnboardingScreen;
                    if (menu && mc.getOverlay() == null && ticks > 20) {
                        mc.options.pauseOnLostFocus = false;
                        mc.options.guiScale().set(3);
                        mc.resizeDisplay();
                        createWorld(mc);
                        next(Phase.LOADING_WORLD);
                    }
                }
                case LOADING_WORLD -> {
                    if (mc.player != null && mc.screen == null && mc.getSingleplayerServer() != null && mc.player.onGround() && ticks > 40) {
                        IntegratedServer server = mc.getSingleplayerServer();
                        UUID id = mc.player.getUUID();
                        server.execute(() -> buildScene(server.getPlayerList().getPlayer(id)));
                        next(Phase.WORLD);
                    }
                }
                case WORLD -> {
                    IntegratedServer server = mc.getSingleplayerServer();
                    UUID id = mc.player.getUUID();
                    if (ticks == 10) {
                        server.execute(() -> startMotor(server.overworld()));
                    }
                    if (ticks == 100) {
                        mc.options.hideGui = true;
                    }
                    if (ticks == 110) {
                        screenshot(mc, "brassanchor-scene.png");
                    }
                    if (ticks == 115) {
                        server.execute(() -> closeUp(server.getPlayerList().getPlayer(id)));
                    }
                    if (ticks == 150) {
                        screenshot(mc, "brassanchor-closeup.png");
                        mc.options.hideGui = false;
                        server.execute(() -> goggles(server.getPlayerList().getPlayer(id)));
                    }
                    if (ticks == 170) {
                        mc.player.getInventory().selected = 0;
                        mc.player.connection.sendCommand("brassanchor list");
                    }
                    if (ticks == 198) {
                        mc.getToasts().clear();
                    }
                    if (ticks == 200) {
                        screenshot(mc, "brassanchor-goggles.png");
                        // Ladebereich: Schraubenschluessel in der Hand, etwas erhoeht auf den Anker schauen
                        mc.player.getInventory().selected = 2;
                        server.execute(() -> {
                            ServerPlayer player = server.getPlayerList().getPlayer(id);
                            player.setItemSlot(EquipmentSlot.HEAD, ItemStack.EMPTY);
                            lookAt(player, standing, 0.0, 2.0, 3.0);
                        });
                        mc.gui.getChat().clearMessages(false);
                    }
                    if (ticks == 235) {
                        screenshot(mc, "brassanchor-area.png");
                        // Ponder-Szene oeffnen (wie mit W im Tooltip)
                        mc.setScreen(net.createmod.ponder.foundation.ui.PonderUI.of(
                                new net.minecraft.world.item.ItemStack(io.github.blaublue1303.brassanchor.ModContent.BRASS_ANCHOR_ITEM.get())));
                    }
                    if (ticks == 370) {
                        screenshot(mc, "brassanchor-ponder-1.png");
                    }
                    if (ticks == 600) {
                        screenshot(mc, "brassanchor-ponder-2.png");
                    }
                    if (ticks == 740) {
                        screenshot(mc, "brassanchor-ponder-3.png");
                        mc.setScreen(null);
                        server.execute(() -> chartScene(server.getPlayerList().getPlayer(id)));
                        mc.player.getInventory().selected = 8;
                    }
                    if (ticks == 780) {
                        screenshot(mc, "brassanchor-chart-block.png");
                        server.execute(() -> {
                            ServerPlayer player = server.getPlayerList().getPlayer(id);
                            ChartNetwork.open(player, (BrassAnchorBlockEntity) player.serverLevel().getBlockEntity(chart));
                        });
                    }
                    if (ticks == 830) {
                        screenshot(mc, "brassanchor-chart-map.png");
                        finish(mc);
                    }
                }
                case DONE -> {
                }
            }
        } catch (RuntimeException e) {
            BrassAnchor.LOGGER.error("[showcase] failed in phase {}", phase, e);
            finish(mc);
        }
    }

    private static void createWorld(Minecraft mc) {
        mc.getTutorial().setStep(TutorialSteps.NONE);
        String name = "brassanchor-showcase-" + System.currentTimeMillis();
        LevelSettings settings = new LevelSettings(name, GameType.CREATIVE, false, Difficulty.PEACEFUL, true, new GameRules(),
                WorldDataConfiguration.DEFAULT);
        mc.createWorldOpenFlows().createFreshLevel(name, settings, new WorldOptions(0L, false, false),
                access -> access.registryOrThrow(Registries.WORLD_PRESET).getHolderOrThrow(WorldPresets.FLAT).value().createWorldDimensions(),
                mc.screen);
    }

    private static BlockPos origin;
    private static volatile BlockPos chart;

    /** Ein Karten-Anker mit freier Form, dazu etwas Wasser und Sand, damit die Karte etwas zeigt. */
    private static void chartScene(ServerPlayer player) {
        ServerLevel level = player.serverLevel();
        for (int dx = 14; dx <= 40; dx++) {
            for (int dz = -40; dz <= -12; dz++) {
                level.setBlock(origin.offset(dx, -1, dz), (dx < 18 ? Blocks.SAND : Blocks.WATER).defaultBlockState(), 2);
            }
        }
        chart = origin.offset(0, 0, -6);
        level.setBlock(chart, ModContent.CHART_ANCHOR.get().defaultBlockState()
                .setValue(BrassAnchorBlock.FACING, Direction.SOUTH), 3);
        if (level.getBlockEntity(chart) instanceof BrassAnchorBlockEntity anchor) {
            anchor.setShape(new long[]{ChunkPos.asLong(1, 0), ChunkPos.asLong(2, 0), ChunkPos.asLong(2, -1),
                    ChunkPos.asLong(2, -2), ChunkPos.asLong(3, -2), ChunkPos.asLong(-1, 0), ChunkPos.asLong(-1, 1),
                    ChunkPos.asLong(0, -1)});
            io.github.blaublue1303.brassanchor.loading.AnchorManager.get(level).requestUpdate(chart);
        }
        player.getInventory().setItem(3, new ItemStack(ModContent.CHART_ANCHOR_ITEM.get()));
        lookAt(player, chart, 0.5, 0.4, 2.0);
    }

    /**
     * North of the player: a standing anchor on a polished andesite floor, and a second anchor glued onto a brass
     * casing platform on a Mechanical Bearing, so it turns as a Create contraption.
     */
    private static void buildScene(ServerPlayer player) {
        ServerLevel level = player.serverLevel();
        level.setDayTime(6000);
        level.getGameRules().getRule(GameRules.RULE_DAYLIGHT).set(false, level.getServer());
        level.getGameRules().getRule(GameRules.RULE_WEATHER_CYCLE).set(false, level.getServer());
        BlockPos o = player.blockPosition();
        origin = o;

        for (int dx = -5; dx <= 5; dx++) {
            for (int dz = -8; dz <= -1; dz++) {
                level.setBlock(o.offset(dx, -1, dz), Blocks.POLISHED_ANDESITE.defaultBlockState(), 3);
            }
        }

        standing = o.offset(-2, 0, -4);
        level.setBlock(standing, anchor(Direction.SOUTH), 3);

        BlockPos motor = o.offset(2, 0, -5);
        level.setBlock(motor.above(), AllBlocks.MECHANICAL_BEARING.getDefaultState().setValue(BlockStateProperties.FACING, Direction.UP), 3);
        for (int dx = -1; dx <= 1; dx++) {
            for (int dz = -1; dz <= 1; dz++) {
                level.setBlock(motor.offset(dx, 2, dz), AllBlocks.BRASS_CASING.getDefaultState(), 3);
            }
        }
        level.setBlock(motor.above(3), anchor(Direction.SOUTH), 3);
        SuperGlueEntity glue = new SuperGlueEntity(level, new AABB(motor.getX() - 1, motor.getY() + 2, motor.getZ() - 1,
                motor.getX() + 2, motor.getY() + 4, motor.getZ() + 2));
        level.addFreshEntity(glue);

        player.getInventory().setItem(0, new ItemStack(ModContent.BRASS_ANCHOR_ITEM.get()));
        player.getInventory().setItem(1, new ItemStack(ModContent.RATCHET_MECHANISM.get()));
        player.getInventory().setItem(2, AllItems.WRENCH.asStack());
        player.getAbilities().flying = true;
        player.onUpdateAbilities();
        player.teleportTo(level, o.getX() + 0.5, o.getY() + 2.2, o.getZ() + 0.8, 180, 24);
        BrassAnchor.LOGGER.info("[showcase] scene built at {}", o);
    }

    /** The motor is placed last, so the bearing sees the speed change and assembles the glued platform. */
    private static void startMotor(ServerLevel level) {
        BlockPos motor = origin.offset(2, 0, -5);
        level.setBlock(motor, AllBlocks.CREATIVE_MOTOR.getDefaultState().setValue(BlockStateProperties.FACING, Direction.UP), 3);
        BrassAnchor.LOGGER.info("[showcase] motor placed: {}", level.getBlockState(motor));
    }

    /** Low, close view of the standing anchor so the turning drum and the brass parts are visible. */
    private static void closeUp(ServerPlayer player) {
        lookAt(player, standing, 1.3, 0.0, 1.7);
    }

    /** Ground view with Engineer's Goggles on, looking at the standing anchor to show its goggle tooltip. */
    private static void goggles(ServerPlayer player) {
        player.setItemSlot(EquipmentSlot.HEAD, AllItems.GOGGLES.asStack());
        player.getInventory().selected = 0;
        lookAt(player, standing, 0.9, 0.0, 2.6);
    }

    /** Teleports the player to target + offset (eye height above the given y offset) and turns it towards the block centre. */
    private static void lookAt(ServerPlayer player, BlockPos target, double ox, double oy, double oz) {
        double tx = target.getX() + 0.5;
        double ty = target.getY() + 0.5;
        double tz = target.getZ() + 0.5;
        double px = tx + ox;
        double py = target.getY() + oy;
        double pz = tz + oz;
        double eye = py + player.getEyeHeight();
        double dx = tx - px;
        double dz = tz - pz;
        float yaw = (float) (Math.toDegrees(Math.atan2(dz, dx)) - 90.0);
        float pitch = (float) -Math.toDegrees(Math.atan2(ty - eye, Math.sqrt(dx * dx + dz * dz)));
        player.teleportTo(player.serverLevel(), px, py, pz, yaw, pitch);
    }

    private static net.minecraft.world.level.block.state.BlockState anchor(Direction facing) {
        return ModContent.BRASS_ANCHOR.get().defaultBlockState()
                .setValue(BrassAnchorBlock.FACING, facing)
                .setValue(BrassAnchorBlock.ACTIVE, true);
    }

    private static void screenshot(Minecraft mc, String name) {
        Screenshot.grab(mc.gameDirectory, name, mc.getMainRenderTarget(), message -> {});
        BrassAnchor.LOGGER.info("[showcase] screenshot {}", name);
    }

    private static void next(Phase newPhase) {
        phase = newPhase;
        ticks = 0;
    }

    private static void finish(Minecraft mc) {
        phase = Phase.DONE;
        BrassAnchor.LOGGER.info("[showcase] done");
        mc.stop();
    }
}
