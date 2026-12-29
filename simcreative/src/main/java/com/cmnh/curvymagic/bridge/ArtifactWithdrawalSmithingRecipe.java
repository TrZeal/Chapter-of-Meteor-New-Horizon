package com.cmnh.curvymagic.bridge;

import com.cmnh.curvymagic.CurvyMagicMod;
import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import java.util.List;
import net.minecraft.core.HolderLookup;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.world.Container;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.Ingredient;
import net.minecraft.world.item.crafting.RecipeSerializer;
import net.minecraft.world.item.crafting.SmithingRecipeInput;
import net.minecraft.world.item.crafting.SmithingTransformRecipe;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;

/**
 * Apotheosis-style Smithing Table withdrawal recipe: leave template EMPTY, put a weapon with
 * socketed L2Artifacts in the base slot and {@code apotheosis:sigil_of_withdrawal} in the addition
 * slot to losslessly pop all socketed L2Artifacts back into the player's inventory while preserving
 * the weapon and all its enchantments/affixes.
 * <p>
 * If the weapon currently also holds Apotheosis Gems, this recipe yields to Apotheosis's own
 * {@code WithdrawalRecipe} first so both recipes are 100% mutually exclusive (zero ambiguity).
 */
public final class ArtifactWithdrawalSmithingRecipe extends SmithingTransformRecipe {
    private final Ingredient cmnhBase;
    private final Ingredient cmnhAddition;
    private final ItemStack cmnhResult;

    public ArtifactWithdrawalSmithingRecipe(Ingredient base, Ingredient addition, ItemStack result) {
        super(Ingredient.EMPTY, base, addition, result);
        this.cmnhBase = base;
        this.cmnhAddition = addition;
        this.cmnhResult = result;
    }

    @Override
    public boolean isTemplateIngredient(ItemStack stack) {
        return false;
    }

    @Override
    public boolean isBaseIngredient(ItemStack stack) {
        return ArtifactInlayHelper.isInlayableWeapon(stack);
    }

    @Override
    public boolean isAdditionIngredient(ItemStack stack) {
        return cmnhAddition.test(stack);
    }

    @Override
    public boolean matches(SmithingRecipeInput input, Level level) {
        if (!input.template().isEmpty()) return false;
        ItemStack base = input.base();
        if (base.getCount() != 1 || ArtifactInlayHelper.getSocketCount(base) <= 0) return false;
        if (!cmnhAddition.test(input.addition())) return false;
        // Yield to Apotheosis's WithdrawalRecipe while Apotheosis Gems are still socketed
        return !ArtifactInlayHelper.hasApotheosisGems(base);
    }

    @Override
    public ItemStack assemble(SmithingRecipeInput input, HolderLookup.Provider registries) {
        if (!matches(input, null)) return ItemStack.EMPTY;
        return ArtifactInlayHelper.withAllArtifactsRemoved(input.base());
    }

    public void onCraft(Container inv, Player player, ItemStack output) {
        if (player == null || player.level().isClientSide()) return;
        ItemStack base = inv.getItem(1);
        if (base.isEmpty()) return;
        List<ItemStack> artifacts = ArtifactInlayHelper.getSocketedArtifacts(base);
        for (ItemStack art : artifacts) {
            if (!art.isEmpty()) {
                ItemStack copy = art.copyWithCount(1);
                if (!player.addItem(copy)) {
                    Block.popResource(player.level(), player.blockPosition(), copy);
                }
            }
        }
        base.remove(CurvyMagicMod.WEAPON_ARTIFACTS.get());
    }

    @Override
    public ItemStack getResultItem(HolderLookup.Provider registries) {
        return this.cmnhResult.copy();
    }

    @Override
    public RecipeSerializer<?> getSerializer() {
        return CurvyMagicMod.ARTIFACT_WITHDRAWAL_SMITHING_SERIALIZER.get();
    }

    public static final class Serializer implements RecipeSerializer<ArtifactWithdrawalSmithingRecipe> {
        private static final MapCodec<ArtifactWithdrawalSmithingRecipe> CODEC = RecordCodecBuilder.mapCodec(inst -> inst.group(
            Ingredient.CODEC.fieldOf("base").forGetter(r -> r.cmnhBase),
            Ingredient.CODEC.fieldOf("addition").forGetter(r -> r.cmnhAddition),
            ItemStack.STRICT_CODEC.fieldOf("result").forGetter(r -> r.cmnhResult)
        ).apply(inst, ArtifactWithdrawalSmithingRecipe::new));

        private static final StreamCodec<RegistryFriendlyByteBuf, ArtifactWithdrawalSmithingRecipe> STREAM_CODEC =
            StreamCodec.of(Serializer::toNetwork, Serializer::fromNetwork);

        @Override
        public MapCodec<ArtifactWithdrawalSmithingRecipe> codec() {
            return CODEC;
        }

        @Override
        public StreamCodec<RegistryFriendlyByteBuf, ArtifactWithdrawalSmithingRecipe> streamCodec() {
            return STREAM_CODEC;
        }

        private static ArtifactWithdrawalSmithingRecipe fromNetwork(RegistryFriendlyByteBuf buf) {
            Ingredient base = Ingredient.CONTENTS_STREAM_CODEC.decode(buf);
            Ingredient addition = Ingredient.CONTENTS_STREAM_CODEC.decode(buf);
            ItemStack result = ItemStack.STREAM_CODEC.decode(buf);
            return new ArtifactWithdrawalSmithingRecipe(base, addition, result);
        }

        private static void toNetwork(RegistryFriendlyByteBuf buf, ArtifactWithdrawalSmithingRecipe recipe) {
            Ingredient.CONTENTS_STREAM_CODEC.encode(buf, recipe.cmnhBase);
            Ingredient.CONTENTS_STREAM_CODEC.encode(buf, recipe.cmnhAddition);
            ItemStack.STREAM_CODEC.encode(buf, recipe.cmnhResult);
        }
    }
}
