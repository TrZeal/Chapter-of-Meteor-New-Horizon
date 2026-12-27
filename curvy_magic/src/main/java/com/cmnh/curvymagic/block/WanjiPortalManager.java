package com.cmnh.curvymagic.block;

import com.cmnh.curvymagic.CurvyMagicMod;
import java.util.HashSet;
import java.util.Set;
import javax.annotation.Nullable;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;

/**
 * Validates, activates, and cleanly collapses the strict {@code 9 wide x 4 high}
 * 4-corner {@code 万机星穹传送门} (Wanji Starlight Portal):
 * <ul>
 *   <li>Only the 4 corner cells {@code (0,0), (8,0), (0,3), (8,3)} have anchor blocks.</li>
 *   <li>All 32 non-corner cells in the {@code 9x4} plane must be empty air (no edge fill blocks).</li>
 *   <li>The light curtain spans {@code [0.5 .. 8.5] x [0.5 .. 3.5]}, embedding halfway ({@code 0.5} block)
 *       into each of the 4 corner blocks.</li>
 * </ul>
 */
public final class WanjiPortalManager {
    public static final int PORTAL_WIDTH = 9;
    public static final int PORTAL_HEIGHT = 4;
    public static final int SPAN_H = PORTAL_WIDTH - 1;  // 8
    public static final int SPAN_V = PORTAL_HEIGHT - 1; // 3

    public static final ResourceKey<Level> WANJI_PORTAL_DIM_KEY = ResourceKey.create(
        Registries.DIMENSION,
        ResourceLocation.fromNamespaceAndPath("cmnh", "wanji_starlight_portal")
    );

    private static final Set<BlockPos> COLLAPSING_ORIGINS = new HashSet<>();

    private WanjiPortalManager() {}

    public static BlockPos stepAxis(BlockPos origin, Direction.Axis axis, int dh, int dv) {
        return axis == Direction.Axis.X
            ? origin.offset(dh, dv, 0)
            : origin.offset(0, dv, dh);
    }

    /**
     * Attempts to find and activate a complete {@code 9x4} 4-corner portal containing {@code anchorPos}.
     *
     * @return {@code true} if a valid portal was newly activated.
     */
    public static boolean tryActivateFromAnchor(Level level, BlockPos anchorPos, @Nullable Player player, boolean notifyOnFail) {
        if (level.isClientSide()) return false;
        BlockState selfState = level.getBlockState(anchorPos);
        if (!selfState.is(CurvyMagicMod.WANJI_PORTAL_ANCHOR_BLOCK.get())) return false;
        if (selfState.getValue(WanjiPortalAnchorBlock.ACTIVE)) return false;

        boolean sawCornersBlockedByInterior = false;
        int[][] cornerOffsets = {
            {0, 0},
            {-SPAN_H, 0},
            {0, -SPAN_V},
            {-SPAN_H, -SPAN_V}
        };

        for (Direction.Axis axis : new Direction.Axis[]{Direction.Axis.X, Direction.Axis.Z}) {
            for (int[] off : cornerOffsets) {
                BlockPos candidateOrigin = stepAxis(anchorPos, axis, off[0], off[1]);
                int check = checkCandidate(level, candidateOrigin, axis);
                if (check == 1) {
                    activatePortal(level, candidateOrigin, axis, player);
                    return true;
                } else if (check == -1) {
                    sawCornersBlockedByInterior = true;
                }
            }
        }

        if (notifyOnFail && player != null) {
            if (sawCornersBlockedByInterior) {
                player.displayClientMessage(
                    Component.literal("§e万机星穹传送门只需保留四个角的锚点方块，四边与内部32格请保持留空"),
                    true
                );
            } else {
                player.displayClientMessage(
                    Component.literal("§7请按严格 9宽×4高 摆放四个角的万机星穹锚点：横向中间留空7格，纵向中间留空2格"),
                    true
                );
            }
        }
        return false;
    }

    /**
     * @return {@code 1} if valid, {@code -1} if 4 corners match 9x4 but non-corner cells are obstructed, {@code 0} otherwise.
     */
    private static int checkCandidate(Level level, BlockPos origin, Direction.Axis axis) {
        BlockPos bl = stepAxis(origin, axis, 0, 0);
        BlockPos br = stepAxis(origin, axis, SPAN_H, 0);
        BlockPos tl = stepAxis(origin, axis, 0, SPAN_V);
        BlockPos tr = stepAxis(origin, axis, SPAN_H, SPAN_V);

        for (BlockPos cp : new BlockPos[]{bl, br, tl, tr}) {
            if (!level.isLoaded(cp)) return 0;
            BlockState cs = level.getBlockState(cp);
            if (!cs.is(CurvyMagicMod.WANJI_PORTAL_ANCHOR_BLOCK.get())) return 0;
            if (cs.getValue(WanjiPortalAnchorBlock.ACTIVE)) return 0;
        }

        // Strict requirement: all 32 non-corner cells in the 9x4 rectangle must be empty air!
        for (int dh = 0; dh <= SPAN_H; dh++) {
            for (int dv = 0; dv <= SPAN_V; dv++) {
                boolean isCorner = (dh == 0 || dh == SPAN_H) && (dv == 0 || dv == SPAN_V);
                if (isCorner) continue;
                BlockPos cell = stepAxis(origin, axis, dh, dv);
                if (!level.getBlockState(cell).isAir()) {
                    return -1;
                }
            }
        }
        return 1;
    }

    private static void activatePortal(Level level, BlockPos origin, Direction.Axis axis, @Nullable Player player) {
        long now = level.getGameTime();

        setCornerActive(level, stepAxis(origin, axis, 0, 0), axis, WanjiCorner.BOTTOM_LEFT, origin, now);
        setCornerActive(level, stepAxis(origin, axis, SPAN_H, 0), axis, WanjiCorner.BOTTOM_RIGHT, origin, now);
        setCornerActive(level, stepAxis(origin, axis, 0, SPAN_V), axis, WanjiCorner.TOP_LEFT, origin, now);
        setCornerActive(level, stepAxis(origin, axis, SPAN_H, SPAN_V), axis, WanjiCorner.TOP_RIGHT, origin, now);

        BlockState baseCurtain = CurvyMagicMod.WANJI_PORTAL_CURTAIN_BLOCK.get()
            .defaultBlockState()
            .setValue(WanjiPortalCurtainBlock.AXIS, axis);

        for (int dh = 0; dh <= SPAN_H; dh++) {
            for (int dv = 0; dv <= SPAN_V; dv++) {
                boolean isCorner = (dh == 0 || dh == SPAN_H) && (dv == 0 || dv == SPAN_V);
                if (isCorner) continue;

                WanjiPortalCurtainBlock.CurtainPart part;
                if (dh == 0) {
                    part = WanjiPortalCurtainBlock.CurtainPart.LEFT_EDGE;
                } else if (dh == SPAN_H) {
                    part = WanjiPortalCurtainBlock.CurtainPart.RIGHT_EDGE;
                } else if (dv == 0) {
                    part = WanjiPortalCurtainBlock.CurtainPart.BOTTOM_EDGE;
                } else if (dv == SPAN_V) {
                    part = WanjiPortalCurtainBlock.CurtainPart.TOP_EDGE;
                } else {
                    part = WanjiPortalCurtainBlock.CurtainPart.CENTER;
                }

                BlockPos cell = stepAxis(origin, axis, dh, dv);
                level.setBlock(cell, baseCurtain.setValue(WanjiPortalCurtainBlock.PART, part), 3);
            }
        }

        BlockPos center = stepAxis(origin, axis, 4, 1);
        level.playSound(null, center, SoundEvents.END_PORTAL_SPAWN, SoundSource.BLOCKS, 0.7f, 1.28f);
        level.playSound(null, center, SoundEvents.AMETHYST_BLOCK_CHIME, SoundSource.BLOCKS, 1.2f, 1.15f);
        if (level instanceof ServerLevel sl) {
            sl.sendParticles(
                ParticleTypes.END_ROD,
                center.getX() + 0.5,
                center.getY() + 1.0,
                center.getZ() + 0.5,
                36,
                2.6,
                1.0,
                axis == Direction.Axis.X ? 0.25 : 2.6,
                0.05
            );
        }
        if (player != null) {
            player.displayClientMessage(
                Component.literal("§e✦ 万机星穹传送门已拉开！投入银锭、金锭、绿宝石或钻石可换取大便"),
                true
            );
        }
    }

    private static void setCornerActive(
        Level level,
        BlockPos pos,
        Direction.Axis axis,
        WanjiCorner corner,
        BlockPos origin,
        long openGameTime
    ) {
        BlockState cur = level.getBlockState(pos);
        if (!cur.is(CurvyMagicMod.WANJI_PORTAL_ANCHOR_BLOCK.get())) return;
        BlockState next = cur
            .setValue(WanjiPortalAnchorBlock.ACTIVE, true)
            .setValue(WanjiPortalAnchorBlock.PORTAL_AXIS, axis)
            .setValue(WanjiPortalAnchorBlock.CORNER, corner);
        level.setBlock(pos, next, 3);
        BlockEntity be = level.getBlockEntity(pos);
        if (be instanceof WanjiPortalAnchorBlockEntity anchorBe) {
            anchorBe.setPortalBinding(origin, openGameTime);
        }
    }

    public static void collapseFromOrigin(Level level, @Nullable BlockPos origin, Direction.Axis axis) {
        if (level.isClientSide() || origin == null) return;
        BlockPos immOrigin = origin.immutable();
        if (!COLLAPSING_ORIGINS.add(immOrigin)) return;
        try {
            for (int dh = 0; dh <= SPAN_H; dh++) {
                for (int dv = 0; dv <= SPAN_V; dv++) {
                    BlockPos p = stepAxis(immOrigin, axis, dh, dv);
                    if (!level.isLoaded(p)) continue;
                    BlockState st = level.getBlockState(p);
                    if (st.is(CurvyMagicMod.WANJI_PORTAL_CURTAIN_BLOCK.get())) {
                        level.setBlock(p, Blocks.AIR.defaultBlockState(), 3);
                    } else if (st.is(CurvyMagicMod.WANJI_PORTAL_ANCHOR_BLOCK.get())
                        && st.getValue(WanjiPortalAnchorBlock.ACTIVE)) {
                        level.setBlock(p, st.setValue(WanjiPortalAnchorBlock.ACTIVE, false), 3);
                        BlockEntity be = level.getBlockEntity(p);
                        if (be instanceof WanjiPortalAnchorBlockEntity anchorBe) {
                            anchorBe.setPortalBinding(null, 0L);
                        }
                    }
                }
            }
            BlockPos center = stepAxis(immOrigin, axis, 4, 1);
            level.playSound(null, center, SoundEvents.AMETHYST_CLUSTER_BREAK, SoundSource.BLOCKS, 0.9f, 1.1f);
        } finally {
            COLLAPSING_ORIGINS.remove(immOrigin);
        }
    }

    public static void collapseFromBrokenAnchor(Level level, BlockPos brokenPos, BlockState oldState, @Nullable BlockPos savedOrigin) {
        if (level.isClientSide()) return;
        Direction.Axis axis = oldState.getValue(WanjiPortalAnchorBlock.PORTAL_AXIS);
        if (savedOrigin != null) {
            collapseFromOrigin(level, savedOrigin, axis);
            return;
        }
        WanjiCorner corner = oldState.getValue(WanjiPortalAnchorBlock.CORNER);
        int dh = (corner == WanjiCorner.BOTTOM_RIGHT || corner == WanjiCorner.TOP_RIGHT) ? -SPAN_H : 0;
        int dv = (corner == WanjiCorner.TOP_LEFT || corner == WanjiCorner.TOP_RIGHT) ? -SPAN_V : 0;
        collapseFromOrigin(level, stepAxis(brokenPos, axis, dh, dv), axis);
    }

    public static void collapseAroundCurtain(Level level, BlockPos curtainPos, BlockState oldCurtainState) {
        if (level.isClientSide()) return;
        Direction.Axis axis = oldCurtainState.getValue(WanjiPortalCurtainBlock.AXIS);
        // Locate the active BOTTOM_LEFT anchor within [-8..0] horizontally and [-3..0] vertically
        for (int dh = -SPAN_H; dh <= 0; dh++) {
            for (int dv = -SPAN_V; dv <= 0; dv++) {
                BlockPos cand = stepAxis(curtainPos, axis, dh, dv);
                if (!level.isLoaded(cand)) continue;
                BlockState cs = level.getBlockState(cand);
                if (cs.is(CurvyMagicMod.WANJI_PORTAL_ANCHOR_BLOCK.get())
                    && cs.getValue(WanjiPortalAnchorBlock.ACTIVE)
                    && cs.getValue(WanjiPortalAnchorBlock.PORTAL_AXIS) == axis
                    && cs.getValue(WanjiPortalAnchorBlock.CORNER) == WanjiCorner.BOTTOM_LEFT) {
                    collapseFromOrigin(level, cand, axis);
                    return;
                }
            }
        }
    }
}
