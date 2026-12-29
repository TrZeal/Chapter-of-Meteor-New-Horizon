package com.cmnh.curvymagic.bridge;

import com.cmnh.curvymagic.CurvyMagicMod;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.NonNullList;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.CraftingBookCategory;
import net.minecraft.world.item.crafting.CraftingInput;
import net.minecraft.world.item.crafting.CustomRecipe;
import net.minecraft.world.item.crafting.RecipeSerializer;
import net.minecraft.world.level.Level;

/**
 * Lossless crafting extraction recipe: place any weapon carrying socketed L2Artifacts together with
 * an {@code artifact_inlay_smithing_template} in any 2x2 or 3x3 crafting grid to extract the last
 * socketed artifact with 100% intact level, experience, and stats while leaving BOTH the weapon
 * (with all enchantments/durability preserved) and the template unconsumed in the grid.
 */
public final class ArtifactInlayExtractRecipe extends CustomRecipe {
    public ArtifactInlayExtractRecipe(CraftingBookCategory category) {
        super(category);
    }

    @Override
    public boolean matches(CraftingInput input, Level level) {
        int weaponSlot = -1;
        int templateSlot = -1;
        for (int i = 0; i < input.size(); i++) {
            ItemStack stack = input.getItem(i);
            if (stack.isEmpty()) continue;
            if (stack.is(CurvyMagicMod.ARTIFACT_INLAY_TEMPLATE_ITEM.get())) {
                if (templateSlot != -1) return false;
                templateSlot = i;
            } else if (ArtifactInlayHelper.getSocketCount(stack) > 0) {
                if (weaponSlot != -1) return false;
                weaponSlot = i;
            } else {
                return false;
            }
        }
        return weaponSlot != -1 && templateSlot != -1;
    }

    @Override
    public ItemStack assemble(CraftingInput input, HolderLookup.Provider registries) {
        for (int i = 0; i < input.size(); i++) {
            ItemStack stack = input.getItem(i);
            if (!stack.isEmpty() && ArtifactInlayHelper.getSocketCount(stack) > 0) {
                return ArtifactInlayHelper.getLastArtifact(stack);
            }
        }
        return ItemStack.EMPTY;
    }

    @Override
    public NonNullList<ItemStack> getRemainingItems(CraftingInput input) {
        NonNullList<ItemStack> rem = NonNullList.withSize(input.size(), ItemStack.EMPTY);
        for (int i = 0; i < input.size(); i++) {
            ItemStack stack = input.getItem(i);
            if (stack.isEmpty()) continue;
            if (stack.is(CurvyMagicMod.ARTIFACT_INLAY_TEMPLATE_ITEM.get())) {
                rem.set(i, stack.copyWithCount(1));
            } else if (ArtifactInlayHelper.getSocketCount(stack) > 0) {
                rem.set(i, ArtifactInlayHelper.withLastArtifactRemoved(stack));
            }
        }
        return rem;
    }

    @Override
    public boolean canCraftInDimensions(int width, int height) {
        return width * height >= 2;
    }

    @Override
    public RecipeSerializer<?> getSerializer() {
        return CurvyMagicMod.ARTIFACT_EXTRACT_CRAFTING_SERIALIZER.get();
    }
}
