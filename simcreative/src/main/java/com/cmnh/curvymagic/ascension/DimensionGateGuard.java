package com.cmnh.curvymagic.ascension;

import com.cmnh.curvymagic.CurvyMagicMod;
import dev.simcreative.domain.DomainDimensionManager;
import dev.simcreative.domain.DomainInstance;
import dev.simcreative.domain.DomainManager;
import dev.simcreative.domain.DomainReturnData;
import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.lang.reflect.Proxy;
import java.util.ArrayDeque;
import java.util.Deque;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import java.util.function.Consumer;
import javax.annotation.Nullable;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.GlobalPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.Tag;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LevelAccessor;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.phys.AABB;
import net.neoforged.bus.api.Event;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.ICancellableEvent;
import net.neoforged.fml.ModList;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.entity.EntityEvent;
import net.neoforged.neoforge.event.entity.EntityTravelToDimensionEvent;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.event.entity.player.PlayerInteractEvent;
import net.neoforged.neoforge.event.entity.player.PlayerSetSpawnEvent;
import net.neoforged.neoforge.event.level.BlockEvent;
import net.neoforged.neoforge.event.server.ServerStoppingEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent;

/**
 * Global cross-dimension gate and teleport guard (spec 11.2 section 7).
 *
 * <p>Intercepts unlicensed portals, cross-dimension block/item triggers, dimension transfers,
 * non-Overworld respawn anchors/beds, and optional third-party teleport events before resource
 * deduction while preserving same-dimension mechanics, unmanned logistics, PortalTransform curtains
 * ({@code cmnh:astral_rift}, {@code cmnh:wanji_starlight_portal}), and verified 4A Astral Domain
 * round-trips.</p>
 */
public final class DimensionGateGuard {
    public static final String OVERWORLD_DIM = AscensionConstants.OVERWORLD_DIMENSION;
    public static final String AE2_SPATIAL_STORAGE_DIM = "ae2:spatial_storage";
    public static final String IRONS_POCKET_DIM = "irons_spellbooks:pocket_dimension";
    public static final String NEOVITAE_DUNGEON_DIM = "neovitae:dungeon";
    public static final String ASTRAL_RIFT_DIM = "cmnh:astral_rift";
    public static final String WANJI_PORTAL_DIM = "cmnh:wanji_starlight_portal";
    public static final String DOMAIN_DIM_PREFIX = "simcreative:domain_inst_";

    public static final String MSG_USE_STATION = "跨维航行须经维度飞升基站启动";
    public static final String MSG_NETHER_PORTAL_BLOCKED = "下界传送门已封闭，跨维航行须经维度飞升基站启动";
    public static final String MSG_END_PORTAL_BLOCKED = "末地传送门已封闭，请通过维度飞升基站前往末地";
    public static final String MSG_SPATIAL_RIFT_BLOCKED = "跨维空间裂隙已封闭，请使用前坛血魔法保底配方与维度飞升基站";
    public static final String MSG_POCKET_PORTAL_BLOCKED = "口袋维度传送门已封闭，跨维航行须经维度飞升基站启动";
    public static final String MSG_POCKET_SPELL_BLOCKED = "口袋维度法术已封闭，跨维航行须经维度飞升基站启动";
    public static final String MSG_WARP_BLOCKED = "跨维折跃已封闭，跨维航行须经维度飞升基站启动";
    public static final String MSG_TELEPORT_BLOCKED = "跨维传送已封闭，跨维航行须经维度飞升基站启动";
    public static final String MSG_SPATIAL_LIVING_BLOCKED = "空间存储禁止承载活体与玩家";
    public static final String MSG_POCKET_RESCUED = "检测到滞留口袋维度，已安全撤回主世界";
    public static final String MSG_CROSS_DIM_SPAWN_BLOCKED = "异维重生点已禁用，请使用主世界床铺与维度飞升基站";
    public static final String MSG_RESPAWN_RESET_OVERWORLD = "异维重生已重置为主世界出生点";

    private static final long MESSAGE_COOLDOWN_MS = 2_000L;
    private static final int POCKET_RESCUE_SCAN_INTERVAL_TICKS = 20;
    private static final double TELEPOSER_LIVING_SCAN_RADIUS = 4.5;

    private static final String BLOCK_END_PORTAL_FRAME = "minecraft:end_portal_frame";
    private static final String ITEM_ENDER_EYE = "minecraft:ender_eye";
    private static final String BLOCK_NEOVITAE_SPATIAL_RIFT = "neovitae:spatial_rift";
    private static final String BLOCK_NEOVITAE_TELEPOSER = "neovitae:teleposer";
    private static final String BLOCK_IRONS_POCKET_FRAME = "irons_spellbooks:pocket_dimension_portal_frame";
    private static final String BLOCK_ARS_PORTAL = "ars_nouveau:portal";

    private static final Set<String> ARS_WARP_SCROLL_ITEMS = Set.of(
        "ars_nouveau:warp_scroll",
        "ars_nouveau:stabilized_warp_scroll"
    );

    private static final Set<String> NEOVITAE_FOCUS_ITEMS = Set.of(
        "neovitae:teleposition_focus",
        "neovitae:enhanced_teleposition_focus",
        "neovitae:reinforced_teleposition_focus",
        "neovitae:demonic_teleposition_focus"
    );

    private static final Map<UUID, Long> LAST_MESSAGE_MS = new ConcurrentHashMap<>();
    private static volatile boolean registered = false;

    private DimensionGateGuard() {}

    // -------------------------------------------------------------------------
    // Pure Offline Decision Logic (directly testable without MinecraftServer)
    // -------------------------------------------------------------------------

    /**
     * Pure deterministic gate decision for cross-dimension entity travel.
     *
     * <p>Exposed for offline regression testing (Stage 5 {@code M11RegressionTest}).</p>
     *
     * @param fromDim source dimension ID (e.g. {@code "minecraft:overworld"})
     * @param toDim destination dimension ID
     * @param isLivingOrPlayer {@code true} if the entity or any member of its riding tree is a
     *     {@link Player} or {@link LivingEntity}
     * @param hasVoyageTicket {@code true} if the entity/riding tree holds an exact one-time
     *     transfer authorization ticket from {@link AscensionFlightService}
     * @param isVerifiedDomainMember {@code true} only if read-only verification against
     *     {@link DomainManager}/{@link DomainReturnData} confirmed active 4A Astral Domain
     *     membership for this player
     * @return {@code true} if travel is permitted; {@code false} if it must be canceled
     */
    public static boolean shouldAllowDimensionTravel(
        @Nullable String fromDim,
        @Nullable String toDim,
        boolean isLivingOrPlayer,
        boolean hasVoyageTicket,
        boolean isVerifiedDomainMember
    ) {
        if (fromDim == null || toDim == null || fromDim.isEmpty() || toDim.isEmpty()) {
            return false;
        }
        // 1. Same-dimension travel is always preserved.
        if (fromDim.equals(toDim)) {
            return true;
        }
        // 2. Spatial storage strictly blocks players and living entities in both directions
        //    while leaving non-living spatial transfers untouched.
        if (AE2_SPATIAL_STORAGE_DIM.equals(toDim) || AE2_SPATIAL_STORAGE_DIM.equals(fromDim)) {
            return !isLivingOrPlayer;
        }
        // 3. Pure non-living / unmanned logistics entities (PortalTransform item curtains,
        //    unmanned Create trains/cargo) are preserved.
        if (!isLivingOrPlayer) {
            return true;
        }
        // 4. Pocket dimension entry is always blocked for players and living entities.
        if (IRONS_POCKET_DIM.equals(toDim)) {
            return false;
        }
        // 5. Authorized one-time voyage/return/rescue transfer ticket.
        if (hasVoyageTicket) {
            return true;
        }
        // 6. Controlled 4A Astral Domain round-trip strictly between Overworld and a registered
        //    simcreative:domain_inst_* instance for a verified member (never blind prefix allow).
        if (isVerifiedDomainMember && isOverworldDomainRoundTrip(fromDim, toDim)) {
            return true;
        }
        // 7. Fail-closed for all other unlicensed cross-dimension living/player travel.
        return false;
    }

    public static boolean isDomainInstanceDimId(@Nullable String dimId) {
        return dimId != null && dimId.startsWith(DOMAIN_DIM_PREFIX) && dimId.length() > DOMAIN_DIM_PREFIX.length();
    }

    public static boolean isOverworldDomainRoundTrip(@Nullable String fromDim, @Nullable String toDim) {
        if (fromDim == null || toDim == null) return false;
        return (OVERWORLD_DIM.equals(fromDim) && isDomainInstanceDimId(toDim))
            || (isDomainInstanceDimId(fromDim) && OVERWORLD_DIM.equals(toDim));
    }

    // -------------------------------------------------------------------------
    // Registration
    // -------------------------------------------------------------------------

    public static void registerEvents() {
        if (registered) return;
        registered = true;

        NeoForge.EVENT_BUS.addListener(EventPriority.HIGHEST, false, BlockEvent.PortalSpawnEvent.class, DimensionGateGuard::onPortalSpawn);
        NeoForge.EVENT_BUS.addListener(EventPriority.HIGHEST, false, PlayerInteractEvent.RightClickBlock.class, DimensionGateGuard::onRightClickBlock);
        NeoForge.EVENT_BUS.addListener(EventPriority.HIGHEST, false, PlayerInteractEvent.RightClickItem.class, DimensionGateGuard::onRightClickItem);
        NeoForge.EVENT_BUS.addListener(EventPriority.HIGHEST, false, EntityTravelToDimensionEvent.class, DimensionGateGuard::onEntityTravelToDimension);
        NeoForge.EVENT_BUS.addListener(EventPriority.HIGHEST, false, PlayerSetSpawnEvent.class, DimensionGateGuard::onPlayerSetSpawn);
        NeoForge.EVENT_BUS.addListener(PlayerEvent.PlayerLoggedInEvent.class, DimensionGateGuard::onPlayerLoggedIn);
        NeoForge.EVENT_BUS.addListener(PlayerEvent.PlayerRespawnEvent.class, DimensionGateGuard::onPlayerRespawn);
        NeoForge.EVENT_BUS.addListener(ServerTickEvent.Post.class, DimensionGateGuard::onServerTickPost);
        NeoForge.EVENT_BUS.addListener(ServerStoppingEvent.class, e -> LAST_MESSAGE_MS.clear());

        ModList modList = ModList.get();
        if (modList != null) {
            if (modList.isLoaded("mekanism")) {
                MekanismTeleportHook.register();
            }
            if (modList.isLoaded("irons_spellbooks")) {
                IronsSpellbooksHook.register();
            }
            if (modList.isLoaded("ftbessentials")) {
                FtbEssentialsHook.register();
            }
        }
    }

    // -------------------------------------------------------------------------
    // Core NeoForge Event Handlers
    // -------------------------------------------------------------------------

    private static void onPortalSpawn(BlockEvent.PortalSpawnEvent event) {
        event.setCanceled(true);
        LevelAccessor accessor = event.getLevel();
        if (accessor instanceof ServerLevel serverLevel) {
            BlockPos pos = event.getPos();
            AABB box = new AABB(pos).inflate(8.0);
            for (ServerPlayer player : serverLevel.getEntitiesOfClass(ServerPlayer.class, box)) {
                notifyPlayerThrottled(player, MSG_NETHER_PORTAL_BLOCKED);
            }
        }
    }

    private static void onRightClickBlock(PlayerInteractEvent.RightClickBlock event) {
        Level level = event.getLevel();
        BlockPos pos = event.getPos();
        BlockState state = level.getBlockState(pos);
        ResourceLocation blockKey = BuiltInRegistries.BLOCK.getKey(state.getBlock());
        if (blockKey == null) return;
        String blockId = blockKey.toString();

        ItemStack held = event.getItemStack();
        String itemId = getItemId(held);
        Player player = event.getEntity();
        String currentDim = level.dimension().location().toString();

        // 1. Block inserting Eye of Ender into End Portal Frame without consuming the eye.
        //    Crafting, throwing in air, and End Portal Frame block recipes stay intact.
        if (BLOCK_END_PORTAL_FRAME.equals(blockId) && ITEM_ENDER_EYE.equals(itemId)) {
            cancelBlockInteraction(event, player, MSG_END_PORTAL_BLOCKED);
            return;
        }

        // 2. Block NeoVitae passenger Spatial Rift before cost deduction.
        if (BLOCK_NEOVITAE_SPATIAL_RIFT.equals(blockId)) {
            cancelBlockInteraction(event, player, MSG_SPATIAL_RIFT_BLOCKED);
            return;
        }

        // 3. Block Iron's Spellbooks Pocket Dimension Portal Frame before activation.
        if (BLOCK_IRONS_POCKET_FRAME.equals(blockId)) {
            cancelBlockInteraction(event, player, MSG_POCKET_PORTAL_BLOCKED);
            return;
        }

        // 4. Block cross-dimension Ars Nouveau portal / warp scroll interaction while preserving same-dim warps.
        if (BLOCK_ARS_PORTAL.equals(blockId) || isCrossDimWarpScroll(level, held, itemId, currentDim)) {
            if (BLOCK_ARS_PORTAL.equals(blockId)) {
                String portalTargetDim = extractTargetDimFromBlockEntity(level, pos);
                if (portalTargetDim != null && !currentDim.equals(portalTargetDim)) {
                    cancelBlockInteraction(event, player, MSG_WARP_BLOCKED);
                    return;
                }
                if (isCrossDimWarpScroll(level, held, itemId, currentDim)) {
                    cancelBlockInteraction(event, player, MSG_WARP_BLOCKED);
                    return;
                }
            } else if (isArsPortalFrameCandidate(blockId)) {
                cancelBlockInteraction(event, player, MSG_WARP_BLOCKED);
                return;
            }
        }

        // 5. Block NeoVitae Teleposer when targeting another dimension with players/living entities in range.
        if (BLOCK_NEOVITAE_TELEPOSER.equals(blockId)) {
            String targetDim = extractTargetDimFromBlockEntity(level, pos);
            if (targetDim == null && NEOVITAE_FOCUS_ITEMS.contains(itemId)) {
                targetDim = extractTargetDimFromItem(level, held);
            }
            if (targetDim != null && !currentDim.equals(targetDim)) {
                boolean hasLivingNearby = hasLivingInTeleposerArea(level, pos) || NEOVITAE_FOCUS_ITEMS.contains(itemId);
                if (hasLivingNearby) {
                    cancelBlockInteraction(event, player, MSG_TELEPORT_BLOCKED);
                }
            }
        }
    }

    private static void onRightClickItem(PlayerInteractEvent.RightClickItem event) {
        Level level = event.getLevel();
        ItemStack held = event.getItemStack();
        String itemId = getItemId(held);
        if (!ARS_WARP_SCROLL_ITEMS.contains(itemId)) return;

        String currentDim = level.dimension().location().toString();
        if (isCrossDimWarpScroll(level, held, itemId, currentDim)) {
            event.setCanceled(true);
            event.setCancellationResult(InteractionResult.FAIL);
            notifyPlayerThrottled(event.getEntity(), MSG_WARP_BLOCKED);
        }
    }

    private static void onEntityTravelToDimension(EntityTravelToDimensionEvent event) {
        Entity entity = event.getEntity();
        if (entity == null || entity.level().isClientSide()) return;

        String fromDim = entity.level().dimension().location().toString();
        String toDim = event.getDimension().location().toString();
        if (fromDim.equals(toDim)) return;

        boolean isLivingOrPlayer = hasLivingOrPlayerInTree(entity);
        if (!isLivingOrPlayer) {
            // Preserve unmanned logistics, non-living spatial storage transfers, and PortalTransform
            // ItemEntity transmutation curtains (cmnh:astral_rift / cmnh:wanji_starlight_portal).
            if (!shouldAllowDimensionTravel(fromDim, toDim, false, false, false)) {
                event.setCanceled(true);
            }
            return;
        }

        // Spatial storage strictly forbids living entities and players (never consume a ticket for it).
        if (AE2_SPATIAL_STORAGE_DIM.equals(toDim) || AE2_SPATIAL_STORAGE_DIM.equals(fromDim)) {
            event.setCanceled(true);
            notifyPlayersInTree(entity, MSG_SPATIAL_LIVING_BLOCKED);
            return;
        }

        // Pocket dimension entry is strictly blocked for living entities and players.
        if (IRONS_POCKET_DIM.equals(toDim)) {
            event.setCanceled(true);
            notifyPlayersInTree(entity, MSG_POCKET_PORTAL_BLOCKED);
            return;
        }

        // Check one-time exact transfer ticket on this entity (consume) or riding-tree partner (peek).
        boolean hasTicket = consumeOrPeekTreeTicket(entity, toDim);
        boolean verifiedDomainMember = !hasTicket && isVerifiedDomainMemberTravel(entity, fromDim, toDim);

        if (!shouldAllowDimensionTravel(fromDim, toDim, true, hasTicket, verifiedDomainMember)) {
            event.setCanceled(true);
            notifyPlayersInTree(entity, MSG_USE_STATION);
        }
    }

    private static void onPlayerSetSpawn(PlayerSetSpawnEvent event) {
        ResourceKey<Level> spawnDim = event.getSpawnLevel();
        if (spawnDim == null || Level.OVERWORLD.equals(spawnDim)) return;
        if (event.getNewSpawn() == null) return;
        // Allow explicit forced command overrides while blocking beds/respawn anchors in foreign dimensions.
        if (event.isForced()) return;

        event.setCanceled(true);
        notifyPlayerThrottled(event.getEntity(), MSG_CROSS_DIM_SPAWN_BLOCKED);
    }

    private static void onPlayerLoggedIn(PlayerEvent.PlayerLoggedInEvent event) {
        if (!(event.getEntity() instanceof ServerPlayer player)) return;
        String dimId = player.serverLevel().dimension().location().toString();
        if (IRONS_POCKET_DIM.equals(dimId)) {
            rescueStrandedPocketPlayer(player);
        }
    }

    private static void onPlayerRespawn(PlayerEvent.PlayerRespawnEvent event) {
        if (event.isEndConquered()) return;
        if (!(event.getEntity() instanceof ServerPlayer player)) return;
        String dimId = player.serverLevel().dimension().location().toString();
        if (!OVERWORLD_DIM.equals(dimId) && !isDomainInstanceDimId(dimId)) {
            // Foreign-dimension respawn fallback to Overworld spawn to prevent free cross-dim respawn bypass.
            player.setRespawnPosition(Level.OVERWORLD, null, 0.0F, false, false);
            teleportPlayerToOverworldSafeSpawn(player, MSG_RESPAWN_RESET_OVERWORLD);
        }
    }

    private static void onServerTickPost(ServerTickEvent.Post event) {
        MinecraftServer server = event.getServer();
        if (server == null) return;
        if (server.getTickCount() % POCKET_RESCUE_SCAN_INTERVAL_TICKS != 0) return;

        List<ServerPlayer> players = server.getPlayerList().getPlayers();
        for (int i = 0; i < players.size(); i++) {
            ServerPlayer player = players.get(i);
            if (player == null || !player.isAlive() || player.isRemoved()) continue;
            if (IRONS_POCKET_DIM.equals(player.serverLevel().dimension().location().toString())) {
                rescueStrandedPocketPlayer(player);
            }
        }
    }

    // -------------------------------------------------------------------------
    // Verified 4A Astral Domain Read-Only Check (Zero Blind Prefix Allow)
    // -------------------------------------------------------------------------

    private static boolean isVerifiedDomainMemberTravel(Entity entity, String fromDim, String toDim) {
        if (!isOverworldDomainRoundTrip(fromDim, toDim)) return false;
        if (!(entity instanceof ServerPlayer player)) return false;
        MinecraftServer server = player.getServer();
        if (server == null) return false;

        UUID playerId = player.getUUID();
        DomainReturnData returnData = DomainReturnData.get(server);
        DomainInstance.ReturnPoint returnPoint = returnData.getPoint(playerId);
        boolean hasOverworldReturn = returnPoint != null && Level.OVERWORLD.equals(returnPoint.dimension());

        // Entry: Overworld -> simcreative:domain_inst_*
        if (OVERWORLD_DIM.equals(fromDim) && isDomainInstanceDimId(toDim)) {
            DomainInstance active = DomainManager.getByPlayer(playerId);
            if (active == null) return false;
            if (!toDim.equals(active.dimensionKey().location().toString())) return false;
            return active.isParticipant(playerId) && hasOverworldReturn;
        }

        // Exit: simcreative:domain_inst_* -> Overworld
        if (isDomainInstanceDimId(fromDim) && OVERWORLD_DIM.equals(toDim)) {
            if (!DomainDimensionManager.isDomainLevel(player.serverLevel())) return false;
            if (hasOverworldReturn) return true;
            DomainInstance active = DomainManager.getByLevel(player.serverLevel());
            return active != null && active.isParticipant(playerId);
        }

        return false;
    }

    // -------------------------------------------------------------------------
    // Stranded Pocket Dimension & Foreign Respawn Safe Rescue
    // -------------------------------------------------------------------------

    private static void rescueStrandedPocketPlayer(ServerPlayer player) {
        teleportPlayerToOverworldSafeSpawn(player, MSG_POCKET_RESCUED);
    }

    private static void teleportPlayerToOverworldSafeSpawn(ServerPlayer player, String message) {
        MinecraftServer server = player.getServer();
        if (server == null) return;
        ServerLevel overworld = server.overworld();
        if (overworld == null) return;

        BlockPos targetPos = null;
        if (Level.OVERWORLD.equals(player.getRespawnDimension())) {
            BlockPos respawn = player.getRespawnPosition();
            if (respawn != null) {
                targetPos = respawn;
            }
        }
        if (targetPos == null) {
            targetPos = overworld.getSharedSpawnPos();
        }

        int surfaceY = overworld.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, targetPos.getX(), targetPos.getZ());
        int safeY = Math.max(overworld.getMinBuildHeight() + 2, Math.max(targetPos.getY(), surfaceY));
        double destX = targetPos.getX() + 0.5;
        double destY = safeY + 0.1;
        double destZ = targetPos.getZ() + 0.5;

        if (player.isPassenger()) {
            player.stopRiding();
        }
        player.fallDistance = 0.0F;

        // Authorize exact one-time transfer back to Overworld (never grants destination actual-visit).
        AscensionFlightService.authorizeOneTimeTransfer(player.getUUID(), OVERWORLD_DIM);
        player.teleportTo(overworld, destX, destY, destZ, player.getYRot(), player.getXRot());
        notifyPlayerThrottled(player, message);
    }

    // -------------------------------------------------------------------------
    // Riding Tree, Ticket, NBT & Notification Helpers
    // -------------------------------------------------------------------------

    private static boolean hasLivingOrPlayerInTree(Entity entity) {
        Entity root = entity.getRootVehicle();
        Deque<Entity> queue = new ArrayDeque<>();
        Set<UUID> visited = new HashSet<>();
        queue.add(root);
        visited.add(root.getUUID());
        if (visited.add(entity.getUUID())) {
            queue.add(entity);
        }
        while (!queue.isEmpty()) {
            Entity cur = queue.poll();
            if (cur instanceof Player || cur instanceof LivingEntity) {
                return true;
            }
            for (Entity passenger : cur.getPassengers()) {
                if (passenger != null && visited.add(passenger.getUUID())) {
                    queue.add(passenger);
                }
            }
        }
        return false;
    }

    private static boolean consumeOrPeekTreeTicket(Entity entity, String targetDim) {
        if (AscensionFlightService.consumeAuthorizedTransferTicket(entity.getUUID(), targetDim)) {
            return true;
        }
        Entity root = entity.getRootVehicle();
        Deque<Entity> queue = new ArrayDeque<>();
        Set<UUID> visited = new HashSet<>();
        queue.add(root);
        visited.add(root.getUUID());
        while (!queue.isEmpty()) {
            Entity cur = queue.poll();
            if (!cur.getUUID().equals(entity.getUUID())
                && AscensionFlightService.hasAuthorizedTransferTicket(cur.getUUID(), targetDim)) {
                return true;
            }
            for (Entity passenger : cur.getPassengers()) {
                if (passenger != null && visited.add(passenger.getUUID())) {
                    queue.add(passenger);
                }
            }
        }
        return false;
    }

    private static boolean peekTreeTicket(Entity entity, String targetDim) {
        Entity root = entity.getRootVehicle();
        Deque<Entity> queue = new ArrayDeque<>();
        Set<UUID> visited = new HashSet<>();
        queue.add(root);
        visited.add(root.getUUID());
        if (visited.add(entity.getUUID())) {
            queue.add(entity);
        }
        while (!queue.isEmpty()) {
            Entity cur = queue.poll();
            if (AscensionFlightService.hasAuthorizedTransferTicket(cur.getUUID(), targetDim)) {
                return true;
            }
            for (Entity passenger : cur.getPassengers()) {
                if (passenger != null && visited.add(passenger.getUUID())) {
                    queue.add(passenger);
                }
            }
        }
        return false;
    }

    private static void notifyPlayersInTree(Entity entity, String message) {
        if (entity instanceof Player directPlayer) {
            notifyPlayerThrottled(directPlayer, message);
        }
        Entity root = entity.getRootVehicle();
        Deque<Entity> queue = new ArrayDeque<>();
        Set<UUID> visited = new HashSet<>();
        queue.add(root);
        visited.add(root.getUUID());
        while (!queue.isEmpty()) {
            Entity cur = queue.poll();
            if (cur instanceof Player p) {
                notifyPlayerThrottled(p, message);
            }
            for (Entity passenger : cur.getPassengers()) {
                if (passenger != null && visited.add(passenger.getUUID())) {
                    queue.add(passenger);
                }
            }
        }
    }

    private static void cancelBlockInteraction(PlayerInteractEvent.RightClickBlock event, @Nullable Player player, String message) {
        event.setCanceled(true);
        event.setCancellationResult(InteractionResult.FAIL);
        notifyPlayerThrottled(player, message);
    }

    private static void notifyPlayerThrottled(@Nullable Player player, String message) {
        if (!(player instanceof ServerPlayer serverPlayer)) return;
        long now = System.currentTimeMillis();
        UUID uuid = serverPlayer.getUUID();
        Long prev = LAST_MESSAGE_MS.get(uuid);
        if (prev != null && (now - prev) < MESSAGE_COOLDOWN_MS) {
            return;
        }
        LAST_MESSAGE_MS.put(uuid, now);
        serverPlayer.displayClientMessage(Component.literal(message).withStyle(ChatFormatting.RED), true);
    }

    private static String getItemId(@Nullable ItemStack stack) {
        if (stack == null || stack.isEmpty()) return "";
        ResourceLocation key = BuiltInRegistries.ITEM.getKey(stack.getItem());
        return key == null ? "" : key.toString();
    }

    private static boolean isArsPortalFrameCandidate(String blockId) {
        return blockId.startsWith("ars_nouveau:") && (blockId.contains("sourcestone") || blockId.contains("portal"));
    }

    private static boolean isCrossDimWarpScroll(Level level, @Nullable ItemStack stack, String itemId, String currentDim) {
        if (!ARS_WARP_SCROLL_ITEMS.contains(itemId)) return false;
        String targetDim = extractTargetDimFromItem(level, stack);
        return targetDim != null && !currentDim.equals(targetDim);
    }

    private static boolean hasLivingInTeleposerArea(Level level, BlockPos pos) {
        AABB box = new AABB(pos.above()).inflate(TELEPOSER_LIVING_SCAN_RADIUS);
        return !level.getEntitiesOfClass(LivingEntity.class, box, LivingEntity::isAlive).isEmpty();
    }

    @Nullable
    private static String extractTargetDimFromBlockEntity(Level level, BlockPos pos) {
        if (level.isClientSide()) return null;
        BlockEntity be = level.getBlockEntity(pos);
        if (be == null) return null;
        try {
            CompoundTag tag = be.saveWithoutMetadata(level.registryAccess());
            return findDimensionStringInTag(tag, 0);
        } catch (Throwable ignored) {
            return null;
        }
    }

    @Nullable
    private static String extractTargetDimFromItem(Level level, @Nullable ItemStack stack) {
        if (stack == null || stack.isEmpty()) return null;
        try {
            Tag saved = stack.saveOptional(level.registryAccess());
            if (saved instanceof CompoundTag compound) {
                return findDimensionStringInTag(compound, 0);
            }
        } catch (Throwable ignored) {
            // Fall through safely if registry access is unavailable on client.
        }
        return null;
    }

    @Nullable
    private static String findDimensionStringInTag(@Nullable CompoundTag tag, int depth) {
        if (tag == null || depth > 5) return null;
        String[] preferredKeys = {"dimension", "dim", "dimName", "world", "worldKey", "targetDim", "target_dimension"};
        for (String key : preferredKeys) {
            if (tag.contains(key, Tag.TAG_STRING)) {
                String value = normalizeDimId(tag.getString(key));
                if (value != null) return value;
            }
        }
        for (String key : tag.getAllKeys()) {
            Tag child = tag.get(key);
            if (child instanceof CompoundTag nested) {
                String found = findDimensionStringInTag(nested, depth + 1);
                if (found != null) return found;
            }
        }
        return null;
    }

    @Nullable
    private static String normalizeDimId(@Nullable String raw) {
        if (raw == null) return null;
        String trimmed = raw.trim();
        if (trimmed.isEmpty() || !trimmed.contains(":")) return null;
        ResourceLocation parsed = ResourceLocation.tryParse(trimmed);
        return parsed == null ? null : parsed.toString();
    }

    @Nullable
    private static String extractDimIdFromObject(@Nullable Object obj, int depth) {
        if (obj == null || depth > 3) return null;
        if (obj instanceof String s) {
            return normalizeDimId(s);
        }
        if (obj instanceof ResourceLocation rl) {
            return rl.toString();
        }
        if (obj instanceof ResourceKey<?> key) {
            return key.location().toString();
        }
        if (obj instanceof Level lvl) {
            return lvl.dimension().location().toString();
        }
        if (obj instanceof GlobalPos gp) {
            return gp.dimension().location().toString();
        }
        String[] dimGetters = {"dimension", "getDimension", "getTargetDimension", "getDestinationDimension", "getLevel", "level"};
        for (String name : dimGetters) {
            Object nested = invokeNoArg(obj, name);
            if (nested != null && nested != obj) {
                String resolved = extractDimIdFromObject(nested, depth + 1);
                if (resolved != null) return resolved;
            }
        }
        return null;
    }

    @Nullable
    private static String extractTargetDimFromEvent(Object event) {
        String[] eventGetters = {
            "getTargetDimension",
            "getDestinationDimension",
            "getDimension",
            "getTargetCoord",
            "getTargetPos",
            "getDestination",
            "getTarget",
            "getTargetLevel",
            "getTargetWorld"
        };
        for (String name : eventGetters) {
            Object val = invokeNoArg(event, name);
            if (val != null) {
                String resolved = extractDimIdFromObject(val, 0);
                if (resolved != null) return resolved;
            }
        }
        return null;
    }

    @Nullable
    private static Entity extractEntityFromEvent(Object event) {
        if (event instanceof EntityEvent ee) {
            return ee.getEntity();
        }
        String[] getters = {"getEntity", "getPlayer", "getCaster", "entity", "player"};
        for (String name : getters) {
            Object val = invokeNoArg(event, name);
            if (val instanceof Entity e) {
                return e;
            }
        }
        return null;
    }

    @Nullable
    private static Object invokeNoArg(Object target, String methodName) {
        try {
            Method m = target.getClass().getMethod(methodName);
            return m.invoke(target);
        } catch (Throwable ignored) {
            return null;
        }
    }

    private static boolean cancelNeoForgeEvent(Object event) {
        if (event instanceof ICancellableEvent cancellable) {
            cancellable.setCanceled(true);
            return true;
        }
        try {
            Method m = event.getClass().getMethod("setCanceled", boolean.class);
            m.invoke(event, true);
            return true;
        } catch (Throwable ignored) {
            return false;
        }
    }

    @SuppressWarnings("unchecked")
    private static boolean registerReflectiveNeoForgeListener(String className, Consumer<Object> handler) {
        try {
            Class<?> cls = Class.forName(className);
            if (!Event.class.isAssignableFrom(cls)) {
                return false;
            }
            Class<? extends Event> eventClass = (Class<? extends Event>) cls;
            NeoForge.EVENT_BUS.addListener(EventPriority.HIGHEST, false, eventClass, handler::accept);
            return true;
        } catch (Throwable ignored) {
            return false;
        }
    }

    // -------------------------------------------------------------------------
    // Optional Third-Party Mod Hooks (Loaded Only When Mod Is Present)
    // -------------------------------------------------------------------------

    private static final class MekanismTeleportHook {
        private static final String TELEPORT_EVENT_CLASS = "mekanism.api.event.MekanismTeleportEvent";

        private static void register() {
            boolean ok = registerReflectiveNeoForgeListener(TELEPORT_EVENT_CLASS, MekanismTeleportHook::onTeleport);
            if (ok) {
                CurvyMagicMod.LOGGER.info("DimensionGateGuard: attached optional Mekanism cross-dimension teleport hook.");
            }
        }

        private static void onTeleport(Object event) {
            Entity entity = extractEntityFromEvent(event);
            if (entity == null || entity.level().isClientSide()) return;
            String fromDim = entity.level().dimension().location().toString();
            String toDim = extractTargetDimFromEvent(event);
            if (toDim == null || fromDim.equals(toDim)) {
                // Same-dimension Mekanism teleporter / MekaTool teleport preserved.
                return;
            }
            if (!hasLivingOrPlayerInTree(entity)) return;
            if (peekTreeTicket(entity, toDim)) return;

            cancelNeoForgeEvent(event);
            notifyPlayersInTree(entity, MSG_USE_STATION);
        }
    }

    private static final class IronsSpellbooksHook {
        private static final String SPELL_TELEPORT_EVENT_CLASS = "io.redspace.ironsspellbooks.api.events.SpellTeleportEvent";
        private static final String SPELL_PRE_CAST_EVENT_CLASS = "io.redspace.ironsspellbooks.api.events.SpellPreCastEvent";

        private static void register() {
            boolean hookedTeleport = registerReflectiveNeoForgeListener(SPELL_TELEPORT_EVENT_CLASS, IronsSpellbooksHook::onSpellTeleport);
            boolean hookedPreCast = registerReflectiveNeoForgeListener(SPELL_PRE_CAST_EVENT_CLASS, IronsSpellbooksHook::onSpellPreCast);
            if (hookedTeleport || hookedPreCast) {
                CurvyMagicMod.LOGGER.info("DimensionGateGuard: attached optional Iron's Spellbooks cross-dimension hooks.");
            }
        }

        private static void onSpellTeleport(Object event) {
            Entity entity = extractEntityFromEvent(event);
            if (entity == null || entity.level().isClientSide()) return;
            String fromDim = entity.level().dimension().location().toString();
            String toDim = extractTargetDimFromEvent(event);

            String spellId = extractSpellId(event);
            boolean pocketSpell = isPocketDimensionSpell(spellId);
            boolean crossDim = toDim != null && !fromDim.equals(toDim);
            if (!pocketSpell && !crossDim) {
                // Preserve same-dimension blink/step spells.
                return;
            }
            if (!pocketSpell && toDim != null && peekTreeTicket(entity, toDim)) {
                return;
            }

            cancelNeoForgeEvent(event);
            notifyPlayersInTree(entity, pocketSpell ? MSG_POCKET_SPELL_BLOCKED : MSG_USE_STATION);
        }

        private static void onSpellPreCast(Object event) {
            Entity entity = extractEntityFromEvent(event);
            if (entity == null || entity.level().isClientSide()) return;
            String spellId = extractSpellId(event);
            if (spellId == null || spellId.isEmpty()) return;

            if (isPocketDimensionSpell(spellId)) {
                cancelNeoForgeEvent(event);
                notifyPlayersInTree(entity, MSG_POCKET_SPELL_BLOCKED);
                return;
            }

            if (isRecallSpell(spellId) && entity instanceof ServerPlayer player) {
                String fromDim = player.serverLevel().dimension().location().toString();
                ResourceKey<Level> respawnDim = player.getRespawnDimension();
                String targetDim = respawnDim != null ? respawnDim.location().toString() : OVERWORLD_DIM;
                if (!fromDim.equals(targetDim) && !AscensionFlightService.hasAuthorizedTransferTicket(player.getUUID(), targetDim)) {
                    cancelNeoForgeEvent(event);
                    notifyPlayerThrottled(player, MSG_USE_STATION);
                }
            }
        }

        @Nullable
        private static String extractSpellId(Object event) {
            Object raw = invokeNoArg(event, "getSpellId");
            if (raw instanceof String s) return s.toLowerCase(Locale.ROOT);
            Object spell = invokeNoArg(event, "getSpell");
            if (spell != null) {
                Object id = invokeNoArg(spell, "getSpellId");
                if (id instanceof String s) return s.toLowerCase(Locale.ROOT);
                Object res = invokeNoArg(spell, "getSpellResource");
                if (res != null) return res.toString().toLowerCase(Locale.ROOT);
            }
            return null;
        }

        private static boolean isPocketDimensionSpell(@Nullable String spellId) {
            return spellId != null && spellId.contains("pocket_dimension");
        }

        private static boolean isRecallSpell(@Nullable String spellId) {
            return spellId != null && (spellId.endsWith(":recall") || "recall".equals(spellId));
        }
    }

    private static final class FtbEssentialsHook {
        private static final String TELEPORT_EVENT_CLASS = "dev.ftb.mods.ftbessentials.api.event.TeleportEvent";

        private static void register() {
            if (registerReflectiveNeoForgeListener(TELEPORT_EVENT_CLASS, FtbEssentialsHook::onNeoForgeTeleport)) {
                CurvyMagicMod.LOGGER.info("DimensionGateGuard: attached optional FTB Essentials NeoForge teleport hook.");
                return;
            }
            if (registerArchitecturyTeleportHook()) {
                CurvyMagicMod.LOGGER.info("DimensionGateGuard: attached optional FTB Essentials Architectury teleport hook.");
            }
        }

        private static void onNeoForgeTeleport(Object event) {
            Entity entity = extractEntityFromEvent(event);
            if (!(entity instanceof ServerPlayer player)) return;
            if (player.hasPermissions(2)) return;

            String fromDim = player.serverLevel().dimension().location().toString();
            String toDim = extractTargetDimFromEvent(event);
            if (toDim == null || fromDim.equals(toDim)) {
                // Same-dimension FTB Essentials teleport preserved.
                return;
            }
            if (AscensionFlightService.hasAuthorizedTransferTicket(player.getUUID(), toDim)) {
                return;
            }

            cancelNeoForgeEvent(event);
            notifyPlayerThrottled(player, MSG_TELEPORT_BLOCKED);
        }

        private static boolean registerArchitecturyTeleportHook() {
            try {
                Class<?> eventInterface = Class.forName(TELEPORT_EVENT_CLASS);
                if (!eventInterface.isInterface()) return false;
                Field eventField = null;
                for (String fieldName : new String[]{"TELEPORT", "EVENT"}) {
                    try {
                        eventField = eventInterface.getField(fieldName);
                        break;
                    } catch (NoSuchFieldException ignored) {
                        // Try next conventional Architectury field name.
                    }
                }
                if (eventField == null) return false;
                Object archEvent = eventField.get(null);
                if (archEvent == null) return false;

                Class<?> eventResultCls = Class.forName("dev.architectury.event.EventResult");
                Method passMethod = eventResultCls.getMethod("pass");
                Method interruptFalseMethod = eventResultCls.getMethod("interruptFalse");
                Object passResult = passMethod.invoke(null);
                Object cancelResult = interruptFalseMethod.invoke(null);

                Object proxy = Proxy.newProxyInstance(
                    eventInterface.getClassLoader(),
                    new Class<?>[]{eventInterface},
                    (p, method, args) -> {
                        if ("toString".equals(method.getName())) return "DimensionGateGuard$FtbEssentialsHook";
                        if ("hashCode".equals(method.getName())) return System.identityHashCode(p);
                        if ("equals".equals(method.getName())) return p == (args != null && args.length > 0 ? args[0] : null);
                        if (args != null) {
                            ServerPlayer player = null;
                            String toDim = null;
                            for (Object arg : args) {
                                if (arg instanceof ServerPlayer sp && player == null) {
                                    player = sp;
                                } else if (toDim == null && arg != null) {
                                    toDim = extractDimIdFromObject(arg, 0);
                                }
                            }
                            if (player != null && !player.hasPermissions(2) && toDim != null) {
                                String fromDim = player.serverLevel().dimension().location().toString();
                                if (!fromDim.equals(toDim)
                                    && !AscensionFlightService.hasAuthorizedTransferTicket(player.getUUID(), toDim)) {
                                    notifyPlayerThrottled(player, MSG_TELEPORT_BLOCKED);
                                    return cancelResult;
                                }
                            }
                        }
                        return passResult;
                    }
                );

                Method registerMethod = archEvent.getClass().getMethod("register", Object.class);
                registerMethod.invoke(archEvent, proxy);
                return true;
            } catch (Throwable ignored) {
                return false;
            }
        }
    }
}
