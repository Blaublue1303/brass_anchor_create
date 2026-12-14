package io.github.blaublue1303.brassanchor.client.ponder;

import io.github.blaublue1303.brassanchor.BrassAnchor;
import io.github.blaublue1303.brassanchor.ModContent;
import net.createmod.ponder.api.registration.PonderPlugin;
import net.createmod.ponder.api.registration.PonderSceneRegistrationHelper;
import net.minecraft.resources.ResourceLocation;

/** Meldet die Ponder-Szene des Messing-Ankers an (Taste W im Tooltip, wie bei Create-Bloecken). */
public final class BrassAnchorPonderPlugin implements PonderPlugin {
    @Override
    public String getModId() {
        return BrassAnchor.MOD_ID;
    }

    @Override
    public void registerScenes(PonderSceneRegistrationHelper<ResourceLocation> helper) {
        helper.forComponents(ModContent.BRASS_ANCHOR.getId())
                .addStoryBoard("brass_anchor", BrassAnchorScenes::anchor);
    }
}
