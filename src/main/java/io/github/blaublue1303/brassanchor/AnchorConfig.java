package io.github.blaublue1303.brassanchor;

import net.neoforged.neoforge.common.ModConfigSpec;

/** Server-Konfiguration (liegt pro Welt unter serverconfig/brassanchor-server.toml). */
public final class AnchorConfig {
    public static final ModConfigSpec SPEC;

    public static final ModConfigSpec.IntValue MAX_RADIUS;
    public static final ModConfigSpec.IntValue DEFAULT_RADIUS;
    public static final ModConfigSpec.BooleanValue CONTRAPTIONS;
    public static final ModConfigSpec.BooleanValue SABLE;
    public static final ModConfigSpec.IntValue MAX_ANCHORS_PER_DIMENSION;
    public static final ModConfigSpec.IntValue MAX_ANCHORS_PER_PLAYER;
    public static final ModConfigSpec.BooleanValue ANNOUNCE_LIMIT_TO_OWNER;

    public static final ModConfigSpec.BooleanValue REQUIRE_OWNER_ONLINE;
    public static final ModConfigSpec.BooleanValue OWNER_ONLY_CHANGES;

    public static final ModConfigSpec.IntValue OFFLINE_GRACE_MINUTES;
    public static final ModConfigSpec.ConfigValue<java.util.List<? extends String>> DISABLED_DIMENSIONS;

    public static final ModConfigSpec.IntValue CHART_MAX_RADIUS;
    public static final ModConfigSpec.IntValue CHART_MAX_CHUNKS;

    static {
        ModConfigSpec.Builder b = new ModConfigSpec.Builder();
        MAX_RADIUS = b.comment("Largest radius players can set, in chunks. 0 = only the anchor's own chunk, 2 = 5x5 chunks.", "DE: Groesster einstellbarer Radius in Chunks. 0 = nur der eigene Chunk, 2 = 5x5 Chunks.")
                .defineInRange("maxRadius", 2, 0, 8);
        DEFAULT_RADIUS = b.comment("Radius a freshly placed anchor starts with.", "DE: Radius, mit dem ein frisch platzierter Anker startet.")
                .defineInRange("defaultRadius", 1, 0, 8);
        CONTRAPTIONS = b.comment("Anchors on Create contraptions and trains load the chunks around their current position.", "DE: Anker auf Create-Contraptions und Zuegen laden die Chunks um ihre aktuelle Position.")
                .define("loadOnContraptions", true);
        SABLE = b.comment("Anchors on Sable ships keep the ship loaded and load the chunks around it.", "DE: Anker auf Sable-Schiffen halten das Schiff geladen und laden die Chunks um seine Position.")
                .define("loadOnSableShips", true);
        MAX_ANCHORS_PER_DIMENSION = b.comment("Maximum number of active anchors per dimension, including anchors on contraptions, trains and ships (0 = unlimited).", "DE: Hoechstzahl aktiver Anker pro Dimension, inklusive Anker auf Contraptions, Zuegen und Schiffen (0 = unbegrenzt).")
                .defineInRange("maxAnchorsPerDimension", 0, 0, 100000);
        MAX_ANCHORS_PER_PLAYER = b.comment("Maximum number of active anchors per player in each dimension, counting standing anchors, anchors on contraptions and trains and anchors on ships (0 = unlimited).",
                        "DE: Hoechstzahl aktiver Anker pro Spieler und Dimension, inklusive Anker auf Contraptions, Zuegen und Schiffen (0 = unbegrenzt).")
                .defineInRange("maxAnchorsPerPlayer", 0, 0, 100000);
        ANNOUNCE_LIMIT_TO_OWNER = b.comment("Tell the owner in the action bar when an anchor starts waiting because of a limit, and when it starts again. Only online owners are told.",
                        "DE: Besitzer per Hotbar-Meldung benachrichtigen, wenn sein Anker wegen eines Limits wartet und wenn er wieder startet. Nur Besitzer, die online sind, bekommen sie.")
                .define("announceLimitToOwner", true);
        REQUIRE_OWNER_ONLINE = b.comment("Anchors only load while the player who placed them is online. Standing anchors and anchors on contraptions and trains pause; anchors on Sable ships are not affected.",
                        "DE: Anker laden nur, solange ihr Besitzer online ist. Stehende Anker und Anker auf Contraptions und Zuegen pausieren; Anker auf Sable-Schiffen sind nicht betroffen.")
                .define("requireOwnerOnline", false);
        OWNER_ONLY_CHANGES = b.comment("Only the owner and operators can change the radius of an anchor or use the wrench on it. Does not stop others from mining it.",
                        "DE: Nur Besitzer und Operatoren koennen den Radius aendern oder den Schraubenschluessel benutzen. Abbauen mit der Spitzhacke wird nicht verhindert.")
                .define("ownerOnlyChanges", false);
        OFFLINE_GRACE_MINUTES = b.comment("With requireOwnerOnline: minutes an anchor keeps loading after its owner left (0 = pause at once).",
                        "DE: Mit requireOwnerOnline: so viele Minuten laedt ein Anker nach dem Ausloggen des Besitzers weiter (0 = sofort pausieren).")
                .defineInRange("offlineGraceMinutes", 0, 0, 10080);
        DISABLED_DIMENSIONS = b.comment("Dimensions in which anchors never load anything, e.g. [\"minecraft:the_end\"].",
                        "DE: Dimensionen, in denen Anker nichts laden.")
                .defineListAllowEmpty("disabledDimensions", java.util.List.<String>of(), () -> "minecraft:the_end",
                        o -> o instanceof String);
        CHART_MAX_RADIUS = b.comment("Chart Anchor: how far from the anchor chunks can be picked on the map, in chunks. 4 = a 9x9 map.",
                        "DE: Karten-Anker: wie weit vom Anker entfernt Chunks auf der Karte waehlbar sind. 4 = Karte mit 9x9 Chunks.")
                .defineInRange("chartMaxRadius", 4, 1, 7);
        CHART_MAX_CHUNKS = b.comment("Chart Anchor: most chunks one anchor can load.", "DE: Karten-Anker: hoechstens so viele Chunks pro Anker.")
                .defineInRange("chartMaxChunks", 25, 1, 225);
        SPEC = b.build();
    }

    /** Liest einen Wert, auch wenn die Server-Config (z. B. auf dem Client) noch nicht geladen ist. */
    public static int maxRadius() {
        return SPEC.isLoaded() ? MAX_RADIUS.get() : MAX_RADIUS.getDefault();
    }

    public static int defaultRadius() {
        int d = SPEC.isLoaded() ? DEFAULT_RADIUS.get() : DEFAULT_RADIUS.getDefault();
        return Math.min(d, maxRadius());
    }

    public static boolean contraptions() {
        return SPEC.isLoaded() ? CONTRAPTIONS.get() : CONTRAPTIONS.getDefault();
    }

    public static boolean sable() {
        return SPEC.isLoaded() ? SABLE.get() : SABLE.getDefault();
    }

    public static int maxAnchorsPerDimension() {
        return SPEC.isLoaded() ? MAX_ANCHORS_PER_DIMENSION.get() : 0;
    }

    public static int maxAnchorsPerPlayer() {
        return SPEC.isLoaded() ? MAX_ANCHORS_PER_PLAYER.get() : 0;
    }

    public static boolean announceLimitToOwner() {
        return SPEC.isLoaded() ? ANNOUNCE_LIMIT_TO_OWNER.get() : ANNOUNCE_LIMIT_TO_OWNER.getDefault();
    }

    public static boolean requireOwnerOnline() {
        return SPEC.isLoaded() && REQUIRE_OWNER_ONLINE.get();
    }

    public static boolean ownerOnlyChanges() {
        return SPEC.isLoaded() && OWNER_ONLY_CHANGES.get();
    }

    public static int offlineGraceMinutes() {
        return SPEC.isLoaded() ? OFFLINE_GRACE_MINUTES.get() : 0;
    }

    public static boolean isDisabled(net.minecraft.resources.ResourceLocation dimension) {
        return SPEC.isLoaded() && DISABLED_DIMENSIONS.get().contains(dimension.toString());
    }

    public static int chartMaxRadius() {
        return SPEC.isLoaded() ? CHART_MAX_RADIUS.get() : CHART_MAX_RADIUS.getDefault();
    }

    public static int chartMaxChunks() {
        return SPEC.isLoaded() ? CHART_MAX_CHUNKS.get() : CHART_MAX_CHUNKS.getDefault();
    }

    private AnchorConfig() {}
}
