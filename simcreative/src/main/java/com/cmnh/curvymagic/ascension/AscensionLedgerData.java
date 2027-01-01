package com.cmnh.curvymagic.ascension;

import com.cmnh.curvymagic.ascension.AscensionConstants.Stage;
import java.util.ArrayList;
import java.util.Collection;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.UUID;
import javax.annotation.Nullable;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.LongTag;
import net.minecraft.nbt.StringTag;
import net.minecraft.nbt.Tag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.saveddata.SavedData;

/**
 * Overworld-bound persistent ledger ({@code cmnh_dimensional_ascension_v1}) for the Dimensional
 * Ascension Station (spec 11.2 / ABBA).
 *
 * <p>Stores authoritative state for:</p>
 * <ul>
 *   <li>Voyage lifecycle state machine ({@link VoyageRecord} / {@link VoyageState}) with atomic
 *       cargo handover and eye settlement idempotency.</li>
 *   <li>Station controller persistent state ({@link StationRecord}), batched 3-energy {@code long}
 *       accounting, II-B eye reservation/commit/refund, and dual-controller claim exclusivity.</li>
 *   <li>Surface visit ledger (strictly surface landings, never orbits, zero cross-team leak),
 *       NASA T1 certification ledger, and Tier-4 Blood Altar team ledger.</li>
 *   <li>Bound single-use {@link ReturnRight}, departure {@link WreckageClaim}, broken-station
 *       {@link PendingEyeClaim}, III-B field-left {@link StrandedCargoRecord}, and 5-second
 *       release-then-confirm {@link UnderTierConfirm}.</li>
 * </ul>
 *
 * <p>Supports offline instantiation via {@link #createForTest()} and full NBT round-tripping
 * without a running {@code MinecraftServer}.</p>
 */
public final class AscensionLedgerData extends SavedData {
    public static final String DATA_NAME = "cmnh_dimensional_ascension_v1";
    public static final String DEFAULT_FUEL_FLUID_ID = "ad_astra:fuel";

    public enum VoyageState {
        RESERVED(false),
        IGNITED(false),
        TRANSFERRING(false),
        LANDED(false),
        RECOVERING(false),
        SETTLED(true),
        ABORTED(true),
        DESTROYED(true);

        private final boolean terminal;

        VoyageState(boolean terminal) {
            this.terminal = terminal;
        }

        public boolean isTerminal() {
            return terminal;
        }

        public boolean canTransitionTo(VoyageState next) {
            if (next == null || this.terminal || this == next) return false;
            return switch (this) {
                case RESERVED -> next == IGNITED || next == ABORTED || next == DESTROYED;
                case IGNITED -> next == TRANSFERRING || next == ABORTED || next == DESTROYED;
                case TRANSFERRING -> next == LANDED || next == ABORTED || next == DESTROYED;
                case LANDED -> next == RECOVERING || next == SETTLED || next == DESTROYED;
                case RECOVERING -> next == SETTLED || next == LANDED;
                case SETTLED, ABORTED, DESTROYED -> false;
            };
        }
    }

    public enum StationPhase {
        IDLE,
        EYE_LOADED,
        CHARGING,
        OPENING,
        READY,
        IGNITED_LOCKED,
        CLOSING,
        COLLAPSING
    }

    public record MaintenanceTickCharge(long feDelta, long manaDelta, long sourceDelta) {}

    public enum EyeCommitReason {
        TRANSFER_COMMITTED,
        CONFIRMED_UNDER_TIER_BURST
    }

    // -------------------------------------------------------------------------
    // Voyage Record
    // -------------------------------------------------------------------------
    public static final class VoyageRecord {
        public final String voyageId;
        public final UUID controllerUuid;
        public final BlockPos originPos;
        public final Direction facing;
        public final Stage stage;
        public final BlockPos launchpadPos;
        public final UUID rocketUuid;
        public final UUID riderUuid;
        @Nullable public final UUID teamUuid;
        public final int rocketTier;
        public final String eyeItemId;
        public final String targetDimension;
        public final boolean isOrbit;
        public final boolean isStationBuild;
        public final String originDimension;
        @Nullable public BlockPos landingPos;
        public long chargedFe;
        public long chargedMana;
        public long chargedSource;
        public long reservedFe;
        public long reservedMana;
        public long reservedSource;
        public boolean energySettled;
        public long deadlineTick;
        public CompoundTag sealedInventoryTag;
        public long sealedFuelMb;
        public String sealedFuelFluidId;
        public boolean underTierConfirmed;
        public CompoundTag stationMaterialsReservedTag;
        public boolean frozenForAudit;
        public VoyageState state;
        public boolean cargoHandedOver;
        public boolean rocketClaimed;
        public boolean eyeSettled;
        public boolean eyeConsumed;
        /** Persisted locked eye ID detached from a controller broken while this voyage was TRANSFERRING. */
        public String detachedLockedEyeId;
        /** Persisted flag indicating the source rocket was unloaded when aborted and awaits late-load recovery. */
        public boolean pendingSourceRocketRecovery;
        /** Persisted post-ignition actual remaining fuel recorded immediately after native consumeFuel(false). */
        public boolean postIgnitionFuelRecorded;
        public String postIgnitionFuelFluidId;
        public long postIgnitionFuelMb;
        public boolean stationBuildCommitted;
        /** 11.3 R7: Shield activation Source charged/held for this voyage, independent of trip & maintenance ledgers. */
        public long shieldActivationSourceCharged;
        public boolean shieldSourceConsumed;
        public boolean underTierBreachSettled;

        public VoyageRecord(
            String voyageId,
            UUID controllerUuid,
            BlockPos originPos,
            Direction facing,
            Stage stage,
            BlockPos launchpadPos,
            UUID rocketUuid,
            UUID riderUuid,
            @Nullable UUID teamUuid,
            int rocketTier,
            String eyeItemId,
            String targetDimension,
            boolean isOrbit,
            boolean isStationBuild,
            String originDimension,
            @Nullable BlockPos landingPos,
            long chargedFe,
            long chargedMana,
            long chargedSource,
            long deadlineTick,
            @Nullable CompoundTag sealedInventoryTag,
            long sealedFuelMb,
            boolean underTierConfirmed,
            @Nullable CompoundTag stationMaterialsReservedTag
        ) {
            this(
                voyageId,
                controllerUuid,
                originPos,
                facing,
                stage,
                launchpadPos,
                rocketUuid,
                riderUuid,
                teamUuid,
                rocketTier,
                eyeItemId,
                targetDimension,
                isOrbit,
                isStationBuild,
                originDimension,
                landingPos,
                chargedFe,
                chargedMana,
                chargedSource,
                deadlineTick,
                sealedInventoryTag,
                sealedFuelMb,
                DEFAULT_FUEL_FLUID_ID,
                underTierConfirmed,
                stationMaterialsReservedTag
            );
        }

        public VoyageRecord(
            String voyageId,
            UUID controllerUuid,
            BlockPos originPos,
            Direction facing,
            Stage stage,
            BlockPos launchpadPos,
            UUID rocketUuid,
            UUID riderUuid,
            @Nullable UUID teamUuid,
            int rocketTier,
            String eyeItemId,
            String targetDimension,
            boolean isOrbit,
            boolean isStationBuild,
            String originDimension,
            @Nullable BlockPos landingPos,
            long chargedFe,
            long chargedMana,
            long chargedSource,
            long deadlineTick,
            @Nullable CompoundTag sealedInventoryTag,
            long sealedFuelMb,
            @Nullable String sealedFuelFluidId,
            boolean underTierConfirmed,
            @Nullable CompoundTag stationMaterialsReservedTag
        ) {
            this.voyageId = Objects.requireNonNull(voyageId, "voyageId");
            this.controllerUuid = Objects.requireNonNull(controllerUuid, "controllerUuid");
            this.originPos = originPos.immutable();
            this.facing = AscensionGeometry.normalizeHorizontal(facing);
            this.stage = stage != null ? stage : Stage.INNER;
            this.launchpadPos = launchpadPos.immutable();
            this.rocketUuid = Objects.requireNonNull(rocketUuid, "rocketUuid");
            this.riderUuid = Objects.requireNonNull(riderUuid, "riderUuid");
            this.teamUuid = teamUuid;
            this.rocketTier = rocketTier;
            this.eyeItemId = Objects.requireNonNull(eyeItemId, "eyeItemId");
            this.targetDimension = Objects.requireNonNull(targetDimension, "targetDimension");
            this.isOrbit = isOrbit;
            this.isStationBuild = isStationBuild;
            this.originDimension = originDimension != null ? originDimension : AscensionConstants.OVERWORLD_DIMENSION;
            this.landingPos = landingPos != null ? landingPos.immutable() : null;
            this.chargedFe = Math.max(0L, chargedFe);
            this.chargedMana = Math.max(0L, chargedMana);
            this.chargedSource = Math.max(0L, chargedSource);
            this.reservedFe = 0L;
            this.reservedMana = 0L;
            this.reservedSource = 0L;
            this.energySettled = false;
            this.deadlineTick = deadlineTick;
            this.sealedInventoryTag = sealedInventoryTag != null ? sealedInventoryTag.copy() : new CompoundTag();
            this.sealedFuelMb = Math.max(0L, sealedFuelMb);
            this.sealedFuelFluidId = normalizeFuelFluidId(sealedFuelFluidId);
            this.underTierConfirmed = underTierConfirmed;
            this.stationMaterialsReservedTag = stationMaterialsReservedTag != null ? stationMaterialsReservedTag.copy() : new CompoundTag();
            this.frozenForAudit = false;
            this.state = VoyageState.RESERVED;
            this.cargoHandedOver = false;
            this.rocketClaimed = false;
            this.eyeSettled = false;
            this.eyeConsumed = false;
            this.detachedLockedEyeId = "";
            this.pendingSourceRocketRecovery = false;
            this.postIgnitionFuelRecorded = false;
            this.postIgnitionFuelFluidId = "";
            this.postIgnitionFuelMb = 0L;
            this.stationBuildCommitted = false;
        }

        /**
         * Returns true when this voyage still holds an unhanded-over rocket or sealed cargo items.
         */
        public boolean hasUnclaimedCargoOrRocket() {
            if (cargoHandedOver) {
                return false;
            }
            if (!rocketClaimed) {
                return true;
            }
            return hasSerializedItems(sealedInventoryTag);
        }

        public CompoundTag toTag() {
            CompoundTag t = new CompoundTag();
            t.putString("VoyageId", voyageId);
            t.putUUID("ControllerUuid", controllerUuid);
            t.putLong("OriginPos", originPos.asLong());
            t.putString("Facing", facing.getSerializedName());
            t.putString("Stage", stage.id());
            t.putLong("LaunchpadPos", launchpadPos.asLong());
            t.putUUID("RocketUuid", rocketUuid);
            t.putUUID("RiderUuid", riderUuid);
            if (teamUuid != null) t.putUUID("TeamUuid", teamUuid);
            t.putInt("RocketTier", rocketTier);
            t.putString("EyeItemId", eyeItemId);
            t.putString("TargetDimension", targetDimension);
            t.putBoolean("IsOrbit", isOrbit);
            t.putBoolean("IsStationBuild", isStationBuild);
            t.putString("OriginDimension", originDimension);
            if (landingPos != null) t.putLong("LandingPos", landingPos.asLong());
            t.putLong("ChargedFe", chargedFe);
            t.putLong("ChargedMana", chargedMana);
            t.putLong("ChargedSource", chargedSource);
            t.putLong("ReservedFe", Math.max(0L, reservedFe));
            t.putLong("ReservedMana", Math.max(0L, reservedMana));
            t.putLong("ReservedSource", Math.max(0L, reservedSource));
            t.putBoolean("EnergySettled", energySettled);
            t.putLong("DeadlineTick", deadlineTick);
            t.put("SealedInventory", sealedInventoryTag.copy());
            t.putLong("SealedFuelMb", sealedFuelMb);
            t.putString("SealedFuelFluidId", normalizeFuelFluidId(sealedFuelFluidId));
            t.putBoolean("UnderTierConfirmed", underTierConfirmed);
            t.put("StationMaterialsReserved", stationMaterialsReservedTag.copy());
            t.putBoolean("FrozenForAudit", frozenForAudit);
            t.putString("State", state.name());
            t.putBoolean("CargoHandedOver", cargoHandedOver);
            t.putBoolean("RocketClaimed", rocketClaimed);
            t.putBoolean("EyeSettled", eyeSettled);
            t.putBoolean("EyeConsumed", eyeConsumed);
            t.putString("DetachedLockedEyeId", detachedLockedEyeId != null ? detachedLockedEyeId : "");
            t.putBoolean("PendingSourceRocketRecovery", pendingSourceRocketRecovery);
            t.putBoolean("PostIgnitionFuelRecorded", postIgnitionFuelRecorded);
            t.putString("PostIgnitionFuelFluidId", postIgnitionFuelFluidId != null ? postIgnitionFuelFluidId : "");
            t.putLong("PostIgnitionFuelMb", Math.max(0L, postIgnitionFuelMb));
            t.putBoolean("StationBuildCommitted", stationBuildCommitted);
            t.putLong("ShieldActivationSourceCharged", Math.max(0L, shieldActivationSourceCharged));
            t.putBoolean("ShieldSourceConsumed", shieldSourceConsumed);
            t.putBoolean("UnderTierBreachSettled", underTierBreachSettled);
            return t;
        }

        public static VoyageRecord fromTag(CompoundTag t) {
            String fuelFluidId = t.contains("SealedFuelFluidId", Tag.TAG_STRING)
                ? t.getString("SealedFuelFluidId")
                : DEFAULT_FUEL_FLUID_ID;
            VoyageRecord rec = new VoyageRecord(
                t.getString("VoyageId"),
                t.getUUID("ControllerUuid"),
                BlockPos.of(t.getLong("OriginPos")),
                parseDirection(t.getString("Facing")),
                Stage.fromId(t.getString("Stage")),
                BlockPos.of(t.getLong("LaunchpadPos")),
                t.getUUID("RocketUuid"),
                t.getUUID("RiderUuid"),
                t.hasUUID("TeamUuid") ? t.getUUID("TeamUuid") : null,
                t.getInt("RocketTier"),
                t.getString("EyeItemId"),
                t.getString("TargetDimension"),
                t.getBoolean("IsOrbit"),
                t.getBoolean("IsStationBuild"),
                t.getString("OriginDimension"),
                t.contains("LandingPos", Tag.TAG_LONG) ? BlockPos.of(t.getLong("LandingPos")) : null,
                t.getLong("ChargedFe"),
                t.getLong("ChargedMana"),
                t.getLong("ChargedSource"),
                t.getLong("DeadlineTick"),
                t.getCompound("SealedInventory"),
                t.getLong("SealedFuelMb"),
                fuelFluidId,
                t.getBoolean("UnderTierConfirmed"),
                t.getCompound("StationMaterialsReserved")
            );
            rec.frozenForAudit = t.getBoolean("FrozenForAudit");
            rec.reservedFe = Math.max(0L, t.getLong("ReservedFe"));
            rec.reservedMana = Math.max(0L, t.getLong("ReservedMana"));
            rec.reservedSource = Math.max(0L, t.getLong("ReservedSource"));
            rec.energySettled = t.getBoolean("EnergySettled");
            rec.state = parseEnum(VoyageState.class, t.getString("State"), VoyageState.RESERVED);
            rec.cargoHandedOver = t.getBoolean("CargoHandedOver");
            rec.rocketClaimed = t.contains("RocketClaimed") ? t.getBoolean("RocketClaimed") : rec.cargoHandedOver;
            rec.eyeSettled = t.getBoolean("EyeSettled");
            rec.eyeConsumed = t.getBoolean("EyeConsumed");
            rec.detachedLockedEyeId = t.contains("DetachedLockedEyeId", Tag.TAG_STRING)
                ? t.getString("DetachedLockedEyeId")
                : "";
            rec.pendingSourceRocketRecovery = t.getBoolean("PendingSourceRocketRecovery");
            rec.postIgnitionFuelRecorded = t.getBoolean("PostIgnitionFuelRecorded");
            rec.postIgnitionFuelFluidId = t.contains("PostIgnitionFuelFluidId", Tag.TAG_STRING)
                ? t.getString("PostIgnitionFuelFluidId")
                : "";
            rec.postIgnitionFuelMb = Math.max(0L, t.getLong("PostIgnitionFuelMb"));
            rec.stationBuildCommitted = t.getBoolean("StationBuildCommitted");
            rec.shieldActivationSourceCharged = Math.max(0L, t.getLong("ShieldActivationSourceCharged"));
            rec.shieldSourceConsumed = t.getBoolean("ShieldSourceConsumed");
            rec.underTierBreachSettled = t.getBoolean("UnderTierBreachSettled");
            return rec;
        }
    }

    // -------------------------------------------------------------------------
    // Station Persistent Record
    // -------------------------------------------------------------------------
    public static final class StationRecord {
        public final BlockPos controllerPos;
        public final UUID controllerUuid;
        public long accountFe;
        public long accountMana;
        public long accountSource;
        public long reservedFe;
        public long reservedMana;
        public long reservedSource;
        /** Per-voyage independent 3-energy holds ([fe, mana, source]) surviving station CLOSING. */
        public final Map<String, long[]> voyageEnergyHolds = new LinkedHashMap<>();
        /** Preserved route index (0..6) during 36-tick CLOSING after eye consumption. */
        public int closingRouteIndex = -1;
        @Nullable public String insertedEyeId;
        @Nullable public UUID eyeOwnerUuid;
        @Nullable public String eyeReservedByVoyageId;
        @Nullable public String selectedTarget;
        public StationPhase phase;
        public long phaseStartTick;
        public long windowEndTick;
        public long seed;
        @Nullable public String activeVoyageId;
        @Nullable public String craftingRecipeId;
        public long craftingStartTick;
        @Nullable public String craftingSnapshotHash;
        public final Set<Long> claimedHatchPositions = new LinkedHashSet<>();
        public final Set<Long> claimedPadPositions = new LinkedHashSet<>();
        public boolean destroyed;
        /** 11.3 R7: Per-route integer maintenance remainders ([remFe, remMana, remSource], mod 1200). */
        public final Map<String, long[]> maintenanceRemaindersByRoute = new LinkedHashMap<>();
        /** 11.3 R7: Per-route exact integer step counters ([stepFe, stepMana, stepSource] in 0..1199). */
        public final Map<String, int[]> maintenanceStepModByRoute = new LinkedHashMap<>();
        /** Current available maintenance buffer ticks (0..400). */
        public int maintenanceBufferTicks = 0;
        /** Cumulative ticks accounted for maintenance on the current open rift. */
        public long maintenanceAccountedTicks = 0L;
        public boolean maintenanceUnstable = false;
        /** Starting slit length fraction (0.025..1.0) captured when CLOSING/COLLAPSING begins. */
        public double closingStartLengthFrac = 1.0;
        /** Starting opening width fraction (0.0..1.08) captured when CLOSING/COLLAPSING begins. */
        public double closingStartOpenFrac = 1.0;
        /** True once a departure locks the open rift route so the rift stays open after eye consumption. */
        public boolean riftRouteLocked = false;
        /** 0.19.1 P1-3: Last overworld gameTime this station ticked normally (for unload-freeze clock compensation). */
        public long lastActiveTick = 0L;
        /** Independent per-voyage shield activation Source holds (voyageId -> activationSource). */
        public final Map<String, Long> voyageShieldSourceHolds = new LinkedHashMap<>();

        public StationRecord(BlockPos controllerPos, UUID controllerUuid) {
            this.controllerPos = controllerPos.immutable();
            this.controllerUuid = Objects.requireNonNull(controllerUuid, "controllerUuid");
            this.phase = StationPhase.IDLE;
        }

        public long getTotalHeldFe() {
            long sum = 0L;
            for (long[] hold : voyageEnergyHolds.values()) {
                if (hold != null && hold.length >= 3 && hold[0] > 0L) {
                    sum = addSaturated(sum, hold[0]);
                }
            }
            return sum;
        }

        public long getTotalHeldMana() {
            long sum = 0L;
            for (long[] hold : voyageEnergyHolds.values()) {
                if (hold != null && hold.length >= 3 && hold[1] > 0L) {
                    sum = addSaturated(sum, hold[1]);
                }
            }
            return sum;
        }

        public long getTotalHeldSource() {
            long sum = 0L;
            for (long[] hold : voyageEnergyHolds.values()) {
                if (hold != null && hold.length >= 3 && hold[2] > 0L) {
                    sum = addSaturated(sum, hold[2]);
                }
            }
            return sum;
        }

        public long getTotalShieldSourceHeld() {
            long sum = 0L;
            for (Long held : voyageShieldSourceHolds.values()) {
                if (held != null && held > 0L) {
                    sum = addSaturated(sum, held);
                }
            }
            return sum;
        }

        public long getAvailableFe() {
            long locked = addSaturated(Math.max(0L, reservedFe), getTotalHeldFe());
            return Math.max(0L, accountFe - locked);
        }

        public long getAvailableMana() {
            long locked = addSaturated(Math.max(0L, reservedMana), getTotalHeldMana());
            return Math.max(0L, accountMana - locked);
        }

        public long getAvailableSource() {
            long locked = addSaturated(
                addSaturated(Math.max(0L, reservedSource), getTotalHeldSource()),
                getTotalShieldSourceHeld()
            );
            return Math.max(0L, accountSource - locked);
        }

        public long[] getOrCreateMaintenanceRemainder(String routeKey) {
            String key = routeKey == null ? "" : routeKey;
            return maintenanceRemaindersByRoute.computeIfAbsent(key, k -> new long[]{0L, 0L, 0L});
        }

        public int[] getOrCreateMaintenanceStepMod(String routeKey) {
            String key = routeKey == null ? "" : routeKey;
            return maintenanceStepModByRoute.computeIfAbsent(key, k -> new int[]{0, 0, 0});
        }

        private static long computeSingleMaintenanceStepDelta(int stepMod, long perTrip) {
            if (perTrip <= 0L) return 0L;
            int cur = Math.floorMod(stepMod, AscensionConstants.MAINTENANCE_PERIOD_TICKS);
            long prevCum = cur == 0 ? 0L : AscensionConstants.computeMaintenanceCumulativeCost(cur, perTrip);
            long nextCum = AscensionConstants.computeMaintenanceCumulativeCost(cur + 1L, perTrip);
            return Math.max(0L, nextCum - prevCum);
        }

        /**
         * Pure read-only preview of the exact next-tick maintenance delta for {@code routeKey}
         * without mutating step counters or remainders.
         */
        public MaintenanceTickCharge computeNextMaintenanceTickDelta(
            String routeKey,
            long perTripFe,
            long perTripMana,
            long perTripSource
        ) {
            String key = routeKey == null ? "" : routeKey;
            int[] mod = maintenanceStepModByRoute.get(key);
            int m0 = (mod != null && mod.length >= 3) ? mod[0] : 0;
            int m1 = (mod != null && mod.length >= 3) ? mod[1] : 0;
            int m2 = (mod != null && mod.length >= 3) ? mod[2] : 0;
            return new MaintenanceTickCharge(
                computeSingleMaintenanceStepDelta(m0, perTripFe),
                computeSingleMaintenanceStepDelta(m1, perTripMana),
                computeSingleMaintenanceStepDelta(m2, perTripSource)
            );
        }

        /**
         * Advances the exact mod-1200 step counters for {@code routeKey} by 1 tick and returns the
         * exact integer delta so that any {@code k}-tick sum equals {@code ceil(k * perTrip / 1200)}.
         */
        public MaintenanceTickCharge applyMaintenanceTickDelta(
            String routeKey,
            long perTripFe,
            long perTripMana,
            long perTripSource
        ) {
            String key = routeKey == null ? "" : routeKey;
            MaintenanceTickCharge delta = computeNextMaintenanceTickDelta(key, perTripFe, perTripMana, perTripSource);
            int[] mod = getOrCreateMaintenanceStepMod(key);
            if (perTripFe > 0L) mod[0] = (Math.floorMod(mod[0], AscensionConstants.MAINTENANCE_PERIOD_TICKS) + 1) % AscensionConstants.MAINTENANCE_PERIOD_TICKS;
            if (perTripMana > 0L) mod[1] = (Math.floorMod(mod[1], AscensionConstants.MAINTENANCE_PERIOD_TICKS) + 1) % AscensionConstants.MAINTENANCE_PERIOD_TICKS;
            if (perTripSource > 0L) mod[2] = (Math.floorMod(mod[2], AscensionConstants.MAINTENANCE_PERIOD_TICKS) + 1) % AscensionConstants.MAINTENANCE_PERIOD_TICKS;
            long[] rem = getOrCreateMaintenanceRemainder(key);
            rem[0] = mod[0];
            rem[1] = mod[1];
            rem[2] = mod[2];
            return delta;
        }

        public boolean attachShieldSourceHold(@Nullable String voyageId, long amount) {
            if (voyageId == null || voyageId.isEmpty() || amount < 0L) return false;
            if (voyageShieldSourceHolds.containsKey(voyageId)) return true;
            if (amount == 0L) {
                voyageShieldSourceHolds.put(voyageId, 0L);
                return true;
            }
            if (getAvailableSource() < amount) return false;
            voyageShieldSourceHolds.put(voyageId, amount);
            return true;
        }

        public boolean commitShieldSourceHold(@Nullable String voyageId) {
            if (voyageId == null || voyageId.isEmpty()) return false;
            Long held = voyageShieldSourceHolds.remove(voyageId);
            if (held == null) return false;
            this.accountSource = Math.max(0L, this.accountSource - Math.max(0L, held));
            return true;
        }

        public boolean releaseShieldSourceHold(@Nullable String voyageId) {
            if (voyageId == null || voyageId.isEmpty()) return false;
            return voyageShieldSourceHolds.remove(voyageId) != null;
        }

        public boolean hasShieldSourceHold(@Nullable String voyageId) {
            return voyageId != null && voyageShieldSourceHolds.containsKey(voyageId);
        }

        /**
         * Reserves required 3-energy for rift opening WITHOUT deducting account balances,
         * accounting for any active per-voyage holds so balances can never be overdrawn.
         */
        public boolean reserveEnergyForOpening(long reqFe, long reqMana, long reqSource) {
            if (reqFe < 0L || reqMana < 0L || reqSource < 0L) return false;
            long unheldFe = Math.max(0L, accountFe - getTotalHeldFe());
            long unheldMana = Math.max(0L, accountMana - getTotalHeldMana());
            long unheldSource = Math.max(0L, accountSource - addSaturated(getTotalHeldSource(), getTotalShieldSourceHeld()));
            if (unheldFe < reqFe || unheldMana < reqMana || unheldSource < reqSource) {
                return false;
            }
            this.reservedFe = reqFe;
            this.reservedMana = reqMana;
            this.reservedSource = reqSource;
            return true;
        }

        /**
         * Attaches an independent 3-energy hold to a specific {@code voyageId} so later station
         * CLOSING or reuse never clears an unsettled TRANSFERRING voyage's reservation.
         */
        public boolean attachEnergyHoldToVoyage(@Nullable String voyageId, long fe, long mana, long source) {
            if (voyageId == null || voyageId.isEmpty()) return false;
            if (voyageEnergyHolds.containsKey(voyageId)) {
                return true;
            }
            long reqFe = Math.max(0L, fe);
            long reqMana = Math.max(0L, mana);
            long reqSource = Math.max(0L, source);
            long unheldFe = Math.max(0L, accountFe - getTotalHeldFe());
            long unheldMana = Math.max(0L, accountMana - getTotalHeldMana());
            long unheldSource = Math.max(0L, accountSource - addSaturated(getTotalHeldSource(), getTotalShieldSourceHeld()));
            if (unheldFe < reqFe || unheldMana < reqMana || unheldSource < reqSource) {
                return false;
            }
            voyageEnergyHolds.put(voyageId, new long[]{reqFe, reqMana, reqSource});
            this.reservedFe = 0L;
            this.reservedMana = 0L;
            this.reservedSource = 0L;
            return true;
        }

        /**
         * Idempotently commits and deducts the exact 3-energy held for {@code voyageId},
         * even if the station has already finished CLOSING and returned to IDLE.
         */
        public boolean commitVoyageEnergyHold(@Nullable String voyageId) {
            if (voyageId == null || voyageId.isEmpty()) return false;
            long[] hold = voyageEnergyHolds.remove(voyageId);
            if (hold == null || hold.length < 3) {
                return false;
            }
            this.accountFe = Math.max(0L, this.accountFe - Math.max(0L, hold[0]));
            this.accountMana = Math.max(0L, this.accountMana - Math.max(0L, hold[1]));
            this.accountSource = Math.max(0L, this.accountSource - Math.max(0L, hold[2]));
            return true;
        }

        /**
         * Idempotently releases the 3-energy hold for {@code voyageId} without deducting account balances.
         */
        public boolean releaseVoyageEnergyHold(@Nullable String voyageId) {
            if (voyageId == null || voyageId.isEmpty()) return false;
            return voyageEnergyHolds.remove(voyageId) != null;
        }

        public boolean hasVoyageEnergyHold(@Nullable String voyageId) {
            return voyageId != null && voyageEnergyHolds.containsKey(voyageId);
        }

        /**
         * Strictly commits eye consumption ONLY when this station's eye slot is physically reserved
         * by {@code voyageId}. Never clears an unreserved or differently-reserved slot.
         */
        public boolean commitEyeConsumption(@Nullable String voyageId) {
            if (voyageId == null || voyageId.isEmpty() || !voyageId.equals(this.eyeReservedByVoyageId)) {
                return false;
            }
            this.insertedEyeId = null;
            this.eyeOwnerUuid = null;
            this.eyeReservedByVoyageId = null;
            return true;
        }

        /**
         * Strictly refunds/unlocks eye reservation ONLY when this station's eye slot is physically
         * reserved by {@code voyageId}. Never conjures an eye into an empty slot for an unreserved preload.
         */
        public boolean refundEyeOnAbort(@Nullable String voyageId, @Nullable String eyeItemId) {
            if (voyageId == null || voyageId.isEmpty() || !voyageId.equals(this.eyeReservedByVoyageId)) {
                return false;
            }
            this.eyeReservedByVoyageId = null;
            if (!this.destroyed && this.insertedEyeId == null && eyeItemId != null && !eyeItemId.isEmpty()) {
                this.insertedEyeId = eyeItemId;
            }
            return true;
        }

        /**
         * Idempotently commits previously reserved 3-energy upon transfer commit or confirmed under-tier burst.
         */
        public void commitReservedEnergy() {
            if (reservedFe <= 0L && reservedMana <= 0L && reservedSource <= 0L) {
                return;
            }
            this.accountFe = Math.max(0L, this.accountFe - this.reservedFe);
            this.accountMana = Math.max(0L, this.accountMana - this.reservedMana);
            this.accountSource = Math.max(0L, this.accountSource - this.reservedSource);
            this.reservedFe = 0L;
            this.reservedMana = 0L;
            this.reservedSource = 0L;
        }

        /**
         * Releases transient unattached opening reservation without touching account balances
         * or any per-voyage holds in {@link #voyageEnergyHolds}.
         */
        public void releaseReservedEnergy() {
            this.reservedFe = 0L;
            this.reservedMana = 0L;
            this.reservedSource = 0L;
        }

        public boolean hasReservedEnergy() {
            return reservedFe > 0L || reservedMana > 0L || reservedSource > 0L;
        }

        public CompoundTag toTag() {
            CompoundTag t = new CompoundTag();
            t.putLong("ControllerPos", controllerPos.asLong());
            t.putUUID("ControllerUuid", controllerUuid);
            t.putLong("AccountFe", accountFe);
            t.putLong("AccountMana", accountMana);
            t.putLong("AccountSource", accountSource);
            t.putLong("ReservedFe", reservedFe);
            t.putLong("ReservedMana", reservedMana);
            t.putLong("ReservedSource", reservedSource);
            ListTag holdList = new ListTag();
            for (Map.Entry<String, long[]> entry : voyageEnergyHolds.entrySet()) {
                long[] vals = entry.getValue();
                if (entry.getKey() == null || entry.getKey().isEmpty() || vals == null || vals.length < 3) continue;
                CompoundTag hc = new CompoundTag();
                hc.putString("VoyageId", entry.getKey());
                hc.putLong("Fe", Math.max(0L, vals[0]));
                hc.putLong("Mana", Math.max(0L, vals[1]));
                hc.putLong("Source", Math.max(0L, vals[2]));
                holdList.add(hc);
            }
            t.put("VoyageEnergyHolds", holdList);
            t.putInt("ClosingRouteIndex", closingRouteIndex);
            if (insertedEyeId != null) t.putString("InsertedEyeId", insertedEyeId);
            if (eyeOwnerUuid != null) t.putUUID("EyeOwnerUuid", eyeOwnerUuid);
            if (eyeReservedByVoyageId != null) t.putString("EyeReservedByVoyageId", eyeReservedByVoyageId);
            if (selectedTarget != null) t.putString("SelectedTarget", selectedTarget);
            t.putString("Phase", phase.name());
            t.putLong("PhaseStartTick", phaseStartTick);
            t.putLong("WindowEndTick", windowEndTick);
            t.putLong("Seed", seed);
            if (activeVoyageId != null) t.putString("ActiveVoyageId", activeVoyageId);
            if (craftingRecipeId != null) t.putString("CraftingRecipeId", craftingRecipeId);
            t.putLong("CraftingStartTick", craftingStartTick);
            if (craftingSnapshotHash != null) t.putString("CraftingSnapshotHash", craftingSnapshotHash);
            t.put("ClaimedHatches", writeLongSet(claimedHatchPositions));
            t.put("ClaimedPads", writeLongSet(claimedPadPositions));
            t.putBoolean("Destroyed", destroyed);
            ListTag remList = new ListTag();
            for (Map.Entry<String, long[]> entry : maintenanceRemaindersByRoute.entrySet()) {
                long[] vals = entry.getValue();
                if (entry.getKey() == null || vals == null || vals.length < 3) continue;
                CompoundTag rc = new CompoundTag();
                rc.putString("RouteKey", entry.getKey());
                rc.putLong("Fe", Math.floorMod(vals[0], AscensionConstants.MAINTENANCE_PERIOD_TICKS));
                rc.putLong("Mana", Math.floorMod(vals[1], AscensionConstants.MAINTENANCE_PERIOD_TICKS));
                rc.putLong("Source", Math.floorMod(vals[2], AscensionConstants.MAINTENANCE_PERIOD_TICKS));
                remList.add(rc);
            }
            t.put("MaintenanceRemainders", remList);
            ListTag stepModList = new ListTag();
            for (Map.Entry<String, int[]> entry : maintenanceStepModByRoute.entrySet()) {
                int[] vals = entry.getValue();
                if (entry.getKey() == null || vals == null || vals.length < 3) continue;
                CompoundTag sc = new CompoundTag();
                sc.putString("RouteKey", entry.getKey());
                sc.putInt("Fe", Math.floorMod(vals[0], AscensionConstants.MAINTENANCE_PERIOD_TICKS));
                sc.putInt("Mana", Math.floorMod(vals[1], AscensionConstants.MAINTENANCE_PERIOD_TICKS));
                sc.putInt("Source", Math.floorMod(vals[2], AscensionConstants.MAINTENANCE_PERIOD_TICKS));
                stepModList.add(sc);
            }
            t.put("MaintenanceStepMods", stepModList);
            t.putInt("MaintenanceBufferTicks", Math.max(0, Math.min(AscensionConstants.MAINTENANCE_BUFFER_TICKS, maintenanceBufferTicks)));
            t.putLong("MaintenanceAccountedTicks", Math.max(0L, maintenanceAccountedTicks));
            t.putBoolean("MaintenanceUnstable", maintenanceUnstable);
            t.putDouble("ClosingStartLengthFrac", closingStartLengthFrac);
            t.putDouble("ClosingStartOpenFrac", closingStartOpenFrac);
            t.putBoolean("RiftRouteLocked", riftRouteLocked);
            t.putLong("LastActiveTick", Math.max(0L, lastActiveTick));
            ListTag shieldHoldList = new ListTag();
            for (Map.Entry<String, Long> entry : voyageShieldSourceHolds.entrySet()) {
                if (entry.getKey() == null || entry.getKey().isEmpty() || entry.getValue() == null) continue;
                CompoundTag shc = new CompoundTag();
                shc.putString("VoyageId", entry.getKey());
                shc.putLong("Source", Math.max(0L, entry.getValue()));
                shieldHoldList.add(shc);
            }
            t.put("VoyageShieldSourceHolds", shieldHoldList);
            return t;
        }

        public static StationRecord fromTag(CompoundTag t) {
            StationRecord s = new StationRecord(
                BlockPos.of(t.getLong("ControllerPos")),
                t.getUUID("ControllerUuid")
            );
            s.accountFe = Math.max(0L, t.getLong("AccountFe"));
            s.accountMana = Math.max(0L, t.getLong("AccountMana"));
            s.accountSource = Math.max(0L, t.getLong("AccountSource"));
            s.reservedFe = Math.max(0L, t.getLong("ReservedFe"));
            s.reservedMana = Math.max(0L, t.getLong("ReservedMana"));
            s.reservedSource = Math.max(0L, t.getLong("ReservedSource"));
            ListTag holdList = t.getList("VoyageEnergyHolds", Tag.TAG_COMPOUND);
            for (int i = 0; i < holdList.size(); i++) {
                CompoundTag hc = holdList.getCompound(i);
                String vid = hc.getString("VoyageId");
                if (!vid.isEmpty()) {
                    s.voyageEnergyHolds.put(vid, new long[]{
                        Math.max(0L, hc.getLong("Fe")),
                        Math.max(0L, hc.getLong("Mana")),
                        Math.max(0L, hc.getLong("Source"))
                    });
                }
            }
            s.closingRouteIndex = t.contains("ClosingRouteIndex", Tag.TAG_INT) ? t.getInt("ClosingRouteIndex") : -1;
            s.insertedEyeId = emptyToNull(t.getString("InsertedEyeId"));
            s.eyeOwnerUuid = t.hasUUID("EyeOwnerUuid") ? t.getUUID("EyeOwnerUuid") : null;
            s.eyeReservedByVoyageId = emptyToNull(t.getString("EyeReservedByVoyageId"));
            s.selectedTarget = emptyToNull(t.getString("SelectedTarget"));
            s.phase = parseEnum(StationPhase.class, t.getString("Phase"), StationPhase.IDLE);
            s.phaseStartTick = t.getLong("PhaseStartTick");
            s.windowEndTick = t.getLong("WindowEndTick");
            s.seed = t.getLong("Seed");
            s.activeVoyageId = emptyToNull(t.getString("ActiveVoyageId"));
            s.craftingRecipeId = emptyToNull(t.getString("CraftingRecipeId"));
            s.craftingStartTick = t.getLong("CraftingStartTick");
            s.craftingSnapshotHash = emptyToNull(t.getString("CraftingSnapshotHash"));
            readLongSet(t.getList("ClaimedHatches", Tag.TAG_LONG), s.claimedHatchPositions);
            readLongSet(t.getList("ClaimedPads", Tag.TAG_LONG), s.claimedPadPositions);
            s.destroyed = t.getBoolean("Destroyed");
            ListTag remList = t.getList("MaintenanceRemainders", Tag.TAG_COMPOUND);
            for (int i = 0; i < remList.size(); i++) {
                CompoundTag rc = remList.getCompound(i);
                String rk = rc.getString("RouteKey");
                long rFe = Math.floorMod(rc.getLong("Fe"), AscensionConstants.MAINTENANCE_PERIOD_TICKS);
                long rMana = Math.floorMod(rc.getLong("Mana"), AscensionConstants.MAINTENANCE_PERIOD_TICKS);
                long rSource = Math.floorMod(rc.getLong("Source"), AscensionConstants.MAINTENANCE_PERIOD_TICKS);
                s.maintenanceRemaindersByRoute.put(rk, new long[]{rFe, rMana, rSource});
            }
            ListTag stepModList = t.getList("MaintenanceStepMods", Tag.TAG_COMPOUND);
            for (int i = 0; i < stepModList.size(); i++) {
                CompoundTag sc = stepModList.getCompound(i);
                String rk = sc.getString("RouteKey");
                int mFe = Math.floorMod(sc.getInt("Fe"), AscensionConstants.MAINTENANCE_PERIOD_TICKS);
                int mMana = Math.floorMod(sc.getInt("Mana"), AscensionConstants.MAINTENANCE_PERIOD_TICKS);
                int mSource = Math.floorMod(sc.getInt("Source"), AscensionConstants.MAINTENANCE_PERIOD_TICKS);
                s.maintenanceStepModByRoute.put(rk, new int[]{mFe, mMana, mSource});
            }
            s.maintenanceBufferTicks = t.contains("MaintenanceBufferTicks", Tag.TAG_INT)
                ? Math.max(0, Math.min(AscensionConstants.MAINTENANCE_BUFFER_TICKS, t.getInt("MaintenanceBufferTicks")))
                : 0;
            s.maintenanceAccountedTicks = Math.max(0L, t.getLong("MaintenanceAccountedTicks"));
            s.maintenanceUnstable = t.getBoolean("MaintenanceUnstable");
            s.closingStartLengthFrac = t.contains("ClosingStartLengthFrac", Tag.TAG_DOUBLE)
                ? Math.max(0.025, Math.min(1.0, t.getDouble("ClosingStartLengthFrac")))
                : 1.0;
            s.closingStartOpenFrac = t.contains("ClosingStartOpenFrac", Tag.TAG_DOUBLE)
                ? Math.max(0.0, Math.min(1.08, t.getDouble("ClosingStartOpenFrac")))
                : 1.0;
            s.riftRouteLocked = t.getBoolean("RiftRouteLocked");
            s.lastActiveTick = Math.max(0L, t.getLong("LastActiveTick"));
            ListTag shieldHoldList = t.getList("VoyageShieldSourceHolds", Tag.TAG_COMPOUND);
            for (int i = 0; i < shieldHoldList.size(); i++) {
                CompoundTag shc = shieldHoldList.getCompound(i);
                String vid = shc.getString("VoyageId");
                if (!vid.isEmpty()) {
                    s.voyageShieldSourceHolds.put(vid, Math.max(0L, shc.getLong("Source")));
                }
            }
            return s;
        }
    }

    // -------------------------------------------------------------------------
    // ReturnRight, WreckageClaim, PendingEyeClaim, StrandedCargoRecord, UnderTierConfirm
    // -------------------------------------------------------------------------
    public static final class ReturnRight {
        public final UUID playerUuid;
        public final String voyageId;
        public final String landingDimension;
        public final BlockPos landingPos;
        public final String returnDimension;
        public final BlockPos returnPos;
        public final BlockPos originControllerPos;
        public boolean lockedInProgress;
        public boolean emergencyMode;

        public ReturnRight(
            UUID playerUuid,
            String voyageId,
            String landingDimension,
            BlockPos landingPos,
            String returnDimension,
            BlockPos returnPos,
            BlockPos originControllerPos
        ) {
            this.playerUuid = Objects.requireNonNull(playerUuid, "playerUuid");
            this.voyageId = Objects.requireNonNull(voyageId, "voyageId");
            this.landingDimension = Objects.requireNonNull(landingDimension, "landingDimension");
            this.landingPos = landingPos.immutable();
            this.returnDimension = returnDimension != null ? returnDimension : AscensionConstants.OVERWORLD_DIMENSION;
            this.returnPos = returnPos.immutable();
            this.originControllerPos = originControllerPos.immutable();
        }

        public CompoundTag toTag() {
            CompoundTag t = new CompoundTag();
            t.putUUID("PlayerUuid", playerUuid);
            t.putString("VoyageId", voyageId);
            t.putString("LandingDimension", landingDimension);
            t.putLong("LandingPos", landingPos.asLong());
            t.putString("ReturnDimension", returnDimension);
            t.putLong("ReturnPos", returnPos.asLong());
            t.putLong("OriginControllerPos", originControllerPos.asLong());
            // Transient runtime return locks must never persist locked across server restarts
            t.putBoolean("LockedInProgress", false);
            t.putBoolean("EmergencyMode", false);
            return t;
        }

        public static ReturnRight fromTag(CompoundTag t) {
            ReturnRight r = new ReturnRight(
                t.getUUID("PlayerUuid"),
                t.getString("VoyageId"),
                t.getString("LandingDimension"),
                BlockPos.of(t.getLong("LandingPos")),
                t.getString("ReturnDimension"),
                BlockPos.of(t.getLong("ReturnPos")),
                BlockPos.of(t.getLong("OriginControllerPos"))
            );
            // Force-clear transient runtime locks on load to prevent post-restart deadlock
            r.lockedInProgress = false;
            r.emergencyMode = false;
            return r;
        }
    }

    public static final class WreckageClaim {
        public final String voyageId;
        public final UUID playerUuid;
        public final String originDimension;
        public final BlockPos originPos;
        public CompoundTag tenSlotInventoryTag;
        public String sealedFuelFluidId;
        public long sealedFuelMb;
        public boolean rocketClaimed;
        public boolean claimed;

        public WreckageClaim(
            String voyageId,
            UUID playerUuid,
            String originDimension,
            BlockPos originPos,
            @Nullable CompoundTag tenSlotInventoryTag
        ) {
            this(voyageId, playerUuid, originDimension, originPos, tenSlotInventoryTag, DEFAULT_FUEL_FLUID_ID, 0L);
        }

        public WreckageClaim(
            String voyageId,
            UUID playerUuid,
            String originDimension,
            BlockPos originPos,
            @Nullable CompoundTag tenSlotInventoryTag,
            @Nullable String sealedFuelFluidId,
            long sealedFuelMb
        ) {
            this.voyageId = Objects.requireNonNull(voyageId, "voyageId");
            this.playerUuid = Objects.requireNonNull(playerUuid, "playerUuid");
            this.originDimension = originDimension != null ? originDimension : AscensionConstants.OVERWORLD_DIMENSION;
            this.originPos = originPos.immutable();
            this.tenSlotInventoryTag = tenSlotInventoryTag != null ? tenSlotInventoryTag.copy() : new CompoundTag();
            this.sealedFuelFluidId = normalizeFuelFluidId(sealedFuelFluidId);
            this.sealedFuelMb = Math.max(0L, sealedFuelMb);
            this.rocketClaimed = true;
        }

        public CompoundTag toTag() {
            CompoundTag t = new CompoundTag();
            t.putString("VoyageId", voyageId);
            t.putUUID("PlayerUuid", playerUuid);
            t.putString("OriginDimension", originDimension);
            t.putLong("OriginPos", originPos.asLong());
            t.put("TenSlotInventory", tenSlotInventoryTag.copy());
            t.putString("SealedFuelFluidId", normalizeFuelFluidId(sealedFuelFluidId));
            t.putLong("SealedFuelMb", Math.max(0L, sealedFuelMb));
            t.putBoolean("RocketClaimed", rocketClaimed);
            t.putBoolean("Claimed", claimed);
            return t;
        }

        public static WreckageClaim fromTag(CompoundTag t) {
            String fuelFluidId = t.contains("SealedFuelFluidId", Tag.TAG_STRING)
                ? t.getString("SealedFuelFluidId")
                : DEFAULT_FUEL_FLUID_ID;
            WreckageClaim w = new WreckageClaim(
                t.getString("VoyageId"),
                t.getUUID("PlayerUuid"),
                t.getString("OriginDimension"),
                BlockPos.of(t.getLong("OriginPos")),
                t.getCompound("TenSlotInventory"),
                fuelFluidId,
                t.getLong("SealedFuelMb")
            );
            w.rocketClaimed = !t.contains("RocketClaimed") || t.getBoolean("RocketClaimed");
            w.claimed = t.getBoolean("Claimed");
            return w;
        }
    }

    public static final class PendingEyeClaim {
        public final String voyageId;
        public final UUID playerUuid;
        public final String eyeItemId;
        public final BlockPos brokenControllerPos;
        public boolean claimed;

        public PendingEyeClaim(String voyageId, UUID playerUuid, String eyeItemId, BlockPos brokenControllerPos) {
            this.voyageId = Objects.requireNonNull(voyageId, "voyageId");
            this.playerUuid = Objects.requireNonNull(playerUuid, "playerUuid");
            this.eyeItemId = Objects.requireNonNull(eyeItemId, "eyeItemId");
            this.brokenControllerPos = brokenControllerPos.immutable();
        }

        public CompoundTag toTag() {
            CompoundTag t = new CompoundTag();
            t.putString("VoyageId", voyageId);
            t.putUUID("PlayerUuid", playerUuid);
            t.putString("EyeItemId", eyeItemId);
            t.putLong("BrokenControllerPos", brokenControllerPos.asLong());
            t.putBoolean("Claimed", claimed);
            return t;
        }

        public static PendingEyeClaim fromTag(CompoundTag t) {
            PendingEyeClaim c = new PendingEyeClaim(
                t.getString("VoyageId"),
                t.getUUID("PlayerUuid"),
                t.getString("EyeItemId"),
                BlockPos.of(t.getLong("BrokenControllerPos"))
            );
            c.claimed = t.getBoolean("Claimed");
            return c;
        }
    }

    public static final class StrandedCargoRecord {
        public final String voyageId;
        public final UUID playerUuid;
        public final String dimension;
        public final BlockPos blockPos;
        public final String rocketItemId;
        public final int rocketTier;
        public final long remainingFuelMb;
        public final long sealedFuelMb;
        public final String sealedFuelFluidId;
        public CompoundTag cargoInventoryTag;
        public boolean rocketClaimed;
        public boolean claimed;

        public StrandedCargoRecord(
            String voyageId,
            UUID playerUuid,
            String dimension,
            BlockPos blockPos,
            String rocketItemId,
            int rocketTier,
            long remainingFuelMb,
            @Nullable CompoundTag cargoInventoryTag
        ) {
            this(
                voyageId,
                playerUuid,
                dimension,
                blockPos,
                rocketItemId,
                rocketTier,
                remainingFuelMb,
                DEFAULT_FUEL_FLUID_ID,
                cargoInventoryTag
            );
        }

        public StrandedCargoRecord(
            String voyageId,
            UUID playerUuid,
            String dimension,
            BlockPos blockPos,
            String rocketItemId,
            int rocketTier,
            long remainingFuelMb,
            @Nullable String sealedFuelFluidId,
            @Nullable CompoundTag cargoInventoryTag
        ) {
            this.voyageId = Objects.requireNonNull(voyageId, "voyageId");
            this.playerUuid = Objects.requireNonNull(playerUuid, "playerUuid");
            this.dimension = Objects.requireNonNull(dimension, "dimension");
            this.blockPos = blockPos.immutable();
            this.rocketItemId = rocketItemId != null ? rocketItemId : "";
            this.rocketTier = rocketTier;
            this.remainingFuelMb = Math.max(0L, remainingFuelMb);
            this.sealedFuelMb = this.remainingFuelMb;
            this.sealedFuelFluidId = normalizeFuelFluidId(sealedFuelFluidId);
            this.cargoInventoryTag = cargoInventoryTag != null ? cargoInventoryTag.copy() : new CompoundTag();
            this.rocketClaimed = this.rocketItemId.isEmpty();
        }

        public CompoundTag toTag() {
            CompoundTag t = new CompoundTag();
            t.putString("VoyageId", voyageId);
            t.putUUID("PlayerUuid", playerUuid);
            t.putString("Dimension", dimension);
            t.putLong("BlockPos", blockPos.asLong());
            t.putString("RocketItemId", rocketItemId);
            t.putInt("RocketTier", rocketTier);
            t.putLong("RemainingFuelMb", remainingFuelMb);
            t.putLong("SealedFuelMb", sealedFuelMb);
            t.putString("SealedFuelFluidId", normalizeFuelFluidId(sealedFuelFluidId));
            t.put("CargoInventory", cargoInventoryTag.copy());
            t.putBoolean("RocketClaimed", rocketClaimed);
            t.putBoolean("Claimed", claimed);
            return t;
        }

        public static StrandedCargoRecord fromTag(CompoundTag t) {
            long fuelMb = t.contains("RemainingFuelMb") ? t.getLong("RemainingFuelMb") : t.getLong("SealedFuelMb");
            String fuelFluidId = t.contains("SealedFuelFluidId", Tag.TAG_STRING)
                ? t.getString("SealedFuelFluidId")
                : DEFAULT_FUEL_FLUID_ID;
            StrandedCargoRecord s = new StrandedCargoRecord(
                t.getString("VoyageId"),
                t.getUUID("PlayerUuid"),
                t.getString("Dimension"),
                BlockPos.of(t.getLong("BlockPos")),
                t.getString("RocketItemId"),
                t.getInt("RocketTier"),
                fuelMb,
                fuelFluidId,
                t.getCompound("CargoInventory")
            );
            s.claimed = t.getBoolean("Claimed");
            s.rocketClaimed = t.contains("RocketClaimed")
                ? t.getBoolean("RocketClaimed")
                : (s.claimed || s.rocketItemId.isEmpty());
            return s;
        }
    }

    public static final class UnderTierConfirm {
        public final UUID playerUuid;
        public final UUID rocketUuid;
        public final String targetDimension;
        public final long promptTick;
        public final long expireTick;
        public boolean releasedAfterPrompt;

        public UnderTierConfirm(
            UUID playerUuid,
            UUID rocketUuid,
            String targetDimension,
            long promptTick,
            long expireTick,
            boolean releasedAfterPrompt
        ) {
            this.playerUuid = Objects.requireNonNull(playerUuid, "playerUuid");
            this.rocketUuid = Objects.requireNonNull(rocketUuid, "rocketUuid");
            this.targetDimension = Objects.requireNonNull(targetDimension, "targetDimension");
            this.promptTick = promptTick;
            this.expireTick = expireTick;
            this.releasedAfterPrompt = releasedAfterPrompt;
        }

        public CompoundTag toTag() {
            CompoundTag t = new CompoundTag();
            t.putUUID("PlayerUuid", playerUuid);
            t.putUUID("RocketUuid", rocketUuid);
            t.putString("TargetDimension", targetDimension);
            t.putLong("PromptTick", promptTick);
            t.putLong("ExpireTick", expireTick);
            t.putBoolean("ReleasedAfterPrompt", releasedAfterPrompt);
            return t;
        }

        public static UnderTierConfirm fromTag(CompoundTag t) {
            return new UnderTierConfirm(
                t.getUUID("PlayerUuid"),
                t.getUUID("RocketUuid"),
                t.getString("TargetDimension"),
                t.getLong("PromptTick"),
                t.getLong("ExpireTick"),
                t.getBoolean("ReleasedAfterPrompt")
            );
        }
    }

    // -------------------------------------------------------------------------
    public static final String FIRST_IGNITION_PART_ROCKET = "rocket";
    public static final String FIRST_IGNITION_PART_FUEL = "fuel";
    public static final String FIRST_IGNITION_PART_EYE = "eye";

    // Storage Maps
    // -------------------------------------------------------------------------
    private final Map<String, VoyageRecord> voyages = new LinkedHashMap<>();
    private final Map<Long, StationRecord> stationsByPos = new LinkedHashMap<>();
    private final Map<UUID, StationRecord> stationsByUuid = new LinkedHashMap<>();

    private final Map<UUID, Set<String>> playerSurfaceVisits = new LinkedHashMap<>();
    private final Map<UUID, Set<String>> teamSurfaceVisits = new LinkedHashMap<>();
    private final Set<UUID> playerNasaT1Certs = new LinkedHashSet<>();
    private final Set<UUID> teamNasaT1Certs = new LinkedHashSet<>();
    private final Set<UUID> playerFirstIgnitionAssemblies = new LinkedHashSet<>();
    private final Set<UUID> teamFirstIgnitionAssemblies = new LinkedHashSet<>();
    private final Map<UUID, Set<String>> playerFirstIgnitionParts = new LinkedHashMap<>();
    private final Map<UUID, Set<String>> teamFirstIgnitionParts = new LinkedHashMap<>();
    private final Map<String, UUID> nasaWorkbenchOwnerByDimPos = new LinkedHashMap<>();
    private final Set<UUID> teamBloodAltarTier4 = new LinkedHashSet<>();

    private final Map<UUID, ReturnRight> activeReturnRights = new LinkedHashMap<>();
    private final Map<String, WreckageClaim> wreckageClaims = new LinkedHashMap<>();
    private final Map<String, PendingEyeClaim> pendingEyeClaims = new LinkedHashMap<>();
    private final Map<String, StrandedCargoRecord> strandedCargos = new LinkedHashMap<>();
    private final Set<String> settledClaimVoyageIds = new LinkedHashSet<>();
    private final Map<UUID, UnderTierConfirm> underTierConfirms = new LinkedHashMap<>();
    /** Transient O(1) index rebuilt on load: rocket UUID -> voyageId awaiting late source-rocket recovery. */
    private final Map<UUID, String> pendingRecoveryByRocketUuid = new LinkedHashMap<>();
    /** Transient O(1) index rebuilt on load: rocket UUID -> latest unsettled voyageId (RESERVED/IGNITED/pending-ABORTED). */
    private final Map<UUID, String> unsettledVoyageByRocketUuid = new LinkedHashMap<>();

    private AscensionLedgerData() {}

    /** Creates an isolated offline instance for JVM unit tests without {@code ServerLevel}. */
    public static AscensionLedgerData createForTest() {
        return new AscensionLedgerData();
    }

    public static AscensionLedgerData get(ServerLevel level) {
        return level.getServer().overworld().getDataStorage().computeIfAbsent(
            new Factory<>(AscensionLedgerData::new, AscensionLedgerData::load),
            DATA_NAME
        );
    }

    // -------------------------------------------------------------------------
    // SavedData Serialization / Deserialization
    // -------------------------------------------------------------------------
    public static AscensionLedgerData load(CompoundTag tag, @Nullable HolderLookup.Provider registries) {
        AscensionLedgerData data = new AscensionLedgerData();

        ListTag voyageList = tag.getList("Voyages", Tag.TAG_COMPOUND);
        for (int i = 0; i < voyageList.size(); i++) {
            VoyageRecord rec = VoyageRecord.fromTag(voyageList.getCompound(i));
            if (!rec.voyageId.isEmpty()) {
                data.voyages.put(rec.voyageId, rec);
                if (rec.pendingSourceRocketRecovery && !rec.cargoHandedOver && rec.rocketUuid != null) {
                    data.pendingRecoveryByRocketUuid.put(rec.rocketUuid, rec.voyageId);
                }
                data.syncUnsettledVoyageRocketIndex(rec);
            }
        }

        ListTag stationList = tag.getList("Stations", Tag.TAG_COMPOUND);
        for (int i = 0; i < stationList.size(); i++) {
            StationRecord st = StationRecord.fromTag(stationList.getCompound(i));
            data.stationsByPos.put(st.controllerPos.asLong(), st);
            data.stationsByUuid.put(st.controllerUuid, st);
        }

        readUuidStringSetMap(tag.getList("PlayerSurfaceVisits", Tag.TAG_COMPOUND), data.playerSurfaceVisits);
        readUuidStringSetMap(tag.getList("TeamSurfaceVisits", Tag.TAG_COMPOUND), data.teamSurfaceVisits);
        readUuidSet(tag.getList("PlayerNasaT1Certs", Tag.TAG_STRING), data.playerNasaT1Certs);
        readUuidSet(tag.getList("TeamNasaT1Certs", Tag.TAG_STRING), data.teamNasaT1Certs);
        readUuidSet(tag.getList("PlayerFirstIgnitionAssemblies", Tag.TAG_STRING), data.playerFirstIgnitionAssemblies);
        readUuidSet(tag.getList("TeamFirstIgnitionAssemblies", Tag.TAG_STRING), data.teamFirstIgnitionAssemblies);
        readUuidStringSetMap(tag.getList("PlayerFirstIgnitionParts", Tag.TAG_COMPOUND), data.playerFirstIgnitionParts);
        readUuidStringSetMap(tag.getList("TeamFirstIgnitionParts", Tag.TAG_COMPOUND), data.teamFirstIgnitionParts);
        readStringUuidMap(tag.getList("NasaWorkbenchOwners", Tag.TAG_COMPOUND), data.nasaWorkbenchOwnerByDimPos);
        readLegacyLongUuidMapToOverworld(tag.getList("NasaWorkbenchTeams", Tag.TAG_COMPOUND), data.nasaWorkbenchOwnerByDimPos);
        readUuidSet(tag.getList("TeamBloodAltarT4", Tag.TAG_STRING), data.teamBloodAltarTier4);

        ListTag returnList = tag.getList("ReturnRights", Tag.TAG_COMPOUND);
        for (int i = 0; i < returnList.size(); i++) {
            ReturnRight r = ReturnRight.fromTag(returnList.getCompound(i));
            data.activeReturnRights.put(r.playerUuid, r);
        }

        ListTag wreckList = tag.getList("WreckageClaims", Tag.TAG_COMPOUND);
        for (int i = 0; i < wreckList.size(); i++) {
            WreckageClaim w = WreckageClaim.fromTag(wreckList.getCompound(i));
            data.wreckageClaims.put(w.voyageId, w);
            data.settledClaimVoyageIds.add(w.voyageId);
        }

        ListTag eyeClaimList = tag.getList("PendingEyeClaims", Tag.TAG_COMPOUND);
        for (int i = 0; i < eyeClaimList.size(); i++) {
            PendingEyeClaim c = PendingEyeClaim.fromTag(eyeClaimList.getCompound(i));
            data.pendingEyeClaims.put(c.voyageId, c);
        }

        ListTag strandedList = tag.getList("StrandedCargos", Tag.TAG_COMPOUND);
        for (int i = 0; i < strandedList.size(); i++) {
            StrandedCargoRecord s = StrandedCargoRecord.fromTag(strandedList.getCompound(i));
            data.strandedCargos.put(s.voyageId, s);
            data.settledClaimVoyageIds.add(s.voyageId);
        }

        readStringSet(tag.getList("SettledClaimVoyageIds", Tag.TAG_STRING), data.settledClaimVoyageIds);

        ListTag confirmList = tag.getList("UnderTierConfirms", Tag.TAG_COMPOUND);
        for (int i = 0; i < confirmList.size(); i++) {
            UnderTierConfirm c = UnderTierConfirm.fromTag(confirmList.getCompound(i));
            data.underTierConfirms.put(c.playerUuid, c);
        }

        data.clearTransientLocksOnLoad();
        return data;
    }

    @Override
    public synchronized CompoundTag save(CompoundTag tag, @Nullable HolderLookup.Provider registries) {
        ListTag voyageList = new ListTag();
        for (VoyageRecord rec : voyages.values()) voyageList.add(rec.toTag());
        tag.put("Voyages", voyageList);

        ListTag stationList = new ListTag();
        for (StationRecord st : stationsByPos.values()) stationList.add(st.toTag());
        tag.put("Stations", stationList);

        tag.put("PlayerSurfaceVisits", writeUuidStringSetMap(playerSurfaceVisits));
        tag.put("TeamSurfaceVisits", writeUuidStringSetMap(teamSurfaceVisits));
        tag.put("PlayerNasaT1Certs", writeUuidSet(playerNasaT1Certs));
        tag.put("TeamNasaT1Certs", writeUuidSet(teamNasaT1Certs));
        tag.put("PlayerFirstIgnitionAssemblies", writeUuidSet(playerFirstIgnitionAssemblies));
        tag.put("TeamFirstIgnitionAssemblies", writeUuidSet(teamFirstIgnitionAssemblies));
        tag.put("PlayerFirstIgnitionParts", writeUuidStringSetMap(playerFirstIgnitionParts));
        tag.put("TeamFirstIgnitionParts", writeUuidStringSetMap(teamFirstIgnitionParts));
        tag.put("NasaWorkbenchOwners", writeStringUuidMap(nasaWorkbenchOwnerByDimPos));
        tag.put("TeamBloodAltarT4", writeUuidSet(teamBloodAltarTier4));

        ListTag returnList = new ListTag();
        for (ReturnRight r : activeReturnRights.values()) returnList.add(r.toTag());
        tag.put("ReturnRights", returnList);

        ListTag wreckList = new ListTag();
        for (WreckageClaim w : wreckageClaims.values()) wreckList.add(w.toTag());
        tag.put("WreckageClaims", wreckList);

        ListTag eyeClaimList = new ListTag();
        for (PendingEyeClaim c : pendingEyeClaims.values()) eyeClaimList.add(c.toTag());
        tag.put("PendingEyeClaims", eyeClaimList);

        ListTag strandedList = new ListTag();
        for (StrandedCargoRecord s : strandedCargos.values()) strandedList.add(s.toTag());
        tag.put("StrandedCargos", strandedList);

        tag.put("SettledClaimVoyageIds", writeStringSet(settledClaimVoyageIds));

        ListTag confirmList = new ListTag();
        for (UnderTierConfirm c : underTierConfirms.values()) confirmList.add(c.toTag());
        tag.put("UnderTierConfirms", confirmList);

        return tag;
    }

    // -------------------------------------------------------------------------
    // Voyage State Machine Methods
    // -------------------------------------------------------------------------
    private static boolean isVoyageUnsettledForRocketIndex(@Nullable VoyageRecord v) {
        if (v == null || v.rocketUuid == null || v.cargoHandedOver) {
            return false;
        }
        return v.state == VoyageState.RESERVED
            || v.state == VoyageState.IGNITED
            || (v.state == VoyageState.ABORTED && v.pendingSourceRocketRecovery);
    }

    private void syncUnsettledVoyageRocketIndex(@Nullable VoyageRecord v) {
        if (v == null || v.rocketUuid == null) return;
        if (isVoyageUnsettledForRocketIndex(v)) {
            String existingId = unsettledVoyageByRocketUuid.get(v.rocketUuid);
            if (existingId != null && !existingId.equals(v.voyageId)
                && v.state == VoyageState.ABORTED && v.pendingSourceRocketRecovery) {
                VoyageRecord existing = voyages.get(existingId);
                if (existing != null && !existing.cargoHandedOver
                    && (existing.state == VoyageState.IGNITED || existing.state == VoyageState.RESERVED)) {
                    return;
                }
            }
            unsettledVoyageByRocketUuid.put(v.rocketUuid, v.voyageId);
        } else {
            unsettledVoyageByRocketUuid.remove(v.rocketUuid, v.voyageId);
        }
    }

    public synchronized boolean registerVoyage(VoyageRecord record) {
        if (record == null || record.voyageId.isEmpty() || voyages.containsKey(record.voyageId)) {
            return false;
        }
        voyages.put(record.voyageId, record);
        syncUnsettledVoyageRocketIndex(record);
        setDirty();
        return true;
    }

    @Nullable
    public synchronized VoyageRecord getVoyage(@Nullable String voyageId) {
        return voyageId == null ? null : voyages.get(voyageId);
    }

    public synchronized List<VoyageRecord> getVoyagesInState(@Nullable VoyageState state) {
        if (state == null) return List.of();
        List<VoyageRecord> out = new ArrayList<>();
        for (VoyageRecord rec : voyages.values()) {
            if (rec.state == state) {
                out.add(rec);
            }
        }
        return List.copyOf(out);
    }

    /**
     * Clears transient runtime locks on load so server restarts never leave players deadlocked.
     */
    public synchronized void clearTransientLocksOnLoad() {
        boolean changed = false;
        for (ReturnRight r : activeReturnRights.values()) {
            if (r.lockedInProgress || r.emergencyMode) {
                r.lockedInProgress = false;
                r.emergencyMode = false;
                changed = true;
            }
        }
        if (changed) setDirty();
    }

    /**
     * Reconciles transient voyage and return-lock states on server startup.
     * Clears expired return locks, resets un-handed-over RECOVERING voyages to LANDED,
     * and settles already-handed-over RECOVERING voyages to SETTLED.
     * Callers inspect {@link #getVoyagesInState(VoyageState)} for {@link VoyageState#TRANSFERRING}.
     */
    public synchronized void reconcileTransientStatesOnStartup() {
        boolean changed = false;
        for (ReturnRight r : activeReturnRights.values()) {
            if (r.lockedInProgress || r.emergencyMode) {
                r.lockedInProgress = false;
                r.emergencyMode = false;
                changed = true;
            }
        }
        for (VoyageRecord v : voyages.values()) {
            if (v.state == VoyageState.RECOVERING) {
                v.state = v.cargoHandedOver ? VoyageState.SETTLED : VoyageState.LANDED;
                syncUnsettledVoyageRocketIndex(v);
                changed = true;
            } else if (v.state == VoyageState.RESERVED) {
                // P1-3: Clean up ownerless RESERVED preload entries on startup without touching stations or refunding eyes.
                StationRecord st = stationsByUuid.get(v.controllerUuid);
                boolean lockedOnStation = st != null && v.voyageId.equals(st.eyeReservedByVoyageId);
                if (!lockedOnStation) {
                    v.state = VoyageState.ABORTED;
                    v.eyeSettled = true;
                    v.energySettled = true;
                    syncUnsettledVoyageRocketIndex(v);
                    changed = true;
                }
            }
        }
        if (changed) setDirty();
    }

    public synchronized boolean transitionVoyage(String voyageId, VoyageState nextState) {
        VoyageRecord rec = voyages.get(voyageId);
        if (rec == null || !rec.state.canTransitionTo(nextState)) {
            return false;
        }
        rec.state = nextState;
        syncUnsettledVoyageRocketIndex(rec);
        setDirty();
        return true;
    }

    /**
     * P0-R8: Persistently marks a voyage as awaiting late source-rocket recovery when the rocket
     * entity was not yet loaded at abort/broken-controller time. Completely independent of any
     * destroyed or newly rebuilt {@link StationRecord}.
     */
    public synchronized boolean markPendingSourceRocketRecovery(@Nullable String voyageId) {
        if (voyageId == null || voyageId.isEmpty()) return false;
        VoyageRecord v = voyages.get(voyageId);
        if (v == null || v.rocketUuid == null || v.cargoHandedOver || hasClaimForVoyage(voyageId)) {
            return false;
        }
        boolean changed = !v.pendingSourceRocketRecovery
            || !voyageId.equals(pendingRecoveryByRocketUuid.get(v.rocketUuid));
        v.pendingSourceRocketRecovery = true;
        pendingRecoveryByRocketUuid.put(v.rocketUuid, v.voyageId);
        syncUnsettledVoyageRocketIndex(v);
        if (changed) setDirty();
        return true;
    }

    /**
     * P0-R8: Clears persistent late source-rocket recovery for {@code voyageId}, conditionally
     * removing ONLY the exact {@code (rocketUuid, voyageId)} index entry.
     */
    public synchronized boolean clearPendingSourceRocketRecovery(@Nullable String voyageId) {
        if (voyageId == null || voyageId.isEmpty()) return false;
        VoyageRecord v = voyages.get(voyageId);
        if (v == null) return false;
        boolean changed = v.pendingSourceRocketRecovery;
        v.pendingSourceRocketRecovery = false;
        if (v.rocketUuid != null) {
            changed |= pendingRecoveryByRocketUuid.remove(v.rocketUuid, v.voyageId);
        }
        syncUnsettledVoyageRocketIndex(v);
        if (changed) setDirty();
        return changed;
    }

    /**
     * P0-R8: O(1) lookup by rocket UUID returning an active pending source-rocket recovery voyage.
     * Auto-prunes stale entries whose cargo was already handed over or claimed.
     */
    @Nullable
    public synchronized VoyageRecord findPendingSourceRecoveryByRocket(@Nullable UUID rocketUuid) {
        if (rocketUuid == null) return null;
        String vid = pendingRecoveryByRocketUuid.get(rocketUuid);
        if (vid == null) return null;
        VoyageRecord v = voyages.get(vid);
        if (v == null || !v.pendingSourceRocketRecovery || v.cargoHandedOver || hasClaimForVoyage(vid)) {
            pendingRecoveryByRocketUuid.remove(rocketUuid, vid);
            if (v != null && v.pendingSourceRocketRecovery && (v.cargoHandedOver || hasClaimForVoyage(vid))) {
                v.pendingSourceRocketRecovery = false;
                setDirty();
            }
            return null;
        }
        return v;
    }

    /** P0-R8: Returns all voyages currently awaiting late source-rocket entity recovery. */
    public synchronized List<VoyageRecord> getPendingSourceRecoveryVoyages() {
        if (pendingRecoveryByRocketUuid.isEmpty()) return List.of();
        List<VoyageRecord> out = new ArrayList<>();
        for (VoyageRecord v : voyages.values()) {
            if (v.pendingSourceRocketRecovery && !v.cargoHandedOver && !hasClaimForVoyage(v.voyageId)) {
                out.add(v);
            }
        }
        return List.copyOf(out);
    }

    /**
     * P1-R9: Persists actual remaining fuel immediately after native {@code Rocket#consumeFuel(false)}.
     * Zero ({@code 0L}) is a first-class recorded value preventing cold-restart rebound to pre-burn NBT.
     */
    public synchronized boolean recordPostIgnitionFuel(
        @Nullable String voyageId,
        @Nullable String fluidId,
        long remainingFuelMb
    ) {
        if (voyageId == null || voyageId.isEmpty()) return false;
        VoyageRecord v = voyages.get(voyageId);
        if (v == null) return false;
        long clamped = Math.max(0L, remainingFuelMb);
        String effFluid = clamped > 0L && fluidId != null ? fluidId.trim() : "";
        v.postIgnitionFuelRecorded = true;
        v.postIgnitionFuelFluidId = effFluid;
        v.postIgnitionFuelMb = clamped;
        if (!v.cargoHandedOver) {
            v.sealedFuelMb = clamped;
            v.sealedFuelFluidId = effFluid;
        }
        syncUnsettledVoyageRocketIndex(v);
        setDirty();
        return true;
    }

    /**
     * P1-R9 / P2-R10: O(1) lookup by rocket UUID returning the latest unsettled voyage
     * (RESERVED, IGNITED, or pending-recovery ABORTED), auto-pruning stale settled entries.
     */
    @Nullable
    public synchronized VoyageRecord findLatestUnsettledVoyageByRocket(@Nullable UUID rocketUuid) {
        if (rocketUuid == null) return null;
        String vid = unsettledVoyageByRocketUuid.get(rocketUuid);
        if (vid != null) {
            VoyageRecord v = voyages.get(vid);
            if (isVoyageUnsettledForRocketIndex(v)) {
                return v;
            }
            unsettledVoyageByRocketUuid.remove(rocketUuid, vid);
        }
        return findPendingSourceRecoveryByRocket(rocketUuid);
    }

    /** Atomic single-handover guard preventing duplicate cargo delivery/spawning. */
    public synchronized boolean markCargoHandedOverOnce(String voyageId) {
        VoyageRecord rec = voyages.get(voyageId);
        if (rec == null || rec.cargoHandedOver || rec.frozenForAudit) {
            return false;
        }
        rec.cargoHandedOver = true;
        syncUnsettledVoyageRocketIndex(rec);
        setDirty();
        return true;
    }

    /** Atomic single-commit guard for orbital space-station construction. */
    public synchronized boolean markStationBuildCommittedOnce(String voyageId) {
        VoyageRecord rec = voyages.get(voyageId);
        if (rec == null || !rec.isStationBuild || rec.stationBuildCommitted) {
            return false;
        }
        rec.stationBuildCommitted = true;
        setDirty();
        return true;
    }

    public synchronized void freezeVoyageForAudit(String voyageId) {
        VoyageRecord rec = voyages.get(voyageId);
        if (rec != null && !rec.frozenForAudit) {
            rec.frozenForAudit = true;
            setDirty();
        }
    }

    // -------------------------------------------------------------------------
    // Station State, II-B Eye State Machine & Batched 3-Energy Accounting
    // -------------------------------------------------------------------------
    public synchronized StationRecord getOrCreateStation(BlockPos controllerPos, @Nullable UUID preferredUuid) {
        long key = controllerPos.asLong();
        StationRecord existing = stationsByPos.get(key);
        if (existing != null) {
            if (existing.destroyed) {
                existing.destroyed = false;
                setDirty();
            }
            return existing;
        }
        UUID uuid = preferredUuid != null ? preferredUuid : UUID.randomUUID();
        StationRecord created = new StationRecord(controllerPos, uuid);
        stationsByPos.put(key, created);
        stationsByUuid.put(uuid, created);
        setDirty();
        return created;
    }

    @Nullable
    public synchronized StationRecord getStation(BlockPos controllerPos) {
        return controllerPos == null ? null : stationsByPos.get(controllerPos.asLong());
    }

    @Nullable
    public synchronized StationRecord getStationByUuid(@Nullable UUID controllerUuid) {
        return controllerUuid == null ? null : stationsByUuid.get(controllerUuid);
    }

    public synchronized void markStationDestroyed(BlockPos controllerPos) {
        StationRecord st = stationsByPos.get(controllerPos.asLong());
        if (st != null && !st.destroyed) {
            st.destroyed = true;
            st.claimedHatchPositions.clear();
            st.claimedPadPositions.clear();
            setDirty();
        }
    }

    /** Reserves the station's inserted eye for a voyage (pre-ignition lock). */
    public synchronized boolean reserveEyeForVoyage(BlockPos controllerPos, String voyageId) {
        StationRecord st = stationsByPos.get(controllerPos.asLong());
        VoyageRecord voyage = voyages.get(voyageId);
        if (st == null || st.destroyed || voyage == null || voyage.eyeSettled) return false;
        if (st.insertedEyeId == null || !st.insertedEyeId.equals(voyage.eyeItemId)) return false;
        if (st.eyeReservedByVoyageId != null && !st.eyeReservedByVoyageId.equals(voyageId)) return false;
        st.eyeReservedByVoyageId = voyageId;
        st.activeVoyageId = voyageId;
        setDirty();
        return true;
    }

    /**
     * II-B idempotent eye consumption: ONLY valid on {@link EyeCommitReason#TRANSFER_COMMITTED}
     * or {@link EyeCommitReason#CONFIRMED_UNDER_TIER_BURST} AND ONLY when the station's eye slot
     * is physically locked by {@code voyageId} (or the locked eye was detached onto {@code voyage.detachedLockedEyeId}
     * when the controller broke during {@link VoyageState#TRANSFERRING}).
     */
    public synchronized boolean commitEyeConsumption(String voyageId, EyeCommitReason reason) {
        if (reason == null || voyageId == null || voyageId.isEmpty()) return false;
        VoyageRecord voyage = voyages.get(voyageId);
        if (voyage == null || voyage.eyeSettled) return false;

        if (voyage.detachedLockedEyeId != null && !voyage.detachedLockedEyeId.isEmpty()) {
            voyage.eyeSettled = true;
            voyage.eyeConsumed = true;
            voyage.detachedLockedEyeId = "";
            setDirty();
            return true;
        }

        StationRecord st = stationsByUuid.get(voyage.controllerUuid);
        if (st == null || !st.commitEyeConsumption(voyageId)) {
            return false;
        }
        voyage.eyeSettled = true;
        voyage.eyeConsumed = true;
        if (Objects.equals(st.activeVoyageId, voyageId)) {
            st.activeVoyageId = null;
        }
        setDirty();
        return true;
    }

    /**
     * II-B idempotent eye refund on abort/timeout/system fault.
     * Strictly requires physical lock ownership ({@code voyageId.equals(station.eyeReservedByVoyageId)})
     * OR a persisted {@code voyage.detachedLockedEyeId} transferred from a controller broken during
     * {@link VoyageState#TRANSFERRING}. An unreserved {@link VoyageState#RESERVED} preload can NEVER
     * conjure an eye into an empty slot or emit a {@link PendingEyeClaim}.
     */
    public synchronized boolean refundEyeOnAbort(String voyageId, @Nullable UUID fallbackOwnerUuid) {
        if (voyageId == null || voyageId.isEmpty()) return false;
        VoyageRecord voyage = voyages.get(voyageId);
        if (voyage == null || voyage.eyeSettled) return false;

        if (voyage.detachedLockedEyeId != null && !voyage.detachedLockedEyeId.isEmpty()) {
            String detachedEye = voyage.detachedLockedEyeId;
            voyage.eyeSettled = true;
            voyage.eyeConsumed = false;
            voyage.detachedLockedEyeId = "";
            if (!hasPendingEyeClaimForVoyage(voyageId)) {
                StationRecord st = stationsByUuid.get(voyage.controllerUuid);
                UUID owner = voyage.riderUuid != null
                    ? voyage.riderUuid
                    : (st != null && st.eyeOwnerUuid != null ? st.eyeOwnerUuid : fallbackOwnerUuid);
                BlockPos brokenPos = st != null ? st.controllerPos : voyage.originPos;
                if (owner != null) {
                    pendingEyeClaims.put(
                        voyageId,
                        new PendingEyeClaim(voyageId, owner, detachedEye, brokenPos)
                    );
                }
            }
            setDirty();
            return true;
        }

        StationRecord st = stationsByUuid.get(voyage.controllerUuid);
        if (st == null || !voyageId.equals(st.eyeReservedByVoyageId)) {
            return false;
        }

        voyage.eyeSettled = true;
        voyage.eyeConsumed = false;

        if (!st.destroyed) {
            st.refundEyeOnAbort(voyageId, voyage.eyeItemId);
            if (Objects.equals(st.activeVoyageId, voyageId)) {
                st.activeVoyageId = null;
            }
        } else {
            UUID stationEyeOwner = st.eyeOwnerUuid;
            st.insertedEyeId = null;
            st.eyeOwnerUuid = null;
            st.eyeReservedByVoyageId = null;
            if (Objects.equals(st.activeVoyageId, voyageId)) {
                st.activeVoyageId = null;
            }
            if (!hasPendingEyeClaimForVoyage(voyageId)) {
                // P0: Locked voyage eye ALWAYS belongs to voyage.riderUuid (fallback station.eyeOwnerUuid), NEVER breakerUuid.
                UUID owner = voyage.riderUuid != null
                    ? voyage.riderUuid
                    : (stationEyeOwner != null ? stationEyeOwner : fallbackOwnerUuid);
                if (owner != null) {
                    pendingEyeClaims.put(
                        voyageId,
                        new PendingEyeClaim(voyageId, owner, voyage.eyeItemId, st.controllerPos)
                    );
                }
            }
        }
        setDirty();
        return true;
    }

    /** Returns true if a PendingEyeClaim has already been issued for {@code voyageId} (claimed or unclaimed). */
    public synchronized boolean hasPendingEyeClaimForVoyage(@Nullable String voyageId) {
        return voyageId != null && !voyageId.isEmpty() && pendingEyeClaims.containsKey(voyageId);
    }

    /**
     * Records a unique {@link PendingEyeClaim} for an unreserved eye physically sitting inside
     * a station controller at the moment the controller block is broken.
     */
    public synchronized boolean recordBrokenStationUnreservedEye(
        String claimKey,
        UUID ownerUuid,
        String eyeItemId,
        BlockPos brokenPos
    ) {
        if (claimKey == null || claimKey.isEmpty() || ownerUuid == null || eyeItemId == null || eyeItemId.isEmpty() || brokenPos == null) {
            return false;
        }
        if (pendingEyeClaims.containsKey(claimKey)) {
            return false;
        }
        pendingEyeClaims.put(claimKey, new PendingEyeClaim(claimKey, ownerUuid, eyeItemId, brokenPos));
        setDirty();
        return true;
    }

    // Batched 3-energy long accounting (overflow-safe)
    public synchronized long depositEnergy(BlockPos controllerPos, long amount) {
        if (amount <= 0L) return 0L;
        StationRecord st = stationsByPos.get(controllerPos.asLong());
        if (st == null || st.destroyed) return 0L;
        long before = st.accountFe;
        st.accountFe = addSaturated(before, amount);
        long added = st.accountFe - before;
        if (added > 0L) setDirty();
        return added;
    }

    public synchronized long depositMana(BlockPos controllerPos, long amount) {
        if (amount <= 0L) return 0L;
        StationRecord st = stationsByPos.get(controllerPos.asLong());
        if (st == null || st.destroyed) return 0L;
        long before = st.accountMana;
        st.accountMana = addSaturated(before, amount);
        long added = st.accountMana - before;
        if (added > 0L) setDirty();
        return added;
    }

    public synchronized long depositSource(BlockPos controllerPos, long amount) {
        if (amount <= 0L) return 0L;
        StationRecord st = stationsByPos.get(controllerPos.asLong());
        if (st == null || st.destroyed) return 0L;
        long before = st.accountSource;
        st.accountSource = addSaturated(before, amount);
        long added = st.accountSource - before;
        if (added > 0L) setDirty();
        return added;
    }

    public static double computeChargeRatio(
        long fe, long mana, long source,
        long reqFe, long reqMana, long reqSource
    ) {
        double rFe = reqFe <= 0L ? 1.0 : Math.min(1.0, Math.max(0.0, (double) fe / (double) reqFe));
        double rMana = reqMana <= 0L ? 1.0 : Math.min(1.0, Math.max(0.0, (double) mana / (double) reqMana));
        double rSource = reqSource <= 0L ? 1.0 : Math.min(1.0, Math.max(0.0, (double) source / (double) reqSource));
        return Math.min(rFe, Math.min(rMana, rSource));
    }

    public synchronized double computeChargeRatio(BlockPos controllerPos, long reqFe, long reqMana, long reqSource) {
        StationRecord st = stationsByPos.get(controllerPos.asLong());
        if (st == null) return 0.0;
        return computeChargeRatio(st.accountFe, st.accountMana, st.accountSource, reqFe, reqMana, reqSource);
    }

    /**
     * Deducts only the required amounts for the target, preserving any surplus balance and
     * respecting all active per-voyage energy holds on the controller.
     */
    public synchronized boolean consumeEnergyForTarget(BlockPos controllerPos, long reqFe, long reqMana, long reqSource) {
        StationRecord st = stationsByPos.get(controllerPos.asLong());
        if (st == null || st.destroyed) return false;
        if (reqFe < 0L || reqMana < 0L || reqSource < 0L) return false;
        if (st.getAvailableFe() < reqFe || st.getAvailableMana() < reqMana || st.getAvailableSource() < reqSource) {
            return false;
        }
        st.accountFe -= reqFe;
        st.accountMana -= reqMana;
        st.accountSource -= reqSource;
        setDirty();
        return true;
    }

    public synchronized boolean reserveEnergyForOpening(BlockPos controllerPos, long reqFe, long reqMana, long reqSource) {
        StationRecord st = stationsByPos.get(controllerPos.asLong());
        if (st == null || st.destroyed) return false;
        if (!st.reserveEnergyForOpening(reqFe, reqMana, reqSource)) {
            return false;
        }
        setDirty();
        return true;
    }

    public synchronized boolean attachEnergyHoldToVoyage(
        BlockPos controllerPos,
        String voyageId,
        long reqFe,
        long reqMana,
        long reqSource
    ) {
        StationRecord st = stationsByPos.get(controllerPos.asLong());
        if (st == null || st.destroyed) return false;
        if (!st.attachEnergyHoldToVoyage(voyageId, reqFe, reqMana, reqSource)) {
            return false;
        }
        VoyageRecord v = voyages.get(voyageId);
        if (v != null) {
            v.reservedFe = Math.max(0L, reqFe);
            v.reservedMana = Math.max(0L, reqMana);
            v.reservedSource = Math.max(0L, reqSource);
        }
        setDirty();
        return true;
    }

    public synchronized boolean commitVoyageEnergyHold(BlockPos controllerPos, String voyageId) {
        StationRecord st = stationsByPos.get(controllerPos.asLong());
        if (st == null) return false;
        VoyageRecord v = voyages.get(voyageId);
        if (v != null && v.energySettled) return false;
        boolean committed = st.commitVoyageEnergyHold(voyageId);
        if (!committed && v != null && (v.reservedFe > 0L || v.reservedMana > 0L || v.reservedSource > 0L)) {
            st.accountFe = Math.max(0L, st.accountFe - v.reservedFe);
            st.accountMana = Math.max(0L, st.accountMana - v.reservedMana);
            st.accountSource = Math.max(0L, st.accountSource - v.reservedSource);
            committed = true;
        }
        if (committed) {
            if (v != null) {
                v.energySettled = true;
            }
            setDirty();
        }
        return committed;
    }

    public synchronized boolean releaseVoyageEnergyHold(BlockPos controllerPos, String voyageId) {
        StationRecord st = stationsByPos.get(controllerPos.asLong());
        if (st == null) return false;
        boolean released = st.releaseVoyageEnergyHold(voyageId);
        VoyageRecord v = voyages.get(voyageId);
        if (v != null && !v.energySettled && (v.reservedFe > 0L || v.reservedMana > 0L || v.reservedSource > 0L)) {
            v.reservedFe = 0L;
            v.reservedMana = 0L;
            v.reservedSource = 0L;
            released = true;
        }
        if (released) setDirty();
        return released;
    }

    public synchronized boolean commitReservedEnergy(BlockPos controllerPos) {
        StationRecord st = stationsByPos.get(controllerPos.asLong());
        if (st == null || !st.hasReservedEnergy()) return false;
        st.commitReservedEnergy();
        setDirty();
        return true;
    }

    public synchronized boolean releaseReservedEnergy(BlockPos controllerPos) {
        StationRecord st = stationsByPos.get(controllerPos.asLong());
        if (st == null || !st.hasReservedEnergy()) return false;
        st.releaseReservedEnergy();
        setDirty();
        return true;
    }

    // Exclusivity helpers across all active stations
    public synchronized Set<Long> getClaimedHatchesExcluding(BlockPos selfControllerPos) {
        long selfKey = selfControllerPos.asLong();
        Set<Long> out = new LinkedHashSet<>();
        for (StationRecord st : stationsByPos.values()) {
            if (!st.destroyed && st.controllerPos.asLong() != selfKey) {
                out.addAll(st.claimedHatchPositions);
            }
        }
        return out;
    }

    public synchronized Set<Long> getClaimedPadsExcluding(BlockPos selfControllerPos) {
        long selfKey = selfControllerPos.asLong();
        Set<Long> out = new LinkedHashSet<>();
        for (StationRecord st : stationsByPos.values()) {
            if (!st.destroyed && st.controllerPos.asLong() != selfKey) {
                out.addAll(st.claimedPadPositions);
            }
        }
        return out;
    }

    public synchronized AscensionGeometry.ExclusivityResult claimStationComponents(
        BlockPos controllerPos,
        Collection<BlockPos> hatches,
        Collection<BlockPos> pads
    ) {
        AscensionGeometry.ExclusivityResult check = AscensionGeometry.checkExclusivity(
            getClaimedHatchesExcluding(controllerPos),
            getClaimedPadsExcluding(controllerPos),
            hatches,
            pads
        );
        if (!check.allowed()) return check;
        StationRecord st = getOrCreateStation(controllerPos, null);
        st.claimedHatchPositions.clear();
        if (hatches != null) {
            for (BlockPos p : hatches) st.claimedHatchPositions.add(p.asLong());
        }
        st.claimedPadPositions.clear();
        if (pads != null) {
            for (BlockPos p : pads) st.claimedPadPositions.add(p.asLong());
        }
        setDirty();
        return check;
    }

    // -------------------------------------------------------------------------
    // Surface Visit, NASA T1 Certification & Blood Altar Tier 4 Ledgers
    // -------------------------------------------------------------------------
    /**
     * Records a verified surface landing. Strictly rejects orbit dimensions and unknown dimensions.
     */
    public synchronized boolean recordSurfaceVisit(UUID playerUuid, @Nullable UUID teamUuid, String dimId) {
        if (playerUuid == null || AscensionConstants.findRouteByDimension(dimId) == null) {
            return false;
        }
        boolean changed = playerSurfaceVisits.computeIfAbsent(playerUuid, k -> new LinkedHashSet<>()).add(dimId);
        if (teamUuid != null) {
            changed |= teamSurfaceVisits.computeIfAbsent(teamUuid, k -> new LinkedHashSet<>()).add(dimId);
        }
        if (changed) setDirty();
        return changed;
    }

    /**
     * Checks whether the player personally OR their CURRENT team has a verified surface visit.
     * Switching to a new team never carries over an old team's visits.
     */
    public synchronized boolean hasSurfaceVisit(@Nullable UUID playerUuid, @Nullable UUID teamUuid, @Nullable String dimId) {
        if (dimId == null) return false;
        if (playerUuid != null) {
            Set<String> pv = playerSurfaceVisits.get(playerUuid);
            if (pv != null && pv.contains(dimId)) return true;
        }
        if (teamUuid != null) {
            Set<String> tv = teamSurfaceVisits.get(teamUuid);
            if (tv != null && tv.contains(dimId)) return true;
        }
        return false;
    }

    public synchronized Set<String> getEffectiveSurfaceVisits(@Nullable UUID playerUuid, @Nullable UUID teamUuid) {
        Set<String> out = new LinkedHashSet<>();
        if (playerUuid != null) {
            Set<String> pv = playerSurfaceVisits.get(playerUuid);
            if (pv != null) out.addAll(pv);
        }
        if (teamUuid != null) {
            Set<String> tv = teamSurfaceVisits.get(teamUuid);
            if (tv != null) out.addAll(tv);
        }
        return Collections.unmodifiableSet(out);
    }

    public synchronized boolean recordNasaT1Craft(UUID playerUuid, @Nullable UUID teamUuid) {
        if (playerUuid == null) return false;
        boolean changed = playerNasaT1Certs.add(playerUuid);
        if (teamUuid != null) {
            changed |= teamNasaT1Certs.add(teamUuid);
        }
        if (changed) setDirty();
        return changed;
    }

    public synchronized boolean hasNasaT1Certification(@Nullable UUID playerUuid, @Nullable UUID teamUuid) {
        if (playerUuid != null && playerNasaT1Certs.contains(playerUuid)) return true;
        return teamUuid != null && teamNasaT1Certs.contains(teamUuid);
    }

    public synchronized boolean recordFirstIgnitionAssembly(UUID playerUuid, @Nullable UUID teamUuid) {
        if (playerUuid == null) return false;
        boolean changed = playerFirstIgnitionAssemblies.add(playerUuid);
        if (teamUuid != null) {
            changed |= teamFirstIgnitionAssemblies.add(teamUuid);
        }
        if (changed) setDirty();
        return changed;
    }

    public synchronized boolean hasFirstIgnitionAssembly(@Nullable UUID playerUuid, @Nullable UUID teamUuid) {
        if (playerUuid != null && playerFirstIgnitionAssemblies.contains(playerUuid)) return true;
        return teamUuid != null && teamFirstIgnitionAssemblies.contains(teamUuid);
    }

    /**
     * Records an individual 7F0B000000000010 part completion ("rocket", "fuel", or "eye")
     * for the player and their current team without completing unrelated subtasks.
     */
    public synchronized boolean recordFirstIgnitionPart(UUID playerUuid, @Nullable UUID teamUuid, @Nullable String partKey) {
        if (playerUuid == null || partKey == null || partKey.isBlank()) return false;
        String norm = partKey.trim().toLowerCase(java.util.Locale.ROOT);
        boolean changed = playerFirstIgnitionParts.computeIfAbsent(playerUuid, k -> new LinkedHashSet<>()).add(norm);
        if (teamUuid != null) {
            changed |= teamFirstIgnitionParts.computeIfAbsent(teamUuid, k -> new LinkedHashSet<>()).add(norm);
        }
        if (changed) setDirty();
        return changed;
    }

    public synchronized boolean hasFirstIgnitionPart(@Nullable UUID playerUuid, @Nullable UUID teamUuid, @Nullable String partKey) {
        if (partKey == null || partKey.isBlank()) return false;
        String norm = partKey.trim().toLowerCase(java.util.Locale.ROOT);
        if (playerUuid != null) {
            Set<String> pp = playerFirstIgnitionParts.get(playerUuid);
            if (pp != null && pp.contains(norm)) return true;
        }
        if (teamUuid != null) {
            Set<String> tp = teamFirstIgnitionParts.get(teamUuid);
            if (tp != null && tp.contains(norm)) return true;
        }
        return false;
    }

    public synchronized Set<String> getEffectiveFirstIgnitionParts(@Nullable UUID playerUuid, @Nullable UUID teamUuid) {
        Set<String> out = new LinkedHashSet<>();
        if (playerUuid != null) {
            Set<String> pp = playerFirstIgnitionParts.get(playerUuid);
            if (pp != null) out.addAll(pp);
        }
        if (teamUuid != null) {
            Set<String> tp = teamFirstIgnitionParts.get(teamUuid);
            if (tp != null) out.addAll(tp);
        }
        return Collections.unmodifiableSet(out);
    }

    public static String nasaWorkbenchDimPosKey(@Nullable String dimId, long posLong) {
        String d = (dimId == null || dimId.isBlank()) ? AscensionConstants.OVERWORLD_DIMENSION : dimId.trim();
        return d + "@" + posLong;
    }

    public synchronized boolean registerNasaWorkbenchOwner(
        @Nullable String dimId,
        long posLong,
        @Nullable UUID ownerOrTeamUuid
    ) {
        if (ownerOrTeamUuid == null) return false;
        String key = nasaWorkbenchDimPosKey(dimId, posLong);
        UUID prev = nasaWorkbenchOwnerByDimPos.put(key, ownerOrTeamUuid);
        if (!ownerOrTeamUuid.equals(prev)) {
            setDirty();
            return true;
        }
        return false;
    }

    /**
     * Registers a NASA Workbench owner ONLY if no owner is currently registered for (dimId, posLong).
     * Prevents casual right-clicks by other players from hijacking an already-owned workbench.
     */
    public synchronized boolean registerNasaWorkbenchOwnerIfAbsent(
        @Nullable String dimId,
        long posLong,
        @Nullable UUID ownerOrTeamUuid
    ) {
        if (ownerOrTeamUuid == null) return false;
        String key = nasaWorkbenchDimPosKey(dimId, posLong);
        if (nasaWorkbenchOwnerByDimPos.containsKey(key)) {
            return false;
        }
        nasaWorkbenchOwnerByDimPos.put(key, ownerOrTeamUuid);
        setDirty();
        return true;
    }

    @Nullable
    public synchronized UUID getNasaWorkbenchOwner(@Nullable String dimId, long posLong) {
        return nasaWorkbenchOwnerByDimPos.get(nasaWorkbenchDimPosKey(dimId, posLong));
    }

    public synchronized boolean removeNasaWorkbenchOwner(@Nullable String dimId, long posLong) {
        UUID removed = nasaWorkbenchOwnerByDimPos.remove(nasaWorkbenchDimPosKey(dimId, posLong));
        if (removed != null) {
            setDirty();
            return true;
        }
        return false;
    }

    public synchronized boolean registerNasaWorkbenchOwner(long posLong, @Nullable UUID ownerOrTeamUuid) {
        return registerNasaWorkbenchOwner(AscensionConstants.OVERWORLD_DIMENSION, posLong, ownerOrTeamUuid);
    }

    public synchronized boolean registerNasaWorkbenchOwner(@Nullable BlockPos pos, @Nullable UUID ownerOrTeamUuid) {
        return pos != null && registerNasaWorkbenchOwner(AscensionConstants.OVERWORLD_DIMENSION, pos.asLong(), ownerOrTeamUuid);
    }

    @Nullable
    public synchronized UUID getNasaWorkbenchOwner(long posLong) {
        return getNasaWorkbenchOwner(AscensionConstants.OVERWORLD_DIMENSION, posLong);
    }

    @Nullable
    public synchronized UUID getNasaWorkbenchOwner(@Nullable BlockPos pos) {
        return pos == null ? null : getNasaWorkbenchOwner(AscensionConstants.OVERWORLD_DIMENSION, pos.asLong());
    }

    public synchronized boolean removeNasaWorkbenchOwner(long posLong) {
        return removeNasaWorkbenchOwner(AscensionConstants.OVERWORLD_DIMENSION, posLong);
    }

    public synchronized boolean removeNasaWorkbenchOwner(@Nullable BlockPos pos) {
        return pos != null && removeNasaWorkbenchOwner(AscensionConstants.OVERWORLD_DIMENSION, pos.asLong());
    }

    public synchronized boolean recordBloodAltarTier4(UUID teamUuid) {
        if (teamUuid == null) return false;
        boolean added = teamBloodAltarTier4.add(teamUuid);
        if (added) setDirty();
        return added;
    }

    public synchronized boolean hasBloodAltarTier4(@Nullable UUID teamUuid) {
        return teamUuid != null && teamBloodAltarTier4.contains(teamUuid);
    }

    // -------------------------------------------------------------------------
    // ReturnRight (1 per player, normal vs /cmnh return mutex, cleared on death)
    // -------------------------------------------------------------------------
    public synchronized void grantReturnRight(ReturnRight right) {
        Objects.requireNonNull(right, "right");
        activeReturnRights.put(right.playerUuid, right);
        setDirty();
    }

    @Nullable
    public synchronized ReturnRight getReturnRight(@Nullable UUID playerUuid) {
        return playerUuid == null ? null : activeReturnRights.get(playerUuid);
    }

    public synchronized boolean acquireReturnLock(UUID playerUuid, boolean emergencyMode) {
        ReturnRight r = activeReturnRights.get(playerUuid);
        if (r == null || r.lockedInProgress) return false;
        r.lockedInProgress = true;
        r.emergencyMode = emergencyMode;
        setDirty();
        return true;
    }

    public synchronized void releaseReturnLock(UUID playerUuid) {
        ReturnRight r = activeReturnRights.get(playerUuid);
        if (r != null && r.lockedInProgress) {
            r.lockedInProgress = false;
            setDirty();
        }
    }

    @Nullable
    public synchronized ReturnRight consumeReturnRight(UUID playerUuid) {
        ReturnRight removed = activeReturnRights.remove(playerUuid);
        if (removed != null) setDirty();
        return removed;
    }

    /** Death immediately revokes active return right without touching stranded cargo records. */
    public synchronized boolean revokeReturnRightOnDeath(UUID playerUuid) {
        ReturnRight removed = activeReturnRights.remove(playerUuid);
        if (removed != null) {
            setDirty();
            return true;
        }
        return false;
    }

    // -------------------------------------------------------------------------
    // Departure WreckageClaim (atomic single handover) & Voyage Claim Deduplication
    // -------------------------------------------------------------------------
    /**
     * Returns true if a {@link StrandedCargoRecord} or {@link WreckageClaim} has already been
     * generated (active or previously settled) for {@code voyageId}, preventing replay/duplication.
     */
    public synchronized boolean hasClaimForVoyage(@Nullable String voyageId) {
        if (voyageId == null || voyageId.isEmpty()) return false;
        return strandedCargos.containsKey(voyageId)
            || wreckageClaims.containsKey(voyageId)
            || settledClaimVoyageIds.contains(voyageId);
    }

    /**
     * In-place partial claim update directly on a live {@link VoyageRecord} before full handover.
     * Marks {@code cargoHandedOver = true} once both rocket and all sealed items are claimed.
     */
    public synchronized boolean updateVoyageRemainingCargo(
        UUID playerUuid,
        String voyageId,
        boolean rocketClaimed,
        @Nullable ListTag remainingItems
    ) {
        VoyageRecord v = voyages.get(voyageId);
        if (v == null || v.cargoHandedOver || v.frozenForAudit || !v.riderUuid.equals(playerUuid)) {
            return false;
        }
        v.rocketClaimed = rocketClaimed;
        ListTag itemsCopy = remainingItems != null ? remainingItems.copy() : new ListTag();
        v.sealedInventoryTag.put("Items", itemsCopy);
        v.sealedInventoryTag.remove("Slots");
        if (v.rocketClaimed && itemsCopy.isEmpty()) {
            v.cargoHandedOver = true;
        }
        setDirty();
        return true;
    }

    public synchronized boolean recordWreckageClaim(WreckageClaim claim) {
        if (claim == null || claim.voyageId.isEmpty() || hasClaimForVoyage(claim.voyageId)) return false;
        wreckageClaims.put(claim.voyageId, claim);
        settledClaimVoyageIds.add(claim.voyageId);
        setDirty();
        return true;
    }

    public synchronized List<WreckageClaim> getUnclaimedWreckageForPlayer(UUID playerUuid) {
        List<WreckageClaim> out = new ArrayList<>();
        for (WreckageClaim w : wreckageClaims.values()) {
            if (!w.claimed && w.playerUuid.equals(playerUuid)) out.add(w);
        }
        return List.copyOf(out);
    }

    @Nullable
    public synchronized WreckageClaim getWreckageClaim(@Nullable String voyageId) {
        return voyageId == null ? null : wreckageClaims.get(voyageId);
    }

    @Nullable
    public synchronized WreckageClaim claimWreckageOnce(UUID playerUuid, String voyageId) {
        WreckageClaim w = wreckageClaims.get(voyageId);
        if (w == null || w.claimed || !w.playerUuid.equals(playerUuid)) return null;
        w.rocketClaimed = true;
        w.claimed = true;
        setDirty();
        return w;
    }

    /**
     * In-place partial claim update for {@link WreckageClaim}.
     * Only marks claimed and removes the record when the rocket is claimed and no items remain.
     */
    public synchronized boolean updateWreckageClaimRemaining(
        UUID playerUuid,
        String voyageId,
        boolean rocketClaimed,
        @Nullable ListTag remainingItems
    ) {
        WreckageClaim w = wreckageClaims.get(voyageId);
        if (w == null || w.claimed || !w.playerUuid.equals(playerUuid)) return false;
        w.rocketClaimed = rocketClaimed;
        ListTag itemsCopy = remainingItems != null ? remainingItems.copy() : new ListTag();
        w.tenSlotInventoryTag.put("Items", itemsCopy);
        w.tenSlotInventoryTag.remove("Slots");
        if (w.rocketClaimed && itemsCopy.isEmpty()) {
            w.claimed = true;
            wreckageClaims.remove(voyageId);
        }
        setDirty();
        return true;
    }

    // -------------------------------------------------------------------------
    // PendingEyeClaim (broken station refund, atomic single handover)
    // -------------------------------------------------------------------------
    public synchronized List<PendingEyeClaim> getUnclaimedPendingEyes(UUID playerUuid) {
        List<PendingEyeClaim> out = new ArrayList<>();
        for (PendingEyeClaim c : pendingEyeClaims.values()) {
            if (!c.claimed && c.playerUuid.equals(playerUuid)) out.add(c);
        }
        return List.copyOf(out);
    }

    @Nullable
    public synchronized PendingEyeClaim claimPendingEyeOnce(UUID playerUuid, String voyageId) {
        PendingEyeClaim c = pendingEyeClaims.get(voyageId);
        if (c == null || c.claimed || !c.playerUuid.equals(playerUuid)) return null;
        c.claimed = true;
        setDirty();
        return c;
    }

    // -------------------------------------------------------------------------
    // III-B StrandedCargoRecord (emergency return field-left cargo; physical proximity required)
    // -------------------------------------------------------------------------
    public synchronized boolean parkStrandedCargo(StrandedCargoRecord record) {
        if (record == null || record.voyageId.isEmpty() || hasClaimForVoyage(record.voyageId)) return false;
        strandedCargos.put(record.voyageId, record);
        settledClaimVoyageIds.add(record.voyageId);
        setDirty();
        return true;
    }

    public synchronized List<StrandedCargoRecord> getUnclaimedStrandedCargos(UUID playerUuid) {
        List<StrandedCargoRecord> out = new ArrayList<>();
        for (StrandedCargoRecord s : strandedCargos.values()) {
            if (!s.claimed && s.playerUuid.equals(playerUuid)) out.add(s);
        }
        return List.copyOf(out);
    }

    @Nullable
    public synchronized StrandedCargoRecord getStrandedCargo(@Nullable String voyageId) {
        return voyageId == null ? null : strandedCargos.get(voyageId);
    }

    /**
     * Proximity-verified read-only lookup for batched/partial claiming of {@link StrandedCargoRecord}.
     * Strictly forbids remote claiming across dimensions or beyond {@code maxDistanceBlocks}.
     */
    @Nullable
    public synchronized StrandedCargoRecord peekStrandedCargoIfNearby(
        UUID playerUuid,
        String voyageId,
        String playerDimension,
        BlockPos playerPos,
        double maxDistanceBlocks
    ) {
        StrandedCargoRecord s = strandedCargos.get(voyageId);
        if (s == null || s.claimed || !s.playerUuid.equals(playerUuid)) return null;
        if (!s.dimension.equals(playerDimension)) return null;
        double maxDistSq = maxDistanceBlocks * maxDistanceBlocks;
        if (s.blockPos.distSqr(playerPos) > maxDistSq) return null;
        return s;
    }

    /**
     * In-place partial claim update for {@link StrandedCargoRecord}.
     * Only marks claimed and removes the record when {@code rocketClaimed} is true and no items remain.
     */
    public synchronized boolean updateStrandedCargoRemaining(
        UUID playerUuid,
        String voyageId,
        boolean rocketClaimed,
        @Nullable ListTag remainingItems
    ) {
        StrandedCargoRecord s = strandedCargos.get(voyageId);
        if (s == null || s.claimed || !s.playerUuid.equals(playerUuid)) return false;
        s.rocketClaimed = rocketClaimed;
        ListTag itemsCopy = remainingItems != null ? remainingItems.copy() : new ListTag();
        s.cargoInventoryTag.put("Items", itemsCopy);
        s.cargoInventoryTag.remove("Slots");
        if (s.rocketClaimed && itemsCopy.isEmpty()) {
            s.claimed = true;
            strandedCargos.remove(voyageId);
        }
        setDirty();
        return true;
    }

    /**
     * Atomically claims III-B stranded cargo ONLY when the owner is physically in the same
     * dimension and within {@code maxDistanceBlocks} of the original landing site.
     * Strictly forbids remote claiming.
     */
    @Nullable
    public synchronized StrandedCargoRecord claimStrandedCargoIfNearby(
        UUID playerUuid,
        String voyageId,
        String playerDimension,
        BlockPos playerPos,
        double maxDistanceBlocks
    ) {
        StrandedCargoRecord s = strandedCargos.get(voyageId);
        if (s == null || s.claimed || !s.playerUuid.equals(playerUuid)) return null;
        if (!s.dimension.equals(playerDimension)) return null;
        double maxDistSq = maxDistanceBlocks * maxDistanceBlocks;
        if (s.blockPos.distSqr(playerPos) > maxDistSq) return null;
        s.rocketClaimed = true;
        s.claimed = true;
        setDirty();
        return s;
    }

    // -------------------------------------------------------------------------
    // UnderTierConfirm (5-second window; requires key release after initial prompt)
    // -------------------------------------------------------------------------
    public synchronized UnderTierConfirm registerUnderTierPrompt(
        UUID playerUuid,
        UUID rocketUuid,
        String targetDimension,
        long currentTick
    ) {
        UnderTierConfirm confirm = new UnderTierConfirm(
            playerUuid,
            rocketUuid,
            targetDimension,
            currentTick,
            currentTick + AscensionConstants.UNDER_TIER_CONFIRM_TICKS,
            false
        );
        underTierConfirms.put(playerUuid, confirm);
        setDirty();
        return confirm;
    }

    /**
     * Strictly marks key-release for the exact player + rocket bound to the active prompt,
     * rejecting mismatched rockets or expired windows.
     */
    public synchronized boolean markUnderTierReleasedForRocket(
        @Nullable UUID playerUuid,
        @Nullable UUID rocketUuid,
        long nowTick
    ) {
        if (playerUuid == null || rocketUuid == null) return false;
        UnderTierConfirm c = underTierConfirms.get(playerUuid);
        if (c == null
            || !c.playerUuid.equals(playerUuid)
            || !c.rocketUuid.equals(rocketUuid)
            || nowTick < c.promptTick
            || nowTick > c.expireTick) {
            return false;
        }
        if (!c.releasedAfterPrompt) {
            c.releasedAfterPrompt = true;
            setDirty();
        }
        return true;
    }

    public synchronized boolean markUnderTierKeyReleased(UUID playerUuid, UUID rocketUuid, long currentTick) {
        return markUnderTierReleasedForRocket(playerUuid, rocketUuid, currentTick);
    }

    /**
     * Consumes and validates a second-press confirmation for an under-tier rocket launch.
     * Strictly rejects if expired (> 100 ticks / 5s), rocket/target mismatch, or key was never
     * released after the initial prompt.
     */
    public synchronized boolean tryConsumeUnderTierConfirm(
        UUID playerUuid,
        UUID rocketUuid,
        String targetDimension,
        long currentTick
    ) {
        UnderTierConfirm c = underTierConfirms.get(playerUuid);
        if (c == null) return false;
        if (currentTick > c.expireTick) {
            underTierConfirms.remove(playerUuid);
            setDirty();
            return false;
        }
        if (!c.rocketUuid.equals(rocketUuid) || !c.targetDimension.equals(targetDimension)) {
            return false;
        }
        if (!c.releasedAfterPrompt) {
            return false;
        }
        underTierConfirms.remove(playerUuid);
        setDirty();
        return true;
    }

    @Nullable
    public synchronized UnderTierConfirm getUnderTierConfirm(@Nullable UUID playerUuid) {
        return playerUuid == null ? null : underTierConfirms.get(playerUuid);
    }

    // -------------------------------------------------------------------------
    // Internal Helpers
    // -------------------------------------------------------------------------
    private static String normalizeFuelFluidId(@Nullable String fluidId) {
        return (fluidId == null || fluidId.isBlank()) ? DEFAULT_FUEL_FLUID_ID : fluidId.trim();
    }

    private static long addSaturated(long a, long b) {
        if (b > 0L && a > Long.MAX_VALUE - b) return Long.MAX_VALUE;
        return a + b;
    }

    @Nullable
    private static String emptyToNull(@Nullable String s) {
        return (s == null || s.isEmpty()) ? null : s;
    }

    private static Direction parseDirection(@Nullable String name) {
        if (name == null) return Direction.SOUTH;
        Direction d = Direction.byName(name);
        return AscensionGeometry.normalizeHorizontal(d);
    }

    private static <E extends Enum<E>> E parseEnum(Class<E> cls, @Nullable String name, E fallback) {
        if (name == null || name.isEmpty()) return fallback;
        try {
            return Enum.valueOf(cls, name);
        } catch (IllegalArgumentException ignored) {
            return fallback;
        }
    }

    private static ListTag writeLongSet(Set<Long> longs) {
        ListTag list = new ListTag();
        for (Long v : longs) list.add(LongTag.valueOf(v));
        return list;
    }

    private static void readLongSet(ListTag list, Set<Long> target) {
        for (int i = 0; i < list.size(); i++) {
            if (list.get(i) instanceof LongTag lt) {
                target.add(lt.getAsLong());
            }
        }
    }

    private static ListTag writeUuidSet(Set<UUID> uuids) {
        ListTag list = new ListTag();
        for (UUID u : uuids) list.add(StringTag.valueOf(u.toString()));
        return list;
    }

    private static void readUuidSet(ListTag list, Set<UUID> target) {
        for (int i = 0; i < list.size(); i++) {
            try {
                target.add(UUID.fromString(list.getString(i)));
            } catch (IllegalArgumentException ignored) {
                // skip corrupted uuid
            }
        }
    }

    private static ListTag writeUuidStringSetMap(Map<UUID, Set<String>> map) {
        ListTag list = new ListTag();
        for (Map.Entry<UUID, Set<String>> entry : map.entrySet()) {
            CompoundTag c = new CompoundTag();
            c.putUUID("Id", entry.getKey());
            ListTag vals = new ListTag();
            for (String s : entry.getValue()) vals.add(StringTag.valueOf(s));
            c.put("Values", vals);
            list.add(c);
        }
        return list;
    }

    private static void readUuidStringSetMap(ListTag list, Map<UUID, Set<String>> target) {
        for (int i = 0; i < list.size(); i++) {
            CompoundTag c = list.getCompound(i);
            if (!c.hasUUID("Id")) continue;
            UUID id = c.getUUID("Id");
            ListTag vals = c.getList("Values", Tag.TAG_STRING);
            Set<String> set = target.computeIfAbsent(id, k -> new LinkedHashSet<>());
            for (int j = 0; j < vals.size(); j++) {
                String v = vals.getString(j);
                if (!v.isEmpty()) set.add(v);
            }
        }
    }

    private static boolean hasSerializedItems(@Nullable CompoundTag tag) {
        if (tag == null || tag.isEmpty()) return false;
        if (tag.contains("Items", Tag.TAG_LIST) && !tag.getList("Items", Tag.TAG_COMPOUND).isEmpty()) return true;
        return tag.contains("Slots", Tag.TAG_LIST) && !tag.getList("Slots", Tag.TAG_COMPOUND).isEmpty();
    }

    private static ListTag writeStringSet(Set<String> values) {
        ListTag list = new ListTag();
        for (String v : values) {
            if (v != null && !v.isEmpty()) list.add(StringTag.valueOf(v));
        }
        return list;
    }

    private static void readStringSet(ListTag list, Set<String> target) {
        for (int i = 0; i < list.size(); i++) {
            String v = list.getString(i);
            if (!v.isEmpty()) target.add(v);
        }
    }

    private static ListTag writeStringUuidMap(Map<String, UUID> map) {
        ListTag list = new ListTag();
        for (Map.Entry<String, UUID> entry : map.entrySet()) {
            CompoundTag c = new CompoundTag();
            c.putString("Key", entry.getKey());
            c.putUUID("Owner", entry.getValue());
            list.add(c);
        }
        return list;
    }

    private static void readStringUuidMap(ListTag list, Map<String, UUID> target) {
        for (int i = 0; i < list.size(); i++) {
            CompoundTag c = list.getCompound(i);
            String key = c.getString("Key");
            if (!key.isEmpty() && c.hasUUID("Owner")) {
                target.put(key, c.getUUID("Owner"));
            }
        }
    }

    private static void readLegacyLongUuidMapToOverworld(ListTag list, Map<String, UUID> target) {
        for (int i = 0; i < list.size(); i++) {
            CompoundTag c = list.getCompound(i);
            if (c.contains("Pos", Tag.TAG_LONG) && c.hasUUID("Owner")) {
                target.putIfAbsent(
                    nasaWorkbenchDimPosKey(AscensionConstants.OVERWORLD_DIMENSION, c.getLong("Pos")),
                    c.getUUID("Owner")
                );
            }
        }
    }
}
