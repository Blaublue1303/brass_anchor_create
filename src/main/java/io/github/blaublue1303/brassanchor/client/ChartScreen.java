package io.github.blaublue1303.brassanchor.client;

import com.mojang.blaze3d.platform.NativeImage;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import com.simibubi.create.AllSoundEvents;
import com.simibubi.create.foundation.gui.AllGuiTextures;
import com.simibubi.create.foundation.gui.AllIcons;
import com.simibubi.create.foundation.gui.widget.IconButton;
import io.github.blaublue1303.brassanchor.BrassAnchor;
import io.github.blaublue1303.brassanchor.ModContent;
import io.github.blaublue1303.brassanchor.block.BrassAnchorBlockEntity;
import io.github.blaublue1303.brassanchor.loading.AnchorShape;
import io.github.blaublue1303.brassanchor.net.OpenChartPayload;
import io.github.blaublue1303.brassanchor.net.SetChartPayload;
import it.unimi.dsi.fastutil.longs.Long2LongOpenHashMap;
import it.unimi.dsi.fastutil.longs.LongArrayList;
import it.unimi.dsi.fastutil.longs.LongOpenHashSet;
import net.createmod.catnip.gui.AbstractSimiScreen;
import net.createmod.catnip.gui.element.GuiGameElement;
import net.createmod.catnip.gui.widget.AbstractSimiWidget;
import net.minecraft.ChatFormatting;
import net.minecraft.Util;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Renderable;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.world.item.ItemStack;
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

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

/**
 * Die Karte des Karten-Ankers im Look von Creates Kategorie-Editor (wie beim Big Create Auto Crafter): Holzfenster,
 * Papierkarte, rechts der Anker in 3D. Chunks anklicken oder malen, mit Umschalt ein ganzes Rechteck ziehen.
 * Die Karte zeichnet der Client selbst aus den Chunks, die er sieht. Schliessen speichert die Auswahl.
 * Die Fenstertexturen werden zur Laufzeit aus Creates Jar gelesen.
 */
public class ChartScreen extends AbstractSimiScreen {
    private static final ResourceLocation TEXTURE = BrassAnchor.id("chart_map");
    /** Groesste Kantenlaenge der Karte in Pixeln. */
    private static final int MAP = 162;
    /** Platz zwischen Titelleiste und Karte bzw. unter der Karte fuer den Balken. */
    private static final int MAP_TOP = 6;
    private static final int BAR_SPACE = 20;
    private static final int TITLE_COLOR = 0x3D3C48;
    private static final long GROW_MILLIS = 140;
    private static final long SHAKE_MILLIS = 350;

    private final OpenChartPayload data;
    private final LongOpenHashSet selected = new LongOpenHashSet();
    /** Auswahl beim Oeffnen, fuer "Rueckgaengig". */
    private final LongOpenHashSet original;
    /** Wann ein Chunk dazukam, fuer das Aufklappen. */
    private final Long2LongOpenHashMap addedAt = new Long2LongOpenHashMap();
    private final int side;
    private final int cell;
    private int rows;
    private boolean painting;
    private boolean paintValue;
    /** Erste Ecke beim Ziehen eines Rechtecks mit Umschalt, sonst {@link Long#MIN_VALUE}. */
    private long areaStart = Long.MIN_VALUE;
    private long areaEnd;
    private long deniedAt;

    public ChartScreen(OpenChartPayload data) {
        super(Component.translatable("block.brassanchor.chart_anchor"));
        this.data = data;
        data.shape().forEach(o -> selected.add(o.longValue()));
        selected.add(AnchorShape.CENTER);
        original = new LongOpenHashSet(selected);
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
        return guiTop + AllGuiTextures.STOCK_KEEPER_CATEGORY_HEADER.getHeight() + MAP_TOP;
    }

    @Override
    protected void init() {
        rows = Mth.positiveCeilDiv(MAP_TOP + mapSize() + BAR_SPACE, AllGuiTextures.STOCK_KEEPER_CATEGORY.getHeight());
        setWindowSize(AllGuiTextures.STOCK_KEEPER_CATEGORY.getWidth(), AllGuiTextures.STOCK_KEEPER_CATEGORY_HEADER.getHeight()
                + rows * AllGuiTextures.STOCK_KEEPER_CATEGORY.getHeight()
                + AllGuiTextures.STOCK_KEEPER_CATEGORY_FOOTER.getHeight());
        // rechts Platz fuer den Anker, der das Menue "sagt"
        setWindowOffset(-20, 0);
        super.init();
        clearWidgets();

        int y = guiTop + windowHeight - 25;
        button(guiLeft + 8, y, AllIcons.I_TRASH, "brassanchor.chart.clear", () -> {
            selected.clear();
            selected.add(AnchorShape.CENTER);
            tick(0.2f);
        });
        button(guiLeft + 30, y, AllIcons.I_ADD, "brassanchor.chart.square", () -> {
            for (long o : AnchorShape.square(1)) {
                add(o);
            }
            tick(0.8f);
        });
        button(guiLeft + 52, y, AllIcons.I_REFRESH, "brassanchor.chart.revert", () -> {
            selected.clear();
            selected.addAll(original);
            tick(0.4f);
        });
        button(guiLeft + windowWidth - 25, y, AllIcons.I_CONFIRM, "brassanchor.chart.done", this::onClose);

        drawTerrain();
    }

    private void button(int x, int y, AllIcons icon, String key, Runnable action) {
        IconButton button = new IconButton(x, y, icon);
        button.setToolTip(Component.translatable(key));
        button.withCallback(action);
        addRenderableWidget(button);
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
        int y = guiTop;
        AllGuiTextures.STOCK_KEEPER_CATEGORY_HEADER.render(graphics, guiLeft, y);
        y += AllGuiTextures.STOCK_KEEPER_CATEGORY_HEADER.getHeight();
        for (int i = 0; i < rows; i++) {
            AllGuiTextures.STOCK_KEEPER_CATEGORY.render(graphics, guiLeft, y);
            y += AllGuiTextures.STOCK_KEEPER_CATEGORY.getHeight();
        }
        AllGuiTextures.STOCK_KEEPER_CATEGORY_FOOTER.render(graphics, guiLeft, y);
        AllGuiTextures.STOCK_KEEPER_CATEGORY_SAYS.render(graphics, guiLeft + windowWidth - 6, y + 7);
        Component heading = heading();
        graphics.drawString(font, heading, guiLeft + (windowWidth - font.width(heading)) / 2, guiTop + 4, TITLE_COLOR, false);

        renderMap(graphics, mouseX, mouseY);
        renderBar(graphics);
    }

    /** Der Name des Ankers, falls er einen hat. */
    private Component heading() {
        return minecraft.level.getBlockEntity(data.pos()) instanceof BrassAnchorBlockEntity anchor
                && anchor.getCustomName() != null ? anchor.getCustomName() : title;
    }

    private void renderMap(GuiGraphics graphics, int mouseX, int mouseY) {
        int x0 = mapX();
        int y0 = mapY();
        int size = mapSize();
        int r = data.maxRadius();
        long now = Util.getMillis();
        // Papierrand mit dunkler Kante wie Creates Karten
        graphics.fill(x0 - 4, y0 - 4, x0 + size + 4, y0 + size + 4, 0xFF714A40);
        graphics.fill(x0 - 3, y0 - 3, x0 + size + 3, y0 + size + 3, 0xFFE8D8AE);
        graphics.fill(x0 - 1, y0 - 1, x0 + size + 1, y0 + size + 1, 0xFF8C5D4B);
        RenderSystem.enableBlend();
        graphics.blit(TEXTURE, x0, y0, size, size, 0, 0, side * 16, side * 16, side * 16, side * 16);
        for (int i = 1; i < side; i++) {
            graphics.fill(x0 + i * cell, y0, x0 + i * cell + 1, y0 + size, 0x28000000);
            graphics.fill(x0, y0 + i * cell, x0 + size, y0 + i * cell + 1, 0x28000000);
        }

        for (long o : selected) {
            int dx = ChunkPos.getX(o);
            int dz = ChunkPos.getZ(o);
            if (Math.abs(dx) > r || Math.abs(dz) > r) {
                continue;
            }
            int x = x0 + (dx + r) * cell;
            int y = y0 + (dz + r) * cell;
            float age = addedAt.containsKey(o) ? Mth.clamp((now - addedAt.get(o)) / (float) GROW_MILLIS, 0, 1) : 1;
            int inset = Math.round((1 - age) * cell / 2f);
            graphics.fill(x + inset, y + inset, x + cell - inset, y + cell - inset, 0x66F7CB6C);
            if (inset > 0) {
                continue;
            }
            // Rand nur dort, wo der Nachbar nicht geladen wird: so sieht man die Form
            if (!selected.contains(ChunkPos.asLong(dx, dz - 1))) graphics.fill(x, y, x + cell, y + 2, 0xFFFFB428);
            if (!selected.contains(ChunkPos.asLong(dx, dz + 1))) graphics.fill(x, y + cell - 2, x + cell, y + cell, 0xFFFFB428);
            if (!selected.contains(ChunkPos.asLong(dx - 1, dz))) graphics.fill(x, y, x + 2, y + cell, 0xFFFFB428);
            if (!selected.contains(ChunkPos.asLong(dx + 1, dz))) graphics.fill(x + cell - 2, y, x + cell, y + cell, 0xFFFFB428);
        }

        // Anker in der Mitte: kleines Messingschild
        int ax = x0 + r * cell + cell / 2;
        int ay = y0 + r * cell + cell / 2;
        graphics.fill(ax - 3, ay - 3, ax + 4, ay + 4, 0xFF592424);
        graphics.fill(ax - 2, ay - 2, ax + 3, ay + 3, 0xFFFFEB8C);
        graphics.fill(ax, ay - 2, ax + 1, ay + 3, 0xFF724731);
        graphics.fill(ax - 2, ay, ax + 3, ay + 1, 0xFF724731);
        renderPlayer(graphics, x0, y0);

        if (areaStart != Long.MIN_VALUE) {
            int ax0 = x0 + (Math.min(ChunkPos.getX(areaStart), ChunkPos.getX(areaEnd)) + r) * cell;
            int ay0 = y0 + (Math.min(ChunkPos.getZ(areaStart), ChunkPos.getZ(areaEnd)) + r) * cell;
            int ax1 = x0 + (Math.max(ChunkPos.getX(areaStart), ChunkPos.getX(areaEnd)) + r + 1) * cell;
            int ay1 = y0 + (Math.max(ChunkPos.getZ(areaStart), ChunkPos.getZ(areaEnd)) + r + 1) * cell;
            graphics.fill(ax0, ay0, ax1, ay1, paintValue ? 0x50FFFFFF : 0x60B4302A);
            graphics.renderOutline(ax0, ay0, ax1 - ax0, ay1 - ay0, paintValue ? 0xFFFFFFFF : 0xFFB4302A);
        } else {
            long hover = offsetAt(mouseX, mouseY);
            if (hover != Long.MIN_VALUE) {
                // Rahmen um den Chunk unter der Maus, pulsiert leicht
                int pulse = (int) (170 + 85 * Math.sin(now / 160.0));
                graphics.renderOutline(x0 + (ChunkPos.getX(hover) + r) * cell, y0 + (ChunkPos.getZ(hover) + r) * cell,
                        cell, cell, pulse << 24 | 0xFFFFFF);
            }
        }
    }

    /** Der Spieler als Pfeil in Blickrichtung. */
    private void renderPlayer(GuiGraphics graphics, int x0, int y0) {
        ChunkPos center = new ChunkPos(data.mapCenter());
        double px = (minecraft.player.getX() / 16 - (center.x - data.maxRadius())) * cell;
        double pz = (minecraft.player.getZ() / 16 - (center.z - data.maxRadius())) * cell;
        if (px < 0 || pz < 0 || px >= mapSize() || pz >= mapSize()) {
            return;
        }
        PoseStack pose = graphics.pose();
        pose.pushPose();
        pose.translate(x0 + px, y0 + pz, 0);
        pose.mulPose(Axis.ZP.rotationDegrees(minecraft.player.getYRot() + 180));
        for (int row = 0; row < 7; row++) {
            int half = (row + 1) / 2;
            graphics.fill(-half - 1, row - 5, half + 2, row - 4, 0xFF000000);
            graphics.fill(-half, row - 4, half + 1, row - 3, 0xFFFFFFFF);
        }
        pose.popPose();
    }

    /** Messingbalken: wie viel vom Chunk-Budget belegt ist. Wackelt, wenn es voll ist. */
    private void renderBar(GuiGraphics graphics) {
        long now = Util.getMillis();
        int shake = now - deniedAt < SHAKE_MILLIS ? (int) Math.round(2 * Math.sin((now - deniedAt) / 18.0)) : 0;
        int x = mapX() - 4 + shake;
        int y = mapY() + mapSize() + 7;
        int width = mapSize() + 8;
        boolean full = selected.size() >= data.maxChunks();
        graphics.fill(x, y, x + width, y + 12, 0xFF4A2D31);
        int fill = (width - 2) * Math.min(selected.size(), data.maxChunks()) / data.maxChunks();
        graphics.fill(x + 1, y + 1, x + 1 + fill, y + 11, full ? 0xFFB4302A : 0xFFB98A45);
        graphics.fill(x + 1, y + 1, x + 1 + fill, y + 3, full ? 0xFFD9605A : 0xFFE4B763);
        Component count = Component.translatable("brassanchor.chart.count", selected.size(), data.maxChunks());
        graphics.drawString(font, count, x + (width - font.width(count)) / 2, y + 2, 0xF8F8EC, true);
    }

    @Override
    protected void renderWindowForeground(GuiGraphics graphics, int mouseX, int mouseY, float partialTicks) {
        GuiGameElement.of(new ItemStack(ModContent.CHART_ANCHOR_ITEM.get()))
                .<GuiGameElement.GuiRenderBuilder>at(guiLeft + windowWidth + 12, guiTop + windowHeight - 39, -190)
                .scale(3)
                .render(graphics);
        for (Renderable renderable : getRenderables()) {
            if (renderable instanceof IconButton button && button.isHovered() && !button.getToolTip().isEmpty()) {
                graphics.renderComponentTooltip(font, button.getToolTip(), mouseX, mouseY);
                return;
            }
        }
        long hover = offsetAt(mouseX, mouseY);
        if (hover != Long.MIN_VALUE && !painting) {
            graphics.renderComponentTooltip(font, chunkTooltip(hover), mouseX, mouseY);
        }
    }

    /** Tooltip in Creates Art: blaue Ueberschrift, grauer Zustand, kursive Bedienhinweise. */
    private List<Component> chunkTooltip(long offset) {
        ChunkPos center = new ChunkPos(data.mapCenter());
        int x = center.x + ChunkPos.getX(offset);
        int z = center.z + ChunkPos.getZ(offset);
        List<Component> lines = new ArrayList<>();
        lines.add(Component.translatable("brassanchor.chart.chunk", x, z)
                .withStyle(style -> style.withColor(AbstractSimiWidget.HEADER_RGB.getRGB())));
        String state = offset == AnchorShape.CENTER ? "anchor" : selected.contains(offset) ? "on" : "off";
        lines.add(Component.translatable("brassanchor.chart.state_" + state).withStyle(ChatFormatting.GRAY));
        if (!minecraft.level.getChunkSource().hasChunk(x, z)) {
            lines.add(Component.translatable("brassanchor.chart.unseen").withStyle(ChatFormatting.GRAY));
        }
        lines.add(Component.translatable("brassanchor.chart.controls_paint").withStyle(ChatFormatting.DARK_GRAY, ChatFormatting.ITALIC));
        lines.add(Component.translatable("brassanchor.chart.controls_area").withStyle(ChatFormatting.DARK_GRAY, ChatFormatting.ITALIC));
        return lines;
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

    /** Nimmt einen Chunk dazu. Gibt false zurueck, wenn er schon dabei ist oder das Budget voll ist. */
    private boolean add(long offset) {
        if (selected.contains(offset) || Math.abs(ChunkPos.getX(offset)) > data.maxRadius()
                || Math.abs(ChunkPos.getZ(offset)) > data.maxRadius()) {
            return false;
        }
        if (selected.size() >= data.maxChunks()) {
            if (Util.getMillis() - deniedAt > SHAKE_MILLIS) {
                deniedAt = Util.getMillis();
                play(AllSoundEvents.DENY.getMainEvent(), 1f);
            }
            return false;
        }
        selected.add(offset);
        addedAt.put(offset, Util.getMillis());
        return true;
    }

    private void paint(long offset) {
        if (offset == AnchorShape.CENTER) {
            return;
        }
        if (paintValue ? add(offset) : selected.remove(offset)) {
            tick(selected.size() / (float) data.maxChunks());
        }
    }

    /** Creates Scroll-Ticken, die Tonhoehe steigt mit dem belegten Budget. */
    private static void tick(float position) {
        play(AllSoundEvents.SCROLL_VALUE.getMainEvent(), 1.2f + 0.6f * Math.min(position, 1f));
    }

    private static void play(SoundEvent sound, float pitch) {
        Minecraft.getInstance().getSoundManager().play(SimpleSoundInstance.forUI(sound, pitch));
    }

    @Override
    public boolean mouseClicked(double mouseX, double mouseY, int button) {
        long offset = offsetAt(mouseX, mouseY);
        if (offset != Long.MIN_VALUE && (button == 0 || button == 1)) {
            paintValue = button == 0 && !selected.contains(offset);
            if (hasShiftDown()) {
                paintValue = button == 0;
                areaStart = areaEnd = offset;
            } else {
                painting = true;
                paint(offset);
            }
            return true;
        }
        return super.mouseClicked(mouseX, mouseY, button);
    }

    @Override
    public boolean mouseDragged(double mouseX, double mouseY, int button, double dragX, double dragY) {
        long offset = offsetAt(mouseX, mouseY);
        if (offset != Long.MIN_VALUE) {
            if (areaStart != Long.MIN_VALUE) {
                areaEnd = offset;
                return true;
            }
            if (painting) {
                paint(offset);
                return true;
            }
        }
        return super.mouseDragged(mouseX, mouseY, button, dragX, dragY);
    }

    @Override
    public boolean mouseReleased(double mouseX, double mouseY, int button) {
        painting = false;
        if (areaStart != Long.MIN_VALUE) {
            applyArea();
            areaStart = Long.MIN_VALUE;
            return true;
        }
        return super.mouseReleased(mouseX, mouseY, button);
    }

    /** Das gezogene Rechteck uebernehmen, bei knappem Budget die Chunks nahe am Anker zuerst. */
    private void applyArea() {
        LongArrayList chunks = new LongArrayList();
        for (int x = Math.min(ChunkPos.getX(areaStart), ChunkPos.getX(areaEnd));
                x <= Math.max(ChunkPos.getX(areaStart), ChunkPos.getX(areaEnd)); x++) {
            for (int z = Math.min(ChunkPos.getZ(areaStart), ChunkPos.getZ(areaEnd));
                    z <= Math.max(ChunkPos.getZ(areaStart), ChunkPos.getZ(areaEnd)); z++) {
                chunks.add(ChunkPos.asLong(x, z));
            }
        }
        chunks.sort((a, b) -> Integer.compare(ChunkPos.getX(a) * ChunkPos.getX(a) + ChunkPos.getZ(a) * ChunkPos.getZ(a),
                ChunkPos.getX(b) * ChunkPos.getX(b) + ChunkPos.getZ(b) * ChunkPos.getZ(b)));
        for (long chunk : chunks) {
            if (paintValue) {
                add(chunk);
            } else if (chunk != AnchorShape.CENTER) {
                selected.remove(chunk);
            }
        }
        tick(selected.size() / (float) data.maxChunks());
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
