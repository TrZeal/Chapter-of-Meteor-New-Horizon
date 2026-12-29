package dev.simcreative.mixin;

import dev.simcreative.domain.DomainArenaBuilder;
import dev.simcreative.domain.DomainDimensionManager;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * Prevents mobs and bosses inside dynamic Astral Domain dimensions from directly placing
 * death-loot chests, vaults, boss respawners, or trophy skulls via Level.setBlock(...)
 * (e.g., Goety's Lofty Chest dropped by Redstone Golems / bosses, or Cataclysm Boss Respawners).
 * Only the single central Lootr reward chest spawned by DomainInstance on victory is permitted.
 */
@Mixin(Level.class)
public abstract class DomainBlockGuardMixin {
    @Inject(method = "setBlock(Lnet/minecraft/core/BlockPos;Lnet/minecraft/world/level/block/state/BlockState;II)Z",
            at = @At("HEAD"),
            cancellable = true)
    private void simcreative$blockMobLootBlocksInDomain(BlockPos pos, BlockState state, int flags, int recursionLeft,
                                                        CallbackInfoReturnable<Boolean> cir) {
        Level self = (Level) (Object) this;
        if (!self.isClientSide() && state != null && !state.isAir()
                && DomainDimensionManager.isDomainLevel(self)
                && DomainArenaBuilder.isForbiddenDomainDropBlock(self, pos, state)) {
            cir.setReturnValue(false);
        }
    }
}
