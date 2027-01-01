package com.cmnh.curvymagic.bridge;

import com.lowdragmc.lowdraglib2.gui.texture.IGuiTexture;
import com.lowdragmc.lowdraglib2.gui.texture.ItemStackTexture;
import com.lowdragmc.lowdraglib2.utils.data.BlockInfo;
import com.lowdragmc.mbd2.api.pattern.BlockPattern;
import com.lowdragmc.mbd2.api.pattern.MultiblockShapeInfo;
import com.lowdragmc.mbd2.api.pattern.TraceabilityPredicate;
import com.lowdragmc.mbd2.api.recipe.MBDRecipeType;
import com.lowdragmc.mbd2.api.registry.MBDRegistries;
import com.lowdragmc.mbd2.common.machine.definition.MultiblockMachineDefinition;
import com.lowdragmc.mbd2.common.machine.definition.config.ConfigRecipeLogicSettings;
import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.function.Function;
import java.util.function.Supplier;
import javax.annotation.Nullable;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.tags.BlockTags;
import net.minecraft.tags.TagKey;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.LeavesBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;

/**
 * Strongly-typed bridge for KubeJS startup scripts to register MBD2
 * {@code shapeInfoFactory} callbacks and custom {@link TraceabilityPredicate}s
 * without reflection or Rhino generic-array erasure issues.
 */
public final class Mbd2ShapeInfoBridge {
    private Mbd2ShapeInfoBridge() {}

    public static Function<MultiblockMachineDefinition, MultiblockShapeInfo[]> singlePreviewFactory(
        Supplier<BlockPattern> patternSupplier,
        int aisleCount
    ) {
        final MultiblockShapeInfo[][] cache = new MultiblockShapeInfo[1][];
        final int safeCount = Math.max(1, aisleCount);
        return definition -> {
            if (cache[0] != null) {
                return cache[0];
            }
            BlockPattern pattern = patternSupplier.get();
            int[] repetition = new int[safeCount];
            Arrays.fill(repetition, 1);
            cache[0] = new MultiblockShapeInfo[] {
                new MultiblockShapeInfo(pattern.getPreview(repetition))
            };
            return cache[0];
        };
    }

    /**
     * Strongly-typed dual-stage preview factory returning {@code MultiblockShapeInfo[]} (never
     * Rhino-erased {@code Object[]}), with graceful single-stage fallback if one stage fails.
     */
    public static Function<MultiblockMachineDefinition, MultiblockShapeInfo[]> dualPreviewFactory(
        Supplier<BlockPattern> firstSupplier,
        int firstAisleCount,
        Supplier<BlockPattern> secondSupplier,
        int secondAisleCount
    ) {
        final MultiblockShapeInfo[][] cache = new MultiblockShapeInfo[1][];
        final int safeFirst = Math.max(1, firstAisleCount);
        final int safeSecond = Math.max(1, secondAisleCount);
        return definition -> {
            if (cache[0] != null) {
                return cache[0];
            }
            List<MultiblockShapeInfo> list = new ArrayList<>(2);
            if (firstSupplier != null) {
                try {
                    BlockPattern firstPattern = firstSupplier.get();
                    if (firstPattern != null) {
                        int[] rep = new int[safeFirst];
                        Arrays.fill(rep, 1);
                        list.add(new MultiblockShapeInfo(firstPattern.getPreview(rep)));
                    }
                } catch (Throwable ignored) {
                    // Graceful fallback to remaining stage
                }
            }
            if (secondSupplier != null) {
                try {
                    BlockPattern secondPattern = secondSupplier.get();
                    if (secondPattern != null) {
                        int[] rep = new int[safeSecond];
                        Arrays.fill(rep, 1);
                        list.add(new MultiblockShapeInfo(secondPattern.getPreview(rep)));
                    }
                } catch (Throwable ignored) {
                    // Graceful fallback to first stage
                }
            }
            MultiblockShapeInfo[] result = list.toArray(new MultiblockShapeInfo[0]);
            if (result.length > 0) {
                cache[0] = result;
            }
            return result;
        };
    }

    /**
     * P1-2: Builds disabled {@link ConfigRecipeLogicSettings} bound to {@code primaryType} and
     * populates MBD2's native {@code additionalRecipeLogics} list with disabled entries for any
     * {@code extraTypes}. Kept private with a distinct name so Rhino/KubeJS resolves the sole
     * public {@link #createDisabledRecipeLogicSettings(ResourceLocation, ResourceLocation)} method
     * without overload ambiguity.
     */
    private static ConfigRecipeLogicSettings createDisabledRecipeLogicSettingsMulti(
        ResourceLocation primaryType,
        ResourceLocation... extraTypes
    ) {
        ConfigRecipeLogicSettings settings = ConfigRecipeLogicSettings.builder()
            .enable(false)
            .recipeType(primaryType)
            .build();
        if (extraTypes != null) {
            Set<ResourceLocation> seen = new LinkedHashSet<>();
            if (primaryType != null) {
                seen.add(primaryType);
            }
            int idx = 1;
            for (ResourceLocation extra : extraTypes) {
                if (extra != null && seen.add(extra)) {
                    settings.additionalRecipeLogics().add(
                        ConfigRecipeLogicSettings.builder()
                            .name("jei_extra_" + (idx++))
                            .enable(false)
                            .keepWhenDisabled(true)
                            .recipeType(extra)
                            .build()
                    );
                }
            }
        }
        return settings;
    }

    /** Sole public entry for Rhino/KubeJS unambiguous dispatch (zero overload ambiguity). */
    public static ConfigRecipeLogicSettings createDisabledRecipeLogicSettings(
        ResourceLocation primaryType,
        @Nullable ResourceLocation secondaryType
    ) {
        if (secondaryType == null) {
            return createDisabledRecipeLogicSettingsMulti(primaryType);
        }
        return createDisabledRecipeLogicSettingsMulti(primaryType, secondaryType);
    }

    /**
     * P1-2: Assigns a concrete item-stack icon texture to an {@link MBDRecipeType} via MBD2's
     * public setter/field API so JEI never falls back to a barrier icon.
     */
    public static boolean configureRecipeTypeIcon(@Nullable MBDRecipeType recipeType, @Nullable String itemId) {
        if (recipeType == null || itemId == null || itemId.isBlank()) {
            return false;
        }
        ResourceLocation rl = ResourceLocation.tryParse(itemId.trim());
        Item item = rl != null ? BuiltInRegistries.ITEM.getOptional(rl).orElse(Items.AIR) : Items.AIR;
        if (item == Items.AIR) {
            ResourceLocation fallback = ResourceLocation.tryParse("cmnh:dimensional_ascension_station");
            item = fallback != null ? BuiltInRegistries.ITEM.getOptional(fallback).orElse(Items.AIR) : Items.AIR;
        }
        if (item == Items.AIR) {
            return false;
        }
        ItemStack iconStack = new ItemStack(item);
        IGuiTexture iconTex = new ItemStackTexture(iconStack);

        for (String name : new String[]{"setIcon", "icon", "setIconTexture", "setJeiIcon"}) {
            for (Method m : recipeType.getClass().getMethods()) {
                if (!name.equals(m.getName()) || m.getParameterCount() != 1) continue;
                Class<?> pt = m.getParameterTypes()[0];
                try {
                    if (pt.isAssignableFrom(ItemStackTexture.class) || pt.isAssignableFrom(IGuiTexture.class)) {
                        m.invoke(recipeType, iconTex);
                        return true;
                    }
                    if (pt.isAssignableFrom(ItemStack.class)) {
                        m.invoke(recipeType, iconStack);
                        return true;
                    }
                    if (pt.isAssignableFrom(Item.class)) {
                        m.invoke(recipeType, item);
                        return true;
                    }
                } catch (Throwable ignored) {
                    // try next candidate
                }
            }
        }

        for (Class<?> cur = recipeType.getClass(); cur != null && cur != Object.class; cur = cur.getSuperclass()) {
            for (Field f : cur.getDeclaredFields()) {
                String fn = f.getName().toLowerCase(Locale.ROOT);
                if (!fn.contains("icon")) continue;
                try {
                    f.setAccessible(true);
                    if (IGuiTexture.class.isAssignableFrom(f.getType())) {
                        f.set(recipeType, iconTex);
                        return true;
                    }
                    if (ItemStack.class.isAssignableFrom(f.getType())) {
                        f.set(recipeType, iconStack);
                        return true;
                    }
                } catch (Throwable ignored) {
                    // ignore inaccessible field
                }
            }
        }
        return false;
    }

    /**
     * P1-2: Checks whether {@code ConfigRecipeLogicSettings} has runtime recipe logic disabled.
     */
    public static boolean isRecipeLogicDisabled(@Nullable ConfigRecipeLogicSettings settings) {
        if (settings == null) return true;
        for (String name : new String[]{"isEnable", "isEnabled", "enable"}) {
            try {
                Method m = settings.getClass().getMethod(name);
                Object res = m.invoke(settings);
                if (res instanceof Boolean b) {
                    return !b;
                }
            } catch (Throwable ignored) {
                // try next getter
            }
        }
        for (Class<?> cur = settings.getClass(); cur != null && cur != Object.class; cur = cur.getSuperclass()) {
            try {
                Field f = cur.getDeclaredField("enable");
                f.setAccessible(true);
                Object res = f.get(settings);
                if (res instanceof Boolean b) {
                    return !b;
                }
            } catch (Throwable ignored) {
                // try superclass
            }
        }
        return false;
    }

    /**
     * P1-2: Checks whether MBD2's registered machine definition {@code machineId} natively reports
     * {@code runsRecipeType(recipeType) == true}, allowing JEI plugin catalyst fallback to avoid
     * duplicate catalyst entries.
     */
    public static boolean isMachineRunningRecipeType(
        @Nullable ResourceLocation machineId,
        @Nullable ResourceLocation recipeTypeId,
        @Nullable MBDRecipeType recipeType
    ) {
        if (machineId == null || (recipeType == null && recipeTypeId == null)) {
            return false;
        }
        try {
            Object def = MBDRegistries.MACHINE_DEFINITIONS.get(machineId);
            if (def == null) {
                return false;
            }
            for (Method m : def.getClass().getMethods()) {
                if (!"runsRecipeType".equals(m.getName()) || m.getParameterCount() != 1) continue;
                Class<?> pt = m.getParameterTypes()[0];
                if (recipeType != null && pt.isInstance(recipeType)) {
                    return Boolean.TRUE.equals(m.invoke(def, recipeType));
                }
                if (recipeTypeId != null && pt.isAssignableFrom(ResourceLocation.class)) {
                    return Boolean.TRUE.equals(m.invoke(def, recipeTypeId));
                }
            }
        } catch (Throwable ignored) {
            return false;
        }
        return false;
    }

    /**
     * Strictly resolves a registered block by ID without falling back to placeholder blocks.
     */
    public static Block requireBlock(String blockId) {
        if (blockId == null || blockId.isBlank()) {
            throw new IllegalArgumentException("Multiblock blueprint block ID must not be blank");
        }
        ResourceLocation rl = ResourceLocation.parse(blockId.trim());
        if (!BuiltInRegistries.BLOCK.containsKey(rl)) {
            throw new IllegalStateException("Missing required multiblock blueprint block: " + blockId);
        }
        return BuiltInRegistries.BLOCK.get(rl);
    }

    /**
     * Exact single-block predicate with strict registry validation (never falls back to iron_block).
     */
    public static TraceabilityPredicate strictBlock(String blockId) {
        Block block = requireBlock(blockId);
        BlockInfo[] preview = new BlockInfo[] { BlockInfo.fromBlockState(block.defaultBlockState()) };
        return new TraceabilityPredicate(
            ms -> ms.getBlockState().is(block),
            () -> preview
        );
    }

    /**
     * Separates match acceptance from preview/auto-build display:
     * matches {@code displayBlockId}, any block in {@code matchBlockIds}, or any block tag in
     * {@code matchTagIds}, while previewing strictly as {@code displayBlockId} (single BlockInfo).
     */
    public static TraceabilityPredicate matchWithDisplay(
        String displayBlockId,
        String[] matchBlockIds,
        String[] matchTagIds
    ) {
        Block displayBlock = requireBlock(displayBlockId);
        Set<Block> acceptedBlocks = new LinkedHashSet<>();
        acceptedBlocks.add(displayBlock);
        if (matchBlockIds != null) {
            for (String id : matchBlockIds) {
                if (id == null || id.isBlank()) continue;
                acceptedBlocks.add(requireBlock(id));
            }
        }
        List<TagKey<Block>> acceptedTags = new ArrayList<>();
        if (matchTagIds != null) {
            for (String tag : matchTagIds) {
                if (tag == null || tag.isBlank()) continue;
                String clean = tag.startsWith("#") ? tag.substring(1) : tag;
                acceptedTags.add(TagKey.create(Registries.BLOCK, ResourceLocation.parse(clean.trim())));
            }
        }
        BlockInfo[] preview = new BlockInfo[] { BlockInfo.fromBlockState(displayBlock.defaultBlockState()) };
        return new TraceabilityPredicate(
            ms -> {
                BlockState bs = ms.getBlockState();
                if (acceptedBlocks.contains(bs.getBlock())) {
                    return true;
                }
                for (int i = 0; i < acceptedTags.size(); i++) {
                    if (bs.is(acceptedTags.get(i))) {
                        return true;
                    }
                }
                return false;
            },
            () -> preview
        );
    }

    /**
     * Builds a multiblock hatch-pad predicate:
     * displays strictly as the single shell block ({@code displayBlockId}, zero hatches in preview),
     * matches the shell, allowed hatches/variants, and optionally one globally limited block
     * (e.g. {@code cmnh:planting_hatch} with {@code limitedMax = 1}).
     */
    public static TraceabilityPredicate padPredicate(
        String displayBlockId,
        String[] matchBlockIds,
        String[] matchTagIds,
        String limitedBlockId,
        int limitedMax
    ) {
        TraceabilityPredicate base = matchWithDisplay(displayBlockId, matchBlockIds, matchTagIds);
        if (limitedBlockId == null || limitedBlockId.isBlank() || limitedMax <= 0) {
            return base;
        }
        Block displayBlock = requireBlock(displayBlockId);
        Block limitedBlock = requireBlock(limitedBlockId);
        BlockInfo[] preview = new BlockInfo[] { BlockInfo.fromBlockState(displayBlock.defaultBlockState()) };
        TraceabilityPredicate limited = new TraceabilityPredicate(
            ms -> ms.getBlockState().is(limitedBlock),
            () -> preview
        ).setMaxGlobalLimited(limitedMax);
        return base.or(limited);
    }

    /**
     * Applies a global per-multiblock maximum count limit (e.g. {@code max = 1} for {@code cmnh:planting_hatch}).
     */
    public static TraceabilityPredicate limitGlobalMax(TraceabilityPredicate pred, int maxCount) {
        return pred.setMaxGlobalLimited(maxCount);
    }

    /**
     * Matches any {@code #minecraft:leaves} block whose {@code waterlogged} state is {@code true},
     * and previews/auto-builds as persistent waterlogged oak leaves.
     */
    public static TraceabilityPredicate waterloggedLeavesPredicate() {
        BlockState previewState = Blocks.OAK_LEAVES.defaultBlockState()
            .setValue(LeavesBlock.WATERLOGGED, true)
            .setValue(LeavesBlock.PERSISTENT, true);
        BlockInfo[] preview = new BlockInfo[] { BlockInfo.fromBlockState(previewState) };
        return new TraceabilityPredicate(
            ms -> {
                BlockState bs = ms.getBlockState();
                return bs.is(BlockTags.LEAVES)
                    && bs.hasProperty(BlockStateProperties.WATERLOGGED)
                    && Boolean.TRUE.equals(bs.getValue(BlockStateProperties.WATERLOGGED));
            },
            () -> preview
        );
    }
}
