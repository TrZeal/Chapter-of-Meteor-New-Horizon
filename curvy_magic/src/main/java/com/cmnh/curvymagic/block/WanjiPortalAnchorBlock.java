package com.cmnh.curvymagic.block;

import javax.annotation.Nullable;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.ItemInteractionResult;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.EntityBlock;
import net.minecraft.world.level.block.Mirror;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.minecraft.world.level.block.state.properties.DirectionProperty;
import net.minecraft.world.level.block.state.properties.EnumProperty;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;

/**
 * Corner anchor block ({@code curvy_magic:wanji_portal_anchor}, 万机星穹锚点) for the
 * 4-corner {@code 9x4} Wanji Starlight Portal.
 *
 * <p>When idle ({@code ACTIVE == false}), renders as a full 6-face orientable block.
 * When active ({@code ACTIVE == true}), carves open its inner {@code 8x8} quadrant
 * into a 3D golden L-bracket so the stretched portal light curtain embeds exact
 * {@code 0.5} block ({@code 8px x 8px}) inside all 4 corner blocks.</p>
 */
public final class WanjiPortalAnchorBlock extends Block implements EntityBlock {
    public static final DirectionProperty FACING = BlockStateProperties.HORIZONTAL_FACING;
    public static final BooleanProperty ACTIVE = BooleanProperty.create("active");
    public static final EnumProperty<Direction.Axis> PORTAL_AXIS = BlockStateProperties.HORIZONTAL_AXIS;
    public static final EnumProperty<WanjiCorner> CORNER = EnumProperty.create("corner", WanjiCorner.class);

    public WanjiPortalAnchorBlock(Properties properties) {
        super(properties);
        this.registerDefaultState(this.stateDefinition.any()
            .setValue(FACING, Direction.NORTH)
            .setValue(ACTIVE, false)
            .setValue(PORTAL_AXIS, Direction.Axis.X)
            .setValue(CORNER, WanjiCorner.BOTTOM_LEFT));
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(FACING, ACTIVE, PORTAL_AXIS, CORNER);
    }

    @Override
    public BlockState getStateForPlacement(BlockPlaceContext context) {
        return this.defaultBlockState().setValue(FACING, context.getHorizontalDirection().getOpposite());
    }

    @Override
    public VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        return Shapes.block();
    }

    @Override
    public void setPlacedBy(Level level, BlockPos pos, BlockState state, @Nullable LivingEntity placer, ItemStack stack) {
        super.setPlacedBy(level, pos, state, placer, stack);
        if (!level.isClientSide()) {
            Player player = placer instanceof Player p ? p : null;
            WanjiPortalManager.tryActivateFromAnchor(level, pos, player, false);
        }
    }

    @Override
    protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hitResult) {
        if (state.getValue(ACTIVE)) {
            return InteractionResult.PASS;
        }
        if (!level.isClientSide()) {
            WanjiPortalManager.tryActivateFromAnchor(level, pos, player, true);
        }
        return InteractionResult.sidedSuccess(level.isClientSide());
    }

    @Override
    protected ItemInteractionResult useItemOn(
        ItemStack stack,
        BlockState state,
        Level level,
        BlockPos pos,
        Player player,
        InteractionHand hand,
        BlockHitResult hitResult
    ) {
        if (state.getValue(ACTIVE) || stack.getItem() instanceof BlockItem) {
            return ItemInteractionResult.PASS_TO_DEFAULT_BLOCK_INTERACTION;
        }
        if (!level.isClientSide()) {
            WanjiPortalManager.tryActivateFromAnchor(level, pos, player, true);
        }
        return ItemInteractionResult.sidedSuccess(level.isClientSide());
    }

    @Override
    protected void onRemove(BlockState state, Level level, BlockPos pos, BlockState newState, boolean movedByPiston) {
        if (!state.is(newState.getBlock())) {
            BlockPos savedOrigin = null;
            BlockEntity be = level.getBlockEntity(pos);
            if (be instanceof WanjiPortalAnchorBlockEntity anchorBe) {
                savedOrigin = anchorBe.getOriginPos();
            }
            super.onRemove(state, level, pos, newState, movedByPiston);
            if (!level.isClientSide() && state.getValue(ACTIVE)) {
                WanjiPortalManager.collapseFromBrokenAnchor(level, pos, state, savedOrigin);
            }
            return;
        }
        super.onRemove(state, level, pos, newState, movedByPiston);
    }

    @Nullable
    @Override
    public BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
        return new WanjiPortalAnchorBlockEntity(pos, state);
    }

    @Override
    protected BlockState rotate(BlockState state, Rotation rotation) {
        return state.setValue(FACING, rotation.rotate(state.getValue(FACING)));
    }

    @Override
    protected BlockState mirror(BlockState state, Mirror mirror) {
        return state.rotate(mirror.getRotation(state.getValue(FACING)));
    }
}
