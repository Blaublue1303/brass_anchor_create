package io.github.blaublue1303.brassanchor.client.ponder;

import io.github.blaublue1303.brassanchor.block.BrassAnchorBlock;
import net.createmod.catnip.math.Pointing;
import net.createmod.ponder.api.PonderPalette;
import net.createmod.ponder.api.scene.SceneBuilder;
import net.createmod.ponder.api.scene.SceneBuildingUtil;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.phys.Vec3;

/**
 * Ponder-Szene fuer den Messing-Anker. Die Texte stehen als Standard (Englisch) hier und in den Sprachdateien
 * unter {@code brassanchor.ponder.brass_anchor.*}.
 */
public final class BrassAnchorScenes {
    private BrassAnchorScenes() {}

    public static void anchor(SceneBuilder scene, SceneBuildingUtil util) {
        scene.title("brass_anchor", "Keeping chunks loaded with the Brass Anchor");
        scene.configureBasePlate(0, 0, 5);
        scene.showBasePlate();
        scene.idle(10);

        BlockPos anchor = util.grid().at(2, 1, 2);
        BlockPos lever = util.grid().at(3, 1, 2);
        Vec3 top = util.vector().topOf(anchor);

        scene.world().showSection(util.select().position(anchor), Direction.DOWN);
        scene.idle(20);

        scene.overlay().showText(80)
                .text("The Brass Anchor keeps the chunks around it loaded, even when no player is nearby")
                .pointAt(top)
                .placeNearTarget()
                .attachKeyFrame();
        scene.idle(90);

        scene.overlay().showText(70)
                .text("Machines, crops and animals in these chunks keep working")
                .colored(PonderPalette.GREEN)
                .pointAt(top)
                .placeNearTarget();
        scene.idle(80);

        scene.overlay().showControls(top, Pointing.DOWN, 50).rightClick();
        scene.overlay().showText(60)
                .text("Right-click it to change the radius, from 1x1 up to 5x5 chunks by default")
                .pointAt(top)
                .placeNearTarget()
                .attachKeyFrame();
        scene.idle(70);

        scene.overlay().showControls(top, Pointing.DOWN, 50).rightClick().whileSneaking();
        scene.overlay().showText(60)
                .text("Sneak and right-click to see its status")
                .pointAt(top)
                .placeNearTarget();
        scene.idle(70);

        scene.world().showSection(util.select().position(lever), Direction.DOWN);
        scene.idle(15);
        scene.world().toggleRedstonePower(util.select().position(lever));
        scene.world().modifyBlock(anchor, s -> s.setValue(BrassAnchorBlock.ACTIVE, false), false);
        scene.effects().indicateRedstone(lever);
        scene.overlay().showText(70)
                .text("A redstone signal turns it off, for example to run a farm only when needed")
                .colored(PonderPalette.RED)
                .pointAt(top)
                .placeNearTarget()
                .attachKeyFrame();
        scene.idle(80);

        scene.world().toggleRedstonePower(util.select().position(lever));
        scene.world().modifyBlock(anchor, s -> s.setValue(BrassAnchorBlock.ACTIVE, true), false);
        scene.idle(10);

        scene.overlay().showText(90)
                .text("On a contraption, a train or a Sable ship it rides along and loads the chunks around its current position")
                .pointAt(top)
                .placeNearTarget()
                .attachKeyFrame();
        scene.idle(100);
        scene.markAsFinished();
    }
}
