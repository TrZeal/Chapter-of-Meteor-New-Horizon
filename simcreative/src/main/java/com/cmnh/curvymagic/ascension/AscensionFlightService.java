package com.cmnh.curvymagic.ascension;

import com.cmnh.curvymagic.CurvyMagicMod;
import com.cmnh.curvymagic.ascension.AscensionConstants.OrbitSpec;
import com.cmnh.curvymagic.ascension.AscensionConstants.RouteSpec;
import com.cmnh.curvymagic.ascension.AscensionGeometry.PlaneCrossOutcome;
import com.cmnh.curvymagic.ascension.AscensionGeometry.PlaneCrossResult;
import com.cmnh.curvymagic.ascension.AscensionLedgerData.EyeCommitReason;
import com.cmnh.curvymagic.ascension.AscensionLedgerData.PendingEyeClaim;
import com.cmnh.curvymagic.ascension.AscensionLedgerData.ReturnRight;
import com.cmnh.curvymagic.ascension.AscensionLedgerData.StationPhase;
import com.cmnh.curvymagic.ascension.AscensionLedgerData.StationRecord;
import com.cmnh.curvymagic.ascension.AscensionLedgerData.StrandedCargoRecord;
import com.cmnh.curvymagic.ascension.AscensionLedgerData.UnderTierConfirm;
import com.cmnh.curvymagic.ascension.AscensionLedgerData.VoyageRecord;
import com.cmnh.curvymagic.ascension.AscensionLedgerData.VoyageState;
import com.cmnh.curvymagic.ascension.AscensionLedgerData.WreckageClaim;
import com.cmnh.curvymagic.ascension.AscensionNetwork.RocketShieldSyncPayload;
import com.cmnh.curvymagic.ascension.AscensionStationService.LaunchpadStationMatch;
import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.util.ArrayList;
import java.util.Collection;
import java.util.Date;
import java.util.Iterator;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import javax.annotation.Nullable;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.particles.ParticleTypes;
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
import net.minecraft.server.level.TicketType;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.TagKey;
import net.minecraft.world.Container;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.damagesource.DamageTypes;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.decoration.ArmorStand;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.dimension.end.EndDragonFight;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.material.Fluid;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.neoforge.attachment.AttachmentType;
import net.neoforged.neoforge.attachment.IAttachmentHolder;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.entity.EntityJoinLevelEvent;
import net.neoforged.neoforge.event.entity.living.LivingDeathEvent;
import net.neoforged.neoforge.event.entity.living.LivingIncomingDamageEvent;
import net.neoforged.neoforge.event.entity.player.AttackEntityEvent;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.event.entity.player.PlayerInteractEvent;
import net.neoforged.neoforge.event.level.BlockEvent;
import net.neoforged.neoforge.event.server.ServerStartedEvent;
import net.neoforged.neoforge.event.server.ServerStartingEvent;
import net.neoforged.neoforge.event.server.ServerStoppingEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent;
import net.neoforged.neoforge.fluids.FluidStack;
import net.neoforged.neoforge.fluids.capability.IFluidHandler;
import net.neoforged.neoforge.fluids.capability.IFluidHandlerItem;
import net.neoforged.neoforge.items.IItemHandler;
import net.neoforged.neoforge.items.IItemHandlerModifiable;
import net.neoforged.neoforge.registries.NeoForgeRegistries;
import net.neoforged.neoforge.server.ServerLifecycleHooks;

/**
 * Dimensional Ascension flight, throat plane-crossing, non-destructive detonation, Y>=500 airburst,
 * orbital void-fall rescue, normal return channeling, III-B emergency return, NASA T1 workbench
 * certification, and one-time cross-dimension transfer ticket authority (spec 11.2 / ABBA).
 *
 * <p>All optional third-party mod interactions (Ad Astra, FTB Quests) use guarded reflection so the
 * class compiles and executes cleanly offline without hard mod dependencies.</p>
 */
public final class AscensionFlightService {
    public static final double STRANDED_CLAIM_MAX_DIST = 12.0;
    public static final double POD_INTERACT_MAX_DIST = 8.0;
    public static final long TRANSFER_TICKET_TTL_MS = 15_000L;
    public static final String RECOVERY_POD_TAG = "cmnh_ascension_recovery_pod";
    public static final String RECOVERY_OWNER_PREFIX = "cmnh_pod_owner:";
    public static final String RECOVERY_VOYAGE_PREFIX = "cmnh_pod_voyage:";
    public static final String NASA_WORKBENCH_ID = "ad_astra:nasa_workbench";
    public static final long QUEST_ID_FIRST_IGNITION = 0x7F0B000000000010L;
    public static final long TASK_ID_FIRST_IGNITION_ROCKET = 0x7F0B000000000011L;
    public static final long TASK_ID_FIRST_IGNITION_FUEL = 0x7F0B000000000013L;
    public static final long TASK_ID_FIRST_IGNITION_EYE = 0x7F0B000000000014L;
    /** Dedicated region ticket type so Ascension chunk preloads never disturb other mods' forced chunks. */
    public static final TicketType<String> ASCENSION_CHUNK_TICKET =
        TicketType.create("cmnh_ascension", String::compareTo);
    /** Post-ignition voyage deadline comfortably covering 200t countdown + ~87t climb to O.y+23. */
    public static final long IGNITED_VOYAGE_DEADLINE_TICKS = 600L;
    private static final int CHUNK_TICKET_RADIUS = 2;

    private static final int ROCKET_CARGO_SLOTS = 10;
    private static final double PROTECT_MOVE_THRESHOLD_SQ = 0.25;
    private static final double MAX_SINGLE_TICK_JUMP_SQ = 16.0 * 16.0;
    private static final int ORBIT_PLATFORM_Y = 100;
    private static final int ORBIT_FALL_RESCUE_MARGIN = 12;
    private static final TagKey<Fluid> OXYGEN_FLUID_TAG =
        TagKey.create(Registries.FLUID, ResourceLocation.fromNamespaceAndPath("ad_astra", "oxygen"));

    private static volatile boolean registered = false;
    private static volatile boolean startupReconciled = false;

    /** Last server-side foot position per rocket UUID for swept plane-crossing evaluation. */
    private static final Map<UUID, Vec3> LAST_FOOT_POS = new ConcurrentHashMap<>();
    /** Rocket UUID -> bound active voyage ID. */
    private static final Map<UUID, String> ACTIVE_VOYAGE_BY_ROCKET = new ConcurrentHashMap<>();
    /** Player UUID -> active 100-tick normal return channel. */
    private static final Map<UUID, ReturnChannelState> ACTIVE_RETURN_CHANNELS = new ConcurrentHashMap<>();
    /** Player UUID -> active 200-tick post-landing protection state. */
    private static final Map<UUID, LandingProtectionState> POST_LAND_PROTECTIONS = new ConcurrentHashMap<>();
    /** Entity UUID -> one-time exact cross-dimension transfer authorization ticket. */
    private static final Map<UUID, TransferTicket> ONE_TIME_TICKETS = new ConcurrentHashMap<>();
    /** Voyage ID -> active ASCENSION_CHUNK_TICKET region ticket. */
    private static final Map<String, PreloadTicket> ACTIVE_PRELOAD_TICKETS = new ConcurrentHashMap<>();
    /** Rocket UUID -> pending RESERVED async preload voyage ID before ignition approval. */
    private static final Map<UUID, String> PENDING_PRELOAD_VOYAGE_BY_ROCKET = new ConcurrentHashMap<>();
    /** Voyage ID -> consecutive server ticks all 3x3 origin entity sections have been loaded during cold-restart reconcile. */
    private static final Map<String, Integer> TRANSFERRING_ENTITY_READY_TICKS = new ConcurrentHashMap<>();
    /** Voyage ID -> active 3x3 (9-chunk) origin audit chunk ticket hold during TRANSFERRING cold-restart reconcile. */
    private static final Map<String, AuditChunkHold> ACTIVE_AUDIT_CHUNK_HOLDS = new ConcurrentHashMap<>();
    /** Short-lived placement tokens (dimId@padPosLong -> placer) matching RightClickBlock -> EntityJoinLevelEvent within <= 2 ticks. */
    private static final Map<String, PendingRocketPlacer> PENDING_ROCKET_PLACERS = new ConcurrentHashMap<>();
    /** Voyage ID -> consecutive ticks origin 3x3 was naturally entity-loaded with owner online yet rocket entity remained absent. */
    private static final Map<String, Integer> PENDING_RECOVERY_MISSING_TICKS = new ConcurrentHashMap<>();
    /** Rocket UUID -> actual post-burn remaining fuel captured right after native consumeFuel(false). */
    private static final Map<UUID, RocketFuelInfo> POST_IGNITION_FUEL_BY_ROCKET = new ConcurrentHashMap<>();
    /** Rocket UUID -> overworld gameTime of the last native consumeFuel(false) execution (for same-tick refill delta). */
    private static final Map<UUID, Long> LAST_NATIVE_BURN_TICK_BY_ROCKET = new ConcurrentHashMap<>();
    /** 11.3 R7: Player UUID -> overworld gameTime when breach lethal damage was applied (suppresses same-tick bare-contact re-hit). */
    private static final Map<UUID, Long> BREACH_DAMAGED_TICK_BY_PLAYER = new ConcurrentHashMap<>();
    /** 0.19.1 P2-5: Per-rocket-entity shield sync tracker preserving original stateStartTick across same-state heartbeats. */
    private record RocketShieldSyncTracker(byte shieldState, long stateStartTick, long lastSentTick) {}
    private static final Map<Integer, RocketShieldSyncTracker> ROCKET_SHIELD_SYNC_TRACKER = new ConcurrentHashMap<>();

    private static final int COLD_RESTART_MIN_READY_TICKS = 2;
    public static final int AUDIT_CONFIRM_CONSECUTIVE_TICKS = COLD_RESTART_MIN_READY_TICKS;
    public static final long ROCKET_PLACER_TOKEN_TTL_TICKS = 2L;
    private static final Set<String> EXACT_ROCKET_IDS = Set.of(
        "ad_astra:tier_1_rocket",
        "ad_astra:tier_2_rocket",
        "ad_astra:tier_3_rocket",
        "ad_astra:tier_4_rocket"
    );

    static {
        bindServiceCallbacks();
    }

    private AscensionFlightService() {}

    /** Binds decoupled cross-service callbacks without requiring NeoForge EVENT_BUS bootstrap. */
    public static void bindServiceCallbacks() {
        AscensionCommand.returnHandler = AscensionFlightService::executeEmergencyReturn;
        AscensionCommand.statusHandler = AscensionFlightService::printAdminStatus;
        AscensionNetwork.underTierReleaseEntityHandler = AscensionFlightService::handleUnderTierReleasePacket;
        AscensionNetwork.underTierReleaseHandler = player -> {
            Entity vehicle = player.getVehicle();
            if (vehicle != null && isRocketEntity(vehicle)) {
                markUnderTierKeyReleased(player.getUUID(), vehicle.getUUID());
            }
        };
        AscensionStationService.integrityAbortListener = AscensionFlightService::onStationIntegrityAborted;
        AscensionStationService.stationIgnitionTimeoutHandler = AscensionFlightService::abortVoyageOnStationTimeout;
        AscensionStationService.stationCancelPreloadsHandler = AscensionFlightService::cancelReservedPreloadsForController;
        AscensionStationService.stationBrokenIgnitedAbortHandler = AscensionFlightService::abortIgnitedVoyageOnBrokenController;
    }

    // -------------------------------------------------------------------------
    // Public Decision, Reconciliation Enums & Internal Transient Records
    // -------------------------------------------------------------------------
    public enum TransferReconcileAction {
        FREEZE_FOR_AUDIT,
        ABORT_SOURCE_ROCKET_INTACT,
        ABORT_RECORD_WRECKAGE,
        ABORT_NO_CARGO,
        LAND_DESTROY_SOURCE_AND_PARK,
        LAND_PARK_STRANDED,
        LAND_ALREADY_HANDED_OVER
    }

    public enum TransferReconcileOutcome {
        WAIT_FREEZE_FOR_ENTITIES,
        FREEZE_FOR_AUDIT,
        ABORT_SOURCE_ROCKET_INTACT,
        ABORT_RECORD_WRECKAGE,
        ABORT_NO_CARGO,
        LAND_DESTROY_SOURCE_AND_PARK,
        LAND_PARK_STRANDED,
        LAND_ALREADY_HANDED_OVER
    }

    private record AuditChunkHold(
        String dimId,
        int centerChunkX,
        int centerChunkZ,
        String ticketKey
    ) {}

    public record PendingRocketPlacer(
        UUID placerUuid,
        @Nullable UUID teamUuid,
        @Nullable String expectedRocketItemId,
        long placedTick
    ) {
        public PendingRocketPlacer(UUID placerUuid, @Nullable UUID teamUuid, long placedTick) {
            this(placerUuid, teamUuid, null, placedTick);
        }
    }

    public record IgnitionDecision(
        boolean allowLaunch,
        boolean managedByStation,
        boolean underTierForced,
        @Nullable String voyageId,
        @Nullable String denyMessage
    ) {}

    private record RocketCargoSnapshot(
        CompoundTag inventoryTag,
        long remainingFuelMb,
        String fuelFluidId,
        List<ItemStack> copies
    ) {}

    public record RocketFuelInfo(
        String fluidId,
        long amountMb
    ) {}

    public record RocketTickFuelSnapshot(
        String beforeFluidId,
        long beforeMb,
        ItemStack beforeSlot0,
        ItemStack beforeSlot1,
        long postConsumeMarkerTick
    ) {
        public RocketTickFuelSnapshot withPostConsumeMarkerTick(long tick) {
            return new RocketTickFuelSnapshot(beforeFluidId, beforeMb, beforeSlot0, beforeSlot1, tick);
        }
    }

    private static final class PreloadTicket {
        final String dimId;
        final Set<Long> chunkKeys = new LinkedHashSet<>();
        final long startTick;
        final long expireTick;

        PreloadTicket(String dimId, long startTick, long expireTick) {
            this.dimId = dimId;
            this.startTick = startTick;
            this.expireTick = expireTick;
        }
    }

    private record SuitCheckResult(
        boolean ok,
        boolean hasOxygenSuit,
        boolean hasNetheriteSuit,
        @Nullable String failReason
    ) {}

    private record TransferTicket(
        String targetDimId,
        long expireAtMs
    ) {}

    private static final class ReturnChannelState {
        final UUID playerUuid;
        final String voyageId;
        final String landingDimension;
        final BlockPos landingPos;
        final String returnDimension;
        final BlockPos returnPos;
        final long startTick;
        final long completeTick;

        ReturnChannelState(
            UUID playerUuid,
            String voyageId,
            String landingDimension,
            BlockPos landingPos,
            String returnDimension,
            BlockPos returnPos,
            long startTick,
            long completeTick
        ) {
            this.playerUuid = playerUuid;
            this.voyageId = voyageId;
            this.landingDimension = landingDimension;
            this.landingPos = landingPos.immutable();
            this.returnDimension = returnDimension;
            this.returnPos = returnPos.immutable();
            this.startTick = startTick;
            this.completeTick = completeTick;
        }
    }

    private static final class LandingProtectionState {
        final String dimension;
        final Vec3 anchorPos;
        final long expireTick;

        LandingProtectionState(String dimension, Vec3 anchorPos, long expireTick) {
            this.dimension = dimension;
            this.anchorPos = anchorPos;
            this.expireTick = expireTick;
        }
    }

    // -------------------------------------------------------------------------
    // 1. Event & Command Callback Registration
    // -------------------------------------------------------------------------
    public static void registerEvents() {
        if (registered) return;
        registered = true;

        NeoForge.EVENT_BUS.addListener(ServerStartingEvent.class, AscensionFlightService::onServerStarting);
        NeoForge.EVENT_BUS.addListener(ServerStartedEvent.class, AscensionFlightService::onServerStarted);
        NeoForge.EVENT_BUS.addListener(ServerTickEvent.Post.class, AscensionFlightService::onServerTickPost);
        NeoForge.EVENT_BUS.addListener(LivingDeathEvent.class, AscensionFlightService::onLivingDeath);
        NeoForge.EVENT_BUS.addListener(LivingIncomingDamageEvent.class, AscensionFlightService::onLivingIncomingDamage);
        NeoForge.EVENT_BUS.addListener(PlayerInteractEvent.EntityInteract.class, AscensionFlightService::onEntityInteract);
        NeoForge.EVENT_BUS.addListener(PlayerInteractEvent.RightClickBlock.class, AscensionFlightService::onRightClickBlock);
        NeoForge.EVENT_BUS.addListener(EventPriority.LOWEST, false, BlockEvent.EntityPlaceEvent.class, AscensionFlightService::onBlockPlace);
        NeoForge.EVENT_BUS.addListener(EventPriority.LOWEST, false, BlockEvent.BreakEvent.class, AscensionFlightService::onBlockBreak);
        NeoForge.EVENT_BUS.addListener(EventPriority.LOWEST, false, EntityJoinLevelEvent.class, AscensionFlightService::onEntityJoinLevel);
        NeoForge.EVENT_BUS.addListener(PlayerEvent.PlayerLoggedInEvent.class, AscensionFlightService::onPlayerLoggedIn);
        NeoForge.EVENT_BUS.addListener(PlayerEvent.PlayerLoggedOutEvent.class, AscensionFlightService::onPlayerLoggedOut);
        NeoForge.EVENT_BUS.addListener(AttackEntityEvent.class, AscensionFlightService::onAttackEntity);
        NeoForge.EVENT_BUS.addListener(ServerStoppingEvent.class, AscensionFlightService::onServerStopping);

        bindServiceCallbacks();
    }

    private static void onServerStarting(ServerStartingEvent event) {
        startupReconciled = false;
    }

    private static void onServerStarted(ServerStartedEvent event) {
        MinecraftServer server = event.getServer();
        if (server == null) return;
        ServerLevel overworld = server.overworld();
        if (overworld == null) return;
        reconcileOnStartupOnce(server, overworld, AscensionLedgerData.get(overworld), overworld.getGameTime());
    }

    private static void onServerStopping(ServerStoppingEvent event) {
        MinecraftServer server = event.getServer();
        if (server != null) {
            releaseAllPreloadTickets(server);
            releaseAllAuditChunkHolds(server);
        } else {
            ACTIVE_PRELOAD_TICKETS.clear();
            ACTIVE_AUDIT_CHUNK_HOLDS.clear();
        }
        // Clear transient runtime tables only. Persistent ledger state remains untouched so committed
        // voyages are never double-charged and uncommitted voyages are never double-refunded.
        LAST_FOOT_POS.clear();
        ACTIVE_VOYAGE_BY_ROCKET.clear();
        PENDING_PRELOAD_VOYAGE_BY_ROCKET.clear();
        TRANSFERRING_ENTITY_READY_TICKS.clear();
        PENDING_ROCKET_PLACERS.clear();
        PENDING_RECOVERY_MISSING_TICKS.clear();
        POST_IGNITION_FUEL_BY_ROCKET.clear();
        LAST_NATIVE_BURN_TICK_BY_ROCKET.clear();
        BREACH_DAMAGED_TICK_BY_PLAYER.clear();
        ROCKET_SHIELD_SYNC_TRACKER.clear();
        ACTIVE_RETURN_CHANNELS.clear();
        POST_LAND_PROTECTIONS.clear();
        ONE_TIME_TICKETS.clear();
        startupReconciled = false;
    }

    /**
     * P2 pure policy predicate: 9-chunk audit tickets may ONLY be held while the player is online
     * and the voyage is in {@link VoyageState#TRANSFERRING}; offline voyages remain frozen with 0 tickets.
     */
    public static boolean shouldHoldAuditChunkTickets(boolean playerOnline, @Nullable VoyageState state) {
        return playerOnline && state == VoyageState.TRANSFERRING;
    }

    /**
     * P2 pure fail-closed predicate: return teleport may proceed ONLY when a verified safe landing
     * spot was found or constructed and re-verified.
     */
    public static boolean canProceedWithReturnTeleport(@Nullable BlockPos verifiedSafeSpot) {
        return verifiedSafeSpot != null;
    }

    private static void reconcileOnStartupOnce(
        MinecraftServer server,
        ServerLevel overworld,
        AscensionLedgerData ledger,
        long nowTick
    ) {
        if (startupReconciled) return;
        startupReconciled = true;
        ledger.reconcileTransientStatesOnStartup();

        // P2: Freeze all TRANSFERRING voyages on startup, but ONLY hold 9 audit chunk tickets if rider is online.
        for (VoyageRecord v : ledger.getVoyagesInState(VoyageState.TRANSFERRING)) {
            ledger.freezeVoyageForAudit(v.voyageId);
            boolean playerOnline = server.getPlayerList().getPlayer(v.riderUuid) != null;
            if (shouldHoldAuditChunkTickets(playerOnline, v.state)) {
                ServerLevel originLevel = resolveServerLevel(server, v.originDimension);
                if (originLevel == null) originLevel = overworld;
                ensureAuditChunkHold(originLevel, v);
                TRANSFERRING_ENTITY_READY_TICKS.put(v.voyageId, 0);
            }
        }
    }

    private static void onPlayerLoggedIn(PlayerEvent.PlayerLoggedInEvent event) {
        if (!(event.getEntity() instanceof ServerPlayer player)) return;
        MinecraftServer server = player.getServer();
        if (server == null) return;
        ServerLevel overworld = server.overworld();
        if (overworld == null) return;
        AscensionLedgerData ledger = AscensionLedgerData.get(overworld);
        long nowTick = overworld.getGameTime();
        reconcileOnStartupOnce(server, overworld, ledger, nowTick);

        for (VoyageRecord v : ledger.getVoyagesInState(VoyageState.TRANSFERRING)) {
            if (player.getUUID().equals(v.riderUuid)) {
                ServerLevel originLevel = resolveServerLevel(server, v.originDimension);
                if (originLevel == null) originLevel = overworld;
                ensureAuditChunkHold(originLevel, v);
                ledger.freezeVoyageForAudit(v.voyageId);
                TRANSFERRING_ENTITY_READY_TICKS.put(v.voyageId, 0);
            }
        }

        // P1-1: Sync only individually earned 7F0B000000000010 subtasks (rocket / fuel / eye), never all at once.
        UUID teamUuid = AscensionStationService.resolvePlayerTeamUuid(player);
        Set<String> parts = ledger.getEffectiveFirstIgnitionParts(player.getUUID(), teamUuid);
        if (!parts.isEmpty()) {
            syncFirstIgnitionPartsToFtb(teamUuid != null ? teamUuid : player.getUUID(), parts);
        }
    }

    private static void onPlayerLoggedOut(PlayerEvent.PlayerLoggedOutEvent event) {
        if (!(event.getEntity() instanceof ServerPlayer player)) return;
        MinecraftServer server = player.getServer();
        if (server == null) return;
        ServerLevel overworld = server.overworld();
        if (overworld == null) return;
        AscensionLedgerData ledger = AscensionLedgerData.get(overworld);
        UUID playerUuid = player.getUUID();
        // P2: Immediately release all 9 audit chunk tickets and reset ready counter when player disconnects.
        for (VoyageRecord v : ledger.getVoyagesInState(VoyageState.TRANSFERRING)) {
            if (playerUuid.equals(v.riderUuid)) {
                releaseAuditChunkHold(server, v.voyageId);
            }
        }
    }

    /**
     * P0-1 pure cargo recipient authority: recovered rocket + 10-slot cargo ALWAYS belong strictly
     * to {@code voyageRiderUuid}, never to a replacement occupant.
     */
    public static UUID resolveRecoveryCargoRecipient(UUID voyageRiderUuid, @Nullable UUID currentOccupantUuid) {
        return Objects.requireNonNull(voyageRiderUuid, "voyageRiderUuid");
    }

    /**
     * P0-2 pure multi-tick cold-restart reconciliation evaluator: freezes and waits until ALL 3x3
     * origin chunk entity sections are loaded for at least 2 consecutive server ticks before judging
     * whether the source rocket still exists.
     */
    public static TransferReconcileOutcome evaluateColdRestartReconcile(
        boolean allEntitySectionsLoaded,
        int consecutiveReadyTicks,
        boolean playerInTarget,
        boolean sourceRocketAlive,
        boolean cargoAlreadyHandedOver,
        boolean claimExists
    ) {
        if (!allEntitySectionsLoaded || consecutiveReadyTicks < COLD_RESTART_MIN_READY_TICKS) {
            return TransferReconcileOutcome.WAIT_FREEZE_FOR_ENTITIES;
        }
        return switch (reconcileTransferringDecision(
            playerInTarget,
            sourceRocketAlive,
            true,
            cargoAlreadyHandedOver,
            claimExists
        )) {
            case FREEZE_FOR_AUDIT -> TransferReconcileOutcome.FREEZE_FOR_AUDIT;
            case ABORT_SOURCE_ROCKET_INTACT -> TransferReconcileOutcome.ABORT_SOURCE_ROCKET_INTACT;
            case ABORT_RECORD_WRECKAGE -> TransferReconcileOutcome.ABORT_RECORD_WRECKAGE;
            case ABORT_NO_CARGO -> TransferReconcileOutcome.ABORT_NO_CARGO;
            case LAND_DESTROY_SOURCE_AND_PARK -> TransferReconcileOutcome.LAND_DESTROY_SOURCE_AND_PARK;
            case LAND_PARK_STRANDED -> TransferReconcileOutcome.LAND_PARK_STRANDED;
            case LAND_ALREADY_HANDED_OVER -> TransferReconcileOutcome.LAND_ALREADY_HANDED_OVER;
        };
    }

    /**
     * P0-3 pure decision matrix for reconciling a {@link VoyageState#TRANSFERRING} voyage after restart.
     * Guarantees zero snapshot-vs-live-rocket duplication:
     * <ul>
     *   <li>Unverified origin chunk -> {@link TransferReconcileAction#FREEZE_FOR_AUDIT}.</li>
     *   <li>Alive source rocket + player still in origin -> {@link TransferReconcileAction#ABORT_SOURCE_ROCKET_INTACT} (never creates WreckageClaim).</li>
     *   <li>Alive source rocket + player in target -> destroys source rocket first before parking unique StrandedCargoRecord.</li>
     * </ul>
     */
    public static TransferReconcileAction reconcileTransferringDecision(
        boolean playerInTarget,
        boolean sourceRocketAlive,
        boolean originChunkVerified,
        boolean cargoAlreadyHandedOver,
        boolean claimExists
    ) {
        if (!originChunkVerified) {
            return TransferReconcileAction.FREEZE_FOR_AUDIT;
        }
        if (playerInTarget) {
            if (sourceRocketAlive) {
                if (cargoAlreadyHandedOver || claimExists) {
                    return TransferReconcileAction.FREEZE_FOR_AUDIT;
                }
                return TransferReconcileAction.LAND_DESTROY_SOURCE_AND_PARK;
            }
            return (cargoAlreadyHandedOver || claimExists)
                ? TransferReconcileAction.LAND_ALREADY_HANDED_OVER
                : TransferReconcileAction.LAND_PARK_STRANDED;
        }
        if (sourceRocketAlive) {
            return TransferReconcileAction.ABORT_SOURCE_ROCKET_INTACT;
        }
        return (cargoAlreadyHandedOver || claimExists)
            ? TransferReconcileAction.ABORT_NO_CARGO
            : TransferReconcileAction.ABORT_RECORD_WRECKAGE;
    }

    private static void ensureAuditChunkHold(ServerLevel originLevel, VoyageRecord voyage) {
        if (originLevel == null || voyage == null) return;
        if (ACTIVE_AUDIT_CHUNK_HOLDS.containsKey(voyage.voyageId)) return;
        int ccx = voyage.originPos.getX() >> 4;
        int ccz = voyage.originPos.getZ() >> 4;
        String ticketKey = "audit3x3:" + voyage.voyageId;
        for (int dx = -1; dx <= 1; dx++) {
            for (int dz = -1; dz <= 1; dz++) {
                originLevel.getChunkSource().addRegionTicket(
                    ASCENSION_CHUNK_TICKET,
                    new ChunkPos(ccx + dx, ccz + dz),
                    CHUNK_TICKET_RADIUS,
                    ticketKey
                );
            }
        }
        ACTIVE_AUDIT_CHUNK_HOLDS.put(voyage.voyageId, new AuditChunkHold(getDimId(originLevel), ccx, ccz, ticketKey));
    }

    private static void releaseAuditChunkHold(@Nullable MinecraftServer server, @Nullable String voyageId) {
        if (voyageId == null) return;
        TRANSFERRING_ENTITY_READY_TICKS.remove(voyageId);
        AuditChunkHold hold = ACTIVE_AUDIT_CHUNK_HOLDS.remove(voyageId);
        if (hold != null && server != null) {
            ServerLevel originLevel = resolveServerLevel(server, hold.dimId());
            if (originLevel != null) {
                for (int dx = -1; dx <= 1; dx++) {
                    for (int dz = -1; dz <= 1; dz++) {
                        originLevel.getChunkSource().removeRegionTicket(
                            ASCENSION_CHUNK_TICKET,
                            new ChunkPos(hold.centerChunkX() + dx, hold.centerChunkZ() + dz),
                            CHUNK_TICKET_RADIUS,
                            hold.ticketKey()
                        );
                    }
                }
            }
        }
    }

    private static void releaseAllAuditChunkHolds(MinecraftServer server) {
        for (String vid : new ArrayList<>(ACTIVE_AUDIT_CHUNK_HOLDS.keySet())) {
            releaseAuditChunkHold(server, vid);
        }
    }

    private static boolean areOrigin3x3EntitiesLoaded(ServerLevel originLevel, BlockPos originPos) {
        if (!originLevel.isPositionEntityTicking(originPos)) {
            return false;
        }
        int ccx = originPos.getX() >> 4;
        int ccz = originPos.getZ() >> 4;
        for (int dx = -1; dx <= 1; dx++) {
            for (int dz = -1; dz <= 1; dz++) {
                long chunkKey = ChunkPos.asLong(ccx + dx, ccz + dz);
                if (!originLevel.areEntitiesLoaded(chunkKey)) {
                    return false;
                }
            }
        }
        return true;
    }

    @Nullable
    private static Entity findRocketEntityIn3x3(ServerLevel originLevel, BlockPos originPos, UUID rocketUuid) {
        Entity direct = originLevel.getEntity(rocketUuid);
        if (direct != null) {
            return direct;
        }
        int minX = ((originPos.getX() >> 4) - 1) << 4;
        int minZ = ((originPos.getZ() >> 4) - 1) << 4;
        int maxX = (((originPos.getX() >> 4) + 2) << 4);
        int maxZ = (((originPos.getZ() >> 4) + 2) << 4);
        AABB scanBox = new AABB(minX, originLevel.getMinBuildHeight(), minZ, maxX, originLevel.getMaxBuildHeight(), maxZ);
        for (Entity e : originLevel.getEntitiesOfClass(Entity.class, scanBox)) {
            if (rocketUuid.equals(e.getUUID())) {
                return e;
            }
        }
        return null;
    }

    private static void tickPendingTransferringReconciliations(
        MinecraftServer server,
        ServerLevel overworld,
        AscensionLedgerData ledger,
        long nowTick
    ) {
        List<VoyageRecord> transferring = ledger.getVoyagesInState(VoyageState.TRANSFERRING);
        if (transferring.isEmpty()) {
            if (!ACTIVE_AUDIT_CHUNK_HOLDS.isEmpty()) {
                releaseAllAuditChunkHolds(server);
            }
            return;
        }

        for (VoyageRecord voyage : transferring) {
            ServerPlayer player = server.getPlayerList().getPlayer(voyage.riderUuid);
            if (!shouldHoldAuditChunkTickets(player != null, voyage.state)) {
                // P2: Never hold audit tickets while player is offline.
                if (ACTIVE_AUDIT_CHUNK_HOLDS.containsKey(voyage.voyageId)) {
                    releaseAuditChunkHold(server, voyage.voyageId);
                }
                continue;
            }
            reconcileTransferringVoyageTick(server, overworld, ledger, player, voyage, nowTick);
        }
    }

    private static void reconcileTransferringVoyageTick(
        MinecraftServer server,
        ServerLevel overworld,
        AscensionLedgerData ledger,
        ServerPlayer player,
        VoyageRecord voyage,
        long nowTick
    ) {
        if (voyage.state != VoyageState.TRANSFERRING) {
            releaseAuditChunkHold(server, voyage.voyageId);
            return;
        }

        ServerLevel originLevel = resolveServerLevel(server, voyage.originDimension);
        if (originLevel == null) {
            originLevel = overworld;
        }
        ensureAuditChunkHold(originLevel, voyage);

        boolean allEntitiesLoaded = areOrigin3x3EntitiesLoaded(originLevel, voyage.originPos);
        int readyTicks;
        if (!allEntitiesLoaded) {
            readyTicks = 0;
            TRANSFERRING_ENTITY_READY_TICKS.put(voyage.voyageId, 0);
            ledger.freezeVoyageForAudit(voyage.voyageId);
            return;
        }
        readyTicks = TRANSFERRING_ENTITY_READY_TICKS.getOrDefault(voyage.voyageId, 0) + 1;
        TRANSFERRING_ENTITY_READY_TICKS.put(voyage.voyageId, readyTicks);

        String playerDim = getDimId(player.serverLevel());
        boolean playerInTarget = playerDim.equals(voyage.targetDimension);
        Entity sourceRocket = readyTicks >= COLD_RESTART_MIN_READY_TICKS
            ? findRocketEntityIn3x3(originLevel, voyage.originPos, voyage.rocketUuid)
            : null;
        boolean sourceRocketAlive = sourceRocket != null && sourceRocket.isAlive() && !sourceRocket.isRemoved();
        boolean claimExists = ledger.hasClaimForVoyage(voyage.voyageId);

        TransferReconcileOutcome outcome = evaluateColdRestartReconcile(
            allEntitiesLoaded,
            readyTicks,
            playerInTarget,
            sourceRocketAlive,
            voyage.cargoHandedOver,
            claimExists
        );
        if (outcome == TransferReconcileOutcome.WAIT_FREEZE_FOR_ENTITIES) {
            ledger.freezeVoyageForAudit(voyage.voyageId);
            return;
        }

        StationRecord station = ledger.getStationByUuid(voyage.controllerUuid);
        try {
            switch (outcome) {
                case WAIT_FREEZE_FOR_ENTITIES -> {
                    return;
                }
                case FREEZE_FOR_AUDIT -> {
                    ledger.freezeVoyageForAudit(voyage.voyageId);
                    releasePreloadTicket(server, voyage.voyageId);
                    player.sendSystemMessage(Component.literal("§e重启对账检测到航次货物状态待核验，已冻结防重复发放，请联系管理员核查"));
                }
                case LAND_DESTROY_SOURCE_AND_PARK -> {
                    clearRocketInventory(sourceRocket);
                    sourceRocket.ejectPassengers();
                    sourceRocket.discard();
                    if (sourceRocket.isAlive()) {
                        ledger.freezeVoyageForAudit(voyage.voyageId);
                        releasePreloadTicket(server, voyage.voyageId);
                        player.sendSystemMessage(Component.literal("§e源世界火箭未完成清理，已冻结本航次货物防重复发放"));
                        return;
                    }
                    voyage.frozenForAudit = false;
                    ledger.setDirty();
                    finalizeRecoveredLandedVoyage(server, overworld, ledger, player, voyage, station, nowTick, true);
                }
                case LAND_PARK_STRANDED -> {
                    voyage.frozenForAudit = false;
                    ledger.setDirty();
                    finalizeRecoveredLandedVoyage(server, overworld, ledger, player, voyage, station, nowTick, true);
                }
                case LAND_ALREADY_HANDED_OVER -> {
                    voyage.frozenForAudit = false;
                    ledger.setDirty();
                    finalizeRecoveredLandedVoyage(server, overworld, ledger, player, voyage, station, nowTick, false);
                }
                case ABORT_SOURCE_ROCKET_INTACT -> {
                    voyage.frozenForAudit = false;
                    ledger.transitionVoyage(voyage.voyageId, VoyageState.ABORTED);
                    if (station != null) {
                        AscensionStationService.onVoyageSettledOrAborted(overworld, station.controllerPos, voyage.voyageId, false, nowTick);
                    } else if (!voyage.eyeSettled) {
                        ledger.refundEyeOnAbort(voyage.voyageId, voyage.riderUuid);
                    }
                    releasePreloadTicket(server, voyage.voyageId);
                    boolean pendingClaim = ledger.hasPendingEyeClaimForVoyage(voyage.voyageId);
                    player.sendSystemMessage(Component.literal(formatAbortedEyeOutcomeNotice(pendingClaim, true)));
                }
                case ABORT_RECORD_WRECKAGE -> {
                    voyage.frozenForAudit = false;
                    ledger.setDirty();
                    if (!voyage.cargoHandedOver
                        && !ledger.hasClaimForVoyage(voyage.voyageId)
                        && hasAnySerializedItem(voyage.sealedInventoryTag)
                        && ledger.markCargoHandedOverOnce(voyage.voyageId)) {
                        ledger.recordWreckageClaim(new WreckageClaim(
                            voyage.voyageId,
                            voyage.riderUuid,
                            voyage.originDimension,
                            resolveDepartureSafePos(overworld, voyage),
                            voyage.sealedInventoryTag.copy(),
                            voyage.sealedFuelFluidId,
                            voyage.sealedFuelMb
                        ));
                    }
                    ledger.transitionVoyage(voyage.voyageId, VoyageState.ABORTED);
                    if (station != null) {
                        AscensionStationService.onVoyageSettledOrAborted(overworld, station.controllerPos, voyage.voyageId, false, nowTick);
                    } else if (!voyage.eyeSettled) {
                        ledger.refundEyeOnAbort(voyage.voyageId, voyage.riderUuid);
                    }
                    releasePreloadTicket(server, voyage.voyageId);
                    boolean pendingClaim = ledger.hasPendingEyeClaimForVoyage(voyage.voyageId);
                    player.sendSystemMessage(Component.literal(formatAbortedEyeOutcomeNotice(pendingClaim, false)));
                }
                case ABORT_NO_CARGO -> {
                    voyage.frozenForAudit = false;
                    ledger.transitionVoyage(voyage.voyageId, VoyageState.ABORTED);
                    if (station != null) {
                        AscensionStationService.onVoyageSettledOrAborted(overworld, station.controllerPos, voyage.voyageId, false, nowTick);
                    } else if (!voyage.eyeSettled) {
                        ledger.refundEyeOnAbort(voyage.voyageId, voyage.riderUuid);
                    }
                    releasePreloadTicket(server, voyage.voyageId);
                    boolean pendingClaim = ledger.hasPendingEyeClaimForVoyage(voyage.voyageId);
                    player.sendSystemMessage(Component.literal(formatAbortedEyeOutcomeNotice(pendingClaim, false)));
                }
            }
        } finally {
            releaseAuditChunkHold(server, voyage.voyageId);
        }
    }

    private static void finalizeRecoveredLandedVoyage(
        MinecraftServer server,
        ServerLevel overworld,
        AscensionLedgerData ledger,
        ServerPlayer player,
        VoyageRecord voyage,
        @Nullable StationRecord station,
        long nowTick,
        boolean shouldParkStranded
    ) {
        BlockPos landPos = voyage.landingPos != null ? voyage.landingPos : player.blockPosition();
        if (shouldParkStranded
            && !voyage.cargoHandedOver
            && !ledger.hasClaimForVoyage(voyage.voyageId)
            && voyage.hasUnclaimedCargoOrRocket()
            && ledger.markCargoHandedOverOnce(voyage.voyageId)) {
            StrandedCargoRecord rec = new StrandedCargoRecord(
                voyage.voyageId,
                voyage.riderUuid,
                voyage.targetDimension,
                landPos,
                voyage.rocketClaimed ? "" : rocketItemIdForTier(voyage.rocketTier),
                voyage.rocketTier,
                voyage.sealedFuelMb,
                voyage.sealedFuelFluidId,
                voyage.sealedInventoryTag.copy()
            );
            rec.rocketClaimed = voyage.rocketClaimed;
            ledger.parkStrandedCargo(rec);
        }
        if (!voyage.isOrbit) {
            ledger.recordSurfaceVisit(player.getUUID(), voyage.teamUuid, voyage.targetDimension);
            syncFtbQuestsProgress(player, voyage.teamUuid, voyage.targetDimension, false);
        }
        if (ledger.getReturnRight(player.getUUID()) == null) {
            BlockPos returnSafePos = resolveDepartureSafePos(overworld, voyage);
            BlockPos ctrlPos = station != null ? station.controllerPos : voyage.originPos;
            ledger.grantReturnRight(new ReturnRight(
                player.getUUID(),
                voyage.voyageId,
                voyage.targetDimension,
                landPos,
                voyage.originDimension,
                returnSafePos,
                ctrlPos
            ));
        }
        ledger.transitionVoyage(voyage.voyageId, VoyageState.LANDED);
        if (station != null) {
            AscensionStationService.onVoyageSettledOrAborted(
                overworld,
                station.controllerPos,
                voyage.voyageId,
                true,
                EyeCommitReason.TRANSFER_COMMITTED,
                nowTick
            );
        } else if (!voyage.eyeSettled) {
            ledger.commitEyeConsumption(voyage.voyageId, EyeCommitReason.TRANSFER_COMMITTED);
        }
        releasePreloadTicket(server, voyage.voyageId);
        player.sendSystemMessage(Component.literal("§e已从重启恢复本次航次，滞留火箭与舱货已停放在当前落区"));
    }

    /**
     * Formats the player-facing abort notice according to actual eye settlement destination
     * (intact station slot vs broken-station PendingEyeClaim), with zero lecturing parentheses.
     */
    public static String formatAbortedEyeOutcomeNotice(boolean eyeToPendingClaim, boolean sourceRocketIntact) {
        String prefix = sourceRocketIntact
            ? "§e重启对账已中止未完成转场，原火箭及舱货仍在源世界，"
            : "§e重启对账已中止未完成转场，";
        if (eyeToPendingClaim) {
            return prefix + "原基站已损毁，维度之眼已转入待领记录，右键任意维度飞升基站主控即可领取";
        }
        return prefix + "维度之眼与三能已退回基站";
    }

    public static String formatAbortedEyeOutcomeNotice(boolean eyeToPendingClaim) {
        return formatAbortedEyeOutcomeNotice(eyeToPendingClaim, false);
    }

    /**
     * P0-R8 player-facing notice when an aborted/broken-controller voyage's rocket entity was not
     * yet loaded and is queued for automatic late-load recovery (zero lecturing parentheses).
     */
    public static String formatDeferredSourceRecoveryNotice(boolean stationDestroyed) {
        if (stationDestroyed) {
            return "§e原基站主控已损毁，维度之眼已转入待领记录，原火箭所在区块尚未加载，待其加载后将自动安全回收火箭与货物";
        }
        return "§e本次航次已中止，原火箭所在区块尚未加载，待其加载后将自动安全回收火箭与货物";
    }

    /**
     * P0-R8 player-facing notice emitted ONLY when a late-loaded source rocket entity is actually
     * intercepted and handed over or recorded into WreckageClaim (zero lecturing parentheses).
     */
    public static String formatLateSourceRecoveryCompletedNotice(boolean parkedToWreckage) {
        if (parkedToWreckage) {
            return "§a迟到加载的源火箭与舱货已安全回收并转入待领记录";
        }
        return "§a迟到加载的源火箭与舱货已安全回收并移交给你";
    }

    public record MissingTicksDecision(
        int nextConsecutiveTicks,
        boolean shouldCloseWithoutRocket
    ) {}

    /**
     * P0-R8 pure evaluator for missing-rocket closeout: ONLY advances while the owner is online
     * in the origin dimension AND the origin 3x3 chunk entity sections are naturally loaded
     * (never adds offline chunk tickets); otherwise resets to 0 and keeps waiting across restarts.
     */
    public static MissingTicksDecision evaluatePendingRecoveryMissingTicks(
        boolean ownerOnlineInOrigin,
        boolean origin3x3EntitiesLoaded,
        int currentConsecutiveTicks
    ) {
        if (!ownerOnlineInOrigin || !origin3x3EntitiesLoaded) {
            return new MissingTicksDecision(0, false);
        }
        int next = Math.max(0, currentConsecutiveTicks) + 1;
        return new MissingTicksDecision(next, next >= AUDIT_CONFIRM_CONSECUTIVE_TICKS);
    }

    public record DeferredRecoveryResult(
        boolean capturedNow,
        boolean markedPending,
        boolean cargoHandedOver,
        String noticeMessage
    ) {}

    /**
     * P0-R8 testable coordination helper mirroring broken-controller IGNITED recovery in a
     * non-null simulated world when the source rocket entity may or may not be loaded yet.
     */
    public static DeferredRecoveryResult handleBrokenControllerIgnitedRecovery(
        AscensionLedgerData ledger,
        StationRecord station,
        VoyageRecord voyage,
        @Nullable UUID breakerUuid,
        boolean rocketLoadedNow,
        @Nullable CompoundTag liveRocketCargoTag,
        long liveFuelMb,
        @Nullable String liveFuelFluidId,
        boolean ownerOnlineInOrigin,
        boolean inventoryAcceptsAll,
        long nowTick
    ) {
        Objects.requireNonNull(ledger, "ledger");
        Objects.requireNonNull(station, "station");
        Objects.requireNonNull(voyage, "voyage");

        UUID rocketUuid = voyage.rocketUuid;
        if (rocketUuid != null) {
            ACTIVE_VOYAGE_BY_ROCKET.remove(rocketUuid, voyage.voyageId);
            PENDING_PRELOAD_VOYAGE_BY_ROCKET.remove(rocketUuid, voyage.voyageId);
            LAST_FOOT_POS.remove(rocketUuid);
        }
        PENDING_RECOVERY_MISSING_TICKS.remove(voyage.voyageId);

        boolean capturedNow = false;
        if (rocketLoadedNow && !ledger.hasClaimForVoyage(voyage.voyageId)
            && ledger.markCargoHandedOverOnce(voyage.voyageId)) {
            capturedNow = true;
            UUID recipientUuid = resolveRecoveryCargoRecipient(voyage.riderUuid, breakerUuid);
            boolean needWreckage = !ownerOnlineInOrigin || !inventoryAcceptsAll;
            if (needWreckage) {
                CompoundTag cargoCopy = liveRocketCargoTag != null ? liveRocketCargoTag.copy() : new CompoundTag();
                ledger.recordWreckageClaim(new WreckageClaim(
                    voyage.voyageId,
                    recipientUuid,
                    voyage.originDimension,
                    voyage.launchpadPos != null ? voyage.launchpadPos : voyage.originPos,
                    cargoCopy,
                    liveFuelFluidId,
                    liveFuelMb
                ));
            }
            ledger.clearPendingSourceRocketRecovery(voyage.voyageId);
        }

        AscensionStationService.settleBrokenStationRecord(ledger, station, breakerUuid, nowTick);

        if (capturedNow) {
            return new DeferredRecoveryResult(
                true,
                false,
                voyage.cargoHandedOver,
                "§c原基站主控已损毁，火箭与货物已在源世界安全回收，维度之眼已转入待领记录，右键任意维度飞升基站主控即可领取"
            );
        }
        boolean marked = voyage.pendingSourceRocketRecovery
            || ledger.markPendingSourceRocketRecovery(voyage.voyageId);
        return new DeferredRecoveryResult(
            false,
            marked,
            voyage.cargoHandedOver,
            formatDeferredSourceRecoveryNotice(true)
        );
    }

    public record LateRocketArrivalResult(
        boolean intercepted,
        boolean parkedToWreckage,
        boolean cargoHandedOver,
        @Nullable UUID recipientUuid,
        @Nullable String noticeMessage
    ) {}

    /**
     * P0-R8 testable late-arrival interception mirroring {@link #tryInterceptPendingSourceRecovery}
     * without requiring a live Minecraft server instance.
     */
    public static LateRocketArrivalResult reconcilePendingSourceRocketArrival(
        AscensionLedgerData ledger,
        UUID rocketUuid,
        @Nullable UUID currentOccupantUuid,
        @Nullable CompoundTag liveRocketCargoTag,
        long liveFuelMb,
        @Nullable String liveFuelFluidId,
        boolean ownerOnlineInOrigin,
        boolean inventoryAcceptsAll,
        long nowTick
    ) {
        if (ledger == null || rocketUuid == null) {
            return new LateRocketArrivalResult(false, false, false, null, null);
        }
        VoyageRecord pending = ledger.findPendingSourceRecoveryByRocket(rocketUuid);
        if (pending == null) {
            return new LateRocketArrivalResult(false, false, false, null, null);
        }

        ACTIVE_VOYAGE_BY_ROCKET.remove(rocketUuid, pending.voyageId);
        PENDING_PRELOAD_VOYAGE_BY_ROCKET.remove(rocketUuid, pending.voyageId);
        LAST_FOOT_POS.remove(rocketUuid);
        PENDING_RECOVERY_MISSING_TICKS.remove(pending.voyageId);

        UUID recipientUuid = resolveRecoveryCargoRecipient(pending.riderUuid, currentOccupantUuid);
        RocketFuelInfo reconciledFuel = reconcilePostBurnFuel(pending, rocketUuid, liveFuelFluidId, liveFuelMb);
        clearRocketFuelTrackingCaches(rocketUuid);
        boolean parkedToWreckage = false;
        if (!ledger.hasClaimForVoyage(pending.voyageId) && ledger.markCargoHandedOverOnce(pending.voyageId)) {
            boolean needWreckage = !ownerOnlineInOrigin || !inventoryAcceptsAll;
            if (needWreckage) {
                parkedToWreckage = true;
                CompoundTag cargoCopy = liveRocketCargoTag != null ? liveRocketCargoTag.copy() : new CompoundTag();
                ledger.recordWreckageClaim(new WreckageClaim(
                    pending.voyageId,
                    recipientUuid,
                    pending.originDimension,
                    pending.launchpadPos != null ? pending.launchpadPos : pending.originPos,
                    cargoCopy,
                    reconciledFuel.fluidId(),
                    reconciledFuel.amountMb()
                ));
            }
        }
        ledger.clearPendingSourceRocketRecovery(pending.voyageId);

        if (!pending.eyeSettled) {
            ledger.refundEyeOnAbort(pending.voyageId, recipientUuid);
        }
        StationRecord origSt = ledger.getStationByUuid(pending.controllerUuid);
        if (origSt != null && origSt.hasVoyageEnergyHold(pending.voyageId)) {
            ledger.releaseVoyageEnergyHold(origSt.controllerPos, pending.voyageId);
        }

        return new LateRocketArrivalResult(
            true,
            parkedToWreckage,
            pending.cargoHandedOver,
            recipientUuid,
            formatLateSourceRecoveryCompletedNotice(parkedToWreckage)
        );
    }

    /**
     * P0 broken-controller handler for active {@link VoyageState#IGNITED} voyages (both countdown
     * and mid-ascent, triggered by onBlockBreak or heartbeat missing-controller detection):
     * runs full source-world rocket & cargo recovery strictly for {@code voyage.riderUuid} if the
     * rocket is loaded, or persists {@code pendingSourceRocketRecovery} for automatic late-load
     * interception if the rocket entity chunk is not yet loaded.
     */
    private static void abortIgnitedVoyageOnBrokenController(
        @Nullable ServerLevel overworld,
        BlockPos ctrlPos,
        @Nullable VoyageRecord voyage,
        @Nullable UUID breakerUuid
    ) {
        if (voyage == null) return;
        UUID rocketUuid = voyage.rocketUuid;
        if (rocketUuid != null) {
            ACTIVE_VOYAGE_BY_ROCKET.remove(rocketUuid, voyage.voyageId);
            PENDING_PRELOAD_VOYAGE_BY_ROCKET.remove(rocketUuid, voyage.voyageId);
            LAST_FOOT_POS.remove(rocketUuid);
        }
        if (overworld == null) {
            return;
        }
        AscensionLedgerData ledger = AscensionLedgerData.get(overworld);
        Entity rocket = rocketUuid != null ? overworld.getEntity(rocketUuid) : null;
        abortAndSafelyRecoverInSourceWorld(
            overworld,
            ledger,
            rocket,
            voyage,
            overworld.getGameTime(),
            "§c原基站主控已损毁，火箭与货物已在源世界安全回收，维度之眼已转入待领记录，右键任意维度飞升基站主控即可领取",
            true
        );
    }

    /**
     * P0-R8 late-loaded source rocket interceptor invoked at the front of {@link #onEntityJoinLevel},
     * {@link #onRocketFlightTick}, and {@link #reconcilePendingSourceRecoveries}:
     * immediately dismounts occupants, discards the late-loaded rocket before it can climb or airburst,
     * atomically hands over real rocket + fuel + 10-slot cargo strictly to {@code pending.riderUuid},
     * and clears persistent pending recovery state without touching any rebuilt station.
     */
    private static boolean tryInterceptPendingSourceRecovery(
        ServerLevel overworld,
        AscensionLedgerData ledger,
        Entity rocket,
        long nowTick
    ) {
        if (overworld == null || ledger == null || rocket == null || rocket.isRemoved()) {
            return false;
        }
        UUID rocketUuid = rocket.getUUID();
        VoyageRecord pending = ledger.findPendingSourceRecoveryByRocket(rocketUuid);
        if (pending == null) {
            return false;
        }

        ACTIVE_VOYAGE_BY_ROCKET.remove(rocketUuid, pending.voyageId);
        PENDING_PRELOAD_VOYAGE_BY_ROCKET.remove(rocketUuid, pending.voyageId);
        LAST_FOOT_POS.remove(rocketUuid);
        PENDING_RECOVERY_MISSING_TICKS.remove(pending.voyageId);

        MinecraftServer server = overworld.getServer();
        ServerPlayer occupant = resolveRocketRider(rocket, null);
        UUID recipientUuid = resolveRecoveryCargoRecipient(
            pending.riderUuid,
            occupant != null ? occupant.getUUID() : null
        );
        ServerPlayer owner = server != null ? server.getPlayerList().getPlayer(recipientUuid) : null;
        BlockPos safeDeparture = resolveDepartureSafePos(overworld, pending);

        RocketCargoSnapshot snap = snapshotRocketReadOnly(overworld, rocket);
        RocketFuelInfo reconciledFuel = reconcilePostBurnFuel(pending, rocketUuid, snap.fuelFluidId(), snap.remainingFuelMb());
        clearRocketFuelTrackingCaches(rocketUuid);
        int tier = getRocketTier(rocket);
        clearRocketInventory(rocket);
        if (occupant != null && occupant.getVehicle() == rocket) {
            occupant.stopRiding();
        }
        rocket.ejectPassengers();
        rocket.discard();
        sendRocketShieldOff(overworld, rocket, pending.originPos, pending.facing);

        boolean parkedToWreckage = false;
        if (!ledger.hasClaimForVoyage(pending.voyageId) && ledger.markCargoHandedOverOnce(pending.voyageId)) {
            String rocketItemId = rocketItemIdForTier(tier);
            ListTag overflow;
            if (owner != null && owner.isAlive() && owner.serverLevel() == overworld) {
                overflow = deliverRocketAndCargoBatched(
                    overworld,
                    owner,
                    rocketItemId,
                    reconciledFuel.fluidId(),
                    reconciledFuel.amountMb(),
                    snap.inventoryTag()
                );
            } else {
                overflow = serializeRocketAndCargoAsList(
                    overworld,
                    rocketItemId,
                    reconciledFuel.fluidId(),
                    reconciledFuel.amountMb(),
                    snap.inventoryTag()
                );
            }
            if (!overflow.isEmpty()) {
                parkedToWreckage = true;
                CompoundTag overflowTag = new CompoundTag();
                overflowTag.put("Items", overflow);
                ledger.recordWreckageClaim(new WreckageClaim(
                    pending.voyageId,
                    recipientUuid,
                    pending.originDimension,
                    safeDeparture,
                    overflowTag,
                    reconciledFuel.fluidId(),
                    reconciledFuel.amountMb()
                ));
            }
        }

        ledger.clearPendingSourceRocketRecovery(pending.voyageId);
        if (!pending.eyeSettled) {
            ledger.refundEyeOnAbort(pending.voyageId, recipientUuid);
        }
        StationRecord origSt = ledger.getStationByUuid(pending.controllerUuid);
        if (origSt != null && origSt.hasVoyageEnergyHold(pending.voyageId)) {
            ledger.releaseVoyageEnergyHold(origSt.controllerPos, pending.voyageId);
        }
        if (server != null) {
            releasePreloadTicket(server, pending.voyageId);
        }

        if (occupant != null && occupant.isAlive() && occupant.serverLevel() == overworld) {
            safeReturnPlayerToGround(overworld, occupant, safeDeparture);
            if (!occupant.getUUID().equals(recipientUuid)) {
                occupant.sendSystemMessage(Component.literal("§c原航次已中止，已安全送回地面，火箭与货物归属原预约人"));
            }
        }
        if (owner != null && owner.isAlive()) {
            owner.sendSystemMessage(Component.literal(formatLateSourceRecoveryCompletedNotice(parkedToWreckage)));
        }
        return true;
    }

    /**
     * P0-R8 lightweight per-tick patrol for voyages awaiting late source-rocket recovery.
     * Zero overhead when empty; NEVER adds offline chunk tickets. Closes out only when the owner
     * is online in the Overworld and the origin 3x3 entity sections are naturally loaded for
     * {@link #AUDIT_CONFIRM_CONSECUTIVE_TICKS} consecutive ticks with no live rocket present.
     */
    private static void reconcilePendingSourceRecoveries(
        MinecraftServer server,
        ServerLevel overworld,
        AscensionLedgerData ledger,
        long nowTick
    ) {
        List<VoyageRecord> pendingList = ledger.getPendingSourceRecoveryVoyages();
        if (pendingList.isEmpty()) {
            if (!PENDING_RECOVERY_MISSING_TICKS.isEmpty()) {
                PENDING_RECOVERY_MISSING_TICKS.clear();
            }
            return;
        }
        for (VoyageRecord pending : pendingList) {
            Entity liveRocket = pending.rocketUuid != null ? overworld.getEntity(pending.rocketUuid) : null;
            if (liveRocket != null && liveRocket.isAlive() && !liveRocket.isRemoved()) {
                tryInterceptPendingSourceRecovery(overworld, ledger, liveRocket, nowTick);
                continue;
            }
            ServerPlayer owner = server.getPlayerList().getPlayer(pending.riderUuid);
            boolean ownerOnlineInOrigin = owner != null && owner.isAlive() && owner.serverLevel() == overworld;
            boolean origin3x3Loaded = ownerOnlineInOrigin && areOrigin3x3EntitiesLoaded(overworld, pending.originPos);
            int curTicks = PENDING_RECOVERY_MISSING_TICKS.getOrDefault(pending.voyageId, 0);
            MissingTicksDecision decision = evaluatePendingRecoveryMissingTicks(
                ownerOnlineInOrigin,
                origin3x3Loaded,
                curTicks
            );
            if (decision.shouldCloseWithoutRocket()) {
                PENDING_RECOVERY_MISSING_TICKS.remove(pending.voyageId);
                ledger.clearPendingSourceRocketRecovery(pending.voyageId);
            } else if (decision.nextConsecutiveTicks() == 0) {
                PENDING_RECOVERY_MISSING_TICKS.remove(pending.voyageId);
            } else {
                PENDING_RECOVERY_MISSING_TICKS.put(pending.voyageId, decision.nextConsecutiveTicks());
            }
        }
    }

    /** Test helper seeding ACTIVE_VOYAGE_BY_ROCKET without a live ServerLevel. */
    public static void seedActiveRocketVoyageForTest(UUID rocketUuid, String voyageId) {
        ACTIVE_VOYAGE_BY_ROCKET.put(rocketUuid, voyageId);
    }

    /** Test helper checking whether ACTIVE_VOYAGE_BY_ROCKET still maps {@code rocketUuid} to {@code voyageId}. */
    public static boolean hasActiveRocketVoyageForTest(UUID rocketUuid, String voyageId) {
        return voyageId != null && voyageId.equals(ACTIVE_VOYAGE_BY_ROCKET.get(rocketUuid));
    }

    private static void abortVoyageOnStationTimeout(ServerLevel overworld, VoyageRecord voyage) {
        if (overworld == null || voyage == null) return;
        if (voyage.state != VoyageState.RESERVED && voyage.state != VoyageState.IGNITED) return;
        AscensionLedgerData ledger = AscensionLedgerData.get(overworld);
        Entity rocket = overworld.getEntity(voyage.rocketUuid);
        abortAndSafelyRecoverInSourceWorld(
            overworld,
            ledger,
            rocket,
            voyage,
            overworld.getGameTime(),
            "§e基站发射锁定超时，火箭与货物已在源世界安全回收，三能与维度之眼已退回基站"
        );
    }

    private static void onStationIntegrityAborted(
        ServerLevel overworld,
        StationRecord station,
        @Nullable VoyageRecord voyage,
        long nowTick
    ) {
        if (voyage == null) return;
        AscensionLedgerData ledger = AscensionLedgerData.get(overworld);
        Entity rocket = overworld.getEntity(voyage.rocketUuid);
        abortAndSafelyRecoverInSourceWorld(
            overworld,
            ledger,
            rocket,
            voyage,
            nowTick,
            "§c基站结构受损，火箭已在源世界安全回收，三能与维度之眼已退回基站"
        );
    }

    private static void onServerTickPost(ServerTickEvent.Post event) {
        MinecraftServer server = event.getServer();
        if (server == null) return;
        ServerLevel overworld = server.overworld();
        if (overworld == null) return;

        long nowTick = overworld.getGameTime();
        AscensionLedgerData ledger = AscensionLedgerData.get(overworld);
        if (!startupReconciled) {
            reconcileOnStartupOnce(server, overworld, ledger, nowTick);
        }

        tickPendingTransferringReconciliations(server, overworld, ledger, nowTick);
        reconcilePendingSourceRecoveries(server, overworld, ledger, nowTick);
        tickLandingProtections(server, nowTick);
        tickNormalReturnChannels(server, overworld, ledger, nowTick);
        tickOrbitVoidGuard(server);
        // P1-3: Enforce exact 200-tick RESERVED preload expiry every tick (zero cost when empty).
        if (!ACTIVE_PRELOAD_TICKETS.isEmpty()) {
            reconcileExpiredPreloadTickets(server, overworld, ledger, nowTick);
        }

        if ((nowTick % 20L) == 0L) {
            pruneExpiredTickets();
            pruneExpiredRocketPlacerTokens(nowTick);
            reconcileStaleIgnitedVoyages(server, overworld, ledger, nowTick);
        }
    }

    private static void onLivingDeath(LivingDeathEvent event) {
        if (!(event.getEntity() instanceof ServerPlayer player)) return;
        MinecraftServer server = player.getServer();
        if (server == null) return;
        ServerLevel overworld = server.overworld();
        if (overworld == null) return;

        UUID uuid = player.getUUID();
        POST_LAND_PROTECTIONS.remove(uuid);
        ACTIVE_RETURN_CHANNELS.remove(uuid);
        ONE_TIME_TICKETS.remove(uuid);

        AscensionLedgerData ledger = AscensionLedgerData.get(overworld);
        // P0-2: Before revoking ReturnRight on death, atomically park any unhanded-over rocket/fuel/cargo at the landing site.
        ReturnRight right = ledger.getReturnRight(uuid);
        if (right != null) {
            VoyageRecord voyage = ledger.getVoyage(right.voyageId);
            parkVoyageCargoAsStrandedOnce(ledger, right, voyage, uuid);
            if (voyage != null && !voyage.state.isTerminal()) {
                ledger.transitionVoyage(voyage.voyageId, VoyageState.SETTLED);
            }
            ledger.releaseReturnLock(uuid);
        }
        // Death revokes ReturnRight only; uncollected rocket/cargo remains parked at the landing site.
        ledger.revokeReturnRightOnDeath(uuid);
    }

    private static void onBlockPlace(BlockEvent.EntityPlaceEvent event) {
        if (event.isCanceled()) return;
        if (!(event.getLevel() instanceof ServerLevel sl)) return;
        String blockId = getBlockId(event.getPlacedBlock());
        if (!NASA_WORKBENCH_ID.equals(blockId)) return;
        if (!(event.getEntity() instanceof ServerPlayer player)) return;

        ServerLevel overworld = sl.getServer().overworld();
        if (overworld == null) return;
        AscensionLedgerData ledger = AscensionLedgerData.get(overworld);
        UUID teamUuid = AscensionStationService.resolvePlayerTeamUuid(player);
        ledger.registerNasaWorkbenchOwnerIfAbsent(
            getDimId(sl),
            event.getPos().asLong(),
            teamUuid != null ? teamUuid : player.getUUID()
        );
    }

    private static String rocketPlacerKey(String dimId, long posLong) {
        return dimId + "@" + posLong;
    }

    private static String rocketPlacerKey(String dimId, BlockPos pos) {
        return rocketPlacerKey(dimId, pos.asLong());
    }

    /**
     * P1 short-lived placement token registration (TTL <= 2 ticks) strictly keyed by exact
     * {@code CENTER} launchpad coordinate + expected Tier 1..4 rocket ID. NEVER writes ledger progress.
     */
    public static void registerPendingRocketPlacer(
        String dimId,
        BlockPos padPos,
        UUID placerUuid,
        @Nullable UUID teamUuid,
        long nowTick
    ) {
        registerPendingRocketPlacer(dimId, padPos.asLong(), placerUuid, teamUuid, null, nowTick);
    }

    public static void registerPendingRocketPlacer(
        String dimId,
        long padPosLong,
        UUID placerUuid,
        @Nullable UUID teamUuid,
        @Nullable String expectedRocketItemId,
        long nowTick
    ) {
        if (dimId == null || placerUuid == null) return;
        String normExpected = (expectedRocketItemId != null && !expectedRocketItemId.isBlank())
            ? expectedRocketItemId.trim().toLowerCase(Locale.ROOT)
            : null;
        PENDING_ROCKET_PLACERS.put(
            rocketPlacerKey(dimId, padPosLong),
            new PendingRocketPlacer(placerUuid, teamUuid, normExpected, nowTick)
        );
    }

    /**
     * P1 pure offline-testable RightClickBlock intent filter: accepts both MAIN_HAND and OFF_HAND,
     * strictly rejects non-CENTER launchpad parts (e.g. bottom/top/left/right) and non-rocket items.
     */
    public static boolean recordRocketPlaceIntentForTest(
        String dimId,
        long posLong,
        boolean isCenterPart,
        @Nullable String heldItemId,
        @Nullable String handName,
        UUID placerUuid,
        @Nullable UUID teamUuid,
        long nowTick
    ) {
        if (!isCenterPart || !isExactRocketItemId(heldItemId) || placerUuid == null) {
            return false;
        }
        if (handName != null
            && !"MAIN_HAND".equalsIgnoreCase(handName)
            && !"OFF_HAND".equalsIgnoreCase(handName)) {
            return false;
        }
        registerPendingRocketPlacer(dimId, posLong, placerUuid, teamUuid, heldItemId, nowTick);
        return true;
    }

    /**
     * P1 exact-coordinate token consumer invoked on fresh Rocket entity spawn ({@code !loadedFromDisk}).
     * ZERO neighbor scanning: checks ONLY the exact {@code CENTER} launchpad coordinate within TTL <= 2 ticks
     * and validates {@code expectedRocketItemId} when present.
     */
    @Nullable
    public static PendingRocketPlacer consumePendingRocketPlacer(
        String dimId,
        long exactPadPosLong,
        @Nullable String actualRocketItemId,
        boolean loadedFromDisk,
        long nowTick
    ) {
        if (loadedFromDisk || dimId == null || PENDING_ROCKET_PLACERS.isEmpty()) {
            return null;
        }
        String key = rocketPlacerKey(dimId, exactPadPosLong);
        PendingRocketPlacer tok = PENDING_ROCKET_PLACERS.get(key);
        if (tok == null) {
            return null;
        }
        if (nowTick < tok.placedTick() || (nowTick - tok.placedTick()) > ROCKET_PLACER_TOKEN_TTL_TICKS) {
            PENDING_ROCKET_PLACERS.remove(key, tok);
            return null;
        }
        if (tok.expectedRocketItemId() != null && actualRocketItemId != null && !actualRocketItemId.isBlank()) {
            if (!tok.expectedRocketItemId().equalsIgnoreCase(actualRocketItemId.trim())) {
                return null;
            }
        }
        return PENDING_ROCKET_PLACERS.remove(key, tok) ? tok : null;
    }

    @Nullable
    public static PendingRocketPlacer consumePendingRocketPlacer(
        String dimId,
        BlockPos entityPos,
        boolean loadedFromDisk,
        long nowTick
    ) {
        return entityPos == null ? null : consumePendingRocketPlacer(dimId, entityPos.asLong(), null, loadedFromDisk, nowTick);
    }

    /** Offline-testable bridge recording 7F0B "rocket" part ONLY from a matching exact-CENTER non-disk token. */
    @Nullable
    public static UUID consumeRocketJoinForTest(
        AscensionLedgerData ledger,
        String dimId,
        long entityPosLong,
        @Nullable String rocketItemId,
        boolean loadedFromDisk,
        long nowTick
    ) {
        if (rocketItemId != null && !isExactRocketItemId(rocketItemId)) {
            return null;
        }
        PendingRocketPlacer tok = consumePendingRocketPlacer(dimId, entityPosLong, rocketItemId, loadedFromDisk, nowTick);
        if (tok == null) {
            return null;
        }
        ledger.recordFirstIgnitionPart(tok.placerUuid(), tok.teamUuid(), AscensionLedgerData.FIRST_IGNITION_PART_ROCKET);
        return tok.placerUuid();
    }

    /** Backward-compatible offline bridge (exact coordinate only, zero neighbor scan). */
    @Nullable
    public static UUID recordRocketPlacementFromToken(
        AscensionLedgerData ledger,
        String dimId,
        BlockPos entityPos,
        boolean loadedFromDisk,
        long nowTick
    ) {
        if (entityPos == null) return null;
        return consumeRocketJoinForTest(ledger, dimId, entityPos.asLong(), null, loadedFromDisk, nowTick);
    }

    public static void clearPendingRocketPlacersForTest() {
        PENDING_ROCKET_PLACERS.clear();
    }

    private static void pruneExpiredRocketPlacerTokens(long nowTick) {
        if (PENDING_ROCKET_PLACERS.isEmpty()) return;
        PENDING_ROCKET_PLACERS.entrySet().removeIf(e -> {
            PendingRocketPlacer tok = e.getValue();
            return tok == null || nowTick < tok.placedTick() || (nowTick - tok.placedTick()) > ROCKET_PLACER_TOKEN_TTL_TICKS;
        });
    }

    private static void onEntityJoinLevel(EntityJoinLevelEvent event) {
        if (event.isCanceled()) return;
        if (!(event.getLevel() instanceof ServerLevel sl)) return;
        ServerLevel overworld = sl.getServer().overworld();
        if (sl != overworld) return;
        Entity entity = event.getEntity();
        if (!isRocketEntity(entity)) return;

        // P0-R8: Priority late-load interception BEFORE loadedFromDisk filter so aborted rockets
        // loaded from disk after a broken controller can never resume ascent or airburst at Y>=500!
        AscensionLedgerData ledger = AscensionLedgerData.get(overworld);
        if (tryInterceptPendingSourceRecovery(overworld, ledger, entity, overworld.getGameTime())) {
            event.setCanceled(true);
            return;
        }

        if (event.loadedFromDisk()) return;

        // P1: Strictly check ONLY the exact CENTER launchpad block position (zero neighbor scan!).
        BlockPos exactPadPos = BlockPos.containing(entity.getX(), Math.floor(entity.getY()), entity.getZ());
        if (!AscensionStationService.isLaunchPadCenterState(sl.getBlockState(exactPadPos))) {
            return;
        }
        ResourceLocation entityTypeKey = BuiltInRegistries.ENTITY_TYPE.getKey(entity.getType());
        String actualRocketId = entityTypeKey != null ? entityTypeKey.toString() : rocketItemIdForTier(getRocketTier(entity));

        PendingRocketPlacer token = consumePendingRocketPlacer(
            getDimId(sl),
            exactPadPos.asLong(),
            actualRocketId,
            false,
            overworld.getGameTime()
        );
        if (token != null) {
            ledger.recordFirstIgnitionPart(token.placerUuid(), token.teamUuid(), AscensionLedgerData.FIRST_IGNITION_PART_ROCKET);
            syncFtbTaskOnlyByHexId(
                token.teamUuid() != null ? token.teamUuid() : token.placerUuid(),
                TASK_ID_FIRST_IGNITION_ROCKET
            );
        }
    }

    private static void onBlockBreak(BlockEvent.BreakEvent event) {
        if (event.isCanceled()) return;
        if (!(event.getLevel() instanceof ServerLevel sl)) return;
        if (!NASA_WORKBENCH_ID.equals(getBlockId(event.getState()))) return;
        ServerLevel overworld = sl.getServer().overworld();
        if (overworld == null) return;
        AscensionLedgerData.get(overworld).removeNasaWorkbenchOwner(getDimId(sl), event.getPos().asLong());
    }

    private static void onLivingIncomingDamage(LivingIncomingDamageEvent event) {
        if (event.isCanceled() || !(event.getEntity() instanceof ServerPlayer player)) return;
        MinecraftServer server = player.getServer();
        long nowTick = server != null && server.overworld() != null ? server.overworld().getGameTime() : 0L;

        // 11.3 R7: Suppress same-tick bare-contact rift damage for a player already settled by under-tier breach.
        Long breachTick = BREACH_DAMAGED_TICK_BY_PLAYER.get(player.getUUID());
        if (breachTick != null) {
            if (nowTick == breachTick && event.getSource().is(AscensionStationService.RIFT_CONTACT_DAMAGE_KEY)) {
                event.setCanceled(true);
                return;
            }
            if (nowTick > breachTick + 1L) {
                BREACH_DAMAGED_TICK_BY_PLAYER.remove(player.getUUID(), breachTick);
            }
        }

        LandingProtectionState prot = POST_LAND_PROTECTIONS.get(player.getUUID());
        if (prot == null) return;

        if (nowTick > prot.expireTick || !getDimId(player.serverLevel()).equals(prot.dimension)) {
            POST_LAND_PROTECTIONS.remove(player.getUUID());
            return;
        }
        if (isLandingProtectionDamage(event.getSource())) {
            player.clearFire();
            player.fallDistance = 0.0f;
            player.setAirSupply(player.getMaxAirSupply());
            player.setTicksFrozen(0);
            event.setCanceled(true);
        }
    }

    private static void onAttackEntity(AttackEntityEvent event) {
        if (event.getEntity() instanceof ServerPlayer player) {
            POST_LAND_PROTECTIONS.remove(player.getUUID());
        }
    }

    private static void onEntityInteract(PlayerInteractEvent.EntityInteract event) {
        if (event.getHand() != InteractionHand.MAIN_HAND) return;
        if (!(event.getEntity() instanceof ServerPlayer player)) return;
        POST_LAND_PROTECTIONS.remove(player.getUUID());

        Entity target = event.getTarget();
        if (target == null) return;
        ServerLevel level = player.serverLevel();
        String currentDim = getDimId(level);
        ServerLevel overworld = level.getServer().overworld();
        AscensionLedgerData ledger = AscensionLedgerData.get(overworld);

        if (tryClaimNearbyStrandedCargo(player, ledger, currentDim, target.blockPosition())) {
            event.setCanceled(true);
            event.setCancellationResult(InteractionResult.SUCCESS);
            return;
        }

        // P1-4: Strictly require CMNH recovery pod tags matching owner UUID + exact active voyageId + distance <= 12.
        ReturnRight right = ledger.getReturnRight(player.getUUID());
        if (right != null
            && currentDim.equals(right.landingDimension)
            && isVerifiedRecoveryPodForVoyage(target, player.getUUID(), right.voyageId)) {
            if (player.blockPosition().distSqr(right.landingPos) > STRANDED_CLAIM_MAX_DIST * STRANDED_CLAIM_MAX_DIST) {
                player.sendSystemMessage(Component.literal("§c距离回收舱过远，请靠近至 12 格内再操作"));
                event.setCanceled(true);
                event.setCancellationResult(InteractionResult.SUCCESS);
                return;
            }
            if (player.isShiftKeyDown()) {
                if (tryClaimActiveVoyageCargoAtPod(player, level, ledger, right)) {
                    event.setCanceled(true);
                    event.setCancellationResult(InteractionResult.SUCCESS);
                }
                return;
            }
            if (startNormalReturnChannel(player, level, overworld, ledger)) {
                event.setCanceled(true);
                event.setCancellationResult(InteractionResult.SUCCESS);
            }
            return;
        }

        // P1-2: Never record "rocket" from bystander entity touch; only record "fuel" if rocket is genuinely fueled.
        if (level == overworld && isRocketEntity(target)) {
            RocketFuelInfo fi = readRocketFuelInfoReadOnly(target, null);
            if (fi.amountMb() > 0L) {
                UUID teamUuid = AscensionStationService.resolvePlayerTeamUuid(player);
                recordAndSyncFirstIgnitionPart(ledger, player, teamUuid, AscensionLedgerData.FIRST_IGNITION_PART_FUEL);
            }
        }
    }

    private static void onRightClickBlock(PlayerInteractEvent.RightClickBlock event) {
        if (event.isCanceled()) return;
        if (!(event.getEntity() instanceof ServerPlayer player)) return;
        POST_LAND_PROTECTIONS.remove(player.getUUID());

        ServerLevel level = player.serverLevel();
        ServerLevel overworld = level.getServer().overworld();
        AscensionLedgerData ledger = AscensionLedgerData.get(overworld);
        BlockPos clickedPos = event.getPos();

        String currentDim = getDimId(level);
        if (AscensionConstants.OVERWORLD_DIMENSION.equals(currentDim)) {
            // P1: Support BOTH main hand & off hand via event.getItemStack(), strictly requiring launch_pad PART == CENTER!
            BlockState clickedState = level.getBlockState(clickedPos);
            ItemStack held = event.getItemStack();
            ResourceLocation heldKey = !held.isEmpty() ? BuiltInRegistries.ITEM.getKey(held.getItem()) : null;
            if (AscensionStationService.isLaunchPadCenterState(clickedState)
                && heldKey != null
                && isExactRocketItemId(heldKey.toString())) {
                UUID teamUuid = AscensionStationService.resolvePlayerTeamUuid(player);
                registerPendingRocketPlacer(
                    currentDim,
                    clickedPos.asLong(),
                    player.getUUID(),
                    teamUuid,
                    heldKey.toString(),
                    overworld.getGameTime()
                );
            }
            return;
        }

        if (event.getHand() != InteractionHand.MAIN_HAND) return;

        if (tryClaimNearbyStrandedCargo(player, ledger, currentDim, clickedPos)) {
            event.setCanceled(true);
            event.setCancellationResult(InteractionResult.SUCCESS);
            return;
        }

        ReturnRight right = ledger.getReturnRight(player.getUUID());
        if (right != null
            && currentDim.equals(right.landingDimension)
            && clickedPos.distSqr(right.landingPos) <= 9.0
            && player.blockPosition().distSqr(right.landingPos) <= POD_INTERACT_MAX_DIST * POD_INTERACT_MAX_DIST) {
            BlockState bs = level.getBlockState(clickedPos);
            String blockId = getBlockId(bs);
            if (isRecoveryBeaconBlock(blockId) || clickedPos.equals(right.landingPos)) {
                if (player.isShiftKeyDown()) {
                    if (tryClaimActiveVoyageCargoAtPod(player, level, ledger, right)) {
                        event.setCanceled(true);
                        event.setCancellationResult(InteractionResult.SUCCESS);
                    }
                } else if (startNormalReturnChannel(player, level, overworld, ledger)) {
                    event.setCanceled(true);
                    event.setCancellationResult(InteractionResult.SUCCESS);
                }
            }
        }
    }

    // -------------------------------------------------------------------------
    // 2. Unified Rocket Ignition Preflight & 5s Release-Then-Confirm Under-Tier
    // -------------------------------------------------------------------------
    /**
     * 11.3 R7 pure idempotent shield activation Source charge (per-voyage once):
     * deducts {@code AscensionConstants.getShieldActivationSource(rocketTier)} strictly from
     * unreserved/unheld {@code station.getAvailableSource()} when ignition is officially approved.
     * Never double-charges on retries/reloads and never refunds on later abort.
     */
    public static boolean chargeShieldActivationSourceOnce(
        @Nullable StationRecord station,
        @Nullable VoyageRecord voyage,
        int rocketTier
    ) {
        if (station == null || voyage == null) {
            return false;
        }
        if (voyage.shieldSourceConsumed) {
            return true;
        }
        long cost = AscensionConstants.getShieldActivationSource(rocketTier);
        if (cost <= 0L) {
            voyage.shieldActivationSourceCharged = 0L;
            voyage.shieldSourceConsumed = true;
            return true;
        }
        if (station.getAvailableSource() < cost) {
            return false;
        }
        station.accountSource = Math.max(0L, station.accountSource - cost);
        voyage.shieldActivationSourceCharged = cost;
        voyage.shieldSourceConsumed = true;
        return true;
    }

    /**
     * 11.3 R7 pure offline-testable confirmed under-tier breach ledger settlement:
     * idempotently records 10-slot cargo into departure {@link WreckageClaim} (WITHOUT rocket body
     * or fuel, setting {@code rocketClaimed = true}), transitions voyage to {@link VoyageState#DESTROYED},
     * and commits eye + per-voyage 3-energy hold while leaving the intact, supplied rift open in
     * {@link StationPhase#READY} ({@code riftRouteLocked = true}, empty eye slot).
     */
    public static boolean settleConfirmedUnderTierBreachLedger(
        AscensionLedgerData ledger,
        @Nullable StationRecord station,
        @Nullable VoyageRecord voyage,
        long nowTick
    ) {
        if (ledger == null || voyage == null || voyage.underTierBreachSettled) {
            return false;
        }
        voyage.underTierBreachSettled = true;
        voyage.rocketClaimed = true;

        if (!ledger.hasClaimForVoyage(voyage.voyageId) && ledger.markCargoHandedOverOnce(voyage.voyageId)) {
            if (voyage.riderUuid != null && hasAnySerializedItem(voyage.sealedInventoryTag)) {
                BlockPos wreckPos = voyage.launchpadPos != null ? voyage.launchpadPos : voyage.originPos;
                ledger.recordWreckageClaim(new WreckageClaim(
                    voyage.voyageId,
                    voyage.riderUuid,
                    voyage.originDimension,
                    wreckPos,
                    voyage.sealedInventoryTag.copy(),
                    "",
                    0L
                ));
            }
        }

        ledger.transitionVoyage(voyage.voyageId, VoyageState.DESTROYED);
        if (station != null) {
            AscensionStationService.settleStationForVoyage(
                ledger,
                station,
                voyage,
                voyage.voyageId,
                true,
                EyeCommitReason.CONFIRMED_UNDER_TIER_BURST,
                true,
                nowTick
            );
        } else {
            ledger.commitEyeConsumption(voyage.voyageId, EyeCommitReason.CONFIRMED_UNDER_TIER_BURST);
        }
        ledger.setDirty();
        return true;
    }

    public static DamageSource createRiftBreachDamageSource(ServerLevel level) {
        try {
            var opt = level.registryAccess()
                .registryOrThrow(Registries.DAMAGE_TYPE)
                .getHolder(AscensionStationService.RIFT_BREACH_DAMAGE_KEY);
            if (opt.isPresent()) {
                return new DamageSource(opt.get());
            }
        } catch (Throwable ignored) {
            // Fallback to invulnerability-bypassing generic kill
        }
        return level.damageSources().genericKill();
    }

    /**
     * 0.19.1 P2-5: Resolves stable {@code stateStartTick} for a rocket shield sync: reuses the
     * original tick when re-sending a heartbeat in the same state and resets only on state change.
     */
    public static long resolveRocketShieldStartTick(int rocketEntityId, byte shieldState, long nowTick) {
        if (shieldState == AscensionNetwork.SHIELD_STATE_OFF) {
            ROCKET_SHIELD_SYNC_TRACKER.remove(rocketEntityId);
            return nowTick;
        }
        RocketShieldSyncTracker prev = ROCKET_SHIELD_SYNC_TRACKER.get(rocketEntityId);
        long startTick = (prev != null && prev.shieldState() == shieldState) ? prev.stateStartTick() : nowTick;
        ROCKET_SHIELD_SYNC_TRACKER.put(rocketEntityId, new RocketShieldSyncTracker(shieldState, startTick, nowTick));
        return startTick;
    }

    private static void sendRocketShieldState(
        @Nullable ServerLevel level,
        @Nullable Entity rocket,
        int rocketTier,
        byte shieldState,
        long nowTick,
        @Nullable BlockPos originPos,
        @Nullable net.minecraft.core.Direction facing
    ) {
        if (level == null || rocket == null) return;
        int entityId = rocket.getId();
        long effectiveStartTick = resolveRocketShieldStartTick(entityId, shieldState, nowTick);
        BlockPos safeOrigin = originPos != null ? originPos : rocket.blockPosition();
        byte facingOrd = (byte) AscensionGeometry.normalizeHorizontal(facing).ordinal();
        AscensionNetwork.sendRocketShieldSync(
            level,
            new RocketShieldSyncPayload(
                entityId,
                Math.max(1, Math.min(AscensionConstants.MAX_ROCKET_TIER, rocketTier)),
                shieldState,
                effectiveStartTick,
                safeOrigin,
                facingOrd
            ),
            AscensionStationService.RIFT_SYNC_RANGE
        );
        if (shieldState == AscensionNetwork.SHIELD_STATE_PASSING_NORMAL
            || shieldState == AscensionNetwork.SHIELD_STATE_SHATTERED) {
            ROCKET_SHIELD_SYNC_TRACKER.remove(entityId);
        }
    }

    private static void sendRocketShieldOff(
        @Nullable ServerLevel level,
        @Nullable Entity rocket,
        @Nullable BlockPos originPos,
        @Nullable net.minecraft.core.Direction facing
    ) {
        if (level == null || rocket == null) return;
        sendRocketShieldState(
            level,
            rocket,
            getRocketTier(rocket),
            AscensionNetwork.SHIELD_STATE_OFF,
            level.getGameTime(),
            originPos,
            facing
        );
    }

    private static IgnitionDecision denyIgnition(
        @Nullable Entity rocket,
        @Nullable ServerPlayer notifyPlayer,
        boolean managedByStation,
        String msg,
        String colorPrefix
    ) {
        if (notifyPlayer != null) {
            notifyPlayer.sendSystemMessage(Component.literal(colorPrefix + msg));
            if (rocket != null) {
                AscensionNetwork.sendRocketLaunchDenied(notifyPlayer, rocket.getId());
            }
        }
        return new IgnitionDecision(false, managedByStation, false, null, msg);
    }

    public static IgnitionDecision preflightRocketIgnition(
        Entity rocket,
        @Nullable ServerPlayer manualPlayer,
        boolean isRedstone
    ) {
        if (rocket == null || rocket.isRemoved() || !(rocket.level() instanceof ServerLevel level)) {
            return new IgnitionDecision(false, false, false, null, "火箭实体状态无效");
        }

        ServerPlayer rider = resolveRocketRider(rocket, manualPlayer);
        if (rider == null) {
            return denyIgnition(rocket, manualPlayer, false, "火箭内无乘员，禁止起飞", "§c");
        }

        MinecraftServer server = level.getServer();
        ServerLevel overworld = server.overworld();
        String currentDim = getDimId(level);
        long nowTick = overworld.getGameTime();
        AscensionLedgerData ledger = AscensionLedgerData.get(overworld);

        LaunchpadStationMatch match = findStationNearRocket(level, rocket);
        if (match == null) {
            // If rocket sits on a station pad but failed unique-center check (off-center or multiple rockets), deny cleanly.
            LaunchpadStationMatch loosePad = findAnyStationOnPad(level, rocket);
            if (loosePad != null) {
                return denyIgnition(rocket, rider, true, "请确保发射井中心格仅有当前一支火箭后再点火", "§c");
            }
            if (!isNativeLaunchAllowedDimension(level, currentDim)) {
                return denyIgnition(rocket, rider, false, "当前维度不允许火箭起飞", "§c");
            }
            rider.sendSystemMessage(Component.literal("§e未连接基站，升至 Y 500 将空爆"));
            LAST_FOOT_POS.put(rocket.getUUID(), rocket.position());
            return new IgnitionDecision(true, false, false, null, null);
        }

        StationRecord station = match.station();
        if (station.destroyed || station.phase != StationPhase.READY) {
            return denyIgnition(rocket, rider, true, "基站裂隙未就绪，无法发射", "§c");
        }
        if (station.windowEndTick > 0L && nowTick > station.windowEndTick) {
            return denyIgnition(rocket, rider, true, "基站裂隙窗口已关闭，请重新开启", "§c");
        }
        // 11.3 R7 Gate 1: Always-open READY rift with empty eye slot strictly forbids ignition.
        if (station.insertedEyeId == null || station.insertedEyeId.isEmpty()) {
            return denyIgnition(rocket, rider, true, "缺少维度之眼，请装入同种维度之眼后再点火", "§c");
        }
        if (station.selectedTarget == null || station.selectedTarget.isEmpty()) {
            return denyIgnition(rocket, rider, true, "基站尚未选择目标航线", "§c");
        }
        if (!AscensionStationService.revalidateStationIntegrity(overworld, station)) {
            return denyIgnition(rocket, rider, true, "基站结构未保持完整，无法发射", "§c");
        }

        boolean isStationBuild = AscensionStationService.isStationBuildTarget(station.selectedTarget);
        String targetDim = AscensionStationService.extractTargetDimension(station.selectedTarget);
        RouteSpec route = AscensionConstants.findRouteByDimension(targetDim);
        OrbitSpec orbit = route == null ? AscensionConstants.findOrbitByDimension(targetDim) : null;
        RouteSpec effectiveRoute = route != null ? route : (orbit != null ? orbit.parentRoute() : null);
        if (effectiveRoute == null) {
            return denyIgnition(rocket, rider, true, "目标航线配置无效", "§c");
        }

        int minTier = orbit != null ? orbit.minTier() : route.minTier();
        int rocketTier = getRocketTier(rocket);
        // 0.19.2 P1-2: Unified read-only launch energy readiness (unreserved trip + 400t buffer + actual-tier shield Source).
        AscensionStationService.LaunchEnergyReadiness readiness =
            AscensionStationService.evaluateLaunchEnergyReadiness(station, effectiveRoute, rocketTier);
        if (!readiness.hasUnreservedTrip()) {
            return denyIgnition(rocket, rider, true, "基站可用能量不足以覆盖本班航费，暂不可点火", "§c");
        }
        if (!readiness.hasFullBuffer()) {
            return denyIgnition(rocket, rider, true, "维持缓冲尚未补满 20.0s，暂不可点火", "§c");
        }

        ServerLevel targetLevel = resolveServerLevel(server, targetDim);
        if (targetLevel == null) {
            return denyIgnition(rocket, rider, true, "目标维度尚未加载，无法发射", "§c");
        }

        UUID teamUuid = AscensionStationService.resolvePlayerTeamUuid(rider);
        Set<String> visited = ledger.getEffectiveSurfaceVisits(rider.getUUID(), teamUuid);
        boolean hasNasaT1 = ledger.hasNasaT1Certification(rider.getUUID(), teamUuid);
        SuitCheckResult suit = checkSpaceSuitAndOxygen(rider, effectiveRoute, orbit);

        // READY stations reserved FE/Mana/Source when transitioning CHARGING -> OPENING.
        int prereqCode = AscensionGeometry.validateFlightPrereqs(
            currentDim,
            targetDim,
            station.insertedEyeId,
            match.stage(),
            rocketTier,
            suit.hasOxygenSuit(),
            suit.hasNetheriteSuit(),
            hasNasaT1,
            visited,
            Math.max(station.accountFe, station.reservedFe),
            Math.max(station.accountMana, station.reservedMana),
            Math.max(station.accountSource, station.reservedSource)
        );

        boolean underTierForced = false;
        if (prereqCode == AscensionGeometry.ERR_UNDER_TIER_ROCKET) {
            if (isRedstone) {
                return denyIgnition(rocket, rider, true, "目标需要 T" + minTier + " 火箭，红石禁止强行点火", "§c");
            }
            if (ledger.tryConsumeUnderTierConfirm(rider.getUUID(), rocket.getUUID(), targetDim, nowTick)) {
                underTierForced = true;
            } else {
                UnderTierConfirm existing = ledger.getUnderTierConfirm(rider.getUUID());
                boolean samePending = existing != null
                    && existing.rocketUuid.equals(rocket.getUUID())
                    && existing.targetDimension.equals(targetDim)
                    && nowTick <= existing.expireTick;
                if (!samePending) {
                    ledger.registerUnderTierPrompt(rider.getUUID(), rocket.getUUID(), targetDim, nowTick);
                }
                return denyIgnition(rocket, rider, true, "目标需要更高阶火箭，继续强闯会毁箭，乘员将死亡", "§c");
            }
        } else if (prereqCode != AscensionGeometry.PREREQ_OK) {
            return denyIgnition(rocket, rider, true, formatPrereqError(prereqCode, suit.failReason()), "§c");
        }

        // 11.3 R7 Gate 3: Verify actual-tier shield activation Source above unreserved trip + 400t buffer. Never deducts on deny.
        if (!readiness.hasMinShieldSource()) {
            return denyIgnition(
                rocket,
                rider,
                true,
                "基站可用魔源不足以激活 " + rocketTier + " 阶护盾，需额外 " + readiness.minShieldSource() + " 魔源",
                "§c"
            );
        }

        // Read-only cargo & fuel snapshot (strictly avoiding getDropStack side effects).
        RocketCargoSnapshot cargo = snapshotRocketReadOnly(level, rocket);

        // P0 & P1-3: Always check any prior RESERVED preload for strict 200-tick expiry FIRST (even if anchor loaded).
        String reusedReservedVoyageId = PENDING_PRELOAD_VOYAGE_BY_ROCKET.get(rocket.getUUID());
        VoyageRecord existingReserved = reusedReservedVoyageId != null ? ledger.getVoyage(reusedReservedVoyageId) : null;
        if (existingReserved != null && existingReserved.state == VoyageState.RESERVED) {
            PreloadTicket priorTicket = ACTIVE_PRELOAD_TICKETS.get(existingReserved.voyageId);
            long elapsed = priorTicket != null
                ? (nowTick - priorTicket.startTick)
                : (nowTick - (existingReserved.deadlineTick - AscensionConstants.PRELOAD_TIMEOUT_TICKS));
            boolean mismatched = !existingReserved.controllerUuid.equals(station.controllerUuid)
                || !existingReserved.targetDimension.equals(targetDim)
                || !existingReserved.riderUuid.equals(rider.getUUID())
                || existingReserved.isStationBuild != isStationBuild;
            if (mismatched || shouldAbortForPreloadTimeout(existingReserved.state, elapsed) || nowTick > existingReserved.deadlineTick) {
                abortReservedPreloadOnly(server, ledger, existingReserved, rocket.getUUID());
                reusedReservedVoyageId = null;
                existingReserved = null;
            }
        } else if (reusedReservedVoyageId != null) {
            PENDING_PRELOAD_VOYAGE_BY_ROCKET.remove(rocket.getUUID(), reusedReservedVoyageId);
            releasePreloadTicket(server, reusedReservedVoyageId);
            reusedReservedVoyageId = null;
            existingReserved = null;
        }

        // P1-3: Purely non-blocking candidate landing search (ZERO synchronous getChunk calls).
        Set<Long> missingChunkKeys = new LinkedHashSet<>();
        BlockPos plannedLandingPos;
        if (orbit != null) {
            if (isStationBuild) {
                String missingMat = checkStationMaterialsAvailable(orbit.stationMaterials(), rider, cargo.copies());
                if (missingMat != null && !underTierForced) {
                    return denyIgnition(rocket, rider, true, "轨道建站材料不足，缺少 " + missingMat, "§c");
                }
                BlockPos preferredOrbit = new BlockPos(match.originPos().getX(), ORBIT_PLATFORM_Y, match.originPos().getZ());
                plannedLandingPos = findNonDestructiveOrbitBuildPosNonBlocking(targetLevel, preferredOrbit, rider, missingChunkKeys);
                if (plannedLandingPos == null && !underTierForced) {
                    if (!missingChunkKeys.isEmpty()) {
                        return queueAsyncReservedPreload(
                            server, ledger, station, match, rocket, rider, teamUuid, rocketTier,
                            targetLevel, targetDim, currentDim, orbit, isStationBuild, effectiveRoute,
                            cargo, existingReserved, missingChunkKeys, nowTick
                        );
                    }
                    return denyIgnition(rocket, rider, true, "目标轨道附近无可用净空区域，无法安全建站", "§c");
                }
                if (plannedLandingPos == null) {
                    plannedLandingPos = preferredOrbit;
                }
            } else {
                plannedLandingPos = findExistingOrbitalStationNonBlocking(targetLevel, match.originPos(), rider, missingChunkKeys);
                if (plannedLandingPos == null && !underTierForced) {
                    if (!missingChunkKeys.isEmpty()) {
                        return queueAsyncReservedPreload(
                            server, ledger, station, match, rocket, rider, teamUuid, rocketTier,
                            targetLevel, targetDim, currentDim, orbit, isStationBuild, effectiveRoute,
                            cargo, existingReserved, missingChunkKeys, nowTick
                        );
                    }
                    return denyIgnition(rocket, rider, true, "目标轨道尚无空间站，请先切换为建站模式", "§c");
                }
                if (plannedLandingPos == null) {
                    plannedLandingPos = new BlockPos(match.originPos().getX(), ORBIT_PLATFORM_Y, match.originPos().getZ());
                }
            }
        } else {
            plannedLandingPos = presearchSafeLandingPosNonBlocking(targetLevel, targetDim, match.originPos(), rider, missingChunkKeys);
            if (plannedLandingPos == null && !underTierForced) {
                if (!missingChunkKeys.isEmpty()) {
                    return queueAsyncReservedPreload(
                        server, ledger, station, match, rocket, rider, teamUuid, rocketTier,
                        targetLevel, targetDim, currentDim, null, false, effectiveRoute,
                        cargo, existingReserved, missingChunkKeys, nowTick
                    );
                }
                return denyIgnition(rocket, rider, true, "目标维度未找到安全落区，请稍后重试", "§c");
            }
        }

        String voyageId;
        VoyageRecord voyage;
        if (existingReserved != null && existingReserved.state == VoyageState.RESERVED) {
            PENDING_PRELOAD_VOYAGE_BY_ROCKET.remove(rocket.getUUID(), existingReserved.voyageId);
            releasePreloadTicket(server, existingReserved.voyageId);
            voyageId = existingReserved.voyageId;
            voyage = existingReserved;
            voyage.landingPos = plannedLandingPos != null ? plannedLandingPos.immutable() : null;
            voyage.deadlineTick = nowTick + IGNITED_VOYAGE_DEADLINE_TICKS;
            voyage.sealedInventoryTag = cargo.inventoryTag();
            voyage.sealedFuelMb = cargo.remainingFuelMb();
            voyage.sealedFuelFluidId = cargo.fuelFluidId();
            voyage.underTierConfirmed = underTierForced;
            ledger.setDirty();
        } else {
            voyageId = "voy_" + UUID.randomUUID().toString().replace("-", "").substring(0, 16);
            CompoundTag reservedMatTag = isStationBuild && orbit != null ? encodeMaterialsTag(orbit.stationMaterials()) : new CompoundTag();
            voyage = new VoyageRecord(
                voyageId,
                station.controllerUuid,
                match.originPos(),
                match.facing(),
                match.stage(),
                match.launchpadCenterPos(),
                rocket.getUUID(),
                rider.getUUID(),
                teamUuid,
                rocketTier,
                station.insertedEyeId,
                targetDim,
                orbit != null,
                isStationBuild,
                currentDim,
                plannedLandingPos,
                effectiveRoute.feCost(),
                effectiveRoute.manaCost(),
                effectiveRoute.sourceCost(),
                nowTick + IGNITED_VOYAGE_DEADLINE_TICKS,
                cargo.inventoryTag(),
                cargo.remainingFuelMb(),
                cargo.fuelFluidId(),
                underTierForced,
                reservedMatTag
            );

            if (!ledger.registerVoyage(voyage)) {
                return denyIgnition(rocket, rider, true, "航次登记失败，请重试", "§c");
            }
        }

        if (!AscensionStationService.lockStationForIgnition(overworld, station, voyageId, nowTick)) {
            abortReservedPreloadOnly(server, ledger, voyage, rocket.getUUID());
            return denyIgnition(rocket, rider, true, "基站发射锁定失败，请检查裂隙状态", "§c");
        }

        // 11.3 R7: Charge shield activation Source exactly once upon official ignition approval.
        if (!chargeShieldActivationSourceOnce(station, voyage, rocketTier)) {
            AscensionStationService.onVoyageSettledOrAborted(overworld, station.controllerPos, voyageId, false, nowTick);
            abortReservedPreloadOnly(server, ledger, voyage, rocket.getUUID());
            return denyIgnition(rocket, rider, true, "基站可用魔源不足以激活 " + rocketTier + " 阶护盾", "§c");
        }
        ledger.setDirty();

        ledger.transitionVoyage(voyageId, VoyageState.IGNITED);
        ACTIVE_VOYAGE_BY_ROCKET.put(rocket.getUUID(), voyageId);
        LAST_FOOT_POS.put(rocket.getUUID(), rocket.position());

        byte shieldState = underTierForced
            ? AscensionNetwork.SHIELD_STATE_UNDERTIER_OVERLOAD
            : AscensionNetwork.SHIELD_STATE_IGNITED;
        sendRocketShieldState(overworld, rocket, rocketTier, shieldState, nowTick, match.originPos(), match.facing());

        RocketFuelInfo preRecordedBurn = POST_IGNITION_FUEL_BY_ROCKET.get(rocket.getUUID());
        if (preRecordedBurn != null) {
            ledger.recordPostIgnitionFuel(voyageId, preRecordedBurn.fluidId(), preRecordedBurn.amountMb());
        }

        if (plannedLandingPos != null && !underTierForced) {
            acquireResidentChunkTicket(targetLevel, voyageId, plannedLandingPos, nowTick, voyage.deadlineTick);
        }

        // P1-1: Record only verified individual 7F0B000000000010 parts.
        recordAndSyncFirstIgnitionPart(ledger, rider, teamUuid, AscensionLedgerData.FIRST_IGNITION_PART_ROCKET);
        if (cargo.remainingFuelMb() > 0L) {
            recordAndSyncFirstIgnitionPart(ledger, rider, teamUuid, AscensionLedgerData.FIRST_IGNITION_PART_FUEL);
        }
        if ("cmnh:eye_the_nether".equals(station.insertedEyeId)) {
            recordAndSyncFirstIgnitionPart(ledger, rider, teamUuid, AscensionLedgerData.FIRST_IGNITION_PART_EYE);
        }

        return new IgnitionDecision(true, true, underTierForced, voyageId, null);
    }

    private static IgnitionDecision queueAsyncReservedPreload(
        MinecraftServer server,
        AscensionLedgerData ledger,
        StationRecord station,
        LaunchpadStationMatch match,
        Entity rocket,
        ServerPlayer rider,
        @Nullable UUID teamUuid,
        int rocketTier,
        ServerLevel targetLevel,
        String targetDim,
        String currentDim,
        @Nullable OrbitSpec orbit,
        boolean isStationBuild,
        RouteSpec effectiveRoute,
        RocketCargoSnapshot cargo,
        @Nullable VoyageRecord existingReserved,
        Set<Long> missingChunkKeys,
        long nowTick
    ) {
        String reservedId;
        long startTick;
        long expireTick;
        if (existingReserved != null && existingReserved.state == VoyageState.RESERVED) {
            reservedId = existingReserved.voyageId;
            PreloadTicket prior = ACTIVE_PRELOAD_TICKETS.get(reservedId);
            startTick = prior != null ? prior.startTick : Math.max(0L, existingReserved.deadlineTick - AscensionConstants.PRELOAD_TIMEOUT_TICKS);
            expireTick = existingReserved.deadlineTick;
        } else {
            reservedId = "voy_" + UUID.randomUUID().toString().replace("-", "").substring(0, 16);
            startTick = nowTick;
            expireTick = nowTick + AscensionConstants.PRELOAD_TIMEOUT_TICKS;
            CompoundTag reservedMat = isStationBuild && orbit != null ? encodeMaterialsTag(orbit.stationMaterials()) : new CompoundTag();
            VoyageRecord pending = new VoyageRecord(
                reservedId,
                station.controllerUuid,
                match.originPos(),
                match.facing(),
                match.stage(),
                match.launchpadCenterPos(),
                rocket.getUUID(),
                rider.getUUID(),
                teamUuid,
                rocketTier,
                station.insertedEyeId,
                targetDim,
                orbit != null,
                isStationBuild,
                currentDim,
                null,
                effectiveRoute.feCost(),
                effectiveRoute.manaCost(),
                effectiveRoute.sourceCost(),
                expireTick,
                cargo.inventoryTag(),
                cargo.remainingFuelMb(),
                cargo.fuelFluidId(),
                false,
                reservedMat
            );
            if (!ledger.registerVoyage(pending)) {
                return denyIgnition(rocket, rider, true, "预载登记失败，请稍后重试", "§c");
            }
            PENDING_PRELOAD_VOYAGE_BY_ROCKET.put(rocket.getUUID(), reservedId);
        }

        int budget = 0;
        for (long ck : missingChunkKeys) {
            if (budget++ >= 16) break;
            addChunkToPreloadTicket(targetLevel, reservedId, new ChunkPos(ck), startTick, expireTick);
        }
        return denyIgnition(rocket, rider, true, "正在预载目标落区，请稍候再次点火", "§e");
    }

    /**
     * P0 pure helper for aborting an unreserved {@link VoyageState#RESERVED} preload:
     * marks the preload ABORTED with {@code eyeSettled=true, energySettled=true} and releases
     * ONLY its own chunk tickets and exact rocket mapping — NEVER calls {@code refundEyeOnAbort},
     * NEVER modifies station slot/phase, and NEVER removes a newer voyage on the same rocket!
     */
    public static void abortReservedPreloadRecordOnly(
        AscensionLedgerData ledger,
        @Nullable VoyageRecord voyage
    ) {
        if (ledger == null || voyage == null) return;
        if (voyage.state == VoyageState.RESERVED) {
            ledger.transitionVoyage(voyage.voyageId, VoyageState.ABORTED);
        }
        voyage.eyeSettled = true;
        voyage.energySettled = true;
        ledger.setDirty();
    }

    private static void abortReservedPreloadOnly(
        @Nullable MinecraftServer server,
        AscensionLedgerData ledger,
        @Nullable VoyageRecord voyage,
        @Nullable UUID rocketUuid
    ) {
        if (voyage == null) return;
        abortReservedPreloadRecordOnly(ledger, voyage);
        releasePreloadTicket(server, voyage.voyageId);
        UUID rUuid = rocketUuid != null ? rocketUuid : voyage.rocketUuid;
        if (rUuid != null) {
            PENDING_PRELOAD_VOYAGE_BY_ROCKET.remove(rUuid, voyage.voyageId);
            // P0: Conditional removal ONLY if ACTIVE_VOYAGE_BY_ROCKET still points to this exact old voyageId!
            ACTIVE_VOYAGE_BY_ROCKET.remove(rUuid, voyage.voyageId);
        }
    }

    /**
     * P2: Immediately cancels all unignited {@link VoyageState#RESERVED} preloads associated with
     * {@code controllerPos} when opening is canceled, broken, or loses structural integrity.
     * Never refunds eyes, never touches station slots, and never disturbs ignited or newer voyages.
     */
    public static int cancelReservedPreloadsForController(@Nullable ServerLevel level, @Nullable BlockPos ctrlPos) {
        if (level == null || ctrlPos == null) return 0;
        MinecraftServer server = level.getServer();
        ServerLevel overworld = server.overworld();
        if (overworld == null) return 0;
        AscensionLedgerData ledger = AscensionLedgerData.get(overworld);
        StationRecord station = ledger.getStation(ctrlPos.immutable());
        if (station == null) return 0;
        return cancelReservedPreloadsForControllerRecord(ledger, station, server);
    }

    /** Pure offline-testable core of {@link #cancelReservedPreloadsForController}. */
    public static int cancelReservedPreloadsForControllerRecord(
        AscensionLedgerData ledger,
        @Nullable StationRecord station,
        @Nullable MinecraftServer server
    ) {
        if (ledger == null || station == null) return 0;
        int canceled = 0;
        for (VoyageRecord v : ledger.getVoyagesInState(VoyageState.RESERVED)) {
            if (!station.controllerUuid.equals(v.controllerUuid)) continue;
            // Strictly skip any voyage that has already locked the station eye.
            if (v.voyageId.equals(station.eyeReservedByVoyageId)) continue;
            abortReservedPreloadOnly(server, ledger, v, v.rocketUuid);
            canceled++;
        }
        return canceled;
    }

    /** Test helper verifying whether a preload ticket or pending rocket preload exists for {@code voyageId}. */
    public static boolean hasActivePreloadStateForTest(@Nullable String voyageId, @Nullable UUID rocketUuid) {
        boolean hasTicket = voyageId != null && ACTIVE_PRELOAD_TICKETS.containsKey(voyageId);
        boolean hasRocketMap = rocketUuid != null && voyageId != null
            && voyageId.equals(PENDING_PRELOAD_VOYAGE_BY_ROCKET.get(rocketUuid));
        return hasTicket || hasRocketMap;
    }

    /** Test helper seeding an offline preload ticket + rocket mapping without a live ServerLevel. */
    public static void seedPreloadStateForTest(String voyageId, UUID rocketUuid, String dimId, long startTick, long expireTick) {
        PreloadTicket t = new PreloadTicket(dimId, startTick, expireTick);
        t.chunkKeys.add(0L);
        ACTIVE_PRELOAD_TICKETS.put(voyageId, t);
        PENDING_PRELOAD_VOYAGE_BY_ROCKET.put(rocketUuid, voyageId);
    }

    /**
     * P1-5 pure validation helper: verifies that the client-reported {@code packetRocketEntityId}
     * strictly matches the server-side ridden vehicle entity ID.
     */
    public static boolean validateUnderTierReleaseEntity(int packetRocketEntityId, int currentVehicleEntityId) {
        return packetRocketEntityId >= 0 && packetRocketEntityId == currentVehicleEntityId;
    }

    private static void handleUnderTierReleasePacket(ServerPlayer player, int rocketEntityId) {
        if (player == null || !player.isAlive() || player.isRemoved()) return;
        Entity vehicle = player.getVehicle();
        if (vehicle == null || !isRocketEntity(vehicle)) return;
        if (!validateUnderTierReleaseEntity(rocketEntityId, vehicle.getId())) {
            return;
        }
        markUnderTierKeyReleased(player.getUUID(), vehicle.getUUID());
    }

    public static void markUnderTierKeyReleased(@Nullable UUID playerUuid) {
        if (playerUuid == null) return;
        MinecraftServer server = ServerLifecycleHooks.getCurrentServer();
        if (server == null) return;
        ServerPlayer player = server.getPlayerList().getPlayer(playerUuid);
        if (player == null) return;
        Entity vehicle = player.getVehicle();
        if (vehicle == null || !isRocketEntity(vehicle)) return;
        markUnderTierKeyReleased(playerUuid, vehicle.getUUID());
    }

    public static void markUnderTierKeyReleased(@Nullable UUID playerUuid, @Nullable UUID rocketUuid) {
        if (playerUuid == null || rocketUuid == null) return;
        MinecraftServer server = ServerLifecycleHooks.getCurrentServer();
        if (server == null || server.overworld() == null) return;
        ServerLevel overworld = server.overworld();
        AscensionLedgerData ledger = AscensionLedgerData.get(overworld);
        ledger.markUnderTierReleasedForRocket(playerUuid, rocketUuid, overworld.getGameTime());
    }

    // -------------------------------------------------------------------------
    // 3. Per-Tick Plane Crossing, Non-Destructive Detonation & Y>=500 Airburst
    // -------------------------------------------------------------------------
    public static boolean onRocketFlightTick(Entity rocket) {
        if (rocket == null || rocket.isRemoved() || !(rocket.level() instanceof ServerLevel level)) {
            return false;
        }

        UUID rocketUuid = rocket.getUUID();
        Vec3 p1 = rocket.position();
        Vec3 prev = LAST_FOOT_POS.put(rocketUuid, p1);
        Vec3 p0 = prev != null ? prev : new Vec3(rocket.xo, rocket.yo, rocket.zo);

        MinecraftServer server = level.getServer();
        ServerLevel overworld = server.overworld();
        AscensionLedgerData ledger = AscensionLedgerData.get(overworld);
        long nowTick = overworld.getGameTime();

        // P0-R8: Highest-priority interception BEFORE any flight check, terminal skip, or Y>=500 airburst.
        if (level == overworld && tryInterceptPendingSourceRecovery(overworld, ledger, rocket, nowTick)) {
            return true;
        }

        VoyageRecord voyage = resolveBoundIgnitedVoyage(overworld, ledger, rocketUuid);
        if (voyage != null && level == overworld) {
            // P1-6: Per-tick continuous trajectory, identity & shaft-radius verification
            ServerPlayer currentRider = resolveRocketRider(rocket, null);
            double jumpDistSq = p1.distanceToSqr(p0);
            double cx = voyage.originPos.getX() + 0.5;
            double cz = voyage.originPos.getZ() + 0.5;
            double dx = p1.x - cx;
            double dz = p1.z - cz;
            double horizDistSq = dx * dx + dz * dz;
            double planeY = voyage.originPos.getY() + AscensionConstants.FLIGHT_PLANE_OFFSET_Y;

            if (jumpDistSq > MAX_SINGLE_TICK_JUMP_SQ
                || currentRider == null
                || !currentRider.getUUID().equals(voyage.riderUuid)
                || (p1.y < planeY && horizDistSq > AscensionConstants.THROAT_RADIUS_SQ)) {
                abortAndSafelyRecoverInSourceWorld(
                    overworld,
                    ledger,
                    rocket,
                    voyage,
                    nowTick,
                    "§e火箭飞行轨迹或乘员状态异常，已在源世界安全回收火箭与货物，三能与维度之眼已退回基站"
                );
                return true;
            } else {
                PlaneCrossResult cross = AscensionGeometry.evaluatePlaneCrossing(
                    p0.x, p0.y, p0.z,
                    p1.x, p1.y, p1.z,
                    voyage.originPos.getX(), voyage.originPos.getY(), voyage.originPos.getZ()
                );

                if (cross.outcome() == PlaneCrossOutcome.HIT_THROAT) {
                    return handleThroatHit(server, overworld, ledger, rocket, voyage, cross, nowTick);
                }
                if (cross.outcome() == PlaneCrossOutcome.MISSED_THROAT_ABORT) {
                    abortAndSafelyRecoverInSourceWorld(
                        overworld,
                        ledger,
                        rocket,
                        voyage,
                        nowTick,
                        "§e火箭偏离裂隙喉道，已在源世界安全回收火箭与货物，三能与维度之眼已退回基站"
                    );
                    return true;
                }
                // Refresh rocket shield state periodically without resetting closure animation startTick.
                RocketShieldSyncTracker tracker = ROCKET_SHIELD_SYNC_TRACKER.get(rocket.getId());
                if (tracker == null || nowTick < tracker.lastSentTick() || (nowTick - tracker.lastSentTick()) >= 20L) {
                    byte stateCode = voyage.underTierConfirmed
                        ? AscensionNetwork.SHIELD_STATE_UNDERTIER_OVERLOAD
                        : AscensionNetwork.SHIELD_STATE_IGNITED;
                    sendRocketShieldState(overworld, rocket, getRocketTier(rocket), stateCode, nowTick, voyage.originPos, voyage.facing);
                }
            }
        } else if (level == overworld) {
            // Foreign rocket without a bound voyage intersecting an active station throat:
            // non-destructive detonation without ever consuming the station eye.
            StationRecord crossedStation = findCrossedActiveStationThroat(overworld, ledger, p0, p1);
            if (crossedStation != null) {
                BlockPos fallbackOrigin = rocket.blockPosition();
                detonateRocketNonDestructive(
                    level,
                    overworld,
                    ledger,
                    rocket,
                    null,
                    false,
                    fallbackOrigin,
                    "未绑定基站航次，火箭已在裂隙喉道解体，货物已封存待领回"
                );
                LAST_FOOT_POS.remove(rocketUuid);
                clearRocketFuelTrackingCaches(rocketUuid);
                return true;
            }
        }

        // All-dimension unlicensed Y >= 500 airburst before native PlanetsMenu opens.
        boolean hasValidLicense = voyage != null
            && (voyage.state == VoyageState.IGNITED || voyage.state == VoyageState.TRANSFERRING);
        if (!hasValidLicense && AscensionGeometry.shouldAirburstUnlicensed(p0.y, p1.y)) {
            BlockPos safeGround = findSameDimensionSafeGround(level, rocket.blockPosition());
            detonateRocketNonDestructive(
                level,
                overworld,
                ledger,
                rocket,
                null,
                false,
                safeGround,
                "未获维度飞升许可，火箭已在高空解体，货物已封存待领回"
            );
            LAST_FOOT_POS.remove(rocketUuid);
            clearRocketFuelTrackingCaches(rocketUuid);
            return true;
        }

        return false;
    }

    private static boolean handleThroatHit(
        MinecraftServer server,
        ServerLevel overworld,
        AscensionLedgerData ledger,
        Entity rocket,
        VoyageRecord voyage,
        PlaneCrossResult cross,
        long nowTick
    ) {
        UUID rocketUuid = rocket.getUUID();
        StationRecord station = ledger.getStationByUuid(voyage.controllerUuid);
        ServerPlayer rider = resolveRocketRider(rocket, null);

        if (station == null || station.destroyed || voyage.frozenForAudit
            || !AscensionStationService.revalidateStationIntegrity(overworld, station)) {
            abortAndSafelyRecoverInSourceWorld(
                overworld,
                ledger,
                rocket,
                voyage,
                nowTick,
                "§c基站结构失效，已在源世界安全回收火箭与货物，三能与维度之眼已退回基站"
            );
            return true;
        }

        if (rider == null || !rider.getUUID().equals(voyage.riderUuid)) {
            // P0-1: Route occupant mismatch through safe recovery so rocket & cargo strictly belong to voyage.riderUuid.
            abortAndSafelyRecoverInSourceWorld(
                overworld,
                ledger,
                rocket,
                voyage,
                nowTick,
                "§c乘员与预约航次不符，航次已中止，火箭与货物已按原预约人归属回收"
            );
            return true;
        }

        int minTier = resolveMinTierForDimension(voyage.targetDimension);
        int actualTier = getRocketTier(rocket);

        // 11.3 R7: Confirmed under-tier breach -> shatter shield, consume eye/energy (keep rift open),
        // destroy rocket & fuel (preserving 10-slot cargo as departure wreckage), and deal breach lethal damage.
        if (voyage.underTierConfirmed || actualTier < minTier) {
            executeUnderTierBreachDetonation(server, overworld, ledger, station, rocket, voyage, rider, actualTier, nowTick);
            return true;
        }

        ServerLevel targetLevel = resolveServerLevel(server, voyage.targetDimension);
        if (targetLevel == null) {
            abortAndSafelyRecoverInSourceWorld(
                overworld,
                ledger,
                rocket,
                voyage,
                nowTick,
                "§c目标维度不可用，已在源世界安全回收火箭与货物，三能与维度之眼已退回基站"
            );
            return true;
        }

        // a. Read-only seal of 10-slot cargo, real fuel fluid ID, and anti-rebound remaining fuel (never calling getDropStack).
        RocketCargoSnapshot latestCargo = snapshotRocketReadOnly(overworld, rocket);
        RocketFuelInfo sealedFuel = reconcilePostBurnFuel(voyage, rocketUuid, latestCargo.fuelFluidId(), latestCargo.remainingFuelMb());
        voyage.sealedInventoryTag = latestCargo.inventoryTag();
        voyage.sealedFuelMb = sealedFuel.amountMb();
        voyage.sealedFuelFluidId = sealedFuel.fluidId();

        // b. Re-verify destination platform / build clearance / surface safety BEFORE committing any eye, materials, or rocket discard.
        OrbitSpec orbit = AscensionConstants.findOrbitByDimension(voyage.targetDimension);
        BlockPos landingPos = voyage.landingPos;
        if (orbit != null) {
            if (voyage.isStationBuild) {
                String missingMat = checkStationMaterialsAvailable(orbit.stationMaterials(), rider, latestCargo.copies());
                if (missingMat != null) {
                    abortAndSafelyRecoverInSourceWorld(
                        overworld,
                        ledger,
                        rocket,
                        voyage,
                        nowTick,
                        "§c建站材料不足，缺少 " + missingMat + "，火箭与货物已在源世界安全回收"
                    );
                    return true;
                }
                BlockPos preferred = landingPos != null
                    ? landingPos
                    : new BlockPos(voyage.originPos.getX(), ORBIT_PLATFORM_Y, voyage.originPos.getZ());
                landingPos = findNonDestructiveOrbitBuildPos(targetLevel, preferred, rider);
                if (landingPos == null || !targetLevel.mayInteract(rider, landingPos)) {
                    abortAndSafelyRecoverInSourceWorld(
                        overworld,
                        ledger,
                        rocket,
                        voyage,
                        nowTick,
                        "§c目标轨道空间不足，火箭与货物已在源世界安全回收，维度之眼已退回基站"
                    );
                    return true;
                }
            } else {
                BlockPos verifiedOrbit = null;
                if (landingPos != null && isSafeOrbitStandSpot(targetLevel, landingPos, rider)) {
                    verifiedOrbit = landingPos;
                } else {
                    verifiedOrbit = findExistingOrbitalStation(targetLevel, landingPos != null ? landingPos : voyage.originPos, rider);
                }
                if (verifiedOrbit == null) {
                    abortAndSafelyRecoverInSourceWorld(
                        overworld,
                        ledger,
                        rocket,
                        voyage,
                        nowTick,
                        "§c目标轨道空间站平台已失效，火箭与货物已在源世界安全回收，维度之眼与三能已退回基站"
                    );
                    return true;
                }
                landingPos = verifiedOrbit;
            }
        } else {
            if (landingPos == null || !isSafeLandingSpot(targetLevel, landingPos, voyage.targetDimension, rider)) {
                landingPos = presearchSafeLandingPos(targetLevel, voyage.targetDimension, voyage.originPos, rider);
            }
            if (landingPos == null || !targetLevel.getWorldBorder().isWithinBounds(landingPos)
                || !isSafeLandingSpot(targetLevel, landingPos, voyage.targetDimension, rider)) {
                abortAndSafelyRecoverInSourceWorld(
                    overworld,
                    ledger,
                    rocket,
                    voyage,
                    nowTick,
                    "§c目标落区不安全或受阻，火箭与货物已在源世界安全回收，维度之眼已退回基站"
                );
                return true;
            }
            ensureEndOrNetherPadReady(targetLevel, landingPos, voyage.targetDimension, rider);
        }

        // c. Reversible orbital station material deduction & platform placement (rolled back if teleport fails).
        List<ItemStack> consumedStationMats = new ArrayList<>();
        List<BlockPos> placedPlatformBlocks = new ArrayList<>();
        boolean builtStationThisAttempt = false;
        if (voyage.isStationBuild && orbit != null && ledger.markStationBuildCommittedOnce(voyage.voyageId)) {
            consumedStationMats = consumeStationMaterialsCapturing(overworld, rocket, rider, orbit.stationMaterials());
            placedPlatformBlocks = buildOrbitalStationPlatformCapturing(targetLevel, landingPos, rider);
            builtStationThisAttempt = true;
            if (!isSafeOrbitStandSpot(targetLevel, landingPos, rider)) {
                rollbackOrbitalStationBuild(targetLevel, placedPlatformBlocks, rider, consumedStationMats, voyage, ledger);
                abortAndSafelyRecoverInSourceWorld(
                    overworld,
                    ledger,
                    rocket,
                    voyage,
                    nowTick,
                    "§c轨道平台铺设未通过安全校验，建站材料与火箭货物已完整退回"
                );
                return true;
            }
            RocketCargoSnapshot postBuildCargo = snapshotRocketReadOnly(overworld, rocket);
            RocketFuelInfo postBuildFuel = reconcilePostBurnFuel(voyage, rocketUuid, postBuildCargo.fuelFluidId(), postBuildCargo.remainingFuelMb());
            voyage.sealedInventoryTag = postBuildCargo.inventoryTag();
            voyage.sealedFuelMb = postBuildFuel.amountMb();
            voyage.sealedFuelFluidId = postBuildFuel.fluidId();
        }

        // Transition IGNITED -> TRANSFERRING BEFORE teleport (cargo owned by VoyageRecord; eye/energy committed AFTER verified arrival).
        voyage.landingPos = landingPos.immutable();
        ledger.transitionVoyage(voyage.voyageId, VoyageState.TRANSFERRING);
        ledger.setDirty();

        // Issue one-time exact cross-dimension transfer ticket and teleport rider, then VERIFY arrival.
        rider.stopRiding();
        authorizeOneTimeTransfer(rider.getUUID(), voyage.targetDimension);
        teleportPlayerSafely(
            targetLevel,
            rider,
            landingPos.getX() + 0.5,
            landingPos.getY() + 1.0,
            landingPos.getZ() + 0.5
        );

        // d. Explicit post-teleport dimension verification: if transfer failed, roll back station build and recover safely in origin world.
        if (rider.level() != targetLevel) {
            ONE_TIME_TICKETS.remove(rider.getUUID());
            if (builtStationThisAttempt) {
                rollbackOrbitalStationBuild(targetLevel, placedPlatformBlocks, rider, consumedStationMats, voyage, ledger);
            }
            abortAndSafelyRecoverInSourceWorld(
                overworld,
                ledger,
                rocket,
                voyage,
                nowTick,
                "§c跨维转场未能完成，火箭、货物与建站材料已退回，三能与维度之眼已退回基站"
            );
            return true;
        }

        // e. Arrival confirmed: emit PASSING_NORMAL visual flash, then clear & discard origin rocket.
        sendRocketShieldState(
            overworld,
            rocket,
            actualTier,
            AscensionNetwork.SHIELD_STATE_PASSING_NORMAL,
            nowTick,
            voyage.originPos,
            voyage.facing
        );
        clearRocketInventory(rocket);
        rocket.ejectPassengers();
        rocket.discard();
        ACTIVE_VOYAGE_BY_ROCKET.remove(rocketUuid);
        LAST_FOOT_POS.remove(rocketUuid);
        clearRocketFuelTrackingCaches(rocketUuid);

        // Spawn recovery pod marker and verify addFreshEntity succeeded; fallback-park cargo on failure so zero items are lost.
        boolean podSpawned = spawnRecoveryPodMarker(targetLevel, landingPos, rider.getUUID(), voyage.voyageId);
        if (!podSpawned) {
            podSpawned = spawnRecoveryPodMarker(targetLevel, landingPos.above(), rider.getUUID(), voyage.voyageId);
        }
        if (!podSpawned && ledger.markCargoHandedOverOnce(voyage.voyageId)) {
            ledger.parkStrandedCargo(new StrandedCargoRecord(
                voyage.voyageId,
                rider.getUUID(),
                voyage.targetDimension,
                landingPos,
                rocketItemIdForTier(voyage.rocketTier),
                voyage.rocketTier,
                voyage.sealedFuelMb,
                voyage.sealedFuelFluidId,
                voyage.sealedInventoryTag.copy()
            ));
        }

        // Commit eye & reserved 3-energy ONLY after verified arrival via single atomic station entry.
        AscensionStationService.onVoyageSettledOrAborted(
            overworld,
            station.controllerPos,
            voyage.voyageId,
            true,
            EyeCommitReason.TRANSFER_COMMITTED,
            nowTick
        );

        // Grant 200-tick post-landing protection.
        grantLandingProtection(rider, voyage.targetDimension, nowTick);

        // Record verified surface visit strictly for surface destinations (never orbits).
        if (!voyage.isOrbit) {
            ledger.recordSurfaceVisit(rider.getUUID(), voyage.teamUuid, voyage.targetDimension);
            syncFtbQuestsProgress(rider, voyage.teamUuid, voyage.targetDimension, false);
        }

        // Grant single-use bound ReturnRight and settle voyage into LANDED.
        BlockPos returnSafePos = resolveDepartureSafePos(overworld, voyage);
        ledger.grantReturnRight(new ReturnRight(
            rider.getUUID(),
            voyage.voyageId,
            voyage.targetDimension,
            landingPos,
            voyage.originDimension,
            returnSafePos,
            station.controllerPos
        ));

        ledger.transitionVoyage(voyage.voyageId, VoyageState.LANDED);
        releasePreloadTicket(server, voyage.voyageId);

        rider.sendSystemMessage(Component.literal(
            "§a已抵达 " + formatDimensionName(voyage.targetDimension)
                + "，右键回收舱可返航，遇险可执行 /cmnh return"
        ));
        return true;
    }

    /**
     * 11.3 R7 live confirmed under-tier breach handler:
     * preserves 10-slot cargo as departure wreckage (destroying rocket body & fuel), consumes eye +
     * 3-energy while keeping intact supplied rift open, emits SHIELD_STATE_SHATTERED visual burst
     * without terrain or AoE damage, and applies {@code cmnh:dimensional_rift_breach} lethal damage
     * once while suppressing same-tick bare-contact double-hit.
     */
    private static void executeUnderTierBreachDetonation(
        MinecraftServer server,
        ServerLevel overworld,
        AscensionLedgerData ledger,
        StationRecord station,
        Entity rocket,
        VoyageRecord voyage,
        ServerPlayer rider,
        int actualTier,
        long nowTick
    ) {
        UUID rocketUuid = rocket.getUUID();
        Vec3 burstPos = rocket.position();

        // 1. Capture latest 10-slot cargo read-only and clear rocket before discard.
        RocketCargoSnapshot latestCargo = snapshotRocketReadOnly(overworld, rocket);
        voyage.sealedInventoryTag = latestCargo.inventoryTag();
        clearRocketInventory(rocket);

        // 2. Atomic idempotent ledger & station settlement (rocketClaimed=true, 10-slot cargo claim, eye/energy commit).
        if (!settleConfirmedUnderTierBreachLedger(ledger, station, voyage, nowTick)) {
            return;
        }

        // 3. Push immediate rift sync & shield shatter burst to nearby clients (pure visual, zero terrain/AoE damage).
        AscensionNetwork.sendRiftSync(
            overworld,
            AscensionStationService.buildRiftSyncPayload(station, voyage.facing, voyage.stage),
            AscensionStationService.RIFT_SYNC_RANGE
        );
        sendRocketShieldState(
            overworld,
            rocket,
            actualTier,
            AscensionNetwork.SHIELD_STATE_SHATTERED,
            nowTick,
            voyage.originPos,
            voyage.facing
        );
        spawnNonDestructiveBlastEffects(overworld, burstPos, AscensionConstants.VISUAL_BLAST_POWER);

        // 4. Dismount rider and permanently discard rocket & fuel.
        if (rider != null && rider.getVehicle() == rocket) {
            rider.stopRiding();
        }
        rocket.ejectPassengers();
        rocket.discard();
        clearRocketFuelTrackingCaches(rocketUuid);
        ACTIVE_VOYAGE_BY_ROCKET.remove(rocketUuid);
        LAST_FOOT_POS.remove(rocketUuid);
        releasePreloadTicket(server, voyage.voyageId);

        // 5. Inflict cmnh:dimensional_rift_breach lethal damage once without destroying rider inventory,
        //    and suppress same-tick cmnh:dimensional_rift bare-contact damage.
        if (rider != null && rider.isAlive()) {
            BREACH_DAMAGED_TICK_BY_PLAYER.put(rider.getUUID(), nowTick);
            float breachDmg = Math.max(10000.0f, rider.getMaxHealth() * 100.0f);
            rider.hurt(createRiftBreachDamageSource(overworld), breachDmg);
        }
    }

    private static void detonateRocketNonDestructive(
        ServerLevel rocketLevel,
        ServerLevel overworld,
        AscensionLedgerData ledger,
        Entity rocket,
        @Nullable VoyageRecord voyage,
        boolean consumeStationEye,
        BlockPos wreckageOriginPos,
        String riderMessage
    ) {
        Vec3 pos = rocket.position();
        ServerPlayer rider = resolveRocketRider(rocket, null);
        UUID ownerUuid = voyage != null
            ? resolveRecoveryCargoRecipient(voyage.riderUuid, rider != null ? rider.getUUID() : null)
            : (rider != null ? rider.getUUID() : null);

        // 1. Visual smoke/flame/explosion particles and sound only: breakBlocks=false, damageEntities=false.
        spawnNonDestructiveBlastEffects(rocketLevel, pos, AscensionConstants.VISUAL_BLAST_POWER);

        // 2. Read-only copy of 10-slot cargo into departure WreckageClaim, then clear rocket cargo before discard.
        RocketCargoSnapshot cargo = snapshotRocketReadOnly(rocketLevel, rocket);
        clearRocketInventory(rocket);

        String claimKey = voyage != null
            ? voyage.voyageId
            : "airburst_" + rocket.getUUID().toString().substring(0, 12) + "_" + rocketLevel.getGameTime();
        if (ownerUuid != null && hasAnySerializedItem(cargo.inventoryTag())) {
            boolean canHandover = voyage == null || ledger.markCargoHandedOverOnce(voyage.voyageId);
            if (canHandover) {
                ledger.recordWreckageClaim(new WreckageClaim(
                    claimKey,
                    ownerUuid,
                    getDimId(rocketLevel),
                    wreckageOriginPos,
                    cargo.inventoryTag(),
                    cargo.fuelFluidId(),
                    cargo.remainingFuelMb()
                ));
            }
        }

        // 3. Dismount and destroy rocket entity (rocket body and remaining fuel are lost).
        if (rider != null) {
            rider.stopRiding();
        }
        rocket.ejectPassengers();
        rocket.discard();
        sendRocketShieldOff(rocketLevel, rocket, voyage != null ? voyage.originPos : wreckageOriginPos, voyage != null ? voyage.facing : null);
        clearRocketFuelTrackingCaches(rocket.getUUID());

        // 4. Eye settlement and station lock release for bound voyages via single atomic station entry.
        long nowTick = overworld.getGameTime();
        if (voyage != null) {
            ledger.transitionVoyage(voyage.voyageId, VoyageState.DESTROYED);
            StationRecord st = ledger.getStationByUuid(voyage.controllerUuid);
            if (st != null) {
                AscensionStationService.onVoyageSettledOrAborted(
                    overworld,
                    st.controllerPos,
                    voyage.voyageId,
                    consumeStationEye,
                    consumeStationEye ? EyeCommitReason.CONFIRMED_UNDER_TIER_BURST : null,
                    nowTick
                );
            } else if (consumeStationEye) {
                ledger.commitEyeConsumption(voyage.voyageId, EyeCommitReason.CONFIRMED_UNDER_TIER_BURST);
            } else {
                ledger.refundEyeOnAbort(voyage.voyageId, ownerUuid);
            }
        }

        // 5. Return rider safely to ground in the same dimension with zero fallDistance.
        if (rider != null && rider.isAlive()) {
            safeReturnPlayerToGround(rocketLevel, rider, wreckageOriginPos);
            rider.sendSystemMessage(Component.literal("§c" + riderMessage));
        }
    }

    private static void spawnNonDestructiveBlastEffects(ServerLevel level, Vec3 pos, float visualBlastPower) {
        int smokeCount = Math.max(24, Math.round(visualBlastPower * 12.0f));
        int flameCount = Math.max(16, Math.round(visualBlastPower * 8.0f));
        level.sendParticles(ParticleTypes.EXPLOSION_EMITTER, pos.x, pos.y + 1.0, pos.z, 2, 0.4, 0.4, 0.4, 0.0);
        level.sendParticles(ParticleTypes.EXPLOSION, pos.x, pos.y + 1.0, pos.z, 12, 1.4, 1.4, 1.4, 0.05);
        level.sendParticles(ParticleTypes.LARGE_SMOKE, pos.x, pos.y + 1.0, pos.z, smokeCount, 1.8, 1.8, 1.8, 0.08);
        level.sendParticles(ParticleTypes.FLAME, pos.x, pos.y + 1.0, pos.z, flameCount, 1.5, 1.5, 1.5, 0.12);

        SoundEvent explodeSound = BuiltInRegistries.SOUND_EVENT.get(ResourceLocation.withDefaultNamespace("entity.generic.explode"));
        if (explodeSound != null) {
            level.playSound(null, pos.x, pos.y, pos.z, explodeSound, SoundSource.BLOCKS, visualBlastPower * 0.6f, 0.9f);
        }
    }

    // -------------------------------------------------------------------------
    // 4. Orbit Void Rescue, Normal Return, III-B Emergency Return & NASA Cert
    // -------------------------------------------------------------------------
    /**
     * P0-2 pure atomic return commit helper: executes {@code onArrivedCommit} ONLY when
     * {@code teleportSucceeded} is true; otherwise executes {@code onFailedRollback}.
     */
    public static boolean commitReturnOnlyIfArrived(
        boolean teleportSucceeded,
        Runnable onArrivedCommit,
        Runnable onFailedRollback
    ) {
        if (teleportSucceeded) {
            if (onArrivedCommit != null) onArrivedCommit.run();
            return true;
        }
        if (onFailedRollback != null) onFailedRollback.run();
        return false;
    }

    public static boolean rescueOrbitVoidFall(ServerPlayer player) {
        if (player == null || !player.isAlive() || player.isRemoved()) return false;
        ServerLevel level = player.serverLevel();
        String currentDim = getDimId(level);
        if (AscensionConstants.findOrbitByDimension(currentDim) == null) {
            return false;
        }

        MinecraftServer server = level.getServer();
        ServerLevel overworld = server.overworld();
        long nowTick = overworld.getGameTime();
        AscensionLedgerData ledger = AscensionLedgerData.get(overworld);

        // Priority 1: Rescue onto an existing safe platform in the same orbit dimension.
        ReturnRight right = ledger.getReturnRight(player.getUUID());
        BlockPos stationPos = null;
        if (right != null && currentDim.equals(right.landingDimension)) {
            if (isSafeOrbitStandSpot(level, right.landingPos)) {
                stationPos = right.landingPos;
            } else {
                stationPos = findExistingOrbitalStation(level, right.landingPos);
            }
        }
        if (stationPos == null) {
            stationPos = findExistingOrbitalStation(level, player.blockPosition());
        }
        if (stationPos != null) {
            player.stopRiding();
            teleportPlayerSafely(
                level,
                player,
                stationPos.getX() + 0.5,
                stationPos.getY() + 1.0,
                stationPos.getZ() + 0.5
            );
            grantLandingProtection(player, currentDim, nowTick);
            player.sendSystemMessage(Component.literal("§e已将你拉回轨道空间站安全平台"));
            return true;
        }

        // Priority 2: Return to Overworld; verify arrival before settling ReturnRight/cargo.
        if (right != null && currentDim.equals(right.landingDimension)) {
            if (ledger.acquireReturnLock(player.getUUID(), false)) {
                return completeNormalReturnTransfer(server, overworld, ledger, player, right, nowTick);
            }
            return false;
        }

        player.stopRiding();
        BlockPos safeSpawn = findSafeReturnSpotEnsureSafe(overworld, overworld.getSharedSpawnPos(), player);
        if (!canProceedWithReturnTeleport(safeSpawn)) {
            player.sendSystemMessage(Component.literal("§c主世界暂未找到安全落点，请联系管理员安全救援"));
            return false;
        }
        authorizeOneTimeTransfer(player.getUUID(), AscensionConstants.OVERWORLD_DIMENSION);
        teleportPlayerSafely(overworld, player, safeSpawn.getX() + 0.5, safeSpawn.getY() + 1.0, safeSpawn.getZ() + 0.5);
        return commitReturnOnlyIfArrived(
            player.level() == overworld,
            () -> {
                grantLandingProtection(player, AscensionConstants.OVERWORLD_DIMENSION, nowTick);
                player.sendSystemMessage(Component.literal("§e轨道无可用落脚点，已紧急送回主世界"));
            },
            () -> ONE_TIME_TICKETS.remove(player.getUUID())
        );
    }

    public static int executeEmergencyReturn(ServerPlayer player) {
        if (player == null || !player.isAlive() || player.isRemoved()) return 0;
        if (player.isPassenger() || player.isVehicle()) {
            player.sendSystemMessage(Component.literal("§c请先离开载具后再执行 /cmnh return"));
            return 0;
        }

        MinecraftServer server = player.getServer();
        if (server == null) return 0;
        ServerLevel overworld = server.overworld();
        long nowTick = overworld.getGameTime();
        AscensionLedgerData ledger = AscensionLedgerData.get(overworld);

        ReturnRight right = ledger.getReturnRight(player.getUUID());
        if (right == null) {
            player.sendSystemMessage(Component.literal("§c当前没有可用的维度返程资格"));
            return 0;
        }

        String currentDim = getDimId(player.serverLevel());
        if (!currentDim.equals(right.landingDimension)) {
            player.sendSystemMessage(Component.literal("§c仅可在当前落地维度执行紧急回程"));
            return 0;
        }

        if (!ledger.acquireReturnLock(player.getUUID(), true)) {
            player.sendSystemMessage(Component.literal("§c返程程序已在进行中，请勿重复触发"));
            return 0;
        }

        ACTIVE_RETURN_CHANNELS.remove(player.getUUID());
        VoyageRecord voyage = ledger.getVoyage(right.voyageId);

        ServerLevel returnLevel = resolveServerLevel(server, right.returnDimension);
        if (returnLevel == null) {
            returnLevel = overworld;
        }
        final ServerLevel destLevel = returnLevel;
        final String destDim = getDimId(destLevel);
        BlockPos safeReturnPos = findSafeReturnSpotEnsureSafe(destLevel, right.returnPos, player);
        if (!canProceedWithReturnTeleport(safeReturnPos)) {
            ledger.releaseReturnLock(player.getUUID());
            if (voyage != null && voyage.state == VoyageState.RECOVERING) {
                ledger.transitionVoyage(voyage.voyageId, VoyageState.LANDED);
            }
            player.sendSystemMessage(Component.literal("§c主世界落点均不安全或受保护限制，已安全取消紧急回程并保留返程资格，请稍后重试或联系管理员救援"));
            return 0;
        }

        // P0-2: Authorize & teleport FIRST; only park cargo & consume ReturnRight AFTER confirming arrival in Overworld!
        authorizeOneTimeTransfer(player.getUUID(), destDim);
        teleportPlayerSafely(
            destLevel,
            player,
            safeReturnPos.getX() + 0.5,
            safeReturnPos.getY() + 1.0,
            safeReturnPos.getZ() + 0.5
        );

        boolean committed = commitReturnOnlyIfArrived(
            player.level() == destLevel,
            () -> {
                grantLandingProtection(player, destDim, nowTick);
                parkVoyageCargoAsStrandedOnce(ledger, right, voyage, player.getUUID());
                ledger.consumeReturnRight(player.getUUID());
                if (voyage != null && !voyage.state.isTerminal()) {
                    ledger.transitionVoyage(voyage.voyageId, VoyageState.SETTLED);
                }
                player.sendSystemMessage(Component.literal(
                    "§e已紧急撤回主世界安全地面，未取回的火箭与舱货留在 "
                        + formatDimensionName(right.landingDimension)
                        + " 坐标 " + right.landingPos.getX() + " " + right.landingPos.getY() + " " + right.landingPos.getZ()
                ));
            },
            () -> {
                ONE_TIME_TICKETS.remove(player.getUUID());
                ledger.releaseReturnLock(player.getUUID());
                if (voyage != null && voyage.state == VoyageState.RECOVERING) {
                    ledger.transitionVoyage(voyage.voyageId, VoyageState.LANDED);
                }
                player.sendSystemMessage(Component.literal("§c紧急回程传送未能完成，返程资格与舱货已完整保留，请稍后重试"));
            }
        );
        return committed ? 1 : 0;
    }

    public static int printAdminStatus(CommandSourceStack src, @Nullable ServerPlayer target) {
        MinecraftServer server = src.getServer();
        ServerLevel overworld = server.overworld();
        AscensionLedgerData ledger = AscensionLedgerData.get(overworld);
        List<BlockPos> stations = AscensionStationService.getActiveStationPositions();

        ServerPlayer subject = target != null ? target : src.getPlayer();
        if (subject == null) {
            src.sendSuccess(
                () -> Component.literal("§b[维度飞升] 活跃基站数: " + stations.size() + "，飞行中绑定航次: " + ACTIVE_VOYAGE_BY_ROCKET.size()),
                false
            );
            return 1;
        }

        UUID uuid = subject.getUUID();
        UUID teamUuid = AscensionStationService.resolvePlayerTeamUuid(subject);
        Set<String> visits = ledger.getEffectiveSurfaceVisits(uuid, teamUuid);
        boolean nasaCert = ledger.hasNasaT1Certification(uuid, teamUuid);
        ReturnRight right = ledger.getReturnRight(uuid);
        List<WreckageClaim> wreckages = ledger.getUnclaimedWreckageForPlayer(uuid);
        List<PendingEyeClaim> pendingEyes = ledger.getUnclaimedPendingEyes(uuid);
        List<StrandedCargoRecord> stranded = ledger.getUnclaimedStrandedCargos(uuid);
        boolean channeling = ACTIVE_RETURN_CHANNELS.containsKey(uuid);
        boolean protectedNow = POST_LAND_PROTECTIONS.containsKey(uuid);

        StringBuilder sb = new StringBuilder();
        sb.append("§b[维度飞升状态] 玩家: ").append(subject.getName().getString());
        sb.append("\n§7活跃基站: ").append(stations.size())
            .append(" | NASA T1 认证: ").append(nasaCert ? "已认证" : "未认证")
            .append(" | 已实访地表: ").append(visits.isEmpty() ? "无" : String.join(", ", visits));
        if (right != null) {
            sb.append("\n§a返程资格: 有效，落区 ")
                .append(formatDimensionName(right.landingDimension))
                .append(" ")
                .append(right.landingPos.getX()).append(" ")
                .append(right.landingPos.getY()).append(" ")
                .append(right.landingPos.getZ())
                .append(right.lockedInProgress ? " [执行中]" : "");
        } else {
            sb.append("\n§7返程资格: 无");
        }
        sb.append("\n§7待领残骸: ").append(wreckages.size())
            .append(" | 待退维度之眼: ").append(pendingEyes.size())
            .append(" | 异星滞留货舱: ").append(stranded.size())
            .append(" | 返航引导: ").append(channeling ? "进行中" : "无")
            .append(" | 落地保护: ").append(protectedNow ? "激活" : "无");

        String report = sb.toString();
        src.sendSuccess(() -> Component.literal(report), false);
        return 1;
    }

    private static void parkVoyageCargoAsStrandedOnce(
        AscensionLedgerData ledger,
        ReturnRight right,
        @Nullable VoyageRecord voyage,
        UUID ownerUuid
    ) {
        if (ledger.hasClaimForVoyage(right.voyageId)) {
            return;
        }
        if (voyage != null && !voyage.hasUnclaimedCargoOrRocket()) {
            return;
        }
        int tier = voyage != null ? voyage.rocketTier : 1;
        long fuelMb = voyage != null ? voyage.sealedFuelMb : 0L;
        String fuelFluidId = voyage != null ? voyage.sealedFuelFluidId : AscensionLedgerData.DEFAULT_FUEL_FLUID_ID;
        CompoundTag cargoTag = voyage != null ? voyage.sealedInventoryTag.copy() : new CompoundTag();
        boolean alreadyClaimedRocket = voyage != null && voyage.rocketClaimed;
        String rocketItemId = alreadyClaimedRocket ? "" : rocketItemIdForTier(tier);

        if (voyage == null || (!voyage.cargoHandedOver && ledger.markCargoHandedOverOnce(voyage.voyageId))) {
            StrandedCargoRecord rec = new StrandedCargoRecord(
                right.voyageId,
                ownerUuid,
                right.landingDimension,
                right.landingPos,
                rocketItemId,
                tier,
                fuelMb,
                fuelFluidId,
                cargoTag
            );
            rec.rocketClaimed = alreadyClaimedRocket;
            ledger.parkStrandedCargo(rec);
        }
    }

    public static void onNasaWorkbenchCraftedT1(ServerLevel level, BlockPos pos, @Nullable ServerPlayer operator) {
        if (level == null || pos == null) return;
        ServerLevel overworld = level.getServer().overworld();
        if (overworld == null) return;
        AscensionLedgerData ledger = AscensionLedgerData.get(overworld);
        String dimId = getDimId(level);

        if (operator != null) {
            UUID teamUuid = AscensionStationService.resolvePlayerTeamUuid(operator);
            ledger.registerNasaWorkbenchOwnerIfAbsent(dimId, pos.asLong(), teamUuid != null ? teamUuid : operator.getUUID());
            boolean newlyGranted = ledger.recordNasaT1Craft(operator.getUUID(), teamUuid);
            ledger.recordFirstIgnitionPart(operator.getUUID(), teamUuid, AscensionLedgerData.FIRST_IGNITION_PART_ROCKET);
            syncFtbQuestsProgress(operator, teamUuid, "cmnh:nasa_t1_cert", true);
            syncFtbTaskOnlyByHexId(teamUuid != null ? teamUuid : operator.getUUID(), TASK_ID_FIRST_IGNITION_ROCKET);
            if (newlyGranted) {
                operator.sendSystemMessage(Component.literal("§a已完成一级火箭定型认证"));
            }
            return;
        }

        // Automated output (operator == null): strictly grant ONLY to registered device owner/team for (dimId, pos), NEVER bystanders.
        UUID registeredOwner = ledger.getNasaWorkbenchOwner(dimId, pos.asLong());
        if (registeredOwner != null) {
            ledger.recordNasaT1Craft(registeredOwner, registeredOwner);
            ledger.recordFirstIgnitionPart(registeredOwner, registeredOwner, AscensionLedgerData.FIRST_IGNITION_PART_ROCKET);
            syncFtbQuestsProgressByUuid(registeredOwner, "cmnh:nasa_t1_cert", true);
            syncFtbTaskOnlyByHexId(registeredOwner, TASK_ID_FIRST_IGNITION_ROCKET);
            return;
        }

        CurvyMagicMod.LOGGER.warn(
            "NASA Workbench at {}@{} crafted T1 rocket automatically without a registered owner; certification skipped.",
            dimId, pos
        );
        ServerPlayer nearby = findNearestPlayer(level, pos, 16.0);
        if (nearby != null) {
            nearby.sendSystemMessage(Component.literal("§e该 NASA 工作台尚未登记归属，请重新放置或由本人打开界面合成以完成一级火箭定型认证"));
        }
    }

    // -------------------------------------------------------------------------
    // One-Time Cross-Dimension Transfer Ticket API (for Stage 4A DimensionGateGuard)
    // -------------------------------------------------------------------------
    public static void authorizeOneTimeTransfer(@Nullable UUID entityUuid, @Nullable String targetDimId) {
        if (entityUuid == null || targetDimId == null || targetDimId.isEmpty()) return;
        ONE_TIME_TICKETS.put(entityUuid, new TransferTicket(targetDimId, System.currentTimeMillis() + TRANSFER_TICKET_TTL_MS));
    }

    public static boolean hasAuthorizedTransferTicket(@Nullable UUID entityUuid, @Nullable String targetDimId) {
        if (entityUuid == null || targetDimId == null || targetDimId.isEmpty()) return false;
        TransferTicket ticket = ONE_TIME_TICKETS.get(entityUuid);
        if (ticket == null) return false;
        if (System.currentTimeMillis() > ticket.expireAtMs()) {
            ONE_TIME_TICKETS.remove(entityUuid, ticket);
            return false;
        }
        return ticket.targetDimId().equals(targetDimId);
    }

    public static boolean consumeAuthorizedTransferTicket(@Nullable UUID entityUuid, @Nullable String targetDimId) {
        if (entityUuid == null || targetDimId == null || targetDimId.isEmpty()) return false;
        TransferTicket ticket = ONE_TIME_TICKETS.get(entityUuid);
        if (ticket == null) return false;
        if (System.currentTimeMillis() > ticket.expireAtMs()) {
            ONE_TIME_TICKETS.remove(entityUuid, ticket);
            return false;
        }
        if (!ticket.targetDimId().equals(targetDimId)) {
            return false;
        }
        return ONE_TIME_TICKETS.remove(entityUuid, ticket);
    }

    // -------------------------------------------------------------------------
    // Normal Return Channeling & Stranded Cargo Claiming
    // -------------------------------------------------------------------------
    private static boolean startNormalReturnChannel(
        ServerPlayer player,
        ServerLevel currentLevel,
        ServerLevel overworld,
        AscensionLedgerData ledger
    ) {
        ReturnRight right = ledger.getReturnRight(player.getUUID());
        if (right == null) {
            return false;
        }
        String currentDim = getDimId(currentLevel);
        if (!currentDim.equals(right.landingDimension)) {
            return false;
        }
        if (player.isPassenger() || player.isVehicle()) {
            player.sendSystemMessage(Component.literal("§c请先离开载具再启动返航"));
            return true;
        }

        long nowTick = overworld.getGameTime();
        if (!ledger.acquireReturnLock(player.getUUID(), false)) {
            player.sendSystemMessage(Component.literal("§e返航引导正在进行中"));
            return true;
        }

        VoyageRecord voyage = ledger.getVoyage(right.voyageId);
        if (voyage != null && voyage.state == VoyageState.LANDED) {
            ledger.transitionVoyage(voyage.voyageId, VoyageState.RECOVERING);
        }

        if (isPlayerEndangered(player, currentLevel)) {
            completeNormalReturnTransfer(currentLevel.getServer(), overworld, ledger, player, right, nowTick);
            return true;
        }

        ReturnChannelState ch = new ReturnChannelState(
            player.getUUID(),
            right.voyageId,
            right.landingDimension,
            right.landingPos,
            right.returnDimension,
            right.returnPos,
            nowTick,
            nowTick + AscensionConstants.RETURN_CHANNEL_TICKS
        );
        ACTIVE_RETURN_CHANNELS.put(player.getUUID(), ch);
        player.sendSystemMessage(Component.literal("§b回收舱已启动返航引导，5 秒后返回主世界"));
        return true;
    }

    private static void tickNormalReturnChannels(
        MinecraftServer server,
        ServerLevel overworld,
        AscensionLedgerData ledger,
        long nowTick
    ) {
        if (ACTIVE_RETURN_CHANNELS.isEmpty()) return;
        Iterator<Map.Entry<UUID, ReturnChannelState>> it = ACTIVE_RETURN_CHANNELS.entrySet().iterator();
        while (it.hasNext()) {
            Map.Entry<UUID, ReturnChannelState> entry = it.next();
            UUID uuid = entry.getKey();
            ReturnChannelState ch = entry.getValue();
            ServerPlayer player = server.getPlayerList().getPlayer(uuid);

            if (player == null || !player.isAlive() || player.isRemoved()) {
                it.remove();
                ledger.releaseReturnLock(uuid);
                continue;
            }

            ServerLevel level = player.serverLevel();
            String currentDim = getDimId(level);
            if (!currentDim.equals(ch.landingDimension)) {
                it.remove();
                ledger.releaseReturnLock(uuid);
                continue;
            }

            if (isPlayerEndangered(player, level) || nowTick >= ch.completeTick) {
                it.remove();
                ReturnRight right = ledger.getReturnRight(uuid);
                if (right != null) {
                    completeNormalReturnTransfer(server, overworld, ledger, player, right, nowTick);
                } else {
                    ledger.releaseReturnLock(uuid);
                }
            } else if ((nowTick - ch.startTick) % 10L == 0L) {
                level.sendParticles(
                    ParticleTypes.PORTAL,
                    player.getX(),
                    player.getY() + 1.0,
                    player.getZ(),
                    14,
                    0.4,
                    0.8,
                    0.4,
                    0.1
                );
                long remainSec = Math.max(1L, (ch.completeTick - nowTick + 19L) / 20L);
                player.displayClientMessage(Component.literal("§b返航引导中，剩余 " + remainSec + " 秒"), true);
            }
        }
    }

    private static boolean tryClaimActiveVoyageCargoAtPod(
        ServerPlayer player,
        ServerLevel level,
        AscensionLedgerData ledger,
        ReturnRight right
    ) {
        VoyageRecord voyage = ledger.getVoyage(right.voyageId);
        if (voyage == null || voyage.cargoHandedOver || voyage.frozenForAudit || !voyage.riderUuid.equals(player.getUUID())) {
            player.sendSystemMessage(Component.literal("§7当前回收舱内无待领物资，普通右键可启动正常返航"));
            return true;
        }
        if (!voyage.hasUnclaimedCargoOrRocket()) {
            player.sendSystemMessage(Component.literal("§7当前回收舱内物资已全部取完，普通右键可启动正常返航"));
            return true;
        }

        boolean rocketNowClaimed = voyage.rocketClaimed;
        int moved = 0;
        if (!rocketNowClaimed) {
            ItemStack rocketStack = buildRocketStackWithFuel(
                rocketItemIdForTier(voyage.rocketTier),
                voyage.sealedFuelFluidId,
                voyage.sealedFuelMb
            );
            if (rocketStack.isEmpty()) {
                rocketNowClaimed = true;
            } else if (tryInsertEntireStack(player, rocketStack)) {
                rocketNowClaimed = true;
                moved++;
            }
        }

        ListTag remainingItems = new ListTag();
        if (voyage.sealedInventoryTag != null && !voyage.sealedInventoryTag.isEmpty()) {
            ListTag srcList = voyage.sealedInventoryTag.contains("Items", Tag.TAG_LIST)
                ? voyage.sealedInventoryTag.getList("Items", Tag.TAG_COMPOUND)
                : voyage.sealedInventoryTag.getList("Slots", Tag.TAG_COMPOUND);
            for (int i = 0; i < srcList.size(); i++) {
                ItemStack parsed = ItemStack.parseOptional(level.registryAccess(), srcList.getCompound(i));
                if (parsed.isEmpty()) continue;
                int beforeCount = parsed.getCount();
                ItemStack work = parsed.copy();
                player.getInventory().add(work);
                if (work.getCount() < beforeCount) {
                    moved++;
                }
                if (!work.isEmpty()) {
                    Tag saved = work.saveOptional(level.registryAccess());
                    if (saved instanceof CompoundTag ct && !ct.isEmpty()) {
                        remainingItems.add(ct);
                    }
                }
            }
        }

        boolean allClaimed = rocketNowClaimed && remainingItems.isEmpty();
        if (moved > 0 || allClaimed) {
            ledger.updateVoyageRemainingCargo(player.getUUID(), voyage.voyageId, rocketNowClaimed, remainingItems);
        }
        if (allClaimed) {
            player.sendSystemMessage(Component.literal("§a已从回收舱取出全部火箭与舱货，普通右键回收舱可随时正常返航"));
        } else if (moved > 0) {
            player.sendSystemMessage(Component.literal("§e已从回收舱取出部分物资，剩余物资仍保留在舱内，清理背包后可潜行右键继续取"));
        } else {
            player.sendSystemMessage(Component.literal("§e背包已满，请清理空间后再潜行右键回收舱取货"));
        }
        return true;
    }

    private static boolean completeNormalReturnTransfer(
        MinecraftServer server,
        ServerLevel overworld,
        AscensionLedgerData ledger,
        ServerPlayer player,
        ReturnRight right,
        long nowTick
    ) {
        ServerLevel returnLevel = resolveServerLevel(server, right.returnDimension);
        if (returnLevel == null) {
            returnLevel = overworld;
        }
        final ServerLevel destLevel = returnLevel;
        final String destDim = getDimId(destLevel);
        final BlockPos safePos = findSafeReturnSpotEnsureSafe(destLevel, right.returnPos, player);
        final VoyageRecord voyage = ledger.getVoyage(right.voyageId);
        if (!canProceedWithReturnTeleport(safePos)) {
            ledger.releaseReturnLock(player.getUUID());
            if (voyage != null && voyage.state == VoyageState.RECOVERING) {
                ledger.transitionVoyage(voyage.voyageId, VoyageState.LANDED);
            }
            player.sendSystemMessage(Component.literal("§c主世界落点均不安全或受保护限制，已安全取消返航并保留返程资格与舱货，请稍后重试或联系管理员救援"));
            return false;
        }

        // P0-2: Teleport and explicitly confirm player.level() == destLevel BEFORE removing pod, delivering cargo, or settling!
        player.stopRiding();
        authorizeOneTimeTransfer(player.getUUID(), destDim);
        teleportPlayerSafely(destLevel, player, safePos.getX() + 0.5, safePos.getY() + 1.0, safePos.getZ() + 0.5);

        return commitReturnOnlyIfArrived(
            player.level() == destLevel,
            () -> {
                grantLandingProtection(player, destDim, nowTick);

                ServerLevel landingLevel = resolveServerLevel(server, right.landingDimension);
                if (landingLevel != null) {
                    removeRecoveryPodMarkers(landingLevel, right.landingPos, player.getUUID(), right.voyageId);
                }

                boolean anyOverflow = false;
                if (voyage != null
                    && voyage.hasUnclaimedCargoOrRocket()
                    && !ledger.hasClaimForVoyage(voyage.voyageId)
                    && ledger.markCargoHandedOverOnce(voyage.voyageId)) {
                    ListTag overflow = deliverRocketAndCargoBatched(
                        destLevel,
                        player,
                        voyage.rocketClaimed ? "" : rocketItemIdForTier(voyage.rocketTier),
                        voyage.sealedFuelFluidId,
                        voyage.sealedFuelMb,
                        voyage.sealedInventoryTag
                    );
                    if (!overflow.isEmpty()) {
                        anyOverflow = true;
                        CompoundTag overflowTag = new CompoundTag();
                        overflowTag.put("Items", overflow);
                        ledger.recordWreckageClaim(new WreckageClaim(
                            voyage.voyageId + "_return_overflow",
                            player.getUUID(),
                            destDim,
                            safePos,
                            overflowTag,
                            voyage.sealedFuelFluidId,
                            voyage.sealedFuelMb
                        ));
                    }
                }

                ledger.consumeReturnRight(player.getUUID());
                if (voyage != null && !voyage.state.isTerminal()) {
                    ledger.transitionVoyage(voyage.voyageId, VoyageState.SETTLED);
                }

                if (anyOverflow) {
                    player.sendSystemMessage(Component.literal("§e已完成正常返航，背包已满未能装下的物资已暂存至出发基站，清理背包后右键基站即可领取"));
                } else {
                    player.sendSystemMessage(Component.literal("§a已完成正常返航，火箭与舱货已回收"));
                }
            },
            () -> {
                ONE_TIME_TICKETS.remove(player.getUUID());
                ledger.releaseReturnLock(player.getUUID());
                if (voyage != null && voyage.state == VoyageState.RECOVERING) {
                    ledger.transitionVoyage(voyage.voyageId, VoyageState.LANDED);
                }
                player.sendSystemMessage(Component.literal("§c正常返航传送未能完成，返程资格与舱货已完整保留，请稍后重试"));
            }
        );
    }

    private static boolean tryClaimNearbyStrandedCargo(
        ServerPlayer player,
        AscensionLedgerData ledger,
        String currentDim,
        BlockPos interactPos
    ) {
        List<StrandedCargoRecord> list = ledger.getUnclaimedStrandedCargos(player.getUUID());
        if (list.isEmpty()) return false;

        BlockPos playerPos = player.blockPosition();
        ServerLevel level = player.serverLevel();
        for (StrandedCargoRecord rec : list) {
            if (!currentDim.equals(rec.dimension)) continue;
            if (interactPos.distSqr(rec.blockPos) > STRANDED_CLAIM_MAX_DIST * STRANDED_CLAIM_MAX_DIST) continue;

            // Strict physical proximity verification via ledger (forbids remote claiming).
            StrandedCargoRecord peek = ledger.peekStrandedCargoIfNearby(
                player.getUUID(),
                rec.voyageId,
                currentDim,
                playerPos,
                STRANDED_CLAIM_MAX_DIST
            );
            if (peek == null) continue;

            boolean rocketNowClaimed = peek.rocketClaimed || peek.rocketItemId.isEmpty();
            int moved = 0;

            if (!rocketNowClaimed) {
                ItemStack rocketStack = buildRocketStackWithFuel(peek.rocketItemId, peek.sealedFuelFluidId, peek.remainingFuelMb);
                if (rocketStack.isEmpty()) {
                    rocketNowClaimed = true;
                } else if (tryInsertEntireStack(player, rocketStack)) {
                    rocketNowClaimed = true;
                    moved++;
                }
            }

            ListTag remainingItems = new ListTag();
            if (peek.cargoInventoryTag != null && !peek.cargoInventoryTag.isEmpty()) {
                ListTag srcList = peek.cargoInventoryTag.contains("Items", Tag.TAG_LIST)
                    ? peek.cargoInventoryTag.getList("Items", Tag.TAG_COMPOUND)
                    : peek.cargoInventoryTag.getList("Slots", Tag.TAG_COMPOUND);
                for (int i = 0; i < srcList.size(); i++) {
                    ItemStack parsed = ItemStack.parseOptional(level.registryAccess(), srcList.getCompound(i));
                    if (parsed.isEmpty()) continue;
                    int beforeCount = parsed.getCount();
                    ItemStack work = parsed.copy();
                    player.getInventory().add(work);
                    if (work.getCount() < beforeCount) {
                        moved++;
                    }
                    if (!work.isEmpty()) {
                        Tag saved = work.saveOptional(level.registryAccess());
                        if (saved instanceof CompoundTag ct && !ct.isEmpty()) {
                            remainingItems.add(ct);
                        }
                    }
                }
            }

            boolean fullyClaimed = rocketNowClaimed && remainingItems.isEmpty();
            if (moved > 0 || fullyClaimed) {
                ledger.updateStrandedCargoRemaining(player.getUUID(), peek.voyageId, rocketNowClaimed, remainingItems);
            }

            if (fullyClaimed) {
                removeRecoveryPodMarkers(level, peek.blockPos, player.getUUID(), peek.voyageId);
                player.sendSystemMessage(Component.literal("§a已近距领回滞留火箭与舱货"));
            } else if (moved > 0) {
                player.sendSystemMessage(Component.literal("§e已领回部分滞留物资，剩余物资仍保留在原地，清理背包后可继续领取"));
            } else {
                player.sendSystemMessage(Component.literal("§e背包已满，请清理空间后再次靠近领取滞留火箭与舱货"));
            }
            return true;
        }
        return false;
    }

    // -------------------------------------------------------------------------
    // Tick Helpers: Landing Protection, Orbit Void Guard & Stale Voyage Cleanup
    // -------------------------------------------------------------------------
    private static void tickLandingProtections(MinecraftServer server, long nowTick) {
        if (POST_LAND_PROTECTIONS.isEmpty()) return;
        Iterator<Map.Entry<UUID, LandingProtectionState>> it = POST_LAND_PROTECTIONS.entrySet().iterator();
        while (it.hasNext()) {
            Map.Entry<UUID, LandingProtectionState> entry = it.next();
            ServerPlayer player = server.getPlayerList().getPlayer(entry.getKey());
            LandingProtectionState prot = entry.getValue();
            if (player == null || !player.isAlive() || nowTick > prot.expireTick) {
                it.remove();
                continue;
            }
            if (!getDimId(player.serverLevel()).equals(prot.dimension)) {
                it.remove();
                continue;
            }
            if (player.position().distanceToSqr(prot.anchorPos) > PROTECT_MOVE_THRESHOLD_SQ) {
                it.remove();
                continue;
            }
            player.clearFire();
            player.fallDistance = 0.0f;
            player.setAirSupply(player.getMaxAirSupply());
            player.setTicksFrozen(0);
        }
    }

    private static void tickOrbitVoidGuard(MinecraftServer server) {
        for (ServerPlayer player : server.getPlayerList().getPlayers()) {
            if (!player.isAlive() || player.isSpectator()) continue;
            ServerLevel level = player.serverLevel();
            String dimId = getDimId(level);
            if (AscensionConstants.findOrbitByDimension(dimId) == null) continue;

            double minSafeY = level.getMinBuildHeight() - ORBIT_FALL_RESCUE_MARGIN;
            if (player.getY() < minSafeY) {
                rescueOrbitVoidFall(player);
            }
        }
    }

    private static void reconcileStaleIgnitedVoyages(
        MinecraftServer server,
        ServerLevel overworld,
        AscensionLedgerData ledger,
        long nowTick
    ) {
        if (ACTIVE_VOYAGE_BY_ROCKET.isEmpty()) return;
        Iterator<Map.Entry<UUID, String>> it = ACTIVE_VOYAGE_BY_ROCKET.entrySet().iterator();
        while (it.hasNext()) {
            Map.Entry<UUID, String> entry = it.next();
            UUID rocketUuid = entry.getKey();
            VoyageRecord voyage = ledger.getVoyage(entry.getValue());
            if (voyage == null || voyage.state.isTerminal() || voyage.state == VoyageState.LANDED) {
                it.remove();
                LAST_FOOT_POS.remove(rocketUuid);
                continue;
            }
            if (voyage.state == VoyageState.IGNITED) {
                Entity rocket = overworld.getEntity(rocketUuid);
                boolean timedOut = voyage.deadlineTick > 0L && nowTick > voyage.deadlineTick;
                if (timedOut || (rocket == null && nowTick > voyage.deadlineTick - IGNITED_VOYAGE_DEADLINE_TICKS + 40L)) {
                    abortAndSafelyRecoverInSourceWorld(
                        overworld,
                        ledger,
                        rocket,
                        voyage,
                        nowTick,
                        "§e航次超时未穿面，火箭与货物已在源世界安全回收，三能与维度之眼已退回基站"
                    );
                    it.remove();
                    LAST_FOOT_POS.remove(rocketUuid);
                }
            }
        }
    }

    /**
     * P0-1 pure preload-timeout predicate: ONLY {@link VoyageState#RESERVED} voyages exceeding
     * the 200-tick pre-ignition preload budget may abort; {@link VoyageState#IGNITED} voyages are
     * governed solely by their full post-ignition flight deadline and NEVER aborted at 200 ticks.
     */
    public static boolean shouldAbortForPreloadTimeout(@Nullable VoyageState state, long elapsedPreloadTicks) {
        return state == VoyageState.RESERVED && elapsedPreloadTicks > AscensionConstants.PRELOAD_TIMEOUT_TICKS;
    }

    /**
     * Offline kinematics helper mirroring Ad Astra Rocket launch: {@code countdownTicks} stationary
     * countdown followed by upward acceleration {@code v(k+1) = v(k) + accelPerTick}, checking
     * {@link AscensionGeometry#evaluatePlaneCrossing} every tick. Returns crossing tick or {@code -1}.
     */
    public static int simulateCountdownAndClimbCrossing(
        double originY,
        double startFootY,
        int countdownTicks,
        double initialVel,
        double accelPerTick
    ) {
        double y = startFootY;
        double vel = initialVel;
        for (int t = 1; t <= (int) IGNITED_VOYAGE_DEADLINE_TICKS; t++) {
            double prevY = y;
            if (t > countdownTicks) {
                y += vel;
                vel += accelPerTick;
            }
            PlaneCrossResult cross = AscensionGeometry.evaluatePlaneCrossing(
                0.5, prevY, 0.5,
                0.5, y, 0.5,
                0.0, originY, 0.0
            );
            if (cross.hitThroat()) {
                return t;
            }
        }
        return -1;
    }

    private static void addChunkToPreloadTicket(
        ServerLevel targetLevel,
        String voyageId,
        ChunkPos cp,
        long startTick,
        long expireTick
    ) {
        if (targetLevel == null || voyageId == null || cp == null) return;
        String dimId = getDimId(targetLevel);
        PreloadTicket ticket = ACTIVE_PRELOAD_TICKETS.computeIfAbsent(
            voyageId,
            k -> new PreloadTicket(dimId, startTick, expireTick)
        );
        if (ticket.chunkKeys.add(cp.toLong())) {
            targetLevel.getChunkSource().addRegionTicket(ASCENSION_CHUNK_TICKET, cp, CHUNK_TICKET_RADIUS, voyageId);
        }
    }

    private static void acquireResidentChunkTicket(
        ServerLevel targetLevel,
        String voyageId,
        BlockPos landingPos,
        long nowTick,
        long expireTick
    ) {
        if (targetLevel == null || voyageId == null || landingPos == null) return;
        ChunkPos cp = new ChunkPos(landingPos.getX() >> 4, landingPos.getZ() >> 4);
        addChunkToPreloadTicket(targetLevel, voyageId, cp, nowTick, expireTick);
    }

    private static void releasePreloadTicket(@Nullable MinecraftServer server, @Nullable String voyageId) {
        if (voyageId == null) return;
        PreloadTicket ticket = ACTIVE_PRELOAD_TICKETS.remove(voyageId);
        if (ticket != null && server != null) {
            ServerLevel targetLevel = resolveServerLevel(server, ticket.dimId);
            if (targetLevel != null) {
                for (long ck : ticket.chunkKeys) {
                    targetLevel.getChunkSource().removeRegionTicket(
                        ASCENSION_CHUNK_TICKET,
                        new ChunkPos(ck),
                        CHUNK_TICKET_RADIUS,
                        voyageId
                    );
                }
            }
        }
    }

    private static void releaseAllPreloadTickets(MinecraftServer server) {
        Iterator<Map.Entry<String, PreloadTicket>> it = ACTIVE_PRELOAD_TICKETS.entrySet().iterator();
        while (it.hasNext()) {
            Map.Entry<String, PreloadTicket> entry = it.next();
            String voyageId = entry.getKey();
            PreloadTicket ticket = entry.getValue();
            it.remove();
            ServerLevel targetLevel = resolveServerLevel(server, ticket.dimId);
            if (targetLevel != null) {
                for (long ck : ticket.chunkKeys) {
                    targetLevel.getChunkSource().removeRegionTicket(
                        ASCENSION_CHUNK_TICKET,
                        new ChunkPos(ck),
                        CHUNK_TICKET_RADIUS,
                        voyageId
                    );
                }
            }
        }
    }

    private static void reconcileExpiredPreloadTickets(
        MinecraftServer server,
        ServerLevel overworld,
        AscensionLedgerData ledger,
        long nowTick
    ) {
        if (ACTIVE_PRELOAD_TICKETS.isEmpty()) return;
        Iterator<Map.Entry<String, PreloadTicket>> it = ACTIVE_PRELOAD_TICKETS.entrySet().iterator();
        while (it.hasNext()) {
            Map.Entry<String, PreloadTicket> entry = it.next();
            String voyageId = entry.getKey();
            PreloadTicket ticket = entry.getValue();
            VoyageRecord voyage = ledger.getVoyage(voyageId);
            boolean done = voyage == null || voyage.state.isTerminal() || voyage.state == VoyageState.LANDED;
            boolean preloadTimeout = voyage != null
                && shouldAbortForPreloadTimeout(voyage.state, nowTick - ticket.startTick);
            boolean ticketExpired = nowTick > ticket.expireTick;
            if (done || preloadTimeout || ticketExpired) {
                it.remove();
                ServerLevel targetLevel = resolveServerLevel(server, ticket.dimId);
                if (targetLevel != null) {
                    for (long ck : ticket.chunkKeys) {
                        targetLevel.getChunkSource().removeRegionTicket(
                            ASCENSION_CHUNK_TICKET,
                            new ChunkPos(ck),
                            CHUNK_TICKET_RADIUS,
                            voyageId
                        );
                    }
                }
                if (preloadTimeout) {
                    // P0: RESERVED preload never locked the eye — NEVER call refundEyeOnAbort or touch station or clobber new voyage!
                    abortReservedPreloadOnly(server, ledger, voyage, voyage.rocketUuid);
                }
            }
        }
    }

    /**
     * P0-1 / P1-2: Safe source-world recovery when a licensed IGNITED voyage aborts mid-flight
     * (occupant swap, structure damage, off-axis drift, timeout, teleport failure).
     * Strictly assigns rocket (with native fuel) + 10-slot cargo ONLY to {@code voyage.riderUuid};
     * any replacement occupant is safely dismounted and placed on ground with zero items granted.
     */
    private static void abortAndSafelyRecoverInSourceWorld(
        ServerLevel overworld,
        AscensionLedgerData ledger,
        @Nullable Entity rocket,
        VoyageRecord voyage,
        long nowTick,
        String reasonMsg
    ) {
        abortAndSafelyRecoverInSourceWorld(overworld, ledger, rocket, voyage, nowTick, reasonMsg, false);
    }

    private static void abortAndSafelyRecoverInSourceWorld(
        ServerLevel overworld,
        AscensionLedgerData ledger,
        @Nullable Entity rocket,
        VoyageRecord voyage,
        long nowTick,
        String reasonMsg,
        boolean stationDestroyed
    ) {
        UUID rocketUuid = voyage.rocketUuid;
        ACTIVE_VOYAGE_BY_ROCKET.remove(rocketUuid, voyage.voyageId);
        PENDING_PRELOAD_VOYAGE_BY_ROCKET.remove(rocketUuid, voyage.voyageId);
        LAST_FOOT_POS.remove(rocketUuid);
        PENDING_RECOVERY_MISSING_TICKS.remove(voyage.voyageId);

        Entity activeRocket = (rocket != null && !rocket.isRemoved()) ? rocket : overworld.getEntity(rocketUuid);
        boolean rocketCapturedNow = activeRocket != null && activeRocket.isAlive() && !activeRocket.isRemoved();
        ServerPlayer occupant = rocketCapturedNow ? resolveRocketRider(activeRocket, null) : null;
        UUID recipientUuid = resolveRecoveryCargoRecipient(
            voyage.riderUuid,
            occupant != null ? occupant.getUUID() : null
        );
        ServerPlayer owner = overworld.getServer() != null
            ? overworld.getServer().getPlayerList().getPlayer(recipientUuid)
            : null;

        BlockPos safeDeparture = resolveDepartureSafePos(overworld, voyage);
        if (rocketCapturedNow) {
            RocketCargoSnapshot snap = snapshotRocketReadOnly(overworld, activeRocket);
            RocketFuelInfo reconciledFuel = reconcilePostBurnFuel(voyage, rocketUuid, snap.fuelFluidId(), snap.remainingFuelMb());
            clearRocketFuelTrackingCaches(rocketUuid);
            int tier = getRocketTier(activeRocket);
            clearRocketInventory(activeRocket);
            if (occupant != null && occupant.getVehicle() == activeRocket) {
                occupant.stopRiding();
            }
            activeRocket.ejectPassengers();
            activeRocket.discard();
            sendRocketShieldOff(overworld, activeRocket, voyage.originPos, voyage.facing);

            if (!ledger.hasClaimForVoyage(voyage.voyageId) && ledger.markCargoHandedOverOnce(voyage.voyageId)) {
                String rocketItemId = rocketItemIdForTier(tier);
                ListTag overflow;
                // Strictly deliver ONLY to voyage.riderUuid (owner), NEVER to a replacement occupant!
                if (owner != null && owner.isAlive() && owner.serverLevel() == overworld) {
                    overflow = deliverRocketAndCargoBatched(
                        overworld,
                        owner,
                        rocketItemId,
                        reconciledFuel.fluidId(),
                        reconciledFuel.amountMb(),
                        snap.inventoryTag()
                    );
                } else {
                    overflow = serializeRocketAndCargoAsList(
                        overworld,
                        rocketItemId,
                        reconciledFuel.fluidId(),
                        reconciledFuel.amountMb(),
                        snap.inventoryTag()
                    );
                }
                if (!overflow.isEmpty()) {
                    CompoundTag overflowTag = new CompoundTag();
                    overflowTag.put("Items", overflow);
                    ledger.recordWreckageClaim(new WreckageClaim(
                        voyage.voyageId,
                        recipientUuid,
                        voyage.originDimension,
                        safeDeparture,
                        overflowTag,
                        reconciledFuel.fluidId(),
                        reconciledFuel.amountMb()
                    ));
                }
            }
            ledger.clearPendingSourceRocketRecovery(voyage.voyageId);
            abortVoyageAndUnlockStation(overworld, ledger, voyage, nowTick);

            if (occupant != null && occupant.isAlive() && occupant.serverLevel() == overworld) {
                safeReturnPlayerToGround(overworld, occupant, safeDeparture);
                if (!occupant.getUUID().equals(recipientUuid)) {
                    occupant.sendSystemMessage(Component.literal("§c你并非本次航次预约乘员，已安全送回地面，火箭与货物归属原预约人"));
                } else {
                    occupant.sendSystemMessage(Component.literal(reasonMsg));
                }
            }
            if (owner != null && owner.isAlive() && (occupant == null || !owner.getUUID().equals(occupant.getUUID()))) {
                owner.sendSystemMessage(Component.literal(reasonMsg));
            }
            return;
        }

        // P0-R8: Rocket entity is NOT loaded yet -> NEVER create snapshot WreckageClaim and NEVER claim already recovered!
        // Settle eye + energy holds + release preload tickets immediately (zero offline chunk tickets), then persist pending recovery.
        abortVoyageAndUnlockStation(overworld, ledger, voyage, nowTick);
        if (!voyage.cargoHandedOver && !ledger.hasClaimForVoyage(voyage.voyageId)) {
            ledger.markPendingSourceRocketRecovery(voyage.voyageId);
        }
        if (owner != null && owner.isAlive()) {
            owner.sendSystemMessage(Component.literal(formatDeferredSourceRecoveryNotice(stationDestroyed)));
        }
    }

    private static ListTag serializeRocketAndCargoAsList(
        ServerLevel level,
        String rocketItemId,
        @Nullable String fuelFluidId,
        long remainingFuelMb,
        @Nullable CompoundTag cargoTag
    ) {
        ListTag out = new ListTag();
        ItemStack rocketStack = buildRocketStackWithFuel(rocketItemId, fuelFluidId, remainingFuelMb);
        if (!rocketStack.isEmpty()) {
            Tag saved = rocketStack.saveOptional(level.registryAccess());
            if (saved instanceof CompoundTag ct && !ct.isEmpty()) {
                out.add(ct);
            }
        }
        if (cargoTag != null && !cargoTag.isEmpty()) {
            ListTag list = cargoTag.contains("Items", Tag.TAG_LIST)
                ? cargoTag.getList("Items", Tag.TAG_COMPOUND)
                : cargoTag.getList("Slots", Tag.TAG_COMPOUND);
            for (int i = 0; i < list.size(); i++) {
                out.add(list.getCompound(i).copy());
            }
        }
        return out;
    }

    private static void abortVoyageAndUnlockStation(
        ServerLevel overworld,
        AscensionLedgerData ledger,
        VoyageRecord voyage,
        long nowTick
    ) {
        ledger.transitionVoyage(voyage.voyageId, VoyageState.ABORTED);
        StationRecord st = ledger.getStationByUuid(voyage.controllerUuid);
        if (st != null) {
            AscensionStationService.onVoyageSettledOrAborted(overworld, st.controllerPos, voyage.voyageId, false, nowTick);
        } else {
            ledger.refundEyeOnAbort(voyage.voyageId, voyage.riderUuid);
        }
        MinecraftServer server = overworld.getServer();
        if (server != null) {
            releasePreloadTicket(server, voyage.voyageId);
        }
    }

    private static void pruneExpiredTickets() {
        long now = System.currentTimeMillis();
        ONE_TIME_TICKETS.entrySet().removeIf(e -> now > e.getValue().expireAtMs());
    }

    // -------------------------------------------------------------------------
    // Rocket Read-Only Reflection & NBT Inspection (Strictly NO getDropStack!)
    // -------------------------------------------------------------------------
    public static int getRocketTier(@Nullable Entity rocket) {
        if (rocket == null) return 1;
        ResourceLocation typeKey = BuiltInRegistries.ENTITY_TYPE.getKey(rocket.getType());
        if (typeKey != null) {
            String path = typeKey.getPath().toLowerCase(Locale.ROOT);
            if (path.contains("tier_4")) return 4;
            if (path.contains("tier_3")) return 3;
            if (path.contains("tier_2")) return 2;
            if (path.contains("tier_1")) return 1;
        }
        try {
            Object tierVal = invokeNoArgSafe(rocket, "tier", "getTier", "getRocketTier");
            if (tierVal instanceof Number n) {
                return clampTier(n.intValue());
            }
            Object props = invokeNoArgSafe(rocket, "rocketProperties", "properties", "getProperties");
            if (props != null) {
                Object pt = invokeNoArgSafe(props, "tier", "getTier");
                if (pt instanceof Number n) {
                    return clampTier(n.intValue());
                }
            }
        } catch (Throwable ignored) {
            // Fall through to default T1
        }
        return 1;
    }

    private static int clampTier(int tier) {
        return Math.max(1, Math.min(AscensionConstants.MAX_ROCKET_TIER, tier));
    }

    private static RocketCargoSnapshot snapshotRocketReadOnly(ServerLevel level, Entity rocket) {
        List<ItemStack> copies = new ArrayList<>();
        boolean readFromContainer = false;

        // 1. Direct Container interface or reflective inventory container (read-only copy).
        Container container = resolveRocketContainer(rocket);
        if (container != null) {
            readFromContainer = true;
            int limit = Math.min(ROCKET_CARGO_SLOTS, container.getContainerSize());
            for (int i = 0; i < limit; i++) {
                ItemStack st = container.getItem(i);
                if (!st.isEmpty()) {
                    copies.add(st.copy());
                }
            }
        }

        // 2. NeoForge entity item capability fallback (read-only copy).
        if (!readFromContainer) {
            IItemHandler handler = rocket.getCapability(Capabilities.ItemHandler.ENTITY);
            if (handler != null) {
                readFromContainer = true;
                int limit = Math.min(ROCKET_CARGO_SLOTS, handler.getSlots());
                for (int i = 0; i < limit; i++) {
                    ItemStack st = handler.getStackInSlot(i);
                    if (!st.isEmpty()) {
                        copies.add(st.copy());
                    }
                }
            }
        }

        // 3. Entity NBT read-only fallback (strictly avoiding any mutating rocket methods).
        CompoundTag entityNbt = null;
        if (!readFromContainer) {
            entityNbt = rocket.saveWithoutId(new CompoundTag());
            extractItemsFromEntityNbt(level.registryAccess(), entityNbt, copies);
        }

        CompoundTag serialized = serializeItemList(level.registryAccess(), copies);
        RocketFuelInfo fuelInfo = readRocketFuelInfoReadOnly(rocket, entityNbt);
        return new RocketCargoSnapshot(serialized, fuelInfo.amountMb(), fuelInfo.fluidId(), copies);
    }

    /**
     * P1-R9: Called immediately at {@code @At("RETURN")} of native {@code Rocket#consumeFuel(false)}.
     * Reads true post-burn fuel (0L is valid), synchronizes persisted NeoForge {@code ad_astra:fluids}
     * attachment so {@code .mca} never retains stale pre-burn fuel across shutdown, and records the
     * authoritative post-burn fuel onto the associated {@link VoyageRecord}.
     */
    public static void onRocketNativeFuelConsumed(@Nullable Entity rocket) {
        if (rocket == null || rocket.isRemoved() || !(rocket.level() instanceof ServerLevel level)) {
            return;
        }
        RocketFuelInfo rawPost = readLiveRocketPostBurnFuel(rocket);
        long postMb = Math.max(0L, rawPost.amountMb());
        String postFluidId = postMb > 0L && rawPost.fluidId() != null ? rawPost.fluidId().trim() : "";
        RocketFuelInfo normPost = new RocketFuelInfo(postFluidId, postMb);

        syncRocketPersistedFluidAttachment(rocket, normPost);

        UUID rocketUuid = rocket.getUUID();
        POST_IGNITION_FUEL_BY_ROCKET.put(rocketUuid, normPost);

        MinecraftServer server = level.getServer();
        ServerLevel overworld = server != null ? server.overworld() : null;
        if (overworld == null) return;
        LAST_NATIVE_BURN_TICK_BY_ROCKET.put(rocketUuid, overworld.getGameTime());
        AscensionLedgerData ledger = AscensionLedgerData.get(overworld);
        String voyageId = ACTIVE_VOYAGE_BY_ROCKET.get(rocketUuid);
        if (voyageId == null) {
            voyageId = PENDING_PRELOAD_VOYAGE_BY_ROCKET.get(rocketUuid);
        }
        if (voyageId == null) {
            VoyageRecord latest = ledger.findLatestUnsettledVoyageByRocket(rocketUuid);
            if (latest != null) {
                voyageId = latest.voyageId;
            }
        }
        if (voyageId != null) {
            ledger.recordPostIgnitionFuel(voyageId, normPost.fluidId(), normPost.amountMb());
        }
    }

    /**
     * P2-R10: Clears both transient fuel-tracking caches for a discarded/airbursted rocket.
     */
    private static void clearRocketFuelTrackingCaches(@Nullable UUID rocketUuid) {
        if (rocketUuid == null) return;
        POST_IGNITION_FUEL_BY_ROCKET.remove(rocketUuid);
        LAST_NATIVE_BURN_TICK_BY_ROCKET.remove(rocketUuid);
    }

    /** Test helper seeding both fuel-tracking caches without a live ServerLevel. */
    public static void seedFuelTrackingCachesForTest(
        UUID rocketUuid,
        @Nullable String fluidId,
        long amountMb,
        long burnTick
    ) {
        if (rocketUuid == null) return;
        long clamped = Math.max(0L, amountMb);
        String normFluid = clamped > 0L && fluidId != null ? fluidId.trim() : "";
        POST_IGNITION_FUEL_BY_ROCKET.put(rocketUuid, new RocketFuelInfo(normFluid, clamped));
        LAST_NATIVE_BURN_TICK_BY_ROCKET.put(rocketUuid, burnTick);
    }

    /** Test helper verifying whether either fuel-tracking cache retains an entry for {@code rocketUuid}. */
    public static boolean hasFuelTrackingCacheForTest(@Nullable UUID rocketUuid) {
        if (rocketUuid == null) return false;
        return POST_IGNITION_FUEL_BY_ROCKET.containsKey(rocketUuid)
            || LAST_NATIVE_BURN_TICK_BY_ROCKET.containsKey(rocketUuid);
    }

    /** Test helper executing unbound Y>=500 airburst cache cleanup for {@code rocketUuid}. */
    public static void cleanupUnboundAirburstCachesForTest(@Nullable UUID rocketUuid) {
        if (rocketUuid == null) return;
        LAST_FOOT_POS.remove(rocketUuid);
        clearRocketFuelTrackingCaches(rocketUuid);
    }

    /**
     * P1-R10 / P2-R10: Captures a lightweight HEAD snapshot of fuel tank and slots 0/1 (copied defensively
     * before native {@code Rocket#tick()} mutates stacks in-place). Uses an {@code O(1)} index short-circuit
     * to return {@code null} immediately when slots 0/1 are empty and the rocket has no tracked post-ignition fuel.
     */
    @Nullable
    public static RocketTickFuelSnapshot captureRocketTickFuelHead(@Nullable Entity rocket) {
        if (rocket == null || rocket.isRemoved() || !(rocket.level() instanceof ServerLevel level)) {
            return null;
        }
        ItemStack slot0 = readRocketSlotCopy(rocket, 0);
        ItemStack slot1 = readRocketSlotCopy(rocket, 1);
        MinecraftServer server = level.getServer();
        ServerLevel overworld = server != null ? server.overworld() : null;
        if (slot0.isEmpty() && slot1.isEmpty() && !hasTrackedPostIgnitionFuel(rocket, overworld)) {
            return null;
        }
        RocketFuelInfo beforeFuel = readLiveRocketPostBurnFuel(rocket);
        long beforeMb = Math.max(0L, beforeFuel.amountMb());
        String beforeFluid = beforeMb > 0L && beforeFuel.fluidId() != null ? beforeFuel.fluidId().trim() : "";
        return new RocketTickFuelSnapshot(beforeFluid, beforeMb, slot0, slot1, Long.MIN_VALUE);
    }

    /**
     * P1-R10: Invoked at {@code Rocket#tick()} RETURN. If native slot 0<->1 fluid transfer modified
     * slot 0 or slot 1 during this tick on a post-ignition-tracked rocket, updates trusted voyage
     * fuel (supporting refill 0->1000 / 2000->3000, drain 2000->1000 / 1000->0, and empty-then-swap
     * fuel type) and syncs the persisted {@code ad_astra:fluids} attachment.
     */
    public static void onRocketTickFuelReturn(
        @Nullable Entity rocket,
        @Nullable RocketTickFuelSnapshot before
    ) {
        if (rocket == null || before == null || rocket.isRemoved() || !(rocket.level() instanceof ServerLevel level)) {
            return;
        }
        MinecraftServer server = level.getServer();
        ServerLevel overworld = server != null ? server.overworld() : null;
        if (overworld == null) return;

        ItemStack afterSlot0 = readRocketSlotCopy(rocket, 0);
        ItemStack afterSlot1 = readRocketSlotCopy(rocket, 1);
        boolean slotsChanged = !ItemStack.matches(before.beforeSlot0(), afterSlot0)
            || !ItemStack.matches(before.beforeSlot1(), afterSlot1);
        if (!slotsChanged) {
            return;
        }

        UUID rocketUuid = rocket.getUUID();
        AscensionLedgerData ledger = AscensionLedgerData.get(overworld);
        VoyageRecord voyage = resolveTrackedVoyageForFuel(ledger, rocketUuid);
        boolean hasTracked = POST_IGNITION_FUEL_BY_ROCKET.containsKey(rocketUuid)
            || (voyage != null && voyage.postIgnitionFuelRecorded);
        if (!hasTracked) {
            return;
        }

        RocketFuelInfo afterFuel = readLiveRocketPostBurnFuel(rocket);
        long nowTick = overworld.getGameTime();
        boolean burnedThisTick = before.postConsumeMarkerTick() == nowTick
            || Objects.equals(LAST_NATIVE_BURN_TICK_BY_ROCKET.get(rocketUuid), nowTick);

        String baseFluidId = before.beforeFluidId();
        long baseMb = before.beforeMb();
        if (burnedThisTick) {
            if (voyage != null && voyage.postIgnitionFuelRecorded) {
                baseFluidId = voyage.postIgnitionFuelFluidId;
                baseMb = voyage.postIgnitionFuelMb;
            } else {
                RocketFuelInfo mem = POST_IGNITION_FUEL_BY_ROCKET.get(rocketUuid);
                if (mem != null) {
                    baseFluidId = mem.fluidId();
                    baseMb = mem.amountMb();
                }
            }
        }

        boolean updated = applyNativeSlotFluidTransfer(
            ledger,
            voyage != null ? voyage.voyageId : null,
            rocketUuid,
            true,
            baseFluidId,
            baseMb,
            afterFuel.fluidId(),
            afterFuel.amountMb()
        );
        if (updated) {
            long normMb = Math.max(0L, afterFuel.amountMb());
            String normFluid = normMb > 0L && afterFuel.fluidId() != null ? afterFuel.fluidId().trim() : "";
            syncRocketPersistedFluidAttachment(rocket, new RocketFuelInfo(normFluid, normMb));
        }
    }

    /**
     * P1-R10 pure testable entry point for native {@code Rocket#tick()} slot 0<->1 fluid transfers.
     * Strictly gated on {@code slotsChanged == true}: rejects stale NBT rebound when no slot change
     * occurred, while accepting legitimate post-ignition refill (0->1000 / 2000->3000), bucket drain
     * (2000->1000 / 1000->0), and post-zero fuel-type swap (""/0 -> "ad_astra:cryo_fuel"/1000).
     */
    public static boolean applyNativeSlotFluidTransfer(
        @Nullable AscensionLedgerData ledger,
        @Nullable String voyageId,
        @Nullable UUID rocketUuid,
        boolean slotsChanged,
        @Nullable String baseFluidId,
        long baseMb,
        @Nullable String afterFluidId,
        long afterMb
    ) {
        if (!slotsChanged) {
            return false;
        }
        long safeBaseMb = Math.max(0L, baseMb);
        String safeBaseFluid = safeBaseMb > 0L && baseFluidId != null ? baseFluidId.trim() : "";
        long safeAfterMb = Math.max(0L, afterMb);
        String safeAfterFluid = safeAfterMb > 0L && afterFluidId != null ? afterFluidId.trim() : "";

        if (safeAfterMb == safeBaseMb && Objects.equals(safeAfterFluid, safeBaseFluid)) {
            return false;
        }
        return applyTrustedFuelTransferDelta(ledger, voyageId, rocketUuid, safeAfterFluid, safeAfterMb);
    }

    private static boolean applyTrustedFuelTransferDelta(
        @Nullable AscensionLedgerData ledger,
        @Nullable String voyageId,
        @Nullable UUID rocketUuid,
        String newFluidId,
        long newAmountMb
    ) {
        long clamped = Math.max(0L, newAmountMb);
        String effFluid = clamped > 0L && newFluidId != null ? newFluidId.trim() : "";
        boolean updated = false;
        if (rocketUuid != null) {
            POST_IGNITION_FUEL_BY_ROCKET.put(rocketUuid, new RocketFuelInfo(effFluid, clamped));
            updated = true;
        }
        if (ledger != null) {
            String targetVoyageId = voyageId;
            if ((targetVoyageId == null || targetVoyageId.isEmpty()) && rocketUuid != null) {
                VoyageRecord latest = ledger.findLatestUnsettledVoyageByRocket(rocketUuid);
                if (latest != null) {
                    targetVoyageId = latest.voyageId;
                }
            }
            if (targetVoyageId != null && !targetVoyageId.isEmpty()) {
                updated |= ledger.recordPostIgnitionFuel(targetVoyageId, effFluid, clamped);
            }
        }
        return updated;
    }

    @Nullable
    private static VoyageRecord resolveTrackedVoyageForFuel(AscensionLedgerData ledger, UUID rocketUuid) {
        String vid = ACTIVE_VOYAGE_BY_ROCKET.get(rocketUuid);
        if (vid == null) {
            vid = PENDING_PRELOAD_VOYAGE_BY_ROCKET.get(rocketUuid);
        }
        VoyageRecord v = vid != null ? ledger.getVoyage(vid) : null;
        if (v != null && !v.cargoHandedOver) {
            return v;
        }
        return ledger.findLatestUnsettledVoyageByRocket(rocketUuid);
    }

    private static boolean hasTrackedPostIgnitionFuel(Entity rocket, @Nullable ServerLevel overworld) {
        UUID rocketUuid = rocket.getUUID();
        if (POST_IGNITION_FUEL_BY_ROCKET.containsKey(rocketUuid)) {
            return true;
        }
        if (overworld == null) return false;
        AscensionLedgerData ledger = AscensionLedgerData.get(overworld);
        VoyageRecord v = resolveTrackedVoyageForFuel(ledger, rocketUuid);
        return v != null && v.postIgnitionFuelRecorded;
    }

    private static ItemStack readRocketSlotCopy(Entity rocket, int slot) {
        Container container = resolveRocketContainer(rocket);
        if (container != null && slot >= 0 && slot < container.getContainerSize()) {
            ItemStack st = container.getItem(slot);
            return st == null || st.isEmpty() ? ItemStack.EMPTY : st.copy();
        }
        IItemHandler handler = rocket.getCapability(Capabilities.ItemHandler.ENTITY);
        if (handler != null && slot >= 0 && slot < handler.getSlots()) {
            ItemStack st = handler.getStackInSlot(slot);
            return st == null || st.isEmpty() ? ItemStack.EMPTY : st.copy();
        }
        return ItemStack.EMPTY;
    }

    /**
     * P1-R9 anti-rebound fuel reconciler: if a voyage (or live rocket post-burn map) recorded
     * actual remaining fuel after native {@code consumeFuel(false)}, strictly prevents stale
     * pre-burn NBT rebound (e.g. 0->3000 or 2000->3000) while preserving legitimate lower amounts
     * without double-charging.
     */
    public static RocketFuelInfo reconcilePostBurnFuel(
        @Nullable VoyageRecord voyage,
        @Nullable String liveFluidId,
        long liveAmountMb
    ) {
        return reconcilePostBurnFuel(voyage, voyage != null ? voyage.rocketUuid : null, liveFluidId, liveAmountMb);
    }

    public static RocketFuelInfo reconcilePostBurnFuel(
        @Nullable VoyageRecord voyage,
        @Nullable UUID rocketUuid,
        @Nullable String liveFluidId,
        long liveAmountMb
    ) {
        long safeLive = Math.max(0L, liveAmountMb);
        String safeLiveFluid = safeLive > 0L && liveFluidId != null ? liveFluidId.trim() : "";

        if (voyage != null && voyage.postIgnitionFuelRecorded) {
            long recordedMb = Math.max(0L, voyage.postIgnitionFuelMb);
            if (recordedMb <= 0L) {
                return new RocketFuelInfo("", 0L);
            }
            if (safeLive > recordedMb) {
                String recFluid = voyage.postIgnitionFuelFluidId != null && !voyage.postIgnitionFuelFluidId.isEmpty()
                    ? voyage.postIgnitionFuelFluidId
                    : safeLiveFluid;
                return new RocketFuelInfo(recFluid, recordedMb);
            }
            return new RocketFuelInfo(safeLive > 0L ? safeLiveFluid : "", safeLive);
        }

        UUID lookupUuid = rocketUuid != null ? rocketUuid : (voyage != null ? voyage.rocketUuid : null);
        if (lookupUuid != null) {
            RocketFuelInfo mem = POST_IGNITION_FUEL_BY_ROCKET.get(lookupUuid);
            if (mem != null) {
                long recordedMb = Math.max(0L, mem.amountMb());
                if (recordedMb <= 0L) {
                    return new RocketFuelInfo("", 0L);
                }
                if (safeLive > recordedMb) {
                    String recFluid = mem.fluidId() != null && !mem.fluidId().isEmpty()
                        ? mem.fluidId()
                        : safeLiveFluid;
                    return new RocketFuelInfo(recFluid, recordedMb);
                }
                return new RocketFuelInfo(safeLive > 0L ? safeLiveFluid : "", safeLive);
            }
        }

        return new RocketFuelInfo(safeLiveFluid, safeLive);
    }

    /**
     * P1-R9 pure recursive NBT patcher for serialized {@code neoforge:attachments -> ad_astra:fluids}
     * tags (supporting both NeoForge {@code FluidStack} lowercase {@code id/amount} entries and
     * Botarium uppercase {@code Fluid/Amount} entries).
     */
    public static Tag patchSerializedFluidAttachmentTag(
        Tag rawTag,
        @Nullable String fluidId,
        long targetAmountMb
    ) {
        Tag copy = rawTag.copy();
        long clamped = Math.max(0L, targetAmountMb);
        String normFluid = clamped > 0L && fluidId != null ? fluidId.trim() : "";
        boolean[] appliedFirst = new boolean[]{false};
        patchFluidTagRecursive(copy, normFluid, clamped, appliedFirst);
        return copy;
    }

    private static void patchFluidTagRecursive(
        Tag tag,
        String normFluid,
        long targetAmountMb,
        boolean[] appliedFirst
    ) {
        if (tag instanceof ListTag list) {
            for (int i = 0; i < list.size(); i++) {
                Tag elem = list.get(i);
                if (elem instanceof CompoundTag ct) {
                    if (isFluidEntryCompound(ct)) {
                        if (targetAmountMb <= 0L) {
                            clearFluidEntryCompound(ct);
                        } else if (!appliedFirst[0] && readFluidEntryAmount(ct) > 0L) {
                            writeFluidEntryAmountAndId(ct, normFluid, targetAmountMb);
                            appliedFirst[0] = true;
                        } else if (appliedFirst[0] && readFluidEntryAmount(ct) > 0L) {
                            clearFluidEntryCompound(ct);
                        }
                    } else {
                        patchFluidTagRecursive(ct, normFluid, targetAmountMb, appliedFirst);
                    }
                } else if (elem instanceof ListTag nestedList) {
                    patchFluidTagRecursive(nestedList, normFluid, targetAmountMb, appliedFirst);
                }
            }
            return;
        }
        if (tag instanceof CompoundTag ct) {
            if (isFluidEntryCompound(ct)) {
                if (targetAmountMb <= 0L) {
                    clearFluidEntryCompound(ct);
                } else if (!appliedFirst[0]) {
                    writeFluidEntryAmountAndId(ct, normFluid, targetAmountMb);
                    appliedFirst[0] = true;
                } else {
                    clearFluidEntryCompound(ct);
                }
                return;
            }
            for (String key : new ArrayList<>(ct.getAllKeys())) {
                Tag child = ct.get(key);
                if (child instanceof CompoundTag || child instanceof ListTag) {
                    patchFluidTagRecursive(child, normFluid, targetAmountMb, appliedFirst);
                }
            }
        }
    }

    private static boolean isFluidEntryCompound(CompoundTag ct) {
        if (ct.contains("amount") && (ct.contains("id", Tag.TAG_STRING) || ct.contains("Fluid", Tag.TAG_STRING) || ct.contains("FluidName", Tag.TAG_STRING))) {
            return true;
        }
        if (ct.contains("Amount") && (ct.contains("id", Tag.TAG_STRING) || ct.contains("Fluid", Tag.TAG_STRING) || ct.contains("FluidName", Tag.TAG_STRING))) {
            return true;
        }
        return ct.contains("amount", Tag.TAG_INT) || ct.contains("amount", Tag.TAG_LONG)
            || ct.contains("Amount", Tag.TAG_INT) || ct.contains("Amount", Tag.TAG_LONG);
    }

    private static long readFluidEntryAmount(CompoundTag ct) {
        long a = ct.contains("amount") ? ct.getLong("amount") : 0L;
        long b = ct.contains("Amount") ? ct.getLong("Amount") : 0L;
        return Math.max(0L, Math.max(a, b));
    }

    private static void writeFluidEntryAmountAndId(CompoundTag ct, String normFluid, long targetAmountMb) {
        if (ct.contains("amount")) {
            if (ct.getTagType("amount") == Tag.TAG_LONG) {
                ct.putLong("amount", targetAmountMb);
            } else {
                ct.putInt("amount", (int) Math.min(Integer.MAX_VALUE, targetAmountMb));
            }
        }
        if (ct.contains("Amount")) {
            if (ct.getTagType("Amount") == Tag.TAG_INT) {
                ct.putInt("Amount", (int) Math.min(Integer.MAX_VALUE, targetAmountMb));
            } else {
                ct.putLong("Amount", targetAmountMb);
            }
        }
        if (!normFluid.isEmpty()) {
            if (ct.contains("id", Tag.TAG_STRING)) {
                ct.putString("id", normFluid);
            } else if (ct.contains("Fluid", Tag.TAG_STRING)) {
                ct.putString("Fluid", normFluid);
            } else if (ct.contains("FluidName", Tag.TAG_STRING)) {
                ct.putString("FluidName", normFluid);
            }
        }
    }

    private static void clearFluidEntryCompound(CompoundTag ct) {
        if (ct.contains("amount")) {
            // NeoForge FluidStack.OPTIONAL_CODEC decodes empty CompoundTag {} as FluidStack.EMPTY (amount==0 fails POSITIVE_INT).
            ct.remove("id");
            ct.remove("amount");
            ct.remove("components");
            ct.remove("fluid");
        }
        if (ct.contains("Amount")) {
            if (ct.getTagType("Amount") == Tag.TAG_INT) {
                ct.putInt("Amount", 0);
            } else {
                ct.putLong("Amount", 0L);
            }
            if (ct.contains("Fluid", Tag.TAG_STRING)) {
                ct.putString("Fluid", "minecraft:empty");
            }
            if (ct.contains("FluidName", Tag.TAG_STRING)) {
                ct.putString("FluidName", "minecraft:empty");
            }
            if (ct.contains("id", Tag.TAG_STRING)) {
                ct.putString("id", "minecraft:empty");
            }
        }
    }

    private static long extractTotalAmountFromFluidTag(@Nullable Tag rawTag) {
        if (rawTag == null) return 0L;
        if (rawTag instanceof ListTag list) {
            long sum = 0L;
            for (int i = 0; i < list.size(); i++) {
                sum += extractTotalAmountFromFluidTag(list.get(i));
            }
            return sum;
        }
        if (rawTag instanceof CompoundTag ct) {
            if (isFluidEntryCompound(ct)) {
                return readFluidEntryAmount(ct);
            }
            long sum = 0L;
            for (String key : ct.getAllKeys()) {
                Tag child = ct.get(key);
                if (child instanceof CompoundTag || child instanceof ListTag) {
                    sum += extractTotalAmountFromFluidTag(child);
                }
            }
            return sum;
        }
        return 0L;
    }

    private static void syncRocketPersistedFluidAttachment(Entity rocket, RocketFuelInfo postFuel) {
        // Step 1: Notify native fluidContainer dirty/update hooks if present.
        try {
            Object fluidContainer = resolveNativeRocketFluidContainer(rocket);
            if (fluidContainer != null) {
                invokeEntitySyncMethodSafe(fluidContainer, rocket, "update", "sync", "serialize");
                invokeNoArgSafe(fluidContainer, "update", "sync", "setChanged", "markDirty");
            }
        } catch (Throwable ignored) {
            // Optional container hook
        }

        // Step 2: Drain any excess remaining in Capabilities.FluidHandler.ENTITY.
        try {
            IFluidHandler fh = rocket.getCapability(Capabilities.FluidHandler.ENTITY, null);
            if (fh != null && fh.getTanks() > 0) {
                long capTotal = 0L;
                for (int i = 0; i < fh.getTanks(); i++) {
                    FluidStack fs = fh.getFluidInTank(i);
                    if (!fs.isEmpty()) capTotal += fs.getAmount();
                }
                if (capTotal > postFuel.amountMb()) {
                    int delta = (int) Math.min(Integer.MAX_VALUE, capTotal - postFuel.amountMb());
                    if (delta > 0) {
                        fh.drain(delta, IFluidHandler.FluidAction.EXECUTE);
                    }
                }
            }
        } catch (Throwable ignored) {
            // Optional fluid capability drain
        }

        // Step 3: Verify & synchronize NeoForge persisted attachment neoforge:attachments -> ad_astra:fluids.
        try {
            ResourceLocation attId = ResourceLocation.tryParse("ad_astra:fluids");
            AttachmentType<?> attType = attId != null ? NeoForgeRegistries.ATTACHMENT_TYPES.get(attId) : null;
            if (attType == null) return;

            CompoundTag saved = rocket.saveWithoutId(new CompoundTag());
            CompoundTag attachments = saved.contains("neoforge:attachments", Tag.TAG_COMPOUND)
                ? saved.getCompound("neoforge:attachments")
                : null;
            Tag rawAtt = attachments != null ? attachments.get("ad_astra:fluids") : null;
            long persistedTotal = extractTotalAmountFromFluidTag(rawAtt);
            if (persistedTotal == postFuel.amountMb()) {
                return;
            }

            if (postFuel.amountMb() <= 0L) {
                rocket.removeData(attType);
                CompoundTag verify = rocket.saveWithoutId(new CompoundTag());
                CompoundTag verifyAtts = verify.contains("neoforge:attachments", Tag.TAG_COMPOUND)
                    ? verify.getCompound("neoforge:attachments")
                    : null;
                Tag verifyRaw = verifyAtts != null ? verifyAtts.get("ad_astra:fluids") : null;
                if (verifyRaw != null && extractTotalAmountFromFluidTag(verifyRaw) > 0L) {
                    Tag patchedZero = patchSerializedFluidAttachmentTag(verifyRaw, "", 0L);
                    applyPatchedAttachmentTag(rocket, attType, patchedZero);
                }
            } else if (rawAtt != null) {
                Tag patched = patchSerializedFluidAttachmentTag(rawAtt, postFuel.fluidId(), postFuel.amountMb());
                applyPatchedAttachmentTag(rocket, attType, patched);
            }
        } catch (Throwable t) {
            CurvyMagicMod.LOGGER.debug("AscensionFlightService persisted fluid attachment sync skipped: {}", t.getMessage());
        }
    }

    @SuppressWarnings("unchecked")
    private static void applyPatchedAttachmentTag(Entity rocket, AttachmentType<?> attType, Tag patchedTag) {
        try {
            Object serializer = invokeNoArgSafe(attType, "serializer", "getSerializer");
            if (serializer == null) {
                serializer = getFieldValue(attType, "serializer");
            }
            if (serializer instanceof net.neoforged.neoforge.attachment.IAttachmentSerializer rawSer) {
                Object synced = ((net.neoforged.neoforge.attachment.IAttachmentSerializer<Tag, Object>) rawSer)
                    .read(rocket, patchedTag, rocket.registryAccess());
                if (synced != null) {
                    setAttachmentDataUnchecked(rocket, attType, synced);
                    return;
                }
            }
            if (serializer != null) {
                for (Method m : serializer.getClass().getMethods()) {
                    if ("read".equals(m.getName()) && m.getParameterCount() == 3) {
                        Class<?>[] pts = m.getParameterTypes();
                        if (pts[0].isAssignableFrom(IAttachmentHolder.class) || pts[0].isInstance(rocket)) {
                            if (pts[1].isInstance(patchedTag) && pts[2].isAssignableFrom(HolderLookup.Provider.class)) {
                                m.setAccessible(true);
                                Object synced = m.invoke(serializer, rocket, patchedTag, rocket.registryAccess());
                                if (synced != null) {
                                    setAttachmentDataUnchecked(rocket, attType, synced);
                                    return;
                                }
                            }
                        }
                    }
                }
            }
        } catch (Throwable ignored) {
            // Try INBTSerializable fallback below
        }
        try {
            Object existing = rocket.getData(attType);
            if (existing instanceof net.neoforged.neoforge.common.util.INBTSerializable rawSer) {
                ((net.neoforged.neoforge.common.util.INBTSerializable<Tag>) rawSer)
                    .deserializeNBT(rocket.registryAccess(), patchedTag);
                setAttachmentDataUnchecked(rocket, attType, existing);
                return;
            }
            if (existing != null) {
                for (Method m : existing.getClass().getMethods()) {
                    if ("deserializeNBT".equals(m.getName()) && m.getParameterCount() == 2) {
                        Class<?>[] pts = m.getParameterTypes();
                        if (pts[0].isAssignableFrom(HolderLookup.Provider.class) && pts[1].isInstance(patchedTag)) {
                            m.setAccessible(true);
                            m.invoke(existing, rocket.registryAccess(), patchedTag);
                            setAttachmentDataUnchecked(rocket, attType, existing);
                            return;
                        }
                    }
                }
            }
        } catch (Throwable ignored) {
            // Safe no-op
        }
    }

    @SuppressWarnings("unchecked")
    private static <T> void setAttachmentDataUnchecked(Entity rocket, AttachmentType<T> attType, Object value) {
        rocket.setData(attType, (T) value);
    }

    private static void invokeEntitySyncMethodSafe(Object target, Entity entity, String... names) {
        for (String name : names) {
            for (Method m : target.getClass().getMethods()) {
                if (name.equals(m.getName()) && m.getParameterCount() == 1 && m.getParameterTypes()[0].isInstance(entity)) {
                    try {
                        m.invoke(target, entity);
                        return;
                    } catch (Throwable ignored) {
                        // try next
                    }
                }
            }
        }
    }

    @Nullable
    private static Object resolveNativeRocketFluidContainer(Entity rocket) {
        Object fc = invokeNoArgSafe(rocket, "fluidContainer", "getFluidContainer", "fuelTank", "getTank");
        if (fc != null) return fc;
        fc = getFieldValue(rocket, "fluidContainer");
        if (fc != null) return fc;
        try {
            Class<?> fu = Class.forName("earth.terrarium.adastra.common.utils.FluidUtils");
            for (Method m : fu.getMethods()) {
                if ("getTank".equals(m.getName()) && m.getParameterCount() == 1 && m.getParameterTypes()[0].isInstance(rocket)) {
                    Object tank = m.invoke(null, rocket);
                    if (tank != null) return tank;
                }
            }
        } catch (Throwable ignored) {
            // Optional Ad Astra utility class
        }
        return null;
    }

    @Nullable
    private static RocketFuelInfo readFuelFromEntityCapability(Entity rocket) {
        try {
            IFluidHandler fh = rocket.getCapability(Capabilities.FluidHandler.ENTITY, null);
            if (fh != null && fh.getTanks() > 0) {
                long total = 0L;
                String detectedFluidId = "";
                for (int i = 0; i < fh.getTanks(); i++) {
                    FluidStack fs = fh.getFluidInTank(i);
                    if (!fs.isEmpty()) {
                        total += fs.getAmount();
                        ResourceLocation fid = BuiltInRegistries.FLUID.getKey(fs.getFluid());
                        if (fid != null) detectedFluidId = fid.toString();
                    }
                }
                // P1-R9: Return 0L immediately when tank capability reports empty — NEVER fall back to stale NBT!
                return total > 0L
                    ? new RocketFuelInfo(detectedFluidId.isEmpty() ? AscensionLedgerData.DEFAULT_FUEL_FLUID_ID : detectedFluidId, total)
                    : new RocketFuelInfo("", 0L);
            }
        } catch (Throwable ignored) {
            // Capability unavailable
        }
        return null;
    }

    @Nullable
    private static RocketFuelInfo readFuelFromNativeContainer(Entity rocket) {
        try {
            Object fluidContainer = resolveNativeRocketFluidContainer(rocket);
            if (fluidContainer == null) return null;

            Object firstFluid = invokeNoArgSafe(fluidContainer, "getFirstFluid", "getFluid", "getFluidStack");
            if (firstFluid instanceof FluidStack fs) {
                if (fs.isEmpty() || fs.getAmount() <= 0) {
                    return new RocketFuelInfo("", 0L);
                }
                ResourceLocation fid = BuiltInRegistries.FLUID.getKey(fs.getFluid());
                return new RocketFuelInfo(fid != null ? fid.toString() : AscensionLedgerData.DEFAULT_FUEL_FLUID_ID, fs.getAmount());
            }
            if (firstFluid != null) {
                Object emptyFlag = invokeNoArgSafe(firstFluid, "isEmpty");
                if (Boolean.TRUE.equals(emptyFlag)) {
                    return new RocketFuelInfo("", 0L);
                }
                Object amt = invokeNoArgSafe(firstFluid, "getFluidAmount", "getAmount", "amount");
                if (amt instanceof Number n) {
                    long v = Math.max(0L, n.longValue());
                    return v > 0L
                        ? new RocketFuelInfo(resolveFluidIdFromReflectiveHolder(firstFluid), v)
                        : new RocketFuelInfo("", 0L);
                }
            }
            Object directAmt = invokeNoArgSafe(fluidContainer, "getFluidAmount", "getAmount");
            if (directAmt instanceof Number n) {
                long v = Math.max(0L, n.longValue());
                return v > 0L
                    ? new RocketFuelInfo(AscensionLedgerData.DEFAULT_FUEL_FLUID_ID, v)
                    : new RocketFuelInfo("", 0L);
            }
            Object containerEmpty = invokeNoArgSafe(fluidContainer, "isEmpty");
            if (Boolean.TRUE.equals(containerEmpty)) {
                return new RocketFuelInfo("", 0L);
            }
        } catch (Throwable ignored) {
            // Native container unavailable
        }
        return null;
    }

    /**
     * P1-R9: Reads both {@code Capabilities.FluidHandler.ENTITY} and native {@code fluidContainer}
     * and returns the smaller non-negative reading when both succeed (capturing post-burn 0 mB / 2000 mB
     * accurately even if one side lags behind the other).
     */
    private static RocketFuelInfo readLiveRocketPostBurnFuel(Entity rocket) {
        RocketFuelInfo cap = readFuelFromEntityCapability(rocket);
        RocketFuelInfo nat = readFuelFromNativeContainer(rocket);
        if (cap != null && nat != null) {
            return cap.amountMb() <= nat.amountMb() ? cap : nat;
        }
        if (cap != null) return cap;
        if (nat != null) return nat;
        return readRocketFuelInfoReadOnly(rocket, null);
    }

    private static RocketFuelInfo readRocketFuelInfoReadOnly(Entity rocket, @Nullable CompoundTag cachedNbt) {
        // 1 & 2. Live capability & native container reads (0L is authoritative; never fall back to stale NBT).
        RocketFuelInfo cap = readFuelFromEntityCapability(rocket);
        RocketFuelInfo nat = readFuelFromNativeContainer(rocket);
        if (cap != null && nat != null) {
            return cap.amountMb() <= nat.amountMb() ? cap : nat;
        }
        if (cap != null) return cap;
        if (nat != null) return nat;

        // 3. Entity NBT read-only probe (used only when live capability/container are unavailable).
        try {
            CompoundTag nbt = cachedNbt != null ? cachedNbt : rocket.saveWithoutId(new CompoundTag());
            return extractFuelInfoFromNbt(nbt);
        } catch (Throwable ignored) {
            return new RocketFuelInfo("", 0L);
        }
    }

    private static String resolveFluidIdFromReflectiveHolder(Object holder) {
        try {
            Object fluidObj = invokeNoArgSafe(holder, "getFluid", "fluid");
            if (fluidObj instanceof Fluid f) {
                ResourceLocation rl = BuiltInRegistries.FLUID.getKey(f);
                if (rl != null) return rl.toString();
            }
        } catch (Throwable ignored) {
            // default
        }
        return AscensionLedgerData.DEFAULT_FUEL_FLUID_ID;
    }

    private static void clearRocketInventory(Entity rocket) {
        Container container = resolveRocketContainer(rocket);
        if (container != null) {
            int limit = Math.min(ROCKET_CARGO_SLOTS, container.getContainerSize());
            for (int i = 0; i < limit; i++) {
                container.setItem(i, ItemStack.EMPTY);
            }
            container.setChanged();
            return;
        }

        IItemHandler handler = rocket.getCapability(Capabilities.ItemHandler.ENTITY);
        if (handler instanceof IItemHandlerModifiable mod) {
            int limit = Math.min(ROCKET_CARGO_SLOTS, mod.getSlots());
            for (int i = 0; i < limit; i++) {
                mod.setStackInSlot(i, ItemStack.EMPTY);
            }
        } else if (handler != null) {
            int limit = Math.min(ROCKET_CARGO_SLOTS, handler.getSlots());
            for (int i = 0; i < limit; i++) {
                ItemStack st = handler.getStackInSlot(i);
                if (!st.isEmpty()) {
                    handler.extractItem(i, st.getCount(), false);
                }
            }
        }
    }

    @Nullable
    private static Container resolveRocketContainer(Entity rocket) {
        if (rocket instanceof Container c) return c;
        Object inv = invokeNoArgSafe(rocket, "inventory", "getInventory", "getContainer");
        if (inv instanceof Container c) return c;
        Object fieldInv = getFieldValue(rocket, "inventory");
        if (fieldInv instanceof Container c) return c;
        return null;
    }

    private static void extractItemsFromEntityNbt(HolderLookup.Provider registries, CompoundTag nbt, List<ItemStack> out) {
        String[] keys = new String[]{"Inventory", "Items", "inventory", "items"};
        for (String key : keys) {
            if (!nbt.contains(key, Tag.TAG_LIST)) continue;
            ListTag list = nbt.getList(key, Tag.TAG_COMPOUND);
            int added = 0;
            for (int i = 0; i < list.size() && added < ROCKET_CARGO_SLOTS; i++) {
                ItemStack parsed = ItemStack.parseOptional(registries, list.getCompound(i));
                if (!parsed.isEmpty()) {
                    out.add(parsed);
                    added++;
                }
            }
            if (added > 0) return;
        }
    }

    private static RocketFuelInfo extractFuelInfoFromNbt(CompoundTag nbt) {
        if (nbt.contains("BotariumData", Tag.TAG_COMPOUND)) {
            CompoundTag bd = nbt.getCompound("BotariumData");
            if (bd.contains("StoredFluids", Tag.TAG_LIST)) {
                ListTag fluids = bd.getList("StoredFluids", Tag.TAG_COMPOUND);
                long sum = 0L;
                String fid = AscensionLedgerData.DEFAULT_FUEL_FLUID_ID;
                for (int i = 0; i < fluids.size(); i++) {
                    CompoundTag ft = fluids.getCompound(i);
                    CompoundTag inner = ft.contains("Fluid", Tag.TAG_COMPOUND) ? ft.getCompound("Fluid") : ft;
                    long amt = Math.max(inner.getLong("Amount"), inner.getLong("amount"));
                    if (amt > 0L) {
                        sum += amt;
                        String idCandidate = inner.contains("Fluid", Tag.TAG_STRING)
                            ? inner.getString("Fluid")
                            : (inner.contains("id", Tag.TAG_STRING) ? inner.getString("id") : inner.getString("FluidName"));
                        if (idCandidate != null && !idCandidate.isBlank()) {
                            fid = idCandidate;
                        }
                    }
                }
                if (sum > 0L) return new RocketFuelInfo(fid, sum);
            }
        }
        if (nbt.contains("Fluid", Tag.TAG_COMPOUND)) {
            CompoundTag ft = nbt.getCompound("Fluid");
            long v = Math.max(ft.getLong("Amount"), ft.getLong("amount"));
            if (v > 0L) {
                String fid = ft.contains("id", Tag.TAG_STRING)
                    ? ft.getString("id")
                    : (ft.contains("FluidName", Tag.TAG_STRING) ? ft.getString("FluidName") : AscensionLedgerData.DEFAULT_FUEL_FLUID_ID);
                return new RocketFuelInfo(fid.isBlank() ? AscensionLedgerData.DEFAULT_FUEL_FLUID_ID : fid, v);
            }
        }
        long fallback = Math.max(0L, Math.max(nbt.getLong("Fuel"), nbt.getLong("fuel")));
        return new RocketFuelInfo(AscensionLedgerData.DEFAULT_FUEL_FLUID_ID, fallback);
    }

    // -------------------------------------------------------------------------
    // Space Suit, Oxygen & Heat Armor Validation
    // -------------------------------------------------------------------------
    /**
     * Pure logic validation for a full oxygen chest tank: requires genuine {@code ad_astra:oxygen}
     * (or {@code #ad_astra:oxygen}) fluid and full capacity ({@code amount >= capacity && capacity > 0}).
     */
    public static boolean isValidFullOxygenTank(@Nullable String fluidId, long amount, long capacity) {
        if (fluidId == null || fluidId.isBlank()) return false;
        if (capacity <= 0L || amount < capacity) return false;
        String norm = fluidId.trim().toLowerCase(Locale.ROOT);
        return "ad_astra:oxygen".equals(norm) || "#ad_astra:oxygen".equals(norm);
    }

    private static boolean isOxygenFluidStack(@Nullable FluidStack stack) {
        if (stack == null || stack.isEmpty()) return false;
        if (stack.is(OXYGEN_FLUID_TAG)) return true;
        ResourceLocation id = BuiltInRegistries.FLUID.getKey(stack.getFluid());
        return id != null && "ad_astra:oxygen".equals(id.toString());
    }

    private static SuitCheckResult checkSpaceSuitAndOxygen(
        ServerPlayer player,
        RouteSpec effectiveRoute,
        @Nullable OrbitSpec orbit
    ) {
        boolean needsOxygen = orbit != null ? orbit.needsOxygenSuit() : effectiveRoute.needsOxygenSuit();
        boolean needsNetherite = orbit == null && effectiveRoute.needsNetheriteSuit();
        if (!needsOxygen && !needsNetherite) {
            return new SuitCheckResult(true, true, true, null);
        }

        ItemStack head = player.getItemBySlot(EquipmentSlot.HEAD);
        ItemStack chest = player.getItemBySlot(EquipmentSlot.CHEST);
        ItemStack legs = player.getItemBySlot(EquipmentSlot.LEGS);
        ItemStack feet = player.getItemBySlot(EquipmentSlot.FEET);

        boolean fullSpace = isValidSuitPiece(head, false)
            && isValidSuitPiece(chest, false)
            && isValidSuitPiece(legs, false)
            && isValidSuitPiece(feet, false);
        boolean fullNetherite = isValidSuitPiece(head, true)
            && isValidSuitPiece(chest, true)
            && isValidSuitPiece(legs, true)
            && isValidSuitPiece(feet, true);

        boolean hasFullOxygen = fullSpace && hasFullChestOxygen(chest, player);

        if (needsNetherite) {
            if (!fullNetherite) {
                return new SuitCheckResult(false, hasFullOxygen, false, "需穿戴完整且耐久大于 0 的下界合金宇航服");
            }
            if (!hasFullOxygen) {
                return new SuitCheckResult(false, false, true, "下界合金宇航服未充满氧气");
            }
            return new SuitCheckResult(true, true, true, null);
        }

        if (!fullSpace) {
            return new SuitCheckResult(false, false, fullNetherite, "需穿戴完整且耐久大于 0 的宇航服全套");
        }
        if (!hasFullOxygen) {
            return new SuitCheckResult(false, false, fullNetherite, "宇航服未充满氧气");
        }
        return new SuitCheckResult(true, true, fullNetherite, null);
    }

    private static boolean isValidSuitPiece(ItemStack stack, boolean requireNetheriteOrBetter) {
        if (stack == null || stack.isEmpty()) return false;
        if (stack.isDamageableItem() && stack.getDamageValue() >= stack.getMaxDamage()) {
            return false;
        }
        ResourceLocation key = BuiltInRegistries.ITEM.getKey(stack.getItem());
        if (key == null) return false;
        String id = key.toString().toLowerCase(Locale.ROOT);
        if (requireNetheriteOrBetter) {
            return id.contains("netherite_space_") || id.contains("jet_suit");
        }
        return id.contains("space_helmet")
            || id.contains("space_suit")
            || id.contains("space_pants")
            || id.contains("space_boots")
            || id.contains("netherite_space_")
            || id.contains("jet_suit");
    }

    private static boolean hasFullChestOxygen(ItemStack chest, ServerPlayer player) {
        if (chest == null || chest.isEmpty()) return false;
        if (chest.isDamageableItem() && chest.getDamageValue() >= chest.getMaxDamage()) {
            return false;
        }

        // 1. NeoForge item fluid capability: strictly require genuine oxygen fluid AND full capacity.
        try {
            IFluidHandlerItem fh = chest.getCapability(Capabilities.FluidHandler.ITEM);
            if (fh != null && fh.getTanks() > 0) {
                for (int i = 0; i < fh.getTanks(); i++) {
                    FluidStack fs = fh.getFluidInTank(i);
                    long capacity = fh.getTankCapacity(i);
                    if (isOxygenFluidStack(fs) && capacity > 0L && fs.getAmount() >= capacity) {
                        return true;
                    }
                }
                return false;
            }
        } catch (Throwable ignored) {
            // Fall through to Botarium / Ad Astra reflective inspection
        }

        // 2. Reflective Ad Astra / Botarium FluidApi.ITEM container check (verifies fluid ID + capacity).
        try {
            Object fluidContainer = invokeSingleArgSafe(chest.getItem(), "getFluidContainer", ItemStack.class, chest);
            if (fluidContainer != null) {
                Object firstFluid = invokeNoArgSafe(fluidContainer, "getFirstFluid", "getFluid");
                Object capObj = invokeNoArgSafe(fluidContainer, "getTankCapacity", "getCapacity");
                if (capObj == null) {
                    capObj = invokeSingleArgSafe(fluidContainer, "getTankCapacity", int.class, 0);
                }
                long cap = capObj instanceof Number cn ? cn.longValue() : 0L;
                if (firstFluid != null && cap > 0L) {
                    Object amtObj = invokeNoArgSafe(firstFluid, "getFluidAmount", "getAmount", "amount");
                    long amt = amtObj instanceof Number an ? an.longValue() : 0L;
                    String fid = resolveFluidIdFromReflectiveHolder(firstFluid);
                    return isValidFullOxygenTank(fid, amt, cap);
                }
            }
        } catch (Throwable ignored) {
            // Fail closed
        }
        return false;
    }

    // -------------------------------------------------------------------------
    // Safe Landing Search & Orbital Space Station Material / Platform Handling
    // -------------------------------------------------------------------------
    private static boolean has3x3ChunksLoaded(
        ServerLevel level,
        BlockPos centerFloor,
        @Nullable Set<Long> missingChunkKeys
    ) {
        boolean allLoaded = true;
        for (int dx = -1; dx <= 1; dx++) {
            for (int dz = -1; dz <= 1; dz++) {
                int cx = (centerFloor.getX() + dx) >> 4;
                int cz = (centerFloor.getZ() + dz) >> 4;
                if (!level.hasChunk(cx, cz)) {
                    allLoaded = false;
                    if (missingChunkKeys != null) {
                        missingChunkKeys.add(ChunkPos.asLong(cx, cz));
                    }
                }
            }
        }
        return allLoaded;
    }

    @Nullable
    private static BlockPos presearchSafeLandingPos(
        ServerLevel targetLevel,
        String targetDim,
        BlockPos originPos,
        @Nullable ServerPlayer player
    ) {
        return presearchSafeLandingPosNonBlocking(targetLevel, targetDim, originPos, player, null);
    }

    /**
     * P2 pure candidate filter shared by Nether and surface planet pre-search:
     * candidate landing positions MUST be within world border, satisfy {@code mayInteract},
     * and pass solid non-hazard floor + headroom checks.
     */
    public static boolean isPresearchCandidateAllowed(
        boolean withinWorldBorder,
        boolean mayInteract,
        boolean solidAndHeadroomOk
    ) {
        return withinWorldBorder && mayInteract && solidAndHeadroomOk;
    }

    @Nullable
    private static BlockPos presearchSafeLandingPosNonBlocking(
        ServerLevel targetLevel,
        String targetDim,
        BlockPos originPos,
        @Nullable ServerPlayer player,
        @Nullable Set<Long> missingChunkKeys
    ) {
        if ("minecraft:the_nether".equals(targetDim)) {
            BlockPos center = new BlockPos(originPos.getX() / 8, 64, originPos.getZ() / 8);
            BlockPos found = searchNetherSafeFloorNonBlocking(targetLevel, center, 48, player, missingChunkKeys);
            if (found != null) return found;
            return searchNetherSafeFloorNonBlocking(targetLevel, new BlockPos(0, 64, 0), 48, player, missingChunkKeys);
        }

        if ("minecraft:the_end".equals(targetDim)) {
            EndDragonFight fight = targetLevel.getDragonFight();
            boolean dragonDefeated = fight != null && fight.hasPreviouslyKilledDragon();
            if (dragonDefeated) {
                BlockPos outer = searchEndOuterSafeFloorNonBlocking(targetLevel, new BlockPos(1000, 64, 0), 32, missingChunkKeys);
                if (outer != null && isSafeLandingSpot(targetLevel, outer, targetDim, player)) return outer;
            }
            BlockPos defaultEnd = new BlockPos(100, 49, 0);
            if (targetLevel.getWorldBorder().isWithinBounds(defaultEnd)) {
                if (has3x3ChunksLoaded(targetLevel, defaultEnd, missingChunkKeys)
                    && isSafeLandingSpot(targetLevel, defaultEnd, targetDim, player)) {
                    return defaultEnd;
                }
            }
            BlockPos nearEnd = searchEndOuterSafeFloorNonBlocking(targetLevel, defaultEnd, 24, missingChunkKeys);
            if (nearEnd != null && isSafeLandingSpot(targetLevel, nearEnd, targetDim, player)) {
                return nearEnd;
            }
            return null;
        }

        // Ad Astra surface planets: non-blocking heightmap scan with world border + player mayInteract verification.
        int baseX = originPos.getX();
        int baseZ = originPos.getZ();
        int[] offsets = new int[]{0, 4, -4, 8, -8, 16, -16};
        for (int dx : offsets) {
            for (int dz : offsets) {
                int x = baseX + dx;
                int z = baseZ + dz;
                if (!targetLevel.getWorldBorder().isWithinBounds(x, z)) continue;
                int cx = x >> 4;
                int cz = z >> 4;
                if (!targetLevel.hasChunk(cx, cz)) {
                    if (missingChunkKeys != null) {
                        missingChunkKeys.add(ChunkPos.asLong(cx, cz));
                    }
                    continue;
                }
                int y = targetLevel.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, x, z);
                int floorY = Math.max(targetLevel.getMinBuildHeight() + 2, y - 1);
                BlockPos floorPos = new BlockPos(x, floorY, z);
                boolean inBorder = targetLevel.getWorldBorder().isWithinBounds(floorPos);
                boolean canInteract = player == null || targetLevel.mayInteract(player, floorPos);
                if (isPresearchCandidateAllowed(inBorder, canInteract,
                        isSolidNonHazard(targetLevel, floorPos) && hasHeadroom(targetLevel, floorPos, 3))) {
                    return floorPos;
                }
            }
        }
        return null;
    }

    @Nullable
    private static BlockPos searchNetherSafeFloorNonBlocking(
        ServerLevel nether,
        BlockPos center,
        int radius,
        @Nullable ServerPlayer player,
        @Nullable Set<Long> missingChunkKeys
    ) {
        int maxY = Math.min(118, nether.getMaxBuildHeight() - 8);
        int minY = Math.max(32, nether.getMinBuildHeight() + 6);
        for (int r = 0; r <= radius; r += 4) {
            for (int dx = -r; dx <= r; dx += 4) {
                for (int dz = -r; dz <= r; dz += 4) {
                    if (r > 0 && Math.abs(dx) != r && Math.abs(dz) != r) continue;
                    int x = center.getX() + dx;
                    int z = center.getZ() + dz;
                    if (!nether.getWorldBorder().isWithinBounds(x, z)) continue;
                    BlockPos probe = new BlockPos(x, minY, z);
                    if (!has3x3ChunksLoaded(nether, probe, missingChunkKeys)) {
                        continue;
                    }
                    for (int y = maxY; y >= minY; y--) {
                        BlockPos candidate = new BlockPos(x, y, z);
                        boolean inBorder = nether.getWorldBorder().isWithinBounds(candidate);
                        boolean canInteract = player == null || nether.mayInteract(player, candidate);
                        if (isPresearchCandidateAllowed(inBorder, canInteract,
                                hasSolid3x3FloorAndHeadroom(nether, candidate, 3))) {
                            return candidate;
                        }
                    }
                }
            }
        }
        return null;
    }

    @Nullable
    private static BlockPos searchEndOuterSafeFloorNonBlocking(
        ServerLevel endLevel,
        BlockPos center,
        int radius,
        @Nullable Set<Long> missingChunkKeys
    ) {
        for (int r = 0; r <= radius; r += 4) {
            for (int dx = -r; dx <= r; dx += 4) {
                for (int dz = -r; dz <= r; dz += 4) {
                    if (r > 0 && Math.abs(dx) != r && Math.abs(dz) != r) continue;
                    int x = center.getX() + dx;
                    int z = center.getZ() + dz;
                    BlockPos probe = new BlockPos(x, 64, z);
                    if (!has3x3ChunksLoaded(endLevel, probe, missingChunkKeys)) {
                        continue;
                    }
                    int y = endLevel.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, x, z) - 1;
                    if (y < 40) continue;
                    BlockPos candidate = new BlockPos(x, y, z);
                    if (hasSolid3x3FloorAndHeadroom(endLevel, candidate, 3)) {
                        return candidate;
                    }
                }
            }
        }
        return null;
    }

    @Nullable
    private static BlockPos findExistingOrbitalStation(ServerLevel orbitLevel, BlockPos anchor) {
        return findExistingOrbitalStationNonBlocking(orbitLevel, anchor, null, null);
    }

    @Nullable
    private static BlockPos findExistingOrbitalStation(
        ServerLevel orbitLevel,
        BlockPos anchor,
        @Nullable ServerPlayer player
    ) {
        return findExistingOrbitalStationNonBlocking(orbitLevel, anchor, player, null);
    }

    @Nullable
    private static BlockPos findExistingOrbitalStationNonBlocking(
        ServerLevel orbitLevel,
        BlockPos anchor,
        @Nullable ServerPlayer player,
        @Nullable Set<Long> missingChunkKeys
    ) {
        int baseX = anchor.getX();
        int baseZ = anchor.getZ();
        int minY = Math.max(orbitLevel.getMinBuildHeight() + 4, ORBIT_PLATFORM_Y - 24);
        int maxY = Math.min(orbitLevel.getMaxBuildHeight() - 6, ORBIT_PLATFORM_Y + 24);

        for (int r = 0; r <= 24; r += 2) {
            for (int dx = -r; dx <= r; dx += 2) {
                for (int dz = -r; dz <= r; dz += 2) {
                    if (r > 0 && Math.abs(dx) != r && Math.abs(dz) != r) continue;
                    int x = baseX + dx;
                    int z = baseZ + dz;
                    BlockPos probe = new BlockPos(x, ORBIT_PLATFORM_Y, z);
                    if (!has3x3ChunksLoaded(orbitLevel, probe, missingChunkKeys)) {
                        continue;
                    }
                    for (int y = maxY; y >= minY; y--) {
                        BlockPos pos = new BlockPos(x, y, z);
                        if (isSafeOrbitStandSpotNonBlocking(orbitLevel, pos, player, missingChunkKeys)) {
                            return pos;
                        }
                    }
                }
            }
        }
        return null;
    }

    private static boolean isSafeOrbitStandSpot(ServerLevel orbitLevel, BlockPos floorPos) {
        return isSafeOrbitStandSpotNonBlocking(orbitLevel, floorPos, null, null);
    }

    private static boolean isSafeOrbitStandSpot(
        ServerLevel orbitLevel,
        BlockPos floorPos,
        @Nullable ServerPlayer player
    ) {
        return isSafeOrbitStandSpotNonBlocking(orbitLevel, floorPos, player, null);
    }

    private static boolean isSafeOrbitStandSpotNonBlocking(
        ServerLevel orbitLevel,
        BlockPos floorPos,
        @Nullable ServerPlayer player,
        @Nullable Set<Long> missingChunkKeys
    ) {
        if (!orbitLevel.getWorldBorder().isWithinBounds(floorPos)) return false;
        if (player != null && !orbitLevel.mayInteract(player, floorPos)) return false;
        if (!has3x3ChunksLoaded(orbitLevel, floorPos, missingChunkKeys)) {
            return false;
        }
        return hasSolid3x3FloorAndHeadroom(orbitLevel, floorPos, 3);
    }

    @Nullable
    private static BlockPos findNonDestructiveOrbitBuildPos(
        ServerLevel orbitLevel,
        BlockPos preferred,
        @Nullable ServerPlayer player
    ) {
        return findNonDestructiveOrbitBuildPosNonBlocking(orbitLevel, preferred, player, null);
    }

    @Nullable
    private static BlockPos findNonDestructiveOrbitBuildPosNonBlocking(
        ServerLevel orbitLevel,
        BlockPos preferred,
        @Nullable ServerPlayer player,
        @Nullable Set<Long> missingChunkKeys
    ) {
        int[] offsets = new int[]{0, 16, -16, 32, -32, 48, -48};
        for (int dx : offsets) {
            for (int dz : offsets) {
                BlockPos candidate = new BlockPos(preferred.getX() + dx, ORBIT_PLATFORM_Y, preferred.getZ() + dz);
                if (!orbitLevel.getWorldBorder().isWithinBounds(candidate)) continue;
                if (isOrbitBuildVolumeClearNonBlocking(orbitLevel, candidate, player, missingChunkKeys)) {
                    return candidate;
                }
            }
        }
        return null;
    }

    private static boolean isOrbitBuildVolumeClearNonBlocking(
        ServerLevel orbitLevel,
        BlockPos centerFloor,
        @Nullable ServerPlayer player,
        @Nullable Set<Long> missingChunkKeys
    ) {
        for (int dx = -3; dx <= 3; dx++) {
            for (int dz = -3; dz <= 3; dz++) {
                BlockPos base = centerFloor.offset(dx, 0, dz);
                if (!orbitLevel.getWorldBorder().isWithinBounds(base)) return false;
                if (player != null && !orbitLevel.mayInteract(player, base)) return false;
                int cx = base.getX() >> 4;
                int cz = base.getZ() >> 4;
                if (!orbitLevel.hasChunk(cx, cz)) {
                    if (missingChunkKeys != null) {
                        missingChunkKeys.add(ChunkPos.asLong(cx, cz));
                    }
                    return false;
                }
                for (int dy = 0; dy <= 4; dy++) {
                    BlockState st = orbitLevel.getBlockState(base.above(dy));
                    if (!st.isAir()) {
                        return false;
                    }
                }
            }
        }
        return true;
    }

    private static boolean isSafeLandingSpot(
        ServerLevel level,
        BlockPos floorPos,
        String targetDim,
        @Nullable ServerPlayer player
    ) {
        if (!level.getWorldBorder().isWithinBounds(floorPos)) return false;
        if (player != null && !level.mayInteract(player, floorPos)) return false;
        if ("minecraft:the_nether".equals(targetDim)) {
            return floorPos.getY() < 120 && hasSolid3x3FloorAndHeadroom(level, floorPos, 3);
        }
        if ("minecraft:the_end".equals(targetDim)) {
            // P1-3: Strictly require real solid 3x3 floor + 3-block headroom; never unconditionally trust (100,49,0).
            return hasSolid3x3FloorAndHeadroom(level, floorPos, 3);
        }
        return isSolidNonHazard(level, floorPos) && hasHeadroom(level, floorPos, 3);
    }

    private static boolean hasSolid3x3FloorAndHeadroom(ServerLevel level, BlockPos centerFloor, int headroom) {
        for (int dx = -1; dx <= 1; dx++) {
            for (int dz = -1; dz <= 1; dz++) {
                BlockPos p = centerFloor.offset(dx, 0, dz);
                if (!isSolidNonHazard(level, p)) return false;
            }
        }
        return hasHeadroom(level, centerFloor, headroom);
    }

    private static boolean isSolidNonHazard(ServerLevel level, BlockPos pos) {
        BlockState state = level.getBlockState(pos);
        if (state.isAir() || !state.getFluidState().isEmpty()) return false;
        if (state.is(Blocks.LAVA) || state.is(Blocks.FIRE) || state.is(Blocks.SOUL_FIRE)
            || state.is(Blocks.MAGMA_BLOCK) || state.is(Blocks.CACTUS) || state.is(Blocks.POWDER_SNOW)) {
            return false;
        }
        return !state.getCollisionShape(level, pos).isEmpty();
    }

    private static boolean hasHeadroom(ServerLevel level, BlockPos floorPos, int height) {
        for (int dy = 1; dy <= height; dy++) {
            BlockPos p = floorPos.above(dy);
            BlockState s = level.getBlockState(p);
            if (!s.getFluidState().isEmpty()) return false;
            if (!s.getCollisionShape(level, p).isEmpty()) return false;
        }
        return true;
    }

    private static void ensureEndOrNetherPadReady(
        ServerLevel level,
        BlockPos floorPos,
        String targetDim,
        @Nullable ServerPlayer player
    ) {
        // P1-3: Strictly non-destructive — never delete existing player builds or solid blocks.
        if ("minecraft:the_end".equals(targetDim)
            && level.getWorldBorder().isWithinBounds(floorPos)
            && (player == null || level.mayInteract(player, floorPos))) {
            if (hasSolid3x3FloorAndHeadroom(level, floorPos, 3)) {
                return;
            }
            // Only fill empty air/fluid floor gaps if headroom is already clear.
            if (hasHeadroom(level, floorPos, 3)) {
                for (int dx = -1; dx <= 1; dx++) {
                    for (int dz = -1; dz <= 1; dz++) {
                        BlockPos floor = floorPos.offset(dx, 0, dz);
                        BlockState curFloor = level.getBlockState(floor);
                        if (curFloor.isAir() || !curFloor.getFluidState().isEmpty()) {
                            level.setBlockAndUpdate(floor, Blocks.OBSIDIAN.defaultBlockState());
                        }
                    }
                }
            }
        }
    }

    private static List<BlockPos> buildOrbitalStationPlatformCapturing(
        ServerLevel orbitLevel,
        BlockPos centerFloor,
        @Nullable ServerPlayer player
    ) {
        Block plating = BuiltInRegistries.BLOCK.getOptional(ResourceLocation.tryParse("ad_astra:iron_plating"))
            .orElse(Blocks.IRON_BLOCK);
        BlockState floorState = plating.defaultBlockState();
        BlockState lightState = Blocks.SEA_LANTERN.defaultBlockState();
        List<BlockPos> placed = new ArrayList<>();

        for (int dx = -3; dx <= 3; dx++) {
            for (int dz = -3; dz <= 3; dz++) {
                BlockPos p = centerFloor.offset(dx, 0, dz);
                if (!orbitLevel.getWorldBorder().isWithinBounds(p)) continue;
                if (player != null && !orbitLevel.mayInteract(player, p)) continue;
                if (!orbitLevel.getBlockState(p).isAir()) continue;
                boolean corner = Math.abs(dx) == 3 && Math.abs(dz) == 3;
                if (orbitLevel.setBlockAndUpdate(p, corner ? lightState : floorState)) {
                    placed.add(p.immutable());
                }
            }
        }
        return placed;
    }

    private static void rollbackOrbitalStationBuild(
        ServerLevel orbitLevel,
        List<BlockPos> placedBlocks,
        ServerPlayer player,
        List<ItemStack> consumedMaterials,
        VoyageRecord voyage,
        AscensionLedgerData ledger
    ) {
        for (BlockPos p : placedBlocks) {
            orbitLevel.setBlockAndUpdate(p, Blocks.AIR.defaultBlockState());
        }
        for (ItemStack mat : consumedMaterials) {
            if (mat != null && !mat.isEmpty()) {
                giveOrDrop(player, mat.copy());
            }
        }
        voyage.stationBuildCommitted = false;
        ledger.setDirty();
    }

    @Nullable
    private static String checkStationMaterialsAvailable(
        Map<String, Integer> required,
        ServerPlayer player,
        List<ItemStack> rocketCargo
    ) {
        for (Map.Entry<String, Integer> entry : required.entrySet()) {
            String itemId = entry.getKey();
            int needed = entry.getValue();
            int have = countItemInPlayerAndCargo(player, rocketCargo, itemId);
            if (have < needed) {
                return itemId + " x" + (needed - have);
            }
        }
        return null;
    }

    private static int countItemInPlayerAndCargo(ServerPlayer player, List<ItemStack> cargo, String itemId) {
        int count = 0;
        for (int i = 0; i < player.getInventory().getContainerSize(); i++) {
            ItemStack st = player.getInventory().getItem(i);
            if (matchesItemId(st, itemId)) count += st.getCount();
        }
        for (ItemStack st : cargo) {
            if (matchesItemId(st, itemId)) count += st.getCount();
        }
        return count;
    }

    private static List<ItemStack> consumeStationMaterialsCapturing(
        ServerLevel level,
        Entity rocket,
        ServerPlayer player,
        Map<String, Integer> required
    ) {
        List<ItemStack> captured = new ArrayList<>();
        Container rocketContainer = resolveRocketContainer(rocket);
        IItemHandler rocketHandler = rocketContainer == null ? rocket.getCapability(Capabilities.ItemHandler.ENTITY) : null;

        for (Map.Entry<String, Integer> entry : required.entrySet()) {
            String itemId = entry.getKey();
            int remain = entry.getValue();

            // Deduct from rocket cargo first.
            if (rocketContainer != null) {
                int limit = Math.min(ROCKET_CARGO_SLOTS, rocketContainer.getContainerSize());
                for (int i = 0; i < limit && remain > 0; i++) {
                    ItemStack st = rocketContainer.getItem(i);
                    if (matchesItemId(st, itemId)) {
                        int take = Math.min(remain, st.getCount());
                        captured.add(st.copyWithCount(take));
                        st.shrink(take);
                        if (st.isEmpty()) rocketContainer.setItem(i, ItemStack.EMPTY);
                        remain -= take;
                    }
                }
                rocketContainer.setChanged();
            } else if (rocketHandler != null) {
                int limit = Math.min(ROCKET_CARGO_SLOTS, rocketHandler.getSlots());
                for (int i = 0; i < limit && remain > 0; i++) {
                    ItemStack st = rocketHandler.getStackInSlot(i);
                    if (matchesItemId(st, itemId)) {
                        int take = Math.min(remain, st.getCount());
                        ItemStack extracted = rocketHandler.extractItem(i, take, false);
                        if (!extracted.isEmpty()) {
                            captured.add(extracted.copy());
                            remain -= extracted.getCount();
                        }
                    }
                }
            }

            // Deduct remaining from player inventory.
            for (int i = 0; i < player.getInventory().getContainerSize() && remain > 0; i++) {
                ItemStack st = player.getInventory().getItem(i);
                if (matchesItemId(st, itemId)) {
                    int take = Math.min(remain, st.getCount());
                    captured.add(st.copyWithCount(take));
                    st.shrink(take);
                    remain -= take;
                }
            }
        }
        return captured;
    }

    // -------------------------------------------------------------------------
    // Recovery Pod Marker, Cargo Delivery & FTB Quests Reflection Sync
    // -------------------------------------------------------------------------
    private static boolean spawnRecoveryPodMarker(
        ServerLevel level,
        BlockPos landingPos,
        UUID ownerUuid,
        String voyageId
    ) {
        double x = landingPos.getX() + 0.5;
        double y = landingPos.getY() + 1.0;
        double z = landingPos.getZ() + 0.5;

        // Try spawning native Ad Astra lander if registered, otherwise fall back to tagged marker.
        Entity spawned = null;
        ResourceLocation landerRl = ResourceLocation.tryParse("ad_astra:lander");
        if (landerRl != null && BuiltInRegistries.ENTITY_TYPE.containsKey(landerRl)) {
            EntityType<?> landerType = BuiltInRegistries.ENTITY_TYPE.get(landerRl);
            try {
                Entity e = landerType.create(level);
                if (e != null) {
                    e.setPos(x, y, z);
                    e.setDeltaMovement(Vec3.ZERO);
                    e.setNoGravity(false);
                    spawned = e;
                }
            } catch (Throwable ignored) {
                spawned = null;
            }
        }

        if (spawned == null) {
            ArmorStand stand = new ArmorStand(level, x, y, z);
            stand.setCustomName(Component.literal("§b维度回收舱"));
            stand.setCustomNameVisible(true);
            stand.setInvulnerable(true);
            stand.setNoGravity(true);
            spawned = stand;
        }

        spawned.addTag(RECOVERY_POD_TAG);
        spawned.addTag(RECOVERY_OWNER_PREFIX + ownerUuid);
        spawned.addTag(RECOVERY_VOYAGE_PREFIX + voyageId);
        return level.addFreshEntity(spawned);
    }

    private static void removeRecoveryPodMarkers(
        ServerLevel level,
        BlockPos landingPos,
        UUID ownerUuid,
        String voyageId
    ) {
        AABB box = new AABB(landingPos).inflate(16.0);
        String ownerTag = RECOVERY_OWNER_PREFIX + ownerUuid;
        String voyageTag = RECOVERY_VOYAGE_PREFIX + voyageId;
        for (Entity e : level.getEntitiesOfClass(Entity.class, box)) {
            Set<String> tags = e.getTags();
            if (tags.contains(RECOVERY_POD_TAG) && (tags.contains(voyageTag) || tags.contains(ownerTag))) {
                e.discard();
            }
        }
    }

    /**
     * P1-4: Strictly verifies that the target entity is a CMNH recovery pod owned by
     * {@code playerUuid} and bound to {@code expectedVoyageId}. Never matches untagged native landers.
     */
    private static boolean isVerifiedRecoveryPodForVoyage(Entity target, UUID playerUuid, String expectedVoyageId) {
        if (target == null || playerUuid == null || expectedVoyageId == null || expectedVoyageId.isEmpty()) {
            return false;
        }
        Set<String> tags = target.getTags();
        return tags.contains(RECOVERY_POD_TAG)
            && tags.contains(RECOVERY_OWNER_PREFIX + playerUuid)
            && tags.contains(RECOVERY_VOYAGE_PREFIX + expectedVoyageId);
    }

    private static boolean isRecoveryBeaconBlock(String blockId) {
        return AscensionConstants.LAUNCH_PAD_ID.equals(blockId)
            || "ad_astra:iron_plating".equals(blockId)
            || "minecraft:obsidian".equals(blockId);
    }

    public static ItemStack buildRocketStackWithFuel(
        String rocketItemId,
        @Nullable String fuelFluidId,
        long remainingFuelMb
    ) {
        ItemStack rocketStack = createItemStack(rocketItemId, 1);
        if (rocketStack.isEmpty() || remainingFuelMb <= 0L) {
            return rocketStack;
        }
        return writeFuelToRocketStack(rocketStack, fuelFluidId, remainingFuelMb);
    }

    /**
     * Writes remaining rocket fuel back onto a RocketItem stack using native NeoForge
     * {@code Capabilities.FluidHandler.ITEM} or Botarium/Ad Astra {@code FluidApi.ITEM}
     * (never writing dead custom NBT keys).
     */
    private static ItemStack writeFuelToRocketStack(
        ItemStack rocketStack,
        @Nullable String fuelFluidId,
        long remainingFuelMb
    ) {
        if (rocketStack == null || rocketStack.isEmpty() || remainingFuelMb <= 0L) {
            return rocketStack;
        }
        String resolvedId = (fuelFluidId == null || fuelFluidId.isBlank())
            ? AscensionLedgerData.DEFAULT_FUEL_FLUID_ID
            : fuelFluidId.trim();
        ResourceLocation fluidRl = ResourceLocation.tryParse(resolvedId);
        Fluid fluid = fluidRl != null ? BuiltInRegistries.FLUID.getOptional(fluidRl).orElse(null) : null;
        if (fluid == null) {
            ResourceLocation fallbackRl = ResourceLocation.tryParse(AscensionLedgerData.DEFAULT_FUEL_FLUID_ID);
            fluid = fallbackRl != null ? BuiltInRegistries.FLUID.getOptional(fallbackRl).orElse(null) : null;
        }
        if (fluid == null) {
            return rocketStack;
        }

        int fillMb = (int) Math.min(Integer.MAX_VALUE, remainingFuelMb);

        // 1. Standard NeoForge IFluidHandlerItem capability (backed by Ad Astra / Botarium FluidApi.ITEM).
        try {
            IFluidHandlerItem fh = rocketStack.getCapability(Capabilities.FluidHandler.ITEM);
            if (fh != null) {
                FluidStack toFill = new FluidStack(fluid, fillMb);
                int filled = fh.fill(toFill, IFluidHandler.FluidAction.EXECUTE);
                if (filled > 0) {
                    return fh.getContainer();
                }
            }
        } catch (Throwable ignored) {
            // Fall through to Botarium FluidApi.ITEM reflection
        }

        // 2. Reflective Botarium FluidApi.ITEM fallback.
        try {
            Class<?> holderCls = Class.forName("earth.terrarium.botarium.common.fluid.base.FluidHolder");
            Method ofMethod = holderCls.getMethod("of", Fluid.class, long.class);
            Object fluidHolder = ofMethod.invoke(null, fluid, remainingFuelMb);

            Object container = invokeSingleArgSafe(rocketStack.getItem(), "getFluidContainer", ItemStack.class, rocketStack);
            if (container != null && fluidHolder != null) {
                Method insert = container.getClass().getMethod("insertFluid", holderCls, boolean.class);
                insert.invoke(container, fluidHolder, false);
                Object updatedStack = invokeNoArgSafe(container, "getContainerItem", "getItemStack");
                if (updatedStack instanceof ItemStack st && !st.isEmpty()) {
                    return st;
                }
            }
        } catch (Throwable ignored) {
            // Optional mod API unavailable in offline JVM tests
        }
        return rocketStack;
    }

    private static boolean tryInsertEntireStack(ServerPlayer player, ItemStack stack) {
        if (stack == null || stack.isEmpty()) return true;
        if (player.getInventory().getSlotWithRemainingSpace(stack) < 0
            && player.getInventory().getFreeSlot() < 0) {
            return false;
        }
        ItemStack copy = stack.copy();
        if (player.getInventory().add(copy) && copy.isEmpty()) {
            return true;
        }
        return false;
    }

    private static ListTag deliverRocketAndCargoBatched(
        ServerLevel level,
        ServerPlayer player,
        String rocketItemId,
        @Nullable String fuelFluidId,
        long remainingFuelMb,
        @Nullable CompoundTag cargoTag
    ) {
        ListTag overflow = new ListTag();
        ItemStack rocketStack = buildRocketStackWithFuel(rocketItemId, fuelFluidId, remainingFuelMb);
        if (!rocketStack.isEmpty() && !tryInsertEntireStack(player, rocketStack)) {
            Tag saved = rocketStack.saveOptional(level.registryAccess());
            if (saved instanceof CompoundTag ct && !ct.isEmpty()) {
                overflow.add(ct);
            }
        }

        if (cargoTag != null && !cargoTag.isEmpty()) {
            ListTag list = cargoTag.contains("Items", Tag.TAG_LIST)
                ? cargoTag.getList("Items", Tag.TAG_COMPOUND)
                : cargoTag.getList("Slots", Tag.TAG_COMPOUND);
            for (int i = 0; i < list.size(); i++) {
                ItemStack st = ItemStack.parseOptional(level.registryAccess(), list.getCompound(i));
                if (st.isEmpty()) continue;
                ItemStack work = st.copy();
                player.getInventory().add(work);
                if (!work.isEmpty()) {
                    Tag saved = work.saveOptional(level.registryAccess());
                    if (saved instanceof CompoundTag ct && !ct.isEmpty()) {
                        overflow.add(ct);
                    }
                }
            }
        }
        return overflow;
    }

    private static void recordAndSyncFirstIgnitionPart(
        AscensionLedgerData ledger,
        ServerPlayer player,
        @Nullable UUID teamUuid,
        String partKey
    ) {
        ledger.recordFirstIgnitionPart(player.getUUID(), teamUuid, partKey);
        long taskId = resolveFirstIgnitionTaskId(partKey);
        if (taskId != 0L) {
            syncFtbTaskOnlyByHexId(teamUuid != null ? teamUuid : player.getUUID(), taskId);
        }
    }

    private static void syncFirstIgnitionPartsToFtb(@Nullable UUID lookupUuid, Set<String> parts) {
        if (lookupUuid == null || parts == null || parts.isEmpty()) return;
        for (String part : parts) {
            long taskId = resolveFirstIgnitionTaskId(part);
            if (taskId != 0L) {
                syncFtbTaskOnlyByHexId(lookupUuid, taskId);
            }
        }
    }

    private static long resolveFirstIgnitionTaskId(@Nullable String partKey) {
        if (partKey == null) return 0L;
        return switch (partKey.trim().toLowerCase(Locale.ROOT)) {
            case AscensionLedgerData.FIRST_IGNITION_PART_ROCKET -> TASK_ID_FIRST_IGNITION_ROCKET;
            case AscensionLedgerData.FIRST_IGNITION_PART_FUEL -> TASK_ID_FIRST_IGNITION_FUEL;
            case AscensionLedgerData.FIRST_IGNITION_PART_EYE -> TASK_ID_FIRST_IGNITION_EYE;
            default -> 0L;
        };
    }

    private static void syncFtbQuestsProgress(
        ServerPlayer player,
        @Nullable UUID teamUuid,
        String markerKey,
        boolean isNasaCert
    ) {
        UUID lookupUuid = teamUuid != null ? teamUuid : player.getUUID();
        syncFtbQuestsProgressByUuid(lookupUuid, markerKey, isNasaCert);
    }

    private static void syncFtbQuestsProgressByUuid(
        @Nullable UUID lookupUuid,
        String markerKey,
        boolean isNasaCert
    ) {
        if (lookupUuid == null) return;
        try {
            Class<?> serverFileCls = Class.forName("dev.ftb.mods.ftbquests.quest.ServerQuestFile");
            Field instanceField = serverFileCls.getField("INSTANCE");
            Object questFile = instanceField.get(null);
            if (questFile == null) return;

            Object teamData = invokeSingleArgSafe(questFile, "getNullableTeamData", UUID.class, lookupUuid);
            if (teamData == null) {
                teamData = invokeSingleArgSafe(questFile, "getOrCreateTeamData", UUID.class, lookupUuid);
            }
            if (teamData == null) return;

            Object allTasksObj = invokeNoArgSafe(questFile, "getAllTasks");
            if (!(allTasksObj instanceof Collection<?> tasks)) return;

            Method getProgress = null;
            Method setProgress = null;
            Method setCompleted = null;
            for (Method m : teamData.getClass().getMethods()) {
                if ("getProgress".equals(m.getName()) && m.getParameterCount() == 1) getProgress = m;
                else if ("setProgress".equals(m.getName()) && m.getParameterCount() == 2) setProgress = m;
                else if ("setCompleted".equals(m.getName()) && m.getParameterCount() == 2
                    && m.getParameterTypes()[0] == long.class) {
                    setCompleted = m;
                }
            }
            if (setProgress == null) return;

            boolean changed = false;
            for (Object task : tasks) {
                if (task == null) continue;
                boolean matched = false;
                Object tagsObj = invokeNoArgSafe(task, "getTags");
                if (tagsObj instanceof Collection<?> tags) {
                    for (Object t : tags) {
                        String ts = String.valueOf(t);
                        if (markerKey.equals(ts) || ("cmnh:visit:" + markerKey).equals(ts)) {
                            matched = true;
                            break;
                        }
                    }
                }
                if (!matched && !isNasaCert && task.getClass().getSimpleName().contains("DimensionTask")) {
                    Object dimField = getFieldValue(task, "dimension");
                    if (dimField instanceof ResourceKey<?> rk && markerKey.equals(rk.location().toString())) {
                        matched = true;
                    }
                }
                if (!matched) continue;

                Object maxObj = invokeNoArgSafe(task, "getMaxProgress");
                long maxProg = maxObj instanceof Number n ? Math.max(1L, n.longValue()) : 1L;
                long curProg = 0L;
                if (getProgress != null) {
                    Object curObj = getProgress.invoke(teamData, task);
                    if (curObj instanceof Number n) curProg = n.longValue();
                }
                if (curProg < maxProg) {
                    setProgress.invoke(teamData, task, maxProg);
                    if (setCompleted != null) {
                        Object idObj = getFieldValue(task, "id");
                        if (idObj instanceof Long taskId) {
                            setCompleted.invoke(teamData, taskId, new Date());
                        }
                    }
                    changed = true;
                }
            }
            if (changed) {
                invokeNoArgSafe(teamData, "clearCachedProgress");
                invokeNoArgSafe(teamData, "markDirty");
            }
        } catch (Throwable t) {
            CurvyMagicMod.LOGGER.debug("AscensionFlightService FTB Quests sync skipped: {}", t.getMessage());
        }
    }

    /**
     * P1-1: Completes a single FTB Quests subtask by 64-bit hex ID without forcing sibling tasks
     * or the parent quest.
     */
    private static void syncFtbTaskOnlyByHexId(@Nullable UUID lookupUuid, long taskHexId) {
        if (lookupUuid == null || taskHexId == 0L) return;
        try {
            Class<?> serverFileCls = Class.forName("dev.ftb.mods.ftbquests.quest.ServerQuestFile");
            Field instanceField = serverFileCls.getField("INSTANCE");
            Object questFile = instanceField.get(null);
            if (questFile == null) return;

            Object teamData = invokeSingleArgSafe(questFile, "getNullableTeamData", UUID.class, lookupUuid);
            if (teamData == null) {
                teamData = invokeSingleArgSafe(questFile, "getOrCreateTeamData", UUID.class, lookupUuid);
            }
            if (teamData == null) return;

            Object task = invokeSingleArgSafe(questFile, "getTask", long.class, taskHexId);
            if (task == null) return;

            Method getProgress = null;
            Method setProgress = null;
            Method setCompleted = null;
            for (Method m : teamData.getClass().getMethods()) {
                if ("getProgress".equals(m.getName()) && m.getParameterCount() == 1) getProgress = m;
                else if ("setProgress".equals(m.getName()) && m.getParameterCount() == 2) setProgress = m;
                else if ("setCompleted".equals(m.getName()) && m.getParameterCount() == 2
                    && m.getParameterTypes()[0] == long.class) {
                    setCompleted = m;
                }
            }
            if (setProgress == null) return;

            Object maxObj = invokeNoArgSafe(task, "getMaxProgress");
            long maxProg = maxObj instanceof Number n ? Math.max(1L, n.longValue()) : 1L;
            long curProg = 0L;
            if (getProgress != null) {
                Object curObj = getProgress.invoke(teamData, task);
                if (curObj instanceof Number n) curProg = n.longValue();
            }
            if (curProg < maxProg) {
                setProgress.invoke(teamData, task, maxProg);
                if (setCompleted != null) {
                    Object idObj = getFieldValue(task, "id");
                    if (idObj instanceof Long taskId) {
                        setCompleted.invoke(teamData, taskId, new Date());
                    }
                }
                invokeNoArgSafe(teamData, "clearCachedProgress");
                invokeNoArgSafe(teamData, "markDirty");
            }
        } catch (Throwable t) {
            CurvyMagicMod.LOGGER.debug("AscensionFlightService single-task sync skipped: {}", t.getMessage());
        }
    }

    /**
     * P1-2 exact rocket item/entity ID check: strictly matches only complete Tier 1..4 Ad Astra
     * rockets, rejecting parts such as {@code ad_astra:rocket_fin} or {@code ad_astra:rocket_nose_cone}.
     */
    public static boolean isExactRocketItemId(@Nullable String itemId) {
        return itemId != null && EXACT_ROCKET_IDS.contains(itemId.trim().toLowerCase(Locale.ROOT));
    }

    private static boolean isRocketEntity(@Nullable Entity entity) {
        if (entity == null) return false;
        ResourceLocation key = BuiltInRegistries.ENTITY_TYPE.getKey(entity.getType());
        if (key != null && isExactRocketItemId(key.toString())) {
            return true;
        }
        String clsName = entity.getClass().getName();
        return "earth.terrarium.adastra.common.entities.vehicles.Rocket".equals(clsName);
    }

    // -------------------------------------------------------------------------
    // Utility Helpers
    // -------------------------------------------------------------------------
    @Nullable
    private static LaunchpadStationMatch findStationNearRocket(ServerLevel level, Entity rocket) {
        BlockPos pos = rocket.blockPosition();
        Vec3 rocketPos = rocket.position();
        LaunchpadStationMatch m = AscensionStationService.findStationByLaunchpadCenter(level, pos, rocketPos);
        if (m != null) return m;
        return AscensionStationService.findStationByLaunchpadCenter(level, pos.below(), rocketPos);
    }

    @Nullable
    private static LaunchpadStationMatch findAnyStationOnPad(ServerLevel level, Entity rocket) {
        BlockPos pos = rocket.blockPosition();
        LaunchpadStationMatch m = AscensionStationService.findStationByLaunchpad(level, pos);
        if (m != null) return m;
        return AscensionStationService.findStationByLaunchpad(level, pos.below());
    }

    @Nullable
    private static VoyageRecord resolveBoundIgnitedVoyage(
        ServerLevel overworld,
        AscensionLedgerData ledger,
        UUID rocketUuid
    ) {
        String voyageId = ACTIVE_VOYAGE_BY_ROCKET.get(rocketUuid);
        if (voyageId != null) {
            VoyageRecord rec = ledger.getVoyage(voyageId);
            if (rec != null && rec.state == VoyageState.IGNITED) {
                return rec;
            }
        }
        // Fallback recovery after reload: match station activeVoyageId by rocketUuid.
        for (BlockPos ctrlPos : AscensionStationService.getActiveStationPositions()) {
            StationRecord st = ledger.getStation(ctrlPos);
            if (st == null || st.activeVoyageId == null) continue;
            VoyageRecord rec = ledger.getVoyage(st.activeVoyageId);
            if (rec != null && rec.state == VoyageState.IGNITED && rocketUuid.equals(rec.rocketUuid)) {
                ACTIVE_VOYAGE_BY_ROCKET.put(rocketUuid, rec.voyageId);
                return rec;
            }
        }
        return null;
    }

    @Nullable
    private static StationRecord findCrossedActiveStationThroat(
        ServerLevel overworld,
        AscensionLedgerData ledger,
        Vec3 p0,
        Vec3 p1
    ) {
        for (BlockPos ctrlPos : AscensionStationService.getActiveStationPositions()) {
            StationRecord st = ledger.getStation(ctrlPos);
            if (st == null || st.destroyed) continue;
            if (st.phase != StationPhase.READY && st.phase != StationPhase.IGNITED_LOCKED) continue;
            LaunchpadStationMatch match = findStationMatchByController(overworld, st);
            if (match == null) continue;
            PlaneCrossResult cross = AscensionGeometry.evaluatePlaneCrossing(
                p0.x, p0.y, p0.z,
                p1.x, p1.y, p1.z,
                match.originPos().getX(), match.originPos().getY(), match.originPos().getZ()
            );
            if (cross.hitThroat()) {
                return st;
            }
        }
        return null;
    }

    @Nullable
    private static LaunchpadStationMatch findStationMatchByController(ServerLevel overworld, StationRecord st) {
        if (st.claimedPadPositions.isEmpty()) return null;
        long padLong = st.claimedPadPositions.iterator().next();
        return AscensionStationService.findStationByLaunchpad(overworld, BlockPos.of(padLong));
    }

    @Nullable
    private static ServerPlayer resolveRocketRider(Entity rocket, @Nullable ServerPlayer manualPlayer) {
        Entity ctrl = rocket.getControllingPassenger();
        if (ctrl instanceof ServerPlayer sp && sp.isAlive()) {
            return sp;
        }
        for (Entity p : rocket.getPassengers()) {
            if (p instanceof ServerPlayer sp && sp.isAlive()) {
                return sp;
            }
        }
        if (manualPlayer != null && manualPlayer.isAlive() && manualPlayer.getVehicle() == rocket) {
            return manualPlayer;
        }
        return null;
    }

    private static boolean isNativeLaunchAllowedDimension(ServerLevel level, String dimId) {
        if (AscensionConstants.OVERWORLD_DIMENSION.equals(dimId)) return true;
        try {
            Class<?> apiCls = Class.forName("earth.terrarium.adastra.api.planets.PlanetApi");
            Field apiField = apiCls.getField("API");
            Object api = apiField.get(null);
            if (api != null) {
                Method isPlanet = api.getClass().getMethod("isPlanet", Level.class);
                if (Boolean.TRUE.equals(isPlanet.invoke(api, level))) return true;
                Method isSpace = api.getClass().getMethod("isSpace", Level.class);
                if (Boolean.TRUE.equals(isSpace.invoke(api, level))) return true;
            }
        } catch (Throwable ignored) {
            // Offline or Ad Astra API unavailable: fall back to namespace check.
        }
        return dimId.startsWith("ad_astra:");
    }

    private static boolean isPlayerEndangered(ServerPlayer player, ServerLevel level) {
        if (player.getY() < level.getMinBuildHeight() + 2) return true;
        if (player.getHealth() <= 4.0f) return true;
        if (player.isInLava() || player.isOnFire()) return true;
        return player.getAirSupply() <= 20;
    }

    private static boolean isLandingProtectionDamage(DamageSource source) {
        if (source == null) return false;
        if (source.is(DamageTypes.IN_FIRE)
            || source.is(DamageTypes.ON_FIRE)
            || source.is(DamageTypes.LAVA)
            || source.is(DamageTypes.HOT_FLOOR)
            || source.is(DamageTypes.FALL)
            || source.is(DamageTypes.IN_WALL)
            || source.is(DamageTypes.DROWN)
            || source.is(DamageTypes.FREEZE)
            || source.is(DamageTypes.DRY_OUT)
            || source.is(DamageTypes.CRAMMING)
            || source.is(DamageTypes.FLY_INTO_WALL)) {
            return true;
        }
        String msgId = source.getMsgId();
        if (msgId == null) return false;
        String lower = msgId.toLowerCase(Locale.ROOT);
        return lower.contains("oxygen") || lower.contains("acid") || lower.contains("heat")
            || lower.contains("cold") || lower.contains("freeze") || lower.contains("suffocat");
    }

    private static void grantLandingProtection(ServerPlayer player, String dimId, long nowTick) {
        player.clearFire();
        player.fallDistance = 0.0f;
        player.setAirSupply(player.getMaxAirSupply());
        player.setTicksFrozen(0);
        POST_LAND_PROTECTIONS.put(
            player.getUUID(),
            new LandingProtectionState(dimId, player.position(), nowTick + AscensionConstants.POST_LAND_PROTECT_TICKS)
        );
    }

    private static void teleportPlayerSafely(ServerLevel destLevel, ServerPlayer player, double x, double y, double z) {
        player.fallDistance = 0.0f;
        player.setDeltaMovement(Vec3.ZERO);
        player.teleportTo(destLevel, x, y, z, player.getYRot(), player.getXRot());
        player.fallDistance = 0.0f;
        player.setDeltaMovement(Vec3.ZERO);
        destLevel.playSound(null, x, y, z, SoundEvents.ENDERMAN_TELEPORT, SoundSource.PLAYERS, 0.9f, 1.0f);
    }

    private static void safeReturnPlayerToGround(ServerLevel level, ServerPlayer player, BlockPos fallbackPos) {
        BlockPos safe = findSafeReturnSpotEnsureSafe(level, fallbackPos, player);
        if (!canProceedWithReturnTeleport(safe)) {
            player.fallDistance = 0.0f;
            player.setDeltaMovement(Vec3.ZERO);
            player.sendSystemMessage(Component.literal("§c暂未找到安全落脚点，请原地保持安全或联系管理员救援"));
            return;
        }
        teleportPlayerSafely(level, player, safe.getX() + 0.5, safe.getY() + 1.0, safe.getZ() + 0.5);
    }

    private static BlockPos resolveDepartureSafePos(ServerLevel overworld, VoyageRecord voyage) {
        BlockPos pad = voyage.launchpadPos;
        if (pad != null) {
            BlockPos side = pad.offset(2, 0, 0);
            if (isSolidNonHazard(overworld, side) && hasHeadroom(overworld, side, 2)) {
                return side;
            }
            return pad;
        }
        return overworld.getSharedSpawnPos();
    }

    private static BlockPos findSameDimensionSafeGround(ServerLevel level, BlockPos around) {
        if (AscensionConstants.findOrbitByDimension(getDimId(level)) != null) {
            BlockPos existing = findExistingOrbitalStation(level, around);
            if (existing != null) return existing;
            return new BlockPos(around.getX(), ORBIT_PLATFORM_Y, around.getZ());
        }
        int y = level.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, around.getX(), around.getZ()) - 1;
        int clampedY = Math.max(level.getMinBuildHeight() + 2, Math.min(level.getMaxBuildHeight() - 4, y));
        return new BlockPos(around.getX(), clampedY, around.getZ());
    }

    /**
     * P1-3 / P2: Finds a verified safe solid return spot with headroom, attempting a non-destructive
     * 3x3 temporary stone pad if needed and strictly re-verifying post-placement.
     * Returns {@code null} if ALL candidates and safety-pad attempts fail (NEVER returns an unverified spot).
     */
    @Nullable
    private static BlockPos findSafeReturnSpotEnsureSafe(
        ServerLevel level,
        @Nullable BlockPos preferred,
        @Nullable ServerPlayer player
    ) {
        if (preferred != null && level.getWorldBorder().isWithinBounds(preferred)) {
            level.getChunk(preferred.getX() >> 4, preferred.getZ() >> 4);
            if (isSolidNonHazard(level, preferred) && hasHeadroom(level, preferred, 2)) {
                return preferred;
            }
            if (isSolidNonHazard(level, preferred.below()) && hasHeadroom(level, preferred.below(), 2)) {
                return preferred.below();
            }
        }

        BlockPos spawn = level.getSharedSpawnPos();
        int[] offsets = new int[]{0, 2, -2, 4, -4};
        for (int dx : offsets) {
            for (int dz : offsets) {
                int x = spawn.getX() + dx;
                int z = spawn.getZ() + dz;
                if (!level.getWorldBorder().isWithinBounds(x, z)) continue;
                level.getChunk(x >> 4, z >> 4);
                int y = level.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, x, z) - 1;
                int clampedY = Math.max(level.getMinBuildHeight() + 2, Math.min(level.getMaxBuildHeight() - 4, y));
                BlockPos cand = new BlockPos(x, clampedY, z);
                if (isSolidNonHazard(level, cand) && hasHeadroom(level, cand, 2)) {
                    return cand;
                }
            }
        }

        // P1-4: Attempt non-destructive 3x3 stone safety pad AND re-verify post-placement.
        BlockPos[] anchors = (preferred != null && level.getWorldBorder().isWithinBounds(preferred))
            ? new BlockPos[]{preferred, spawn}
            : new BlockPos[]{spawn};
        for (BlockPos anchor : anchors) {
            BlockPos verifiedPad = tryBuildVerifiedSafetyPad(level, anchor, player);
            if (verifiedPad != null) {
                return verifiedPad;
            }
        }

        // Wider unprotected scan around spawn if both preferred and spawn were protected or obstructed.
        for (int r = 4; r <= 24; r += 4) {
            for (int dx = -r; dx <= r; dx += 4) {
                for (int dz = -r; dz <= r; dz += 4) {
                    if (Math.abs(dx) != r && Math.abs(dz) != r) continue;
                    int x = spawn.getX() + dx;
                    int z = spawn.getZ() + dz;
                    if (!level.getWorldBorder().isWithinBounds(x, z)) continue;
                    level.getChunk(x >> 4, z >> 4);
                    int y = level.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, x, z) - 1;
                    int clampedY = Math.max(level.getMinBuildHeight() + 2, Math.min(level.getMaxBuildHeight() - 4, y));
                    BlockPos cand = new BlockPos(x, clampedY, z);
                    if (isSolidNonHazard(level, cand) && hasHeadroom(level, cand, 2)) {
                        return cand;
                    }
                    BlockPos verifiedPad = tryBuildVerifiedSafetyPad(level, cand, player);
                    if (verifiedPad != null) {
                        return verifiedPad;
                    }
                }
            }
        }

        // P2: All candidates and safety-pad builds failed -> fail closed (null), NEVER return unverified spawn!
        return null;
    }

    @Nullable
    private static BlockPos tryBuildVerifiedSafetyPad(
        ServerLevel level,
        BlockPos anchor,
        @Nullable ServerPlayer player
    ) {
        if (!level.getWorldBorder().isWithinBounds(anchor)) return null;
        level.getChunk(anchor.getX() >> 4, anchor.getZ() >> 4);
        int surfaceY = level.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, anchor.getX(), anchor.getZ());
        int safeY = Math.max(level.getMinBuildHeight() + 8, Math.min(level.getMaxBuildHeight() - 5, Math.max(surfaceY, 64)));
        BlockPos padCenter = new BlockPos(anchor.getX(), safeY, anchor.getZ());
        if (!level.getWorldBorder().isWithinBounds(padCenter)) return null;
        if (player != null && !level.mayInteract(player, padCenter)) return null;

        for (int dx = -1; dx <= 1; dx++) {
            for (int dz = -1; dz <= 1; dz++) {
                BlockPos fp = padCenter.offset(dx, 0, dz);
                if (!level.getWorldBorder().isWithinBounds(fp)) continue;
                if (player != null && !level.mayInteract(player, fp)) continue;
                BlockState cur = level.getBlockState(fp);
                if (cur.isAir() || !cur.getFluidState().isEmpty()) {
                    level.setBlockAndUpdate(fp, Blocks.STONE.defaultBlockState());
                }
            }
        }
        // Mandatory post-placement re-verification: solid non-hazard floor + 2 blocks headroom must actually hold!
        if (isSolidNonHazard(level, padCenter) && hasHeadroom(level, padCenter, 2)) {
            return padCenter;
        }
        return null;
    }

    @Nullable
    private static ServerLevel resolveServerLevel(MinecraftServer server, String dimId) {
        if (server == null || dimId == null || dimId.isEmpty()) return null;
        ResourceLocation rl = ResourceLocation.tryParse(dimId);
        if (rl == null) return null;
        ResourceKey<Level> key = ResourceKey.create(Registries.DIMENSION, rl);
        return server.getLevel(key);
    }

    private static int resolveMinTierForDimension(String dimId) {
        OrbitSpec orbit = AscensionConstants.findOrbitByDimension(dimId);
        if (orbit != null) return orbit.minTier();
        RouteSpec route = AscensionConstants.findRouteByDimension(dimId);
        return route != null ? route.minTier() : 1;
    }

    private static String rocketItemIdForTier(int tier) {
        int clamped = clampTier(tier);
        return "ad_astra:tier_" + clamped + "_rocket";
    }

    private static String formatPrereqError(int code, @Nullable String suitReason) {
        return switch (code) {
            case AscensionGeometry.ERR_INVALID_ORIGIN_DIMENSION -> "仅允许在主世界基站发射";
            case AscensionGeometry.ERR_INVALID_TARGET -> "目标维度无效";
            case AscensionGeometry.ERR_STAGE_TOO_LOW -> "当前基站阶段不足，需建造外环";
            case AscensionGeometry.ERR_EYE_MISMATCH -> "维度之眼与目标维度不匹配";
            case AscensionGeometry.ERR_MISSING_PREREQ_VISIT -> "尚未实访前置目标地表维度";
            case AscensionGeometry.ERR_MISSING_NASA_T1 -> "尚未在 NASA 工作台完成一级火箭定型认证";
            case AscensionGeometry.ERR_MISSING_OXYGEN_SUIT -> suitReason != null ? suitReason : "需穿戴充氧宇航服全套";
            case AscensionGeometry.ERR_MISSING_NETHERITE_SUIT -> suitReason != null ? suitReason : "需穿戴充氧下界合金宇航服全套";
            case AscensionGeometry.ERR_INSUFFICIENT_ENERGY -> "基站三能蓄能不足";
            default -> "起飞前置校验未通过";
        };
    }

    private static String formatDimensionName(String dimId) {
        RouteSpec route = AscensionConstants.findRouteByDimension(dimId);
        if (route != null) return route.displayName();
        return switch (dimId) {
            case "minecraft:overworld" -> "主世界";
            case "ad_astra:earth_orbit" -> "主世界轨道";
            case "ad_astra:moon_orbit" -> "月球轨道";
            case "ad_astra:mars_orbit" -> "火星轨道";
            case "ad_astra:venus_orbit" -> "金星轨道";
            case "ad_astra:mercury_orbit" -> "水星轨道";
            case "ad_astra:glacio_orbit" -> "霜原星轨道";
            default -> dimId;
        };
    }

    private static CompoundTag serializeItemList(HolderLookup.Provider registries, List<ItemStack> items) {
        CompoundTag out = new CompoundTag();
        ListTag list = new ListTag();
        for (ItemStack st : items) {
            if (st == null || st.isEmpty()) continue;
            Tag saved = st.saveOptional(registries);
            if (saved instanceof CompoundTag ct && !ct.isEmpty()) {
                list.add(ct);
            }
        }
        out.put("Items", list);
        return out;
    }

    private static boolean hasAnySerializedItem(@Nullable CompoundTag tag) {
        if (tag == null || tag.isEmpty()) return false;
        if (tag.contains("Items", Tag.TAG_LIST) && !tag.getList("Items", Tag.TAG_COMPOUND).isEmpty()) return true;
        return tag.contains("Slots", Tag.TAG_LIST) && !tag.getList("Slots", Tag.TAG_COMPOUND).isEmpty();
    }

    private static CompoundTag encodeMaterialsTag(Map<String, Integer> mats) {
        CompoundTag tag = new CompoundTag();
        for (Map.Entry<String, Integer> e : mats.entrySet()) {
            tag.putInt(e.getKey(), e.getValue());
        }
        return tag;
    }

    private static boolean matchesItemId(ItemStack stack, String expectedId) {
        if (stack == null || stack.isEmpty()) return false;
        ResourceLocation key = BuiltInRegistries.ITEM.getKey(stack.getItem());
        return key != null && expectedId.equals(key.toString());
    }

    private static ItemStack createItemStack(String itemId, int count) {
        if (itemId == null || itemId.isEmpty() || count <= 0) return ItemStack.EMPTY;
        ResourceLocation rl = ResourceLocation.tryParse(itemId);
        if (rl == null) return ItemStack.EMPTY;
        Item item = BuiltInRegistries.ITEM.getOptional(rl).orElse(null);
        if (item == null) return ItemStack.EMPTY;
        return new ItemStack(item, count);
    }

    private static void giveOrDrop(ServerPlayer player, ItemStack stack) {
        if (stack == null || stack.isEmpty()) return;
        if (!player.getInventory().add(stack)) {
            player.drop(stack, false);
        }
    }

    @Nullable
    private static ServerPlayer findNearestPlayer(ServerLevel level, BlockPos pos, double radius) {
        double bestDistSq = radius * radius;
        ServerPlayer best = null;
        Vec3 center = Vec3.atCenterOf(pos);
        for (ServerPlayer sp : level.players()) {
            if (!sp.isAlive() || sp.isSpectator()) continue;
            double d = sp.position().distanceToSqr(center);
            if (d <= bestDistSq) {
                bestDistSq = d;
                best = sp;
            }
        }
        return best;
    }

    private static String getDimId(Level level) {
        return level.dimension().location().toString();
    }

    private static String getBlockId(BlockState state) {
        ResourceLocation key = BuiltInRegistries.BLOCK.getKey(state.getBlock());
        return key != null ? key.toString() : "minecraft:air";
    }

    @Nullable
    private static Object invokeNoArgSafe(Object target, String... names) {
        for (String name : names) {
            try {
                Method m = target.getClass().getMethod(name);
                return m.invoke(target);
            } catch (NoSuchMethodException ignored) {
                // try next candidate
            } catch (Throwable ignored) {
                return null;
            }
        }
        return null;
    }

    @Nullable
    private static Object invokeSingleArgSafe(Object target, String methodName, Class<?> paramType, Object arg) {
        try {
            Method m = target.getClass().getMethod(methodName, paramType);
            return m.invoke(target, arg);
        } catch (Throwable ignored) {
            return null;
        }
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
            } catch (Throwable ignored) {
                return null;
            }
        }
        return null;
    }
}
