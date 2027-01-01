package com.cmnh.curvymagic.nailong;

import com.cmnh.curvymagic.CurvyMagicMod;
import com.cmnh.curvymagic.bridge.JarredMobEvents;
import com.lowdragmc.lowdraglib2.gui.ui.UI;
import com.lowdragmc.lowdraglib2.gui.ui.UIElement;
import com.lowdragmc.lowdraglib2.gui.ui.elements.ItemSlot;
import com.lowdragmc.lowdraglib2.gui.ui.event.HoverTooltips;
import com.lowdragmc.lowdraglib2.gui.ui.event.UIEvents;
import com.lowdragmc.mbd2.api.machine.IMachine;
import com.lowdragmc.mbd2.common.machine.MBDMachine;
import com.lowdragmc.mbd2.common.machine.MBDMultiblockMachine;
import com.lowdragmc.mbd2.common.machine.definition.config.event.MachineOnLoadEvent;
import com.lowdragmc.mbd2.common.machine.definition.config.event.MachineRemovedEvent;
import com.lowdragmc.mbd2.common.machine.definition.config.event.MachineTickEvent;
import com.lowdragmc.mbd2.common.machine.definition.config.event.MachineUIEvent;
import com.lowdragmc.mbd2.common.trait.ITrait;
import com.lowdragmc.mbd2.common.trait.fluid.FluidTankCapabilityTrait;
import com.lowdragmc.mbd2.common.trait.forgeenergy.ForgeEnergyCapabilityTrait;
import com.lowdragmc.mbd2.common.trait.item.ItemSlotCapabilityTrait;
import com.lowdragmc.mbd2.integration.arsnouveau.trait.SourceStorageCapabilityTrait;
import com.lowdragmc.mbd2.integration.pneumaticcraft.trait.pressure.PNCPressureAirHandlerTrait;
import dev.simcreative.AuthorityPortEngine;
import dev.simcreative.AuthorityService;
import dev.simcreative.DiskData;
import dev.simcreative.ModItems;
import dev.simcreative.UnitTierConfig;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Collection;
import java.util.Comparator;
import java.util.Deque;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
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
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.MobCategory;
import net.minecraft.world.entity.MobSpawnType;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.LightBlock;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.phys.AABB;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.fml.ModList;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.entity.living.MobSpawnEvent;
import net.neoforged.neoforge.event.level.BlockEvent;
import net.neoforged.neoforge.event.server.ServerStoppingEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent;
import net.neoforged.neoforge.fluids.FluidStack;
import net.neoforged.neoforge.fluids.capability.IFluidHandler;
import net.neoforged.neoforge.items.IItemHandlerModifiable;

/**
 * Runtime manager for the dual 1:1 voxel Nailong multiblock cores:
 * <ul>
 *   <li>{@code cmnh:chubby_nailong_controller} — carries Creative Resource Units &amp; General Creative Unit</li>
 *   <li>{@code cmnh:muscular_nailong_controller} — carries Creation Authority Units</li>
 * </ul>
 *
 * <p>Enforces four-dimensional arcane operation (Source >= 1, Mana >= 1, Air Pressure > 4.5 bar,
 * Bookwyrms >= 2 in belly cavity), feeds live snapshots into {@link AuthorityService}, and exposes
 * clean status snapshots for UI, Jade, and the client 3D belly beam renderer.</p>
 */
public final class NailongControllerManager {
    public static final ResourceLocation ID_CHUBBY =
        ResourceLocation.fromNamespaceAndPath("cmnh", "chubby_nailong_controller");
    public static final ResourceLocation ID_MUSCULAR =
        ResourceLocation.fromNamespaceAndPath("cmnh", "muscular_nailong_controller");
    public static final ResourceLocation ID_NAIDOU =
        ResourceLocation.fromNamespaceAndPath("cmnh", "naidou_controller");

    public static final String ID_OPEN_CATALOG_BTN = "cmnh_nailong_open_catalog";
    public static final String ID_NAIDOU_SUMMARY_BTN = "cmnh_naidou_summary_btn";
    private static final String NBT_NAIDOU_PAUSE_TICKS = "NaidouActivationPauseTicks";
    private static final String NBT_NAIDOU_CATALYST_PAUSE_SIG = "NaidouCatalystPauseSig";
    private static final String NBT_NAIDOU_PENDING_REFUNDS = "NaidouPendingRefunds";
    private static final String NBT_POWER_LATCHED = "NailongPowerActive";

    public static final float REQUIRED_PRESSURE = 4.5f;
    public static final int REQUIRED_BOOKWYRMS = 2;

    /** Dynamic FE demand constants (2222 Section 05). */
    public static final long[] RESOURCE_DISK_FE_PER_TICK = {
        250_000L, 500_000L, 1_000_000L, 2_000_000L, 4_000_000L
    };
    public static final long CREATIVE_UNIT_FE_PER_TICK = 40_000_000L;
    public static final long ABILITY_FE_PER_TICK = 1_000_000L;
    public static final long CHUBBY_ENERGY_CAPACITY = 1_600_000_000L;
    public static final long MUSCULAR_ENERGY_CAPACITY = 360_000_000L;
    public static final long STARTUP_BUFFER_TICKS = 20L;
    public static final long LOW_POWER_WARN_TICKS = 10L;

    /** Exact 16 belly interior wall anchor offsets [dx(LEFT), dy(UP), dz(FRONT)] for Chubby Nailong (32x42x29). */
    public static final int[][] CHUBBY_TETHERS = {
        {0, 0, 11}, {-10, 0, 6}, {10, 0, 6}, {-11, 0, 0},
        {11, 0, 0}, {-10, 6, 5}, {9, 6, 5}, {-8, -5, 4},
        {8, -5, 4}, {-9, 6, -5}, {9, 6, -5}, {-7, -4, -6},
        {7, -4, -6}, {0, 27, 0}, {-7, 14, 6}, {7, 14, -6}
    };

    /** Exact 16 belly interior wall anchor offsets [dx(LEFT), dy(UP), dz(FRONT)] for Muscular Nailong (34x49x24). */
    public static final int[][] MUSCULAR_TETHERS = {
        {0, 0, 3}, {-2, 0, 2}, {4, 0, 3}, {-15, 0, 0},
        {9, 0, 0}, {-3, 2, 2}, {3, 2, 2}, {-3, -2, 2},
        {3, -2, 2}, {-14, 9, -7}, {14, 9, -7}, {-7, -4, -6},
        {7, -4, -6}, {0, 11, 0}, {-2, 4, 2}, {6, 12, -5}
    };

    /** Exact 16 belly interior wall anchor offsets [dx(LEFT), dy(UP), dz(FRONT)] for Naidou (29x28x24). */
    public static final int[][] NAIDOU_TETHERS = {
        {0, 0, 9}, {-9, 0, 5}, {9, 0, 5}, {-10, 0, 0},
        {10, 0, 0}, {-8, 6, 5}, {8, 6, 5}, {-7, -4, 3},
        {7, -4, 3}, {-8, 6, -5}, {8, 6, -5}, {-6, -4, -5},
        {6, -4, -5}, {0, 14, 0}, {-5, 10, 4}, {6, 11, -5}
    };

    public record NailongStatus(
        boolean formed,
        boolean online,
        int source,
        int maxSource,
        int mana,
        int maxMana,
        float pressure,
        float maxPressure,
        int bookwyrms,
        int unitCount,
        int boundCount,
        long energy,
        long maxEnergy,
        long demandFePerTick,
        boolean lowPower,
        boolean powerCharging
    ) {
        public static final NailongStatus EMPTY =
            new NailongStatus(false, false, 0, 20000, 0, 200000, 0.0f, 7.0f, 0, 0, 0, 0L, 1L, 0L, false, false);
    }

    public record NaidouStatus(
        boolean formed,
        boolean paused,
        boolean catalystPaused,
        boolean catalystLockBroken,
        boolean catalystAbnormal,
        boolean hasPendingRefunds,
        int unitCount,
        int learningItems,
        int readyItems,
        int activeItems,
        int writtenAbilities
    ) {
        public static final NaidouStatus EMPTY =
            new NaidouStatus(false, false, false, false, false, false, 0, 0, 0, 0, 0);
    }

    private static final class TrackedEntry {
        final MBDMultiblockMachine machine;
        final Set<BlockPos> placedLights = new HashSet<>();
        volatile int bookwyrms = 0;
        volatile long lastBookwyrmScan = Long.MIN_VALUE;
        volatile boolean online = false;
        volatile boolean powerLatched = false;
        volatile boolean powerStateLoaded = false;
        volatile boolean lowPower = false;
        volatile boolean powerCharging = false;
        volatile long demandFePerTick = 0L;
        /** Immutable deep-copied snapshot of units & bindings actually paid for on the latest tick. */
        volatile List<ItemStack> paidUnits = List.of();
        volatile Set<UUID> paidBoundPlayers = Set.of();
        volatile int naidouPauseTicks = -1;
        volatile String naidouCatalystPauseSig = null;
        volatile boolean naidouCatalystAbnormal = false;
        volatile List<AuthorityPortEngine.RefundEntry> naidouPendingRefunds = null;
        boolean lightsActive = false;
        boolean didStartupCleanup = false;
        long lastLightRefresh = Long.MIN_VALUE;

        TrackedEntry(MBDMultiblockMachine machine) {
            this.machine = machine;
        }
    }

    private static final long LIGHT_REFRESH_INTERVAL = 60L;
    private static final int LIGHT_MIN_TARGET = 12;
    private static final int SERVER_PRUNE_INTERVAL = 20;

    private static final Map<GlobalPos, TrackedEntry> SERVER_TRACKED = new ConcurrentHashMap<>();
    private static final Map<BlockPos, MBDMultiblockMachine> CLIENT_TRACKED = new ConcurrentHashMap<>();
    private static boolean eventsRegistered = false;
    private static int serverTickCounter = 0;

    private NailongControllerManager() {}

    public static boolean isNailongControllerId(@Nullable ResourceLocation id) {
        return ID_CHUBBY.equals(id) || ID_MUSCULAR.equals(id) || ID_NAIDOU.equals(id);
    }

    public static boolean isChubby(@Nullable MBDMachine machine) {
        return machine != null && ID_CHUBBY.equals(machine.getDefinition().id());
    }

    public static boolean isMuscular(@Nullable MBDMachine machine) {
        return machine != null && ID_MUSCULAR.equals(machine.getDefinition().id());
    }

    public static boolean isNaidou(@Nullable MBDMachine machine) {
        return machine != null && ID_NAIDOU.equals(machine.getDefinition().id());
    }

    public static boolean isNailongMachine(@Nullable MBDMachine machine) {
        return machine != null && isNailongControllerId(machine.getDefinition().id());
    }

    public static Collection<MBDMultiblockMachine> clientTrackedMachines() {
        return CLIENT_TRACKED.values();
    }

    public static void trackClientMachine(MBDMultiblockMachine mb) {
        if (mb == null || mb.isInValid() || !isNailongMachine(mb)) return;
        CLIENT_TRACKED.put(mb.getPos().immutable(), mb);
    }

    public static void clearClientTracked() {
        CLIENT_TRACKED.clear();
    }

    public static void registerEvents() {
        if (eventsRegistered) return;
        eventsRegistered = true;

        NeoForge.EVENT_BUS.addListener(NailongControllerManager::onMachineLoad);
        NeoForge.EVENT_BUS.addListener(NailongControllerManager::onMachineRemoved);
        NeoForge.EVENT_BUS.addListener(NailongControllerManager::onMachineTick);
        NeoForge.EVENT_BUS.addListener(NailongControllerManager::onMachineUI);
        NeoForge.EVENT_BUS.addListener(NailongControllerManager::onMobSpawnPlacementCheck);
        NeoForge.EVENT_BUS.addListener(NailongControllerManager::onMobSpawnPositionCheck);
        NeoForge.EVENT_BUS.addListener(EventPriority.LOWEST, false, BlockEvent.BreakEvent.class, NailongControllerManager::onBlockBreak);
        NeoForge.EVENT_BUS.addListener(NailongControllerManager::onServerTickPost);
        NeoForge.EVENT_BUS.addListener(ServerStoppingEvent.class, e -> {
            SERVER_TRACKED.clear();
            serverTickCounter = 0;
        });

        if (ModList.get().isLoaded("simcreative")) {
            AuthorityService.registerExternalSource(NailongControllerManager::collectAuthorityNodes);
            CurvyMagicMod.LOGGER.info("Registered Nailong dual-core external authority source with CMNHcore.");
        }
    }

    private static void onMachineLoad(MachineOnLoadEvent event) {
        if (!(event.machine instanceof MBDMultiblockMachine mb) || !isNailongMachine(mb)) return;
        Level level = mb.getLevel();
        if (level == null) return;
        if (level.isClientSide()) {
            CLIENT_TRACKED.put(mb.getPos().immutable(), mb);
        } else {
            GlobalPos key = GlobalPos.of(level.dimension(), mb.getPos().immutable());
            SERVER_TRACKED.put(key, new TrackedEntry(mb));
        }
    }

    private static void onMachineTick(MachineTickEvent event) {
        if (!(event.machine instanceof MBDMultiblockMachine mb) || !isNailongMachine(mb)) return;
        Level level = mb.getLevel();
        if (level == null) return;
        if (level.isClientSide()) {
            CLIENT_TRACKED.put(mb.getPos().immutable(), mb);
            return;
        }
        if (!(level instanceof ServerLevel sl)) return;

        GlobalPos key = GlobalPos.of(sl.dimension(), mb.getPos().immutable());
        TrackedEntry entry = SERVER_TRACKED.compute(key, (k, old) ->
            (old != null && old.machine == mb) ? old : new TrackedEntry(mb)
        );
        tickServerCore(sl, entry);
    }

    private static void onMachineUI(MachineUIEvent event) {
        MBDMachine machine = event.machine;
        UI ui = event.ui;
        if (machine == null || ui == null) return;
        if (isChubby(machine)) {
            ui.selectId(ID_OPEN_CATALOG_BTN).findFirst().ifPresent(btn ->
                btn.addServerEventListener(UIEvents.MOUSE_DOWN, e -> {
                    if (e.button == 0 && event.player instanceof ServerPlayer sp) {
                        AuthorityService.openCreativeTerminal(sp, true);
                    }
                })
            );
        } else if (isNaidou(machine)) {
            ui.selectId(ID_NAIDOU_SUMMARY_BTN).findFirst().ifPresent(btn ->
                btn.addServerEventListener(UIEvents.MOUSE_DOWN, e -> {
                    if (e.button == 0 && event.player instanceof ServerPlayer sp) {
                        sendNaidouLearningSummary(machine, sp);
                    }
                })
            );
            ItemSlotCapabilityTrait catTrait = getItemTrait(machine, "port_catalyst");
            String catPfx = catTrait != null ? catTrait.getDefinition().uiId() : "port_catalyst";
            ui.selectId(catPfx + "_0", ItemSlot.class).findFirst().ifPresent(catSlot ->
                catSlot.addEventListener(UIEvents.HOVER_TOOLTIPS, e -> {
                    if (e.hoverTooltips == null && catSlot.getValue().isEmpty()) {
                        e.hoverTooltips = new HoverTooltips(
                            List.of(Component.translatable("gui.simcreative.naidou.catalyst_slot")),
                            null, null, null
                        );
                    }
                })
            );
            ItemSlotCapabilityTrait inputsTrait = getItemTrait(machine, "port_inputs");
            String pfx = inputsTrait != null ? inputsTrait.getDefinition().uiId() : "port_inputs";
            for (int i = 0; i < AuthorityPortEngine.INPUT_SLOTS; i++) {
                final int slotIdx = i;
                UIElement slotEl = ui.selectId(pfx + "_" + slotIdx).findFirst().orElse(null);
                if (slotEl != null) {
                    slotEl.addServerEventListener(UIEvents.MOUSE_DOWN, e -> {
                        if (e.button == 0 && event.player instanceof ServerPlayer sp) {
                            if (!sp.containerMenu.getCarried().isEmpty()) return;
                            ItemSlotCapabilityTrait inT = getItemTrait(machine, "port_inputs");
                            if (inT != null && inT.storage != null
                                && slotIdx < inT.storage.getSlots()
                                && inT.storage.getStackInSlot(slotIdx).isEmpty()) {
                                sendNaidouLearningSummary(machine, sp);
                            }
                        }
                    });
                }
            }
        }
    }

    private static void sendNaidouLearningSummary(MBDMachine machine, ServerPlayer player) {
        if (!ModList.get().isLoaded("simcreative")) return;
        ItemSlotCapabilityTrait unitsTrait = getItemTrait(machine, "port_units");
        AuthorityPortEngine.sendLearningSummary(player, unitsTrait != null ? unitsTrait.storage : null);
    }

    private static void onMobSpawnPlacementCheck(MobSpawnEvent.SpawnPlacementCheck event) {
        MobSpawnType type = event.getSpawnType();
        if (type != MobSpawnType.NATURAL && type != MobSpawnType.CHUNK_GENERATION) return;
        if (event.getEntityType() == null || event.getEntityType().getCategory() != MobCategory.MONSTER) return;
        ServerLevel level = event.getLevel().getLevel();
        BlockPos pos = event.getPos();
        if (isInsideFormedNailong(level, pos.getX() + 0.5, pos.getY(), pos.getZ() + 0.5)) {
            event.setResult(MobSpawnEvent.SpawnPlacementCheck.Result.FAIL);
        }
    }

    private static void onMobSpawnPositionCheck(MobSpawnEvent.PositionCheck event) {
        MobSpawnType type = event.getSpawnType();
        if (type != MobSpawnType.NATURAL && type != MobSpawnType.CHUNK_GENERATION) return;
        if (event.getEntity() == null || event.getEntity().getType().getCategory() != MobCategory.MONSTER) return;
        ServerLevel level = event.getLevel().getLevel();
        if (isInsideFormedNailong(level, event.getX(), event.getY(), event.getZ())) {
            event.setResult(MobSpawnEvent.PositionCheck.Result.FAIL);
        }
    }

    private static boolean isInsideFormedNailong(@Nullable Level level, double x, double y, double z) {
        if (level == null || SERVER_TRACKED.isEmpty()) return false;
        var dim = level.dimension();
        for (TrackedEntry entry : SERVER_TRACKED.values()) {
            MBDMultiblockMachine mb = entry.machine;
            if (mb == null || mb.isInValid() || !mb.isFormed()) continue;
            Level ml = mb.getLevel();
            if (ml == null || ml.isClientSide() || !ml.dimension().equals(dim)) continue;
            BlockPos c = mb.getPos();
            Direction front = mb.getFrontFacing().orElse(Direction.NORTH);
            if (!front.getAxis().isHorizontal()) front = Direction.NORTH;
            Direction left = front.getCounterClockWise();

            double relX = x - (c.getX() + 0.5);
            double relZ = z - (c.getZ() + 0.5);
            double localLeft = Math.abs(relX * left.getStepX() + relZ * left.getStepZ());
            double localFront = Math.abs(relX * front.getStepX() + relZ * front.getStepZ());
            double dy = y - c.getY();

            if (isChubby(mb)) {
                if (localLeft <= 18.0 && localFront <= 16.0 && dy >= -11.0 && dy <= 31.0) {
                    return true;
                }
            } else if (isNaidou(mb)) {
                if (localLeft <= 15.0 && localFront <= 13.0 && dy >= -11.0 && dy <= 17.0) {
                    return true;
                }
            } else {
                if (localLeft <= 18.0 && localFront <= 14.0 && dy >= -24.0 && dy <= 25.0) {
                    return true;
                }
            }
        }
        return false;
    }

    private static void tickServerCore(ServerLevel sl, TrackedEntry entry) {
        MBDMultiblockMachine mb = entry.machine;
        ResourceLocation kindId = mb.getDefinition().id();
        long now = sl.getGameTime();
        boolean formed = mb.isFormed();
        boolean active;
        boolean snapshotChanged = false;

        if (ID_NAIDOU.equals(kindId)) {
            active = formed;
            if (entry.naidouPauseTicks < 0) {
                CompoundTag custom = mb.getCustomData();
                entry.naidouPauseTicks = custom != null
                    ? Math.max(0, Math.min(AuthorityPortEngine.LEARNING_COMPLETE_PAUSE_TICKS,
                        custom.getInt(NBT_NAIDOU_PAUSE_TICKS)))
                    : 0;
            }
            if (entry.naidouCatalystPauseSig == null) {
                entry.naidouCatalystPauseSig = AuthorityPortEngine.readPersistedPauseSig(
                    mb.getCustomData(), NBT_NAIDOU_CATALYST_PAUSE_SIG
                );
            }
            if (entry.naidouPendingRefunds == null) {
                entry.naidouPendingRefunds = readNaidouPendingRefunds(sl, mb.getCustomData());
            }
            if (active && ModList.get().isLoaded("simcreative")) {
                ItemSlotCapabilityTrait inTrait = getItemTrait(mb, "port_inputs");
                ItemSlotCapabilityTrait catTrait = getItemTrait(mb, "port_catalyst");
                ItemSlotCapabilityTrait unitTrait = getItemTrait(mb, "port_units");
                if (inTrait != null && inTrait.storage != null && unitTrait != null && unitTrait.storage != null) {
                    IItemHandlerModifiable catHandler = (catTrait != null && catTrait.storage != null)
                        ? catTrait.storage
                        : AuthorityPortEngine.UNAVAILABLE_HANDLER;
                    AuthorityPortEngine.TickResult res = AuthorityPortEngine.serverTick(
                        sl,
                        mb.getPos(),
                        inTrait.storage,
                        catHandler,
                        unitTrait.storage,
                        entry.naidouPauseTicks,
                        entry.naidouCatalystPauseSig,
                        entry.naidouPendingRefunds,
                        (nextPause, nextSig, nextRefunds) -> {
                            entry.naidouPauseTicks = nextPause;
                            entry.naidouCatalystPauseSig = nextSig;
                            entry.naidouPendingRefunds = nextRefunds;
                            writeNaidouState(sl, mb, nextPause, nextSig, nextRefunds);
                        },
                        mb::markDirty
                    );
                    entry.naidouPauseTicks = res.activationPauseTicks();
                    entry.naidouCatalystPauseSig = res.catalystPauseSig();
                    entry.naidouCatalystAbnormal = res.catalystAbnormal();
                    entry.naidouPendingRefunds = res.pendingRefunds();
                }
            } else {
                entry.naidouCatalystAbnormal = false;
            }
        } else {
            if (!entry.powerStateLoaded) {
                CompoundTag custom = mb.getCustomData();
                entry.powerLatched = custom != null && custom.getBoolean(NBT_POWER_LATCHED);
                entry.powerStateLoaded = true;
            }

            if (entry.lastBookwyrmScan == Long.MIN_VALUE || now - entry.lastBookwyrmScan >= 10L) {
                entry.bookwyrms = countNearbyBookwyrms(sl, mb.getPos());
                entry.lastBookwyrmScan = now;
            }

            SourceStorageCapabilityTrait srcTrait = getSourceTrait(mb);
            FluidTankCapabilityTrait manaTrait = getManaTrait(mb);
            PNCPressureAirHandlerTrait airTrait = getAirTrait(mb);
            ForgeEnergyCapabilityTrait energyTrait = getEnergyTrait(mb);

            int src = srcTrait != null ? srcTrait.storage.getSource() : 0;
            int mana = readManaAmount(manaTrait);
            float pressure = airTrait != null && airTrait.getHandler() != null ? airTrait.getHandler().getPressure() : 0.0f;
            long storedFe = readEnergyStored(energyTrait);
            List<ItemStack> currentUnits = copyItemStacks(readUnitStacks(mb));
            Set<UUID> currentBound = Set.copyOf(readBoundPlayers(mb));
            long demand = computeDemandFePerTick(mb, currentUnits);
            entry.demandFePerTick = demand;

            boolean arcaneReady = formed
                && src >= 1
                && mana >= 1
                && pressure > REQUIRED_PRESSURE
                && entry.bookwyrms >= REQUIRED_BOOKWYRMS;

            boolean prevLatched = entry.powerLatched;
            boolean nextLatched = prevLatched;
            boolean lowPower = false;
            boolean powerCharging = false;

            if (!arcaneReady) {
                active = false;
                nextLatched = false;
            } else if (demand <= 0L) {
                active = true;
                nextLatched = false;
                srcTrait.storage.extractSource(1, false);
                drainMana(manaTrait, 1);
                airTrait.getHandler().addAir(-1);
            } else {
                long startupNeed = demand * STARTUP_BUFFER_TICKS;
                long lowWarnNeed = demand * LOW_POWER_WARN_TICKS;
                long extractableFe = simulateExtractEnergy(energyTrait, demand);
                boolean bufferReady = prevLatched
                    ? (storedFe >= demand && extractableFe >= demand)
                    : (storedFe >= startupNeed && extractableFe >= demand);

                if (bufferReady) {
                    long actuallyDrained = drainEnergyActual(energyTrait, demand);
                    if (actuallyDrained >= demand) {
                        nextLatched = true;
                        active = true;
                        srcTrait.storage.extractSource(1, false);
                        drainMana(manaTrait, 1);
                        airTrait.getHandler().addAir(-1);
                        long remainingAfter = Math.max(0L, storedFe - actuallyDrained);
                        lowPower = remainingAfter < lowWarnNeed;
                    } else {
                        active = false;
                        nextLatched = false;
                        powerCharging = true;
                    }
                } else {
                    active = false;
                    nextLatched = false;
                    powerCharging = true;
                }
            }

            List<ItemStack> prevPaidUnits = entry.paidUnits;
            Set<UUID> prevPaidBound = entry.paidBoundPlayers;
            List<ItemStack> nextPaidUnits = active ? currentUnits : List.of();
            Set<UUID> nextPaidBound = active ? currentBound : Set.of();

            entry.paidUnits = nextPaidUnits;
            entry.paidBoundPlayers = nextPaidBound;
            entry.powerLatched = nextLatched;
            entry.lowPower = lowPower;
            entry.powerCharging = powerCharging;
            if (nextLatched != prevLatched) {
                writePowerLatched(mb, nextLatched);
            }

            snapshotChanged = !sameUnitSnapshots(prevPaidUnits, nextPaidUnits)
                || !prevPaidBound.equals(nextPaidBound);
        }

        boolean prevOnline = entry.online;
        entry.online = active;
        if ((prevOnline != active || snapshotChanged) && !ID_NAIDOU.equals(kindId) && ModList.get().isLoaded("simcreative")) {
            AuthorityService.refreshOnline(sl.getServer());
        }
        String targetState = active ? "working" : (formed ? "formed" : "base");
        String currentState = mb.getMachineState() != null ? mb.getMachineState().name() : "";
        if (!targetState.equals(currentState)) {
            mb.setMachineState(targetState);
        }

        // Maintain invisible level-15 belly lighting strictly while active; clean thoroughly otherwise
        if (active) {
            entry.didStartupCleanup = true;
            if (!entry.lightsActive || entry.lastLightRefresh == Long.MIN_VALUE
                || now - entry.lastLightRefresh >= LIGHT_REFRESH_INTERVAL) {
                refreshBellyLights(sl, entry);
                entry.lightsActive = true;
                entry.lastLightRefresh = now;
            }
        } else {
            if (entry.lightsActive || !entry.placedLights.isEmpty()) {
                clearPlacedLights(sl, entry);
                entry.didStartupCleanup = true;
            } else if (!entry.didStartupCleanup) {
                sweepCavityLights(sl, mb.getPos(), resolveFront(mb), kindId);
                entry.didStartupCleanup = true;
            }
        }
    }

    private static List<AuthorityPortEngine.RefundEntry> readNaidouPendingRefunds(ServerLevel sl, @Nullable CompoundTag custom) {
        List<AuthorityPortEngine.RefundEntry> out = new ArrayList<>();
        if (custom == null || !custom.contains(NBT_NAIDOU_PENDING_REFUNDS)) return out;
        if (!custom.contains(NBT_NAIDOU_PENDING_REFUNDS, Tag.TAG_LIST)) {
            CurvyMagicMod.LOGGER.error(
                "[Naidou] Persisted {} has invalid NBT type {}; preserving fail-closed blocker entry",
                NBT_NAIDOU_PENDING_REFUNDS, custom.getTagType(NBT_NAIDOU_PENDING_REFUNDS)
            );
            CompoundTag rawWrap = new CompoundTag();
            rawWrap.putString("cmnh_corrupt_reason", "non_list_root");
            Tag raw = custom.get(NBT_NAIDOU_PENDING_REFUNDS);
            if (raw != null) rawWrap.put("raw", raw.copy());
            out.add(AuthorityPortEngine.RefundEntry.ofCorrupted(rawWrap));
            return out;
        }
        ListTag list = custom.getList(NBT_NAIDOU_PENDING_REFUNDS, Tag.TAG_COMPOUND);
        if (list.isEmpty()) {
            // Check whether raw list actually held non-compound elements
            Tag rawList = custom.get(NBT_NAIDOU_PENDING_REFUNDS);
            if (rawList instanceof ListTag anyList && !anyList.isEmpty()) {
                CurvyMagicMod.LOGGER.error(
                    "[Naidou] Persisted {} list has {} non-compound entries; preserving fail-closed blocker",
                    NBT_NAIDOU_PENDING_REFUNDS, anyList.size()
                );
                CompoundTag rawWrap = new CompoundTag();
                rawWrap.putString("cmnh_corrupt_reason", "non_compound_elements");
                rawWrap.put("raw", anyList.copy());
                out.add(AuthorityPortEngine.RefundEntry.ofCorrupted(rawWrap));
            }
            return out;
        }
        for (int i = 0; i < list.size(); i++) {
            CompoundTag ct = list.getCompound(i);
            out.add(AuthorityPortEngine.decodeRefundEntry(sl.registryAccess(), ct));
        }
        return out;
    }

    private static void writeNaidouState(
        ServerLevel sl,
        MBDMultiblockMachine mb,
        int pauseTicks,
        String catalystPauseSig,
        List<AuthorityPortEngine.RefundEntry> pendingRefunds
    ) {
        CompoundTag custom = mb.getCustomData();
        CompoundTag copy = custom != null ? custom.copy() : new CompoundTag();
        if (pauseTicks <= 0) {
            copy.remove(NBT_NAIDOU_PAUSE_TICKS);
        } else {
            copy.putInt(NBT_NAIDOU_PAUSE_TICKS, pauseTicks);
        }
        if (catalystPauseSig == null || catalystPauseSig.isEmpty()) {
            copy.remove(NBT_NAIDOU_CATALYST_PAUSE_SIG);
        } else {
            copy.putString(NBT_NAIDOU_CATALYST_PAUSE_SIG, catalystPauseSig);
        }
        if (pendingRefunds == null || pendingRefunds.isEmpty()) {
            copy.remove(NBT_NAIDOU_PENDING_REFUNDS);
        } else {
            ListTag list = new ListTag();
            for (AuthorityPortEngine.RefundEntry entry : pendingRefunds) {
                CompoundTag encoded = AuthorityPortEngine.encodeRefundEntry(sl.registryAccess(), entry);
                if (encoded != null) {
                    list.add(encoded);
                }
            }
            if (list.isEmpty()) {
                copy.remove(NBT_NAIDOU_PENDING_REFUNDS);
            } else {
                copy.put(NBT_NAIDOU_PENDING_REFUNDS, list);
            }
        }
        mb.setCustomData(copy);
        mb.markDirty();
    }

    private static void writePowerLatched(MBDMultiblockMachine mb, boolean latched) {
        CompoundTag custom = mb.getCustomData();
        CompoundTag copy = custom != null ? custom.copy() : new CompoundTag();
        if (latched) {
            copy.putBoolean(NBT_POWER_LATCHED, true);
        } else {
            copy.remove(NBT_POWER_LATCHED);
        }
        mb.setCustomData(copy);
        mb.markDirty();
    }

    /**
     * Computes live FE/t demand for a Nailong controller per 2222 Section 05:
     * <ul>
     *   <li>Chubby: Creative Unit overrides whole controller at 40M FE/t; otherwise sum of active
     *       Resource Units I-V (250k/500k/1M/2M/4M FE/t each) that hold at least 1 valid activated item.</li>
     *   <li>Muscular: 1M FE/t per distinct valid written ability across its 9 slots (max 9M FE/t).</li>
     *   <li>Naidou: always 0 FE/t.</li>
     * </ul>
     */
    public static long computeDemandFePerTick(@Nullable MBDMachine machine) {
        if (machine == null || isNaidou(machine) || !ModList.get().isLoaded("simcreative")) {
            return 0L;
        }
        return computeDemandFePerTick(machine, readUnitStacks(machine));
    }

    private static long computeDemandFePerTick(@Nullable MBDMachine machine, List<ItemStack> units) {
        if (machine == null || isNaidou(machine) || units.isEmpty() || !ModList.get().isLoaded("simcreative")) {
            return 0L;
        }

        if (isChubby(machine)) {
            long total = 0L;
            for (ItemStack unit : units) {
                if (unit == null || unit.isEmpty()) continue;
                if (unit.getItem() instanceof ModItems.CreativeUnitItem) {
                    return CREATIVE_UNIT_FE_PER_TICK;
                }
                if (unit.getItem() instanceof ModItems.GeneralDiskItem disk) {
                    if (hasAtLeastOneActivatedItem(unit, disk.tier(), disk.capacity())) {
                        int idx = Math.max(0, Math.min(RESOURCE_DISK_FE_PER_TICK.length - 1, disk.tier() - 1));
                        total += RESOURCE_DISK_FE_PER_TICK[idx];
                    }
                }
            }
            return total;
        }

        if (isMuscular(machine)) {
            Set<String> activeAbilities = new HashSet<>();
            for (ItemStack unit : units) {
                if (unit == null || unit.isEmpty()) continue;
                if (unit.getItem() instanceof ModItems.AbilityUnitItem) {
                    for (String ability : DiskData.entries(unit)) {
                        if (DiskData.ABILITY_IDS.contains(ability)) {
                            activeAbilities.add(ability);
                            break;
                        }
                    }
                }
            }
            return activeAbilities.size() * ABILITY_FE_PER_TICK;
        }

        return 0L;
    }

    private static boolean hasAtLeastOneActivatedItem(ItemStack unit, int tier, int capacity) {
        int processed = 0;
        for (String sample : DiskData.entries(unit)) {
            if (processed++ >= capacity) break;
            ItemStack bare = AuthorityService.stackForId(sample);
            if (!bare.isEmpty() && UnitTierConfig.isAllowedOnGeneralDisk(bare, tier)) {
                return true;
            }
        }
        return false;
    }

    /**
     * Non-cancelable MBD2 machine removal hook: atomically settles persisted Naidou pending refunds
     * exactly once by clearing NBT + memory + markDirty BEFORE popping valid items into the world.
     */
    private static void onMachineRemoved(MachineRemovedEvent event) {
        if (!(event.machine instanceof MBDMultiblockMachine mb) || !isNaidou(mb)) return;
        if (!(mb.getLevel() instanceof ServerLevel sl)) return;
        BlockPos pos = mb.getPos().immutable();
        GlobalPos key = GlobalPos.of(sl.dimension(), pos);
        TrackedEntry tracked = SERVER_TRACKED.get(key);

        List<AuthorityPortEngine.RefundEntry> toSettle = readNaidouPendingRefunds(sl, mb.getCustomData());
        if (toSettle.isEmpty() && tracked != null && tracked.machine == mb
                && tracked.naidouPendingRefunds != null && !tracked.naidouPendingRefunds.isEmpty()) {
            toSettle = new ArrayList<>(tracked.naidouPendingRefunds);
        }
        if (toSettle.isEmpty()) return;

        // Clear persisted NBT and in-memory queue FIRST so refunds can NEVER be settled twice
        CompoundTag custom = mb.getCustomData();
        CompoundTag copy = custom != null ? custom.copy() : new CompoundTag();
        copy.remove(NBT_NAIDOU_PENDING_REFUNDS);
        mb.setCustomData(copy);
        mb.markDirty();
        if (tracked != null && tracked.machine == mb) {
            tracked.naidouPendingRefunds = List.of();
        }

        for (AuthorityPortEngine.RefundEntry entry : toSettle) {
            if (entry == null) continue;
            if (entry.isCorrupted()) {
                CurvyMagicMod.LOGGER.error(
                    "[Naidou] Dropping unrecoverable corrupted refund placeholder on confirmed removal at {}: {}",
                    pos, entry.rawCorruptTag()
                );
            } else if (entry.isUnverified()) {
                CurvyMagicMod.LOGGER.warn(
                    "[Naidou] Refusing to auto-drop unverified audit-hold refund entry on confirmed removal at {} (manual admin review required to prevent duplication): {}",
                    pos, entry.stack()
                );
            } else if (entry.stack() != null && !entry.stack().isEmpty()) {
                Block.popResource(sl, pos, entry.stack().copy());
            }
        }
    }

    private static void onBlockBreak(BlockEvent.BreakEvent event) {
        if (event.isCanceled()) return;
        if (!(event.getLevel() instanceof ServerLevel sl)) return;
        BlockState state = event.getState();
        ResourceLocation id = BuiltInRegistries.BLOCK.getKey(state.getBlock());
        if (!isNailongControllerId(id)) return;

        BlockPos pos = event.getPos().immutable();
        GlobalPos key = GlobalPos.of(sl.dimension(), pos);
        TrackedEntry removed = SERVER_TRACKED.remove(key);

        Direction front = Direction.NORTH;
        if (removed != null && removed.machine != null) {
            front = resolveFront(removed.machine);
            clearPlacedLights(sl, removed);
        } else {
            BlockEntity be = sl.getBlockEntity(pos);
            if (be != null) {
                var opt = IMachine.ofMachine(be);
                if (opt.isPresent() && opt.get() instanceof MBDMachine mb) {
                    front = resolveFront(mb);
                }
            }
            if (front == Direction.NORTH && state.hasProperty(BlockStateProperties.HORIZONTAL_FACING)) {
                Direction d = state.getValue(BlockStateProperties.HORIZONTAL_FACING);
                if (d.getAxis().isHorizontal()) front = d;
            } else if (front == Direction.NORTH && state.hasProperty(BlockStateProperties.FACING)) {
                Direction d = state.getValue(BlockStateProperties.FACING);
                if (d.getAxis().isHorizontal()) front = d;
            }
        }
        sweepCavityLights(sl, pos, front, id);
    }

    private static void onServerTickPost(ServerTickEvent.Post event) {
        if ((serverTickCounter++ % SERVER_PRUNE_INTERVAL) != 0) return;
        if (SERVER_TRACKED.isEmpty()) return;

        var it = SERVER_TRACKED.entrySet().iterator();
        while (it.hasNext()) {
            var e = it.next();
            TrackedEntry entry = e.getValue();
            MBDMultiblockMachine mb = entry.machine;
            if (mb == null || mb.isInValid()) {
                if (mb != null && mb.getLevel() instanceof ServerLevel sl) {
                    clearPlacedLights(sl, entry);
                    sweepCavityLights(sl, mb.getPos(), resolveFront(mb), mb.getDefinition().id());
                } else {
                    entry.placedLights.clear();
                    entry.lightsActive = false;
                }
                it.remove();
            }
        }
    }

    private static Direction resolveFront(@Nullable MBDMachine mb) {
        if (mb != null) {
            Direction d = mb.getFrontFacing().orElse(Direction.NORTH);
            if (d.getAxis().isHorizontal()) return d;
        }
        return Direction.NORTH;
    }

    private static boolean isNonWaterloggedLight(BlockState state) {
        return state.is(Blocks.LIGHT) && !state.getValue(LightBlock.WATERLOGGED);
    }

    private static boolean isBellyPassable(BlockState state) {
        return state.isAir() || isNonWaterloggedLight(state);
    }

    public static int[] cavityLocalBounds(@Nullable ResourceLocation kindId) {
        // [minLeft, maxLeft, minDy, maxDy, minFront, maxFront]
        if (ID_CHUBBY.equals(kindId)) {
            return new int[]{-15, 16, -11, 30, -11, 15};
        }
        if (ID_NAIDOU.equals(kindId)) {
            return new int[]{-14, 14, -5, 16, -12, 11};
        }
        return new int[]{-16, 17, -24, 24, -10, 9};
    }

    public static int[][] tethersForKind(@Nullable ResourceLocation kindId) {
        if (ID_CHUBBY.equals(kindId)) return CHUBBY_TETHERS;
        if (ID_NAIDOU.equals(kindId)) return NAIDOU_TETHERS;
        return MUSCULAR_TETHERS;
    }

    private static int highestSolidYInColumn(
        ServerLevel sl,
        int wx,
        int wz,
        int minY,
        int maxY,
        Map<Long, Integer> cache
    ) {
        long colKey = (((long) wx) << 32) | (wz & 0xFFFFFFFFL);
        Integer cached = cache.get(colKey);
        if (cached != null) return cached;

        int topSolid = Integer.MIN_VALUE;
        BlockPos.MutableBlockPos cursor = new BlockPos.MutableBlockPos();
        int clampedMax = Math.min(sl.getMaxBuildHeight() - 1, maxY);
        int clampedMin = Math.max(sl.getMinBuildHeight(), minY);
        for (int y = clampedMax; y >= clampedMin; y--) {
            cursor.set(wx, y, wz);
            if (!sl.isLoaded(cursor)) continue;
            BlockState st = sl.getBlockState(cursor);
            if (!st.isAir() && !st.is(Blocks.LIGHT)) {
                topSolid = y;
                break;
            }
        }
        cache.put(colKey, topSolid);
        return topSolid;
    }

    private static Set<BlockPos> collectBellyInterior(
        ServerLevel sl,
        BlockPos ctrlPos,
        Direction front,
        @Nullable ResourceLocation kindId
    ) {
        Direction left = front.getCounterClockWise();
        int[] b = cavityLocalBounds(kindId);
        int minL = b[0], maxL = b[1];
        int minDy = b[2], maxDy = b[3];
        int minF = b[4], maxF = b[5];

        int cx = ctrlPos.getX();
        int cy = ctrlPos.getY();
        int cz = ctrlPos.getZ();
        int maxRoofY = cy + maxDy;
        int minScanY = cy + minDy;

        Map<Long, Integer> roofCache = new HashMap<>();
        Set<BlockPos> cavity = new HashSet<>();
        Deque<BlockPos> queue = new ArrayDeque<>();

        // Seed from the 6 direct cardinal neighbors of ctrlPos first
        for (Direction dir : Direction.values()) {
            BlockPos n = ctrlPos.relative(dir);
            if (tryEnqueueCavityPos(sl, n, cx, cy, cz, left, front, minL, maxL, minDy, maxDy, minF, maxF, minScanY, maxRoofY, roofCache, cavity, queue)) {
                // enqueued
            }
        }
        // Fallback if all 6 immediate faces around ctrlPos are occupied by pipes/relays: seed from ±2 shell
        if (queue.isEmpty()) {
            for (int dy = -2; dy <= 2; dy++) {
                for (int dz = -2; dz <= 2; dz++) {
                    for (int dx = -2; dx <= 2; dx++) {
                        if (dx == 0 && dy == 0 && dz == 0) continue;
                        BlockPos n = ctrlPos.offset(dx, dy, dz);
                        tryEnqueueCavityPos(sl, n, cx, cy, cz, left, front, minL, maxL, minDy, maxDy, minF, maxF, minScanY, maxRoofY, roofCache, cavity, queue);
                    }
                }
            }
        }

        while (!queue.isEmpty()) {
            BlockPos cur = queue.poll();
            for (Direction dir : Direction.values()) {
                BlockPos next = cur.relative(dir);
                tryEnqueueCavityPos(sl, next, cx, cy, cz, left, front, minL, maxL, minDy, maxDy, minF, maxF, minScanY, maxRoofY, roofCache, cavity, queue);
            }
        }
        return cavity;
    }

    private static boolean tryEnqueueCavityPos(
        ServerLevel sl,
        BlockPos pos,
        int cx, int cy, int cz,
        Direction left, Direction front,
        int minL, int maxL, int minDy, int maxDy, int minF, int maxF,
        int minScanY, int maxRoofY,
        Map<Long, Integer> roofCache,
        Set<BlockPos> cavity,
        Deque<BlockPos> queue
    ) {
        if (cavity.contains(pos)) return false;
        int rx = pos.getX() - cx;
        int ry = pos.getY() - cy;
        int rz = pos.getZ() - cz;
        if (ry < minDy || ry > maxDy) return false;
        int localL = rx * left.getStepX() + rz * left.getStepZ();
        if (localL < minL || localL > maxL) return false;
        int localF = rx * front.getStepX() + rz * front.getStepZ();
        if (localF < minF || localF > maxF) return false;
        if (pos.getY() < sl.getMinBuildHeight() || pos.getY() >= sl.getMaxBuildHeight()) return false;
        if (!sl.isLoaded(pos)) return false;

        BlockState st = sl.getBlockState(pos);
        if (!isBellyPassable(st)) return false;

        // Require a solid shell roof overhead inside the Nailong height bounds so BFS never leaks outside
        int roofY = highestSolidYInColumn(sl, pos.getX(), pos.getZ(), minScanY, maxRoofY, roofCache);
        if (roofY <= pos.getY()) return false;

        BlockPos imm = pos.immutable();
        cavity.add(imm);
        queue.add(imm);
        return true;
    }

    private static void propagateVirtualLight(
        BlockPos sourcePos,
        int startLevel,
        Set<BlockPos> cavity,
        Map<BlockPos, Integer> virtualLight
    ) {
        Deque<BlockPos> q = new ArrayDeque<>();
        Deque<Integer> lvlQ = new ArrayDeque<>();

        if (cavity.contains(sourcePos)) {
            int prev = virtualLight.getOrDefault(sourcePos, 0);
            if (startLevel > prev) {
                virtualLight.put(sourcePos, startLevel);
                q.add(sourcePos);
                lvlQ.add(startLevel);
            }
        } else {
            // Source block itself (e.g. ctrlPos) is outside cavity; seed its 6 cavity neighbors at startLevel - 1
            int nextLvl = startLevel - 1;
            if (nextLvl <= 0) return;
            for (Direction dir : Direction.values()) {
                BlockPos n = sourcePos.relative(dir);
                if (!cavity.contains(n)) continue;
                int prev = virtualLight.getOrDefault(n, 0);
                if (nextLvl > prev) {
                    virtualLight.put(n, nextLvl);
                    q.add(n);
                    lvlQ.add(nextLvl);
                }
            }
        }

        while (!q.isEmpty()) {
            BlockPos cur = q.poll();
            int curLvl = lvlQ.poll();
            int nextLvl = curLvl - 1;
            if (nextLvl < LIGHT_MIN_TARGET) continue;
            for (Direction dir : Direction.values()) {
                BlockPos n = cur.relative(dir);
                if (!cavity.contains(n)) continue;
                int prev = virtualLight.getOrDefault(n, 0);
                if (nextLvl > prev) {
                    virtualLight.put(n, nextLvl);
                    q.add(n);
                    lvlQ.add(nextLvl);
                }
            }
        }
    }

    private static void refreshBellyLights(ServerLevel sl, TrackedEntry entry) {
        MBDMultiblockMachine mb = entry.machine;
        BlockPos ctrlPos = mb.getPos();
        Direction front = resolveFront(mb);
        ResourceLocation kindId = mb.getDefinition().id();

        Set<BlockPos> cavity = collectBellyInterior(sl, ctrlPos, front, kindId);
        if (cavity.isEmpty()) return;

        // Prune tracked light positions that were replaced by player blocks or left cavity
        entry.placedLights.removeIf(p -> !sl.isLoaded(p) || !isNonWaterloggedLight(sl.getBlockState(p)));

        Map<BlockPos, Integer> virtualLight = new HashMap<>(cavity.size() * 2);
        // 1. Seed virtual light from the level-15 controller core itself
        propagateVirtualLight(ctrlPos, 15, cavity, virtualLight);

        // 2. Seed virtual light from any existing non-waterlogged LightBlocks inside the cavity
        List<BlockPos> candidates = new ArrayList<>(cavity.size());
        for (BlockPos pos : cavity) {
            BlockState st = sl.getBlockState(pos);
            if (isNonWaterloggedLight(st)) {
                entry.placedLights.add(pos);
                propagateVirtualLight(pos, 15, cavity, virtualLight);
            } else if (st.isAir()) {
                int manhattanCtrl = Math.abs(pos.getX() - ctrlPos.getX())
                    + Math.abs(pos.getY() - ctrlPos.getY())
                    + Math.abs(pos.getZ() - ctrlPos.getZ());
                if (manhattanCtrl > 1) {
                    candidates.add(pos);
                }
            }
        }

        // 3. Sort candidates by openness (6-neighbor air/cavity count descending, preferring open interior spaces)
        Map<BlockPos, Integer> openness = new HashMap<>(candidates.size() * 2);
        for (BlockPos pos : candidates) {
            int open = 0;
            for (Direction dir : Direction.values()) {
                if (cavity.contains(pos.relative(dir))) open++;
            }
            // Slight bonus for being above floor (cavity below) and away from walls
            if (cavity.contains(pos.below())) open += 2;
            openness.put(pos, open);
        }
        candidates.sort(Comparator.comparingInt((BlockPos p) -> openness.getOrDefault(p, 0)).reversed());

        // 4. Greedily place invisible LightBlock[level=15] until all reachable cavity air has virtual light >= 12
        BlockState light15 = Blocks.LIGHT.defaultBlockState().setValue(LightBlock.LEVEL, 15);
        for (BlockPos pos : candidates) {
            if (virtualLight.getOrDefault(pos, 0) >= LIGHT_MIN_TARGET) continue;
            if (!sl.isLoaded(pos) || !sl.getBlockState(pos).isAir()) continue;
            if (sl.setBlock(pos, light15, Block.UPDATE_CLIENTS)) {
                entry.placedLights.add(pos);
                propagateVirtualLight(pos, 15, cavity, virtualLight);
            }
        }
    }

    private static void clearPlacedLights(ServerLevel sl, TrackedEntry entry) {
        if (!entry.placedLights.isEmpty()) {
            BlockState air = Blocks.AIR.defaultBlockState();
            for (BlockPos pos : entry.placedLights) {
                if (sl.isLoaded(pos) && isNonWaterloggedLight(sl.getBlockState(pos))) {
                    sl.setBlock(pos, air, Block.UPDATE_CLIENTS);
                }
            }
            entry.placedLights.clear();
        }
        entry.lightsActive = false;
    }

    private static void sweepCavityLights(
        ServerLevel sl,
        BlockPos ctrlPos,
        Direction front,
        @Nullable ResourceLocation kindId
    ) {
        Direction left = front.getCounterClockWise();
        int[] b = cavityLocalBounds(kindId);
        int minL = b[0], maxL = b[1];
        int minDy = b[2], maxDy = b[3];
        int minF = b[4], maxF = b[5];

        int cx = ctrlPos.getX();
        int cy = ctrlPos.getY();
        int cz = ctrlPos.getZ();
        int minScanY = cy + minDy;
        int maxRoofY = cy + maxDy;

        Map<Long, Integer> roofCache = new HashMap<>();
        BlockState air = Blocks.AIR.defaultBlockState();
        BlockPos.MutableBlockPos cursor = new BlockPos.MutableBlockPos();

        for (int lf = minF; lf <= maxF; lf++) {
            for (int ll = minL; ll <= maxL; ll++) {
                int wx = cx + left.getStepX() * ll + front.getStepX() * lf;
                int wz = cz + left.getStepZ() * ll + front.getStepZ() * lf;
                int roofY = highestSolidYInColumn(sl, wx, wz, minScanY, maxRoofY, roofCache);
                if (roofY == Integer.MIN_VALUE) continue;
                int yStart = Math.max(sl.getMinBuildHeight(), minScanY);
                int yEnd = Math.min(sl.getMaxBuildHeight() - 1, Math.min(maxRoofY, roofY - 1));
                for (int wy = yStart; wy <= yEnd; wy++) {
                    cursor.set(wx, wy, wz);
                    if (!sl.isLoaded(cursor)) continue;
                    if (isNonWaterloggedLight(sl.getBlockState(cursor))) {
                        sl.setBlock(cursor, air, Block.UPDATE_CLIENTS);
                    }
                }
            }
        }
    }

    private static List<AuthorityService.ExternalNodeSnapshot> collectAuthorityNodes(MinecraftServer server) {
        List<AuthorityService.ExternalNodeSnapshot> out = new ArrayList<>();
        var it = SERVER_TRACKED.entrySet().iterator();
        while (it.hasNext()) {
            var e = it.next();
            TrackedEntry entry = e.getValue();
            MBDMultiblockMachine mb = entry.machine;
            Level lvl = mb.getLevel();
            if (lvl == null || lvl.isClientSide() || !lvl.isLoaded(mb.getPos()) || mb.isInValid()) {
                it.remove();
                continue;
            }
            if (isNaidou(mb)) {
                continue;
            }
            if (!entry.online) {
                out.add(new AuthorityService.ExternalNodeSnapshot(false, isChubby(mb), Set.of(), List.of()));
                continue;
            }
            // Strictly authorize ONLY units & bindings paid for on the latest tick AND still physically present
            // (prevents mid-tick free-ride swaps into higher-tier disks while still revoking removed cards immediately)
            Set<UUID> liveBound = readBoundPlayers(mb);
            Set<UUID> paidBound = entry.paidBoundPlayers;
            Set<UUID> authorizedBound = new HashSet<>();
            for (UUID u : paidBound) {
                if (liveBound.contains(u)) authorizedBound.add(u);
            }
            List<ItemStack> authorizedUnits = intersectUnits(entry.paidUnits, readUnitStacks(mb));
            out.add(new AuthorityService.ExternalNodeSnapshot(
                true,
                isChubby(mb),
                authorizedBound,
                authorizedUnits
            ));
        }
        return out;
    }

    /** Clean server-side snapshot for Naidou Core UI sync and Jade providers. */
    public static NaidouStatus getNaidouStatus(MBDMachine machine) {
        if (!(machine instanceof MBDMultiblockMachine mb) || !isNaidou(mb)) {
            return NaidouStatus.EMPTY;
        }
        boolean formed = mb.isFormed();
        boolean paused = false;
        boolean catalystPaused = false;
        boolean catalystLockBroken = false;
        boolean catalystAbnormal = false;
        boolean hasPendingRefunds = false;
        Level level = mb.getLevel();
        if (level != null && !level.isClientSide()) {
            GlobalPos key = GlobalPos.of(level.dimension(), mb.getPos().immutable());
            TrackedEntry entry = SERVER_TRACKED.get(key);
            if (entry != null && entry.machine == mb) {
                paused = entry.naidouPauseTicks > 0;
                String sig = entry.naidouCatalystPauseSig;
                catalystPaused = AuthorityPortEngine.isValidV1Signature(sig);
                catalystLockBroken = AuthorityPortEngine.isBrokenPauseLock(sig);
                catalystAbnormal = entry.naidouCatalystAbnormal;
                hasPendingRefunds = entry.naidouPendingRefunds != null && !entry.naidouPendingRefunds.isEmpty();
            } else {
                CompoundTag custom = mb.getCustomData();
                if (custom != null) {
                    paused = custom.getInt(NBT_NAIDOU_PAUSE_TICKS) > 0;
                    String sig = AuthorityPortEngine.readPersistedPauseSig(custom, NBT_NAIDOU_CATALYST_PAUSE_SIG);
                    catalystPaused = AuthorityPortEngine.isValidV1Signature(sig);
                    catalystLockBroken = AuthorityPortEngine.isBrokenPauseLock(sig);
                    hasPendingRefunds = custom.contains(NBT_NAIDOU_PENDING_REFUNDS);
                }
                ItemSlotCapabilityTrait catTrait = getItemTrait(mb, "port_catalyst");
                IItemHandlerModifiable catHandler = (catTrait != null && catTrait.storage != null)
                    ? catTrait.storage
                    : AuthorityPortEngine.UNAVAILABLE_HANDLER;
                catalystAbnormal = AuthorityPortEngine.inspectCatalystState(catHandler)
                    == AuthorityPortEngine.CatalystSlotState.ABNORMAL;
            }
        }
        if (!ModList.get().isLoaded("simcreative")) {
            return new NaidouStatus(formed, paused, catalystPaused, catalystLockBroken, catalystAbnormal, hasPendingRefunds, 0, 0, 0, 0, 0);
        }
        ItemSlotCapabilityTrait unitTrait = getItemTrait(mb, "port_units");
        AuthorityPortEngine.PortSummary sum = AuthorityPortEngine.summarizeUnits(
            unitTrait != null ? unitTrait.storage : null
        );
        return new NaidouStatus(
            formed,
            paused,
            catalystPaused,
            catalystLockBroken,
            catalystAbnormal,
            hasPendingRefunds,
            sum.unitCount(),
            sum.learningItems(),
            sum.readyItems(),
            sum.activeItems(),
            sum.writtenAbilities()
        );
    }

    @Nullable
    private static ItemSlotCapabilityTrait getItemTrait(MBDMachine machine, String name) {
        ITrait t = machine.getTraitByName(name);
        return t instanceof ItemSlotCapabilityTrait it ? it : null;
    }

    /** Clean server-side snapshot for KubeJS UI sync and Jade providers. */
    public static NailongStatus getStatus(MBDMachine machine) {
        if (!(machine instanceof MBDMultiblockMachine mb) || !isNailongMachine(mb) || isNaidou(mb)) {
            return NailongStatus.EMPTY;
        }
        Level level = mb.getLevel();
        boolean formed = mb.isFormed();
        SourceStorageCapabilityTrait srcTrait = getSourceTrait(mb);
        FluidTankCapabilityTrait manaTrait = getManaTrait(mb);
        PNCPressureAirHandlerTrait airTrait = getAirTrait(mb);
        ForgeEnergyCapabilityTrait energyTrait = getEnergyTrait(mb);

        int src = srcTrait != null ? srcTrait.storage.getSource() : 0;
        int maxSrc = srcTrait != null ? Math.max(1, srcTrait.storage.getSourceCapacity()) : 20000;
        int mana = readManaAmount(manaTrait);
        int maxMana = readManaCapacity(manaTrait);
        float pressure = airTrait != null && airTrait.getHandler() != null ? airTrait.getHandler().getPressure() : 0.0f;
        float maxPressure = airTrait != null && airTrait.getHandler() != null
            ? Math.max(REQUIRED_PRESSURE, airTrait.getHandler().maxPressure())
            : 7.0f;
        long energy = readEnergyStored(energyTrait);
        long defaultMaxEnergy = isChubby(mb) ? CHUBBY_ENERGY_CAPACITY : MUSCULAR_ENERGY_CAPACITY;
        long maxEnergy = readEnergyCapacity(energyTrait, defaultMaxEnergy);
        long demand = computeDemandFePerTick(mb);

        int bookwyrms = 0;
        boolean online = false;
        boolean lowPower = false;
        boolean powerCharging = false;
        if (level != null && !level.isClientSide()) {
            GlobalPos key = GlobalPos.of(level.dimension(), mb.getPos().immutable());
            TrackedEntry entry = SERVER_TRACKED.get(key);
            if (entry != null && entry.machine == mb) {
                bookwyrms = entry.bookwyrms;
                online = entry.online;
                demand = entry.demandFePerTick;
                lowPower = entry.lowPower;
                powerCharging = entry.powerCharging;
            } else if (level instanceof ServerLevel sl) {
                bookwyrms = countNearbyBookwyrms(sl, mb.getPos());
                boolean arcaneReady = formed && src >= 1 && mana >= 1 && pressure > REQUIRED_PRESSURE && bookwyrms >= REQUIRED_BOOKWYRMS;
                boolean latched = mb.getCustomData() != null && mb.getCustomData().getBoolean(NBT_POWER_LATCHED);
                if (arcaneReady) {
                    if (demand <= 0L) {
                        online = true;
                    } else if (latched) {
                        online = energy >= demand;
                        lowPower = online && (energy - demand) < (demand * LOW_POWER_WARN_TICKS);
                        powerCharging = !online;
                    } else {
                        online = energy >= (demand * STARTUP_BUFFER_TICKS);
                        powerCharging = !online;
                    }
                }
            }
        } else {
            online = formed && mb.getMachineState() != null && "working".equals(mb.getMachineState().name());
        }

        int unitCount = readUnitStacks(mb).size();
        int boundCount = readBoundPlayers(mb).size();
        return new NailongStatus(
            formed, online, src, maxSrc, mana, maxMana, pressure, maxPressure,
            bookwyrms, unitCount, boundCount, energy, maxEnergy, demand, lowPower, powerCharging
        );
    }

    public static int countNearbyBookwyrms(ServerLevel level, BlockPos center) {
        int count = 0;
        int cx = center.getX();
        int cy = center.getY();
        int cz = center.getZ();

        // 1. Live Ars Nouveau Bookwyrm entities inside Ultra belly cavity & immediate vicinity
        AABB box = new AABB(cx - 15.0, cy - 10.0, cz - 14.0, cx + 16.0, cy + 21.0, cz + 15.0);
        List<Entity> entities = level.getEntities((Entity) null, box, e -> e.isAlive() && JarredMobEvents.isBookwyrm(e));
        count += entities.size();

        // 2. Placed curvy_magic:jarred_bookwyrm & ars_nouveau:mob_jar holding a Bookwyrm
        int y0 = Math.max(level.getMinBuildHeight(), cy - 10);
        int y1 = Math.min(level.getMaxBuildHeight() - 1, cy + 20);
        BlockPos.MutableBlockPos cursor = new BlockPos.MutableBlockPos();
        for (int y = y0; y <= y1; y++) {
            for (int z = cz - 14; z <= cz + 14; z++) {
                for (int x = cx - 15; x <= cx + 15; x++) {
                    cursor.set(x, y, z);
                    if (!level.isLoaded(cursor)) continue;
                    BlockState state = level.getBlockState(cursor);
                    if (state.is(CurvyMagicMod.JARRED_BOOKWYRM_BLOCK.get())) {
                        count++;
                    } else if (state.hasBlockEntity()) {
                        BlockEntity be = level.getBlockEntity(cursor);
                        if (JarredMobEvents.isBookwyrmType(JarredMobEvents.getArsMobJarEntityType(be))) {
                            count++;
                        }
                    }
                }
            }
        }
        return count;
    }

    private static Set<UUID> readBoundPlayers(MBDMachine machine) {
        ITrait t = machine.getTraitByName("bind_slot");
        if (!(t instanceof ItemSlotCapabilityTrait itemTrait) || itemTrait.storage == null) return Set.of();
        Set<UUID> out = new HashSet<>();
        for (int i = 0; i < itemTrait.storage.getSlots(); i++) {
            ItemStack stack = itemTrait.storage.getStackInSlot(i);
            if (!stack.isEmpty() && stack.getItem() instanceof ModItems.BindingCardItem) {
                out.addAll(DiskData.boundUuids(stack));
            }
        }
        return out;
    }

    private static List<ItemStack> readUnitStacks(MBDMachine machine) {
        ITrait t = machine.getTraitByName("unit_slots");
        if (!(t instanceof ItemSlotCapabilityTrait itemTrait) || itemTrait.storage == null) return List.of();
        List<ItemStack> out = new ArrayList<>();
        for (int i = 0; i < itemTrait.storage.getSlots(); i++) {
            ItemStack stack = itemTrait.storage.getStackInSlot(i);
            if (!stack.isEmpty()) {
                out.add(stack);
            }
        }
        return out;
    }

    @Nullable
    private static SourceStorageCapabilityTrait getSourceTrait(MBDMachine machine) {
        ITrait t = machine.getTraitByName("source_in");
        return t instanceof SourceStorageCapabilityTrait st ? st : null;
    }

    @Nullable
    private static FluidTankCapabilityTrait getManaTrait(MBDMachine machine) {
        ITrait t = machine.getTraitByName("mana_in");
        return t instanceof FluidTankCapabilityTrait ft ? ft : null;
    }

    @Nullable
    private static PNCPressureAirHandlerTrait getAirTrait(MBDMachine machine) {
        ITrait t = machine.getTraitByName("air_in");
        return t instanceof PNCPressureAirHandlerTrait at ? at : null;
    }

    @Nullable
    private static ForgeEnergyCapabilityTrait getEnergyTrait(MBDMachine machine) {
        ITrait t = machine.getTraitByName("energy_in");
        return t instanceof ForgeEnergyCapabilityTrait et ? et : null;
    }

    private static long readEnergyStored(@Nullable ForgeEnergyCapabilityTrait trait) {
        if (trait == null || trait.storage == null) return 0L;
        return Math.max(0L, trait.storage.getEnergyStored());
    }

    private static long readEnergyCapacity(@Nullable ForgeEnergyCapabilityTrait trait, long fallback) {
        if (trait == null || trait.storage == null) return Math.max(1L, fallback);
        return Math.max(1L, trait.storage.getMaxEnergyStored());
    }

    private static long simulateExtractEnergy(@Nullable ForgeEnergyCapabilityTrait trait, long amount) {
        if (trait == null || trait.storage == null || amount <= 0L) return 0L;
        int step = (int) Math.min(Integer.MAX_VALUE, amount);
        return Math.max(0L, trait.storage.extractEnergy(step, true));
    }

    private static long drainEnergyActual(@Nullable ForgeEnergyCapabilityTrait trait, long amount) {
        if (trait == null || trait.storage == null || amount <= 0L) return 0L;
        int step = (int) Math.min(Integer.MAX_VALUE, amount);
        int extracted = Math.max(0, trait.storage.extractEnergy(step, false));
        if (extracted > 0) {
            trait.getMachine().markDirty();
        }
        return extracted;
    }

    private static List<ItemStack> copyItemStacks(List<ItemStack> stacks) {
        if (stacks == null || stacks.isEmpty()) return List.of();
        List<ItemStack> copy = new ArrayList<>(stacks.size());
        for (ItemStack s : stacks) {
            if (s != null && !s.isEmpty()) copy.add(s.copy());
        }
        return List.copyOf(copy);
    }

    private static List<ItemStack> intersectUnits(List<ItemStack> paidUnits, List<ItemStack> liveUnits) {
        if (paidUnits == null || paidUnits.isEmpty() || liveUnits == null || liveUnits.isEmpty()) {
            return List.of();
        }
        List<ItemStack> remainingLive = new ArrayList<>(liveUnits.size());
        for (ItemStack s : liveUnits) {
            if (s != null && !s.isEmpty()) remainingLive.add(s);
        }
        List<ItemStack> authorized = new ArrayList<>(paidUnits.size());
        for (ItemStack paid : paidUnits) {
            for (int i = 0; i < remainingLive.size(); i++) {
                if (ItemStack.isSameItemSameComponents(paid, remainingLive.get(i))) {
                    authorized.add(paid);
                    remainingLive.remove(i);
                    break;
                }
            }
        }
        return authorized;
    }

    private static boolean sameUnitSnapshots(List<ItemStack> a, List<ItemStack> b) {
        if (a.size() != b.size()) return false;
        for (int i = 0; i < a.size(); i++) {
            if (!ItemStack.isSameItemSameComponents(a.get(i), b.get(i))) return false;
        }
        return true;
    }

    private static int readManaAmount(@Nullable FluidTankCapabilityTrait trait) {
        if (trait == null || trait.storages == null || trait.storages.length == 0) return 0;
        FluidStack fs = trait.storages[0].getFluid();
        return CurvyMagicMod.isManaFluid(fs) ? Math.max(0, fs.getAmount()) : 0;
    }

    private static int readManaCapacity(@Nullable FluidTankCapabilityTrait trait) {
        if (trait == null || trait.storages == null || trait.storages.length == 0) return 200000;
        return Math.max(1, trait.storages[0].getCapacity());
    }

    private static void drainMana(@Nullable FluidTankCapabilityTrait trait, int amount) {
        if (trait == null || trait.storages == null || trait.storages.length == 0 || amount <= 0) return;
        trait.storages[0].drain(CurvyMagicMod.manaStack(amount), IFluidHandler.FluidAction.EXECUTE);
    }
}
