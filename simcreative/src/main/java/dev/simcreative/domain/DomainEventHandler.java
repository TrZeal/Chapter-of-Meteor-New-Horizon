package dev.simcreative.domain;

import net.minecraft.ChatFormatting;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.RandomizableContainer;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.MobSpawnType;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.common.util.TriState;
import net.neoforged.neoforge.event.RegisterCommandsEvent;
import net.neoforged.neoforge.event.entity.EntityJoinLevelEvent;
import net.neoforged.neoforge.event.entity.EntityLeaveLevelEvent;
import net.neoforged.neoforge.event.entity.EntityMobGriefingEvent;
import net.neoforged.neoforge.event.entity.item.ItemTossEvent;
import net.neoforged.neoforge.event.entity.living.LivingChangeTargetEvent;
import net.neoforged.neoforge.event.entity.living.LivingDamageEvent;
import net.neoforged.neoforge.event.entity.living.LivingDeathEvent;
import net.neoforged.neoforge.event.entity.living.LivingDropsEvent;
import net.neoforged.neoforge.event.entity.living.LivingIncomingDamageEvent;
import net.neoforged.neoforge.event.entity.living.MobSpawnEvent;
import net.neoforged.neoforge.event.entity.player.AttackEntityEvent;
import net.neoforged.neoforge.event.entity.player.ItemEntityPickupEvent;
import net.neoforged.neoforge.event.entity.player.PlayerContainerEvent;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.event.entity.player.PlayerInteractEvent;
import net.neoforged.neoforge.event.level.BlockEvent;
import net.neoforged.neoforge.event.level.ExplosionEvent;
import net.neoforged.neoforge.event.server.ServerStartingEvent;
import net.neoforged.neoforge.event.server.ServerStoppingEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent;

import java.lang.ref.WeakReference;
import java.util.ArrayList;
import java.util.List;

/**
 * Enforces all Astral Domain runtime rules:
 * - No block break/place, no explosion terrain grief, no mob griefing inside dynamic domain dimensions.
 * - Lethal damage interception -> solo fail & unload, or party no-TP quasi-spectator mode.
 * - Full action lockout for quasi-spectators (damage, aggro, attacks, interactions, item pickups).
 * - First-open tier ticket payment on the central Lootr reward chest.
 * - Server startup orphan dimension cleanup & server shutdown evacuation.
 */
public final class DomainEventHandler {
    /** Persistent NBT flag stamped on player-initiated drops so mob-drop suppression never eats player items. */
    public static final String PLAYER_DROP_TAG = "simcreative_player_drop";

    /** 1-tick deferred cleanup queue for newly joined non-domain mobs in case L2Hostility runs delayed tick-1 init. */
    private static final List<WeakReference<LivingEntity>> PENDING_HOSTILITY_CLEANUP = new ArrayList<>();

    private DomainEventHandler() { }

    public static void register() {
        NeoForge.EVENT_BUS.addListener(RegisterCommandsEvent.class, DomainCommands::register);
        NeoForge.EVENT_BUS.addListener(ServerStartingEvent.class, e -> {
            DomainConfig.reload();
            DomainHostilityBridge.init();
            DomainDimensionManager.cleanupOrphanDimensions(e.getServer());
        });
        NeoForge.EVENT_BUS.addListener(ServerStoppingEvent.class, e -> {
            PENDING_HOSTILITY_CLEANUP.clear();
            DomainManager.shutdownAll(e.getServer());
        });
        NeoForge.EVENT_BUS.addListener(ServerTickEvent.Post.class, e -> {
            if (!PENDING_HOSTILITY_CLEANUP.isEmpty()) {
                List<WeakReference<LivingEntity>> batch = new ArrayList<>(PENDING_HOSTILITY_CLEANUP);
                PENDING_HOSTILITY_CLEANUP.clear();
                for (WeakReference<LivingEntity> ref : batch) {
                    LivingEntity le = ref.get();
                    if (le != null && le.isAlive() && !le.isRemoved()
                            && !le.level().isClientSide() && !DomainDimensionManager.isDomainLevel(le.level())) {
                        DomainHostilityBridge.stripOutsideDomain(le);
                    }
                }
            }
            DomainManager.tickAll(e.getServer());
        });

        // Zero mob loot drops inside dynamic domain dimensions (all domain rewards live in the central Lootr chest)
        NeoForge.EVENT_BUS.addListener(EventPriority.HIGHEST, false, LivingDropsEvent.class, e -> {
            if (!e.getEntity().level().isClientSide()
                    && !(e.getEntity() instanceof Player)
                    && DomainDimensionManager.isDomainLevel(e.getEntity().level())) {
                e.getDrops().clear();
                e.setCanceled(true);
            }
        });
        NeoForge.EVENT_BUS.addListener(EventPriority.LOWEST, true, LivingDropsEvent.class, e -> {
            if (!e.getEntity().level().isClientSide()
                    && !(e.getEntity() instanceof Player)
                    && DomainDimensionManager.isDomainLevel(e.getEntity().level())) {
                e.getDrops().clear();
                e.setCanceled(true);
            }
        });
        NeoForge.EVENT_BUS.addListener(EventPriority.HIGHEST, ItemTossEvent.class, e -> {
            if (!e.getPlayer().level().isClientSide() && DomainDimensionManager.isDomainLevel(e.getPlayer().level())) {
                e.getEntity().getPersistentData().putBoolean(PLAYER_DROP_TAG, true);
            }
        });
        // Block any direct non-player ItemEntity / Malum spirit drop spawned inside domains (e.g., per-player boss drops)
        NeoForge.EVENT_BUS.addListener(EventPriority.HIGHEST, EntityJoinLevelEvent.class, e -> {
            if (e.getLevel().isClientSide() || !DomainDimensionManager.isDomainLevel(e.getLevel())) return;
            if (e.getEntity() instanceof ItemEntity ie) {
                boolean allowedPlayerDrop = ie.getPersistentData().getBoolean(PLAYER_DROP_TAG)
                        || ie.getOwner() instanceof Player;
                if (!allowedPlayerDrop) {
                    e.setCanceled(true);
                }
                return;
            }
            ResourceLocation typeId = BuiltInRegistries.ENTITY_TYPE.getKey(e.getEntity().getType());
            if (("malum".equals(typeId.getNamespace()) && typeId.getPath().contains("spirit"))
                    || "lootr".equals(typeId.getNamespace())) {
                e.setCanceled(true);
            }
        });

        // L2Hostility domain-only enforcement outside domains; player-only huge-range aggro lock inside domains
        NeoForge.EVENT_BUS.addListener(EventPriority.LOWEST, EntityJoinLevelEvent.class, e -> {
            if (e.getLevel().isClientSide()) return;
            if (DomainDimensionManager.isDomainLevel(e.getLevel())) {
                if (e.getLevel() instanceof ServerLevel sl && e.getEntity() instanceof Mob mob) {
                    DomainInstance inst = DomainManager.getByLevel(sl);
                    if (inst != null && DomainWaveEngine.isDomainEnemyMob(mob, inst)) {
                        DomainWaveEngine.enforcePlayerAggro(sl, inst, mob, true);
                    }
                }
                return;
            }
            if (e.getEntity() instanceof LivingEntity living && !(living instanceof Player)) {
                DomainHostilityBridge.stripOutsideDomain(living);
                if (PENDING_HOSTILITY_CLEANUP.size() < 2048) {
                    PENDING_HOSTILITY_CLEANUP.add(new WeakReference<>(living));
                }
            }
        });

        NeoForge.EVENT_BUS.addListener(PlayerEvent.PlayerLoggedOutEvent.class, e -> {
            if (e.getEntity() instanceof ServerPlayer sp) DomainManager.onPlayerLogout(sp);
        });
        NeoForge.EVENT_BUS.addListener(PlayerEvent.PlayerLoggedInEvent.class, e -> {
            if (e.getEntity() instanceof ServerPlayer sp) DomainManager.onPlayerLogin(sp);
        });
        NeoForge.EVENT_BUS.addListener(PlayerEvent.PlayerChangedDimensionEvent.class, e -> {
            if (e.getEntity() instanceof ServerPlayer sp && !DomainDimensionManager.isDomainLevel(sp.serverLevel())) {
                DomainBlessing.clearDomainEffects(sp);
            }
        });

        // Quasi-adventure mode inside domains: cannot break blocks, but alive participants CAN place blocks inside the arena
        NeoForge.EVENT_BUS.addListener(PlayerEvent.BreakSpeed.class, e -> {
            Player p = e.getEntity();
            if (p != null && DomainDimensionManager.isDomainLevel(p.level())) {
                if (!p.isCreative() || !p.hasPermissions(2)) {
                    e.setNewSpeed(0.0F);
                    e.setCanceled(true);
                }
            }
        });
        NeoForge.EVENT_BUS.addListener(BlockEvent.BreakEvent.class, e -> {
            if (e.getLevel() instanceof Level level && DomainDimensionManager.isDomainLevel(level)) {
                Player p = e.getPlayer();
                if (p == null || !p.isCreative() || !p.hasPermissions(2)) {
                    e.setCanceled(true);
                }
            }
        });
        NeoForge.EVENT_BUS.addListener(BlockEvent.EntityPlaceEvent.class, e -> {
            if (e.getLevel() instanceof Level level && DomainDimensionManager.isDomainLevel(level)) {
                if (level instanceof ServerLevel sl
                        && DomainArenaBuilder.isForbiddenDomainDropBlock(sl, e.getPos(), e.getPlacedBlock())) {
                    e.setCanceled(true);
                    return;
                }
                if (e.getEntity() instanceof ServerPlayer sp) {
                    if (sp.isCreative() && sp.hasPermissions(2)) return;
                    DomainInstance inst = DomainManager.getByLevel(sp.serverLevel());
                    if (inst == null || inst.isQuasiSpectator(sp.getUUID())) {
                        e.setCanceled(true);
                        return;
                    }
                    // Protect the floating activation sword (3 blocks tall while waiting), reward chest, and arena bounds
                    boolean hitSword = inst.state() == DomainInstance.State.WAITING
                            && (e.getPos().equals(inst.pylonPos())
                                    || e.getPos().equals(inst.pylonPos().above(1))
                                    || e.getPos().equals(inst.pylonPos().above(2)));
                    if (hitSword
                            || e.getPos().equals(inst.rewardChestPos())
                            || inst.layout().isOutOfBounds(e.getPos().getCenter())) {
                        e.setCanceled(true);
                    }
                } else {
                    e.setCanceled(true);
                }
            }
        });
        NeoForge.EVENT_BUS.addListener(ExplosionEvent.Detonate.class, e -> {
            if (DomainDimensionManager.isDomainLevel(e.getLevel())) {
                e.getAffectedBlocks().clear();
            }
        });
        NeoForge.EVENT_BUS.addListener(EntityMobGriefingEvent.class, e -> {
            if (e.getEntity() != null && DomainDimensionManager.isDomainLevel(e.getEntity().level())) {
                e.setCanGrief(false);
            }
        });
        // Prevent random ambient/natural mob spawns inside dynamic domain dimensions (allow wave & boss spawns)
        NeoForge.EVENT_BUS.addListener(MobSpawnEvent.SpawnPlacementCheck.class, e -> {
            if (e.getSpawnType() == MobSpawnType.NATURAL && e.getLevel() instanceof Level level
                    && DomainDimensionManager.isDomainLevel(level)) {
                e.setResult(MobSpawnEvent.SpawnPlacementCheck.Result.FAIL);
            }
        });

        // Purge Cataclysm Boss Respawner cages dropped at Boss feet when killed/removed inside a domain (boss-like only)
        NeoForge.EVENT_BUS.addListener(EventPriority.LOWEST, EntityLeaveLevelEvent.class, e -> {
            if (!(e.getLevel() instanceof ServerLevel sl)) return;
            if (!DomainDimensionManager.isDomainLevel(sl)) return;
            if (e.getEntity() instanceof LivingEntity living && !(living instanceof Player)
                    && DomainWaveEngine.isBossLikeEntity(living)) {
                DomainInstance inst = DomainManager.getByLevel(sl);
                boolean underwater = inst != null && inst.layout().type() == DomainConfig.ArenaType.VAST_OCEAN;
                if (inst != null) {
                    inst.recordBossPos(living.blockPosition());
                }
                DomainArenaBuilder.purgeBossRespawnersNear(sl, living.blockPosition(), 6, 4, underwater);
            }
        });

        // Lethal damage interception -> no item drop, no respawn screen, immediate solo fail or party quasi-spectator
        NeoForge.EVENT_BUS.addListener(EventPriority.HIGHEST, LivingDeathEvent.class, e -> {
            if (e.getEntity() instanceof ServerPlayer sp && DomainDimensionManager.isDomainLevel(sp.serverLevel())) {
                e.setCanceled(true);
                DomainManager.handlePlayerDowned(sp);
            } else if (e.getEntity() instanceof LivingEntity living && !(living instanceof Player)
                    && DomainWaveEngine.isBossLikeEntity(living)
                    && living.level() instanceof ServerLevel sl && DomainDimensionManager.isDomainLevel(sl)) {
                DomainInstance inst = DomainManager.getByLevel(sl);
                boolean underwater = inst != null && inst.layout().type() == DomainConfig.ArenaType.VAST_OCEAN;
                if (inst != null) {
                    inst.recordBossPos(living.blockPosition());
                }
                DomainArenaBuilder.purgeBossRespawnersNear(sl, living.blockPosition(), 6, 4, underwater);
            }
        });

        // Quasi-spectator full protection & action lockout
        NeoForge.EVENT_BUS.addListener(EventPriority.HIGHEST, LivingIncomingDamageEvent.class, e -> {
            if (e.getEntity() instanceof ServerPlayer sp && isQuasiSpec(sp)) {
                e.setCanceled(true);
            }
        });
        // Quasi-spectator protection & domain player-only aggro lock (even after friendly-fire between mobs)
        NeoForge.EVENT_BUS.addListener(EventPriority.HIGHEST, LivingChangeTargetEvent.class, e -> {
            if (e.getNewAboutToBeSetTarget() instanceof ServerPlayer sp && isQuasiSpec(sp)) {
                e.setNewAboutToBeSetTarget(null);
            }
            if (e.getEntity() instanceof Mob mob && mob.level() instanceof ServerLevel sl
                    && DomainDimensionManager.isDomainLevel(sl)) {
                DomainInstance inst = DomainManager.getByLevel(sl);
                if (inst != null && DomainWaveEngine.isDomainEnemyMob(mob, inst)) {
                    LivingEntity next = e.getNewAboutToBeSetTarget();
                    if (!DomainWaveEngine.isValidCombatPlayer(inst, next)) {
                        e.setNewAboutToBeSetTarget(DomainWaveEngine.findNearestCombatPlayer(sl, inst, mob));
                    }
                }
            }
        });
        // Prevent friendly-fire between mobs from redirecting aggro away from players
        NeoForge.EVENT_BUS.addListener(EventPriority.LOWEST, LivingDamageEvent.Post.class, e -> {
            if (e.getEntity() instanceof Mob victim && victim.level() instanceof ServerLevel sl
                    && DomainDimensionManager.isDomainLevel(sl)) {
                if (!(e.getSource().getEntity() instanceof Player)) {
                    DomainInstance inst = DomainManager.getByLevel(sl);
                    if (inst != null && DomainWaveEngine.isDomainEnemyMob(victim, inst)) {
                        ServerPlayer playerTarget = DomainWaveEngine.findNearestCombatPlayer(sl, inst, victim);
                        victim.setLastHurtByMob(playerTarget);
                        DomainWaveEngine.enforcePlayerAggro(sl, inst, victim, false);
                    }
                }
            }
        });
        NeoForge.EVENT_BUS.addListener(AttackEntityEvent.class, e -> {
            if (e.getEntity() instanceof ServerPlayer sp && isQuasiSpec(sp)) {
                e.setCanceled(true);
            }
        });
        NeoForge.EVENT_BUS.addListener(ItemEntityPickupEvent.Pre.class, e -> {
            if (e.getPlayer() instanceof ServerPlayer sp && isQuasiSpec(sp)) {
                e.setCanPickup(TriState.FALSE);
            }
        });
        NeoForge.EVENT_BUS.addListener(PlayerInteractEvent.RightClickItem.class, e -> {
            if (e.getEntity() instanceof ServerPlayer sp && isQuasiSpec(sp)) {
                e.setCanceled(true);
            }
        });
        NeoForge.EVENT_BUS.addListener(PlayerInteractEvent.EntityInteract.class, e -> {
            if (e.getEntity() instanceof ServerPlayer sp && isQuasiSpec(sp)) {
                e.setCanceled(true);
            }
        });

        // Block interaction inside domains: block quasi-spectators & enforce first-open ticket payment on Lootr chest
        NeoForge.EVENT_BUS.addListener(EventPriority.HIGH, PlayerInteractEvent.RightClickBlock.class, e -> {
            if (!(e.getEntity() instanceof ServerPlayer sp)) return;
            if (!DomainDimensionManager.isDomainLevel(sp.serverLevel())) return;

            DomainInstance inst = DomainManager.getByLevel(sp.serverLevel());
            if (inst == null) return;
            if (inst.isQuasiSpectator(sp.getUUID())) {
                e.setCanceled(true);
                return;
            }
            ServerLevel sl = sp.serverLevel();
            BlockState clickedState = sl.getBlockState(e.getPos());
            if (DomainArenaBuilder.isForbiddenDomainDropBlock(sl, e.getPos(), clickedState)
                    || DomainArenaBuilder.isUnauthorizedLootContainer(sl, e.getPos())) {
                BlockEntity be = sl.getBlockEntity(e.getPos());
                if (be instanceof RandomizableContainer rc) {
                    rc.setLootTable(null);
                }
                sl.removeBlockEntity(e.getPos());
                boolean underwater = inst.layout().type() == DomainConfig.ArenaType.VAST_OCEAN;
                sl.setBlock(e.getPos(), underwater ? Blocks.WATER.defaultBlockState() : Blocks.AIR.defaultBlockState(), Block.UPDATE_ALL);
                e.setCanceled(true);
                return;
            }
            if (inst.state() == DomainInstance.State.LOOTING && e.getPos().equals(inst.rewardChestPos())) {
                // Control sneak interactions strictly so players cannot bypass or place blocks against the reward chest
                if (sp.isSecondaryUseActive()) {
                    inst.clearPendingChestOpen(sp.getUUID());
                    e.setCanceled(true);
                    sp.displayClientMessage(Component.literal("请松开潜行后再开启秘境战利品箱。")
                            .withStyle(ChatFormatting.YELLOW), true);
                    return;
                }
                if (!DomainManager.isValidRewardChest(sl, inst, e.getPos(), false)) {
                    inst.clearPendingChestOpen(sp.getUUID());
                    e.setCanceled(true);
                    sp.displayClientMessage(Component.literal("秘境战利品箱无效或尚未就绪，未扣除秘钥。")
                            .withStyle(ChatFormatting.RED), true);
                    return;
                }
                if (!inst.hasPaidTicket(sp.getUUID())) {
                    // Phase 1: read-only pre-check (never consume key before container actually opens)
                    if (!DomainManager.canAffordLootTicket(sp, inst)) {
                        inst.clearPendingChestOpen(sp.getUUID());
                        e.setCanceled(true);
                        return;
                    }
                    inst.armPendingChestOpen(sp.getUUID(), e.getPos(), sl.dimension(), sl.getGameTime(), true);
                }
            }
        });

        // If any downstream handler cancels the RightClickBlock on the reward chest, clear the armed pre-check immediately
        NeoForge.EVENT_BUS.addListener(EventPriority.LOWEST, true, PlayerInteractEvent.RightClickBlock.class, e -> {
            if (!e.isCanceled()) return;
            if (!(e.getEntity() instanceof ServerPlayer sp)) return;
            if (!DomainDimensionManager.isDomainLevel(sp.serverLevel())) return;
            DomainInstance inst = DomainManager.getByLevel(sp.serverLevel());
            if (inst != null && e.getPos().equals(inst.rewardChestPos())) {
                inst.clearPendingChestOpen(sp.getUUID());
            }
        });

        // Phase 2: commit ticket payment ONLY when PlayerContainerEvent.Open confirms the menu actually belongs to rewardChestPos
        NeoForge.EVENT_BUS.addListener(EventPriority.HIGH, PlayerContainerEvent.Open.class, e -> {
            if (!(e.getEntity() instanceof ServerPlayer sp)) return;
            if (!DomainDimensionManager.isDomainLevel(sp.serverLevel())) return;
            DomainInstance inst = DomainManager.getByLevel(sp.serverLevel());
            if (inst == null || inst.state() != DomainInstance.State.LOOTING) return;

            boolean fromRewardChest = DomainManager.isMenuFromRewardChest(sp, e.getContainer(), inst);
            if (fromRewardChest) {
                if (inst.hasPaidTicket(sp.getUUID())) return;
                DomainInstance.PendingChestOpen pending = inst.consumePendingChestOpen(
                        sp.getUUID(), inst.rewardChestPos(), sp.serverLevel().dimension(), sp.serverLevel().getGameTime());
                if (pending == null || !DomainManager.commitLootTicketPayment(sp, inst, pending.firstOpenAuthorized())) {
                    sp.closeContainer();
                }
                return;
            }

            // Never touch unrelated containers (backpacks, furnaces, ender chests, double chests, virtual SimpleContainers,
            // or other BE chests). Only guard against an unverified Lootr/reward ChestMenu opened in the exact same tick
            // as our reward-chest RightClickBlock pre-check.
            if (!inst.hasPaidTicket(sp.getUUID())
                    && e.getContainer() instanceof net.minecraft.world.inventory.ChestMenu chestMenu
                    && inst.hasFreshPendingChestOpen(sp.getUUID(), inst.rewardChestPos(),
                            sp.serverLevel().dimension(), sp.serverLevel().getGameTime())) {
                net.minecraft.world.Container c = chestMenu.getContainer();
                boolean provablyUnrelated = (c == null)
                        || (c instanceof net.minecraft.world.inventory.PlayerEnderChestContainer)
                        || (c instanceof net.minecraft.world.CompoundContainer)
                        || (c.getClass() == net.minecraft.world.SimpleContainer.class)
                        || (c instanceof BlockEntity be
                                && (!inst.rewardChestPos().equals(be.getBlockPos()) || be.getLevel() != sp.serverLevel()));
                if (!provablyUnrelated && c.getClass().getName().contains("lootr")) {
                    inst.clearPendingChestOpen(sp.getUUID());
                    sp.closeContainer();
                    dev.simcreative.SimCreativeMod.LOGGER.warn(
                            "[Domain] Closed unverified Lootr ChestMenu ({}) during reward-chest precheck for player {}",
                            c.getClass().getName(), sp.getGameProfile().getName());
                }
            }
        });
    }

    private static boolean isQuasiSpec(ServerPlayer sp) {
        DomainInstance inst = DomainManager.getByLevel(sp.serverLevel());
        return inst != null && inst.isQuasiSpectator(sp.getUUID());
    }
}
