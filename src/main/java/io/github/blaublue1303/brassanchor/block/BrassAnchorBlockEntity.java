package io.github.blaublue1303.brassanchor.block;

import com.simibubi.create.api.equipment.goggles.IHaveGoggleInformation;
import io.github.blaublue1303.brassanchor.AnchorConfig;
import io.github.blaublue1303.brassanchor.ModContent;
import io.github.blaublue1303.brassanchor.loading.AnchorManager;
import io.github.blaublue1303.brassanchor.loading.AnchorShape;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.component.DataComponentMap;
import net.minecraft.core.component.DataComponents;
import net.minecraft.world.Nameable;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.network.protocol.Packet;
import net.minecraft.network.protocol.game.ClientGamePacketListener;
import net.minecraft.network.protocol.game.ClientboundBlockEntityDataPacket;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;

import java.util.List;

/**
 * Speichert nur den Radius. Tickt nie: Laden und Entladen erledigt der {@link AnchorManager}.
 */
public class BrassAnchorBlockEntity extends BlockEntity implements IHaveGoggleInformation, Nameable {
    public static final String RADIUS_KEY = "Radius";
    public static final String PLACER_KEY = "Placer";
    public static final String PLACER_NAME_KEY = "PlacerName";

    public static final String NAME_KEY = "CustomName";

    public static final String SHAPE_KEY = "Shape";

    private int radius = -1;
    /** Gewaehlte Chunks eines Karten-Ankers, siehe {@link AnchorShape}. */
    private long[] shape = {AnchorShape.CENTER};
    /** Spieler, der den Anker platziert hat (fuer das Limit pro Spieler und /brassanchor list). */
    @org.jetbrains.annotations.Nullable
    private java.util.UUID placer;
    /** Name des Besitzers zum Anzeigen (Goggles, Status). Wird mit dem Anker gespeichert und gesendet. */
    @org.jetbrains.annotations.Nullable
    private String placerName;
    private boolean limited;
    /** Warum der Anker pausiert, obwohl er eingeschaltet ist. */
    public enum Pause { NONE, OWNER_OFFLINE, DIMENSION_DISABLED }

    private Pause pause = Pause.NONE;
    /** Name aus Amboss oder Namensschild-Item, zur Unterscheidung vieler Anker. */
    @org.jetbrains.annotations.Nullable
    private Component customName;
    private boolean chunkUnloading;

    // Nur auf dem Client: Drehwinkel der Kettentrommel fuer den Renderer
    private float drumAngle;
    private float lastDrumTime = -1;

    public BrassAnchorBlockEntity(BlockPos pos, BlockState state) {
        super(ModContent.BRASS_ANCHOR_BE.get(), pos, state);
    }

    public int getRadius() {
        if (radius < 0) {
            radius = AnchorConfig.defaultRadius();
        }
        return radius;
    }

    public void setRadius(int radius) {
        this.radius = radius;
        changed();
    }

    /** Karten-Anker: die Chunks werden einzeln gewaehlt statt ueber einen Radius. */
    public boolean isChart() {
        return getBlockState().getBlock() instanceof ChartAnchorBlock;
    }

    /** Die geladenen Chunks relativ zum eigenen, in den Grenzen der Server-Config. */
    public long[] offsets() {
        return isChart() ? AnchorShape.clampChart(shape)
                : AnchorShape.square(Math.min(getRadius(), AnchorConfig.maxRadius()));
    }

    public void setShape(long[] offsets) {
        long[] next = AnchorShape.clampChart(offsets);
        if (!java.util.Arrays.equals(shape, next)) {
            shape = next;
            changed();
        }
    }

    /** Fuer Anzeige und Rahmen (auf dem Client zaehlt, was der Server geschickt hat). */
    public long[] displayOffsets() {
        return isChart() ? shape : AnchorShape.square(getRadius());
    }

    @org.jetbrains.annotations.Nullable
    public java.util.UUID getPlacer() {
        return placer;
    }

    public void setPlacer(@org.jetbrains.annotations.Nullable java.util.UUID placer) {
        this.placer = placer;
        setChanged();
    }

    @org.jetbrains.annotations.Nullable
    public String getPlacerName() {
        return placerName;
    }

    public void setPlacerName(@org.jetbrains.annotations.Nullable String name) {
        if (!java.util.Objects.equals(this.placerName, name)) {
            this.placerName = name;
            changed();
        }
    }

    public boolean isLimited() {
        return limited;
    }

    public void setLimited(boolean limited) {
        if (this.limited != limited) {
            this.limited = limited;
            changed();
        }
    }

    public Pause getPause() {
        return pause;
    }

    public void setPause(Pause pause) {
        if (this.pause != pause) {
            this.pause = pause;
            changed();
        }
    }

    @Override
    public Component getName() {
        return customName != null ? customName : getBlockState().getBlock().getName();
    }

    @Override
    @org.jetbrains.annotations.Nullable
    public Component getCustomName() {
        return customName;
    }

    @Override
    protected void applyImplicitComponents(BlockEntity.DataComponentInput input) {
        super.applyImplicitComponents(input);
        customName = input.get(DataComponents.CUSTOM_NAME);
    }

    @Override
    protected void collectImplicitComponents(DataComponentMap.Builder components) {
        super.collectImplicitComponents(components);
        components.set(DataComponents.CUSTOM_NAME, customName);
    }

    @Override
    @SuppressWarnings("deprecation")
    public void removeComponentsFromTag(CompoundTag tag) {
        tag.remove(NAME_KEY);
    }

    /** Laedt dieser Anker gerade? */
    public boolean isLoadingChunks() {
        return getBlockState().getValue(BrassAnchorBlock.ACTIVE) && !limited && pause == Pause.NONE;
    }

    /** Darf dieser Spieler den Anker verstellen? Immer ja, ausser {@code ownerOnlyChanges} ist an. */
    public boolean mayChange(net.minecraft.world.entity.player.Player player) {
        return !AnchorConfig.ownerOnlyChanges() || placer == null || placer.equals(player.getUUID())
                || player.hasPermissions(2);
    }

    private void changed() {
        setChanged();
        if (level != null && !level.isClientSide) {
            level.sendBlockUpdated(worldPosition, getBlockState(), getBlockState(), Block.UPDATE_CLIENTS);
        }
    }

    public static int sideLength(int radius) {
        return 2 * radius + 1;
    }

    /** Anzahl der Chunks, die ein Anker mit diesem Radius laedt: (2r+1)². */
    public static int chunkCount(int radius) {
        int side = sideLength(radius);
        return side * side;
    }

    // ------------------------------------------------------------------ Lebenszyklus

    @Override
    public void onLoad() {
        super.onLoad();
        if (level instanceof ServerLevel server) {
            AnchorManager.get(server).requestUpdate(worldPosition);
        }
    }

    @Override
    public void onChunkUnloaded() {
        super.onChunkUnloaded();
        // Chunk wird nur entladen (Server stoppt o. ae.): Tickets bleiben gespeichert.
        chunkUnloading = true;
    }

    @Override
    public void setRemoved() {
        super.setRemoved();
        if (!chunkUnloading && level instanceof ServerLevel server) {
            // Abgebaut, ersetzt, von Create in eine Contraption gepackt oder von Sable verschoben.
            AnchorManager.get(server).remove(server, worldPosition);
        }
    }

    @Override
    public void clearRemoved() {
        super.clearRemoved();
        chunkUnloading = false;
    }

    // ------------------------------------------------------------------ Speichern / Sync

    @Override
    protected void saveAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.saveAdditional(tag, registries);
        tag.putInt(RADIUS_KEY, getRadius());
        if (isChart()) {
            tag.putLongArray(SHAPE_KEY, shape);
        }
        if (placer != null) {
            tag.putUUID(PLACER_KEY, placer);
        }
        if (placerName != null) {
            tag.putString(PLACER_NAME_KEY, placerName);
        }
        if (customName != null) {
            tag.putString(NAME_KEY, Component.Serializer.toJson(customName, registries));
        }
    }

    @Override
    protected void loadAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.loadAdditional(tag, registries);
        if (tag.contains(RADIUS_KEY)) {
            radius = tag.getInt(RADIUS_KEY);
        }
        if (tag.contains(SHAPE_KEY)) {
            shape = tag.getLongArray(SHAPE_KEY);
        }
        limited = tag.getBoolean("Limited");
        if (tag.hasUUID(PLACER_KEY)) {
            placer = tag.getUUID(PLACER_KEY);
        }
        pause = Pause.values()[Math.floorMod(tag.getInt("Pause"), Pause.values().length)];
        customName = tag.contains(NAME_KEY) ? parseCustomNameSafe(tag.getString(NAME_KEY), registries) : null;
        placerName = tag.contains(PLACER_NAME_KEY) ? tag.getString(PLACER_NAME_KEY) : null;
    }

    @Override
    public CompoundTag getUpdateTag(HolderLookup.Provider registries) {
        CompoundTag tag = new CompoundTag();
        tag.putInt(RADIUS_KEY, getRadius());
        tag.putBoolean("Limited", limited);
        if (isChart()) {
            tag.putLongArray(SHAPE_KEY, offsets());
        }
        tag.putInt("Pause", pause.ordinal());
        if (customName != null) {
            tag.putString(NAME_KEY, Component.Serializer.toJson(customName, registries));
        }
        if (placerName != null) {
            tag.putString(PLACER_NAME_KEY, placerName);
        }
        return tag;
    }

    @Override
    public Packet<ClientGamePacketListener> getUpdatePacket() {
        return ClientboundBlockEntityDataPacket.create(this);
    }

    // ------------------------------------------------------------------ Animation (Client)

    /** Grad pro Tick: eine Umdrehung in 8 Sekunden. */
    private static final float DRUM_SPEED = 360F / 160F;

    /**
     * Liefert den aktuellen Winkel der Kettentrommel. Die Trommel dreht sich nur, solange der Anker
     * wirklich laedt; abgeschaltet oder durch das Limit gesperrt bleibt sie dort stehen, wo sie war.
     */
    public float drumAngle(float partialTick) {
        if (level == null) {
            return drumAngle;
        }
        float now = level.getGameTime() + partialTick;
        float dt = lastDrumTime < 0 ? 0 : Math.max(0, Math.min(now - lastDrumTime, 20));
        lastDrumTime = now;
        if (isLoadingChunks()) {
            drumAngle = (drumAngle - dt * DRUM_SPEED) % 720F;
        }
        return drumAngle;
    }

    // ------------------------------------------------------------------ Anzeige

    /** Zustand in einer Zeile: an, aus oder wartet auf ein Limit. */
    public MutableComponent stateLine() {
        int r = getRadius();
        if (!getBlockState().getValue(BrassAnchorBlock.ACTIVE)) {
            return Component.translatable("brassanchor.status.off").withStyle(ChatFormatting.RED);
        }
        if (pause == Pause.DIMENSION_DISABLED) {
            return Component.translatable("brassanchor.status.dimension_disabled").withStyle(ChatFormatting.RED);
        }
        if (pause == Pause.OWNER_OFFLINE) {
            return Component.translatable("brassanchor.status.owner_offline").withStyle(ChatFormatting.RED);
        }
        if (limited) {
            return Component.translatable("brassanchor.status.limited").withStyle(ChatFormatting.RED);
        }
        if (isChart()) {
            return Component.translatable("brassanchor.status.on_chart", displayOffsets().length)
                    .withStyle(ChatFormatting.GREEN);
        }
        return Component.translatable("brassanchor.status.on", sideLength(r), chunkCount(r))
                .withStyle(ChatFormatting.GREEN);
    }

    /** Status fuer den Schleichen-Rechtsklick: Zustand, dahinter der Besitzer, falls bekannt. */
    public MutableComponent statusLine() {
        MutableComponent line = customName == null ? stateLine()
                : Component.empty().append(customName).append(": ").append(stateLine());
        if (placerName != null) {
            line.append(Component.literal(" · ")).append(ownerLine());
        }
        return line;
    }

    /** Besitzer als Text, grau. */
    public MutableComponent ownerLine() {
        return Component.translatable("brassanchor.status.owner", placerName).withStyle(ChatFormatting.GRAY);
    }

    @Override
    public boolean addToGoggleTooltip(List<Component> tooltip, boolean isPlayerSneaking) {
        int r = getRadius();
        tooltip.add(Component.literal("    ").append(customName == null ? Component.translatable("brassanchor.goggles.title")
                : Component.empty().append(customName).append(":")));
        tooltip.add(Component.literal("    ").append(stateLine()));
        tooltip.add(Component.literal("    ").append((isChart()
                ? Component.translatable("brassanchor.goggles.chunks_chart", displayOffsets().length)
                : Component.translatable("brassanchor.goggles.chunks", sideLength(r), chunkCount(r)))
                .withStyle(ChatFormatting.GRAY)));
        if (placerName != null) {
            tooltip.add(Component.literal("    ").append(ownerLine()));
        }
        tooltip.add(Component.literal("    ").append(Component.translatable("brassanchor.goggles.ticking")
                .withStyle(ChatFormatting.GRAY)));
        return true;
    }
}
