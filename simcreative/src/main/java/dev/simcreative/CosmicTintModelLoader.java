package dev.simcreative;

import com.google.gson.JsonDeserializationContext;
import com.google.gson.JsonObject;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.PoseStack;
import committee.nova.mods.avaritia.client.model.loader.CosmicBakeModel;
import committee.nova.mods.avaritia.client.model.loader.base.BaseGeometry;
import committee.nova.mods.avaritia.client.model.loader.base.BaseModelLoader;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.block.model.BlockModel;
import net.minecraft.client.renderer.block.model.ItemOverrides;
import net.minecraft.client.renderer.texture.TextureAtlasSprite;
import net.minecraft.client.resources.model.BakedModel;
import net.minecraft.client.resources.model.Material;
import net.minecraft.client.resources.model.ModelBaker;
import net.minecraft.client.resources.model.ModelState;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.client.model.geometry.IGeometryBakingContext;

import java.util.List;
import java.util.function.Function;

/**
 * Re-Avaritia's cosmic loader with a per-unit shader colour, so the seven
 * creation units remain distinguishable even when their cosmic bands overlap.
 *
 * <p>The geometry and mask handling are identical to {@code avaritia:cosmic};
 * only the cosmic pass is tinted. The tint is applied through the standard
 * {@code ColorModulator} shader colour, after the base item pass and before
 * the cosmic buffer is flushed. Iris's deferred cosmic call goes through the
 * same overridden {@link #renderCosmicLayer} method, so both paths match.</p>
 */
public final class CosmicTintModelLoader extends BaseModelLoader<CosmicTintModelLoader.CosmicTintGeometry> {
    public static final CosmicTintModelLoader INSTANCE = new CosmicTintModelLoader();
    public static final ResourceLocation ID = ResourceLocation.fromNamespaceAndPath(
            SimCreativeMod.MODID, "cosmic_tint");

    private CosmicTintModelLoader() { }

    @Override
    public CosmicTintGeometry read(JsonObject json, JsonDeserializationContext context) {
        // Match Re-Avaritia's own reader: remove the loader-specific object
        // before letting BlockModel consume the common item model fields.
        JsonObject baseJson = clear(json, "cosmic");
        BlockModel baseModel = context.deserialize(baseJson, BlockModel.class);
        return new CosmicTintGeometry(baseModel, getMasks(json, "cosmic"));
    }

    public static final class CosmicTintGeometry extends BaseGeometry<CosmicTintGeometry> {
        private final List<ResourceLocation> masks;

        private CosmicTintGeometry(BlockModel baseModel, List<ResourceLocation> masks) {
            super(baseModel);
            this.masks = List.copyOf(masks);
        }

        @Override
        public BakedModel bake(IGeometryBakingContext context, ModelBaker baker,
                               Function<Material, TextureAtlasSprite> spriteGetter,
                               ModelState state, ItemOverrides overrides) {
            BakedModel baked = baseModel.bake(baker, baseModel, spriteGetter, state, true);
            return new CosmicTintBakedModel(baked, masks);
        }
    }

    public static final class CosmicTintBakedModel extends CosmicBakeModel {
        // One colour per creation unit, in the same order as the masks:
        // I royal blue, II gold, III aqua, IV green, V orange, Creative rose,
        // Ability violet.  Multiplying white by these values produces seven
        // clearly separated cosmic hues without changing the breathing strip.
        private static final float[][] UNIT_TINTS = {
                {0.36f, 0.55f, 1.00f},
                {1.00f, 0.78f, 0.30f},
                {0.22f, 0.95f, 0.82f},
                {0.52f, 1.00f, 0.30f},
                {1.00f, 0.55f, 0.22f},
                {1.00f, 0.30f, 0.55f},
                {0.68f, 0.42f, 1.00f},
        };

        private CosmicTintBakedModel(BakedModel wrapped, List<ResourceLocation> masks) {
            super(wrapped, masks);
        }

        @Override
        public void renderCosmicLayer(ItemStack stack, ItemDisplayContext context, PoseStack pose,
                                      MultiBufferSource buffers, int light, int overlay) {
            float[] tint = tintFor(stack);
            // RenderSystem#getShaderColor returns the shared mutable colour
            // array, so snatch scalars before setShaderColor mutates it.
            float[] current = RenderSystem.getShaderColor();
            float red = current[0];
            float green = current[1];
            float blue = current[2];
            float alpha = current[3];
            RenderSystem.setShaderColor(red * tint[0], green * tint[1], blue * tint[2], alpha);
            try {
                super.renderCosmicLayer(stack, context, pose, buffers, light, overlay);
            } finally {
                RenderSystem.setShaderColor(red, green, blue, alpha);
            }
        }

        private static float[] tintFor(ItemStack stack) {
            for (int tier = 1; tier <= 5; tier++) {
                if (stack.is(ModRegistry.generalDiskForTier(tier).get())) {
                    return UNIT_TINTS[tier - 1];
                }
            }
            if (stack.is(ModRegistry.CREATIVE_UNIT.get())) return UNIT_TINTS[5];
            if (stack.is(ModRegistry.ABILITY_UNIT.get())) return UNIT_TINTS[6];
            return new float[]{1.0f, 1.0f, 1.0f};
        }
    }
}
