package com.cmnh.curvymagic.ascension;

import com.cmnh.curvymagic.CurvyMagicMod;
import com.cmnh.curvymagic.ascension.AscensionConstants.EyeRecipe;
import com.cmnh.curvymagic.ascension.AscensionConstants.HatchKind;
import com.cmnh.curvymagic.ascension.AscensionConstants.OrbitSpec;
import com.cmnh.curvymagic.ascension.AscensionConstants.RouteSpec;
import com.cmnh.curvymagic.ascension.AscensionConstants.Stage;
import com.cmnh.curvymagic.ascension.AscensionGeometry.BlockProbe;
import com.cmnh.curvymagic.ascension.AscensionGeometry.BlueprintData;
import com.cmnh.curvymagic.ascension.AscensionGeometry.ExclusivityResult;
import com.cmnh.curvymagic.ascension.AscensionGeometry.LaunchPadPartProbe;
import com.cmnh.curvymagic.ascension.AscensionGeometry.LocalVoxel;
import com.cmnh.curvymagic.ascension.AscensionGeometry.RiftColumnQuad;
import com.cmnh.curvymagic.ascension.AscensionGeometry.StageBlueprint;
import com.cmnh.curvymagic.ascension.AscensionGeometry.StructureCheckResult;
import com.cmnh.curvymagic.ascension.AscensionLedgerData.EyeCommitReason;
import com.cmnh.curvymagic.ascension.AscensionLedgerData.MaintenanceTickCharge;
import com.cmnh.curvymagic.ascension.AscensionLedgerData.PendingEyeClaim;
import com.cmnh.curvymagic.ascension.AscensionLedgerData.StationPhase;
import com.cmnh.curvymagic.ascension.AscensionLedgerData.StationRecord;
import com.cmnh.curvymagic.ascension.AscensionLedgerData.VoyageRecord;
import com.cmnh.curvymagic.ascension.AscensionLedgerData.VoyageState;
import com.cmnh.curvymagic.ascension.AscensionLedgerData.WreckageClaim;
import com.cmnh.curvymagic.ascension.AscensionNetwork.RiftSyncPayload;
import com.cmnh.curvymagic.ascension.AscensionNetwork.StationActionPayload;
import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.lang.reflect.Modifier;
import java.util.ArrayList;
import java.util.Collection;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import java.util.function.BiConsumer;
import java.util.function.IntConsumer;
import java.util.function.IntFunction;
import java.util.function.Predicate;
import java.util.function.Supplier;
import javax.annotation.Nullable;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.particles.DustParticleOptions;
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
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.Container;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.damagesource.DamageType;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.Property;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.energy.IEnergyStorage;
import net.neoforged.neoforge.event.entity.player.PlayerInteractEvent;
import net.neoforged.neoforge.event.level.BlockEvent;
import net.neoforged.neoforge.event.server.ServerStartedEvent;
import net.neoforged.neoforge.event.server.ServerStoppingEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent;
import net.neoforged.neoforge.fluids.FluidStack;
import net.neoforged.neoforge.fluids.capability.IFluidHandler;
import net.neoforged.neoforge.items.IItemHandler;
import org.joml.Vector3f;

/**
 * Overworld runtime service for the Dimensional Ascension Station.
 *
 * <p>Drives two-stage structure validation, dual-controller claim exclusivity, batched 64-bit
 * 3-energy extraction from MBD2 hatches, rift lifecycle transitions, front-altar 8-pedestal
 * clockwise crafting, Jade snapshot queries, and stable hooks for flight orchestration.</p>
 */
public final class AscensionStationService {
    public static final String STATION_BUILD_PREFIX = "build:";
    public static final String PRE_IGNITION_RESERVE_PREFIX = "pre_ignition:";
    public static final String NEOVITAE_ALTAR_ID = "neovitae:ara_vitae";
    public static final String BOTANIA_MANA_FLUID_ID = "botania:mana";
    public static final String MBD_GADGETS_ID = "mbd2:mbd_gadgets";
    public static final ResourceKey<DamageType> RIFT_CONTACT_DAMAGE_KEY = ResourceKey.create(
        Registries.DAMAGE_TYPE,
        ResourceLocation.fromNamespaceAndPath(AscensionConstants.NAMESPACE, "dimensional_rift")
    );
    public static final ResourceKey<DamageType> RIFT_BREACH_DAMAGE_KEY = ResourceKey.create(
        Registries.DAMAGE_TYPE,
        ResourceLocation.fromNamespaceAndPath(AscensionConstants.NAMESPACE, "dimensional_rift_breach")
    );
    private static final double RIFT_HAZARD_SCAN_RADIUS = 28.0;
    private static final double RIFT_TELEPORT_RESET_DIST_SQ = 12.0 * 12.0;
    private static final List<RiftColumnQuad> FULL_READY_RIFT_COLUMNS =
        AscensionGeometry.buildActiveRiftSurfaceColumns(StationPhase.READY, AscensionConstants.OPEN_TICKS, 1.0, 1.0);

    public record MaintenanceTickResult(
        boolean sustained,
        boolean paidThisTick,
        long feDeducted,
        long manaDeducted,
        long sourceDeducted,
        int bufferTicks,
        byte instabilityLevel,
        boolean enteredCollapsing
    ) {}

    /**
     * 0.19.2 P1-2: Unified read-only launch energy readiness snapshot shared by ignition preflight,
     * second-flight eye reload feedback, and Jade status/denominators.
     */
    public record LaunchEnergyReadiness(
        boolean hasUnreservedTrip,
        boolean hasFullBuffer,
        boolean hasMinShieldSource,
        long unreservedTripFe,
        long unreservedTripMana,
        long unreservedTripSource,
        long reqTotalFe,
        long reqTotalMana,
        long reqTotalSource,
        long minShieldSource,
        int effectiveBufferTicks
    ) {
        public boolean isReadyToLaunch() {
            return hasUnreservedTrip && hasFullBuffer && hasMinShieldSource;
        }
    }

    /** 0.19.2 P2-4: Outcome of production per-(player, station) 6-block proximity warning evaluation. */
    public record HazardWarningOutcome(
        boolean emitActionbar,
        boolean playSound,
        boolean inWarningZone
    ) {}

    public enum GadgetInteractionDecision {
        PASS_THROUGH_TO_MBD2,
        BUILD_CREATIVE_OUTER,
        HANDLE_STATION_NORMAL
    }

    public record CreativePlacementOp(
        BlockPos pos,
        String blockId,
        boolean airClear,
        boolean launchPadCenter
    ) {}

    public record CreativeBuildPreflightResult(
        boolean allowed,
        @Nullable BlockPos blockedPos,
        @Nullable String blockedBlockId,
        @Nullable String reasonCode,
        @Nullable String userMessage
    ) {}

    public record OuterHatchAllocation(
        boolean sufficient,
        Map<BlockPos, String> assignments,
        List<String> missingHatchIds
    ) {
        public OuterHatchAllocation {
            assignments = Collections.unmodifiableMap(new LinkedHashMap<>(assignments));
            missingHatchIds = List.copyOf(missingHatchIds);
        }
    }

    public interface CreativePreflightProbe {
        boolean isInWorldBounds(BlockPos pos);
        String getBlockId(BlockPos pos);

        default int minBuildHeight() {
            return Integer.MIN_VALUE;
        }

        default int maxBuildHeight() {
            return Integer.MAX_VALUE;
        }

        default boolean isIndestructible(BlockPos pos) {
            return "minecraft:bedrock".equals(getBlockId(pos));
        }

        default boolean canInteract(BlockPos pos) {
            return true;
        }

        default boolean isAirAndNoFluid(BlockPos pos) {
            String id = getBlockId(pos);
            return id == null
                || "minecraft:air".equals(id)
                || "minecraft:cave_air".equals(id)
                || "minecraft:void_air".equals(id);
        }

        @Nullable
        default int[] getLaunchPadPartOffset(BlockPos pos) {
            return null;
        }

        default boolean isClaimedByOtherStation(BlockPos pos) {
            return false;
        }
    }

    private record PendingCreativeHatchFill(
        Direction facing,
        UUID playerUuid,
        long registeredTick
    ) {}

    @FunctionalInterface
    public interface IntegrityAbortListener {
        void onStationIntegrityLost(ServerLevel overworld, StationRecord station, @Nullable VoyageRecord voyage, long nowTick);
    }

    /** Optional runtime callback registered by AscensionFlightService for immediate voyage abort cleanup. */
    @Nullable
    public static volatile IntegrityAbortListener integrityAbortListener = null;

    /**
     * Optional runtime callback registered by AscensionFlightService so IGNITED_LOCKED window timeout
     * executes the same safe source-world rocket/cargo recovery for RESERVED/IGNITED voyages.
     */
    @Nullable
    public static volatile BiConsumer<ServerLevel, VoyageRecord> stationIgnitionTimeoutHandler = null;

    /**
     * P2: Optional runtime callback registered by AscensionFlightService so cancel/close, break,
     * or structural loss immediately cancels unignited RESERVED preloads for the controller.
     */
    @Nullable
    public static volatile BiConsumer<ServerLevel, BlockPos> stationCancelPreloadsHandler = null;

    /**
     * P0: Callback invoked when a controller is broken or detected missing during heartbeat while
     * an {@link VoyageState#IGNITED} voyage is active, triggering full source-world rocket & cargo recovery.
     */
    @FunctionalInterface
    public interface BrokenIgnitedAbortHandler {
        void onBrokenStationWithIgnitedVoyage(
            @Nullable ServerLevel overworld,
            BlockPos ctrlPos,
            VoyageRecord voyage,
            @Nullable UUID breakerUuid
        );
    }

    @Nullable
    public static volatile BrokenIgnitedAbortHandler stationBrokenIgnitedAbortHandler = null;
    public static final double RIFT_SYNC_RANGE = 192.0;
    private static final int STRUCTURE_AND_ENERGY_INTERVAL = 5;
    private static final int RIFT_SYNC_HEARTBEAT_TICKS = 20;
    private static final double ALTAR_HAND_MAX_DIST_SQR = 100.0;

    private static volatile boolean registered = false;
    private static volatile boolean ledgerBootstrapped = false;

    /** Active Overworld controller positions tracked at runtime. */
    private static final Map<BlockPos, StationRuntime> RUNTIME_STATIONS = new ConcurrentHashMap<>();
    /** Overworld exclusive claim index: hatch block pos long -> owning controller pos. */
    private static final Map<Long, BlockPos> CLAIMED_HATCHES = new ConcurrentHashMap<>();
    /** Overworld exclusive claim index: launchpad block pos long -> owning controller pos. */
    private static final Map<Long, BlockPos> CLAIMED_PADS = new ConcurrentHashMap<>();
    /** Pending creative first-click inner builds awaiting automatic default 3-hatch completion. */
    private static final Map<BlockPos, PendingCreativeHatchFill> PENDING_CREATIVE_INNER_HATCH_FILLS = new ConcurrentHashMap<>();
    /** Per-player previous-tick bounding box & dimension for continuous swept rift-surface contact detection. */
    private static final Map<UUID, AABB> PLAYER_PREV_BOXES = new ConcurrentHashMap<>();
    private static final Map<UUID, String> PLAYER_PREV_DIM = new ConcurrentHashMap<>();
    /** Players currently intersecting a given station's active rift surface (prevents multi-tick re-hits). */
    private static final Map<BlockPos, Set<UUID>> PLAYERS_INSIDE_RIFT = new ConcurrentHashMap<>();
    /** 0.19.3 P2: Independent per-(player, station) defer-warning cooldown table (NOT cleared by per-tick hazard cleanup). */
    private static final Map<String, Long> DEFER_WARN_TICKS = new ConcurrentHashMap<>();
    /** 0.19.2 P2-4: Active (playerUuid@ctrlPosLong) 6-block warning-zone membership and cooldown tables. */
    private static final Set<String> PLAYERS_IN_HAZARD_WARNING_ZONE = ConcurrentHashMap.newKeySet();
    private static final Map<String, Long> HAZARD_ACTIONBAR_WARN_TICKS = new ConcurrentHashMap<>();
    private static final Map<String, Long> HAZARD_SOUND_WARN_TICKS = new ConcurrentHashMap<>();

    // Cached reflective handles for optional third-party mods
    private static volatile boolean launchPadPropResolved = false;
    @Nullable private static volatile Property<?> cachedLaunchPadPartProp = null;

    private static volatile boolean mbdResolved = false;
    @Nullable private static volatile Method mbdOfMachineMethod = null;
    @Nullable private static volatile Method mbdGetTraitByNameMethod = null;

    private static volatile boolean ftbResolved = false;
    @Nullable private static volatile Method ftbApiMethod = null;

    private AscensionStationService() {}

    // -------------------------------------------------------------------------
    // Public Data Transfer Records
    // -------------------------------------------------------------------------
    public record StationJadeInfo(
        boolean formed,
        String stageId,
        String phaseId,
        String statusText,
        String targetName,
        String targetDimension,
        boolean isOrbit,
        boolean isStationBuild,
        int minRocketTier,
        String insertedEyeId,
        double feRatio,
        double manaRatio,
        double sourceRatio,
        long accountFe,
        long requiredFe,
        long accountMana,
        long requiredMana,
        long accountSource,
        long requiredSource,
        boolean crafting,
        String craftingLabel,
        double craftingRatio,
        int remainingWindowTicks,
        float bufferSeconds,
        boolean eyeMissing,
        int instabilityLevel
    ) {
        /** Backward-compatible 23-arg constructor defaulting 11.3 R7 fields. */
        public StationJadeInfo(
            boolean formed,
            String stageId,
            String phaseId,
            String statusText,
            String targetName,
            String targetDimension,
            boolean isOrbit,
            boolean isStationBuild,
            int minRocketTier,
            String insertedEyeId,
            double feRatio,
            double manaRatio,
            double sourceRatio,
            long accountFe,
            long requiredFe,
            long accountMana,
            long requiredMana,
            long accountSource,
            long requiredSource,
            boolean crafting,
            String craftingLabel,
            double craftingRatio,
            int remainingWindowTicks
        ) {
            this(
                formed, stageId, phaseId, statusText, targetName, targetDimension,
                isOrbit, isStationBuild, minRocketTier, insertedEyeId,
                feRatio, manaRatio, sourceRatio,
                accountFe, requiredFe, accountMana, requiredMana, accountSource, requiredSource,
                crafting, craftingLabel, craftingRatio, remainingWindowTicks,
                -1.0f, false, 0
            );
        }

        public static final StationJadeInfo EMPTY = new StationJadeInfo(
            false, Stage.NONE.id(), StationPhase.IDLE.name(), "未成型",
            "", "", false, false, 0, "",
            0.0, 0.0, 0.0,
            0L, 0L, 0L, 0L, 0L, 0L,
            false, "", 0.0, 0,
            -1.0f, false, 0
        );
    }

    public record LaunchpadStationMatch(
        StationRecord station,
        Stage stage,
        BlockPos originPos,
        Direction facing,
        BlockPos launchpadCenterPos
    ) {}

    private enum CenterSourceKind {
        CONTAINER_SLOT0,
        ITEM_ENTITY,
        WORLD_BLOCK,
        PLAYER_HAND
    }

    private static final class ActiveAltarCraft {
        final String recipeId;
        final UUID triggerPlayerUuid;
        @Nullable final UUID teamUuid;
        final CenterSourceKind centerKind;
        @Nullable final UUID centerEntityUuid;

        ActiveAltarCraft(
            String recipeId,
            UUID triggerPlayerUuid,
            @Nullable UUID teamUuid,
            CenterSourceKind centerKind,
            @Nullable UUID centerEntityUuid
        ) {
            this.recipeId = recipeId;
            this.triggerPlayerUuid = triggerPlayerUuid;
            this.teamUuid = teamUuid;
            this.centerKind = centerKind;
            this.centerEntityUuid = centerEntityUuid;
        }
    }

    private static final class StationRuntime {
        Direction facing = Direction.SOUTH;
        @Nullable StructureCheckResult lastStructure;
        @Nullable String exclusivityConflict;
        long lastSyncTick = -1L;
        @Nullable StationPhase lastSyncedPhase;
        int lastSyncedRouteIndex = Integer.MIN_VALUE;
        boolean lastSyncedActive = false;
        boolean lastSyncedHasEye = false;
        byte lastSyncedInstability = -1;
        boolean lastSyncedEyeMissing = false;
        boolean wasUnloaded = false;
        boolean frozenByUnload = false;
        boolean deferredResumeForPlayer = false;
        @Nullable UUID lastOwnerUuid;
        @Nullable ActiveAltarCraft activeCraft;
        boolean holdInEyeLoaded = false;
    }

    private record CenterItemResolution(
        CenterSourceKind kind,
        String itemId,
        String fingerprint,
        @Nullable ItemEntity entity
    ) {}

    // -------------------------------------------------------------------------
    // Registration & Lifecycle
    // -------------------------------------------------------------------------
    public static void registerEvents() {
        if (registered) return;
        registered = true;
        AscensionNetwork.actionHandler = AscensionStationService::handleStationAction;
        NeoForge.EVENT_BUS.addListener(ServerStartedEvent.class, AscensionStationService::onServerStarted);
        NeoForge.EVENT_BUS.addListener(ServerStoppingEvent.class, AscensionStationService::onServerStopping);
        NeoForge.EVENT_BUS.addListener(ServerTickEvent.Post.class, AscensionStationService::onServerTickPost);
        NeoForge.EVENT_BUS.addListener(PlayerInteractEvent.RightClickBlock.class, AscensionStationService::onRightClickBlock);
        NeoForge.EVENT_BUS.addListener(BlockEvent.BreakEvent.class, AscensionStationService::onBlockBreak);
    }

    private static void onServerStarted(ServerStartedEvent event) {
        clearRuntimeCaches();
        bootstrapFromLedger(event.getServer().overworld());
    }

    private static void onServerStopping(ServerStoppingEvent event) {
        clearRuntimeCaches();
    }

    private static void clearRuntimeCaches() {
        RUNTIME_STATIONS.clear();
        CLAIMED_HATCHES.clear();
        CLAIMED_PADS.clear();
        PENDING_CREATIVE_INNER_HATCH_FILLS.clear();
        PLAYER_PREV_BOXES.clear();
        PLAYER_PREV_DIM.clear();
        PLAYERS_INSIDE_RIFT.clear();
        DEFER_WARN_TICKS.clear();
        PLAYERS_IN_HAZARD_WARNING_ZONE.clear();
        HAZARD_ACTIONBAR_WARN_TICKS.clear();
        HAZARD_SOUND_WARN_TICKS.clear();
        ledgerBootstrapped = false;
    }

    /** Clears hazard and defer warning runtime tables (used by server shutdown and offline regression tests). */
    public static void clearHazardWarningRuntimeState() {
        PLAYERS_INSIDE_RIFT.clear();
        PLAYERS_IN_HAZARD_WARNING_ZONE.clear();
        HAZARD_ACTIONBAR_WARN_TICKS.clear();
        HAZARD_SOUND_WARN_TICKS.clear();
        DEFER_WARN_TICKS.clear();
    }

    private static String playerStationKey(UUID playerUuid, BlockPos ctrlPos) {
        return playerUuid.toString() + "@" + ctrlPos.asLong();
    }

    /**
     * 0.19.3 P2: Clears only contact-hazard proximity & inside-rift tracking for {@code ctrlPos}
     * during non-open phases (IDLE/EYE_LOADED/CHARGING) or unload freeze. Strictly preserves
     * {@link #DEFER_WARN_TICKS} so CHARGING pre-open defer warnings respect their 60t cooldown.
     */
    public static void clearStationHazardTracking(@Nullable BlockPos ctrlPos) {
        if (ctrlPos == null) return;
        PLAYERS_INSIDE_RIFT.remove(ctrlPos);
        String suffix = "@" + ctrlPos.asLong();
        PLAYERS_IN_HAZARD_WARNING_ZONE.removeIf(k -> k.endsWith(suffix));
        HAZARD_ACTIONBAR_WARN_TICKS.keySet().removeIf(k -> k.endsWith(suffix));
        HAZARD_SOUND_WARN_TICKS.keySet().removeIf(k -> k.endsWith(suffix));
    }

    /**
     * 0.19.3 P2: Clears station defer-warning cooldown entries strictly on station break/teardown.
     */
    public static void clearStationDeferWarnings(@Nullable BlockPos ctrlPos) {
        if (ctrlPos == null) return;
        String suffix = "@" + ctrlPos.asLong();
        DEFER_WARN_TICKS.keySet().removeIf(k -> k.endsWith(suffix));
    }

    /**
     * 0.19.3 P2: Production per-(player, station) throttle for pre-open / reload defer warnings.
     * Backed by isolated {@link #DEFER_WARN_TICKS} so per-tick {@link #clearStationHazardTracking}
     * during CHARGING never resets the 60-tick cooldown.
     */
    public static boolean shouldEmitDeferWarning(
        @Nullable UUID playerUuid,
        @Nullable BlockPos ctrlPos,
        long nowTick,
        long cooldownTicks
    ) {
        if (playerUuid == null || ctrlPos == null) return false;
        return shouldEmitThrottledWarning(
            DEFER_WARN_TICKS,
            "defer:" + playerStationKey(playerUuid, ctrlPos),
            nowTick,
            Math.max(1L, cooldownTicks)
        );
    }

    private static boolean shouldEmitResumeDeferWarning(
        @Nullable UUID playerUuid,
        @Nullable BlockPos ctrlPos,
        long nowTick,
        long cooldownTicks
    ) {
        if (playerUuid == null || ctrlPos == null) return false;
        return shouldEmitThrottledWarning(
            DEFER_WARN_TICKS,
            "resume_defer:" + playerStationKey(playerUuid, ctrlPos),
            nowTick,
            Math.max(1L, cooldownTicks)
        );
    }

    /**
     * 0.19.2 P2-4: Production per-(player, station) 6-block proximity warning evaluator.
     * Tracks entry/exit independently for each {@code playerUuid@ctrlPos} pair:
     * <ul>
     *   <li>Leaving the 6-block zone clears membership and entry-sound debounce so re-entering immediately plays once.</li>
     *   <li>Staying inside plays the sound once on entry and throttles actionbar text by {@code actionbarCooldownTicks}.</li>
     * </ul>
     */
    public static HazardWarningOutcome evaluateHazardProximityWarning(
        @Nullable UUID playerUuid,
        @Nullable BlockPos ctrlPos,
        boolean inWarningZone,
        long nowTick,
        long actionbarCooldownTicks
    ) {
        if (playerUuid == null || ctrlPos == null) {
            return new HazardWarningOutcome(false, false, false);
        }
        String key = playerStationKey(playerUuid, ctrlPos);
        if (!inWarningZone) {
            PLAYERS_IN_HAZARD_WARNING_ZONE.remove(key);
            HAZARD_SOUND_WARN_TICKS.remove(key);
            return new HazardWarningOutcome(false, false, false);
        }
        boolean emitActionbar = shouldEmitThrottledWarning(
            HAZARD_ACTIONBAR_WARN_TICKS,
            key,
            nowTick,
            Math.max(1L, actionbarCooldownTicks)
        );
        boolean firstEntry = PLAYERS_IN_HAZARD_WARNING_ZONE.add(key);
        boolean playSound = firstEntry
            && shouldEmitThrottledWarning(HAZARD_SOUND_WARN_TICKS, key, nowTick, 40L);
        return new HazardWarningOutcome(emitActionbar, playSound, true);
    }

    /**
     * 0.19.1 P1-2: Overflow-safe warning throttle. Returns {@code true} and records {@code nowTick}
     * when {@code key} has never been emitted, the clock moved backwards, or at least
     * {@code cooldownTicks} have elapsed since the previous emission.
     */
    public static boolean shouldEmitThrottledWarning(
        Map<String, Long> timestamps,
        String key,
        long nowTick,
        long cooldownTicks
    ) {
        if (timestamps == null || key == null) return false;
        Long last = timestamps.get(key);
        if (last == null || nowTick < last || (nowTick - last) >= cooldownTicks) {
            timestamps.put(key, nowTick);
            return true;
        }
        return false;
    }

    /**
     * 0.19.2 P2-3: Floors maintenance buffer ticks to 0.1s precision ({@code 399t -> 19.9f}, {@code 400t -> 20.0f})
     * so UI displays never round an unready 399t buffer up to 20.0s.
     */
    public static float floorBufferSecondsTenth(int bufferTicks) {
        int clamped = Math.max(0, bufferTicks);
        int tenths = (clamped * 10) / 20;
        return tenths / 10.0f;
    }

    /** 0.19.2 P2-3: Formats floored 0.1s maintenance buffer string (e.g. {@code "19.9s"}, {@code "20.0s"}). */
    public static String formatBufferSecondsFloor(int bufferTicks) {
        int clamped = Math.max(0, bufferTicks);
        int tenths = (clamped * 10) / 20;
        return (tenths / 10) + "." + (tenths % 10) + "s";
    }

    /**
     * 0.19.1 P1-3: Pure absolute-clock compensation when resuming an active station after
     * chunk unload or server restart. Shifts {@code phaseStartTick} forward by the frozen gap
     * {@code max(0, nowTick - lastActiveTick - 1)} so elapsed ticks continue smoothly with zero skip.
     */
    public static long computeUnloadFreezeAdjustedStartTick(
        long phaseStartTick,
        long lastActiveTick,
        long nowTick
    ) {
        if (lastActiveTick <= 0L || nowTick <= lastActiveTick + 1L) {
            return phaseStartTick;
        }
        long gap = nowTick - lastActiveTick - 1L;
        return phaseStartTick + gap;
    }

    /**
     * 0.19.2 P1-1: Pure chunk-set derivation strictly from {@link StageBlueprint} origin/size
     * unioned with the 3x3 launchpad, launch-shaft clearance, controller chunk, and claimed hatches.
     * Eliminates hardcoded bounds so asymmetric rotated stages (e.g. NORTH {@code lz=25}) are exact.
     */
    public static Set<Long> computeRequiredChunkKeys(
        BlockPos ctrlPos,
        @Nullable Direction facing,
        Stage requiredStage,
        @Nullable Collection<Long> claimedHatchPositions
    ) {
        if (ctrlPos == null) {
            return Set.of();
        }
        BlueprintData bp = AscensionGeometry.getBlueprint();
        StageBlueprint stageBp = (requiredStage == Stage.OUTER) ? bp.outer() : bp.inner();
        Direction dir = AscensionGeometry.normalizeHorizontal(facing);
        BlockPos origin = AscensionGeometry.originFromController(ctrlPos, dir);

        int minLx = -stageBp.originX();
        int maxLx = stageBp.sizeX() - 1 - stageBp.originX();
        int minLz = -stageBp.originZ();
        int maxLz = stageBp.sizeZ() - 1 - stageBp.originZ();

        int[] cMin = bp.clearanceMin();
        int[] cMax = bp.clearanceMax();
        minLx = Math.min(minLx, Math.min(-1, cMin[0]));
        maxLx = Math.max(maxLx, Math.max(1, cMax[0]));
        minLz = Math.min(minLz, Math.min(-1, cMin[2]));
        maxLz = Math.max(maxLz, Math.max(1, cMax[2]));

        int minWx = Integer.MAX_VALUE;
        int maxWx = Integer.MIN_VALUE;
        int minWz = Integer.MAX_VALUE;
        int maxWz = Integer.MIN_VALUE;
        int[][] corners = {{minLx, minLz}, {maxLx, minLz}, {minLx, maxLz}, {maxLx, maxLz}};
        for (int[] c : corners) {
            BlockPos wp = AscensionGeometry.localToWorld(origin, c[0], 0, c[1], dir);
            minWx = Math.min(minWx, wp.getX());
            maxWx = Math.max(maxWx, wp.getX());
            minWz = Math.min(minWz, wp.getZ());
            maxWz = Math.max(maxWz, wp.getZ());
        }

        Set<Long> keys = new LinkedHashSet<>();
        for (int cx = (minWx >> 4); cx <= (maxWx >> 4); cx++) {
            for (int cz = (minWz >> 4); cz <= (maxWz >> 4); cz++) {
                keys.add(ChunkPos.asLong(cx, cz));
            }
        }
        keys.add(ChunkPos.asLong(ctrlPos.getX() >> 4, ctrlPos.getZ() >> 4));
        if (claimedHatchPositions != null) {
            for (Long hp : claimedHatchPositions) {
                if (hp == null) continue;
                BlockPos p = BlockPos.of(hp);
                keys.add(ChunkPos.asLong(p.getX() >> 4, p.getZ() >> 4));
            }
        }
        return Collections.unmodifiableSet(keys);
    }

    /**
     * 0.19.2 P1-1: Checks that every chunk derived from {@link #computeRequiredChunkKeys} is loaded.
     */
    public static boolean areStructureChunksLoaded(
        ServerLevel overworld,
        BlockPos ctrlPos,
        Direction facing,
        Stage requiredStage
    ) {
        return areStructureChunksLoaded(overworld, ctrlPos, facing, requiredStage, null);
    }

    private static boolean areStructureChunksLoaded(
        ServerLevel overworld,
        BlockPos ctrlPos,
        Direction facing,
        Stage requiredStage,
        @Nullable StationRecord station
    ) {
        if (overworld == null || ctrlPos == null || !overworld.isLoaded(ctrlPos)) {
            return false;
        }
        Set<Long> chunkKeys = computeRequiredChunkKeys(
            ctrlPos,
            facing,
            requiredStage,
            station != null ? station.claimedHatchPositions : null
        );
        int checkY = ctrlPos.getY();
        for (long key : chunkKeys) {
            int cx = ChunkPos.getX(key);
            int cz = ChunkPos.getZ(key);
            if (!overworld.isLoaded(new BlockPos(cx << 4, checkY, cz << 4))) {
                return false;
            }
        }
        if (station != null) {
            for (Long pp : station.claimedPadPositions) {
                if (!overworld.isLoaded(BlockPos.of(pp))) return false;
            }
        }
        return true;
    }

    @SuppressWarnings("unchecked")
    private static void bootstrapFromLedger(ServerLevel overworld) {
        if (overworld == null || ledgerBootstrapped) return;
        ledgerBootstrapped = true;
        AscensionLedgerData ledger = AscensionLedgerData.get(overworld);
        try {
            Field f = AscensionLedgerData.class.getDeclaredField("stationsByPos");
            f.setAccessible(true);
            Object val = f.get(ledger);
            if (val instanceof Map<?, ?> map) {
                for (Object obj : map.values()) {
                    if (obj instanceof StationRecord st && !st.destroyed) {
                        BlockPos pos = st.controllerPos.immutable();
                        RUNTIME_STATIONS.computeIfAbsent(pos, k -> new StationRuntime());
                        for (Long hp : st.claimedHatchPositions) CLAIMED_HATCHES.put(hp, pos);
                        for (Long pp : st.claimedPadPositions) CLAIMED_PADS.put(pp, pos);
                    }
                }
            }
        } catch (Throwable t) {
            CurvyMagicMod.LOGGER.debug("AscensionStationService ledger bootstrap fallback: {}", t.getMessage());
        }
    }

    // -------------------------------------------------------------------------
    // Server Tick Heartbeat (Overworld Only)
    // -------------------------------------------------------------------------
    private static void onServerTickPost(ServerTickEvent.Post event) {
        MinecraftServer server = event.getServer();
        if (server == null) return;
        ServerLevel overworld = server.overworld();
        if (overworld == null) return;
        if (!ledgerBootstrapped) {
            bootstrapFromLedger(overworld);
        }

        long nowTick = overworld.getGameTime();
        AscensionLedgerData ledger = AscensionLedgerData.get(overworld);

        if (!PENDING_CREATIVE_INNER_HATCH_FILLS.isEmpty()) {
            processPendingCreativeInnerHatchFills(server, overworld, ledger, nowTick);
        }
        if (RUNTIME_STATIONS.isEmpty()) {
            updatePlayerPrevBoxesForHazard(overworld, nowTick);
            return;
        }

        boolean periodicCheck = (nowTick % STRUCTURE_AND_ENERGY_INTERVAL) == 0L;

        List<BlockPos> positions = new ArrayList<>(RUNTIME_STATIONS.keySet());
        for (BlockPos ctrlPos : positions) {
            StationRuntime rt = RUNTIME_STATIONS.get(ctrlPos);
            if (rt == null) continue;
            if (!overworld.isLoaded(ctrlPos)) {
                // Chunk unloaded: naturally freeze maintenance, energy draw, and hazard zone
                rt.wasUnloaded = true;
                rt.frozenByUnload = true;
                clearStationHazardTracking(ctrlPos);
                continue;
            }

            BlockState state = overworld.getBlockState(ctrlPos);
            if (!isStationControllerBlock(state)) {
                StationRecord stale = ledger.getStation(ctrlPos);
                if (stale != null && !stale.destroyed) {
                    settleBrokenController(overworld, ledger, stale, rt, rt.lastOwnerUuid, nowTick);
                } else {
                    releaseRuntimeClaims(ctrlPos);
                    clearStationHazardTracking(ctrlPos);
                    clearStationDeferWarnings(ctrlPos);
                    RUNTIME_STATIONS.remove(ctrlPos);
                }
                continue;
            }

            StationRecord station = ledger.getStation(ctrlPos);
            if (station == null || station.destroyed) {
                releaseRuntimeClaims(ctrlPos);
                clearStationHazardTracking(ctrlPos);
                clearStationDeferWarnings(ctrlPos);
                RUNTIME_STATIONS.remove(ctrlPos);
                continue;
            }

            rt.facing = resolveControllerFacing(state);
            RouteSpec curRoute = resolveEffectiveRoute(station);
            if (curRoute == null && station.closingRouteIndex >= 0) {
                curRoute = AscensionConstants.findRouteByIndex(station.closingRouteIndex);
            }
            Stage reqChunkStage = ((rt.lastStructure != null && rt.lastStructure.stage() == Stage.OUTER)
                || (curRoute != null && curRoute.stage() == Stage.OUTER))
                ? Stage.OUTER
                : Stage.INNER;
            boolean activeNoVoyage = isRiftOpenPhase(station.phase)
                && station.phase != StationPhase.IGNITED_LOCKED
                && station.activeVoyageId == null;

            // 0.19.1 P1-3: Partial chunk unload freeze without false structure destruction
            if (activeNoVoyage && !areStructureChunksLoaded(overworld, ctrlPos, rt.facing, reqChunkStage, station)) {
                rt.frozenByUnload = true;
                clearStationHazardTracking(ctrlPos);
                continue;
            }

            boolean justReloaded = rt.wasUnloaded || rt.frozenByUnload;
            if (activeNoVoyage) {
                boolean resumedFromGap = justReloaded
                    || (station.lastActiveTick > 0L && nowTick > station.lastActiveTick + 1L);
                if (resumedFromGap) {
                    long adjusted = computeUnloadFreezeAdjustedStartTick(station.phaseStartTick, station.lastActiveTick, nowTick);
                    if (adjusted != station.phaseStartTick) {
                        station.phaseStartTick = adjusted;
                        ledger.setDirty();
                    }
                } else if (rt.deferredResumeForPlayer && station.lastActiveTick > 0L && nowTick > station.lastActiveTick) {
                    station.phaseStartTick += (nowTick - station.lastActiveTick);
                    ledger.setDirty();
                }

                if (resumedFromGap || rt.deferredResumeForPlayer) {
                    refreshStructureAndClaims(overworld, ledger, station, rt);
                    if (isEffectivelyFormed(rt)) {
                        double resumeElapsed = Math.max(0.0, nowTick - station.phaseStartTick);
                        List<RiftColumnQuad> checkCols = AscensionGeometry.buildActiveRiftSurfaceColumns(
                            station.phase, resumeElapsed, station.closingStartLengthFrac, station.closingStartOpenFrac
                        );
                        if (checkCols.isEmpty()) {
                            checkCols = FULL_READY_RIFT_COLUMNS;
                        }
                        BlockPos origin = AscensionGeometry.originFromController(ctrlPos, rt.facing);
                        List<ServerPlayer> nearby = findSurvivalPlayersNearRift(
                            overworld, origin, rt.facing, checkCols, AscensionConstants.RIFT_WARNING_DISTANCE
                        );
                        if (!nearby.isEmpty()) {
                            rt.deferredResumeForPlayer = true;
                            rt.frozenByUnload = false;
                            rt.wasUnloaded = false;
                            station.lastActiveTick = nowTick;
                            ledger.setDirty();
                            for (ServerPlayer sp : nearby) {
                                if (shouldEmitResumeDeferWarning(sp.getUUID(), ctrlPos, nowTick, 60L)) {
                                    sp.displayClientMessage(Component.literal("§c裂隙即将恢复运行，请先离开上方 6 格危险区域"), true);
                                }
                            }
                            PLAYERS_INSIDE_RIFT.remove(ctrlPos);
                            continue;
                        }
                    }
                    rt.deferredResumeForPlayer = false;
                    justReloaded = true;
                }
            } else {
                rt.deferredResumeForPlayer = false;
            }

            rt.wasUnloaded = false;
            rt.frozenByUnload = false;

            if (station.phase == StationPhase.IGNITED_LOCKED) {
                if (!revalidateStationIntegrity(overworld, station)) {
                    abortStationForIntegrityLoss(overworld, ledger, station, rt, nowTick);
                    station.lastActiveTick = nowTick;
                    syncRiftIfNeeded(overworld, station, rt, nowTick, false);
                    continue;
                }
                if (isEffectivelyFormed(rt)) {
                    extractPeriodicEnergies(overworld, ledger, station, rt);
                }
            } else {
                if ((periodicCheck || justReloaded || rt.lastStructure == null)
                    && areStructureChunksLoaded(overworld, ctrlPos, rt.facing, reqChunkStage, station)) {
                    refreshStructureAndClaims(overworld, ledger, station, rt);
                }
                // Module A: Per-tick energy replenishment decoupled from 5-tick structure scan
                if (isEffectivelyFormed(rt)) {
                    extractPeriodicEnergies(overworld, ledger, station, rt);
                }
            }

            tickAltarCrafting(overworld, ledger, station, rt, nowTick);
            tickStationPhase(overworld, ledger, station, rt, nowTick);
            if (isRiftOpenPhase(station.phase)) {
                tickRiftSurfaceHazard(overworld, ledger, station, rt, nowTick);
            } else {
                clearStationHazardTracking(ctrlPos);
            }
            station.lastActiveTick = nowTick;
            syncRiftIfNeeded(overworld, station, rt, nowTick, justReloaded);
        }

        updatePlayerPrevBoxesForHazard(overworld, nowTick);
    }

    // -------------------------------------------------------------------------
    // Player Interactions (Station Controller & NeoVitae Blood Altar)
    // -------------------------------------------------------------------------
    public static boolean isMbdGadgetStack(@Nullable ItemStack stack) {
        if (stack == null || stack.isEmpty()) return false;
        ResourceLocation key = BuiltInRegistries.ITEM.getKey(stack.getItem());
        return key != null && MBD_GADGETS_ID.equals(key.toString());
    }

    /**
     * P1-1: Fail-closed check verifying that {@code stack} is {@code mbd2:mbd_gadgets} and its
     * current {@code MBDGadgetsItem.Mode} is strictly {@code MULTIBLOCK_BUILDER} (rejecting
     * default {@code RECIPE_DEBUGGER} and any other mode).
     */
    public static boolean isMbdGadgetMultiblockBuilderMode(@Nullable ItemStack stack) {
        if (!isMbdGadgetStack(stack)) return false;
        Object item = stack.getItem();
        Object modeObj = readMbdGadgetModeReflective(item, stack);
        if (modeObj == null) {
            try {
                Class<?> gadgetCls = Class.forName("com.lowdragmc.mbd2.common.item.MBDGadgetsItem");
                modeObj = readMbdGadgetModeFromClass(gadgetCls, item, stack);
            } catch (Throwable ignored) {
                return false;
            }
        }
        if (modeObj instanceof Enum<?> e) {
            return "MULTIBLOCK_BUILDER".equals(e.name());
        }
        return modeObj != null && "MULTIBLOCK_BUILDER".equals(modeObj.toString().trim().toUpperCase(Locale.ROOT));
    }

    @Nullable
    private static Object readMbdGadgetModeReflective(Object item, ItemStack stack) {
        return readMbdGadgetModeFromClass(item.getClass(), item, stack);
    }

    @Nullable
    private static Object readMbdGadgetModeFromClass(Class<?> cls, @Nullable Object instance, ItemStack stack) {
        for (String name : new String[]{"getMode", "getCurrentMode", "mode"}) {
            try {
                Method m = cls.getMethod(name, ItemStack.class);
                Object target = Modifier.isStatic(m.getModifiers()) ? null : instance;
                if (target != null || Modifier.isStatic(m.getModifiers())) {
                    return m.invoke(target, stack);
                }
            } catch (Throwable ignored) {
                // try next signature
            }
        }
        return null;
    }

    /**
     * P1-1: Determines whether {@code MAIN_HAND} should yield without canceling so NeoForge
     * routes the interaction to {@code OFF_HAND} holding {@code mbd2:mbd_gadgets}.
     */
    public static boolean shouldYieldMainHandToOffhandGadget(
        InteractionHand hand,
        boolean activeIsGadget,
        boolean offhandIsGadget,
        boolean activeIsDimensionalEye
    ) {
        return hand == InteractionHand.MAIN_HAND
            && !activeIsGadget
            && offhandIsGadget
            && !activeIsDimensionalEye;
    }

    /**
     * P1-1 / P0-1 pure decision table for right-clicking {@code cmnh:dimensional_ascension_station}:
     * <ul>
     *   <li>Not holding gadget -> {@link GadgetInteractionDecision#HANDLE_STATION_NORMAL}</li>
     *   <li>Survival or non-MULTIBLOCK_BUILDER mode (e.g. default RECIPE_DEBUGGER) -> {@link GadgetInteractionDecision#PASS_THROUGH_TO_MBD2}</li>
     *   <li>Creative + MULTIBLOCK_BUILDER + not sneaking + inner shell not built -> {@link GadgetInteractionDecision#PASS_THROUGH_TO_MBD2}</li>
     *   <li>Creative + MULTIBLOCK_BUILDER + (sneaking or inner formed/shell built) -> {@link GadgetInteractionDecision#BUILD_CREATIVE_OUTER}</li>
     * </ul>
     */
    public static GadgetInteractionDecision evaluateMbdGadgetRightClick(
        boolean holdingMbdGadget,
        boolean isMultiblockBuilderMode,
        boolean isCreative,
        boolean isSneaking,
        boolean innerFormedOrShellBuilt
    ) {
        if (!holdingMbdGadget) {
            return GadgetInteractionDecision.HANDLE_STATION_NORMAL;
        }
        if (!isCreative || !isMultiblockBuilderMode) {
            return GadgetInteractionDecision.PASS_THROUGH_TO_MBD2;
        }
        if (!isSneaking && !innerFormedOrShellBuilt) {
            return GadgetInteractionDecision.PASS_THROUGH_TO_MBD2;
        }
        return GadgetInteractionDecision.BUILD_CREATIVE_OUTER;
    }

    /** Backward-compatible 4-arg overload assuming {@code MULTIBLOCK_BUILDER} mode. */
    public static GadgetInteractionDecision evaluateMbdGadgetRightClick(
        boolean holdingMbdGadget,
        boolean isCreative,
        boolean isSneaking,
        boolean innerFormed
    ) {
        return evaluateMbdGadgetRightClick(holdingMbdGadget, true, isCreative, isSneaking, innerFormed);
    }

    /**
     * P0-1: Pure check verifying whether the inner 17x6x34 shell (all non-P solid blocks,
     * forced air, shaft clearance, and 9 aligned launchpad tiles) is built, accepting either
     * {@code minecraft:polished_deepslate} or allowed hatches in {@code P} slots.
     */
    public static boolean isInnerShellBuilt(
        BlockPos ctrlPos,
        @Nullable Direction facing,
        int minBuildHeight,
        int maxBuildHeight,
        BlockProbe blockProbe,
        LaunchPadPartProbe padProbe
    ) {
        Direction dir = AscensionGeometry.normalizeHorizontal(facing);
        BlueprintData bp = AscensionGeometry.getBlueprint();
        StageBlueprint innerBp = bp.inner();
        BlockPos origin = AscensionGeometry.originFromController(ctrlPos, dir);
        if (!AscensionGeometry.isValidOriginHeight(origin.getY(), minBuildHeight, maxBuildHeight)) {
            return false;
        }
        BlockPos padCenter = AscensionGeometry.localToWorld(origin, 0, 3, 0, dir);

        for (LocalVoxel v : innerBp.forcedAirVoxels()) {
            BlockPos wp = AscensionGeometry.localToWorld(origin, v.lx(), v.ly(), v.lz(), dir);
            if (!blockProbe.isAir(wp) || blockProbe.hasFluid(wp)) {
                return false;
            }
        }

        int[] cMin = bp.clearanceMin();
        int[] cMax = bp.clearanceMax();
        int[] pMin = bp.exceptPadMin();
        int[] pMax = bp.exceptPadMax();
        for (int ly = cMin[1]; ly <= cMax[1]; ly++) {
            for (int lz = cMin[2]; lz <= cMax[2]; lz++) {
                for (int lx = cMin[0]; lx <= cMax[0]; lx++) {
                    if (lx >= pMin[0] && lx <= pMax[0]
                        && ly >= pMin[1] && ly <= pMax[1]
                        && lz >= pMin[2] && lz <= pMax[2]) {
                        continue;
                    }
                    BlockPos wp = AscensionGeometry.localToWorld(origin, lx, ly, lz, dir);
                    if (blockProbe.isClearanceObstructed(wp)) {
                        return false;
                    }
                }
            }
        }

        for (LocalVoxel v : innerBp.solidVoxels()) {
            BlockPos wp = AscensionGeometry.localToWorld(origin, v.lx(), v.ly(), v.lz(), dir);
            String actualId = blockProbe.getBlockId(wp);
            char sym = v.symbol();
            if (sym == 'c') {
                if (actualId == null || !bp.cutCopperVariants().contains(actualId)) {
                    return false;
                }
            } else if (sym == 'P') {
                if (!AscensionConstants.DEFAULT_PORT_BLOCK_ID.equals(actualId)
                    && (actualId == null || !bp.allowedHatches().contains(actualId))) {
                    return false;
                }
            } else if (sym == 'L') {
                if (!AscensionConstants.LAUNCH_PAD_ID.equals(actualId)) {
                    return false;
                }
                int[] partOff = padProbe != null ? padProbe.getPartOffset(wp) : null;
                if (partOff == null || partOff.length < 2) {
                    return false;
                }
                BlockPos reconstructed = padCenter.north(partOff[0]).east(partOff[1]);
                if (!reconstructed.equals(wp)) {
                    return false;
                }
                if (wp.equals(padCenter) && (partOff[0] != 0 || partOff[1] != 0)) {
                    return false;
                }
            } else {
                String expectedId = bp.palette().get(sym);
                if (expectedId == null || !expectedId.equals(actualId)) {
                    return false;
                }
            }
        }

        return true;
    }

    public static boolean isInnerShellBuilt(ServerLevel overworld, BlockPos ctrlPos, @Nullable Direction facing) {
        return isInnerShellBuilt(
            ctrlPos,
            facing,
            overworld.getMinBuildHeight(),
            overworld.getMaxBuildHeight(),
            createLiveBlockProbe(overworld),
            createLiveLaunchPadPartProbe(overworld)
        );
    }

    /**
     * P0-1: Plans only the missing required default hatches (energy, mana, source) into free
     * {@code minecraft:polished_deepslate} inner {@code P} slots without overwriting any already
     * installed legal hatch or disallowed position.
     */
    public static List<CreativePlacementOp> planMissingDefaultHatchesForInner(
        BlockPos ctrlPos,
        @Nullable Direction facing,
        BlockProbe blockProbe,
        @Nullable Predicate<BlockPos> allowedPosPredicate
    ) {
        Direction dir = AscensionGeometry.normalizeHorizontal(facing);
        BlueprintData bp = AscensionGeometry.getBlueprint();
        BlockPos origin = AscensionGeometry.originFromController(ctrlPos, dir);

        boolean hasEnergy = false;
        boolean hasMana = false;
        boolean hasSource = false;
        List<BlockPos> freePorts = new ArrayList<>();

        for (LocalVoxel pv : bp.inner().portVoxels()) {
            BlockPos wp = AscensionGeometry.localToWorld(origin, pv.lx(), pv.ly(), pv.lz(), dir).immutable();
            String curId = blockProbe.getBlockId(wp);
            if (curId != null && bp.allowedHatches().contains(curId)) {
                Set<HatchKind> kinds = AscensionConstants.classifyHatchKinds(curId);
                if (kinds.contains(HatchKind.ENERGY)) hasEnergy = true;
                if (kinds.contains(HatchKind.MANA)) hasMana = true;
                if (kinds.contains(HatchKind.SOURCE)) hasSource = true;
            } else if (AscensionConstants.DEFAULT_PORT_BLOCK_ID.equals(curId)) {
                if (allowedPosPredicate == null || allowedPosPredicate.test(wp)) {
                    freePorts.add(wp);
                }
            }
        }

        List<CreativePlacementOp> ops = new ArrayList<>(3);
        int freeIdx = 0;
        if (!hasEnergy && freeIdx < freePorts.size()) {
            ops.add(new CreativePlacementOp(freePorts.get(freeIdx++), "cmnh:energy_input_hatch", false, false));
        }
        if (!hasMana && freeIdx < freePorts.size()) {
            ops.add(new CreativePlacementOp(freePorts.get(freeIdx++), "cmnh:mana_input_hatch", false, false));
        }
        if (!hasSource && freeIdx < freePorts.size()) {
            ops.add(new CreativePlacementOp(freePorts.get(freeIdx++), "cmnh:source_input_hatch", false, false));
        }
        return List.copyOf(ops);
    }

    private static boolean isPosClaimedByOtherStation(
        AscensionLedgerData ledger,
        BlockPos selfCtrlPos,
        BlockPos checkPos
    ) {
        long key = checkPos.asLong();
        BlockPos runtimeHatchOwner = CLAIMED_HATCHES.get(key);
        if (runtimeHatchOwner != null && !selfCtrlPos.equals(runtimeHatchOwner)) {
            return true;
        }
        BlockPos runtimePadOwner = CLAIMED_PADS.get(key);
        if (runtimePadOwner != null && !selfCtrlPos.equals(runtimePadOwner)) {
            return true;
        }
        if (ledger.getClaimedHatchesExcluding(selfCtrlPos).contains(key)) {
            return true;
        }
        return ledger.getClaimedPadsExcluding(selfCtrlPos).contains(key);
    }

    private static void processPendingCreativeInnerHatchFills(
        MinecraftServer server,
        ServerLevel overworld,
        AscensionLedgerData ledger,
        long nowTick
    ) {
        List<BlockPos> keys = new ArrayList<>(PENDING_CREATIVE_INNER_HATCH_FILLS.keySet());
        for (BlockPos ctrlPos : keys) {
            PendingCreativeHatchFill pending = PENDING_CREATIVE_INNER_HATCH_FILLS.get(ctrlPos);
            if (pending == null) continue;
            if (nowTick - pending.registeredTick() > 2L) {
                PENDING_CREATIVE_INNER_HATCH_FILLS.remove(ctrlPos, pending);
                continue;
            }
            if (!overworld.isLoaded(ctrlPos)) continue;
            BlockState ctrlState = overworld.getBlockState(ctrlPos);
            if (!isStationControllerBlock(ctrlState)) {
                PENDING_CREATIVE_INNER_HATCH_FILLS.remove(ctrlPos, pending);
                continue;
            }
            Direction facing = resolveControllerFacing(ctrlState);
            if (!isInnerShellBuilt(overworld, ctrlPos, facing)) {
                continue;
            }
            PENDING_CREATIVE_INNER_HATCH_FILLS.remove(ctrlPos, pending);
            StationRecord station = ledger.getOrCreateStation(ctrlPos, null);
            StationRuntime rt = RUNTIME_STATIONS.computeIfAbsent(ctrlPos, k -> new StationRuntime());
            rt.facing = facing;
            ServerPlayer player = server.getPlayerList().getPlayer(pending.playerUuid());
            fillMissingDefaultHatchesForInner(overworld, ctrlPos, facing, player, ledger, station, rt, nowTick);
        }
    }

    private static void fillMissingDefaultHatchesForInner(
        ServerLevel overworld,
        BlockPos ctrlPos,
        Direction facing,
        @Nullable ServerPlayer player,
        AscensionLedgerData ledger,
        StationRecord station,
        StationRuntime rt,
        long nowTick
    ) {
        List<CreativePlacementOp> missingOps = planMissingDefaultHatchesForInner(
            ctrlPos,
            facing,
            createLiveBlockProbe(overworld),
            wp -> {
                if (!overworld.isInWorldBounds(wp) || !overworld.isLoaded(wp)) return false;
                BlockState cur = overworld.getBlockState(wp);
                if (cur.is(Blocks.BEDROCK) || cur.getDestroySpeed(overworld, wp) < 0.0f) return false;
                if (player != null && !overworld.mayInteract(player, wp)) return false;
                return !isPosClaimedByOtherStation(ledger, ctrlPos, wp);
            }
        );
        for (CreativePlacementOp op : missingOps) {
            Block blk = resolveBlockById(op.blockId());
            if (blk != null) {
                overworld.setBlockAndUpdate(op.pos(), blk.defaultBlockState());
            }
        }
        refreshStructureAndClaims(overworld, ledger, station, rt);
        syncRiftIfNeeded(overworld, station, rt, nowTick, true);
    }

    /**
     * P1-4: Pure hatch allocator for the 27 outer {@code P} ports. Scans existing legal hatches
     * across all 27 ports, collects replaceable available ports (such as {@code polished_deepslate}
     * or air), and assigns missing required hatches (energy, mana, source) sequentially. Returns
     * {@code sufficient = false} when remaining available ports cannot fit all missing hatch types.
     */
    public static OuterHatchAllocation planMissingOuterHatches(
        BlockPos ctrlPos,
        @Nullable Direction facing,
        BlockProbe blockProbe,
        @Nullable Predicate<BlockPos> availablePortPredicate
    ) {
        Direction dir = AscensionGeometry.normalizeHorizontal(facing);
        BlueprintData bp = AscensionGeometry.getBlueprint();
        BlockPos origin = AscensionGeometry.originFromController(ctrlPos, dir);

        boolean hasEnergy = false;
        boolean hasMana = false;
        boolean hasSource = false;
        List<BlockPos> availablePorts = new ArrayList<>();

        for (LocalVoxel pv : bp.outer().portVoxels()) {
            BlockPos wp = AscensionGeometry.localToWorld(origin, pv.lx(), pv.ly(), pv.lz(), dir).immutable();
            String curId = blockProbe.getBlockId(wp);
            if (curId != null && bp.allowedHatches().contains(curId)) {
                Set<HatchKind> kinds = AscensionConstants.classifyHatchKinds(curId);
                if (kinds.contains(HatchKind.ENERGY)) hasEnergy = true;
                if (kinds.contains(HatchKind.MANA)) hasMana = true;
                if (kinds.contains(HatchKind.SOURCE)) hasSource = true;
            } else if (availablePortPredicate == null || availablePortPredicate.test(wp)) {
                availablePorts.add(wp);
            }
        }

        List<String> missing = new ArrayList<>(3);
        if (!hasEnergy) missing.add("cmnh:energy_input_hatch");
        if (!hasMana) missing.add("cmnh:mana_input_hatch");
        if (!hasSource) missing.add("cmnh:source_input_hatch");

        if (availablePorts.size() < missing.size()) {
            return new OuterHatchAllocation(false, Map.of(), missing);
        }

        Map<BlockPos, String> assignments = new LinkedHashMap<>();
        for (int i = 0; i < missing.size(); i++) {
            assignments.put(availablePorts.get(i), missing.get(i));
        }
        return new OuterHatchAllocation(true, assignments, missing);
    }

    /**
     * P2: Resolves a clean Chinese player-facing block display name without exposing internal
     * English registry IDs such as {@code minecraft:bedrock}.
     */
    public static String formatBlockDisplayName(@Nullable String blockId) {
        if (blockId == null || blockId.isBlank()) {
            return "不可破坏的方块";
        }
        String clean = blockId.trim();
        String known = switch (clean) {
            case "minecraft:bedrock" -> "基岩";
            case "minecraft:polished_deepslate" -> "磨制深板岩";
            case "minecraft:deepslate_tiles" -> "深板岩瓦";
            case "minecraft:cut_copper" -> "切制铜块";
            case "minecraft:obsidian" -> "黑曜石";
            case "minecraft:glowstone" -> "荧石";
            case "minecraft:amethyst_block" -> "紫水晶块";
            case "minecraft:polished_diorite" -> "磨制闪长岩";
            case "minecraft:air" -> "空气";
            case "minecraft:end_portal_frame" -> "末地传送门框架";
            case "minecraft:end_portal" -> "末地传送门";
            case "minecraft:end_gateway" -> "末地折跃门";
            case "minecraft:barrier" -> "屏障";
            case "minecraft:command_block" -> "命令方块";
            case "minecraft:repeating_command_block" -> "循环型命令方块";
            case "minecraft:chain_command_block" -> "连锁型命令方块";
            case "minecraft:structure_block" -> "结构方块";
            case "minecraft:jigsaw" -> "拼图方块";
            case "minecraft:reinforced_deepslate" -> "强化深板岩";
            case "ad_astra:launch_pad" -> "发射台";
            case "ad_astra:steel_plating" -> "钢板";
            case "ars_nouveau:sourcestone" -> "魔源石";
            case "ars_nouveau:source_gem_block" -> "魔源宝石块";
            case "botania:livingrock_bricks" -> "活石砖";
            case "create:polished_cut_andesite" -> "磨制切制安山岩";
            case "mysticalagriculture:infusion_pedestal" -> "注魔基座";
            case "cmnh:dimensional_ascension_station" -> "维度飞升基站控制器";
            default -> null;
        };
        if (known != null) {
            return known;
        }
        try {
            Block blk = resolveBlockById(clean);
            if (blk != null && blk != Blocks.AIR) {
                String localized = blk.getName().getString();
                if (localized != null && !localized.isBlank()
                    && !localized.startsWith("block.")
                    && !localized.contains(":")) {
                    return localized;
                }
            }
        } catch (Throwable ignored) {
            // Headless / offline JVM fallback
        }
        return "不可破坏的方块";
    }

    private static Component formatBlockDisplayComponent(@Nullable String blockId) {
        if (blockId != null && !blockId.isBlank()) {
            Block blk = resolveBlockById(blockId.trim());
            if (blk != null && blk != Blocks.AIR) {
                return Component.translatable(blk.getDescriptionId());
            }
        }
        return Component.literal(formatBlockDisplayName(blockId));
    }

    /**
     * P1-4: Translates internal English structure validation diagnostics into clean Chinese
     * player-facing messages without exposing internal keywords such as {@code Expected},
     * {@code BlockPos}, {@code Missing required hatch types}, or {@code valid_build_height}.
     */
    public static String formatStructureFailureForPlayer(@Nullable String rawReason) {
        if (rawReason == null || rawReason.isBlank()) {
            return "结构校验未通过";
        }
        String trimmed = rawReason.trim();
        String lower = trimmed.toLowerCase(Locale.ROOT);

        if (lower.contains("missing required hatch types")
            || lower.contains("energy_input_hatch")
            || lower.contains("mana_input_hatch")
            || lower.contains("source_input_hatch")) {
            List<String> cn = new ArrayList<>(3);
            if (lower.contains("energy_input_hatch")) cn.add("能量输入仓");
            if (lower.contains("mana_input_hatch")) cn.add("魔力输入仓");
            if (lower.contains("source_input_hatch")) cn.add("魔源输入仓");
            if (!cn.isEmpty()) {
                return "缺少必需输入仓：" + String.join("、", cn);
            }
            return "缺少必需的三类输入仓";
        }
        if (lower.contains("valid_build_height") || lower.contains("height bounds")) {
            return "结构建造高度超出世界限制";
        }
        if (lower.contains("launch pad") || lower.contains("launch_pad")) {
            return "发射台 3×3 结构不完整或未对齐";
        }
        if (lower.contains("clearance")) {
            return "发射井净空区域存在阻挡";
        }
        if (trimmed.contains("Expected") || trimmed.contains("BlockPos") || lower.contains("found ")) {
            return "结构方块未满足完整体校验要求";
        }
        return trimmed;
    }

    /**
     * P0-2 / P1-3 / P1-4: Full-range atomic read-only preflight before writing any block for
     * creative outer station construction. Checks unified {@link AscensionGeometry#isValidOriginHeight},
     * cross-station overlap/exclusivity across ALL planned voxels and 9 launchpad tiles,
     * indestructible/bedrock obstacles, incompatible preserved blocks, interaction permissions,
     * and outer port capacity for the 3 required hatch types. Any violation aborts with 0 writes.
     */
    public static CreativeBuildPreflightResult validateCreativeOuterPreflight(
        BlockPos ctrlPos,
        @Nullable Direction facing,
        CreativePreflightProbe probe
    ) {
        Direction dir = AscensionGeometry.normalizeHorizontal(facing);
        BlueprintData bp = AscensionGeometry.getBlueprint();
        BlockPos origin = AscensionGeometry.originFromController(ctrlPos, dir);
        BlockPos padCenter = AscensionGeometry.localToWorld(origin, 0, 3, 0, dir);
        BlockPos ctrlImmutable = ctrlPos.immutable();
        List<CreativePlacementOp> ops = planCreativeOuterBuild(ctrlImmutable, dir);

        Set<BlockPos> portPositions = new LinkedHashSet<>();
        for (LocalVoxel pv : bp.outer().portVoxels()) {
            portPositions.add(AscensionGeometry.localToWorld(origin, pv.lx(), pv.ly(), pv.lz(), dir).immutable());
        }

        // 1. Unified height bounds check matching AscensionGeometry.isValidOriginHeight
        if (!probe.isInWorldBounds(origin)
            || !probe.isInWorldBounds(origin.above(AscensionConstants.SAFETY_MARGIN_Y))
            || !AscensionGeometry.isValidOriginHeight(origin.getY(), probe.minBuildHeight(), probe.maxBuildHeight())) {
            return new CreativeBuildPreflightResult(
                false,
                origin,
                probe.getBlockId(origin),
                "OUT_OF_BOUNDS",
                "§c当前位置超出世界建筑高度范围，已取消建造维度飞升基站完整体"
            );
        }

        // 2. Check every planned voxel (solid, port, airClear, clearance, launchpad)
        for (CreativePlacementOp op : ops) {
            BlockPos wp = op.pos();
            if (wp.equals(ctrlImmutable)) continue;

            if (!probe.isInWorldBounds(wp)) {
                return new CreativeBuildPreflightResult(
                    false,
                    wp,
                    probe.getBlockId(wp),
                    "OUT_OF_BOUNDS",
                    "§c当前位置超出世界建筑高度范围，已取消建造维度飞升基站完整体"
                );
            }
            if (!probe.canInteract(wp)) {
                return new CreativeBuildPreflightResult(
                    false,
                    wp,
                    probe.getBlockId(wp),
                    "NO_PERMISSION",
                    "§c建造范围受保护限制，已取消建造完整体"
                );
            }
            String existingId = probe.getBlockId(wp);
            if (probe.isClaimedByOtherStation(wp) || AscensionConstants.STATION_CONTROLLER_ID.equals(existingId)) {
                return new CreativeBuildPreflightResult(
                    false,
                    wp,
                    existingId,
                    "EXCLUSIVITY_CONFLICT",
                    "§c建造范围与其他维度飞升基站存在重叠或独占冲突，已取消建造"
                );
            }

            if (AscensionConstants.LAUNCH_PAD_ID.equals(op.blockId())) {
                continue;
            }

            if (op.airClear()) {
                if (!probe.isAirAndNoFluid(wp)) {
                    if (probe.isIndestructible(wp)) {
                        return new CreativeBuildPreflightResult(
                            false,
                            wp,
                            existingId,
                            "INDESTRUCTIBLE_BLOCK",
                            "§c建造范围受阻，坐标 " + wp.getX() + " " + wp.getY() + " " + wp.getZ() + " 存在不可破坏方块 " + formatBlockDisplayName(existingId)
                        );
                    }
                    if (shouldPreserveExistingOnCreativeBuild(existingId, op)) {
                        return new CreativeBuildPreflightResult(
                            false,
                            wp,
                            existingId,
                            "PROTECTED_CONFLICT",
                            "§c建造范围存在不兼容的受保护方块，已取消建造"
                        );
                    }
                }
            } else {
                boolean alreadySatisfies = op.blockId().equals(existingId)
                    || (portPositions.contains(wp)
                        && (AscensionConstants.DEFAULT_PORT_BLOCK_ID.equals(existingId)
                            || (existingId != null && bp.allowedHatches().contains(existingId))))
                    || ("minecraft:cut_copper".equals(op.blockId())
                        && existingId != null && bp.cutCopperVariants().contains(existingId));
                if (!alreadySatisfies) {
                    if (probe.isIndestructible(wp)) {
                        return new CreativeBuildPreflightResult(
                            false,
                            wp,
                            existingId,
                            "INDESTRUCTIBLE_BLOCK",
                            "§c建造范围受阻，坐标 " + wp.getX() + " " + wp.getY() + " " + wp.getZ() + " 存在不可破坏方块 " + formatBlockDisplayName(existingId)
                        );
                    }
                    if (shouldPreserveExistingOnCreativeBuild(existingId, op)) {
                        return new CreativeBuildPreflightResult(
                            false,
                            wp,
                            existingId,
                            "PROTECTED_CONFLICT",
                            "§c建造范围存在不兼容的受保护方块，已取消建造"
                        );
                    }
                }
            }
        }

        // 3. Explicit full 9-tile launchpad footprint check (blocks padBlock.setPlacedBy from overwriting bedrock or other station)
        for (int dx = -1; dx <= 1; dx++) {
            for (int dz = -1; dz <= 1; dz++) {
                BlockPos wp = padCenter.offset(dx, 0, dz).immutable();
                if (!probe.isInWorldBounds(wp)) {
                    return new CreativeBuildPreflightResult(
                        false,
                        wp,
                        probe.getBlockId(wp),
                        "OUT_OF_BOUNDS",
                        "§c当前位置超出世界建筑高度范围，已取消建造维度飞升基站完整体"
                    );
                }
                if (!probe.canInteract(wp)) {
                    return new CreativeBuildPreflightResult(
                        false,
                        wp,
                        probe.getBlockId(wp),
                        "NO_PERMISSION",
                        "§c建造范围受保护限制，已取消建造完整体"
                    );
                }
                String existingId = probe.getBlockId(wp);
                if (probe.isClaimedByOtherStation(wp)
                    || (!wp.equals(ctrlImmutable) && AscensionConstants.STATION_CONTROLLER_ID.equals(existingId))) {
                    return new CreativeBuildPreflightResult(
                        false,
                        wp,
                        existingId,
                        "EXCLUSIVITY_CONFLICT",
                        "§c建造范围与其他维度飞升基站存在重叠或独占冲突，已取消建造"
                    );
                }
                int expX = padCenter.getZ() - wp.getZ();
                int expY = wp.getX() - padCenter.getX();
                int[] off = AscensionConstants.LAUNCH_PAD_ID.equals(existingId)
                    ? probe.getLaunchPadPartOffset(wp)
                    : null;
                boolean padAligned = off != null && off.length >= 2 && off[0] == expX && off[1] == expY;
                if (!padAligned && probe.isIndestructible(wp)) {
                    return new CreativeBuildPreflightResult(
                        false,
                        wp,
                        existingId,
                        "INDESTRUCTIBLE_BLOCK",
                        "§c建造范围受阻，坐标 " + wp.getX() + " " + wp.getY() + " " + wp.getZ() + " 存在不可破坏方块 " + formatBlockDisplayName(existingId)
                    );
                }
            }
        }

        // 4. Verify enough available outer P ports remain to install all missing required hatch types
        OuterHatchAllocation hatchAlloc = planMissingOuterHatches(
            ctrlImmutable,
            dir,
            probe::getBlockId,
            wp -> !probe.isIndestructible(wp)
        );
        if (!hatchAlloc.sufficient()) {
            return new CreativeBuildPreflightResult(
                false,
                ctrlImmutable,
                null,
                "INSUFFICIENT_PORT_CAPACITY",
                "§c仓口槽位已被占满，缺少可用位置安装必需的三类输入仓，已取消建造"
            );
        }

        return new CreativeBuildPreflightResult(true, null, null, null, null);
    }

    public static CreativeBuildPreflightResult validateCreativeOuterPreflight(
        ServerLevel overworld,
        AscensionLedgerData ledger,
        BlockPos ctrlPos,
        @Nullable Direction facing,
        @Nullable ServerPlayer player
    ) {
        Set<Long> otherHatches = ledger.getClaimedHatchesExcluding(ctrlPos);
        Set<Long> otherPads = ledger.getClaimedPadsExcluding(ctrlPos);
        CreativePreflightProbe liveProbe = new CreativePreflightProbe() {
            @Override
            public boolean isInWorldBounds(BlockPos pos) {
                return overworld.isInWorldBounds(pos);
            }

            @Override
            public int minBuildHeight() {
                return overworld.getMinBuildHeight();
            }

            @Override
            public int maxBuildHeight() {
                return overworld.getMaxBuildHeight();
            }

            @Override
            public String getBlockId(BlockPos pos) {
                if (!overworld.isInWorldBounds(pos)) return "minecraft:void_air";
                return AscensionStationService.getBlockId(overworld.getBlockState(pos));
            }

            @Override
            public boolean isIndestructible(BlockPos pos) {
                if (!overworld.isInWorldBounds(pos)) return true;
                BlockState cur = overworld.getBlockState(pos);
                return cur.is(Blocks.BEDROCK) || cur.getDestroySpeed(overworld, pos) < 0.0f;
            }

            @Override
            public boolean canInteract(BlockPos pos) {
                return player == null || overworld.mayInteract(player, pos);
            }

            @Override
            public boolean isAirAndNoFluid(BlockPos pos) {
                if (!overworld.isInWorldBounds(pos)) return false;
                BlockState cur = overworld.getBlockState(pos);
                return cur.isAir() && cur.getFluidState().isEmpty();
            }

            @Nullable
            @Override
            public int[] getLaunchPadPartOffset(BlockPos pos) {
                if (!overworld.isInWorldBounds(pos)) return null;
                BlockState cur = overworld.getBlockState(pos);
                if (!AscensionConstants.LAUNCH_PAD_ID.equals(AscensionStationService.getBlockId(cur))) {
                    return null;
                }
                return readLaunchPadPartOffset(cur);
            }

            @Override
            public boolean isClaimedByOtherStation(BlockPos pos) {
                if (!ctrlPos.equals(pos)) {
                    if (RUNTIME_STATIONS.containsKey(pos)) return true;
                    StationRecord otherSt = ledger.getStation(pos);
                    if (otherSt != null && !otherSt.destroyed) return true;
                    if (overworld.isInWorldBounds(pos)
                        && AscensionConstants.STATION_CONTROLLER_ID.equals(AscensionStationService.getBlockId(overworld.getBlockState(pos)))) {
                        return true;
                    }
                }
                long key = pos.asLong();
                BlockPos rHatch = CLAIMED_HATCHES.get(key);
                if (rHatch != null && !ctrlPos.equals(rHatch)) return true;
                BlockPos rPad = CLAIMED_PADS.get(key);
                if (rPad != null && !ctrlPos.equals(rPad)) return true;
                return otherHatches.contains(key) || otherPads.contains(key);
            }
        };
        return validateCreativeOuterPreflight(ctrlPos, facing, liveProbe);
    }

    /**
     * Plans the full 45x18x48 outer station build operations in world coordinates for any
     * horizontal controller facing ({@code SOUTH/WEST/NORTH/EAST}), skipping {@code ctrlPos} itself,
     * preserving launchpad 3x3 at local {@code (0, 3, 0)}, assigning default required hatches on
     * ports 0..2, and including forced-air and launch-shaft clearance ops.
     */
    public static List<CreativePlacementOp> planCreativeOuterBuild(BlockPos ctrlPos, @Nullable Direction facing) {
        Direction dir = AscensionGeometry.normalizeHorizontal(facing);
        BlueprintData bp = AscensionGeometry.getBlueprint();
        StageBlueprint outerBp = bp.outer();
        BlockPos origin = AscensionGeometry.originFromController(ctrlPos, dir);
        BlockPos padCenter = AscensionGeometry.localToWorld(origin, 0, 3, 0, dir);
        BlockPos ctrlImmutable = ctrlPos.immutable();

        List<CreativePlacementOp> ops = new ArrayList<>(
            outerBp.solidVoxels().size() + outerBp.forcedAirVoxels().size() + 256
        );
        Set<BlockPos> occupied = new LinkedHashSet<>();
        occupied.add(ctrlImmutable);

        int portIdx = 0;
        for (LocalVoxel v : outerBp.solidVoxels()) {
            BlockPos wp = AscensionGeometry.localToWorld(origin, v.lx(), v.ly(), v.lz(), dir).immutable();
            char sym = v.symbol();
            if (sym == 'C' || wp.equals(ctrlImmutable)) {
                continue;
            }
            if (!occupied.add(wp)) {
                continue;
            }
            if (sym == 'L') {
                boolean isCenter = wp.equals(padCenter);
                ops.add(new CreativePlacementOp(wp, AscensionConstants.LAUNCH_PAD_ID, false, isCenter));
            } else if (sym == 'P') {
                String portBlockId;
                if (portIdx == 0) {
                    portBlockId = "cmnh:energy_input_hatch";
                } else if (portIdx == 1) {
                    portBlockId = "cmnh:mana_input_hatch";
                } else if (portIdx == 2) {
                    portBlockId = "cmnh:source_input_hatch";
                } else {
                    portBlockId = AscensionConstants.DEFAULT_PORT_BLOCK_ID;
                }
                portIdx++;
                ops.add(new CreativePlacementOp(wp, portBlockId, false, false));
            } else if (sym == 'c') {
                ops.add(new CreativePlacementOp(wp, "minecraft:cut_copper", false, false));
            } else {
                String blockId = bp.palette().get(sym);
                if (blockId != null && !blockId.isEmpty()) {
                    ops.add(new CreativePlacementOp(wp, blockId, false, false));
                }
            }
        }

        for (LocalVoxel v : outerBp.forcedAirVoxels()) {
            BlockPos wp = AscensionGeometry.localToWorld(origin, v.lx(), v.ly(), v.lz(), dir).immutable();
            if (occupied.add(wp)) {
                ops.add(new CreativePlacementOp(wp, "minecraft:air", true, false));
            }
        }

        int[] cMin = bp.clearanceMin();
        int[] cMax = bp.clearanceMax();
        int[] pMin = bp.exceptPadMin();
        int[] pMax = bp.exceptPadMax();
        for (int ly = cMin[1]; ly <= cMax[1]; ly++) {
            for (int lz = cMin[2]; lz <= cMax[2]; lz++) {
                for (int lx = cMin[0]; lx <= cMax[0]; lx++) {
                    if (lx >= pMin[0] && lx <= pMax[0]
                        && ly >= pMin[1] && ly <= pMax[1]
                        && lz >= pMin[2] && lz <= pMax[2]) {
                        continue;
                    }
                    BlockPos wp = AscensionGeometry.localToWorld(origin, lx, ly, lz, dir).immutable();
                    if (occupied.add(wp)) {
                        ops.add(new CreativePlacementOp(wp, "minecraft:air", true, false));
                    }
                }
            }
        }

        return List.copyOf(ops);
    }

    /**
     * Pure preservation predicate for creative outer station completion: protects bedrock,
     * controller, existing allowed hatches, pedestals, cut copper variants, and launch pads.
     */
    public static boolean shouldPreserveExistingOnCreativeBuild(
        @Nullable String existingBlockId,
        @Nullable CreativePlacementOp op
    ) {
        if (existingBlockId == null || op == null) return false;
        if ("minecraft:bedrock".equals(existingBlockId)) return true;
        if (AscensionConstants.STATION_CONTROLLER_ID.equals(existingBlockId)) return true;
        if (op.airClear()) {
            return AscensionConstants.LAUNCH_PAD_ID.equals(existingBlockId);
        }
        if (AscensionConstants.LAUNCH_PAD_ID.equals(op.blockId())) {
            return AscensionConstants.LAUNCH_PAD_ID.equals(existingBlockId);
        }
        if (existingBlockId.equals(op.blockId())) return true;
        BlueprintData bp = AscensionGeometry.getBlueprint();
        if (bp.allowedHatches().contains(existingBlockId)) return true;
        if (AscensionConstants.PEDESTAL_ID.equals(existingBlockId)) return true;
        return "minecraft:cut_copper".equals(op.blockId()) && bp.cutCopperVariants().contains(existingBlockId);
    }

    private static void buildCreativeOuterStation(
        ServerLevel overworld,
        BlockPos ctrlPos,
        Direction facing,
        ServerPlayer player,
        AscensionLedgerData ledger,
        StationRecord station,
        StationRuntime rt,
        long nowTick
    ) {
        Direction dir = AscensionGeometry.normalizeHorizontal(facing);
        // P0-2 Stage 1: Full-range atomic read-only preflight before writing a single block.
        CreativeBuildPreflightResult preflight = validateCreativeOuterPreflight(overworld, ledger, ctrlPos, dir, player);
        if (!preflight.allowed()) {
            if ("INDESTRUCTIBLE_BLOCK".equals(preflight.reasonCode()) && preflight.blockedPos() != null) {
                BlockPos bpPos = preflight.blockedPos();
                player.sendSystemMessage(
                    Component.literal("§c建造范围受阻，坐标 " + bpPos.getX() + " " + bpPos.getY() + " " + bpPos.getZ() + " 存在不可破坏方块 ")
                        .append(formatBlockDisplayComponent(preflight.blockedBlockId()))
                );
            } else {
                String msg = preflight.userMessage() != null
                    ? preflight.userMessage()
                    : "§c完整体建造预检未通过，已取消建造";
                player.sendSystemMessage(Component.literal(msg));
            }
            return;
        }

        BlueprintData bp = AscensionGeometry.getBlueprint();
        BlockPos origin = AscensionGeometry.originFromController(ctrlPos, dir);
        BlockPos padCenter = AscensionGeometry.localToWorld(origin, 0, 3, 0, dir);
        List<CreativePlacementOp> ops = planCreativeOuterBuild(ctrlPos, dir);

        Set<BlockPos> portPositions = new LinkedHashSet<>();
        for (LocalVoxel pv : bp.outer().portVoxels()) {
            portPositions.add(AscensionGeometry.localToWorld(origin, pv.lx(), pv.ly(), pv.lz(), dir).immutable());
        }
        OuterHatchAllocation hatchAlloc = planMissingOuterHatches(
            ctrlPos,
            dir,
            createLiveBlockProbe(overworld),
            wp -> overworld.isInWorldBounds(wp)
                && !overworld.getBlockState(wp).is(Blocks.BEDROCK)
                && overworld.getBlockState(wp).getDestroySpeed(overworld, wp) >= 0.0f
        );
        Map<BlockPos, String> plannedHatches = hatchAlloc.assignments();

        for (CreativePlacementOp op : ops) {
            BlockPos wp = op.pos();
            if (!overworld.isInWorldBounds(wp) || wp.equals(ctrlPos)) continue;
            BlockState existing = overworld.getBlockState(wp);
            if (existing.is(Blocks.BEDROCK)) continue;
            String existingId = getBlockId(existing);

            if (op.airClear()) {
                if (shouldPreserveExistingOnCreativeBuild(existingId, op)) continue;
                if (!existing.isAir() || !existing.getFluidState().isEmpty()) {
                    overworld.setBlockAndUpdate(wp, Blocks.AIR.defaultBlockState());
                }
                continue;
            }

            if (AscensionConstants.LAUNCH_PAD_ID.equals(op.blockId())) {
                continue;
            }

            // P1-4: Apply planned missing hatch assignments FIRST so existing polished_deepslate never blocks them.
            if (plannedHatches.containsKey(wp)) {
                Block hatchBlock = resolveBlockById(plannedHatches.get(wp));
                if (hatchBlock != null) {
                    overworld.setBlockAndUpdate(wp, hatchBlock.defaultBlockState());
                }
                continue;
            }

            if (portPositions.contains(wp)) {
                if (existingId != null
                    && (bp.allowedHatches().contains(existingId)
                        || AscensionConstants.DEFAULT_PORT_BLOCK_ID.equals(existingId))) {
                    continue;
                }
                Block defaultPortBlock = resolveBlockById(AscensionConstants.DEFAULT_PORT_BLOCK_ID);
                if (defaultPortBlock != null) {
                    overworld.setBlockAndUpdate(wp, defaultPortBlock.defaultBlockState());
                }
                continue;
            }

            if (shouldPreserveExistingOnCreativeBuild(existingId, op)) {
                continue;
            }

            Block targetBlock = resolveBlockById(op.blockId());
            if (targetBlock != null) {
                overworld.setBlockAndUpdate(wp, targetBlock.defaultBlockState());
            }
        }

        // Place launch pad center last, trigger native 3x3 expansion, and verify all 9 pad blocks.
        if (overworld.isInWorldBounds(padCenter)) {
            Block padBlock = resolveBlockById(AscensionConstants.LAUNCH_PAD_ID);
            if (padBlock != null) {
                boolean allPadValid = true;
                for (int dx = -1; dx <= 1 && allPadValid; dx++) {
                    for (int dz = -1; dz <= 1; dz++) {
                        BlockPos wp = padCenter.offset(dx, 0, dz);
                        if (!overworld.isInWorldBounds(wp)) {
                            allPadValid = false;
                            break;
                        }
                        BlockState cur = overworld.getBlockState(wp);
                        if (!AscensionConstants.LAUNCH_PAD_ID.equals(getBlockId(cur))) {
                            allPadValid = false;
                            break;
                        }
                        int[] off = readLaunchPadPartOffset(cur);
                        int expX = padCenter.getZ() - wp.getZ();
                        int expY = wp.getX() - padCenter.getX();
                        if (off == null || off.length < 2 || off[0] != expX || off[1] != expY) {
                            allPadValid = false;
                            break;
                        }
                    }
                }

                if (!allPadValid) {
                    for (int dx = -1; dx <= 1; dx++) {
                        for (int dz = -1; dz <= 1; dz++) {
                            BlockPos wp = padCenter.offset(dx, 0, dz);
                            if (!overworld.isInWorldBounds(wp)) continue;
                            BlockState cur = overworld.getBlockState(wp);
                            if (!cur.is(Blocks.BEDROCK) && !AscensionConstants.LAUNCH_PAD_ID.equals(getBlockId(cur))) {
                                overworld.setBlockAndUpdate(wp, Blocks.AIR.defaultBlockState());
                            }
                        }
                    }
                    if (!overworld.getBlockState(padCenter).is(Blocks.BEDROCK)) {
                        BlockState centerState = applyLaunchPadPartOffset(padBlock.defaultBlockState(), 0, 0);
                        overworld.setBlockAndUpdate(padCenter, centerState);
                        try {
                            padBlock.setPlacedBy(overworld, padCenter, centerState, player, new ItemStack(padBlock));
                        } catch (Throwable ignored) {
                            // Fallback loop below fills any unexpanded outer pad tiles
                        }
                    }
                    for (int dx = -1; dx <= 1; dx++) {
                        for (int dz = -1; dz <= 1; dz++) {
                            BlockPos wp = padCenter.offset(dx, 0, dz);
                            if (!overworld.isInWorldBounds(wp)) continue;
                            BlockState cur = overworld.getBlockState(wp);
                            if (cur.is(Blocks.BEDROCK)) continue;
                            int expX = padCenter.getZ() - wp.getZ();
                            int expY = wp.getX() - padCenter.getX();
                            int[] off = AscensionConstants.LAUNCH_PAD_ID.equals(getBlockId(cur))
                                ? readLaunchPadPartOffset(cur)
                                : null;
                            if (off == null || off.length < 2 || off[0] != expX || off[1] != expY) {
                                BlockState partState = applyLaunchPadPartOffset(padBlock.defaultBlockState(), expX, expY);
                                overworld.setBlockAndUpdate(wp, partState);
                            }
                        }
                    }
                }
            }
        }

        refreshStructureAndClaims(overworld, ledger, station, rt);
        syncRiftIfNeeded(overworld, station, rt, nowTick, true);
        if (rt.lastStructure != null
            && rt.lastStructure.stage() == Stage.OUTER
            && isEffectivelyFormed(rt)
            && (rt.exclusivityConflict == null || rt.exclusivityConflict.isEmpty())) {
            player.sendSystemMessage(Component.literal("§a已建成维度飞升基站完整体 45×18×48"));
        } else {
            String rawReason = rt.exclusivityConflict != null && !rt.exclusivityConflict.isEmpty()
                ? rt.exclusivityConflict
                : (rt.lastStructure != null && rt.lastStructure.outerFailureReason() != null
                    ? rt.lastStructure.outerFailureReason()
                    : (rt.lastStructure != null && rt.lastStructure.failureReason() != null
                        ? rt.lastStructure.failureReason()
                        : "结构校验未通过"));
            player.sendSystemMessage(Component.literal("§c完整体建造未能完成校验：" + formatStructureFailureForPlayer(rawReason)));
        }
    }

    @Nullable
    private static Block resolveBlockById(@Nullable String blockId) {
        if (blockId == null || blockId.isBlank()) return null;
        ResourceLocation rl = ResourceLocation.tryParse(blockId.trim());
        if (rl == null) return null;
        return BuiltInRegistries.BLOCK.getOptional(rl).orElse(null);
    }

    @SuppressWarnings({"unchecked", "rawtypes"})
    private static BlockState applyLaunchPadPartOffset(BlockState baseState, int xOff, int yOff) {
        Property partProp = resolveLaunchPadPartProperty(baseState);
        if (partProp == null || !baseState.hasProperty(partProp)) {
            return baseState;
        }
        for (Object val : partProp.getPossibleValues()) {
            if (val == null) continue;
            int[] off = null;
            try {
                Method xm = findNoArgMethod(val.getClass(), "xOffset", "getXOffset");
                Method ym = findNoArgMethod(val.getClass(), "yOffset", "getYOffset");
                if (xm != null && ym != null) {
                    Object xv = xm.invoke(val);
                    Object yv = ym.invoke(val);
                    if (xv instanceof Number xn && yv instanceof Number yn) {
                        off = new int[]{xn.intValue(), yn.intValue()};
                    }
                }
            } catch (Throwable ignored) {
                // Fall back to enum name mapping
            }
            if (off == null) {
                String name = val instanceof Enum<?> e ? e.name() : val.toString();
                off = mapLaunchPadPartName(name);
            }
            if (off != null && off.length >= 2 && off[0] == xOff && off[1] == yOff) {
                return baseState.setValue(partProp, (Comparable) val);
            }
        }
        return baseState;
    }

    private static void onRightClickBlock(PlayerInteractEvent.RightClickBlock event) {
        Level level = event.getLevel();
        if (level.isClientSide() || !(level instanceof ServerLevel sl)) return;
        if (!(event.getEntity() instanceof ServerPlayer player)) return;

        InteractionHand hand = event.getHand();
        BlockPos pos = event.getPos().immutable();
        BlockState state = sl.getBlockState(pos);
        String blockId = getBlockId(state);

        if (NEOVITAE_ALTAR_ID.equals(blockId)) {
            if (hand == InteractionHand.MAIN_HAND) {
                handleBloodAltarRightClick(sl, player, pos);
            }
            return;
        }
        if (!AscensionConstants.STATION_CONTROLLER_ID.equals(blockId)) {
            return;
        }

        ItemStack activeStack = event.getItemStack();
        boolean activeIsGadget = isMbdGadgetStack(activeStack);
        boolean offhandIsGadget = isMbdGadgetStack(player.getOffhandItem());
        if (shouldYieldMainHandToOffhandGadget(
            hand,
            activeIsGadget,
            offhandIsGadget,
            AscensionItems.isDimensionalEye(activeStack)
        )) {
            return;
        }
        if (hand == InteractionHand.OFF_HAND && !activeIsGadget) {
            return;
        }

        ServerLevel overworld = sl.getServer().overworld();
        if (sl != overworld) {
            if (activeIsGadget) {
                return;
            }
            event.setCanceled(true);
            event.setCancellationResult(InteractionResult.SUCCESS);
            player.sendSystemMessage(Component.literal("§c维度飞升基站仅可在主世界运行。"));
            return;
        }

        AscensionLedgerData ledger = AscensionLedgerData.get(overworld);
        long nowTick = overworld.getGameTime();
        StationRecord station = ledger.getOrCreateStation(pos, null);
        StationRuntime rt = RUNTIME_STATIONS.computeIfAbsent(pos, k -> new StationRuntime());
        rt.facing = resolveControllerFacing(state);
        rt.lastOwnerUuid = player.getUUID();
        refreshStructureAndClaims(overworld, ledger, station, rt);

        boolean isBuilderMode = activeIsGadget && isMbdGadgetMultiblockBuilderMode(activeStack);
        boolean innerReady = isEffectivelyFormed(rt) || isInnerShellBuilt(overworld, pos, rt.facing);
        GadgetInteractionDecision gadgetDecision = evaluateMbdGadgetRightClick(
            activeIsGadget,
            isBuilderMode,
            player.isCreative(),
            player.isShiftKeyDown(),
            innerReady
        );
        if (gadgetDecision == GadgetInteractionDecision.PASS_THROUGH_TO_MBD2) {
            if (activeIsGadget && isBuilderMode && player.isCreative() && !player.isShiftKeyDown() && !innerReady) {
                PENDING_CREATIVE_INNER_HATCH_FILLS.put(
                    pos,
                    new PendingCreativeHatchFill(rt.facing, player.getUUID(), nowTick)
                );
            }
            return;
        }

        event.setCanceled(true);
        event.setCancellationResult(InteractionResult.SUCCESS);

        if (gadgetDecision == GadgetInteractionDecision.BUILD_CREATIVE_OUTER) {
            PENDING_CREATIVE_INNER_HATCH_FILLS.remove(pos);
            buildCreativeOuterStation(overworld, pos, rt.facing, player, ledger, station, rt, nowTick);
            return;
        }

        // 1. Priority: settle player's unclaimed pending eyes & departure wreckage
        if (settlePlayerPendingClaims(overworld, ledger, player) > 0) {
            return;
        }

        // 2. Sneak right-click: cancel active OPENING/READY rift, or cycle target mode
        if (player.isShiftKeyDown()) {
            if (station.phase == StationPhase.IGNITED_LOCKED) {
                player.sendSystemMessage(Component.literal("§e火箭发射锁定中，暂不可手动关闭裂隙。"));
                return;
            }
            if (station.phase == StationPhase.OPENING || station.phase == StationPhase.READY) {
                handleCancelOrClose(overworld, ledger, station, rt, player, nowTick);
                return;
            }
            if (station.phase == StationPhase.CLOSING || station.phase == StationPhase.COLLAPSING) {
                player.sendSystemMessage(Component.literal("§e裂隙正在收束中。"));
                return;
            }
            cycleStationTarget(overworld, ledger, station, rt, player, null, nowTick);
            return;
        }

        ItemStack held = player.getMainHandItem();

        // 3. Holding a Dimensional Eye
        if (AscensionItems.isDimensionalEye(held)) {
            handleInsertOrSwapEye(overworld, ledger, station, rt, player, held, nowTick);
            return;
        }

        // 4. Active front-altar crafting progress display
        if (station.craftingRecipeId != null) {
            EyeRecipe rec = AscensionConstants.findAltarRecipeById(station.craftingRecipeId);
            if (rec != null) {
                int elapsed = (int) Math.max(0L, nowTick - station.craftingStartTick);
                int pct = Math.min(100, (elapsed * 100) / Math.max(1, rec.durationTicks()));
                player.sendSystemMessage(Component.literal("§b前坛仪式进行中：" + formatItemName(rec.outputItemId()) + " " + pct + "%"));
            }
            return;
        }

        // 5. No eye inserted: if rift is active/closing, show rift status; else try front-altar craft or idle status
        if (station.insertedEyeId == null) {
            if (isRiftOpenPhase(station.phase)) {
                sendChargeOrRiftStatus(player, station, rt, nowTick);
                return;
            }
            if (!tryStartFrontAltarCraft(overworld, ledger, station, rt, player, held, nowTick)) {
                sendStructureOrIdleStatus(player, station, rt);
            }
            return;
        }

        // 6. Eye inserted: extract if not ignited/open, or show status/charge progress
        if (held.isEmpty() && canExtractOrSwapEye(station)) {
            extractInsertedEye(overworld, ledger, station, rt, player, nowTick);
            return;
        }
        sendChargeOrRiftStatus(player, station, rt, nowTick);
    }

    private static void handleBloodAltarRightClick(ServerLevel level, ServerPlayer player, BlockPos altarPos) {
        BlockEntity be = level.getBlockEntity(altarPos);
        if (be == null) return;
        int tier = probeBloodAltarTier(be);
        if (tier < 4) return;
        UUID teamUuid = resolvePlayerTeamUuid(player);
        if (teamUuid == null) return;
        AscensionLedgerData ledger = AscensionLedgerData.get(level);
        if (ledger.recordBloodAltarTier4(teamUuid)) {
            player.sendSystemMessage(Component.literal("§5已为当前队伍登记四级血祭坛认证。"));
        }
    }

    private static int probeBloodAltarTier(BlockEntity be) {
        try {
            Method m = findNoArgMethod(be.getClass(), "getTier", "getCurrentTier");
            if (m != null) {
                Object val = m.invoke(be);
                if (val instanceof Number num) return num.intValue();
                if (val != null) {
                    Method toInt = findNoArgMethod(val.getClass(), "toInt", "getTier", "ordinal");
                    if (toInt != null) {
                        Object n = toInt.invoke(val);
                        if (n instanceof Number num) {
                            return "ordinal".equals(toInt.getName()) ? num.intValue() + 1 : num.intValue();
                        }
                    }
                }
            }
        } catch (Throwable ignored) {
            // Optional NeoVitae reflection failure: fail closed
        }
        return 0;
    }

    // -------------------------------------------------------------------------
    // Block Break Settlement (No Duplicate Drop / Atomic Eye Escrow)
    // -------------------------------------------------------------------------
    private static void onBlockBreak(BlockEvent.BreakEvent event) {
        if (!(event.getLevel() instanceof ServerLevel sl)) return;
        BlockState state = event.getState();
        if (!isStationControllerBlock(state)) return;

        ServerLevel overworld = sl.getServer().overworld();
        if (sl != overworld) return;

        BlockPos pos = event.getPos().immutable();
        AscensionLedgerData ledger = AscensionLedgerData.get(overworld);
        StationRecord station = ledger.getStation(pos);
        StationRuntime rt = RUNTIME_STATIONS.get(pos);
        UUID breakerUuid = event.getPlayer() != null ? event.getPlayer().getUUID()
            : (rt != null ? rt.lastOwnerUuid : null);

        if (station != null) {
            settleBrokenController(overworld, ledger, station, rt, breakerUuid, overworld.getGameTime());
        } else {
            releaseRuntimeClaims(pos);
            clearStationHazardTracking(pos);
            clearStationDeferWarnings(pos);
            RUNTIME_STATIONS.remove(pos);
            broadcastInactiveRift(overworld, pos, pos, Direction.SOUTH);
        }
    }

    private static void notifyCancelPreloads(@Nullable ServerLevel level, @Nullable BlockPos ctrlPos) {
        BiConsumer<ServerLevel, BlockPos> handler = stationCancelPreloadsHandler;
        if (handler != null && ctrlPos != null) {
            try {
                handler.accept(level, ctrlPos.immutable());
            } catch (Throwable t) {
                CurvyMagicMod.LOGGER.warn("AscensionStationService cancel preloads handler failed: {}", t.getMessage());
            }
        }
    }

    @Nullable
    private static VoyageRecord findActiveIgnitedVoyageForStation(
        AscensionLedgerData ledger,
        StationRecord station
    ) {
        if (station.activeVoyageId != null && !station.activeVoyageId.isEmpty()) {
            VoyageRecord v = ledger.getVoyage(station.activeVoyageId);
            if (v != null && v.state == VoyageState.IGNITED) {
                return v;
            }
        }
        if (station.eyeReservedByVoyageId != null
            && !station.eyeReservedByVoyageId.isEmpty()
            && !station.eyeReservedByVoyageId.startsWith(PRE_IGNITION_RESERVE_PREFIX)) {
            VoyageRecord v = ledger.getVoyage(station.eyeReservedByVoyageId);
            if (v != null && v.state == VoyageState.IGNITED) {
                return v;
            }
        }
        for (VoyageRecord v : ledger.getVoyagesInState(VoyageState.IGNITED)) {
            if (station.controllerUuid.equals(v.controllerUuid)) {
                return v;
            }
        }
        return null;
    }

    /**
     * P0 unified broken-controller coordinator used by BOTH {@code onBlockBreak}, heartbeat
     * missing-controller detection, and offline regression tests:
     * triggers {@link #stationBrokenIgnitedAbortHandler} for any active {@link VoyageState#IGNITED}
     * voyage AFTER marking the station destroyed (so source-world recovery never refills the broken slot),
     * then finishes idempotent cleanup via {@link #settleBrokenStationRecord}.
     */
    @Nullable
    public static String settleBrokenControllerRecord(
        AscensionLedgerData ledger,
        StationRecord station,
        @Nullable ServerLevel overworld,
        @Nullable UUID breakerUuid,
        long nowTick
    ) {
        if (ledger == null || station == null) return null;
        BlockPos ctrlPos = station.controllerPos;
        VoyageRecord ignitedVoyage = findActiveIgnitedVoyageForStation(ledger, station);
        if (ignitedVoyage != null) {
            ledger.markStationDestroyed(ctrlPos);
            BrokenIgnitedAbortHandler handler = stationBrokenIgnitedAbortHandler;
            if (handler != null) {
                try {
                    handler.onBrokenStationWithIgnitedVoyage(overworld, ctrlPos.immutable(), ignitedVoyage, breakerUuid);
                } catch (Throwable t) {
                    CurvyMagicMod.LOGGER.warn("AscensionStationService broken ignited abort handler failed: {}", t.getMessage());
                }
            }
        }
        return settleBrokenStationRecord(ledger, station, breakerUuid, nowTick);
    }

    /**
     * Pure offline-testable core of {@link #settleBrokenController}:
     * <ul>
     *   <li>If an active {@link VoyageState#TRANSFERRING} voyage physically holds the eye lock,
     *       detaches the eye onto {@code voyage.detachedLockedEyeId} without emitting a premature
     *       {@link PendingEyeClaim} (settled upon final TRANSFERRING reconciliation).</li>
     *   <li>If a {@link VoyageState#RESERVED}/{@link VoyageState#IGNITED} voyage holds the lock,
     *       aborts, issues at most 1 PendingEyeClaim strictly to {@code voyage.riderUuid} (fallback
     *       {@code station.eyeOwnerUuid}, NEVER {@code breakerUuid}), and releases {@code voyageEnergyHolds}.</li>
     *   <li>If an unreserved eye sits in the slot and an owner UUID is known, issues 1 PendingEyeClaim.</li>
     * </ul>
     *
     * @return the unreserved eye item ID to drop physically in-world ONLY when no owner UUID is known, else {@code null}.
     */
    @Nullable
    public static String settleBrokenStationRecord(
        AscensionLedgerData ledger,
        StationRecord station,
        @Nullable UUID fallbackOwnerUuid,
        long nowTick
    ) {
        BlockPos ctrlPos = station.controllerPos;
        String eyeId = station.insertedEyeId;
        UUID storedEyeOwner = station.eyeOwnerUuid;
        String reservedVoyageId = station.eyeReservedByVoyageId;
        boolean hasRealVoyage = reservedVoyageId != null
            && !reservedVoyageId.startsWith(PRE_IGNITION_RESERVE_PREFIX)
            && ledger.getVoyage(reservedVoyageId) != null;
        VoyageRecord extraIgnited = findActiveIgnitedVoyageForStation(ledger, station);

        // Mark destroyed FIRST so refundEyeOnAbort routes directly to PendingEyeClaim and NEVER refills broken slot
        ledger.markStationDestroyed(ctrlPos);

        String worldDropEyeId = null;
        if (hasRealVoyage) {
            VoyageRecord voyage = ledger.getVoyage(reservedVoyageId);
            if (voyage != null
                && voyage.state == VoyageState.TRANSFERRING
                && voyage.voyageId.equals(station.eyeReservedByVoyageId)) {
                // P0: Detach locked eye onto TRANSFERRING voyage until final reconciliation decides LANDED vs ABORTED.
                String lockedEye = (eyeId != null && !eyeId.isEmpty()) ? eyeId : voyage.eyeItemId;
                if (lockedEye != null && !lockedEye.isEmpty() && !voyage.eyeSettled) {
                    voyage.detachedLockedEyeId = lockedEye;
                }
            } else if (voyage != null && (voyage.state == VoyageState.RESERVED || voyage.state == VoyageState.IGNITED)) {
                boolean wasIgnited = voyage.state == VoyageState.IGNITED;
                ledger.transitionVoyage(reservedVoyageId, VoyageState.ABORTED);
                // Strictly lock eye ownership to voyage.riderUuid (fallback station.eyeOwnerUuid), NEVER breakerUuid.
                UUID lockedOwner = voyage.riderUuid != null ? voyage.riderUuid : storedEyeOwner;
                ledger.refundEyeOnAbort(reservedVoyageId, lockedOwner);
                ledger.releaseVoyageEnergyHold(ctrlPos, reservedVoyageId);
                if (wasIgnited && !voyage.cargoHandedOver && !ledger.hasClaimForVoyage(reservedVoyageId)) {
                    ledger.markPendingSourceRocketRecovery(reservedVoyageId);
                }
            } else if (voyage != null && voyage.state == VoyageState.ABORTED) {
                // Already transitioned by broken ignited handler: ensure energy hold is cleared and unrecovered rocket is queued.
                ledger.releaseVoyageEnergyHold(ctrlPos, reservedVoyageId);
                if (!voyage.cargoHandedOver && !ledger.hasClaimForVoyage(reservedVoyageId)) {
                    ledger.markPendingSourceRocketRecovery(reservedVoyageId);
                }
            }
        } else if (eyeId != null && !eyeId.isEmpty()) {
            UUID unreservedOwner = storedEyeOwner != null ? storedEyeOwner : fallbackOwnerUuid;
            if (unreservedOwner != null) {
                String refundId = "broken_eye:" + station.controllerUuid + ":" + nowTick + ":" + UUID.randomUUID().toString().substring(0, 8);
                ledger.recordBrokenStationUnreservedEye(refundId, unreservedOwner, eyeId, ctrlPos);
            } else {
                worldDropEyeId = eyeId;
            }
        }

        if (extraIgnited != null && !extraIgnited.voyageId.equals(reservedVoyageId)) {
            ledger.transitionVoyage(extraIgnited.voyageId, VoyageState.ABORTED);
            UUID lockedOwner = extraIgnited.riderUuid != null ? extraIgnited.riderUuid : storedEyeOwner;
            ledger.refundEyeOnAbort(extraIgnited.voyageId, lockedOwner);
            ledger.releaseVoyageEnergyHold(ctrlPos, extraIgnited.voyageId);
            if (!extraIgnited.cargoHandedOver && !ledger.hasClaimForVoyage(extraIgnited.voyageId)) {
                ledger.markPendingSourceRocketRecovery(extraIgnited.voyageId);
            }
        }

        station.releaseReservedEnergy();
        station.closingRouteIndex = -1;
        station.closingStartLengthFrac = 1.0;
        station.closingStartOpenFrac = 1.0;
        station.riftRouteLocked = false;
        station.maintenanceBufferTicks = 0;
        station.maintenanceUnstable = false;
        station.insertedEyeId = null;
        station.eyeOwnerUuid = null;
        station.eyeReservedByVoyageId = null;
        station.activeVoyageId = null;
        station.selectedTarget = null;
        station.phase = StationPhase.IDLE;
        station.phaseStartTick = nowTick;
        ledger.setDirty();
        return worldDropEyeId;
    }

    private static void settleBrokenController(
        ServerLevel overworld,
        AscensionLedgerData ledger,
        StationRecord station,
        @Nullable StationRuntime rt,
        @Nullable UUID fallbackOwnerUuid,
        long nowTick
    ) {
        BlockPos ctrlPos = station.controllerPos;
        Direction facing = rt != null ? rt.facing : Direction.SOUTH;
        BlockPos originPos = AscensionGeometry.originFromController(ctrlPos, facing);

        // Cancel front-altar crafting cleanly without touching pedestal items
        clearCraftingState(ledger, station, rt);

        // P2: Immediately cancel any unignited RESERVED preloads bound to this controller.
        notifyCancelPreloads(overworld, ctrlPos);

        releaseRuntimeClaims(ctrlPos);
        clearStationHazardTracking(ctrlPos);
        clearStationDeferWarnings(ctrlPos);
        RUNTIME_STATIONS.remove(ctrlPos);

        UUID effectiveOwner = fallbackOwnerUuid != null ? fallbackOwnerUuid : (rt != null ? rt.lastOwnerUuid : null);
        String worldDropEyeId = settleBrokenControllerRecord(ledger, station, overworld, effectiveOwner, nowTick);
        if (worldDropEyeId != null) {
            dropItemAbove(overworld, ctrlPos, createItemStack(worldDropEyeId, 1));
        }

        broadcastInactiveRift(overworld, ctrlPos, originPos, facing);
    }

    private static void routeUnreservedEyeToPendingClaim(
        AscensionLedgerData ledger,
        StationRecord station,
        BlockPos originPos,
        Direction facing,
        UUID ownerUuid,
        String eyeId,
        long nowTick
    ) {
        String refundId = "broken_eye:" + station.controllerUuid + ":" + nowTick + ":" + UUID.randomUUID().toString().substring(0, 8);
        ledger.recordBrokenStationUnreservedEye(refundId, ownerUuid, eyeId, station.controllerPos);
    }

    // -------------------------------------------------------------------------
    // C2S Station Action Handler (AscensionNetwork.actionHandler)
    // -------------------------------------------------------------------------
    public static void handleStationAction(ServerPlayer player, StationActionPayload payload) {
        if (player == null || payload == null) return;
        ServerLevel sl = player.serverLevel();
        ServerLevel overworld = sl.getServer().overworld();
        if (sl != overworld) return;

        BlockPos ctrlPos = payload.ctrlPos().immutable();
        if (!overworld.isLoaded(ctrlPos)) return;
        BlockState state = overworld.getBlockState(ctrlPos);
        if (!isStationControllerBlock(state)) return;

        AscensionLedgerData ledger = AscensionLedgerData.get(overworld);
        long nowTick = overworld.getGameTime();
        StationRecord station = ledger.getOrCreateStation(ctrlPos, null);
        StationRuntime rt = RUNTIME_STATIONS.computeIfAbsent(ctrlPos, k -> new StationRuntime());
        rt.facing = resolveControllerFacing(state);
        rt.lastOwnerUuid = player.getUUID();
        refreshStructureAndClaims(overworld, ledger, station, rt);

        switch (payload.actionType()) {
            case AscensionNetwork.ACTION_CYCLE_TARGET ->
                cycleStationTarget(overworld, ledger, station, rt, player, payload.targetDimId(), nowTick);
            case AscensionNetwork.ACTION_TOGGLE_ORBIT ->
                toggleOrbitTarget(overworld, ledger, station, rt, player, nowTick);
            case AscensionNetwork.ACTION_TOGGLE_STATION_BUILD ->
                toggleStationBuildTarget(overworld, ledger, station, rt, player, nowTick);
            case AscensionNetwork.ACTION_START_ALTAR_CRAFT ->
                tryStartFrontAltarCraft(overworld, ledger, station, rt, player, player.getMainHandItem(), nowTick);
            case AscensionNetwork.ACTION_CANCEL_OR_CLOSE ->
                handleCancelOrClose(overworld, ledger, station, rt, player, nowTick);
            case AscensionNetwork.ACTION_CLAIM_PENDING ->
                settlePlayerPendingClaims(overworld, ledger, player);
            default -> {
                // Unknown action ignored
            }
        }
    }

    // -------------------------------------------------------------------------
    // Pending Claims Settlement (PendingEyeClaim + WreckageClaim)
    // -------------------------------------------------------------------------
    private static int settlePlayerPendingClaims(ServerLevel overworld, AscensionLedgerData ledger, ServerPlayer player) {
        UUID playerUuid = player.getUUID();
        int settledCount = 0;
        boolean anyPartial = false;

        List<PendingEyeClaim> eyes = ledger.getUnclaimedPendingEyes(playerUuid);
        for (PendingEyeClaim claim : eyes) {
            ItemStack stack = createItemStack(claim.eyeItemId, 1);
            if (stack.isEmpty()) continue;
            if (player.getInventory().getSlotWithRemainingSpace(stack) < 0 && player.getInventory().getFreeSlot() < 0) {
                anyPartial = true;
                continue;
            }
            PendingEyeClaim locked = ledger.claimPendingEyeOnce(playerUuid, claim.voyageId);
            if (locked == null) continue;
            giveOrDropToPlayer(player, stack);
            settledCount++;
        }

        List<WreckageClaim> wrecks = ledger.getUnclaimedWreckageForPlayer(playerUuid);
        for (WreckageClaim claim : wrecks) {
            List<ItemStack> items = deserializeInventoryTag(overworld, claim.tenSlotInventoryTag);
            if (items.isEmpty()) {
                ledger.updateWreckageClaimRemaining(playerUuid, claim.voyageId, true, new ListTag());
                settledCount++;
                continue;
            }
            ListTag remaining = new ListTag();
            int movedThisClaim = 0;
            for (ItemStack item : items) {
                if (item.isEmpty()) continue;
                ItemStack toGive = item.copy();
                player.getInventory().add(toGive);
                if (toGive.getCount() < item.getCount()) {
                    movedThisClaim++;
                }
                if (!toGive.isEmpty()) {
                    Tag saved = toGive.saveOptional(overworld.registryAccess());
                    if (saved instanceof CompoundTag ct && !ct.isEmpty()) {
                        remaining.add(ct);
                    }
                }
            }
            if (movedThisClaim > 0 || remaining.isEmpty()) {
                ledger.updateWreckageClaimRemaining(playerUuid, claim.voyageId, true, remaining);
                settledCount++;
            }
            if (!remaining.isEmpty()) {
                anyPartial = true;
            }
        }

        if (settledCount > 0 && anyPartial) {
            player.sendSystemMessage(Component.literal("§e已领取部分待领物品，剩余物品已保留，清理背包后可再次右键领取。"));
        } else if (settledCount > 0) {
            player.sendSystemMessage(Component.literal("§a已领取待领维度之眼与出发点残骸共 " + settledCount + " 项。"));
        } else if (anyPartial) {
            player.sendSystemMessage(Component.literal("§e背包已满，请清理空间后再次右键基站领取待领物品。"));
            return 1;
        }
        return settledCount;
    }

    // -------------------------------------------------------------------------
    // Eye Slot & Target Selection Operations
    // -------------------------------------------------------------------------
    private static boolean canExtractOrSwapEye(StationRecord station) {
        if (station.phase == StationPhase.OPENING
            || station.phase == StationPhase.READY
            || station.phase == StationPhase.IGNITED_LOCKED
            || station.phase == StationPhase.CLOSING
            || station.phase == StationPhase.COLLAPSING) {
            return false;
        }
        return station.eyeReservedByVoyageId == null;
    }

    private static void handleInsertOrSwapEye(
        ServerLevel overworld,
        AscensionLedgerData ledger,
        StationRecord station,
        StationRuntime rt,
        ServerPlayer player,
        ItemStack held,
        long nowTick
    ) {
        if (station.craftingRecipeId != null) {
            player.sendSystemMessage(Component.literal("§e前坛仪式进行中，暂不可插入维度之眼。"));
            return;
        }

        String newEyeId = BuiltInRegistries.ITEM.getKey(held.getItem()).toString();
        RouteSpec route = AscensionConstants.findRouteByEye(newEyeId);
        if (route == null) return;

        // 11.3 R7: After first departure leaves READY rift open with empty eye slot, allow re-inserting
        // the SAME eye type directly without 15s reopen; reject switching to a different eye while open.
        if (station.phase == StationPhase.READY && station.insertedEyeId == null && station.riftRouteLocked) {
            RouteSpec lockedRoute = resolveEffectiveRoute(station);
            if (lockedRoute == null && station.closingRouteIndex >= 0) {
                lockedRoute = AscensionConstants.findRouteByIndex(station.closingRouteIndex);
            }
            if (lockedRoute != null && lockedRoute.eyeId().equals(newEyeId)) {
                if (!player.getAbilities().instabuild) {
                    held.shrink(1);
                }
                station.insertedEyeId = newEyeId;
                station.eyeOwnerUuid = player.getUUID();
                station.eyeReservedByVoyageId = null;
                if (station.selectedTarget == null || station.selectedTarget.isEmpty()) {
                    station.selectedTarget = lockedRoute.dimension();
                }
                ledger.setDirty();
                emitEyeResonanceEffects(overworld, station, rt, lockedRoute, true);
                LaunchEnergyReadiness readiness = evaluateLaunchEnergyReadiness(station, lockedRoute, lockedRoute.minTier());
                if (readiness.isReadyToLaunch()) {
                    player.sendSystemMessage(Component.literal("§a已装入同种维度之眼，已满足最低阶发射能量，实际护盾魔源按箭阶另计"));
                } else {
                    player.sendSystemMessage(Component.literal("§e已装入同种维度之眼，当前仍需补足本班航费、20.0s 缓冲及护盾魔源后方可发射"));
                }
                syncRiftIfNeeded(overworld, station, rt, nowTick, true);
                return;
            }
            player.sendSystemMessage(Component.literal("§e当前裂隙已锁定目标，请先潜行右键收缝后再更换其他维度之眼。"));
            return;
        }

        if (station.phase == StationPhase.IGNITED_LOCKED) {
            player.sendSystemMessage(Component.literal("§e火箭发射锁定中，暂不可更换维度之眼。"));
            return;
        }
        if (station.insertedEyeId != null && !canExtractOrSwapEye(station)) {
            player.sendSystemMessage(Component.literal("§e请先收束当前裂隙后再更换维度之眼。"));
            return;
        }
        if (station.insertedEyeId == null && station.phase != StationPhase.IDLE) {
            player.sendSystemMessage(Component.literal("§e请等待裂隙收束后再插入维度之眼。"));
            return;
        }

        String previousEyeId = station.insertedEyeId;
        if (!player.getAbilities().instabuild) {
            held.shrink(1);
        }
        if (previousEyeId != null) {
            giveOrDropToPlayer(player, createItemStack(previousEyeId, 1));
        }

        station.releaseReservedEnergy();
        station.insertedEyeId = newEyeId;
        station.eyeOwnerUuid = player.getUUID();
        station.selectedTarget = route.dimension();
        station.eyeReservedByVoyageId = null;
        station.activeVoyageId = null;
        rt.holdInEyeLoaded = false;
        station.phase = isEffectivelyFormed(rt) && rt.lastStructure.stage().meetsRequirement(route.stage())
            ? StationPhase.CHARGING
            : StationPhase.EYE_LOADED;
        station.phaseStartTick = nowTick;
        ledger.setDirty();

        emitEyeResonanceEffects(overworld, station, rt, route, true);
        player.sendSystemMessage(Component.literal("§b已装入" + route.eyeLabel() + "，目标：" + formatTargetLabel(station.selectedTarget)));
        syncRiftIfNeeded(overworld, station, rt, nowTick, true);
    }

    private static void extractInsertedEye(
        ServerLevel overworld,
        AscensionLedgerData ledger,
        StationRecord station,
        StationRuntime rt,
        ServerPlayer player,
        long nowTick
    ) {
        String eyeId = station.insertedEyeId;
        if (eyeId == null) return;
        RouteSpec route = AscensionConstants.findRouteByEye(eyeId);

        station.releaseReservedEnergy();
        station.closingRouteIndex = -1;
        station.insertedEyeId = null;
        station.eyeOwnerUuid = null;
        station.selectedTarget = null;
        station.eyeReservedByVoyageId = null;
        station.activeVoyageId = null;
        rt.holdInEyeLoaded = false;
        station.phase = StationPhase.IDLE;
        station.phaseStartTick = nowTick;
        ledger.setDirty();

        giveOrDropToPlayer(player, createItemStack(eyeId, 1));
        emitEyeResonanceEffects(overworld, station, rt, route, false);
        String label = route != null ? route.eyeLabel() : formatItemName(eyeId);
        player.sendSystemMessage(Component.literal("§e已取出" + label + "。"));
        syncRiftIfNeeded(overworld, station, rt, nowTick, true);
    }

    private static void emitEyeResonanceEffects(
        ServerLevel overworld,
        StationRecord station,
        StationRuntime rt,
        @Nullable RouteSpec route,
        boolean inserted
    ) {
        // Eye socket local coordinates (0, 5.2, 18), i.e., 2.2 blocks directly above controller (0, 3, 18).
        double cx = station.controllerPos.getX() + 0.5;
        double cy = station.controllerPos.getY() + 2.2;
        double cz = station.controllerPos.getZ() + 0.5;

        int routeIdx = route != null ? route.index() : 0;
        Vector3f rgb = routePrimaryColorRgb(routeIdx);
        DustParticleOptions dust = new DustParticleOptions(rgb, 1.15f);

        int count = 24;
        double radius = inserted ? 0.85 : 0.65;
        for (int i = 0; i < count; i++) {
            double angle = (Math.PI * 2.0 * i) / count;
            double px = cx + Math.cos(angle) * radius;
            double pz = cz + Math.sin(angle) * radius;
            overworld.sendParticles(dust, px, cy, pz, 1, 0.0, 0.02, 0.0, 0.0);
        }

        float pitchOffset = Math.max(0, Math.min(6, routeIdx)) * 0.05f;
        if (inserted) {
            overworld.playSound(null, cx, cy, cz, SoundEvents.BEACON_ACTIVATE, SoundSource.BLOCKS, 0.45f, 0.95f + pitchOffset);
            overworld.playSound(null, cx, cy, cz, SoundEvents.AMETHYST_BLOCK_CHIME, SoundSource.BLOCKS, 0.65f, 1.0f + pitchOffset);
        } else {
            overworld.playSound(null, cx, cy, cz, SoundEvents.AMETHYST_BLOCK_CHIME, SoundSource.BLOCKS, 0.55f, 0.78f + pitchOffset);
        }
    }

    private static Vector3f routePrimaryColorRgb(int routeIdx) {
        return switch (routeIdx) {
            case 0 -> new Vector3f(1.000f, 0.451f, 0.216f); // Nether #ff7337
            case 1 -> new Vector3f(0.753f, 0.475f, 1.000f); // End #c079ff
            case 2 -> new Vector3f(0.459f, 0.780f, 1.000f); // Moon #75c7ff
            case 3 -> new Vector3f(1.000f, 0.278f, 0.392f); // Mars #ff4764
            case 4 -> new Vector3f(1.000f, 0.659f, 0.141f); // Venus #ffa824
            case 5 -> new Vector3f(0.341f, 0.961f, 0.804f); // Mercury #57f5cd
            case 6 -> new Vector3f(0.451f, 0.569f, 1.000f); // Glacio #7391ff
            default -> new Vector3f(0.750f, 0.850f, 1.000f);
        };
    }

    private static List<String> buildTargetChoicesForEye(@Nullable String eyeId) {
        RouteSpec route = AscensionConstants.findRouteByEye(eyeId);
        if (route == null) return List.of();
        List<String> choices = new ArrayList<>();
        choices.add(route.dimension());
        for (OrbitSpec orbit : AscensionConstants.findOrbitsByEye(eyeId)) {
            choices.add(orbit.dimension());
            choices.add(STATION_BUILD_PREFIX + orbit.dimension());
        }
        return choices;
    }

    private static void cycleStationTarget(
        ServerLevel overworld,
        AscensionLedgerData ledger,
        StationRecord station,
        StationRuntime rt,
        ServerPlayer player,
        @Nullable String explicitTarget,
        long nowTick
    ) {
        if (station.insertedEyeId == null) {
            player.sendSystemMessage(Component.literal("§e请先插入维度之眼。"));
            return;
        }
        if (station.phase == StationPhase.OPENING
            || station.phase == StationPhase.READY
            || station.phase == StationPhase.IGNITED_LOCKED
            || station.phase == StationPhase.CLOSING
            || station.phase == StationPhase.COLLAPSING) {
            player.sendSystemMessage(Component.literal("§e裂隙开启或收束期间不可切换目标，请先潜行右键收缝。"));
            return;
        }
        List<String> choices = buildTargetChoicesForEye(station.insertedEyeId);
        if (choices.isEmpty()) return;

        String nextTarget;
        if (explicitTarget != null && choices.contains(explicitTarget)) {
            nextTarget = explicitTarget;
        } else {
            int curIdx = station.selectedTarget != null ? choices.indexOf(station.selectedTarget) : -1;
            nextTarget = choices.get((curIdx + 1) % choices.size());
        }

        station.selectedTarget = nextTarget;
        ledger.setDirty();
        int minTier = resolveMinRocketTier(nextTarget, station.insertedEyeId);
        player.sendSystemMessage(Component.literal("§b目标切换：" + formatTargetLabel(nextTarget) + "，最低 " + minTier + " 阶火箭"));
        syncRiftIfNeeded(overworld, station, rt, nowTick, true);
    }

    private static void toggleOrbitTarget(
        ServerLevel overworld,
        AscensionLedgerData ledger,
        StationRecord station,
        StationRuntime rt,
        ServerPlayer player,
        long nowTick
    ) {
        if (station.insertedEyeId == null) return;
        if (isRiftOpenPhase(station.phase)) {
            player.sendSystemMessage(Component.literal("§e裂隙开启或收束期间不可切换目标，请先潜行右键收缝。"));
            return;
        }
        RouteSpec route = AscensionConstants.findRouteByEye(station.insertedEyeId);
        List<OrbitSpec> orbits = AscensionConstants.findOrbitsByEye(station.insertedEyeId);
        if (route == null || orbits.isEmpty()) return;

        String curDim = extractTargetDimension(station.selectedTarget);
        String nextTarget;
        if (AscensionConstants.findOrbitByDimension(curDim) != null) {
            nextTarget = route.dimension();
        } else {
            nextTarget = orbits.get(0).dimension();
        }
        station.selectedTarget = nextTarget;
        ledger.setDirty();
        player.sendSystemMessage(Component.literal("§b目标切换：" + formatTargetLabel(nextTarget)));
        syncRiftIfNeeded(overworld, station, rt, nowTick, true);
    }

    private static void toggleStationBuildTarget(
        ServerLevel overworld,
        AscensionLedgerData ledger,
        StationRecord station,
        StationRuntime rt,
        ServerPlayer player,
        long nowTick
    ) {
        if (station.insertedEyeId == null) return;
        if (isRiftOpenPhase(station.phase)) {
            player.sendSystemMessage(Component.literal("§e裂隙开启或收束期间不可切换目标，请先潜行右键收缝。"));
            return;
        }
        List<OrbitSpec> orbits = AscensionConstants.findOrbitsByEye(station.insertedEyeId);
        if (orbits.isEmpty()) return;

        String cur = station.selectedTarget;
        String curDim = extractTargetDimension(cur);
        OrbitSpec matchedOrbit = AscensionConstants.findOrbitByDimension(curDim);
        if (matchedOrbit == null) {
            matchedOrbit = orbits.get(0);
            station.selectedTarget = STATION_BUILD_PREFIX + matchedOrbit.dimension();
        } else if (isStationBuildTarget(cur)) {
            station.selectedTarget = matchedOrbit.dimension();
        } else {
            station.selectedTarget = STATION_BUILD_PREFIX + matchedOrbit.dimension();
        }
        ledger.setDirty();
        player.sendSystemMessage(Component.literal("§b目标切换：" + formatTargetLabel(station.selectedTarget)));
        syncRiftIfNeeded(overworld, station, rt, nowTick, true);
    }

    /**
     * 11.3 R7: Transitions an active OPENING/READY/IGNITED_LOCKED station into CLOSING (100t stitch)
     * or COLLAPSING (20t sudden collapse), capturing real opening progress so mid-open cancellation
     * never snaps or rewinds.
     */
    public static boolean beginClosingFromCurrentState(
        AscensionLedgerData ledger,
        StationRecord station,
        long nowTick,
        boolean collapsing
    ) {
        if (ledger == null || station == null) return false;
        if (station.phase == StationPhase.CLOSING || station.phase == StationPhase.COLLAPSING) {
            return false;
        }
        if (station.phase != StationPhase.OPENING
            && station.phase != StationPhase.READY
            && station.phase != StationPhase.IGNITED_LOCKED) {
            return false;
        }

        RouteSpec route = resolveEffectiveRoute(station);
        if (route != null) {
            station.closingRouteIndex = route.index();
        }
        if (station.phase == StationPhase.OPENING) {
            double elapsed = Math.max(0.0, nowTick - station.phaseStartTick);
            station.closingStartLengthFrac = AscensionGeometry.computeOpeningGrowthFraction(elapsed);
            station.closingStartOpenFrac = AscensionGeometry.computeOpeningHeightFactor(elapsed);
        } else {
            station.closingStartLengthFrac = 1.0;
            station.closingStartOpenFrac = 1.0;
        }
        station.releaseReservedEnergy();
        releasePreIgnitionReservation(station);
        station.phase = collapsing ? StationPhase.COLLAPSING : StationPhase.CLOSING;
        station.phaseStartTick = nowTick;
        station.windowEndTick = 0L;
        station.maintenanceUnstable = collapsing;
        if (collapsing) {
            station.maintenanceBufferTicks = 0;
        }
        ledger.setDirty();
        return true;
    }

    /** Pure offline-testable opening cancel state transition shared by {@link #handleCancelOrClose}. */
    public static boolean cancelOpeningForRecord(
        AscensionLedgerData ledger,
        StationRecord station,
        long nowTick
    ) {
        if (ledger == null || station == null) return false;
        if (station.phase != StationPhase.OPENING && station.phase != StationPhase.READY) {
            return false;
        }
        return beginClosingFromCurrentState(ledger, station, nowTick, false);
    }

    private static void handleCancelOrClose(
        ServerLevel overworld,
        AscensionLedgerData ledger,
        StationRecord station,
        StationRuntime rt,
        ServerPlayer player,
        long nowTick
    ) {
        if (station.craftingRecipeId != null) {
            clearCraftingState(ledger, station, rt);
            player.sendSystemMessage(Component.literal("§e已中止前坛仪式。"));
            return;
        }
        if (cancelOpeningForRecord(ledger, station, nowTick)) {
            rt.holdInEyeLoaded = station.insertedEyeId != null && !station.insertedEyeId.isEmpty();
            // P2: Immediately cancel unignited RESERVED preloads for this controller.
            notifyCancelPreloads(overworld, station.controllerPos);
            player.sendSystemMessage(Component.literal("§e裂隙正在缝合，未使用的航次能量与维度之眼已保留在基站"));
            syncRiftIfNeeded(overworld, station, rt, nowTick, true);
        }
    }

    // -------------------------------------------------------------------------
    // Two-Stage Structure Validation, LaunchPad PART Probe & Exclusivity
    // -------------------------------------------------------------------------
    private static void refreshStructureAndClaims(
        ServerLevel overworld,
        AscensionLedgerData ledger,
        StationRecord station,
        StationRuntime rt
    ) {
        BlockPos ctrlPos = station.controllerPos;
        BlockProbe blockProbe = createLiveBlockProbe(overworld);
        LaunchPadPartProbe padProbe = createLiveLaunchPadPartProbe(overworld);

        StructureCheckResult result = AscensionGeometry.checkStructure(
            ctrlPos,
            rt.facing,
            overworld.getMinBuildHeight(),
            overworld.getMaxBuildHeight(),
            blockProbe,
            padProbe
        );

        rt.lastStructure = result;
        rt.exclusivityConflict = null;

        if (!result.isFormed()) {
            releaseClaimsForStation(ledger, station);
            return;
        }

        ExclusivityResult excl = AscensionGeometry.checkExclusivity(
            ledger.getClaimedHatchesExcluding(ctrlPos),
            ledger.getClaimedPadsExcluding(ctrlPos),
            result.discoveredHatches(),
            result.launchpadAllPositions()
        );
        if (!excl.allowed()) {
            rt.exclusivityConflict = excl.reason() != null ? excl.reason() : "仓口或发射台已被另一座基站占用";
            releaseClaimsForStation(ledger, station);
            return;
        }

        ExclusivityResult claimed = ledger.claimStationComponents(
            ctrlPos,
            result.discoveredHatches(),
            result.launchpadAllPositions()
        );
        if (!claimed.allowed()) {
            rt.exclusivityConflict = claimed.reason() != null ? claimed.reason() : "仓口或发射台冲突";
            releaseClaimsForStation(ledger, station);
            return;
        }

        updateRuntimeClaimMaps(ctrlPos, result.discoveredHatches(), result.launchpadAllPositions());
    }

    private static boolean isEffectivelyFormed(@Nullable StationRuntime rt) {
        return rt != null && rt.lastStructure != null && rt.lastStructure.isFormed() && rt.exclusivityConflict == null;
    }

    private static void releaseClaimsForStation(AscensionLedgerData ledger, StationRecord station) {
        releaseRuntimeClaims(station.controllerPos);
        if (!station.claimedHatchPositions.isEmpty() || !station.claimedPadPositions.isEmpty()) {
            station.claimedHatchPositions.clear();
            station.claimedPadPositions.clear();
            ledger.setDirty();
        }
    }

    private static void releaseRuntimeClaims(BlockPos ctrlPos) {
        CLAIMED_HATCHES.entrySet().removeIf(e -> ctrlPos.equals(e.getValue()));
        CLAIMED_PADS.entrySet().removeIf(e -> ctrlPos.equals(e.getValue()));
    }

    private static void updateRuntimeClaimMaps(BlockPos ctrlPos, List<BlockPos> hatches, List<BlockPos> pads) {
        releaseRuntimeClaims(ctrlPos);
        for (BlockPos hp : hatches) {
            CLAIMED_HATCHES.put(hp.asLong(), ctrlPos);
        }
        for (BlockPos pp : pads) {
            CLAIMED_PADS.put(pp.asLong(), ctrlPos);
        }
    }

    public static BlockProbe createLiveBlockProbe(ServerLevel level) {
        return new BlockProbe() {
            @Override
            public String getBlockId(BlockPos pos) {
                if (!level.isLoaded(pos)) return "cmnh:unloaded";
                return AscensionStationService.getBlockId(level.getBlockState(pos));
            }

            @Override
            public boolean isAir(BlockPos pos) {
                if (!level.isLoaded(pos)) return false;
                return level.getBlockState(pos).isAir();
            }

            @Override
            public boolean hasFluid(BlockPos pos) {
                if (!level.isLoaded(pos)) return true;
                return !level.getFluidState(pos).isEmpty();
            }

            @Override
            public boolean isClearanceObstructed(BlockPos pos) {
                if (!level.isLoaded(pos)) return true;
                BlockState st = level.getBlockState(pos);
                if (!st.isAir()) return true;
                if (!st.getFluidState().isEmpty()) return true;
                return !st.getCollisionShape(level, pos).isEmpty();
            }
        };
    }

    public static LaunchPadPartProbe createLiveLaunchPadPartProbe(ServerLevel level) {
        return pos -> {
            if (!level.isLoaded(pos)) return null;
            BlockState state = level.getBlockState(pos);
            if (!AscensionConstants.LAUNCH_PAD_ID.equals(getBlockId(state))) {
                return null;
            }
            return readLaunchPadPartOffset(state);
        };
    }

    @Nullable
    private static int[] readLaunchPadPartOffset(BlockState state) {
        Property<?> partProp = resolveLaunchPadPartProperty(state);
        if (partProp == null || !state.hasProperty(partProp)) {
            return null;
        }
        Object value = state.getValue(partProp);
        if (value == null) return null;

        // Try native LaunchPadPartProperty methods xOffset() / yOffset()
        try {
            Method xm = findNoArgMethod(value.getClass(), "xOffset", "getXOffset");
            Method ym = findNoArgMethod(value.getClass(), "yOffset", "getYOffset");
            if (xm != null && ym != null) {
                Object xv = xm.invoke(value);
                Object yv = ym.invoke(value);
                if (xv instanceof Number xn && yv instanceof Number yn) {
                    return new int[]{xn.intValue(), yn.intValue()};
                }
            }
        } catch (Throwable ignored) {
            // Fall through to exact 9-value enum name mapping
        }

        String name = value instanceof Enum<?> e ? e.name() : value.toString();
        return mapLaunchPadPartName(name);
    }

    @Nullable
    private static Property<?> resolveLaunchPadPartProperty(BlockState state) {
        if (!launchPadPropResolved) {
            launchPadPropResolved = true;
            try {
                Class<?> cls = Class.forName("earth.terrarium.adastra.common.blocks.LaunchPadBlock");
                Field f = cls.getField("PART");
                Object prop = f.get(null);
                if (prop instanceof Property<?> p) {
                    cachedLaunchPadPartProp = p;
                }
            } catch (Throwable ignored) {
                cachedLaunchPadPartProp = null;
            }
        }
        if (cachedLaunchPadPartProp != null && state.hasProperty(cachedLaunchPadPartProp)) {
            return cachedLaunchPadPartProp;
        }
        for (Property<?> p : state.getProperties()) {
            if ("part".equalsIgnoreCase(p.getName())) {
                return p;
            }
        }
        return null;
    }

    /**
     * P1: Returns {@code true} ONLY when {@code state} is an {@code ad_astra:launch_pad} block
     * whose native {@code part} property equals {@code CENTER} (rejecting edge parts like
     * {@code bottom}, {@code top}, {@code left}, {@code right}, etc.).
     */
    public static boolean isLaunchPadCenterState(@Nullable BlockState state) {
        if (state == null) return false;
        if (!AscensionConstants.LAUNCH_PAD_ID.equals(getBlockId(state))) return false;
        Property<?> partProp = resolveLaunchPadPartProperty(state);
        if (partProp == null || !state.hasProperty(partProp)) return false;
        Object val = state.getValue(partProp);
        return val != null && "CENTER".equalsIgnoreCase(String.valueOf(val).trim());
    }

    @Nullable
    private static int[] mapLaunchPadPartName(@Nullable String rawName) {
        if (rawName == null) return null;
        return switch (rawName.trim().toUpperCase(Locale.ROOT)) {
            case "TOP_LEFT" -> new int[]{1, -1};
            case "TOP" -> new int[]{1, 0};
            case "TOP_RIGHT" -> new int[]{1, 1};
            case "LEFT" -> new int[]{0, -1};
            case "CENTER" -> new int[]{0, 0};
            case "RIGHT" -> new int[]{0, 1};
            case "BOTTOM_LEFT" -> new int[]{-1, -1};
            case "BOTTOM" -> new int[]{-1, 0};
            case "BOTTOM_RIGHT" -> new int[]{-1, 1};
            default -> null;
        };
    }

    // -------------------------------------------------------------------------
    // Per-Tick 3-Energy Extraction (16 Hatches: 12 Single + 4 Starlight Input Assemblies)
    // -------------------------------------------------------------------------
    /** 35s pre-open maintenance precharge window (15s OPENING + 20s full buffer = 700 ticks). */
    public static final int PREOPEN_PRECHARGE_MAINT_TICKS = AscensionConstants.OPEN_TICKS + AscensionConstants.MAINTENANCE_BUFFER_TICKS;

    /**
     * 0.19.1 P0 pure target calculation for per-tick energy extraction:
     * <ul>
     *   <li>{@code EYE_LOADED / CHARGING}: allows precharging up to {@code tripCost + 700t (35s)}
     *       maintenance (+ max shield Source) so an externally disconnected station can open for 15s
     *       and land on a full 20s (400t) buffer immediately.</li>
     *   <li>{@code OPENING / READY / IGNITED_LOCKED}: targets {@code unreservedTrip + 400t buffer +
     *       nextTickMaintenanceDelta} (+ shield Source) so after the same-tick maintenance deduction
     *       the net available balance hits exact 400t (20.0s) under sustained supply and drops below
     *       400t immediately on any 1-tick supply interruption.</li>
     * </ul>
     */
    public static long[] computePeriodicEnergyTargets(
        @Nullable StationRecord station,
        @Nullable RouteSpec route,
        boolean stageMeetsRoute
    ) {
        if (station == null
            || station.phase == StationPhase.CLOSING
            || station.phase == StationPhase.COLLAPSING) {
            return new long[]{0L, 0L, 0L};
        }

        if (station.phase == StationPhase.EYE_LOADED
            || station.phase == StationPhase.CHARGING
            || station.phase == StationPhase.OPENING
            || station.phase == StationPhase.READY
            || station.phase == StationPhase.IGNITED_LOCKED) {
            if (route == null || !stageMeetsRoute) {
                return new long[]{0L, 0L, 0L};
            }
            long shieldPrecharge = AscensionConstants.getShieldActivationSource(AscensionConstants.MAX_ROCKET_TIER);
            long tripNeedFe = station.reservedFe >= route.feCost() ? 0L : route.feCost();
            long tripNeedMana = station.reservedMana >= route.manaCost() ? 0L : route.manaCost();
            long tripNeedSource = station.reservedSource >= route.sourceCost() ? 0L : route.sourceCost();

            if (station.phase == StationPhase.EYE_LOADED || station.phase == StationPhase.CHARGING) {
                long preFe = AscensionConstants.computeMaintenanceCumulativeCost(PREOPEN_PRECHARGE_MAINT_TICKS, route.feCost());
                long preMana = AscensionConstants.computeMaintenanceCumulativeCost(PREOPEN_PRECHARGE_MAINT_TICKS, route.manaCost());
                long preSource = AscensionConstants.computeMaintenanceCumulativeCost(PREOPEN_PRECHARGE_MAINT_TICKS, route.sourceCost());
                return new long[]{
                    tripNeedFe + preFe,
                    tripNeedMana + preMana,
                    tripNeedSource + preSource + shieldPrecharge
                };
            }

            long bufFe = AscensionConstants.computeMaintenanceBufferRequired(route.feCost());
            long bufMana = AscensionConstants.computeMaintenanceBufferRequired(route.manaCost());
            long bufSource = AscensionConstants.computeMaintenanceBufferRequired(route.sourceCost());
            MaintenanceTickCharge nextDelta = station.computeNextMaintenanceTickDelta(
                route.dimension(),
                route.feCost(),
                route.manaCost(),
                route.sourceCost()
            );
            return new long[]{
                tripNeedFe + bufFe + nextDelta.feDelta(),
                tripNeedMana + bufMana + nextDelta.manaDelta(),
                tripNeedSource + bufSource + nextDelta.sourceDelta() + shieldPrecharge
            };
        }

        if (station.craftingRecipeId != null) {
            EyeRecipe rec = AscensionConstants.findAltarRecipeById(station.craftingRecipeId);
            if (rec != null && rec.requiresEnergy()) {
                return new long[]{rec.feCost(), rec.manaCost(), rec.sourceCost()};
            }
        } else if (station.phase == StationPhase.IDLE) {
            return new long[]{
                AscensionConstants.BLOOD_RECIPE_RAW_DEMONITE.feCost(),
                AscensionConstants.BLOOD_RECIPE_RAW_DEMONITE.manaCost(),
                AscensionConstants.BLOOD_RECIPE_RAW_DEMONITE.sourceCost()
            };
        }
        return new long[]{0L, 0L, 0L};
    }

    private static void extractPeriodicEnergies(
        ServerLevel overworld,
        AscensionLedgerData ledger,
        StationRecord station,
        StationRuntime rt
    ) {
        if (station.phase == StationPhase.CLOSING || station.phase == StationPhase.COLLAPSING) {
            return;
        }
        RouteSpec route = resolveEffectiveRoute(station);
        if (route == null && station.closingRouteIndex >= 0) {
            route = AscensionConstants.findRouteByIndex(station.closingRouteIndex);
        }
        boolean stageOk = route != null && rt.lastStructure != null && rt.lastStructure.stage().meetsRequirement(route.stage());
        long[] targets = computePeriodicEnergyTargets(station, route, stageOk);
        if (targets[0] <= 0L && targets[1] <= 0L && targets[2] <= 0L) {
            return;
        }
        extractHatchesUpTo(overworld, ledger, station, rt, targets[0], targets[1], targets[2]);
    }

    private static void extractHatchesUpTo(
        ServerLevel overworld,
        AscensionLedgerData ledger,
        StationRecord station,
        StationRuntime rt,
        long targetFe,
        long targetMana,
        long targetSource
    ) {
        if (rt.lastStructure == null || rt.exclusivityConflict != null) return;
        long needFe = Math.max(0L, targetFe - station.getAvailableFe());
        long needMana = Math.max(0L, targetMana - station.getAvailableMana());
        long needSource = Math.max(0L, targetSource - station.getAvailableSource());
        if (needFe <= 0L && needMana <= 0L && needSource <= 0L) return;

        Set<Long> visitedPos = new LinkedHashSet<>();
        for (BlockPos hatchPos : rt.lastStructure.discoveredHatches()) {
            long posKey = hatchPos.asLong();
            if (!visitedPos.add(posKey)) continue;
            if (!overworld.isLoaded(hatchPos)) continue;
            BlockPos claimOwner = CLAIMED_HATCHES.get(posKey);
            if (claimOwner != null && !station.controllerPos.equals(claimOwner)) continue;

            String blockId = getBlockId(overworld.getBlockState(hatchPos));
            Set<HatchKind> kinds = AscensionConstants.classifyHatchKinds(blockId);
            if (kinds.isEmpty()) continue;
            boolean isAssembly = AscensionConstants.isInputAssembly(blockId);

            // Module A: Three independent if branches (never else-if) so Starlight Input Assemblies
            // feed energy_in, mana_in, and source_in in the same tick without touching item_in/fluid_in.
            if (kinds.contains(HatchKind.ENERGY) && needFe > 0L) {
                long drained = extractFeFromHatch(overworld, hatchPos, needFe, isAssembly);
                if (drained > 0L) {
                    long deposited = ledger.depositEnergy(station.controllerPos, drained);
                    needFe = Math.max(0L, needFe - deposited);
                }
            }
            if (kinds.contains(HatchKind.MANA) && needMana > 0L) {
                long drained = extractManaFromHatch(overworld, hatchPos, needMana, isAssembly);
                if (drained > 0L) {
                    long deposited = ledger.depositMana(station.controllerPos, drained);
                    needMana = Math.max(0L, needMana - deposited);
                }
            }
            if (kinds.contains(HatchKind.SOURCE) && needSource > 0L) {
                long drained = extractSourceFromHatch(overworld, hatchPos, needSource, isAssembly);
                if (drained > 0L) {
                    long deposited = ledger.depositSource(station.controllerPos, drained);
                    needSource = Math.max(0L, needSource - deposited);
                }
            }
        }
    }

    private static long extractFeFromHatch(ServerLevel level, BlockPos pos, long maxWant, boolean traitOnly) {
        if (maxWant <= 0L) return 0L;
        BlockEntity be = level.getBlockEntity(pos);
        if (be == null || be.isRemoved()) return 0L;

        int stepCap = (int) Math.min(Integer.MAX_VALUE, maxWant);

        // 1. MBD2 trait "energy_in" (SpaceMultiblockEngine-compatible)
        Object trait = getMbdTrait(be, "energy_in");
        if (trait != null) {
            Object storage = getFieldValue(trait, "storage");
            if (storage instanceof IEnergyStorage es) {
                int canTake = Math.max(0, es.extractEnergy(stepCap, true));
                if (canTake <= 0) return 0L;
                int taken = Math.max(0, es.extractEnergy(Math.min(stepCap, canTake), false));
                if (taken > 0) {
                    markMbdTraitDirty(trait, be);
                }
                return taken;
            }
        }
        if (traitOnly) {
            return 0L;
        }

        // 2. Standard NeoForge IEnergyStorage capability fallback (single hatches only)
        IEnergyStorage cap = level.getCapability(Capabilities.EnergyStorage.BLOCK, pos, null);
        if (cap != null) {
            int canTake = Math.max(0, cap.extractEnergy(stepCap, true));
            if (canTake <= 0) return 0L;
            int taken = Math.max(0, cap.extractEnergy(Math.min(stepCap, canTake), false));
            if (taken > 0) be.setChanged();
            return taken;
        }
        return 0L;
    }

    private static long extractManaFromHatch(ServerLevel level, BlockPos pos, long maxWant, boolean traitOnly) {
        if (maxWant <= 0L) return 0L;
        BlockEntity be = level.getBlockEntity(pos);
        if (be == null || be.isRemoved()) return 0L;

        int need = (int) Math.min(Integer.MAX_VALUE, maxWant);

        // 1. MBD2 trait "mana_in" FluidTankCapabilityTrait (accepts curvy_magic:mana and botania:mana)
        Object trait = getMbdTrait(be, "mana_in");
        if (trait != null) {
            Object storagesObj = getFieldValue(trait, "storages");
            if (storagesObj instanceof Object[] tanks && tanks.length > 0) {
                int totalDrained = 0;
                int rem = need;
                for (Object tank : tanks) {
                    if (rem <= 0 || tank == null) break;
                    int drained = drainManaFromSingleTank(tank, rem);
                    if (drained > 0) {
                        totalDrained += drained;
                        rem -= drained;
                    }
                }
                if (totalDrained > 0) {
                    invokeNoArgSafe(trait, "onContentsChanged");
                    markMbdTraitDirty(trait, be);
                }
                return totalDrained;
            }
        }
        // Strictly forbid falling back to generic IFluidHandler / fluid_in on Starlight Input Assemblies!
        if (traitOnly) {
            return 0L;
        }

        // 2. Standard NeoForge IFluidHandler capability fallback (single hatches only)
        IFluidHandler fh = level.getCapability(Capabilities.FluidHandler.BLOCK, pos, null);
        if (fh != null) {
            int totalDrained = 0;
            int rem = need;
            for (int i = 0; i < fh.getTanks() && rem > 0; i++) {
                FluidStack cur = fh.getFluidInTank(i);
                if (!isAcceptedManaFluid(cur)) continue;
                FluidStack sim = fh.drain(cur.copyWithAmount(rem), IFluidHandler.FluidAction.SIMULATE);
                if (!isAcceptedManaFluid(sim) || sim.getAmount() <= 0) continue;
                FluidStack got = fh.drain(cur.copyWithAmount(Math.min(rem, sim.getAmount())), IFluidHandler.FluidAction.EXECUTE);
                if (isAcceptedManaFluid(got) && got.getAmount() > 0) {
                    totalDrained += got.getAmount();
                    rem -= got.getAmount();
                }
            }
            if (totalDrained > 0) be.setChanged();
            return totalDrained;
        }
        return 0L;
    }

    private static int drainManaFromSingleTank(Object tank, int need) {
        if (tank instanceof IFluidHandler fh) {
            if (fh.getTanks() <= 0) return 0;
            FluidStack cur = fh.getFluidInTank(0);
            if (!isAcceptedManaFluid(cur)) return 0;
            FluidStack sim = fh.drain(cur.copyWithAmount(need), IFluidHandler.FluidAction.SIMULATE);
            if (!isAcceptedManaFluid(sim) || sim.getAmount() <= 0) return 0;
            FluidStack got = fh.drain(cur.copyWithAmount(Math.min(need, sim.getAmount())), IFluidHandler.FluidAction.EXECUTE);
            return (isAcceptedManaFluid(got) && got.getAmount() > 0) ? got.getAmount() : 0;
        }
        try {
            Method getFluid = findNoArgMethod(tank.getClass(), "getFluid");
            Method drain = tank.getClass().getMethod("drain", FluidStack.class, IFluidHandler.FluidAction.class);
            if (getFluid == null) return 0;
            Object curObj = getFluid.invoke(tank);
            if (!(curObj instanceof FluidStack cur) || !isAcceptedManaFluid(cur)) return 0;
            Object simObj = drain.invoke(tank, cur.copyWithAmount(need), IFluidHandler.FluidAction.SIMULATE);
            if (!(simObj instanceof FluidStack sim) || !isAcceptedManaFluid(sim) || sim.getAmount() <= 0) return 0;
            Object gotObj = drain.invoke(tank, cur.copyWithAmount(Math.min(need, sim.getAmount())), IFluidHandler.FluidAction.EXECUTE);
            if (gotObj instanceof FluidStack got && isAcceptedManaFluid(got) && got.getAmount() > 0) {
                return got.getAmount();
            }
        } catch (Throwable ignored) {
            // Skip incompatible tank object
        }
        return 0;
    }

    private static boolean isAcceptedManaFluid(@Nullable FluidStack stack) {
        if (stack == null || stack.isEmpty()) return false;
        if (!stack.getComponentsPatch().isEmpty()) return false;
        if (CurvyMagicMod.isManaFluid(stack)) return true;
        ResourceLocation id = BuiltInRegistries.FLUID.getKey(stack.getFluid());
        return id != null && BOTANIA_MANA_FLUID_ID.equals(id.toString());
    }

    private static long extractSourceFromHatch(ServerLevel level, BlockPos pos, long maxWant, boolean traitOnly) {
        if (maxWant <= 0L) return 0L;
        BlockEntity be = level.getBlockEntity(pos);
        if (be == null || be.isRemoved()) return 0L;

        int need = (int) Math.min(Integer.MAX_VALUE, maxWant);

        // 1. MBD2 trait "source_in" SourceStorageCapabilityTrait
        Object trait = getMbdTrait(be, "source_in");
        if (trait != null) {
            Object storage = getFieldValue(trait, "storage");
            if (storage != null) {
                int taken = extractFromSourceStorage(storage, need);
                if (taken > 0) {
                    markMbdTraitDirty(trait, be);
                }
                return taken;
            }
        }
        // Strictly forbid falling back to generic BE/IFluidHandler on Starlight Input Assemblies!
        if (traitOnly) {
            return 0L;
        }

        // 2. Fallback: direct Source methods on BlockEntity (single hatches only)
        int beTaken = extractFromSourceStorage(be, need);
        if (beTaken > 0) {
            be.setChanged();
            return beTaken;
        }

        // 3. Fallback: virtual source fluid capability (single hatches only)
        IFluidHandler fh = level.getCapability(Capabilities.FluidHandler.BLOCK, pos, null);
        if (fh != null) {
            int totalDrained = 0;
            int rem = need;
            for (int i = 0; i < fh.getTanks() && rem > 0; i++) {
                FluidStack cur = fh.getFluidInTank(i);
                if (!CurvyMagicMod.isSourceFluid(cur) || !cur.getComponentsPatch().isEmpty()) continue;
                FluidStack sim = fh.drain(cur.copyWithAmount(rem), IFluidHandler.FluidAction.SIMULATE);
                if (!CurvyMagicMod.isSourceFluid(sim) || sim.getAmount() <= 0) continue;
                FluidStack got = fh.drain(cur.copyWithAmount(Math.min(rem, sim.getAmount())), IFluidHandler.FluidAction.EXECUTE);
                if (CurvyMagicMod.isSourceFluid(got) && got.getAmount() > 0) {
                    totalDrained += got.getAmount();
                    rem -= got.getAmount();
                }
            }
            if (totalDrained > 0) be.setChanged();
            return totalDrained;
        }
        return 0L;
    }

    private static int extractFromSourceStorage(Object storage, int need) {
        if (storage == null || need <= 0) return 0;
        try {
            Method getSource = findNoArgMethod(storage.getClass(), "getSource");
            Method extract = storage.getClass().getMethod("extractSource", int.class, boolean.class);
            int stored = getSource != null && getSource.invoke(storage) instanceof Number n ? Math.max(0, n.intValue()) : need;
            int cap = Math.min(need, stored);
            if (cap <= 0) return 0;
            Object simObj = extract.invoke(storage, cap, true);
            int canTake = simObj instanceof Number sn ? Math.max(0, Math.min(cap, sn.intValue())) : 0;
            if (canTake <= 0) return 0;
            Object gotObj = extract.invoke(storage, canTake, false);
            return gotObj instanceof Number gn ? Math.max(0, Math.min(canTake, gn.intValue())) : 0;
        } catch (Throwable ignored) {
            return 0;
        }
    }

    // -------------------------------------------------------------------------
    // 11.3 R7 Maintenance Accounting, 20s Buffer & Collapse State Machine
    // -------------------------------------------------------------------------
    public static int computeEquivalentBufferTicks(@Nullable StationRecord station, @Nullable RouteSpec route) {
        if (station == null || route == null) {
            return 0;
        }
        int tFe = computeSingleResourceBufferTicks(station.getAvailableFe(), route.feCost());
        int tMana = computeSingleResourceBufferTicks(station.getAvailableMana(), route.manaCost());
        int tSource = computeSingleResourceBufferTicks(station.getAvailableSource(), route.sourceCost());
        return Math.min(tFe, Math.min(tMana, tSource));
    }

    private static int computeSingleResourceBufferTicks(long avail, long perTrip) {
        if (perTrip <= 0L) {
            return AscensionConstants.MAINTENANCE_BUFFER_TICKS;
        }
        if (avail <= 0L) {
            return 0;
        }
        long fullBuf = AscensionConstants.computeMaintenanceBufferRequired(perTrip);
        if (avail >= fullBuf) {
            return AscensionConstants.MAINTENANCE_BUFFER_TICKS;
        }
        long ticks = (avail * AscensionConstants.MAINTENANCE_PERIOD_TICKS) / perTrip;
        return (int) Math.max(0L, Math.min(AscensionConstants.MAINTENANCE_BUFFER_TICKS - 1, ticks));
    }

    public static byte computeInstabilityLevel(@Nullable StationPhase phase, int bufferTicks) {
        if (phase == StationPhase.COLLAPSING) {
            return AscensionNetwork.INSTABILITY_COLLAPSING;
        }
        if (phase != StationPhase.OPENING
            && phase != StationPhase.READY
            && phase != StationPhase.IGNITED_LOCKED) {
            return AscensionNetwork.INSTABILITY_NORMAL;
        }
        if (bufferTicks <= 0) {
            return phase == StationPhase.IGNITED_LOCKED
                ? AscensionNetwork.INSTABILITY_CRITICAL
                : AscensionNetwork.INSTABILITY_COLLAPSING;
        }
        if (bufferTicks <= AscensionConstants.INSTABILITY_CRITICAL_TICKS) {
            return AscensionNetwork.INSTABILITY_CRITICAL;
        }
        if (bufferTicks <= AscensionConstants.INSTABILITY_WARNING_TICKS) {
            return AscensionNetwork.INSTABILITY_WARNING;
        }
        return AscensionNetwork.INSTABILITY_NORMAL;
    }

    public static boolean hasFullMaintenanceBuffer(@Nullable StationRecord station, @Nullable RouteSpec route) {
        if (station == null || route == null) {
            return false;
        }
        return station.getAvailableFe() >= AscensionConstants.computeMaintenanceBufferRequired(route.feCost())
            && station.getAvailableMana() >= AscensionConstants.computeMaintenanceBufferRequired(route.manaCost())
            && station.getAvailableSource() >= AscensionConstants.computeMaintenanceBufferRequired(route.sourceCost());
    }

    /**
     * 0.19.2 P1-2: Unified read-only launch readiness evaluator accounting for unreserved trip cost
     * (0 when already reserved on first flight; full single-trip cost on second-flight reload),
     * full 20.0s (400t) maintenance buffer remaining after trip reservation, and tiered shield
     * activation Source ({@code rocketTier <= 0} defaults to {@code route.minTier()}).
     */
    public static LaunchEnergyReadiness evaluateLaunchEnergyReadiness(
        @Nullable StationRecord station,
        @Nullable RouteSpec route,
        int rocketTier
    ) {
        if (station == null || route == null) {
            return new LaunchEnergyReadiness(false, false, false, 0L, 0L, 0L, 0L, 0L, 0L, 0L, 0);
        }
        int effTier = rocketTier > 0 ? rocketTier : route.minTier();
        long minShieldSource = AscensionConstants.getShieldActivationSource(effTier);

        long unreservedTripFe = Math.max(0L, route.feCost() - Math.max(0L, station.reservedFe));
        long unreservedTripMana = Math.max(0L, route.manaCost() - Math.max(0L, station.reservedMana));
        long unreservedTripSource = Math.max(0L, route.sourceCost() - Math.max(0L, station.reservedSource));

        long bufFe = AscensionConstants.computeMaintenanceBufferRequired(route.feCost());
        long bufMana = AscensionConstants.computeMaintenanceBufferRequired(route.manaCost());
        long bufSource = AscensionConstants.computeMaintenanceBufferRequired(route.sourceCost());

        long availFe = station.getAvailableFe();
        long availMana = station.getAvailableMana();
        long availSource = station.getAvailableSource();

        boolean hasUnreservedTrip = availFe >= unreservedTripFe
            && availMana >= unreservedTripMana
            && availSource >= unreservedTripSource;

        long remFe = Math.max(0L, availFe - unreservedTripFe);
        long remMana = Math.max(0L, availMana - unreservedTripMana);
        long remSource = Math.max(0L, availSource - unreservedTripSource);

        boolean hasFullBuffer = remFe >= bufFe && remMana >= bufMana && remSource >= bufSource;
        int effBufTicks = Math.min(
            computeSingleResourceBufferTicks(remFe, route.feCost()),
            Math.min(
                computeSingleResourceBufferTicks(remMana, route.manaCost()),
                computeSingleResourceBufferTicks(remSource, route.sourceCost())
            )
        );
        boolean hasMinShieldSource = remSource >= bufSource + minShieldSource;

        long reqTotalFe = unreservedTripFe + bufFe;
        long reqTotalMana = unreservedTripMana + bufMana;
        long reqTotalSource = unreservedTripSource + bufSource + minShieldSource;

        return new LaunchEnergyReadiness(
            hasUnreservedTrip,
            hasFullBuffer,
            hasMinShieldSource,
            unreservedTripFe,
            unreservedTripMana,
            unreservedTripSource,
            reqTotalFe,
            reqTotalMana,
            reqTotalSource,
            minShieldSource,
            effBufTicks
        );
    }

    private static boolean hasMaintenanceSupplyForNextTick(@Nullable StationRecord station, @Nullable RouteSpec route) {
        if (station == null || route == null) {
            return false;
        }
        MaintenanceTickCharge next = station.computeNextMaintenanceTickDelta(
            route.dimension(),
            route.feCost(),
            route.manaCost(),
            route.sourceCost()
        );
        return station.getAvailableFe() >= next.feDelta()
            && station.getAvailableMana() >= next.manaDelta()
            && station.getAvailableSource() >= next.sourceDelta();
    }

    /**
     * Pure offline-testable 1-tick maintenance accounting core (spec 11.3 R7):
     * deducts exact {@code ceil(k * perTrip / 1200)} step deltas simultaneously across FE/Mana/Source
     * strictly from unreserved/unheld available balances (never touching {@code reserved*},
     * {@code voyageEnergyHolds}, or {@code voyageShieldSourceHolds}). Updates {@code maintenanceBufferTicks}
     * and instability status; triggers {@code enteredCollapsing=true} on shortfall outside
     * {@code IGNITED_LOCKED} protection.
     */
    public static MaintenanceTickResult tickMaintenanceAccounting(
        @Nullable StationRecord station,
        @Nullable RouteSpec route,
        boolean ignitionLocked
    ) {
        if (station == null || route == null) {
            return new MaintenanceTickResult(false, false, 0L, 0L, 0L, 0, AscensionNetwork.INSTABILITY_COLLAPSING, !ignitionLocked);
        }
        String routeKey = route.dimension();
        MaintenanceTickCharge delta = station.computeNextMaintenanceTickDelta(
            routeKey,
            route.feCost(),
            route.manaCost(),
            route.sourceCost()
        );
        boolean canPay = station.getAvailableFe() >= delta.feDelta()
            && station.getAvailableMana() >= delta.manaDelta()
            && station.getAvailableSource() >= delta.sourceDelta();

        if (!canPay) {
            station.maintenanceBufferTicks = 0;
            station.maintenanceUnstable = true;
            if (ignitionLocked) {
                return new MaintenanceTickResult(true, false, 0L, 0L, 0L, 0, AscensionNetwork.INSTABILITY_CRITICAL, false);
            }
            return new MaintenanceTickResult(false, false, 0L, 0L, 0L, 0, AscensionNetwork.INSTABILITY_COLLAPSING, true);
        }

        station.accountFe = Math.max(0L, station.accountFe - delta.feDelta());
        station.accountMana = Math.max(0L, station.accountMana - delta.manaDelta());
        station.accountSource = Math.max(0L, station.accountSource - delta.sourceDelta());
        station.applyMaintenanceTickDelta(routeKey, route.feCost(), route.manaCost(), route.sourceCost());
        station.maintenanceAccountedTicks++;

        int bufTicks = computeEquivalentBufferTicks(station, route);
        station.maintenanceBufferTicks = bufTicks;
        byte instab = computeInstabilityLevel(station.phase, bufTicks);
        station.maintenanceUnstable = instab != AscensionNetwork.INSTABILITY_NORMAL;

        return new MaintenanceTickResult(
            true,
            true,
            delta.feDelta(),
            delta.manaDelta(),
            delta.sourceDelta(),
            bufTicks,
            instab,
            false
        );
    }

    // -------------------------------------------------------------------------
    // Station Phase State Machine
    // -------------------------------------------------------------------------
    private static void tickStationPhase(
        ServerLevel overworld,
        AscensionLedgerData ledger,
        StationRecord station,
        StationRuntime rt,
        long nowTick
    ) {
        boolean formed = isEffectivelyFormed(rt);
        RouteSpec route = resolveEffectiveRoute(station);
        if (route == null && station.closingRouteIndex >= 0) {
            route = AscensionConstants.findRouteByIndex(station.closingRouteIndex);
        }

        switch (station.phase) {
            case IDLE -> {
                if (station.insertedEyeId != null) {
                    station.phase = StationPhase.EYE_LOADED;
                    station.phaseStartTick = nowTick;
                    ledger.setDirty();
                }
            }
            case EYE_LOADED -> {
                if (station.insertedEyeId == null || route == null) {
                    station.releaseReservedEnergy();
                    rt.holdInEyeLoaded = false;
                    station.phase = StationPhase.IDLE;
                    station.phaseStartTick = nowTick;
                    ledger.setDirty();
                    return;
                }
                if (!rt.holdInEyeLoaded && formed && rt.lastStructure.stage().meetsRequirement(route.stage())) {
                    station.phase = StationPhase.CHARGING;
                    station.phaseStartTick = nowTick;
                    ledger.setDirty();
                    tryTransitionChargingToOpening(overworld, ledger, station, rt, route, nowTick);
                }
            }
            case CHARGING -> {
                if (station.insertedEyeId == null || route == null) {
                    station.releaseReservedEnergy();
                    rt.holdInEyeLoaded = false;
                    station.phase = StationPhase.IDLE;
                    station.phaseStartTick = nowTick;
                    ledger.setDirty();
                    return;
                }
                if (!formed || !rt.lastStructure.stage().meetsRequirement(route.stage())) {
                    station.releaseReservedEnergy();
                    station.phase = StationPhase.EYE_LOADED;
                    station.phaseStartTick = nowTick;
                    ledger.setDirty();
                    return;
                }
                tryTransitionChargingToOpening(overworld, ledger, station, rt, route, nowTick);
            }
            case OPENING -> {
                if (!formed || station.insertedEyeId == null || route == null) {
                    beginClosingFromCurrentState(ledger, station, nowTick, false);
                    rt.holdInEyeLoaded = station.insertedEyeId != null && !station.insertedEyeId.isEmpty();
                    notifyCancelPreloads(overworld, station.controllerPos);
                    syncRiftIfNeeded(overworld, station, rt, nowTick, true);
                    return;
                }
                MaintenanceTickResult maint = tickMaintenanceAccounting(station, route, false);
                if (maint.enteredCollapsing()) {
                    beginClosingFromCurrentState(ledger, station, nowTick, true);
                    rt.holdInEyeLoaded = station.insertedEyeId != null && !station.insertedEyeId.isEmpty();
                    notifyCancelPreloads(overworld, station.controllerPos);
                    syncRiftIfNeeded(overworld, station, rt, nowTick, true);
                    return;
                }
                if (nowTick - station.phaseStartTick >= AscensionConstants.OPEN_TICKS) {
                    station.phase = StationPhase.READY;
                    station.phaseStartTick = nowTick;
                    station.windowEndTick = 0L; // 11.3 R7 always-open steady state
                    ledger.setDirty();
                    syncRiftIfNeeded(overworld, station, rt, nowTick, true);
                } else {
                    ledger.setDirty();
                }
            }
            case READY -> {
                if (tickReadyAutoClosing(overworld, ledger, station, formed, nowTick)) {
                    rt.holdInEyeLoaded = station.insertedEyeId != null && !station.insertedEyeId.isEmpty();
                    syncRiftIfNeeded(overworld, station, rt, nowTick, true);
                    return;
                }
                if (route == null) {
                    beginClosingFromCurrentState(ledger, station, nowTick, false);
                    notifyCancelPreloads(overworld, station.controllerPos);
                    syncRiftIfNeeded(overworld, station, rt, nowTick, true);
                    return;
                }
                MaintenanceTickResult maint = tickMaintenanceAccounting(station, route, false);
                if (maint.enteredCollapsing()) {
                    beginClosingFromCurrentState(ledger, station, nowTick, true);
                    rt.holdInEyeLoaded = station.insertedEyeId != null && !station.insertedEyeId.isEmpty();
                    notifyCancelPreloads(overworld, station.controllerPos);
                    syncRiftIfNeeded(overworld, station, rt, nowTick, true);
                    return;
                }
                ledger.setDirty();
            }
            case IGNITED_LOCKED -> {
                VoyageRecord activeVoyage = station.activeVoyageId != null ? ledger.getVoyage(station.activeVoyageId) : null;
                boolean voyagePastOrigin = activeVoyage != null && isVoyagePastOriginCommit(activeVoyage.state);
                if (!formed) {
                    if (voyagePastOrigin) {
                        releaseLockedStationUiOnly(overworld, ledger, station, rt, activeVoyage, nowTick);
                    } else {
                        abortStationForIntegrityLoss(overworld, ledger, station, rt, nowTick);
                    }
                    return;
                }
                if (route != null) {
                    tickMaintenanceAccounting(station, route, true);
                    ledger.setDirty();
                }
                if (station.windowEndTick > 0L && nowTick >= station.windowEndTick) {
                    if (voyagePastOrigin) {
                        // P0-3 / P1-1: Never abort TRANSFERRING/LANDED/RECOVERING/SETTLED or clear voyageEnergyHolds.
                        releaseLockedStationUiOnly(overworld, ledger, station, rt, activeVoyage, nowTick);
                    } else {
                        // P1-3: Delegate RESERVED/IGNITED timeout recovery to AscensionFlightService when bound.
                        BiConsumer<ServerLevel, VoyageRecord> timeoutHandler = stationIgnitionTimeoutHandler;
                        if (activeVoyage != null && timeoutHandler != null) {
                            try {
                                timeoutHandler.accept(overworld, activeVoyage);
                            } catch (Throwable t) {
                                CurvyMagicMod.LOGGER.warn("AscensionStationService ignition timeout handler failed: {}", t.getMessage());
                            }
                            if (station.phase != StationPhase.IGNITED_LOCKED) {
                                return;
                            }
                        }
                        boolean consumed = false;
                        String vid = activeVoyage != null ? activeVoyage.voyageId : station.activeVoyageId;
                        if (activeVoyage != null) {
                            consumed = activeVoyage.eyeConsumed;
                            if (activeVoyage.state == VoyageState.RESERVED || activeVoyage.state == VoyageState.IGNITED) {
                                ledger.transitionVoyage(activeVoyage.voyageId, VoyageState.ABORTED);
                            }
                        }
                        onVoyageSettledOrAborted(overworld, station.controllerPos, vid, consumed, nowTick);
                    }
                }
            }
            case CLOSING, COLLAPSING -> {
                if (advanceClosingPhaseIfReady(ledger, station, nowTick)) {
                    rt.holdInEyeLoaded = station.phase == StationPhase.EYE_LOADED;
                    syncRiftIfNeeded(overworld, station, rt, nowTick, true);
                }
            }
        }
    }

    /**
     * P2 pure helper shared by {@link StationPhase#READY} tick and offline regression tests:
     * transitions READY -> CLOSING on structure loss OR un-locked missing eye (11.3 R7 retires
     * the legacy 1200t fixed window when {@code windowEndTick == 0}) and cancels RESERVED preloads.
     */
    public static boolean tickReadyAutoClosing(
        @Nullable ServerLevel overworld,
        AscensionLedgerData ledger,
        StationRecord station,
        boolean formed,
        long nowTick
    ) {
        if (ledger == null || station == null || station.phase != StationPhase.READY) {
            return false;
        }
        boolean structureLost = !formed || (station.insertedEyeId == null && !station.riftRouteLocked);
        boolean windowExpired = station.windowEndTick > 0L && nowTick >= station.windowEndTick;
        if (!structureLost && !windowExpired) {
            return false;
        }
        beginClosingFromCurrentState(ledger, station, nowTick, false);
        notifyCancelPreloads(overworld, station.controllerPos);
        return true;
    }

    /**
     * Pure closing/collapsing advancement used by both runtime tick and offline regression tests:
     * finishes 100-tick CLOSING or 20-tick COLLAPSING, clears {@code closingRouteIndex = -1} and
     * {@code riftRouteLocked = false}, preserves {@code voyageEnergyHolds} / {@code voyageShieldSourceHolds},
     * and transitions to {@link StationPhase#EYE_LOADED} (eye still in slot) or {@link StationPhase#IDLE}.
     */
    public static boolean advanceClosingPhaseIfReady(
        AscensionLedgerData ledger,
        StationRecord station,
        long nowTick
    ) {
        if (station == null
            || (station.phase != StationPhase.CLOSING && station.phase != StationPhase.COLLAPSING)) {
            return false;
        }
        int requiredTicks = station.phase == StationPhase.COLLAPSING
            ? AscensionConstants.COLLAPSE_TICKS
            : AscensionConstants.CLOSE_TICKS;
        if (nowTick - station.phaseStartTick < requiredTicks) {
            return false;
        }
        // Release ONLY transient unattached opening reservation; NEVER clear voyageEnergyHolds/voyageShieldSourceHolds!
        station.releaseReservedEnergy();
        releasePreIgnitionReservation(station);
        station.closingRouteIndex = -1;
        station.closingStartLengthFrac = 1.0;
        station.closingStartOpenFrac = 1.0;
        station.riftRouteLocked = false;
        station.maintenanceBufferTicks = 0;
        station.maintenanceUnstable = false;
        if (station.insertedEyeId != null && !station.insertedEyeId.isEmpty()) {
            station.phase = StationPhase.EYE_LOADED;
        } else {
            station.selectedTarget = null;
            station.phase = StationPhase.IDLE;
        }
        station.phaseStartTick = nowTick;
        station.windowEndTick = 0L;
        ledger.setDirty();
        return true;
    }

    private static void tryTransitionChargingToOpening(
        ServerLevel overworld,
        AscensionLedgerData ledger,
        StationRecord station,
        StationRuntime rt,
        RouteSpec route,
        long nowTick
    ) {
        // 11.3 R7: Pre-open requires full trip cost + full 20s (400t) maintenance buffer
        long bufFe = AscensionConstants.computeMaintenanceBufferRequired(route.feCost());
        long bufMana = AscensionConstants.computeMaintenanceBufferRequired(route.manaCost());
        long bufSource = AscensionConstants.computeMaintenanceBufferRequired(route.sourceCost());
        if (station.getAvailableFe() < route.feCost() + bufFe
            || station.getAvailableMana() < route.manaCost() + bufMana
            || station.getAvailableSource() < route.sourceCost() + bufSource) {
            return;
        }

        // 11.3 R7: Defer opening without consuming eye if any survival/adventure player stands within 6 blocks of the anticipated rift surface
        BlockPos origin = AscensionGeometry.originFromController(station.controllerPos, rt.facing);
        List<ServerPlayer> nearby = findSurvivalPlayersNearRift(
            overworld, origin, rt.facing, FULL_READY_RIFT_COLUMNS, AscensionConstants.RIFT_WARNING_DISTANCE
        );
        if (!nearby.isEmpty()) {
            for (ServerPlayer sp : nearby) {
                if (shouldEmitDeferWarning(sp.getUUID(), station.controllerPos, nowTick, 60L)) {
                    sp.displayClientMessage(Component.literal("§c裂隙即将展开，请先离开上方 6 格危险区域"), true);
                }
            }
            return;
        }

        if (!station.reserveEnergyForOpening(route.feCost(), route.manaCost(), route.sourceCost())) {
            return;
        }
        station.closingRouteIndex = route.index();
        station.closingStartLengthFrac = 1.0;
        station.closingStartOpenFrac = 1.0;
        station.riftRouteLocked = false;
        station.maintenanceBufferTicks = computeEquivalentBufferTicks(station, route);
        station.maintenanceUnstable = false;
        station.eyeReservedByVoyageId = PRE_IGNITION_RESERVE_PREFIX + nowTick;
        station.seed = computeRiftSeed(station.controllerPos, nowTick);
        station.phase = StationPhase.OPENING;
        station.phaseStartTick = nowTick;
        station.windowEndTick = 0L;
        ledger.setDirty();
        syncRiftIfNeeded(overworld, station, rt, nowTick, true);
    }

    // -------------------------------------------------------------------------
    // 11.3 R7 72-Column Rift Surface Bare-Contact Hazard & 6-Block Proximity Warning
    // -------------------------------------------------------------------------
    public static DamageSource createRiftContactDamageSource(ServerLevel level) {
        try {
            var opt = level.registryAccess()
                .registryOrThrow(Registries.DAMAGE_TYPE)
                .getHolder(RIFT_CONTACT_DAMAGE_KEY);
            if (opt.isPresent()) {
                return new DamageSource(opt.get());
            }
        } catch (Throwable ignored) {
            // Fall back to non-invulnerability-bypassing magic damage
        }
        return level.damageSources().magic();
    }

    private static List<ServerPlayer> findSurvivalPlayersNearRift(
        ServerLevel overworld,
        BlockPos origin,
        Direction facing,
        List<RiftColumnQuad> columns,
        double maxDist
    ) {
        if (columns == null || columns.isEmpty()) return List.of();
        double cx = origin.getX() + 0.5;
        double cy = origin.getY() + AscensionConstants.FLIGHT_PLANE_OFFSET_Y;
        double cz = origin.getZ() + 0.5;
        double scanSq = RIFT_HAZARD_SCAN_RADIUS * RIFT_HAZARD_SCAN_RADIUS;
        List<ServerPlayer> out = new ArrayList<>();
        for (ServerPlayer sp : overworld.players()) {
            if (!sp.isAlive() || sp.isRemoved() || sp.isCreative() || sp.isSpectator()) continue;
            if (sp.distanceToSqr(cx, cy, cz) > scanSq) continue;
            double d = AscensionGeometry.distanceToRiftSurface(origin, facing, columns, sp.getBoundingBox().getCenter());
            if (d <= maxDist) {
                out.add(sp);
            }
        }
        return out;
    }

    private static void tickRiftSurfaceHazard(
        ServerLevel overworld,
        AscensionLedgerData ledger,
        StationRecord station,
        StationRuntime rt,
        long nowTick
    ) {
        double elapsed = Math.max(0.0, nowTick - station.phaseStartTick);
        List<RiftColumnQuad> lethalCols = AscensionGeometry.buildActiveRiftSurfaceColumns(
            station.phase,
            elapsed,
            station.closingStartLengthFrac,
            station.closingStartOpenFrac
        );
        List<RiftColumnQuad> warnCols = !lethalCols.isEmpty()
            ? lethalCols
            : (station.phase == StationPhase.OPENING && elapsed >= 230.0 ? FULL_READY_RIFT_COLUMNS : List.of());

        if (warnCols.isEmpty()) {
            clearStationHazardTracking(station.controllerPos);
            return;
        }

        BlockPos origin = AscensionGeometry.originFromController(station.controllerPos, rt.facing);
        double cx = origin.getX() + 0.5;
        double cy = origin.getY() + AscensionConstants.FLIGHT_PLANE_OFFSET_Y;
        double cz = origin.getZ() + 0.5;
        double scanSq = RIFT_HAZARD_SCAN_RADIUS * RIFT_HAZARD_SCAN_RADIUS;

        UUID authorizedRiderUuid = null;
        UUID authorizedRocketUuid = null;
        if (station.phase == StationPhase.IGNITED_LOCKED && station.activeVoyageId != null) {
            VoyageRecord activeVoyage = ledger.getVoyage(station.activeVoyageId);
            if (activeVoyage != null) {
                authorizedRiderUuid = activeVoyage.riderUuid;
                authorizedRocketUuid = activeVoyage.rocketUuid;
            }
        }

        Set<UUID> insideSet = PLAYERS_INSIDE_RIFT.computeIfAbsent(station.controllerPos, k -> ConcurrentHashMap.newKeySet());
        Set<UUID> seenNear = new LinkedHashSet<>();
        String dimId = overworld.dimension().location().toString();

        for (ServerPlayer player : overworld.players()) {
            UUID uuid = player.getUUID();
            if (!player.isAlive() || player.isRemoved()) {
                insideSet.remove(uuid);
                evaluateHazardProximityWarning(uuid, station.controllerPos, false, nowTick, 20L);
                continue;
            }
            if (player.distanceToSqr(cx, cy, cz) > scanSq) {
                insideSet.remove(uuid);
                evaluateHazardProximityWarning(uuid, station.controllerPos, false, nowTick, 20L);
                continue;
            }
            seenNear.add(uuid);

            // Exempt authorized rider aboard this station's IGNITED_LOCKED rocket
            if (authorizedRiderUuid != null && authorizedRiderUuid.equals(uuid)) {
                Entity veh = player.getVehicle();
                if (veh != null && (authorizedRocketUuid == null || authorizedRocketUuid.equals(veh.getUUID()))) {
                    insideSet.remove(uuid);
                    evaluateHazardProximityWarning(uuid, station.controllerPos, false, nowTick, 20L);
                    continue;
                }
            }

            AABB curBox = player.getBoundingBox();
            double dist = AscensionGeometry.distanceToRiftSurface(origin, rt.facing, warnCols, curBox.getCenter());
            boolean inWarnZone = dist <= AscensionConstants.RIFT_WARNING_DISTANCE;
            HazardWarningOutcome warnOut = evaluateHazardProximityWarning(uuid, station.controllerPos, inWarnZone, nowTick, 20L);
            if (warnOut.emitActionbar()) {
                player.displayClientMessage(Component.literal("§c裂隙接触致命，请乘火箭"), true);
            }
            if (warnOut.playSound()) {
                overworld.playSound(
                    null,
                    player.getX(),
                    player.getY(),
                    player.getZ(),
                    SoundEvents.BEACON_DEACTIVATE,
                    SoundSource.PLAYERS,
                    0.55f,
                    1.35f
                );
            }

            // Creative & spectator players are immune to bare contact and never receive cross-dimension tickets
            if (player.isCreative() || player.isSpectator() || lethalCols.isEmpty()) {
                insideSet.remove(uuid);
                continue;
            }

            AABB prevBox = resolveContinuousPrevBox(uuid, dimId, curBox);
            boolean hit = AscensionGeometry.intersectsSweptBoxWithRiftSurface(
                origin,
                rt.facing,
                lethalCols,
                prevBox,
                curBox,
                AscensionConstants.RIFT_HAZARD_HALF_THICKNESS
            );
            if (hit) {
                if (insideSet.add(uuid)) {
                    float dmg = Math.max(10000.0f, player.getMaxHealth() * 100.0f);
                    player.hurt(createRiftContactDamageSource(overworld), dmg);
                    if (player.isAlive() && !player.isRemoved()) {
                        ejectSurvivedPlayerFromRift(overworld, player, station.controllerPos, origin, rt.facing, prevBox);
                        PLAYER_PREV_BOXES.put(uuid, player.getBoundingBox());
                    } else {
                        insideSet.remove(uuid);
                    }
                }
            } else {
                insideSet.remove(uuid);
            }
        }

        insideSet.retainAll(seenNear);
    }

    private static AABB resolveContinuousPrevBox(UUID uuid, String currentDimId, AABB curBox) {
        String prevDim = PLAYER_PREV_DIM.get(uuid);
        AABB prevBox = PLAYER_PREV_BOXES.get(uuid);
        if (prevBox == null || !currentDimId.equals(prevDim)) {
            return curBox;
        }
        if (prevBox.getCenter().distanceToSqr(curBox.getCenter()) > RIFT_TELEPORT_RESET_DIST_SQ) {
            return curBox;
        }
        return prevBox;
    }

    private static void ejectSurvivedPlayerFromRift(
        ServerLevel overworld,
        ServerPlayer player,
        BlockPos ctrlPos,
        BlockPos origin,
        Direction facing,
        AABB prevBox
    ) {
        Vec3 localPrev = AscensionGeometry.worldPointToLocal(origin, facing, prevBox.getCenter());
        double planeY = AscensionGeometry.riftPlaneY(localPrev.x, localPrev.z);
        double sideSign = localPrev.y >= planeY ? 1.0 : -1.0;

        // Try safe standable spot on the same side of the rift surface first
        for (double dist = 2.0; dist <= 6.0; dist += 1.0) {
            double tx = prevBox.getCenter().x;
            double ty = prevBox.minY + sideSign * dist;
            double tz = prevBox.getCenter().z;
            BlockPos cand = BlockPos.containing(tx, ty, tz);
            if (isSafePlayerStandSpot(overworld, cand)) {
                player.setDeltaMovement(Vec3.ZERO);
                player.hurtMarked = true;
                player.fallDistance = 0.0f;
                player.teleportTo(overworld, cand.getX() + 0.5, cand.getY(), cand.getZ() + 0.5, player.getYRot(), player.getXRot());
                return;
            }
        }

        // Fallback: safe spot beside this station's controller / launch-shaft rim
        BlockPos[] fallbacks = new BlockPos[] {
            ctrlPos.above(),
            ctrlPos.relative(facing),
            ctrlPos.relative(facing).above(),
            origin.above(4)
        };
        for (BlockPos fb : fallbacks) {
            if (isSafePlayerStandSpot(overworld, fb)) {
                player.setDeltaMovement(Vec3.ZERO);
                player.hurtMarked = true;
                player.fallDistance = 0.0f;
                player.teleportTo(overworld, fb.getX() + 0.5, fb.getY(), fb.getZ() + 0.5, player.getYRot(), player.getXRot());
                return;
            }
        }
        player.setDeltaMovement(0.0, sideSign * 0.65, 0.0);
        player.hurtMarked = true;
        player.fallDistance = 0.0f;
        player.teleportTo(
            overworld,
            ctrlPos.getX() + 0.5,
            ctrlPos.getY() + 1.1,
            ctrlPos.getZ() + 0.5,
            player.getYRot(),
            player.getXRot()
        );
    }

    private static boolean isSafePlayerStandSpot(ServerLevel level, BlockPos pos) {
        if (!level.isInWorldBounds(pos) || !level.isInWorldBounds(pos.above())) return false;
        if (!level.isLoaded(pos)) return false;
        BlockState feet = level.getBlockState(pos);
        BlockState head = level.getBlockState(pos.above());
        return feet.getCollisionShape(level, pos).isEmpty()
            && feet.getFluidState().isEmpty()
            && head.getCollisionShape(level, pos.above()).isEmpty()
            && head.getFluidState().isEmpty();
    }

    private static void updatePlayerPrevBoxesForHazard(ServerLevel overworld, long nowTick) {
        String dimId = overworld.dimension().location().toString();
        Set<UUID> aliveOverworld = new LinkedHashSet<>();
        for (ServerPlayer sp : overworld.players()) {
            UUID uuid = sp.getUUID();
            if (!sp.isAlive() || sp.isRemoved()) {
                PLAYER_PREV_BOXES.remove(uuid);
                PLAYER_PREV_DIM.remove(uuid);
                String prefix = uuid.toString() + "@";
                PLAYERS_IN_HAZARD_WARNING_ZONE.removeIf(k -> k.startsWith(prefix));
                HAZARD_SOUND_WARN_TICKS.keySet().removeIf(k -> k.startsWith(prefix));
                for (Set<UUID> set : PLAYERS_INSIDE_RIFT.values()) {
                    set.remove(uuid);
                }
                continue;
            }
            aliveOverworld.add(uuid);
            PLAYER_PREV_BOXES.put(uuid, sp.getBoundingBox());
            PLAYER_PREV_DIM.put(uuid, dimId);
        }
        if ((nowTick % 200L) == 0L) {
            PLAYER_PREV_BOXES.keySet().retainAll(aliveOverworld);
            PLAYER_PREV_DIM.keySet().retainAll(aliveOverworld);
        }
    }

    private static void releasePreIgnitionReservation(StationRecord station) {
        if (station.eyeReservedByVoyageId != null
            && station.eyeReservedByVoyageId.startsWith(PRE_IGNITION_RESERVE_PREFIX)) {
            station.eyeReservedByVoyageId = null;
        }
    }

    // -------------------------------------------------------------------------
    // Throttled Rift Sync (S2C 6 Uniforms)
    // -------------------------------------------------------------------------
    /**
     * Pure snapshot builder constructing the exact S2C {@link RiftSyncPayload} for a station record.
     * Shared by production {@link #syncRiftIfNeeded} and offline regression tests.
     */
    public static RiftSyncPayload buildRiftSyncPayload(
        StationRecord station,
        Direction facing,
        Stage stage
    ) {
        Direction normFacing = AscensionGeometry.normalizeHorizontal(facing);
        Stage normStage = stage != null ? stage : Stage.NONE;
        boolean hasEye = station.insertedEyeId != null && !station.insertedEyeId.isEmpty();
        RouteSpec route = resolveEffectiveRoute(station);
        int currentRouteIndex = route != null ? route.index() : -1;
        int effectiveRouteIndex = currentRouteIndex >= 0
            ? currentRouteIndex
            : (isRiftOpenPhase(station.phase) ? station.closingRouteIndex : -1);
        boolean active = isRiftRenderActive(station, hasEye, effectiveRouteIndex);
        BlockPos originPos = AscensionGeometry.originFromController(station.controllerPos, normFacing);
        float chargeRatio = computeStationChargeRatioFloat(station, route);
        float closeStartLen = (float) Math.max(0.025, Math.min(1.0, station.closingStartLengthFrac));
        float closeStartOpen = (float) Math.max(0.0, Math.min(1.08, station.closingStartOpenFrac));
        float bufferSec = Math.max(0.0f, Math.min(20.0f, station.maintenanceBufferTicks / 20.0f));
        byte instability = computeInstabilityLevel(station.phase, station.maintenanceBufferTicks);
        boolean eyeMissing = !hasEye && (station.phase == StationPhase.READY || station.phase == StationPhase.IGNITED_LOCKED);
        return new RiftSyncPayload(
            station.controllerPos,
            originPos,
            (byte) normFacing.ordinal(),
            active,
            hasEye,
            effectiveRouteIndex,
            (byte) normStage.ordinal(),
            (byte) station.phase.ordinal(),
            station.phaseStartTick,
            station.seed,
            chargeRatio,
            closeStartLen,
            closeStartOpen,
            bufferSec,
            instability,
            eyeMissing
        );
    }

    private static void syncRiftIfNeeded(
        ServerLevel overworld,
        StationRecord station,
        StationRuntime rt,
        long nowTick,
        boolean force
    ) {
        Stage stage = isEffectivelyFormed(rt) ? rt.lastStructure.stage() : Stage.NONE;
        RiftSyncPayload payload = buildRiftSyncPayload(station, rt.facing, stage);
        boolean active = payload.active();
        boolean hasEye = payload.hasEye();
        int effectiveRouteIndex = payload.routeIndex();
        byte instability = payload.instabilityLevel();
        boolean eyeMissing = payload.eyeMissing();

        boolean changed = force
            || rt.lastSyncedPhase != station.phase
            || rt.lastSyncedRouteIndex != effectiveRouteIndex
            || rt.lastSyncedActive != active
            || rt.lastSyncedHasEye != hasEye
            || rt.lastSyncedInstability != instability
            || rt.lastSyncedEyeMissing != eyeMissing;

        if (!changed) {
            if (!active) return;
            if (rt.lastSyncTick >= 0L && nowTick >= rt.lastSyncTick && (nowTick - rt.lastSyncTick) < RIFT_SYNC_HEARTBEAT_TICKS) {
                return;
            }
        }

        AscensionNetwork.sendRiftSync(overworld, payload, RIFT_SYNC_RANGE);

        rt.lastSyncTick = nowTick;
        rt.lastSyncedPhase = station.phase;
        rt.lastSyncedRouteIndex = effectiveRouteIndex;
        rt.lastSyncedActive = active;
        rt.lastSyncedHasEye = hasEye;
        rt.lastSyncedInstability = instability;
        rt.lastSyncedEyeMissing = eyeMissing;
    }

    private static boolean isVoyagePastOriginCommit(@Nullable VoyageState state) {
        return state == VoyageState.TRANSFERRING
            || state == VoyageState.LANDED
            || state == VoyageState.RECOVERING
            || state == VoyageState.SETTLED;
    }

    private static int resolveRouteIndexForClosing(StationRecord station, @Nullable VoyageRecord voyage) {
        RouteSpec current = resolveEffectiveRoute(station);
        if (current != null) return current.index();
        if (voyage != null) {
            RouteSpec byEye = AscensionConstants.findRouteByEye(voyage.eyeItemId);
            if (byEye != null) return byEye.index();
            RouteSpec byDim = AscensionConstants.findRouteByDimension(voyage.targetDimension);
            if (byDim != null) return byDim.index();
            OrbitSpec orbit = AscensionConstants.findOrbitByDimension(voyage.targetDimension);
            if (orbit != null) return orbit.parentRoute().index();
        }
        return station.closingRouteIndex;
    }

    private static void releaseLockedStationUiOnly(
        ServerLevel overworld,
        AscensionLedgerData ledger,
        StationRecord station,
        StationRuntime rt,
        VoyageRecord voyage,
        long nowTick
    ) {
        int prevRouteIdx = resolveRouteIndexForClosing(station, voyage);
        station.activeVoyageId = null;
        // Release ONLY transient unattached opening reservation; preserve voyageEnergyHolds for unsettled TRANSFERRING!
        station.releaseReservedEnergy();
        if (voyage.eyeConsumed && Objects.equals(station.eyeReservedByVoyageId, voyage.voyageId)) {
            if (!voyage.energySettled && ledger.commitVoyageEnergyHold(station.controllerPos, voyage.voyageId)) {
                voyage.energySettled = true;
            }
            station.eyeReservedByVoyageId = null;
            station.insertedEyeId = null;
            station.selectedTarget = null;
        }
        if (prevRouteIdx >= 0) {
            station.closingRouteIndex = prevRouteIdx;
        }
        station.phase = StationPhase.CLOSING;
        station.phaseStartTick = nowTick;
        station.windowEndTick = 0L;
        ledger.setDirty();
        syncRiftIfNeeded(overworld, station, rt, nowTick, true);
    }

    private static boolean isRiftRenderActive(StationRecord station, boolean hasEye, int effectiveRouteIndex) {
        if (station.destroyed) return false;
        if (station.phase == StationPhase.IDLE) return false;
        // Keep socket eye + 3D halo continuously synced whenever an eye is loaded (including 0% CHARGING),
        // and keep 36-tick CLOSING rift synced using closingRouteIndex even after eye consumption.
        if (hasEye) return true;
        return isRiftOpenPhase(station.phase) && effectiveRouteIndex >= 0;
    }

    public static boolean isRiftOpenPhase(@Nullable StationPhase phase) {
        return phase == StationPhase.OPENING
            || phase == StationPhase.READY
            || phase == StationPhase.IGNITED_LOCKED
            || phase == StationPhase.CLOSING
            || phase == StationPhase.COLLAPSING;
    }

    private static float computeStationChargeRatioFloat(StationRecord station, @Nullable RouteSpec route) {
        return switch (station.phase) {
            case OPENING, READY, IGNITED_LOCKED -> 1.0f;
            case IDLE, CLOSING, COLLAPSING -> 0.0f;
            case EYE_LOADED, CHARGING -> {
                if (route == null) yield 0.0f;
                long reqFe = route.feCost() + AscensionConstants.computeMaintenanceBufferRequired(route.feCost());
                long reqMana = route.manaCost() + AscensionConstants.computeMaintenanceBufferRequired(route.manaCost());
                long reqSource = route.sourceCost() + AscensionConstants.computeMaintenanceBufferRequired(route.sourceCost());
                yield (float) AscensionLedgerData.computeChargeRatio(
                    station.getAvailableFe(), station.getAvailableMana(), station.getAvailableSource(),
                    reqFe, reqMana, reqSource
                );
            }
        };
    }

    private static void broadcastInactiveRift(ServerLevel overworld, BlockPos ctrlPos, BlockPos originPos, Direction facing) {
        RiftSyncPayload off = new RiftSyncPayload(
            ctrlPos,
            originPos,
            (byte) AscensionGeometry.normalizeHorizontal(facing).ordinal(),
            false,
            false,
            -1,
            (byte) Stage.NONE.ordinal(),
            (byte) StationPhase.IDLE.ordinal(),
            overworld.getGameTime(),
            0L,
            0.0f
        );
        AscensionNetwork.sendRiftSync(overworld, off, RIFT_SYNC_RANGE);
    }

    // -------------------------------------------------------------------------
    // Front-Altar 8-Pedestal Clockwise Eye Crafting & 2 Blood Magic Fallbacks
    // -------------------------------------------------------------------------
    private static boolean tryStartFrontAltarCraft(
        ServerLevel overworld,
        AscensionLedgerData ledger,
        StationRecord station,
        StationRuntime rt,
        ServerPlayer player,
        ItemStack held,
        long nowTick
    ) {
        if (!isEffectivelyFormed(rt)) return false;
        if (station.phase != StationPhase.IDLE || station.insertedEyeId != null || station.craftingRecipeId != null) {
            return false;
        }
        StructureCheckResult struct = rt.lastStructure;
        if (!struct.hasEnergyHatch() || !struct.hasManaHatch() || !struct.hasSourceHatch()) {
            return false;
        }
        if (struct.pedestalPositions().size() != 8) return false;

        List<ItemStack> ringStacks = readAllPedestals(overworld, struct.pedestalPositions());
        if (ringStacks == null) return false;

        List<String> ringIds = new ArrayList<>(8);
        for (ItemStack s : ringStacks) {
            ringIds.add(BuiltInRegistries.ITEM.getKey(s.getItem()).toString());
        }

        List<CenterItemResolution> centerCandidates = resolveCenterCandidates(overworld, station.controllerPos, player, held);
        if (centerCandidates.isEmpty()) return false;

        EyeRecipe matched = null;
        CenterItemResolution matchedCenter = null;
        for (CenterItemResolution candidate : centerCandidates) {
            EyeRecipe found = findRecipeByIngredients(candidate.itemId(), ringIds);
            if (found != null) {
                matched = found;
                matchedCenter = candidate;
                break;
            }
        }
        if (matched == null || matchedCenter == null) return false;

        if (!struct.stage().meetsRequirement(matched.requiredStage())) {
            player.sendSystemMessage(Component.literal("§c当前基站成型阶段不足，需要外环成型。"));
            return true;
        }

        UUID teamUuid = resolvePlayerTeamUuid(player);
        if (matched.requiresBloodAltarT4() && !ledger.hasBloodAltarTier4(teamUuid)) {
            player.sendSystemMessage(Component.literal("§c当前队伍尚未认证四级血祭坛。"));
            return true;
        }

        if (matched.requiresEnergy()) {
            extractHatchesUpTo(overworld, ledger, station, rt, matched.feCost(), matched.manaCost(), matched.sourceCost());
            if (station.accountFe < matched.feCost()
                || station.accountMana < matched.manaCost()
                || station.accountSource < matched.sourceCost()) {
                player.sendSystemMessage(Component.literal(
                    "§e前坛仪式三能不足：FE " + station.accountFe + "/" + matched.feCost()
                        + "，魔力 " + station.accountMana + "/" + matched.manaCost()
                        + "，魔源 " + station.accountSource + "/" + matched.sourceCost()
                ));
                return true;
            }
        }

        String snapshot = computeAltarSnapshotHash(matchedCenter.fingerprint(), ringStacks);
        station.craftingRecipeId = matched.recipeId();
        station.craftingStartTick = nowTick;
        station.craftingSnapshotHash = snapshot;
        rt.activeCraft = new ActiveAltarCraft(
            matched.recipeId(),
            player.getUUID(),
            teamUuid,
            matchedCenter.kind(),
            matchedCenter.entity() != null ? matchedCenter.entity().getUUID() : null
        );
        ledger.setDirty();

        player.sendSystemMessage(Component.literal("§b前坛仪式启动：" + formatItemName(matched.outputItemId())));
        return true;
    }

    private static void tickAltarCrafting(
        ServerLevel overworld,
        AscensionLedgerData ledger,
        StationRecord station,
        StationRuntime rt,
        long nowTick
    ) {
        if (station.craftingRecipeId == null) return;

        EyeRecipe rec = AscensionConstants.findAltarRecipeById(station.craftingRecipeId);
        ActiveAltarCraft craft = rt.activeCraft;
        if (rec == null || !isEffectivelyFormed(rt) || rt.lastStructure.pedestalPositions().size() != 8) {
            abortAltarCraft(overworld, ledger, station, rt, "§c基站结构变动，前坛仪式已中止。");
            return;
        }
        if (craft == null) {
            // Persisted craft across restart without runtime center metadata: abort cleanly without consuming items
            abortAltarCraft(overworld, ledger, station, rt, null);
            return;
        }

        List<ItemStack> ringStacks = readAllPedestals(overworld, rt.lastStructure.pedestalPositions());
        CenterItemResolution currentCenter = resolveSpecificCenter(overworld, station.controllerPos, craft);
        if (ringStacks == null || currentCenter == null) {
            abortAltarCraft(overworld, ledger, station, rt, "§c前坛原料变动，仪式已中止。");
            return;
        }
        String currentHash = computeAltarSnapshotHash(currentCenter.fingerprint(), ringStacks);
        if (!Objects.equals(station.craftingSnapshotHash, currentHash)) {
            abortAltarCraft(overworld, ledger, station, rt, "§c前坛原料变动，仪式已中止。");
            return;
        }

        if (nowTick - station.craftingStartTick < rec.durationTicks()) {
            return;
        }

        // Completion pre-checks (strictly BEFORE deducting any energy or items)
        if (rec.requiresBloodAltarT4() && !ledger.hasBloodAltarTier4(craft.teamUuid)) {
            abortAltarCraft(overworld, ledger, station, rt, "§c队伍四级血祭坛认证失效，仪式已中止。");
            return;
        }
        if (rec.requiresEnergy()
            && (station.accountFe < rec.feCost()
                || station.accountMana < rec.manaCost()
                || station.accountSource < rec.sourceCost())) {
            abortAltarCraft(overworld, ledger, station, rt, "§c基站三能不足，前坛仪式已中止。");
            return;
        }

        List<BlockPos> pedestalPositions = rt.lastStructure.pedestalPositions();
        List<String> currentRingIds = new ArrayList<>(ringStacks.size());
        for (ItemStack s : ringStacks) {
            currentRingIds.add(BuiltInRegistries.ITEM.getKey(s.getItem()).toString());
        }
        if (!AscensionConstants.matchesUnorderedRing(rec.clockwiseRing(), currentRingIds)) {
            abortAltarCraft(overworld, ledger, station, rt, "§c前坛原料变动，仪式已中止。");
            return;
        }
        ItemStack[] extractedPedestals = new ItemStack[pedestalPositions.size()];
        ItemStack[] extractedCenterRef = new ItemStack[1];
        BlockState[] replacedCenterBlock = new BlockState[1];
        boolean[] energyFailed = new boolean[1];
        ServerPlayer triggerPlayer = overworld.getServer().getPlayerList().getPlayer(craft.triggerPlayerUuid);

        boolean committed = executeAtomicAltarConsumeForTest(
            pedestalPositions.size(),
            rec.keepCenter(),
            slotIdx -> {
                BlockPos pedPos = pedestalPositions.get(slotIdx);
                String expectedId = currentRingIds.get(slotIdx);
                ItemStack extracted = extractPedestalSlot0Verified(overworld, pedPos, expectedId);
                if (extracted.isEmpty()) {
                    return false;
                }
                extractedPedestals[slotIdx] = extracted;
                return true;
            },
            () -> extractCenterSourceVerified(
                overworld,
                station.controllerPos,
                craft,
                currentCenter,
                rec.centerItemId(),
                extractedCenterRef,
                replacedCenterBlock
            ),
            slotIdx -> {
                ItemStack stack = extractedPedestals[slotIdx];
                if (stack != null && !stack.isEmpty()) {
                    extractedPedestals[slotIdx] = ItemStack.EMPTY;
                    rollbackPedestalSlot0(overworld, pedestalPositions.get(slotIdx), stack, triggerPlayer);
                }
            },
            () -> {
                if (rec.requiresEnergy()) {
                    if (!ledger.consumeEnergyForTarget(station.controllerPos, rec.feCost(), rec.manaCost(), rec.sourceCost())) {
                        energyFailed[0] = true;
                        return;
                    }
                }
                ItemStack output = createItemStack(rec.outputItemId(), rec.outputCount());
                if (!output.isEmpty()) {
                    if (triggerPlayer != null
                        && triggerPlayer.serverLevel() == overworld
                        && triggerPlayer.distanceToSqr(Vec3.atCenterOf(station.controllerPos)) <= 1024.0) {
                        giveOrDropToPlayer(triggerPlayer, output);
                    } else {
                        dropItemAbove(overworld, station.controllerPos, output);
                    }
                }
            }
        );

        if (!committed) {
            abortAltarCraft(overworld, ledger, station, rt, "§c前坛原料提取失败，已原样退回并中止仪式。");
            return;
        }
        if (energyFailed[0]) {
            if (!rec.keepCenter()) {
                rollbackCenterSource(overworld, station.controllerPos, craft, extractedCenterRef[0], replacedCenterBlock[0], triggerPlayer);
            }
            for (int r = extractedPedestals.length - 1; r >= 0; r--) {
                ItemStack stack = extractedPedestals[r];
                if (stack != null && !stack.isEmpty()) {
                    rollbackPedestalSlot0(overworld, pedestalPositions.get(r), stack, triggerPlayer);
                }
            }
            abortAltarCraft(overworld, ledger, station, rt, "§c基站三能不足，已原样退回前坛原料并中止仪式。");
            return;
        }

        clearCraftingState(ledger, station, rt);
        if (triggerPlayer != null) {
            triggerPlayer.sendSystemMessage(Component.literal("§a前坛仪式完成：" + formatItemName(rec.outputItemId()) + " x" + rec.outputCount()));
        }
    }

    /**
     * Pure transactional altar consumption executor: extracts all pedestals first, then optional center.
     * If any slot or center extraction fails, rolls back all previously extracted slots in reverse order
     * without ever invoking {@code commitEnergyAndOutput}.
     */
    public static boolean executeAtomicAltarConsumeForTest(
        int pedestalCount,
        boolean keepCenter,
        IntFunction<Boolean> extractSlot,
        @Nullable Supplier<Boolean> extractCenter,
        IntConsumer rollbackSlot,
        Runnable commitEnergyAndOutput
    ) {
        if (pedestalCount < 0 || extractSlot == null || rollbackSlot == null || commitEnergyAndOutput == null) {
            return false;
        }
        int extractedCount = 0;
        for (int i = 0; i < pedestalCount; i++) {
            boolean ok = Boolean.TRUE.equals(extractSlot.apply(i));
            if (!ok) {
                for (int r = extractedCount - 1; r >= 0; r--) {
                    rollbackSlot.accept(r);
                }
                return false;
            }
            extractedCount++;
        }
        if (!keepCenter) {
            boolean centerOk = extractCenter != null && Boolean.TRUE.equals(extractCenter.get());
            if (!centerOk) {
                for (int r = extractedCount - 1; r >= 0; r--) {
                    rollbackSlot.accept(r);
                }
                return false;
            }
        }
        commitEnergyAndOutput.run();
        return true;
    }

    private static void abortAltarCraft(
        ServerLevel overworld,
        AscensionLedgerData ledger,
        StationRecord station,
        StationRuntime rt,
        @Nullable String reason
    ) {
        ActiveAltarCraft craft = rt.activeCraft;
        clearCraftingState(ledger, station, rt);
        if (reason != null && craft != null) {
            ServerPlayer player = overworld.getServer().getPlayerList().getPlayer(craft.triggerPlayerUuid);
            if (player != null) {
                player.sendSystemMessage(Component.literal(reason));
            }
        }
    }

    private static void clearCraftingState(
        AscensionLedgerData ledger,
        StationRecord station,
        @Nullable StationRuntime rt
    ) {
        if (rt != null) rt.activeCraft = null;
        if (station.craftingRecipeId != null || station.craftingSnapshotHash != null || station.craftingStartTick != 0L) {
            station.craftingRecipeId = null;
            station.craftingStartTick = 0L;
            station.craftingSnapshotHash = null;
            ledger.setDirty();
        }
    }

    @Nullable
    private static EyeRecipe findRecipeByIngredients(String centerItemId, List<String> ringItems) {
        for (EyeRecipe rec : AscensionConstants.ALL_ALTAR_RECIPES) {
            if (rec.centerItemId().equals(centerItemId)
                && AscensionConstants.matchesUnorderedRing(rec.clockwiseRing(), ringItems)) {
                return rec;
            }
        }
        return null;
    }

    @Nullable
    private static List<ItemStack> readAllPedestals(ServerLevel level, List<BlockPos> pedestalPositions) {
        List<ItemStack> out = new ArrayList<>(8);
        for (BlockPos pos : pedestalPositions) {
            if (!level.isLoaded(pos)) return null;
            if (!AscensionConstants.PEDESTAL_ID.equals(getBlockId(level.getBlockState(pos)))) return null;
            ItemStack stack = readPedestalSlot0(level, pos);
            if (stack.isEmpty()) return null;
            out.add(stack);
        }
        return out;
    }

    private static ItemStack readPedestalSlot0(ServerLevel level, BlockPos pos) {
        IItemHandler handler = level.getCapability(Capabilities.ItemHandler.BLOCK, pos, null);
        if (handler != null && handler.getSlots() > 0) {
            return handler.getStackInSlot(0);
        }
        BlockEntity be = level.getBlockEntity(pos);
        if (be == null) return ItemStack.EMPTY;
        if (be instanceof Container c && c.getContainerSize() > 0) {
            return c.getItem(0);
        }
        try {
            Method getInv = findNoArgMethod(be.getClass(), "getInventory", "getItemHandler");
            if (getInv != null) {
                Object inv = getInv.invoke(be);
                if (inv instanceof IItemHandler ih && ih.getSlots() > 0) {
                    return ih.getStackInSlot(0);
                }
            }
        } catch (Throwable ignored) {
            // Optional reflection fallback
        }
        return ItemStack.EMPTY;
    }

    private static ItemStack extractPedestalSlot0Verified(ServerLevel level, BlockPos pos, String expectedItemId) {
        ItemStack extracted = extractSingleFromPedestalSlot0(level, pos);
        if (extracted.isEmpty()) {
            return ItemStack.EMPTY;
        }
        String actualId = BuiltInRegistries.ITEM.getKey(extracted.getItem()).toString();
        if (!expectedItemId.equals(actualId)) {
            rollbackPedestalSlot0(level, pos, extracted, null);
            return ItemStack.EMPTY;
        }
        return extracted;
    }

    private static ItemStack extractSingleFromPedestalSlot0(ServerLevel level, BlockPos pos) {
        IItemHandler handler = level.getCapability(Capabilities.ItemHandler.BLOCK, pos, null);
        if (handler != null && handler.getSlots() > 0) {
            ItemStack sim = handler.extractItem(0, 1, true);
            if (!sim.isEmpty()) {
                ItemStack extracted = handler.extractItem(0, 1, false);
                if (!extracted.isEmpty()) {
                    BlockEntity be = level.getBlockEntity(pos);
                    if (be != null) be.setChanged();
                    return extracted;
                }
            }
        }
        BlockEntity be = level.getBlockEntity(pos);
        if (be == null) return ItemStack.EMPTY;
        if (be instanceof Container c && c.getContainerSize() > 0) {
            ItemStack removed = c.removeItem(0, 1);
            if (!removed.isEmpty()) {
                be.setChanged();
                return removed;
            }
        }
        try {
            Method getInv = findNoArgMethod(be.getClass(), "getInventory", "getItemHandler");
            if (getInv != null) {
                Object inv = getInv.invoke(be);
                if (inv instanceof IItemHandler ih && ih.getSlots() > 0) {
                    ItemStack sim = ih.extractItem(0, 1, true);
                    if (!sim.isEmpty()) {
                        ItemStack extracted = ih.extractItem(0, 1, false);
                        if (!extracted.isEmpty()) {
                            be.setChanged();
                            return extracted;
                        }
                    }
                }
            }
        } catch (Throwable ignored) {
            // Skip
        }
        return ItemStack.EMPTY;
    }

    private static void rollbackPedestalSlot0(
        ServerLevel level,
        BlockPos pos,
        ItemStack stack,
        @Nullable ServerPlayer fallbackPlayer
    ) {
        if (stack == null || stack.isEmpty()) return;
        ItemStack remainder = stack.copy();

        IItemHandler handler = level.getCapability(Capabilities.ItemHandler.BLOCK, pos, null);
        if (handler != null && handler.getSlots() > 0) {
            remainder = handler.insertItem(0, remainder, false);
            BlockEntity be = level.getBlockEntity(pos);
            if (be != null) be.setChanged();
            if (remainder.isEmpty()) return;
        }

        BlockEntity be = level.getBlockEntity(pos);
        if (be instanceof Container c && c.getContainerSize() > 0) {
            ItemStack existing = c.getItem(0);
            if (existing.isEmpty()) {
                c.setItem(0, remainder);
                be.setChanged();
                return;
            }
            if (ItemStack.isSameItemSameComponents(existing, remainder)
                && existing.getCount() + remainder.getCount() <= existing.getMaxStackSize()) {
                existing.grow(remainder.getCount());
                c.setItem(0, existing);
                be.setChanged();
                return;
            }
        }

        if (be != null) {
            try {
                Method getInv = findNoArgMethod(be.getClass(), "getInventory", "getItemHandler");
                if (getInv != null) {
                    Object inv = getInv.invoke(be);
                    if (inv instanceof IItemHandler ih && ih.getSlots() > 0) {
                        remainder = ih.insertItem(0, remainder, false);
                        be.setChanged();
                        if (remainder.isEmpty()) return;
                    }
                }
            } catch (Throwable ignored) {
                // Fall through to safe player/world return
            }
        }

        if (fallbackPlayer != null && fallbackPlayer.isAlive() && fallbackPlayer.serverLevel() == level) {
            giveOrDropToPlayer(fallbackPlayer, remainder);
        } else {
            dropItemAbove(level, pos, remainder);
        }
    }

    private static List<CenterItemResolution> resolveCenterCandidates(
        ServerLevel level,
        BlockPos ctrlPos,
        ServerPlayer player,
        ItemStack held
    ) {
        List<CenterItemResolution> list = new ArrayList<>(4);
        BlockPos above = ctrlPos.above();

        ItemStack aboveContainerStack = readPedestalSlot0(level, above);
        if (!aboveContainerStack.isEmpty()) {
            list.add(new CenterItemResolution(
                CenterSourceKind.CONTAINER_SLOT0,
                BuiltInRegistries.ITEM.getKey(aboveContainerStack.getItem()).toString(),
                stackFingerprint(aboveContainerStack),
                null
            ));
        }

        List<ItemEntity> entities = level.getEntitiesOfClass(ItemEntity.class, new AABB(above).inflate(0.25));
        for (ItemEntity ie : entities) {
            if (ie.isAlive() && !ie.getItem().isEmpty()) {
                ItemStack s = ie.getItem();
                list.add(new CenterItemResolution(
                    CenterSourceKind.ITEM_ENTITY,
                    BuiltInRegistries.ITEM.getKey(s.getItem()).toString(),
                    stackFingerprint(s),
                    ie
                ));
                break;
            }
        }

        BlockState aboveState = level.getBlockState(above);
        if (!aboveState.isAir()) {
            String blockId = getBlockId(aboveState);
            list.add(new CenterItemResolution(
                CenterSourceKind.WORLD_BLOCK,
                blockId,
                blockId + ":block",
                null
            ));
        }

        if (!held.isEmpty()) {
            list.add(new CenterItemResolution(
                CenterSourceKind.PLAYER_HAND,
                BuiltInRegistries.ITEM.getKey(held.getItem()).toString(),
                stackFingerprint(held),
                null
            ));
        }
        return list;
    }

    @Nullable
    private static CenterItemResolution resolveSpecificCenter(
        ServerLevel level,
        BlockPos ctrlPos,
        ActiveAltarCraft craft
    ) {
        BlockPos above = ctrlPos.above();
        return switch (craft.centerKind) {
            case CONTAINER_SLOT0 -> {
                ItemStack s = readPedestalSlot0(level, above);
                if (s.isEmpty()) yield null;
                yield new CenterItemResolution(
                    CenterSourceKind.CONTAINER_SLOT0,
                    BuiltInRegistries.ITEM.getKey(s.getItem()).toString(),
                    stackFingerprint(s),
                    null
                );
            }
            case ITEM_ENTITY -> {
                if (craft.centerEntityUuid == null) yield null;
                List<ItemEntity> entities = level.getEntitiesOfClass(ItemEntity.class, new AABB(above).inflate(0.5));
                for (ItemEntity ie : entities) {
                    if (craft.centerEntityUuid.equals(ie.getUUID()) && ie.isAlive() && !ie.getItem().isEmpty()) {
                        ItemStack s = ie.getItem();
                        yield new CenterItemResolution(
                            CenterSourceKind.ITEM_ENTITY,
                            BuiltInRegistries.ITEM.getKey(s.getItem()).toString(),
                            stackFingerprint(s),
                            ie
                        );
                    }
                }
                yield null;
            }
            case WORLD_BLOCK -> {
                BlockState st = level.getBlockState(above);
                if (st.isAir()) yield null;
                String id = getBlockId(st);
                yield new CenterItemResolution(CenterSourceKind.WORLD_BLOCK, id, id + ":block", null);
            }
            case PLAYER_HAND -> {
                ServerPlayer player = level.getServer().getPlayerList().getPlayer(craft.triggerPlayerUuid);
                if (player == null || !player.isAlive() || player.serverLevel() != level) yield null;
                if (player.distanceToSqr(Vec3.atCenterOf(ctrlPos)) > ALTAR_HAND_MAX_DIST_SQR) yield null;
                ItemStack held = player.getMainHandItem();
                if (held.isEmpty()) yield null;
                yield new CenterItemResolution(
                    CenterSourceKind.PLAYER_HAND,
                    BuiltInRegistries.ITEM.getKey(held.getItem()).toString(),
                    stackFingerprint(held),
                    null
                );
            }
        };
    }

    private static boolean extractCenterSourceVerified(
        ServerLevel level,
        BlockPos ctrlPos,
        ActiveAltarCraft craft,
        CenterItemResolution center,
        String expectedItemId,
        ItemStack[] outExtracted,
        BlockState[] outReplacedBlock
    ) {
        BlockPos above = ctrlPos.above();
        return switch (craft.centerKind) {
            case CONTAINER_SLOT0 -> {
                ItemStack extracted = extractPedestalSlot0Verified(level, above, expectedItemId);
                if (extracted.isEmpty()) yield false;
                outExtracted[0] = extracted;
                yield true;
            }
            case ITEM_ENTITY -> {
                if (center.entity() == null || !center.entity().isAlive()) yield false;
                ItemStack s = center.entity().getItem();
                if (s.isEmpty() || !expectedItemId.equals(BuiltInRegistries.ITEM.getKey(s.getItem()).toString())) {
                    yield false;
                }
                ItemStack taken = s.copyWithCount(1);
                s.shrink(1);
                if (s.isEmpty()) {
                    center.entity().discard();
                } else {
                    center.entity().setItem(s);
                }
                outExtracted[0] = taken;
                yield true;
            }
            case WORLD_BLOCK -> {
                BlockState prev = level.getBlockState(above);
                if (prev.isAir() || !expectedItemId.equals(getBlockId(prev))) yield false;
                if (!level.setBlock(above, Blocks.AIR.defaultBlockState(), Block.UPDATE_ALL)) yield false;
                outReplacedBlock[0] = prev;
                yield true;
            }
            case PLAYER_HAND -> {
                ServerPlayer player = level.getServer().getPlayerList().getPlayer(craft.triggerPlayerUuid);
                if (player == null || !player.isAlive() || player.serverLevel() != level) yield false;
                ItemStack held = player.getMainHandItem();
                if (held.isEmpty() || !expectedItemId.equals(BuiltInRegistries.ITEM.getKey(held.getItem()).toString())) {
                    yield false;
                }
                ItemStack taken = held.copyWithCount(1);
                if (!player.getAbilities().instabuild) {
                    held.shrink(1);
                }
                outExtracted[0] = taken;
                yield true;
            }
        };
    }

    private static void rollbackCenterSource(
        ServerLevel level,
        BlockPos ctrlPos,
        ActiveAltarCraft craft,
        @Nullable ItemStack extracted,
        @Nullable BlockState replacedBlock,
        @Nullable ServerPlayer fallbackPlayer
    ) {
        BlockPos above = ctrlPos.above();
        switch (craft.centerKind) {
            case CONTAINER_SLOT0 -> {
                if (extracted != null && !extracted.isEmpty()) {
                    rollbackPedestalSlot0(level, above, extracted, fallbackPlayer);
                }
            }
            case ITEM_ENTITY -> {
                if (extracted != null && !extracted.isEmpty()) {
                    dropItemAbove(level, ctrlPos, extracted);
                }
            }
            case WORLD_BLOCK -> {
                if (replacedBlock != null) {
                    level.setBlock(above, replacedBlock, Block.UPDATE_ALL);
                }
            }
            case PLAYER_HAND -> {
                if (extracted != null && !extracted.isEmpty()) {
                    if (fallbackPlayer != null && fallbackPlayer.isAlive() && fallbackPlayer.serverLevel() == level) {
                        if (!fallbackPlayer.getAbilities().instabuild) {
                            giveOrDropToPlayer(fallbackPlayer, extracted);
                        }
                    } else {
                        dropItemAbove(level, ctrlPos, extracted);
                    }
                }
            }
        }
    }

    private static String stackFingerprint(ItemStack stack) {
        String id = BuiltInRegistries.ITEM.getKey(stack.getItem()).toString();
        return id + "#" + stack.getComponents().hashCode();
    }

    private static String computeAltarSnapshotHash(String centerFingerprint, List<ItemStack> ringStacks) {
        StringBuilder sb = new StringBuilder(256);
        sb.append(centerFingerprint);
        for (ItemStack s : ringStacks) {
            sb.append('|').append(stackFingerprint(s));
        }
        return sb.toString();
    }

    // -------------------------------------------------------------------------
    // Jade Snapshot Query (for KubeJS KjsJadeBridge)
    // -------------------------------------------------------------------------
    public static StationJadeInfo getJadeInfo(@Nullable Level level, @Nullable BlockPos ctrlPos) {
        if (!(level instanceof ServerLevel sl) || ctrlPos == null) {
            return StationJadeInfo.EMPTY;
        }
        ServerLevel overworld = sl.getServer().overworld();
        if (sl != overworld || !overworld.isLoaded(ctrlPos)) {
            return StationJadeInfo.EMPTY;
        }

        BlockPos immutablePos = ctrlPos.immutable();
        BlockState state = overworld.getBlockState(immutablePos);
        if (!isStationControllerBlock(state)) {
            return StationJadeInfo.EMPTY;
        }

        AscensionLedgerData ledger = AscensionLedgerData.get(overworld);
        StationRecord station = ledger.getOrCreateStation(immutablePos, null);
        StationRuntime rt = RUNTIME_STATIONS.computeIfAbsent(immutablePos, k -> new StationRuntime());
        rt.facing = resolveControllerFacing(state);
        if (rt.lastStructure == null) {
            refreshStructureAndClaims(overworld, ledger, station, rt);
        }

        boolean formed = isEffectivelyFormed(rt);
        Stage stage = formed ? rt.lastStructure.stage() : Stage.NONE;
        long nowTick = overworld.getGameTime();

        RouteSpec route = resolveEffectiveRoute(station);
        if (route == null && station.closingRouteIndex >= 0) {
            route = AscensionConstants.findRouteByIndex(station.closingRouteIndex);
        }
        String targetRaw = station.selectedTarget != null ? station.selectedTarget : (route != null ? route.dimension() : "");
        String targetDim = extractTargetDimension(targetRaw);
        boolean isBuild = isStationBuildTarget(targetRaw);
        boolean isOrbit = AscensionConstants.findOrbitByDimension(targetDim) != null;
        String targetName = targetRaw.isEmpty() ? "" : formatTargetLabel(targetRaw);
        int minTier = targetRaw.isEmpty() ? 0 : resolveMinRocketTier(targetRaw, station.insertedEyeId);

        boolean eyeMissing = (station.insertedEyeId == null || station.insertedEyeId.isEmpty())
            && (station.phase == StationPhase.READY || station.phase == StationPhase.IGNITED_LOCKED);
        boolean frozenByUnload = rt.frozenByUnload;
        boolean deferredResumeForPlayer = rt.deferredResumeForPlayer;
        LaunchEnergyReadiness readiness = (route != null && station.phase == StationPhase.READY && !eyeMissing)
            ? evaluateLaunchEnergyReadiness(station, route, route.minTier())
            : null;

        long reqFe = 0L;
        long reqMana = 0L;
        long reqSource = 0L;
        if (route != null) {
            long bufFe = AscensionConstants.computeMaintenanceBufferRequired(route.feCost());
            long bufMana = AscensionConstants.computeMaintenanceBufferRequired(route.manaCost());
            long bufSource = AscensionConstants.computeMaintenanceBufferRequired(route.sourceCost());
            long heldFe = station.getTotalHeldFe();
            long heldMana = station.getTotalHeldMana();
            long heldSource = station.getTotalHeldSource();
            long heldShieldSource = station.getTotalShieldSourceHeld();

            if (station.phase == StationPhase.EYE_LOADED || station.phase == StationPhase.CHARGING) {
                reqFe = route.feCost() + bufFe;
                reqMana = route.manaCost() + bufMana;
                reqSource = route.sourceCost() + bufSource;
            } else if (station.phase == StationPhase.READY && readiness != null) {
                reqFe = station.reservedFe + heldFe + readiness.reqTotalFe();
                reqMana = station.reservedMana + heldMana + readiness.reqTotalMana();
                reqSource = station.reservedSource + heldSource + heldShieldSource + readiness.reqTotalSource();
            } else if (station.phase == StationPhase.OPENING
                || station.phase == StationPhase.READY
                || station.phase == StationPhase.IGNITED_LOCKED) {
                long unresFe = (eyeMissing || station.reservedFe >= route.feCost() || heldFe >= route.feCost()) ? 0L : route.feCost();
                long unresMana = (eyeMissing || station.reservedMana >= route.manaCost() || heldMana >= route.manaCost()) ? 0L : route.manaCost();
                long unresSource = (eyeMissing || station.reservedSource >= route.sourceCost() || heldSource >= route.sourceCost()) ? 0L : route.sourceCost();
                reqFe = station.reservedFe + heldFe + unresFe + bufFe;
                reqMana = station.reservedMana + heldMana + unresMana + bufMana;
                reqSource = station.reservedSource + heldSource + heldShieldSource + unresSource + bufSource;
            } else {
                reqFe = route.feCost();
                reqMana = route.manaCost();
                reqSource = route.sourceCost();
            }
        }

        boolean crafting = station.craftingRecipeId != null;
        String craftLabel = "";
        double craftRatio = 0.0;
        if (crafting) {
            EyeRecipe rec = AscensionConstants.findAltarRecipeById(station.craftingRecipeId);
            if (rec != null) {
                craftLabel = formatItemName(rec.outputItemId());
                craftRatio = Math.min(1.0, Math.max(0.0, (double) (nowTick - station.craftingStartTick) / Math.max(1, rec.durationTicks())));
                if (rec.requiresEnergy()) {
                    reqFe = rec.feCost();
                    reqMana = rec.manaCost();
                    reqSource = rec.sourceCost();
                }
            }
        }

        double feRatio = ratioOf(station.accountFe, reqFe);
        double manaRatio = ratioOf(station.accountMana, reqMana);
        double sourceRatio = ratioOf(station.accountSource, reqSource);

        int remainingWindow = 0;
        long phaseElapsed = (frozenByUnload || deferredResumeForPlayer) && station.lastActiveTick > 0L
            ? Math.max(0L, station.lastActiveTick - station.phaseStartTick)
            : Math.max(0L, nowTick - station.phaseStartTick);
        if (station.phase == StationPhase.OPENING) {
            remainingWindow = (int) Math.max(0L, AscensionConstants.OPEN_TICKS - phaseElapsed);
        } else if (station.phase == StationPhase.CLOSING) {
            remainingWindow = (int) Math.max(0L, AscensionConstants.CLOSE_TICKS - phaseElapsed);
        } else if (station.phase == StationPhase.COLLAPSING) {
            remainingWindow = (int) Math.max(0L, AscensionConstants.COLLAPSE_TICKS - phaseElapsed);
        } else if (station.phase == StationPhase.IGNITED_LOCKED && station.windowEndTick > 0L) {
            remainingWindow = (int) Math.max(0L, station.windowEndTick - nowTick);
        }

        // 0.19.3 P1: Always display real maintenance buffer & instability consistent with tickMaintenanceAccounting & RiftSyncPayload.
        int realBufTicks = route != null ? computeEquivalentBufferTicks(station, route) : station.maintenanceBufferTicks;
        float bufferSeconds = (station.phase == StationPhase.OPENING
            || station.phase == StationPhase.READY
            || station.phase == StationPhase.IGNITED_LOCKED)
            ? floorBufferSecondsTenth(realBufTicks)
            : -1.0f;
        int instabilityLevel = computeInstabilityLevel(station.phase, realBufTicks);

        String statusText = resolveJadeStatusText(
            formed, rt.exclusivityConflict, station, route, crafting, frozenByUnload, deferredResumeForPlayer
        );

        return new StationJadeInfo(
            formed,
            stage.id(),
            station.phase.name(),
            statusText,
            targetName,
            targetDim,
            isOrbit,
            isBuild,
            minTier,
            station.insertedEyeId != null ? station.insertedEyeId : "",
            feRatio,
            manaRatio,
            sourceRatio,
            station.accountFe,
            reqFe,
            station.accountMana,
            reqMana,
            station.accountSource,
            reqSource,
            crafting,
            craftLabel,
            craftRatio,
            remainingWindow,
            bufferSeconds,
            eyeMissing,
            instabilityLevel
        );
    }

    public static String resolveJadeStatusText(
        boolean formed,
        @Nullable String conflict,
        StationRecord station,
        @Nullable RouteSpec route,
        boolean crafting
    ) {
        return resolveJadeStatusText(formed, conflict, station, route, crafting, false, false);
    }

    public static String resolveJadeStatusText(
        boolean formed,
        @Nullable String conflict,
        StationRecord station,
        @Nullable RouteSpec route,
        boolean crafting,
        boolean frozenByUnload,
        boolean deferredResumeForPlayer
    ) {
        if (conflict != null) return "仓口或发射台冲突";
        if (frozenByUnload) return "等待区块加载";
        if (deferredResumeForPlayer) return "等待附近玩家离开";
        if (!formed) return "结构未成型";
        if (crafting) return "前坛仪式中";
        boolean eyeMissing = (station.insertedEyeId == null || station.insertedEyeId.isEmpty())
            && (station.phase == StationPhase.READY || station.phase == StationPhase.IGNITED_LOCKED);
        return switch (station.phase) {
            case IDLE -> "待机";
            case EYE_LOADED -> "已装眼";
            case CHARGING -> "充能中";
            case OPENING -> "裂隙展开中";
            case READY -> {
                if (eyeMissing) yield "裂隙维持中 · 缺少维度之眼";
                if (route == null) yield "缓冲补能中";
                LaunchEnergyReadiness r = evaluateLaunchEnergyReadiness(station, route, route.minTier());
                if (!r.hasUnreservedTrip()) yield "补足本班航费中";
                if (!r.hasFullBuffer()) yield "缓冲补能中";
                if (!r.hasMinShieldSource()) yield "补足护盾魔源中";
                yield "裂隙就绪";
            }
            case IGNITED_LOCKED -> "发射锁定";
            case CLOSING -> "裂隙缝合中";
            case COLLAPSING -> "能量耗尽坍缩中";
        };
    }

    // -------------------------------------------------------------------------
    // Stable Public Hooks for 3B-2B AscensionFlightService
    // -------------------------------------------------------------------------
    public static final double LAUNCHPAD_CENTER_MAX_DIST_SQ = 0.64;

    /**
     * P1-2: Strict unique center-rocket station resolution.
     * Requires the rocket foot position to lie within horizontal distance squared {@code <= 0.64}
     * of the station origin center {@code (O.x + 0.5, O.z + 0.5)}, AND requires exactly one alive
     * Ad Astra rocket entity inside the launch shaft envelope.
     */
    @Nullable
    public static LaunchpadStationMatch findStationByLaunchpadCenter(
        @Nullable ServerLevel level,
        @Nullable BlockPos padPos,
        @Nullable Vec3 rocketPos
    ) {
        if (level == null || padPos == null || rocketPos == null) return null;
        LaunchpadStationMatch match = findStationByLaunchpad(level, padPos);
        if (match == null) return null;

        BlockPos origin = match.originPos();
        double cx = origin.getX() + 0.5;
        double cz = origin.getZ() + 0.5;
        double dx = rocketPos.x - cx;
        double dz = rocketPos.z - cz;
        if (dx * dx + dz * dz > LAUNCHPAD_CENTER_MAX_DIST_SQ) {
            return null;
        }

        AABB shaftBox = new AABB(
            origin.getX() + AscensionConstants.CLEARANCE_MIN_X,
            origin.getY() + AscensionConstants.CLEARANCE_MIN_Y - 1.0,
            origin.getZ() + AscensionConstants.CLEARANCE_MIN_Z,
            origin.getX() + AscensionConstants.CLEARANCE_MAX_X + 1.0,
            origin.getY() + AscensionConstants.CLEARANCE_MAX_Y + 1.0,
            origin.getZ() + AscensionConstants.CLEARANCE_MAX_Z + 1.0
        );
        int rocketCount = 0;
        for (Entity e : level.getEntitiesOfClass(Entity.class, shaftBox)) {
            if (!e.isAlive() || e.isRemoved()) continue;
            ResourceLocation key = BuiltInRegistries.ENTITY_TYPE.getKey(e.getType());
            if (key != null && "ad_astra".equals(key.getNamespace()) && key.getPath().contains("rocket")) {
                rocketCount++;
                if (rocketCount > 1) {
                    return null;
                }
            }
        }
        return rocketCount == 1 ? match : null;
    }

    @Nullable
    public static LaunchpadStationMatch findStationByLaunchpad(@Nullable ServerLevel level, @Nullable BlockPos padPos) {
        if (level == null || padPos == null) return null;
        ServerLevel overworld = level.getServer().overworld();
        if (level != overworld) return null;
        if (!ledgerBootstrapped) {
            bootstrapFromLedger(overworld);
        }

        AscensionLedgerData ledger = AscensionLedgerData.get(overworld);
        long padKey = padPos.asLong();

        BlockPos ownerCtrl = CLAIMED_PADS.get(padKey);
        if (ownerCtrl != null) {
            LaunchpadStationMatch match = verifyLaunchpadOwner(overworld, ledger, ownerCtrl, padKey);
            if (match != null) return match;
        }

        for (BlockPos ctrlPos : new ArrayList<>(RUNTIME_STATIONS.keySet())) {
            LaunchpadStationMatch match = verifyLaunchpadOwner(overworld, ledger, ctrlPos, padKey);
            if (match != null) return match;
        }
        return null;
    }

    @Nullable
    private static LaunchpadStationMatch verifyLaunchpadOwner(
        ServerLevel overworld,
        AscensionLedgerData ledger,
        BlockPos ctrlPos,
        long padKey
    ) {
        if (!overworld.isLoaded(ctrlPos)) return null;
        BlockState state = overworld.getBlockState(ctrlPos);
        if (!isStationControllerBlock(state)) return null;

        StationRecord station = ledger.getStation(ctrlPos);
        if (station == null || station.destroyed) return null;

        StationRuntime rt = RUNTIME_STATIONS.computeIfAbsent(ctrlPos, k -> new StationRuntime());
        rt.facing = resolveControllerFacing(state);
        refreshStructureAndClaims(overworld, ledger, station, rt);
        if (!isEffectivelyFormed(rt) || rt.lastStructure.launchpadCenterPos() == null) {
            return null;
        }
        if (!station.claimedPadPositions.contains(padKey)) {
            return null;
        }
        return new LaunchpadStationMatch(
            station,
            rt.lastStructure.stage(),
            rt.lastStructure.originPos(),
            rt.facing,
            rt.lastStructure.launchpadCenterPos()
        );
    }

    /**
     * Pure in-memory station ignition lock used by both {@link #lockStationForIgnition} and offline tests.
     * Reserves the eye slot for {@code voyageId}, attaches per-voyage 3-energy hold, captures
     * {@code closingRouteIndex}, and transitions the station into {@link StationPhase#IGNITED_LOCKED}.
     */
    public static boolean lockStationRecordForIgnition(
        AscensionLedgerData ledger,
        StationRecord station,
        String voyageId,
        long nowTick
    ) {
        if (ledger == null || station == null || station.destroyed || voyageId == null || voyageId.isEmpty()) {
            return false;
        }
        if (station.phase == StationPhase.IGNITED_LOCKED) {
            return voyageId.equals(station.activeVoyageId);
        }
        if (station.phase != StationPhase.READY) {
            return false;
        }
        if (station.insertedEyeId == null || station.insertedEyeId.isEmpty()) {
            return false;
        }

        releasePreIgnitionReservation(station);
        if (ledger.getVoyage(voyageId) != null) {
            if (!ledger.reserveEyeForVoyage(station.controllerPos, voyageId)) {
                return false;
            }
        } else {
            if (station.eyeReservedByVoyageId != null && !station.eyeReservedByVoyageId.equals(voyageId)) {
                return false;
            }
            station.eyeReservedByVoyageId = voyageId;
            station.activeVoyageId = voyageId;
        }

        long holdFe = station.reservedFe;
        long holdMana = station.reservedMana;
        long holdSource = station.reservedSource;
        if (holdFe <= 0L && holdMana <= 0L && holdSource <= 0L) {
            RouteSpec effRoute = resolveEffectiveRoute(station);
            if (effRoute != null) {
                holdFe = effRoute.feCost();
                holdMana = effRoute.manaCost();
                holdSource = effRoute.sourceCost();
            }
        }
        if (holdFe > 0L || holdMana > 0L || holdSource > 0L) {
            if (!ledger.attachEnergyHoldToVoyage(station.controllerPos, voyageId, holdFe, holdMana, holdSource)) {
                return false;
            }
        }

        RouteSpec closingRoute = resolveEffectiveRoute(station);
        if (closingRoute != null) {
            station.closingRouteIndex = closingRoute.index();
        }
        station.phase = StationPhase.IGNITED_LOCKED;
        station.phaseStartTick = nowTick;
        station.windowEndTick = nowTick + AscensionConstants.IGNITION_EXTEND_MAX;
        ledger.setDirty();
        return true;
    }

    public static boolean lockStationForIgnition(
        ServerLevel level,
        StationRecord station,
        String voyageId,
        long nowTick
    ) {
        if (level == null || station == null || station.destroyed || voyageId == null || voyageId.isEmpty()) {
            return false;
        }
        ServerLevel overworld = level.getServer().overworld();
        AscensionLedgerData ledger = AscensionLedgerData.get(overworld);
        if (!lockStationRecordForIgnition(ledger, station, voyageId, nowTick)) {
            return false;
        }

        StationRuntime rt = RUNTIME_STATIONS.computeIfAbsent(station.controllerPos, k -> new StationRuntime());
        if (overworld.isLoaded(station.controllerPos)) {
            rt.facing = resolveControllerFacing(overworld.getBlockState(station.controllerPos));
        }
        syncRiftIfNeeded(overworld, station, rt, nowTick, true);
        return true;
    }

    /**
     * Real-time structural integrity revalidation for {@link StationPhase#IGNITED_LOCKED} and
     * pre-crossing flight checks. Verifies controller block, structure formation, exclusivity,
     * required 3-energy hatches, full 3x3 launchpad, and stage requirement for the active route.
     */
    public static boolean revalidateStationIntegrity(@Nullable ServerLevel level, @Nullable StationRecord station) {
        if (level == null || station == null || station.destroyed) return false;
        ServerLevel overworld = level.getServer().overworld();
        if (overworld == null || !overworld.isLoaded(station.controllerPos)) return false;

        BlockState state = overworld.getBlockState(station.controllerPos);
        if (!isStationControllerBlock(state)) return false;

        AscensionLedgerData ledger = AscensionLedgerData.get(overworld);
        StationRuntime rt = RUNTIME_STATIONS.computeIfAbsent(station.controllerPos, k -> new StationRuntime());
        rt.facing = resolveControllerFacing(state);
        refreshStructureAndClaims(overworld, ledger, station, rt);

        if (!isEffectivelyFormed(rt)) return false;
        StructureCheckResult res = rt.lastStructure;
        if (res == null
            || !res.hasEnergyHatch()
            || !res.hasManaHatch()
            || !res.hasSourceHatch()
            || res.launchpadCenterPos() == null
            || res.launchpadAllPositions().size() != 9) {
            return false;
        }

        RouteSpec route = null;
        if (station.activeVoyageId != null) {
            VoyageRecord activeVoyage = ledger.getVoyage(station.activeVoyageId);
            if (activeVoyage != null) {
                route = AscensionConstants.findRouteByDimension(activeVoyage.targetDimension);
                if (route == null) {
                    OrbitSpec orbit = AscensionConstants.findOrbitByDimension(activeVoyage.targetDimension);
                    if (orbit != null) route = orbit.parentRoute();
                }
            }
        }
        if (route == null) {
            route = resolveEffectiveRoute(station);
        }
        return route == null || res.stage().meetsRequirement(route.stage());
    }

    private static void abortStationForIntegrityLoss(
        ServerLevel overworld,
        AscensionLedgerData ledger,
        StationRecord station,
        StationRuntime rt,
        long nowTick
    ) {
        VoyageRecord voyage = station.activeVoyageId != null ? ledger.getVoyage(station.activeVoyageId) : null;
        if (voyage != null && isVoyagePastOriginCommit(voyage.state)) {
            releaseLockedStationUiOnly(overworld, ledger, station, rt, voyage, nowTick);
            return;
        }
        if (voyage != null && (voyage.state == VoyageState.RESERVED || voyage.state == VoyageState.IGNITED)) {
            ledger.transitionVoyage(voyage.voyageId, VoyageState.ABORTED);
        }

        String abortedVoyageId = voyage != null ? voyage.voyageId : station.activeVoyageId;
        notifyCancelPreloads(overworld, station.controllerPos);
        onVoyageSettledOrAborted(overworld, station.controllerPos, abortedVoyageId, false, null, false, nowTick);

        IntegrityAbortListener listener = integrityAbortListener;
        if (listener != null) {
            try {
                listener.onStationIntegrityLost(overworld, station, voyage, nowTick);
            } catch (Throwable t) {
                CurvyMagicMod.LOGGER.warn("AscensionStationService integrity abort listener failed: {}", t.getMessage());
            }
        }

        if (voyage != null) {
            ServerPlayer rider = overworld.getServer().getPlayerList().getPlayer(voyage.riderUuid);
            if (rider != null) {
                rider.sendSystemMessage(Component.literal("§c基站结构受损，本次航次已安全中止，三能与维度之眼已退回基站"));
            }
        }
    }

    /**
     * P1-1 single authoritative atomic settlement core shared by production {@link #onVoyageSettledOrAborted}
     * and offline regression tests:
     * <ol>
     *   <li>Evaluates {@code matchesCurrent} BEFORE clearing any voyage/eye reservation IDs.</li>
     *   <li>Captures {@code closingRouteIndex} BEFORE clearing {@code insertedEyeId}.</li>
     *   <li>Commits/refunds eye and per-voyage 3-energy hold atomically by {@code voyageId}.</li>
     *   <li>ONLY when {@code matchesCurrent} is true, transitions station into 36-tick {@link StationPhase#CLOSING}
     *       (or leaves late/unrelated voyages isolated from a newer voyage occupying the station).</li>
     * </ol>
     *
     * @return {@code true} if the current station state transitioned and requires an immediate rift sync.
     */
    public static boolean settleStationForVoyage(
        AscensionLedgerData ledger,
        StationRecord station,
        @Nullable VoyageRecord voyage,
        @Nullable String voyageId,
        boolean eyeConsumed,
        long nowTick
    ) {
        return settleStationForVoyage(
            ledger,
            station,
            voyage,
            voyageId,
            eyeConsumed,
            eyeConsumed ? EyeCommitReason.TRANSFER_COMMITTED : null,
            nowTick
        );
    }

    public static boolean settleStationForVoyage(
        AscensionLedgerData ledger,
        @Nullable StationRecord station,
        @Nullable VoyageRecord voyage,
        @Nullable String voyageId,
        boolean eyeConsumed,
        @Nullable EyeCommitReason commitReason,
        long nowTick
    ) {
        return settleStationForVoyage(ledger, station, voyage, voyageId, eyeConsumed, commitReason, true, nowTick);
    }

    public static boolean settleStationForVoyage(
        AscensionLedgerData ledger,
        @Nullable StationRecord station,
        @Nullable VoyageRecord voyage,
        @Nullable String voyageId,
        boolean eyeConsumed,
        @Nullable EyeCommitReason commitReason,
        boolean stationFormed,
        long nowTick
    ) {
        if (ledger == null) {
            return false;
        }
        VoyageRecord resolvedVoyage = voyage != null
            ? voyage
            : (voyageId != null && !voyageId.isEmpty() ? ledger.getVoyage(voyageId) : null);
        boolean hasVid = voyageId != null && !voyageId.isEmpty();

        // P0: Detached locked eye settlement (controller broke while voyage was TRANSFERRING,
        // and may still be missing OR already rebuilt with a new controller at the same position).
        if (resolvedVoyage != null
            && resolvedVoyage.detachedLockedEyeId != null
            && !resolvedVoyage.detachedLockedEyeId.isEmpty()
            && !resolvedVoyage.eyeSettled) {
            if (eyeConsumed) {
                EyeCommitReason effReason = commitReason != null ? commitReason : EyeCommitReason.TRANSFER_COMMITTED;
                ledger.commitEyeConsumption(resolvedVoyage.voyageId, effReason);
                StationRecord holdTarget = station != null ? station : ledger.getStationByUuid(resolvedVoyage.controllerUuid);
                if (holdTarget != null) {
                    ledger.commitVoyageEnergyHold(holdTarget.controllerPos, resolvedVoyage.voyageId);
                    holdTarget.commitShieldSourceHold(resolvedVoyage.voyageId);
                }
            } else {
                ledger.refundEyeOnAbort(resolvedVoyage.voyageId, resolvedVoyage.riderUuid);
                StationRecord holdTarget = station != null ? station : ledger.getStationByUuid(resolvedVoyage.controllerUuid);
                if (holdTarget != null) {
                    ledger.releaseVoyageEnergyHold(holdTarget.controllerPos, resolvedVoyage.voyageId);
                    if (resolvedVoyage.shieldSourceConsumed) {
                        holdTarget.commitShieldSourceHold(resolvedVoyage.voyageId);
                    } else {
                        holdTarget.releaseShieldSourceHold(resolvedVoyage.voyageId);
                    }
                }
            }
            ledger.setDirty();
            // Never disturb a destroyed or newly rebuilt station at the original position!
            return false;
        }

        if (station == null || station.destroyed) {
            if (hasVid) {
                StationRecord holdTarget = station != null
                    ? station
                    : (resolvedVoyage != null ? ledger.getStationByUuid(resolvedVoyage.controllerUuid) : null);
                if (eyeConsumed) {
                    EyeCommitReason effReason = commitReason != null ? commitReason : EyeCommitReason.TRANSFER_COMMITTED;
                    ledger.commitEyeConsumption(voyageId, effReason);
                    if (holdTarget != null) {
                        ledger.commitVoyageEnergyHold(holdTarget.controllerPos, voyageId);
                        holdTarget.commitShieldSourceHold(voyageId);
                    }
                } else {
                    UUID fallbackOwner = resolvedVoyage != null
                        ? resolvedVoyage.riderUuid
                        : (holdTarget != null ? holdTarget.eyeOwnerUuid : null);
                    ledger.refundEyeOnAbort(voyageId, fallbackOwner);
                    if (holdTarget != null) {
                        ledger.releaseVoyageEnergyHold(holdTarget.controllerPos, voyageId);
                        if (resolvedVoyage != null && resolvedVoyage.shieldSourceConsumed) {
                            holdTarget.commitShieldSourceHold(voyageId);
                        } else {
                            holdTarget.releaseShieldSourceHold(voyageId);
                        }
                    }
                }
                if (station != null) {
                    station.releaseReservedEnergy();
                }
            }
            return false;
        }

        // 1. Evaluate matchesCurrent BEFORE clearing activeVoyageId or eyeReservedByVoyageId!
        boolean matchesCurrent = !hasVid
            || voyageId.equals(station.activeVoyageId)
            || voyageId.equals(station.eyeReservedByVoyageId);

        // 2. Capture closing route index BEFORE clearing insertedEyeId!
        int capturedRoute = resolveRouteIndexForClosing(station, resolvedVoyage);
        RouteSpec settledRoute = resolveEffectiveRoute(station);
        if (settledRoute == null && capturedRoute >= 0) {
            settledRoute = AscensionConstants.findRouteByIndex(capturedRoute);
        }

        // 3. Settle eye lock & per-voyage independent 3-energy hold atomically by voyageId.
        if (eyeConsumed) {
            if (hasVid) {
                EyeCommitReason effReason = commitReason != null ? commitReason : EyeCommitReason.TRANSFER_COMMITTED;
                ledger.commitEyeConsumption(voyageId, effReason);
                station.commitShieldSourceHold(voyageId);
            }
            boolean settledByHold = hasVid && ledger.commitVoyageEnergyHold(station.controllerPos, voyageId);
            if (!settledByHold && matchesCurrent) {
                station.commitReservedEnergy();
                if (resolvedVoyage != null) {
                    resolvedVoyage.energySettled = true;
                }
            }
        } else {
            if (hasVid) {
                UUID fallbackOwner = resolvedVoyage != null ? resolvedVoyage.riderUuid : null;
                ledger.refundEyeOnAbort(voyageId, fallbackOwner);
                ledger.releaseVoyageEnergyHold(station.controllerPos, voyageId);
                if (resolvedVoyage != null && resolvedVoyage.shieldSourceConsumed) {
                    station.commitShieldSourceHold(voyageId);
                } else {
                    station.releaseShieldSourceHold(voyageId);
                }
            }
            if (matchesCurrent) {
                station.releaseReservedEnergy();
            }
        }

        // 4. Late settlement for an older voyage MUST NOT disturb a newer voyage occupying the station.
        if (!matchesCurrent) {
            ledger.setDirty();
            return false;
        }

        station.activeVoyageId = null;
        station.eyeReservedByVoyageId = null;
        if (eyeConsumed) {
            station.insertedEyeId = null;
            station.eyeOwnerUuid = null;
            // 11.3 R7: Keep selectedTarget locked for always-open multi-departure while rift remains active!
            station.riftRouteLocked = true;
        }

        if (capturedRoute >= 0) {
            station.closingRouteIndex = capturedRoute;
        }

        // 5. 11.3 R7 post-voyage phase decision:
        //    - Damaged structure -> 100t CLOSING
        //    - Intact & maintenance supply available -> stay READY (always-open, preserving locked route)
        //    - Intact & maintenance exhausted -> 20t COLLAPSING
        if (!stationFormed) {
            station.closingStartLengthFrac = 1.0;
            station.closingStartOpenFrac = 1.0;
            station.phase = StationPhase.CLOSING;
            station.phaseStartTick = nowTick;
            station.windowEndTick = 0L;
        } else if (settledRoute != null && hasMaintenanceSupplyForNextTick(station, settledRoute)) {
            station.maintenanceBufferTicks = computeEquivalentBufferTicks(station, settledRoute);
            station.maintenanceUnstable = computeInstabilityLevel(StationPhase.READY, station.maintenanceBufferTicks) != AscensionNetwork.INSTABILITY_NORMAL;
            station.phase = StationPhase.READY;
            station.phaseStartTick = nowTick;
            station.windowEndTick = 0L;
        } else {
            station.closingStartLengthFrac = 1.0;
            station.closingStartOpenFrac = 1.0;
            station.maintenanceBufferTicks = 0;
            station.maintenanceUnstable = true;
            station.phase = StationPhase.COLLAPSING;
            station.phaseStartTick = nowTick;
            station.windowEndTick = 0L;
        }
        ledger.setDirty();
        return true;
    }

    public static void onVoyageSettledOrAborted(
        ServerLevel level,
        BlockPos ctrlPos,
        boolean eyeConsumed,
        long nowTick
    ) {
        if (level == null || ctrlPos == null) return;
        ServerLevel overworld = level.getServer().overworld();
        AscensionLedgerData ledger = AscensionLedgerData.get(overworld);
        StationRecord station = ledger.getStation(ctrlPos.immutable());
        String inferredVoyageId = null;
        if (station != null) {
            if (station.activeVoyageId != null && !station.activeVoyageId.isEmpty()) {
                inferredVoyageId = station.activeVoyageId;
            } else if (station.eyeReservedByVoyageId != null
                && !station.eyeReservedByVoyageId.startsWith(PRE_IGNITION_RESERVE_PREFIX)) {
                inferredVoyageId = station.eyeReservedByVoyageId;
            }
        }
        onVoyageSettledOrAborted(level, ctrlPos, inferredVoyageId, eyeConsumed, nowTick);
    }

    public static void onVoyageSettledOrAborted(
        ServerLevel level,
        BlockPos ctrlPos,
        @Nullable String voyageId,
        boolean eyeConsumed,
        long nowTick
    ) {
        onVoyageSettledOrAborted(
            level,
            ctrlPos,
            voyageId,
            eyeConsumed,
            eyeConsumed ? EyeCommitReason.TRANSFER_COMMITTED : null,
            nowTick
        );
    }

    public static void onVoyageSettledOrAborted(
        ServerLevel level,
        BlockPos ctrlPos,
        @Nullable String voyageId,
        boolean eyeConsumed,
        @Nullable EyeCommitReason commitReason,
        long nowTick
    ) {
        onVoyageSettledOrAborted(level, ctrlPos, voyageId, eyeConsumed, commitReason, true, nowTick);
    }

    public static void onVoyageSettledOrAborted(
        ServerLevel level,
        BlockPos ctrlPos,
        @Nullable String voyageId,
        boolean eyeConsumed,
        @Nullable EyeCommitReason commitReason,
        boolean assumeFormed,
        long nowTick
    ) {
        if (level == null || ctrlPos == null) return;
        ServerLevel overworld = level.getServer().overworld();
        AscensionLedgerData ledger = AscensionLedgerData.get(overworld);
        BlockPos immutablePos = ctrlPos.immutable();
        StationRecord station = ledger.getStation(immutablePos);
        StationRuntime rt = RUNTIME_STATIONS.get(immutablePos);
        VoyageRecord voyage = voyageId != null ? ledger.getVoyage(voyageId) : null;

        if (station == null || station.destroyed) {
            // Destroyed/deleted controller fallback: settle detachedLockedEyeId & energy hold safely.
            settleStationForVoyage(ledger, station, voyage, voyageId, eyeConsumed, commitReason, false, nowTick);
            Direction dir = rt != null ? rt.facing : Direction.SOUTH;
            broadcastInactiveRift(overworld, immutablePos, AscensionGeometry.originFromController(immutablePos, dir), dir);
            return;
        }

        boolean stationFormed = assumeFormed && (rt == null || isEffectivelyFormed(rt));
        boolean stationUpdated = settleStationForVoyage(
            ledger,
            station,
            voyage,
            voyageId,
            eyeConsumed,
            commitReason,
            stationFormed,
            nowTick
        );
        if (!stationUpdated) {
            return;
        }

        StationRuntime activeRt = rt != null ? rt : RUNTIME_STATIONS.computeIfAbsent(immutablePos, k -> new StationRuntime());
        if (!eyeConsumed && station.insertedEyeId != null && station.phase != StationPhase.READY) {
            activeRt.holdInEyeLoaded = true;
        } else if (station.insertedEyeId == null) {
            activeRt.holdInEyeLoaded = false;
        }
        if (overworld.isLoaded(immutablePos)) {
            activeRt.facing = resolveControllerFacing(overworld.getBlockState(immutablePos));
        }
        syncRiftIfNeeded(overworld, station, activeRt, nowTick, true);
    }

    /**
     * Resolves the player's current FTB Teams UUID via safe reflection, matching {@code W4FtbBridge}
     * fail-closed semantics. Returns {@code null} when FTB Teams is absent, unloaded, or returns no team.
     */
    @Nullable
    public static UUID resolvePlayerTeamUuid(@Nullable ServerPlayer player) {
        if (player == null) return null;
        try {
            if (!ftbResolved) {
                ftbResolved = true;
                Class<?> apiCls = Class.forName("dev.ftb.mods.ftbteams.api.FTBTeamsAPI");
                ftbApiMethod = apiCls.getMethod("api");
            }
            if (ftbApiMethod == null) return null;
            Object api = ftbApiMethod.invoke(null);
            if (api == null) return null;

            Method isLoaded = findNoArgMethod(api.getClass(), "isManagerLoaded");
            if (isLoaded == null || !Boolean.TRUE.equals(isLoaded.invoke(api))) {
                return null;
            }
            Method getMgr = findNoArgMethod(api.getClass(), "getManager");
            if (getMgr == null) return null;
            Object mgr = getMgr.invoke(api);
            if (mgr == null) return null;

            Method getTeam = null;
            try {
                getTeam = mgr.getClass().getMethod("getTeamForPlayer", ServerPlayer.class);
            } catch (NoSuchMethodException ignored) {
                for (Method m : mgr.getClass().getMethods()) {
                    if ("getTeamForPlayer".equals(m.getName()) && m.getParameterCount() == 1) {
                        getTeam = m;
                        break;
                    }
                }
            }
            if (getTeam == null) return null;

            Object optObj = getTeam.invoke(mgr, player);
            if (!(optObj instanceof Optional<?> opt) || opt.isEmpty()) {
                return null;
            }
            Object team = opt.get();
            Method getId = findNoArgMethod(team.getClass(), "getId");
            if (getId == null) return null;
            Object id = getId.invoke(team);
            return id instanceof UUID uuid ? uuid : null;
        } catch (Throwable t) {
            CurvyMagicMod.LOGGER.debug("AscensionStationService FTB Teams lookup unavailable: {}", t.getMessage());
            return null;
        }
    }

    // -------------------------------------------------------------------------
    // Target & Utility Helpers
    // -------------------------------------------------------------------------
    public static boolean isStationBuildTarget(@Nullable String selectedTarget) {
        return selectedTarget != null && selectedTarget.startsWith(STATION_BUILD_PREFIX);
    }

    public static String extractTargetDimension(@Nullable String selectedTarget) {
        if (selectedTarget == null) return "";
        if (selectedTarget.startsWith(STATION_BUILD_PREFIX)) {
            return selectedTarget.substring(STATION_BUILD_PREFIX.length());
        }
        return selectedTarget;
    }

    public static List<BlockPos> getActiveStationPositions() {
        return Collections.unmodifiableList(new ArrayList<>(RUNTIME_STATIONS.keySet()));
    }

    @Nullable
    public static RouteSpec resolveEffectiveRoute(StationRecord station) {
        if (station == null) return null;
        String dim = extractTargetDimension(station.selectedTarget);
        if (!dim.isEmpty()) {
            RouteSpec r = AscensionConstants.findRouteByDimension(dim);
            if (r != null) return r;
            OrbitSpec o = AscensionConstants.findOrbitByDimension(dim);
            if (o != null) return o.parentRoute();
        }
        return AscensionConstants.findRouteByEye(station.insertedEyeId);
    }

    private static int resolveMinRocketTier(String selectedTarget, @Nullable String eyeId) {
        String dim = extractTargetDimension(selectedTarget);
        OrbitSpec orbit = AscensionConstants.findOrbitByDimension(dim);
        if (orbit != null) return orbit.minTier();
        RouteSpec route = AscensionConstants.findRouteByDimension(dim);
        if (route != null) return route.minTier();
        RouteSpec byEye = AscensionConstants.findRouteByEye(eyeId);
        return byEye != null ? byEye.minTier() : 1;
    }

    private static String formatTargetLabel(@Nullable String selectedTarget) {
        if (selectedTarget == null || selectedTarget.isEmpty()) return "未选择";
        boolean build = isStationBuildTarget(selectedTarget);
        String dim = extractTargetDimension(selectedTarget);
        RouteSpec route = AscensionConstants.findRouteByDimension(dim);
        if (route != null) return route.displayName() + "地表";
        OrbitSpec orbit = AscensionConstants.findOrbitByDimension(dim);
        if (orbit != null) {
            String orbitName = formatOrbitDisplayName(dim);
            return build ? orbitName + "建站" : orbitName;
        }
        return dim;
    }

    private static String formatOrbitDisplayName(String dimId) {
        return switch (dimId) {
            case "ad_astra:earth_orbit" -> "主世界轨道";
            case "ad_astra:moon_orbit" -> "月球轨道";
            case "ad_astra:mars_orbit" -> "火星轨道";
            case "ad_astra:venus_orbit" -> "金星轨道";
            case "ad_astra:mercury_orbit" -> "水星轨道";
            case "ad_astra:glacio_orbit" -> "霜原星轨道";
            default -> dimId;
        };
    }

    private static void sendStructureOrIdleStatus(ServerPlayer player, StationRecord station, StationRuntime rt) {
        if (rt.exclusivityConflict != null) {
            player.sendSystemMessage(Component.literal("§c基站冲突：" + rt.exclusivityConflict));
            return;
        }
        if (rt.lastStructure == null || !rt.lastStructure.isFormed()) {
            BlockPos miss = rt.lastStructure != null ? rt.lastStructure.missingPos() : null;
            String expected = rt.lastStructure != null ? rt.lastStructure.missingExpected() : null;
            String rawFailure = rt.lastStructure != null ? rt.lastStructure.failureReason() : null;
            if (expected != null && !expected.isBlank()) {
                String lowerExp = expected.toLowerCase(Locale.ROOT);
                String lowerFail = rawFailure != null ? rawFailure.toLowerCase(Locale.ROOT) : "";
                if (lowerFail.contains("missing required hatch types")
                    || lowerExp.contains("energy_input_hatch")
                    || lowerExp.contains("mana_input_hatch")
                    || lowerExp.contains("source_input_hatch")) {
                    String cn = formatStructureFailureForPlayer(rawFailure != null ? rawFailure : expected);
                    player.sendSystemMessage(Component.literal("§e结构未成型，" + cn + "。也可安装星穹输入总成"));
                } else if (lowerExp.contains("launch_pad")) {
                    player.sendSystemMessage(Component.literal("§e结构未成型，请检查发射台方向与 3×3 完整性"));
                } else if (lowerExp.contains("polished_deepslate")
                    || lowerExp.contains("allowed_hatch")
                    || lowerExp.contains("port")
                    || lowerExp.contains("*_input_hatch")) {
                    if (miss != null) {
                        player.sendSystemMessage(Component.literal(
                            "§e结构未成型，坐标 " + miss.getX() + " " + miss.getY() + " " + miss.getZ() + " 需要磨制深板岩或合法输入仓"
                        ));
                    } else {
                        player.sendSystemMessage(Component.literal("§e结构未成型，需要磨制深板岩或合法输入仓"));
                    }
                } else if (lowerExp.contains("valid_build_height")) {
                    player.sendSystemMessage(Component.literal("§e结构未成型，结构建造高度超出世界限制"));
                } else if (miss != null) {
                    player.sendSystemMessage(
                        Component.literal("§e结构未成型，缺失坐标 " + miss.getX() + " " + miss.getY() + " " + miss.getZ() + " 需要 ")
                            .append(formatBlockDisplayComponent(expected))
                    );
                } else {
                    player.sendSystemMessage(Component.literal("§e结构未成型，请检查基站结构"));
                }
            } else {
                player.sendSystemMessage(Component.literal("§e结构未成型，请检查基站结构"));
            }
            return;
        }
        String stageText = rt.lastStructure.stage() == Stage.OUTER ? "外环成型" : "内环成型";
        player.sendSystemMessage(Component.literal(
            "§a基站就绪：" + stageText
                + "，蓄能 FE " + station.accountFe
                + " / 魔力 " + station.accountMana
                + " / 魔源 " + station.accountSource
        ));
    }

    /**
     * 0.19.3 P1: Pure formatter for READY-phase right-click status message, strictly reading real
     * maintenance buffer ({@link #computeEquivalentBufferTicks}) while using {@link #evaluateLaunchEnergyReadiness}
     * for pending launch-energy diagnostics.
     */
    public static String formatReadyRiftStatusMessage(StationRecord station, @Nullable RouteSpec route) {
        String target = formatTargetLabel(station.selectedTarget);
        int realBufTicks = route != null ? computeEquivalentBufferTicks(station, route) : station.maintenanceBufferTicks;
        String bufStr = formatBufferSecondsFloor(realBufTicks);
        boolean eyeMissing = station.insertedEyeId == null || station.insertedEyeId.isEmpty();
        if (eyeMissing) {
            return "§e裂隙维持中，目标：" + target + "，缺少维度之眼，维持缓冲 " + bufStr + "，可补充同种之眼或潜行右键收缝";
        }
        LaunchEnergyReadiness readiness = route != null
            ? evaluateLaunchEnergyReadiness(station, route, route.minTier())
            : null;
        if (readiness != null && !readiness.isReadyToLaunch()) {
            String pending = !readiness.hasUnreservedTrip()
                ? "本班航费"
                : (!readiness.hasFullBuffer() ? "20.0s 维持缓冲" : "最低阶护盾魔源");
            return "§e裂隙维持中，目标：" + target + "，维持缓冲 " + bufStr + "，待补足" + pending + "后方可发射，潜行右键可收缝";
        }
        return "§a裂隙已开启，目标：" + target + "，维持缓冲 " + bufStr + "，潜行右键可收缝";
    }

    private static void sendChargeOrRiftStatus(
        ServerPlayer player,
        StationRecord station,
        StationRuntime rt,
        long nowTick
    ) {
        RouteSpec route = resolveEffectiveRoute(station);
        if (route == null && station.closingRouteIndex >= 0) {
            route = AscensionConstants.findRouteByIndex(station.closingRouteIndex);
        }
        String target = formatTargetLabel(station.selectedTarget);
        if (station.phase == StationPhase.READY) {
            player.sendSystemMessage(Component.literal(formatReadyRiftStatusMessage(station, route)));
            return;
        }
        if (station.phase == StationPhase.OPENING) {
            long openRemainTicks = Math.max(0L, (station.phaseStartTick + AscensionConstants.OPEN_TICKS) - nowTick);
            long secs = (openRemainTicks + 19L) / 20L;
            player.sendSystemMessage(Component.literal("§b裂隙正在展开，目标：" + target + "，剩余 " + secs + " 秒，潜行右键可取消开缝"));
            return;
        }
        if (station.phase == StationPhase.IGNITED_LOCKED) {
            player.sendSystemMessage(Component.literal("§6火箭发射锁定中，目标：" + target));
            return;
        }
        if (station.phase == StationPhase.CLOSING) {
            player.sendSystemMessage(Component.literal("§e裂隙正在缝合。"));
            return;
        }
        if (station.phase == StationPhase.COLLAPSING) {
            player.sendSystemMessage(Component.literal("§c能量耗尽，裂隙正在坍缩。"));
            return;
        }
        if (route != null) {
            long reqFe = route.feCost() + AscensionConstants.computeMaintenanceBufferRequired(route.feCost());
            long reqMana = route.manaCost() + AscensionConstants.computeMaintenanceBufferRequired(route.manaCost());
            long reqSource = route.sourceCost() + AscensionConstants.computeMaintenanceBufferRequired(route.sourceCost());
            player.sendSystemMessage(Component.literal(
                "§b目标：" + target
                    + "，FE " + station.getAvailableFe() + "/" + reqFe
                    + "，魔力 " + station.getAvailableMana() + "/" + reqMana
                    + "，魔源 " + station.getAvailableSource() + "/" + reqSource
            ));
        }
    }

    // -------------------------------------------------------------------------
    // MBD2 / Reflection & Inventory Utilities
    // -------------------------------------------------------------------------
    @Nullable
    private static Object getMbdTrait(BlockEntity be, String traitName) {
        try {
            if (!mbdResolved) {
                mbdResolved = true;
                Class<?> iMachineCls = Class.forName("com.lowdragmc.mbd2.api.machine.IMachine");
                mbdOfMachineMethod = iMachineCls.getMethod("ofMachine", BlockEntity.class);
                Class<?> mbdMachineCls = Class.forName("com.lowdragmc.mbd2.common.machine.MBDMachine");
                mbdGetTraitByNameMethod = mbdMachineCls.getMethod("getTraitByName", String.class);
            }
            if (mbdOfMachineMethod == null || mbdGetTraitByNameMethod == null) return null;
            Object optObj = mbdOfMachineMethod.invoke(null, be);
            if (!(optObj instanceof Optional<?> opt) || opt.isEmpty()) return null;
            Object machine = opt.get();
            if (!mbdGetTraitByNameMethod.getDeclaringClass().isInstance(machine)) return null;
            return mbdGetTraitByNameMethod.invoke(machine, traitName);
        } catch (Throwable ignored) {
            return null;
        }
    }

    private static void markMbdTraitDirty(Object trait, BlockEntity fallbackBe) {
        try {
            Method getMachine = findNoArgMethod(trait.getClass(), "getMachine");
            if (getMachine != null) {
                Object machine = getMachine.invoke(trait);
                if (machine != null) {
                    invokeNoArgSafe(machine, "markDirty");
                    return;
                }
            }
        } catch (Throwable ignored) {
            // Fall through
        }
        fallbackBe.setChanged();
    }

    @Nullable
    private static Object getFieldValue(Object target, String fieldName) {
        Class<?> cls = target.getClass();
        while (cls != null && cls != Object.class) {
            try {
                Field f = cls.getDeclaredField(fieldName);
                f.setAccessible(true);
                return f.get(target);
            } catch (NoSuchFieldException ignored) {
                cls = cls.getSuperclass();
            } catch (Throwable t) {
                return null;
            }
        }
        return null;
    }

    @Nullable
    private static Method findNoArgMethod(Class<?> cls, String... names) {
        for (String name : names) {
            try {
                return cls.getMethod(name);
            } catch (NoSuchMethodException ignored) {
                // try next
            }
        }
        return null;
    }

    private static void invokeNoArgSafe(Object target, String methodName) {
        try {
            Method m = findNoArgMethod(target.getClass(), methodName);
            if (m != null) m.invoke(target);
        } catch (Throwable ignored) {
            // ignore
        }
    }

    private static boolean isStationControllerBlock(BlockState state) {
        return AscensionConstants.STATION_CONTROLLER_ID.equals(getBlockId(state));
    }

    private static String getBlockId(BlockState state) {
        ResourceLocation key = BuiltInRegistries.BLOCK.getKey(state.getBlock());
        return key != null ? key.toString() : "minecraft:air";
    }

    private static Direction resolveControllerFacing(BlockState state) {
        for (Property<?> prop : state.getProperties()) {
            String n = prop.getName();
            if ("facing".equals(n) || "front_facing".equals(n)) {
                Object v = state.getValue(prop);
                if (v instanceof Direction dir) {
                    return AscensionGeometry.normalizeHorizontal(dir);
                }
            }
        }
        return Direction.SOUTH;
    }

    private static ItemStack createItemStack(String itemId, int count) {
        if (itemId == null || itemId.isEmpty() || count <= 0) return ItemStack.EMPTY;
        ResourceLocation rl = ResourceLocation.tryParse(itemId);
        if (rl == null) return ItemStack.EMPTY;
        Item item = BuiltInRegistries.ITEM.getOptional(rl).orElse(null);
        if (item == null) return ItemStack.EMPTY;
        return new ItemStack(item, count);
    }

    private static void giveOrDropToPlayer(ServerPlayer player, ItemStack stack) {
        if (stack.isEmpty()) return;
        if (!player.getInventory().add(stack)) {
            player.drop(stack, false);
        }
    }

    private static void dropItemAbove(ServerLevel level, BlockPos pos, ItemStack stack) {
        if (stack.isEmpty()) return;
        ItemEntity entity = new ItemEntity(
            level,
            pos.getX() + 0.5,
            pos.getY() + 1.25,
            pos.getZ() + 0.5,
            stack
        );
        entity.setDefaultPickUpDelay();
        level.addFreshEntity(entity);
    }

    private static List<ItemStack> deserializeInventoryTag(ServerLevel level, @Nullable CompoundTag tag) {
        if (tag == null || tag.isEmpty()) return List.of();
        List<ItemStack> items = new ArrayList<>();
        ListTag list = tag.contains("Items", Tag.TAG_LIST)
            ? tag.getList("Items", Tag.TAG_COMPOUND)
            : tag.getList("Slots", Tag.TAG_COMPOUND);
        for (int i = 0; i < list.size(); i++) {
            ItemStack parsed = ItemStack.parseOptional(level.registryAccess(), list.getCompound(i));
            if (!parsed.isEmpty()) {
                items.add(parsed);
            }
        }
        return items;
    }

    private static String formatItemName(String itemId) {
        RouteSpec r = AscensionConstants.findRouteByEye(itemId);
        if (r != null) return r.eyeLabel();
        if ("neovitae:weak_tau".equals(itemId)) return "弱血果";
        if ("neovitae:raw_demonite".equals(itemId)) return "粗恶魔晶";
        int idx = itemId.indexOf(':');
        return idx >= 0 ? itemId.substring(idx + 1) : itemId;
    }

    private static double ratioOf(long current, long required) {
        if (required <= 0L) return current > 0L ? 1.0 : 0.0;
        return Math.min(1.0, Math.max(0.0, (double) current / (double) required));
    }

    private static long computeRiftSeed(BlockPos pos, long nowTick) {
        long h = pos.asLong() ^ (nowTick * 0x9E3779B97F4A7C15L);
        h = (h ^ (h >>> 30)) * 0xBF58476D1CE4E5B9L;
        h = (h ^ (h >>> 27)) * 0x94D049BB133111EBL;
        h ^= (h >>> 31);
        return h == 0L ? 1L : h;
    }
}
