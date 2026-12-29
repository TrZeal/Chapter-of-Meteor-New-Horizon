package com.cmnh.curvymagic.mixin;

import com.cmnh.curvymagic.bridge.AlchemicalSourcelinkHelper;
import com.hollingsworth.arsnouveau.common.block.tile.AlchemicalSourcelinkTile;
import net.minecraft.server.level.ServerLevel;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Enhances Ars Nouveau's Alchemical Sourcelink:
 * 1. Consumes potion fluids (including Create potion fluids & Botania brew fluids)
 *    from any nearby block exposing Capabilities.FluidHandler.BLOCK when no vanilla
 *    PotionJarTile is available.
 * 2. Falls back to consuming Sourceberries (ars_nouveau:sourceberry_bush) from nearby
 *    item inventories for early-game trickle Source generation (15 Source / berry).
 */
@Mixin(value = AlchemicalSourcelinkTile.class, remap = false)
public abstract class AlchemicalSourcelinkTileMixin {
    @Unique
    private boolean curvymagic$shouldCheckFallback;

    @Unique
    private boolean curvymagic$hadVanillaPotion;

    @Inject(method = "tick()V", at = @At("HEAD"))
    private void curvymagic$beforeTick(CallbackInfo ci) {
        this.curvymagic$shouldCheckFallback = false;
        this.curvymagic$hadVanillaPotion = false;
        AlchemicalSourcelinkTile self = (AlchemicalSourcelinkTile) (Object) this;
        if (self.getLevel() instanceof ServerLevel serverLevel
            && serverLevel.getGameTime() % 20L == 0L
            && self.canAcceptSource()) {
            this.curvymagic$shouldCheckFallback = true;
            this.curvymagic$hadVanillaPotion =
                AlchemicalSourcelinkTile.findNearbyPotion(serverLevel, self.getBlockPos()) != null;
        }
    }

    @Inject(method = "tick()V", at = @At("TAIL"))
    private void curvymagic$afterTick(CallbackInfo ci) {
        if (!this.curvymagic$shouldCheckFallback || this.curvymagic$hadVanillaPotion) {
            return;
        }
        AlchemicalSourcelinkTile self = (AlchemicalSourcelinkTile) (Object) this;
        if (self.getLevel() instanceof ServerLevel serverLevel && self.canAcceptSource()) {
            AlchemicalSourcelinkHelper.tryGenerateFromFallback(self, serverLevel);
        }
    }
}
