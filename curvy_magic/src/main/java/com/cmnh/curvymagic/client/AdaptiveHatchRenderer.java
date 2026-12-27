package com.cmnh.curvymagic.client;

import com.cmnh.curvymagic.CurvyMagicMod;
import com.cmnh.curvymagic.sideconfig.HatchSideConfigManager;
import com.cmnh.curvymagic.sideconfig.HatchSideConfigManager.SideConfigSnapshot;
import com.lowdragmc.lowdraglib2.client.renderer.IItemRendererProvider;
import com.lowdragmc.lowdraglib2.client.renderer.IRenderer;
import com.lowdragmc.lowdraglib2.client.renderer.impl.IModelRenderer;
import com.lowdragmc.mbd2.api.capability.recipe.IO;
import com.lowdragmc.mbd2.api.machine.IMachine;
import com.lowdragmc.mbd2.api.machine.IMultiController;
import com.lowdragmc.mbd2.common.machine.MBDMachine;
import com.lowdragmc.mbd2.common.machine.MBDPartMachine;
import com.mojang.blaze3d.vertex.PoseStack;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.concurrent.ConcurrentHashMap;
import javax.annotation.Nonnull;
import javax.annotation.Nullable;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.block.model.BakedQuad;
import net.minecraft.client.renderer.texture.TextureAtlasSprite;
import net.minecraft.client.resources.model.BakedModel;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.RandomSource;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.BlockAndTintGetter;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.api.distmarker.OnlyIn;
import net.neoforged.neoforge.client.ChunkRenderTypeSet;
import net.neoforged.neoforge.client.model.data.ModelData;
import net.neoforged.neoforge.common.util.TriState;

/**
 * MMCR-style adaptive camouflage hatch renderer for CMNH MBD2 hatches.
 *
 * <p>When part of a formed multiblock (or placed adjacent to recognizable
 * multiblock structural casing blocks), blends seamlessly into the surrounding
 * casing block texture and renders only a compact transparent cutout port
 * overlay on outward-facing unoccluded horizontal sides. When standalone or
 * rendered as an item in inventory/JEI, falls back to the standalone hatch
 * model.</p>
 */
@OnlyIn(Dist.CLIENT)
public final class AdaptiveHatchRenderer implements IRenderer {
    private static final ResourceLocation CTRL_GREENHOUSE =
        ResourceLocation.fromNamespaceAndPath("cmnh", "starlight_greenhouse");
    private static final ResourceLocation CTRL_MEDIUM_GREENHOUSE =
        ResourceLocation.fromNamespaceAndPath("cmnh", "medium_starlight_greenhouse");
    private static final ResourceLocation CTRL_LARGE_GREENHOUSE =
        ResourceLocation.fromNamespaceAndPath("cmnh", "large_starlight_greenhouse");
    private static final ResourceLocation CTRL_INFUSION =
        ResourceLocation.fromNamespaceAndPath("cmnh", "starlight_infusion_altar");
    private static final ResourceLocation CTRL_AWAKENING =
        ResourceLocation.fromNamespaceAndPath("cmnh", "starlight_awakening_altar");

    private static final ResourceLocation BLK_STEEL_CASING =
        ResourceLocation.fromNamespaceAndPath("modern_industrialization", "steel_machine_casing");
    private static final ResourceLocation BLK_STAINLESS_CASING =
        ResourceLocation.fromNamespaceAndPath("modern_industrialization", "clean_stainless_steel_machine_casing");
    private static final ResourceLocation BLK_TITANIUM_CASING =
        ResourceLocation.fromNamespaceAndPath("modern_industrialization", "solid_titanium_machine_casing");
    private static final ResourceLocation BLK_IRIDIUM_CASING =
        ResourceLocation.fromNamespaceAndPath("modern_industrialization", "plasma_handling_iridium_machine_casing");
    private static final ResourceLocation BLK_SOURCESTONE =
        ResourceLocation.fromNamespaceAndPath("ars_nouveau", "sourcestone");
    private static final ResourceLocation BLK_SOURCESTONE_MOSAIC =
        ResourceLocation.fromNamespaceAndPath("ars_nouveau", "sourcestone_mosaic");
    private static final ResourceLocation BLK_GILDED_BRICKS =
        ResourceLocation.fromNamespaceAndPath("ars_nouveau", "gilded_sourcestone_large_bricks");
    private static final ResourceLocation BLK_GILDED_MOSAIC =
        ResourceLocation.fromNamespaceAndPath("ars_nouveau", "gilded_sourcestone_mosaic");

    private static final Direction[] HORIZONTAL_DIRS = {
        Direction.NORTH, Direction.SOUTH, Direction.WEST, Direction.EAST
    };
    private static final Direction[] VERTICAL_DIRS = {
        Direction.DOWN, Direction.UP
    };

    private static final ResourceLocation MODEL_IO_IN =
        ResourceLocation.fromNamespaceAndPath("cmnh", "block/overlay/io_in_cube");
    private static final ResourceLocation MODEL_IO_OUT =
        ResourceLocation.fromNamespaceAndPath("cmnh", "block/overlay/io_out_cube");
    private static final ResourceLocation MODEL_IO_BOTH =
        ResourceLocation.fromNamespaceAndPath("cmnh", "block/overlay/io_both_cube");

    private static final Map<ResourceLocation, Optional<BlockState>> BLOCK_STATE_CACHE =
        new ConcurrentHashMap<>();
    private static final ChunkRenderTypeSet CUTOUT_SET = ChunkRenderTypeSet.of(RenderType.cutout());

    private final ResourceLocation fallbackModelId;
    private final ResourceLocation overlayModelId;
    private final IModelRenderer fallbackRenderer;
    private final IModelRenderer overlayRenderer;
    private final IModelRenderer ioInRenderer;
    private final IModelRenderer ioOutRenderer;
    private final IModelRenderer ioBothRenderer;

    public AdaptiveHatchRenderer(ResourceLocation fallbackModelId, ResourceLocation overlayModelId) {
        this.fallbackModelId = fallbackModelId;
        this.overlayModelId = overlayModelId;
        this.fallbackRenderer = new IModelRenderer(fallbackModelId);
        this.overlayRenderer = new IModelRenderer(overlayModelId);
        this.ioInRenderer = new IModelRenderer(MODEL_IO_IN);
        this.ioOutRenderer = new IModelRenderer(MODEL_IO_OUT);
        this.ioBothRenderer = new IModelRenderer(MODEL_IO_BOTH);
        registerEvent();
    }

    @Override
    public IRenderer copy() {
        return new AdaptiveHatchRenderer(this.fallbackModelId, this.overlayModelId);
    }

    @Override
    public void clearCache() {
        this.fallbackRenderer.clearCache();
        this.overlayRenderer.clearCache();
        this.ioInRenderer.clearCache();
        this.ioOutRenderer.clearCache();
        this.ioBothRenderer.clearCache();
    }

    @Override
    public void renderItem(
        ItemStack stack,
        ItemDisplayContext transformType,
        boolean leftHand,
        PoseStack poseStack,
        MultiBufferSource buffer,
        int combinedLight,
        int combinedOverlay,
        BakedModel model
    ) {
        IItemRendererProvider.disabled.set(true);
        try {
            this.fallbackRenderer.renderItem(
                stack, transformType, leftHand, poseStack, buffer, combinedLight, combinedOverlay, model
            );
        } finally {
            IItemRendererProvider.disabled.set(false);
        }
    }

    @Override
    public boolean useBlockLight(ItemStack stack) {
        return this.fallbackRenderer.useBlockLight(stack);
    }

    @Override
    public TriState useAO() {
        return TriState.TRUE;
    }

    @Override
    public TriState useAO(BlockState state, ModelData modelData, RenderType renderType) {
        return TriState.TRUE;
    }

    @Override
    public ChunkRenderTypeSet getRenderTypes(
        BlockAndTintGetter level,
        BlockPos pos,
        BlockState state,
        RandomSource rand,
        ModelData modelData
    ) {
        try {
            BlockState camoState = resolveCamouflageState(level, pos);
            if (camoState != null) {
                return CUTOUT_SET;
            }
        } catch (Throwable t) {
            CurvyMagicMod.LOGGER.debug("AdaptiveHatchRenderer getRenderTypes fallback at {}", pos, t);
        }
        return this.fallbackRenderer.getRenderTypes(level, pos, state, rand, modelData);
    }

    @Override
    public List<BakedQuad> renderModel(
        @Nullable BlockAndTintGetter level,
        @Nullable BlockPos pos,
        @Nullable BlockState state,
        @Nullable Direction side,
        RandomSource rand,
        ModelData data,
        @Nullable RenderType renderType
    ) {
        if (level == null || pos == null || state == null) {
            return this.fallbackRenderer.renderModel(level, pos, state, side, rand, data, renderType);
        }
        try {
            BlockState camoState = resolveCamouflageState(level, pos);
            if (camoState == null) {
                return this.fallbackRenderer.renderModel(level, pos, state, side, rand, data, renderType);
            }
            BakedModel camoModel = Minecraft.getInstance().getBlockRenderer().getBlockModel(camoState);
            if (camoModel == null) {
                return this.fallbackRenderer.renderModel(level, pos, state, side, rand, data, renderType);
            }

            // MBDBlockRenderer does not override getRenderTypes and renders machine blocks in RenderType.cutout().
            // Emit both the opaque camouflage base quads (via renderType=null) and the cutout port overlay
            // exclusively in the single cutout (or null) pass so solid casing blocks are never skipped or duplicated.
            if (renderType != null && renderType != RenderType.cutout()) {
                return Collections.emptyList();
            }

            List<BakedQuad> quads = new ArrayList<>();

            // 1. Base camouflage casing quads (pass null RenderType so SOLID-baked casing models emit all faces)
            List<BakedQuad> baseQuads = camoModel.getQuads(camoState, side, rand, ModelData.EMPTY, null);
            if (baseQuads != null && !baseQuads.isEmpty()) {
                quads.addAll(baseQuads);
            }

            // 2. Transparent port overlay + optional Mekanism IO direction corner markers
            if (side != null && !isOccludingNeighbor(level, pos, side)) {
                SideConfigSnapshot sideCfg = HatchSideConfigManager.readConfigFromLevel(level, pos);
                if (sideCfg != null) {
                    Direction front = resolveHorizontalFront(level, pos, state);
                    if (front == null) front = Direction.NORTH;
                    IO sideIO = sideCfg.ioForWorldSide(front, side);
                    // Disabled face (IO.NONE) hides all port markings and blends 100% into surrounding casing.
                    // The single active face (sideIO != IO.NONE) always renders its port overlay (including UP/DOWN).
                    if (sideIO != IO.NONE) {
                        List<BakedQuad> overlayQuads =
                            this.overlayRenderer.renderModel(level, pos, state, side, rand, ModelData.EMPTY, null);
                        if (overlayQuads != null && !overlayQuads.isEmpty()) {
                            quads.addAll(overlayQuads);
                        }
                        boolean customMode = sideCfg.configured() || sideCfg.eject() || sideCfg.pull();
                        if (customMode) {
                            IModelRenderer ioMarker = selectIoMarker(sideIO);
                            if (ioMarker != null) {
                                List<BakedQuad> ioQuads =
                                    ioMarker.renderModel(level, pos, state, side, rand, ModelData.EMPTY, null);
                                if (ioQuads != null && !ioQuads.isEmpty()) {
                                    quads.addAll(ioQuads);
                                }
                            }
                        }
                    }
                } else if (shouldShowOverlayOnSide(level, pos, state, side)) {
                    List<BakedQuad> overlayQuads =
                        this.overlayRenderer.renderModel(level, pos, state, side, rand, ModelData.EMPTY, null);
                    if (overlayQuads != null && !overlayQuads.isEmpty()) {
                        quads.addAll(overlayQuads);
                    }
                }
            }
            return quads;
        } catch (Throwable t) {
            CurvyMagicMod.LOGGER.debug("AdaptiveHatchRenderer renderModel fallback at {}", pos, t);
            return this.fallbackRenderer.renderModel(level, pos, state, side, rand, data, renderType);
        }
    }

    @Override
    @Nonnull
    public TextureAtlasSprite getParticleTexture(
        @Nullable BlockAndTintGetter level,
        @Nullable BlockPos pos,
        ModelData modelData
    ) {
        if (level != null && pos != null) {
            try {
                BlockState camoState = resolveCamouflageState(level, pos);
                if (camoState != null) {
                    BakedModel camoModel = Minecraft.getInstance().getBlockRenderer().getBlockModel(camoState);
                    if (camoModel != null) {
                        return camoModel.getParticleIcon(ModelData.EMPTY);
                    }
                }
            } catch (Throwable ignored) {
                // fall back
            }
        }
        return this.fallbackRenderer.getParticleTexture(level, pos, modelData);
    }

    @Nullable
    private IModelRenderer selectIoMarker(IO io) {
        if (io == IO.IN) return this.ioInRenderer;
        if (io == IO.OUT) return this.ioOutRenderer;
        if (io == IO.BOTH) return this.ioBothRenderer;
        return null;
    }

    @Nullable
    private static BlockState resolveCamouflageState(@Nullable BlockAndTintGetter level, @Nullable BlockPos pos) {
        if (level == null || pos == null) {
            return null;
        }

        // Priority 1: Formed multiblock controller exact block/pattern alignment
        try {
            Optional<IMachine> machineOpt = IMachine.ofMachine(level, pos);
            if (machineOpt.isPresent() && machineOpt.get() instanceof MBDPartMachine part && part.isFormed()) {
                List<IMultiController> controllers = part.getControllers();
                for (IMultiController ctrl : controllers) {
                    if (ctrl instanceof MBDMachine ctrlMachine) {
                        ResourceLocation ctrlId = ctrlMachine.getDefinition().id();
                        BlockState matched = resolveForController(ctrlId, ctrlMachine.getPos(), pos);
                        if (matched != null) {
                            return matched;
                        }
                    }
                }
            }
        } catch (Throwable ignored) {
            // Fall through cleanly to Priority 2 neighbor casing lookup on async meshing thread races
        }

        // Priority 2: Unformed neighbor awareness (MMCR-style automatic casing blending)
        BlockState horizontalCamo = findMajorityCasingNeighbor(level, pos, HORIZONTAL_DIRS);
        if (horizontalCamo != null) {
            return horizontalCamo;
        }
        return findMajorityCasingNeighbor(level, pos, VERTICAL_DIRS);
    }

    @Nullable
    private static BlockState resolveForController(ResourceLocation ctrlId, BlockPos ctrlPos, BlockPos hatchPos) {
        if (CTRL_GREENHOUSE.equals(ctrlId)) {
            return lookupBlockState(BLK_STEEL_CASING);
        }
        if (CTRL_MEDIUM_GREENHOUSE.equals(ctrlId)) {
            return lookupBlockState(BLK_STAINLESS_CASING);
        }
        if (CTRL_LARGE_GREENHOUSE.equals(ctrlId)) {
            return lookupBlockState(BLK_TITANIUM_CASING);
        }
        if (CTRL_INFUSION.equals(ctrlId)) {
            int dx = hatchPos.getX() - ctrlPos.getX();
            int dz = hatchPos.getZ() - ctrlPos.getZ();
            boolean mosaic = (dx == 0 || dz == 0 || Math.abs(dx) == Math.abs(dz));
            return lookupBlockState(mosaic ? BLK_SOURCESTONE_MOSAIC : BLK_SOURCESTONE);
        }
        if (CTRL_AWAKENING.equals(ctrlId)) {
            int dx = hatchPos.getX() - ctrlPos.getX();
            int dz = hatchPos.getZ() - ctrlPos.getZ();
            boolean mosaic = (dx == 0 || dz == 0 || Math.abs(dx) == Math.abs(dz));
            return lookupBlockState(mosaic ? BLK_GILDED_MOSAIC : BLK_GILDED_BRICKS);
        }
        return null;
    }

    @Nullable
    private static BlockState findMajorityCasingNeighbor(BlockAndTintGetter level, BlockPos pos, Direction[] dirs) {
        Map<BlockState, Integer> counts = null;
        BlockState bestState = null;
        int bestCount = 0;

        for (Direction dir : dirs) {
            BlockPos np = pos.relative(dir);
            BlockState ns = level.getBlockState(np);
            if (!isRecognizedCasing(ns)) continue;

            if (counts == null) {
                counts = new HashMap<>(4);
            }
            int next = counts.getOrDefault(ns, 0) + 1;
            counts.put(ns, next);
            if (next > bestCount
                || (next == bestCount && casingTiePriority(ns) > casingTiePriority(bestState))) {
                bestCount = next;
                bestState = ns;
            }
        }
        return bestState;
    }

    private static int casingTiePriority(@Nullable BlockState state) {
        if (state == null || state.isAir()) return 0;
        ResourceLocation id = BuiltInRegistries.BLOCK.getKey(state.getBlock());
        if (BLK_STEEL_CASING.equals(id)
            || BLK_STAINLESS_CASING.equals(id)
            || BLK_TITANIUM_CASING.equals(id)
            || BLK_IRIDIUM_CASING.equals(id)
            || BLK_SOURCESTONE.equals(id)
            || BLK_GILDED_BRICKS.equals(id)) {
            return 2;
        }
        if (BLK_SOURCESTONE_MOSAIC.equals(id) || BLK_GILDED_MOSAIC.equals(id)) {
            return 1;
        }
        return 0;
    }

    private static boolean isRecognizedCasing(@Nullable BlockState state) {
        if (state == null || state.isAir()) return false;
        ResourceLocation id = BuiltInRegistries.BLOCK.getKey(state.getBlock());
        return BLK_STEEL_CASING.equals(id)
            || BLK_STAINLESS_CASING.equals(id)
            || BLK_TITANIUM_CASING.equals(id)
            || BLK_IRIDIUM_CASING.equals(id)
            || BLK_SOURCESTONE.equals(id)
            || BLK_SOURCESTONE_MOSAIC.equals(id)
            || BLK_GILDED_BRICKS.equals(id)
            || BLK_GILDED_MOSAIC.equals(id);
    }

    private static boolean shouldShowOverlayOnSide(
        BlockAndTintGetter level,
        BlockPos pos,
        BlockState state,
        @Nullable Direction side
    ) {
        if (side == null || !side.getAxis().isHorizontal()) {
            return false;
        }
        if (isOccludingNeighbor(level, pos, side)) {
            return false;
        }
        Direction front = resolveHorizontalFront(level, pos, state);
        if (front != null && !isOccludingNeighbor(level, pos, front)) {
            return side == front;
        }
        // If front faces into a solid structural block, show port icon on all exposed outward horizontal faces.
        return true;
    }

    @Nullable
    private static Direction resolveHorizontalFront(BlockAndTintGetter level, BlockPos pos, BlockState state) {
        Optional<IMachine> machineOpt = IMachine.ofMachine(level, pos);
        if (machineOpt.isPresent()) {
            Optional<Direction> facing = machineOpt.get().getFrontFacing();
            if (facing.isPresent() && facing.get().getAxis().isHorizontal()) {
                return facing.get();
            }
        }
        if (state.hasProperty(BlockStateProperties.HORIZONTAL_FACING)) {
            Direction d = state.getValue(BlockStateProperties.HORIZONTAL_FACING);
            if (d.getAxis().isHorizontal()) return d;
        }
        if (state.hasProperty(BlockStateProperties.FACING)) {
            Direction d = state.getValue(BlockStateProperties.FACING);
            if (d.getAxis().isHorizontal()) return d;
        }
        return null;
    }

    private static boolean isOccludingNeighbor(BlockAndTintGetter level, BlockPos pos, Direction side) {
        BlockPos np = pos.relative(side);
        BlockState ns = level.getBlockState(np);
        if (ns.isAir()) return false;
        return ns.isSolidRender(level, np);
    }

    @Nullable
    private static BlockState lookupBlockState(ResourceLocation id) {
        Optional<BlockState> cached = BLOCK_STATE_CACHE.computeIfAbsent(id, key -> {
            Block b = BuiltInRegistries.BLOCK.getOptional(key).orElse(Blocks.AIR);
            return b == Blocks.AIR ? Optional.empty() : Optional.of(b.defaultBlockState());
        });
        return cached.orElse(null);
    }
}
