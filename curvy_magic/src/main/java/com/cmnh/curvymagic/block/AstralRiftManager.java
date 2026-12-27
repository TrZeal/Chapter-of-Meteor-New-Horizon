package com.cmnh.curvymagic.block;

import com.cmnh.curvymagic.CurvyMagicMod;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Queue;
import java.util.Set;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.entity.player.PlayerInteractEvent;
import net.neoforged.neoforge.event.level.BlockEvent;

/**
 * Ignition, toggle-close, and clean cascade teardown for the {@code 2x2 .. 5x5}
 * {@code cmnh:astral_frame} seamless astral light curtain.
 */
public final class AstralRiftManager {
    public static final ResourceLocation ASTRAL_FRAME_ID =
        ResourceLocation.fromNamespaceAndPath("cmnh", "astral_frame");
    public static final ResourceLocation ASTRAL_IGNITER_ID =
        ResourceLocation.fromNamespaceAndPath("kubejs", "astral_igniter");
    public static final ResourceKey<Level> ASTRAL_RIFT_DIM_KEY = ResourceKey.create(
        Registries.DIMENSION,
        ResourceLocation.fromNamespaceAndPath("cmnh", "astral_rift")
    );

    private static final int MIN_SPAN = 2;
    private static final int MAX_SPAN = 5;
    private static boolean registered = false;

    private AstralRiftManager() {}

    public static void registerEvents() {
        if (registered) return;
        registered = true;
        NeoForge.EVENT_BUS.addListener(AstralRiftManager::onRightClickBlock);
        NeoForge.EVENT_BUS.addListener(AstralRiftManager::onBlockBreak);
    }

    private static void onRightClickBlock(PlayerInteractEvent.RightClickBlock event) {
        ItemStack stack = event.getItemStack();
        if (stack.isEmpty()) return;
        Item igniter = BuiltInRegistries.ITEM.get(ASTRAL_IGNITER_ID);
        if (igniter == null || !stack.is(igniter)) return;

        Level level = event.getLevel();
        BlockPos clickedPos = event.getPos();
        Block frameBlock = BuiltInRegistries.BLOCK.get(ASTRAL_FRAME_ID);
        if (frameBlock == Blocks.AIR || !level.getBlockState(clickedPos).is(frameBlock)) return;

        if (level.isClientSide()) {
            event.setCanceled(true);
            event.setCancellationResult(InteractionResult.SUCCESS);
            return;
        }

        Player player = event.getEntity();
        // If already adjacent to an active astral light curtain, toggle it closed cleanly
        if (collapseAdjacentToFrame(level, clickedPos) > 0) {
            if (player != null) {
                player.displayClientMessage(Component.literal("§7✦ 星隙光幕已收起"), true);
            }
            event.setCanceled(true);
            event.setCancellationResult(InteractionResult.CONSUME);
            return;
        }

        List<Direction> dirs = new ArrayList<>(7);
        if (event.getFace() != null) {
            dirs.add(event.getFace());
        }
        for (Direction d : Direction.values()) {
            if (!dirs.contains(d)) {
                dirs.add(d);
            }
        }

        boolean ignited = false;
        for (Direction d : dirs) {
            BlockPos candidate = clickedPos.relative(d);
            if (tryIgniteAt(level, candidate, Direction.Axis.X)
                || tryIgniteAt(level, candidate, Direction.Axis.Z)) {
                ignited = true;
                break;
            }
        }

        if (ignited) {
            if (player != null) {
                player.displayClientMessage(
                    Component.literal("§d✦ 星隙光幕已拉开，将原料投入光幕即可原地嬗变"),
                    true
                );
            }
        } else if (player != null) {
            player.displayClientMessage(
                Component.literal("§7需先用星隙门框围出内宽与内高均在 2~5 格的闭合矩形门框"),
                true
            );
        }
        event.setCanceled(true);
        event.setCancellationResult(InteractionResult.CONSUME);
    }

    private static void onBlockBreak(BlockEvent.BreakEvent event) {
        if (!(event.getLevel() instanceof Level level) || level.isClientSide()) return;
        Block frameBlock = BuiltInRegistries.BLOCK.get(ASTRAL_FRAME_ID);
        if (frameBlock != Blocks.AIR && event.getState().is(frameBlock)) {
            collapseAdjacentToFrame(level, event.getPos());
        }
    }

    public static boolean tryIgniteAt(Level level, BlockPos airPos, Direction.Axis axis) {
        if (!level.getBlockState(airPos).isAir()) return false;
        Block frameBlock = BuiltInRegistries.BLOCK.get(ASTRAL_FRAME_ID);
        if (frameBlock == Blocks.AIR) return false;

        Direction horiz = axis == Direction.Axis.X ? Direction.EAST : Direction.SOUTH;
        Direction oppHoriz = horiz.getOpposite();

        int leftDist = 0;
        while (leftDist <= MAX_SPAN) {
            BlockState bs = level.getBlockState(airPos.relative(oppHoriz, leftDist + 1));
            if (bs.is(frameBlock)) break;
            if (!bs.isAir()) return false;
            leftDist++;
        }
        if (leftDist > MAX_SPAN) return false;

        int rightDist = 0;
        while (rightDist <= MAX_SPAN) {
            BlockState bs = level.getBlockState(airPos.relative(horiz, rightDist + 1));
            if (bs.is(frameBlock)) break;
            if (!bs.isAir()) return false;
            rightDist++;
        }
        if (rightDist > MAX_SPAN) return false;

        int width = leftDist + rightDist + 1;
        if (width < MIN_SPAN || width > MAX_SPAN) return false;

        int downDist = 0;
        while (downDist <= MAX_SPAN) {
            BlockState bs = level.getBlockState(airPos.below(downDist + 1));
            if (bs.is(frameBlock)) break;
            if (!bs.isAir()) return false;
            downDist++;
        }
        if (downDist > MAX_SPAN) return false;

        int upDist = 0;
        while (upDist <= MAX_SPAN) {
            BlockState bs = level.getBlockState(airPos.above(upDist + 1));
            if (bs.is(frameBlock)) break;
            if (!bs.isAir()) return false;
            upDist++;
        }
        if (upDist > MAX_SPAN) return false;

        int height = downDist + upDist + 1;
        if (height < MIN_SPAN || height > MAX_SPAN) return false;

        BlockPos origin = airPos.relative(oppHoriz, leftDist).below(downDist);

        // Verify top & bottom beams
        for (int x = 0; x < width; x++) {
            BlockPos colBase = origin.relative(horiz, x);
            if (!level.getBlockState(colBase.below(1)).is(frameBlock)) return false;
            if (!level.getBlockState(colBase.above(height)).is(frameBlock)) return false;
        }
        // Verify left & right pillars
        for (int y = 0; y < height; y++) {
            if (!level.getBlockState(origin.relative(oppHoriz, 1).above(y)).is(frameBlock)) return false;
            if (!level.getBlockState(origin.relative(horiz, width).above(y)).is(frameBlock)) return false;
        }

        List<BlockPos> inner = new ArrayList<>(width * height);
        for (int ix = 0; ix < width; ix++) {
            for (int iy = 0; iy < height; iy++) {
                BlockPos cell = origin.relative(horiz, ix).above(iy);
                if (!level.getBlockState(cell).isAir()) return false;
                inner.add(cell);
            }
        }

        BlockState curtainState = CurvyMagicMod.ASTRAL_RIFT_CURTAIN_BLOCK.get()
            .defaultBlockState()
            .setValue(AstralRiftCurtainBlock.AXIS, axis);
        // Set all cells first with UPDATE_CLIENTS (2) so neighbors don't see partial air mid-placement
        for (BlockPos cell : inner) {
            level.setBlock(cell, curtainState, 2);
        }

        double cx = origin.getX() + (axis == Direction.Axis.X ? width * 0.5 : 0.5);
        double cy = origin.getY() + height * 0.5;
        double cz = origin.getZ() + (axis == Direction.Axis.Z ? width * 0.5 : 0.5);
        level.playSound(null, cx, cy, cz, SoundEvents.END_PORTAL_SPAWN, SoundSource.BLOCKS, 0.55f, 1.38f);
        level.playSound(null, cx, cy, cz, SoundEvents.AMETHYST_BLOCK_CHIME, SoundSource.BLOCKS, 1.2f, 1.15f);
        if (level instanceof ServerLevel sl) {
            sl.sendParticles(
                ParticleTypes.END_ROD,
                cx,
                cy,
                cz,
                28,
                axis == Direction.Axis.X ? width * 0.35 : 0.2,
                height * 0.35,
                axis == Direction.Axis.Z ? width * 0.35 : 0.2,
                0.04
            );
        }
        return true;
    }

    public static int collapseAdjacentToFrame(Level level, BlockPos framePos) {
        if (level.isClientSide()) return 0;
        Block curtain = CurvyMagicMod.ASTRAL_RIFT_CURTAIN_BLOCK.get();
        int total = 0;
        for (Direction d : Direction.values()) {
            BlockPos adj = framePos.relative(d);
            if (level.getBlockState(adj).is(curtain)) {
                total += collapseConnected(level, adj);
            }
        }
        return total;
    }

    public static int collapseConnected(Level level, BlockPos seedPos) {
        if (level.isClientSide()) return 0;
        Block curtain = CurvyMagicMod.ASTRAL_RIFT_CURTAIN_BLOCK.get();
        Queue<BlockPos> queue = new ArrayDeque<>();
        Set<BlockPos> visited = new HashSet<>();

        if (level.getBlockState(seedPos).is(curtain)) {
            BlockPos imm = seedPos.immutable();
            visited.add(imm);
            queue.add(imm);
        } else {
            for (Direction d : Direction.values()) {
                BlockPos adj = seedPos.relative(d);
                if (level.getBlockState(adj).is(curtain)) {
                    BlockPos imm = adj.immutable();
                    visited.add(imm);
                    queue.add(imm);
                }
            }
        }

        int removed = 0;
        while (!queue.isEmpty() && removed < 64) {
            BlockPos cur = queue.poll();
            if (level.getBlockState(cur).is(curtain)) {
                level.setBlock(cur, Blocks.AIR.defaultBlockState(), 2);
                removed++;
                for (Direction d : Direction.values()) {
                    BlockPos adj = cur.relative(d);
                    if (!visited.contains(adj) && level.getBlockState(adj).is(curtain)) {
                        BlockPos imm = adj.immutable();
                        visited.add(imm);
                        queue.add(imm);
                    }
                }
            }
        }

        if (removed > 0) {
            level.playSound(
                null,
                seedPos,
                SoundEvents.AMETHYST_CLUSTER_BREAK,
                SoundSource.BLOCKS,
                0.9f,
                1.15f
            );
        }
        return removed;
    }
}
