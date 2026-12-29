package com.cmnh.curvymagic.bridge;

import com.lowdragmc.lowdraglib2.utils.data.BlockInfo;
import com.lowdragmc.mbd2.api.pattern.BlockPattern;
import com.lowdragmc.mbd2.api.pattern.MultiblockShapeInfo;
import com.lowdragmc.mbd2.api.pattern.TraceabilityPredicate;
import com.lowdragmc.mbd2.common.machine.definition.MultiblockMachineDefinition;
import java.util.Arrays;
import java.util.function.Function;
import java.util.function.Supplier;
import net.minecraft.tags.BlockTags;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.LeavesBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;

/**
 * Strongly-typed bridge for KubeJS startup scripts to register MBD2
 * {@code shapeInfoFactory} callbacks and custom {@link TraceabilityPredicate}s
 * without reflection or Rhino generic-array erasure issues.
 */
public final class Mbd2ShapeInfoBridge {
    private Mbd2ShapeInfoBridge() {}

    public static Function<MultiblockMachineDefinition, MultiblockShapeInfo[]> singlePreviewFactory(
        Supplier<BlockPattern> patternSupplier,
        int aisleCount
    ) {
        final MultiblockShapeInfo[][] cache = new MultiblockShapeInfo[1][];
        final int safeCount = Math.max(1, aisleCount);
        return definition -> {
            if (cache[0] != null) {
                return cache[0];
            }
            BlockPattern pattern = patternSupplier.get();
            int[] repetition = new int[safeCount];
            Arrays.fill(repetition, 1);
            cache[0] = new MultiblockShapeInfo[] {
                new MultiblockShapeInfo(pattern.getPreview(repetition))
            };
            return cache[0];
        };
    }

    /**
     * Applies a global per-multiblock maximum count limit (e.g. {@code max = 1} for {@code cmnh:planting_hatch}).
     */
    public static TraceabilityPredicate limitGlobalMax(TraceabilityPredicate pred, int maxCount) {
        return pred.setMaxGlobalLimited(maxCount);
    }

    /**
     * Matches any {@code #minecraft:leaves} block whose {@code waterlogged} state is {@code true},
     * and previews/auto-builds as persistent waterlogged oak leaves.
     */
    public static TraceabilityPredicate waterloggedLeavesPredicate() {
        BlockState previewState = Blocks.OAK_LEAVES.defaultBlockState()
            .setValue(LeavesBlock.WATERLOGGED, true)
            .setValue(LeavesBlock.PERSISTENT, true);
        BlockInfo[] preview = new BlockInfo[] { BlockInfo.fromBlockState(previewState) };
        return new TraceabilityPredicate(
            ms -> {
                BlockState bs = ms.getBlockState();
                return bs.is(BlockTags.LEAVES)
                    && bs.hasProperty(BlockStateProperties.WATERLOGGED)
                    && Boolean.TRUE.equals(bs.getValue(BlockStateProperties.WATERLOGGED));
            },
            () -> preview
        );
    }
}
