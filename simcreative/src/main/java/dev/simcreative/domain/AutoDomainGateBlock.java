package dev.simcreative.domain;

import com.mojang.serialization.MapCodec;
import dev.simcreative.ModRegistry;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.Containers;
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
import net.minecraft.world.phys.shapes.VoxelShape;

import java.util.List;

/**
 * Automated Astral Domain Gate (simcreative:auto_domain_gate):
 * Mid-to-late-game autonomous portal gate that detects Domain Bots inside nearby containers (3-block radius),
 * pulls matching tier keys, clears the chosen domain automatically, and deposits complete artifact sets,
 * abundant artifact experience, and boss drops directly back into nearby containers.
 */
public class AutoDomainGateBlock extends HorizontalDirectionalBlock implements EntityBlock {
    public static final MapCodec<AutoDomainGateBlock> CODEC = simpleCodec(AutoDomainGateBlock::new);
    public static final BooleanProperty ACTIVE = BooleanProperty.create("active");

    public AutoDomainGateBlock() {
        this(BlockBehaviour.Properties.of()
                .mapColor(MapColor.QUARTZ)
                .strength(4.0F, 1200.0F)
                .sound(SoundType.STONE)
                .noOcclusion()
                .lightLevel(state -> state.getValue(ACTIVE) ? 15 : 8)
                .requiresCorrectToolForDrops());
    }

    public AutoDomainGateBlock(BlockBehaviour.Properties properties) {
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
            Direction facing = context.getHorizontalDirection().getOpposite();
            if (!DomainProxyBlock.canPlaceGate(context.getLevel(), context.getClickedPos(), facing)) {
                if (!context.getLevel().isClientSide() && context.getPlayer() instanceof ServerPlayer sp) {
                    sp.displayClientMessage(Component.literal("自动化秘境之门需要 3×5 净空空间，请清理周围遮挡方块。").withStyle(ChatFormatting.RED), true);
                }
                return null;
            }
            return defaultBlockState()
                    .setValue(FACING, facing)
                    .setValue(ACTIVE, false);
        }

    @Override
    public void setPlacedBy(Level level, BlockPos pos, BlockState state, LivingEntity placer, ItemStack stack) {
        super.setPlacedBy(level, pos, state, placer, stack);
        if (!level.isClientSide()) {
            DomainProxyBlock.placeGateProxies(level, pos, state.getValue(FACING));
        }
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
        return DomainProxyBlock.gateShape(0, 0, state.getValue(FACING), state.getValue(ACTIVE), false);
    }

    @Override
    public VoxelShape getCollisionShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        return DomainProxyBlock.gateShape(0, 0, state.getValue(FACING), state.getValue(ACTIVE), true);
    }

    @Override
    public BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
        return new AutoDomainGateBlockEntity(pos, state);
    }

    @Override
    public <T extends BlockEntity> BlockEntityTicker<T> getTicker(Level level, BlockState state, BlockEntityType<T> type) {
        if (type != ModRegistry.AUTO_DOMAIN_GATE_BE.get()) return null;
        return level.isClientSide()
                ? (lvl, pos, st, be) -> AutoDomainGateBlockEntity.clientTick(lvl, pos, st, (AutoDomainGateBlockEntity) be)
                : (lvl, pos, st, be) -> AutoDomainGateBlockEntity.serverTick(lvl, pos, st, (AutoDomainGateBlockEntity) be);
    }

    @Override
    protected ItemInteractionResult useItemOn(ItemStack stack, BlockState state, Level level, BlockPos pos,
                                              Player player, InteractionHand hand, BlockHitResult hit) {
        if (!level.isClientSide() && player instanceof ServerPlayer sp
                && level.getBlockEntity(pos) instanceof AutoDomainGateBlockEntity be) {
            if (sp.isShiftKeyDown()) {
                be.toggleEnabled(sp);
            } else {
                be.openScreen(sp);
            }
        }
        return ItemInteractionResult.sidedSuccess(level.isClientSide());
    }

    @Override
    protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hit) {
        if (!level.isClientSide() && player instanceof ServerPlayer sp
                && level.getBlockEntity(pos) instanceof AutoDomainGateBlockEntity be) {
            if (sp.isShiftKeyDown()) {
                be.toggleEnabled(sp);
            } else {
                be.openScreen(sp);
            }
        }
        return InteractionResult.sidedSuccess(level.isClientSide());
    }

    @Override
    protected void onRemove(BlockState state, Level level, BlockPos pos, BlockState newState, boolean movedByPiston) {
        if (!state.is(newState.getBlock())) {
            if (!level.isClientSide()) {
                DomainProxyBlock.removeGateProxies(level, pos, state.getValue(FACING));
            }
            if (level.getBlockEntity(pos) instanceof AutoDomainGateBlockEntity be) {
                for (int i = 0; i < be.keyBuffer().getSlots(); i++) {
                    ItemStack s = be.keyBuffer().getStackInSlot(i);
                    if (!s.isEmpty()) {
                        Containers.dropItemStack(level, pos.getX() + 0.5, pos.getY() + 0.5, pos.getZ() + 0.5, s);
                    }
                }
                for (ItemStack pending : be.drainPaidPendingOutputs()) {
                    if (!pending.isEmpty()) {
                        Containers.dropItemStack(level, pos.getX() + 0.5, pos.getY() + 0.5, pos.getZ() + 0.5, pending);
                    }
                }
                for (ItemStack refund : be.drainPendingKeyRefunds()) {
                    if (!refund.isEmpty()) {
                        Containers.dropItemStack(level, pos.getX() + 0.5, pos.getY() + 0.5, pos.getZ() + 0.5, refund);
                    }
                }
            }
        }
        super.onRemove(state, level, pos, newState, movedByPiston);
    }

    @Override
    public void appendHoverText(ItemStack stack, Item.TooltipContext context, List<Component> tooltip, TooltipFlag flag) {
        tooltip.add(Component.translatable("tooltip.simcreative.auto_domain_gate.desc1").withStyle(ChatFormatting.AQUA));
        tooltip.add(Component.translatable("tooltip.simcreative.auto_domain_gate.desc2").withStyle(ChatFormatting.GRAY));
    }
}
