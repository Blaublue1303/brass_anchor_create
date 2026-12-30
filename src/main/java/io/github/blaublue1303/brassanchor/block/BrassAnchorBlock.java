package io.github.blaublue1303.brassanchor.block;

import com.mojang.serialization.MapCodec;
import com.simibubi.create.content.equipment.wrench.IWrenchable;
import io.github.blaublue1303.brassanchor.AnchorConfig;
import io.github.blaublue1303.brassanchor.loading.AnchorManager;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.BaseEntityBlock;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Mirror;
import net.minecraft.world.level.block.RenderShape;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.minecraft.world.level.block.state.properties.DirectionProperty;
import net.minecraft.world.phys.BlockHitResult;
import org.jetbrains.annotations.Nullable;

import java.util.List;

/**
 * Der Messing-Anker: eine kleine Ankerwinde aus Messing.
 *
 * Die Vorderseite (Kluese und Bremshebel) zeigt zum Spieler, der ihn platziert. Mit dem
 * Create-Schraubenschluessel laesst er sich drehen und (schleichend) abbauen.
 *
 * Rechtsklick: Radius durchschalten. Schleichen + Rechtsklick: Status anzeigen.
 * Ein Redstone-Signal schaltet den Anker ab (z. B. um eine Farm nur bei Bedarf laufen zu lassen).
 */
public class BrassAnchorBlock extends BaseEntityBlock implements IWrenchable {
    public static final MapCodec<BrassAnchorBlock> CODEC = simpleCodec(BrassAnchorBlock::new);
    public static final BooleanProperty ACTIVE = BlockStateProperties.LIT;
    public static final DirectionProperty FACING = BlockStateProperties.HORIZONTAL_FACING;

    public BrassAnchorBlock(Properties properties) {
        super(properties);
        registerDefaultState(stateDefinition.any().setValue(ACTIVE, true).setValue(FACING, Direction.NORTH));
    }

    @Override
    protected MapCodec<? extends BaseEntityBlock> codec() {
        return CODEC;
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(ACTIVE, FACING);
    }

    @Override
    public @Nullable BlockState getStateForPlacement(BlockPlaceContext context) {
        return defaultBlockState()
                .setValue(FACING, context.getHorizontalDirection().getOpposite())
                .setValue(ACTIVE, !context.getLevel().hasNeighborSignal(context.getClickedPos()));
    }

    @Override
    public void setPlacedBy(Level level, BlockPos pos, BlockState state, @Nullable net.minecraft.world.entity.LivingEntity placer, ItemStack stack) {
        super.setPlacedBy(level, pos, state, placer, stack);
        if (!level.isClientSide && placer instanceof Player player && level.getBlockEntity(pos) instanceof BrassAnchorBlockEntity anchor) {
            anchor.setPlacer(player.getUUID());
            anchor.setPlacerName(player.getGameProfile().getName());
            AnchorManager.get((ServerLevel) level).requestUpdate(pos);
        }
    }

    @Override
    protected BlockState rotate(BlockState state, Rotation rotation) {
        return state.setValue(FACING, rotation.rotate(state.getValue(FACING)));
    }

    @Override
    protected BlockState mirror(BlockState state, Mirror mirror) {
        return state.rotate(mirror.getRotation(state.getValue(FACING)));
    }

    @Override
    protected RenderShape getRenderShape(BlockState state) {
        return RenderShape.MODEL;
    }

    @Override
    public @Nullable BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
        return new BrassAnchorBlockEntity(pos, state);
    }

    // Absichtlich kein getTicker(): ein stehender Anker kostet pro Tick nichts.

    @Override
    protected void neighborChanged(BlockState state, Level level, BlockPos pos, Block block, BlockPos fromPos, boolean moving) {
        if (level.isClientSide) {
            return;
        }
        boolean active = !level.hasNeighborSignal(pos);
        if (active != state.getValue(ACTIVE)) {
            level.setBlock(pos, state.setValue(ACTIVE, active), Block.UPDATE_CLIENTS);
            AnchorManager.get((ServerLevel) level).requestUpdate(pos);
            level.updateNeighbourForOutputSignal(pos, this);
            // Bremshebel klappt um, die Kette ruckt
            level.playSound(null, pos, SoundEvents.CHAIN_PLACE, SoundSource.BLOCKS, 0.8F, active ? 0.9F : 0.7F);
            level.playSound(null, pos, SoundEvents.LEVER_CLICK, SoundSource.BLOCKS, 0.4F, active ? 0.6F : 0.5F);
        }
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
            return InteractionResult.SUCCESS;
        }
        if (!anchor.mayChange(player)) {
            denied(player, anchor);
            return InteractionResult.SUCCESS;
        }
        int max = AnchorConfig.maxRadius();
        int next = anchor.getRadius() >= max ? 0 : anchor.getRadius() + 1;
        anchor.setRadius(next);
        AnchorManager.get((ServerLevel) level).requestUpdate(pos);
        level.playSound(null, pos, SoundEvents.CHAIN_HIT, SoundSource.BLOCKS, 0.8F, 0.6F + next * 0.15F);
        player.displayClientMessage(Component.translatable("brassanchor.message.radius",
                BrassAnchorBlockEntity.sideLength(next), next).withStyle(ChatFormatting.GOLD), true);
        return InteractionResult.SUCCESS;
    }

    static void denied(Player player, BrassAnchorBlockEntity anchor) {
        player.displayClientMessage(Component.translatable("brassanchor.message.not_owner",
                anchor.getPlacerName() == null ? "?" : anchor.getPlacerName()).withStyle(ChatFormatting.RED), true);
    }

    @Override
    public InteractionResult onWrenched(BlockState state, UseOnContext context) {
        return wrenchDenied(context) ? InteractionResult.FAIL : IWrenchable.super.onWrenched(state, context);
    }

    @Override
    public InteractionResult onSneakWrenched(BlockState state, UseOnContext context) {
        return wrenchDenied(context) ? InteractionResult.FAIL : IWrenchable.super.onSneakWrenched(state, context);
    }

    private static boolean wrenchDenied(UseOnContext context) {
        Player player = context.getPlayer();
        if (player == null || !(context.getLevel().getBlockEntity(context.getClickedPos()) instanceof BrassAnchorBlockEntity anchor)
                || anchor.mayChange(player)) {
            return false;
        }
        if (!context.getLevel().isClientSide) {
            denied(player, anchor);
        }
        return true;
    }

    /** Komparator: 0, wenn der Anker nichts laedt, sonst Radius + 1 (Karten-Anker: Zahl der Chunks, hoechstens 15). */
    @Override
    protected boolean hasAnalogOutputSignal(BlockState state) {
        return true;
    }

    @Override
    protected int getAnalogOutputSignal(BlockState state, Level level, BlockPos pos) {
        return level.getBlockEntity(pos) instanceof BrassAnchorBlockEntity anchor && anchor.isLoadingChunks()
                ? Math.min(15, anchor.isChart() ? anchor.displayOffsets().length : anchor.getRadius() + 1) : 0;
    }

    @Override
    public void appendHoverText(ItemStack stack, Item.TooltipContext context, List<Component> tooltip, TooltipFlag flag) {
        tooltip.add(Component.translatable("brassanchor.tooltip.1").withStyle(ChatFormatting.GRAY));
        tooltip.add(Component.translatable("brassanchor.tooltip.2").withStyle(ChatFormatting.DARK_GRAY));
    }
}
