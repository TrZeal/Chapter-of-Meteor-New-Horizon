package com.cmnh.curvymagic.bridge;

import com.cmnh.curvymagic.CurvyMagicMod;
import com.cmnh.curvymagic.sideconfig.HatchSideConfigManager;
import com.lowdragmc.lowdraglib2.gui.sync.bindings.impl.DataBindingBuilder;
import com.lowdragmc.lowdraglib2.gui.sync.bindings.impl.SupplierDataSource;
import com.lowdragmc.lowdraglib2.gui.ui.UI;
import com.lowdragmc.lowdraglib2.gui.ui.elements.ItemSlot;
import com.lowdragmc.lowdraglib2.gui.ui.elements.Label;
import com.lowdragmc.lowdraglib2.gui.ui.style.StyleOrigin;
import com.lowdragmc.mbd2.api.capability.recipe.IO;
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
import com.lowdragmc.mbd2.common.machine.definition.config.event.MachineOnLoadEvent;
import com.lowdragmc.mbd2.common.machine.definition.config.event.MachineRemovedEvent;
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
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.atomic.AtomicLong;
import java.util.function.BooleanSupplier;
import java.util.function.Consumer;
import java.util.function.IntSupplier;
import javax.annotation.Nullable;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.GlobalPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.RegistryAccess;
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
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.Slot;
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
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.level.LevelEvent;
import net.neoforged.neoforge.event.server.ServerStoppingEvent;
import net.neoforged.neoforge.fluids.FluidStack;
import net.neoforged.neoforge.fluids.capability.IFluidHandler;
import net.neoforged.neoforge.items.IItemHandler;
import net.neoforged.neoforge.items.IItemHandlerModifiable;
import net.neoforged.neoforge.items.ItemHandlerHelper;
import net.neoforged.neoforge.items.SlotItemHandler;

/**
 * Spatial 1:1 per-tile planting hatch &amp; controller-centralized cultivation engine
 * for all three Starlight Greenhouses (Small = 25 tiles 5×5, Medium = 49 tiles 7×7,
 * Large = 81 tiles 9×9).
 *
 * <ul>
 *   <li>Concentric square canonical slot layout {@code 0..80} mapped 1:1 to physical farmland tiles
 *       with the bottom of the UI grid facing the greenhouse controller front.</li>
 *   <li>Automatic one-time, idempotent, fail-closed migration from legacy circular layouts
 *       ({@code 21 / 37 / 61} slots) via {@link #LEGACY_TO_SQUARE}.</li>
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
    public static final int SMALL_SLOT_COUNT = 25;
    public static final int MEDIUM_SLOT_COUNT = 49;
    public static final int LARGE_SLOT_COUNT = 81;
    public static final int LEGACY_LARGE_SLOT_COUNT = 61;
    public static final int LAYOUT_VERSION_SQUARE = 2;

    public static final String TAG_PLANTING_STATE = "cmnh_plant_cfg";
    public static final String KEY_CUR_TIER = "cur_tier";
    public static final String KEY_LAST_TIER = "last_tier";
    public static final String KEY_LAYOUT_VER = "layout_ver";
    public static final String KEY_MIGRATION_WAL = "cmnh_migrate_wal";
    public static final String KEY_MIGRATION_LOCKED = "cmnh_migrate_locked";

    public static final String TAG_TILE_RUNS = "cmnh_gh_tile_runs";
    public static final String KEY_CTRL_LAYOUT_VER = "cmnh_gh_layout_ver";
    public static final ResourceLocation RECIPE_TYPE_ID =
        ResourceLocation.fromNamespaceAndPath("cmnh", "starlight_greenhouse");

    public enum MigrationResult {
        ALREADY_CURRENT,
        MIGRATED,
        FAILED_CLOSED
    }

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

    /** Duration multiplier per efficiency level Lv.0..Lv.6 (30s -> 25s -> 20s -> 15s -> 10s -> 7.5s -> 5s). */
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
    public static final int[] LEGACY_TO_SQUARE;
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
        // Tier 1: full 5x5 square (25 tiles, indices 0..24)
        for (int gy = -2; gy <= 2; gy++) {
            for (int gx = -2; gx <= 2; gx++) {
                addCanonicalSlot(slots, gx, gy, 1);
            }
        }
        // Tier 2: 7x7 outer ring (24 tiles, indices 25..48)
        for (int gy = -3; gy <= 3; gy++) {
            for (int gx = -3; gx <= 3; gx++) {
                if (Math.max(Math.abs(gx), Math.abs(gy)) == 3) {
                    addCanonicalSlot(slots, gx, gy, 2);
                }
            }
        }
        // Tier 3: 9x9 outer ring (32 tiles, indices 49..80)
        for (int gy = -4; gy <= 4; gy++) {
            for (int gx = -4; gx <= 4; gx++) {
                if (Math.max(Math.abs(gx), Math.abs(gy)) == 4) {
                    addCanonicalSlot(slots, gx, gy, 3);
                }
            }
        }
        TILE_SLOTS = slots.toArray(new TileSlot[0]);

        // Deterministic coordinate-preserving remap from legacy circular slots (0..60) to square slots (0..80)
        int[] legacyMap = new int[LEGACY_LARGE_SLOT_COUNT];
        int li = 0;
        for (int gy = -2; gy <= 2; gy++) {
            for (int gx = -2; gx <= 2; gx++) {
                if (isLegacyInteriorTile(gx, gy, 11)) {
                    legacyMap[li++] = GRID_TO_SLOT[gy + 4][gx + 4];
                }
            }
        }
        for (int gy = -3; gy <= 3; gy++) {
            for (int gx = -3; gx <= 3; gx++) {
                if (isLegacyInteriorTile(gx, gy, 19) && !isLegacyInteriorTile(gx, gy, 11)) {
                    legacyMap[li++] = GRID_TO_SLOT[gy + 4][gx + 4];
                }
            }
        }
        for (int gy = -4; gy <= 4; gy++) {
            for (int gx = -4; gx <= 4; gx++) {
                if (isLegacyInteriorTile(gx, gy, 27) && !isLegacyInteriorTile(gx, gy, 19)) {
                    legacyMap[li++] = GRID_TO_SLOT[gy + 4][gx + 4];
                }
            }
        }
        if (li != LEGACY_LARGE_SLOT_COUNT) {
            throw new IllegalStateException("Unexpected legacy greenhouse slot count: " + li);
        }
        LEGACY_TO_SQUARE = legacyMap;
    }

    private static void addCanonicalSlot(List<TileSlot> list, int gx, int gy, int tier) {
        int idx = list.size();
        list.add(new TileSlot(idx, gx, gy, tier));
        GRID_TO_SLOT[gy + 4][gx + 4] = idx;
        GRID_TO_TIER[gy + 4][gx + 4] = tier;
    }

    private static boolean isLegacyInsideDome(int dx, int y, int dz, int threshold) {
        return dx * dx + y * y + dz * dz <= threshold;
    }

    private static boolean isLegacyInteriorTile(int dx, int dz, int threshold) {
        if (!isLegacyInsideDome(dx, 0, dz, threshold)) return false;
        return isLegacyInsideDome(dx + 1, 0, dz, threshold)
            && isLegacyInsideDome(dx - 1, 0, dz, threshold)
            && isLegacyInsideDome(dx, 1, dz, threshold)
            && isLegacyInsideDome(dx, 0, dz + 1, threshold)
            && isLegacyInsideDome(dx, 0, dz - 1, threshold);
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
    private static final Set<GlobalPos> RUNTIME_HATCH_FAILED_LOCKS = new HashSet<>();
    private static final Set<GlobalPos> RUNTIME_CTRL_FAILED_LOCKS = new HashSet<>();
    private static final Set<GlobalPos> VERIFIED_CTRL_V2 = new HashSet<>();
    private static final Map<GlobalPos, Set<String>> LAST_LOGGED_FAILURE_REASON = new HashMap<>();
    private static final AtomicLong TOTAL_DEDUPED_FAILURE_LOGS = new AtomicLong(0L);

    private static boolean registered = false;

    private GreenhousePlantingManager() {}

    public static void registerEvents() {
        if (registered) return;
        registered = true;
        NeoForge.EVENT_BUS.addListener(GreenhousePlantingManager::onMachineLoad);
        NeoForge.EVENT_BUS.addListener(GreenhousePlantingManager::onMachineRemoved);
        NeoForge.EVENT_BUS.addListener(GreenhousePlantingManager::onMachineTick);
        NeoForge.EVENT_BUS.addListener(GreenhousePlantingManager::onMachineUI);
        NeoForge.EVENT_BUS.addListener(GreenhousePlantingManager::onLevelUnload);
        NeoForge.EVENT_BUS.addListener(ServerStoppingEvent.class, GreenhousePlantingManager::onServerStopping);
        CurvyMagicMod.LOGGER.info("Registered per-tile 2^tier Starlight Greenhouse resource & planting engine.");
    }

    @Nullable
    private static GlobalPos machineKey(@Nullable MBDMachine machine) {
        if (machine == null || machine.getLevel() == null) return null;
        return GlobalPos.of(machine.getLevel().dimension(), machine.getPos());
    }

    private static void onMachineLoad(MachineOnLoadEvent event) {
        MBDMachine machine = event.machine;
        if (machine == null || !(machine.getLevel() instanceof ServerLevel sl)) return;
        ResourceLocation defId = machine.getDefinition().id();
        if (HatchSideConfigManager.ID_PLANTING.equals(defId)) {
            ensureHatchMigrated(machine);
            return;
        }
        if (machine instanceof MBDMultiblockMachine mb && HatchSideConfigManager.isGreenhouseControllerId(defId)) {
            GlobalPos gp = GlobalPos.of(sl.dimension(), mb.getPos());
            VERIFIED_CTRL_V2.remove(gp);
            ensureControllerMigrated(gp, mb);
        }
    }

    private static void onMachineRemoved(MachineRemovedEvent event) {
        MBDMachine machine = event.machine;
        GlobalPos gp = machineKey(machine);
        if (gp == null) return;
        RUNTIME_HATCH_FAILED_LOCKS.remove(gp);
        RUNTIME_CTRL_FAILED_LOCKS.remove(gp);
        VERIFIED_CTRL_V2.remove(gp);
        LAST_LOGGED_FAILURE_REASON.remove(gp);
        LIVE_CTX.remove(gp);
        LIVE_STATUS.remove(gp);
    }

    private static void onServerStopping(ServerStoppingEvent event) {
        clearRuntimeState();
    }

    /** Clears in-memory runtime caches, failure locks, and log-dedup state (server stop / tests). */
    public static void clearRuntimeState() {
        LIVE_CTX.clear();
        LIVE_STATUS.clear();
        RUNTIME_HATCH_FAILED_LOCKS.clear();
        RUNTIME_CTRL_FAILED_LOCKS.clear();
        VERIFIED_CTRL_V2.clear();
        LAST_LOGGED_FAILURE_REASON.clear();
    }

    /**
     * Deduplicates repeated migration failure logs per {@code (GlobalPos, reason)} across an entire
     * fault episode (retaining a set of already-emitted reasons per position until recovery, removal,
     * unload, or server stop) so alternating exception + rollback notices never spam logs on retries.
     * Returns {@code true} if an ERROR log entry was emitted.
     */
    public static boolean logMigrationFailureOnce(@Nullable GlobalPos gp, String reason) {
        if (gp == null) {
            TOTAL_DEDUPED_FAILURE_LOGS.incrementAndGet();
            CurvyMagicMod.LOGGER.error("{}", reason);
            return true;
        }
        Set<String> seen = LAST_LOGGED_FAILURE_REASON.computeIfAbsent(gp, k -> new HashSet<>());
        if (!seen.add(reason)) {
            return false;
        }
        TOTAL_DEDUPED_FAILURE_LOGS.incrementAndGet();
        CurvyMagicMod.LOGGER.error("{} [at {} {}]", reason, gp.dimension().location(), gp.pos().toShortString());
        return true;
    }

    public static void clearMigrationFailureLog(@Nullable GlobalPos gp) {
        if (gp != null) {
            LAST_LOGGED_FAILURE_REASON.remove(gp);
        }
    }

    public static long getEmittedFailureLogCount() {
        return TOTAL_DEDUPED_FAILURE_LOGS.get();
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
        RUNTIME_HATCH_FAILED_LOCKS.removeIf(gp -> gp.dimension().equals(sl.dimension()));
        RUNTIME_CTRL_FAILED_LOCKS.removeIf(gp -> gp.dimension().equals(sl.dimension()));
        VERIFIED_CTRL_V2.removeIf(gp -> gp.dimension().equals(sl.dimension()));
        LAST_LOGGED_FAILURE_REASON.keySet().removeIf(gp -> gp.dimension().equals(sl.dimension()));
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

    // ── Lossless One-Time Legacy Circular -> Square Layout Migration (v2) + WAL & Bounded Access ──

    private static volatile HolderLookup.Provider fallbackRegistries;

    private static HolderLookup.Provider resolveRegistries(@Nullable HolderLookup.Provider supplied) {
        if (supplied != null) return supplied;
        HolderLookup.Provider cached = fallbackRegistries;
        if (cached != null) return cached;
        cached = RegistryAccess.fromRegistryOfRegistries(BuiltInRegistries.REGISTRY);
        fallbackRegistries = cached;
        return cached;
    }

    /**
     * Returns {@code true} if the planting hatch's persisted NBT has malformed/unsupported
     * layout metadata or an unrecovered migration WAL lock (must stay read-only &amp; halted).
     */
    public static boolean isHatchMigrationLocked(@Nullable CompoundTag customData) {
        if (customData == null) return false;
        if (!customData.contains(TAG_PLANTING_STATE)) return false;
        if (customData.getTagType(TAG_PLANTING_STATE) != Tag.TAG_COMPOUND) return true;
        CompoundTag cfg = customData.getCompound(TAG_PLANTING_STATE);
        if (cfg.contains(KEY_MIGRATION_LOCKED)) {
            if (cfg.getTagType(KEY_MIGRATION_LOCKED) != Tag.TAG_BYTE || cfg.getBoolean(KEY_MIGRATION_LOCKED)) {
                return true;
            }
        }
        if (cfg.contains(KEY_MIGRATION_WAL)) {
            return true;
        }
        if (cfg.contains(KEY_LAYOUT_VER)) {
            if (cfg.getTagType(KEY_LAYOUT_VER) != Tag.TAG_INT) {
                return true;
            }
            int v = cfg.getInt(KEY_LAYOUT_VER);
            if (v < 0 || v > LAYOUT_VERSION_SQUARE) {
                return true;
            }
        }
        return false;
    }

    public static boolean isHatchMigrationLocked(@Nullable MBDMachine hatch) {
        if (hatch == null) return false;
        if (isHatchMigrationLocked(hatch.getCustomData())) return true;
        GlobalPos gp = machineKey(hatch);
        if (gp != null && RUNTIME_HATCH_FAILED_LOCKS.contains(gp)) return true;
        return false;
    }

    public static boolean isControllerMigrationLocked(@Nullable GlobalPos gp) {
        return gp != null && RUNTIME_CTRL_FAILED_LOCKS.contains(gp);
    }

    /**
     * Validates a greenhouse controller's persisted {@code cmnh_gh_tile_runs} for the given
     * {@code GlobalPos}, registering/clearing {@link #RUNTIME_CTRL_FAILED_LOCKS} accordingly.
     * Used by both live server ticks and offline regression tests.
     */
    public static MigrationResult validateAndTrackControllerMigration(
        GlobalPos gp,
        @Nullable CompoundTag customData
    ) {
        MigrationResult res = migrateControllerRunsIfNeeded(customData, reason -> logMigrationFailureOnce(gp, reason));
        if (res == MigrationResult.FAILED_CLOSED) {
            RUNTIME_CTRL_FAILED_LOCKS.add(gp);
            VERIFIED_CTRL_V2.remove(gp);
            LIVE_CTX.remove(gp);
        } else {
            RUNTIME_CTRL_FAILED_LOCKS.remove(gp);
            VERIFIED_CTRL_V2.add(gp);
            clearMigrationFailureLog(gp);
        }
        return res;
    }

    /**
     * Maximum slot index (exclusive) currently open for external pipes, hoppers, and UI insertion
     * on this planting hatch: {@code 25 / 49 / 81} for formed H1 / H2 / H3, or {@code 0} when
     * unformed or locked in {@link MigrationResult#FAILED_CLOSED}.
     */
    public static int allowedInsertSlotLimit(@Nullable MBDMachine hatch) {
        if (hatch == null) return 0;
        if (hatch.getLevel() instanceof ServerLevel) {
            if (!ensureHatchReadyForMutation(hatch)) return 0;
        } else if (isHatchMigrationLocked(hatch)) {
            return 0;
        }
        return slotCountForTier(detectFormedGreenhouseTier(hatch));
    }

    private static boolean ensureHatchReadyForMutation(@Nullable MBDMachine hatch) {
        if (hatch == null) return false;
        if (hatch.getLevel() instanceof ServerLevel) {
            return ensureHatchMigrated(hatch) != MigrationResult.FAILED_CLOSED
                && !isHatchMigrationLocked(hatch);
        }
        return !isHatchMigrationLocked(hatch);
    }

    public static boolean isWrappedPlantingHandler(@Nullable IItemHandler handler) {
        return handler instanceof PlantingExternalItemHandler;
    }

    /**
     * Executes side-config Auto-Pull / Auto-Eject for {@code cmnh:planting_hatch} strictly through
     * the guarded {@link #wrapExternalPlantingHandler} proxy so formed slot bounds (25/49/81),
     * unformed pull refusal, and {@code FAILED_CLOSED} lock (blocking both pull and eject) are
     * enforced identically to external pipes.
     */
    public static void handlePlantingHatchAutoIO(
        ItemSlotCapabilityTrait trait,
        MBDMachine machine,
        BlockPos port,
        Direction side,
        IO io
    ) {
        if (trait == null || machine == null || port == null || side == null || io == null || io == IO.NONE) {
            return;
        }
        if (!(machine.getLevel() instanceof ServerLevel sl) || trait.storage == null) {
            return;
        }
        if (!ensureHatchReadyForMutation(machine)) {
            return;
        }
        IItemHandler neighbor = sl.getCapability(
            Capabilities.ItemHandler.BLOCK,
            port.relative(side),
            side.getOpposite()
        );
        if (neighbor == null) {
            return;
        }
        IItemHandler rawIn = trait.getCapContent(IO.IN);
        IItemHandler rawOut = trait.getCapContent(IO.OUT);
        IItemHandler guardedIn = rawIn != null ? wrapExternalPlantingHandler(machine, rawIn) : null;
        IItemHandler guardedOut = rawOut != null ? wrapExternalPlantingHandler(machine, rawOut) : null;
        executePlantingAutoIO(
            guardedIn,
            guardedOut,
            trait.storage,
            neighbor,
            io,
            () -> isHatchMigrationLocked(machine),
            () -> allowedInsertSlotLimit(machine),
            rem -> Containers.dropItemStack(sl, port.getX() + 0.5, port.getY() + 1.0, port.getZ() + 0.5, rem)
        );
    }

    /**
     * Full item-conserving Auto-Pull / Auto-Eject core for {@code cmnh:planting_hatch}:
     * <ul>
     *   <li><b>Pull</b>: if inserting extracted items into {@code guardedSelfIn} leaves a non-empty
     *       remainder (e.g. mid-callback tier drop or lock), returns it to the neighbor's original
     *       slot or another accepting neighbor slot, and if the neighbor is extract-only / refuses,
     *       safely emits the remaining stack via {@code fallbackDropper}.</li>
     *   <li><b>Eject</b>: never inserts remainders back into the extract-only {@code guardedSelfOut};
     *       safely restores into the original slot of {@code selfBackingStorage} ONLY when unlocked,
     *       within active tier bounds, and empty or stack-compatible without overwriting any new item;
     *       otherwise emits the full remainder via {@code fallbackDropper}.</li>
     * </ul>
     */
    public static void executePlantingAutoIO(
        @Nullable IItemHandler guardedSelfIn,
        @Nullable IItemHandler guardedSelfOut,
        @Nullable IItemHandlerModifiable selfBackingStorage,
        @Nullable IItemHandler neighbor,
        @Nullable IO io,
        BooleanSupplier lockedSupplier,
        IntSupplier allowedSlotsSupplier,
        @Nullable Consumer<ItemStack> fallbackDropper
    ) {
        if (neighbor == null || io == null || io == IO.NONE) return;
        if (lockedSupplier.getAsBoolean()) return;

        if (io.support(IO.IN) && guardedSelfIn != null) {
            int limit = allowedSlotsSupplier.getAsInt();
            if (limit > 0 && !lockedSupplier.getAsBoolean()) {
                int nSlots = neighbor.getSlots();
                for (int s = 0; s < nSlots; s++) {
                    if (lockedSupplier.getAsBoolean()) break;
                    ItemStack simExtract = neighbor.extractItem(s, 64, true);
                    if (simExtract.isEmpty()) continue;
                    ItemStack simRem = ItemHandlerHelper.insertItemStacked(guardedSelfIn, simExtract.copy(), true);
                    int canMove = simExtract.getCount() - simRem.getCount();
                    if (canMove <= 0) continue;
                    ItemStack taken = neighbor.extractItem(s, canMove, false);
                    if (taken.isEmpty()) continue;
                    ItemStack rem = ItemHandlerHelper.insertItemStacked(guardedSelfIn, taken, false);
                    if (!rem.isEmpty()) {
                        if (s < neighbor.getSlots()) {
                            rem = neighbor.insertItem(s, rem, false);
                        }
                        if (!rem.isEmpty()) {
                            rem = ItemHandlerHelper.insertItemStacked(neighbor, rem, false);
                        }
                        if (!rem.isEmpty() && fallbackDropper != null) {
                            fallbackDropper.accept(rem.copy());
                        }
                    }
                }
            }
        }

        if (io.support(IO.OUT) && guardedSelfOut != null && !lockedSupplier.getAsBoolean()) {
            int sSlots = guardedSelfOut.getSlots();
            for (int s = 0; s < sSlots; s++) {
                if (lockedSupplier.getAsBoolean()) break;
                ItemStack simExtract = guardedSelfOut.extractItem(s, 64, true);
                if (simExtract.isEmpty()) continue;
                ItemStack simRem = ItemHandlerHelper.insertItemStacked(neighbor, simExtract.copy(), true);
                int canMove = simExtract.getCount() - simRem.getCount();
                if (canMove <= 0) continue;
                ItemStack taken = guardedSelfOut.extractItem(s, canMove, false);
                if (taken.isEmpty()) continue;
                ItemStack rem = ItemHandlerHelper.insertItemStacked(neighbor, taken, false);
                if (!rem.isEmpty()) {
                    if (selfBackingStorage != null
                        && !lockedSupplier.getAsBoolean()
                        && s >= 0 && s < allowedSlotsSupplier.getAsInt()
                        && s < selfBackingStorage.getSlots()) {
                        ItemStack curInOrigin = selfBackingStorage.getStackInSlot(s);
                        int slotMax = Math.min(rem.getMaxStackSize(), selfBackingStorage.getSlotLimit(s));
                        if (curInOrigin == null || curInOrigin.isEmpty()) {
                            if (slotMax > 0 && selfBackingStorage.isItemValid(s, rem)) {
                                int put = Math.min(rem.getCount(), slotMax);
                                ItemStack toPut = rem.copyWithCount(put);
                                selfBackingStorage.setStackInSlot(s, toPut);
                                if (matchesExactStack(selfBackingStorage.getStackInSlot(s), toPut)) {
                                    rem = rem.getCount() > put
                                        ? rem.copyWithCount(rem.getCount() - put)
                                        : ItemStack.EMPTY;
                                }
                            }
                        } else if (ItemStack.isSameItemSameComponents(curInOrigin, rem)
                            && curInOrigin.getCount() < slotMax) {
                            int add = Math.min(rem.getCount(), slotMax - curInOrigin.getCount());
                            ItemStack merged = curInOrigin.copyWithCount(curInOrigin.getCount() + add);
                            selfBackingStorage.setStackInSlot(s, merged);
                            if (matchesExactStack(selfBackingStorage.getStackInSlot(s), merged)) {
                                rem = rem.getCount() > add
                                    ? rem.copyWithCount(rem.getCount() - add)
                                    : ItemStack.EMPTY;
                            }
                        }
                    }
                    if (!rem.isEmpty() && fallbackDropper != null) {
                        fallbackDropper.accept(rem.copy());
                    }
                }
            }
        }
    }

    /**
     * Wraps a planting hatch's external {@link IItemHandler} capability so pipes, hoppers, and
     * automated buses synchronously run one-time v2 layout migration before any actual mutation
     * and immediately reject insertions into slots outside the currently formed greenhouse
     * capacity ({@code 25 / 49 / 81}) or while locked in {@code FAILED_CLOSED}.
     */
    public static IItemHandler wrapExternalPlantingHandler(MBDMachine hatch, IItemHandler delegate) {
        return new PlantingExternalItemHandler(
            () -> allowedInsertSlotLimit(hatch),
            () -> isHatchMigrationLocked(hatch),
            () -> ensureHatchReadyForMutation(hatch),
            delegate
        );
    }

    /**
     * Testable bounded {@link IItemHandlerModifiable} wrapper enforcing dynamic slot limits
     * and read-only lock across both external pipes ({@code insertItem}/{@code isItemValid})
     * and container UI slots.
     */
    public static IItemHandlerModifiable wrapPlantingItemHandler(
        IntSupplier allowedSlotsSupplier,
        BooleanSupplier lockedSupplier,
        IItemHandlerModifiable delegate
    ) {
        return wrapPlantingItemHandler(
            allowedSlotsSupplier,
            lockedSupplier,
            () -> !lockedSupplier.getAsBoolean(),
            delegate
        );
    }

    /**
     * Testable bounded {@link IItemHandlerModifiable} wrapper that additionally invokes
     * {@code ensureReadyForMutation} synchronously before every non-simulated insert/extract/set.
     */
    public static IItemHandlerModifiable wrapPlantingItemHandler(
        IntSupplier allowedSlotsSupplier,
        BooleanSupplier lockedSupplier,
        BooleanSupplier ensureReadyForMutation,
        IItemHandlerModifiable delegate
    ) {
        return new PlantingBoundedModifiableHandler(
            allowedSlotsSupplier,
            lockedSupplier,
            ensureReadyForMutation,
            delegate
        );
    }

    /**
     * Creates a container {@link Slot} bound to {@code boundedHandler} that rejects manual clicks
     * and Shift-click quick-moves into out-of-range slots or while locked in {@code FAILED_CLOSED}.
     */
    public static Slot createGuardedPlantingSlot(
        IItemHandlerModifiable boundedHandler,
        int slotIndex,
        IntSupplier allowedSlotsSupplier,
        BooleanSupplier lockedSupplier
    ) {
        return createGuardedPlantingSlot(
            boundedHandler,
            slotIndex,
            allowedSlotsSupplier,
            lockedSupplier,
            () -> !lockedSupplier.getAsBoolean()
        );
    }

    /**
     * Creates a container {@link Slot} that additionally runs {@code ensureReadyForMutation}
     * before actual writes or removals.
     */
    public static Slot createGuardedPlantingSlot(
        IItemHandlerModifiable boundedHandler,
        int slotIndex,
        IntSupplier allowedSlotsSupplier,
        BooleanSupplier lockedSupplier,
        BooleanSupplier ensureReadyForMutation
    ) {
        return new GuardedPlantingSlot(
            boundedHandler,
            slotIndex,
            allowedSlotsSupplier,
            lockedSupplier,
            ensureReadyForMutation
        );
    }

    private static class PlantingExternalItemHandler implements IItemHandler {
        protected final IntSupplier allowedSlotsSupplier;
        protected final BooleanSupplier lockedSupplier;
        protected final BooleanSupplier ensureReadyForMutation;
        protected final IItemHandler delegate;

        PlantingExternalItemHandler(
            IntSupplier allowedSlotsSupplier,
            BooleanSupplier lockedSupplier,
            BooleanSupplier ensureReadyForMutation,
            IItemHandler delegate
        ) {
            this.allowedSlotsSupplier = allowedSlotsSupplier;
            this.lockedSupplier = lockedSupplier;
            this.ensureReadyForMutation = ensureReadyForMutation;
            this.delegate = delegate;
        }

        protected final boolean isReadyAndUnlocked() {
            if (lockedSupplier.getAsBoolean()) return false;
            return ensureReadyForMutation.getAsBoolean() && !lockedSupplier.getAsBoolean();
        }

        @Override
        public int getSlots() {
            return delegate.getSlots();
        }

        @Override
        public ItemStack getStackInSlot(int slot) {
            return delegate.getStackInSlot(slot);
        }

        @Override
        public ItemStack insertItem(int slot, ItemStack stack, boolean simulate) {
            if (stack.isEmpty()) return ItemStack.EMPTY;
            if (!isReadyAndUnlocked()) return stack;
            int limit = allowedSlotsSupplier.getAsInt();
            if (slot < 0 || slot >= limit) return stack;
            return delegate.insertItem(slot, stack, simulate);
        }

        @Override
        public ItemStack extractItem(int slot, int amount, boolean simulate) {
            if (!isReadyAndUnlocked()) return ItemStack.EMPTY;
            return delegate.extractItem(slot, amount, simulate);
        }

        @Override
        public int getSlotLimit(int slot) {
            if (!isReadyAndUnlocked()) return 0;
            int limit = allowedSlotsSupplier.getAsInt();
            if (slot < 0 || slot >= limit) return 0;
            return delegate.getSlotLimit(slot);
        }

        @Override
        public boolean isItemValid(int slot, ItemStack stack) {
            if (!isReadyAndUnlocked()) return false;
            int limit = allowedSlotsSupplier.getAsInt();
            if (slot < 0 || slot >= limit) return false;
            return delegate.isItemValid(slot, stack);
        }
    }

    private static final class PlantingBoundedModifiableHandler
        extends PlantingExternalItemHandler
        implements IItemHandlerModifiable {
        private final IItemHandlerModifiable modifiableDelegate;

        PlantingBoundedModifiableHandler(
            IntSupplier allowedSlotsSupplier,
            BooleanSupplier lockedSupplier,
            BooleanSupplier ensureReadyForMutation,
            IItemHandlerModifiable delegate
        ) {
            super(allowedSlotsSupplier, lockedSupplier, ensureReadyForMutation, delegate);
            this.modifiableDelegate = delegate;
        }

        @Override
        public void setStackInSlot(int slot, ItemStack stack) {
            if (!isReadyAndUnlocked()) return;
            if (!stack.isEmpty()) {
                int limit = allowedSlotsSupplier.getAsInt();
                if (slot < 0 || slot >= limit) return;
            }
            modifiableDelegate.setStackInSlot(slot, stack);
        }
    }

    private static final class GuardedPlantingSlot extends SlotItemHandler {
        private final int slotIndex;
        private final IntSupplier allowedSlotsSupplier;
        private final BooleanSupplier lockedSupplier;
        private final BooleanSupplier ensureReadyForMutation;

        GuardedPlantingSlot(
            IItemHandlerModifiable itemHandler,
            int index,
            IntSupplier allowedSlotsSupplier,
            BooleanSupplier lockedSupplier,
            BooleanSupplier ensureReadyForMutation
        ) {
            super(itemHandler, index, 0, 0);
            this.slotIndex = index;
            this.allowedSlotsSupplier = allowedSlotsSupplier;
            this.lockedSupplier = lockedSupplier;
            this.ensureReadyForMutation = ensureReadyForMutation;
        }

        private boolean isReadyAndUnlocked() {
            if (lockedSupplier.getAsBoolean()) return false;
            return ensureReadyForMutation.getAsBoolean() && !lockedSupplier.getAsBoolean();
        }

        @Override
        public boolean mayPlace(ItemStack stack) {
            if (stack.isEmpty() || !isReadyAndUnlocked()) return false;
            if (slotIndex < 0 || slotIndex >= allowedSlotsSupplier.getAsInt()) return false;
            return super.mayPlace(stack);
        }

        @Override
        public boolean mayPickup(Player playerIn) {
            if (!isReadyAndUnlocked()) return false;
            return super.mayPickup(playerIn);
        }

        @Override
        public void set(ItemStack stack) {
            if (!isReadyAndUnlocked()) return;
            if (!stack.isEmpty() && (slotIndex < 0 || slotIndex >= allowedSlotsSupplier.getAsInt())) {
                return;
            }
            super.set(stack);
        }

        @Override
        public ItemStack remove(int amount) {
            if (!isReadyAndUnlocked()) return ItemStack.EMPTY;
            return super.remove(amount);
        }

        @Override
        public int getMaxStackSize() {
            if (!isReadyAndUnlocked() || slotIndex < 0 || slotIndex >= allowedSlotsSupplier.getAsInt()) {
                return 0;
            }
            return super.getMaxStackSize();
        }

        @Override
        public int getMaxStackSize(ItemStack stack) {
            if (!isReadyAndUnlocked() || slotIndex < 0 || slotIndex >= allowedSlotsSupplier.getAsInt()) {
                return 0;
            }
            return super.getMaxStackSize(stack);
        }
    }

    private static boolean matchesExactStack(@Nullable ItemStack actual, ItemStack expected) {
        if (expected.isEmpty()) {
            return actual == null || actual.isEmpty();
        }
        return actual != null
            && !actual.isEmpty()
            && actual.getCount() == expected.getCount()
            && ItemStack.isSameItemSameComponents(actual, expected);
    }

    private static boolean verifyAllSlots(IItemHandler storage, ItemStack[] expected, int totalSlots) {
        for (int i = 0; i < totalSlots; i++) {
            ItemStack actual = storage.getStackInSlot(i);
            if (!matchesExactStack(actual, expected[i])) {
                return false;
            }
        }
        return true;
    }

    private static CompoundTag encodeMigrationWal(ItemStack[] snapshot, int totalSlots, HolderLookup.Provider registries) {
        ListTag items = new ListTag();
        int nonEmpty = 0;
        long totalCount = 0L;
        for (int i = 0; i < totalSlots; i++) {
            ItemStack st = snapshot[i];
            if (st == null || st.isEmpty()) continue;
            CompoundTag entry = new CompoundTag();
            entry.putInt("s", i);
            entry.put("item", st.save(registries));
            items.add(entry);
            nonEmpty++;
            totalCount += st.getCount();
        }
        CompoundTag wal = new CompoundTag();
        wal.put("items", items);
        wal.putInt("count", nonEmpty);
        wal.putLong("total", totalCount);
        return wal;
    }

    @Nullable
    private static ItemStack[] decodeMigrationWal(CompoundTag wal, int totalSlots, HolderLookup.Provider registries) {
        if (!wal.contains("items") || wal.getTagType("items") != Tag.TAG_LIST) return null;
        if (!wal.contains("count") || wal.getTagType("count") != Tag.TAG_INT) return null;
        if (!wal.contains("total") || wal.getTagType("total") != Tag.TAG_LONG) return null;

        ListTag items = (ListTag) wal.get("items");
        if (!items.isEmpty() && items.getElementType() != Tag.TAG_COMPOUND) return null;

        ItemStack[] snapshot = new ItemStack[totalSlots];
        for (int i = 0; i < totalSlots; i++) snapshot[i] = ItemStack.EMPTY;

        int decodedCount = 0;
        long decodedTotal = 0L;
        boolean[] seen = new boolean[totalSlots];
        for (int i = 0; i < items.size(); i++) {
            Tag elem = items.get(i);
            if (!(elem instanceof CompoundTag entry)) return null;
            if (!entry.contains("s") || entry.getTagType("s") != Tag.TAG_INT) return null;
            if (!entry.contains("item") || entry.getTagType("item") != Tag.TAG_COMPOUND) return null;
            int slot = entry.getInt("s");
            if (slot < 0 || slot >= LEGACY_LARGE_SLOT_COUNT || slot >= totalSlots || seen[slot]) return null;
            var parsedOpt = ItemStack.parse(registries, entry.getCompound("item"));
            if (parsedOpt.isEmpty() || parsedOpt.get().isEmpty()) return null;
            ItemStack st = parsedOpt.get();
            seen[slot] = true;
            snapshot[slot] = st;
            decodedCount++;
            decodedTotal += st.getCount();
        }
        if (decodedCount != wal.getInt("count") || decodedTotal != wal.getLong("total")) {
            return null;
        }
        return snapshot;
    }

    /**
     * Migrates a planting hatch's {@code seed_in} inventory from legacy circular slots ({@code 0..60})
     * to canonical square slots ({@code 0..80}) via {@link #LEGACY_TO_SQUARE}.
     */
    public static MigrationResult migrateHatchInventoryIfNeeded(
        @Nullable IItemHandlerModifiable storage,
        @Nullable CompoundTag customData
    ) {
        return migrateHatchInventoryIfNeeded(storage, customData, null, null);
    }

    /**
     * Full WAL-backed, per-slot verified, idempotent, fail-closed migration for planting hatch storage.
     *
     * <p>Strictly distinguishes missing keys from malformed NBT types (e.g. {@code layout_ver: 2b}
     * fails closed without mutating NBT or moving items), persists a pre-migration WAL snapshot
     * before modifying storage, verifies every target slot with {@link ItemStack#isSameItemSameComponents}
     * and exact count, and retains the persisted WAL + lock whenever rollback also fails so subsequent
     * retries recover losslessly once storage becomes writable again.</p>
     */
    public static MigrationResult migrateHatchInventoryIfNeeded(
        @Nullable IItemHandlerModifiable storage,
        @Nullable CompoundTag customData,
        @Nullable HolderLookup.Provider registries,
        @Nullable Consumer<CompoundTag> walPersister
    ) {
        return migrateHatchInventoryIfNeeded(storage, customData, registries, walPersister, null);
    }

    public static MigrationResult migrateHatchInventoryIfNeeded(
        @Nullable IItemHandlerModifiable storage,
        @Nullable CompoundTag customData,
        @Nullable HolderLookup.Provider registries,
        @Nullable Consumer<CompoundTag> walPersister,
        @Nullable Consumer<String> errorLogger
    ) {
        Consumer<String> logErr = errorLogger != null ? errorLogger : msg -> CurvyMagicMod.LOGGER.error("{}", msg);
        if (storage == null || customData == null) {
            return MigrationResult.FAILED_CLOSED;
        }
        if (customData.contains(TAG_PLANTING_STATE)
            && customData.getTagType(TAG_PLANTING_STATE) != Tag.TAG_COMPOUND) {
            logErr.accept("Greenhouse planting hatch migration failed closed: " + TAG_PLANTING_STATE + " is not a CompoundTag");
            return MigrationResult.FAILED_CLOSED;
        }
        CompoundTag cfg = customData.contains(TAG_PLANTING_STATE)
            ? customData.getCompound(TAG_PLANTING_STATE)
            : null;

        if (cfg != null && cfg.contains(KEY_LAYOUT_VER) && cfg.getTagType(KEY_LAYOUT_VER) != Tag.TAG_INT) {
            logErr.accept("Greenhouse planting hatch migration failed closed: " + KEY_LAYOUT_VER + " has invalid tag type " + cfg.getTagType(KEY_LAYOUT_VER));
            return MigrationResult.FAILED_CLOSED;
        }
        if (cfg != null && cfg.contains(KEY_MIGRATION_LOCKED)
            && cfg.getTagType(KEY_MIGRATION_LOCKED) != Tag.TAG_BYTE) {
            logErr.accept("Greenhouse planting hatch migration failed closed: " + KEY_MIGRATION_LOCKED + " has invalid tag type " + cfg.getTagType(KEY_MIGRATION_LOCKED));
            return MigrationResult.FAILED_CLOSED;
        }

        if (cfg != null && cfg.contains(KEY_MIGRATION_WAL)
            && cfg.getTagType(KEY_MIGRATION_WAL) != Tag.TAG_COMPOUND) {
            logErr.accept("Greenhouse planting hatch migration failed closed: " + KEY_MIGRATION_WAL + " has invalid tag type " + cfg.getTagType(KEY_MIGRATION_WAL));
            return MigrationResult.FAILED_CLOSED;
        }

        int ver = (cfg != null && cfg.contains(KEY_LAYOUT_VER))
            ? cfg.getInt(KEY_LAYOUT_VER)
            : 0;
        boolean hasWal = cfg != null && cfg.contains(KEY_MIGRATION_WAL);
        boolean lockedFlag = cfg != null && cfg.contains(KEY_MIGRATION_LOCKED) && cfg.getBoolean(KEY_MIGRATION_LOCKED);

        // 1. Strict version legality BEFORE any WAL recovery or migration
        if (ver != 0 && ver != 1 && ver != LAYOUT_VERSION_SQUARE) {
            logErr.accept("Greenhouse planting hatch migration failed closed: unsupported layout_ver=" + ver);
            return MigrationResult.FAILED_CLOSED;
        }
        if (ver == LAYOUT_VERSION_SQUARE) {
            if (hasWal || lockedFlag) {
                logErr.accept("Greenhouse planting hatch failed closed: layout_ver=2 has unexpected lock=" + lockedFlag + " or wal=" + hasWal);
                return MigrationResult.FAILED_CLOSED;
            }
            return MigrationResult.ALREADY_CURRENT;
        }

        // 2. Strict lock <-> WAL pairing check for v0/v1 (never unlock lock-without-WAL or recover WAL-without-lock)
        if (hasWal != lockedFlag) {
            logErr.accept("Greenhouse planting hatch migration failed closed: mismatched lock/WAL state (ver=" + ver + ", locked=" + lockedFlag + ", hasWal=" + hasWal + ")");
            return MigrationResult.FAILED_CLOSED;
        }

        int totalSlots = storage.getSlots();
        HolderLookup.Provider reg = resolveRegistries(registries);

        // 3. Recovery path: resume ONLY from strictly paired lock + WAL on v0/v1, after verifying every live slot
        if (hasWal) {
            if (totalSlots < LARGE_SLOT_COUNT) {
                logErr.accept("Greenhouse planting hatch WAL recovery failed closed: slot count " + totalSlots + " < " + LARGE_SLOT_COUNT);
                return MigrationResult.FAILED_CLOSED;
            }
            ItemStack[] walSnapshot = decodeMigrationWal(cfg.getCompound(KEY_MIGRATION_WAL), totalSlots, reg);
            if (walSnapshot == null) {
                logErr.accept("Greenhouse planting hatch WAL recovery failed closed: corrupt WAL payload");
                return MigrationResult.FAILED_CLOSED;
            }
            ItemStack[] walRemapped = buildRemappedArray(walSnapshot, totalSlots, logErr);
            if (walRemapped == null) {
                return MigrationResult.FAILED_CLOSED;
            }
            // Every live non-empty slot MUST match either the pre-migration WAL snapshot OR the target layout
            // (any unrelated / newly injected item fails closed without touching storage or NBT!)
            for (int i = 0; i < totalSlots; i++) {
                ItemStack live = storage.getStackInSlot(i);
                if (live == null || live.isEmpty()) continue;
                boolean matchesPre = !walSnapshot[i].isEmpty() && matchesExactStack(live, walSnapshot[i]);
                boolean matchesPost = !walRemapped[i].isEmpty() && matchesExactStack(live, walRemapped[i]);
                if (!matchesPre && !matchesPost) {
                    logErr.accept("Greenhouse planting hatch WAL recovery failed closed: unexpected live item " + live.getItem() + " in slot " + i + " not matching WAL snapshot or target");
                    return MigrationResult.FAILED_CLOSED;
                }
            }
            if (tryWriteAndVerifyAllSlots(storage, walRemapped, totalSlots, logErr)) {
                CompoundTag nextCfg = cfg.copy();
                nextCfg.remove(KEY_MIGRATION_WAL);
                nextCfg.remove(KEY_MIGRATION_LOCKED);
                nextCfg.putInt(KEY_LAYOUT_VER, LAYOUT_VERSION_SQUARE);
                customData.put(TAG_PLANTING_STATE, nextCfg);
                if (walPersister != null) {
                    walPersister.accept(customData);
                }
                return MigrationResult.MIGRATED;
            }
            // Still failing: keep persisted WAL & lock intact so future retry recovers losslessly
            return MigrationResult.FAILED_CLOSED;
        }

        if (totalSlots < LARGE_SLOT_COUNT) {
            logErr.accept("Greenhouse planting hatch migration failed closed: slot count " + totalSlots + " < " + LARGE_SLOT_COUNT);
            return MigrationResult.FAILED_CLOSED;
        }
        for (int i = LEGACY_LARGE_SLOT_COUNT; i < totalSlots; i++) {
            ItemStack extra = storage.getStackInSlot(i);
            if (extra != null && !extra.isEmpty()) {
                logErr.accept("Greenhouse planting hatch migration failed closed: unexpected item in slot " + i + " before v2 migration");
                return MigrationResult.FAILED_CLOSED;
            }
        }

        ItemStack[] snapshot = new ItemStack[totalSlots];
        int beforeNonEmpty = 0;
        for (int i = 0; i < totalSlots; i++) {
            ItemStack cur = storage.getStackInSlot(i);
            snapshot[i] = (cur == null || cur.isEmpty()) ? ItemStack.EMPTY : cur.copy();
            if (!snapshot[i].isEmpty()) beforeNonEmpty++;
        }

        if (beforeNonEmpty == 0) {
            CompoundTag nextCfg = cfg == null ? new CompoundTag() : cfg.copy();
            nextCfg.remove(KEY_MIGRATION_WAL);
            nextCfg.remove(KEY_MIGRATION_LOCKED);
            nextCfg.putInt(KEY_LAYOUT_VER, LAYOUT_VERSION_SQUARE);
            customData.put(TAG_PLANTING_STATE, nextCfg);
            if (walPersister != null) {
                walPersister.accept(customData);
            }
            return MigrationResult.MIGRATED;
        }

        ItemStack[] remapped = buildRemappedArray(snapshot, totalSlots, logErr);
        if (remapped == null) {
            return MigrationResult.FAILED_CLOSED;
        }

        // Persist pre-migration WAL snapshot BEFORE touching any storage slot
        CompoundTag prevCustomBackup = customData.copy();
        CompoundTag walTag;
        try {
            walTag = encodeMigrationWal(snapshot, totalSlots, reg);
            CompoundTag walCfg = cfg == null ? new CompoundTag() : cfg.copy();
            walCfg.put(KEY_MIGRATION_WAL, walTag);
            walCfg.putBoolean(KEY_MIGRATION_LOCKED, true);
            customData.put(TAG_PLANTING_STATE, walCfg);
            if (walPersister != null) {
                walPersister.accept(customData);
            }
        } catch (RuntimeException walEx) {
            logErr.accept("Greenhouse planting hatch WAL pre-write failed (" + walEx.getMessage() + "); aborting without mutating storage");
            // Restore customData to exact pre-call state
            customData.getAllKeys().clear();
            for (String k : prevCustomBackup.getAllKeys()) {
                Tag t = prevCustomBackup.get(k);
                if (t != null) customData.put(k, t.copy());
            }
            return MigrationResult.FAILED_CLOSED;
        }

        if (tryWriteAndVerifyAllSlots(storage, remapped, totalSlots, logErr)) {
            CompoundTag doneCfg = customData.getCompound(TAG_PLANTING_STATE).copy();
            doneCfg.remove(KEY_MIGRATION_WAL);
            doneCfg.remove(KEY_MIGRATION_LOCKED);
            doneCfg.putInt(KEY_LAYOUT_VER, LAYOUT_VERSION_SQUARE);
            customData.put(TAG_PLANTING_STATE, doneCfg);
            if (walPersister != null) {
                walPersister.accept(customData);
            }
            return MigrationResult.MIGRATED;
        }

        // Write or per-slot content verification failed: attempt full verified rollback
        logErr.accept("Greenhouse planting hatch migration write/verify failed; attempting verified rollback");
        boolean rollbackVerified = tryWriteAndVerifyAllSlots(storage, snapshot, totalSlots, logErr);
        if (rollbackVerified) {
            // Live inventory is verified identical to pre-migration snapshot; clear WAL, do NOT bump layout_ver
            CompoundTag rolledBackCfg = cfg == null ? new CompoundTag() : cfg.copy();
            rolledBackCfg.remove(KEY_MIGRATION_WAL);
            rolledBackCfg.remove(KEY_MIGRATION_LOCKED);
            if (cfg == null && rolledBackCfg.isEmpty()) {
                customData.remove(TAG_PLANTING_STATE);
            } else {
                customData.put(TAG_PLANTING_STATE, rolledBackCfg);
            }
            if (walPersister != null) {
                try {
                    walPersister.accept(customData);
                } catch (RuntimeException ignored) {
                    // Best-effort clear after verified rollback
                }
            }
        } else {
            // Rollback ALSO failed: retain persisted WAL + lock so recovery restores exact snapshot once writable
            logErr.accept("Greenhouse planting hatch rollback also failed; retaining persisted WAL & lock for future recovery");
        }
        return MigrationResult.FAILED_CLOSED;
    }

    @Nullable
    private static ItemStack[] buildRemappedArray(
        ItemStack[] snapshot,
        int totalSlots,
        Consumer<String> logErr
    ) {
        ItemStack[] remapped = new ItemStack[totalSlots];
        for (int i = 0; i < totalSlots; i++) remapped[i] = ItemStack.EMPTY;
        for (int oldIdx = 0; oldIdx < LEGACY_LARGE_SLOT_COUNT && oldIdx < totalSlots; oldIdx++) {
            ItemStack st = snapshot[oldIdx];
            if (st == null || st.isEmpty()) continue;
            int newIdx = LEGACY_TO_SQUARE[oldIdx];
            if (newIdx < 0 || newIdx >= LARGE_SLOT_COUNT || !remapped[newIdx].isEmpty()) {
                logErr.accept("Greenhouse planting hatch migration failed closed: invalid/colliding target " + newIdx + " from " + oldIdx);
                return null;
            }
            remapped[newIdx] = st.copy();
        }
        return remapped;
    }

    private static boolean tryWriteAndVerifyAllSlots(
        IItemHandlerModifiable storage,
        ItemStack[] target,
        int totalSlots,
        Consumer<String> logErr
    ) {
        try {
            for (int i = 0; i < totalSlots; i++) {
                storage.setStackInSlot(i, target[i].isEmpty() ? ItemStack.EMPTY : target[i].copy());
            }
            return verifyAllSlots(storage, target, totalSlots);
        } catch (RuntimeException ex) {
            logErr.accept("Greenhouse planting hatch slot write/verify exception: " + ex.getMessage());
            return false;
        }
    }

    /**
     * Migrates a greenhouse controller's persisted {@code cmnh_gh_tile_runs} list from legacy circular
     * slot indices ({@code 0..60}) to canonical square indices ({@code 0..80}).
     *
     * <p>Strictly validates tag types and list element types (e.g. rejects {@code [5]} without
     * overwriting or stamping {@code v2}) and leaves {@code customData} untouched on failure.</p>
     */
    public static MigrationResult migrateControllerRunsIfNeeded(@Nullable CompoundTag customData) {
        return migrateControllerRunsIfNeeded(customData, null);
    }

    public static MigrationResult migrateControllerRunsIfNeeded(
        @Nullable CompoundTag customData,
        @Nullable Consumer<String> errorLogger
    ) {
        Consumer<String> logErr = errorLogger != null ? errorLogger : msg -> CurvyMagicMod.LOGGER.error("{}", msg);
        if (customData == null) {
            return MigrationResult.FAILED_CLOSED;
        }
        if (customData.contains(KEY_CTRL_LAYOUT_VER)
            && customData.getTagType(KEY_CTRL_LAYOUT_VER) != Tag.TAG_INT) {
            logErr.accept("Greenhouse controller run migration failed closed: " + KEY_CTRL_LAYOUT_VER + " has invalid tag type " + customData.getTagType(KEY_CTRL_LAYOUT_VER));
            return MigrationResult.FAILED_CLOSED;
        }
        int ver = customData.contains(KEY_CTRL_LAYOUT_VER)
            ? customData.getInt(KEY_CTRL_LAYOUT_VER)
            : 0;
        if (ver == LAYOUT_VERSION_SQUARE) {
            if (!customData.contains(TAG_TILE_RUNS)) {
                return MigrationResult.ALREADY_CURRENT;
            }
            if (customData.getTagType(TAG_TILE_RUNS) != Tag.TAG_LIST) {
                logErr.accept("Greenhouse controller v2 run validation failed closed: " + TAG_TILE_RUNS + " is not a ListTag (type=" + customData.getTagType(TAG_TILE_RUNS) + ")");
                return MigrationResult.FAILED_CLOSED;
            }
            Tag rawV2 = customData.get(TAG_TILE_RUNS);
            if (!(rawV2 instanceof ListTag v2List)) {
                return MigrationResult.FAILED_CLOSED;
            }
            if (!v2List.isEmpty() && v2List.getElementType() != Tag.TAG_COMPOUND) {
                logErr.accept("Greenhouse controller v2 run validation failed closed: " + TAG_TILE_RUNS + " has non-compound element type " + v2List.getElementType());
                return MigrationResult.FAILED_CLOSED;
            }
            boolean[] seenV2 = new boolean[LARGE_SLOT_COUNT];
            for (int i = 0; i < v2List.size(); i++) {
                Tag elem = v2List.get(i);
                if (!(elem instanceof CompoundTag e)) {
                    logErr.accept("Greenhouse controller v2 run validation failed closed: entry " + i + " is not a CompoundTag");
                    return MigrationResult.FAILED_CLOSED;
                }
                if (!e.contains("s") || e.getTagType("s") != Tag.TAG_INT) {
                    logErr.accept("Greenhouse controller v2 run validation failed closed: entry " + i + " missing int slot key 's'");
                    return MigrationResult.FAILED_CLOSED;
                }
                if (!e.contains("id") || e.getTagType("id") != Tag.TAG_STRING
                    || ResourceLocation.tryParse(e.getString("id")) == null) {
                    logErr.accept("Greenhouse controller v2 run validation failed closed: entry " + i + " has invalid 'id'");
                    return MigrationResult.FAILED_CLOSED;
                }
                if (e.contains("p") && e.getTagType("p") != Tag.TAG_INT) {
                    logErr.accept("Greenhouse controller v2 run validation failed closed: entry " + i + " has non-int 'p'");
                    return MigrationResult.FAILED_CLOSED;
                }
                if (e.contains("w") && e.getTagType("w") != Tag.TAG_BYTE) {
                    logErr.accept("Greenhouse controller v2 run validation failed closed: entry " + i + " has non-byte 'w'");
                    return MigrationResult.FAILED_CLOSED;
                }
                int slot = e.getInt("s");
                if (slot < 0 || slot >= LARGE_SLOT_COUNT || seenV2[slot]) {
                    logErr.accept("Greenhouse controller v2 run validation failed closed: invalid or duplicate slot " + slot);
                    return MigrationResult.FAILED_CLOSED;
                }
                seenV2[slot] = true;
            }
            return MigrationResult.ALREADY_CURRENT;
        }
        if (ver != 0 && ver != 1) {
            logErr.accept("Greenhouse controller run migration failed closed: unsupported cmnh_gh_layout_ver=" + ver);
            return MigrationResult.FAILED_CLOSED;
        }
        if (!customData.contains(TAG_TILE_RUNS)) {
            customData.putInt(KEY_CTRL_LAYOUT_VER, LAYOUT_VERSION_SQUARE);
            return MigrationResult.MIGRATED;
        }
        if (customData.getTagType(TAG_TILE_RUNS) != Tag.TAG_LIST) {
            logErr.accept("Greenhouse controller run migration failed closed: " + TAG_TILE_RUNS + " is not a ListTag (type=" + customData.getTagType(TAG_TILE_RUNS) + ")");
            return MigrationResult.FAILED_CLOSED;
        }
        Tag rawTag = customData.get(TAG_TILE_RUNS);
        if (!(rawTag instanceof ListTag oldList)) {
            return MigrationResult.FAILED_CLOSED;
        }
        if (!oldList.isEmpty() && oldList.getElementType() != Tag.TAG_COMPOUND) {
            logErr.accept("Greenhouse controller run migration failed closed: " + TAG_TILE_RUNS + " has non-compound element type " + oldList.getElementType());
            return MigrationResult.FAILED_CLOSED;
        }
        boolean[] seenOld = new boolean[LEGACY_LARGE_SLOT_COUNT];
        boolean[] seenNew = new boolean[LARGE_SLOT_COUNT];
        ListTag newList = new ListTag();
        for (int i = 0; i < oldList.size(); i++) {
            Tag elem = oldList.get(i);
            if (!(elem instanceof CompoundTag e)) {
                logErr.accept("Greenhouse controller run migration failed closed: entry " + i + " is not a CompoundTag");
                return MigrationResult.FAILED_CLOSED;
            }
            if (!e.contains("s") || e.getTagType("s") != Tag.TAG_INT) {
                logErr.accept("Greenhouse controller run migration failed closed: entry " + i + " missing int slot key 's'");
                return MigrationResult.FAILED_CLOSED;
            }
            if (!e.contains("id") || e.getTagType("id") != Tag.TAG_STRING
                || ResourceLocation.tryParse(e.getString("id")) == null) {
                logErr.accept("Greenhouse controller run migration failed closed: entry " + i + " has invalid 'id'");
                return MigrationResult.FAILED_CLOSED;
            }
            if (e.contains("p") && e.getTagType("p") != Tag.TAG_INT) {
                logErr.accept("Greenhouse controller run migration failed closed: entry " + i + " has non-int 'p'");
                return MigrationResult.FAILED_CLOSED;
            }
            if (e.contains("w") && e.getTagType("w") != Tag.TAG_BYTE) {
                logErr.accept("Greenhouse controller run migration failed closed: entry " + i + " has non-byte 'w'");
                return MigrationResult.FAILED_CLOSED;
            }
            int oldSlot = e.getInt("s");
            if (oldSlot < 0 || oldSlot >= LEGACY_LARGE_SLOT_COUNT || seenOld[oldSlot]) {
                logErr.accept("Greenhouse controller run migration failed closed: invalid or duplicate legacy slot " + oldSlot);
                return MigrationResult.FAILED_CLOSED;
            }
            int newSlot = LEGACY_TO_SQUARE[oldSlot];
            if (newSlot < 0 || newSlot >= LARGE_SLOT_COUNT || seenNew[newSlot]) {
                logErr.accept("Greenhouse controller run migration failed closed: invalid mapped slot " + newSlot + " from " + oldSlot);
                return MigrationResult.FAILED_CLOSED;
            }
            seenOld[oldSlot] = true;
            seenNew[newSlot] = true;
            CompoundTag copied = e.copy();
            copied.putInt("s", newSlot);
            newList.add(copied);
        }
        customData.put(TAG_TILE_RUNS, newList);
        customData.putInt(KEY_CTRL_LAYOUT_VER, LAYOUT_VERSION_SQUARE);
        return MigrationResult.MIGRATED;
    }

    private static MigrationResult ensureHatchMigrated(MBDMachine hatch) {
        GlobalPos gp = machineKey(hatch);
        ITrait trait = hatch.getTraitByName("seed_in");
        if (!(trait instanceof ItemSlotCapabilityTrait itemTrait) || itemTrait.storage == null) {
            if (gp != null) RUNTIME_HATCH_FAILED_LOCKS.add(gp);
            logMigrationFailureOnce(gp, "Greenhouse planting hatch migration failed closed: missing seed_in storage");
            return MigrationResult.FAILED_CLOSED;
        }
        CompoundTag custom = hatch.getCustomData();
        if (custom != null && custom.contains(TAG_PLANTING_STATE)
            && custom.getTagType(TAG_PLANTING_STATE) == Tag.TAG_COMPOUND) {
            CompoundTag cfg = custom.getCompound(TAG_PLANTING_STATE);
            boolean hasWal = cfg.contains(KEY_MIGRATION_WAL);
            boolean lockedBadOrTrue = cfg.contains(KEY_MIGRATION_LOCKED)
                && (cfg.getTagType(KEY_MIGRATION_LOCKED) != Tag.TAG_BYTE || cfg.getBoolean(KEY_MIGRATION_LOCKED));
            if (!hasWal && !lockedBadOrTrue
                && cfg.contains(KEY_LAYOUT_VER)
                && cfg.getTagType(KEY_LAYOUT_VER) == Tag.TAG_INT
                && cfg.getInt(KEY_LAYOUT_VER) == LAYOUT_VERSION_SQUARE) {
                if (gp != null) RUNTIME_HATCH_FAILED_LOCKS.remove(gp);
                clearMigrationFailureLog(gp);
                return MigrationResult.ALREADY_CURRENT;
            }
        }
        CompoundTag working = custom == null ? new CompoundTag() : custom.copy();
        HolderLookup.Provider reg = (hatch.getLevel() != null) ? hatch.getLevel().registryAccess() : null;
        MigrationResult res = migrateHatchInventoryIfNeeded(
            itemTrait.storage,
            working,
            reg,
            persisted -> {
                hatch.setCustomData(persisted.copy());
                hatch.markDirty();
            },
            reason -> logMigrationFailureOnce(gp, reason)
        );
        if (res == MigrationResult.FAILED_CLOSED) {
            if (gp != null) RUNTIME_HATCH_FAILED_LOCKS.add(gp);
        } else {
            if (gp != null) RUNTIME_HATCH_FAILED_LOCKS.remove(gp);
            clearMigrationFailureLog(gp);
            if (res == MigrationResult.MIGRATED) {
                itemTrait.onContentsChanged();
                hatch.markDirty();
            }
        }
        return res;
    }

    private static MigrationResult ensureControllerMigrated(GlobalPos gp, MBDMultiblockMachine mb) {
        CompoundTag custom = mb.getCustomData();
        if (VERIFIED_CTRL_V2.contains(gp) && !RUNTIME_CTRL_FAILED_LOCKS.contains(gp)
            && custom != null
            && custom.contains(KEY_CTRL_LAYOUT_VER)
            && custom.getTagType(KEY_CTRL_LAYOUT_VER) == Tag.TAG_INT
            && custom.getInt(KEY_CTRL_LAYOUT_VER) == LAYOUT_VERSION_SQUARE) {
            return MigrationResult.ALREADY_CURRENT;
        }
        CompoundTag working = custom == null ? new CompoundTag() : custom.copy();
        MigrationResult res = validateAndTrackControllerMigration(gp, working);
        if (res == MigrationResult.MIGRATED) {
            mb.setCustomData(working);
            mb.markDirty();
            LIVE_CTX.remove(gp);
        }
        return res;
    }

    private static void tickPlantingHatch(ServerLevel sl, MBDMachine hatch) {
        if (ensureHatchMigrated(hatch) == MigrationResult.FAILED_CLOSED) {
            return;
        }
        int curTier = detectFormedGreenhouseTier(hatch);
        CompoundTag custom = hatch.getCustomData();
        CompoundTag prev = (custom != null && custom.contains(TAG_PLANTING_STATE, Tag.TAG_COMPOUND))
            ? custom.getCompound(TAG_PLANTING_STATE)
            : null;
        int prevCur = prev != null ? prev.getInt(KEY_CUR_TIER) : -1;
        int prevLast = prev != null ? prev.getInt(KEY_LAST_TIER) : 0;
        int nextLast = curTier > 0 ? curTier : prevLast;

        if (curTier != prevCur || nextLast != prevLast) {
            CompoundTag cfg = prev == null ? new CompoundTag() : prev.copy();
            cfg.putInt(KEY_CUR_TIER, curTier);
            cfg.putInt(KEY_LAST_TIER, nextLast);
            cfg.putInt(KEY_LAYOUT_VER, LAYOUT_VERSION_SQUARE);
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

        final boolean isServer = machine.getLevel() instanceof ServerLevel;
        boolean initialLocked;
        if (isServer) {
            MigrationResult mig = ensureHatchMigrated(machine);
            initialLocked = (mig == MigrationResult.FAILED_CLOSED) || isHatchMigrationLocked(machine);
        } else {
            initialLocked = isHatchMigrationLocked(machine);
        }

        final int[] stateRef = new int[] {
            isCurrentlyFormedWithGreenhouse(machine) ? 1 : 0,
            resolveDisplayTier(machine),
            initialLocked ? 1 : 0
        };

        // Rebind every seed_in ItemSlot through a slot-guarded handler & SlotItemHandler.
        // Because LDLib2 DataBindingBuilder only runs remoteSetter on the client, server-side
        // suppliers MUST read live server state directly (never short-circuiting on stateRef[2])
        // so recovery inside the same open UI window takes effect immediately.
        ITrait seedTraitRaw = machine.getTraitByName("seed_in");
        if (seedTraitRaw instanceof ItemSlotCapabilityTrait seedTrait && seedTrait.storage != null) {
            IntSupplier limitSup = isServer
                ? () -> allowedInsertSlotLimit(machine)
                : () -> (stateRef[2] == 1) ? 0 : allowedInsertSlotLimit(machine);
            BooleanSupplier lockSup = isServer
                ? () -> isHatchMigrationLocked(machine)
                : () -> (stateRef[2] == 1) || isHatchMigrationLocked(machine);
            BooleanSupplier readySup = isServer
                ? () -> ensureHatchReadyForMutation(machine)
                : () -> (stateRef[2] != 1) && !isHatchMigrationLocked(machine);
            IItemHandlerModifiable bounded = wrapPlantingItemHandler(limitSup, lockSup, readySup, seedTrait.storage);
            for (TileSlot ts : TILE_SLOTS) {
                final int slotIdx = ts.index();
                ui.selectId("seed_in_" + slotIdx, ItemSlot.class).forEach(slot ->
                    slot.bind(createGuardedPlantingSlot(bounded, slotIdx, limitSup, lockSup, readySup))
                );
            }
        }

        applyPlantingDiscLayout(ui, stateRef[0] == 1, stateRef[1], stateRef[2] == 1);

        ui.selectId("planting_hatch_ui_hint", Label.class).forEach(hintLbl -> {
            var packedSync = DataBindingBuilder.intValS2C(() -> {
                boolean lockedNow = (machine.getLevel() instanceof ServerLevel)
                    ? !ensureHatchReadyForMutation(machine)
                    : isHatchMigrationLocked(machine);
                int lockedBit = lockedNow ? 1 : 0;
                int formedBit = detectFormedGreenhouseTier(machine) > 0 ? 1 : 0;
                int dispTier = resolveDisplayTier(machine);
                return (lockedBit << 5) | (formedBit << 4) | (dispTier & 0xF);
            }).remoteSetter(packed -> {
                int l = (packed >>> 5) & 1;
                int f = (packed >>> 4) & 1;
                int t = packed & 0xF;
                if (l != stateRef[2] || f != stateRef[0] || t != stateRef[1]) {
                    stateRef[2] = l;
                    stateRef[0] = f;
                    stateRef[1] = t;
                    applyPlantingDiscLayout(ui, f == 1, t, l == 1);
                }
            }).build();
            hintLbl.addSyncValue(packedSync.getSyncValue());
            hintLbl.bindDataSource(SupplierDataSource.of(() ->
                Component.literal(formatPlantingHint(stateRef[0] == 1, stateRef[1], stateRef[2] == 1))
            ));
        });
    }

    public static String formatPlantingBanner(boolean locked) {
        if (locked) {
            return "§c种植仓迁移数据异常，已只读锁定并停止运行";
        }
        return "§7未接入成型的星穹温室";
    }

    private static void applyPlantingDiscLayout(UI ui, boolean formed, int dispTier, boolean locked) {
        int maxR = maxRadiusForTier(dispTier);
        boolean showGrid = !locked && dispTier > 0;
        ui.selectId("planting_unformed_box").forEach(box ->
            box.lss("display", showGrid ? "none" : "flex", StyleOrigin.INLINE)
        );
        ui.selectId("planting_unformed_lbl", Label.class).forEach(lbl ->
            lbl.setText(Component.literal(formatPlantingBanner(locked)))
        );
        ui.selectId("planting_disc_panel").forEach(panel ->
            panel.lss("display", showGrid ? "flex" : "none", StyleOrigin.INLINE)
        );
        for (int gy = -4; gy <= 4; gy++) {
            boolean rowVis = showGrid && Math.abs(gy) <= maxR;
            ui.selectId("planting_row_" + (gy + 4)).forEach(row ->
                row.lss("display", rowVis ? "flex" : "none", StyleOrigin.INLINE)
            );
        }
        for (TileSlot ts : TILE_SLOTS) {
            boolean slotVis = showGrid && ts.minGhTier() <= dispTier;
            ui.selectId("seed_in_" + ts.index(), ItemSlot.class).forEach(slot -> {
                slot.lss("display", slotVis ? "flex" : "none", StyleOrigin.INLINE);
                slot.setActive(slotVis);
            });
        }
    }

    public static String formatPlantingHint(boolean formed, int dispTier, boolean locked) {
        if (locked) {
            return "§7修复异常存档数据后将自动恢复操作";
        }
        if (dispTier <= 0) {
            return "§e装入星穹温室成型后自动展开槽位";
        }
        String tierLabel = switch (dispTier) {
            case 1 -> "§a小型 25 格";
            case 2 -> "§b中型 49 格";
            default -> "§d大型 81 格";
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

            int dur = Math.max(20, rec.duration > 0 ? rec.duration : 600);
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

        if (ensureControllerMigrated(gp, mb) == MigrationResult.FAILED_CLOSED
            || ensureHatchMigrated(plantingHatch) == MigrationResult.FAILED_CLOSED) {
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
        if ((sl.getGameTime() % 40L) == 0L && !RUNTIME_CTRL_FAILED_LOCKS.contains(gp)) {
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
        copy.putInt(KEY_CTRL_LAYOUT_VER, LAYOUT_VERSION_SQUARE);
        mb.setCustomData(copy);
    }
}
