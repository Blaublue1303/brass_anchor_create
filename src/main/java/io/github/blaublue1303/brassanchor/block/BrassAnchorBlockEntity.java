package io.github.blaublue1303.brassanchor.block;

import com.simibubi.create.api.equipment.goggles.IHaveGoggleInformation;
import io.github.blaublue1303.brassanchor.AnchorConfig;
import io.github.blaublue1303.brassanchor.ModContent;
import io.github.blaublue1303.brassanchor.loading.AnchorManager;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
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
public class BrassAnchorBlockEntity extends BlockEntity implements IHaveGoggleInformation {
    public static final String RADIUS_KEY = "Radius";
    public static final String PLACER_KEY = "Placer";
    public static final String PLACER_NAME_KEY = "PlacerName";

    private int radius = -1;
    /** Spieler, der den Anker platziert hat (fuer das Limit pro Spieler und /brassanchor list). */
    @org.jetbrains.annotations.Nullable
    private java.util.UUID placer;
    /** Name des Besitzers zum Anzeigen (Goggles, Status). Wird mit dem Anker gespeichert und gesendet. */
    @org.jetbrains.annotations.Nullable
    private String placerName;
    private boolean limited;
    private boolean ownerOffline;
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

    /** Pausiert, weil der Besitzer offline ist ({@code requireOwnerOnline}). */
    public boolean isOwnerOffline() {
        return ownerOffline;
    }

    public void setOwnerOffline(boolean ownerOffline) {
        if (this.ownerOffline != ownerOffline) {
            this.ownerOffline = ownerOffline;
            changed();
        }
    }

    /** Laedt dieser Anker gerade? */
    public boolean isLoadingChunks() {
        return getBlockState().getValue(BrassAnchorBlock.ACTIVE) && !limited && !ownerOffline;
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
        if (placer != null) {
            tag.putUUID(PLACER_KEY, placer);
        }
        if (placerName != null) {
            tag.putString(PLACER_NAME_KEY, placerName);
        }
    }

    @Override
    protected void loadAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.loadAdditional(tag, registries);
        if (tag.contains(RADIUS_KEY)) {
            radius = tag.getInt(RADIUS_KEY);
        }
        limited = tag.getBoolean("Limited");
        if (tag.hasUUID(PLACER_KEY)) {
            placer = tag.getUUID(PLACER_KEY);
        }
        ownerOffline = tag.getBoolean("OwnerOffline");
        placerName = tag.contains(PLACER_NAME_KEY) ? tag.getString(PLACER_NAME_KEY) : null;
    }

    @Override
    public CompoundTag getUpdateTag(HolderLookup.Provider registries) {
        CompoundTag tag = new CompoundTag();
        tag.putInt(RADIUS_KEY, getRadius());
        tag.putBoolean("Limited", limited);
        tag.putBoolean("OwnerOffline", ownerOffline);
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
            drumAngle = (drumAngle - dt * DRUM_SPEED) % 360F;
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
        if (ownerOffline) {
            return Component.translatable("brassanchor.status.owner_offline").withStyle(ChatFormatting.RED);
        }
        if (limited) {
            return Component.translatable("brassanchor.status.limited").withStyle(ChatFormatting.RED);
        }
        return Component.translatable("brassanchor.status.on", sideLength(r), chunkCount(r))
                .withStyle(ChatFormatting.GREEN);
    }

    /** Status fuer den Schleichen-Rechtsklick: Zustand, dahinter der Besitzer, falls bekannt. */
    public MutableComponent statusLine() {
        MutableComponent line = stateLine();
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
        tooltip.add(Component.literal("    ").append(Component.translatable("brassanchor.goggles.title")));
        tooltip.add(Component.literal("    ").append(stateLine()));
        tooltip.add(Component.literal("    ").append(Component.translatable("brassanchor.goggles.chunks",
                sideLength(r), chunkCount(r)).withStyle(ChatFormatting.GRAY)));
        if (placerName != null) {
            tooltip.add(Component.literal("    ").append(ownerLine()));
        }
        tooltip.add(Component.literal("    ").append(Component.translatable("brassanchor.goggles.ticking")
                .withStyle(ChatFormatting.GRAY)));
        return true;
    }
}
