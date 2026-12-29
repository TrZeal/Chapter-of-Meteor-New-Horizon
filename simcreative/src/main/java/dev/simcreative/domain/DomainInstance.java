package dev.simcreative.domain;

import dev.simcreative.ModRegistry;
import dev.simcreative.SimCreativeMod;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerBossEvent;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.BossEvent;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.RandomizableContainerBlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.storage.loot.LootTable;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

import java.util.Collections;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashSet;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

/**
 * Runtime state of one active ephemeral domain dimension instance.
 * Owns its participants, saved return points, no-TP quasi-spectator states,
 * central Lootr reward chest, and loot evacuation countdown.
 */
public final class DomainInstance {
    public static final ResourceKey<LootTable> REWARD_LOOT_TABLE = ResourceKey.create(
            Registries.LOOT_TABLE,
            ResourceLocation.fromNamespaceAndPath(SimCreativeMod.MODID, "domain_reward"));

    public enum State {
        WAITING,
        FIGHTING,
        BLESSING_PICK,
        LOOTING,
        CLOSING
    }

    public record ReturnPoint(
            ResourceKey<Level> dimension,
            double x, double y, double z,
            float yaw, float pitch,
            GameType previousGameType
    ) { }

    private final String instanceId;
    private final ResourceKey<Level> dimensionKey;
    private final DomainConfig.DomainDefinition definition;
    private final int tier;
    private final DomainArenaBuilder.ArenaLayout layout;
    private final UUID leaderId;
    private final Set<UUID> participants = new LinkedHashSet<>();
    private final Map<UUID, ReturnPoint> returnPoints = new HashMap<>();
    private final Set<UUID> quasiSpectators = new HashSet<>();
    private final Set<UUID> paidTickets = new HashSet<>();
    private final ServerBossEvent bossBar;

    private State state = State.WAITING;
    private int elapsedTicks = 0;
    private int combatMaxTicks = 0;
    private int combatRemainingTicks = 0;
    private int lastCombatSecond = -1;
    private boolean timedOut = false;
    private int achievedStars = 3;
    private java.util.List<DomainConfig.WaveDef> waves = java.util.List.of();
    private int currentWaveIndex = -1;
    private int waveDelayTicks = 0;
    private int endlessFloor = 0;
    private int endlessFloorsCleared = 0;
    private int blessingRemainingTicks = 0;
    private final Set<UUID> blessingPicked = new HashSet<>();
    private final Set<UUID> activeWaveMobs = new HashSet<>();
    private final Set<BlockPos> bossTrackedPositions = new LinkedHashSet<>();
    private int lootRemainingTicks = 0;
    private int emptyTicks = 0;
    private int lastAnnouncedSecond = -1;

    public DomainInstance(String instanceId,
                          ResourceKey<Level> dimensionKey,
                          DomainConfig.DomainDefinition definition,
                          int tier,
                          DomainArenaBuilder.ArenaLayout layout,
                          UUID leaderId) {
        this.instanceId = instanceId;
        this.dimensionKey = dimensionKey;
        this.definition = definition;
        this.tier = Math.max(1, Math.min(5, tier));
        this.layout = layout;
        this.leaderId = leaderId;
        this.bossBar = new ServerBossEvent(
                Component.translatable("bossbar.simcreative.domain.waiting", definition.name, romanTier(this.tier)),
                BossEvent.BossBarColor.PURPLE,
                BossEvent.BossBarOverlay.PROGRESS);
        this.bossBar.setProgress(1.0F);
    }

    public String instanceId() { return instanceId; }
    public ResourceKey<Level> dimensionKey() { return dimensionKey; }
    public DomainConfig.DomainDefinition definition() { return definition; }
    public int tier() { return tier; }
    public DomainArenaBuilder.ArenaLayout layout() { return layout; }
    public UUID leaderId() { return leaderId; }
    public State state() { return state; }
    public boolean isTimedOut() { return timedOut; }
    public int achievedStars() { return achievedStars; }
    public boolean isEndless() { return definition.category == DomainConfig.DomainCategory.ENDLESS; }
    public int endlessFloor() { return endlessFloor; }
    public int endlessFloorsCleared() { return endlessFloorsCleared; }
    public int combatRemainingSeconds() { return Math.max(0, (combatRemainingTicks + 19) / 20); }
    public BlockPos pylonPos() { return layout.pylonPos(); }
    public BlockPos rewardChestPos() { return layout.rewardChestPos(); }
    public Set<UUID> participants() { return Collections.unmodifiableSet(participants); }
    public Set<UUID> quasiSpectators() { return Collections.unmodifiableSet(quasiSpectators); }
    public boolean isParticipant(UUID id) { return participants.contains(id); }
    public boolean isQuasiSpectator(UUID id) { return quasiSpectators.contains(id); }
    public boolean hasPaidTicket(UUID id) { return paidTickets.contains(id); }
    public void markPaidTicket(UUID id) { paidTickets.add(id); }
    public ReturnPoint returnPoint(UUID id) { return returnPoints.get(id); }
    public void recordBossPos(BlockPos pos) {
        if (pos == null) return;
        BlockPos imm = pos.immutable();
        bossTrackedPositions.remove(imm);
        if (bossTrackedPositions.size() >= 48) {
            var it = bossTrackedPositions.iterator();
            if (it.hasNext()) {
                it.next();
                it.remove();
            }
        }
        bossTrackedPositions.add(imm);
    }

    public void purgeBossRespawners(ServerLevel level) {
        boolean underwater = layout.type() == DomainConfig.ArenaType.VAST_OCEAN;
        DomainArenaBuilder.purgeBossRespawnersNear(level, layout.pylonPos(), 8, 5, underwater);
        for (BlockPos pos : bossTrackedPositions) {
            DomainArenaBuilder.purgeBossRespawnersNear(level, pos, 8, 6, underwater);
        }
    }

    public DomainConfig.DifficultyDef difficulty() {
        return definition.difficultyForTier(tier);
    }

    public void addParticipant(ServerPlayer player, ServerLevel targetLevel) {
        UUID id = player.getUUID();
        participants.add(id);
        returnPoints.put(id, new ReturnPoint(
                player.serverLevel().dimension(),
                player.getX(), player.getY(), player.getZ(),
                player.getYRot(), player.getXRot(),
                player.gameMode.getGameModeForPlayer()));

        Vec3 spawn = layout.playerSpawn();
        // Slight radial spread for multiplayer parties so players don't stack on top of each other
        int idx = Math.max(0, participants.size() - 1);
        double offsetX = (idx == 0) ? 0.0 : ((idx % 2 == 1 ? 1 : -1) * 1.5 * ((idx + 1) / 2));
        player.teleportTo(targetLevel, spawn.x + offsetX, spawn.y, spawn.z, layout.spawnYaw(), 0.0F);
        player.setHealth(player.getMaxHealth());
        player.getFoodData().setFoodLevel(20);
        player.setAirSupply(player.getMaxAirSupply());
        // Quasi-adventure mode: stay in SURVIVAL so players can place blocks, while BreakEvent/BreakSpeed block breaking
        if (!player.isCreative() && player.gameMode.getGameModeForPlayer() != GameType.SURVIVAL) {
            player.setGameMode(GameType.SURVIVAL);
        }
        bossBar.addPlayer(player);
        player.displayClientMessage(
                Component.translatable("message.simcreative.domain.entered", definition.name, romanTier(tier))
                        .withStyle(ChatFormatting.LIGHT_PURPLE),
                true);
    }

    /** Activates the central pylon and switches the instance into FIGHTING state with a strict time limit. */
    public boolean startFight(ServerLevel level, ServerPlayer actor) {
        if (state != State.WAITING) return false;
        state = State.FIGHTING;
        elapsedTicks = 0;
        timedOut = false;

        DomainConfig.DifficultyDef diff = difficulty();
        int limitSec = (diff != null && diff.time_limit_seconds > 0) ? diff.time_limit_seconds : 390;
        combatMaxTicks = Math.max(20, limitSec * 20);
        combatRemainingTicks = combatMaxTicks;
        lastCombatSecond = -1;
        achievedStars = 3;
        waves = isEndless() ? java.util.List.of() : DomainWaveEngine.resolveWaves(definition, tier);
        currentWaveIndex = -1;
        waveDelayTicks = 0;
        endlessFloor = 0;
        endlessFloorsCleared = 0;
        activeWaveMobs.clear();

        // Dissolve the central floating Celestial Ignition Sword into golden light upon starting the fight
        BlockPos swordPos = layout.pylonPos();
        DomainBlocks.DomainPylonBlock.removeSwordWithProxies(level, swordPos);
        double sx = swordPos.getX() + 0.5;
        double sz = swordPos.getZ() + 0.5;
        level.sendParticles(ParticleTypes.FLASH, sx, swordPos.getY() + 1.5, sz, 1, 0, 0, 0, 0);
        level.sendParticles(ParticleTypes.END_ROD, sx, swordPos.getY() + 1.5, sz, 32, 0.35, 1.1, 0.35, 0.08);
        level.sendParticles(ParticleTypes.ENCHANT, sx, swordPos.getY() + 1.4, sz, 24, 0.45, 0.9, 0.45, 0.25);

        // Spawn Wave 1 or Endless Floor 1 immediately
        if (isEndless()) {
            startNextEndlessFloor(level);
        } else {
            spawnNextWave(level);
        }

        bossBar.setColor(BossEvent.BossBarColor.BLUE);
        updateCombatBossBar(limitSec);
        bossBar.setProgress(1.0F);

        level.playSound(null, layout.pylonPos(), SoundEvents.BEACON_ACTIVATE, SoundSource.BLOCKS, 1.2F, 1.0F);
        broadcast(level.getServer(), Component.translatable("message.simcreative.domain.started",
                        definition.name, formatTime(limitSec))
                .withStyle(ChatFormatting.AQUA));
        return true;
    }

    private void startNextEndlessFloor(ServerLevel level) {
        state = State.FIGHTING;
        endlessFloor++;
        DomainConfig.DifficultyDef diff = difficulty();
        int limitSec = (diff != null && diff.time_limit_seconds > 0) ? diff.time_limit_seconds : 180;
        combatMaxTicks = Math.max(20, limitSec * 20);
        combatRemainingTicks = combatMaxTicks;
        lastCombatSecond = -1;

        DomainConfig.WaveDef wave = DomainWaveEngine.buildEndlessWave(endlessFloor, level.getRandom());
        activeWaveMobs.clear();
        activeWaveMobs.addAll(DomainWaveEngine.spawnWave(level, this, wave));
        level.playSound(null, layout.pylonPos(), SoundEvents.ENDER_DRAGON_GROWL, SoundSource.HOSTILE, 0.75F, 1.05F);
        broadcast(level.getServer(), Component.translatable("message.simcreative.domain.endless_floor_start",
                        endlessFloor, activeWaveMobs.size())
                .withStyle(ChatFormatting.GOLD));
    }

    private void enterEndlessBlessingPhase(MinecraftServer server, ServerLevel level) {
        endlessFloorsCleared = endlessFloor;
        EndlessRecordData records = EndlessRecordData.get(server);
        for (UUID id : participants) {
            ServerPlayer sp = server.getPlayerList().getPlayer(id);
            if (sp != null && sp.serverLevel().dimension().equals(dimensionKey)) {
                records.recordFloorClear(sp, endlessFloorsCleared);
            }
        }

        state = State.BLESSING_PICK;
        blessingRemainingTicks = 15 * 20;
        blessingPicked.clear();
        java.util.Random rng = new java.util.Random(level.getRandom().nextLong());
        java.util.List<String> three = DomainBlessing.rollThreeIds(rng);
        DomainBlessingPayload.Offer offer = new DomainBlessingPayload.Offer(endlessFloorsCleared, three);

        bossBar.setColor(BossEvent.BossBarColor.PURPLE);
        bossBar.setName(Component.translatable("bossbar.simcreative.domain.blessing", endlessFloorsCleared, 15));
        bossBar.setProgress(1.0F);

        for (UUID id : participants) {
            if (quasiSpectators.contains(id)) continue;
            ServerPlayer sp = server.getPlayerList().getPlayer(id);
            if (sp != null && sp.serverLevel().dimension().equals(dimensionKey)) {
                net.neoforged.neoforge.network.PacketDistributor.sendToPlayer(sp, offer);
            }
        }
    }

    public void handleBlessingPick(MinecraftServer server, ServerLevel level, ServerPlayer player, String blessingId, boolean cashOut) {
        if (state != State.BLESSING_PICK || !isParticipant(player.getUUID()) || isQuasiSpectator(player.getUUID())) return;
        if (cashOut) {
            achievedStars = 3;
            beginLooting(server, level);
            return;
        }
        if (blessingPicked.add(player.getUUID())) {
            DomainBlessing blessing = DomainBlessing.byId(blessingId);
            if (blessing != null) {
                blessing.apply(player);
            }
        }
        // Start next floor immediately once every alive online participant has picked
        boolean allPicked = true;
        for (UUID id : participants) {
            if (quasiSpectators.contains(id)) continue;
            ServerPlayer sp = server.getPlayerList().getPlayer(id);
            if (sp != null && sp.serverLevel().dimension().equals(dimensionKey) && !blessingPicked.contains(id)) {
                allPicked = false;
                break;
            }
        }
        if (allPicked) {
            startNextEndlessFloor(level);
        }
    }

    private void spawnNextWave(ServerLevel level) {
        currentWaveIndex++;
        if (currentWaveIndex >= waves.size()) return;
        DomainConfig.WaveDef wave = waves.get(currentWaveIndex);
        activeWaveMobs.clear();
        activeWaveMobs.addAll(DomainWaveEngine.spawnWave(level, this, wave));
        level.playSound(null, layout.pylonPos(), SoundEvents.ENDER_DRAGON_GROWL, SoundSource.HOSTILE, 0.7F, 1.1F);
        broadcast(level.getServer(), Component.translatable("message.simcreative.domain.wave_start",
                        currentWaveIndex + 1, waves.size(), activeWaveMobs.size())
                .withStyle(ChatFormatting.GOLD));
    }

    /** Admin helper to override the remaining combat timer (e.g. for testing timeout). */
    public void setCombatRemainingSeconds(int seconds) {
        if (state != State.FIGHTING) return;
        int clamped = Math.max(1, seconds);
        combatRemainingTicks = clamped * 20;
        if (combatRemainingTicks > combatMaxTicks) combatMaxTicks = combatRemainingTicks;
        lastCombatSecond = -1;
    }

    /**
     * Enters no-TP quasi-spectator mode: keeps ADVENTURE mode (blocking vanilla spectator hotbar TP),
     * grants arena-bounded flight, invulnerability, invisibility, and clears mob aggro.
     */
    public void enterQuasiSpectator(ServerPlayer player) {
        UUID id = player.getUUID();
        if (quasiSpectators.contains(id)) return;
        quasiSpectators.add(id);

        player.setHealth(player.getMaxHealth());
        player.removeAllEffects();
        player.clearFire();
        player.setGameMode(GameType.ADVENTURE);
        player.getAbilities().mayfly = true;
        player.getAbilities().flying = true;
        player.getAbilities().invulnerable = true;
        player.onUpdateAbilities();
        player.addEffect(new MobEffectInstance(MobEffects.INVISIBILITY, Integer.MAX_VALUE, 0, true, false, false));

        // Lift slightly above the death spot inside arena bounds so they immediately see the battlefield
        Vec3 clamped = layout.clampInside(player.position().add(0.0, 2.0, 0.0));
        player.teleportTo(clamped.x, clamped.y, clamped.z);

        // Drop aggro from all nearby mobs in the arena
        ServerLevel level = player.serverLevel();
        AABB box = new AABB(layout.minX(), layout.minY(), layout.minZ(), layout.maxX(), layout.maxY(), layout.maxZ());
        for (Mob mob : level.getEntitiesOfClass(Mob.class, box)) {
            if (mob.getTarget() == player) {
                mob.setTarget(null);
            }
        }

        player.displayClientMessage(
                Component.translatable("message.simcreative.domain.spectating").withStyle(ChatFormatting.GRAY),
                true);
    }

    /** Restores normal player capabilities when exiting quasi-spectator mode or leaving the domain. */
    public void exitQuasiSpectator(ServerPlayer player) {
        UUID id = player.getUUID();
        boolean wasSpec = quasiSpectators.remove(id);
        ReturnPoint rp = returnPoints.get(id);
        GameType targetMode = (rp != null && rp.previousGameType() != null) ? rp.previousGameType() : GameType.SURVIVAL;

        player.removeEffect(MobEffects.INVISIBILITY);
        if (wasSpec || player.gameMode.getGameModeForPlayer() == GameType.ADVENTURE) {
            player.setGameMode(targetMode);
        }
        if (targetMode != GameType.CREATIVE && targetMode != GameType.SPECTATOR) {
            player.getAbilities().flying = false;
            player.getAbilities().mayfly = false;
            player.getAbilities().invulnerable = false;
            player.onUpdateAbilities();
        }
    }

    public boolean areAllOnlineParticipantsDown(MinecraftServer server) {
        int activeOnline = 0;
        for (UUID id : participants) {
            ServerPlayer sp = server.getPlayerList().getPlayer(id);
            if (sp == null) continue;
            if (!sp.serverLevel().dimension().equals(dimensionKey)) continue;
            if (!quasiSpectators.contains(id)) {
                activeOnline++;
            }
        }
        return activeOnline == 0;
    }

    /**
     * Switches the instance into LOOTING state:
     * - Releases quasi-spectators so all teammates can claim their own Lootr chest rewards;
     * - Imprints or upgrades carried Memory Chips on victory;
     * - Always spawns the central Lootr reward chest holding all clear loot (full artifact sets,
     *   abundant artifact experience, upgrade crystals, L2Hostility materials, and boss drops);
     * - Starts the full loot countdown before returning everyone to base.
     */
    public void beginLooting(MinecraftServer server, ServerLevel level) {
        if (state == State.LOOTING || state == State.CLOSING) return;
        state = State.LOOTING;
        int countdownSec = DomainConfig.settings().loot_countdown_seconds;

        // Release any dead/spectating teammates onto the arena floor so they can claim Lootr rewards cleanly
        for (UUID id : new HashSet<>(quasiSpectators)) {
            ServerPlayer sp = server.getPlayerList().getPlayer(id);
            if (sp != null && sp.serverLevel().dimension().equals(dimensionKey)) {
                exitQuasiSpectator(sp);
                if (!sp.isCreative()) {
                    sp.setGameMode(GameType.SURVIVAL);
                }
                Vec3 spawn = layout.playerSpawn();
                sp.teleportTo(level, spawn.x, spawn.y, spawn.z, layout.spawnYaw(), 0.0F);
            }
        }

        // Imprint or upgrade one Memory Chip in each participant's inventory (non-Endless domains only)
        if (!isEndless()) {
            for (UUID id : participants) {
                ServerPlayer sp = server.getPlayerList().getPlayer(id);
                if (sp != null && sp.serverLevel().dimension().equals(dimensionKey)) {
                    DomainMemoryChipItem.imprintInventoryOnVictory(sp, this);
                }
            }
        }

        // Purge any Cataclysm Boss Respawner cages placed under Boss feet upon death
        purgeBossRespawners(level);

        // Always spawn the central Lootr reward chest where all domain rewards are claimed per player
        BlockPos chestPos = layout.rewardChestPos();
        lootRemainingTicks = countdownSec * 20;
        lastAnnouncedSecond = countdownSec + 1;

        level.setBlock(chestPos, Blocks.CHEST.defaultBlockState(), Block.UPDATE_ALL);
        BlockEntity be = level.getBlockEntity(chestPos);
        if (be instanceof RandomizableContainerBlockEntity lootContainer) {
            lootContainer.setLootTable(REWARD_LOOT_TABLE, level.getRandom().nextLong());
            be.setChanged();
        }

        double cx = chestPos.getX() + 0.5;
        double cy = chestPos.getY() + 1.0;
        double cz = chestPos.getZ() + 0.5;
        level.sendParticles(ParticleTypes.FLASH, cx, cy + 0.4, cz, 1, 0, 0, 0, 0);
        level.sendParticles(ParticleTypes.END_ROD, cx, cy + 1.2, cz, 36, 0.55, 1.4, 0.55, 0.06);
        level.sendParticles(ParticleTypes.ENCHANT, cx, cy + 0.8, cz, 28, 0.7, 0.8, 0.7, 0.2);

        bossBar.setColor(BossEvent.BossBarColor.YELLOW);
        bossBar.setName(Component.translatable("bossbar.simcreative.domain.looting", countdownSec));
        bossBar.setProgress(1.0F);
        broadcast(server, Component.translatable("message.simcreative.domain.cleared", countdownSec)
                .withStyle(ChatFormatting.GOLD));

        level.playSound(null, chestPos, SoundEvents.UI_TOAST_CHALLENGE_COMPLETE, SoundSource.BLOCKS, 1.2F, 1.0F);
    }

    /**
     * Ticks this domain instance on the server tick thread.
     * Returns true if the instance has finished and should now be unloaded & destroyed.
     */
    public boolean tick(MinecraftServer server, ServerLevel level) {
        if (state == State.CLOSING) return true;
        elapsedTicks++;

        // Keep players clamped inside arena bounds & enforce quasi-spectator flight/invisibility
        int presentCount = 0;
        for (UUID id : new HashSet<>(participants)) {
            ServerPlayer sp = server.getPlayerList().getPlayer(id);
            if (sp == null || !sp.serverLevel().dimension().equals(dimensionKey)) continue;
            presentCount++;

            if (layout.isOutOfBounds(sp.position())) {
                Vec3 clamped = layout.clampInside(sp.position());
                sp.teleportTo(clamped.x, clamped.y, clamped.z);
                sp.fallDistance = 0.0F;
            }
            if (quasiSpectators.contains(id)) {
                if (sp.gameMode.getGameModeForPlayer() != GameType.ADVENTURE) {
                    sp.setGameMode(GameType.ADVENTURE);
                }
                if (!sp.getAbilities().mayfly || !sp.getAbilities().invulnerable) {
                    sp.getAbilities().mayfly = true;
                    sp.getAbilities().invulnerable = true;
                    sp.onUpdateAbilities();
                }
            }
        }

        if (presentCount == 0) {
            if (++emptyTicks >= 40) {
                state = State.CLOSING;
                return true;
            }
            return false;
        }
        emptyTicks = 0;

        if (state == State.FIGHTING) {
            combatRemainingTicks--;
            DomainWaveEngine.tickLeylineDisorder(server, this, elapsedTicks);
            if (elapsedTicks % 10 == 0) {
                DomainWaveEngine.enforceArenaAggro(level, this);
                if (!bossTrackedPositions.isEmpty()) {
                    purgeBossRespawners(level);
                }
            }

            // Track wave progress and handle inter-wave transition, Endless floor clear, or final victory
            if (isEndless()) {
                int alive = DomainWaveEngine.pruneAndContainMobs(level, layout, activeWaveMobs);
                if (alive == 0) {
                    enterEndlessBlessingPhase(server, level);
                    return false;
                }
            } else if (waveDelayTicks > 0) {
                waveDelayTicks--;
                if (waveDelayTicks == 0) {
                    spawnNextWave(level);
                }
            } else if (!waves.isEmpty()) {
                int alive = DomainWaveEngine.pruneAndContainMobs(level, layout, activeWaveMobs);
                if (alive == 0) {
                    if (currentWaveIndex + 1 < waves.size()) {
                        waveDelayTicks = 60; // 3-second breather between waves
                        broadcast(server, Component.translatable("message.simcreative.domain.wave_cleared",
                                        currentWaveIndex + 1, waves.size())
                                .withStyle(ChatFormatting.GREEN));
                    } else {
                        achievedStars = currentStars(combatRemainingSeconds());
                        beginLooting(server, level);
                        return false;
                    }
                }
            }

            int sec = Math.max(0, (combatRemainingTicks + 19) / 20);
            bossBar.setProgress(Math.max(0.0F, Math.min(1.0F, (float) combatRemainingTicks / Math.max(1, combatMaxTicks))));
            if (sec != lastCombatSecond) {
                lastCombatSecond = sec;
                if (sec <= 20) {
                    bossBar.setColor(BossEvent.BossBarColor.RED);
                } else if (sec <= 60) {
                    bossBar.setColor(BossEvent.BossBarColor.YELLOW);
                } else {
                    bossBar.setColor(BossEvent.BossBarColor.BLUE);
                }
                updateCombatBossBar(sec);
                if (sec > 0 && sec <= 10) {
                    for (UUID id : participants) {
                        ServerPlayer sp = server.getPlayerList().getPlayer(id);
                        if (sp != null && sp.serverLevel().dimension().equals(dimensionKey)) {
                            sp.playNotifySound(SoundEvents.NOTE_BLOCK_HAT.value(), SoundSource.PLAYERS, 0.7F, 0.9F);
                            sp.displayClientMessage(
                                    Component.translatable("message.simcreative.domain.time_warning", sec)
                                            .withStyle(ChatFormatting.RED),
                                    true);
                        }
                    }
                }
            }
            if (combatRemainingTicks <= 0) {
                timedOut = true;
                state = State.CLOSING;
                return true;
            }
        } else if (state == State.BLESSING_PICK) {
            blessingRemainingTicks--;
            int sec = Math.max(0, (blessingRemainingTicks + 19) / 20);
            bossBar.setProgress(Math.max(0.0F, Math.min(1.0F, (float) blessingRemainingTicks / 300.0F)));
            bossBar.setName(Component.translatable("bossbar.simcreative.domain.blessing", endlessFloorsCleared, sec));
            if (blessingRemainingTicks <= 0) {
                startNextEndlessFloor(level);
            }
        } else if (state == State.LOOTING) {
            if (lootRemainingTicks % 5 == 0) {
                purgeBossRespawners(level);
            }
            if (lootRemainingTicks % 10 == 0) {
                BlockPos chestPos = layout.rewardChestPos();
                level.sendParticles(ParticleTypes.END_ROD,
                        chestPos.getX() + 0.5, chestPos.getY() + 1.5, chestPos.getZ() + 0.5,
                        4, 0.25, 1.1, 0.25, 0.02);
            }
            int totalSec = DomainConfig.settings().loot_countdown_seconds;
            int maxTicks = Math.max(20, totalSec * 20);
            lootRemainingTicks--;
            int sec = Math.max(0, (lootRemainingTicks + 19) / 20);
            bossBar.setProgress(Math.max(0.0F, Math.min(1.0F, (float) lootRemainingTicks / maxTicks)));
            if (sec != lastAnnouncedSecond) {
                lastAnnouncedSecond = sec;
                bossBar.setName(Component.translatable("bossbar.simcreative.domain.looting", sec));
                if (sec > 0 && sec <= 5) {
                    for (UUID id : participants) {
                        ServerPlayer sp = server.getPlayerList().getPlayer(id);
                        if (sp != null && sp.serverLevel().dimension().equals(dimensionKey)) {
                            sp.playNotifySound(SoundEvents.NOTE_BLOCK_HAT.value(), SoundSource.PLAYERS, 0.8F, 1.2F);
                            sp.displayClientMessage(
                                    Component.translatable("message.simcreative.domain.looting_countdown", sec)
                                            .withStyle(ChatFormatting.YELLOW),
                                    true);
                        }
                    }
                }
            }
            if (lootRemainingTicks <= 0) {
                state = State.CLOSING;
                return true;
            }
        }
        return false;
    }

    /** Safely restores and returns a single participant to their saved base return point. */
    public void evacuatePlayer(MinecraftServer server, ServerPlayer player) {
        if (player == null) return;
        bossBar.removePlayer(player);
        player.closeContainer();
        exitQuasiSpectator(player);
        DomainBlessing.clearDomainEffects(player);
        player.setHealth(player.getMaxHealth());
        player.clearFire();
        player.fallDistance = 0.0F;

        ReturnPoint rp = returnPoints.get(player.getUUID());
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

    /** Evacuates all online participants and clears the boss bar before dimension destruction. */
    public void evacuateAll(MinecraftServer server, Component reason) {
        state = State.CLOSING;
        for (UUID id : new HashSet<>(participants)) {
            ServerPlayer sp = server.getPlayerList().getPlayer(id);
            if (sp != null) {
                if (sp.serverLevel().dimension().equals(dimensionKey)) {
                    evacuatePlayer(server, sp);
                    if (reason != null) {
                        sp.displayClientMessage(reason, true);
                    }
                } else {
                    bossBar.removePlayer(sp);
                }
            }
        }
        bossBar.removeAllPlayers();
    }

    public void broadcast(MinecraftServer server, Component message) {
        for (UUID id : participants) {
            ServerPlayer sp = server.getPlayerList().getPlayer(id);
            if (sp != null && sp.serverLevel().dimension().equals(dimensionKey)) {
                sp.displayClientMessage(message, true);
            }
        }
    }

    private void updateCombatBossBar(int remainingSeconds) {
        if (isEndless()) {
            bossBar.setName(Component.translatable("bossbar.simcreative.domain.endless_fighting",
                    romanTier(tier), endlessFloor, activeWaveMobs.size(), formatTime(remainingSeconds)));
            return;
        }
        int stars = currentStars(remainingSeconds);
        String starText = switch (stars) {
            case 3 -> "★★★";
            case 2 -> "★★☆";
            default -> "★☆☆";
        };
        int waveNum = Math.max(1, Math.min(Math.max(1, waves.size()), currentWaveIndex + 1));
        int waveTotal = Math.max(1, waves.size());
        bossBar.setName(Component.translatable("bossbar.simcreative.domain.fighting",
                definition.name, romanTier(tier), waveNum, waveTotal, activeWaveMobs.size(),
                formatTime(remainingSeconds), starText));
    }

    public int currentStars(int remainingSeconds) {
        DomainConfig.DifficultyDef diff = difficulty();
        if (diff == null || diff.star_thresholds_remaining == null || diff.star_thresholds_remaining.size() < 2) {
            return 3;
        }
        int s3 = diff.star_thresholds_remaining.get(0);
        int s2 = diff.star_thresholds_remaining.get(1);
        if (remainingSeconds >= s3) return 3;
        if (remainingSeconds >= s2) return 2;
        return 1;
    }

    public static String formatTime(int totalSeconds) {
        int sec = Math.max(0, totalSeconds);
        int m = sec / 60;
        int s = sec % 60;
        return String.format("%02d:%02d", m, s);
    }

    public static String romanTier(int tier) {
        return switch (tier) {
            case 1 -> "I";
            case 2 -> "II";
            case 3 -> "III";
            case 4 -> "IV";
            default -> "V";
        };
    }
}
