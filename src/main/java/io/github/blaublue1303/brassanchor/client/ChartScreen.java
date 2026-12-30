package io.github.blaublue1303.brassanchor.client;

import com.mojang.blaze3d.platform.NativeImage;
import com.mojang.blaze3d.systems.RenderSystem;
import com.simibubi.create.foundation.gui.AllIcons;
import com.simibubi.create.foundation.gui.widget.IconButton;
import io.github.blaublue1303.brassanchor.BrassAnchor;
import io.github.blaublue1303.brassanchor.loading.AnchorShape;
import io.github.blaublue1303.brassanchor.net.OpenChartPayload;
import io.github.blaublue1303.brassanchor.net.SetChartPayload;
import it.unimi.dsi.fastutil.longs.LongOpenHashSet;
import net.createmod.catnip.gui.AbstractSimiScreen;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.texture.DynamicTexture;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.LevelChunk;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.material.MapColor;
import net.neoforged.neoforge.network.PacketDistributor;

import java.util.Arrays;

/**
 * Die Karte des Karten-Ankers: jeder Chunk laesst sich anklicken, mit gedrueckter Maustaste auch mehrere.
 * Die Karte zeichnet der Client selbst aus den Chunks, die er sieht. Schliessen speichert die Auswahl.
 */
public class ChartScreen extends AbstractSimiScreen {
    private static final ResourceLocation TEXTURE = BrassAnchor.id("chart_map");
    private static final ResourceLocation CASING =
            ResourceLocation.fromNamespaceAndPath("create", "textures/block/brass_casing.png");
    private static final int MAP = 180;
    private static final int PAPER = 0xFFD8C69A;

    private final OpenChartPayload data;
    private final LongOpenHashSet selected = new LongOpenHashSet();
    private final int side;
    private final int cell;
    private boolean painting;
    private boolean paintValue;

    public ChartScreen(OpenChartPayload data) {
        super(Component.translatable("block.brassanchor.chart_anchor"));
        this.data = data;
        data.shape().forEach(o -> selected.add(o.longValue()));
        selected.add(AnchorShape.CENTER);
        side = 2 * data.maxRadius() + 1;
        cell = MAP / side;
    }

    public static void open(OpenChartPayload payload) {
        Minecraft.getInstance().setScreen(new ChartScreen(payload));
    }

    private int mapSize() {
        return cell * side;
    }

    private int mapX() {
        return guiLeft + (windowWidth - mapSize()) / 2;
    }

    private int mapY() {
        return guiTop + 24;
    }

    @Override
    protected void init() {
        setWindowSize(MAP + 24, MAP + 56);
        super.init();
        clearWidgets();

        IconButton clear = new IconButton(guiLeft + 8, guiTop + windowHeight - 25, AllIcons.I_TRASH);
        clear.setToolTip(Component.translatable("brassanchor.chart.clear"));
        clear.withCallback(() -> {
            selected.clear();
            selected.add(AnchorShape.CENTER);
        });
        addRenderableWidget(clear);

        IconButton done = new IconButton(guiLeft + windowWidth - 26, guiTop + windowHeight - 25, AllIcons.I_CONFIRM);
        done.withCallback(this::onClose);
        addRenderableWidget(done);

        drawTerrain();
    }

    /** Ein Pixel pro Block: Kartenfarbe der Oberflaeche, mit Schattierung nach der Hoehe. */
    private void drawTerrain() {
        ClientLevel level = minecraft.level;
        NativeImage image = new NativeImage(side * 16, side * 16, false);
        ChunkPos center = new ChunkPos(data.mapCenter());
        BlockPos.MutableBlockPos pos = new BlockPos.MutableBlockPos();
        for (int cx = 0; cx < side; cx++) {
            for (int cz = 0; cz < side; cz++) {
                int chunkX = center.x + cx - data.maxRadius();
                int chunkZ = center.z + cz - data.maxRadius();
                LevelChunk chunk = level.getChunkSource().hasChunk(chunkX, chunkZ) ? level.getChunk(chunkX, chunkZ) : null;
                for (int x = 0; x < 16; x++) {
                    int lastY = Integer.MIN_VALUE;
                    for (int z = 0; z < 16; z++) {
                        // Nicht sichtbare Chunks bleiben leeres Papier
                        int rgb = (x + z) % 4 == 0 ? 0xBBA878 : 0xC6B384;
                        if (chunk != null) {
                            int y = chunk.getHeight(Heightmap.Types.WORLD_SURFACE, x, z);
                            pos.set(chunkX * 16 + x, y, chunkZ * 16 + z);
                            BlockState state = chunk.getBlockState(pos);
                            MapColor color = state.getMapColor(level, pos);
                            if (color != MapColor.NONE) {
                                int shade = lastY == Integer.MIN_VALUE || y == lastY ? 220 : y > lastY ? 255 : 180;
                                rgb = scale(color.col, shade);
                            }
                            lastY = y;
                        }
                        image.setPixelRGBA(cx * 16 + x, cz * 16 + z,
                                0xFF000000 | (rgb & 0xFF) << 16 | (rgb & 0xFF00) | (rgb >> 16 & 0xFF));
                    }
                }
            }
        }
        // register ersetzt und schliesst eine vorhandene Textur selbst
        minecraft.getTextureManager().register(TEXTURE, new DynamicTexture(image));
    }

    private static int scale(int rgb, int shade) {
        return ((rgb >> 16 & 0xFF) * shade / 255) << 16 | ((rgb >> 8 & 0xFF) * shade / 255) << 8 | (rgb & 0xFF) * shade / 255;
    }

    @Override
    protected void renderWindow(GuiGraphics graphics, int mouseX, int mouseY, float partialTicks) {
        // Rahmen aus Creates Messinggehaeuse, zur Laufzeit aus Creates Jar gelesen
        for (int x = 0; x < windowWidth; x += 16) {
            for (int y = 0; y < windowHeight; y += 16) {
                graphics.blit(CASING, guiLeft + x, guiTop + y, 0, 0,
                        Math.min(16, windowWidth - x), Math.min(16, windowHeight - y), 16, 16);
            }
        }
        graphics.fill(guiLeft + 6, guiTop + 6, guiLeft + windowWidth - 6, guiTop + 19, PAPER);
        graphics.drawString(font, title, guiLeft + 10, guiTop + 9, 0x592424, false);
        Component count = Component.translatable("brassanchor.chart.count", selected.size(), data.maxChunks());
        graphics.drawString(font, count, guiLeft + windowWidth - 10 - font.width(count), guiTop + 9,
                selected.size() >= data.maxChunks() ? 0x9A2A1A : 0x714A40, false);

        int x0 = mapX();
        int y0 = mapY();
        int size = mapSize();
        graphics.fill(x0 - 2, y0 - 2, x0 + size + 2, y0 + size + 2, 0xFF592424);
        RenderSystem.enableBlend();
        graphics.blit(TEXTURE, x0, y0, size, size, 0, 0, side * 16, side * 16, side * 16, side * 16);

        int r = data.maxRadius();
        for (int i = 1; i < side; i++) {
            graphics.fill(x0 + i * cell, y0, x0 + i * cell + 1, y0 + size, 0x30000000);
            graphics.fill(x0, y0 + i * cell, x0 + size, y0 + i * cell + 1, 0x30000000);
        }
        for (long o : selected) {
            int dx = ChunkPos.getX(o);
            int dz = ChunkPos.getZ(o);
            if (Math.abs(dx) > r || Math.abs(dz) > r) {
                continue;
            }
            int x = x0 + (dx + r) * cell;
            int y = y0 + (dz + r) * cell;
            graphics.fill(x, y, x + cell, y + cell, 0x70F7CB6C);
            // Rand nur dort, wo der Nachbar nicht geladen wird: so sieht man die Form
            if (!selected.contains(ChunkPos.asLong(dx, dz - 1))) graphics.fill(x, y, x + cell, y + 2, 0xFFFFB428);
            if (!selected.contains(ChunkPos.asLong(dx, dz + 1))) graphics.fill(x, y + cell - 2, x + cell, y + cell, 0xFFFFB428);
            if (!selected.contains(ChunkPos.asLong(dx - 1, dz))) graphics.fill(x, y, x + 2, y + cell, 0xFFFFB428);
            if (!selected.contains(ChunkPos.asLong(dx + 1, dz))) graphics.fill(x + cell - 2, y, x + cell, y + cell, 0xFFFFB428);
        }
        // Anker in der Mitte
        int ax = x0 + r * cell + cell / 2;
        int ay = y0 + r * cell + cell / 2;
        graphics.fill(ax - 3, ay - 3, ax + 3, ay + 3, 0xFF592424);
        graphics.fill(ax - 2, ay - 2, ax + 2, ay + 2, 0xFFFFEB8C);
        // Spieler
        ChunkPos center = new ChunkPos(data.mapCenter());
        double px = (minecraft.player.getX() / 16 - (center.x - r)) * cell;
        double pz = (minecraft.player.getZ() / 16 - (center.z - r)) * cell;
        if (px >= 0 && pz >= 0 && px < size && pz < size) {
            int ix = x0 + Mth.floor(px);
            int iz = y0 + Mth.floor(pz);
            graphics.fill(ix - 2, iz - 2, ix + 2, iz + 2, 0xFF000000);
            graphics.fill(ix - 1, iz - 1, ix + 1, iz + 1, 0xFFFFFFFF);
        }

        long hover = offsetAt(mouseX, mouseY);
        if (hover != Long.MIN_VALUE) {
            int x = x0 + (ChunkPos.getX(hover) + r) * cell;
            int y = y0 + (ChunkPos.getZ(hover) + r) * cell;
            graphics.renderOutline(x, y, cell, cell, 0xFFFFFFFF);
            graphics.renderTooltip(font, Component.translatable("brassanchor.chart.chunk",
                    center.x + ChunkPos.getX(hover), center.z + ChunkPos.getZ(hover)), mouseX, mouseY);
        }
    }

    /** Der Chunk unter der Maus relativ zum Anker, oder {@link Long#MIN_VALUE}. */
    private long offsetAt(double mouseX, double mouseY) {
        double x = mouseX - mapX();
        double y = mouseY - mapY();
        if (x < 0 || y < 0 || x >= mapSize() || y >= mapSize()) {
            return Long.MIN_VALUE;
        }
        return ChunkPos.asLong((int) x / cell - data.maxRadius(), (int) y / cell - data.maxRadius());
    }

    private void paint(long offset) {
        if (offset == AnchorShape.CENTER) {
            return;
        }
        if (!paintValue) {
            selected.remove(offset);
        } else if (selected.size() < data.maxChunks()) {
            selected.add(offset);
        }
    }

    @Override
    public boolean mouseClicked(double mouseX, double mouseY, int button) {
        long offset = offsetAt(mouseX, mouseY);
        if (offset != Long.MIN_VALUE && (button == 0 || button == 1)) {
            painting = true;
            paintValue = button == 0 && !selected.contains(offset);
            paint(offset);
            return true;
        }
        return super.mouseClicked(mouseX, mouseY, button);
    }

    @Override
    public boolean mouseDragged(double mouseX, double mouseY, int button, double dragX, double dragY) {
        long offset = offsetAt(mouseX, mouseY);
        if (painting && offset != Long.MIN_VALUE) {
            paint(offset);
            return true;
        }
        return super.mouseDragged(mouseX, mouseY, button, dragX, dragY);
    }

    @Override
    public boolean mouseReleased(double mouseX, double mouseY, int button) {
        painting = false;
        return super.mouseReleased(mouseX, mouseY, button);
    }

    @Override
    public void removed() {
        long[] shape = selected.toLongArray();
        Arrays.sort(shape);
        if (minecraft.getConnection() != null) {
            PacketDistributor.sendToServer(new SetChartPayload(data.pos(), Arrays.stream(shape).boxed().toList()));
        }
        minecraft.getTextureManager().release(TEXTURE);
        super.removed();
    }
}
