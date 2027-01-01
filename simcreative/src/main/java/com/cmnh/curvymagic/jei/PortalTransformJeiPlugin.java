package com.cmnh.curvymagic.jei;

import com.cmnh.curvymagic.CurvyMagicMod;
import com.cmnh.curvymagic.bridge.Mbd2ShapeInfoBridge;
import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.lowdragmc.mbd2.api.recipe.MBDRecipe;
import com.lowdragmc.mbd2.api.recipe.MBDRecipeType;
import com.lowdragmc.mbd2.api.registry.MBDRegistries;
import com.mojang.serialization.DataResult;
import com.mojang.serialization.JsonOps;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import mezz.jei.api.IModPlugin;
import mezz.jei.api.JeiPlugin;
import mezz.jei.api.constants.VanillaTypes;
import mezz.jei.api.gui.builder.IRecipeLayoutBuilder;
import mezz.jei.api.gui.drawable.IDrawable;
import mezz.jei.api.gui.ingredient.IRecipeSlotsView;
import mezz.jei.api.helpers.IGuiHelper;
import mezz.jei.api.recipe.IFocusGroup;
import mezz.jei.api.recipe.RecipeIngredientRole;
import mezz.jei.api.recipe.RecipeType;
import mezz.jei.api.recipe.category.IRecipeCategory;
import mezz.jei.api.registration.IRecipeCatalystRegistration;
import mezz.jei.api.registration.IRecipeCategoryRegistration;
import mezz.jei.api.registration.IRecipeRegistration;
import net.minecraft.ChatFormatting;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.core.RegistryAccess;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.RegistryOps;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.crafting.Ingredient;
import net.minecraft.world.item.crafting.Recipe;
import net.minecraft.world.item.crafting.RecipeHolder;
import net.minecraft.world.item.crafting.RecipeManager;
import net.minecraft.world.item.crafting.RecipeSerializer;

/**
 * Native JEI plugin bridging {@code portaltransform:item_transform} recipes into JEI.
 *
 * <p>{@code PortalTransform 0.7.2+1.21.1} only ships an EMI integration and lacks a JEI plugin;
 * this plugin decodes all live {@code portaltransform:item_transform} recipes via their registered
 * {@link RecipeSerializer#codec()} and presents dedicated JEI categories for
 * {@code 星隙光幕嬗变} and {@code 万机星穹传送门}.</p>
 */
@JeiPlugin
public final class PortalTransformJeiPlugin implements IModPlugin {
    public record ByproductEntry(ItemStack stack, float chance, int minCount, int maxCount) {}

    public record PortalTransformDisplay(
        ResourceLocation id,
        Ingredient input,
        int inputCount,
        ItemStack primaryOutput,
        float transformChance,
        List<ByproductEntry> byproducts,
        String portalKind
    ) {}

    private static final ResourceLocation PLUGIN_UID =
        ResourceLocation.fromNamespaceAndPath(CurvyMagicMod.MODID, "portal_transform_jei");
    private static final ResourceLocation PT_RECIPE_TYPE_ID =
        ResourceLocation.fromNamespaceAndPath("portaltransform", "item_transform");
    private static final ResourceLocation ASTRAL_FRAME_ITEM_ID =
        ResourceLocation.fromNamespaceAndPath("cmnh", "astral_frame");
    private static final ResourceLocation ASTRAL_IGNITER_ITEM_ID =
        ResourceLocation.fromNamespaceAndPath("kubejs", "astral_igniter");
    private static final ResourceLocation ASCENSION_STATION_ITEM_ID =
        ResourceLocation.fromNamespaceAndPath("cmnh", "dimensional_ascension_station");
    private static final ResourceLocation ASCENSION_EYE_RECIPE_TYPE_ID =
        ResourceLocation.fromNamespaceAndPath("cmnh", "dimensional_ascension_eye");
    private static final String ASCENSION_EYE_ICON_ITEM_ID = "cmnh:eye_the_nether";

    public static final RecipeType<PortalTransformDisplay> ASTRAL_TYPE =
        RecipeType.create(CurvyMagicMod.MODID, "astral_rift_transform", PortalTransformDisplay.class);
    public static final RecipeType<PortalTransformDisplay> WANJI_TYPE =
        RecipeType.create(CurvyMagicMod.MODID, "wanji_portal_transform", PortalTransformDisplay.class);
    public static final RecipeType<PortalTransformDisplay> GENERIC_TYPE =
        RecipeType.create(CurvyMagicMod.MODID, "generic_portal_transform", PortalTransformDisplay.class);

    @Override
    public ResourceLocation getPluginUid() {
        return PLUGIN_UID;
    }

    @Override
    public void registerCategories(IRecipeCategoryRegistration registration) {
        IGuiHelper gui = registration.getJeiHelpers().getGuiHelper();
        Item astralIcon = BuiltInRegistries.ITEM.get(ASTRAL_FRAME_ITEM_ID);
        if (astralIcon == Items.AIR) {
            astralIcon = Items.AMETHYST_SHARD;
        }

        registration.addRecipeCategories(
            new PortalCategory(
                gui,
                ASTRAL_TYPE,
                Component.translatable("curvy_magic.jei.astral_rift"),
                new ItemStack(astralIcon),
                Component.translatable("curvy_magic.jei.hint.astral_rift")
            ),
            new PortalCategory(
                gui,
                WANJI_TYPE,
                Component.translatable("curvy_magic.jei.wanji_portal"),
                new ItemStack(CurvyMagicMod.WANJI_PORTAL_ANCHOR_ITEM.get()),
                Component.translatable("curvy_magic.jei.hint.wanji_portal")
            ),
            new PortalCategory(
                gui,
                GENERIC_TYPE,
                Component.translatable("curvy_magic.jei.portal_transform"),
                new ItemStack(Items.ENDER_PEARL),
                Component.translatable("curvy_magic.jei.hint.generic_portal")
            )
        );
    }

    @Override
    public void registerRecipeCatalysts(IRecipeCatalystRegistration registration) {
        Item astralFrame = BuiltInRegistries.ITEM.get(ASTRAL_FRAME_ITEM_ID);
        if (astralFrame != Items.AIR) {
            registration.addRecipeCatalyst(new ItemStack(astralFrame), ASTRAL_TYPE);
        }
        Item astralIgniter = BuiltInRegistries.ITEM.get(ASTRAL_IGNITER_ITEM_ID);
        if (astralIgniter != Items.AIR) {
            registration.addRecipeCatalyst(new ItemStack(astralIgniter), ASTRAL_TYPE);
        }
        registration.addRecipeCatalyst(new ItemStack(CurvyMagicMod.WANJI_PORTAL_ANCHOR_ITEM.get()), WANJI_TYPE);
        registerAscensionEyeCatalystIfNeeded(registration);
    }

    /**
     * P1-2: Guarantees {@code cmnh:dimensional_ascension_station} is registered as a JEI catalyst
     * for {@code cmnh:dimensional_ascension_eye} without duplicating if MBD2's native
     * {@code MBDRecipeTypeCategory.registerCatalysts} already matched {@code runsRecipeType}.
     */
    private static void registerAscensionEyeCatalystIfNeeded(IRecipeCatalystRegistration registration) {
        try {
            Item stationItem = BuiltInRegistries.ITEM.get(ASCENSION_STATION_ITEM_ID);
            if (stationItem == Items.AIR) {
                return;
            }
            MBDRecipeType eyeRt = MBDRegistries.RECIPE_TYPES.get(ASCENSION_EYE_RECIPE_TYPE_ID);
            if (eyeRt == null) {
                return;
            }
            Mbd2ShapeInfoBridge.configureRecipeTypeIcon(eyeRt, ASCENSION_EYE_ICON_ITEM_ID);
            if (!Mbd2ShapeInfoBridge.isMachineRunningRecipeType(ASCENSION_STATION_ITEM_ID, ASCENSION_EYE_RECIPE_TYPE_ID, eyeRt)) {
                RecipeType<MBDRecipe> eyeJeiType = RecipeType.create(
                    ASCENSION_EYE_RECIPE_TYPE_ID.getNamespace(),
                    ASCENSION_EYE_RECIPE_TYPE_ID.getPath(),
                    MBDRecipe.class
                );
                registration.addRecipeCatalyst(new ItemStack(stationItem), eyeJeiType);
            }
        } catch (Throwable t) {
            CurvyMagicMod.LOGGER.warn("Failed to register Ascension Eye JEI catalyst: {}", t.toString());
        }
    }

    @Override
    public void registerRecipes(IRecipeRegistration registration) {
        ClientLevel level = Minecraft.getInstance().level;
        if (level == null) return;

        net.minecraft.world.item.crafting.RecipeType<?> ptType = BuiltInRegistries.RECIPE_TYPE.get(PT_RECIPE_TYPE_ID);
        if (ptType == null) return;

        RecipeManager rm = level.getRecipeManager();
        RegistryAccess access = level.registryAccess();
        RegistryOps<JsonElement> ops = access.createSerializationContext(JsonOps.INSTANCE);

        List<PortalTransformDisplay> astralList = new ArrayList<>();
        List<PortalTransformDisplay> wanjiList = new ArrayList<>();
        List<PortalTransformDisplay> genericList = new ArrayList<>();

        for (RecipeHolder<?> holder : rm.getRecipes()) {
            if (holder.value().getType() != ptType) continue;
            PortalTransformDisplay display = decodeRecipe(holder, access, ops);
            if (display == null) continue;

            if ("astral".equals(display.portalKind())) {
                astralList.add(display);
            } else if ("wanji".equals(display.portalKind())) {
                wanjiList.add(display);
            } else {
                genericList.add(display);
            }
        }

        if (!astralList.isEmpty()) {
            registration.addRecipes(ASTRAL_TYPE, astralList);
        }
        if (!wanjiList.isEmpty()) {
            registration.addRecipes(WANJI_TYPE, wanjiList);
        }
        if (!genericList.isEmpty()) {
            registration.addRecipes(GENERIC_TYPE, genericList);
        }
        CurvyMagicMod.LOGGER.info(
            "Registered PortalTransform JEI recipes: astral={}, wanji={}, generic={}",
            astralList.size(), wanjiList.size(), genericList.size()
        );
    }

    @SuppressWarnings("unchecked")
    private static PortalTransformDisplay decodeRecipe(
        RecipeHolder<?> holder,
        RegistryAccess access,
        RegistryOps<JsonElement> ops
    ) {
        try {
            Recipe<?> recipe = holder.value();
            RecipeSerializer<Recipe<?>> serializer = (RecipeSerializer<Recipe<?>>) recipe.getSerializer();
            DataResult<JsonElement> encoded = serializer.codec().codec().encodeStart(ops, recipe);
            JsonObject root = encoded.result()
                .filter(JsonElement::isJsonObject)
                .map(JsonElement::getAsJsonObject)
                .orElseGet(JsonObject::new);

            String rawJson = root.toString();
            String kind = "other";
            if (rawJson.contains("cmnh:astral_rift")) {
                kind = "astral";
            } else if (rawJson.contains("cmnh:wanji_starlight_portal")) {
                kind = "wanji";
            }

            // 1. Extract input Ingredient + count
            Ingredient input = Ingredient.EMPTY;
            int inputCount = 1;
            if (!recipe.getIngredients().isEmpty() && !recipe.getIngredients().get(0).isEmpty()) {
                input = recipe.getIngredients().get(0);
            }
            JsonElement inEl = root.has("input") ? root.get("input") : root.get("ingredient");
            if (inEl != null) {
                if (inEl.isJsonObject()) {
                    JsonObject inObj = inEl.getAsJsonObject();
                    if (inObj.has("count") && inObj.get("count").isJsonPrimitive()) {
                        inputCount = Math.max(1, inObj.get("count").getAsInt());
                    }
                    if (input.isEmpty() && inObj.has("ingredient")) {
                        input = Ingredient.CODEC.parse(ops, inObj.get("ingredient")).result().orElse(Ingredient.EMPTY);
                    }
                }
                if (input.isEmpty()) {
                    input = Ingredient.CODEC.parse(ops, inEl).result().orElse(Ingredient.EMPTY);
                }
            }
            if (input.isEmpty()) return null;

            // 2. Extract primary output ItemStack
            ItemStack primary = recipe.getResultItem(access).copy();
            if (primary.isEmpty()) {
                JsonElement outEl = root.has("output") ? root.get("output") : root.get("result");
                if (outEl != null) {
                    primary = parseFlexibleItemStack(outEl, ops);
                }
            }
            if (primary.isEmpty()) return null;

            // 3. Extract transform chance
            float chance = 1.0f;
            if (root.has("chance") && root.get("chance").isJsonPrimitive()) {
                chance = root.get("chance").getAsFloat();
            } else if (root.has("transform_chance") && root.get("transform_chance").isJsonPrimitive()) {
                chance = root.get("transform_chance").getAsFloat();
            }

            // 4. Extract byproducts
            List<ByproductEntry> byproducts = new ArrayList<>();
            if (root.has("byproducts") && root.get("byproducts").isJsonArray()) {
                JsonArray arr = root.getAsJsonArray("byproducts");
                for (JsonElement el : arr) {
                    if (!el.isJsonObject()) continue;
                    ByproductEntry bp = parseByproduct(el.getAsJsonObject(), ops);
                    if (bp != null && !bp.stack().isEmpty()) {
                        byproducts.add(bp);
                    }
                }
            }

            return new PortalTransformDisplay(holder.id(), input, inputCount, primary, chance, byproducts, kind);
        } catch (Exception ex) {
            CurvyMagicMod.LOGGER.warn("Failed to decode PortalTransform recipe {} for JEI: {}", holder.id(), ex.toString());
            return null;
        }
    }

    private static ItemStack parseFlexibleItemStack(JsonElement el, RegistryOps<JsonElement> ops) {
        if (el == null || el.isJsonNull()) return ItemStack.EMPTY;
        if (el.isJsonPrimitive() && el.getAsJsonPrimitive().isString()) {
            Item it = BuiltInRegistries.ITEM.get(ResourceLocation.parse(el.getAsString()));
            return it == Items.AIR ? ItemStack.EMPTY : new ItemStack(it);
        }
        ItemStack parsed = ItemStack.CODEC.parse(ops, el).result().orElse(ItemStack.EMPTY);
        if (!parsed.isEmpty()) return parsed;
        if (el.isJsonObject()) {
            JsonObject obj = el.getAsJsonObject();
            String idStr = obj.has("id") && obj.get("id").isJsonPrimitive()
                ? obj.get("id").getAsString()
                : (obj.has("item") && obj.get("item").isJsonPrimitive() ? obj.get("item").getAsString() : null);
            if (idStr != null) {
                Item it = BuiltInRegistries.ITEM.get(ResourceLocation.parse(idStr));
                if (it != Items.AIR) {
                    int cnt = obj.has("count") && obj.get("count").isJsonPrimitive() ? Math.max(1, obj.get("count").getAsInt()) : 1;
                    return new ItemStack(it, cnt);
                }
            }
        }
        return ItemStack.EMPTY;
    }

    private static ByproductEntry parseByproduct(JsonObject obj, RegistryOps<JsonElement> ops) {
        ItemStack stack = ItemStack.EMPTY;
        for (String key : new String[]{"item", "byproduct", "result", "output", "stack"}) {
            if (obj.has(key)) {
                stack = parseFlexibleItemStack(obj.get(key), ops);
                if (!stack.isEmpty()) break;
            }
        }
        if (stack.isEmpty()) {
            stack = parseFlexibleItemStack(obj, ops);
        }
        if (stack.isEmpty()) return null;

        float chance = obj.has("chance") && obj.get("chance").isJsonPrimitive()
            ? obj.get("chance").getAsFloat()
            : 1.0f;

        int min = stack.getCount();
        int max = stack.getCount();
        if (obj.has("counts") && obj.get("counts").isJsonObject()) {
            JsonObject c = obj.getAsJsonObject("counts");
            if (c.has("min")) min = c.get("min").getAsInt();
            if (c.has("max")) max = c.get("max").getAsInt();
        } else if (obj.has("count") && obj.get("count").isJsonObject()) {
            JsonObject c = obj.getAsJsonObject("count");
            if (c.has("min")) min = c.get("min").getAsInt();
            if (c.has("max")) max = c.get("max").getAsInt();
        } else {
            for (String k : new String[]{"min", "min_count", "minCount"}) {
                if (obj.has(k) && obj.get(k).isJsonPrimitive()) {
                    min = obj.get(k).getAsInt();
                    break;
                }
            }
            for (String k : new String[]{"max", "max_count", "maxCount"}) {
                if (obj.has(k) && obj.get(k).isJsonPrimitive()) {
                    max = obj.get(k).getAsInt();
                    break;
                }
            }
        }
        min = Math.max(1, min);
        max = Math.max(min, max);
        ItemStack displayStack = stack.copy();
        displayStack.setCount(min);
        return new ByproductEntry(displayStack, chance, min, max);
    }

    private static final class PortalCategory implements IRecipeCategory<PortalTransformDisplay> {
        private static final int WIDTH = 152;
        private static final int HEIGHT = 48;

        private final RecipeType<PortalTransformDisplay> type;
        private final Component title;
        private final IDrawable icon;
        private final IDrawable slotBg;
        private final IDrawable arrow;
        private final Component footerHint;

        PortalCategory(
            IGuiHelper gui,
            RecipeType<PortalTransformDisplay> type,
            Component title,
            ItemStack iconStack,
            Component footerHint
        ) {
            this.type = type;
            this.title = title;
            this.icon = gui.createDrawableIngredient(VanillaTypes.ITEM_STACK, iconStack);
            this.slotBg = gui.getSlotDrawable();
            this.arrow = gui.getRecipeArrow();
            this.footerHint = footerHint;
        }

        @Override
        public RecipeType<PortalTransformDisplay> getRecipeType() {
            return this.type;
        }

        @Override
        public Component getTitle() {
            return this.title;
        }

        @Override
        public IDrawable getIcon() {
            return this.icon;
        }

        @Override
        public int getWidth() {
            return WIDTH;
        }

        @Override
        public int getHeight() {
            return HEIGHT;
        }

        @Override
        public void setRecipe(IRecipeLayoutBuilder builder, PortalTransformDisplay recipe, IFocusGroup focuses) {
            List<ItemStack> inputs = Arrays.stream(recipe.input().getItems())
                .map(st -> {
                    ItemStack c = st.copy();
                    c.setCount(Math.max(1, recipe.inputCount()));
                    return c;
                })
                .toList();

            builder.addSlot(RecipeIngredientRole.INPUT, 12, 11)
                .setBackground(this.slotBg, -1, -1)
                .addItemStacks(inputs);

            var mainSlot = builder.addSlot(RecipeIngredientRole.OUTPUT, 80, 11)
                .setBackground(this.slotBg, -1, -1)
                .addItemStack(recipe.primaryOutput());
            if (recipe.transformChance() < 0.999f) {
                int pct = Math.round(recipe.transformChance() * 100.0f);
                mainSlot.addRichTooltipCallback((view, tooltip) ->
                    tooltip.add(Component.translatable("curvy_magic.jei.chance", pct + "%").withStyle(ChatFormatting.YELLOW))
                );
            }

            List<ByproductEntry> bps = recipe.byproducts();
            for (int i = 0; i < Math.min(2, bps.size()); i++) {
                ByproductEntry bp = bps.get(i);
                int bx = 104 + i * 22;
                int pct = Math.round(bp.chance() * 100.0f);
                builder.addSlot(RecipeIngredientRole.OUTPUT, bx, 11)
                    .setBackground(this.slotBg, -1, -1)
                    .addItemStack(bp.stack())
                    .addRichTooltipCallback((view, tooltip) -> {
                        tooltip.add(Component.translatable("curvy_magic.jei.byproduct_chance", pct + "%")
                            .withStyle(ChatFormatting.GOLD));
                        if (bp.maxCount() > bp.minCount()) {
                            tooltip.add(Component.translatable("curvy_magic.jei.byproduct_range", bp.minCount(), bp.maxCount())
                                .withStyle(ChatFormatting.GRAY));
                        }
                    });
            }
        }

        @Override
        public void draw(
            PortalTransformDisplay recipe,
            IRecipeSlotsView recipeSlotsView,
            GuiGraphics graphics,
            double mouseX,
            double mouseY
        ) {
            this.arrow.draw(graphics, 42, 11);
            Font font = Minecraft.getInstance().font;

            if (recipe.transformChance() < 0.999f) {
                String pct = Math.round(recipe.transformChance() * 100.0f) + "%";
                drawSmallText(graphics, font, pct, 53, 3, 0xFFAA00, true);
            }

            List<ByproductEntry> bps = recipe.byproducts();
            for (int i = 0; i < Math.min(2, bps.size()); i++) {
                ByproductEntry bp = bps.get(i);
                int cx = 104 + i * 22 + 8;
                String label = bp.chance() < 0.999f
                    ? (Math.round(bp.chance() * 100.0f) + "%")
                    : (bp.maxCount() > bp.minCount() ? (bp.minCount() + "~" + bp.maxCount()) : "+");
                drawSmallText(graphics, font, label, cx, 3, 0xB87333, true);
            }

            drawSmallText(graphics, font, this.footerHint.getString(), WIDTH / 2, 36, 0x666666, true);
        }

        private static void drawSmallText(
            GuiGraphics graphics,
            Font font,
            String text,
            int centerX,
            int y,
            int color,
            boolean centered
        ) {
            var pose = graphics.pose();
            pose.pushPose();
            float scale = 0.78f;
            pose.translate(centerX, y, 0);
            pose.scale(scale, scale, 1.0f);
            int dx = centered ? (-font.width(text) / 2) : 0;
            graphics.drawString(font, text, dx, 0, color, false);
            pose.popPose();
        }
    }
}
