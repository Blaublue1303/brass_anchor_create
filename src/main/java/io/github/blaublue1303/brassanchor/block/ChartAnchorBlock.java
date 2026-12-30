package io.github.blaublue1303.brassanchor.block;

import com.mojang.serialization.MapCodec;
import io.github.blaublue1303.brassanchor.net.ChartNetwork;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.BaseEntityBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;

import java.util.List;

/**
 * Der Karten-Anker: wie der Messing-Anker, aber die geladenen Chunks werden einzeln auf einer Karte
 * gewaehlt. Die Form muss kein Rechteck sein.
 */
public class ChartAnchorBlock extends BrassAnchorBlock {
    public static final MapCodec<ChartAnchorBlock> CHART_CODEC = simpleCodec(ChartAnchorBlock::new);

    public ChartAnchorBlock(Properties properties) {
        super(properties);
    }

    @Override
    protected MapCodec<? extends BaseEntityBlock> codec() {
        return CHART_CODEC;
    }

    @Override
    protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hit) {
        if (!(level.getBlockEntity(pos) instanceof BrassAnchorBlockEntity anchor)) {
            return InteractionResult.PASS;
        }
        if (level.isClientSide) {
            return InteractionResult.SUCCESS;
        }
        if (player.isShiftKeyDown()) {
            player.displayClientMessage(anchor.statusLine(), true);
        } else if (!anchor.mayChange(player)) {
            denied(player, anchor);
        } else if (player instanceof ServerPlayer serverPlayer) {
            ChartNetwork.open(serverPlayer, anchor);
        }
        return InteractionResult.SUCCESS;
    }

    @Override
    public void appendHoverText(ItemStack stack, Item.TooltipContext context, List<Component> tooltip, TooltipFlag flag) {
        tooltip.add(Component.translatable("brassanchor.tooltip.chart.1").withStyle(ChatFormatting.GRAY));
        tooltip.add(Component.translatable("brassanchor.tooltip.chart.2").withStyle(ChatFormatting.DARK_GRAY));
    }
}
