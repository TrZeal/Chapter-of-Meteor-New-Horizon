package com.cmnh.curvymagic.block;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.util.StringRepresentable;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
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
 * Collisionless, full-bright light-curtain volume block ({@code curvy_magic:wanji_portal_curtain},
 * 万机星穹传送门) spanning the 32 non-corner cells of the {@code 9x4} portal.
 *
 * <p>Visual rendering is handled as a single seamless high-resolution banner quad by
 * {@code WanjiPortalRenderer}; this block provides native {@link #entityInside} item
 * transmutation via {@code PortalTransform}, ambient light, Jade identification, and
 * clean teardown if punched or obstructed.</p>
 */
public final class WanjiPortalCurtainBlock extends Block {
    public enum CurtainPart implements StringRepresentable {
        CENTER("center"),
        TOP_EDGE("top_edge"),
        BOTTOM_EDGE("bottom_edge"),
        LEFT_EDGE("left_edge"),
        RIGHT_EDGE("right_edge");

        private final String name;

        CurtainPart(String name) {
            this.name = name;
        }

        @Override
        public String getSerializedName() {
            return this.name;
        }
    }

    public static final EnumProperty<Direction.Axis> AXIS = BlockStateProperties.HORIZONTAL_AXIS;
    public static final EnumProperty<CurtainPart> PART = EnumProperty.create("part", CurtainPart.class);

    // Thin 2px planar VoxelShapes clipped strictly to [0.5 .. 8.5] x [0.5 .. 3.5]
    private static final VoxelShape X_CENTER = Block.box(0, 0, 7, 16, 16, 9);
    private static final VoxelShape X_TOP = Block.box(0, 0, 7, 16, 8, 9);
    private static final VoxelShape X_BOTTOM = Block.box(0, 8, 7, 16, 16, 9);
    private static final VoxelShape X_LEFT = Block.box(8, 0, 7, 16, 16, 9);
    private static final VoxelShape X_RIGHT = Block.box(0, 0, 7, 8, 16, 9);

    private static final VoxelShape Z_CENTER = Block.box(7, 0, 0, 9, 16, 16);
    private static final VoxelShape Z_TOP = Block.box(7, 0, 0, 9, 8, 16);
    private static final VoxelShape Z_BOTTOM = Block.box(7, 8, 0, 9, 16, 16);
    private static final VoxelShape Z_LEFT = Block.box(7, 0, 8, 9, 16, 16);
    private static final VoxelShape Z_RIGHT = Block.box(7, 0, 0, 9, 16, 8);

    public WanjiPortalCurtainBlock(Properties properties) {
        super(properties);
        this.registerDefaultState(this.stateDefinition.any()
            .setValue(AXIS, Direction.Axis.X)
            .setValue(PART, CurtainPart.CENTER));
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(AXIS, PART);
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
        boolean xAxis = state.getValue(AXIS) == Direction.Axis.X;
        return switch (state.getValue(PART)) {
            case CENTER -> xAxis ? X_CENTER : Z_CENTER;
            case TOP_EDGE -> xAxis ? X_TOP : Z_TOP;
            case BOTTOM_EDGE -> xAxis ? X_BOTTOM : Z_BOTTOM;
            case LEFT_EDGE -> xAxis ? X_LEFT : Z_LEFT;
            case RIGHT_EDGE -> xAxis ? X_RIGHT : Z_RIGHT;
        };
    }

    @Override
    protected void entityInside(BlockState state, Level level, BlockPos pos, Entity entity) {
        if (level.isClientSide()) return;
        if (!(entity instanceof ItemEntity itemEntity) || !itemEntity.isAlive()) return;

        // Verify the item entity touches the actual [0.5 .. 8.5] x [0.5 .. 3.5] stretched light curtain
        Direction.Axis axis = state.getValue(AXIS);
        double relX = itemEntity.getX() - pos.getX();
        double relY = itemEntity.getY() + 0.15 - pos.getY();
        double relZ = itemEntity.getZ() - pos.getZ();

        double planeDist = axis == Direction.Axis.X ? Math.abs(relZ - 0.5) : Math.abs(relX - 0.5);
        if (planeDist > 0.45) return;

        double along = axis == Direction.Axis.X ? relX : relZ;
        CurtainPart part = state.getValue(PART);
        if (part == CurtainPart.TOP_EDGE && relY > 0.65) return;
        if (part == CurtainPart.BOTTOM_EDGE && relY < 0.35) return;
        if (part == CurtainPart.LEFT_EDGE && along < 0.35) return;
        if (part == CurtainPart.RIGHT_EDGE && along > 0.65) return;

        CommonHooks.onTravelToDimension(itemEntity, WanjiPortalManager.WANJI_PORTAL_DIM_KEY);
    }

    @Override
    protected void onRemove(BlockState state, Level level, BlockPos pos, BlockState newState, boolean movedByPiston) {
        super.onRemove(state, level, pos, newState, movedByPiston);
        if (!level.isClientSide() && !state.is(newState.getBlock())) {
            WanjiPortalManager.collapseAroundCurtain(level, pos, state);
        }
    }
}
