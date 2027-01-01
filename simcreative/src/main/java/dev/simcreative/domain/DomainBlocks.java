package dev.simcreative.domain;

import com.mojang.serialization.MapCodec;
import dev.simcreative.ModRegistry;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.ItemInteractionResult;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.EntityBlock;
import net.minecraft.world.level.block.HorizontalDirectionalBlock;
import net.minecraft.world.level.block.RenderShape;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityTicker;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.minecraft.world.level.material.MapColor;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;

import java.util.List;

/**
 * Astral Domain blocks:
 * - DomainGateBlock: Genshin-style white marble portal gate (full 3.4x4.6 multi-block interactive archway
 *   with model-matched VoxelShapes via DomainProxyBlock).
 * - DomainPylonBlock: Genshin-inspired floating 3D celestial activation sword suspended at arena center
 *   (full-body 3-block interaction hitbox, ZERO collision, dissolves on right-click fight start).
 */
public final class DomainBlocks {
    private DomainBlocks() { }

    public static class DomainGateBlock extends HorizontalDirectionalBlock implements EntityBlock {
        public static final MapCodec<DomainGateBlock> CODEC = simpleCodec(DomainGateBlock::new);
        public static final BooleanProperty OPEN = BooleanProperty.create("open");

        public DomainGateBlock() {
            this(BlockBehaviour.Properties.of()
                    .mapColor(MapColor.QUARTZ)
                    .strength(4.0F, 1200.0F)
                    .sound(SoundType.STONE)
                    .noOcclusion()
                    .lightLevel(state -> state.getValue(OPEN) ? 15 : 8)
                    .requiresCorrectToolForDrops());
        }

        public DomainGateBlock(BlockBehaviour.Properties properties) {
            super(properties);
            registerDefaultState(stateDefinition.any()
                    .setValue(FACING, Direction.NORTH)
                    .setValue(OPEN, false));
        }

        @Override
        protected MapCodec<? extends HorizontalDirectionalBlock> codec() {
            return CODEC;
        }

        @Override
        public BlockState getStateForPlacement(BlockPlaceContext context) {
            Direction facing = context.getHorizontalDirection().getOpposite();
            if (!DomainProxyBlock.canPlaceGate(context.getLevel(), context.getClickedPos(), facing)) {
                if (!context.getLevel().isClientSide() && context.getPlayer() instanceof ServerPlayer sp) {
                    sp.displayClientMessage(Component.literal("秘境之门需要 3×5 净空空间，请清理周围遮挡方块。").withStyle(ChatFormatting.RED), true);
                }
                return null;
            }
            return defaultBlockState()
                    .setValue(FACING, facing)
                    .setValue(OPEN, false);
        }

        @Override
        public void setPlacedBy(Level level, BlockPos pos, BlockState state, LivingEntity placer, ItemStack stack) {
            super.setPlacedBy(level, pos, state, placer, stack);
            if (!level.isClientSide()) {
                DomainProxyBlock.placeGateProxies(level, pos, state.getValue(FACING));
            }
        }

        @Override
        protected void onRemove(BlockState state, Level level, BlockPos pos, BlockState newState, boolean movedByPiston) {
            if (!state.is(newState.getBlock()) && !level.isClientSide()) {
                DomainProxyBlock.removeGateProxies(level, pos, state.getValue(FACING));
            }
            super.onRemove(state, level, pos, newState, movedByPiston);
        }

        @Override
        protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
            builder.add(FACING, OPEN);
        }

        @Override
        public RenderShape getRenderShape(BlockState state) {
            return RenderShape.INVISIBLE;
        }

        @Override
        public VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
            return DomainProxyBlock.gateShape(0, 0, state.getValue(FACING), state.getValue(OPEN), false);
        }

        @Override
        public VoxelShape getCollisionShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
            return DomainProxyBlock.gateShape(0, 0, state.getValue(FACING), state.getValue(OPEN), true);
        }

        @Override
        public BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
            return new DomainGateBlockEntity(pos, state);
        }

        @Override
        public <T extends BlockEntity> BlockEntityTicker<T> getTicker(Level level, BlockState state, BlockEntityType<T> type) {
            if (type != ModRegistry.DOMAIN_GATE_BE.get()) return null;
            return level.isClientSide()
                    ? (lvl, pos, st, be) -> DomainGateBlockEntity.clientTick(lvl, pos, st, (DomainGateBlockEntity) be)
                    : (lvl, pos, st, be) -> DomainGateBlockEntity.serverTick(lvl, pos, st, (DomainGateBlockEntity) be);
        }

        @Override
        protected ItemInteractionResult useItemOn(ItemStack stack, BlockState state, Level level, BlockPos pos,
                                                  Player player, InteractionHand hand, BlockHitResult hit) {
            if (stack.getItem() instanceof DomainKeyItem keyItem) {
                if (!level.isClientSide() && player instanceof ServerPlayer sp
                        && level.getBlockEntity(pos) instanceof DomainGateBlockEntity gateBe) {
                    if (gateBe.tryKeyActivate(sp, keyItem)) {
                        return ItemInteractionResult.CONSUME;
                    }
                    DomainManager.onGateInteract(sp, pos);
                }
                return ItemInteractionResult.sidedSuccess(level.isClientSide());
            }
            return ItemInteractionResult.PASS_TO_DEFAULT_BLOCK_INTERACTION;
        }

        @Override
        protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hit) {
            if (!level.isClientSide() && player instanceof ServerPlayer sp) {
                if (player.isShiftKeyDown() && level.getBlockEntity(pos) instanceof DomainGateBlockEntity gateBe
                        && gateBe.gateState() != DomainGateBlockEntity.STATE_IDLE) {
                    gateBe.cancelAndClose(sp);
                } else {
                    DomainManager.onGateInteract(sp, pos);
                }
            }
            return InteractionResult.sidedSuccess(level.isClientSide());
        }

        @Override
        public void appendHoverText(ItemStack stack, Item.TooltipContext context, List<Component> tooltip, TooltipFlag flag) {
            tooltip.add(Component.translatable("tooltip.simcreative.domain_gate.desc").withStyle(ChatFormatting.GRAY));
        }
    }

    public static class DomainPylonBlock extends HorizontalDirectionalBlock implements EntityBlock {
        public static final MapCodec<DomainPylonBlock> CODEC = simpleCodec(DomainPylonBlock::new);
        public static final BooleanProperty ACTIVE = BooleanProperty.create("active");

        public DomainPylonBlock() {
            this(BlockBehaviour.Properties.of()
                    .mapColor(MapColor.COLOR_PURPLE)
                    .strength(-1.0F, 3600000.0F)
                    .sound(SoundType.AMETHYST)
                    .noOcclusion()
                    .lightLevel(state -> 14)
                    .noLootTable());
        }

        public DomainPylonBlock(BlockBehaviour.Properties properties) {
            super(properties);
            registerDefaultState(stateDefinition.any()
                    .setValue(FACING, Direction.NORTH)
                    .setValue(ACTIVE, false));
        }

        @Override
        protected MapCodec<? extends HorizontalDirectionalBlock> codec() {
            return CODEC;
        }

        @Override
        public BlockState getStateForPlacement(BlockPlaceContext context) {
            return defaultBlockState().setValue(FACING, context.getHorizontalDirection().getOpposite());
        }

        @Override
        public void setPlacedBy(Level level, BlockPos pos, BlockState state, LivingEntity placer, ItemStack stack) {
            super.setPlacedBy(level, pos, state, placer, stack);
            if (!level.isClientSide()) {
                DomainProxyBlock.placeSwordProxies(level, pos);
            }
        }

        @Override
        protected void onRemove(BlockState state, Level level, BlockPos pos, BlockState newState, boolean movedByPiston) {
            if (!state.is(newState.getBlock()) && !level.isClientSide()) {
                DomainProxyBlock.removeSwordProxies(level, pos);
            }
            super.onRemove(state, level, pos, newState, movedByPiston);
        }

        @Override
        protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
            builder.add(FACING, ACTIVE);
        }

        @Override
        public RenderShape getRenderShape(BlockState state) {
            return RenderShape.INVISIBLE;
        }

        @Override
        public VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
            return DomainProxyBlock.swordShape(0, false);
        }

        @Override
        public VoxelShape getCollisionShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
            return Shapes.empty();
        }

        @Override
        public BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
            return new DomainPylonBlockEntity(pos, state);
        }

        @Override
        public <T extends BlockEntity> BlockEntityTicker<T> getTicker(Level level, BlockState state, BlockEntityType<T> type) {
            if (level.isClientSide() || type != ModRegistry.DOMAIN_PYLON_BE.get()) return null;
            return (lvl, pos, st, be) -> DomainPylonBlockEntity.serverTick(lvl, pos, st, (DomainPylonBlockEntity) be);
        }

        @Override
        protected ItemInteractionResult useItemOn(ItemStack stack, BlockState state, Level level, BlockPos pos,
                                                  Player player, InteractionHand hand, BlockHitResult hit) {
            if (!level.isClientSide() && player instanceof ServerPlayer sp) {
                DomainManager.onPylonInteract(sp, pos);
            }
            return ItemInteractionResult.sidedSuccess(level.isClientSide());
        }

        @Override
        protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hit) {
            if (!level.isClientSide() && player instanceof ServerPlayer sp) {
                DomainManager.onPylonInteract(sp, pos);
            }
            return InteractionResult.sidedSuccess(level.isClientSide());
        }

        @Override
        public void appendHoverText(ItemStack stack, Item.TooltipContext context, List<Component> tooltip, TooltipFlag flag) {
            tooltip.add(Component.translatable("tooltip.simcreative.domain_pylon.desc").withStyle(ChatFormatting.GRAY));
        }

        public static void placeSwordWithProxies(Level level, BlockPos pos, Direction facing) {
            BlockState state = ModRegistry.DOMAIN_PYLON.get().defaultBlockState()
                    .setValue(FACING, facing)
                    .setValue(ACTIVE, false);
            level.setBlock(pos, state, Block.UPDATE_ALL);
            DomainProxyBlock.placeSwordProxies(level, pos);
        }

        public static void removeSwordWithProxies(Level level, BlockPos pos) {
            if (level == null || pos == null) return;
            DomainProxyBlock.removeSwordProxies(level, pos);
            if (level.getBlockState(pos).is(ModRegistry.DOMAIN_PYLON.get())) {
                level.setBlock(pos, Blocks.AIR.defaultBlockState(), Block.UPDATE_ALL);
            }
        }
    }
}
