package com.cmnh.curvymagic.space;

import com.cmnh.curvymagic.CurvyMagicMod;
import dev.ftb.mods.ftbquests.quest.BaseQuestFile;
import dev.ftb.mods.ftbquests.quest.Chapter;
import dev.ftb.mods.ftbquests.quest.Quest;
import dev.ftb.mods.ftbquests.quest.QuestObject;
import dev.ftb.mods.ftbquests.quest.ServerQuestFile;
import dev.ftb.mods.ftbquests.quest.TeamData;
import dev.ftb.mods.ftbquests.quest.task.Task;
import dev.ftb.mods.ftbteams.api.FTBTeamsAPI;
import dev.ftb.mods.ftbteams.api.Team;
import dev.ftb.mods.ftbteams.api.TeamManager;
import dev.ftb.mods.ftbteams.api.event.TeamEvent;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Date;
import java.util.Deque;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import javax.annotation.Nullable;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.neoforge.common.util.FakePlayer;

/**
 * Isolated compile-checked bridge for FTB Teams &amp; FTB Quests public APIs (loaded ONLY when the
 * corresponding mod is installed, keeping offline JVM tests without FTB mods decoupled while also
 * allowing offline tests with FTB API jars on the classpath to exercise {@link #reconcileTeamData}
 * directly against real {@link TeamData}, {@link Quest}, and {@link Task} instances).
 */
public final class W4FtbBridge {
    private static volatile boolean teamListenerRegistered = false;

    private W4FtbBridge() {}

    /**
     * Strict fail-closed FTB Teams player lookup:
     * returns {@code null} (UNAVAILABLE) if FTB Teams manager is unloaded, returns empty/null, or throws!
     * NEVER fabricates a {@code solo:<uuid>} fallback when {@code ftbteams} is installed.
     */
    @Nullable
    public static W4ProductionLedger.OwnerIdentity resolveLiveFtbTeamStrict(ServerPlayer player) {
        if (player == null) return null;
        try {
            FTBTeamsAPI.API api = FTBTeamsAPI.api();
            if (api == null || !api.isManagerLoaded()) {
                CurvyMagicMod.LOGGER.warn(
                    "[W4FtbBridge] FTB Teams manager not loaded; failing closed for {}",
                    player.getName().getString()
                );
                return null;
            }
            TeamManager mgr = api.getManager();
            if (mgr == null) return null;
            Optional<Team> optTeam = mgr.getTeamForPlayer(player);
            if (optTeam == null || optTeam.isEmpty()) {
                CurvyMagicMod.LOGGER.warn(
                    "[W4FtbBridge] FTB Teams returned no team for {}; failing closed",
                    player.getName().getString()
                );
                return null;
            }
            Team team = optTeam.get();
            UUID teamUuid = team.getId();
            if (teamUuid == null) return null;
            if (team.isPartyTeam()) {
                Component nameComp = team.getName();
                String disp = nameComp != null ? nameComp.getString() : "";
                if (disp.isEmpty()) disp = team.getShortName();
                return W4ProductionLedger.teamOwner(teamUuid, disp);
            }
            String pName = player.getGameProfile() != null
                ? player.getGameProfile().getName()
                : player.getName().getString();
            return new W4ProductionLedger.OwnerIdentity(
                "solo:" + player.getUUID(),
                (pName != null && !pName.isEmpty()) ? pName : player.getUUID().toString().substring(0, 8),
                false,
                teamUuid
            );
        } catch (Throwable t) {
            CurvyMagicMod.LOGGER.error(
                "[W4FtbBridge] FTB Teams lookup threw for {}; failing closed (never impersonating solo)",
                player.getName().getString(), t
            );
            return null;
        }
    }

    /**
     * Registers {@code TeamEvent.PLAYER_CHANGED}:
     * 1) Always enqueues BOTH the target new team UUID and previous team UUID into the server-scoped
     *    deferred queue so next-tick {@code ServerTickEvent.Post} reconciles AFTER FTB Quests' own
     *    {@code playerChangedTeam} ({@code copyData} / {@code mergeData}) finishes — naturally covering
     *    online switches, offline switches, commands, and kicks;
     * 2) Immediately syncs online non-spectator players.
     */
    public static void registerTeamChangeListener() {
        if (teamListenerRegistered) return;
        teamListenerRegistered = true;
        try {
            TeamEvent.PLAYER_CHANGED.register(event -> {
                if (event == null) return;
                Team newTeam = event.getTeam();
                ServerPlayer sp = event.getPlayer();
                MinecraftServer srv = sp != null ? sp.getServer() : null;
                if (srv == null) {
                    try {
                        FTBTeamsAPI.API api = FTBTeamsAPI.api();
                        if (api != null && api.isManagerLoaded() && api.getManager() != null) {
                            srv = api.getManager().getServer();
                        }
                    } catch (Throwable ignored) {
                        srv = null;
                    }
                }
                final MinecraftServer targetServer = srv;
                if (targetServer != null) {
                    if (newTeam != null && newTeam.getId() != null) {
                        W4ProductionLedger.enqueueDeferredTeamSync(targetServer, newTeam.getId());
                    }
                    event.getPreviousTeam().ifPresent(prev -> {
                        if (prev != null && prev.getId() != null) {
                            W4ProductionLedger.enqueueDeferredTeamSync(targetServer, prev.getId());
                        }
                    });
                }
                if (sp != null && !sp.isSpectator() && !(sp instanceof FakePlayer)) {
                    W4ProductionLedger.syncPlayerState(sp);
                }
            });
            CurvyMagicMod.LOGGER.info("[W4FtbBridge] Registered FTB Teams TeamEvent.PLAYER_CHANGED listener (immediate + next-tick post-copyData reconciliation).");
        } catch (Throwable t) {
            CurvyMagicMod.LOGGER.error("[W4FtbBridge] Failed registering TeamEvent.PLAYER_CHANGED listener", t);
        }
    }

    /**
     * Collects all quests in {@code rootQuest.getQuestFile()} that directly or indirectly depend on
     * {@code rootQuest} (or its tasks), ordered topologically (upstream before downstream).
     */
    private static List<Quest> collectDownstreamQuestsTopo(Quest rootQuest) {
        BaseQuestFile file = rootQuest.getQuestFile();
        if (file == null) return List.of();
        List<Quest> allQuests = new ArrayList<>();
        file.forAllQuests(allQuests::add);
        if (allQuests.isEmpty()) return List.of();

        Map<Long, List<Quest>> dependents = new HashMap<>();
        for (Quest q : allQuests) {
            if (q == null) continue;
            q.streamDependencies().forEach(dep -> {
                if (dep != null) {
                    dependents.computeIfAbsent(dep.id, k -> new ArrayList<>()).add(q);
                }
            });
        }

        // BFS from rootQuest (and its tasks) to discover all direct & indirect downstream quests
        LinkedHashMap<Long, Quest> reachable = new LinkedHashMap<>();
        Deque<Long> bfs = new ArrayDeque<>();
        Set<Long> visitedSeeds = new LinkedHashSet<>();
        bfs.add(rootQuest.id);
        visitedSeeds.add(rootQuest.id);
        for (Task t : rootQuest.getTasksAsList()) {
            if (t != null && visitedSeeds.add(t.id)) {
                bfs.add(t.id);
            }
        }
        while (!bfs.isEmpty()) {
            long curId = bfs.poll();
            List<Quest> nexts = dependents.get(curId);
            if (nexts == null) continue;
            for (Quest dq : nexts) {
                if (dq == null || dq.id == rootQuest.id) continue;
                if (!reachable.containsKey(dq.id)) {
                    reachable.put(dq.id, dq);
                    if (visitedSeeds.add(dq.id)) {
                        bfs.add(dq.id);
                    }
                    for (Task dt : dq.getTasksAsList()) {
                        if (dt != null && visitedSeeds.add(dt.id)) {
                            bfs.add(dt.id);
                        }
                    }
                }
            }
        }
        if (reachable.isEmpty()) return List.of();

        // Kahn topological sort over reachable downstream subgraph (upstream before downstream)
        Map<Long, Integer> inDegree = new LinkedHashMap<>();
        Map<Long, List<Quest>> subEdges = new HashMap<>();
        for (Quest dq : reachable.values()) {
            inDegree.put(dq.id, 0);
        }
        for (Quest dq : reachable.values()) {
            Set<Long> uniqueParents = new LinkedHashSet<>();
            dq.streamDependencies().forEach(dep -> {
                if (dep != null && dep.id != dq.id && reachable.containsKey(dep.id)) {
                    uniqueParents.add(dep.id);
                }
            });
            inDegree.put(dq.id, uniqueParents.size());
            for (long pid : uniqueParents) {
                subEdges.computeIfAbsent(pid, k -> new ArrayList<>()).add(dq);
            }
        }

        Deque<Quest> ready = new ArrayDeque<>();
        for (Quest dq : reachable.values()) {
            if (inDegree.getOrDefault(dq.id, 0) == 0) {
                ready.add(dq);
            }
        }
        List<Quest> topo = new ArrayList<>(reachable.size());
        Set<Long> emitted = new LinkedHashSet<>();
        while (!ready.isEmpty()) {
            Quest cur = ready.poll();
            if (!emitted.add(cur.id)) continue;
            topo.add(cur);
            List<Quest> outs = subEdges.get(cur.id);
            if (outs != null) {
                for (Quest nxt : outs) {
                    int rem = inDegree.getOrDefault(nxt.id, 0) - 1;
                    inDegree.put(nxt.id, rem);
                    if (rem == 0) {
                        ready.add(nxt);
                    }
                }
            }
        }
        // Fallback append for any cyclic edge cases so no reachable downstream quest is ever skipped
        if (topo.size() < reachable.size()) {
            for (Quest dq : reachable.values()) {
                if (emitted.add(dq.id)) {
                    topo.add(dq);
                }
            }
        }
        return topo;
    }

    private static void clearChapterIfCompleted(TeamData td, Quest quest) {
        Chapter ch = quest.getChapter();
        if (ch != null && td.isCompleted(ch)) {
            td.setCompleted(ch.id, null);
        }
    }

    private static boolean areQuestTasksSatisfied(TeamData td, Quest q) {
        List<Task> tasks = q.getTasksAsList();
        if (tasks == null || tasks.isEmpty()) return false;
        return q.isCompletedRaw(td);
    }

    /**
     * Walks all direct &amp; indirect downstream quests of {@code rootQuest} in topological order:
     * for any downstream quest {@code dq} whose dependencies are no longer complete, clears ONLY
     * {@code dq}'s parent {@code completed}/{@code started} timestamps (NEVER touching {@code dq}'s
     * child task progress, claimed rewards, or any unrelated quest).
     */
    private static boolean invalidateBrokenDownstreamParents(TeamData td, Quest rootQuest) {
        boolean any = false;
        List<Quest> downstream = collectDownstreamQuestsTopo(rootQuest);
        for (Quest dq : downstream) {
            td.clearCachedProgress();
            if (!td.areDependenciesComplete(dq) && (td.isCompleted(dq) || td.isStarted(dq))) {
                td.setCompleted(dq.id, null);
                td.setStarted(dq.id, null);
                clearChapterIfCompleted(td, dq);
                any = true;
            }
        }
        return any;
    }

    /**
     * After {@code rootQuest} legitimately completes, walks all direct &amp; indirect downstream quests
     * in topological order and restores completion for any downstream quest whose dependencies AND
     * own tasks are now all satisfied (preserving already-claimed reward flags so rewards are NEVER
     * claimable a second time).
     */
    private static boolean recoverEligibleDownstreamQuests(TeamData td, Quest rootQuest) {
        boolean any = false;
        List<Quest> downstream = collectDownstreamQuestsTopo(rootQuest);
        for (Quest dq : downstream) {
            td.clearCachedProgress();
            if (!td.areDependenciesComplete(dq)) continue;
            Date now = new Date();
            boolean promotedTask = false;
            for (Task dt : dq.getTasksAsList()) {
                if (dt != null && !td.isCompleted(dt) && dt.getMaxProgress() > 0L && td.getProgress(dt) >= dt.getMaxProgress()) {
                    td.setCompleted(dt.id, now);
                    promotedTask = true;
                    any = true;
                }
            }
            if (promotedTask) {
                td.clearCachedProgress();
            }
            if (!td.isCompleted(dq) && areQuestTasksSatisfied(td, dq)) {
                td.setCompleted(dq.id, now);
                any = true;
            }
        }
        return any;
    }

    /**
     * Exact parent Quest ({@code 0x7105000000000200L}) + child CustomTask ({@code 0x7105000000000201L})
     * + dependency-graph reconciliation against a real FTB Quests {@link TeamData} (0.16.3 P0 &amp; P1):
     * <ul>
     *   <li>When {@code completed == false} (unrecorded team): clears {@code task} &amp; {@code quest}
     *       (never skipping when {@code task} progress is already 0) AND ALWAYS traverses all direct &amp;
     *       indirect downstream quests in topological order, clearing parent {@code completed}/{@code started}
     *       timestamps on any downstream quest whose dependencies are now incomplete (preserving child task
     *       progress, claimed reward flags, and unrelated quests).</li>
     *   <li>When {@code completed == true} (recorded team): sets child {@code task} progress to {@code 1L}
     *       WITHOUT ever bypassing {@code quest}'s own dependencies (e.g. {@code 03.11})! If dependencies
     *       are incomplete, keeps {@code task=1L} while ensuring parent {@code quest} is NOT completed
     *       (clearing any dirty legacy parent timestamp and broken downstream parents so {@code XPReward}
     *       remains {@code CANT_CLAIM}). When {@code areDependenciesComplete(quest)} is true, completes
     *       {@code quest} and naturally recovers eligible downstream quests in topological order.</li>
     * </ul>
     */
    public static boolean reconcileTeamData(TeamData td, Quest quest, Task task, boolean completed) {
        if (td == null || quest == null || task == null) return false;
        boolean changed = false;
        if (completed) {
            if (td.getProgress(task) < 1L) {
                td.setProgress(task, 1L);
                changed = true;
            }
            if (!td.isCompleted(task) && task.getMaxProgress() > 0L && td.getProgress(task) >= task.getMaxProgress()) {
                td.setCompleted(task.id, new Date());
                changed = true;
            }
            td.clearCachedProgress();
            if (!td.areDependenciesComplete(quest)) {
                // P1 (0.16.3): NEVER bypass 05.20's prerequisites (e.g. 03.11)!
                // Keep child task progress=1L so ledger credit is preserved, but strip any illegal
                // parent completion timestamp (e.g. from legacy saves) and keep rewards CANT_CLAIM.
                if (td.isCompleted(quest) || td.isStarted(quest)) {
                    td.setCompleted(quest.id, null);
                    td.setStarted(quest.id, null);
                    clearChapterIfCompleted(td, quest);
                    changed = true;
                }
                if (invalidateBrokenDownstreamParents(td, quest)) {
                    changed = true;
                }
            } else {
                // Prerequisites satisfied: let native completion take effect and restore eligible downstream quests
                if (!td.isCompleted(quest) && areQuestTasksSatisfied(td, quest)) {
                    td.setCompleted(quest.id, new Date());
                    changed = true;
                }
                if (td.isCompleted(quest) && recoverEligibleDownstreamQuests(td, quest)) {
                    changed = true;
                }
            }
            if (changed) {
                td.clearCachedProgress();
                td.markDirty();
            }
            return changed;
        } else {
            if (td.getProgress(task) != 0L
                || td.isCompleted(task)
                || td.isStarted(task)
                || td.isCompleted(quest)
                || td.isStarted(quest)) {
                td.setProgress(task, 0L);
                td.setCompleted(task.id, null);
                td.setStarted(task.id, null);
                td.setCompleted(quest.id, null);
                td.setStarted(quest.id, null);
                clearChapterIfCompleted(td, quest);
                changed = true;
            }
            // P0 (0.16.3): Even if 05.20 itself was already clean in a legacy save, ALWAYS traverse
            // direct & indirect downstream quests in topological order to clear broken parent completions.
            if (invalidateBrokenDownstreamParents(td, quest)) {
                changed = true;
            }
            if (changed) {
                td.clearCachedProgress();
                td.markDirty();
            }
            return changed;
        }
    }

    /**
     * Direct save-bound FTB Quests {@code TeamData} sync for {@code 05.20} (parent quest + custom task).
     */
    public static boolean setFtbQuestsW4TaskCompleted(@Nullable UUID ftbTeamUuid, boolean completed) {
        if (ftbTeamUuid == null) return false;
        try {
            ServerQuestFile file = ServerQuestFile.INSTANCE;
            if (file == null) return false;
            Quest quest = file.getQuest(W4ProductionLedger.QUEST_ID_05_20);
            Task task = file.getTask(W4ProductionLedger.TASK_ID_05_20);
            if (quest == null || task == null) {
                CurvyMagicMod.LOGGER.warn(
                    "[W4FtbBridge] FTB Quests 05.20 quest/task missing in ServerQuestFile (quest={}, task={}).",
                    quest != null, task != null
                );
                return false;
            }
            if (completed) {
                TeamData td = file.getOrCreateTeamData(ftbTeamUuid);
                if (td == null) return false;
                reconcileTeamData(td, quest, task, true);
                return true;
            } else {
                TeamData td = file.getNullableTeamData(ftbTeamUuid);
                if (td != null) {
                    reconcileTeamData(td, quest, task, false);
                }
                return true;
            }
        } catch (Throwable t) {
            CurvyMagicMod.LOGGER.error("[W4FtbBridge] Failed reconciling FTB Quests 05.20 for team {}", ftbTeamUuid, t);
            return false;
        }
    }
}
