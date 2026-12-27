package com.cmnh.curvymagic.mixin;

import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import net.minecraft.client.gui.screens.inventory.CreativeModeInventoryScreen;
import net.minecraft.core.NonNullList;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.ItemStackLinkedSet;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Deduplicates creative-mode search results right before the item picker
 * scrolls to the top, preventing duplicate entries when tooltip-indexed search
 * enhancers (such as Just Enough Characters) match multiple tooltip lines of
 * the same ItemStack.
 */
@Mixin(CreativeModeInventoryScreen.class)
public abstract class CreativeSearchDedupMixin {
    @Inject(
        method = "refreshSearchResults",
        at = @At(
            value = "INVOKE",
            target = "Lnet/minecraft/client/gui/screens/inventory/CreativeModeInventoryScreen$ItemPickerMenu;scrollTo(F)V"
        )
    )
    private void curvyMagic$dedupCreativeSearchResults(CallbackInfo ci) {
        CreativeModeInventoryScreen self = (CreativeModeInventoryScreen) (Object) this;
        NonNullList<ItemStack> items = self.getMenu().items;
        if (items.size() <= 1) {
            return;
        }
        Set<ItemStack> seen = ItemStackLinkedSet.createTypeAndComponentsSet();
        List<ItemStack> unique = new ArrayList<>(items.size());
        boolean changed = false;
        for (ItemStack stack : items) {
            if (!stack.isEmpty() && seen.add(stack)) {
                unique.add(stack);
            } else {
                changed = true;
            }
        }
        if (changed) {
            items.clear();
            items.addAll(unique);
        }
    }
}
