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

/**
 * Custom Smithing Table recipe (subclassing vanilla {@link SmithingTransformRecipe} so JEI renders
 * all 6 backpack tiers natively) that applies the permanent, tier-inheriting Backpack Plus expansion
 * to any tier of Sophisticated Backpack while preserving 100% of its stored items, upgrades, and UUID.
 */
public final class BackpackPlusSmithingRecipe extends SmithingTransformRecipe {
    private final Ingredient cmnhTemplate;
    private final Ingredient cmnhBase;
    private final Ingredient cmnhAddition;
    private final ItemStack cmnhResult;

    public BackpackPlusSmithingRecipe(Ingredient template, Ingredient base, Ingredient addition, ItemStack result) {
        super(template, base, addition, makePreviewResult(result));
        this.cmnhTemplate = template;
        this.cmnhBase = base;
        this.cmnhAddition = addition;
        this.cmnhResult = makePreviewResult(result);
    }

    private static ItemStack makePreviewResult(ItemStack raw) {
        ItemStack copy = raw.copy();
        BackpackPlusHelper.applyBackpackPlus(copy, false);
        return copy;
    }

    @Override
    public boolean matches(SmithingRecipeInput input, Level level) {
        if (!super.matches(input, level)) return false;
        // Reject backpacks that already have Backpack Plus so templates & chests are never wasted
        return !BackpackPlusHelper.hasBackpackPlus(input.base());
    }

    @Override
    public ItemStack assemble(SmithingRecipeInput input, HolderLookup.Provider registries) {
        ItemStack base = input.base();
        if (base.isEmpty() || BackpackPlusHelper.hasBackpackPlus(base)) {
            return ItemStack.EMPTY;
        }
        // Preserve ALL existing components (storage_uuid, colors, upgrades, custom name, locks)
        // NOTE: Do NOT mutate live BackpackStorage here because SmithingMenu calls assemble() for preview!
        // Live storage resizing happens in BackpackPlusEvents once the player takes the backpack out.
        ItemStack out = base.copyWithCount(1);
        BackpackPlusHelper.applyBackpackPlus(out, false);
        return out;
    }

    @Override
    public ItemStack getResultItem(HolderLookup.Provider registries) {
        return this.cmnhResult.copy();
    }

    @Override
    public RecipeSerializer<?> getSerializer() {
        return CurvyMagicMod.BACKPACK_PLUS_SMITHING_SERIALIZER.get();
    }

    public static final class Serializer implements RecipeSerializer<BackpackPlusSmithingRecipe> {
        private static final MapCodec<BackpackPlusSmithingRecipe> CODEC = RecordCodecBuilder.mapCodec(inst -> inst.group(
            Ingredient.CODEC.fieldOf("template").forGetter(r -> r.cmnhTemplate),
            Ingredient.CODEC.fieldOf("base").forGetter(r -> r.cmnhBase),
            Ingredient.CODEC.fieldOf("addition").forGetter(r -> r.cmnhAddition),
            ItemStack.STRICT_CODEC.fieldOf("result").forGetter(r -> r.cmnhResult)
        ).apply(inst, BackpackPlusSmithingRecipe::new));

        private static final StreamCodec<RegistryFriendlyByteBuf, BackpackPlusSmithingRecipe> STREAM_CODEC =
            StreamCodec.of(Serializer::toNetwork, Serializer::fromNetwork);

        @Override
        public MapCodec<BackpackPlusSmithingRecipe> codec() {
            return CODEC;
        }

        @Override
        public StreamCodec<RegistryFriendlyByteBuf, BackpackPlusSmithingRecipe> streamCodec() {
            return STREAM_CODEC;
        }

        private static BackpackPlusSmithingRecipe fromNetwork(RegistryFriendlyByteBuf buf) {
            Ingredient template = Ingredient.CONTENTS_STREAM_CODEC.decode(buf);
            Ingredient base = Ingredient.CONTENTS_STREAM_CODEC.decode(buf);
            Ingredient addition = Ingredient.CONTENTS_STREAM_CODEC.decode(buf);
            ItemStack result = ItemStack.STREAM_CODEC.decode(buf);
            return new BackpackPlusSmithingRecipe(template, base, addition, result);
        }

        private static void toNetwork(RegistryFriendlyByteBuf buf, BackpackPlusSmithingRecipe recipe) {
            Ingredient.CONTENTS_STREAM_CODEC.encode(buf, recipe.cmnhTemplate);
            Ingredient.CONTENTS_STREAM_CODEC.encode(buf, recipe.cmnhBase);
            Ingredient.CONTENTS_STREAM_CODEC.encode(buf, recipe.cmnhAddition);
            ItemStack.STREAM_CODEC.encode(buf, recipe.cmnhResult);
        }
    }
}
