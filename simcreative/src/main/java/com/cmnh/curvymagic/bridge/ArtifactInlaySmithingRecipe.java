package com.cmnh.curvymagic.bridge;

import com.cmnh.curvymagic.CurvyMagicMod;
import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import net.minecraft.core.HolderLookup;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.Ingredient;
import net.minecraft.world.item.crafting.RecipeSerializer;
import net.minecraft.world.item.crafting.SmithingRecipeInput;
import net.minecraft.world.item.crafting.SmithingTransformRecipe;
import net.minecraft.world.level.Level;
import net.neoforged.fml.ModList;

/**
 * Apotheosis-style zero-template Smithing Table recipe (subclassing {@link SmithingTransformRecipe}
 * so JEI displays it natively): leave the template slot EMPTY, put any eligible weapon in the base
 * slot and any identified L2Artifact in the addition slot to socket up to a full 5-slot set
 * (Head, Necklace, Bracelet, Belt, Body — 1 per slot, stats only, no set effects).
 */
public final class ArtifactInlaySmithingRecipe extends SmithingTransformRecipe {
    private final Ingredient cmnhBase;
    private final Ingredient cmnhAddition;
    private final ItemStack cmnhResult;

    public ArtifactInlaySmithingRecipe(Ingredient base, Ingredient addition, ItemStack result) {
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
        return ModList.get().isLoaded("l2artifacts") && ArtifactInlayBridge.isArtifactItem(stack);
    }

    @Override
    public boolean matches(SmithingRecipeInput input, Level level) {
        if (!input.template().isEmpty()) return false;
        return ArtifactInlayHelper.canSocketArtifact(input.base(), input.addition());
    }

    @Override
    public ItemStack assemble(SmithingRecipeInput input, HolderLookup.Provider registries) {
        if (!input.template().isEmpty()) return ItemStack.EMPTY;
        return ArtifactInlayHelper.withAddedArtifact(input.base(), input.addition());
    }

    @Override
    public ItemStack getResultItem(HolderLookup.Provider registries) {
        return this.cmnhResult.copy();
    }

    @Override
    public RecipeSerializer<?> getSerializer() {
        return CurvyMagicMod.ARTIFACT_INLAY_SMITHING_SERIALIZER.get();
    }

    public static final class Serializer implements RecipeSerializer<ArtifactInlaySmithingRecipe> {
        private static final MapCodec<ArtifactInlaySmithingRecipe> CODEC = RecordCodecBuilder.mapCodec(inst -> inst.group(
            Ingredient.CODEC.fieldOf("base").forGetter(r -> r.cmnhBase),
            Ingredient.CODEC.fieldOf("addition").forGetter(r -> r.cmnhAddition),
            ItemStack.STRICT_CODEC.fieldOf("result").forGetter(r -> r.cmnhResult)
        ).apply(inst, ArtifactInlaySmithingRecipe::new));

        private static final StreamCodec<RegistryFriendlyByteBuf, ArtifactInlaySmithingRecipe> STREAM_CODEC =
            StreamCodec.of(Serializer::toNetwork, Serializer::fromNetwork);

        @Override
        public MapCodec<ArtifactInlaySmithingRecipe> codec() {
            return CODEC;
        }

        @Override
        public StreamCodec<RegistryFriendlyByteBuf, ArtifactInlaySmithingRecipe> streamCodec() {
            return STREAM_CODEC;
        }

        private static ArtifactInlaySmithingRecipe fromNetwork(RegistryFriendlyByteBuf buf) {
            Ingredient base = Ingredient.CONTENTS_STREAM_CODEC.decode(buf);
            Ingredient addition = Ingredient.CONTENTS_STREAM_CODEC.decode(buf);
            ItemStack result = ItemStack.STREAM_CODEC.decode(buf);
            return new ArtifactInlaySmithingRecipe(base, addition, result);
        }

        private static void toNetwork(RegistryFriendlyByteBuf buf, ArtifactInlaySmithingRecipe recipe) {
            Ingredient.CONTENTS_STREAM_CODEC.encode(buf, recipe.cmnhBase);
            Ingredient.CONTENTS_STREAM_CODEC.encode(buf, recipe.cmnhAddition);
            ItemStack.STREAM_CODEC.encode(buf, recipe.cmnhResult);
        }
    }
}
