package dev.simcreative.mixin;

import dev.simcreative.domain.DomainEventHandler;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * Marks every ItemEntity created via Player.drop(...) (Q-key toss, dragging out of inventory/Lootr GUI,
 * or closing a menu with a carried item) before ServerPlayer adds it to the level, so domain mob-drop
 * suppression never interferes with legitimate player item drops.
 */
@Mixin(Player.class)
public abstract class PlayerDropMixin {
    @Inject(method = "drop(Lnet/minecraft/world/item/ItemStack;ZZ)Lnet/minecraft/world/entity/item/ItemEntity;",
            at = @At("RETURN"))
    private void simcreative$tagPlayerDrop(ItemStack stack, boolean dropAround, boolean includeThrowerName,
                                           CallbackInfoReturnable<ItemEntity> cir) {
        ItemEntity dropped = cir.getReturnValue();
        if (dropped != null) {
            dropped.getPersistentData().putBoolean(DomainEventHandler.PLAYER_DROP_TAG, true);
        }
    }
}
