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
        if (gatePos == null || !player.serverLevel().isLoaded(gatePos)
                || !(player.serverLevel().getBlockEntity(gatePos) instanceof DomainGateBlockEntity)) {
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
                gatePos, List.copyOf(domainViews), List.copyOf(candViews),
                DomainConfig.settings().max_party_size, personalBest, List.copyOf(lbViews)));
    }

    /** Handles a player's 3-pick-1 Endless Abyss blessing choice or cash-out decision. */
    public static void onBlessingPick(ServerPlayer player, DomainBlessingPayload.Pick pick) {
        if (player == null || pick == null || player.getServer() == null) return;
        DomainInstance inst = getByLevel(player.serverLevel());
        if (inst == null) {
            // No active domain instance: send empty Offer so any stale client blessing screen closes cleanly
            PacketDistributor.sendToPlayer(player, new DomainBlessingPayload.Offer(0, List.of(), false));
            return;
        }
        inst.handleBlessingPick(player.getServer(), player.serverLevel(), player,
                pick.clearedFloor(), pick.blessingId(), pick.cashOut());
    }

    /** Handles a launch request sent from the client's DomainLobbyScreen. */
    public static void onLobbyLaunch(ServerPlayer player, DomainLobbyPayload.LaunchRequest req) {
        if (player == null || req == null || req.gatePos() == null || isInDomain(player)) return;
        ServerLevel sl = player.serverLevel();
        // Verify chunk is loaded, gate block entity exists and is idle/armed, and player is within range
        if (!sl.isLoaded(req.gatePos())) return;
        if (player.distanceToSqr(req.gatePos().getX() + 0.5, req.gatePos().getY() + 0.5, req.gatePos().getZ() + 0.5) > 144.0) {
            return;
        }
        if (!(sl.getBlockEntity(req.gatePos()) instanceof DomainGateBlockEntity gateBe) || !gateBe.canAcceptLaunch()) {
            player.displayClientMessage(
                    Component.literal("秘境之门已失效或正在启动中，无法发起挑战。").withStyle(ChatFormatting.RED),
                    true);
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
     * Read-only pre-check executed on RightClickBlock BEFORE opening the reward chest:
     * verifies valid chest & ticket config and sufficient tickets WITHOUT deducting keys yet.
     */
    public static boolean canAffordLootTicket(ServerPlayer player, DomainInstance inst) {
        if (inst == null || inst.state() != DomainInstance.State.LOOTING) return true;
        if (inst.isQuasiSpectator(player.getUUID())) return false;
        if (inst.hasPaidTicket(player.getUUID())) return true;

        if (!isValidRewardChest(player.serverLevel(), inst, inst.rewardChestPos(), false)) {
            player.displayClientMessage(
                    Component.literal("战利品箱不存在或尚未就绪，未扣除秘钥。").withStyle(ChatFormatting.RED),
                    true);
            return false;
        }

        DomainConfig.DifficultyDef diff = inst.difficulty();
        String itemIdStr = (diff != null && diff.ticket_item != null && !diff.ticket_item.isBlank())
                ? diff.ticket_item : ("simcreative:domain_key_" + inst.tier());
        int required = (diff != null && diff.ticket_count > 0) ? diff.ticket_count : 1;

        ResourceLocation itemLoc = ResourceLocation.tryParse(itemIdStr);
        Item ticketItem = itemLoc == null ? Items.AIR : BuiltInRegistries.ITEM.get(itemLoc);
        if (ticketItem == Items.AIR) {
            SimCreativeMod.LOGGER.error("[Domain] Invalid ticket_item '{}' configured for domain '{}' tier {}; refusing chest unlock",
                    itemIdStr, inst.definition().id, inst.tier());
            player.displayClientMessage(
                    Component.literal("秘境秘钥配置无效（" + itemIdStr + "），已拒绝开启战利品箱。").withStyle(ChatFormatting.RED),
                    true);
            return false;
        }

        if (!player.isCreative()) {
            int available = countItem(player, ticketItem);
            if (available < required) {
                player.displayClientMessage(
                        Component.translatable("message.simcreative.domain.need_ticket",
                                required, ticketItem.getDescription()).withStyle(ChatFormatting.RED),
                        true);
                return false;
            }
        }
        return true;
    }

    /**
     * Commits ticket payment ONLY after PlayerContainerEvent.Open confirms the reward chest container opened.
     * Accepts firstOpenAuthorized=true so first-open Lootr conversion or vanilla lootTable consumption at the
     * exact moment of opening is not falsely rejected.
     */
    public static boolean commitLootTicketPayment(ServerPlayer player, DomainInstance inst, boolean firstOpenAuthorized) {
        if (inst == null || inst.state() != DomainInstance.State.LOOTING) return false;
        if (inst.isQuasiSpectator(player.getUUID())) return false;
        if (inst.hasPaidTicket(player.getUUID())) return true;
        if (!isValidRewardChest(player.serverLevel(), inst, inst.rewardChestPos(), firstOpenAuthorized)) return false;

        DomainConfig.DifficultyDef diff = inst.difficulty();
        String itemIdStr = (diff != null && diff.ticket_item != null && !diff.ticket_item.isBlank())
                ? diff.ticket_item : ("simcreative:domain_key_" + inst.tier());
        int required = (diff != null && diff.ticket_count > 0) ? diff.ticket_count : 1;
        ResourceLocation itemLoc = ResourceLocation.tryParse(itemIdStr);
        Item ticketItem = itemLoc == null ? Items.AIR : BuiltInRegistries.ITEM.get(itemLoc);
        if (ticketItem == Items.AIR) return false;

        boolean spent = false;
        if (!player.isCreative()) {
            if (countItem(player, ticketItem) < required) {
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

    /** Voluntary leave for one player; cleanly unlinks from participants so old instance cleanup cannot affect new runs. */
    public static boolean leaveDomain(ServerPlayer player) {
        MinecraftServer server = player.getServer();
        DomainInstance inst = getByLevel(player.serverLevel());
        if (server == null || inst == null) return false;

        inst.removeParticipantOnLeave(server, player);
        PLAYER_INSTANCE.remove(player.getUUID(), inst.dimensionKey());
        player.displayClientMessage(
                Component.translatable("message.simcreative.domain.left").withStyle(ChatFormatting.GRAY),
                true);

        if (inst.participants().isEmpty() || countPresentPlayers(server, inst) == 0) {
            destroyInstance(server, inst, null);
        } else if (inst.areAllOnlineParticipantsDown(server) && inst.state() == DomainInstance.State.FIGHTING) {
            failAndDestroy(server, inst, Component.translatable("message.simcreative.domain.party_wiped")
                    .withStyle(ChatFormatting.RED));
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
                Component msg = inst.isSpawnFailed()
                        ? Component.literal("秘境实体生成异常，已安全退出并重置副本。").withStyle(ChatFormatting.RED)
                        : (inst.isTimedOut()
                                ? Component.translatable("message.simcreative.domain.timeout").withStyle(ChatFormatting.RED)
                                : (inst.state() == DomainInstance.State.CLOSING
                                        ? Component.translatable("message.simcreative.domain.closed").withStyle(ChatFormatting.GRAY)
                                        : null));
                destroyInstance(server, inst, msg);
            }
        }
    }

    public static void onPlayerLogout(ServerPlayer player) {
        MinecraftServer server = player.getServer();
        DomainInstance inst = getByPlayer(player.getUUID());
        if (inst == null) {
            if (!DomainDimensionManager.isDomainLevel(player.serverLevel())) {
                DomainBlessing.clearDomainEffects(player);
            }
            return;
        }
        inst.removeDisconnectedParticipant(server, player);
        PLAYER_INSTANCE.remove(player.getUUID(), inst.dimensionKey());

        if (server != null) {
            if (inst.participants().isEmpty() || countPresentPlayers(server, inst) == 0) {
                destroyInstance(server, inst, null);
            } else if (inst.state() == DomainInstance.State.FIGHTING && inst.areAllOnlineParticipantsDown(server)) {
                failAndDestroy(server, inst, Component.translatable("message.simcreative.domain.party_wiped")
                        .withStyle(ChatFormatting.RED));
            }
        }
    }

    public static void onPlayerLogin(ServerPlayer player) {
        MinecraftServer server = player.getServer();
        if (server == null) return;
        DomainReturnData returnData = DomainReturnData.get(server);
        DomainInstance.ReturnPoint pending = returnData.getPoint(player.getUUID());
        boolean insideDynamic = DomainDimensionManager.isDomainLevel(player.serverLevel());
        DomainInstance linked = getByPlayer(player.getUUID());
        boolean activeMemberHere = insideDynamic && linked != null
                && linked.dimensionKey().equals(player.serverLevel().dimension())
                && linked.isParticipant(player.getUUID());

        if (insideDynamic && !activeMemberHere) {
            restoreToSafeBase(server, player, pending, true);
            returnData.remove(player.getUUID());
            EndlessRecordData.get(server).deliverPendingRewards(player);
        } else if (!insideDynamic) {
            if (pending != null) {
                // Server may have deleted the ephemeral dimension on restart and dropped player at Overworld spawn:
                // restore their pre-domain state & return point BEFORE removing the persisted record.
                restoreToSafeBase(server, player, pending, true);
                returnData.remove(player.getUUID());
            } else {
                // Normal non-domain login without pending return record: NEVER call restorePlayerDomainState/AbilityEngine.resync
                DomainBlessing.clearDomainEffects(player);
            }
            EndlessRecordData.get(server).deliverPendingRewards(player);
        }
    }

    public static void shutdownAll(MinecraftServer server) {
        if (server == null) return;
        for (DomainInstance inst : new ArrayList<>(BY_DIMENSION.values())) {
            destroyInstance(server, inst, null);
        }
        BY_DIMENSION.clear();
        PLAYER_INSTANCE.clear();
        DomainPartyHelper.clearAll();
    }

    private static void destroyInstance(MinecraftServer server, DomainInstance inst, Component reason) {
        if (inst == null) return;
        BY_DIMENSION.remove(inst.dimensionKey(), inst);
        DomainReturnData returnData = DomainReturnData.get(server);
        for (UUID id : new ArrayList<>(inst.participants())) {
            PLAYER_INSTANCE.remove(id, inst.dimensionKey());
            ServerPlayer online = server.getPlayerList().getPlayer(id);
            if (online == null && !PLAYER_INSTANCE.containsKey(id)) {
                DomainInstance.ReturnPoint rp = inst.returnPoint(id);
                if (rp != null) returnData.put(id, rp);
            }
        }
        inst.evacuateAll(server, reason);
        DomainDimensionManager.destroyAndUnload(server, inst.dimensionKey());
    }

    private static void restoreToSafeBase(MinecraftServer server, ServerPlayer player,
                                          DomainInstance.ReturnPoint rp, boolean teleport) {
        DomainBlessing.clearDomainEffects(player);
        DomainInstance.restorePlayerDomainState(player, rp, false);
        if (!teleport) return;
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

    /**
     * Strictly verifies that pos is the instance's authorized reward chest with strict Lootr/non-Lootr isolation:
     * - When Lootr is installed: ONLY accepts a real Lootr container MenuProvider at pos carrying REWARD_LOOT_TABLE;
     *   NEVER accepts an unconverted vanilla chest (eliminating pre-conversion table consumption).
     * - When Lootr is absent: ONLY accepts vanilla Blocks.CHEST at pos carrying REWARD_LOOT_TABLE, or null lootTable
     *   strictly during the same-tick first-open commit window / after a paid participant has already opened it.
     */
    public static boolean isValidRewardChest(ServerLevel level, DomainInstance inst, BlockPos pos,
                                             boolean allowConsumedTableOnFirstOpen) {
        if (level == null || inst == null || pos == null) return false;
        if (!pos.equals(inst.rewardChestPos()) || !level.isLoaded(pos)) return false;
        net.minecraft.world.level.block.state.BlockState state = level.getBlockState(pos);
        net.minecraft.world.level.block.entity.BlockEntity be = level.getBlockEntity(pos);
        if (be == null) return false;

        boolean lootrLoaded = net.neoforged.fml.ModList.get().isLoaded("lootr");
        ResourceLocation blockId = BuiltInRegistries.BLOCK.getKey(state.getBlock());
        if (lootrLoaded) {
            if (blockId == null || !"lootr".equals(blockId.getNamespace())) {
                return false;
            }
            String path = blockId.getPath();
            boolean isContainerBlock = path.contains("chest") || path.contains("barrel") || path.contains("shulker");
            if (!isContainerBlock || !(be instanceof net.minecraft.world.MenuProvider)) {
                return false;
            }
            if (!hasExpectedLootrRewardTable(be)) {
                return false;
            }
            UUID expectedUuid = resolveExpectedRewardChestUuid(level, inst, be);
            if (expectedUuid == null) {
                return false;
            }
            Object beUuid = invokeNoArg(be, "getInfoUUID");
            return (beUuid instanceof UUID u) && expectedUuid.equals(u);
        }

        // No-Lootr fallback branch (strictly unreachable when Lootr is installed)
        if (state.is(net.minecraft.world.level.block.Blocks.CHEST)
                && be instanceof net.minecraft.world.level.block.entity.RandomizableContainerBlockEntity rc) {
            if (DomainInstance.REWARD_LOOT_TABLE.equals(rc.getLootTable())) {
                return true;
            }
            if (allowConsumedTableOnFirstOpen && rc.getLootTable() == null) {
                return true;
            }
            return inst.hasAnyPaidTicket();
        }
        return false;
    }

    /**
     * Strictly verifies that an actually opened AbstractContainerMenu originates specifically from this
     * instance's reward chest at (inst.rewardChestPos(), inst.dimensionKey(), inst.rewardChestUuid()):
     * - Vanilla/BE chest: Container is a BlockEntity at exact chestPos & level.
     * - Lootr mdg-1.21.1 per-player chest: inspects official public LootrInventory.getInfo() -> ILootrInfo
     *   getInfoPos(), getInfoDimension(), and getInfoUUID() with ZERO broad fallback and ZERO null-UUID bypass.
     */
    public static boolean isMenuFromRewardChest(ServerPlayer player,
                                                net.minecraft.world.inventory.AbstractContainerMenu menu,
                                                DomainInstance inst) {
        if (player == null || menu == null || inst == null) return false;
        ServerLevel sl = player.serverLevel();
        BlockPos chestPos = inst.rewardChestPos();
        ResourceKey<Level> expectedDim = inst.dimensionKey();
        if (!sl.dimension().equals(expectedDim)) return false;

        if (menu instanceof net.minecraft.world.inventory.ChestMenu chestMenu) {
            net.minecraft.world.Container container = chestMenu.getContainer();
            if (container instanceof net.minecraft.world.level.block.entity.BlockEntity be) {
                return be.getLevel() == sl && chestPos.equals(be.getBlockPos());
            }
            if (container instanceof net.minecraft.world.CompoundContainer) {
                return false; // Domain reward chest is always a single chest
            }
            return matchesLootrInfo(sl, inst, container, chestPos, expectedDim);
        }

        return matchesLootrInfo(sl, inst, menu, chestPos, expectedDim);
    }

    /**
     * Reflects Lootr mdg-1.21.1-1.11.38.127 official public LootrInventory.getInfo() -> ILootrInfo
     * (getInfoPos() + getInfoDimension() + getInfoUUID()) with zero loose fallback and strict non-null UUID equality.
     */
    private static boolean matchesLootrInfo(ServerLevel sl, DomainInstance inst, Object obj,
                                            BlockPos expectedPos, ResourceKey<Level> expectedDim) {
        if (obj == null) return false;
        Object info = invokeNoArg(obj, "getInfo");
        if (info == null) {
            // If obj is a custom menu wrapping a LootrInventory, check its underlying container's getInfo()
            Object wrapped = invokeNoArg(obj, "getContainer");
            if (wrapped != null && wrapped != obj) {
                info = invokeNoArg(wrapped, "getInfo");
            }
        }
        if (info == null) return false;

        Object posObj = invokeNoArg(info, "getInfoPos");
        if (!(posObj instanceof BlockPos bp) || !expectedPos.equals(bp)) {
            return false;
        }
        Object dimObj = invokeNoArg(info, "getInfoDimension");
        boolean dimMatches = false;
        if (dimObj instanceof ResourceKey<?> rk) {
            dimMatches = expectedDim.equals(rk);
        } else if (dimObj instanceof ResourceLocation rl) {
            dimMatches = expectedDim.location().equals(rl);
        }
        if (!dimMatches) {
            return false;
        }
        Object uuidObj = invokeNoArg(info, "getInfoUUID");
        if (!(uuidObj instanceof UUID actualUuid)) {
            return false;
        }
        net.minecraft.world.level.block.entity.BlockEntity be = sl.isLoaded(expectedPos) ? sl.getBlockEntity(expectedPos) : null;
        UUID expectedUuid = resolveExpectedRewardChestUuid(sl, inst, be);
        if (expectedUuid == null) {
            return false;
        }
        return expectedUuid.equals(actualUuid);
    }

    private static boolean hasExpectedLootrRewardTable(net.minecraft.world.level.block.entity.BlockEntity be) {
        if (be == null) return false;
        if (be instanceof net.minecraft.world.RandomizableContainer rc && rc.getLootTable() != null) {
            return DomainInstance.REWARD_LOOT_TABLE.equals(rc.getLootTable());
        }
        Object infoTable = invokeNoArg(be, "getInfoLootTable");
        if (infoTable != null) {
            return DomainInstance.REWARD_LOOT_TABLE.equals(infoTable);
        }
        // Strictly reject Lootr containers when neither loot table source is present
        return false;
    }

    /**
     * Returns the instance's recorded Lootr chest UUID, attempting a single recovery lookup from the
     * authorized reward chest BlockEntity if it was initially null; logs an explicit error and returns
     * null (causing validation to reject) if no valid UUID can be obtained.
     */
    private static UUID resolveExpectedRewardChestUuid(ServerLevel level, DomainInstance inst,
                                                       net.minecraft.world.level.block.entity.BlockEntity be) {
        UUID recorded = inst.rewardChestUuid();
        if (recorded != null) return recorded;

        if (be != null && hasExpectedLootrRewardTable(be)) {
            Object beUuid = invokeNoArg(be, "getInfoUUID");
            if (beUuid instanceof UUID recovered) {
                inst.setRewardChestUuid(recovered);
                return recovered;
            }
        }
        SimCreativeMod.LOGGER.error("[Domain] Missing/unresolvable Lootr getInfoUUID() for reward chest at {} in {}; refusing chest validation",
                inst.rewardChestPos(), inst.dimensionKey().location());
        return null;
    }

    private static Object invokeNoArg(Object target, String methodName) {
        try {
            return target.getClass().getMethod(methodName).invoke(target);
        } catch (Throwable ignored) {
            return null;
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
