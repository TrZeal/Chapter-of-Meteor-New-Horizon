package dev.simcreative.domain;

import dev.simcreative.SimCreativeMod;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Holder;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.RandomSource;
import net.minecraft.world.effect.MobEffect;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.MobSpawnType;
import net.minecraft.world.entity.NeutralMob;
import net.minecraft.world.entity.OwnableEntity;
import net.minecraft.world.entity.ai.Brain;
import net.minecraft.world.entity.ai.attributes.AttributeInstance;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.memory.MemoryModuleType;
import net.minecraft.world.entity.animal.IronGolem;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;

/**
 * Handles wave entity spawning, tier & party stat scaling, leyline disorder periodic effects,
 * and arena containment of combat mobs inside dynamic domain dimensions.
 */
public final class DomainWaveEngine {
    public static final String DOMAIN_MOB_TAG = "cmnh_domain_mob";
    public static final String DOMAIN_BOSS_TAG = "cmnh_domain_boss";
    /** Huge aggro/follow range covering the entire spherical bowl arena from any corner. */
    public static final double DOMAIN_FOLLOW_RANGE = 128.0;

    /** Result of attempting to spawn a wave, separating real spawns from config/entity creation failures. */
    public record WaveSpawnResult(List<UUID> spawnedIds, boolean bossFailed, boolean waveInvalid,
                                  int spawnedBossCount, List<String> failedEntities) {
        public boolean isEmpty() { return spawnedIds.isEmpty(); }
    }

    /** Returns true if an entity inside a domain is a boss or boss-like entity that could drop spawner blocks. */
    public static boolean isBossLikeEntity(LivingEntity living) {
        if (living == null) return false;
        if (living.getTags().contains(DOMAIN_BOSS_TAG)) return true;
        ResourceLocation key = BuiltInRegistries.ENTITY_TYPE.getKey(living.getType());
        if (key != null && "cataclysm".equals(key.getNamespace())) {
            return living.getMaxHealth() >= 100.0F;
        }
        return living.getMaxHealth() >= 200.0F;
    }

    /** Land-compatible mod bosses eligible for Endless Abyss every 5th floor (excludes aquatic-only Leviathan & Hullbreaker). */
    private static final List<String> ENDLESS_LAND_BOSSES = List.of(
            "cataclysm:ender_guardian",
            "cataclysm:netherite_monstrosity",
            "cataclysm:ignis",
            "cataclysm:the_harbinger",
            "cataclysm:ancient_remnant",
            "cataclysm:maledictus",
            "cataclysm:scylla",
            "mowziesmobs:ferrous_wroughtnaut",
            "mowziesmobs:frostmaw",
            "mowziesmobs:umvuthi",
            "mowziesmobs:sculptor",
            "alexscaves:luxtructosaurus",
            "alexscaves:tremorzilla",
            "alexscaves:forsaken",
            "ars_nouveau:wilden_boss",
            "occultism:marid_unbound",
            "goety:apostle",
            "goety:vizier",
            "goety:hostile_redstone_monstrosity",
            "goety:ender_keeper",
            "goetyhostility:wildfire",
            "irons_spellbooks:dead_king",
            "irons_spellbooks:fire_boss"
    );

    private static final List<String> ENDLESS_MOB_ROSTER = List.of(
            "cataclysm:ignited_berserker",
            "cataclysm:ignited_revenant",
            "cataclysm:aptrgangr",
            "cataclysm:elite_draugr",
            "cataclysm:kobolediator",
            "cataclysm:the_prowler",
            "cataclysm:deepling_brute",
            "cataclysm:deepling_warlock",
            "cataclysm:clawdian",
            "alexscaves:underzealot",
            "alexscaves:watcher",
            "alexscaves:brainiac",
            "neovitae:daemonium_cruoris",
            "neovitae:daemonium_ignis",
            "neovitae:daemonium_glaciaris",
            "mowziesmobs:bluff",
            "ars_nouveau:wilden_hunter",
            "occultism:afrit_wild",
            "goety:heretic",
            "goety:wither_necromancer",
            "goety:hostile_redstone_golem",
            "goetyhostility:inferno",
            "irons_spellbooks:necromancer",
            "irons_spellbooks:citadel_keeper"
    );

    private DomainWaveEngine() { }

    /** Builds an escalating Endless Abyss wave for the given floor (Boss every 5th floor, denser spawns deeper down). */
    public static DomainConfig.WaveDef buildEndlessWave(int floor, RandomSource random) {
        DomainConfig.WaveDef w = new DomainConfig.WaveDef();
        // Stat scaling is driven by L2Hostility (endless_hostility_per_floor); keep fallback multipliers clean
        double fallbackHpMult = 1.0 + Math.max(0, floor - 1) * 0.22;
        double fallbackDmgMult = 1.0 + Math.max(0, floor - 1) * 0.10;
        if (floor % 5 == 0) {
            DomainConfig.SpawnEntry boss = new DomainConfig.SpawnEntry();
            boss.entity = ENDLESS_LAND_BOSSES.get(random.nextInt(ENDLESS_LAND_BOSSES.size()));
            boss.count = 1;
            boss.boss = true;
            boss.health_mult = fallbackHpMult;
            boss.damage_mult = fallbackDmgMult;
            w.spawns.add(boss);

            int escortGroups = floor >= 15 ? 2 : 1;
            for (int g = 0; g < escortGroups; g++) {
                DomainConfig.SpawnEntry escorts = new DomainConfig.SpawnEntry();
                escorts.entity = ENDLESS_MOB_ROSTER.get(random.nextInt(ENDLESS_MOB_ROSTER.size()));
                escorts.count = Math.min(10, 3 + floor / 5);
                escorts.health_mult = fallbackHpMult * 0.85;
                escorts.damage_mult = fallbackDmgMult;
                w.spawns.add(escorts);
            }
        } else {
            int distinctTypes = 2 + (floor >= 4 ? 1 : 0) + (floor >= 10 ? 1 : 0);
            int baseCount = Math.min(10, 3 + floor / 2);
            for (int i = 0; i < distinctTypes; i++) {
                DomainConfig.SpawnEntry entry = new DomainConfig.SpawnEntry();
                entry.entity = ENDLESS_MOB_ROSTER.get(random.nextInt(ENDLESS_MOB_ROSTER.size()));
                entry.count = Math.max(2, baseCount - i);
                entry.health_mult = fallbackHpMult;
                entry.damage_mult = fallbackDmgMult;
                w.spawns.add(entry);
            }
        }
        return w;
    }

    /** Resolves configured waves for an instance, capping Artifact Domains at 2 waves max. */
    public static List<DomainConfig.WaveDef> resolveWaves(DomainConfig.DomainDefinition def, int tier) {
        DomainConfig.DifficultyDef diff = def.difficultyForTier(tier);
        if (diff != null && diff.waves != null && !diff.waves.isEmpty()) {
            if (def.category == DomainConfig.DomainCategory.ARTIFACT && diff.waves.size() > 2) {
                return diff.waves.subList(0, 2);
            }
            return diff.waves;
        }
        // Safe fallback wave so minimal/freshly authored configs still play cleanly
        DomainConfig.WaveDef fallback = new DomainConfig.WaveDef();
        DomainConfig.SpawnEntry s1 = new DomainConfig.SpawnEntry();
        s1.entity = "minecraft:wither_skeleton";
        s1.count = 3 + tier;
        DomainConfig.SpawnEntry s2 = new DomainConfig.SpawnEntry();
        s2.entity = "minecraft:blaze";
        s2.count = 2 + tier / 2;
        fallback.spawns.add(s1);
        fallback.spawns.add(s2);
        return List.of(fallback);
    }

    /** Spawns all entities of a wave, validates non-empty/boss presence, drives stats via L2Hostility, and reports failures. */
    public static WaveSpawnResult spawnWave(ServerLevel level, DomainInstance inst, DomainConfig.WaveDef wave, boolean requireBoss) {
        List<UUID> spawned = new ArrayList<>();
        List<String> failed = new ArrayList<>();
        boolean bossFailed = false;
        int spawnedBossCount = 0;
        if (wave == null || wave.spawns == null || wave.spawns.isEmpty()) {
            SimCreativeMod.LOGGER.error("秘境 {} 存在空波次配置，已拒绝按通关结算", inst.definition().id);
            failed.add("<empty_wave>");
            return new WaveSpawnResult(spawned, requireBoss, true, 0, failed);
        }

        DomainConfig.Settings s = DomainConfig.settings();
        int tier = Math.max(1, Math.min(5, inst.tier()));
        int tierIdx = tier - 1;
        int partySize = Math.max(1, inst.participants().size());

        // L2Hostility target level computation (tier base + party bonus + endless depth + leyline bonus)
        int baseL2Level = DomainConfig.tierHostilityLevel(tier);
        int partyL2Bonus = Math.max(0, partySize - 1) * s.party_extra_hostility_per_member;
        int endlessL2Bonus = inst.isEndless() ? Math.max(0, inst.endlessFloor() - 1) * s.endless_hostility_per_floor : 0;

        DomainConfig.LeylineDisorder ley = inst.definition().leyline_disorder;
        double leyHp = (ley != null && ley.mob_health_multiplier > 0) ? ley.mob_health_multiplier : 1.0;
        double leyDmg = (ley != null && ley.mob_damage_multiplier > 0) ? ley.mob_damage_multiplier : 1.0;
        int leyL2Bonus = (int) Math.round((Math.max(leyHp, leyDmg) - 1.0) * 25.0);

        // Fallback attribute multipliers (used ONLY when L2Hostility is unavailable)
        double tierHp = listScale(s.tier_health_scaling, tierIdx, 1.0);
        double tierDmg = listScale(s.tier_damage_scaling, tierIdx, 1.0);
        double partyHp = DomainConfig.partyHealthMultiplier(partySize);

        // Higher tiers spawn noticeably more non-boss mobs (Endless already scales count per floor)
        double countScale = inst.isEndless() ? 1.0 : DomainConfig.tierSpawnCountMultiplier(tier);

        RandomSource random = level.getRandom();
        int totalToSpawn = 0;
        for (DomainConfig.SpawnEntry e : wave.spawns) {
            if (e != null && e.count > 0) {
                totalToSpawn += effectiveSpawnCount(e, countScale, s.max_spawns_per_entry);
            }
        }
        int spawnIndex = 0;

        for (DomainConfig.SpawnEntry entry : wave.spawns) {
            if (entry == null) continue;
            if (entry.entity == null || entry.entity.isBlank() || entry.count <= 0) {
                if (entry.boss) {
                    SimCreativeMod.LOGGER.error("秘境 {} 首领波次条目为空或数量<=0，已中止挑战", inst.definition().id);
                    failed.add("<invalid_boss_entry>");
                    bossFailed = true;
                }
                continue;
            }
            ResourceLocation entityLoc = ResourceLocation.tryParse(entry.entity.trim());
            if (entityLoc == null) {
                SimCreativeMod.LOGGER.error("秘境 {} 波次实体 ID 非法: {}", inst.definition().id, entry.entity);
                failed.add(entry.entity);
                if (entry.boss) bossFailed = true;
                continue;
            }
            Optional<EntityType<?>> typeOpt = BuiltInRegistries.ENTITY_TYPE.getOptional(entityLoc);
            if (typeOpt.isEmpty()) {
                SimCreativeMod.LOGGER.error("秘境 {} 波次实体未注册: {}", inst.definition().id, entry.entity);
                failed.add(entry.entity);
                if (entry.boss) bossFailed = true;
                continue;
            }
            EntityType<?> type = typeOpt.get();
            int spawnCount = effectiveSpawnCount(entry, countScale, s.max_spawns_per_entry);
            int targetL2Level = Math.max(1, Math.min(3000,
                    baseL2Level + partyL2Bonus + endlessL2Bonus + leyL2Bonus
                            + (entry.boss ? s.boss_extra_hostility_level : 0)));
            boolean forceMaxTraits = true;

            double hpMult = tierHp * partyHp * leyHp * Math.max(0.1, entry.health_mult);
            double dmgMult = tierDmg * leyDmg * Math.max(0.1, entry.damage_mult);

            int entrySpawned = 0;
            for (int i = 0; i < spawnCount; i++) {
                Vec3 pos = pickSpawnPoint(level, inst.layout(), entry.boss, spawnIndex++, Math.max(1, totalToSpawn), random);
                Entity entity = type.create(level);
                if (entity == null) {
                    SimCreativeMod.LOGGER.error("秘境 {} 无法实例化实体: {}", inst.definition().id, entry.entity);
                    continue;
                }
                entity.moveTo(pos.x, pos.y, pos.z, random.nextFloat() * 360.0F, 0.0F);
                entity.addTag(DOMAIN_MOB_TAG);
                if (entry.boss) {
                    entity.addTag(DOMAIN_BOSS_TAG);
                }

                if (entity instanceof Mob mob) {
                    mob.setPersistenceRequired();
                    try {
                        mob.finalizeSpawn(level, level.getCurrentDifficultyAt(mob.blockPosition()), MobSpawnType.EVENT, null);
                    } catch (Exception ignored) {
                        // Some modded bosses override finalizeSpawn with overworld assumptions; keep spawn safe
                    }
                }

                if (level.addFreshEntity(entity)) {
                    entrySpawned++;
                    if (entry.boss) {
                        spawnedBossCount++;
                        inst.recordBossPos(entity.blockPosition());
                    }
                    if (entity instanceof LivingEntity living) {
                        boolean scaledByHostility = DomainHostilityBridge.applyDomainHostility(
                                living, targetL2Level, forceMaxTraits);
                        if (!scaledByHostility) {
                            scaleLiving(living, hpMult, dmgMult);
                        }
                        if (living instanceof Mob mob) {
                            enforcePlayerAggro(level, inst, mob, true);
                        }
                    }
                    spawned.add(entity.getUUID());
                } else {
                    SimCreativeMod.LOGGER.error("秘境 {} 实体加入世界失败: {}", inst.definition().id, entry.entity);
                }
            }
            if (entrySpawned == 0) {
                failed.add(entry.entity);
                if (entry.boss) bossFailed = true;
            }
        }
        if (requireBoss && spawnedBossCount == 0) {
            SimCreativeMod.LOGGER.error("秘境 {} 要求首领波次但未成功生成任何首领实体", inst.definition().id);
            failed.add("<missing_required_boss>");
            bossFailed = true;
        }
        boolean waveInvalid = spawned.isEmpty();
        return new WaveSpawnResult(spawned, bossFailed, waveInvalid, spawnedBossCount, failed);
    }

    private static int effectiveSpawnCount(DomainConfig.SpawnEntry entry, double tierCountScale, int maxPerEntry) {
        if (entry.boss) return Math.max(1, entry.count);
        int scaled = (int) Math.round(entry.count * tierCountScale);
        return Math.max(1, Math.min(maxPerEntry, scaled));
    }

    /** Applies configured periodic leyline disorder effects to all alive (non-spectator) players in the arena. */
    public static void tickLeylineDisorder(MinecraftServer server, DomainInstance inst, int fightingTicks) {
        DomainConfig.LeylineDisorder ley = inst.definition().leyline_disorder;
        if (ley == null || ley.player_effects == null || ley.player_effects.isEmpty()) return;

        for (DomainConfig.LeylineEffect eff : ley.player_effects) {
            if (eff == null || eff.effect == null || eff.effect.isBlank()) continue;
            int interval = Math.max(20, eff.interval_ticks);
            if (fightingTicks != 1 && fightingTicks % interval != 0) continue;

            ResourceLocation effectLoc = ResourceLocation.tryParse(eff.effect.trim());
            if (effectLoc == null) continue;
            Optional<Holder.Reference<MobEffect>> holder = BuiltInRegistries.MOB_EFFECT.getHolder(effectLoc);
            if (holder.isEmpty()) continue;

            int duration = Math.max(40, eff.duration_ticks);
            int amp = Math.max(0, eff.amplifier);
            for (UUID id : inst.participants()) {
                if (inst.isQuasiSpectator(id)) continue;
                ServerPlayer sp = server.getPlayerList().getPlayer(id);
                if (sp != null && sp.serverLevel().dimension().equals(inst.dimensionKey())) {
                    DomainBlessing.grantDomainEffect(sp, new MobEffectInstance(holder.get(), duration, amp, true, true));
                }
            }
        }
    }

    /** Counts alive tracked wave mobs, pruning dead/removed UUIDs and clamping strays back inside bounds. */
    public static int pruneAndContainMobs(ServerLevel level, DomainArenaBuilder.ArenaLayout layout, Set<UUID> activeMobIds) {
        if (activeMobIds.isEmpty()) return 0;
        List<UUID> dead = null;
        for (UUID id : activeMobIds) {
            Entity e = level.getEntity(id);
            if (e == null || !e.isAlive() || e.isRemoved()) {
                if (dead == null) dead = new ArrayList<>();
                dead.add(id);
                continue;
            }
            if (layout.isOutOfBounds(e.position())) {
                Vec3 clamped = layout.clampInside(e.position());
                e.teleportTo(clamped.x, clamped.y, clamped.z);
                e.setDeltaMovement(Vec3.ZERO);
            }
        }
        if (dead != null) {
            for (UUID id : dead) activeMobIds.remove(id);
        }
        return activeMobIds.size();
    }

    /**
     * Returns true if this mob inside an Astral Domain is an arena combat enemy (including wave mobs and
     * boss-summoned minions owned by another boss), excluding players' own tamed pets, summoned servants,
     * and player-built golems.
     */
    public static boolean isDomainEnemyMob(Mob mob) {
        return isDomainEnemyMob(mob, null);
    }

    public static boolean isDomainEnemyMob(Mob mob, DomainInstance inst) {
        if (mob == null) return false;
        if (mob.getTags().contains(DOMAIN_MOB_TAG)) return true;
        if (mob instanceof OwnableEntity own && own.getOwnerUUID() != null) {
            UUID ownerId = own.getOwnerUUID();
            if (inst != null && inst.participants().contains(ownerId)) return false;
            if (mob.level() instanceof ServerLevel sl) {
                if (sl.getServer().getPlayerList().getPlayer(ownerId) != null) return false;
                Entity ownerEnt = sl.getEntity(ownerId);
                if (ownerEnt instanceof Player) return false;
                // Boss-summoned servant (owner is a non-player mob/boss) -> treat as domain enemy
                if (ownerEnt instanceof Mob) return true;
            }
            return false;
        }
        if (mob instanceof IronGolem ig && ig.isPlayerCreated()) return false;
        return true;
    }

    /** Finds the nearest alive, non-spectator, non-creative participant inside the domain arena. */
    public static ServerPlayer findNearestCombatPlayer(ServerLevel level, DomainInstance inst, Entity from) {
        if (level == null || inst == null || from == null) return null;
        MinecraftServer server = level.getServer();
        ServerPlayer best = null;
        double bestDistSq = Double.MAX_VALUE;
        for (UUID id : inst.participants()) {
            if (inst.isQuasiSpectator(id)) continue;
            ServerPlayer sp = server.getPlayerList().getPlayer(id);
            if (sp == null || !sp.isAlive() || sp.isCreative() || sp.isSpectator()) continue;
            if (!sp.serverLevel().dimension().equals(inst.dimensionKey())) continue;
            double dSq = sp.distanceToSqr(from);
            if (dSq < bestDistSq) {
                bestDistSq = dSq;
                best = sp;
            }
        }
        return best;
    }

    public static boolean isValidCombatPlayer(DomainInstance inst, LivingEntity entity) {
        return entity instanceof ServerPlayer sp
                && sp.isAlive()
                && !sp.isCreative()
                && !sp.isSpectator()
                && inst != null
                && !inst.isQuasiSpectator(sp.getUUID())
                && sp.serverLevel().dimension().equals(inst.dimensionKey());
    }

    /**
     * Forces any domain enemy mob (hostile or neutral, goal-based or brain-based) to maintain a huge
     * 128-block aggro range and target ONLY alive players, preventing infighting even after friendly fire.
     */
    public static void enforcePlayerAggro(ServerLevel level, DomainInstance inst, Mob mob, boolean boostRange) {
        if (level == null || inst == null || mob == null || !mob.isAlive() || !isDomainEnemyMob(mob)) return;

        if (boostRange) {
            AttributeInstance follow = mob.getAttribute(Attributes.FOLLOW_RANGE);
            if (follow != null && follow.getBaseValue() < DOMAIN_FOLLOW_RANGE) {
                follow.setBaseValue(DOMAIN_FOLLOW_RANGE);
            }
        }

        ServerPlayer target = findNearestCombatPlayer(level, inst, mob);
        if (target == null) {
            if (mob.getTarget() != null && !(mob.getTarget() instanceof Player)) {
                mob.setTarget(null);
            }
            return;
        }

        LivingEntity curTarget = mob.getTarget();
        if (!isValidCombatPlayer(inst, curTarget)) {
            mob.setTarget(target);
        }

        LivingEntity lastHurt = mob.getLastHurtByMob();
        if (lastHurt == null || !isValidCombatPlayer(inst, lastHurt)) {
            mob.setLastHurtByMob(target);
        }

        if (mob instanceof NeutralMob neutral) {
            neutral.setPersistentAngerTarget(target.getUUID());
            neutral.setRemainingPersistentAngerTime(20 * 600);
        }

        try {
            Brain<?> brain = mob.getBrain();
            if (brain != null) {
                Optional<LivingEntity> curBrainTarget = brain.getMemoryInternal(MemoryModuleType.ATTACK_TARGET);
                if (curBrainTarget == null || curBrainTarget.isEmpty() || !isValidCombatPlayer(inst, curBrainTarget.get())) {
                    brain.setMemory(MemoryModuleType.ATTACK_TARGET, target);
                }
                brain.setMemory(MemoryModuleType.ANGRY_AT, target.getUUID());
                Optional<LivingEntity> hurtMem = brain.getMemoryInternal(MemoryModuleType.HURT_BY_ENTITY);
                if (hurtMem != null && hurtMem.isPresent() && !isValidCombatPlayer(inst, hurtMem.get())) {
                    brain.setMemory(MemoryModuleType.HURT_BY_ENTITY, target);
                }
            }
        } catch (Throwable ignored) {
            // Non-brain or custom modded entities safely fall back to Mob.setTarget()
        }
    }

    /** Periodically refreshes player-only aggro across all enemy mobs in the active arena (including boss adds). */
    public static void enforceArenaAggro(ServerLevel level, DomainInstance inst) {
        if (level == null || inst == null) return;
        DomainArenaBuilder.ArenaLayout layout = inst.layout();
        AABB box = new AABB(layout.minX() - 4, layout.minY() - 4, layout.minZ() - 4,
                layout.maxX() + 4, layout.maxY() + 4, layout.maxZ() + 4);
        for (Mob mob : level.getEntitiesOfClass(Mob.class, box)) {
            if (isDomainEnemyMob(mob)) {
                enforcePlayerAggro(level, inst, mob, false);
            }
        }
    }

    private static void scaleLiving(LivingEntity living, double hpMult, double dmgMult) {
        AttributeInstance maxHp = living.getAttribute(Attributes.MAX_HEALTH);
        if (maxHp != null && Double.isFinite(hpMult) && Math.abs(hpMult - 1.0) > 0.01) {
            double newHp = Math.max(4.0, Math.min(200_000.0, maxHp.getBaseValue() * hpMult));
            maxHp.setBaseValue(newHp);
            living.setHealth((float) newHp);
        }
        AttributeInstance atk = living.getAttribute(Attributes.ATTACK_DAMAGE);
        if (atk != null && Double.isFinite(dmgMult) && Math.abs(dmgMult - 1.0) > 0.01) {
            double newDmg = Math.max(1.0, Math.min(2000.0, atk.getBaseValue() * dmgMult));
            atk.setBaseValue(newDmg);
        }
    }

    private static Vec3 pickSpawnPoint(ServerLevel level, DomainArenaBuilder.ArenaLayout layout,
                                       boolean isBoss, int index, int total, RandomSource random) {
        if (layout.type() == DomainConfig.ArenaType.VAST_OCEAN) {
            // Spawn aquatic mobs & Leviathan/Hullbreaker inside the deep central ocean bowl
            double angle = (total <= 1) ? -Math.PI / 2.0 : (index * (2.0 * Math.PI / total));
            double r = isBoss ? 8.0 : (10.0 + random.nextDouble() * 10.0);
            double x = Math.cos(angle) * r;
            double z = Math.sin(angle) * r - 6.0;
            double y = layout.minY() + 12.0 + (isBoss ? 6.0 : random.nextDouble() * 10.0);
            return layout.clampInside(new Vec3(x, y, z));
        }

        if (layout.type() == DomainConfig.ArenaType.PARKOUR_PLATFORM) {
            // Spawn around the elevated top dojo platform around the pylon
            BlockPos pylon = layout.pylonPos();
            double angle = index * (2.0 * Math.PI / Math.max(1, total));
            double r = isBoss ? 4.0 : 8.5;
            double x = pylon.getX() + 0.5 + Math.cos(angle) * r;
            double z = pylon.getZ() + 0.5 + Math.sin(angle) * r;
            return layout.clampInside(new Vec3(x, pylon.getY() + 0.2, z));
        }

        // VOID_CIRCLE (spherical bowl) or NATIVE_STRUCTURE: radial ring around the central pylon
        BlockPos pylon = layout.pylonPos();
        double angle = index * (2.0 * Math.PI / Math.max(1, total)) + (random.nextDouble() - 0.5) * 0.25;
        double maxR = Math.max(5.0, Math.min(12.0, layout.circleRadius() * 0.3));
        double r = isBoss ? Math.min(6.0, maxR * 0.5) : (5.0 + random.nextDouble() * (maxR - 4.0));
        int sx = (int) Math.round(pylon.getX() + Math.cos(angle) * r);
        int sz = (int) Math.round(pylon.getZ() + Math.sin(angle) * r);
        int sy = findSurfaceY(level, sx, sz, pylon.getY(), layout.minY(), layout.maxY());
        return layout.clampInside(new Vec3(sx + 0.5, sy, sz + 0.5));
    }

    private static int findSurfaceY(ServerLevel level, int x, int z, int preferredY, int minY, int maxY) {
        BlockPos.MutableBlockPos p = new BlockPos.MutableBlockPos();
        for (int dy = 0; dy <= 12; dy++) {
            for (int sign : new int[]{1, -1}) {
                int y = preferredY + dy * sign;
                if (y <= minY || y >= maxY - 2) continue;
                BlockState below = level.getBlockState(p.set(x, y - 1, z));
                BlockState at = level.getBlockState(p.set(x, y, z));
                BlockState above = level.getBlockState(p.set(x, y + 1, z));
                if (!below.isAir() && below.blocksMotion() && at.isAir() && above.isAir()) {
                    return y;
                }
            }
        }
        return preferredY;
    }

    private static double listScale(List<Double> list, int idx, double fallback) {
        if (list == null || list.isEmpty()) return fallback;
        int clamped = Math.max(0, Math.min(list.size() - 1, idx));
        Double v = list.get(clamped);
        return (v != null && Double.isFinite(v) && v > 0) ? v : fallback;
    }
}
