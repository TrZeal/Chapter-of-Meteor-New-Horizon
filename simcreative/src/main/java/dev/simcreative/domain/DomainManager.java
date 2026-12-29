package dev.simcreative.domain;

import dev.simcreative.SimCreativeMod;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.Level;
import net.neoforged.neoforge.network.PacketDistributor;

import java.util.ArrayList;
import java.util.Collection;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/**
 * Coordinates all active ephemeral domain instances, player-to-instance routing,
 * logout/relogin safety returns, ticket validation on Lootr chest open, and full cleanup.
 */
public final class DomainManager {
    private static final Map<ResourceKey<Level>, DomainInstance> BY_DIMENSION = new HashMap<>();
    private static final Map<UUID, ResourceKey<Level>> PLAYER_INSTANCE = new HashMap<>();
    private static final Map<UUID, DomainInstance.ReturnPoint> PENDING_RELOGIN_RETURNS = new HashMap<>();

    private DomainManager() { }

    public static Collection<DomainInstance> activeInstances() {
        return Collections.unmodifiableCollection(BY_DIMENSION.values());
    }

    public static DomainInstance getByLevel(Level level) {
        return level == null ? null : BY_DIMENSION.get(level.dimension());
    }

    public static DomainInstance getByPlayer(UUID playerId) {
        ResourceKey<Level> key = PLAYER_INSTANCE.get(playerId);
        return key == null ? null : BY_DIMENSION.get(key);
    }

    public static boolean isInDomain(ServerPlayer player) {
        return player != null && DomainDimensionManager.isDomainLevel(player.serverLevel());
    }

    /** Opens the 3-tab Astral Domain Lobby Screen when right-clicking a Domain Gate at base. */
    public static void onGateInteract(ServerPlayer player, BlockPos gatePos) {
        if (isInDomain(player)) {
            player.displayClientMessage(
                    Component.translatable("message.simcreative.domain.already_inside").withStyle(ChatFormatting.RED),
                    true);
            return;
        }
        List<DomainLobbyPayload.DomainView> domainViews = new ArrayList<>();
        for (DomainConfig.DomainDefinition def : DomainConfig.allDomains().values()) {
            domainViews.add(DomainLobbyPayload.buildDomainView(def, "simcreative:domain_gate"));
        }

        List<DomainLobbyPayload.CandidateView> candViews = new ArrayList<>();
        for (DomainPartyHelper.Candidate c : DomainPartyHelper.gatherCandidates(player, gatePos)) {
            candViews.add(new DomainLobbyPayload.CandidateView(c.id(), c.name(), c.ftbTeammate(), c.distanceBlocks()));
        }
        EndlessRecordData endlessData = EndlessRecordData.get(player.getServer());
        int personalBest = endlessData.bestFloor(player.getUUID());
        List<DomainLobbyPayload.LeaderboardView> lbViews = new ArrayList<>();
        for (EndlessRecordData.LeaderboardEntry e : endlessData.topLeaderboard(8)) {
            lbViews.add(new DomainLobbyPayload.LeaderboardView(e.playerName(), e.bestFloor()));
        }
        PacketDistributor.sendToPlayer(player, new DomainLobbyPayload.OpenLobby(
                gatePos, List.copyOf(domainViews), List.copyOf(candViews), personalBest, List.copyOf(lbViews)));
    }

    /** Handles a player's 3-pick-1 Endless Abyss blessing choice or cash-out decision. */
    public static void onBlessingPick(ServerPlayer player, DomainBlessingPayload.Pick pick) {
        if (player == null || pick == null || player.getServer() == null) return;
        DomainInstance inst = getByLevel(player.serverLevel());
        if (inst == null) return;
        inst.handleBlessingPick(player.getServer(), player.serverLevel(), player, pick.blessingId(), pick.cashOut());
    }

    /** Handles a launch request sent from the client's DomainLobbyScreen. */
    public static void onLobbyLaunch(ServerPlayer player, DomainLobbyPayload.LaunchRequest req) {
        if (player == null || req == null || isInDomain(player)) return;
        // Verify player is reasonably close to the gate they clicked
        if (player.distanceToSqr(req.gatePos().getX() + 0.5, req.gatePos().getY() + 0.5, req.gatePos().getZ() + 0.5) > 144.0) {
            return;
        }
        DomainPartyHelper.initiatePartyLaunch(player, req.gatePos(), req.domainId(), req.tier(), req.teammates());
    }

    /** Pylon interaction inside a domain arena starts the active encounter. */
    public static void onPylonInteract(ServerPlayer player, BlockPos pylonPos) {
        DomainInstance inst = getByLevel(player.serverLevel());
        if (inst == null || !inst.pylonPos().equals(pylonPos)) return;
        if (inst.isQuasiSpectator(player.getUUID())) return;
        if (inst.state() == DomainInstance.State.WAITING) {
            inst.startFight(player.serverLevel(), player);
        }
    }

    /**
     * Launches a new ephemeral domain dimension for a solo player or party.
     * Each party receives its own isolated ServerLevel centered at (0, 64, 0).
     */
    public static DomainInstance startDomain(MinecraftServer server, ServerPlayer leader,
                                             List<ServerPlayer> party, String domainId, int tier) {
        if (server == null || leader == null) return null;
        DomainConfig.DomainDefinition def = DomainConfig.getDomain(domainId);
        if (def == null) {
            leader.displayClientMessage(
                    Component.translatable("message.simcreative.domain.unknown", String.valueOf(domainId))
                            .withStyle(ChatFormatting.RED),
                    true);
            return null;
        }
        if (!DomainConfig.isTierAllowed(def, tier)) {
            leader.displayClientMessage(
                    Component.translatable("message.simcreative.domain.boss_tier_v_only").withStyle(ChatFormatting.RED),
                    true);
            return null;
        }
        int clampedTier = DomainConfig.clampTier(def, tier);
        if (BY_DIMENSION.size() >= DomainConfig.settings().max_concurrent_instances) {
            leader.displayClientMessage(
                    Component.translatable("message.simcreative.domain.server_full").withStyle(ChatFormatting.RED),
                    true);
            return null;
        }

        List<ServerPlayer> validParty = new ArrayList<>();
        int maxSize = DomainConfig.settings().max_party_size;
        for (ServerPlayer member : party) {
            if (member == null || !member.isAlive()) continue;
            if (isInDomain(member) || PLAYER_INSTANCE.containsKey(member.getUUID())) continue;
            if (validParty.size() >= maxSize) break;
            validParty.add(member);
        }
        if (validParty.isEmpty()) {
            leader.displayClientMessage(
                    Component.translatable("message.simcreative.domain.already_inside").withStyle(ChatFormatting.RED),
                    true);
            return null;
        }

        ServerLevel dim = DomainDimensionManager.createInstanceLevel(server, def.id);
        DomainArenaBuilder.ArenaLayout layout = DomainArenaBuilder.build(dim, def);
        String instId = dim.dimension().location().getPath();
        DomainInstance instance = new DomainInstance(instId, dim.dimension(), def, clampedTier, layout, leader.getUUID());

        BY_DIMENSION.put(dim.dimension(), instance);
        for (ServerPlayer member : validParty) {
            PLAYER_INSTANCE.put(member.getUUID(), dim.dimension());
            instance.addParticipant(member, dim);
        }
        return instance;
    }

    /** Handles lethal damage inside a domain: solo = instant defeat & unload; party = no-TP quasi-spectator until wipe. */
    public static void handlePlayerDowned(ServerPlayer player) {
        MinecraftServer server = player.getServer();
        DomainInstance inst = getByLevel(player.serverLevel());
        if (server == null || inst == null) return;
        if (inst.state() == DomainInstance.State.CLOSING) return;

        // If already looting, simply keep player alive without resetting victory
        if (inst.state() == DomainInstance.State.LOOTING) {
            player.setHealth(player.getMaxHealth());
            return;
        }

        boolean wipeImmediately = DomainConfig.settings().wipe_on_first_death || inst.participants().size() <= 1;
        if (wipeImmediately) {
            failAndDestroy(server, inst, Component.translatable("message.simcreative.domain.failed")
                    .withStyle(ChatFormatting.RED));
            return;
        }

        inst.enterQuasiSpectator(player);
        if (inst.areAllOnlineParticipantsDown(server)) {
            failAndDestroy(server, inst, Component.translatable("message.simcreative.domain.party_wiped")
                    .withStyle(ChatFormatting.RED));
        }
    }

    /** Triggers victory: spawns the central Lootr reward chest and starts the loot countdown. */
    public static boolean triggerVictory(MinecraftServer server, DomainInstance inst) {
        if (server == null || inst == null) return false;
        ServerLevel level = server.getLevel(inst.dimensionKey());
        if (level == null) return false;
        inst.beginLooting(server, level);
        return true;
    }

    /**
     * Checks & consumes the tier ticket when a player first opens the central Lootr reward chest.
     * Returns true to allow opening the Lootr chest; false to cancel opening.
     */
    public static boolean tryPayLootTicket(ServerPlayer player, DomainInstance inst) {
        if (inst == null || inst.state() != DomainInstance.State.LOOTING) return true;
        if (inst.isQuasiSpectator(player.getUUID())) return false;
        if (inst.hasPaidTicket(player.getUUID())) return true;

        DomainConfig.DifficultyDef diff = inst.difficulty();
        String itemIdStr = (diff != null && diff.ticket_item != null && !diff.ticket_item.isBlank())
                ? diff.ticket_item : ("simcreative:domain_key_" + inst.tier());
        int required = (diff != null && diff.ticket_count > 0) ? diff.ticket_count : 1;

        ResourceLocation itemLoc = ResourceLocation.tryParse(itemIdStr);
        Item ticketItem = itemLoc == null ? Items.AIR : BuiltInRegistries.ITEM.get(itemLoc);
        if (ticketItem == Items.AIR) {
            inst.markPaidTicket(player.getUUID());
            return true;
        }

        boolean spent = false;
        if (!player.isCreative()) {
            int available = countItem(player, ticketItem);
            if (available < required) {
                player.displayClientMessage(
                        Component.translatable("message.simcreative.domain.need_ticket",
                                required, ticketItem.getDescription()).withStyle(ChatFormatting.RED),
                        true);
                return false;
            }
            consumeItem(player, ticketItem, required);
            spent = true;
        }

        inst.markPaidTicket(player.getUUID());
        player.playNotifySound(SoundEvents.AMETHYST_BLOCK_CHIME, SoundSource.PLAYERS, 1.0F, 1.15F);
        if (spent) {
            player.displayClientMessage(
                    Component.translatable("message.simcreative.domain.ticket_spent",
                            required, ticketItem.getDescription()).withStyle(ChatFormatting.GOLD),
                    true);
        } else {
            player.displayClientMessage(
                    Component.translatable("message.simcreative.domain.chest_unlocked_free")
                            .withStyle(ChatFormatting.GOLD),
                    true);
        }
        return true;
    }

    /** Voluntary leave for one player; if nobody remains, destroys and unloads the dynamic dimension. */
    public static boolean leaveDomain(ServerPlayer player) {
        MinecraftServer server = player.getServer();
        DomainInstance inst = getByLevel(player.serverLevel());
        if (server == null || inst == null) return false;

        inst.evacuatePlayer(server, player);
        PLAYER_INSTANCE.remove(player.getUUID());
        player.displayClientMessage(
                Component.translatable("message.simcreative.domain.left").withStyle(ChatFormatting.GRAY),
                true);

        if (inst.areAllOnlineParticipantsDown(server) && inst.state() == DomainInstance.State.FIGHTING) {
            failAndDestroy(server, inst, Component.translatable("message.simcreative.domain.party_wiped")
                    .withStyle(ChatFormatting.RED));
        } else if (countPresentPlayers(server, inst) == 0) {
            destroyInstance(server, inst, null);
        }
        return true;
    }

    public static void failAndDestroy(MinecraftServer server, DomainInstance inst, Component message) {
        destroyInstance(server, inst, message);
    }

    public static void tickAll(MinecraftServer server) {
        DomainPartyHelper.tickInvites(server);
        if (BY_DIMENSION.isEmpty()) return;
        List<DomainInstance> toClose = null;
        for (DomainInstance inst : new ArrayList<>(BY_DIMENSION.values())) {
            ServerLevel level = server.getLevel(inst.dimensionKey());
            if (level == null) {
                if (toClose == null) toClose = new ArrayList<>();
                toClose.add(inst);
                continue;
            }
            if (inst.tick(server, level)) {
                if (toClose == null) toClose = new ArrayList<>();
                toClose.add(inst);
            }
        }
        if (toClose != null) {
            for (DomainInstance inst : toClose) {
                Component msg = inst.isTimedOut()
                        ? Component.translatable("message.simcreative.domain.timeout").withStyle(ChatFormatting.RED)
                        : (inst.state() == DomainInstance.State.CLOSING
                                ? Component.translatable("message.simcreative.domain.closed").withStyle(ChatFormatting.GRAY)
                                : null);
                destroyInstance(server, inst, msg);
            }
        }
    }

    public static void onPlayerLogout(ServerPlayer player) {
        DomainInstance inst = getByPlayer(player.getUUID());
        if (inst == null) {
            if (!DomainDimensionManager.isDomainLevel(player.serverLevel())) {
                DomainBlessing.clearDomainEffects(player);
            }
            return;
        }
        DomainInstance.ReturnPoint rp = inst.returnPoint(player.getUUID());
        if (rp != null) {
            PENDING_RELOGIN_RETURNS.put(player.getUUID(), rp);
        }
        inst.exitQuasiSpectator(player);
        DomainBlessing.clearDomainEffects(player);
        PLAYER_INSTANCE.remove(player.getUUID());
    }

    public static void onPlayerLogin(ServerPlayer player) {
        MinecraftServer server = player.getServer();
        if (server == null) return;
        DomainInstance.ReturnPoint pending = PENDING_RELOGIN_RETURNS.remove(player.getUUID());
        boolean insideDynamic = DomainDimensionManager.isDomainLevel(player.serverLevel());
        boolean stillActive = insideDynamic && BY_DIMENSION.containsKey(player.serverLevel().dimension());
        if (insideDynamic && !stillActive) {
            restoreToSafeBase(server, player, pending);
        } else if (!insideDynamic) {
            DomainBlessing.clearDomainEffects(player);
        }
    }

    public static void shutdownAll(MinecraftServer server) {
        if (server == null) return;
        for (DomainInstance inst : new ArrayList<>(BY_DIMENSION.values())) {
            destroyInstance(server, inst, null);
        }
        BY_DIMENSION.clear();
        PLAYER_INSTANCE.clear();
        PENDING_RELOGIN_RETURNS.clear();
        DomainPartyHelper.clearAll();
    }

    private static void destroyInstance(MinecraftServer server, DomainInstance inst, Component reason) {
        if (inst == null) return;
        BY_DIMENSION.remove(inst.dimensionKey());
        for (UUID id : inst.participants()) {
            PLAYER_INSTANCE.remove(id);
            ServerPlayer online = server.getPlayerList().getPlayer(id);
            if (online == null) {
                DomainInstance.ReturnPoint rp = inst.returnPoint(id);
                if (rp != null) PENDING_RELOGIN_RETURNS.put(id, rp);
            }
        }
        inst.evacuateAll(server, reason);
        DomainDimensionManager.destroyAndUnload(server, inst.dimensionKey());
    }

    private static void restoreToSafeBase(MinecraftServer server, ServerPlayer player, DomainInstance.ReturnPoint rp) {
        DomainBlessing.clearDomainEffects(player);
        GameType mode = (rp != null && rp.previousGameType() != null) ? rp.previousGameType() : GameType.SURVIVAL;
        player.setGameMode(mode);
        if (mode != GameType.CREATIVE && mode != GameType.SPECTATOR) {
            player.getAbilities().flying = false;
            player.getAbilities().mayfly = false;
            player.getAbilities().invulnerable = false;
            player.onUpdateAbilities();
        }
        ServerLevel dest = (rp != null && server.getLevel(rp.dimension()) != null)
                ? server.getLevel(rp.dimension()) : server.overworld();
        if (rp != null && dest != null) {
            player.teleportTo(dest, rp.x(), rp.y(), rp.z(), rp.yaw(), rp.pitch());
        } else {
            ServerLevel ow = server.overworld();
            BlockPos spawn = ow.getSharedSpawnPos();
            player.teleportTo(ow, spawn.getX() + 0.5, spawn.getY() + 1.0, spawn.getZ() + 0.5, 0.0F, 0.0F);
        }
    }

    private static int countPresentPlayers(MinecraftServer server, DomainInstance inst) {
        int count = 0;
        for (UUID id : inst.participants()) {
            ServerPlayer sp = server.getPlayerList().getPlayer(id);
            if (sp != null && sp.serverLevel().dimension().equals(inst.dimensionKey())) {
                count++;
            }
        }
        return count;
    }

    private static int countItem(ServerPlayer player, Item target) {
        int total = 0;
        for (int i = 0; i < player.getInventory().getContainerSize(); i++) {
            ItemStack stack = player.getInventory().getItem(i);
            if (!stack.isEmpty() && stack.is(target)) {
                total += stack.getCount();
            }
        }
        return total;
    }

    private static void consumeItem(ServerPlayer player, Item target, int amount) {
        int remaining = amount;
        for (int i = 0; i < player.getInventory().getContainerSize() && remaining > 0; i++) {
            ItemStack stack = player.getInventory().getItem(i);
            if (!stack.isEmpty() && stack.is(target)) {
                int take = Math.min(remaining, stack.getCount());
                stack.shrink(take);
                remaining -= take;
            }
        }
        player.getInventory().setChanged();
    }
}
