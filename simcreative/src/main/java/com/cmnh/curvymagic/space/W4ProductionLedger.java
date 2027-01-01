package com.cmnh.curvymagic.space;

import com.cmnh.curvymagic.CurvyMagicMod;
import dev.simcreative.QuestProgress;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import javax.annotation.Nullable;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.saveddata.SavedData;
import net.neoforged.fml.ModList;
import net.neoforged.neoforge.common.util.FakePlayer;

/**
 * World-level save-bound production ownership ledger for W4 Astral Mana Tower ({@code cmnh:astral_mana_tower})
 * and direct {@code 05.20} ({@code type: "custom"}) FTB Quests {@code TeamData} synchronizer.
 *
 * <p>Guarantees (0.16.1 P0 + P1-1):</p>
 * <ul>
 *   <li>Every W4 batch freezes {@code (initiatorUuid, ownerKey, initiatorTeamName)} at start time.</li>
 *   <li>When {@code ftbteams} is installed, lookup errors/nulls strictly FAIL CLOSED ({@code null}) —
 *       NEVER impersonating {@code solo:<playerUuid>}.</li>
 *   <li>{@code 05.20} is driven strictly by {@link W4ProductionLedgerData#hasOwnerRecord(String)} into the
 *       owning team's FTB Quests {@code TeamData} ({@code type: "custom"}), completely eliminating personal
 *       advancement carry-over across team switches.</li>
 *   <li>Switching to an unrecorded Team B leaves Team A completed, keeps Team B at {@code 0}, and revokes
 *       the decorative {@code simcreative:quest/w4_team_production} advancement; joining an already-completed
 *       Team A immediately syncs completion on {@code TeamEvent.PLAYER_CHANGED} and login.</li>
 *   <li>Spectators and FakePlayers are strictly denied authorization, completion grant, and sync.</li>
 * </ul>
 */
public final class W4ProductionLedger {
    /** Exact FTB Quests parent quest ID of 05.20 ("四相归星") in 05_grad_infinity.snbt. */
    public static final long QUEST_ID_05_20 = 0x7105000000000200L;
    /** Exact FTB Quests task ID of 05.20 ("四相归星") in 05_grad_infinity.snbt. */
    public static final long TASK_ID_05_20 = 0x7105000000000201L;

    private record DeferredTeamKey(@Nullable Object serverScope, UUID ftbTeamUuid) {}

    private static final Object UNSCOPED_DEFERRED_SENTINEL = new Object();
    private static final Set<DeferredTeamKey> DEFERRED_TEAM_SYNC_QUEUE = ConcurrentHashMap.newKeySet();

    private W4ProductionLedger() {}

    /** Enqueues a team UUID for next-tick reconciliation AFTER FTB Quests {@code copyData/mergeData}. */
    public static void enqueueDeferredTeamSync(@Nullable Object serverScope, @Nullable UUID ftbTeamUuid) {
        if (ftbTeamUuid == null) return;
        DEFERRED_TEAM_SYNC_QUEUE.add(new DeferredTeamKey(
            serverScope != null ? serverScope : UNSCOPED_DEFERRED_SENTINEL,
            ftbTeamUuid
        ));
    }

    public static int getDeferredTeamSyncCountForScope(@Nullable Object serverScope) {
        Object key = serverScope != null ? serverScope : UNSCOPED_DEFERRED_SENTINEL;
        int count = 0;
        for (DeferredTeamKey k : DEFERRED_TEAM_SYNC_QUEUE) {
            if (Objects.equals(k.serverScope(), key)) count++;
        }
        return count;
    }

    public static void clearDeferredTeamSyncForServer(@Nullable Object serverScope) {
        Object key = serverScope != null ? serverScope : UNSCOPED_DEFERRED_SENTINEL;
        DEFERRED_TEAM_SYNC_QUEUE.removeIf(k -> Objects.equals(k.serverScope(), key));
    }

    /**
     * Drains all deferred team sync entries for {@code serverScope}, strictly reconciling each queued team
     * against {@code ledger.hasTeamUuidRecord(teamUuid)} (clears unrecorded teams even after FTB Quests
     * {@code copyData/mergeData} or offline team switches; preserves/restores recorded teams).
     */
    public static int drainDeferredTeamSync(
        @Nullable Object serverScope,
        @Nullable W4ProductionLedgerData ledger,
        @Nullable QuestSyncSink questSink
    ) {
        if (DEFERRED_TEAM_SYNC_QUEUE.isEmpty() || ledger == null) return 0;
        Object scopeKey = serverScope != null ? serverScope : UNSCOPED_DEFERRED_SENTINEL;
        QuestSyncSink sink = questSink != null ? questSink : LIVE_QUEST_SYNC_SINK;
        int processed = 0;
        for (DeferredTeamKey entry : new ArrayList<>(DEFERRED_TEAM_SYNC_QUEUE)) {
            if (!Objects.equals(entry.serverScope(), scopeKey)) continue;
            if (!DEFERRED_TEAM_SYNC_QUEUE.remove(entry)) continue;
            UUID teamUuid = entry.ftbTeamUuid();
            boolean hasRecord = ledger.hasTeamUuidRecord(teamUuid);
            if (sink != null) {
                try {
                    sink.setW4TaskCompleted(teamUuid, hasRecord);
                } catch (Throwable t) {
                    CurvyMagicMod.LOGGER.error("[W4Ledger] Deferred team sync failed for team {}", teamUuid, t);
                }
            }
            processed++;
        }
        return processed;
    }

    /** Live server next-tick hook: reconciles all queued teams AFTER FTB Quests copyData/mergeData completes. */
    public static void drainDeferredTeamSyncForServer(@Nullable MinecraftServer server) {
        if (server == null || DEFERRED_TEAM_SYNC_QUEUE.isEmpty()) return;
        ServerLevel overworld = server.overworld();
        if (overworld == null) return;
        try {
            W4ProductionLedgerData ledger = W4ProductionLedgerData.get(overworld);
            Set<UUID> drainedTeams = new LinkedHashSet<>();
            for (DeferredTeamKey entry : new ArrayList<>(DEFERRED_TEAM_SYNC_QUEUE)) {
                if (!Objects.equals(entry.serverScope(), server)) continue;
                if (!DEFERRED_TEAM_SYNC_QUEUE.remove(entry)) continue;
                UUID teamUuid = entry.ftbTeamUuid();
                boolean hasRecord = ledger.hasTeamUuidRecord(teamUuid);
                LIVE_QUEST_SYNC_SINK.setW4TaskCompleted(teamUuid, hasRecord);
                drainedTeams.add(teamUuid);
            }
            if (!drainedTeams.isEmpty()) {
                for (ServerPlayer sp : server.getPlayerList().getPlayers()) {
                    if (sp == null || sp.isSpectator() || sp instanceof FakePlayer) continue;
                    OwnerIdentity cur = resolveLiveOwnerStrict(sp);
                    if (cur != null && cur.ftbTeamUuid() != null && drainedTeams.contains(cur.ftbTeamUuid())) {
                        if (ledger.hasOwnerRecord(cur.ownerKey())) {
                            QuestProgress.w4TeamProductionCompleted(sp);
                        } else {
                            QuestProgress.revokeW4TeamProduction(sp);
                        }
                    }
                }
            }
        } catch (Throwable t) {
            CurvyMagicMod.LOGGER.error("[W4Ledger] Failed draining deferred team sync queue on server tick", t);
        }
    }

    public record OwnerIdentity(
        String ownerKey,
        String displayName,
        boolean partyTeam,
        @Nullable UUID ftbTeamUuid
    ) {
        public OwnerIdentity(String ownerKey, String displayName, boolean partyTeam) {
            this(ownerKey, displayName, partyTeam, parseUuidFromOwnerKey(ownerKey));
        }
    }

    public record ProductionRecord(
        String ownerKey,
        UUID initiatorUuid,
        String initiatorTeamName,
        String dimensionId,
        BlockPos pos,
        String batchId,
        long timestamp
    ) {
        public String dedupKey() {
            return ownerKey + "|" + batchId;
        }
    }

    @FunctionalInterface
    public interface TeamLookup {
        /** Returns {@code null} when FTB Teams is loaded but lookup fails (strict fail-closed). */
        @Nullable OwnerIdentity resolve(UUID playerUuid, String playerName, @Nullable ServerPlayer livePlayer);
    }

    @FunctionalInterface
    public interface QuestSyncSink {
        /** Applies 05.20 custom task completion state directly to {@code ftbTeamUuid}'s TeamData. */
        void setW4TaskCompleted(UUID ftbTeamUuid, boolean completed);
    }

    @Nullable
    public static UUID parseUuidFromOwnerKey(@Nullable String ownerKey) {
        if (ownerKey == null || ownerKey.isEmpty()) return null;
        int sep = ownerKey.indexOf(':');
        if (sep <= 0 || sep + 1 >= ownerKey.length()) return null;
        try {
            return UUID.fromString(ownerKey.substring(sep + 1));
        } catch (IllegalArgumentException ignored) {
            return null;
        }
    }

    public static OwnerIdentity soloOwner(UUID playerUuid, String playerName) {
        String safeName = (playerName != null && !playerName.isEmpty()) ? playerName : playerUuid.toString().substring(0, 8);
        return new OwnerIdentity("solo:" + playerUuid, safeName, false, playerUuid);
    }

    public static OwnerIdentity teamOwner(UUID teamUuid, String teamName) {
        String safeName = (teamName != null && !teamName.isEmpty()) ? teamName : teamUuid.toString().substring(0, 8);
        return new OwnerIdentity("team:" + teamUuid, safeName, true, teamUuid);
    }

    private static boolean isModLoadedSafe(String modId) {
        try {
            ModList list = ModList.get();
            return list != null && list.isLoaded(modId);
        } catch (Throwable ignored) {
            return false;
        }
    }

    /**
     * Resolves a live player's CURRENT ownership key strictly fail-closed:
     * <ul>
     *   <li>If {@code ftbteams} is loaded, delegates exclusively to {@link W4FtbBridge#resolveLiveFtbTeamStrict}:
     *       returns {@code null} on ANY error/empty team (NEVER falls back to {@code solo:<uuid>}).</li>
     *   <li>Only when {@code ftbteams} is NOT installed does it fall back to {@code solo:<uuid>}.</li>
     * </ul>
     */
    @Nullable
    public static OwnerIdentity resolveLiveOwnerStrict(@Nullable ServerPlayer player) {
        if (player == null) return null;
        if (isModLoadedSafe("ftbteams")) {
            return W4FtbBridge.resolveLiveFtbTeamStrict(player);
        }
        String pName = player.getGameProfile() != null
            ? player.getGameProfile().getName()
            : player.getName().getString();
        return soloOwner(player.getUUID(), pName);
    }

    /** Fail-closed helper testable offline: simulates {@code ftbTeamsLoaded=true} throwing/returning null -> returns null! */
    @Nullable
    public static OwnerIdentity resolveOwnerWithGuard(
        boolean ftbTeamsLoaded,
        UUID playerUuid,
        String playerName,
        @Nullable ServerPlayer livePlayer,
        @Nullable TeamLookup ftbLookup
    ) {
        if (playerUuid == null) return null;
        if (ftbTeamsLoaded) {
            if (ftbLookup == null) return null;
            try {
                OwnerIdentity resolved = ftbLookup.resolve(playerUuid, playerName, livePlayer);
                if (resolved == null || resolved.ownerKey() == null || resolved.ownerKey().isEmpty()) {
                    return null;
                }
                return resolved;
            } catch (Throwable t) {
                CurvyMagicMod.LOGGER.error("[W4Ledger] FTB Teams lookup threw; failing closed for {}", playerName, t);
                return null;
            }
        }
        return soloOwner(playerUuid, playerName);
    }

    public static final TeamLookup LIVE_TEAM_LOOKUP = (uuid, name, livePlayer) -> {
        if (livePlayer != null) return resolveLiveOwnerStrict(livePlayer);
        if (isModLoadedSafe("ftbteams")) return null;
        return soloOwner(uuid, name);
    };

    public static final QuestSyncSink LIVE_QUEST_SYNC_SINK = (ftbTeamUuid, completed) -> {
        if (isModLoadedSafe("ftbquests")) {
            W4FtbBridge.setFtbQuestsW4TaskCompleted(ftbTeamUuid, completed);
        }
    };

    /** Registers FTB Teams {@code TeamEvent.PLAYER_CHANGED} listener if {@code ftbteams} is installed. */
    public static void registerTeamChangeListener() {
        if (isModLoadedSafe("ftbteams")) {
            W4FtbBridge.registerTeamChangeListener();
        }
    }

    /** World-level SavedData strictly bound to a single save (zero process-global cross-save leakage). */
    public static final class W4ProductionLedgerData extends SavedData {
        private static final String DATA_NAME = "cmnh_w4_production_ledger";
        private final Map<String, ProductionRecord> recordsByDedupKey = new LinkedHashMap<>();
        private final Set<String> completedOwners = new LinkedHashSet<>();

        private W4ProductionLedgerData() {}

        public static W4ProductionLedgerData createForTest() {
            return new W4ProductionLedgerData();
        }

        public static W4ProductionLedgerData get(ServerLevel level) {
            return level.getServer().overworld().getDataStorage().computeIfAbsent(
                new Factory<>(W4ProductionLedgerData::new, W4ProductionLedgerData::load),
                DATA_NAME
            );
        }

        public static W4ProductionLedgerData load(CompoundTag tag, HolderLookup.Provider registries) {
            W4ProductionLedgerData data = new W4ProductionLedgerData();
            ListTag list = tag.getList("Records", Tag.TAG_COMPOUND);
            for (int i = 0; i < list.size(); i++) {
                CompoundTag c = list.getCompound(i);
                String ownerKey = c.getString("OwnerKey");
                String initStr = c.getString("InitiatorUuid");
                String teamName = c.getString("InitiatorTeamName");
                String dim = c.getString("Dimension");
                long posLong = c.getLong("Pos");
                String batchId = c.getString("BatchId");
                long ts = c.getLong("Timestamp");
                if (ownerKey.isEmpty() || initStr.isEmpty() || batchId.isEmpty()) continue;
                try {
                    UUID initUuid = UUID.fromString(initStr);
                    ProductionRecord rec = new ProductionRecord(
                        ownerKey, initUuid, teamName, dim, BlockPos.of(posLong), batchId, ts
                    );
                    data.recordsByDedupKey.put(rec.dedupKey(), rec);
                    data.completedOwners.add(ownerKey);
                } catch (IllegalArgumentException ignored) {
                    // skip corrupted uuid
                }
            }
            return data;
        }

        @Override
        public synchronized CompoundTag save(CompoundTag tag, HolderLookup.Provider registries) {
            ListTag list = new ListTag();
            for (ProductionRecord rec : recordsByDedupKey.values()) {
                CompoundTag c = new CompoundTag();
                c.putString("OwnerKey", rec.ownerKey());
                c.putString("InitiatorUuid", rec.initiatorUuid().toString());
                c.putString("InitiatorTeamName", rec.initiatorTeamName());
                c.putString("Dimension", rec.dimensionId());
                c.putLong("Pos", rec.pos().asLong());
                c.putString("BatchId", rec.batchId());
                c.putLong("Timestamp", rec.timestamp());
                list.add(c);
            }
            tag.put("Records", list);
            return tag;
        }

        /** Idempotently records a completed W4 batch by {@code (ownerKey, batchId)}. Returns true iff newly added. */
        public synchronized boolean recordOnce(ProductionRecord rec) {
            if (rec == null || rec.ownerKey().isEmpty() || rec.batchId().isEmpty()) return false;
            String dk = rec.dedupKey();
            if (recordsByDedupKey.containsKey(dk)) return false;
            recordsByDedupKey.put(dk, rec);
            completedOwners.add(rec.ownerKey());
            setDirty();
            return true;
        }

        public synchronized boolean hasBatchRecord(@Nullable String ownerKey, @Nullable String batchId) {
            if (ownerKey == null || ownerKey.isEmpty() || batchId == null || batchId.isEmpty()) return false;
            return recordsByDedupKey.containsKey(ownerKey + "|" + batchId);
        }

        public synchronized boolean hasOwnerRecord(@Nullable String ownerKey) {
            return ownerKey != null && !ownerKey.isEmpty() && completedOwners.contains(ownerKey);
        }

        /** Checks whether either {@code team:<uuid>} or {@code solo:<uuid>} holds a verified W4 completion record. */
        public synchronized boolean hasTeamUuidRecord(@Nullable UUID ftbTeamUuid) {
            if (ftbTeamUuid == null) return false;
            return completedOwners.contains("team:" + ftbTeamUuid)
                || completedOwners.contains("solo:" + ftbTeamUuid);
        }

        public synchronized List<ProductionRecord> getRecordsForOwner(@Nullable String ownerKey) {
            if (ownerKey == null || ownerKey.isEmpty()) return List.of();
            List<ProductionRecord> out = new ArrayList<>();
            for (ProductionRecord rec : recordsByDedupKey.values()) {
                if (ownerKey.equals(rec.ownerKey())) out.add(rec);
            }
            return List.copyOf(out);
        }

        public synchronized List<ProductionRecord> getAllRecords() {
            return List.copyOf(recordsByDedupKey.values());
        }

        public synchronized int size() {
            return recordsByDedupKey.size();
        }
    }

    /**
     * Records a completed W4 batch into the save-bound {@link W4ProductionLedgerData} and syncs FTB Quests
     * {@code 05.20} directly to the owning team's {@code TeamData}.
     *
     * @return {@code true} iff newly recorded (idempotent duplicate returns {@code false}; use
     *         {@link #recordCompletedBatchStrict} when checking whether the batch is durably confirmed in ledger).
     */
    public static boolean recordCompletedBatch(
        @Nullable ServerLevel liveLevel,
        @Nullable W4ProductionLedgerData explicitLedger,
        @Nullable String ownerKey,
        @Nullable UUID initiatorUuid,
        @Nullable String initiatorTeamName,
        String dimensionId,
        BlockPos pos,
        String batchId,
        long timestamp
    ) {
        return recordCompletedBatchInternal(
            liveLevel, explicitLedger, null, ownerKey, initiatorUuid, initiatorTeamName, dimensionId, pos, batchId, timestamp, false
        );
    }

    /**
     * Strict P1-1 recording API: returns {@code true} ONLY when the batch is durably present in
     * {@link W4ProductionLedgerData} (newly added OR already recorded with the same {@code (ownerKey, batchId)}).
     * Returns {@code false} if the ledger is unavailable or throws, so the caller retains the pending completion
     * inside {@code CmnhPendingLedgerCompletions} for automatic retry!
     */
    public static boolean recordCompletedBatchStrict(
        @Nullable ServerLevel liveLevel,
        @Nullable W4ProductionLedgerData explicitLedger,
        @Nullable QuestSyncSink explicitQuestSink,
        @Nullable String ownerKey,
        @Nullable UUID initiatorUuid,
        @Nullable String initiatorTeamName,
        String dimensionId,
        BlockPos pos,
        String batchId,
        long timestamp
    ) {
        return recordCompletedBatchInternal(
            liveLevel, explicitLedger, explicitQuestSink, ownerKey, initiatorUuid, initiatorTeamName, dimensionId, pos, batchId, timestamp, true
        );
    }

    private static boolean recordCompletedBatchInternal(
        @Nullable ServerLevel liveLevel,
        @Nullable W4ProductionLedgerData explicitLedger,
        @Nullable QuestSyncSink explicitQuestSink,
        @Nullable String ownerKey,
        @Nullable UUID initiatorUuid,
        @Nullable String initiatorTeamName,
        String dimensionId,
        BlockPos pos,
        String batchId,
        long timestamp,
        boolean returnTrueIfAlreadyRecorded
    ) {
        if (ownerKey == null || ownerKey.isEmpty() || initiatorUuid == null || batchId == null || batchId.isEmpty()) {
            return false;
        }
        W4ProductionLedgerData ledger = explicitLedger;
        if (ledger == null && liveLevel != null && liveLevel.getServer() != null) {
            try {
                ledger = W4ProductionLedgerData.get(liveLevel);
            } catch (Throwable t) {
                CurvyMagicMod.LOGGER.error("[W4Ledger] Failed resolving W4ProductionLedgerData at {}", pos, t);
                return false;
            }
        }
        if (ledger == null) return false;

        ProductionRecord rec = new ProductionRecord(
            ownerKey,
            initiatorUuid,
            initiatorTeamName != null ? initiatorTeamName : "",
            dimensionId,
            pos.immutable(),
            batchId,
            timestamp
        );
        boolean newlyRecorded = ledger.recordOnce(rec);
        boolean confirmedInLedger = newlyRecorded || ledger.hasBatchRecord(ownerKey, batchId);
        if (!confirmedInLedger) return false;

        // Immediately sync 05.20 directly to the owning team's FTB Quests TeamData (even if initiator logged out!)
        QuestSyncSink sink = explicitQuestSink != null ? explicitQuestSink : LIVE_QUEST_SYNC_SINK;
        UUID ownerTeamUuid = parseUuidFromOwnerKey(ownerKey);
        if (ownerTeamUuid != null && sink != null) {
            try {
                sink.setW4TaskCompleted(ownerTeamUuid, true);
            } catch (Throwable t) {
                CurvyMagicMod.LOGGER.error("[W4Ledger] Quest sync failed for owner={} (ledger preserved)", ownerKey, t);
            }
        }
        if (liveLevel != null && liveLevel.getServer() != null) {
            awardOnlineMatchingPlayers(liveLevel.getServer(), ledger, ownerKey);
        }
        return returnTrueIfAlreadyRecorded ? true : newlyRecorded;
    }

    /**
     * Deterministic player/team sync shared by live login/team-change events AND offline JVM tests:
     * <ul>
     *   <li>Spectators &amp; FakePlayers are strictly ignored (returns {@code false}, never syncs/grants).</li>
     *   <li>Fail-closed team lookup returning {@code null} never grants or impersonates solo.</li>
     *   <li>If player's CURRENT team/solo key HAS a ledger record -> sets {@code 05.20 = 1L} on that team's
     *       {@code TeamData} via {@code questSink} and returns {@code true}.</li>
     *   <li>If player's CURRENT team/solo key has NO ledger record -> ensures {@code 05.20 = 0L} on that
     *       team's {@code TeamData} (NEVER carries over from old team!) and returns {@code false}.</li>
     * </ul>
     */
    public static boolean syncPlayerTeamQuest(
        @Nullable W4ProductionLedgerData ledger,
        @Nullable QuestSyncSink questSink,
        @Nullable UUID playerUuid,
        @Nullable String playerName,
        boolean isSpectator,
        boolean isFakePlayer,
        @Nullable ServerPlayer livePlayer,
        @Nullable TeamLookup lookup
    ) {
        if (ledger == null || playerUuid == null || isSpectator || isFakePlayer) return false;
        TeamLookup eff = lookup != null ? lookup : LIVE_TEAM_LOOKUP;
        OwnerIdentity currentOwner;
        try {
            currentOwner = eff.resolve(playerUuid, playerName != null ? playerName : "", livePlayer);
        } catch (Throwable t) {
            CurvyMagicMod.LOGGER.error("[W4Ledger] TeamLookup threw during sync for {}; failing closed", playerName, t);
            return false;
        }
        if (currentOwner == null || currentOwner.ownerKey() == null || currentOwner.ownerKey().isEmpty()) {
            return false;
        }
        boolean hasRecord = ledger.hasOwnerRecord(currentOwner.ownerKey());
        UUID teamUuid = currentOwner.ftbTeamUuid() != null
            ? currentOwner.ftbTeamUuid()
            : parseUuidFromOwnerKey(currentOwner.ownerKey());
        QuestSyncSink sink = questSink != null ? questSink : LIVE_QUEST_SYNC_SINK;
        if (teamUuid != null && sink != null) {
            sink.setW4TaskCompleted(teamUuid, hasRecord);
        }
        return hasRecord;
    }

    /** Pure eligibility query (read-only, no side effects). */
    public static boolean canAwardPlayer(
        @Nullable W4ProductionLedgerData ledger,
        @Nullable UUID playerUuid,
        @Nullable String playerName,
        boolean isSpectator,
        boolean isFakePlayer,
        @Nullable ServerPlayer livePlayer,
        @Nullable TeamLookup lookup
    ) {
        if (ledger == null || playerUuid == null || isSpectator || isFakePlayer) return false;
        TeamLookup eff = lookup != null ? lookup : LIVE_TEAM_LOOKUP;
        OwnerIdentity currentOwner;
        try {
            currentOwner = eff.resolve(playerUuid, playerName != null ? playerName : "", livePlayer);
        } catch (Throwable t) {
            return false;
        }
        return currentOwner != null && ledger.hasOwnerRecord(currentOwner.ownerKey());
    }

    public static void awardOnlineMatchingPlayers(
        MinecraftServer server,
        W4ProductionLedgerData ledger,
        String completedOwnerKey
    ) {
        if (server == null || ledger == null || completedOwnerKey == null || completedOwnerKey.isEmpty()) return;
        for (ServerPlayer sp : server.getPlayerList().getPlayers()) {
            if (sp == null || sp.isSpectator() || sp instanceof FakePlayer) continue;
            OwnerIdentity cur = resolveLiveOwnerStrict(sp);
            if (cur != null && completedOwnerKey.equals(cur.ownerKey()) && ledger.hasOwnerRecord(cur.ownerKey())) {
                if (cur.ftbTeamUuid() != null) {
                    LIVE_QUEST_SYNC_SINK.setW4TaskCompleted(cur.ftbTeamUuid(), true);
                }
                QuestProgress.w4TeamProductionCompleted(sp);
            }
        }
    }

    /**
     * Live server player sync on login AND on {@code TeamEvent.PLAYER_CHANGED}:
     * syncs {@code 05.20} directly to current team's {@code TeamData} AND awards/revokes the decorative
     * advancement so switching to an unrecorded team never leaks completion.
     */
    public static void syncPlayerState(ServerPlayer player) {
        if (player == null || player.isSpectator() || player instanceof FakePlayer) return;
        if (!(player.level() instanceof ServerLevel sl) || sl.getServer() == null) return;
        try {
            W4ProductionLedgerData ledger = W4ProductionLedgerData.get(sl);
            String pName = player.getGameProfile() != null
                ? player.getGameProfile().getName()
                : player.getName().getString();
            OwnerIdentity cur = resolveLiveOwnerStrict(player);
            if (cur == null) return; // Fail-closed: do NOT grant or impersonate solo on FTB Teams error!
            boolean hasRecord = ledger.hasOwnerRecord(cur.ownerKey());
            if (cur.ftbTeamUuid() != null) {
                LIVE_QUEST_SYNC_SINK.setW4TaskCompleted(cur.ftbTeamUuid(), hasRecord);
            }
            if (hasRecord) {
                QuestProgress.w4TeamProductionCompleted(player);
            } else {
                QuestProgress.revokeW4TeamProduction(player);
            }
        } catch (Throwable t) {
            CurvyMagicMod.LOGGER.error("[W4Ledger] Failed syncing W4 state for {}", player.getName().getString(), t);
        }
    }

    /** Backwards-compatible alias delegating to {@link #syncPlayerState(ServerPlayer)}. */
    public static void syncPlayerAdvancement(ServerPlayer player) {
        syncPlayerState(player);
    }
}
