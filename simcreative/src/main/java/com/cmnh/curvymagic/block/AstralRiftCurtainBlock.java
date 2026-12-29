package com.cmnh.curvymagic.block;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LevelAccessor;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.RenderShape;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.EnumProperty;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;
import net.neoforged.neoforge.common.CommonHooks;

/**
 * Raycast-transparent, collisionless astral light-curtain volume
 * ({@code curvy_magic:astral_rift_curtain}) spanning the {@code 2x2 .. 5x5} opening of a
 * {@code cmnh:astral_frame} ring.
 *
 * <ul>
 *   <li>Returns {@link Shapes#empty()} for both collision and selection/raycast shapes so there is
 *       zero block hitbox outline or block feel inside the portal opening.</li>
 *   <li>Rendered as a single seamless stretched astral light curtain by
 *       {@code AstralRiftPortalRenderer}.</li>
 *   <li>Triggers native {@link #entityInside} item transmutation via {@code PortalTransform} and
 *       auto-collapses via {@link #updateShape} if any surrounding frame block is broken or if a
 *       block is placed inside the opening.</li>
 * </ul>
 */
public final class AstralRiftCurtainBlock extends Block {
    public static final EnumProperty<Direction.Axis> AXIS = BlockStateProperties.HORIZONTAL_AXIS;

    public AstralRiftCurtainBlock(Properties properties) {
        super(properties);
        this.registerDefaultState(this.stateDefinition.any().setValue(AXIS, Direction.Axis.X));
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(AXIS);
    }

    @Override
    protected RenderShape getRenderShape(BlockState state) {
        return RenderShape.INVISIBLE;
    }

    @Override
    protected VoxelShape getCollisionShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        return Shapes.empty();
    }

    @Override
    protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        return Shapes.empty();
    }

    @Override
    protected boolean canBeReplaced(BlockState state, BlockPlaceContext useContext) {
        return true;
    }

    @Override
    protected BlockState updateShape(
        BlockState state,
        Direction facing,
        BlockState facingState,
        LevelAccessor level,
        BlockPos currentPos,
        BlockPos facingPos
    ) {
        Direction.Axis curtainAxis = state.getValue(AXIS);
        Direction.Axis dirAxis = facing.getAxis();
        if (dirAxis == Direction.Axis.Y || dirAxis == curtainAxis) {
            boolean validSameCurtain = facingState.is(this) && facingState.getValue(AXIS) == curtainAxis;
            Block frameBlock = BuiltInRegistries.BLOCK.get(AstralRiftManager.ASTRAL_FRAME_ID);
            boolean validFrame = frameBlock != Blocks.AIR && facingState.is(frameBlock);
            if (!validSameCurtain && !validFrame) {
                return Blocks.AIR.defaultBlockState();
            }
        }
        return super.updateShape(state, facing, facingState, level, currentPos, facingPos);
    }

    @Override
    protected void entityInside(BlockState state, Level level, BlockPos pos, Entity entity) {
        if (level.isClientSide() || !entity.isAlive()) return;

        Direction.Axis axis = state.getValue(AXIS);
        double planeDist = axis == Direction.Axis.X
            ? Math.abs(entity.getZ() - (pos.getZ() + 0.5))
            : Math.abs(entity.getX() - (pos.getX() + 0.5));
        if (planeDist > 0.45) return;

        if (entity instanceof ItemEntity itemEntity) {
            CommonHooks.onTravelToDimension(itemEntity, AstralRiftManager.ASTRAL_RIFT_DIM_KEY);
        } else if (entity instanceof Player player && (level.getGameTime() % 10L == 0L)) {
            player.addEffect(new MobEffectInstance(MobEffects.NIGHT_VISION, 400, 0, true, false, true));
            player.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SPEED, 200, 0, true, true, true));
        }
    }

    @Override
    protected void onRemove(BlockState state, Level level, BlockPos pos, BlockState newState, boolean movedByPiston) {
        super.onRemove(state, level, pos, newState, movedByPiston);
        if (!level.isClientSide() && !state.is(newState.getBlock())) {
            AstralRiftManager.collapseConnected(level, pos);
        }
    }
}
