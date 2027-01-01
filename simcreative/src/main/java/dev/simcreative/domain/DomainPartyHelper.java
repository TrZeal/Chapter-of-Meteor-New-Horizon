package dev.simcreative.domain;

import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.ClickEvent;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.HoverEvent;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.Level;

import java.lang.reflect.Method;
import java.util.ArrayList;
import java.util.Collection;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;

/**
 * Discovers party candidates via both FTB Teams (soft reflection, zero compile dependency)
 * and players standing near the Domain Gate, and manages 20-second party launch invitations.
 */
public final class DomainPartyHelper {
    private static final int INVITE_TIMEOUT_TICKS = 20 * 20; // 20 seconds

    public record Candidate(UUID id, String name, boolean ftbTeammate, int distanceBlocks) { }

    public static final class PendingPartyInvite {
        public final UUID leaderId;
        public final ResourceKey<Level> gateDimension;
        public final BlockPos gatePos;
        public final String domainId;
        public final int tier;
        public final Set<UUID> invitedIds;
        public final Set<UUID> acceptedIds = new HashSet<>();
        public int remainingTicks = INVITE_TIMEOUT_TICKS;

        public PendingPartyInvite(UUID leaderId, ResourceKey<Level> gateDimension, BlockPos gatePos,
                                  String domainId, int tier, Set<UUID> invitedIds) {
            this.leaderId = leaderId;
            this.gateDimension = gateDimension;
            this.gatePos = gatePos;
            this.domainId = domainId;
            this.tier = tier;
            this.invitedIds = invitedIds;
            this.acceptedIds.add(leaderId);
        }
    }

    private static final Map<UUID, PendingPartyInvite> BY_LEADER = new HashMap<>();
    private static final Map<UUID, UUID> INVITEE_TO_LEADER = new HashMap<>();

    private DomainPartyHelper() { }

    /** Collects online FTB teammates and nearby players within gate_invite_radius of the Domain Gate. */
    public static List<Candidate> gatherCandidates(ServerPlayer leader, BlockPos gatePos) {
        MinecraftServer server = leader.getServer();
        if (server == null) return List.of();

        Set<UUID> ftbMembers = resolveFtbTeamMembers(leader);
        int radius = DomainConfig.settings().gate_invite_radius;
        double radiusSq = radius * radius;
        Map<UUID, Candidate> map = new LinkedHashMap<>();

        // 1. Online FTB teammates first (even if further away from the gate)
        for (UUID memberId : ftbMembers) {
            if (map.size() >= DomainLobbyPayload.MAX_CANDIDATES) break;
            if (memberId.equals(leader.getUUID())) continue;
            ServerPlayer sp = server.getPlayerList().getPlayer(memberId);
            if (sp == null || !sp.isAlive() || DomainManager.isInDomain(sp)) continue;
            int dist = sp.serverLevel().dimension().equals(leader.serverLevel().dimension())
                    ? (int) Math.round(Math.sqrt(sp.distanceToSqr(gatePos.getX() + 0.5, gatePos.getY() + 0.5, gatePos.getZ() + 0.5)))
                    : -1;
            map.put(memberId, new Candidate(memberId, sp.getGameProfile().getName(), true, dist));
        }

        // 2. Nearby players standing within gate_invite_radius of the Domain Gate
        for (ServerPlayer sp : leader.serverLevel().players()) {
            if (map.size() >= DomainLobbyPayload.MAX_CANDIDATES) break;
            UUID id = sp.getUUID();
            if (id.equals(leader.getUUID()) || map.containsKey(id)) continue;
            if (!sp.isAlive() || DomainManager.isInDomain(sp)) continue;
            double dSq = sp.distanceToSqr(gatePos.getX() + 0.5, gatePos.getY() + 0.5, gatePos.getZ() + 0.5);
            if (dSq <= radiusSq) {
                map.put(id, new Candidate(id, sp.getGameProfile().getName(), false, (int) Math.round(Math.sqrt(dSq))));
            }
        }
        return new ArrayList<>(map.values());
    }

    /** Sends clickable chat invitations to selected teammates, or arms/activates the physical Domain Gate immediately if solo. */
    public static void initiatePartyLaunch(ServerPlayer leader, BlockPos gatePos, String domainId, int tier, List<UUID> selectedTeammates) {
        MinecraftServer server = leader.getServer();
        if (server == null) return;
        DomainConfig.DomainDefinition def = DomainConfig.getDomain(domainId);
        if (def == null) {
            leader.displayClientMessage(Component.translatable("message.simcreative.domain.unknown", String.valueOf(domainId))
                    .withStyle(ChatFormatting.RED), true);
            return;
        }
        if (!DomainConfig.isTierAllowed(def, tier)) {
            leader.displayClientMessage(
                    Component.translatable("message.simcreative.domain.boss_tier_v_only").withStyle(ChatFormatting.RED),
                    true);
            return;
        }
        if (gatePos == null || !leader.serverLevel().isLoaded(gatePos)
                || !(leader.serverLevel().getBlockEntity(gatePos) instanceof DomainGateBlockEntity gateBe)
                || !gateBe.canAcceptLaunch()) {
            leader.displayClientMessage(
                    Component.literal("秘境之门未加载、已失效或正在开启中，无法发起秘境挑战。").withStyle(ChatFormatting.RED),
                    true);
            return;
        }

        // Clear any previous pending invite created by this leader
        cancelLeaderInvite(leader.getUUID());

        int maxExtra = Math.max(0, DomainConfig.settings().max_party_size - 1);
        Set<UUID> validInvitees = new HashSet<>();
        if (selectedTeammates != null) {
            for (UUID id : selectedTeammates) {
                if (validInvitees.size() >= maxExtra) break;
                if (id == null || id.equals(leader.getUUID())) continue;
                ServerPlayer target = server.getPlayerList().getPlayer(id);
                if (target != null && target.isAlive() && !DomainManager.isInDomain(target)) {
                    validInvitees.add(id);
                }
            }
        }

        if (validInvitees.isEmpty()) {
            activateGateOrStart(server, leader.serverLevel(), gatePos, leader, List.of(leader), domainId, tier);
            return;
        }

        PendingPartyInvite invite = new PendingPartyInvite(
                leader.getUUID(), leader.serverLevel().dimension(), gatePos, domainId, tier, validInvitees);
        BY_LEADER.put(leader.getUUID(), invite);

        String tierStr = DomainInstance.romanTier(tier);
        Component acceptBtn = Component.translatable("message.simcreative.domain.invite_accept_btn")
                .withStyle(style -> style.withColor(ChatFormatting.GREEN).withBold(true)
                        .withClickEvent(new ClickEvent(ClickEvent.Action.RUN_COMMAND, "/cmnhdomain accept"))
                        .withHoverEvent(new HoverEvent(HoverEvent.Action.SHOW_TEXT,
                                Component.translatable("message.simcreative.domain.invite_accept_hover"))));
        Component declineBtn = Component.translatable("message.simcreative.domain.invite_decline_btn")
                .withStyle(style -> style.withColor(ChatFormatting.RED).withBold(true)
                        .withClickEvent(new ClickEvent(ClickEvent.Action.RUN_COMMAND, "/cmnhdomain decline")));

        for (UUID inviteeId : validInvitees) {
            INVITEE_TO_LEADER.put(inviteeId, leader.getUUID());
            ServerPlayer target = server.getPlayerList().getPlayer(inviteeId);
            if (target != null) {
                target.sendSystemMessage(
                        Component.translatable("message.simcreative.domain.invite_received",
                                        leader.getGameProfile().getName(), def.name, tierStr)
                                .withStyle(ChatFormatting.LIGHT_PURPLE)
                                .append(Component.literal(" "))
                                .append(acceptBtn)
                                .append(Component.literal(" "))
                                .append(declineBtn));
            }
        }
        leader.displayClientMessage(
                Component.translatable("message.simcreative.domain.invite_sent", validInvitees.size())
                        .withStyle(ChatFormatting.AQUA),
                true);
    }

    public static boolean acceptInvite(ServerPlayer player) {
        MinecraftServer server = player.getServer();
        if (server == null) return false;
        UUID leaderId = INVITEE_TO_LEADER.get(player.getUUID());
        if (leaderId == null) return false;
        PendingPartyInvite invite = BY_LEADER.get(leaderId);
        if (invite == null) {
            INVITEE_TO_LEADER.remove(player.getUUID());
            return false;
        }
        invite.acceptedIds.add(player.getUUID());
        player.displayClientMessage(Component.translatable("message.simcreative.domain.invite_accepted")
                .withStyle(ChatFormatting.GREEN), true);

        ServerPlayer leader = server.getPlayerList().getPlayer(leaderId);
        if (leader != null) {
            leader.displayClientMessage(Component.translatable("message.simcreative.domain.member_ready",
                    player.getGameProfile().getName(),
                    invite.acceptedIds.size() - 1, invite.invitedIds.size()).withStyle(ChatFormatting.GREEN), true);
        }

        // Launch immediately once every invited member has accepted
        if (invite.acceptedIds.containsAll(invite.invitedIds)) {
            launchPendingInvite(server, invite);
        }
        return true;
    }

    public static boolean declineInvite(ServerPlayer player) {
        MinecraftServer server = player.getServer();
        UUID leaderId = INVITEE_TO_LEADER.remove(player.getUUID());
        if (leaderId == null) return false;
        PendingPartyInvite invite = BY_LEADER.get(leaderId);
        if (invite != null) {
            invite.invitedIds.remove(player.getUUID());
            player.displayClientMessage(Component.translatable("message.simcreative.domain.invite_declined")
                    .withStyle(ChatFormatting.GRAY), true);
            if (server != null) {
                ServerPlayer leader = server.getPlayerList().getPlayer(leaderId);
                if (leader != null) {
                    leader.displayClientMessage(Component.translatable("message.simcreative.domain.member_declined",
                            player.getGameProfile().getName()).withStyle(ChatFormatting.YELLOW), true);
                }
                if (invite.invitedIds.isEmpty() || invite.acceptedIds.containsAll(invite.invitedIds)) {
                    launchPendingInvite(server, invite);
                }
            }
        }
        return true;
    }

    public static void tickInvites(MinecraftServer server) {
        if (BY_LEADER.isEmpty()) return;
        List<PendingPartyInvite> expired = null;
        for (PendingPartyInvite invite : BY_LEADER.values()) {
            if (--invite.remainingTicks <= 0) {
                if (expired == null) expired = new ArrayList<>();
                expired.add(invite);
            }
        }
        if (expired != null) {
            for (PendingPartyInvite invite : expired) {
                launchPendingInvite(server, invite);
            }
        }
    }

    public static void clearAll() {
        BY_LEADER.clear();
        INVITEE_TO_LEADER.clear();
    }

    private static void launchPendingInvite(MinecraftServer server, PendingPartyInvite invite) {
        cancelLeaderInvite(invite.leaderId);
        ServerPlayer leader = server.getPlayerList().getPlayer(invite.leaderId);
        if (leader == null || !leader.isAlive() || DomainManager.isInDomain(leader)) return;

        List<ServerPlayer> party = new ArrayList<>();
        party.add(leader);
        for (UUID memberId : invite.acceptedIds) {
            if (memberId.equals(invite.leaderId)) continue;
            ServerPlayer sp = server.getPlayerList().getPlayer(memberId);
            if (sp != null && sp.isAlive() && !DomainManager.isInDomain(sp)) {
                party.add(sp);
            }
        }
        ServerLevel gateLevel = server.getLevel(invite.gateDimension);
        activateGateOrStart(server, gateLevel, invite.gatePos, leader, party, invite.domainId, invite.tier);
    }

    private static void activateGateOrStart(MinecraftServer server, ServerLevel gateLevel, BlockPos gatePos,
                                            ServerPlayer leader, List<ServerPlayer> party, String domainId, int tier) {
        if (gateLevel == null || gatePos == null || !gateLevel.isLoaded(gatePos)
                || !(gateLevel.getBlockEntity(gatePos) instanceof DomainGateBlockEntity gateBe)
                || !gateBe.canAcceptLaunch()) {
            if (leader != null) {
                leader.displayClientMessage(
                        Component.literal("目标秘境之门未加载、已拆除或正在运行，已取消开启。").withStyle(ChatFormatting.RED),
                        true);
            }
            return;
        }
        gateBe.armOrActivate(leader, party, domainId, tier);
    }

    private static void cancelLeaderInvite(UUID leaderId) {
        PendingPartyInvite prev = BY_LEADER.remove(leaderId);
        if (prev != null) {
            for (UUID id : prev.invitedIds) {
                INVITEE_TO_LEADER.remove(id, leaderId);
            }
        }
    }

    /** Soft reflection bridge into FTB Teams API (returns empty set if FTB Teams is absent or player has no team). */
    private static Set<UUID> resolveFtbTeamMembers(ServerPlayer player) {
        Set<UUID> result = new HashSet<>();
        try {
            Class<?> apiClass = Class.forName("dev.ftb.mods.ftbteams.api.FTBTeamsAPI");
            Object api = apiClass.getMethod("api").invoke(null);
            Object manager = api.getClass().getMethod("getManager").invoke(api);
            if (manager == null) return result;
            Method getTeam = manager.getClass().getMethod("getTeamForPlayer", ServerPlayer.class);
            Object opt = getTeam.invoke(manager, player);
            if (opt instanceof Optional<?> optional && optional.isPresent()) {
                Object team = optional.get();
                Object members = team.getClass().getMethod("getMembers").invoke(team);
                if (members instanceof Collection<?> col) {
                    for (Object o : col) {
                        if (o instanceof UUID u) result.add(u);
                    }
                }
            }
        } catch (Throwable ignored) {
            // FTB Teams not installed or different signature; gracefully degrade to gate radius candidates
        }
        return result;
    }
}
