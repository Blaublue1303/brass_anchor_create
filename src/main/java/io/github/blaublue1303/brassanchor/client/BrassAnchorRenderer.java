package io.github.blaublue1303.brassanchor.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import io.github.blaublue1303.brassanchor.BrassAnchor;
import io.github.blaublue1303.brassanchor.block.BrassAnchorBlock;
import io.github.blaublue1303.brassanchor.block.BrassAnchorBlockEntity;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderer;
import net.minecraft.client.renderer.blockentity.BlockEntityRendererProvider;
import net.minecraft.client.resources.model.BakedModel;
import net.minecraft.client.resources.model.ModelResourceLocation;
import net.minecraft.core.Direction;
import net.minecraft.world.level.block.state.BlockState;

/**
 * Zeichnet die drehende Kettentrommel (Welle, Trommel, Sperrraeder) der Ankerwinde.
 * Das Gehaeuse kommt ganz normal aus dem Blockmodell, nur dieser Teil bewegt sich.
 */
public class BrassAnchorRenderer implements BlockEntityRenderer<BrassAnchorBlockEntity> {
    public static final ModelResourceLocation DRUM =
            ModelResourceLocation.standalone(BrassAnchor.id("block/brass_anchor_drum"));

    /** Fernrohr des Karten-Ankers. */
    public static final ModelResourceLocation SIGHT =
            ModelResourceLocation.standalone(BrassAnchor.id("block/chart_anchor_sight"));

    /** Hoehe der Wellenachse im Modell (12 von 16 Pixeln). */
    private static final float AXIS_Y = 12F / 16F;

    private static final float SIGHT_Z = 15F / 16F;

    public BrassAnchorRenderer(BlockEntityRendererProvider.Context context) {}

    @Override
    public void render(BrassAnchorBlockEntity anchor, float partialTick, PoseStack poseStack,
                       MultiBufferSource buffers, int light, int overlay) {
        BlockState state = anchor.getBlockState();
        if (!state.hasProperty(BrassAnchorBlock.FACING)) {
            return;
        }
        boolean chart = anchor.isChart();
        BakedModel model = Minecraft.getInstance().getModelManager().getModel(chart ? SIGHT : DRUM);
        Direction facing = state.getValue(BrassAnchorBlock.FACING);

        poseStack.pushPose();
        // gleiche Drehung wie im Blockstate (north = 0, east = 90, ...)
        poseStack.translate(0.5, 0.5, 0.5);
        poseStack.mulPose(Axis.YP.rotationDegrees(-(facing.toYRot() + 180F)));
        poseStack.translate(-0.5, -0.5, -0.5);
        if (chart) {
            // Fernrohr: langsam um die senkrechte Achse der Saeule
            poseStack.translate(0.5, 0, SIGHT_Z);
            poseStack.mulPose(Axis.YP.rotationDegrees(anchor.drumAngle(partialTick) / 2));
            poseStack.translate(-0.5, 0, -SIGHT_Z);
        } else {
            // um die Wellenachse (X im Modell) drehen
            poseStack.translate(0.5, AXIS_Y, 0.5);
            poseStack.mulPose(Axis.XP.rotationDegrees(anchor.drumAngle(partialTick)));
            poseStack.translate(-0.5, -AXIS_Y, -0.5);
        }

        Minecraft.getInstance().getBlockRenderer().getModelRenderer().renderModel(poseStack.last(),
                buffers.getBuffer(RenderType.cutout()), state, model, 1F, 1F, 1F, light, overlay);
        poseStack.popPose();
    }
}
