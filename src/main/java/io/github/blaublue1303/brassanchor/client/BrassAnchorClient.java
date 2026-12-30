package io.github.blaublue1303.brassanchor.client;

import io.github.blaublue1303.brassanchor.BrassAnchor;
import io.github.blaublue1303.brassanchor.ModContent;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.EntityRenderersEvent;
import net.neoforged.neoforge.client.event.ModelEvent;

/** Nur auf dem Client: Trommelmodell laden und den Renderer anmelden. */
@EventBusSubscriber(modid = BrassAnchor.MOD_ID, bus = EventBusSubscriber.Bus.MOD, value = Dist.CLIENT)
public final class BrassAnchorClient {
    private BrassAnchorClient() {}

    @SubscribeEvent
    public static void clientSetup(net.neoforged.fml.event.lifecycle.FMLClientSetupEvent event) {
        net.createmod.ponder.foundation.PonderIndex.addPlugin(new io.github.blaublue1303.brassanchor.client.ponder.BrassAnchorPonderPlugin());
    }

    @SubscribeEvent
    public static void registerModels(ModelEvent.RegisterAdditional event) {
        event.register(BrassAnchorRenderer.DRUM);
        event.register(BrassAnchorRenderer.SIGHT);
    }

    @SubscribeEvent
    public static void registerRenderers(EntityRenderersEvent.RegisterRenderers event) {
        event.registerBlockEntityRenderer(ModContent.BRASS_ANCHOR_BE.get(), BrassAnchorRenderer::new);
    }
}
