package dev.simcreative.domain;

import com.mojang.serialization.MapCodec;
import dev.simcreative.ModRegistry;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.ItemInteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LevelReader;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.EntityBlock;
import net.minecraft.world.level.block.RenderShape;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.material.MapColor;
import net.minecraft.world.level.material.PushReaction;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;

import java.util.HashSet;
import java.util.Set;

/**
 * Invisible structural hitbox & interaction proxy block for multi-block Astral Domain visuals:
 * - DomainGateBlock & AutoDomainGateBlock: 13-block archway (3 wide x 4 tall + apex crest) with
 *   model-matched VoxelShapes (pillars, plinth, entablature, curved arch, crest, and open/closed doors).
 * - DomainPylonBlock (floating activation sword): 3-block tall full-body interactive hitbox with ZERO collision.
 */
public final class DomainProxyBlock extends Block implements EntityBlock {
    public static final MapCodec<DomainProxyBlock> CODEC = simpleCodec(DomainProxyBlock::new);

    /** Guards against recursive destroy loops when breaking either a proxy or its master block. */
    private static final ThreadLocal<Set<BlockPos>> TEARING_DOWN = ThreadLocal.withInitial(HashSet::new);

    /** 12 local (localX, dy) offsets around master (0, 0) matching the 3.4w x 4.6h temple archway silhouette. */
    private static final int[][] GATE_PROXY_OFFSETS = {
            {-1, 0}, {1, 0},
            {-1, 1}, {0, 1}, {1, 1},
            {-1, 2}, {0, 2}, {1, 2},
            {-1, 3}, {0, 3}, {1, 3},
            {0, 4}
    };

    private static final VoxelShape SWORD_SHAPE_Y0 = Block.box(4.0, 2.0, 4.0, 12.0, 16.0, 12.0);
    private static final VoxelShape SWORD_SHAPE_Y1 = Block.box(1.0, 0.0, 1.0, 15.0, 16.0, 15.0);
    private static final VoxelShape SWORD_SHAPE_Y2 = Block.box(3.0, 0.0, 3.0, 13.0, 14.0, 13.0);

    public DomainProxyBlock() {
        this(BlockBehaviour.Properties.of()
                .mapColor(MapColor.NONE)
                .strength(4.0F, 1200.0F)
                .sound(SoundType.STONE)
                .noOcclusion()
                .noLootTable()
                .pushReaction(PushReaction.BLOCK));
    }

    public DomainProxyBlock(BlockBehaviour.Properties properties) {
        super(properties);
    }

    @Override
    protected MapCodec<? extends Block> codec() {
        return CODEC;
    }

    @Override
    public RenderShape getRenderShape(BlockState state) {
        return RenderShape.INVISIBLE;
    }

    @Override
    public BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
        return new DomainProxyBlockEntity(pos, state);
    }

    @Override
    public float getDestroyProgress(BlockState state, Player player, BlockGetter level, BlockPos pos) {
        if (level.getBlockEntity(pos) instanceof DomainProxyBlockEntity proxy) {
            BlockPos master = proxy.masterPos();
            if (!master.equals(pos)) {
                BlockState masterState = level.getBlockState(master);
                if (masterState.is(ModRegistry.DOMAIN_PYLON.get())) {
                    return 0.0F; // Unbreakable floating sword inside domains (unless creative)
                }
                if (masterState.is(ModRegistry.DOMAIN_GATE.get()) || masterState.is(ModRegistry.AUTO_DOMAIN_GATE.get())) {
                    return masterState.getDestroyProgress(player, level, master);
                }
            }
        }
        return super.getDestroyProgress(state, player, level, pos);
    }

    @Override
    public VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        return resolvePartShape(level, pos, false);
    }

    @Override
    public VoxelShape getCollisionShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        return resolvePartShape(level, pos, true);
    }

    @Override
    protected ItemInteractionResult useItemOn(ItemStack stack, BlockState state, Level level, BlockPos pos,
                                              Player player, InteractionHand hand, BlockHitResult hit) {
        if (level.getBlockEntity(pos) instanceof DomainProxyBlockEntity proxy) {
            BlockPos master = proxy.masterPos();
            if (!master.equals(pos)) {
                BlockState masterState = level.getBlockState(master);
                if (masterState.is(ModRegistry.DOMAIN_GATE.get())
                        || masterState.is(ModRegistry.AUTO_DOMAIN_GATE.get())
                        || masterState.is(ModRegistry.DOMAIN_PYLON.get())) {
                    BlockHitResult redirected = new BlockHitResult(hit.getLocation(), hit.getDirection(), master, hit.isInside());
                    return masterState.useItemOn(stack, level, player, hand, redirected);
                }
            }
        }
        return ItemInteractionResult.PASS_TO_DEFAULT_BLOCK_INTERACTION;
    }

    @Override
    protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hit) {
        if (level.getBlockEntity(pos) instanceof DomainProxyBlockEntity proxy) {
            BlockPos master = proxy.masterPos();
            if (!master.equals(pos)) {
                BlockState masterState = level.getBlockState(master);
                if (masterState.is(ModRegistry.DOMAIN_GATE.get())
                        || masterState.is(ModRegistry.AUTO_DOMAIN_GATE.get())
                        || masterState.is(ModRegistry.DOMAIN_PYLON.get())) {
                    BlockHitResult redirected = new BlockHitResult(hit.getLocation(), hit.getDirection(), master, hit.isInside());
                    return masterState.useWithoutItem(level, player, redirected);
                }
            }
        }
        return InteractionResult.PASS;
    }

    @Override
    public BlockState playerWillDestroy(Level level, BlockPos pos, BlockState state, Player player) {
        if (!level.isClientSide() && level.getBlockEntity(pos) instanceof DomainProxyBlockEntity proxy) {
            BlockPos master = proxy.masterPos();
            if (!master.equals(pos) && !TEARING_DOWN.get().contains(master)) {
                BlockState masterState = level.getBlockState(master);
                if (masterState.is(ModRegistry.DOMAIN_GATE.get())
                        || masterState.is(ModRegistry.AUTO_DOMAIN_GATE.get())
                        || masterState.is(ModRegistry.DOMAIN_PYLON.get())) {
                    boolean drop = !player.isCreative() && !(masterState.is(ModRegistry.DOMAIN_PYLON.get()));
                    level.destroyBlock(master, drop, player);
                }
            }
        }
        return super.playerWillDestroy(level, pos, state, player);
    }

    @Override
    public ItemStack getCloneItemStack(BlockState state, HitResult target, LevelReader level, BlockPos pos, Player player) {
        if (level.getBlockEntity(pos) instanceof DomainProxyBlockEntity proxy) {
            BlockPos master = proxy.masterPos();
            if (!master.equals(pos)) {
                BlockState masterState = level.getBlockState(master);
                if (masterState.is(ModRegistry.DOMAIN_GATE.get())
                        || masterState.is(ModRegistry.AUTO_DOMAIN_GATE.get())
                        || masterState.is(ModRegistry.DOMAIN_PYLON.get())) {
                    return masterState.getCloneItemStack(target, level, master, player);
                }
            }
        }
        return ItemStack.EMPTY;
    }

    // ── Placement & Cleanup Helpers ──

    /**
     * Checks that every proxy cell of the 3x5 gate archway is within build height, loaded,
     * and air/replaceable before allowing a gate block to be placed.
     */
    public static boolean canPlaceGate(Level level, BlockPos masterPos, Direction facing) {
        if (level == null || masterPos == null || facing == null) return false;
        if (level.isOutsideBuildHeight(masterPos)) return false;
        for (int[] off : GATE_PROXY_OFFSETS) {
            BlockPos target = gateOffsetPos(masterPos, facing, off[0], off[1]);
            if (level.isOutsideBuildHeight(target)) return false;
            if (!level.isLoaded(target)) return false;
            BlockState existing = level.getBlockState(target);
            if (!existing.isAir() && !existing.canBeReplaced()) {
                return false;
            }
        }
        return true;
    }

    public static void placeGateProxies(Level level, BlockPos masterPos, Direction facing) {
        if (level == null || level.isClientSide() || masterPos == null) return;
        BlockState proxyState = ModRegistry.DOMAIN_PROXY.get().defaultBlockState();
        for (int[] off : GATE_PROXY_OFFSETS) {
            BlockPos target = gateOffsetPos(masterPos, facing, off[0], off[1]);
            BlockState existing = level.getBlockState(target);
            if (existing.isAir() || existing.canBeReplaced()) {
                level.setBlock(target, proxyState, Block.UPDATE_ALL);
                if (level.getBlockEntity(target) instanceof DomainProxyBlockEntity pbe) {
                    pbe.bind(masterPos, DomainProxyBlockEntity.KIND_GATE);
                    level.sendBlockUpdated(target, proxyState, proxyState, Block.UPDATE_CLIENTS);
                }
            }
        }
    }

    public static void ensureGateProxies(Level level, BlockPos masterPos, Direction facing) {
        if (level == null || level.isClientSide() || masterPos == null) return;
        BlockState proxyState = ModRegistry.DOMAIN_PROXY.get().defaultBlockState();
        for (int[] off : GATE_PROXY_OFFSETS) {
            BlockPos target = gateOffsetPos(masterPos, facing, off[0], off[1]);
            if (!level.isLoaded(target)) continue;
            BlockState existing = level.getBlockState(target);
            if (existing.is(ModRegistry.DOMAIN_PROXY.get())) {
                if (level.getBlockEntity(target) instanceof DomainProxyBlockEntity pbe && !pbe.isBoundTo(masterPos)) {
                    // Belongs to another structure; leave untouched
                    continue;
                }
            } else if (existing.isAir()) {
                level.setBlock(target, proxyState, Block.UPDATE_ALL);
                if (level.getBlockEntity(target) instanceof DomainProxyBlockEntity pbe) {
                    pbe.bind(masterPos, DomainProxyBlockEntity.KIND_GATE);
                    level.sendBlockUpdated(target, proxyState, proxyState, Block.UPDATE_CLIENTS);
                }
            }
        }
    }

    public static void removeGateProxies(Level level, BlockPos masterPos, Direction facing) {
        if (level == null || level.isClientSide() || masterPos == null) return;
        Set<BlockPos> active = TEARING_DOWN.get();
        if (!active.add(masterPos.immutable())) return;
        try {
            for (int[] off : GATE_PROXY_OFFSETS) {
                BlockPos target = gateOffsetPos(masterPos, facing, off[0], off[1]);
                if (level.getBlockState(target).is(ModRegistry.DOMAIN_PROXY.get())
                        && level.getBlockEntity(target) instanceof DomainProxyBlockEntity pbe
                        && pbe.isBoundTo(masterPos)) {
                    level.setBlock(target, Blocks.AIR.defaultBlockState(), Block.UPDATE_ALL);
                }
            }
        } finally {
            active.remove(masterPos);
        }
    }

    public static void placeSwordProxies(Level level, BlockPos masterPos) {
        if (level == null || level.isClientSide() || masterPos == null) return;
        BlockState proxyState = ModRegistry.DOMAIN_PROXY.get().defaultBlockState();
        for (int dy = 1; dy <= 2; dy++) {
            BlockPos target = masterPos.above(dy);
            BlockState existing = level.getBlockState(target);
            if (existing.isAir() || existing.canBeReplaced()) {
                level.setBlock(target, proxyState, Block.UPDATE_ALL);
                if (level.getBlockEntity(target) instanceof DomainProxyBlockEntity pbe) {
                    pbe.bind(masterPos, DomainProxyBlockEntity.KIND_SWORD);
                    level.sendBlockUpdated(target, proxyState, proxyState, Block.UPDATE_CLIENTS);
                }
            }
        }
    }

    public static void removeSwordProxies(Level level, BlockPos masterPos) {
        if (level == null || level.isClientSide() || masterPos == null) return;
        Set<BlockPos> active = TEARING_DOWN.get();
        if (!active.add(masterPos.immutable())) return;
        try {
            for (int dy = 1; dy <= 2; dy++) {
                BlockPos target = masterPos.above(dy);
                if (level.getBlockState(target).is(ModRegistry.DOMAIN_PROXY.get())
                        && level.getBlockEntity(target) instanceof DomainProxyBlockEntity pbe
                        && pbe.isBoundTo(masterPos)) {
                    level.setBlock(target, Blocks.AIR.defaultBlockState(), Block.UPDATE_ALL);
                }
            }
        } finally {
            active.remove(masterPos);
        }
    }

    // ── Model-Matched VoxelShape Computation ──

    public static VoxelShape swordShape(int dy, boolean forCollision) {
        if (forCollision) return Shapes.empty();
        return switch (dy) {
            case 0 -> SWORD_SHAPE_Y0;
            case 1 -> SWORD_SHAPE_Y1;
            default -> SWORD_SHAPE_Y2;
        };
    }

    private static VoxelShape resolvePartShape(BlockGetter level, BlockPos pos, boolean forCollision) {
        if (!(level.getBlockEntity(pos) instanceof DomainProxyBlockEntity proxy)) {
            return forCollision ? Shapes.empty() : Shapes.block();
        }
        BlockPos master = proxy.masterPos();
        int dy = pos.getY() - master.getY();

        if (proxy.kind() == DomainProxyBlockEntity.KIND_SWORD) {
            return swordShape(dy, forCollision);
        }

        BlockState masterState = level.getBlockState(master);
        Direction facing = Direction.SOUTH;
        boolean open = false;
        if (masterState.is(ModRegistry.DOMAIN_GATE.get())) {
            facing = masterState.getValue(DomainBlocks.DomainGateBlock.FACING);
            open = masterState.getValue(DomainBlocks.DomainGateBlock.OPEN);
        } else if (masterState.is(ModRegistry.AUTO_DOMAIN_GATE.get())) {
            facing = masterState.getValue(AutoDomainGateBlock.FACING);
            open = masterState.getValue(AutoDomainGateBlock.ACTIVE);
        } else if (masterState.is(ModRegistry.DOMAIN_PYLON.get())) {
            return swordShape(dy, forCollision);
        } else {
            return Shapes.empty();
        }

        int dx = pos.getX() - master.getX();
        int dz = pos.getZ() - master.getZ();
        int localX = worldOffsetToLocalX(facing, dx, dz);
        return gateShape(localX, dy, facing, open, forCollision);
    }

    /**
     * Computes exact model-matched VoxelShape for cell (localX in {-1,0,+1}, dy in {0..4})
     * rotated to match DomainGateRenderer / AutoDomainGateRenderer for all 4 cardinal facings.
     */
    public static VoxelShape gateShape(int localX, int dy, Direction facing, boolean open, boolean forCollision) {
        if (dy == 0) {
            VoxelShape plinth = rotatedBox(facing, 0, 0, 0, 16, 3.5, 16);
            if (localX == 0) {
                if (forCollision && open) return plinth;
                return Shapes.or(plinth, rotatedBox(facing, 0, 3.5, 6.5, 16, 16, 9.5));
            }
            if (localX == -1) {
                VoxelShape base = Shapes.or(plinth, rotatedBox(facing, 1, 3.5, 3.5, 10, 16, 12.5));
                if (forCollision && open) return base;
                return Shapes.or(base, rotatedBox(facing, 10, 3.5, 6.5, 16, 16, 9.5));
            }
            if (localX == 1) {
                VoxelShape base = Shapes.or(plinth, rotatedBox(facing, 6, 3.5, 3.5, 15, 16, 12.5));
                if (forCollision && open) return base;
                return Shapes.or(base, rotatedBox(facing, 0, 3.5, 6.5, 6, 16, 9.5));
            }
        } else if (dy == 1 || dy == 2) {
            if (localX == 0) {
                if (forCollision && open) return Shapes.empty();
                return rotatedBox(facing, 0, 0, 6.5, 16, 16, 9.5);
            }
            if (localX == -1) {
                VoxelShape pillar = rotatedBox(facing, 1.5, 0, 4, 10, 16, 12);
                if (forCollision && open) return pillar;
                return Shapes.or(pillar, rotatedBox(facing, 10, 0, 6.5, 16, 16, 9.5));
            }
            if (localX == 1) {
                VoxelShape pillar = rotatedBox(facing, 6, 0, 4, 14.5, 16, 12);
                if (forCollision && open) return pillar;
                return Shapes.or(pillar, rotatedBox(facing, 0, 0, 6.5, 6, 16, 9.5));
            }
        } else if (dy == 3) {
            if (localX == 0) {
                return Shapes.or(
                        rotatedBox(facing, 0, 2, 3.5, 16, 5, 12.5),
                        rotatedBox(facing, 0, 5, 4.5, 16, 16, 11.5));
            }
            if (localX == -1) {
                return Shapes.or(
                        rotatedBox(facing, 1, 0, 3.5, 16, 4.5, 12.5),
                        rotatedBox(facing, 5, 4.5, 4.5, 16, 10, 11.5),
                        rotatedBox(facing, 9, 10, 4.5, 16, 15, 11.5));
            }
            if (localX == 1) {
                return Shapes.or(
                        rotatedBox(facing, 0, 0, 3.5, 15, 4.5, 12.5),
                        rotatedBox(facing, 0, 4.5, 4.5, 11, 10, 11.5),
                        rotatedBox(facing, 0, 10, 4.5, 7, 15, 11.5));
            }
        } else if (dy == 4 && localX == 0) {
            return rotatedBox(facing, 4, 0, 5, 12, 11, 11);
        }
        return Shapes.empty();
    }

    /** Converts local (localX, dy) relative to gate center into world BlockPos matching Renderer yaw. */
    public static BlockPos gateOffsetPos(BlockPos masterPos, Direction facing, int localX, int dy) {
        return switch (facing) {
            case SOUTH -> masterPos.offset(localX, dy, 0);
            case NORTH -> masterPos.offset(-localX, dy, 0);
            case EAST -> masterPos.offset(0, dy, -localX);
            case WEST -> masterPos.offset(0, dy, localX);
            default -> masterPos.offset(localX, dy, 0);
        };
    }

    private static int worldOffsetToLocalX(Direction facing, int dx, int dz) {
        return switch (facing) {
            case SOUTH -> dx;
            case NORTH -> -dx;
            case EAST -> -dz;
            case WEST -> dz;
            default -> dx;
        };
    }

    /** Rotates a SOUTH-oriented [0..16] pixel box into the given cardinal facing. */
    private static VoxelShape rotatedBox(Direction facing,
                                         double x0, double y0, double z0,
                                         double x1, double y1, double z1) {
        return switch (facing) {
            case SOUTH -> Block.box(x0, y0, z0, x1, y1, z1);
            case NORTH -> Block.box(16.0 - x1, y0, 16.0 - z1, 16.0 - x0, y1, 16.0 - z0);
            case EAST -> Block.box(z0, y0, 16.0 - x1, z1, y1, 16.0 - x0);
            case WEST -> Block.box(16.0 - z1, y0, x0, 16.0 - z0, y1, x1);
            default -> Block.box(x0, y0, z0, x1, y1, z1);
        };
    }
}
