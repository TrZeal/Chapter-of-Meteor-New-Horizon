package com.cmnh.curvymagic.mixin;

import com.cmnh.curvymagic.CurvyMagicMod;
import com.cmnh.curvymagic.block.TallJarredMobBlock;
import com.cmnh.curvymagic.bridge.JarredMobEvents;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.DoubleBlockHalf;
import net.minecraft.world.phys.AABB;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * Extends Arcane Grid's {@code SpiritCensus} so placed {@code curvy_magic:jarred_spirit}
 * blocks and Ars Nouveau {@code ars_nouveau:mob_jar} blocks containing valid controller
 * spirits count toward the Arcane ME Controller's nearby spirit requirement.
 */
@Mixin(targets = "top.purpletears.arcanegrid.SpiritCensus", remap = false)
public abstract class SpiritCensusMixin {
    @Shadow
    static AABB area(AABB minmax) {
        throw new AssertionError();
    }

    @Inject(method = "count", at = @At("RETURN"), cancellable = true)
    private static void cmnh$countJarredSpirits(
        Level level,
        List<? extends BlockEntity> controllers,
        CallbackInfoReturnable<Integer> cir
    ) {
        if (level == null || controllers == null || controllers.isEmpty()) return;

        int minX = Integer.MAX_VALUE;
        int minY = Integer.MAX_VALUE;
        int minZ = Integer.MAX_VALUE;
        int maxX = Integer.MIN_VALUE;
        int maxY = Integer.MIN_VALUE;
        int maxZ = Integer.MIN_VALUE;
        for (BlockEntity ctrl : controllers) {
            if (ctrl == null) continue;
            BlockPos p = ctrl.getBlockPos();
            if (p.getX() < minX) minX = p.getX();
            if (p.getY() < minY) minY = p.getY();
            if (p.getZ() < minZ) minZ = p.getZ();
            if (p.getX() > maxX) maxX = p.getX();
            if (p.getY() > maxY) maxY = p.getY();
            if (p.getZ() > maxZ) maxZ = p.getZ();
        }
        if (minX == Integer.MAX_VALUE) return;

        AABB box = area(new AABB(minX, minY, minZ, maxX + 1.0, maxY + 1.0, maxZ + 1.0));
        int x0 = Mth.floor(box.minX);
        int y0 = Math.max(level.getMinBuildHeight(), Mth.floor(box.minY));
        int z0 = Mth.floor(box.minZ);
        int x1 = Mth.floor(box.maxX);
        int y1 = Math.min(level.getMaxBuildHeight() - 1, Mth.floor(box.maxY));
        int z1 = Mth.floor(box.maxZ);

        int extra = 0;
        BlockPos.MutableBlockPos cursor = new BlockPos.MutableBlockPos();
        for (int y = y0; y <= y1; y++) {
            for (int z = z0; z <= z1; z++) {
                for (int x = x0; x <= x1; x++) {
                    cursor.set(x, y, z);
                    if (!level.isLoaded(cursor)) continue;
                    BlockState state = level.getBlockState(cursor);
                    if (state.is(CurvyMagicMod.JARRED_SPIRIT_BLOCK.get())) {
                        if (!state.hasProperty(TallJarredMobBlock.HALF)
                                || state.getValue(TallJarredMobBlock.HALF) == DoubleBlockHalf.LOWER) {
                            extra++;
                        }
                    } else if (state.hasBlockEntity()) {
                        BlockEntity be = level.getBlockEntity(cursor);
                        EntityType<?> insideType = JarredMobEvents.getArsMobJarEntityType(be);
                        if (JarredMobEvents.isControllerSpiritType(insideType)) {
                            extra++;
                        }
                    }
                }
            }
        }
        if (extra > 0) {
            cir.setReturnValue(cir.getReturnValue() + extra);
        }
    }
}
