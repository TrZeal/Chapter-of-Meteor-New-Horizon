package com.cmnh.curvymagic.mixin;

import com.cmnh.curvymagic.bridge.ArtifactWithdrawalSmithingRecipe;
import javax.annotation.Nullable;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.ContainerLevelAccess;
import net.minecraft.world.inventory.ItemCombinerMenu;
import net.minecraft.world.inventory.MenuType;
import net.minecraft.world.inventory.SmithingMenu;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.RecipeHolder;
import net.minecraft.world.item.crafting.SmithingRecipe;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Fires {@link ArtifactWithdrawalSmithingRecipe#onCraft} when a player takes a weapon out of the
 * Smithing Table after withdrawing its socketed L2Artifacts with an Apotheosis Sigil of Withdrawal.
 */
@Mixin(SmithingMenu.class)
public abstract class SmithingMenuWithdrawalMixin extends ItemCombinerMenu {
    @Shadow
    @Nullable
    private RecipeHolder<SmithingRecipe> selectedRecipe;

    protected SmithingMenuWithdrawalMixin(@Nullable MenuType<?> type, int id, Inventory inv, ContainerLevelAccess access) {
        super(type, id, inv, access);
    }

    @Inject(method = "onTake", at = @At("HEAD"))
    private void cmnh$onArtifactWithdrawalTake(Player player, ItemStack stack, CallbackInfo ci) {
        if (this.selectedRecipe != null && this.selectedRecipe.value() instanceof ArtifactWithdrawalSmithingRecipe recipe) {
            recipe.onCraft(this.inputSlots, player, stack);
        }
    }
}
