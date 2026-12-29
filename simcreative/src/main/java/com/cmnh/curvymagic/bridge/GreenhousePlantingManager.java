package com.cmnh.curvymagic.bridge;

import com.cmnh.curvymagic.CurvyMagicMod;
import com.cmnh.curvymagic.sideconfig.HatchSideConfigManager;
import com.lowdragmc.lowdraglib2.gui.sync.bindings.impl.DataBindingBuilder;
import com.lowdragmc.lowdraglib2.gui.sync.bindings.impl.SupplierDataSource;
import com.lowdragmc.lowdraglib2.gui.ui.UI;
import com.lowdragmc.lowdraglib2.gui.ui.elements.ItemSlot;
import com.lowdragmc.lowdraglib2.gui.ui.elements.Label;
import com.lowdragmc.lowdraglib2.gui.ui.style.StyleOrigin;
import com.lowdragmc.mbd2.api.machine.IMultiController;
import com.lowdragmc.mbd2.api.machine.IMultiPart;
import com.lowdragmc.mbd2.api.recipe.MBDRecipe;
import com.lowdragmc.mbd2.api.recipe.MBDRecipeType;
import com.lowdragmc.mbd2.api.recipe.RecipeCondition;
import com.lowdragmc.mbd2.api.recipe.content.Content;
import com.lowdragmc.mbd2.api.registry.MBDRegistries;
import com.lowdragmc.mbd2.common.capability.recipe.FluidRecipeCapability;
import com.lowdragmc.mbd2.common.capability.recipe.ForgeEnergyRecipeCapability;
import com.lowdragmc.mbd2.common.capability.recipe.ItemRecipeCapability;
import com.lowdragmc.mbd2.common.machine.MBDMachine;
import com.lowdragmc.mbd2.common.machine.MBDMultiblockMachine;
import com.lowdragmc.mbd2.common.machine.MBDPartMachine;
import com.lowdragmc.mbd2.common.machine.definition.config.event.MachineTickEvent;
import com.lowdragmc.mbd2.common.machine.definition.config.event.MachineUIEvent;
import com.lowdragmc.mbd2.common.recipe.BlockCondition;
import com.lowdragmc.mbd2.common.trait.ITrait;
import com.lowdragmc.mbd2.common.trait.fluid.FluidTankCapabilityTrait;
import com.lowdragmc.mbd2.common.trait.forgeenergy.ForgeEnergyCapabilityTrait;
import com.lowdragmc.mbd2.common.trait.item.ItemSlotCapabilityTrait;
import com.lowdragmc.mbd2.integration.arsnouveau.ArsSourceRecipeCapability;
import com.lowdragmc.mbd2.integration.arsnouveau.trait.SourceStorageCapabilityTrait;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import javax.annotation.Nullable;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.GlobalPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.Mth;
import net.minecraft.world.Containers;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.crafting.RecipeHolder;
import net.minecraft.world.item.crafting.RecipeManager;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.material.Fluids;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.level.LevelEvent;
import net.neoforged.neoforge.fluids.FluidStack;
import net.neoforged.neoforge.fluids.capability.IFluidHandler;
import net.neoforged.neoforge.items.IItemHandler;
import net.neoforged.neoforge.items.ItemHandlerHelper;

/**
 * Spatial 1:1 per-tile planting hatch &amp; controller-centralized cultivation engine
 * for all three Starlight Greenhouses (Small = 21 tiles, Medium = 37 tiles, Large = 61 tiles).
 *
 * <ul>
 *   <li>Concentric canonical slot layout {@code 0..60} mapped 1:1 to physical farmland tiles
 *       with the bottom of the UI disc facing the greenhouse controller front.</li>
 *   <li>Seed resource costs scale exponentially by {@code 2^seedTier} across Tiers 0–6
 *       ({@code 1×, 2×, 4×, 8×, 16×, 32×, 64×}).</li>
 *   <li>Each individual farmland tile independently evaluates its own {@code tileSoilTier}
 *       (supporting mixed farmland tiers in one greenhouse), computing that tile's own
 *       growth speed increase ({@code Lv.0..6}) AND soil-acceleration resource cost increase.</li>
 *   <li>The greenhouse controller aggregates and deducts total Water, Mana, Source, and FE
 *       usage across all active tiles centrally with fractional carry accumulators, exposing
 *       real-time consumption rates to the controller UI and Jade.</li>
 * </ul>
 */
public final class GreenhousePlantingManager {
    public static final int SMALL_SLOT_COUNT = 21;
    public static final int MEDIUM_SLOT_COUNT = 37;
    public static final int LARGE_SLOT_COUNT = 61;

    public static final String TAG_PLANTING_STATE = "cmnh_plant_cfg";
    public static final String KEY_CUR_TIER = "cur_tier";
    public static final String KEY_LAST_TIER = "last_tier";

    public static final String TAG_TILE_RUNS = "cmnh_gh_tile_runs";
    public static final ResourceLocation RECIPE_TYPE_ID =
        ResourceLocation.fromNamespaceAndPath("cmnh", "starlight_greenhouse");

    public record TileSlot(int index, int gx, int gy, int minGhTier) {}

    public record GreenhouseStatusSnapshot(
        int activeTiles,
        int activeTypes,
        int bestPct,
        int minEff,
        int maxEff,
        int minSoilTier,
        int maxSoilTier,
        int totalParallel,
        long fePerTick,
        double sourcePerSec,
        double manaPerSec,
        double waterMbPerSec,
        ItemStack demoSeed,
        ItemStack demoOutput
    ) {
        public static final GreenhouseStatusSnapshot IDLE = new GreenhouseStatusSnapshot(
            0, 0, 0, -1, -1, 0, 0, 1, 0L, 0.0, 0.0, 0.0, ItemStack.EMPTY, ItemStack.EMPTY
        );
    }

    private record CropRecipeSpec(
        Item seedItem,
        ResourceLocation seedId,
        ItemStack outTemplate,
        int baseOutCount,
        int waterMb,
        int manaCost,
        int sourceCost,
        int baseFePerTick,
        int baseDuration,
        int minSoilTier
    ) {}

    private static final class TileRunState {
        @Nullable Item seedItem;
        int progressTicks;
        boolean waitingOutput;

        void reset() {
            this.seedItem = null;
            this.progressTicks = 0;
            this.waitingOutput = false;
        }
    }

    private static final class ControllerRunContext {
        final TileRunState[] tiles = new TileRunState[LARGE_SLOT_COUNT];
        double waterCarry;
        double manaCarry;
        double sourceCarry;
        double feCarry;

        ControllerRunContext() {
            for (int i = 0; i < LARGE_SLOT_COUNT; i++) {
                this.tiles[i] = new TileRunState();
            }
        }
    }

    private record ShowcaseGroup(CropRecipeSpec spec, int bestProgress, int cycleTicks, int sumParallel) {}

    /** Duration multiplier per efficiency level Lv.0..Lv.6 (60s -> 50s -> 40s -> 30s -> 20s -> 15s -> 10s). */
    private static final double[] EFF_DUR = {
        1.0, 5.0 / 6.0, 2.0 / 3.0, 0.5, 1.0 / 3.0, 0.25, 1.0 / 6.0
    };

    /** Per-cycle Water / Mana / Source cost multiplier as higher-tier soil accelerates the seed (Lv.0..Lv.6). */
    private static final double[] EFF_CYCLE_COST = {
        1.00, 1.00, 1.25, 1.50, 2.00, 2.50, 3.00
    };

    /** Per-tick FE power multiplier as higher-tier soil accelerates the seed (Lv.0..Lv.6). */
    private static final double[] EFF_FE_RATE = {
        1.00, 1.20, 1.80, 2.60, 4.50, 7.00, 12.00
    };

    private static final Map<ResourceLocation, Integer> SOIL_TIERS = Map.of(
        ResourceLocation.fromNamespaceAndPath("minecraft", "farmland"), 0,
        ResourceLocation.fromNamespaceAndPath("mysticalagriculture", "inferium_farmland"), 1,
        ResourceLocation.fromNamespaceAndPath("mysticalagriculture", "prudentium_farmland"), 2,
        ResourceLocation.fromNamespaceAndPath("mysticalagriculture", "tertium_farmland"), 3,
        ResourceLocation.fromNamespaceAndPath("mysticalagriculture", "imperium_farmland"), 4,
        ResourceLocation.fromNamespaceAndPath("mysticalagriculture", "supremium_farmland"), 5,
        ResourceLocation.fromNamespaceAndPath("mysticalagradditions", "insanium_farmland"), 6
    );

    private static final Map<ResourceLocation, Integer> BULB_MULT = Map.of(
        ResourceLocation.fromNamespaceAndPath("minecraft", "copper_bulb"), 1,
        ResourceLocation.fromNamespaceAndPath("minecraft", "exposed_copper_bulb"), 2,
        ResourceLocation.fromNamespaceAndPath("minecraft", "weathered_copper_bulb"), 5,
        ResourceLocation.fromNamespaceAndPath("minecraft", "oxidized_copper_bulb"), 10
    );

    public static final TileSlot[] TILE_SLOTS;
    private static final int[][] GRID_TO_SLOT = new int[9][9];
    private static final int[][] GRID_TO_TIER = new int[9][9];

    static {
        for (int r = 0; r < 9; r++) {
            for (int c = 0; c < 9; c++) {
                GRID_TO_SLOT[r][c] = -1;
                GRID_TO_TIER[r][c] = 0;
            }
        }
        List<TileSlot> slots = new ArrayList<>(LARGE_SLOT_COUNT);
        for (int gy = -2; gy <= 2; gy++) {
            for (int gx = -2; gx <= 2; gx++) {
                if (isInteriorTile(gx, gy, 11)) {
                    addCanonicalSlot(slots, gx, gy, 1);
                }
            }
        }
        for (int gy = -3; gy <= 3; gy++) {
            for (int gx = -3; gx <= 3; gx++) {
                if (isInteriorTile(gx, gy, 19) && !isInteriorTile(gx, gy, 11)) {
                    addCanonicalSlot(slots, gx, gy, 2);
                }
            }
        }
        for (int gy = -4; gy <= 4; gy++) {
            for (int gx = -4; gx <= 4; gx++) {
                if (isInteriorTile(gx, gy, 27) && !isInteriorTile(gx, gy, 19)) {
                    addCanonicalSlot(slots, gx, gy, 3);
                }
            }
        }
        TILE_SLOTS = slots.toArray(new TileSlot[0]);
    }

    private static void addCanonicalSlot(List<TileSlot> list, int gx, int gy, int tier) {
        int idx = list.size();
        list.add(new TileSlot(idx, gx, gy, tier));
        GRID_TO_SLOT[gy + 4][gx + 4] = idx;
        GRID_TO_TIER[gy + 4][gx + 4] = tier;
    }

    private static boolean isInsideDome(int dx, int y, int dz, int threshold) {
        return dx * dx + y * y + dz * dz <= threshold;
    }

    private static boolean isInteriorTile(int dx, int dz, int threshold) {
        if (!isInsideDome(dx, 0, dz, threshold)) return false;
        return isInsideDome(dx + 1, 0, dz, threshold)
            && isInsideDome(dx - 1, 0, dz, threshold)
            && isInsideDome(dx, 1, dz, threshold)
            && isInsideDome(dx, 0, dz + 1, threshold)
            && isInsideDome(dx, 0, dz - 1, threshold);
    }

    public static int slotIndexAt(int gx, int gy) {
        if (gx < -4 || gx > 4 || gy < -4 || gy > 4) return -1;
        return GRID_TO_SLOT[gy + 4][gx + 4];
    }

    public static int minTierAt(int gx, int gy) {
        if (gx < -4 || gx > 4 || gy < -4 || gy > 4) return 0;
        return GRID_TO_TIER[gy + 4][gx + 4];
    }

    @Nullable
    public static TileSlot tileForSlot(int slotIdx) {
        if (slotIdx < 0 || slotIdx >= TILE_SLOTS.length) return null;
        return TILE_SLOTS[slotIdx];
    }

    public static int slotCountForTier(int ghTier) {
        if (ghTier >= 3) return LARGE_SLOT_COUNT;
        if (ghTier == 2) return MEDIUM_SLOT_COUNT;
        if (ghTier == 1) return SMALL_SLOT_COUNT;
        return 0;
    }

    public static int maxRadiusForTier(int ghTier) {
        if (ghTier >= 3) return 4;
        if (ghTier == 2) return 3;
        if (ghTier == 1) return 2;
        return -1;
    }

    private static int ghTierForId(@Nullable ResourceLocation id) {
        if (HatchSideConfigManager.ID_LARGE_GREENHOUSE.equals(id)) return 3;
        if (HatchSideConfigManager.ID_MEDIUM_GREENHOUSE.equals(id)) return 2;
        if (HatchSideConfigManager.ID_GREENHOUSE.equals(id)) return 1;
        return 0;
    }

    private static int domeRadiusForTier(int ghTier) {
        if (ghTier >= 3) return 5;
        if (ghTier == 2) return 4;
        return 3;
    }

    private static int recipeTierGroup(int seedTier) {
        if (seedTier <= 2) return 1;
        if (seedTier <= 4) return 2;
        return 3;
    }

    private static int computeEffLevel(int tileSoilTier, int seedTier) {
        if (tileSoilTier <= 0) return 0;
        int effSeed = Math.max(1, seedTier);
        return Mth.clamp(tileSoilTier - effSeed + 1, 1, 6);
    }

    private static int computeCrossTierParallel(int ghTier, int seedTier) {
        return Math.max(1, ghTier - recipeTierGroup(seedTier) + 1);
    }

    // ── Runtime Recipe Cache & Live Per-Controller State ──

    private static int cachedRecipeManagerHash = 0;
    private static Map<Item, CropRecipeSpec> cachedCropRecipes = Map.of();

    private static final Map<GlobalPos, ControllerRunContext> LIVE_CTX = new HashMap<>();
    private static final Map<GlobalPos, GreenhouseStatusSnapshot> LIVE_STATUS = new HashMap<>();

    private static boolean registered = false;

    private GreenhousePlantingManager() {}

    public static void registerEvents() {
        if (registered) return;
        registered = true;
        NeoForge.EVENT_BUS.addListener(GreenhousePlantingManager::onMachineTick);
        NeoForge.EVENT_BUS.addListener(GreenhousePlantingManager::onMachineUI);
        NeoForge.EVENT_BUS.addListener(GreenhousePlantingManager::onLevelUnload);
        CurvyMagicMod.LOGGER.info("Registered per-tile 2^tier Starlight Greenhouse resource & planting engine.");
    }

    public static GreenhouseStatusSnapshot getStatus(@Nullable MBDMachine machine) {
        if (!(machine instanceof MBDMultiblockMachine mb) || mb.getLevel() == null || !mb.isFormed()) {
            return GreenhouseStatusSnapshot.IDLE;
        }
        GlobalPos gp = GlobalPos.of(mb.getLevel().dimension(), mb.getPos());
        return LIVE_STATUS.getOrDefault(gp, GreenhouseStatusSnapshot.IDLE);
    }

    public static int countPlantedSeeds(@Nullable MBDMachine hatch) {
        if (hatch == null) return 0;
        ITrait trait = hatch.getTraitByName("seed_in");
        if (!(trait instanceof ItemSlotCapabilityTrait itemTrait) || itemTrait.storage == null) return 0;
        int maxSlots = slotCountForTier(resolveDisplayTier(hatch));
        int limit = Math.min(maxSlots, itemTrait.storage.getSlots());
        int count = 0;
        for (int i = 0; i < limit; i++) {
            ItemStack st = itemTrait.storage.getStackInSlot(i);
            if (st != null && !st.isEmpty()) count++;
        }
        return count;
    }

    public static int activeSlotCapacity(@Nullable MBDMachine hatch) {
        if (hatch == null) return 0;
        return slotCountForTier(resolveDisplayTier(hatch));
    }

    private static void onLevelUnload(LevelEvent.Unload event) {
        if (!(event.getLevel() instanceof ServerLevel sl)) return;
        LIVE_CTX.keySet().removeIf(gp -> gp.dimension().equals(sl.dimension()));
        LIVE_STATUS.keySet().removeIf(gp -> gp.dimension().equals(sl.dimension()));
    }

    private static void onMachineTick(MachineTickEvent event) {
        MBDMachine machine = event.machine;
        if (machine == null) return;
        Level level = machine.getLevel();
        if (!(level instanceof ServerLevel sl)) return;

        ResourceLocation defId = machine.getDefinition().id();
        if (HatchSideConfigManager.ID_PLANTING.equals(defId)) {
            if ((sl.getGameTime() & 1L) == 0L) {
                tickPlantingHatch(sl, machine);
            }
            return;
        }

        if (machine instanceof MBDMultiblockMachine mb && HatchSideConfigManager.isGreenhouseControllerId(defId)) {
            if ((sl.getGameTime() & 1L) == 0L) {
                tickGreenhouseController(sl, mb, defId);
            }
        }
    }

    // ── Planting Hatch Dynamic Tier Detection, Slot Guard & UI Binding ──

    public static int detectFormedGreenhouseTier(MBDMachine hatch) {
        if (!(hatch instanceof MBDPartMachine part) || !part.isFormed()) return 0;
        int best = 0;
        for (IMultiController ctrl : part.getControllers()) {
            if (ctrl instanceof MBDMultiblockMachine mb && mb.isFormed()) {
                int t = ghTierForId(mb.getDefinition().id());
                if (t > best) best = t;
            }
        }
        return best;
    }

    public static int resolveDisplayTier(MBDMachine hatch) {
        int live = detectFormedGreenhouseTier(hatch);
        if (live > 0) return live;
        CompoundTag custom = hatch.getCustomData();
        if (custom != null && custom.contains(TAG_PLANTING_STATE, Tag.TAG_COMPOUND)) {
            CompoundTag cfg = custom.getCompound(TAG_PLANTING_STATE);
            int cur = cfg.getInt(KEY_CUR_TIER);
            if (cur > 0) return cur;
            int last = cfg.getInt(KEY_LAST_TIER);
            if (last > 0) return last;
        }
        return 0;
    }

    public static boolean isCurrentlyFormedWithGreenhouse(MBDMachine hatch) {
        if (detectFormedGreenhouseTier(hatch) > 0) return true;
        CompoundTag custom = hatch.getCustomData();
        if (custom != null && custom.contains(TAG_PLANTING_STATE, Tag.TAG_COMPOUND)) {
            return custom.getCompound(TAG_PLANTING_STATE).getInt(KEY_CUR_TIER) > 0;
        }
        return false;
    }

    private static void tickPlantingHatch(ServerLevel sl, MBDMachine hatch) {
        int curTier = detectFormedGreenhouseTier(hatch);
        CompoundTag custom = hatch.getCustomData();
        CompoundTag prev = (custom != null && custom.contains(TAG_PLANTING_STATE, Tag.TAG_COMPOUND))
            ? custom.getCompound(TAG_PLANTING_STATE)
            : null;
        int prevCur = prev != null ? prev.getInt(KEY_CUR_TIER) : -1;
        int prevLast = prev != null ? prev.getInt(KEY_LAST_TIER) : 0;
        int nextLast = curTier > 0 ? curTier : prevLast;

        if (curTier != prevCur || nextLast != prevLast) {
            CompoundTag cfg = new CompoundTag();
            cfg.putInt(KEY_CUR_TIER, curTier);
            cfg.putInt(KEY_LAST_TIER, nextLast);
            CompoundTag copy = custom == null ? new CompoundTag() : custom.copy();
            copy.put(TAG_PLANTING_STATE, cfg);
            hatch.setCustomData(copy);
            hatch.markDirty();
        }

        int allowedSlots = slotCountForTier(curTier > 0 ? curTier : nextLast);
        ITrait trait = hatch.getTraitByName("seed_in");
        if (trait instanceof ItemSlotCapabilityTrait itemTrait && itemTrait.storage != null) {
            int total = itemTrait.storage.getSlots();
            boolean changed = false;
            for (int i = allowedSlots; i < total; i++) {
                ItemStack excess = itemTrait.storage.getStackInSlot(i);
                if (excess != null && !excess.isEmpty()) {
                    ItemStack extracted = itemTrait.storage.extractItem(i, excess.getCount(), false);
                    if (!extracted.isEmpty()) {
                        returnOrDropExcessSeed(sl, hatch.getPos(), extracted);
                        changed = true;
                    }
                }
            }
            if (changed) {
                itemTrait.onContentsChanged();
                hatch.markDirty();
            }
        }
    }

    private static void returnOrDropExcessSeed(ServerLevel sl, BlockPos pos, ItemStack stack) {
        ServerPlayer nearest = null;
        double bestDist = 64.0;
        for (ServerPlayer sp : sl.players()) {
            double d = sp.distanceToSqr(pos.getX() + 0.5, pos.getY() + 0.5, pos.getZ() + 0.5);
            if (d <= bestDist) {
                bestDist = d;
                nearest = sp;
            }
        }
        if (nearest != null) {
            ItemHandlerHelper.giveItemToPlayer(nearest, stack);
        } else {
            Containers.dropItemStack(sl, pos.getX() + 0.5, pos.getY() + 1.0, pos.getZ() + 0.5, stack);
        }
    }

    private static void onMachineUI(MachineUIEvent event) {
        MBDMachine machine = event.machine;
        UI ui = event.ui;
        if (machine == null || ui == null) return;
        if (!HatchSideConfigManager.ID_PLANTING.equals(machine.getDefinition().id())) return;

        final int[] stateRef = new int[] {
            isCurrentlyFormedWithGreenhouse(machine) ? 1 : 0,
            resolveDisplayTier(machine)
        };
        applyPlantingDiscLayout(ui, stateRef[0] == 1, stateRef[1]);

        ui.selectId("planting_hatch_ui_hint", Label.class).forEach(hintLbl -> {
            var packedSync = DataBindingBuilder.intValS2C(() -> {
                int formedBit = detectFormedGreenhouseTier(machine) > 0 ? 1 : 0;
                int dispTier = resolveDisplayTier(machine);
                return (formedBit << 4) | (dispTier & 0xF);
            }).remoteSetter(packed -> {
                int f = (packed >>> 4) & 1;
                int t = packed & 0xF;
                if (f != stateRef[0] || t != stateRef[1]) {
                    stateRef[0] = f;
                    stateRef[1] = t;
                    applyPlantingDiscLayout(ui, f == 1, t);
                }
            }).build();
            hintLbl.addSyncValue(packedSync.getSyncValue());
            hintLbl.bindDataSource(SupplierDataSource.of(() ->
                Component.literal(formatPlantingHint(stateRef[0] == 1, stateRef[1]))
            ));
        });
    }

    private static void applyPlantingDiscLayout(UI ui, boolean formed, int dispTier) {
        int maxR = maxRadiusForTier(dispTier);
        ui.selectId("planting_unformed_box").forEach(box ->
            box.lss("display", dispTier <= 0 ? "flex" : "none", StyleOrigin.INLINE)
        );
        ui.selectId("planting_disc_panel").forEach(panel ->
            panel.lss("display", dispTier > 0 ? "flex" : "none", StyleOrigin.INLINE)
        );
        for (int gy = -4; gy <= 4; gy++) {
            boolean rowVis = dispTier > 0 && Math.abs(gy) <= maxR;
            ui.selectId("planting_row_" + (gy + 4)).forEach(row ->
                row.lss("display", rowVis ? "flex" : "none", StyleOrigin.INLINE)
            );
        }
        for (TileSlot ts : TILE_SLOTS) {
            boolean slotVis = dispTier > 0 && ts.minGhTier() <= dispTier;
            ui.selectId("seed_in_" + ts.index(), ItemSlot.class).forEach(slot -> {
                slot.lss("display", slotVis ? "flex" : "none", StyleOrigin.INLINE);
                slot.setActive(slotVis);
            });
        }
    }

    private static String formatPlantingHint(boolean formed, int dispTier) {
        if (dispTier <= 0) {
            return "§e装入星穹温室成型后自动展开槽位";
        }
        String tierLabel = switch (dispTier) {
            case 1 -> "§a小型 21 格";
            case 2 -> "§b中型 37 格";
            default -> "§d大型 61 格";
        };
        if (!formed) {
            return tierLabel + " §7· §e温室未成型";
        }
        return tierLabel + " §7· ▼ 下方对应主控正面";
    }

    // ── Controller-Centralized Per-Tile Cultivation & Resource Engine ──

    private static Map<Item, CropRecipeSpec> getOrBuildCropRecipes(ServerLevel sl) {
        RecipeManager rm = sl.getRecipeManager();
        int idHash = System.identityHashCode(rm);
        if (idHash == cachedRecipeManagerHash && !cachedCropRecipes.isEmpty()) {
            return cachedCropRecipes;
        }
        MBDRecipeType rt = MBDRegistries.RECIPE_TYPES.get(RECIPE_TYPE_ID);
        if (rt == null) return Map.of();

        Map<Item, CropRecipeSpec> map = new HashMap<>();
        List<RecipeHolder<MBDRecipe>> holders = rm.getAllRecipesFor(rt);
        for (RecipeHolder<MBDRecipe> holder : holders) {
            MBDRecipe rec = holder.value();
            if (rec == null) continue;
            CropRecipeSpec spec = parseCropRecipe(rec);
            if (spec != null) {
                map.put(spec.seedItem(), spec);
            }
        }
        cachedRecipeManagerHash = idHash;
        cachedCropRecipes = map;
        return map;
    }

    @Nullable
    private static CropRecipeSpec parseCropRecipe(MBDRecipe rec) {
        try {
            var inItems = rec.inputs.get(ItemRecipeCapability.CAP);
            if (inItems == null || inItems.isEmpty()) return null;
            var seedIng = ItemRecipeCapability.CAP.of(inItems.get(0).content);
            if (seedIng == null) return null;
            ItemStack[] seedStacks = seedIng.getItems();
            if (seedStacks == null || seedStacks.length == 0 || seedStacks[0].isEmpty()) return null;
            Item seedItem = seedStacks[0].getItem();
            if (seedItem == Items.AIR) return null;
            ResourceLocation seedId = BuiltInRegistries.ITEM.getKey(seedItem);

            var outItems = rec.outputs.get(ItemRecipeCapability.CAP);
            if (outItems == null || outItems.isEmpty()) return null;
            var outIng = ItemRecipeCapability.CAP.of(outItems.get(0).content);
            if (outIng == null) return null;
            ItemStack[] outStacks = outIng.getItems();
            if (outStacks == null || outStacks.length == 0 || outStacks[0].isEmpty()) return null;
            ItemStack outTemplate = outStacks[0].copy();
            int baseOutCount = Math.max(1, outIng.count());
            outTemplate.setCount(1);

            int waterMb = 0;
            int manaCost = 0;
            var fluidList = rec.inputs.get(FluidRecipeCapability.CAP);
            if (fluidList != null) {
                for (Content c : fluidList) {
                    var fIng = FluidRecipeCapability.CAP.of(c.content);
                    if (fIng == null) continue;
                    FluidStack[] fStacks = fIng.getFluids();
                    if (fStacks == null || fStacks.length == 0) continue;
                    if (fStacks[0].getFluid() == Fluids.WATER) {
                        waterMb += Math.max(0, fIng.amount());
                    } else if (CurvyMagicMod.isManaFluid(fStacks[0])) {
                        manaCost += Math.max(0, fIng.amount());
                    }
                }
            }

            int sourceCost = 0;
            var srcList = rec.inputs.get(ArsSourceRecipeCapability.CAP);
            if (srcList != null) {
                for (Content c : srcList) {
                    Integer v = ArsSourceRecipeCapability.CAP.of(c.content);
                    if (v != null) sourceCost += Math.max(0, v);
                }
            }

            int fePerTick = 0;
            var feList = rec.inputs.get(ForgeEnergyRecipeCapability.CAP);
            if (feList != null) {
                for (Content c : feList) {
                    Integer v = ForgeEnergyRecipeCapability.CAP.of(c.content);
                    if (v != null) fePerTick += Math.max(0, v);
                }
            }

            int minSoilTier = 0;
            int bestMin = 99;
            if (rec.conditions != null) {
                for (RecipeCondition cond : rec.conditions) {
                    if (cond instanceof BlockCondition bc && bc.getMaxCount() > 0 && bc.getBlocks() != null) {
                        for (Block b : bc.getBlocks()) {
                            Integer t = SOIL_TIERS.get(BuiltInRegistries.BLOCK.getKey(b));
                            if (t != null && t < bestMin) {
                                bestMin = t;
                            }
                        }
                    }
                }
            }
            if (bestMin >= 0 && bestMin <= 6) {
                minSoilTier = bestMin;
            }

            int dur = Math.max(20, rec.duration > 0 ? rec.duration : 1200);
            return new CropRecipeSpec(
                seedItem, seedId, outTemplate, baseOutCount,
                waterMb, manaCost, sourceCost, fePerTick, dur, minSoilTier
            );
        } catch (Throwable ignored) {
            return null;
        }
    }

    private static void tickGreenhouseController(ServerLevel sl, MBDMultiblockMachine mb, ResourceLocation defId) {
        GlobalPos gp = GlobalPos.of(sl.dimension(), mb.getPos());
        int ghTier = ghTierForId(defId);
        int radius = domeRadiusForTier(ghTier);
        Direction front = HatchSideConfigManager.resolveFront(mb);
        BlockPos baseCenter = mb.getPos().relative(front.getOpposite(), radius).below(1);

        BlockPos bulbPos = baseCenter.above(radius);
        if (!sl.isLoaded(bulbPos)) return;
        BlockState bulbState = sl.getBlockState(bulbPos);
        Integer bulbDurMult = BULB_MULT.get(BuiltInRegistries.BLOCK.getKey(bulbState.getBlock()));
        if (bulbDurMult == null) {
            if (mb.isFormed()) {
                mb.onStructureInvalid(false);
            }
            setBulbLit(sl, bulbPos, bulbState, false);
            setControllerWorkingState(mb, false);
            LIVE_STATUS.put(gp, GreenhouseStatusSnapshot.IDLE);
            GreenhouseVisualSync.syncTileVisuals(mb, false, List.of());
            return;
        }

        if (!mb.isFormed()) {
            setBulbLit(sl, bulbPos, bulbState, false);
            LIVE_STATUS.put(gp, GreenhouseStatusSnapshot.IDLE);
            GreenhouseVisualSync.syncTileVisuals(mb, false, List.of());
            return;
        }

        // Read every individual interior farmland tile's tier (0..6)
        int tileCount = slotCountForTier(ghTier);
        int[] tileSoilTiers = new int[tileCount];
        int minBedSoil = 99;
        int maxBedSoil = -1;
        Direction right = front.getCounterClockWise();
        for (int s = 0; s < tileCount; s++) {
            TileSlot ts = TILE_SLOTS[s];
            BlockPos p = baseCenter.relative(right, ts.gx()).relative(front, ts.gy());
            if (!sl.isLoaded(p)) return;
            Integer t = SOIL_TIERS.get(BuiltInRegistries.BLOCK.getKey(sl.getBlockState(p).getBlock()));
            if (t == null) {
                // Non-farmland block inside bed
                setBulbLit(sl, bulbPos, bulbState, false);
                setControllerWorkingState(mb, false);
                LIVE_STATUS.put(gp, GreenhouseStatusSnapshot.IDLE);
                GreenhouseVisualSync.syncTileVisuals(mb, false, List.of());
                return;
            }
            tileSoilTiers[s] = t;
            if (t < minBedSoil) minBedSoil = t;
            if (t > maxBedSoil) maxBedSoil = t;
        }
        if (minBedSoil == 99) {
            minBedSoil = 0;
            maxBedSoil = 0;
        }

        MBDMachine plantingHatch = null;
        List<IFluidHandler> waterTanks = new ArrayList<>();
        List<IFluidHandler> manaTanks = new ArrayList<>();
        List<SourceStorageCapabilityTrait> sourceTraits = new ArrayList<>();
        List<ForgeEnergyCapabilityTrait> energyTraits = new ArrayList<>();
        List<IItemHandler> outputBuses = new ArrayList<>();

        for (IMultiPart part : mb.getParts()) {
            if (!(part instanceof MBDMachine pm)) continue;
            ResourceLocation pid = pm.getDefinition().id();
            if (HatchSideConfigManager.ID_PLANTING.equals(pid)) {
                if (plantingHatch == null) plantingHatch = pm;
                continue;
            }
            ITrait ft = pm.getTraitByName("fluid_in");
            if (ft instanceof FluidTankCapabilityTrait fTrait && fTrait.storages != null && fTrait.storages.length > 0) {
                waterTanks.add(fTrait.storages[0]);
            }
            ITrait mt = pm.getTraitByName("mana_in");
            if (mt instanceof FluidTankCapabilityTrait mTrait && mTrait.storages != null && mTrait.storages.length > 0) {
                manaTanks.add(mTrait.storages[0]);
            }
            ITrait st = pm.getTraitByName("source_in");
            if (st instanceof SourceStorageCapabilityTrait sTrait && sTrait.storage != null) {
                sourceTraits.add(sTrait);
            }
            ITrait et = pm.getTraitByName("energy_in");
            if (et instanceof ForgeEnergyCapabilityTrait eTrait && eTrait.storage != null) {
                energyTraits.add(eTrait);
            }
            ITrait ot = pm.getTraitByName("item_out");
            if (ot instanceof ItemSlotCapabilityTrait oTrait && oTrait.storage != null) {
                outputBuses.add(oTrait.storage);
            }
        }

        GreenhouseStatusSnapshot idleWithSoil = new GreenhouseStatusSnapshot(
            0, 0, 0, -1, -1, minBedSoil, maxBedSoil, 1, 0L, 0.0, 0.0, 0.0, ItemStack.EMPTY, ItemStack.EMPTY
        );

        if (plantingHatch == null) {
            setBulbLit(sl, bulbPos, bulbState, false);
            setControllerWorkingState(mb, false);
            LIVE_STATUS.put(gp, idleWithSoil);
            GreenhouseVisualSync.syncTileVisuals(mb, false, List.of());
            return;
        }

        ITrait seedTraitRaw = plantingHatch.getTraitByName("seed_in");
        if (!(seedTraitRaw instanceof ItemSlotCapabilityTrait seedTrait) || seedTrait.storage == null) {
            setBulbLit(sl, bulbPos, bulbState, false);
            setControllerWorkingState(mb, false);
            LIVE_STATUS.put(gp, idleWithSoil);
            GreenhouseVisualSync.syncTileVisuals(mb, false, List.of());
            return;
        }

        Map<Item, CropRecipeSpec> recipeMap = getOrBuildCropRecipes(sl);
        ControllerRunContext ctx = getOrLoadRunContext(gp, mb);
        int activeSlots = Math.min(tileCount, seedTrait.storage.getSlots());
        for (int rem = activeSlots; rem < LARGE_SLOT_COUNT; rem++) {
            ctx.tiles[rem].reset();
        }

        long availWater = totalFluid(waterTanks, true);
        long availMana = totalFluid(manaTanks, false);
        long availSource = totalSource(sourceTraits);
        long availFe = totalEnergy(energyTraits);

        long totalWaterToDrain = 0L;
        long totalManaToDrain = 0L;
        long totalSourceToDrain = 0L;
        long totalFeToDrain = 0L;

        double sumFePerTick = 0.0;
        double sumSourcePerSec = 0.0;
        double sumManaPerSec = 0.0;
        double sumWaterPerSec = 0.0;

        boolean anyActivelyGrowing = false;
        int activeTilesCount = 0;
        int minEff = 99;
        int maxEff = -1;
        int totalParallel = 0;

        List<GreenhouseVisualSync.TileVisualEntry> tileVisuals = new ArrayList<>();
        Map<ResourceLocation, ShowcaseGroup> showcaseBySeed = new LinkedHashMap<>();

        // Evaluate each planted farmland tile independently (per-tile soil speed & resource cost)
        for (int s = 0; s < activeSlots; s++) {
            TileRunState tr = ctx.tiles[s];
            ItemStack stk = seedTrait.storage.getStackInSlot(s);
            if (stk == null || stk.isEmpty()) {
                tr.reset();
                continue;
            }
            Item item = stk.getItem();
            if (tr.seedItem != item) {
                tr.reset();
                tr.seedItem = item;
            }

            CropRecipeSpec spec = recipeMap.get(item);
            if (spec == null) continue;
            // Check greenhouse tier unlock (Small: T0-2, Medium: T0-4, Large: T0-6)
            if (recipeTierGroup(spec.minSoilTier()) > ghTier) continue;
            // Check THIS specific tile's farmland tier against THIS slot's seed tier
            int tileSoil = tileSoilTiers[s];
            if (tileSoil < spec.minSoilTier()) continue;

            int effLevel = computeEffLevel(tileSoil, spec.minSoilTier());
            int crossPar = computeCrossTierParallel(ghTier, spec.minSoilTier());
            int cycleTicks = Math.max(4, (int) Math.round(spec.baseDuration() * EFF_DUR[effLevel] * bulbDurMult));
            int outCount = spec.baseOutCount() * crossPar;

            double tileCycleWater = spec.waterMb() * EFF_CYCLE_COST[effLevel] * crossPar;
            double tileCycleMana = spec.manaCost() * EFF_CYCLE_COST[effLevel] * crossPar;
            double tileCycleSource = spec.sourceCost() * EFF_CYCLE_COST[effLevel] * crossPar;
            double tileFePerTick = spec.baseFePerTick() * EFF_FE_RATE[effLevel] * crossPar;

            if (tr.waitingOutput) {
                if (!outputBuses.isEmpty() && tryInsertAllOutputs(outputBuses, spec.outTemplate(), outCount)) {
                    tr.progressTicks = 0;
                    tr.waitingOutput = false;
                }
            }

            boolean tileActiveThisStep = false;
            if (!tr.waitingOutput) {
                if (outputBuses.isEmpty()
                    || (tr.progressTicks == 0 && !canInsertOutputs(outputBuses, spec.outTemplate(), outCount))) {
                    // Clogged output bus: hold before starting
                    tileActiveThisStep = false;
                } else {
                    double stepFrac = 2.0 / cycleTicks;
                    double dWater = tileCycleWater * stepFrac;
                    double dMana = tileCycleMana * stepFrac;
                    double dSource = tileCycleSource * stepFrac;
                    double dFe = tileFePerTick * 2.0;

                    long reqWater = (long) Math.floor(ctx.waterCarry + dWater);
                    long reqMana = (long) Math.floor(ctx.manaCarry + dMana);
                    long reqSource = (long) Math.floor(ctx.sourceCarry + dSource);
                    long reqFe = (long) Math.floor(ctx.feCarry + dFe);

                    boolean canAfford = availWater >= reqWater
                        && availMana >= reqMana
                        && availSource >= reqSource
                        && availFe >= reqFe
                        && (dWater <= 0.0 || availWater > 0L)
                        && (dMana <= 0.0 || availMana > 0L)
                        && (dSource <= 0.0 || availSource > 0L)
                        && (dFe <= 0.0 || availFe > 0L);

                    if (canAfford) {
                        ctx.waterCarry = (ctx.waterCarry + dWater) - reqWater;
                        ctx.manaCarry = (ctx.manaCarry + dMana) - reqMana;
                        ctx.sourceCarry = (ctx.sourceCarry + dSource) - reqSource;
                        ctx.feCarry = (ctx.feCarry + dFe) - reqFe;

                        availWater -= reqWater;
                        availMana -= reqMana;
                        availSource -= reqSource;
                        availFe -= reqFe;

                        totalWaterToDrain += reqWater;
                        totalManaToDrain += reqMana;
                        totalSourceToDrain += reqSource;
                        totalFeToDrain += reqFe;

                        tr.progressTicks += 2;
                        anyActivelyGrowing = true;
                        tileActiveThisStep = true;

                        sumFePerTick += tileFePerTick;
                        sumWaterPerSec += (tileCycleWater / cycleTicks) * 20.0;
                        sumManaPerSec += (tileCycleMana / cycleTicks) * 20.0;
                        sumSourcePerSec += (tileCycleSource / cycleTicks) * 20.0;

                        if (tr.progressTicks >= cycleTicks) {
                            if (tryInsertAllOutputs(outputBuses, spec.outTemplate(), outCount)) {
                                tr.progressTicks = 0;
                            } else {
                                tr.progressTicks = cycleTicks;
                                tr.waitingOutput = true;
                            }
                        }
                    }
                }
            }

            if (tileActiveThisStep || tr.progressTicks > 0 || tr.waitingOutput) {
                activeTilesCount++;
                totalParallel += crossPar;
                if (effLevel < minEff) minEff = effLevel;
                if (effLevel > maxEff) maxEff = effLevel;

                int clampedProg = Math.min(tr.progressTicks, cycleTicks);
                int permille = Mth.clamp(Math.round((clampedProg * 1000.0f) / cycleTicks), 0, 1000);
                tileVisuals.add(new GreenhouseVisualSync.TileVisualEntry(s, spec.seedId().toString(), permille, cycleTicks));

                ShowcaseGroup prev = showcaseBySeed.get(spec.seedId());
                if (prev == null) {
                    showcaseBySeed.put(spec.seedId(), new ShowcaseGroup(spec, clampedProg, cycleTicks, crossPar));
                } else {
                    boolean higherPct = (clampedProg * (long) prev.cycleTicks()) > (prev.bestProgress() * (long) cycleTicks);
                    showcaseBySeed.put(spec.seedId(), new ShowcaseGroup(
                        spec,
                        higherPct ? clampedProg : prev.bestProgress(),
                        higherPct ? cycleTicks : prev.cycleTicks(),
                        prev.sumParallel() + crossPar
                    ));
                }
            }
        }

        // Controller centrally deducts total pooled resource consumption across attached hatches
        if (totalWaterToDrain > 0L) drainWater(waterTanks, totalWaterToDrain);
        if (totalManaToDrain > 0L) drainMana(manaTanks, totalManaToDrain);
        if (totalSourceToDrain > 0L) drainSource(sourceTraits, totalSourceToDrain);
        if (totalFeToDrain > 0L) drainEnergy(energyTraits, totalFeToDrain);

        setBulbLit(sl, bulbPos, bulbState, anyActivelyGrowing);
        setControllerWorkingState(mb, anyActivelyGrowing);

        if (showcaseBySeed.isEmpty()) {
            LIVE_STATUS.put(gp, idleWithSoil);
        } else {
            List<ShowcaseGroup> groups = new ArrayList<>(showcaseBySeed.values());
            int showIdx = (int) ((sl.getGameTime() / 50L) % groups.size());
            ShowcaseGroup show = groups.get(showIdx);
            int pct = Mth.clamp(Math.round((show.bestProgress() * 100.0f) / Math.max(1, show.cycleTicks())), 0, 100);
            ItemStack demoIn = new ItemStack(show.spec().seedItem(), 1);
            ItemStack demoOut = show.spec().outTemplate().copy();
            demoOut.setCount(Mth.clamp(show.spec().baseOutCount() * show.sumParallel(), 1, 99));

            LIVE_STATUS.put(gp, new GreenhouseStatusSnapshot(
                activeTilesCount,
                groups.size(),
                pct,
                minEff == 99 ? 0 : minEff,
                maxEff,
                minBedSoil,
                maxBedSoil,
                Math.max(1, totalParallel),
                Math.round(sumFePerTick),
                sumSourcePerSec,
                sumManaPerSec,
                sumWaterPerSec,
                demoIn,
                demoOut
            ));
        }

        GreenhouseVisualSync.syncTileVisuals(mb, anyActivelyGrowing && !tileVisuals.isEmpty(), tileVisuals);
        if ((sl.getGameTime() % 40L) == 0L) {
            saveRunContext(mb, ctx, activeSlots);
        }
    }

    private static void setBulbLit(ServerLevel sl, BlockPos pos, BlockState state, boolean shouldLit) {
        if (!state.hasProperty(BlockStateProperties.LIT)) return;
        if (state.getValue(BlockStateProperties.LIT) != shouldLit) {
            sl.setBlock(pos, state.setValue(BlockStateProperties.LIT, shouldLit), 3);
        }
    }

    private static void setControllerWorkingState(MBDMultiblockMachine mb, boolean working) {
        String target = working ? "working" : (mb.isFormed() ? "formed" : "base");
        if (mb.getMachineState() == null || !target.equals(mb.getMachineState().name())) {
            mb.setMachineState(target);
        }
    }

    // ── Multi-Hatch Resource & Output Helpers ──

    private static long totalFluid(List<IFluidHandler> tanks, boolean water) {
        long sum = 0L;
        for (IFluidHandler h : tanks) {
            if (h.getTanks() <= 0) continue;
            FluidStack fs = h.getFluidInTank(0);
            if (fs.isEmpty()) continue;
            if (water ? fs.getFluid() == Fluids.WATER : CurvyMagicMod.isManaFluid(fs)) {
                sum += Math.max(0, fs.getAmount());
            }
        }
        return sum;
    }

    private static void drainWater(List<IFluidHandler> tanks, long amount) {
        long rem = amount;
        for (IFluidHandler h : tanks) {
            if (rem <= 0) break;
            int step = (int) Math.min(Integer.MAX_VALUE, rem);
            FluidStack drained = h.drain(new FluidStack(Fluids.WATER, step), IFluidHandler.FluidAction.EXECUTE);
            rem -= drained.getAmount();
        }
    }

    private static void drainMana(List<IFluidHandler> tanks, long amount) {
        long rem = amount;
        for (IFluidHandler h : tanks) {
            if (rem <= 0) break;
            int step = (int) Math.min(Integer.MAX_VALUE, rem);
            FluidStack drained = h.drain(CurvyMagicMod.manaStack(step), IFluidHandler.FluidAction.EXECUTE);
            rem -= drained.getAmount();
        }
    }

    private static long totalSource(List<SourceStorageCapabilityTrait> traits) {
        long sum = 0L;
        for (SourceStorageCapabilityTrait t : traits) {
            sum += Math.max(0, t.storage.getSource());
        }
        return sum;
    }

    private static void drainSource(List<SourceStorageCapabilityTrait> traits, long amount) {
        long rem = amount;
        for (SourceStorageCapabilityTrait t : traits) {
            if (rem <= 0) break;
            int cur = Math.max(0, t.storage.getSource());
            if (cur <= 0) continue;
            int take = (int) Math.min(cur, rem);
            int extracted = t.storage.extractSource(take, false);
            if (extracted > 0) {
                t.getMachine().markDirty();
                rem -= extracted;
            } else {
                t.storage.setSource(cur - take);
                t.getMachine().markDirty();
                rem -= take;
            }
        }
    }

    private static long totalEnergy(List<ForgeEnergyCapabilityTrait> traits) {
        long sum = 0L;
        for (ForgeEnergyCapabilityTrait t : traits) {
            sum += Math.max(0, t.storage.getEnergyStored());
        }
        return sum;
    }

    private static void drainEnergy(List<ForgeEnergyCapabilityTrait> traits, long amount) {
        long rem = amount;
        for (ForgeEnergyCapabilityTrait t : traits) {
            if (rem <= 0) break;
            int step = (int) Math.min(Integer.MAX_VALUE, rem);
            int extracted = t.storage.extractEnergy(step, false);
            if (extracted > 0) {
                t.getMachine().markDirty();
                rem -= extracted;
            }
        }
    }

    private static boolean canInsertOutputs(List<IItemHandler> buses, ItemStack template, int totalCount) {
        int rem = totalCount;
        int maxStack = Math.max(1, template.getMaxStackSize());
        for (IItemHandler bus : buses) {
            for (int s = 0; s < bus.getSlots() && rem > 0; s++) {
                ItemStack cur = bus.getStackInSlot(s);
                int limit = Math.min(maxStack, bus.getSlotLimit(s));
                if (cur.isEmpty()) {
                    rem -= limit;
                } else if (ItemStack.isSameItemSameComponents(cur, template) && cur.getCount() < limit) {
                    rem -= (limit - cur.getCount());
                }
            }
            if (rem <= 0) return true;
        }
        return rem <= 0;
    }

    private static boolean tryInsertAllOutputs(List<IItemHandler> buses, ItemStack template, int totalCount) {
        if (!canInsertOutputs(buses, template, totalCount)) return false;
        int rem = totalCount;
        int maxStack = Math.max(1, template.getMaxStackSize());
        while (rem > 0) {
            int batch = Math.min(rem, maxStack);
            ItemStack toInsert = template.copyWithCount(batch);
            for (IItemHandler bus : buses) {
                toInsert = ItemHandlerHelper.insertItemStacked(bus, toInsert, false);
                if (toInsert.isEmpty()) break;
            }
            if (!toInsert.isEmpty()) break;
            rem -= batch;
        }
        return true;
    }

    // ── NBT Persistence for Per-Tile Progress ──

    private static ControllerRunContext getOrLoadRunContext(GlobalPos gp, MBDMultiblockMachine mb) {
        ControllerRunContext existing = LIVE_CTX.get(gp);
        if (existing != null) return existing;

        ControllerRunContext ctx = new ControllerRunContext();
        CompoundTag custom = mb.getCustomData();
        if (custom != null && custom.contains(TAG_TILE_RUNS, Tag.TAG_LIST)) {
            ListTag list = custom.getList(TAG_TILE_RUNS, Tag.TAG_COMPOUND);
            for (int i = 0; i < list.size(); i++) {
                CompoundTag e = list.getCompound(i);
                int slot = e.getInt("s");
                if (slot < 0 || slot >= LARGE_SLOT_COUNT) continue;
                ResourceLocation id = ResourceLocation.tryParse(e.getString("id"));
                if (id == null) continue;
                Item item = BuiltInRegistries.ITEM.get(id);
                if (item == Items.AIR) continue;
                ctx.tiles[slot].seedItem = item;
                ctx.tiles[slot].progressTicks = Math.max(0, e.getInt("p"));
                ctx.tiles[slot].waitingOutput = e.getBoolean("w");
            }
        }
        LIVE_CTX.put(gp, ctx);
        return ctx;
    }

    private static void saveRunContext(MBDMultiblockMachine mb, ControllerRunContext ctx, int activeSlots) {
        ListTag list = new ListTag();
        for (int s = 0; s < activeSlots; s++) {
            TileRunState tr = ctx.tiles[s];
            if (tr.seedItem == null || (tr.progressTicks <= 0 && !tr.waitingOutput)) continue;
            ResourceLocation id = BuiltInRegistries.ITEM.getKey(tr.seedItem);
            if (id == null) continue;
            CompoundTag tag = new CompoundTag();
            tag.putInt("s", s);
            tag.putString("id", id.toString());
            tag.putInt("p", tr.progressTicks);
            tag.putBoolean("w", tr.waitingOutput);
            list.add(tag);
        }
        CompoundTag custom = mb.getCustomData();
        CompoundTag copy = custom == null ? new CompoundTag() : custom.copy();
        copy.put(TAG_TILE_RUNS, list);
        mb.setCustomData(copy);
    }
}
