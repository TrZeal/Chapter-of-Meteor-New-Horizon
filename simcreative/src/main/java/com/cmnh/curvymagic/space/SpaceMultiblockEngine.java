package com.cmnh.curvymagic.space;

import com.cmnh.curvymagic.CurvyMagicMod;
import com.lowdragmc.lowdraglib2.gui.ui.UI;
import com.lowdragmc.lowdraglib2.gui.ui.event.UIEvents;
import com.lowdragmc.mbd2.api.machine.IMachine;
import com.lowdragmc.mbd2.api.machine.IMultiPart;
import com.lowdragmc.mbd2.common.machine.MBDMachine;
import com.lowdragmc.mbd2.common.machine.MBDMultiblockMachine;
import com.lowdragmc.mbd2.common.machine.definition.config.event.MachineRemovedEvent;
import com.lowdragmc.mbd2.common.machine.definition.config.event.MachineTickEvent;
import com.lowdragmc.mbd2.common.machine.definition.config.event.MachineUIEvent;
import com.lowdragmc.mbd2.common.trait.ITrait;
import com.lowdragmc.mbd2.common.trait.fluid.FluidTankCapabilityTrait;
import com.lowdragmc.mbd2.common.trait.forgeenergy.ForgeEnergyCapabilityTrait;
import com.lowdragmc.mbd2.common.trait.item.ItemSlotCapabilityTrait;
import com.lowdragmc.mbd2.integration.arsnouveau.trait.SourceStorageCapabilityTrait;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.TreeSet;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.CopyOnWriteArrayList;
import javax.annotation.Nullable;
import net.minecraft.nbt.ByteArrayTag;
import net.minecraft.nbt.IntArrayTag;
import net.minecraft.nbt.LongArrayTag;
import net.minecraft.nbt.StringTag;
import net.minecraft.core.BlockPos;
import net.minecraft.core.GlobalPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.TagKey;
import net.minecraft.world.Containers;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.material.Fluid;
import net.minecraft.world.level.material.Fluids;
import net.minecraft.world.level.saveddata.SavedData;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.common.util.FakePlayer;
import net.neoforged.neoforge.event.entity.player.PlayerInteractEvent;
import net.neoforged.neoforge.event.level.BlockEvent;
import net.neoforged.neoforge.event.level.ChunkEvent;
import net.neoforged.neoforge.event.level.LevelEvent;
import net.neoforged.neoforge.event.server.ServerStartedEvent;
import net.neoforged.neoforge.event.server.ServerStoppingEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent;
import net.neoforged.neoforge.fluids.FluidStack;
import net.neoforged.neoforge.fluids.capability.IFluidHandler;
import net.neoforged.neoforge.items.IItemHandler;

/**
 * Shared 64-bit FE transactional batch execution engine for CMNH v0.2.0 MBD2 multiblocks:
 * <ul>
 *   <li>Space / Stellar 4: {@code cmnh:deep_space_listening_station} (L1), {@code cmnh:moon_rabbit_pounding_table} (L2),
 *       {@code cmnh:solar_sail_weaving_mill} (M3), {@code cmnh:starfire_stellar_furnace} (G1)</li>
 *   <li>Light / Medium 6 (M2.3): {@code cmnh:relic_appraisal_table} (D1), {@code cmnh:peach_prefab_workshop} (L3),
 *       {@code cmnh:heavy_oil_press} (T1), {@code cmnh:bookwyrm_print_house} (L5),
 *       {@code cmnh:spirit_casting_altar} (W2), {@code cmnh:magnetic_precision_works} (D2)</li>
 * </ul>
 *
 * <p>Conservation &amp; safety guarantees (inheriting M2.1 0.14.4 ironclad rules):</p>
 * <ul>
 *   <li>64-bit {@code long} FE throughput simulation &amp; actual extraction accounting; unique {@code batchId} per batch.</li>
 *   <li>Strict non-overlapping {@code consume + keep} accounting with physical {@code keep} escrow inside job NBT
 *       during processing and exact return upon completion, abort, or non-cancelable machine removal.</li>
 *   <li>Optional pure-item filter ({@code rejectModifiedInputs}) rejecting any stack with non-empty DataComponentPatch.</li>
 *   <li>Full support for item, fluid, Ars Nouveau Source, and reserved Mana inputs with transactional rollback.</li>
 *   <li>Before/after slot read-back verification on every extraction &amp; insertion, immediate break on uncertain
 *       cross-slot state, {@code "Unverified": true} audit-hold records, Write-Ahead persistence (WAL) before
 *       issuing refunds/outputs, and non-cancelable {@link MachineRemovedEvent} settlement.</li>
 * </ul>
 */
public final class SpaceMultiblockEngine {
    // Space / Stellar 4 (M1)
    public static final ResourceLocation ID_DEEP_SPACE =
        ResourceLocation.fromNamespaceAndPath("cmnh", "deep_space_listening_station");
    public static final ResourceLocation ID_MOON_RABBIT =
        ResourceLocation.fromNamespaceAndPath("cmnh", "moon_rabbit_pounding_table");
    public static final ResourceLocation ID_SAIL_MILL =
        ResourceLocation.fromNamespaceAndPath("cmnh", "solar_sail_weaving_mill");
    public static final ResourceLocation ID_STELLAR_FURNACE =
        ResourceLocation.fromNamespaceAndPath("cmnh", "starfire_stellar_furnace");

    // Light / Medium 6 (M2.3)
    public static final ResourceLocation ID_RELIC_APPRAISAL =
        ResourceLocation.fromNamespaceAndPath("cmnh", "relic_appraisal_table");
    public static final ResourceLocation ID_PEACH_PREFAB =
        ResourceLocation.fromNamespaceAndPath("cmnh", "peach_prefab_workshop");
    public static final ResourceLocation ID_HEAVY_OIL_PRESS =
        ResourceLocation.fromNamespaceAndPath("cmnh", "heavy_oil_press");
    public static final ResourceLocation ID_BOOKWYRM_PRINT =
        ResourceLocation.fromNamespaceAndPath("cmnh", "bookwyrm_print_house");
    public static final ResourceLocation ID_SPIRIT_CASTING =
        ResourceLocation.fromNamespaceAndPath("cmnh", "spirit_casting_altar");
    public static final ResourceLocation ID_MAGNETIC_WORKS =
        ResourceLocation.fromNamespaceAndPath("cmnh", "magnetic_precision_works");

    // Late-game Magical Industry Tower (M2.4)
    public static final ResourceLocation ID_ASTRAL_MANA_TOWER =
        ResourceLocation.fromNamespaceAndPath("cmnh", "astral_mana_tower");
    public static final String ID_W4_AUTHORIZE_BTN = "cmnh_w4_authorize_btn";

    private static final Set<ResourceLocation> KNOWN_CONTROLLERS = Set.of(
        ID_DEEP_SPACE, ID_MOON_RABBIT, ID_SAIL_MILL, ID_STELLAR_FURNACE,
        ID_RELIC_APPRAISAL, ID_PEACH_PREFAB, ID_HEAVY_OIL_PRESS,
        ID_BOOKWYRM_PRINT, ID_SPIRIT_CASTING, ID_MAGNETIC_WORKS,
        ID_ASTRAL_MANA_TOWER
    );

    public static final int STATUS_UNFORMED = 0;
    public static final int STATUS_IDLE = 1;
    public static final int STATUS_RUNNING = 2;
    public static final int STATUS_POWER_PAUSED = 3;
    public static final int STATUS_OUTPUT_FULL = 4;
    public static final int STATUS_WRONG_DIM = 5;
    public static final int STATUS_LOCK_BROKEN = 6;
    public static final int STATUS_KEEP_RETURN_BLOCKED = 7;
    public static final int STATUS_AWAITING_AUTH = 8;

    public static final String NBT_W4_AUTH = "CmnhW4Auth";
    public static final String NBT_PENDING_LEDGER = "CmnhPendingLedgerCompletions";

    public static final String NBT_JOB = "CmnhSpaceJob";
    public static final String NBT_INSTANCE_ID = "CmnhSpaceInstanceId";
    public static final String NBT_BATCH_ID = "BatchId";
    private static final String NBT_RECIPE_ID = "RecipeId";
    private static final String NBT_PROGRESS = "Progress";
    private static final String NBT_DURATION = "Duration";
    private static final String NBT_FE_PER_TICK = "FePerTick";
    private static final String NBT_FE_PAID = "FePaid";
    private static final String NBT_LENS_BOOSTED = "LensBoosted";
    private static final String NBT_OUTPUT_WAITING = "OutputWaiting";
    private static final String NBT_PENDING_OUTPUTS = "PendingOutputs";
    private static final String NBT_ESCROWED_KEEP = "EscrowedKeepItems";
    public static final String NBT_STAGING = "CmnhSpaceStaging";
    public static final String NBT_STAGED_INPUTS = "StagedInputItems";
    public static final String NBT_STAGED_KEEP = "StagedKeepItems";
    public static final String NBT_STAGED_FLUIDS = "StagedFluids";
    public static final String NBT_STAGED_SOURCE = "StagedSource";
    public static final String NBT_STAGED_MANA = "StagedMana";
    public static final String NBT_PENDING_FE_TICK = "CmnhPendingFeTick";
    public static final String NBT_APPLIED_TX_IDS = "AppliedFaultTxIds";
    public static final String NBT_REFUND_ITEMS = "PendingInputRefundItems";
    public static final String NBT_REFUND_FLUIDS = "PendingInputRefundFluids";
    public static final String NBT_REFUND_SOURCE = "PendingInputRefundSource";
    public static final String NBT_REFUND_MANA = "PendingInputRefundMana";
    public static final String NBT_UNVERIFIED_FLUIDS = "UnverifiedRefundFluids";
    public static final String NBT_UNVERIFIED_SOURCE = "UnverifiedRefundSource";
    public static final String NBT_UNVERIFIED_MANA = "UnverifiedRefundMana";
    public static final String NBT_UNVERIFIED_ENERGY = "UnverifiedEnergyAudit";
    public static final String NBT_LOCK_BROKEN = "CmnhSpaceLockBroken";
    public static final String NBT_UNVERIFIED = "Unverified";

    // ── Public port & storage abstractions (shared between live MBD2 and offline JVM tests) ──

    public interface FluidPort {
        int getTanks();
        FluidStack getFluidInTank(int tank);
        FluidStack drain(FluidStack resource, IFluidHandler.FluidAction action);
        int fill(FluidStack resource, IFluidHandler.FluidAction action);
        void markDirty();
    }

    public interface SourcePort {
        int getSource();
        int getMaxSource();
        int extractSource(int amount, boolean simulate);
        int receiveSource(int amount, boolean simulate);
        void markDirty();
    }

    public interface ManaPort {
        int getMana();
        int getMaxMana();
        int extractMana(int amount, boolean simulate);
        int receiveMana(int amount, boolean simulate);
        void markDirty();
    }

    public interface EnergyPort {
        long getEnergyStored();
        long getMaxEnergyStored();
        long extractEnergy(long maxExtract, boolean simulate);
        void markDirty();
    }

    public interface StateStore {
        @Nullable CompoundTag getCustomData();
        void setCustomData(CompoundTag tag);
        void markDirty();
        default String dimensionId() { return "minecraft:overworld"; }
    }

    /** Dimension + BlockPos composite identity key isolating all in-memory caches, latches, and fault journals. */
    public record MachineKey(String dimensionId, BlockPos pos) {
        public MachineKey {
            dimensionId = dimensionId != null ? dimensionId : "minecraft:overworld";
            pos = pos.immutable();
        }
    }

    /**
     * Unified multiblock part inspection adapter shared between live MBD2 controllers and offline JVM tests
     * so production {@code PART_CACHE} lightweight identity checks and rebuild paths execute identically in both.
     */
    public interface MultiblockPartSource {
        Object controllerIdentity();
        boolean isFormed();
        boolean isControllerValid();
        boolean isControllerChunkLoaded();
        @Nullable Object liveControllerBlockEntity();
        @Nullable Object liveControllerMachine();
        /** Lightweight identity inspection called on cache hits (NEVER constructs capability wrappers). */
        List<PartIdentitySnapshot> inspectPartIdentities();
        /** Heavy capability wrapper builder called ONLY on cache miss / rebuild. */
        PartCapabilityBundle buildPartCapabilities(PartIdentitySnapshot identity);
        void appendControllerPorts(List<IItemHandler> catalystHandlers, List<EnergyPort> energyInputs);
    }

    public record PartIdentitySnapshot(
        Object partIdentity,
        BlockPos partPos,
        boolean partValid,
        boolean sameLevel,
        boolean chunkLoaded,
        @Nullable Object liveBlockEntity,
        boolean blockEntityRemoved,
        @Nullable Object liveMachineAtBe
    ) {
        public boolean isLiveAndOwned() {
            return partValid
                && sameLevel
                && chunkLoaded
                && liveBlockEntity != null
                && !blockEntityRemoved
                && liveMachineAtBe == partIdentity;
        }
    }

    public record PartCapabilityBundle(
        @Nullable IItemHandler itemInput,
        @Nullable IItemHandler itemOutput,
        @Nullable FluidPort fluidInput,
        @Nullable SourcePort sourceInput,
        @Nullable ManaPort manaInput,
        @Nullable EnergyPort energyInput
    ) {
        public static final PartCapabilityBundle EMPTY = new PartCapabilityBundle(null, null, null, null, null, null);
    }

    public record CollectedParts(
        Object controllerIdentity,
        @Nullable Object controllerBlockEntity,
        List<Object> partIdentities,
        List<Object> partBlockEntities,
        boolean allPartsValid,
        List<IItemHandler> itemInputs,
        List<IItemHandler> catalystHandlers,
        List<IItemHandler> itemOutputs,
        List<FluidPort> fluidInputs,
        List<SourcePort> sourceInputs,
        List<ManaPort> manaInputs,
        List<EnergyPort> energyInputs
    ) {
        public static final CollectedParts EMPTY_INVALID = new CollectedParts(
            new Object(), null, List.of(), List.of(), false,
            List.of(), List.of(), List.of(), List.of(), List.of(), List.of(), List.of()
        );

        boolean matchesLive(MultiblockPartSource source) {
            if (!allPartsValid) return false;
            if (source.controllerIdentity() != controllerIdentity) return false;
            if (!source.isFormed() || !source.isControllerValid() || !source.isControllerChunkLoaded()) return false;
            Object ctrlBe = source.liveControllerBlockEntity();
            if (ctrlBe == null || ctrlBe != controllerBlockEntity) return false;
            if (source.liveControllerMachine() != controllerIdentity) return false;
            List<PartIdentitySnapshot> liveParts = source.inspectPartIdentities();
            if (liveParts.size() != partIdentities.size()) return false;
            for (int i = 0; i < liveParts.size(); i++) {
                PartIdentitySnapshot ps = liveParts.get(i);
                if (!ps.isLiveAndOwned()) return false;
                if (ps.partIdentity() != partIdentities.get(i)) return false;
                if (ps.liveBlockEntity() != partBlockEntities.get(i)) return false;
            }
            return true;
        }
    }

    /** Single idempotent fault transaction keyed by unique persistent {@code txId}. */
    private record PendingFaultTx(
        String txId,
        @Nullable ActiveJob jobSnapshot,
        long extraUnverifiedEnergy,
        List<RefundItemEntry> items,
        List<FluidStack> validFluids,
        List<FluidStack> unverifiedFluids,
        int validSource,
        int unverifiedSource,
        int validMana,
        int unverifiedMana,
        boolean clearStaging,
        boolean clearPendingFeTick,
        boolean lockBroken
    ) {}

    /** Instance-scoped ownership key binding every in-memory fault journal and runtime lock strictly to one controller instance. */
    public record OwnerKey(MachineKey machineKey, String instanceId) {
        public OwnerKey {
            instanceId = instanceId != null ? instanceId : "";
        }
    }

    /** Pre-extraction real item/keep/fluid/source/mana snapshot persisted into {@code CmnhSpaceStaging} BEFORE touching any hatch. */
    private record PlannedStartSnapshot(
        List<ItemStack> inputItems,
        List<ItemStack> keepItems,
        List<FluidStack> fluids,
        int source,
        int mana
    ) {}

    /**
     * Per-(MachineKey, ownerInstanceId) in-memory fault recovery journal keyed by unique {@code txId}:
     * strictly isolated to its owning controller instance (blank or replaced machines NEVER inherit old ledgers).
     */
    private static final class PendingFaultJournal {
        final String ownerInstanceId;
        @Nullable String ownerBatchId;
        final Map<String, PendingFaultTx> pendingTxs = new LinkedHashMap<>();
        boolean lockBroken = true;
        @Nullable StateStore lastStore;
        @Nullable HolderLookup.Provider lastRegistries;

        PendingFaultJournal(String ownerInstanceId, @Nullable String ownerBatchId) {
            this.ownerInstanceId = ownerInstanceId;
            this.ownerBatchId = ownerBatchId;
        }
    }

    /** Full component-preserving removal audit record persisted inside {@link SpaceRemovalReceiptData}. */
    public record RemovalAuditRecord(
        String settlementKey,
        String dimensionId,
        BlockPos pos,
        @Nullable String instanceId,
        @Nullable String batchId,
        List<ItemStack> unverifiedAuditItems,
        List<FluidStack> unverifiedAuditFluids,
        int unverifiedAuditSource,
        int unverifiedAuditMana,
        List<FluidStack> unreturnedFluids,
        int unreturnedSource,
        int unreturnedMana,
        int skippedUnverifiedCount
    ) {}

    /** Composite map key isolating each deferred failed removal by owning server scope and unique trackingId. */
    private record PendingFailedKey(@Nullable Object serverScope, String trackingId) {}

    /** Deferred retry entry when a dying controller BE fails {@code getCustomData()} even after immediate retry. */
    private static final class PendingFailedRemoval {
        final HolderLookup.Provider registries;
        @Nullable final MinecraftServer server;
        @Nullable final Object serverScope;
        @Nullable final ServerLevel liveLevel;
        @Nullable final SpaceRemovalReceiptData explicitReceipts;
        final StateStore store;
        final String dimensionId;
        final BlockPos pos;
        final String trackingId;
        final String pendingKey;
        int attempts = 0;

        PendingFailedRemoval(
            HolderLookup.Provider registries,
            @Nullable ServerLevel liveLevel,
            @Nullable SpaceRemovalReceiptData explicitReceipts,
            @Nullable Object explicitServerScope,
            StateStore store,
            String dimensionId,
            BlockPos pos,
            String trackingId,
            String pendingKey
        ) {
            this.registries = registries;
            this.server = liveLevel != null ? liveLevel.getServer() : null;
            this.serverScope = explicitServerScope != null ? explicitServerScope : this.server;
            this.liveLevel = liveLevel;
            this.explicitReceipts = explicitReceipts;
            this.store = store;
            this.dimensionId = dimensionId;
            this.pos = pos.immutable();
            this.trackingId = trackingId;
            this.pendingKey = pendingKey;
        }
    }

    /**
     * World-level SavedData deduping non-cancelable removal handoffs AND durably persisting full
     * component-preserving {@link RemovalAuditRecord}s + unresolved read-failed removal stubs across restarts.
     */
    public static final class SpaceRemovalReceiptData extends SavedData {
        private static final String DATA_NAME = "cmnh_space_removal_receipts";
        private final Set<String> settledKeys = new LinkedHashSet<>();
        private final Map<String, RemovalAuditRecord> auditRecords = new LinkedHashMap<>();
        private final Map<String, String> pendingFailedStubs = new LinkedHashMap<>();
        private final Map<String, PendingLedgerCompletion> persistedPendingLedgers = new LinkedHashMap<>();

        private SpaceRemovalReceiptData() {}

        public static SpaceRemovalReceiptData createForTest() {
            return new SpaceRemovalReceiptData();
        }

        public static SpaceRemovalReceiptData get(ServerLevel level) {
            return level.getServer().overworld().getDataStorage().computeIfAbsent(
                new Factory<>(SpaceRemovalReceiptData::new, SpaceRemovalReceiptData::load),
                DATA_NAME
            );
        }

        public static SpaceRemovalReceiptData load(CompoundTag tag, HolderLookup.Provider registries) {
            SpaceRemovalReceiptData data = new SpaceRemovalReceiptData();
            if (tag.contains("SettledKeys", Tag.TAG_LIST)) {
                ListTag list = tag.getList("SettledKeys", Tag.TAG_STRING);
                for (int i = 0; i < list.size(); i++) {
                    String s = list.getString(i);
                    if (!s.isEmpty()) data.settledKeys.add(s);
                }
            }
            if (tag.contains("AuditRecords", Tag.TAG_LIST)) {
                ListTag list = tag.getList("AuditRecords", Tag.TAG_COMPOUND);
                for (int i = 0; i < list.size(); i++) {
                    CompoundTag r = list.getCompound(i);
                    String sk = r.getString("SettlementKey");
                    if (sk.isEmpty()) continue;
                    String dim = r.getString("Dimension");
                    BlockPos bp = BlockPos.of(r.getLong("Pos"));
                    String inst = r.contains("InstanceId", Tag.TAG_STRING) ? r.getString("InstanceId") : null;
                    String bid = r.contains("BatchId", Tag.TAG_STRING) ? r.getString("BatchId") : null;
                    List<ItemStack> unvItems = readRawItemList(registries, r, "UnverifiedItems");
                    List<FluidStack> unvFluids = readFluidListField(registries, r, "UnverifiedFluids");
                    int unvSrc = readIntField(r, "UnverifiedSource");
                    int unvMana = readIntField(r, "UnverifiedMana");
                    List<FluidStack> unrFluids = readFluidListField(registries, r, "UnreturnedFluids");
                    int unrSrc = readIntField(r, "UnreturnedSource");
                    int unrMana = readIntField(r, "UnreturnedMana");
                    int skipped = readIntField(r, "SkippedUnverified");
                    data.auditRecords.put(sk, new RemovalAuditRecord(
                        sk, dim, bp, inst, bid,
                        List.copyOf(unvItems), List.copyOf(unvFluids), unvSrc, unvMana,
                        List.copyOf(unrFluids), unrSrc, unrMana, skipped
                    ));
                }
            }
            if (tag.contains("PendingFailedRemovals", Tag.TAG_COMPOUND)) {
                CompoundTag pMap = tag.getCompound("PendingFailedRemovals");
                for (String k : pMap.getAllKeys()) {
                    data.pendingFailedStubs.put(k, pMap.getString(k));
                }
            }
            if (tag.contains("PendingLedgerCompletions", Tag.TAG_LIST)) {
                ListTag pList = tag.getList("PendingLedgerCompletions", Tag.TAG_COMPOUND);
                for (int i = 0; i < pList.size(); i++) {
                    PendingLedgerCompletion plc = PendingLedgerCompletion.fromTag(pList.getCompound(i));
                    if (plc != null) {
                        data.persistedPendingLedgers.put(plc.dedupKey(), plc);
                    }
                }
            }
            return data;
        }

        @Override
        public synchronized CompoundTag save(CompoundTag tag, HolderLookup.Provider registries) {
            ListTag sList = new ListTag();
            for (String s : settledKeys) {
                sList.add(StringTag.valueOf(s));
            }
            tag.put("SettledKeys", sList);

            if (!auditRecords.isEmpty()) {
                ListTag aList = new ListTag();
                for (RemovalAuditRecord rec : auditRecords.values()) {
                    CompoundTag r = new CompoundTag();
                    r.putString("SettlementKey", rec.settlementKey());
                    r.putString("Dimension", rec.dimensionId());
                    r.putLong("Pos", rec.pos().asLong());
                    if (rec.instanceId() != null && !rec.instanceId().isEmpty()) r.putString("InstanceId", rec.instanceId());
                    if (rec.batchId() != null && !rec.batchId().isEmpty()) r.putString("BatchId", rec.batchId());
                    writeRawItemList(registries, r, "UnverifiedItems", rec.unverifiedAuditItems());
                    applyFluidListToTag(registries, r, "UnverifiedFluids", rec.unverifiedAuditFluids());
                    if (rec.unverifiedAuditSource() > 0) r.putInt("UnverifiedSource", rec.unverifiedAuditSource());
                    if (rec.unverifiedAuditMana() > 0) r.putInt("UnverifiedMana", rec.unverifiedAuditMana());
                    applyFluidListToTag(registries, r, "UnreturnedFluids", rec.unreturnedFluids());
                    if (rec.unreturnedSource() > 0) r.putInt("UnreturnedSource", rec.unreturnedSource());
                    if (rec.unreturnedMana() > 0) r.putInt("UnreturnedMana", rec.unreturnedMana());
                    if (rec.skippedUnverifiedCount() > 0) r.putInt("SkippedUnverified", rec.skippedUnverifiedCount());
                    aList.add(r);
                }
                tag.put("AuditRecords", aList);
            }

            if (!pendingFailedStubs.isEmpty()) {
                CompoundTag pMap = new CompoundTag();
                for (Map.Entry<String, String> e : pendingFailedStubs.entrySet()) {
                    pMap.putString(e.getKey(), e.getValue());
                }
                tag.put("PendingFailedRemovals", pMap);
            }
            if (!persistedPendingLedgers.isEmpty()) {
                ListTag lList = new ListTag();
                for (PendingLedgerCompletion plc : persistedPendingLedgers.values()) {
                    lList.add(plc.toTag());
                }
                tag.put("PendingLedgerCompletions", lList);
            }
            return tag;
        }

        public synchronized boolean isSettled(String key) {
            return settledKeys.contains(key);
        }

        public synchronized boolean markSettled(String key) {
            boolean added = settledKeys.add(key);
            if (added) {
                while (settledKeys.size() > 4096) {
                    var it = settledKeys.iterator();
                    it.next();
                    it.remove();
                }
                setDirty();
            }
            return added;
        }

        public synchronized void putAuditRecord(RemovalAuditRecord rec) {
            if (rec == null || rec.settlementKey() == null || rec.settlementKey().isEmpty()) return;
            auditRecords.put(rec.settlementKey(), rec);
            while (auditRecords.size() > 1024) {
                var it = auditRecords.entrySet().iterator();
                it.next();
                it.remove();
            }
            setDirty();
        }

        @Nullable
        public synchronized RemovalAuditRecord getAuditRecord(String settlementKey) {
            return auditRecords.get(settlementKey);
        }

        public synchronized Map<String, RemovalAuditRecord> getAllAuditRecords() {
            return Map.copyOf(auditRecords);
        }

        public synchronized void recordPendingFailedRemoval(String pendingKey, String reason) {
            pendingFailedStubs.put(pendingKey, reason != null ? reason : "read_failed");
            setDirty();
        }

        public synchronized void clearPendingFailedRemoval(String pendingKey) {
            if (pendingFailedStubs.remove(pendingKey) != null) {
                setDirty();
            }
        }

        public synchronized Map<String, String> getPendingFailedStubs() {
            return Map.copyOf(pendingFailedStubs);
        }

        public synchronized void putPendingLedgerCompletion(PendingLedgerCompletion plc) {
            if (plc == null) return;
            if (persistedPendingLedgers.putIfAbsent(plc.dedupKey(), plc) == null) {
                setDirty();
            }
        }

        public synchronized void removePendingLedgerCompletion(String dedupKey) {
            if (dedupKey != null && persistedPendingLedgers.remove(dedupKey) != null) {
                setDirty();
            }
        }

        public synchronized List<PendingLedgerCompletion> getPendingLedgerCompletions() {
            return List.copyOf(persistedPendingLedgers.values());
        }

        public synchronized int getPendingLedgerCount() {
            return persistedPendingLedgers.size();
        }
    }

    @FunctionalInterface
    public interface CompletionHook {
        void onBatchCompleted(
            ResourceLocation machineId,
            String recipeId,
            String batchId,
            @Nullable ServerLevel level,
            BlockPos pos
        );
    }

    // ── Recipe & state records ──

    public record ItemRequirement(String spec, int count) {
        public boolean isTag() {
            return spec != null && spec.startsWith("#");
        }

        public boolean matches(ItemStack stack) {
            return matches(stack, false);
        }

        public boolean matches(ItemStack stack, boolean rejectModified) {
            if (stack == null || stack.isEmpty() || spec == null || spec.isEmpty()) return false;
            if (rejectModified && !stack.isComponentsPatchEmpty()) return false;
            if (isTag()) {
                ResourceLocation tagRl = ResourceLocation.tryParse(spec.substring(1));
                if (tagRl == null) return false;
                return stack.is(TagKey.create(Registries.ITEM, tagRl));
            }
            ResourceLocation itemRl = ResourceLocation.tryParse(spec);
            if (itemRl == null) return false;
            return itemRl.equals(BuiltInRegistries.ITEM.getKey(stack.getItem()));
        }
    }

    public record FluidRequirement(String fluidId, int amountMb) {
        /** Unified pure-fluid predicate shared by pre-check, staging snapshot, and execution drain (P2-1). */
        public boolean matches(FluidStack stack) {
            if (stack == null || stack.isEmpty() || fluidId == null || fluidId.isEmpty()) return false;
            if (!stack.getComponentsPatch().isEmpty()) return false;
            ResourceLocation rl = ResourceLocation.tryParse(fluidId);
            if (rl == null) return false;
            return rl.equals(BuiltInRegistries.FLUID.getKey(stack.getFluid()));
        }
    }

    public record OutputItem(String itemId, int count) {
        public boolean isValidRegisteredItem() {
            if (itemId == null || itemId.isEmpty() || count <= 0) return false;
            ResourceLocation rl = ResourceLocation.tryParse(itemId);
            if (rl == null || !BuiltInRegistries.ITEM.containsKey(rl)) return false;
            Item item = BuiltInRegistries.ITEM.get(rl);
            return item != Items.AIR;
        }

        public ItemStack createSingleTemplate() {
            if (!isValidRegisteredItem()) return ItemStack.EMPTY;
            ResourceLocation rl = ResourceLocation.tryParse(itemId);
            if (rl == null) return ItemStack.EMPTY;
            Item item = BuiltInRegistries.ITEM.get(rl);
            return new ItemStack(item, 1);
        }

        public ItemStack createStack() {
            if (!isValidRegisteredItem()) return ItemStack.EMPTY;
            ResourceLocation rl = ResourceLocation.tryParse(itemId);
            if (rl == null) return ItemStack.EMPTY;
            Item item = BuiltInRegistries.ITEM.get(rl);
            return new ItemStack(item, count);
        }
    }

    public record EscrowedKeep(ItemStack stack, boolean fromCatalyst) {
        public EscrowedKeep copy() {
            return new EscrowedKeep(stack.copy(), fromCatalyst);
        }
    }

    public record RefundItemEntry(ItemStack stack, @Nullable CompoundTag rawCorruptTag, boolean unverified) {
        public boolean isCorrupted() {
            return rawCorruptTag != null && (stack == null || stack.isEmpty());
        }

        public boolean isUnverified() {
            return unverified && !isCorrupted();
        }

        public boolean isAutoRepayable() {
            return !isCorrupted() && !unverified && stack != null && !stack.isEmpty();
        }

        public static RefundItemEntry ofValid(ItemStack s) {
            return new RefundItemEntry(s.copy(), null, false);
        }

        public static RefundItemEntry ofUnverified(ItemStack s) {
            return new RefundItemEntry(s.copy(), null, true);
        }

        public static RefundItemEntry ofCorrupted(CompoundTag raw) {
            return new RefundItemEntry(ItemStack.EMPTY, raw.copy(), false);
        }

        public RefundItemEntry copy() {
            if (isCorrupted()) return ofCorrupted(rawCorruptTag);
            return unverified ? ofUnverified(stack) : ofValid(stack);
        }
    }

    public record SpaceRecipe(
        String id,
        ResourceLocation machineId,
        @Nullable String requiredDimension,
        List<ItemRequirement> consumedItems,
        List<ItemRequirement> catalystItems,
        List<ItemRequirement> keptItems,
        List<FluidRequirement> consumedFluids,
        int consumedSource,
        int consumedMana,
        List<OutputItem> outputs,
        long fePerTick,
        int durationTicks,
        boolean rejectModifiedInputs,
        @Nullable String speedCatalystSpec,
        int boostedDurationTicks,
        boolean requiresAuthorizedInitiator
    ) {
        public SpaceRecipe(
            String id,
            ResourceLocation machineId,
            @Nullable String requiredDimension,
            List<ItemRequirement> consumedItems,
            List<ItemRequirement> catalystItems,
            List<ItemRequirement> keptItems,
            List<FluidRequirement> consumedFluids,
            int consumedSource,
            int consumedMana,
            List<OutputItem> outputs,
            long fePerTick,
            int durationTicks,
            boolean rejectModifiedInputs,
            @Nullable String speedCatalystSpec,
            int boostedDurationTicks
        ) {
            this(id, machineId, requiredDimension, consumedItems, catalystItems, keptItems,
                consumedFluids, consumedSource, consumedMana, outputs, fePerTick, durationTicks,
                rejectModifiedInputs, speedCatalystSpec, boostedDurationTicks, false);
        }
    }

    public record SpaceMachineStatus(
        boolean formed,
        int statusCode,
        int progressTicks,
        int durationTicks,
        long energyCur,
        long energyMax,
        long energyMaxExtract,
        long fePerTick,
        long totalFePaid,
        long totalFeRequired,
        boolean lensBoosted,
        String activeRecipeId,
        int sourceCur,
        int sourceMax,
        boolean lockBroken,
        boolean hasPendingRefunds,
        int manaCur,
        int manaMax,
        String authOwnerKey,
        String authOwnerName
    ) {
        public SpaceMachineStatus(
            boolean formed,
            int statusCode,
            int progressTicks,
            int durationTicks,
            long energyCur,
            long energyMax,
            long energyMaxExtract,
            long fePerTick,
            long totalFePaid,
            long totalFeRequired,
            boolean lensBoosted,
            String activeRecipeId,
            int sourceCur,
            int sourceMax,
            boolean lockBroken,
            boolean hasPendingRefunds
        ) {
            this(formed, statusCode, progressTicks, durationTicks, energyCur, energyMax, energyMaxExtract,
                fePerTick, totalFePaid, totalFeRequired, lensBoosted, activeRecipeId, sourceCur, sourceMax,
                lockBroken, hasPendingRefunds, 0, 0, "", "");
        }

        public static final SpaceMachineStatus EMPTY = new SpaceMachineStatus(
            false, STATUS_UNFORMED, 0, 1, 0L, 0L, 0L, 0L, 0L, 0L, false, "", 0, 0, false, false, 0, 0, "", ""
        );

        /** P2-1 (0.16.1): Any active/pending-delivery job is capped at 99% until outputs physically finish landing! */
        public int displayProgressPercent() {
            boolean hasJob = formed && ((activeRecipeId != null && !activeRecipeId.isEmpty()) || progressTicks > 0);
            if (!hasJob) return 0;
            int dur = Math.max(1, durationTicks);
            int prog = Math.max(0, progressTicks);
            return Math.min(99, (int) ((prog * 100L) / dur));
        }

        /** P2-1 (0.16.1): Progress bar fill capped at 0.99f while outputs/keep are still awaiting physical delivery. */
        public float displayProgressRatio() {
            boolean hasJob = formed && ((activeRecipeId != null && !activeRecipeId.isEmpty()) || progressTicks > 0);
            if (!hasJob) return 0.0f;
            int dur = Math.max(1, durationTicks);
            int prog = Math.max(0, progressTicks);
            return Math.min(0.99f, (float) prog / (float) dur);
        }
    }

    public record PendingLedgerCompletion(
        String batchId,
        String recipeId,
        String ownerKey,
        UUID initiatorUuid,
        String initiatorTeamName,
        String dimensionId,
        BlockPos pos,
        long completedAt
    ) {
        public String dedupKey() {
            return ownerKey + "|" + batchId;
        }

        CompoundTag toTag() {
            CompoundTag t = new CompoundTag();
            t.putString("BatchId", batchId);
            t.putString("RecipeId", recipeId);
            t.putString("OwnerKey", ownerKey);
            t.putString("InitiatorUuid", initiatorUuid.toString());
            t.putString("InitiatorTeamName", initiatorTeamName != null ? initiatorTeamName : "");
            t.putString("Dimension", dimensionId);
            t.putLong("Pos", pos.asLong());
            t.putLong("CompletedAt", completedAt);
            return t;
        }

        @Nullable
        static PendingLedgerCompletion fromTag(@Nullable CompoundTag t) {
            if (t == null) return null;
            String bid = t.getString("BatchId");
            String rid = t.getString("RecipeId");
            String oKey = t.getString("OwnerKey");
            String initStr = t.getString("InitiatorUuid");
            String dim = t.getString("Dimension");
            if (bid.isEmpty() || oKey.isEmpty() || initStr.isEmpty()) return null;
            try {
                return new PendingLedgerCompletion(
                    bid, rid, oKey, UUID.fromString(initStr),
                    t.getString("InitiatorTeamName"), dim, BlockPos.of(t.getLong("Pos")), t.getLong("CompletedAt")
                );
            } catch (IllegalArgumentException ignored) {
                return null;
            }
        }
    }

    private static final class DeferredLedgerRetry {
        @Nullable final ServerLevel liveLevel;
        @Nullable final SpaceRemovalReceiptData explicitReceipts;
        @Nullable final Object serverScope;
        final PendingLedgerCompletion completion;
        int attempts = 0;

        DeferredLedgerRetry(
            @Nullable ServerLevel liveLevel,
            @Nullable SpaceRemovalReceiptData explicitReceipts,
            @Nullable Object serverScope,
            PendingLedgerCompletion completion
        ) {
            this.liveLevel = liveLevel;
            this.explicitReceipts = explicitReceipts;
            this.serverScope = serverScope;
            this.completion = completion;
        }
    }

    public record W4Authorization(
        UUID initiatorUuid,
        String initiatorName,
        String ownerKey,
        String ownerDisplayName,
        long authorizedAt
    ) {}

    public record RemovalDrops(
        List<ItemStack> verifiedDrops,
        int skippedUnverifiedCount,
        int skippedCorruptedCount,
        boolean settlementFailed,
        List<FluidStack> unreturnedFluids,
        int unreturnedSource,
        int unreturnedMana,
        List<ItemStack> unverifiedAuditItems,
        List<FluidStack> unverifiedAuditFluids,
        int unverifiedAuditSource,
        int unverifiedAuditMana,
        @Nullable String settlementKey
    ) {
        public RemovalDrops(List<ItemStack> verifiedDrops, int skippedUnverifiedCount, int skippedCorruptedCount) {
            this(verifiedDrops, skippedUnverifiedCount, skippedCorruptedCount, false,
                List.of(), 0, 0, List.of(), List.of(), 0, 0, null);
        }

        public RemovalDrops(
            List<ItemStack> verifiedDrops,
            int skippedUnverifiedCount,
            int skippedCorruptedCount,
            boolean settlementFailed,
            List<FluidStack> unreturnedFluids,
            int unreturnedSource,
            int unreturnedMana
        ) {
            this(verifiedDrops, skippedUnverifiedCount, skippedCorruptedCount, settlementFailed,
                unreturnedFluids, unreturnedSource, unreturnedMana, List.of(), List.of(), 0, 0, null);
        }
    }

    private record ExtractedItem(IItemHandler handler, int slot, ItemStack stack, boolean fromCatalyst) {}
    private record ExtractedFluid(FluidPort port, FluidStack stack) {}
    private record ExtractedSource(SourcePort port, int amount) {}
    private record ExtractedMana(ManaPort port, int amount) {}
    private record SafeExtractOutcome(ItemStack confirmed, @Nullable ItemStack auditCap, boolean uncertain) {}
    private record SafeInsertOutcome(ItemStack remaining, int gained, boolean uncertain) {}
    private record SafeResourceOutcome(int remaining, int transferred, boolean uncertain) {}
    private record SafeEnergyOutcome(long confirmedDrained, long unverifiedAuditFe, boolean faulted) {}

    private record ConsumptionReceipt(
        boolean success,
        boolean uncertain,
        List<ExtractedItem> takenItems,
        List<EscrowedKeep> escrowedKeep,
        List<ExtractedFluid> takenFluids,
        List<ExtractedSource> takenSources,
        List<ExtractedMana> takenManas
    ) {}

    private static final class ActiveJob {
        String batchId = "";
        String recipeId = "";
        int progressTicks = 0;
        int durationTicks = 1;
        long fePerTick = 0L;
        long totalFePaid = 0L;
        boolean lensBoosted = false;
        boolean outputWaiting = false;
        List<OutputItem> pendingOutputs = new ArrayList<>();
        List<EscrowedKeep> escrowedKeep = new ArrayList<>();
        @Nullable UUID initiatorUuid = null;
        String authOwnerKey = "";
        String authOwnerName = "";

        long totalFeRequired() {
            return Math.max(0L, fePerTick) * (long) Math.max(1, durationTicks);
        }

        CompoundTag toTag(HolderLookup.Provider registries) {
            CompoundTag tag = new CompoundTag();
            tag.putString(NBT_BATCH_ID, batchId.isEmpty() ? UUID.randomUUID().toString() : batchId);
            tag.putString(NBT_RECIPE_ID, recipeId);
            tag.putInt(NBT_PROGRESS, progressTicks);
            tag.putInt(NBT_DURATION, Math.max(1, durationTicks));
            tag.putLong(NBT_FE_PER_TICK, Math.max(0L, fePerTick));
            tag.putLong(NBT_FE_PAID, Math.max(0L, totalFePaid));
            tag.putBoolean(NBT_LENS_BOOSTED, lensBoosted);
            tag.putBoolean(NBT_OUTPUT_WAITING, outputWaiting);
            if (initiatorUuid != null && authOwnerKey != null && !authOwnerKey.isEmpty()) {
                tag.putString("InitiatorUuid", initiatorUuid.toString());
                tag.putString("OwnerKey", authOwnerKey);
                tag.putString("InitiatorTeamName", authOwnerName != null ? authOwnerName : "");
            }
            ListTag outs = new ListTag();
            for (OutputItem out : pendingOutputs) {
                CompoundTag oTag = new CompoundTag();
                oTag.putString("id", out.itemId());
                oTag.putInt("count", out.count());
                outs.add(oTag);
            }
            tag.put(NBT_PENDING_OUTPUTS, outs);
            if (!escrowedKeep.isEmpty()) {
                ListTag keeps = new ListTag();
                for (EscrowedKeep ek : escrowedKeep) {
                    if (ek == null || ek.stack().isEmpty()) continue;
                    Tag saved = ek.stack().saveOptional(registries);
                    if (saved instanceof CompoundTag itemTag) {
                        CompoundTag wrap = new CompoundTag();
                        wrap.put("item", itemTag);
                        wrap.putBoolean("fromCatalyst", ek.fromCatalyst());
                        keeps.add(wrap);
                    }
                }
                if (!keeps.isEmpty()) {
                    tag.put(NBT_ESCROWED_KEEP, keeps);
                }
            }
            return tag;
        }

        @Nullable
        static ActiveJob fromTag(HolderLookup.Provider registries, @Nullable CompoundTag tag) {
            if (tag == null || !tag.contains(NBT_RECIPE_ID, Tag.TAG_STRING)) return null;
            String rid = tag.getString(NBT_RECIPE_ID);
            if (rid.isEmpty()) return null;
            ActiveJob job = new ActiveJob();
            job.batchId = tag.contains(NBT_BATCH_ID, Tag.TAG_STRING) && !tag.getString(NBT_BATCH_ID).isEmpty()
                ? tag.getString(NBT_BATCH_ID)
                : UUID.randomUUID().toString();
            job.recipeId = rid;
            job.progressTicks = Math.max(0, tag.getInt(NBT_PROGRESS));
            job.durationTicks = Math.max(1, tag.getInt(NBT_DURATION));
            job.fePerTick = Math.max(0L, tag.getLong(NBT_FE_PER_TICK));
            job.totalFePaid = Math.max(0L, tag.getLong(NBT_FE_PAID));
            job.lensBoosted = tag.getBoolean(NBT_LENS_BOOSTED);
            job.outputWaiting = tag.getBoolean(NBT_OUTPUT_WAITING);
            if (tag.contains("InitiatorUuid", Tag.TAG_STRING) && tag.contains("OwnerKey", Tag.TAG_STRING)) {
                try {
                    job.initiatorUuid = UUID.fromString(tag.getString("InitiatorUuid"));
                    job.authOwnerKey = tag.getString("OwnerKey");
                    job.authOwnerName = tag.getString("InitiatorTeamName");
                } catch (IllegalArgumentException ignored) {
                    job.initiatorUuid = null;
                    job.authOwnerKey = "";
                    job.authOwnerName = "";
                }
            }
            ListTag outs = tag.getList(NBT_PENDING_OUTPUTS, Tag.TAG_COMPOUND);
            for (int i = 0; i < outs.size(); i++) {
                CompoundTag oTag = outs.getCompound(i);
                String id = oTag.getString("id");
                int cnt = oTag.getInt("count");
                if (!id.isEmpty() && cnt > 0) {
                    job.pendingOutputs.add(new OutputItem(id, cnt));
                }
            }
            if (tag.contains(NBT_ESCROWED_KEEP, Tag.TAG_LIST)) {
                ListTag keeps = tag.getList(NBT_ESCROWED_KEEP, Tag.TAG_COMPOUND);
                for (int i = 0; i < keeps.size(); i++) {
                    CompoundTag wrap = keeps.getCompound(i);
                    ItemStack st = ItemStack.parseOptional(registries, wrap.getCompound("item"));
                    if (!st.isEmpty()) {
                        job.escrowedKeep.add(new EscrowedKeep(st, wrap.getBoolean("fromCatalyst")));
                    }
                }
            }
            return job;
        }
    }

    private static final Map<ResourceLocation, List<SpaceRecipe>> RECIPES = new ConcurrentHashMap<>();
    private static final Map<ResourceLocation, List<CompletionHook>> COMPLETION_HOOKS = new ConcurrentHashMap<>();
    private static final Map<GlobalPos, Integer> LAST_STATUS = new ConcurrentHashMap<>();
    private static final Map<MachineKey, CollectedParts> PART_CACHE = new ConcurrentHashMap<>();
    private static final Map<MachineKey, Integer> LAST_IDLE_DIAG = new ConcurrentHashMap<>();
    private static final Set<OwnerKey> RUNTIME_BROKEN_LATCH = ConcurrentHashMap.newKeySet();
    private static final Map<OwnerKey, PendingFaultJournal> PENDING_FAULT_JOURNALS = new ConcurrentHashMap<>();
    private static final Object UNSCOPED_SETTLED_SENTINEL = new Object();
    private static final Map<Object, Set<String>> SCOPED_SETTLED_REMOVAL_KEYS = new ConcurrentHashMap<>();
    private static final Map<PendingFailedKey, PendingFailedRemoval> PENDING_FAILED_REMOVALS = new ConcurrentHashMap<>();
    private static final Map<PendingFailedKey, DeferredLedgerRetry> PENDING_FAILED_LEDGER_COMPLETIONS = new ConcurrentHashMap<>();
    private static boolean eventsRegistered = false;

    public static void invalidatePartCache(@Nullable MachineKey key) {
        if (key != null) PART_CACHE.remove(key);
    }

    public static void invalidatePartCache(@Nullable GlobalPos gp) {
        if (gp != null) PART_CACHE.remove(new MachineKey(gp.dimension().location().toString(), gp.pos()));
    }

    public static int getPartCacheSize() {
        return PART_CACHE.size();
    }

    /** Returns true if ANY controller instance at {@code (dimensionId, pos)} currently holds an in-memory runtime lock. */
    public static boolean isRuntimeLocked(String dimensionId, BlockPos pos) {
        MachineKey mk = new MachineKey(dimensionId, pos);
        for (OwnerKey ok : RUNTIME_BROKEN_LATCH) {
            if (ok.machineKey().equals(mk)) return true;
        }
        return false;
    }

    /**
     * Instance-scoped runtime lock check (P1-1): returns {@code true} ONLY if the specific controller instance
     * represented by {@code store} owns an active runtime lock. A brand-new blank store ALWAYS returns {@code false}.
     */
    public static boolean isRuntimeLocked(StateStore store, String dimensionId, BlockPos pos) {
        MachineKey mk = new MachineKey(dimensionId, pos);
        CompoundTag custom;
        try {
            custom = store.getCustomData();
        } catch (Throwable ex) {
            return isRuntimeLocked(dimensionId, pos);
        }
        OwnerKey ok = findMatchingOwnerKey(mk, custom);
        return ok != null && RUNTIME_BROKEN_LATCH.contains(ok);
    }

    public static int getPendingFailedRemovalCount() {
        return PENDING_FAILED_REMOVALS.size();
    }

    public static int getPendingFailedRemovalCountForScope(@Nullable Object serverScope) {
        int count = 0;
        for (PendingFailedRemoval p : PENDING_FAILED_REMOVALS.values()) {
            if (p != null && Objects.equals(p.serverScope, serverScope)) count++;
        }
        return count;
    }

    public static int getPendingFailedLedgerCountForScope(@Nullable Object serverScope) {
        int count = 0;
        for (DeferredLedgerRetry d : PENDING_FAILED_LEDGER_COMPLETIONS.values()) {
            if (d != null && Objects.equals(d.serverScope, serverScope)) count++;
        }
        return count;
    }

    public static void clearRuntimeDiagnostics() {
        LAST_IDLE_DIAG.clear();
        RUNTIME_BROKEN_LATCH.clear();
        PENDING_FAULT_JOURNALS.clear();
        PART_CACHE.clear();
        SCOPED_SETTLED_REMOVAL_KEYS.clear();
        PENDING_FAILED_REMOVALS.clear();
        PENDING_FAILED_LEDGER_COMPLETIONS.clear();
    }

    @Nullable
    private static String readInstanceId(@Nullable CompoundTag custom) {
        if (custom == null) return null;
        if (custom.contains(NBT_INSTANCE_ID, Tag.TAG_STRING)) {
            String s = custom.getString(NBT_INSTANCE_ID);
            if (!s.isEmpty()) return s;
        }
        if (custom.contains(NBT_STAGING, Tag.TAG_COMPOUND)) {
            String s = custom.getCompound(NBT_STAGING).getString(NBT_INSTANCE_ID);
            if (!s.isEmpty()) return s;
        }
        return null;
    }

    @Nullable
    private static String readActiveBatchId(@Nullable CompoundTag custom) {
        if (custom == null) return null;
        if (custom.contains(NBT_JOB, Tag.TAG_COMPOUND)) {
            String b = custom.getCompound(NBT_JOB).getString(NBT_BATCH_ID);
            if (!b.isEmpty()) return b;
        }
        if (custom.contains(NBT_STAGING, Tag.TAG_COMPOUND)) {
            String b = custom.getCompound(NBT_STAGING).getString(NBT_BATCH_ID);
            if (!b.isEmpty()) return b;
        }
        if (custom.contains(NBT_PENDING_FE_TICK, Tag.TAG_COMPOUND)) {
            String b = custom.getCompound(NBT_PENDING_FE_TICK).getString(NBT_BATCH_ID);
            if (!b.isEmpty()) return b;
        }
        return null;
    }

    /**
     * Resolves an existing in-memory {@link OwnerKey} ONLY when {@code custom} proves ownership via matching
     * {@code CmnhSpaceInstanceId} (or legacy matching {@code BatchId}). Blank new stores ALWAYS return {@code null}!
     */
    @Nullable
    private static OwnerKey findMatchingOwnerKey(MachineKey mk, @Nullable CompoundTag custom) {
        if (custom == null) return null;
        String instId = readInstanceId(custom);
        if (instId != null && !instId.isEmpty()) {
            OwnerKey direct = new OwnerKey(mk, instId);
            if (PENDING_FAULT_JOURNALS.containsKey(direct) || RUNTIME_BROKEN_LATCH.contains(direct)) {
                return direct;
            }
            return null;
        }
        String batchId = readActiveBatchId(custom);
        if (batchId == null || batchId.isEmpty()) {
            return null;
        }
        for (Map.Entry<OwnerKey, PendingFaultJournal> e : PENDING_FAULT_JOURNALS.entrySet()) {
            if (e.getKey().machineKey().equals(mk) && batchId.equals(e.getValue().ownerBatchId)) {
                return e.getKey();
            }
        }
        return null;
    }

    private static String ensureOrReadInstanceId(@Nullable CompoundTag custom) {
        String existing = readInstanceId(custom);
        return existing != null ? existing : UUID.randomUUID().toString();
    }

    private static final List<String> LEGACY_DEDUP_PAYLOAD_KEYS = List.of(
        NBT_REFUND_ITEMS,
        NBT_REFUND_FLUIDS,
        NBT_REFUND_SOURCE,
        NBT_REFUND_MANA,
        NBT_UNVERIFIED_FLUIDS,
        NBT_UNVERIFIED_SOURCE,
        NBT_UNVERIFIED_MANA,
        NBT_UNVERIFIED_ENERGY,
        NBT_LOCK_BROKEN,
        NBT_STAGING,
        NBT_PENDING_FE_TICK,
        NBT_APPLIED_TX_IDS,
        NBT_JOB
    );

    private static void appendCanonicalTag(StringBuilder sb, @Nullable Tag tag) {
        if (tag == null) {
            sb.append("N;");
            return;
        }
        if (tag instanceof CompoundTag ct) {
            sb.append('{');
            for (String k : new TreeSet<>(ct.getAllKeys())) {
                sb.append('K').append(k.length()).append(':').append(k).append('=');
                appendCanonicalTag(sb, ct.get(k));
                sb.append(';');
            }
            sb.append('}');
        } else if (tag instanceof ListTag lt) {
            sb.append('[').append(lt.getElementType()).append(':');
            for (int i = 0; i < lt.size(); i++) {
                appendCanonicalTag(sb, lt.get(i));
                sb.append(',');
            }
            sb.append(']');
        } else if (tag instanceof ByteArrayTag ba) {
            sb.append("B[");
            for (byte b : ba.getAsByteArray()) sb.append(b).append(',');
            sb.append(']');
        } else if (tag instanceof IntArrayTag ia) {
            sb.append("I[");
            for (int v : ia.getAsIntArray()) sb.append(v).append(',');
            sb.append(']');
        } else if (tag instanceof LongArrayTag la) {
            sb.append("L[");
            for (long v : la.getAsLongArray()) sb.append(v).append(',');
            sb.append(']');
        } else if (tag instanceof StringTag st) {
            String s = st.getAsString();
            sb.append('S').append(s.length()).append(':').append(s);
        } else {
            sb.append('T').append(tag.getId()).append(':').append(tag.getAsString());
        }
    }

    @Nullable
    private static String computeLegacyPayloadSha256(
        @Nullable CompoundTag custom,
        @Nullable PendingFaultJournal journal
    ) {
        StringBuilder sb = new StringBuilder(256);
        boolean hasPayload = false;
        if (custom != null) {
            for (String key : LEGACY_DEDUP_PAYLOAD_KEYS) {
                if (custom.contains(key)) {
                    hasPayload = true;
                    sb.append(key).append('=');
                    appendCanonicalTag(sb, custom.get(key));
                    sb.append('|');
                }
            }
        }
        if (journal != null && !journal.pendingTxs.isEmpty()) {
            hasPayload = true;
            sb.append("JOURNAL[");
            for (String txId : new TreeSet<>(journal.pendingTxs.keySet())) {
                PendingFaultTx tx = journal.pendingTxs.get(txId);
                if (tx == null) continue;
                sb.append(txId)
                    .append(":items=").append(tx.items().size())
                    .append(":vf=").append(tx.validFluids().size())
                    .append(":vs=").append(tx.validSource())
                    .append(":vm=").append(tx.validMana())
                    .append(":uf=").append(tx.unverifiedFluids().size())
                    .append(":us=").append(tx.unverifiedSource())
                    .append(":um=").append(tx.unverifiedMana())
                    .append(":ue=").append(tx.extraUnverifiedEnergy())
                    .append(';');
            }
            sb.append(']');
        }
        if (!hasPayload) return null;
        try {
            MessageDigest md = MessageDigest.getInstance("SHA-256");
            byte[] digest = md.digest(sb.toString().getBytes(StandardCharsets.UTF_8));
            StringBuilder hex = new StringBuilder(64);
            for (byte b : digest) {
                hex.append(Character.forDigit((b >>> 4) & 0xF, 16));
                hex.append(Character.forDigit(b & 0xF, 16));
            }
            return hex.toString();
        } catch (Throwable ex) {
            CurvyMagicMod.LOGGER.error("[SpaceEngine] Failed computing legacy SHA-256 settlement key", ex);
            return null;
        }
    }

    /**
     * Unified stable settlement key used identically at entry dedup AND failure registration (0.15.6 P1):
     * 1) {@code CmnhSpaceInstanceId:BatchId} (or {@code :no_batch}),
     * 2) {@code dim@pos:BatchId},
     * 3) Legacy 0.15.3 pure-refund/lock-only NBT (no instanceId/batchId): deterministic canonical payload digest
     *    {@code legacy:dim@pos:sha256:<64-hex>} (completely independent of {@code StateStore} wrapper identity
     *    and stable across {@code SpaceRemovalReceiptData} save/load reloads without colliding with fresh machines).
     */
    @Nullable
    private static String buildRemovalSettlementKey(
        MachineKey mk,
        @Nullable CompoundTag custom,
        @Nullable PendingFaultJournal journal
    ) {
        String instId = readInstanceId(custom);
        if (instId == null && journal != null && !journal.ownerInstanceId.isEmpty()) {
            instId = journal.ownerInstanceId;
        }
        String batchId = readActiveBatchId(custom);
        if (batchId == null && journal != null && journal.ownerBatchId != null) {
            batchId = journal.ownerBatchId;
        }
        if (instId != null && !instId.isEmpty()) {
            return instId + ":" + (batchId != null ? batchId : "no_batch");
        }
        if (batchId != null && !batchId.isEmpty()) {
            return mk.dimensionId() + "@" + mk.pos().asLong() + ":" + batchId;
        }
        if ((custom != null && hasAnyPersistedEngineKeys(custom)) || journal != null) {
            String sha256 = computeLegacyPayloadSha256(custom, journal);
            if (sha256 != null) {
                return "legacy:" + mk.dimensionId() + "@" + mk.pos().asLong() + ":sha256:" + sha256;
            }
        }
        return null;
    }

    private record ReceiptLookup(@Nullable SpaceRemovalReceiptData data, boolean liveLookupFailed) {}

    private static ReceiptLookup resolveReceiptDataChecked(
        @Nullable ServerLevel liveLevel,
        @Nullable SpaceRemovalReceiptData explicitReceipts
    ) {
        if (explicitReceipts != null) return new ReceiptLookup(explicitReceipts, false);
        if (liveLevel != null && liveLevel.getServer() != null) {
            try {
                return new ReceiptLookup(SpaceRemovalReceiptData.get(liveLevel), false);
            } catch (Throwable ex) {
                CurvyMagicMod.LOGGER.error("[SpaceEngine] Live SpaceRemovalReceiptData lookup failed", ex);
                return new ReceiptLookup(null, true);
            }
        }
        return new ReceiptLookup(null, false);
    }

    @Nullable
    private static SpaceRemovalReceiptData resolveReceiptData(
        @Nullable ServerLevel liveLevel,
        @Nullable SpaceRemovalReceiptData explicitReceipts
    ) {
        return resolveReceiptDataChecked(liveLevel, explicitReceipts).data();
    }

    private static boolean hasRealServerScope(
        @Nullable ServerLevel liveLevel,
        @Nullable Object explicitServerScope
    ) {
        return explicitServerScope != null || (liveLevel != null && liveLevel.getServer() != null);
    }

    private static Object resolveSettledScopeKey(
        @Nullable ServerLevel liveLevel,
        @Nullable Object explicitServerScope
    ) {
        if (explicitServerScope != null) return explicitServerScope;
        if (liveLevel != null && liveLevel.getServer() != null) return liveLevel.getServer();
        return UNSCOPED_SETTLED_SENTINEL;
    }

    /**
     * Save-bound + same-server-scope reconciled removal deduplication check (0.15.7 P1-1 + 0.16.0 M2.3 P2):
     * <ul>
     *   <li>When a real server scope exists ({@code explicitServerScope != null} or live {@code MinecraftServer}),
     *       bidirectionally reconciles {@link SpaceRemovalReceiptData} and {@code SCOPED_SETTLED_REMOVAL_KEYS[scope]}
     *       so temporary {@code null <-> receipts} transitions on the SAME server strictly stay {@code 1 + 0},
     *       while independent saves ({@code scopeA != scopeB}) stay strictly {@code 1 + 1}.</li>
     *   <li>When unscoped ({@code scope == null}), uses {@link SpaceRemovalReceiptData} directly when present
     *       and falls back to {@code UNSCOPED_SETTLED_SENTINEL} only when absent.</li>
     * </ul>
     */
    private static boolean isRemovalAlreadySettled(
        @Nullable ServerLevel liveLevel,
        @Nullable SpaceRemovalReceiptData explicitReceipts,
        @Nullable Object explicitServerScope,
        @Nullable String settlementKey
    ) {
        if (settlementKey == null || settlementKey.isEmpty()) return false;
        SpaceRemovalReceiptData data = resolveReceiptData(liveLevel, explicitReceipts);
        if (hasRealServerScope(liveLevel, explicitServerScope)) {
            Object scopeKey = resolveSettledScopeKey(liveLevel, explicitServerScope);
            boolean inSaved = data != null && data.isSettled(settlementKey);
            Set<String> bucket = SCOPED_SETTLED_REMOVAL_KEYS.get(scopeKey);
            boolean inMem = bucket != null && bucket.contains(settlementKey);
            if (inSaved && !inMem) {
                SCOPED_SETTLED_REMOVAL_KEYS
                    .computeIfAbsent(scopeKey, k -> ConcurrentHashMap.newKeySet())
                    .add(settlementKey);
            } else if (inMem && !inSaved && data != null) {
                data.markSettled(settlementKey);
            }
            return inSaved || inMem;
        }
        if (data != null) {
            return data.isSettled(settlementKey);
        }
        Set<String> bucket = SCOPED_SETTLED_REMOVAL_KEYS.get(UNSCOPED_SETTLED_SENTINEL);
        return bucket != null && bucket.contains(settlementKey);
    }

    /**
     * Save-bound + same-server-scope reconciled removal registration (0.15.7 P1-1 + 0.16.0 M2.3 P2).
     */
    private static boolean markRemovalSettled(
        @Nullable ServerLevel liveLevel,
        @Nullable SpaceRemovalReceiptData explicitReceipts,
        @Nullable Object explicitServerScope,
        @Nullable String settlementKey
    ) {
        if (settlementKey == null || settlementKey.isEmpty()) return true;
        SpaceRemovalReceiptData data = resolveReceiptData(liveLevel, explicitReceipts);
        if (hasRealServerScope(liveLevel, explicitServerScope)) {
            Object scopeKey = resolveSettledScopeKey(liveLevel, explicitServerScope);
            boolean memAdded = SCOPED_SETTLED_REMOVAL_KEYS
                .computeIfAbsent(scopeKey, k -> ConcurrentHashMap.newKeySet())
                .add(settlementKey);
            boolean savedAdded = (data == null) || data.markSettled(settlementKey);
            return memAdded && savedAdded;
        }
        if (data != null) {
            return data.markSettled(settlementKey);
        }
        return SCOPED_SETTLED_REMOVAL_KEYS
            .computeIfAbsent(UNSCOPED_SETTLED_SENTINEL, k -> ConcurrentHashMap.newKeySet())
            .add(settlementKey);
    }

    private SpaceMultiblockEngine() {}

    public static boolean isSpaceControllerId(@Nullable ResourceLocation id) {
        return id != null && (KNOWN_CONTROLLERS.contains(id) || RECIPES.containsKey(id));
    }

    public static boolean isSpaceMachine(@Nullable MBDMachine machine) {
        return machine != null && isSpaceControllerId(machine.getDefinition().id());
    }

    public static void registerCompletionHook(ResourceLocation machineId, CompletionHook hook) {
        if (machineId != null && hook != null) {
            COMPLETION_HOOKS.computeIfAbsent(machineId, k -> new CopyOnWriteArrayList<>()).add(hook);
        }
    }

    public static void clearCompletionHooks() {
        COMPLETION_HOOKS.clear();
    }

    public static void registerEvents() {
        if (eventsRegistered) return;
        eventsRegistered = true;
        NeoForge.EVENT_BUS.addListener(SpaceMultiblockEngine::onMachineTick);
        NeoForge.EVENT_BUS.addListener(SpaceMultiblockEngine::onMachineUI);
        NeoForge.EVENT_BUS.addListener(SpaceMultiblockEngine::onMachineRemoved);
        NeoForge.EVENT_BUS.addListener(SpaceMultiblockEngine::onRightClickBlock);
        NeoForge.EVENT_BUS.addListener(EventPriority.LOWEST, false, SpaceMultiblockEngine::onBlockBreak);
        NeoForge.EVENT_BUS.addListener(SpaceMultiblockEngine::onChunkUnload);
        NeoForge.EVENT_BUS.addListener(SpaceMultiblockEngine::onLevelUnload);
        NeoForge.EVENT_BUS.addListener(SpaceMultiblockEngine::onServerTickPost);
        NeoForge.EVENT_BUS.addListener(ServerStartedEvent.class, e -> {
            ServerLevel ow = e.getServer() != null ? e.getServer().overworld() : null;
            if (ow != null) {
                flushPersistedPendingLedgerCompletions(ow, null, null, null);
            }
        });
        NeoForge.EVENT_BUS.addListener(ServerStoppingEvent.class, e -> {
            retryAndEvictPendingFailedRemovalsForServer(e.getServer());
            flushAllPendingFaults();
            LAST_STATUS.clear();
            PART_CACHE.clear();
            LAST_IDLE_DIAG.clear();
            RUNTIME_BROKEN_LATCH.removeIf(ok -> !PENDING_FAULT_JOURNALS.containsKey(ok));
        });
        CurvyMagicMod.LOGGER.info(
            "Registered SpaceMultiblockEngine (64-bit FE transactional batch processor for L1/L2/M3/G1 + D1/L3/T1/L5/W2/D2 + W4)."
        );
    }

    // ── W4 Authorized Initiator Binding (M2.4) ──

    @Nullable
    public static W4Authorization readW4Authorization(@Nullable CompoundTag custom) {
        if (custom == null || !custom.contains(NBT_W4_AUTH, Tag.TAG_COMPOUND)) return null;
        CompoundTag a = custom.getCompound(NBT_W4_AUTH);
        String uuidStr = a.getString("InitiatorUuid");
        String ownerKey = a.getString("OwnerKey");
        if (uuidStr.isEmpty() || ownerKey.isEmpty()) return null;
        try {
            return new W4Authorization(
                UUID.fromString(uuidStr),
                a.getString("InitiatorName"),
                ownerKey,
                a.getString("InitiatorTeamName"),
                a.getLong("AuthorizedAt")
            );
        } catch (IllegalArgumentException ignored) {
            return null;
        }
    }

    /**
     * Authorizes a W4 controller with a real non-spectator, non-FakePlayer initiator and their current
     * FTB Teams / solo ownership snapshot. Strictly rejects spectators and FakePlayers.
     */
    public static boolean authorizeW4Initiator(
        StateStore store,
        @Nullable UUID playerUuid,
        @Nullable String playerName,
        boolean isSpectator,
        boolean isFakePlayer,
        @Nullable W4ProductionLedger.OwnerIdentity owner,
        long gameTime
    ) {
        if (store == null || playerUuid == null || isSpectator || isFakePlayer || owner == null
            || owner.ownerKey() == null || owner.ownerKey().isEmpty()) {
            return false;
        }
        try {
            CompoundTag root = store.getCustomData();
            CompoundTag updated = root != null ? root.copy() : new CompoundTag();
            CompoundTag a = new CompoundTag();
            a.putString("InitiatorUuid", playerUuid.toString());
            a.putString("InitiatorName", playerName != null ? playerName : "");
            a.putString("OwnerKey", owner.ownerKey());
            a.putString("InitiatorTeamName", owner.displayName() != null ? owner.displayName() : "");
            a.putLong("AuthorizedAt", gameTime);
            updated.put(NBT_W4_AUTH, a);
            store.setCustomData(updated);
            store.markDirty();
            return true;
        } catch (Throwable ex) {
            CurvyMagicMod.LOGGER.error("[SpaceEngine] Failed persisting W4 authorization", ex);
            return false;
        }
    }

    public static boolean authorizeW4Initiator(@Nullable MBDMachine machine, @Nullable ServerPlayer player) {
        if (!(machine instanceof MBDMultiblockMachine mb) || !ID_ASTRAL_MANA_TOWER.equals(mb.getDefinition().id())) {
            return false;
        }
        if (player == null || player instanceof FakePlayer || player.isSpectator()) {
            if (player != null && player.isSpectator()) {
                player.displayClientMessage(Component.literal("§c旁观者无法授权启动星界魔力聚合塔"), true);
            }
            return false;
        }
        if (!mb.isFormed()) {
            player.displayClientMessage(Component.literal("§e星界魔力聚合塔尚未成型，无法授权启动"), true);
            return false;
        }
        W4ProductionLedger.OwnerIdentity owner = W4ProductionLedger.resolveLiveOwnerStrict(player);
        if (owner == null) {
            player.displayClientMessage(Component.literal("§c队伍服务暂不可用，无法授权启动星界魔力聚合塔"), true);
            return false;
        }
        long now = player.level() != null ? player.level().getGameTime() : 0L;
        boolean ok = authorizeW4Initiator(
            mbStore(mb),
            player.getUUID(),
            player.getGameProfile() != null ? player.getGameProfile().getName() : player.getName().getString(),
            player.isSpectator(),
            player instanceof FakePlayer,
            owner,
            now
        );
        if (ok) {
            String prefix = owner.partyTeam() ? "队伍 " : "单人 ";
            player.displayClientMessage(
                Component.literal("§a[星界魔力聚合塔] §f已授权启动：§d" + prefix + owner.displayName()),
                true
            );
        }
        return ok;
    }

    private static void onMachineUI(MachineUIEvent event) {
        MBDMachine machine = event.machine;
        UI ui = event.ui;
        if (machine == null || ui == null || !ID_ASTRAL_MANA_TOWER.equals(machine.getDefinition().id())) return;
        ui.selectId(ID_W4_AUTHORIZE_BTN).findFirst().ifPresent(btn ->
            btn.addServerEventListener(UIEvents.MOUSE_DOWN, e -> {
                if (e.button == 0 && event.player instanceof ServerPlayer sp) {
                    authorizeW4Initiator(machine, sp);
                }
            })
        );
    }

    private static void onRightClickBlock(PlayerInteractEvent.RightClickBlock event) {
        if (event.isCanceled() || event.getHand() != InteractionHand.MAIN_HAND) return;
        if (!(event.getEntity() instanceof ServerPlayer sp)) return;
        if (sp instanceof FakePlayer || sp.isSpectator()) return;
        Level level = event.getLevel();
        if (!(level instanceof ServerLevel sl)) return;
        BlockEntity be = sl.getBlockEntity(event.getPos());
        if (be == null) return;
        IMachine m = IMachine.ofMachine(be).orElse(null);
        if (!(m instanceof MBDMultiblockMachine mb) || !ID_ASTRAL_MANA_TOWER.equals(mb.getDefinition().id())) return;
        if (!mb.isFormed()) return;
        if (readW4Authorization(mb.getCustomData()) == null) {
            authorizeW4Initiator(mb, sp);
        }
    }

    /**
     * Checks whether a cancelable block break should be blocked because undrained fluid/source/mana
     * refunds, unresolved staging/FE-tick WAL, or instance-owned unflushed fault journals/locks exist
     * (shared by live {@link #onBlockBreak} and offline tests; blank new machines NEVER inherit old locks).
     */
    public static boolean shouldBlockCancelableBreak(
        HolderLookup.Provider registries,
        StateStore store,
        String dimensionId,
        BlockPos pos
    ) {
        MachineKey mk = new MachineKey(dimensionId, pos);
        CompoundTag custom;
        try {
            custom = store.getCustomData();
        } catch (Throwable ex) {
            return true;
        }
        OwnerKey ok = findMatchingOwnerKey(mk, custom);
        if (ok != null) {
            if (RUNTIME_BROKEN_LATCH.contains(ok)) return true;
            PendingFaultJournal j = PENDING_FAULT_JOURNALS.get(ok);
            if (j != null && (!j.pendingTxs.isEmpty() || j.lockBroken)) {
                return true;
            }
        }
        if (custom == null) return false;
        // P1-2 (0.15.4): Unresolved CmnhSpaceStaging or CmnhPendingFeTick in NBT MUST block cancelable break
        // even after a full cross-process restart!
        if (custom.contains(NBT_STAGING, Tag.TAG_COMPOUND)) return true;
        if (custom.contains(NBT_PENDING_FE_TICK, Tag.TAG_COMPOUND)) return true;
        if (!readFluidListField(registries, custom, NBT_REFUND_FLUIDS).isEmpty()) return true;
        if (!readFluidListField(registries, custom, NBT_UNVERIFIED_FLUIDS).isEmpty()) return true;
        return readIntField(custom, NBT_REFUND_SOURCE) > 0
            || readIntField(custom, NBT_UNVERIFIED_SOURCE) > 0
            || readIntField(custom, NBT_REFUND_MANA) > 0
            || readIntField(custom, NBT_UNVERIFIED_MANA) > 0;
    }

    /**
     * Courtesy guard on BreakEvent ONLY for undrained fluid/source/mana refunds or unflushed fault journals.
     * NEVER drops items in cancelable BreakEvent; all item settlement runs in non-cancelable {@link #onMachineRemoved}.
     */
    private static void onBlockBreak(BlockEvent.BreakEvent event) {
        if (event.isCanceled()) return;
        if (!(event.getLevel() instanceof ServerLevel sl)) return;
        ResourceLocation id = BuiltInRegistries.BLOCK.getKey(event.getState().getBlock());
        if (!isSpaceControllerId(id)) return;
        BlockPos pos = event.getPos().immutable();
        BlockEntity be = sl.getBlockEntity(pos);
        if (be == null) return;
        IMachine.ofMachine(be).ifPresent(m -> {
            if (m instanceof MBDMultiblockMachine mb) {
                if (shouldBlockCancelableBreak(sl.registryAccess(), mbStore(mb), sl.dimension().location().toString(), pos)) {
                    event.setCanceled(true);
                    if (event.getPlayer() != null) {
                        event.getPlayer().displayClientMessage(
                            Component.literal("§c请先接仓口排空欠退流体/魔源或等待状态落盘后再拆除该主控"),
                            true
                        );
                    }
                }
            }
        });
    }

    /**
     * Non-cancelable MBD2 removal hook: delegates to {@link #settleNonCancelableRemoval} so even if
     * the dying BlockEntity rejects NBT writes, owned verified items (e.g. escrowed keep samples) are
     * handed off ONCE via {@code SETTLED_REMOVAL_KEYS}/{@link SpaceRemovalReceiptData} without losing
     * items, duplicating items, or leaking state to a replacement machine at the same coordinates.
     */
    private static void onMachineRemoved(MachineRemovedEvent event) {
        if (!(event.machine instanceof MBDMultiblockMachine mb) || !isSpaceMachine(mb)) return;
        if (!(mb.getLevel() instanceof ServerLevel sl)) return;
        BlockPos pos = mb.getPos().immutable();
        String dimId = sl.dimension().location().toString();
        GlobalPos gp = GlobalPos.of(sl.dimension(), pos);
        MachineKey mk = new MachineKey(dimId, pos);
        LAST_STATUS.remove(gp);
        PART_CACHE.remove(mk);

        RemovalDrops drops = settleNonCancelableRemoval(sl.registryAccess(), sl, mbStore(mb), dimId, pos);
        for (ItemStack st : drops.verifiedDrops()) {
            if (!st.isEmpty()) {
                Containers.dropItemStack(sl, pos.getX() + 0.5, pos.getY() + 0.5, pos.getZ() + 0.5, st);
            }
        }
    }

    private static int persistedLedgerTickCounter = 0;

    private static void onServerTickPost(ServerTickEvent.Post event) {
        MinecraftServer server = event.getServer();
        if (server == null) return;
        if (!PENDING_FAILED_REMOVALS.isEmpty()) {
            retryPendingFailedRemovalsForServer(server);
        }
        if (!PENDING_FAILED_LEDGER_COMPLETIONS.isEmpty()) {
            retryPendingFailedLedgerCompletionsInternal(server, null, null, false);
        }
        if (++persistedLedgerTickCounter >= 100) {
            persistedLedgerTickCounter = 0;
            ServerLevel ow = server.overworld();
            if (ow != null) {
                flushPersistedPendingLedgerCompletions(ow, null, null, null);
            }
        }
    }

    /**
     * Retries deferred W4 ledger completions handed off when a controller was removed while ledger was unavailable.
     * NEVER drops an unconfirmed batch after 200 ticks: keeps retrying until confirmed recorded in
     * {@link W4ProductionLedger.W4ProductionLedgerData}, then removes from BOTH memory and {@link SpaceRemovalReceiptData}.
     */
    public static int retryPendingFailedLedgerCompletions(
        @Nullable Object targetScope,
        @Nullable W4ProductionLedger.W4ProductionLedgerData explicitLedger,
        @Nullable W4ProductionLedger.QuestSyncSink explicitQuestSink
    ) {
        return retryPendingFailedLedgerCompletionsInternal(targetScope, explicitLedger, explicitQuestSink, true);
    }

    private static int retryPendingFailedLedgerCompletionsInternal(
        @Nullable Object targetScope,
        @Nullable W4ProductionLedger.W4ProductionLedgerData explicitLedger,
        @Nullable W4ProductionLedger.QuestSyncSink explicitQuestSink,
        boolean forceNow
    ) {
        if (PENDING_FAILED_LEDGER_COMPLETIONS.isEmpty()) return 0;
        int flushed = 0;
        for (Map.Entry<PendingFailedKey, DeferredLedgerRetry> e : new ArrayList<>(PENDING_FAILED_LEDGER_COMPLETIONS.entrySet())) {
            DeferredLedgerRetry d = e.getValue();
            if (d == null) {
                PENDING_FAILED_LEDGER_COMPLETIONS.remove(e.getKey());
                continue;
            }
            if (!Objects.equals(d.serverScope, targetScope)) continue;
            d.attempts++;
            // After 200 background ticks, throttle background polling to every 100 ticks — NEVER discard unconfirmed entries!
            if (!forceNow && d.attempts > 200 && ((d.attempts - 200) % 100) != 0) {
                continue;
            }
            PendingLedgerCompletion c = d.completion;
            boolean ok = W4ProductionLedger.recordCompletedBatchStrict(
                d.liveLevel, explicitLedger, explicitQuestSink,
                c.ownerKey(), c.initiatorUuid(), c.initiatorTeamName(),
                c.dimensionId(), c.pos(), c.batchId(), c.completedAt()
            );
            if (ok) {
                PENDING_FAILED_LEDGER_COMPLETIONS.remove(e.getKey(), d);
                SpaceRemovalReceiptData rStore = resolveReceiptData(d.liveLevel, d.explicitReceipts);
                if (rStore != null) {
                    rStore.removePendingLedgerCompletion(c.dedupKey());
                }
                flushed++;
            } else if (d.attempts == 200) {
                CurvyMagicMod.LOGGER.warn(
                    "[SpaceEngine] Deferred W4 ledger completion for owner={} batch={} still retrying after 200 ticks; reducing poll rate while preserving SavedData record",
                    c.ownerKey(), c.batchId()
                );
            }
        }
        return flushed;
    }

    /**
     * P1 (0.16.2): Flushes any durable {@code PendingLedgerCompletions} saved inside {@link SpaceRemovalReceiptData}
     * (e.g. after server restart / reload following a controller break while ledger was unavailable).
     * Idempotent by {@code (ownerKey, batchId)}; removes from {@link SpaceRemovalReceiptData} ONLY once confirmed!
     */
    public static int flushPersistedPendingLedgerCompletions(
        @Nullable ServerLevel liveLevel,
        @Nullable SpaceRemovalReceiptData explicitReceipts,
        @Nullable W4ProductionLedger.W4ProductionLedgerData explicitLedger,
        @Nullable W4ProductionLedger.QuestSyncSink explicitQuestSink
    ) {
        SpaceRemovalReceiptData rStore = resolveReceiptData(liveLevel, explicitReceipts);
        if (rStore == null) return 0;
        List<PendingLedgerCompletion> persisted = rStore.getPendingLedgerCompletions();
        if (persisted.isEmpty()) return 0;
        int flushed = 0;
        for (PendingLedgerCompletion c : persisted) {
            boolean ok = W4ProductionLedger.recordCompletedBatchStrict(
                liveLevel, explicitLedger, explicitQuestSink,
                c.ownerKey(), c.initiatorUuid(), c.initiatorTeamName(),
                c.dimensionId(), c.pos(), c.batchId(), c.completedAt()
            );
            if (ok) {
                rStore.removePendingLedgerCompletion(c.dedupKey());
                flushed++;
            }
        }
        return flushed;
    }

    /**
     * Retries unscoped offline deferred removals ({@code serverScope == null}).
     * For server-scoped retries, use {@link #retryPendingFailedRemovalsForServer(MinecraftServer)}
     * or {@link #retryPendingFailedRemovalsForScope(Object)}.
     */
    public static List<RemovalDrops> retryPendingFailedRemovals() {
        return retryPendingFailedRemovalsInternal(null, null, false);
    }

    /** Retries deferred removals belonging strictly to {@code server} (never touches other servers). */
    public static List<RemovalDrops> retryPendingFailedRemovalsForServer(@Nullable MinecraftServer server) {
        if (server == null) return List.of();
        return retryPendingFailedRemovalsInternal(server, null, false);
    }

    /** Retries deferred removals belonging strictly to {@code serverScope} (never touches other scopes). */
    public static List<RemovalDrops> retryPendingFailedRemovalsForScope(@Nullable Object serverScope) {
        return retryPendingFailedRemovalsInternal(serverScope, null, false);
    }

    /**
     * Runs one final retry for deferred removals in {@code (serverScope, dimensionId)} and then
     * unconditionally evicts remaining in-memory references (freeing {@code ServerLevel}/machine references)
     * while leaving persisted stubs intact inside {@link SpaceRemovalReceiptData}.
     */
    public static List<RemovalDrops> retryAndEvictPendingFailedRemovalsForDimension(
        @Nullable Object serverScope,
        String dimensionId
    ) {
        if (dimensionId == null || dimensionId.isEmpty()) return List.of();
        return retryPendingFailedRemovalsInternal(serverScope, dimensionId, true);
    }

    /**
     * Runs one final retry for deferred removals belonging to {@code serverScope}, evicts all remaining
     * in-memory references for {@code serverScope} (leaving persisted stubs intact in {@link SpaceRemovalReceiptData}),
     * and clears the fallback server-scoped settled-key bucket for {@code serverScope}.
     */
    public static List<RemovalDrops> retryAndEvictPendingFailedRemovalsForServer(@Nullable Object serverScope) {
        List<RemovalDrops> settled = retryPendingFailedRemovalsInternal(serverScope, null, true);
        retryPendingFailedLedgerCompletions(serverScope, null, null);
        PENDING_FAILED_LEDGER_COMPLETIONS.entrySet().removeIf(e ->
            e.getValue() == null || Objects.equals(e.getValue().serverScope, serverScope)
        );
        SCOPED_SETTLED_REMOVAL_KEYS.remove(serverScope != null ? serverScope : UNSCOPED_SETTLED_SENTINEL);
        return settled;
    }

    private static List<RemovalDrops> retryPendingFailedRemovalsInternal(
        @Nullable Object targetScope,
        @Nullable String targetDimensionId,
        boolean evictRemainingAfterRetry
    ) {
        if (PENDING_FAILED_REMOVALS.isEmpty()) return List.of();
        List<RemovalDrops> settled = new ArrayList<>();
        for (Map.Entry<PendingFailedKey, PendingFailedRemoval> e : new ArrayList<>(PENDING_FAILED_REMOVALS.entrySet())) {
            PendingFailedRemoval p = e.getValue();
            if (p == null) {
                PENDING_FAILED_REMOVALS.remove(e.getKey());
                continue;
            }
            if (!Objects.equals(p.serverScope, targetScope)) {
                continue;
            }
            if (targetDimensionId != null && !targetDimensionId.equals(p.dimensionId)) {
                continue;
            }
            p.attempts++;
            RemovalDrops drops = settleRemovalInternal(
                p.registries, p.liveLevel, p.explicitReceipts, p.serverScope, p.store, p.dimensionId, p.pos, true, false
            );
            if (!drops.settlementFailed()) {
                PENDING_FAILED_REMOVALS.remove(e.getKey(), p);
                SpaceRemovalReceiptData data = resolveReceiptData(p.liveLevel, p.explicitReceipts);
                if (data != null) {
                    data.clearPendingFailedRemoval(p.pendingKey);
                }
                if (p.liveLevel != null) {
                    for (ItemStack st : drops.verifiedDrops()) {
                        if (!st.isEmpty()) {
                            Containers.dropItemStack(
                                p.liveLevel, p.pos.getX() + 0.5, p.pos.getY() + 0.5, p.pos.getZ() + 0.5, st
                            );
                        }
                    }
                }
                settled.add(drops);
            } else if (evictRemainingAfterRetry || p.attempts >= 200) {
                CurvyMagicMod.LOGGER.warn(
                    "[SpaceEngine] Evicting in-memory deferred failed removal at {} (attempts={}, lifecycleEvict={}); persisted stub remains in SpaceRemovalReceiptData",
                    p.pendingKey, p.attempts, evictRemainingAfterRetry
                );
                PENDING_FAILED_REMOVALS.remove(e.getKey(), p);
            }
        }
        return settled;
    }

    /**
     * Production non-cancelable removal entry point (P1-1 & P1-2):
     * retries transient {@code getCustomData()} errors once immediately, queues persistent read failures
     * into {@code PENDING_FAILED_REMOVALS} + {@link SpaceRemovalReceiptData}, uses the unified stable
     * settlement key (including legacy canonical SHA-256 NBT digest) at both entry dedup and failure registration,
     * and persists full component-preserving {@link RemovalAuditRecord}s into {@link SpaceRemovalReceiptData}.
     */
    public static RemovalDrops settleNonCancelableRemoval(
        HolderLookup.Provider registries,
        @Nullable ServerLevel liveLevel,
        StateStore store,
        String dimensionId,
        BlockPos pos
    ) {
        return settleRemovalInternal(registries, liveLevel, null, null, store, dimensionId, pos, true, true);
    }

    /** Overload accepting an explicit {@link SpaceRemovalReceiptData} for direct offline save/load audit tests. */
    public static RemovalDrops settleNonCancelableRemoval(
        HolderLookup.Provider registries,
        @Nullable ServerLevel liveLevel,
        @Nullable SpaceRemovalReceiptData receiptData,
        StateStore store,
        String dimensionId,
        BlockPos pos
    ) {
        return settleRemovalInternal(registries, liveLevel, receiptData, null, store, dimensionId, pos, true, true);
    }

    /** Overload accepting an explicit server scope token for offline multi-server isolation & unload eviction tests. */
    public static RemovalDrops settleNonCancelableRemoval(
        HolderLookup.Provider registries,
        @Nullable ServerLevel liveLevel,
        @Nullable SpaceRemovalReceiptData receiptData,
        @Nullable Object serverScope,
        StateStore store,
        String dimensionId,
        BlockPos pos
    ) {
        return settleRemovalInternal(registries, liveLevel, receiptData, serverScope, store, dimensionId, pos, true, true);
    }

    public static RemovalDrops settleRemoval(
        HolderLookup.Provider registries,
        StateStore store,
        BlockPos pos
    ) {
        return settleRemoval(registries, store, store.dimensionId(), pos);
    }

    /**
     * Retryable removal settlement (preserves instance-owned memory journal & runtime lock on NBT clear failure
     * so caller can retry once storage recovers). Strictly scoped by {@code (dimensionId, pos, CmnhSpaceInstanceId)}.
     */
    public static RemovalDrops settleRemoval(
        HolderLookup.Provider registries,
        StateStore store,
        String dimensionId,
        BlockPos pos
    ) {
        return settleRemovalInternal(registries, null, null, null, store, dimensionId, pos, false, false);
    }

    private static RemovalDrops settleRemovalInternal(
        HolderLookup.Provider registries,
        @Nullable ServerLevel liveLevel,
        @Nullable SpaceRemovalReceiptData explicitReceipts,
        @Nullable Object explicitServerScope,
        StateStore store,
        String dimensionId,
        BlockPos pos,
        boolean nonCancelableHandoff,
        boolean enqueueOnReadFailure
    ) {
        MachineKey mk = new MachineKey(dimensionId, pos);
        CompoundTag custom = null;
        Throwable readFailure = null;
        int maxReadAttempts = nonCancelableHandoff ? 2 : 1;
        for (int attempt = 0; attempt < maxReadAttempts; attempt++) {
            try {
                custom = store.getCustomData();
                readFailure = null;
                break;
            } catch (Throwable ex) {
                readFailure = ex;
            }
        }
        if (readFailure != null) {
            CurvyMagicMod.LOGGER.error(
                "[SpaceEngine] settleRemoval failed reading store at {} (nonCancelable={}, attempts={})",
                mk, nonCancelableHandoff, maxReadAttempts, readFailure
            );
            if (nonCancelableHandoff && enqueueOnReadFailure) {
                Object effectiveScope = explicitServerScope != null
                    ? explicitServerScope
                    : (liveLevel != null ? liveLevel.getServer() : null);
                String trackingId = UUID.randomUUID().toString();
                String pendingKey = mk.dimensionId() + "@" + mk.pos().asLong() + ":readfail:" + trackingId;
                PendingFailedKey mapKey = new PendingFailedKey(effectiveScope, trackingId);
                PENDING_FAILED_REMOVALS.put(
                    mapKey,
                    new PendingFailedRemoval(
                        registries, liveLevel, explicitReceipts, effectiveScope, store, dimensionId, pos, trackingId, pendingKey
                    )
                );
                SpaceRemovalReceiptData data = resolveReceiptData(liveLevel, explicitReceipts);
                if (data != null) {
                    data.recordPendingFailedRemoval(
                        pendingKey,
                        "dim=" + mk.dimensionId() + ",pos=" + mk.pos().toShortString()
                            + ",reason=getCustomData_failed:" + readFailure.getClass().getSimpleName()
                    );
                }
            }
            return new RemovalDrops(List.of(), 0, 0, true, List.of(), 0, 0);
        }

        // P1-1: ONLY attach an in-memory journal that strictly belongs to THIS controller instance!
        OwnerKey ok = findMatchingOwnerKey(mk, custom);
        PendingFaultJournal journal = ok != null ? PENDING_FAULT_JOURNALS.get(ok) : null;

        if (custom == null && journal == null) {
            LAST_IDLE_DIAG.remove(mk);
            PART_CACHE.remove(mk);
            return new RemovalDrops(List.of(), 0, 0);
        }

        // M2.3 P2 (0.16.0): If live server SavedData lookup throws during non-cancelable removal, fail closed & enqueue
        // instead of silently falling back to memory and risking null <-> receipts double-drop!
        ReceiptLookup receiptLookup = resolveReceiptDataChecked(liveLevel, explicitReceipts);
        if (receiptLookup.liveLookupFailed()) {
            if (nonCancelableHandoff && enqueueOnReadFailure) {
                Object effectiveScope = explicitServerScope != null
                    ? explicitServerScope
                    : (liveLevel != null ? liveLevel.getServer() : null);
                String trackingId = UUID.randomUUID().toString();
                String pendingKey = mk.dimensionId() + "@" + mk.pos().asLong() + ":readfail:" + trackingId;
                PendingFailedKey mapKey = new PendingFailedKey(effectiveScope, trackingId);
                PENDING_FAILED_REMOVALS.put(
                    mapKey,
                    new PendingFailedRemoval(
                        registries, liveLevel, explicitReceipts, effectiveScope, store, dimensionId, pos, trackingId, pendingKey
                    )
                );
            }
            return new RemovalDrops(List.of(), 0, 0, true, List.of(), 0, 0);
        }

        // Unified stable settlementKey (identical at entry dedup AND failure registration, incl. canonical legacy SHA-256!)
        String settlementKey = buildRemovalSettlementKey(mk, custom, journal);
        if (isRemovalAlreadySettled(liveLevel, explicitReceipts, explicitServerScope, settlementKey)) {
            if (ok != null) {
                if (journal != null) PENDING_FAULT_JOURNALS.remove(ok, journal);
                RUNTIME_BROKEN_LATCH.remove(ok);
            }
            if (custom != null && hasAnyPersistedEngineKeys(custom)) {
                try {
                    CompoundTag cleared = custom.copy();
                    removeAllPersistedEngineKeys(cleared);
                    store.setCustomData(cleared);
                    store.markDirty();
                } catch (Throwable ignored) {
                    // Dedup key already guarantees 0 future drops
                }
            }
            LAST_IDLE_DIAG.remove(mk);
            PART_CACHE.remove(mk);
            return new RemovalDrops(List.of(), 0, 0);
        }

        String ownerInstanceId = readInstanceId(custom);
        if (ownerInstanceId == null && journal != null && !journal.ownerInstanceId.isEmpty()) {
            ownerInstanceId = journal.ownerInstanceId;
        }
        String ownerBatchId = readActiveBatchId(custom);
        if (ownerBatchId == null && journal != null && journal.ownerBatchId != null) {
            ownerBatchId = journal.ownerBatchId;
        }

        Set<String> appliedTxIds = readAppliedTxIds(custom);
        List<RefundItemEntry> refunds = new ArrayList<>(readPendingRefundItems(registries, custom));
        List<FluidStack> unreturnedFluids = new ArrayList<>(readFluidListField(registries, custom, NBT_REFUND_FLUIDS));
        int unreturnedSrc = readIntField(custom, NBT_REFUND_SOURCE);
        int unreturnedMana = readIntField(custom, NBT_REFUND_MANA);
        List<FluidStack> unverifiedFluids = new ArrayList<>(readFluidListField(registries, custom, NBT_UNVERIFIED_FLUIDS));
        int unverifiedSrc = readIntField(custom, NBT_UNVERIFIED_SOURCE);
        int unverifiedMana = readIntField(custom, NBT_UNVERIFIED_MANA);
        long unverifiedFe = readLongField(custom, NBT_UNVERIFIED_ENERGY);
        boolean hadStaging = custom != null && custom.contains(NBT_STAGING, Tag.TAG_COMPOUND);
        CompoundTag stagingSnapshot = hadStaging ? custom.getCompound(NBT_STAGING).copy() : null;
        boolean hadPendingFe = custom != null && custom.contains(NBT_PENDING_FE_TICK, Tag.TAG_COMPOUND);
        if (hadPendingFe) {
            unverifiedFe += Math.max(0L, custom.getCompound(NBT_PENDING_FE_TICK).getLong("ExpectedFe"));
        }
        ActiveJob job = (custom != null && custom.contains(NBT_JOB, Tag.TAG_COMPOUND))
            ? ActiveJob.fromTag(registries, custom.getCompound(NBT_JOB))
            : null;

        if (journal != null) {
            for (PendingFaultTx tx : new ArrayList<>(journal.pendingTxs.values())) {
                if (tx == null) continue;
                if (appliedTxIds.contains(tx.txId())) {
                    if (tx.clearStaging()) hadStaging = false;
                    continue;
                }
                refunds.addAll(tx.items());
                unreturnedFluids.addAll(tx.validFluids());
                unreturnedSrc += tx.validSource();
                unreturnedMana += tx.validMana();
                unverifiedFluids.addAll(tx.unverifiedFluids());
                unverifiedSrc += tx.unverifiedSource();
                unverifiedMana += tx.unverifiedMana();
                unverifiedFe += tx.extraUnverifiedEnergy();
                if (tx.clearStaging()) {
                    hadStaging = false;
                }
                if (tx.jobSnapshot() != null) {
                    if (job == null || (job.batchId.equals(tx.jobSnapshot().batchId)
                        && tx.jobSnapshot().totalFePaid > job.totalFePaid)) {
                        job = tx.jobSnapshot();
                    }
                }
            }
        }

        // P1 (0.16.2): Before clearing controller NBT on removal, flush any CmnhPendingLedgerCompletions;
        // any entry whose ledger is currently unavailable is DURABLY persisted into SpaceRemovalReceiptData FIRST
        // BEFORE clearing controller NBT (so 200+ tick outages, dimension unload, or server restart NEVER lose it!).
        List<PendingLedgerCompletion> removalPendingLedgers = readPendingLedgerCompletions(custom);
        if (!removalPendingLedgers.isEmpty()) {
            Object effectiveScope = explicitServerScope != null
                ? explicitServerScope
                : (liveLevel != null ? liveLevel.getServer() : null);
            SpaceRemovalReceiptData receiptStoreForLedger = resolveReceiptData(liveLevel, explicitReceipts);
            for (PendingLedgerCompletion plc : removalPendingLedgers) {
                boolean recorded = W4ProductionLedger.recordCompletedBatchStrict(
                    liveLevel, null, null,
                    plc.ownerKey(), plc.initiatorUuid(), plc.initiatorTeamName(),
                    plc.dimensionId(), plc.pos(), plc.batchId(), plc.completedAt()
                );
                if (!recorded) {
                    if (receiptStoreForLedger != null) {
                        receiptStoreForLedger.putPendingLedgerCompletion(plc);
                    } else if (liveLevel != null) {
                        CurvyMagicMod.LOGGER.error(
                            "[SpaceEngine] Refusing to clear controller NBT at {}: both W4 ledger and SpaceRemovalReceiptData unavailable for pending completion {}",
                            mk, plc.batchId()
                        );
                        return new RemovalDrops(List.of(), 0, 0, true, List.of(), 0, 0);
                    }
                    String tid = UUID.randomUUID().toString();
                    PENDING_FAILED_LEDGER_COMPLETIONS.put(
                        new PendingFailedKey(effectiveScope, tid),
                        new DeferredLedgerRetry(liveLevel, receiptStoreForLedger, effectiveScope, plc)
                    );
                }
            }
        }

        // Attempt to clear persisted NBT FIRST
        boolean nbtCleared = true;
        if (custom != null && hasAnyPersistedEngineKeys(custom)) {
            CompoundTag cleared = custom.copy();
            removeAllPersistedEngineKeys(cleared);
            try {
                store.setCustomData(cleared);
                store.markDirty();
            } catch (Throwable clearEx) {
                boolean confirmedCleared = false;
                try {
                    CompoundTag readBack = store.getCustomData();
                    confirmedCleared = (readBack != null && !hasAnyPersistedEngineKeys(readBack));
                } catch (Throwable ignored) {
                    confirmedCleared = false;
                }
                if (!confirmedCleared) {
                    nbtCleared = false;
                    if (!nonCancelableHandoff) {
                        CurvyMagicMod.LOGGER.error(
                            "[SpaceEngine] settleRemoval failed clearing NBT at {}; preserving owner journal & lock for retry",
                            mk, clearEx
                        );
                        return new RemovalDrops(List.of(), 0, 0, true, List.of(), 0, 0);
                    }
                    if (!markRemovalSettled(liveLevel, explicitReceipts, explicitServerScope, settlementKey)) {
                        return new RemovalDrops(List.of(), 0, 0);
                    }
                    CurvyMagicMod.LOGGER.warn(
                        "[SpaceEngine] Non-cancelable removal NBT clear failed at {}; executing deduplicated single-shot handoff (key={})",
                        mk, settlementKey, clearEx
                    );
                }
            }
        }

        if (nbtCleared && settlementKey != null && !settlementKey.isEmpty()) {
            markRemovalSettled(liveLevel, explicitReceipts, explicitServerScope, settlementKey);
        }

        // Evict ONLY this controller instance's in-memory state
        if (ok != null) {
            if (journal != null) PENDING_FAULT_JOURNALS.remove(ok, journal);
            RUNTIME_BROKEN_LATCH.remove(ok);
        }
        LAST_IDLE_DIAG.remove(mk);
        PART_CACHE.remove(mk);

        List<ItemStack> drops = new ArrayList<>();
        List<ItemStack> unverifiedAuditItems = new ArrayList<>();
        int skippedUnverified = 0;
        int skippedCorrupted = 0;

        if (hadStaging && stagingSnapshot != null) {
            List<ItemStack> stagedIn = readRawItemList(registries, stagingSnapshot, NBT_STAGED_INPUTS);
            List<ItemStack> stagedKeep = readRawItemList(registries, stagingSnapshot, NBT_STAGED_KEEP);
            List<FluidStack> stagedFluids = readFluidListField(registries, stagingSnapshot, NBT_STAGED_FLUIDS);
            int stagedSrc = readIntField(stagingSnapshot, NBT_STAGED_SOURCE);
            int stagedMana = readIntField(stagingSnapshot, NBT_STAGED_MANA);
            unverifiedAuditItems.addAll(stagedIn);
            unverifiedAuditItems.addAll(stagedKeep);
            unverifiedFluids.addAll(stagedFluids);
            unverifiedSrc += stagedSrc;
            unverifiedMana += stagedMana;
            skippedUnverified += Math.max(1, stagedIn.size() + stagedKeep.size());
            CurvyMagicMod.LOGGER.error(
                "[SpaceEngine] Unresolved start-staging WAL on removal at {} (audit preserved, zero blind drop): inputs={}, keeps={}, fluids={}, source={}, mana={}",
                pos, stagedIn, stagedKeep, stagedFluids, stagedSrc, stagedMana
            );
        }
        if (!unverifiedFluids.isEmpty() || unverifiedSrc > 0 || unverifiedMana > 0 || unverifiedFe > 0L) {
            skippedUnverified += unverifiedFluids.size()
                + (unverifiedSrc > 0 ? 1 : 0)
                + (unverifiedMana > 0 ? 1 : 0)
                + (unverifiedFe > 0L ? 1 : 0);
            CurvyMagicMod.LOGGER.warn(
                "[SpaceEngine] Unverified resource audit records on removal at {}: fluids={}, source={}, mana={}, energy={}",
                pos, unverifiedFluids, unverifiedSrc, unverifiedMana, unverifiedFe
            );
        }
        if (!unreturnedFluids.isEmpty() || unreturnedSrc > 0 || unreturnedMana > 0) {
            CurvyMagicMod.LOGGER.warn(
                "[SpaceEngine] Confirmed unreturned non-item resources recorded on removal at {} (audit receipt): fluids={}, source={}, mana={}",
                pos, unreturnedFluids, unreturnedSrc, unreturnedMana
            );
        }

        for (RefundItemEntry entry : refunds) {
            if (entry == null) continue;
            if (entry.isCorrupted()) {
                skippedCorrupted++;
                CurvyMagicMod.LOGGER.error(
                    "[SpaceEngine] Skipping corrupted refund entry on confirmed removal at {}: {}",
                    pos, entry.rawCorruptTag()
                );
            } else if (entry.isUnverified()) {
                skippedUnverified++;
                if (entry.stack() != null && !entry.stack().isEmpty()) {
                    unverifiedAuditItems.add(entry.stack().copy());
                }
                CurvyMagicMod.LOGGER.warn(
                    "[SpaceEngine] Refusing to auto-drop unverified audit-hold refund on confirmed removal at {} (manual review required): {}",
                    pos, entry.stack()
                );
            } else if (entry.stack() != null && !entry.stack().isEmpty()) {
                splitAndAdd(drops, entry.stack());
            }
        }

        if (job != null) {
            for (EscrowedKeep ek : job.escrowedKeep) {
                if (ek != null && !ek.stack().isEmpty()) {
                    splitAndAdd(drops, ek.stack());
                }
            }
            if (job.outputWaiting) {
                for (OutputItem out : job.pendingOutputs) {
                    if (out != null && out.isValidRegisteredItem()) {
                        ItemStack tpl = out.createSingleTemplate();
                        int rem = out.count();
                        int maxS = Math.max(1, tpl.getMaxStackSize());
                        while (rem > 0) {
                            int step = Math.min(maxS, rem);
                            drops.add(tpl.copyWithCount(step));
                            rem -= step;
                        }
                    }
                }
            }
        }

        // Defensive P1 guard: if non-cancelable removal somehow lacks a deterministic settlementKey, NEVER blind-drop!
        if (nonCancelableHandoff && (settlementKey == null || settlementKey.isEmpty()) && !drops.isEmpty()) {
            CurvyMagicMod.LOGGER.error(
                "[SpaceEngine] Refusing blind drop without stable settlementKey at {}; preserving {} stacks as unverified audit record",
                pos, drops.size()
            );
            unverifiedAuditItems.addAll(drops);
            skippedUnverified += drops.size();
            drops.clear();
            settlementKey = "unverified:" + mk.dimensionId() + "@" + mk.pos().asLong() + ":" + UUID.randomUUID();
        }

        // P1-2 (0.15.5): Durably persist full component-preserving audit record into SpaceRemovalReceiptData!
        boolean hasAuditToSave = !unverifiedAuditItems.isEmpty()
            || !unverifiedFluids.isEmpty() || unverifiedSrc > 0 || unverifiedMana > 0
            || !unreturnedFluids.isEmpty() || unreturnedSrc > 0 || unreturnedMana > 0
            || skippedUnverified > 0;
        if (hasAuditToSave && settlementKey != null && !settlementKey.isEmpty()) {
            SpaceRemovalReceiptData receiptStore = resolveReceiptData(liveLevel, explicitReceipts);
            if (receiptStore != null) {
                receiptStore.putAuditRecord(new RemovalAuditRecord(
                    settlementKey,
                    dimensionId,
                    pos.immutable(),
                    ownerInstanceId,
                    ownerBatchId,
                    List.copyOf(unverifiedAuditItems),
                    List.copyOf(unverifiedFluids),
                    unverifiedSrc,
                    unverifiedMana,
                    List.copyOf(unreturnedFluids),
                    unreturnedSrc,
                    unreturnedMana,
                    skippedUnverified
                ));
            }
        }

        return new RemovalDrops(
            drops, skippedUnverified, skippedCorrupted,
            false, List.copyOf(unreturnedFluids), unreturnedSrc, unreturnedMana,
            List.copyOf(unverifiedAuditItems), List.copyOf(unverifiedFluids), unverifiedSrc, unverifiedMana,
            settlementKey
        );
    }

    private static void splitAndAdd(List<ItemStack> out, ItemStack stack) {
        if (stack == null || stack.isEmpty()) return;
        int rem = stack.getCount();
        int maxS = Math.max(1, stack.getMaxStackSize());
        while (rem > 0) {
            int step = Math.min(maxS, rem);
            out.add(stack.copyWithCount(step));
            rem -= step;
        }
    }

    /**
     * Proactively flushes unpersisted fault journals (locks, FePaid, classified refunds) into their
     * owning BlockEntities/StateStores before chunk unload clears in-memory entries (P1-3).
     */
    public static int flushPendingFaultsForChunk(String dimensionId, ChunkPos cp) {
        int flushed = 0;
        for (Map.Entry<OwnerKey, PendingFaultJournal> e : new ArrayList<>(PENDING_FAULT_JOURNALS.entrySet())) {
            OwnerKey ok = e.getKey();
            MachineKey mk = ok.machineKey();
            if (mk.dimensionId().equals(dimensionId) && new ChunkPos(mk.pos()).equals(cp)) {
                PendingFaultJournal j = e.getValue();
                if (j != null && j.lastStore != null && j.lastRegistries != null
                    && tryFlushFaultJournal(j.lastRegistries, ok, j.lastStore)) {
                    flushed++;
                }
            }
        }
        return flushed;
    }

    public static int flushPendingFaultsForDimension(String dimensionId) {
        int flushed = 0;
        for (Map.Entry<OwnerKey, PendingFaultJournal> e : new ArrayList<>(PENDING_FAULT_JOURNALS.entrySet())) {
            OwnerKey ok = e.getKey();
            if (ok.machineKey().dimensionId().equals(dimensionId)) {
                PendingFaultJournal j = e.getValue();
                if (j != null && j.lastStore != null && j.lastRegistries != null
                    && tryFlushFaultJournal(j.lastRegistries, ok, j.lastStore)) {
                    flushed++;
                }
            }
        }
        return flushed;
    }

    private static void flushAllPendingFaults() {
        for (Map.Entry<OwnerKey, PendingFaultJournal> e : new ArrayList<>(PENDING_FAULT_JOURNALS.entrySet())) {
            PendingFaultJournal j = e.getValue();
            if (j != null && j.lastStore != null && j.lastRegistries != null) {
                tryFlushFaultJournal(j.lastRegistries, e.getKey(), j.lastStore);
            }
        }
    }

    private static void onChunkUnload(ChunkEvent.Unload event) {
        if (!(event.getLevel() instanceof ServerLevel sl)) return;
        ResourceKey<Level> dim = sl.dimension();
        String dimId = dim.location().toString();
        ChunkPos cp = event.getChunk().getPos();
        // Flush any unpersisted fault journals BEFORE unloading chunk; NEVER clear failed-to-flush journals or locks!
        flushPendingFaultsForChunk(dimId, cp);
        LAST_STATUS.keySet().removeIf(gp -> gp.dimension().equals(dim) && new ChunkPos(gp.pos()).equals(cp));
        PART_CACHE.keySet().removeIf(mk -> mk.dimensionId().equals(dimId) && new ChunkPos(mk.pos()).equals(cp));
        LAST_IDLE_DIAG.keySet().removeIf(mk -> mk.dimensionId().equals(dimId) && new ChunkPos(mk.pos()).equals(cp));
        RUNTIME_BROKEN_LATCH.removeIf(ok ->
            ok.machineKey().dimensionId().equals(dimId)
            && new ChunkPos(ok.machineKey().pos()).equals(cp)
            && !PENDING_FAULT_JOURNALS.containsKey(ok)
        );
    }

    private static void onLevelUnload(LevelEvent.Unload event) {
        if (!(event.getLevel() instanceof ServerLevel sl)) return;
        ResourceKey<Level> dim = sl.dimension();
        String dimId = dim.location().toString();
        retryAndEvictPendingFailedRemovalsForDimension(sl.getServer(), dimId);
        flushPendingFaultsForDimension(dimId);
        LAST_STATUS.keySet().removeIf(gp -> gp.dimension().equals(dim));
        PART_CACHE.keySet().removeIf(mk -> mk.dimensionId().equals(dimId));
        LAST_IDLE_DIAG.keySet().removeIf(mk -> mk.dimensionId().equals(dimId));
        RUNTIME_BROKEN_LATCH.removeIf(ok ->
            ok.machineKey().dimensionId().equals(dimId)
            && !PENDING_FAULT_JOURNALS.containsKey(ok)
        );
    }

    /** Clears all recipes (called from KubeJS before registering on reload). */
    public static void clearAllRecipes() {
        RECIPES.clear();
        LAST_IDLE_DIAG.clear();
        RUNTIME_BROKEN_LATCH.clear();
        PENDING_FAULT_JOURNALS.clear();
        PART_CACHE.clear();
        SCOPED_SETTLED_REMOVAL_KEYS.clear();
        PENDING_FAILED_REMOVALS.clear();
        PENDING_FAILED_LEDGER_COMPLETIONS.clear();
    }

    /** Clears recipes for a specific controller ID. */
    public static void clearRecipes(String machineId) {
        ResourceLocation rl = ResourceLocation.tryParse(machineId);
        if (rl != null) RECIPES.remove(rl);
    }

    /**
     * Legacy 11-arg KubeJS registration entry point preserved 100% intact for L1/L2/M3/G1.
     */
    public static void registerRecipe(
        String id,
        String machineIdStr,
        @Nullable String requiredDimension,
        @Nullable List<String> consumedItems,
        @Nullable List<String> catalystItems,
        @Nullable List<String> consumedFluids,
        @Nullable List<String> outputs,
        long fePerTick,
        int durationTicks,
        @Nullable String speedCatalystSpec,
        int boostedDurationTicks
    ) {
        registerRecipeInternal(
            id, machineIdStr, requiredDimension,
            consumedItems, catalystItems, List.of(),
            consumedFluids, 0, 0,
            outputs, fePerTick, durationTicks,
            false, speedCatalystSpec, boostedDurationTicks,
            false
        );
    }

    /**
     * Extended KubeJS registration entry point for M2.3 (D1/L3/T1/L5/W2/D2) and future W4:
     * supports locked {@code keptItems} escrow, Ars Nouveau {@code consumedSource}, reserved
     * {@code consumedMana}, and D1's {@code rejectModifiedInputs} strict purity filter.
     */
    public static void registerFactoryRecipe(
        String id,
        String machineIdStr,
        @Nullable String requiredDimension,
        @Nullable List<String> consumedItems,
        @Nullable List<String> keptItems,
        @Nullable List<String> consumedFluids,
        int consumedSource,
        int consumedMana,
        @Nullable List<String> outputs,
        long fePerTick,
        int durationTicks,
        boolean rejectModifiedInputs,
        @Nullable String speedCatalystSpec,
        int boostedDurationTicks
    ) {
        registerRecipeInternal(
            id, machineIdStr, requiredDimension,
            consumedItems, List.of(), keptItems,
            consumedFluids, consumedSource, consumedMana,
            outputs, fePerTick, durationTicks,
            rejectModifiedInputs, speedCatalystSpec, boostedDurationTicks,
            false
        );
    }

    /** M2.4 overload for recipes requiring an authorized non-spectator initiator (e.g. W4 Astral Mana Tower). */
    public static void registerAuthorizedFactoryRecipe(
        String id,
        String machineIdStr,
        @Nullable String requiredDimension,
        @Nullable List<String> consumedItems,
        @Nullable List<String> keptItems,
        @Nullable List<String> consumedFluids,
        int consumedSource,
        int consumedMana,
        @Nullable List<String> outputs,
        long fePerTick,
        int durationTicks,
        boolean rejectModifiedInputs,
        @Nullable String speedCatalystSpec,
        int boostedDurationTicks
    ) {
        registerRecipeInternal(
            id, machineIdStr, requiredDimension,
            consumedItems, List.of(), keptItems,
            consumedFluids, consumedSource, consumedMana,
            outputs, fePerTick, durationTicks,
            rejectModifiedInputs, speedCatalystSpec, boostedDurationTicks,
            true
        );
    }

    private static void registerRecipeInternal(
        String id,
        String machineIdStr,
        @Nullable String requiredDimension,
        @Nullable List<String> consumedItems,
        @Nullable List<String> catalystItems,
        @Nullable List<String> keptItems,
        @Nullable List<String> consumedFluids,
        int consumedSource,
        int consumedMana,
        @Nullable List<String> outputs,
        long fePerTick,
        int durationTicks,
        boolean rejectModifiedInputs,
        @Nullable String speedCatalystSpec,
        int boostedDurationTicks,
        boolean requiresAuthorizedInitiator
    ) {
        ResourceLocation machineId = ResourceLocation.tryParse(machineIdStr);
        if (machineId == null || id == null || id.isEmpty()) return;
        List<ItemRequirement> cItems = parseItemReqs(consumedItems);
        List<ItemRequirement> catItems = parseItemReqs(catalystItems);
        List<ItemRequirement> kItems = parseItemReqs(keptItems);
        List<FluidRequirement> cFluids = parseFluidReqs(consumedFluids);
        List<OutputItem> outItems = parseOutputs(outputs);
        if (outItems.isEmpty()) {
            CurvyMagicMod.LOGGER.error("SpaceMultiblockEngine rejected recipe '{}' with empty outputs.", id);
            return;
        }
        for (OutputItem out : outItems) {
            if (!out.isValidRegisteredItem()) {
                CurvyMagicMod.LOGGER.error(
                    "SpaceMultiblockEngine rejected recipe '{}' due to unregistered or invalid output item '{}'.",
                    id, out.itemId()
                );
                return;
            }
        }

        SpaceRecipe recipe = new SpaceRecipe(
            id,
            machineId,
            (requiredDimension != null && !requiredDimension.isEmpty()) ? requiredDimension : null,
            List.copyOf(cItems),
            List.copyOf(catItems),
            List.copyOf(kItems),
            List.copyOf(cFluids),
            Math.max(0, consumedSource),
            Math.max(0, consumedMana),
            List.copyOf(outItems),
            Math.max(0L, fePerTick),
            Math.max(1, durationTicks),
            rejectModifiedInputs,
            (speedCatalystSpec != null && !speedCatalystSpec.isEmpty()) ? speedCatalystSpec : null,
            boostedDurationTicks > 0 ? boostedDurationTicks : Math.max(1, durationTicks),
            requiresAuthorizedInitiator
        );
        RECIPES.computeIfAbsent(machineId, k -> new CopyOnWriteArrayList<>()).add(recipe);
    }

    public static List<SpaceRecipe> getRecipes(ResourceLocation machineId) {
        return RECIPES.getOrDefault(machineId, Collections.emptyList());
    }

    private static List<ItemRequirement> parseItemReqs(@Nullable List<String> raw) {
        if (raw == null || raw.isEmpty()) return List.of();
        List<ItemRequirement> out = new ArrayList<>(raw.size());
        for (String entry : raw) {
            if (entry == null || entry.isEmpty()) continue;
            int sep = entry.lastIndexOf('|');
            String spec = sep > 0 ? entry.substring(0, sep).trim() : entry.trim();
            int count = 1;
            if (sep > 0) {
                try {
                    count = Math.max(1, Integer.parseInt(entry.substring(sep + 1).trim()));
                } catch (NumberFormatException ignored) {
                    count = 1;
                }
            }
            if (!spec.isEmpty()) out.add(new ItemRequirement(spec, count));
        }
        return out;
    }

    private static List<FluidRequirement> parseFluidReqs(@Nullable List<String> raw) {
        if (raw == null || raw.isEmpty()) return List.of();
        List<FluidRequirement> out = new ArrayList<>(raw.size());
        for (String entry : raw) {
            if (entry == null || entry.isEmpty()) continue;
            int sep = entry.lastIndexOf('|');
            if (sep <= 0) continue;
            String fid = entry.substring(0, sep).trim();
            int amt = 0;
            try {
                amt = Integer.parseInt(entry.substring(sep + 1).trim());
            } catch (NumberFormatException ignored) {
                amt = 0;
            }
            if (!fid.isEmpty() && amt > 0) out.add(new FluidRequirement(fid, amt));
        }
        return out;
    }

    private static List<OutputItem> parseOutputs(@Nullable List<String> raw) {
        if (raw == null || raw.isEmpty()) return List.of();
        List<OutputItem> out = new ArrayList<>(raw.size());
        for (String entry : raw) {
            if (entry == null || entry.isEmpty()) continue;
            int sep = entry.lastIndexOf('|');
            String iid = sep > 0 ? entry.substring(0, sep).trim() : entry.trim();
            int count = 1;
            if (sep > 0) {
                try {
                    count = Math.max(1, Integer.parseInt(entry.substring(sep + 1).trim()));
                } catch (NumberFormatException ignored) {
                    count = 1;
                }
            }
            if (!iid.isEmpty()) out.add(new OutputItem(iid, count));
        }
        return out;
    }

    // ── Live MBD2 tick bridge ──

    private static void onMachineTick(MachineTickEvent event) {
        if (!(event.machine instanceof MBDMultiblockMachine mb) || !isSpaceMachine(mb)) return;
        Level level = mb.getLevel();
        if (!(level instanceof ServerLevel sl)) return;
        tickServer(sl, mb);
    }

    private static void tickServer(ServerLevel sl, MBDMultiblockMachine mb) {
        BlockPos pos = mb.getPos().immutable();
        String dimId = sl.dimension().location().toString();
        GlobalPos statusKey = GlobalPos.of(sl.dimension(), pos);
        MachineKey mk = new MachineKey(dimId, pos);
        if (!mb.isFormed()) {
            PART_CACHE.remove(mk);
            LAST_IDLE_DIAG.remove(mk);
            LAST_STATUS.put(statusKey, STATUS_UNFORMED);
            setStateIfDifferent(mb, "base");
            return;
        }

        CollectedParts parts = getOrCollectParts(mk, adaptMbdPartSource(mb));
        if (!parts.allPartsValid()) {
            // One or more hatches are unloaded, invalid, removed, or replaced mid-tick: pause safely without consuming!
            PART_CACHE.remove(mk);
            int safePause = LAST_STATUS.getOrDefault(statusKey, STATUS_IDLE);
            if (safePause == STATUS_RUNNING) safePause = STATUS_IDLE;
            LAST_STATUS.put(statusKey, safePause);
            setStateIfDifferent(mb, "formed");
            return;
        }

        int nextStatus = tickEngine(
            sl.registryAccess(),
            sl,
            mb.getDefinition().id(),
            pos,
            dimId,
            sl.getGameTime(),
            mbStore(mb),
            parts.itemInputs(),
            parts.catalystHandlers(),
            parts.itemOutputs(),
            parts.fluidInputs(),
            parts.sourceInputs(),
            parts.manaInputs(),
            parts.energyInputs(),
            true
        );

        LAST_STATUS.put(statusKey, nextStatus);
        if (nextStatus == STATUS_RUNNING) {
            setStateIfDifferent(mb, "working");
        } else if (nextStatus == STATUS_POWER_PAUSED
            || nextStatus == STATUS_OUTPUT_FULL
            || nextStatus == STATUS_KEEP_RETURN_BLOCKED
            || nextStatus == STATUS_LOCK_BROKEN
            || nextStatus == STATUS_AWAITING_AUTH) {
            setStateIfDifferent(mb, "waiting");
        } else {
            setStateIfDifferent(mb, "formed");
        }
    }

    /**
     * Core deterministic server-tick state machine (directly callable by both live MBD2 and offline JVM tests).
     *
     * @param throttleIdleScan when {@code true}, scans recipes every 5 ticks when idle (production behavior);
     *                         offline unit tests can pass {@code false} or step {@code gameTime} by 5.
     */
    public static int tickEngine(
        HolderLookup.Provider registries,
        @Nullable ServerLevel liveLevel,
        ResourceLocation machineId,
        BlockPos pos,
        String dimensionId,
        long gameTime,
        StateStore store,
        List<IItemHandler> itemInputs,
        List<IItemHandler> catalystHandlers,
        List<IItemHandler> itemOutputs,
        List<FluidPort> fluidInputs,
        List<SourcePort> sourceInputs,
        List<ManaPort> manaInputs,
        List<EnergyPort> energyInputs,
        boolean throttleIdleScan
    ) {
        return tickEngine(
            registries, liveLevel, null, machineId, pos, dimensionId, gameTime, store,
            itemInputs, catalystHandlers, itemOutputs, fluidInputs, sourceInputs, manaInputs, energyInputs,
            throttleIdleScan
        );
    }

    /** Overload accepting an explicit {@link W4ProductionLedger.W4ProductionLedgerData} for offline W4 ownership tests. */
    public static int tickEngine(
        HolderLookup.Provider registries,
        @Nullable ServerLevel liveLevel,
        @Nullable W4ProductionLedger.W4ProductionLedgerData explicitW4Ledger,
        ResourceLocation machineId,
        BlockPos pos,
        String dimensionId,
        long gameTime,
        StateStore store,
        List<IItemHandler> itemInputs,
        List<IItemHandler> catalystHandlers,
        List<IItemHandler> itemOutputs,
        List<FluidPort> fluidInputs,
        List<SourcePort> sourceInputs,
        List<ManaPort> manaInputs,
        List<EnergyPort> energyInputs,
        boolean throttleIdleScan
    ) {
        return tickEngine(
            registries, liveLevel, explicitW4Ledger, null, machineId, pos, dimensionId, gameTime, store,
            itemInputs, catalystHandlers, itemOutputs, fluidInputs, sourceInputs, manaInputs, energyInputs,
            throttleIdleScan
        );
    }

    /** Overload accepting both explicit W4 ledger and explicit FTB Quests sync sink for offline P0/P1-1 tests. */
    public static int tickEngine(
        HolderLookup.Provider registries,
        @Nullable ServerLevel liveLevel,
        @Nullable W4ProductionLedger.W4ProductionLedgerData explicitW4Ledger,
        @Nullable W4ProductionLedger.QuestSyncSink explicitQuestSink,
        ResourceLocation machineId,
        BlockPos pos,
        String dimensionId,
        long gameTime,
        StateStore store,
        List<IItemHandler> itemInputs,
        List<IItemHandler> catalystHandlers,
        List<IItemHandler> itemOutputs,
        List<FluidPort> fluidInputs,
        List<SourcePort> sourceInputs,
        List<ManaPort> manaInputs,
        List<EnergyPort> energyInputs,
        boolean throttleIdleScan
    ) {
        MachineKey mk = new MachineKey(dimensionId, pos);
        CompoundTag initialCustom;
        try {
            initialCustom = store.getCustomData();
        } catch (Throwable ex) {
            CurvyMagicMod.LOGGER.error("[SpaceEngine] Failed reading store at {}; halting fail-closed", mk, ex);
            return STATUS_LOCK_BROKEN;
        }

        // 0-0 (P1-1 0.16.1): Automatically retry any persisted CmnhPendingLedgerCompletions (NEVER re-emits outputs!).
        if (initialCustom != null && initialCustom.contains(NBT_PENDING_LEDGER, Tag.TAG_LIST)) {
            flushPendingLedgerCompletions(liveLevel, explicitW4Ledger, explicitQuestSink, store, mk);
            try {
                initialCustom = store.getCustomData();
            } catch (Throwable ex) {
                CurvyMagicMod.LOGGER.error("[SpaceEngine] Failed re-reading store after pending ledger flush at {}", mk, ex);
                return STATUS_LOCK_BROKEN;
            }
        }

        // 0a (P1-1): Strictly resolve instance ownership! A blank new store (no CmnhSpaceInstanceId / no matching BatchId)
        // NEVER inherits an old controller's fault journal or runtime lock at the same coordinates!
        OwnerKey matchedOwner = findMatchingOwnerKey(mk, initialCustom);
        if (matchedOwner != null && PENDING_FAULT_JOURNALS.containsKey(matchedOwner)) {
            tryFlushFaultJournal(registries, matchedOwner, store);
            return STATUS_LOCK_BROKEN;
        }

        // 0a-2: If this store's (instanceId, batchId) or legacy canonical SHA-256 key was already settled by a prior non-cancelable removal, never resume!
        String existingSettlementKey = buildRemovalSettlementKey(mk, initialCustom, null);
        if (isRemovalAlreadySettled(liveLevel, null, null, existingSettlementKey)) {
            return STATUS_LOCK_BROKEN;
        }

        // 0b. Broken/unverified lock check FIRST: NEVER auto-repay or start/advance work under lock!
        if (isLockBroken(initialCustom) || (matchedOwner != null && RUNTIME_BROKEN_LATCH.contains(matchedOwner))) {
            return STATUS_LOCK_BROKEN;
        }

        // 0b-2 (P1-3): Unresolved PendingFeTick WAL in NBT (e.g. crash/hard reload after draining FE before commit)
        // -> NEVER resume and double-charge; immediately lock fail-closed with UnverifiedEnergyAudit!
        if (initialCustom != null && initialCustom.contains(NBT_PENDING_FE_TICK, Tag.TAG_COMPOUND)) {
            CompoundTag pft = initialCustom.getCompound(NBT_PENDING_FE_TICK);
            long auditFe = Math.max(0L, pft.getLong("ExpectedFe"));
            ActiveJob existingJob = readJob(registries, store);
            CurvyMagicMod.LOGGER.error(
                "[SpaceEngine] Detected unresolved PendingFeTick WAL on reload/tick at {} (expectedFe={}); halting fail-closed to prevent double-charge",
                mk, auditFe
            );
            if (existingJob != null) {
                persistJobFaultLock(registries, store, mk, existingJob, auditFe);
            } else {
                safeSetLockBrokenWithLatch(registries, store, mk);
            }
            return STATUS_LOCK_BROKEN;
        }

        // 0c. Priority: drain any persisted refund queue via Write-Ahead persistence before any work
        if (hasPendingRefunds(initialCustom)) {
            int repayStatus = repayPendingRefunds(
                registries, pos, mk, store, itemInputs, fluidInputs, sourceInputs, manaInputs
            );
            if (repayStatus != STATUS_IDLE) {
                return repayStatus;
            }
        }

        ActiveJob job = readJob(registries, store);

        // 1. Active job: finish output/keep delivery or advance strictly by actually-extracted 64-bit FE
        if (job != null) {
            LAST_IDLE_DIAG.remove(mk);
            if (job.outputWaiting) {
                return attemptOutputDelivery(
                    registries, liveLevel, explicitW4Ledger, explicitQuestSink, machineId, pos, mk, gameTime, store,
                    itemInputs, catalystHandlers, itemOutputs, job
                );
            }

            if (job.fePerTick > 0L) {
                long totalRequired = job.totalFeRequired();
                long remainingFe = Math.max(0L, totalRequired - job.totalFePaid);
                long tickTarget = Math.min(job.fePerTick, remainingFe);

                if (tickTarget > 0L) {
                    long extractable;
                    try {
                        extractable = simulateExtractableEnergy(energyInputs, tickTarget);
                    } catch (Throwable ex) {
                        CurvyMagicMod.LOGGER.error(
                            "[SpaceEngine] Energy simulate threw at {}; halting fail-closed", pos, ex
                        );
                        persistJobFaultLock(registries, store, mk, job, 0L);
                        return STATUS_LOCK_BROKEN;
                    }
                    if (extractable < tickTarget) {
                        return STATUS_POWER_PAUSED;
                    }

                    // P1-3: Write-Ahead PendingFeTick BEFORE draining ANY energy!
                    // If this pre-drain write fails, abort immediately with 0 FE drained!
                    try {
                        writePendingFeTickWal(store, job.batchId, tickTarget, job.totalFePaid);
                    } catch (Throwable walEx) {
                        CurvyMagicMod.LOGGER.error(
                            "[SpaceEngine] Pre-drain PendingFeTick WAL failed at {}; aborting with 0 FE drained",
                            pos, walEx
                        );
                        safeSetLockBrokenWithLatch(registries, store, mk);
                        return STATUS_LOCK_BROKEN;
                    }

                    SafeEnergyOutcome eo = drainEnergySafe(pos, energyInputs, tickTarget);
                    if (eo.confirmedDrained() > 0L) {
                        job.totalFePaid += eo.confirmedDrained();
                        job.progressTicks = (int) Math.min(job.durationTicks, job.totalFePaid / job.fePerTick);
                    }
                    if (eo.faulted()) {
                        if (job.totalFePaid >= totalRequired) {
                            job.progressTicks = job.durationTicks;
                            job.outputWaiting = true;
                        }
                        CurvyMagicMod.LOGGER.error(
                            "[SpaceEngine] Energy drain/markDirty faulted at {} (confirmedDrained={}, unverifiedAudit={}); persisting FePaid={} and halting fail-closed",
                            pos, eo.confirmedDrained(), eo.unverifiedAuditFe(), job.totalFePaid
                        );
                        persistJobFaultLock(registries, store, mk, job, eo.unverifiedAuditFe());
                        return STATUS_LOCK_BROKEN;
                    }
                    if (eo.confirmedDrained() <= 0L) {
                        // Nothing drained: cleanly clear PendingFeTick WAL
                        try {
                            commitFeTickJob(registries, store, job);
                        } catch (Throwable ex) {
                            persistJobFaultLock(registries, store, mk, job, 0L);
                            return STATUS_LOCK_BROKEN;
                        }
                        return STATUS_POWER_PAUSED;
                    }
                }

                if (job.totalFePaid >= totalRequired) {
                    job.progressTicks = job.durationTicks;
                    job.outputWaiting = true;
                    try {
                        commitFeTickJob(registries, store, job);
                    } catch (Throwable ex) {
                        CurvyMagicMod.LOGGER.error(
                            "[SpaceEngine] Failed persisting completed FE payment at {}; locking fail-closed to prevent double-charge",
                            pos, ex
                        );
                        persistJobFaultLock(registries, store, mk, job, tickTarget);
                        return STATUS_LOCK_BROKEN;
                    }
                    return attemptOutputDelivery(
                        registries, liveLevel, explicitW4Ledger, explicitQuestSink, machineId, pos, mk, gameTime, store,
                        itemInputs, catalystHandlers, itemOutputs, job
                    );
                } else {
                    try {
                        commitFeTickJob(registries, store, job);
                    } catch (Throwable ex) {
                        CurvyMagicMod.LOGGER.error(
                            "[SpaceEngine] Failed persisting FE tick progress at {}; locking fail-closed to prevent double-charge",
                            pos, ex
                        );
                        persistJobFaultLock(registries, store, mk, job, tickTarget);
                        return STATUS_LOCK_BROKEN;
                    }
                    return STATUS_RUNNING;
                }
            } else {
                job.progressTicks++;
                if (job.progressTicks >= job.durationTicks) {
                    job.outputWaiting = true;
                    try {
                        writeJob(registries, store, job);
                    } catch (Throwable ex) {
                        CurvyMagicMod.LOGGER.error("[SpaceEngine] Failed persisting 0-FE completion at {}", pos, ex);
                        persistJobFaultLock(registries, store, mk, job, 0L);
                        return STATUS_LOCK_BROKEN;
                    }
                    return attemptOutputDelivery(
                        registries, liveLevel, explicitW4Ledger, explicitQuestSink, machineId, pos, mk, gameTime, store,
                        itemInputs, catalystHandlers, itemOutputs, job
                    );
                } else {
                    try {
                        writeJob(registries, store, job);
                    } catch (Throwable ex) {
                        CurvyMagicMod.LOGGER.error("[SpaceEngine] Failed persisting 0-FE tick at {}", pos, ex);
                        persistJobFaultLock(registries, store, mk, job, 0L);
                        return STATUS_LOCK_BROKEN;
                    }
                    return STATUS_RUNNING;
                }
            }
        }

        // 2. Idle: scan registered recipes (preserve last idle diagnostic on non-scan ticks to prevent UI flicker)
        if (throttleIdleScan && (gameTime % 5L) != 0L) {
            return LAST_IDLE_DIAG.getOrDefault(mk, STATUS_IDLE);
        }

        List<SpaceRecipe> candidates = RECIPES.getOrDefault(machineId, Collections.emptyList());
        if (candidates.isEmpty()) {
            LAST_IDLE_DIAG.put(mk, STATUS_IDLE);
            return STATUS_IDLE;
        }

        boolean sawWrongDim = false;
        boolean sawMatchingDim = false;
        boolean sawWrongDimInputMatched = false;
        boolean sawOutputFull = false;
        boolean sawPowerPaused = false;
        boolean sawAwaitingAuth = false;
        boolean sawAuthInputsMatched = false;
        W4Authorization currentAuth = readW4Authorization(initialCustom);

        for (SpaceRecipe recipe : candidates) {
            if (recipe.requiredDimension() != null && !recipe.requiredDimension().equals(dimensionId)) {
                sawWrongDim = true;
                if (hasAllCatalysts(catalystHandlers, itemInputs, recipe.catalystItems(), recipe.rejectModifiedInputs())
                    && hasAllItemsAndKeep(itemInputs, catalystHandlers, recipe.consumedItems(), recipe.keptItems(), recipe.rejectModifiedInputs())
                    && hasAllFluids(fluidInputs, recipe.consumedFluids())
                    && hasAllSource(sourceInputs, recipe.consumedSource())
                    && hasAllMana(manaInputs, recipe.consumedMana())) {
                    sawWrongDimInputMatched = true;
                }
                continue;
            }
            sawMatchingDim = true;
            if (!areOutputsValid(recipe.outputs())) {
                CurvyMagicMod.LOGGER.error(
                    "SpaceMultiblockEngine skipping recipe '{}' due to unregistered output item.", recipe.id()
                );
                continue;
            }
            if (recipe.requiresAuthorizedInitiator() && currentAuth == null) {
                sawAwaitingAuth = true;
                if (hasAllCatalysts(catalystHandlers, itemInputs, recipe.catalystItems(), recipe.rejectModifiedInputs())
                    && hasAllItemsAndKeep(itemInputs, catalystHandlers, recipe.consumedItems(), recipe.keptItems(), recipe.rejectModifiedInputs())
                    && hasAllFluids(fluidInputs, recipe.consumedFluids())
                    && hasAllSource(sourceInputs, recipe.consumedSource())
                    && hasAllMana(manaInputs, recipe.consumedMana())) {
                    sawAuthInputsMatched = true;
                }
                continue;
            }
            if (!hasAllCatalysts(catalystHandlers, itemInputs, recipe.catalystItems(), recipe.rejectModifiedInputs())) continue;
            if (!hasAllItemsAndKeep(itemInputs, catalystHandlers, recipe.consumedItems(), recipe.keptItems(), recipe.rejectModifiedInputs())) continue;
            if (!hasAllFluids(fluidInputs, recipe.consumedFluids())) continue;
            if (!hasAllSource(sourceInputs, recipe.consumedSource())) continue;
            if (!hasAllMana(manaInputs, recipe.consumedMana())) continue;
            if (!canInsertAllOutputs(itemOutputs, recipe.outputs())) {
                sawOutputFull = true;
                continue;
            }
            if (recipe.fePerTick() > 0L) {
                long simFe;
                try {
                    simFe = simulateExtractableEnergy(energyInputs, recipe.fePerTick());
                } catch (Throwable ex) {
                    CurvyMagicMod.LOGGER.error("[SpaceEngine] Idle energy simulate threw at {}", pos, ex);
                    safeSetLockBrokenWithLatch(registries, store, mk);
                    return STATUS_LOCK_BROKEN;
                }
                if (simFe < recipe.fePerTick()) {
                    sawPowerPaused = true;
                    continue;
                }
            }

            // P1-2 & P1-3 (0.15.4): Collect exact real stacks (with full components) & fluids from hatches BEFORE
            // extracting anything, and persist them + CmnhSpaceInstanceId into CmnhSpaceStaging WAL!
            String batchId = UUID.randomUUID().toString();
            PlannedStartSnapshot planned = collectPlannedStartSnapshot(
                itemInputs, catalystHandlers, fluidInputs, recipe
            );
            try {
                writeStartStagingWal(registries, store, batchId, recipe, planned);
            } catch (Throwable walEx) {
                CurvyMagicMod.LOGGER.error(
                    "[SpaceEngine] Pre-flight staging WAL failed before batch '{}' at {}; aborting with ZERO consumption",
                    recipe.id(), pos, walEx
                );
                safeSetLockBrokenWithLatch(registries, store, mk);
                return STATUS_LOCK_BROKEN;
            }

            ConsumptionReceipt receipt = consumeInputsTransactional(
                registries, pos, mk, batchId, store,
                itemInputs, catalystHandlers, fluidInputs, sourceInputs, manaInputs,
                recipe.consumedItems(), recipe.keptItems(),
                recipe.consumedFluids(), recipe.consumedSource(), recipe.consumedMana(),
                recipe.rejectModifiedInputs()
            );
            if (!receipt.success()) {
                CompoundTag afterFail = null;
                try {
                    afterFail = store.getCustomData();
                } catch (Throwable ignored) {
                    // fail-closed below
                }
                OwnerKey failOwner = findMatchingOwnerKey(mk, afterFail);
                if (afterFail == null || isLockBroken(afterFail)
                    || (failOwner != null && (RUNTIME_BROKEN_LATCH.contains(failOwner) || PENDING_FAULT_JOURNALS.containsKey(failOwner)))) {
                    return STATUS_LOCK_BROKEN;
                }
                if (hasPendingRefunds(afterFail)) {
                    LAST_IDLE_DIAG.put(mk, STATUS_KEEP_RETURN_BLOCKED);
                    return STATUS_KEEP_RETURN_BLOCKED;
                }
                continue;
            }

            boolean boosted = recipe.speedCatalystSpec() != null
                && hasCatalyst(catalystHandlers, itemInputs, new ItemRequirement(recipe.speedCatalystSpec(), 1), false);

            ActiveJob newJob = new ActiveJob();
            newJob.batchId = batchId;
            newJob.recipeId = recipe.id();
            newJob.progressTicks = 0;
            newJob.durationTicks = boosted ? recipe.boostedDurationTicks() : recipe.durationTicks();
            newJob.fePerTick = recipe.fePerTick();
            newJob.totalFePaid = 0L;
            newJob.lensBoosted = boosted;
            newJob.outputWaiting = false;
            newJob.pendingOutputs = new ArrayList<>(recipe.outputs());
            newJob.escrowedKeep = new ArrayList<>(receipt.escrowedKeep());
            if (recipe.requiresAuthorizedInitiator() && currentAuth != null) {
                // Freeze initiation snapshot into CmnhSpaceJob so later team switches or logouts NEVER alter ownership!
                newJob.initiatorUuid = currentAuth.initiatorUuid();
                newJob.authOwnerKey = currentAuth.ownerKey();
                newJob.authOwnerName = currentAuth.ownerDisplayName();
            }
            try {
                commitStartedJob(registries, store, newJob);
            } catch (Throwable ex) {
                // P1-1 (0.15.2): MUST read back store and verify BatchId BEFORE deciding whether to roll back!
                // If commit already landed (e.g. setCustomData updated state then threw, or markDirty threw),
                // NEVER refund inputs/keep alongside the committed Job (prevents double-keep on settleRemoval!).
                Boolean committed = null;
                try {
                    ActiveJob persisted = readJob(registries, store);
                    committed = (persisted != null && batchId.equals(persisted.batchId));
                } catch (Throwable readEx) {
                    CurvyMagicMod.LOGGER.error(
                        "[SpaceEngine] Read-back failed after commitStartedJob exception for '{}' at {}; refusing blind rollback",
                        recipe.id(), pos, readEx
                    );
                }

                if (Boolean.TRUE.equals(committed)) {
                    CurvyMagicMod.LOGGER.error(
                        "[SpaceEngine] commitStartedJob threw after Job '{}' (batchId={}) ALREADY landed at {}; locking job without refunding to keep Job & refunds strictly mutually exclusive",
                        recipe.id(), batchId, pos, ex
                    );
                    persistJobFaultLock(registries, store, mk, newJob, 0L);
                    return STATUS_LOCK_BROKEN;
                }
                if (committed == null) {
                    // Uncertain whether Job landed: NEVER refund blindly; hold fail-closed for audit!
                    safeSetLockBrokenWithLatch(registries, store, mk);
                    return STATUS_LOCK_BROKEN;
                }

                // Confirmed committed == FALSE: Job did NOT land, safe to execute deterministic full rollback
                CurvyMagicMod.LOGGER.error(
                    "[SpaceEngine] Confirmed job '{}' (batchId={}) did NOT commit at {}; executing deterministic full rollback",
                    recipe.id(), batchId, pos, ex
                );
                rollbackConsumptionReceipt(
                    registries, pos, mk, batchId + ":rollback", store,
                    itemInputs, catalystHandlers, fluidInputs, sourceInputs, manaInputs,
                    receipt.takenItems(), receipt.takenFluids(), receipt.takenSources(), receipt.takenManas(),
                    List.of(), List.of(), 0, 0, true
                );
                return STATUS_LOCK_BROKEN;
            }
            LAST_IDLE_DIAG.remove(mk);
            return STATUS_RUNNING;
        }

        int idleDiag;
        if (sawAuthInputsMatched) idleDiag = STATUS_AWAITING_AUTH;
        else if (sawOutputFull) idleDiag = STATUS_OUTPUT_FULL;
        else if (sawPowerPaused) idleDiag = STATUS_POWER_PAUSED;
        else if (sawAwaitingAuth) idleDiag = STATUS_AWAITING_AUTH;
        else idleDiag = (sawWrongDim && (!sawMatchingDim || sawWrongDimInputMatched)) ? STATUS_WRONG_DIM : STATUS_IDLE;
        LAST_IDLE_DIAG.put(mk, idleDiag);
        return idleDiag;
    }

    /**
     * Delivers {@code job.pendingOutputs} and returns {@code job.escrowedKeep} one item at a time
     * with Write-Ahead persistence (WAL) so an {@code onContentsChanged} or persistence exception
     * can NEVER duplicate or void items.
     */
    private static int attemptOutputDelivery(
        HolderLookup.Provider registries,
        @Nullable ServerLevel liveLevel,
        @Nullable W4ProductionLedger.W4ProductionLedgerData explicitW4Ledger,
        @Nullable W4ProductionLedger.QuestSyncSink explicitQuestSink,
        ResourceLocation machineId,
        BlockPos pos,
        MachineKey mk,
        long gameTime,
        StateStore store,
        List<IItemHandler> itemInputs,
        List<IItemHandler> catalystHandlers,
        List<IItemHandler> itemOutputs,
        ActiveJob job
    ) {
        if (!job.pendingOutputs.isEmpty() && !areOutputsValid(job.pendingOutputs)) {
            CurvyMagicMod.LOGGER.error(
                "[SpaceEngine] Paused job '{}' at {}: pending outputs contain an unregistered item ID.",
                job.recipeId, pos
            );
            job.outputWaiting = true;
            try {
                writeJob(registries, store, job);
            } catch (Throwable ex) {
                safeSetLockBrokenWithLatch(registries, store, mk);
                return STATUS_LOCK_BROKEN;
            }
            return STATUS_OUTPUT_FULL;
        }

        if (!job.pendingOutputs.isEmpty() && !canInsertAllOutputs(itemOutputs, job.pendingOutputs)) {
            if (!job.outputWaiting) {
                job.outputWaiting = true;
                try {
                    writeJob(registries, store, job);
                } catch (Throwable ex) {
                    safeSetLockBrokenWithLatch(registries, store, mk);
                    return STATUS_LOCK_BROKEN;
                }
            }
            return STATUS_OUTPUT_FULL;
        }
        if (!job.escrowedKeep.isEmpty() && !canReturnAllKeep(itemInputs, catalystHandlers, job.escrowedKeep)) {
            if (!job.outputWaiting) {
                job.outputWaiting = true;
                try {
                    writeJob(registries, store, job);
                } catch (Throwable ex) {
                    safeSetLockBrokenWithLatch(registries, store, mk);
                    return STATUS_LOCK_BROKEN;
                }
            }
            return STATUS_KEEP_RETURN_BLOCKED;
        }

        // Phase A: deliver outputs item-by-item with WAL
        while (!job.pendingOutputs.isEmpty()) {
            OutputItem out = job.pendingOutputs.get(0);
            ItemStack tpl = out.createSingleTemplate();
            if (tpl.isEmpty()) {
                job.outputWaiting = true;
                writeJob(registries, store, job);
                return STATUS_OUTPUT_FULL;
            }
            int stepCount = Math.min(Math.max(1, tpl.getMaxStackSize()), out.count());
            ItemStack chunk = tpl.copyWithCount(stepCount);

            // WAL: remove this chunk from job.pendingOutputs, add Unverified audit hold + lockBroken FIRST
            List<OutputItem> origOuts = new ArrayList<>(job.pendingOutputs);
            int afterRemCount = out.count() - stepCount;
            if (afterRemCount <= 0) {
                job.pendingOutputs.remove(0);
            } else {
                job.pendingOutputs.set(0, new OutputItem(out.itemId(), afterRemCount));
            }
            List<RefundItemEntry> existingRefunds = readPendingRefundItems(registries, store.getCustomData());
            List<RefundItemEntry> walRefunds = new ArrayList<>(existingRefunds);
            walRefunds.add(RefundItemEntry.ofUnverified(chunk));
            try {
                writeJobAndRefundState(registries, store, job, walRefunds, true);
            } catch (Throwable walEx) {
                CurvyMagicMod.LOGGER.error(
                    "[SpaceEngine] WAL persist failed before output delivery at {}; aborting BEFORE insertItem",
                    pos, walEx
                );
                job.pendingOutputs = origOuts;
                return STATUS_LOCK_BROKEN;
            }

            SafeInsertOutcome io = safeInsertAcrossHandlers(pos, itemOutputs, chunk);
            if (io.uncertain()) {
                List<RefundItemEntry> postRefunds = new ArrayList<>(existingRefunds);
                if (!io.remaining().isEmpty()) {
                    postRefunds.add(RefundItemEntry.ofUnverified(io.remaining()));
                }
                try {
                    writeJobAndRefundState(registries, store, job, postRefunds, true);
                } catch (Throwable ignored) {
                    // WAL already persisted Unverified + lockBroken
                }
                return STATUS_LOCK_BROKEN;
            }

            if (!io.remaining().isEmpty()) {
                // Re-queue exact proven undelivered remainder back into job.pendingOutputs
                int putBack = io.remaining().getCount();
                if (afterRemCount <= 0) {
                    job.pendingOutputs.add(0, new OutputItem(out.itemId(), putBack));
                } else {
                    job.pendingOutputs.set(0, new OutputItem(out.itemId(), afterRemCount + putBack));
                }
                try {
                    writeJobAndRefundState(registries, store, job, existingRefunds, false);
                } catch (Throwable commitEx) {
                    CurvyMagicMod.LOGGER.error(
                        "[SpaceEngine] Commit persist failed after partial output at {} (WAL lock retained)",
                        pos, commitEx
                    );
                    return STATUS_LOCK_BROKEN;
                }
                return STATUS_OUTPUT_FULL;
            }

            // Full chunk landed cleanly: commit-clear the temporary WAL audit entry & lock
            try {
                writeJobAndRefundState(registries, store, job, existingRefunds, false);
            } catch (Throwable commitEx) {
                CurvyMagicMod.LOGGER.error(
                    "[SpaceEngine] Commit persist failed after output chunk at {} (WAL already holds unverified lock)",
                    pos, commitEx
                );
                return STATUS_LOCK_BROKEN;
            }
        }

        // Phase B: return escrowed keep items one-by-one with WAL
        while (!job.escrowedKeep.isEmpty()) {
            EscrowedKeep ek = job.escrowedKeep.get(0);
            if (ek == null || ek.stack().isEmpty()) {
                job.escrowedKeep.remove(0);
                continue;
            }
            ItemStack toReturn = ek.stack().copy();

            List<EscrowedKeep> origKeeps = new ArrayList<>(job.escrowedKeep);
            job.escrowedKeep.remove(0);
            List<RefundItemEntry> existingRefunds = readPendingRefundItems(registries, store.getCustomData());
            List<RefundItemEntry> walRefunds = new ArrayList<>(existingRefunds);
            walRefunds.add(RefundItemEntry.ofUnverified(toReturn));
            try {
                writeJobAndRefundState(registries, store, job, walRefunds, true);
            } catch (Throwable walEx) {
                CurvyMagicMod.LOGGER.error(
                    "[SpaceEngine] WAL persist failed before keep-sample return at {}; aborting BEFORE insertItem",
                    pos, walEx
                );
                job.escrowedKeep = origKeeps;
                return STATUS_LOCK_BROKEN;
            }

            List<IItemHandler> preferred = new ArrayList<>();
            if (ek.fromCatalyst()) {
                preferred.addAll(catalystHandlers);
                preferred.addAll(itemInputs);
            } else {
                preferred.addAll(itemInputs);
                preferred.addAll(catalystHandlers);
            }
            SafeInsertOutcome io = safeInsertAcrossHandlers(pos, preferred, toReturn);
            if (io.uncertain()) {
                List<RefundItemEntry> postRefunds = new ArrayList<>(existingRefunds);
                if (!io.remaining().isEmpty()) {
                    postRefunds.add(RefundItemEntry.ofUnverified(io.remaining()));
                }
                try {
                    writeJobAndRefundState(registries, store, job, postRefunds, true);
                } catch (Throwable ignored) {
                    // WAL already persisted Unverified + lockBroken
                }
                return STATUS_LOCK_BROKEN;
            }

            if (!io.remaining().isEmpty()) {
                job.escrowedKeep.add(0, new EscrowedKeep(io.remaining(), ek.fromCatalyst()));
                try {
                    writeJobAndRefundState(registries, store, job, existingRefunds, false);
                } catch (Throwable commitEx) {
                    CurvyMagicMod.LOGGER.error(
                        "[SpaceEngine] Commit persist failed after partial keep return at {} (WAL lock retained)",
                        pos, commitEx
                    );
                    return STATUS_LOCK_BROKEN;
                }
                return STATUS_KEEP_RETURN_BLOCKED;
            }

            try {
                writeJobAndRefundState(registries, store, job, existingRefunds, false);
            } catch (Throwable commitEx) {
                CurvyMagicMod.LOGGER.error(
                    "[SpaceEngine] Commit persist failed after keep return at {} (WAL already holds unverified lock)",
                    pos, commitEx
                );
                return STATUS_LOCK_BROKEN;
            }
        }

        // All outputs delivered AND all keep samples returned:
        // P1-1 (0.16.1): Atomically clear CmnhSpaceJob AND persist CmnhPendingLedgerCompletions in ONE write,
        // then immediately flush to W4ProductionLedger (so temporary ledger outage NEVER drops the record AND
        // cleared Job guarantees ZERO duplicate outputs on restart or removal!).
        String finishedRecipeId = job.recipeId;
        String finishedBatchId = job.batchId;
        UUID finishedInitiator = job.initiatorUuid;
        String finishedOwnerKey = job.authOwnerKey;
        String finishedOwnerName = job.authOwnerName;
        boolean hasW4Ownership = finishedOwnerKey != null && !finishedOwnerKey.isEmpty() && finishedInitiator != null;
        try {
            if (hasW4Ownership) {
                PendingLedgerCompletion plc = new PendingLedgerCompletion(
                    finishedBatchId, finishedRecipeId, finishedOwnerKey,
                    finishedInitiator, finishedOwnerName != null ? finishedOwnerName : "",
                    mk.dimensionId(), pos.immutable(), gameTime
                );
                clearJobAndEnqueuePendingLedger(store, plc);
            } else {
                clearJob(store);
            }
        } catch (Throwable ex) {
            CurvyMagicMod.LOGGER.error("[SpaceEngine] Failed clearing finished job at {}", pos, ex);
            safeSetLockBrokenWithLatch(registries, store, mk);
            return STATUS_LOCK_BROKEN;
        }
        if (hasW4Ownership) {
            flushPendingLedgerCompletions(liveLevel, explicitW4Ledger, explicitQuestSink, store, mk);
        }
        List<CompletionHook> hooks = COMPLETION_HOOKS.get(machineId);
        if (hooks != null && !hooks.isEmpty()) {
            for (CompletionHook hook : hooks) {
                try {
                    hook.onBatchCompleted(machineId, finishedRecipeId, finishedBatchId, liveLevel, pos);
                } catch (Throwable ex) {
                    CurvyMagicMod.LOGGER.error(
                        "[SpaceEngine] Completion hook failed for {} batch {} (commit preserved)",
                        finishedRecipeId, finishedBatchId, ex
                    );
                }
            }
        }
        return STATUS_IDLE;
    }

    /** Clean snapshot for controller GTL UI and native Jade providers. */
    public static SpaceMachineStatus getStatus(@Nullable MBDMachine machine) {
        if (!(machine instanceof MBDMultiblockMachine mb) || !isSpaceMachine(mb)) {
            return SpaceMachineStatus.EMPTY;
        }
        Level level = mb.getLevel();
        boolean formed = mb.isFormed();
        if (!formed || level == null) {
            return SpaceMachineStatus.EMPTY;
        }
        BlockPos pos = mb.getPos().immutable();
        String dimId = level.dimension().location().toString();
        GlobalPos statusKey = GlobalPos.of(level.dimension(), pos);
        MachineKey mk = new MachineKey(dimId, pos);
        CollectedParts parts = getOrCollectParts(mk, adaptMbdPartSource(mb));
        return computeStatus(level.registryAccess(), mk, statusKey, mbStore(mb), parts);
    }

    /**
     * Unified UI/Jade status computation (P2): strictly shares {@code parts.allPartsValid()} semantics with
     * {@link #tickServer}. Whenever any hatch (even a non-energy hatch while energy is full) is invalid/removed/unloaded,
     * NEVER recomputes {@code STATUS_RUNNING} — pauses safely at {@code STATUS_IDLE} with {@code fePerTick=0L}
     * while preserving job progress, and automatically resumes {@code STATUS_RUNNING} once parts recover.
     */
    public static SpaceMachineStatus computeStatus(
        HolderLookup.Provider registries,
        MachineKey mk,
        @Nullable GlobalPos statusKey,
        StateStore store,
        CollectedParts parts
    ) {
        List<EnergyPort> energyInputs = parts.energyInputs();
        List<SourcePort> sourceInputs = parts.sourceInputs();
        List<ManaPort> manaInputs = parts.manaInputs();

        long eCur = totalEnergy(energyInputs);
        long eMax = totalEnergyCapacity(energyInputs);
        long eMaxExtract = safeSimulateExtractableForDisplay(energyInputs);
        int sCur = totalSource(sourceInputs);
        int sMax = totalSourceCapacity(sourceInputs);
        int mCur = totalMana(manaInputs);
        int mMax = totalManaCapacity(manaInputs);

        CompoundTag custom;
        try {
            custom = store.getCustomData();
        } catch (Throwable ex) {
            return new SpaceMachineStatus(
                true, STATUS_LOCK_BROKEN, 0, 1, eCur, eMax, eMaxExtract, 0L, 0L, 0L, false, "",
                sCur, sMax, true, false, mCur, mMax, "", ""
            );
        }
        W4Authorization auth = readW4Authorization(custom);
        String authKey = auth != null ? auth.ownerKey() : "";
        String authName = auth != null ? auth.ownerDisplayName() : "";

        // P2 (0.16.2): Always resolve authoritative historical job ownership BEFORE returning STATUS_LOCK_BROKEN
        // or any running/waiting status (precedence: CmnhSpaceJob -> CmnhPendingLedgerCompletions -> CmnhSpaceStaging -> CmnhW4Auth).
        ActiveJob job = readJob(registries, store);
        String authoritativeOwnerKey = authKey;
        String authoritativeOwnerName = authName;
        if (job != null && job.authOwnerKey != null && !job.authOwnerKey.isEmpty()) {
            authoritativeOwnerKey = job.authOwnerKey;
            authoritativeOwnerName = job.authOwnerName != null ? job.authOwnerName : "";
        } else {
            List<PendingLedgerCompletion> pendingLedgers = readPendingLedgerCompletions(custom);
            if (!pendingLedgers.isEmpty()) {
                PendingLedgerCompletion firstPending = pendingLedgers.get(0);
                authoritativeOwnerKey = firstPending.ownerKey();
                authoritativeOwnerName = firstPending.initiatorTeamName() != null ? firstPending.initiatorTeamName() : "";
            } else if (custom != null && custom.contains(NBT_STAGING, Tag.TAG_COMPOUND)) {
                CompoundTag stg = custom.getCompound(NBT_STAGING);
                String stgKey = stg.getString("OwnerKey");
                if (!stgKey.isEmpty()) {
                    authoritativeOwnerKey = stgKey;
                    authoritativeOwnerName = stg.getString("InitiatorTeamName");
                }
            }
        }

        OwnerKey ok = findMatchingOwnerKey(mk, custom);
        boolean broken = isLockBroken(custom)
            || (ok != null && (RUNTIME_BROKEN_LATCH.contains(ok) || PENDING_FAULT_JOURNALS.containsKey(ok)));
        boolean pendingRef = hasPendingRefunds(custom)
            || (ok != null && hasJournalRefunds(PENDING_FAULT_JOURNALS.get(ok)));
        if (broken) {
            return new SpaceMachineStatus(
                true, STATUS_LOCK_BROKEN,
                job != null ? job.progressTicks : 0,
                job != null ? job.durationTicks : 1,
                eCur, eMax, eMaxExtract, 0L,
                job != null ? job.totalFePaid : 0L,
                job != null ? job.totalFeRequired() : 0L,
                job != null && job.lensBoosted,
                job != null ? job.recipeId : "",
                sCur, sMax, true, pendingRef, mCur, mMax,
                authoritativeOwnerKey, authoritativeOwnerName
            );
        }

        int code = statusKey != null ? LAST_STATUS.getOrDefault(statusKey, STATUS_IDLE) : STATUS_IDLE;
        if (job != null) {
            // P1-2 (0.16.1): NEVER backfill a historical job's frozen ownership from mutable root CmnhW4Auth!
            String jobOwnerKey = job.authOwnerKey != null ? job.authOwnerKey : "";
            String jobOwnerName = job.authOwnerName != null ? job.authOwnerName : "";
            if (!parts.allPartsValid()) {
                // P2 (0.15.4): Non-energy or any required hatch invalid -> MUST stay paused (0 FE/t), NEVER STATUS_RUNNING!
                return new SpaceMachineStatus(
                    true, STATUS_IDLE, job.progressTicks, job.durationTicks,
                    eCur, eMax, eMaxExtract, 0L, job.totalFePaid, job.totalFeRequired(),
                    job.lensBoosted, job.recipeId, sCur, sMax, false, pendingRef, mCur, mMax, jobOwnerKey, jobOwnerName
                );
            }
            if (job.outputWaiting) {
                if (code != STATUS_OUTPUT_FULL && code != STATUS_KEEP_RETURN_BLOCKED) {
                    if (!job.pendingOutputs.isEmpty() && !canInsertAllOutputs(parts.itemOutputs(), job.pendingOutputs)) {
                        code = STATUS_OUTPUT_FULL;
                    } else if (!job.escrowedKeep.isEmpty()
                        && !canReturnAllKeep(parts.itemInputs(), parts.catalystHandlers(), job.escrowedKeep)) {
                        code = STATUS_KEEP_RETURN_BLOCKED;
                    } else {
                        code = !job.pendingOutputs.isEmpty() ? STATUS_OUTPUT_FULL : STATUS_KEEP_RETURN_BLOCKED;
                    }
                }
            } else if (code != STATUS_POWER_PAUSED) {
                long needTick = Math.min(job.fePerTick, Math.max(0L, job.totalFeRequired() - job.totalFePaid));
                code = (needTick <= 0L || eMaxExtract >= needTick) ? STATUS_RUNNING : STATUS_POWER_PAUSED;
            }
            long displayFeRate = code == STATUS_RUNNING ? job.fePerTick : 0L;
            return new SpaceMachineStatus(
                true, code, job.progressTicks, job.durationTicks,
                eCur, eMax, eMaxExtract, displayFeRate, job.totalFePaid, job.totalFeRequired(),
                job.lensBoosted, job.recipeId, sCur, sMax, false, pendingRef, mCur, mMax, jobOwnerKey, jobOwnerName
            );
        }
        if (pendingRef) {
            code = STATUS_KEEP_RETURN_BLOCKED;
        } else if (!parts.allPartsValid() && code == STATUS_RUNNING) {
            code = STATUS_IDLE;
        }
        return new SpaceMachineStatus(
            true, code, 0, 1, eCur, eMax, eMaxExtract, 0L, 0L, 0L, false, "",
            sCur, sMax, false, pendingRef, mCur, mMax, authKey, authName
        );
    }

    // ── MBD2 Part Adapters & Unified Production PART_CACHE (P2-1) ──

    private static StateStore mbStore(MBDMultiblockMachine mb) {
        String dimId = mb.getLevel() != null ? mb.getLevel().dimension().location().toString() : "minecraft:overworld";
        return new StateStore() {
            @Override public @Nullable CompoundTag getCustomData() { return mb.getCustomData(); }
            @Override public void setCustomData(CompoundTag tag) { mb.setCustomData(tag); }
            @Override public void markDirty() { mb.markDirty(); }
            @Override public String dimensionId() { return dimId; }
        };
    }

    /**
     * Single production hatch-cache entry point used identically by live MBD2 ticks/UI and offline JVM tests:
     * re-validates controller identity, formed state, chunk loaded state, and every cached part's
     * {@code isInValid()}, level match, {@code isLoaded(partPos)}, and live {@code BlockEntity} identity.
     * Never caches a half-unloaded or replaced-hatch snapshot.
     */
    public static CollectedParts getOrCollectParts(MachineKey key, MultiblockPartSource source) {
        if (!source.isFormed() || !source.isControllerValid() || !source.isControllerChunkLoaded()) {
            PART_CACHE.remove(key);
            return CollectedParts.EMPTY_INVALID;
        }
        CollectedParts cached = PART_CACHE.get(key);
        if (cached != null && cached.matchesLive(source)) {
            return cached;
        }
        CollectedParts fresh = collectPartsFresh(source);
        if (fresh.allPartsValid()) {
            PART_CACHE.put(key, fresh);
        } else {
            PART_CACHE.remove(key);
        }
        return fresh;
    }

    private static CollectedParts collectPartsFresh(MultiblockPartSource source) {
        Object ctrlBe = source.liveControllerBlockEntity();
        if (ctrlBe == null
            || source.liveControllerMachine() != source.controllerIdentity()
            || !source.isFormed()
            || !source.isControllerValid()
            || !source.isControllerChunkLoaded()) {
            return CollectedParts.EMPTY_INVALID;
        }
        List<IItemHandler> itemInputs = new ArrayList<>();
        List<IItemHandler> catalystHandlers = new ArrayList<>();
        List<IItemHandler> itemOutputs = new ArrayList<>();
        List<FluidPort> fluidInputs = new ArrayList<>();
        List<SourcePort> sourceInputs = new ArrayList<>();
        List<ManaPort> manaInputs = new ArrayList<>();
        List<EnergyPort> energyInputs = new ArrayList<>();

        source.appendControllerPorts(catalystHandlers, energyInputs);

        List<PartIdentitySnapshot> snaps = source.inspectPartIdentities();
        List<Object> partIds = new ArrayList<>(snaps.size());
        List<Object> partBes = new ArrayList<>(snaps.size());
        boolean allValid = true;

        for (PartIdentitySnapshot ps : snaps) {
            if (ps == null || !ps.isLiveAndOwned()) {
                allValid = false;
                continue;
            }
            partIds.add(ps.partIdentity());
            partBes.add(ps.liveBlockEntity());
            PartCapabilityBundle cap = source.buildPartCapabilities(ps);
            if (cap != null) {
                if (cap.itemInput() != null) itemInputs.add(cap.itemInput());
                if (cap.itemOutput() != null) itemOutputs.add(cap.itemOutput());
                if (cap.fluidInput() != null) fluidInputs.add(cap.fluidInput());
                if (cap.energyInput() != null) energyInputs.add(cap.energyInput());
                if (cap.sourceInput() != null) sourceInputs.add(cap.sourceInput());
                if (cap.manaInput() != null) manaInputs.add(cap.manaInput());
            }
        }

        return new CollectedParts(
            source.controllerIdentity(),
            ctrlBe,
            List.copyOf(partIds),
            List.copyOf(partBes),
            allValid,
            List.copyOf(itemInputs),
            List.copyOf(catalystHandlers),
            List.copyOf(itemOutputs),
            List.copyOf(fluidInputs),
            List.copyOf(sourceInputs),
            List.copyOf(manaInputs),
            List.copyOf(energyInputs)
        );
    }

    private static MultiblockPartSource adaptMbdPartSource(MBDMultiblockMachine mb) {
        Level lvl = mb.getLevel();
        return new MultiblockPartSource() {
            @Override public Object controllerIdentity() { return mb; }
            @Override public boolean isFormed() { return mb.isFormed(); }
            @Override public boolean isControllerValid() { return !mb.isInValid(); }
            @Override public boolean isControllerChunkLoaded() { return lvl != null && lvl.isLoaded(mb.getPos()); }
            @Override public @Nullable Object liveControllerBlockEntity() {
                if (lvl == null || !lvl.isLoaded(mb.getPos())) return null;
                BlockEntity be = lvl.getBlockEntity(mb.getPos());
                return (be != null && !be.isRemoved()) ? be : null;
            }
            @Override public @Nullable Object liveControllerMachine() {
                Object be = liveControllerBlockEntity();
                if (!(be instanceof BlockEntity liveBe)) return null;
                return IMachine.ofMachine(liveBe).orElse(null);
            }
            @Override public void appendControllerPorts(List<IItemHandler> catalystHandlers, List<EnergyPort> energyInputs) {
                ITrait catTrait = mb.getTraitByName("catalyst_slot");
                if (catTrait instanceof ItemSlotCapabilityTrait ct && ct.storage != null) {
                    catalystHandlers.add(ct.storage);
                }
                ITrait ctrlFe = mb.getTraitByName("energy_in");
                if (ctrlFe instanceof ForgeEnergyCapabilityTrait fet && fet.storage != null) {
                    energyInputs.add(wrapEnergy(fet));
                }
            }
            @Override public List<PartIdentitySnapshot> inspectPartIdentities() {
                if (lvl == null) return List.of();
                List<IMultiPart> raw = mb.getParts();
                List<PartIdentitySnapshot> out = new ArrayList<>(raw.size());
                for (IMultiPart part : raw) {
                    if (!(part instanceof MBDMachine pm)) continue;
                    BlockPos pPos = pm.getPos();
                    boolean sameLvl = pm.getLevel() == lvl;
                    boolean loaded = sameLvl && lvl.isLoaded(pPos);
                    BlockEntity liveBe = loaded ? lvl.getBlockEntity(pPos) : null;
                    boolean removed = liveBe == null || liveBe.isRemoved();
                    Object liveMachine = (!removed) ? IMachine.ofMachine(liveBe).orElse(null) : null;
                    out.add(new PartIdentitySnapshot(
                        pm, pPos, !pm.isInValid(), sameLvl, loaded, liveBe, removed, liveMachine
                    ));
                }
                return out;
            }
            @Override public PartCapabilityBundle buildPartCapabilities(PartIdentitySnapshot identity) {
                if (!(identity.partIdentity() instanceof MBDMachine pm) || !identity.isLiveAndOwned()) {
                    return PartCapabilityBundle.EMPTY;
                }
                IItemHandler inItem = null;
                IItemHandler outItem = null;
                FluidPort inFluid = null;
                SourcePort inSource = null;
                ManaPort inMana = null;
                EnergyPort inEnergy = null;
                ITrait tIn = pm.getTraitByName("item_in");
                if (tIn instanceof ItemSlotCapabilityTrait it && it.storage != null) inItem = it.storage;
                ITrait tOut = pm.getTraitByName("item_out");
                if (tOut instanceof ItemSlotCapabilityTrait ot && ot.storage != null) outItem = ot.storage;
                ITrait tFl = pm.getTraitByName("fluid_in");
                if (tFl instanceof FluidTankCapabilityTrait ft && ft.storages != null && ft.storages.length > 0) {
                    inFluid = wrapFluid(ft);
                }
                ITrait tEn = pm.getTraitByName("energy_in");
                if (tEn instanceof ForgeEnergyCapabilityTrait et && et.storage != null) {
                    inEnergy = wrapEnergy(et);
                }
                ITrait tSr = pm.getTraitByName("source_in");
                if (tSr instanceof SourceStorageCapabilityTrait st && st.storage != null) {
                    inSource = wrapSource(st);
                }
                ITrait tMa = pm.getTraitByName("mana_in");
                if (tMa instanceof FluidTankCapabilityTrait mt && mt.storages != null && mt.storages.length > 0) {
                    inMana = wrapMana(mt);
                }
                return new PartCapabilityBundle(inItem, outItem, inFluid, inSource, inMana, inEnergy);
            }
        };
    }

    private static FluidPort wrapFluid(FluidTankCapabilityTrait trait) {
        return new FluidPort() {
            @Override public int getTanks() { return trait.storages.length; }
            @Override public FluidStack getFluidInTank(int tank) { return trait.storages[tank].getFluid(); }
            @Override public FluidStack drain(FluidStack resource, IFluidHandler.FluidAction action) {
                int need = resource.getAmount();
                int drainedTotal = 0;
                for (var tank : trait.storages) {
                    if (need <= 0) break;
                    FluidStack got = tank.drain(resource.copyWithAmount(need), action);
                    if (!got.isEmpty()) {
                        drainedTotal += got.getAmount();
                        need -= got.getAmount();
                    }
                }
                return drainedTotal > 0 ? resource.copyWithAmount(drainedTotal) : FluidStack.EMPTY;
            }
            @Override public int fill(FluidStack resource, IFluidHandler.FluidAction action) {
                int rem = resource.getAmount();
                int filledTotal = 0;
                for (var tank : trait.storages) {
                    if (rem <= 0) break;
                    int f = Math.max(0, tank.fill(resource.copyWithAmount(rem), action));
                    filledTotal += f;
                    rem -= f;
                }
                return filledTotal;
            }
            @Override public void markDirty() { trait.getMachine().markDirty(); }
        };
    }

    private static SourcePort wrapSource(SourceStorageCapabilityTrait trait) {
        return new SourcePort() {
            @Override public int getSource() { return Math.max(0, trait.storage.getSource()); }
            @Override public int getMaxSource() { return Math.max(0, trait.storage.getMaxSource()); }
            @Override public int extractSource(int amount, boolean simulate) {
                return Math.max(0, trait.storage.extractSource(amount, simulate));
            }
            @Override public int receiveSource(int amount, boolean simulate) {
                return Math.max(0, trait.storage.receiveSource(amount, simulate));
            }
            @Override public void markDirty() { trait.getMachine().markDirty(); }
        };
    }

    private static ManaPort wrapMana(FluidTankCapabilityTrait trait) {
        return new ManaPort() {
            @Override public int getMana() {
                int sum = 0;
                for (var tank : trait.storages) {
                    FluidStack fs = tank.getFluid();
                    if (CurvyMagicMod.isManaFluid(fs) && fs.getComponentsPatch().isEmpty()) {
                        sum += Math.max(0, fs.getAmount());
                    }
                }
                return sum;
            }
            @Override public int getMaxMana() {
                int sum = 0;
                for (var tank : trait.storages) sum += Math.max(0, tank.getCapacity());
                return sum;
            }
            @Override public int extractMana(int amount, boolean simulate) {
                int need = Math.max(0, amount);
                int total = 0;
                IFluidHandler.FluidAction act = simulate ? IFluidHandler.FluidAction.SIMULATE : IFluidHandler.FluidAction.EXECUTE;
                for (var tank : trait.storages) {
                    if (need <= 0) break;
                    FluidStack cur = tank.getFluid();
                    if (!CurvyMagicMod.isManaFluid(cur) || !cur.getComponentsPatch().isEmpty()) continue;
                    FluidStack got = tank.drain(CurvyMagicMod.manaStack(need), act);
                    if (CurvyMagicMod.isManaFluid(got)) {
                        total += got.getAmount();
                        need -= got.getAmount();
                    }
                }
                if (!simulate && total > 0) {
                    trait.onContentsChanged();
                }
                return total;
            }
            @Override public int receiveMana(int amount, boolean simulate) {
                int rem = Math.max(0, amount);
                int total = 0;
                IFluidHandler.FluidAction act = simulate ? IFluidHandler.FluidAction.SIMULATE : IFluidHandler.FluidAction.EXECUTE;
                for (var tank : trait.storages) {
                    if (rem <= 0) break;
                    int f = Math.max(0, tank.fill(CurvyMagicMod.manaStack(rem), act));
                    total += f;
                    rem -= f;
                }
                if (!simulate && total > 0) {
                    trait.onContentsChanged();
                }
                return total;
            }
            @Override public void markDirty() { trait.getMachine().markDirty(); }
        };
    }

    private static EnergyPort wrapEnergy(ForgeEnergyCapabilityTrait trait) {
        return new EnergyPort() {
            @Override public long getEnergyStored() { return Math.max(0L, trait.storage.getEnergyStored()); }
            @Override public long getMaxEnergyStored() { return Math.max(0L, trait.storage.getMaxEnergyStored()); }
            @Override public long extractEnergy(long maxExtract, boolean simulate) {
                int step = (int) Math.min(Integer.MAX_VALUE, Math.max(0L, maxExtract));
                return Math.max(0, trait.storage.extractEnergy(step, simulate));
            }
            @Override public void markDirty() { trait.getMachine().markDirty(); }
        };
    }

    // ── Input Verification ──

    private static boolean hasCatalyst(
        List<IItemHandler> catalystHandlers,
        List<IItemHandler> itemInputs,
        ItemRequirement req,
        boolean rejectModified
    ) {
        int found = 0;
        for (IItemHandler h : catalystHandlers) {
            for (int s = 0; s < h.getSlots(); s++) {
                ItemStack st = h.getStackInSlot(s);
                if (req.matches(st, rejectModified)) {
                    found += st.getCount();
                    if (found >= req.count()) return true;
                }
            }
        }
        for (IItemHandler h : itemInputs) {
            for (int s = 0; s < h.getSlots(); s++) {
                ItemStack st = h.getStackInSlot(s);
                if (req.matches(st, rejectModified)) {
                    found += st.getCount();
                    if (found >= req.count()) return true;
                }
            }
        }
        return false;
    }

    private static boolean hasAllCatalysts(
        List<IItemHandler> catalystHandlers,
        List<IItemHandler> itemInputs,
        List<ItemRequirement> reqs,
        boolean rejectModified
    ) {
        for (ItemRequirement req : reqs) {
            if (!hasCatalyst(catalystHandlers, itemInputs, req, rejectModified)) return false;
        }
        return true;
    }

    /**
     * Unified non-overlapping balance check for BOTH {@code consumedItems} AND {@code keptItems}:
     * <ul>
     *   <li>{@code consumedItems} may ONLY draw from {@code itemInputs} (never from {@code catalystHandlers}).</li>
     *   <li>{@code keptItems} may draw from {@code catalystHandlers} first, then remaining {@code itemInputs}.</li>
     *   <li>If an item is required in both {@code consume} and {@code keep}, total extractable count MUST be
     *       {@code >= consume + keep} across the shared virtual balance table.</li>
     * </ul>
     */
    private static boolean hasAllItemsAndKeep(
        List<IItemHandler> inputs,
        List<IItemHandler> catalystHandlers,
        List<ItemRequirement> consumedReqs,
        List<ItemRequirement> keepReqs,
        boolean rejectModified
    ) {
        if (consumedReqs.isEmpty() && keepReqs.isEmpty()) return true;

        int catSlots = 0;
        for (IItemHandler h : catalystHandlers) catSlots += h.getSlots();
        int inSlots = 0;
        for (IItemHandler h : inputs) inSlots += h.getSlots();
        int totalSlots = catSlots + inSlots;
        if (totalSlots == 0) return false;

        int[] remCounts = new int[totalSlots];
        ItemStack[] stacks = new ItemStack[totalSlots];
        boolean[] isCat = new boolean[totalSlots];
        int idx = 0;
        for (IItemHandler h : catalystHandlers) {
            for (int s = 0; s < h.getSlots(); s++) {
                ItemStack st = h.getStackInSlot(s);
                stacks[idx] = st;
                isCat[idx] = true;
                remCounts[idx] = st.isEmpty() ? 0 : h.extractItem(s, st.getCount(), true).getCount();
                idx++;
            }
        }
        for (IItemHandler h : inputs) {
            for (int s = 0; s < h.getSlots(); s++) {
                ItemStack st = h.getStackInSlot(s);
                stacks[idx] = st;
                isCat[idx] = false;
                remCounts[idx] = st.isEmpty() ? 0 : h.extractItem(s, st.getCount(), true).getCount();
                idx++;
            }
        }

        // Deduct consumed items strictly from non-catalyst input slots
        for (ItemRequirement req : consumedReqs) {
            int need = req.count();
            for (int i = catSlots; i < totalSlots && need > 0; i++) {
                if (remCounts[i] > 0 && req.matches(stacks[i], rejectModified)) {
                    int take = Math.min(remCounts[i], need);
                    remCounts[i] -= take;
                    need -= take;
                }
            }
            if (need > 0) return false;
        }

        // Deduct kept samples from catalyst slots FIRST, then remaining unconsumed input slots
        for (ItemRequirement req : keepReqs) {
            int need = req.count();
            for (int i = 0; i < totalSlots && need > 0; i++) {
                if (remCounts[i] > 0 && req.matches(stacks[i], rejectModified)) {
                    int take = Math.min(remCounts[i], need);
                    remCounts[i] -= take;
                    need -= take;
                }
            }
            if (need > 0) return false;
        }
        return true;
    }

    private static boolean hasAllFluids(List<FluidPort> ports, List<FluidRequirement> reqs) {
        if (reqs.isEmpty()) return true;
        int totalTanks = 0;
        for (FluidPort p : ports) totalTanks += p.getTanks();
        if (totalTanks == 0) return false;
        int[] remMb = new int[totalTanks];
        FluidStack[] fluids = new FluidStack[totalTanks];
        int idx = 0;
        for (FluidPort p : ports) {
            for (int t = 0; t < p.getTanks(); t++) {
                FluidStack fs = p.getFluidInTank(t);
                fluids[idx] = fs;
                if (!fs.isEmpty()) {
                    FluidStack sim = p.drain(fs.copy(), IFluidHandler.FluidAction.SIMULATE);
                    remMb[idx] = Math.min(fs.getAmount(), sim.getAmount());
                } else {
                    remMb[idx] = 0;
                }
                idx++;
            }
        }
        for (FluidRequirement req : reqs) {
            int need = req.amountMb();
            for (int i = 0; i < totalTanks && need > 0; i++) {
                if (remMb[i] > 0 && req.matches(fluids[i])) {
                    int take = Math.min(remMb[i], need);
                    remMb[i] -= take;
                    need -= take;
                }
            }
            if (need > 0) return false;
        }
        return true;
    }

    private static boolean hasAllSource(List<SourcePort> ports, int requiredSource) {
        if (requiredSource <= 0) return true;
        int rem = requiredSource;
        for (SourcePort p : ports) {
            if (rem <= 0) return true;
            int canTake = Math.max(0, p.extractSource(rem, true));
            rem -= canTake;
        }
        return rem <= 0;
    }

    private static boolean hasAllMana(List<ManaPort> ports, int requiredMana) {
        if (requiredMana <= 0) return true;
        int rem = requiredMana;
        for (ManaPort p : ports) {
            if (rem <= 0) return true;
            int canTake = Math.max(0, p.extractMana(rem, true));
            rem -= canTake;
        }
        return rem <= 0;
    }

    // ── Transactional Input Consumption + Escrow + Rollback ──

    private static ConsumptionReceipt consumeInputsTransactional(
        HolderLookup.Provider registries,
        BlockPos pos,
        MachineKey mk,
        String batchId,
        StateStore store,
        List<IItemHandler> itemInputs,
        List<IItemHandler> catalystHandlers,
        List<FluidPort> fluidInputs,
        List<SourcePort> sourceInputs,
        List<ManaPort> manaInputs,
        List<ItemRequirement> consumedReqs,
        List<ItemRequirement> keepReqs,
        List<FluidRequirement> fluidReqs,
        int requiredSource,
        int requiredMana,
        boolean rejectModified
    ) {
        List<ExtractedItem> takenItems = new ArrayList<>();
        List<EscrowedKeep> escrowedKeep = new ArrayList<>();
        List<ExtractedFluid> takenFluids = new ArrayList<>();
        List<ExtractedSource> takenSources = new ArrayList<>();
        List<ExtractedMana> takenManas = new ArrayList<>();
        List<RefundItemEntry> uncertainItemAudits = new ArrayList<>();
        List<FluidStack> uncertainFluidAudits = new ArrayList<>();
        int uncertainSourceAudit = 0;
        int uncertainManaAudit = 0;
        boolean uncertain = false;
        boolean success = true;

        // 1. Extract consumed items strictly from itemInputs
        for (ItemRequirement req : consumedReqs) {
            int need = req.count();
            for (IItemHandler h : itemInputs) {
                for (int s = 0; s < h.getSlots() && need > 0 && success; s++) {
                    ItemStack st;
                    try {
                        st = h.getStackInSlot(s);
                    } catch (Throwable ex) {
                        CurvyMagicMod.LOGGER.error("[SpaceEngine] Failed reading input slot {} at {}", s, pos, ex);
                        uncertain = true;
                        success = false;
                        break;
                    }
                    if (!st.isEmpty() && req.matches(st, rejectModified)) {
                        int want = Math.min(need, st.getCount());
                        SafeExtractOutcome eo = safeExtractCount(pos, h, s, want);
                        if (!eo.confirmed().isEmpty()) {
                            takenItems.add(new ExtractedItem(h, s, eo.confirmed(), false));
                            need -= eo.confirmed().getCount();
                        }
                        if (eo.uncertain()) {
                            uncertain = true;
                            if (eo.auditCap() != null && !eo.auditCap().isEmpty()) {
                                uncertainItemAudits.add(RefundItemEntry.ofUnverified(eo.auditCap()));
                            }
                            success = false;
                            break;
                        }
                    }
                }
            }
            if (need > 0) {
                success = false;
                break;
            }
        }

        // 2. Physically escrow keep samples (catalyst slots FIRST, then itemInputs)
        if (success) {
            for (ItemRequirement req : keepReqs) {
                int need = req.count();
                // 2a. catalystHandlers first
                for (IItemHandler h : catalystHandlers) {
                    for (int s = 0; s < h.getSlots() && need > 0 && success; s++) {
                        ItemStack st;
                        try {
                            st = h.getStackInSlot(s);
                        } catch (Throwable ex) {
                            uncertain = true;
                            success = false;
                            break;
                        }
                        if (!st.isEmpty() && req.matches(st, rejectModified)) {
                            int want = Math.min(need, st.getCount());
                            SafeExtractOutcome eo = safeExtractCount(pos, h, s, want);
                            if (!eo.confirmed().isEmpty()) {
                                takenItems.add(new ExtractedItem(h, s, eo.confirmed(), true));
                                escrowedKeep.add(new EscrowedKeep(eo.confirmed().copy(), true));
                                need -= eo.confirmed().getCount();
                            }
                            if (eo.uncertain()) {
                                uncertain = true;
                                if (eo.auditCap() != null && !eo.auditCap().isEmpty()) {
                                    uncertainItemAudits.add(RefundItemEntry.ofUnverified(eo.auditCap()));
                                }
                                success = false;
                                break;
                            }
                        }
                    }
                }
                // 2b. itemInputs fallback
                for (IItemHandler h : itemInputs) {
                    for (int s = 0; s < h.getSlots() && need > 0 && success; s++) {
                        ItemStack st;
                        try {
                            st = h.getStackInSlot(s);
                        } catch (Throwable ex) {
                            uncertain = true;
                            success = false;
                            break;
                        }
                        if (!st.isEmpty() && req.matches(st, rejectModified)) {
                            int want = Math.min(need, st.getCount());
                            SafeExtractOutcome eo = safeExtractCount(pos, h, s, want);
                            if (!eo.confirmed().isEmpty()) {
                                takenItems.add(new ExtractedItem(h, s, eo.confirmed(), false));
                                escrowedKeep.add(new EscrowedKeep(eo.confirmed().copy(), false));
                                need -= eo.confirmed().getCount();
                            }
                            if (eo.uncertain()) {
                                uncertain = true;
                                if (eo.auditCap() != null && !eo.auditCap().isEmpty()) {
                                    uncertainItemAudits.add(RefundItemEntry.ofUnverified(eo.auditCap()));
                                }
                                success = false;
                                break;
                            }
                        }
                    }
                }
                if (need > 0) {
                    success = false;
                    break;
                }
            }
        }

        // 3. Extract fluids with before/after tank snapshot reconciliation (P1-2)
        if (success) {
            for (FluidRequirement req : fluidReqs) {
                ResourceLocation rl = ResourceLocation.tryParse(req.fluidId());
                if (rl == null || !BuiltInRegistries.FLUID.containsKey(rl)) {
                    success = false;
                    break;
                }
                Fluid f = BuiltInRegistries.FLUID.get(rl);
                if (f == Fluids.EMPTY) {
                    success = false;
                    break;
                }
                int need = req.amountMb();
                for (FluidPort p : fluidInputs) {
                    if (need <= 0) break;
                    SafeResourceOutcome fo = safeDrainFluidSinglePort(pos, p, new FluidStack(f, need));
                    if (fo.transferred() > 0) {
                        takenFluids.add(new ExtractedFluid(p, new FluidStack(f, fo.transferred())));
                        need -= fo.transferred();
                    }
                    if (fo.uncertain()) {
                        uncertain = true;
                        if (fo.remaining() > 0) {
                            uncertainFluidAudits.add(new FluidStack(f, fo.remaining()));
                        }
                        success = false;
                        break;
                    }
                }
                if (need > 0) {
                    success = false;
                    break;
                }
            }
        }

        // 4. Extract Ars Nouveau Source with before/after reconciliation (P1-2)
        if (success && requiredSource > 0) {
            int need = requiredSource;
            for (SourcePort p : sourceInputs) {
                if (need <= 0) break;
                SafeResourceOutcome so = safeExtractSourceSinglePort(pos, p, need);
                if (so.transferred() > 0) {
                    takenSources.add(new ExtractedSource(p, so.transferred()));
                    need -= so.transferred();
                }
                if (so.uncertain()) {
                    uncertain = true;
                    uncertainSourceAudit += Math.max(0, so.remaining());
                    success = false;
                    break;
                }
            }
            if (need > 0) success = false;
        }

        // 5. Extract Mana (W4 extension point) with before/after reconciliation (P1-2)
        if (success && requiredMana > 0) {
            int need = requiredMana;
            for (ManaPort p : manaInputs) {
                if (need <= 0) break;
                SafeResourceOutcome mo = safeExtractManaSinglePort(pos, p, need);
                if (mo.transferred() > 0) {
                    takenManas.add(new ExtractedMana(p, mo.transferred()));
                    need -= mo.transferred();
                }
                if (mo.uncertain()) {
                    uncertain = true;
                    uncertainManaAudit += Math.max(0, mo.remaining());
                    success = false;
                    break;
                }
            }
            if (need > 0) success = false;
        }

        if (!success) {
            rollbackConsumptionReceipt(
                registries, pos, mk, batchId + ":rollback", store,
                itemInputs, catalystHandlers, fluidInputs, sourceInputs, manaInputs,
                takenItems, takenFluids, takenSources, takenManas,
                uncertainItemAudits, uncertainFluidAudits, uncertainSourceAudit, uncertainManaAudit,
                uncertain
            );
            return new ConsumptionReceipt(false, uncertain, List.of(), List.of(), List.of(), List.of(), List.of());
        }
        return new ConsumptionReceipt(true, false, takenItems, escrowedKeep, takenFluids, takenSources, takenManas);
    }

    /**
     * Deterministic full rollback for items, escrowed keep, fluids, source, and mana.
     * Persists atomically with a unique {@code txId} in {@code AppliedFaultTxIds} (P1-1):
     * if {@code setCustomData} or {@code markDirty} throws after landing, read-back sees {@code txId}
     * and NEVER duplicates the same rollback into {@code PENDING_FAULT_JOURNALS}.
     */
    private static void rollbackConsumptionReceipt(
        HolderLookup.Provider registries,
        BlockPos pos,
        MachineKey mk,
        String txId,
        StateStore store,
        List<IItemHandler> itemInputs,
        List<IItemHandler> catalystHandlers,
        List<FluidPort> fluidInputs,
        List<SourcePort> sourceInputs,
        List<ManaPort> manaInputs,
        List<ExtractedItem> takenItems,
        List<ExtractedFluid> takenFluids,
        List<ExtractedSource> takenSources,
        List<ExtractedMana> takenManas,
        List<RefundItemEntry> initialUncertainItems,
        List<FluidStack> initialUncertainFluids,
        int initialUncertainSource,
        int initialUncertainMana,
        boolean initialUncertain
    ) {
        boolean uncertain = initialUncertain;
        List<RefundItemEntry> unrefundedItems = new ArrayList<>(initialUncertainItems);

        // Roll back each extracted item in an isolated block so one crash never skips later refunds
        for (int i = takenItems.size() - 1; i >= 0; i--) {
            ExtractedItem rec = takenItems.get(i);
            try {
                SafeInsertOutcome io = safeInsertSingleSlotFirst(
                    pos, rec.handler(), rec.slot(),
                    rec.fromCatalyst() ? catalystHandlers : itemInputs,
                    rec.stack()
                );
                if (!io.remaining().isEmpty()) {
                    unrefundedItems.add(io.uncertain()
                        ? RefundItemEntry.ofUnverified(io.remaining())
                        : RefundItemEntry.ofValid(io.remaining()));
                }
                if (io.uncertain()) uncertain = true;
            } catch (Throwable ex) {
                CurvyMagicMod.LOGGER.error("[SpaceEngine] Unexpected item rollback crash at {}", pos, ex);
                unrefundedItems.add(RefundItemEntry.ofUnverified(rec.stack()));
                uncertain = true;
            }
        }

        List<FluidStack> unrefundedFluids = new ArrayList<>();
        List<FluidStack> unverifiedFluids = new ArrayList<>(initialUncertainFluids);
        for (int i = takenFluids.size() - 1; i >= 0; i--) {
            ExtractedFluid rec = takenFluids.get(i);
            FluidStack toReturn = rec.stack().copy();
            SafeResourceOutcome first = safeFillFluidSinglePort(pos, rec.port(), toReturn);
            if (first.uncertain()) {
                // P1-2: NEVER retry same port or other ports after a throw!
                uncertain = true;
                if (first.remaining() > 0) {
                    unverifiedFluids.add(toReturn.copyWithAmount(first.remaining()));
                }
                continue;
            }
            int remMb = first.remaining();
            if (remMb > 0) {
                SafeResourceOutcome rest = safeFillFluidAcrossOtherPorts(pos, fluidInputs, rec.port(), toReturn.copyWithAmount(remMb));
                if (rest.uncertain()) {
                    uncertain = true;
                    if (rest.remaining() > 0) {
                        unverifiedFluids.add(toReturn.copyWithAmount(rest.remaining()));
                    }
                } else if (rest.remaining() > 0) {
                    unrefundedFluids.add(toReturn.copyWithAmount(rest.remaining()));
                }
            }
        }

        int unrefundedSource = 0;
        int unverifiedSource = Math.max(0, initialUncertainSource);
        for (int i = takenSources.size() - 1; i >= 0; i--) {
            ExtractedSource rec = takenSources.get(i);
            SafeResourceOutcome first = safeReceiveSourceSinglePort(pos, rec.port(), rec.amount());
            if (first.uncertain()) {
                uncertain = true;
                unverifiedSource += Math.max(0, first.remaining());
                continue;
            }
            int rem = first.remaining();
            if (rem > 0) {
                SafeResourceOutcome rest = safeReceiveSourceAcrossOtherPorts(pos, sourceInputs, rec.port(), rem);
                if (rest.uncertain()) {
                    uncertain = true;
                    unverifiedSource += Math.max(0, rest.remaining());
                } else {
                    unrefundedSource += Math.max(0, rest.remaining());
                }
            }
        }

        int unrefundedMana = 0;
        int unverifiedMana = Math.max(0, initialUncertainMana);
        for (int i = takenManas.size() - 1; i >= 0; i--) {
            ExtractedMana rec = takenManas.get(i);
            SafeResourceOutcome first = safeReceiveManaSinglePort(pos, rec.port(), rec.amount());
            if (first.uncertain()) {
                uncertain = true;
                unverifiedMana += Math.max(0, first.remaining());
                continue;
            }
            int rem = first.remaining();
            if (rem > 0) {
                SafeResourceOutcome rest = safeReceiveManaAcrossOtherPorts(pos, manaInputs, rec.port(), rem);
                if (rest.uncertain()) {
                    uncertain = true;
                    unverifiedMana += Math.max(0, rest.remaining());
                } else {
                    unrefundedMana += Math.max(0, rest.remaining());
                }
            }
        }

        boolean lockOut = uncertain || !unverifiedFluids.isEmpty() || unverifiedSource > 0 || unverifiedMana > 0;
        try {
            CompoundTag custom = store.getCustomData();
            if (isTxApplied(custom, txId)) {
                return;
            }
            List<RefundItemEntry> existingItems = readPendingRefundItems(registries, custom);
            List<FluidStack> existingFluids = readFluidListField(registries, custom, NBT_REFUND_FLUIDS);
            List<FluidStack> existingUnvFluids = readFluidListField(registries, custom, NBT_UNVERIFIED_FLUIDS);
            int existingSrc = readIntField(custom, NBT_REFUND_SOURCE);
            int existingMana = readIntField(custom, NBT_REFUND_MANA);
            int existingUnvSrc = readIntField(custom, NBT_UNVERIFIED_SOURCE);
            int existingUnvMana = readIntField(custom, NBT_UNVERIFIED_MANA);

            existingItems.addAll(unrefundedItems);
            existingFluids.addAll(unrefundedFluids);
            existingUnvFluids.addAll(unverifiedFluids);

            boolean finalLock = lockOut || !existingUnvFluids.isEmpty() || (existingUnvSrc + unverifiedSource) > 0
                || (existingUnvMana + unverifiedMana) > 0;
            writeAllRefundStateWithTx(
                registries, store,
                existingItems, existingFluids, existingSrc + unrefundedSource, existingMana + unrefundedMana,
                existingUnvFluids, existingUnvSrc + unverifiedSource, existingUnvMana + unverifiedMana,
                finalLock, true, txId
            );
        } catch (Throwable persistEx) {
            // P1-1 (0.15.3): Check read-back FIRST! If setCustomData already applied txId before throwing
            // (or markDirty threw after setCustomData), DO NOT record a duplicate copy into PENDING_FAULT_JOURNALS!
            boolean alreadyLanded = false;
            try {
                CompoundTag readBack = store.getCustomData();
                alreadyLanded = isTxApplied(readBack, txId);
            } catch (Throwable ignored) {
                alreadyLanded = false;
            }
            if (alreadyLanded) {
                CurvyMagicMod.LOGGER.warn(
                    "[SpaceEngine] Rollback tx '{}' already landed in NBT before post-write exception at {}; skipping duplicate journal entry",
                    txId, mk, persistEx
                );
                return;
            }

            // Confirmed NOT applied in NBT: retain exact classified stacks/fluids/source/mana under txId!
            CurvyMagicMod.LOGGER.error(
                "[SpaceEngine] Failed persisting rollback tx '{}' at {}; retaining idempotent in-memory fault journal for {}",
                txId, pos, mk, persistEx
            );
            recordRollbackFaultJournal(
                registries, mk, txId, store,
                unrefundedItems, unrefundedFluids, unrefundedSource, unrefundedMana,
                unverifiedFluids, unverifiedSource, unverifiedMana, true
            );
            safeSetLockBroken(store);
        }
    }

    // ── Safe Fluid / Source / Mana Single-Port Helpers (P1-1 & P1-2) ──

    private static int getFluidAmountInPort(FluidPort port, FluidStack template) {
        int total = 0;
        int tanks = port.getTanks();
        for (int t = 0; t < tanks; t++) {
            FluidStack cur = port.getFluidInTank(t);
            if (!cur.isEmpty() && FluidStack.isSameFluidSameComponents(cur, template)) {
                total += cur.getAmount();
            }
        }
        return total;
    }

    private static SafeResourceOutcome safeDrainFluidSinglePort(BlockPos pos, FluidPort port, FluidStack want) {
        if (want.isEmpty() || want.getAmount() <= 0) return new SafeResourceOutcome(0, 0, false);
        int wantAmt = want.getAmount();
        int before;
        try {
            before = getFluidAmountInPort(port, want);
        } catch (Throwable ex) {
            CurvyMagicMod.LOGGER.error("[SpaceEngine] Failed reading fluid tank before drain at {}", pos, ex);
            return new SafeResourceOutcome(wantAmt, 0, true);
        }
        if (before <= 0) return new SafeResourceOutcome(0, 0, false);
        int cappedWant = Math.min(wantAmt, before);
        int drainedAmt = 0;
        try {
            FluidStack drained = port.drain(want.copyWithAmount(cappedWant), IFluidHandler.FluidAction.EXECUTE);
            drainedAmt = drained.isEmpty() ? 0 : drained.getAmount();
            if (drainedAmt > 0 && drainedAmt <= cappedWant) {
                port.markDirty();
                return new SafeResourceOutcome(0, drainedAmt, false);
            }
            if (drainedAmt == 0) return new SafeResourceOutcome(0, 0, false);
            return new SafeResourceOutcome(cappedWant, 0, true);
        } catch (Throwable ex) {
            CurvyMagicMod.LOGGER.error("[SpaceEngine] Fluid drain/markDirty threw at {}; reconciling delta", pos, ex);
            if (drainedAmt > 0 && drainedAmt <= cappedWant) {
                // drain() succeeded and only markDirty() threw -> confirmed drainedAmt
                return new SafeResourceOutcome(0, drainedAmt, true);
            }
            try {
                int after = getFluidAmountInPort(port, want);
                int delta = before - after;
                if (delta == 0) return new SafeResourceOutcome(0, 0, true);
                if (delta > 0 && delta <= cappedWant) {
                    return new SafeResourceOutcome(0, delta, true);
                }
                return new SafeResourceOutcome(cappedWant, 0, true);
            } catch (Throwable readEx) {
                CurvyMagicMod.LOGGER.error("[SpaceEngine] Fluid read-back failed after drain crash at {}", pos, readEx);
                return new SafeResourceOutcome(cappedWant, 0, true);
            }
        }
    }

    private static SafeResourceOutcome safeFillFluidSinglePort(BlockPos pos, FluidPort port, FluidStack fluid) {
        if (fluid.isEmpty() || fluid.getAmount() <= 0) return new SafeResourceOutcome(0, 0, false);
        int wantAmt = fluid.getAmount();
        int before;
        try {
            before = getFluidAmountInPort(port, fluid);
        } catch (Throwable ex) {
            CurvyMagicMod.LOGGER.error("[SpaceEngine] Failed reading fluid tank before fill at {}", pos, ex);
            return new SafeResourceOutcome(wantAmt, 0, true);
        }
        int filled = 0;
        try {
            filled = Math.max(0, port.fill(fluid.copy(), IFluidHandler.FluidAction.EXECUTE));
            if (filled > 0) port.markDirty();
            int clamped = Math.min(wantAmt, filled);
            return new SafeResourceOutcome(wantAmt - clamped, clamped, false);
        } catch (Throwable ex) {
            CurvyMagicMod.LOGGER.error("[SpaceEngine] Fluid fill/markDirty threw at {}; reconciling delta", pos, ex);
            try {
                int after = getFluidAmountInPort(port, fluid);
                int landed = after >= before ? Math.min(wantAmt, after - before) : -1;
                if (landed >= 0) {
                    return new SafeResourceOutcome(wantAmt - landed, landed, true);
                }
                return new SafeResourceOutcome(wantAmt, 0, true);
            } catch (Throwable readEx) {
                CurvyMagicMod.LOGGER.error("[SpaceEngine] Fluid read-back failed after fill crash at {}", pos, readEx);
                return new SafeResourceOutcome(wantAmt, 0, true);
            }
        }
    }

    private static SafeResourceOutcome safeFillFluidAcrossOtherPorts(
        BlockPos pos, List<FluidPort> ports, @Nullable FluidPort skipPort, FluidStack fluid
    ) {
        int rem = fluid.getAmount();
        int total = 0;
        for (FluidPort p : ports) {
            if (rem <= 0) break;
            if (p == skipPort) continue;
            SafeResourceOutcome step = safeFillFluidSinglePort(pos, p, fluid.copyWithAmount(rem));
            total += step.transferred();
            rem = step.remaining();
            if (step.uncertain()) {
                return new SafeResourceOutcome(rem, total, true);
            }
        }
        return new SafeResourceOutcome(rem, total, false);
    }

    private static SafeResourceOutcome safeExtractSourceSinglePort(BlockPos pos, SourcePort port, int want) {
        if (want <= 0) return new SafeResourceOutcome(0, 0, false);
        int before;
        try {
            before = Math.max(0, port.getSource());
        } catch (Throwable ex) {
            CurvyMagicMod.LOGGER.error("[SpaceEngine] Failed reading source port before extract at {}", pos, ex);
            return new SafeResourceOutcome(want, 0, true);
        }
        if (before <= 0) return new SafeResourceOutcome(0, 0, false);
        int cappedWant = Math.min(want, before);
        int got = 0;
        try {
            got = Math.max(0, port.extractSource(cappedWant, false));
            if (got > 0 && got <= cappedWant) {
                port.markDirty();
                return new SafeResourceOutcome(0, got, false);
            }
            if (got == 0) return new SafeResourceOutcome(0, 0, false);
            return new SafeResourceOutcome(cappedWant, 0, true);
        } catch (Throwable ex) {
            CurvyMagicMod.LOGGER.error("[SpaceEngine] Source extract/markDirty threw at {}; reconciling delta", pos, ex);
            if (got > 0 && got <= cappedWant) {
                return new SafeResourceOutcome(0, got, true);
            }
            try {
                int after = Math.max(0, port.getSource());
                int delta = before - after;
                if (delta == 0) return new SafeResourceOutcome(0, 0, true);
                if (delta > 0 && delta <= cappedWant) {
                    return new SafeResourceOutcome(0, delta, true);
                }
                return new SafeResourceOutcome(cappedWant, 0, true);
            } catch (Throwable readEx) {
                CurvyMagicMod.LOGGER.error("[SpaceEngine] Source read-back failed after extract crash at {}", pos, readEx);
                return new SafeResourceOutcome(cappedWant, 0, true);
            }
        }
    }

    private static SafeResourceOutcome safeReceiveSourceSinglePort(BlockPos pos, SourcePort port, int amount) {
        if (amount <= 0) return new SafeResourceOutcome(0, 0, false);
        int before;
        try {
            before = Math.max(0, port.getSource());
        } catch (Throwable ex) {
            CurvyMagicMod.LOGGER.error("[SpaceEngine] Failed reading source port before receive at {}", pos, ex);
            return new SafeResourceOutcome(amount, 0, true);
        }
        int got = 0;
        try {
            got = Math.max(0, port.receiveSource(amount, false));
            if (got > 0) port.markDirty();
            int clamped = Math.min(amount, got);
            return new SafeResourceOutcome(amount - clamped, clamped, false);
        } catch (Throwable ex) {
            CurvyMagicMod.LOGGER.error("[SpaceEngine] Source receive/markDirty threw at {}; reconciling delta", pos, ex);
            try {
                int after = Math.max(0, port.getSource());
                int landed = after >= before ? Math.min(amount, after - before) : -1;
                if (landed >= 0) {
                    return new SafeResourceOutcome(amount - landed, landed, true);
                }
                return new SafeResourceOutcome(amount, 0, true);
            } catch (Throwable readEx) {
                CurvyMagicMod.LOGGER.error("[SpaceEngine] Source read-back failed after receive crash at {}", pos, readEx);
                return new SafeResourceOutcome(amount, 0, true);
            }
        }
    }

    private static SafeResourceOutcome safeReceiveSourceAcrossOtherPorts(
        BlockPos pos, List<SourcePort> ports, @Nullable SourcePort skipPort, int amount
    ) {
        int rem = amount;
        int total = 0;
        for (SourcePort p : ports) {
            if (rem <= 0) break;
            if (p == skipPort) continue;
            SafeResourceOutcome step = safeReceiveSourceSinglePort(pos, p, rem);
            total += step.transferred();
            rem = step.remaining();
            if (step.uncertain()) {
                return new SafeResourceOutcome(rem, total, true);
            }
        }
        return new SafeResourceOutcome(rem, total, false);
    }

    private static SafeResourceOutcome safeExtractManaSinglePort(BlockPos pos, ManaPort port, int want) {
        if (want <= 0) return new SafeResourceOutcome(0, 0, false);
        int before;
        try {
            before = Math.max(0, port.getMana());
        } catch (Throwable ex) {
            CurvyMagicMod.LOGGER.error("[SpaceEngine] Failed reading mana port before extract at {}", pos, ex);
            return new SafeResourceOutcome(want, 0, true);
        }
        if (before <= 0) return new SafeResourceOutcome(0, 0, false);
        int cappedWant = Math.min(want, before);
        int got = 0;
        try {
            got = Math.max(0, port.extractMana(cappedWant, false));
            if (got > 0 && got <= cappedWant) {
                port.markDirty();
                return new SafeResourceOutcome(0, got, false);
            }
            if (got == 0) return new SafeResourceOutcome(0, 0, false);
            return new SafeResourceOutcome(cappedWant, 0, true);
        } catch (Throwable ex) {
            CurvyMagicMod.LOGGER.error("[SpaceEngine] Mana extract/markDirty threw at {}; reconciling delta", pos, ex);
            if (got > 0 && got <= cappedWant) {
                return new SafeResourceOutcome(0, got, true);
            }
            try {
                int after = Math.max(0, port.getMana());
                int delta = before - after;
                if (delta == 0) return new SafeResourceOutcome(0, 0, true);
                if (delta > 0 && delta <= cappedWant) {
                    return new SafeResourceOutcome(0, delta, true);
                }
                return new SafeResourceOutcome(cappedWant, 0, true);
            } catch (Throwable readEx) {
                CurvyMagicMod.LOGGER.error("[SpaceEngine] Mana read-back failed after extract crash at {}", pos, readEx);
                return new SafeResourceOutcome(cappedWant, 0, true);
            }
        }
    }

    private static SafeResourceOutcome safeReceiveManaSinglePort(BlockPos pos, ManaPort port, int amount) {
        if (amount <= 0) return new SafeResourceOutcome(0, 0, false);
        int before;
        try {
            before = Math.max(0, port.getMana());
        } catch (Throwable ex) {
            CurvyMagicMod.LOGGER.error("[SpaceEngine] Failed reading mana port before receive at {}", pos, ex);
            return new SafeResourceOutcome(amount, 0, true);
        }
        int got = 0;
        try {
            got = Math.max(0, port.receiveMana(amount, false));
            if (got > 0) port.markDirty();
            int clamped = Math.min(amount, got);
            return new SafeResourceOutcome(amount - clamped, clamped, false);
        } catch (Throwable ex) {
            CurvyMagicMod.LOGGER.error("[SpaceEngine] Mana receive/markDirty threw at {}; reconciling delta", pos, ex);
            try {
                int after = Math.max(0, port.getMana());
                int landed = after >= before ? Math.min(amount, after - before) : -1;
                if (landed >= 0) {
                    return new SafeResourceOutcome(amount - landed, landed, true);
                }
                return new SafeResourceOutcome(amount, 0, true);
            } catch (Throwable readEx) {
                CurvyMagicMod.LOGGER.error("[SpaceEngine] Mana read-back failed after receive crash at {}", pos, readEx);
                return new SafeResourceOutcome(amount, 0, true);
            }
        }
    }

    private static SafeResourceOutcome safeReceiveManaAcrossOtherPorts(
        BlockPos pos, List<ManaPort> ports, @Nullable ManaPort skipPort, int amount
    ) {
        int rem = amount;
        int total = 0;
        for (ManaPort p : ports) {
            if (rem <= 0) break;
            if (p == skipPort) continue;
            SafeResourceOutcome step = safeReceiveManaSinglePort(pos, p, rem);
            total += step.transferred();
            rem = step.remaining();
            if (step.uncertain()) {
                return new SafeResourceOutcome(rem, total, true);
            }
        }
        return new SafeResourceOutcome(rem, total, false);
    }

    // ── M2.1-Grade Safe Extract & Safe Insert (before/after delta read-back, zero cross-slot dupe) ──

    private static SafeExtractOutcome safeExtractCount(BlockPos pos, IItemHandler handler, int slot, int want) {
        ItemStack before;
        try {
            before = handler.getStackInSlot(slot).copy();
        } catch (Throwable ex) {
            CurvyMagicMod.LOGGER.error("[SpaceEngine] Failed reading slot {} before extract at {}", slot, pos, ex);
            return new SafeExtractOutcome(ItemStack.EMPTY, null, true);
        }
        if (before.isEmpty() || want <= 0) {
            return new SafeExtractOutcome(ItemStack.EMPTY, null, false);
        }
        int cappedWant = Math.min(want, before.getCount());
        try {
            ItemStack taken = handler.extractItem(slot, cappedWant, false);
            if (taken.isEmpty()) {
                return new SafeExtractOutcome(ItemStack.EMPTY, null, false);
            }
            if (taken.getCount() <= cappedWant && ItemStack.isSameItemSameComponents(taken, before)) {
                return new SafeExtractOutcome(taken.copy(), null, false);
            }
            return new SafeExtractOutcome(ItemStack.EMPTY, before.copyWithCount(cappedWant), true);
        } catch (Throwable ex) {
            CurvyMagicMod.LOGGER.error(
                "[SpaceEngine] extractItem threw on slot {} at {}; reconciling exact delta <= {}",
                slot, pos, cappedWant, ex
            );
            try {
                ItemStack after = handler.getStackInSlot(slot).copy();
                if (after.isEmpty()) {
                    if (before.getCount() <= cappedWant) {
                        return new SafeExtractOutcome(before.copy(), null, false);
                    }
                    // Slot lost MORE than cappedWant (possible callback relocation) -> NEVER over-refund!
                    CurvyMagicMod.LOGGER.error(
                        "[SpaceEngine] Slot {} at {} became empty from {} on extract({}); refusing over-refund",
                        slot, pos, before.getCount(), cappedWant
                    );
                    return new SafeExtractOutcome(ItemStack.EMPTY, before.copyWithCount(cappedWant), true);
                }
                if (ItemStack.isSameItemSameComponents(after, before)) {
                    int delta = before.getCount() - after.getCount();
                    if (delta == 0) {
                        return new SafeExtractOutcome(ItemStack.EMPTY, null, false);
                    }
                    if (delta > 0 && delta <= cappedWant) {
                        return new SafeExtractOutcome(before.copyWithCount(delta), null, false);
                    }
                    return new SafeExtractOutcome(ItemStack.EMPTY, before.copyWithCount(cappedWant), true);
                }
                return new SafeExtractOutcome(ItemStack.EMPTY, before.copyWithCount(cappedWant), true);
            } catch (Throwable readEx) {
                CurvyMagicMod.LOGGER.error(
                    "[SpaceEngine] Failed read-back on slot {} after extract crash at {}; halting fail-closed",
                    slot, pos, readEx
                );
                return new SafeExtractOutcome(ItemStack.EMPTY, before.copyWithCount(cappedWant), true);
            }
        }
    }

    private static SafeInsertOutcome safeInsertSingleSlotFirst(
        BlockPos pos,
        IItemHandler preferredHandler,
        int preferredSlot,
        List<IItemHandler> fallbackHandlers,
        ItemStack stack
    ) {
        if (stack == null || stack.isEmpty()) {
            return new SafeInsertOutcome(ItemStack.EMPTY, 0, false);
        }
        SafeInsertOutcome first = safeInsertIntoSlot(pos, preferredHandler, preferredSlot, stack.copy());
        if (first.uncertain() || first.remaining().isEmpty()) {
            return first;
        }
        SafeInsertOutcome rest = safeInsertAcrossHandlers(pos, fallbackHandlers, first.remaining());
        return new SafeInsertOutcome(rest.remaining(), first.gained() + rest.gained(), rest.uncertain());
    }

    private static SafeInsertOutcome safeInsertAcrossHandlers(
        BlockPos pos,
        List<IItemHandler> handlers,
        ItemStack stack
    ) {
        if (stack == null || stack.isEmpty()) {
            return new SafeInsertOutcome(ItemStack.EMPTY, 0, false);
        }
        ItemStack rem = stack.copy();
        int totalGained = 0;

        // Pass 1: stack onto matching non-empty slots
        for (IItemHandler h : handlers) {
            int slots;
            try {
                slots = h.getSlots();
            } catch (Throwable ex) {
                return new SafeInsertOutcome(rem, totalGained, true);
            }
            for (int s = 0; s < slots && !rem.isEmpty(); s++) {
                ItemStack cur;
                try {
                    cur = h.getStackInSlot(s);
                } catch (Throwable ex) {
                    return new SafeInsertOutcome(rem, totalGained, true);
                }
                if (!cur.isEmpty() && ItemStack.isSameItemSameComponents(cur, rem)) {
                    SafeInsertOutcome step = safeInsertIntoSlot(pos, h, s, rem);
                    totalGained += step.gained();
                    rem = step.remaining();
                    if (step.uncertain()) {
                        return new SafeInsertOutcome(rem, totalGained, true);
                    }
                }
            }
        }

        // Pass 2: place into empty slots
        for (IItemHandler h : handlers) {
            int slots;
            try {
                slots = h.getSlots();
            } catch (Throwable ex) {
                return new SafeInsertOutcome(rem, totalGained, true);
            }
            for (int s = 0; s < slots && !rem.isEmpty(); s++) {
                ItemStack cur;
                try {
                    cur = h.getStackInSlot(s);
                } catch (Throwable ex) {
                    return new SafeInsertOutcome(rem, totalGained, true);
                }
                if (cur.isEmpty()) {
                    SafeInsertOutcome step = safeInsertIntoSlot(pos, h, s, rem);
                    totalGained += step.gained();
                    rem = step.remaining();
                    if (step.uncertain()) {
                        return new SafeInsertOutcome(rem, totalGained, true);
                    }
                }
            }
        }
        return new SafeInsertOutcome(rem, totalGained, false);
    }

    private static SafeInsertOutcome safeInsertIntoSlot(
        BlockPos pos,
        IItemHandler handler,
        int slot,
        ItemStack stack
    ) {
        if (stack == null || stack.isEmpty()) {
            return new SafeInsertOutcome(ItemStack.EMPTY, 0, false);
        }
        ItemStack before;
        try {
            before = handler.getStackInSlot(slot).copy();
        } catch (Throwable ex) {
            CurvyMagicMod.LOGGER.error("[SpaceEngine] Failed reading slot {} before insert at {}", slot, pos, ex);
            return new SafeInsertOutcome(stack.copy(), 0, true);
        }

        int maxS = Math.max(1, stack.getMaxStackSize());
        int attemptCount = Math.min(maxS, stack.getCount());
        ItemStack toInsert = stack.copyWithCount(attemptCount);
        int tailCount = stack.getCount() - attemptCount;

        try {
            ItemStack left = handler.insertItem(slot, toInsert, false);
            int leftCnt = left.isEmpty() ? 0 : left.getCount();
            int gained = Math.max(0, attemptCount - leftCnt);
            int totalRem = leftCnt + tailCount;
            return new SafeInsertOutcome(totalRem > 0 ? stack.copyWithCount(totalRem) : ItemStack.EMPTY, gained, false);
        } catch (Throwable ex) {
            CurvyMagicMod.LOGGER.error(
                "[SpaceEngine] insertItem threw on slot {} at {}; reconciling landed delta",
                slot, pos, ex
            );
            try {
                ItemStack after = handler.getStackInSlot(slot).copy();
                int gained = 0;
                boolean uncertain = false;
                if (before.isEmpty()) {
                    if (after.isEmpty()) {
                        gained = 0;
                    } else if (ItemStack.isSameItemSameComponents(after, toInsert)) {
                        gained = Math.min(attemptCount, after.getCount());
                    } else {
                        uncertain = true;
                    }
                } else if (ItemStack.isSameItemSameComponents(before, toInsert)
                    && !after.isEmpty() && ItemStack.isSameItemSameComponents(after, before)) {
                    int diff = after.getCount() - before.getCount();
                    if (diff >= 0) gained = Math.min(attemptCount, diff);
                    else uncertain = true;
                } else {
                    uncertain = true;
                }

                int leftInAttempt = attemptCount - gained;
                if (leftInAttempt > 0) {
                    // Exception with unaccounted remainder -> halt cross-slot retry immediately!
                    uncertain = true;
                }
                int totalRem = leftInAttempt + tailCount;
                return new SafeInsertOutcome(
                    totalRem > 0 ? stack.copyWithCount(totalRem) : ItemStack.EMPTY,
                    gained,
                    uncertain
                );
            } catch (Throwable readEx) {
                CurvyMagicMod.LOGGER.error(
                    "[SpaceEngine] Failed read-back on slot {} after insertItem crash at {}; stopping cross-slot retry fail-closed",
                    slot, pos, readEx
                );
                return new SafeInsertOutcome(stack.copy(), 0, true);
            }
        }
    }

    // ── Write-Ahead Refund Repayment (Items, Fluids, Source, Mana — P1-1) ──

    private static int repayPendingRefunds(
        HolderLookup.Provider registries,
        BlockPos pos,
        MachineKey mk,
        StateStore store,
        List<IItemHandler> itemInputs,
        List<FluidPort> fluidInputs,
        List<SourcePort> sourceInputs,
        List<ManaPort> manaInputs
    ) {
        CompoundTag custom = store.getCustomData();
        OwnerKey ok = findMatchingOwnerKey(mk, custom);
        if (isLockBroken(custom) || (ok != null && RUNTIME_BROKEN_LATCH.contains(ok))) {
            return STATUS_LOCK_BROKEN;
        }

        List<RefundItemEntry> workingItems = readPendingRefundItems(registries, custom);
        List<FluidStack> workingFluids = readFluidListField(registries, custom, NBT_REFUND_FLUIDS);
        List<FluidStack> unverifiedFluids = readFluidListField(registries, custom, NBT_UNVERIFIED_FLUIDS);
        int workingSource = readIntField(custom, NBT_REFUND_SOURCE);
        int workingMana = readIntField(custom, NBT_REFUND_MANA);
        int unverifiedSource = readIntField(custom, NBT_UNVERIFIED_SOURCE);
        int unverifiedMana = readIntField(custom, NBT_UNVERIFIED_MANA);

        // 1. Item refunds with WAL
        int idx = 0;
        while (idx < workingItems.size()) {
            RefundItemEntry entry = workingItems.get(idx);
            if (entry == null) {
                workingItems.remove(idx);
                continue;
            }
            if (entry.isCorrupted() || entry.isUnverified()) {
                idx++;
                continue;
            }
            ItemStack item = entry.stack();
            if (item == null || item.isEmpty()) {
                workingItems.remove(idx);
                continue;
            }

            List<RefundItemEntry> walItems = copyRefunds(workingItems);
            walItems.set(idx, RefundItemEntry.ofUnverified(item));
            try {
                writeAllRefundState(
                    registries, store,
                    walItems, workingFluids, workingSource, workingMana,
                    unverifiedFluids, unverifiedSource, unverifiedMana, true, false
                );
            } catch (Throwable walEx) {
                CurvyMagicMod.LOGGER.error(
                    "[SpaceEngine] WAL persist failed before item refund repayment at {}; aborting BEFORE insertItem",
                    pos, walEx
                );
                return STATUS_LOCK_BROKEN;
            }

            SafeInsertOutcome io = safeInsertAcrossHandlers(pos, itemInputs, item.copy());
            if (io.uncertain()) {
                if (io.remaining().isEmpty()) {
                    workingItems.remove(idx);
                } else {
                    workingItems.set(idx, RefundItemEntry.ofUnverified(io.remaining()));
                }
                try {
                    writeAllRefundState(
                        registries, store,
                        workingItems, workingFluids, workingSource, workingMana,
                        unverifiedFluids, unverifiedSource, unverifiedMana, true, false
                    );
                } catch (Throwable ignored) {
                    // WAL already holds Unverified + lockBroken
                }
                return STATUS_LOCK_BROKEN;
            }

            if (io.remaining().isEmpty()) {
                workingItems.remove(idx);
            } else {
                workingItems.set(idx, RefundItemEntry.ofValid(io.remaining()));
                idx++;
            }

            try {
                writeAllRefundState(
                    registries, store,
                    workingItems, workingFluids, workingSource, workingMana,
                    unverifiedFluids, unverifiedSource, unverifiedMana, false, false
                );
            } catch (Throwable commitEx) {
                CurvyMagicMod.LOGGER.error(
                    "[SpaceEngine] Commit persist failed after item refund repayment at {} (WAL lock retained)",
                    pos, commitEx
                );
                return STATUS_LOCK_BROKEN;
            }
        }

        // 2. Fluid refunds with WAL (P1-1: NEVER cross-port or next-tick replay on throw!)
        int fIdx = 0;
        while (fIdx < workingFluids.size()) {
            FluidStack fs = workingFluids.get(fIdx);
            if (fs == null || fs.isEmpty()) {
                workingFluids.remove(fIdx);
                continue;
            }

            List<FluidStack> walFluids = copyFluidList(workingFluids);
            walFluids.remove(fIdx);
            List<FluidStack> walUnvFluids = copyFluidList(unverifiedFluids);
            walUnvFluids.add(fs.copy());
            try {
                writeAllRefundState(
                    registries, store,
                    workingItems, walFluids, workingSource, workingMana,
                    walUnvFluids, unverifiedSource, unverifiedMana, true, false
                );
            } catch (Throwable walEx) {
                CurvyMagicMod.LOGGER.error(
                    "[SpaceEngine] WAL persist failed before fluid refund at {}; aborting BEFORE fill",
                    pos, walEx
                );
                return STATUS_LOCK_BROKEN;
            }

            SafeResourceOutcome fo = safeFillFluidAcrossOtherPorts(pos, fluidInputs, null, fs.copy());
            if (fo.uncertain()) {
                workingFluids.remove(fIdx);
                if (fo.remaining() > 0) {
                    unverifiedFluids.add(fs.copyWithAmount(fo.remaining()));
                }
                try {
                    writeAllRefundState(
                        registries, store,
                        workingItems, workingFluids, workingSource, workingMana,
                        unverifiedFluids, unverifiedSource, unverifiedMana, true, false
                    );
                } catch (Throwable ignored) {
                    // WAL already persisted removal from auto-repayable + unverified + lockBroken
                }
                return STATUS_LOCK_BROKEN;
            }

            if (fo.remaining() <= 0) {
                workingFluids.remove(fIdx);
            } else {
                workingFluids.set(fIdx, fs.copyWithAmount(fo.remaining()));
                fIdx++;
            }

            try {
                writeAllRefundState(
                    registries, store,
                    workingItems, workingFluids, workingSource, workingMana,
                    unverifiedFluids, unverifiedSource, unverifiedMana, false, false
                );
            } catch (Throwable commitEx) {
                CurvyMagicMod.LOGGER.error(
                    "[SpaceEngine] Commit persist failed after fluid refund at {} (WAL lock retained)",
                    pos, commitEx
                );
                return STATUS_LOCK_BROKEN;
            }
        }

        // 3. Source refund with WAL (P1-1: NEVER cross-port or next-tick replay on throw!)
        if (workingSource > 0) {
            int origSrc = workingSource;
            try {
                writeAllRefundState(
                    registries, store,
                    workingItems, workingFluids, 0, workingMana,
                    unverifiedFluids, unverifiedSource + origSrc, unverifiedMana, true, false
                );
            } catch (Throwable walEx) {
                CurvyMagicMod.LOGGER.error(
                    "[SpaceEngine] WAL persist failed before source refund at {}; aborting BEFORE receiveSource",
                    pos, walEx
                );
                return STATUS_LOCK_BROKEN;
            }

            SafeResourceOutcome so = safeReceiveSourceAcrossOtherPorts(pos, sourceInputs, null, origSrc);
            if (so.uncertain()) {
                workingSource = 0;
                unverifiedSource += Math.max(0, so.remaining());
                try {
                    writeAllRefundState(
                        registries, store,
                        workingItems, workingFluids, 0, workingMana,
                        unverifiedFluids, unverifiedSource, unverifiedMana, true, false
                    );
                } catch (Throwable ignored) {
                    // WAL already persisted workingSource=0 + unverifiedSource + lockBroken
                }
                return STATUS_LOCK_BROKEN;
            }

            workingSource = Math.max(0, so.remaining());
            try {
                writeAllRefundState(
                    registries, store,
                    workingItems, workingFluids, workingSource, workingMana,
                    unverifiedFluids, unverifiedSource, unverifiedMana, false, false
                );
            } catch (Throwable commitEx) {
                CurvyMagicMod.LOGGER.error(
                    "[SpaceEngine] Commit persist failed after source refund at {} (WAL lock retained)",
                    pos, commitEx
                );
                return STATUS_LOCK_BROKEN;
            }
        }

        // 4. Mana refund with WAL (P1-1: W4 forward-safe)
        if (workingMana > 0) {
            int origMana = workingMana;
            try {
                writeAllRefundState(
                    registries, store,
                    workingItems, workingFluids, workingSource, 0,
                    unverifiedFluids, unverifiedSource, unverifiedMana + origMana, true, false
                );
            } catch (Throwable walEx) {
                CurvyMagicMod.LOGGER.error(
                    "[SpaceEngine] WAL persist failed before mana refund at {}; aborting BEFORE receiveMana",
                    pos, walEx
                );
                return STATUS_LOCK_BROKEN;
            }

            SafeResourceOutcome mo = safeReceiveManaAcrossOtherPorts(pos, manaInputs, null, origMana);
            if (mo.uncertain()) {
                workingMana = 0;
                unverifiedMana += Math.max(0, mo.remaining());
                try {
                    writeAllRefundState(
                        registries, store,
                        workingItems, workingFluids, workingSource, 0,
                        unverifiedFluids, unverifiedSource, unverifiedMana, true, false
                    );
                } catch (Throwable ignored) {
                    // WAL already persisted workingMana=0 + unverifiedMana + lockBroken
                }
                return STATUS_LOCK_BROKEN;
            }

            workingMana = Math.max(0, mo.remaining());
            try {
                writeAllRefundState(
                    registries, store,
                    workingItems, workingFluids, workingSource, workingMana,
                    unverifiedFluids, unverifiedSource, unverifiedMana, false, false
                );
            } catch (Throwable commitEx) {
                CurvyMagicMod.LOGGER.error(
                    "[SpaceEngine] Commit persist failed after mana refund at {} (WAL lock retained)",
                    pos, commitEx
                );
                return STATUS_LOCK_BROKEN;
            }
        }

        if (!workingItems.isEmpty() || !workingFluids.isEmpty() || workingSource > 0 || workingMana > 0) {
            return STATUS_KEEP_RETURN_BLOCKED;
        }
        if (!unverifiedFluids.isEmpty() || unverifiedSource > 0 || unverifiedMana > 0) {
            safeSetLockBrokenWithLatch(registries, store, mk);
            return STATUS_LOCK_BROKEN;
        }
        return STATUS_IDLE;
    }

    // ── Multi-Stack Output & Keep Return Simulation ──

    private static boolean areOutputsValid(List<OutputItem> items) {
        if (items == null || items.isEmpty()) return false;
        for (OutputItem out : items) {
            if (out == null || !out.isValidRegisteredItem()) return false;
        }
        return true;
    }

    /**
     * Unified two-pass multi-stack output simulation (e.g. Yellow Peach 160 = 64 + 64 + 32 = 3 slots).
     * Rejects unregistered output items and respects slot limits and {@code isItemValid}.
     */
    public static boolean canInsertAllOutputs(List<IItemHandler> outputs, List<OutputItem> items) {
        if (!areOutputsValid(items)) return false;
        if (outputs.isEmpty()) return false;

        int totalSlots = 0;
        for (IItemHandler h : outputs) totalSlots += h.getSlots();
        if (totalSlots == 0) return false;

        IItemHandler[] slotHandlers = new IItemHandler[totalSlots];
        int[] slotIndices = new int[totalSlots];
        ItemStack[] simStacks = new ItemStack[totalSlots];
        int[] simLimits = new int[totalSlots];
        int idx = 0;
        for (IItemHandler h : outputs) {
            for (int s = 0; s < h.getSlots(); s++) {
                slotHandlers[idx] = h;
                slotIndices[idx] = s;
                simStacks[idx] = h.getStackInSlot(s).copy();
                simLimits[idx] = h.getSlotLimit(s);
                idx++;
            }
        }

        for (OutputItem out : items) {
            ItemStack single = out.createSingleTemplate();
            if (single.isEmpty()) return false;
            int rem = out.count();
            int maxStack = Math.max(1, single.getMaxStackSize());

            // Pass 1: stack onto existing matching non-empty slots
            for (int i = 0; i < totalSlots && rem > 0; i++) {
                if (!simStacks[i].isEmpty()
                    && ItemStack.isSameItemSameComponents(simStacks[i], single)
                    && slotHandlers[i].isItemValid(slotIndices[i], single)) {
                    int cap = Math.min(maxStack, simLimits[i]);
                    int space = cap - simStacks[i].getCount();
                    if (space > 0) {
                        int add = Math.min(space, rem);
                        simStacks[i].grow(add);
                        rem -= add;
                    }
                }
            }
            // Pass 2: place into empty slots (splitting multi-stack outputs across slots accurately)
            for (int i = 0; i < totalSlots && rem > 0; i++) {
                if (simStacks[i].isEmpty() && slotHandlers[i].isItemValid(slotIndices[i], single)) {
                    int cap = Math.min(maxStack, simLimits[i]);
                    int add = Math.min(cap, rem);
                    if (add > 0) {
                        simStacks[i] = single.copyWithCount(add);
                        rem -= add;
                    }
                }
            }
            if (rem > 0) return false;
        }
        return true;
    }

    private static boolean canReturnAllKeep(
        List<IItemHandler> itemInputs,
        List<IItemHandler> catalystHandlers,
        List<EscrowedKeep> keeps
    ) {
        if (keeps.isEmpty()) return true;
        List<IItemHandler> combined = new ArrayList<>(catalystHandlers.size() + itemInputs.size());
        combined.addAll(catalystHandlers);
        combined.addAll(itemInputs);
        int totalSlots = 0;
        for (IItemHandler h : combined) totalSlots += h.getSlots();
        if (totalSlots == 0) return false;

        IItemHandler[] slotHandlers = new IItemHandler[totalSlots];
        int[] slotIndices = new int[totalSlots];
        ItemStack[] simStacks = new ItemStack[totalSlots];
        int[] simLimits = new int[totalSlots];
        int idx = 0;
        for (IItemHandler h : combined) {
            for (int s = 0; s < h.getSlots(); s++) {
                slotHandlers[idx] = h;
                slotIndices[idx] = s;
                simStacks[idx] = h.getStackInSlot(s).copy();
                simLimits[idx] = h.getSlotLimit(s);
                idx++;
            }
        }

        for (EscrowedKeep ek : keeps) {
            if (ek == null || ek.stack().isEmpty()) continue;
            ItemStack single = ek.stack().copyWithCount(1);
            int rem = ek.stack().getCount();
            int maxStack = Math.max(1, single.getMaxStackSize());
            for (int i = 0; i < totalSlots && rem > 0; i++) {
                if (!simStacks[i].isEmpty()
                    && ItemStack.isSameItemSameComponents(simStacks[i], single)
                    && slotHandlers[i].isItemValid(slotIndices[i], single)) {
                    int cap = Math.min(maxStack, simLimits[i]);
                    int space = cap - simStacks[i].getCount();
                    if (space > 0) {
                        int add = Math.min(space, rem);
                        simStacks[i].grow(add);
                        rem -= add;
                    }
                }
            }
            for (int i = 0; i < totalSlots && rem > 0; i++) {
                if (simStacks[i].isEmpty() && slotHandlers[i].isItemValid(slotIndices[i], single)) {
                    int cap = Math.min(maxStack, simLimits[i]);
                    int add = Math.min(cap, rem);
                    if (add > 0) {
                        simStacks[i] = single.copyWithCount(add);
                        rem -= add;
                    }
                }
            }
            if (rem > 0) return false;
        }
        return true;
    }

    // ── Energy & Source helpers ──

    private static long totalEnergy(List<EnergyPort> ports) {
        long sum = 0L;
        for (EnergyPort p : ports) sum += Math.max(0L, p.getEnergyStored());
        return sum;
    }

    private static long totalEnergyCapacity(List<EnergyPort> ports) {
        long sum = 0L;
        for (EnergyPort p : ports) sum += Math.max(0L, p.getMaxEnergyStored());
        return sum;
    }

    private static int totalSource(List<SourcePort> ports) {
        int sum = 0;
        for (SourcePort p : ports) sum += Math.max(0, p.getSource());
        return sum;
    }

    private static int totalSourceCapacity(List<SourcePort> ports) {
        int sum = 0;
        for (SourcePort p : ports) sum += Math.max(0, p.getMaxSource());
        return sum;
    }

    private static int totalMana(List<ManaPort> ports) {
        int sum = 0;
        for (ManaPort p : ports) sum += Math.max(0, p.getMana());
        return sum;
    }

    private static int totalManaCapacity(List<ManaPort> ports) {
        int sum = 0;
        for (ManaPort p : ports) sum += Math.max(0, p.getMaxMana());
        return sum;
    }

    private static long safeSimulateExtractableForDisplay(List<EnergyPort> ports) {
        try {
            return simulateExtractableEnergy(ports, Long.MAX_VALUE);
        } catch (Throwable ignored) {
            return 0L;
        }
    }

    private static long simulateExtractableEnergy(List<EnergyPort> ports, long desired) {
        if (desired <= 0L) return 0L;
        long rem = desired;
        long total = 0L;
        for (EnergyPort p : ports) {
            if (rem <= 0L) break;
            long canTake = Math.max(0L, p.extractEnergy(rem, true));
            total += canTake;
            rem -= canTake;
        }
        return total;
    }

    /**
     * Safe multi-port 64-bit energy extraction (P1-4):
     * records each port's pre-extract balance, commits {@code confirmedDrained} before {@code markDirty()},
     * and on ANY exception reconciles exact before/after delta and immediately halts without escaping
     * {@code tickEngine} or double-charging on subsequent ticks.
     */
    private static SafeEnergyOutcome drainEnergySafe(BlockPos pos, List<EnergyPort> ports, long amount) {
        if (amount <= 0L) return new SafeEnergyOutcome(0L, 0L, false);
        long rem = amount;
        long confirmedDrained = 0L;
        long unverifiedAudit = 0L;
        for (EnergyPort p : ports) {
            if (rem <= 0L) break;
            long before;
            try {
                before = Math.max(0L, p.getEnergyStored());
            } catch (Throwable ex) {
                CurvyMagicMod.LOGGER.error("[SpaceEngine] Failed reading energy port before drain at {}", pos, ex);
                return new SafeEnergyOutcome(confirmedDrained, unverifiedAudit + rem, true);
            }
            if (before <= 0L) continue;
            long cappedRem = Math.min(rem, before);
            long extracted = 0L;
            boolean recorded = false;
            try {
                extracted = Math.max(0L, p.extractEnergy(cappedRem, false));
                if (extracted > 0L) {
                    long clamped = Math.min(cappedRem, extracted);
                    confirmedDrained += clamped;
                    rem -= clamped;
                    recorded = true;
                    p.markDirty();
                }
            } catch (Throwable ex) {
                CurvyMagicMod.LOGGER.error(
                    "[SpaceEngine] Energy extract/markDirty threw at {} (recorded={}); reconciling delta",
                    pos, recorded, ex
                );
                if (!recorded) {
                    try {
                        long after = Math.max(0L, p.getEnergyStored());
                        long delta = before - after;
                        if (delta > 0L && delta <= cappedRem) {
                            confirmedDrained += delta;
                            rem -= delta;
                        } else if (delta != 0L) {
                            unverifiedAudit += cappedRem;
                        }
                    } catch (Throwable readEx) {
                        CurvyMagicMod.LOGGER.error("[SpaceEngine] Energy read-back failed at {}", pos, readEx);
                        unverifiedAudit += cappedRem;
                    }
                }
                return new SafeEnergyOutcome(confirmedDrained, unverifiedAudit, true);
            }
        }
        return new SafeEnergyOutcome(confirmedDrained, unverifiedAudit, false);
    }

    // ── NBT Serialization Helpers ──

    public static boolean isLockBroken(@Nullable CompoundTag custom) {
        if (custom == null || !custom.contains(NBT_LOCK_BROKEN)) return false;
        if (custom.contains(NBT_LOCK_BROKEN, Tag.TAG_BYTE)) {
            return custom.getBoolean(NBT_LOCK_BROKEN);
        }
        // Any wrong NBT type on lock key is treated fail-closed as broken
        return true;
    }

    private static void safeSetLockBroken(StateStore store) {
        try {
            CompoundTag custom = store.getCustomData();
            CompoundTag copy = custom != null ? custom.copy() : new CompoundTag();
            copy.putBoolean(NBT_LOCK_BROKEN, true);
            store.setCustomData(copy);
            store.markDirty();
        } catch (Throwable ignored) {
            // best effort
        }
    }

    private static void safeSetLockBrokenWithLatch(HolderLookup.Provider registries, StateStore store, MachineKey mk) {
        CompoundTag customSnapshot = null;
        try {
            customSnapshot = store.getCustomData();
            CompoundTag copy = customSnapshot != null ? customSnapshot.copy() : new CompoundTag();
            if (readInstanceId(copy) == null) {
                copy.putString(NBT_INSTANCE_ID, UUID.randomUUID().toString());
            }
            copy.putBoolean(NBT_LOCK_BROKEN, true);
            store.setCustomData(copy);
            store.markDirty();
        } catch (Throwable ignored) {
            String instId = readInstanceId(customSnapshot);
            String batchId = readActiveBatchId(customSnapshot);
            // Only latch in memory if this controller has an existing persisted instance/batch identity
            // (a completely blank store that failed pre-flight before consuming anything has 0 materials at risk!)
            if (instId != null || batchId != null) {
                String keyInst = instId != null ? instId : ("batch:" + batchId);
                OwnerKey ok = new OwnerKey(mk, keyInst);
                RUNTIME_BROKEN_LATCH.add(ok);
                PENDING_FAULT_JOURNALS.compute(ok, (k, existing) -> {
                    PendingFaultJournal j = existing != null ? existing : new PendingFaultJournal(keyInst, batchId);
                    j.lockBroken = true;
                    j.lastStore = store;
                    j.lastRegistries = registries;
                    return j;
                });
            }
        }
    }

    private static void persistJobFaultLock(
        HolderLookup.Provider registries,
        StateStore store,
        MachineKey mk,
        ActiveJob job,
        long extraUnverifiedFe
    ) {
        String txId = (job.batchId != null && !job.batchId.isEmpty() ? job.batchId : "job")
            + ":fault:" + job.totalFePaid + ":" + Math.max(0L, extraUnverifiedFe);
        CompoundTag customSnapshot = null;
        try {
            customSnapshot = store.getCustomData();
            if (isTxApplied(customSnapshot, txId)) {
                return;
            }
            CompoundTag copy = customSnapshot != null ? customSnapshot.copy() : new CompoundTag();
            if (readInstanceId(copy) == null) {
                copy.putString(NBT_INSTANCE_ID, UUID.randomUUID().toString());
            }
            copy.put(NBT_JOB, job.toTag(registries));
            copy.remove(NBT_STAGING);
            copy.remove(NBT_PENDING_FE_TICK);
            long prevAudit = readLongField(copy, NBT_UNVERIFIED_ENERGY);
            if (extraUnverifiedFe > 0L) {
                copy.putLong(NBT_UNVERIFIED_ENERGY, prevAudit + extraUnverifiedFe);
            }
            copy.putBoolean(NBT_LOCK_BROKEN, true);
            appendAppliedTxId(copy, txId);
            store.setCustomData(copy);
            store.markDirty();
        } catch (Throwable ex) {
            boolean alreadyLanded = false;
            try {
                CompoundTag rb = store.getCustomData();
                if (rb != null) customSnapshot = rb;
                alreadyLanded = isTxApplied(rb, txId);
            } catch (Throwable ignored) {
                alreadyLanded = false;
            }
            if (alreadyLanded) {
                return;
            }
            String instId = readInstanceId(customSnapshot);
            String keyInst = instId != null ? instId : ("batch:" + job.batchId);
            OwnerKey ok = new OwnerKey(mk, keyInst);
            CurvyMagicMod.LOGGER.error(
                "[SpaceEngine] Failed persisting fault lock for job '{}' at {}; recording owner-scoped in-memory fault journal",
                job.recipeId, ok, ex
            );
            RUNTIME_BROKEN_LATCH.add(ok);
            ActiveJob snap = copyActiveJob(job);
            PendingFaultTx tx = new PendingFaultTx(
                txId, snap, Math.max(0L, extraUnverifiedFe),
                List.of(), List.of(), List.of(), 0, 0, 0, 0,
                true, true, true
            );
            PENDING_FAULT_JOURNALS.compute(ok, (k, existing) -> {
                PendingFaultJournal j = existing != null ? existing : new PendingFaultJournal(keyInst, job.batchId);
                j.pendingTxs.putIfAbsent(txId, tx);
                j.lockBroken = true;
                j.lastStore = store;
                j.lastRegistries = registries;
                return j;
            });
            safeSetLockBroken(store);
        }
    }

    private static ActiveJob copyActiveJob(ActiveJob src) {
        ActiveJob dst = new ActiveJob();
        dst.batchId = src.batchId;
        dst.recipeId = src.recipeId;
        dst.progressTicks = src.progressTicks;
        dst.durationTicks = src.durationTicks;
        dst.fePerTick = src.fePerTick;
        dst.totalFePaid = src.totalFePaid;
        dst.lensBoosted = src.lensBoosted;
        dst.outputWaiting = src.outputWaiting;
        dst.initiatorUuid = src.initiatorUuid;
        dst.authOwnerKey = src.authOwnerKey != null ? src.authOwnerKey : "";
        dst.authOwnerName = src.authOwnerName != null ? src.authOwnerName : "";
        dst.pendingOutputs = new ArrayList<>(src.pendingOutputs);
        dst.escrowedKeep = new ArrayList<>(src.escrowedKeep.size());
        for (EscrowedKeep ek : src.escrowedKeep) {
            if (ek != null) dst.escrowedKeep.add(ek.copy());
        }
        return dst;
    }

    private static void recordRollbackFaultJournal(
        HolderLookup.Provider registries,
        MachineKey mk,
        String txId,
        StateStore store,
        List<RefundItemEntry> items,
        List<FluidStack> validFluids,
        int validSource,
        int validMana,
        List<FluidStack> unverifiedFluids,
        int unverifiedSource,
        int unverifiedMana,
        boolean lockBroken
    ) {
        CompoundTag customSnapshot = null;
        try {
            customSnapshot = store.getCustomData();
        } catch (Throwable ignored) {
            // fallback to batchId prefix below
        }
        String instId = readInstanceId(customSnapshot);
        String batchId = readActiveBatchId(customSnapshot);
        if (batchId == null && txId.endsWith(":rollback")) {
            batchId = txId.substring(0, txId.length() - ":rollback".length());
        }
        String keyInst = instId != null ? instId : ("batch:" + (batchId != null ? batchId : txId));
        OwnerKey ok = new OwnerKey(mk, keyInst);

        RUNTIME_BROKEN_LATCH.add(ok);
        List<RefundItemEntry> itemsCopy = copyRefunds(items);
        List<FluidStack> vfCopy = copyFluidList(validFluids);
        List<FluidStack> ufCopy = copyFluidList(unverifiedFluids);
        PendingFaultTx tx = new PendingFaultTx(
            txId, null, 0L,
            List.copyOf(itemsCopy), List.copyOf(vfCopy), List.copyOf(ufCopy),
            Math.max(0, validSource), Math.max(0, unverifiedSource),
            Math.max(0, validMana), Math.max(0, unverifiedMana),
            true, false, lockBroken
        );
        String finalBatchId = batchId;
        PENDING_FAULT_JOURNALS.compute(ok, (k, existing) -> {
            PendingFaultJournal j = existing != null ? existing : new PendingFaultJournal(keyInst, finalBatchId);
            j.pendingTxs.putIfAbsent(txId, tx);
            j.lockBroken = j.lockBroken || lockBroken;
            j.lastStore = store;
            j.lastRegistries = registries;
            return j;
        });
    }

    private static boolean hasJournalRefunds(@Nullable PendingFaultJournal j) {
        if (j == null) return false;
        for (PendingFaultTx tx : j.pendingTxs.values()) {
            if (tx == null) continue;
            if (!tx.items().isEmpty() || !tx.validFluids().isEmpty() || !tx.unverifiedFluids().isEmpty()
                || tx.validSource() > 0 || tx.validMana() > 0
                || tx.unverifiedSource() > 0 || tx.unverifiedMana() > 0) {
                return true;
            }
        }
        return false;
    }

    /**
     * Idempotently flushes pending in-memory fault transactions to their STRICTLY OWNING Store using
     * {@code AppliedFaultTxIds} (P1-1): verifies {@code CmnhSpaceInstanceId}/{@code BatchId} ownership
     * BEFORE touching {@code store} so a blank or replaced machine at the same BlockPos NEVER receives old data!
     */
    private static boolean tryFlushFaultJournal(HolderLookup.Provider registries, OwnerKey ok, StateStore store) {
        PendingFaultJournal j = PENDING_FAULT_JOURNALS.get(ok);
        if (j == null) return true;
        try {
            CompoundTag custom = store.getCustomData();
            // Strict instance ownership verification BEFORE writing!
            String storeInst = readInstanceId(custom);
            String storeBatch = readActiveBatchId(custom);
            boolean ownerMatches = (storeInst != null && storeInst.equals(j.ownerInstanceId))
                || (storeInst == null && j.ownerBatchId != null && j.ownerBatchId.equals(storeBatch));
            if (!ownerMatches) {
                CurvyMagicMod.LOGGER.warn(
                    "[SpaceEngine] Refusing cross-instance fault flush at {}: store instance='{}' does not match journal owner '{}'",
                    ok.machineKey(), storeInst, j.ownerInstanceId
                );
                return false;
            }

            Set<String> alreadyApplied = readAppliedTxIds(custom);
            CompoundTag copy = custom != null ? custom.copy() : new CompoundTag();

            List<String> newlyApplied = new ArrayList<>();
            boolean needWrite = false;
            for (PendingFaultTx tx : new ArrayList<>(j.pendingTxs.values())) {
                if (tx == null) continue;
                if (alreadyApplied.contains(tx.txId())) {
                    j.pendingTxs.remove(tx.txId());
                    continue;
                }
                needWrite = true;
                if (tx.jobSnapshot() != null) {
                    ActiveJob existingJob = copy.contains(NBT_JOB, Tag.TAG_COMPOUND)
                        ? ActiveJob.fromTag(registries, copy.getCompound(NBT_JOB))
                        : null;
                    if (existingJob == null || (existingJob.batchId.equals(tx.jobSnapshot().batchId)
                        && tx.jobSnapshot().totalFePaid >= existingJob.totalFePaid)) {
                        copy.put(NBT_JOB, tx.jobSnapshot().toTag(registries));
                    }
                }
                if (tx.extraUnverifiedEnergy() > 0L) {
                    copy.putLong(NBT_UNVERIFIED_ENERGY, readLongField(copy, NBT_UNVERIFIED_ENERGY) + tx.extraUnverifiedEnergy());
                }
                if (!tx.items().isEmpty()) {
                    List<RefundItemEntry> mergedItems = readPendingRefundItems(registries, copy);
                    mergedItems.addAll(tx.items());
                    applyRefundItemsToTag(registries, copy, mergedItems);
                }
                if (!tx.validFluids().isEmpty()) {
                    List<FluidStack> mergedFluids = readFluidListField(registries, copy, NBT_REFUND_FLUIDS);
                    mergedFluids.addAll(tx.validFluids());
                    applyFluidListToTag(registries, copy, NBT_REFUND_FLUIDS, mergedFluids);
                }
                if (!tx.unverifiedFluids().isEmpty()) {
                    List<FluidStack> mergedUnv = readFluidListField(registries, copy, NBT_UNVERIFIED_FLUIDS);
                    mergedUnv.addAll(tx.unverifiedFluids());
                    applyFluidListToTag(registries, copy, NBT_UNVERIFIED_FLUIDS, mergedUnv);
                }
                if (tx.validSource() > 0) {
                    copy.putInt(NBT_REFUND_SOURCE, readIntField(copy, NBT_REFUND_SOURCE) + tx.validSource());
                }
                if (tx.validMana() > 0) {
                    copy.putInt(NBT_REFUND_MANA, readIntField(copy, NBT_REFUND_MANA) + tx.validMana());
                }
                if (tx.unverifiedSource() > 0) {
                    copy.putInt(NBT_UNVERIFIED_SOURCE, readIntField(copy, NBT_UNVERIFIED_SOURCE) + tx.unverifiedSource());
                }
                if (tx.unverifiedMana() > 0) {
                    copy.putInt(NBT_UNVERIFIED_MANA, readIntField(copy, NBT_UNVERIFIED_MANA) + tx.unverifiedMana());
                }
                if (tx.clearStaging()) {
                    copy.remove(NBT_STAGING);
                }
                if (tx.clearPendingFeTick()) {
                    copy.remove(NBT_PENDING_FE_TICK);
                }
                if (tx.lockBroken()) {
                    copy.putBoolean(NBT_LOCK_BROKEN, true);
                }
                appendAppliedTxId(copy, tx.txId());
                newlyApplied.add(tx.txId());
            }

            if (j.lockBroken && !isLockBroken(copy)) {
                copy.putBoolean(NBT_LOCK_BROKEN, true);
                needWrite = true;
            }

            if (needWrite) {
                store.setCustomData(copy);
                store.markDirty();
            }
            for (String tid : newlyApplied) {
                j.pendingTxs.remove(tid);
            }
            if (j.pendingTxs.isEmpty()) {
                PENDING_FAULT_JOURNALS.remove(ok, j);
                RUNTIME_BROKEN_LATCH.remove(ok);
            }
            return true;
        } catch (Throwable ex) {
            try {
                CompoundTag readBack = store.getCustomData();
                Set<String> landed = readAppliedTxIds(readBack);
                for (String tid : landed) {
                    j.pendingTxs.remove(tid);
                }
                if (j.pendingTxs.isEmpty() && (!j.lockBroken || isLockBroken(readBack))) {
                    PENDING_FAULT_JOURNALS.remove(ok, j);
                    RUNTIME_BROKEN_LATCH.remove(ok);
                    return true;
                }
            } catch (Throwable ignored) {
                // keep remaining unconfirmed txs in memory for idempotent retry
            }
            CurvyMagicMod.LOGGER.error("[SpaceEngine] Deferred fault journal flush failed for {}; retaining idempotent journal", ok, ex);
            return false;
        }
    }

    private static void writePendingFeTickWal(StateStore store, String batchId, long expectedFe, long fePaidBefore) {
        CompoundTag custom = store.getCustomData();
        CompoundTag copy = custom != null ? custom.copy() : new CompoundTag();
        CompoundTag pft = new CompoundTag();
        pft.putString(NBT_BATCH_ID, batchId);
        pft.putLong("ExpectedFe", Math.max(0L, expectedFe));
        pft.putLong("FePaidBefore", Math.max(0L, fePaidBefore));
        copy.put(NBT_PENDING_FE_TICK, pft);
        store.setCustomData(copy);
        store.markDirty();
    }

    private static void commitFeTickJob(HolderLookup.Provider registries, StateStore store, ActiveJob job) {
        CompoundTag custom = store.getCustomData();
        CompoundTag copy = custom != null ? custom.copy() : new CompoundTag();
        copy.put(NBT_JOB, job.toTag(registries));
        copy.remove(NBT_PENDING_FE_TICK);
        store.setCustomData(copy);
        store.markDirty();
    }

    private static Set<String> readAppliedTxIds(@Nullable CompoundTag custom) {
        Set<String> out = new LinkedHashSet<>();
        if (custom == null || !custom.contains(NBT_APPLIED_TX_IDS, Tag.TAG_LIST)) return out;
        ListTag list = custom.getList(NBT_APPLIED_TX_IDS, Tag.TAG_STRING);
        for (int i = 0; i < list.size(); i++) {
            String s = list.getString(i);
            if (!s.isEmpty()) out.add(s);
        }
        return out;
    }

    private static boolean isTxApplied(@Nullable CompoundTag custom, @Nullable String txId) {
        return txId != null && !txId.isEmpty() && readAppliedTxIds(custom).contains(txId);
    }

    private static void appendAppliedTxId(CompoundTag copy, @Nullable String txId) {
        if (txId == null || txId.isEmpty()) return;
        Set<String> existing = readAppliedTxIds(copy);
        existing.add(txId);
        // Bound list size to 64 most recent transaction IDs
        while (existing.size() > 64) {
            var it = existing.iterator();
            it.next();
            it.remove();
        }
        ListTag list = new ListTag();
        for (String id : existing) {
            list.add(StringTag.valueOf(id));
        }
        copy.put(NBT_APPLIED_TX_IDS, list);
    }

    private static boolean hasAnyPersistedEngineKeys(@Nullable CompoundTag tag) {
        if (tag == null) return false;
        return tag.contains(NBT_JOB)
            || tag.contains(NBT_INSTANCE_ID)
            || tag.contains(NBT_STAGING)
            || tag.contains(NBT_PENDING_FE_TICK)
            || tag.contains(NBT_REFUND_ITEMS)
            || tag.contains(NBT_REFUND_FLUIDS)
            || tag.contains(NBT_REFUND_SOURCE)
            || tag.contains(NBT_REFUND_MANA)
            || tag.contains(NBT_UNVERIFIED_FLUIDS)
            || tag.contains(NBT_UNVERIFIED_SOURCE)
            || tag.contains(NBT_UNVERIFIED_MANA)
            || tag.contains(NBT_UNVERIFIED_ENERGY)
            || tag.contains(NBT_LOCK_BROKEN)
            || tag.contains(NBT_APPLIED_TX_IDS)
            || tag.contains(NBT_PENDING_LEDGER);
    }

    private static void removeAllPersistedEngineKeys(CompoundTag tag) {
        tag.remove(NBT_JOB);
        tag.remove(NBT_INSTANCE_ID);
        tag.remove(NBT_STAGING);
        tag.remove(NBT_PENDING_FE_TICK);
        tag.remove(NBT_REFUND_ITEMS);
        tag.remove(NBT_REFUND_FLUIDS);
        tag.remove(NBT_REFUND_SOURCE);
        tag.remove(NBT_REFUND_MANA);
        tag.remove(NBT_UNVERIFIED_FLUIDS);
        tag.remove(NBT_UNVERIFIED_SOURCE);
        tag.remove(NBT_UNVERIFIED_MANA);
        tag.remove(NBT_UNVERIFIED_ENERGY);
        tag.remove(NBT_LOCK_BROKEN);
        tag.remove(NBT_APPLIED_TX_IDS);
        tag.remove(NBT_W4_AUTH);
        tag.remove(NBT_PENDING_LEDGER);
    }

    public static List<PendingLedgerCompletion> readPendingLedgerCompletions(@Nullable CompoundTag custom) {
        if (custom == null || !custom.contains(NBT_PENDING_LEDGER, Tag.TAG_LIST)) return List.of();
        ListTag list = custom.getList(NBT_PENDING_LEDGER, Tag.TAG_COMPOUND);
        List<PendingLedgerCompletion> out = new ArrayList<>(list.size());
        for (int i = 0; i < list.size(); i++) {
            PendingLedgerCompletion plc = PendingLedgerCompletion.fromTag(list.getCompound(i));
            if (plc != null) out.add(plc);
        }
        return out;
    }

    private static void writePendingLedgerCompletions(CompoundTag tag, List<PendingLedgerCompletion> items) {
        if (items == null || items.isEmpty()) {
            tag.remove(NBT_PENDING_LEDGER);
            return;
        }
        ListTag list = new ListTag();
        for (PendingLedgerCompletion plc : items) {
            if (plc != null) list.add(plc.toTag());
        }
        if (list.isEmpty()) tag.remove(NBT_PENDING_LEDGER);
        else tag.put(NBT_PENDING_LEDGER, list);
    }

    private static void clearJobAndEnqueuePendingLedger(StateStore store, PendingLedgerCompletion plc) {
        CompoundTag custom = store.getCustomData();
        CompoundTag copy = custom != null ? custom.copy() : new CompoundTag();
        copy.remove(NBT_JOB);
        List<PendingLedgerCompletion> existing = new ArrayList<>(readPendingLedgerCompletions(copy));
        boolean dup = false;
        for (PendingLedgerCompletion cur : existing) {
            if (cur.dedupKey().equals(plc.dedupKey())) {
                dup = true;
                break;
            }
        }
        if (!dup) existing.add(plc);
        writePendingLedgerCompletions(copy, existing);
        store.setCustomData(copy);
        store.markDirty();
    }

    private static void flushPendingLedgerCompletions(
        @Nullable ServerLevel liveLevel,
        @Nullable W4ProductionLedger.W4ProductionLedgerData explicitW4Ledger,
        @Nullable W4ProductionLedger.QuestSyncSink explicitQuestSink,
        StateStore store,
        MachineKey mk
    ) {
        CompoundTag custom;
        try {
            custom = store.getCustomData();
        } catch (Throwable ex) {
            CurvyMagicMod.LOGGER.error("[SpaceEngine] Failed reading pending ledger completions at {}", mk, ex);
            return;
        }
        List<PendingLedgerCompletion> pending = readPendingLedgerCompletions(custom);
        if (pending.isEmpty()) return;

        List<PendingLedgerCompletion> remaining = new ArrayList<>();
        boolean anyRecorded = false;
        for (PendingLedgerCompletion plc : pending) {
            boolean ok = false;
            try {
                ok = W4ProductionLedger.recordCompletedBatchStrict(
                    liveLevel, explicitW4Ledger, explicitQuestSink,
                    plc.ownerKey(), plc.initiatorUuid(), plc.initiatorTeamName(),
                    plc.dimensionId(), plc.pos(), plc.batchId(), plc.completedAt()
                );
            } catch (Throwable ex) {
                CurvyMagicMod.LOGGER.error(
                    "[SpaceEngine] Deferred W4 ledger record threw for owner={} batch={} at {}; keeping pending",
                    plc.ownerKey(), plc.batchId(), mk, ex
                );
                ok = false;
            }
            if (ok) anyRecorded = true;
            else remaining.add(plc);
        }

        if (anyRecorded) {
            try {
                CompoundTag cur = store.getCustomData();
                CompoundTag copy = cur != null ? cur.copy() : new CompoundTag();
                writePendingLedgerCompletions(copy, remaining);
                store.setCustomData(copy);
                store.markDirty();
            } catch (Throwable ex) {
                CurvyMagicMod.LOGGER.error(
                    "[SpaceEngine] Failed trimming flushed pending ledger queue at {} (idempotent ledger dedup protects retry)",
                    mk, ex
                );
            }
        }
    }

    /**
     * Pre-extraction read-only snapshot collector (P1-2): captures the EXACT real {@link ItemStack}s
     * (preserving all {@code DataComponents}) and {@link FluidStack}s that are about to be extracted,
     * so {@code CmnhSpaceStaging} retains complete forensic truth across hard process restarts.
     */
    private static PlannedStartSnapshot collectPlannedStartSnapshot(
        List<IItemHandler> inputs,
        List<IItemHandler> catalystHandlers,
        List<FluidPort> fluidInputs,
        SpaceRecipe recipe
    ) {
        List<ItemStack> plannedInputs = new ArrayList<>();
        List<ItemStack> plannedKeeps = new ArrayList<>();
        List<FluidStack> plannedFluids = new ArrayList<>();

        int catSlots = 0;
        for (IItemHandler h : catalystHandlers) catSlots += h.getSlots();
        int inSlots = 0;
        for (IItemHandler h : inputs) inSlots += h.getSlots();
        int totalSlots = catSlots + inSlots;

        if (totalSlots > 0) {
            int[] remCounts = new int[totalSlots];
            ItemStack[] stacks = new ItemStack[totalSlots];
            int idx = 0;
            for (IItemHandler h : catalystHandlers) {
                for (int s = 0; s < h.getSlots(); s++) {
                    ItemStack st = h.getStackInSlot(s);
                    stacks[idx] = st;
                    remCounts[idx] = st.isEmpty() ? 0 : h.extractItem(s, st.getCount(), true).getCount();
                    idx++;
                }
            }
            for (IItemHandler h : inputs) {
                for (int s = 0; s < h.getSlots(); s++) {
                    ItemStack st = h.getStackInSlot(s);
                    stacks[idx] = st;
                    remCounts[idx] = st.isEmpty() ? 0 : h.extractItem(s, st.getCount(), true).getCount();
                    idx++;
                }
            }
            for (ItemRequirement req : recipe.consumedItems()) {
                int need = req.count();
                for (int i = catSlots; i < totalSlots && need > 0; i++) {
                    if (remCounts[i] > 0 && req.matches(stacks[i], recipe.rejectModifiedInputs())) {
                        int take = Math.min(remCounts[i], need);
                        plannedInputs.add(stacks[i].copyWithCount(take));
                        remCounts[i] -= take;
                        need -= take;
                    }
                }
            }
            for (ItemRequirement req : recipe.keptItems()) {
                int need = req.count();
                for (int i = 0; i < totalSlots && need > 0; i++) {
                    if (remCounts[i] > 0 && req.matches(stacks[i], recipe.rejectModifiedInputs())) {
                        int take = Math.min(remCounts[i], need);
                        plannedKeeps.add(stacks[i].copyWithCount(take));
                        remCounts[i] -= take;
                        need -= take;
                    }
                }
            }
        }

        // P2-1 (0.15.5): Collect planned fluids directly from real fluidInputs using the EXACT same pure-fluid predicate
        // as hasAllFluids & safeDrainFluidSinglePort (NEVER synthesize fake FluidStacks blindly).
        if (!recipe.consumedFluids().isEmpty()) {
            int totalTanks = 0;
            for (FluidPort p : fluidInputs) totalTanks += p.getTanks();
            if (totalTanks > 0) {
                int[] remMb = new int[totalTanks];
                FluidStack[] tankFluids = new FluidStack[totalTanks];
                int idx = 0;
                for (FluidPort p : fluidInputs) {
                    for (int t = 0; t < p.getTanks(); t++) {
                        FluidStack fs = p.getFluidInTank(t);
                        tankFluids[idx] = fs;
                        if (!fs.isEmpty() && fs.getComponentsPatch().isEmpty()) {
                            FluidStack sim = p.drain(fs.copy(), IFluidHandler.FluidAction.SIMULATE);
                            remMb[idx] = Math.min(fs.getAmount(), sim.getAmount());
                        } else {
                            remMb[idx] = 0;
                        }
                        idx++;
                    }
                }
                for (FluidRequirement req : recipe.consumedFluids()) {
                    int need = req.amountMb();
                    for (int i = 0; i < totalTanks && need > 0; i++) {
                        if (remMb[i] > 0 && req.matches(tankFluids[i])) {
                            int take = Math.min(remMb[i], need);
                            plannedFluids.add(tankFluids[i].copyWithAmount(take));
                            remMb[i] -= take;
                            need -= take;
                        }
                    }
                }
            }
        }

        return new PlannedStartSnapshot(
            plannedInputs, plannedKeeps, plannedFluids,
            Math.max(0, recipe.consumedSource()), Math.max(0, recipe.consumedMana())
        );
    }

    private static List<ItemStack> readRawItemList(HolderLookup.Provider registries, @Nullable CompoundTag tag, String key) {
        List<ItemStack> out = new ArrayList<>();
        if (tag == null || !tag.contains(key, Tag.TAG_LIST)) return out;
        ListTag list = tag.getList(key, Tag.TAG_COMPOUND);
        for (int i = 0; i < list.size(); i++) {
            try {
                ItemStack st = ItemStack.parseOptional(registries, list.getCompound(i));
                if (!st.isEmpty()) out.add(st);
            } catch (Throwable ignored) {
                // ignore malformed entry
            }
        }
        return out;
    }

    private static void writeRawItemList(HolderLookup.Provider registries, CompoundTag target, String key, List<ItemStack> items) {
        if (items == null || items.isEmpty()) return;
        ListTag list = new ListTag();
        for (ItemStack st : items) {
            if (st != null && !st.isEmpty()) {
                Tag saved = st.saveOptional(registries);
                if (saved instanceof CompoundTag ct) {
                    list.add(ct);
                }
            }
        }
        if (!list.isEmpty()) {
            target.put(key, list);
        }
    }

    private static void writeStartStagingWal(
        HolderLookup.Provider registries,
        StateStore store,
        String batchId,
        SpaceRecipe recipe,
        PlannedStartSnapshot planned
    ) {
        CompoundTag custom = store.getCustomData();
        CompoundTag copy = custom != null ? custom.copy() : new CompoundTag();
        String instId = ensureOrReadInstanceId(copy);
        copy.putString(NBT_INSTANCE_ID, instId);

        CompoundTag staging = new CompoundTag();
        staging.putString(NBT_INSTANCE_ID, instId);
        staging.putString(NBT_BATCH_ID, batchId);
        staging.putString(NBT_RECIPE_ID, recipe.id());
        if (recipe.requiresAuthorizedInitiator()) {
            W4Authorization stagedAuth = readW4Authorization(copy);
            if (stagedAuth != null) {
                staging.putString("OwnerKey", stagedAuth.ownerKey());
                staging.putString("InitiatorTeamName", stagedAuth.ownerDisplayName());
            }
        }
        writeRawItemList(registries, staging, NBT_STAGED_INPUTS, planned.inputItems());
        writeRawItemList(registries, staging, NBT_STAGED_KEEP, planned.keepItems());
        applyFluidListToTag(registries, staging, NBT_STAGED_FLUIDS, planned.fluids());
        if (planned.source() > 0) staging.putInt(NBT_STAGED_SOURCE, planned.source());
        if (planned.mana() > 0) staging.putInt(NBT_STAGED_MANA, planned.mana());
        copy.put(NBT_STAGING, staging);
        copy.putBoolean(NBT_LOCK_BROKEN, true);
        store.setCustomData(copy);
        store.markDirty();
    }

    private static void commitStartedJob(HolderLookup.Provider registries, StateStore store, ActiveJob job) {
        CompoundTag custom = store.getCustomData();
        CompoundTag copy = custom != null ? custom.copy() : new CompoundTag();
        if (readInstanceId(copy) == null) {
            copy.putString(NBT_INSTANCE_ID, UUID.randomUUID().toString());
        }
        copy.put(NBT_JOB, job.toTag(registries));
        copy.remove(NBT_STAGING);
        copy.remove(NBT_LOCK_BROKEN);
        store.setCustomData(copy);
        store.markDirty();
    }

    public static boolean hasPendingRefunds(@Nullable CompoundTag custom) {
        if (custom == null) return false;
        if (custom.contains(NBT_REFUND_ITEMS)) {
            if (!custom.contains(NBT_REFUND_ITEMS, Tag.TAG_LIST)) return true;
            if (!custom.getList(NBT_REFUND_ITEMS, Tag.TAG_COMPOUND).isEmpty()) return true;
        }
        if (custom.contains(NBT_REFUND_FLUIDS, Tag.TAG_LIST)
            && !custom.getList(NBT_REFUND_FLUIDS, Tag.TAG_COMPOUND).isEmpty()) {
            return true;
        }
        if (custom.contains(NBT_UNVERIFIED_FLUIDS, Tag.TAG_LIST)
            && !custom.getList(NBT_UNVERIFIED_FLUIDS, Tag.TAG_COMPOUND).isEmpty()) {
            return true;
        }
        return readIntField(custom, NBT_REFUND_SOURCE) > 0
            || readIntField(custom, NBT_REFUND_MANA) > 0
            || readIntField(custom, NBT_UNVERIFIED_SOURCE) > 0
            || readIntField(custom, NBT_UNVERIFIED_MANA) > 0;
    }

    private static int readIntField(@Nullable CompoundTag custom, String key) {
        if (custom == null || !custom.contains(key, Tag.TAG_INT)) return 0;
        return Math.max(0, custom.getInt(key));
    }

    private static long readLongField(@Nullable CompoundTag custom, String key) {
        if (custom == null || !custom.contains(key, Tag.TAG_LONG)) return 0L;
        return Math.max(0L, custom.getLong(key));
    }

    @Nullable
    public static CompoundTag encodeRefundItem(HolderLookup.Provider registries, @Nullable RefundItemEntry entry) {
        if (entry == null) return null;
        if (entry.isCorrupted()) return entry.rawCorruptTag().copy();
        if (entry.stack() == null || entry.stack().isEmpty()) return null;
        Tag saved = entry.stack().saveOptional(registries);
        if (saved instanceof CompoundTag ct) {
            if (entry.isUnverified()) {
                ct.putBoolean(NBT_UNVERIFIED, true);
            }
            return ct;
        }
        return null;
    }

    public static RefundItemEntry decodeRefundItem(HolderLookup.Provider registries, CompoundTag ct) {
        if (ct.contains("cmnh_corrupt_reason", Tag.TAG_STRING)) {
            return RefundItemEntry.ofCorrupted(ct);
        }
        boolean unverified = ct.contains(NBT_UNVERIFIED)
            && (!ct.contains(NBT_UNVERIFIED, Tag.TAG_BYTE) || ct.getBoolean(NBT_UNVERIFIED));
        CompoundTag parseTag = ct;
        if (ct.contains(NBT_UNVERIFIED)) {
            parseTag = ct.copy();
            parseTag.remove(NBT_UNVERIFIED);
        }
        try {
            ItemStack st = ItemStack.parseOptional(registries, parseTag);
            if (!st.isEmpty()) {
                return unverified ? RefundItemEntry.ofUnverified(st) : RefundItemEntry.ofValid(st);
            }
            return RefundItemEntry.ofCorrupted(ct);
        } catch (Throwable ex) {
            return RefundItemEntry.ofCorrupted(ct);
        }
    }

    public static List<RefundItemEntry> readPendingRefundItems(HolderLookup.Provider registries, @Nullable CompoundTag custom) {
        List<RefundItemEntry> out = new ArrayList<>();
        if (custom == null || !custom.contains(NBT_REFUND_ITEMS)) return out;
        if (!custom.contains(NBT_REFUND_ITEMS, Tag.TAG_LIST)) {
            CompoundTag wrap = new CompoundTag();
            wrap.putString("cmnh_corrupt_reason", "non_list_root");
            out.add(RefundItemEntry.ofCorrupted(wrap));
            return out;
        }
        ListTag list = custom.getList(NBT_REFUND_ITEMS, Tag.TAG_COMPOUND);
        for (int i = 0; i < list.size(); i++) {
            out.add(decodeRefundItem(registries, list.getCompound(i)));
        }
        return out;
    }

    public static List<FluidStack> readFluidListField(
        HolderLookup.Provider registries, @Nullable CompoundTag custom, String key
    ) {
        List<FluidStack> out = new ArrayList<>();
        if (custom == null || !custom.contains(key, Tag.TAG_LIST)) return out;
        ListTag list = custom.getList(key, Tag.TAG_COMPOUND);
        for (int i = 0; i < list.size(); i++) {
            FluidStack fs = FluidStack.parseOptional(registries, list.getCompound(i));
            if (!fs.isEmpty()) out.add(fs);
        }
        return out;
    }

    private static List<FluidStack> copyFluidList(List<FluidStack> list) {
        List<FluidStack> out = new ArrayList<>(list.size());
        for (FluidStack fs : list) {
            if (fs != null && !fs.isEmpty()) out.add(fs.copy());
        }
        return out;
    }

    private static List<RefundItemEntry> copyRefunds(List<RefundItemEntry> list) {
        List<RefundItemEntry> out = new ArrayList<>(list.size());
        for (RefundItemEntry e : list) {
            if (e != null) out.add(e.copy());
        }
        return out;
    }

    private static void applyFluidListToTag(
        HolderLookup.Provider registries, CompoundTag copy, String key, @Nullable List<FluidStack> fluids
    ) {
        if (fluids == null || fluids.isEmpty()) {
            copy.remove(key);
        } else {
            ListTag fluidList = new ListTag();
            for (FluidStack fs : fluids) {
                if (fs != null && !fs.isEmpty()) fluidList.add(fs.saveOptional(registries));
            }
            if (fluidList.isEmpty()) copy.remove(key);
            else copy.put(key, fluidList);
        }
    }

    private static void writeAllRefundState(
        HolderLookup.Provider registries,
        StateStore store,
        List<RefundItemEntry> items,
        List<FluidStack> fluids,
        int source,
        int mana,
        List<FluidStack> unverifiedFluids,
        int unverifiedSource,
        int unverifiedMana,
        boolean lockBroken,
        boolean clearStaging
    ) {
        writeAllRefundStateWithTx(
            registries, store, items, fluids, source, mana,
            unverifiedFluids, unverifiedSource, unverifiedMana,
            lockBroken, clearStaging, null
        );
    }

    private static void writeAllRefundStateWithTx(
        HolderLookup.Provider registries,
        StateStore store,
        List<RefundItemEntry> items,
        List<FluidStack> fluids,
        int source,
        int mana,
        List<FluidStack> unverifiedFluids,
        int unverifiedSource,
        int unverifiedMana,
        boolean lockBroken,
        boolean clearStaging,
        @Nullable String txId
    ) {
        CompoundTag custom = store.getCustomData();
        CompoundTag copy = custom != null ? custom.copy() : new CompoundTag();

        applyRefundItemsToTag(registries, copy, items);
        applyFluidListToTag(registries, copy, NBT_REFUND_FLUIDS, fluids);
        applyFluidListToTag(registries, copy, NBT_UNVERIFIED_FLUIDS, unverifiedFluids);

        if (source > 0) copy.putInt(NBT_REFUND_SOURCE, source);
        else copy.remove(NBT_REFUND_SOURCE);

        if (mana > 0) copy.putInt(NBT_REFUND_MANA, mana);
        else copy.remove(NBT_REFUND_MANA);

        if (unverifiedSource > 0) copy.putInt(NBT_UNVERIFIED_SOURCE, unverifiedSource);
        else copy.remove(NBT_UNVERIFIED_SOURCE);

        if (unverifiedMana > 0) copy.putInt(NBT_UNVERIFIED_MANA, unverifiedMana);
        else copy.remove(NBT_UNVERIFIED_MANA);

        if (clearStaging) copy.remove(NBT_STAGING);

        if (lockBroken) copy.putBoolean(NBT_LOCK_BROKEN, true);
        else copy.remove(NBT_LOCK_BROKEN);

        if (txId != null && !txId.isEmpty()) {
            appendAppliedTxId(copy, txId);
        }

        store.setCustomData(copy);
        store.markDirty();
    }

    private static void writeJobAndRefundState(
        HolderLookup.Provider registries,
        StateStore store,
        ActiveJob job,
        List<RefundItemEntry> refunds,
        boolean lockBroken
    ) {
        CompoundTag custom = store.getCustomData();
        CompoundTag copy = custom != null ? custom.copy() : new CompoundTag();
        copy.put(NBT_JOB, job.toTag(registries));
        applyRefundItemsToTag(registries, copy, refunds);
        if (lockBroken) copy.putBoolean(NBT_LOCK_BROKEN, true);
        else copy.remove(NBT_LOCK_BROKEN);
        store.setCustomData(copy);
        store.markDirty();
    }

    private static void applyRefundItemsToTag(
        HolderLookup.Provider registries,
        CompoundTag copy,
        @Nullable List<RefundItemEntry> items
    ) {
        if (items == null || items.isEmpty()) {
            copy.remove(NBT_REFUND_ITEMS);
        } else {
            ListTag itemList = new ListTag();
            for (RefundItemEntry entry : items) {
                CompoundTag encoded = encodeRefundItem(registries, entry);
                if (encoded != null) itemList.add(encoded);
            }
            if (itemList.isEmpty()) copy.remove(NBT_REFUND_ITEMS);
            else copy.put(NBT_REFUND_ITEMS, itemList);
        }
    }

    @Nullable
    private static ActiveJob readJob(HolderLookup.Provider registries, StateStore store) {
        CompoundTag custom = store.getCustomData();
        if (custom == null || !custom.contains(NBT_JOB, Tag.TAG_COMPOUND)) return null;
        return ActiveJob.fromTag(registries, custom.getCompound(NBT_JOB));
    }

    private static void writeJob(HolderLookup.Provider registries, StateStore store, ActiveJob job) {
        CompoundTag custom = store.getCustomData();
        CompoundTag copy = custom != null ? custom.copy() : new CompoundTag();
        copy.put(NBT_JOB, job.toTag(registries));
        store.setCustomData(copy);
        store.markDirty();
    }

    private static void clearJob(StateStore store) {
        CompoundTag custom = store.getCustomData();
        if (custom != null && custom.contains(NBT_JOB)) {
            CompoundTag copy = custom.copy();
            copy.remove(NBT_JOB);
            store.setCustomData(copy);
            store.markDirty();
        }
    }

    private static void setStateIfDifferent(MBDMultiblockMachine mb, String target) {
        String cur = mb.getMachineState() != null ? mb.getMachineState().name() : "";
        if (!target.equals(cur)) {
            mb.setMachineState(target);
        }
    }
}
