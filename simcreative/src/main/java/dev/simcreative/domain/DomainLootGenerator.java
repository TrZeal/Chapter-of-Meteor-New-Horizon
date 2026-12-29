package dev.simcreative.domain;

import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.RandomSource;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.storage.loot.LootContext;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.function.Consumer;

/**
 * Dynamically populates per-player Lootr chests from config/simulated_creative/domains/ JSON,
 * mapping difficulty tiers I-V directly to L2Artifacts ranks 1-5 across all 29 artifact sets.
 */
public final class DomainLootGenerator {
    private static final List<String> ALL_FIVE_SLOTS = List.of("head", "necklace", "body", "bracelet", "belt");
    private static final List<String> HEAD_ONLY = List.of("head");
    private static final List<String> SLIMY_SLOTS = List.of("head", "body", "belt");
    private static final List<String> LONG_SHOOTER_SLOTS = List.of("head", "necklace", "bracelet", "belt");
    private static final List<String> LUCK_CLOVER_SLOTS = List.of("necklace", "body", "bracelet", "belt");

    /** All 22 complete 5-piece L2Artifacts sets (used for Boss Domains and Endless Abyss direct set rewards). */
    private static final List<String> ALL_FIVE_PIECE_SETS = List.of(
            "berserker", "executor", "archer", "froze", "physical",
            "thermal", "gilded", "poisonous", "fungus", "vampire",
            "flesh", "gluttony", "abyss_medal", "fury_of_fallen", "cell",
            "mage", "saint", "perfection", "pirate", "wrath",
            "gambler", "ancient_scroll"
    );

    private static final Map<String, List<String>> SPECIAL_SLOTS = Map.of(
            "damocles", HEAD_ONLY,
            "protection", HEAD_ONLY,
            "photosynthesis", HEAD_ONLY,
            "sun_block", HEAD_ONLY,
            "slimy", SLIMY_SLOTS,
            "long_shooter", LONG_SHOOTER_SLOTS,
            "luck_clover", LUCK_CLOVER_SLOTS
    );

    private DomainLootGenerator() { }

    public static void generate(LootContext context, Consumer<ItemStack> out) {
        RandomSource random = context.getRandom();
        DomainInstance inst = DomainManager.getByLevel(context.getLevel());
        if (inst == null) {
            emitItem(out, "l2artifacts:random_1", 1);
            return;
        }
        generateFor(inst.definition(), inst.tier(), inst.achievedStars(), inst.endlessFloorsCleared(), false, random, out);
    }

    /**
     * Generates merged direct-clear rewards delivered straight to each participant's inventory on domain victory:
     * guaranteed complete L2Artifacts set(s) plus abundant tier-matched artifact experience, upgrade crystals,
     * and boss signature drops.
     */
    public static List<ItemStack> generateDirectClearRewards(DomainConfig.DomainDefinition def,
                                                             int tier, int stars, int endlessFloorsCleared,
                                                             RandomSource random) {
        List<ItemStack> merged = new ArrayList<>();
        generateFor(def, tier, stars, endlessFloorsCleared, false, random, stack -> mergeInto(merged, stack));
        return merged;
    }

    /**
     * Rolls stackable, zero-random-NBT simulation rewards for Domain Simulator automation.
     * Kept compact (<= 9 distinct item stacks per cycle) so the 9-slot Domain Simulator never deadlocks.
     */
    public static List<ItemStack> rollSimulationRewards(DomainConfig.DomainDefinition def,
                                                        int tier, int stars, RandomSource random) {
        List<ItemStack> merged = new ArrayList<>();
        if (def == null || def.category == DomainConfig.DomainCategory.ENDLESS) return merged;
        generateFor(def, tier, stars, 0, true, random, stack -> mergeInto(merged, stack));
        return merged;
    }

    public static void generateFor(DomainConfig.DomainDefinition def, int rawTier, int rawStars,
                                   int endlessFloorsCleared, RandomSource random, Consumer<ItemStack> out) {
        generateFor(def, rawTier, rawStars, endlessFloorsCleared, false, random, out);
    }

    public static void generateFor(DomainConfig.DomainDefinition def, int rawTier, int rawStars,
                                   int endlessFloorsCleared, boolean compactForSimulator,
                                   RandomSource random, Consumer<ItemStack> out) {
        if (def == null) {
            emitItem(out, "l2artifacts:random_1", 1);
            return;
        }

        int tier = DomainConfig.clampTier(def, rawTier);
        int stars = Math.max(1, Math.min(3, rawStars));
        DomainConfig.DifficultyDef diff = def.difficultyForTier(tier);

        // 1. Endless Abyss: full 5-piece sets scaling with floors cleared + massive artifact experience & hostility loot
        // Strictly bounded to <= 26 stacks so a 27-slot Lootr chest never truncates any reward.
        if (def.category == DomainConfig.DomainCategory.ENDLESS) {
            int cleared = Math.max(1, endlessFloorsCleared);
            int fullSets = Math.min(3, 1 + cleared / 3);
            List<String> pool = new ArrayList<>(ALL_FIVE_PIECE_SETS);
            shuffle(pool, random);
            for (int i = 0; i < Math.min(fullSets, pool.size()); i++) {
                emitCompleteSet(out, pool.get(i), tier);
            }
            emitItem(out, "l2artifacts:artifact_experience_" + tier, Math.min(128, 16 + cleared * 12));
            Item randItem = resolveItem("l2artifacts:random_" + tier);
            int randCount = (randItem != Items.AIR && randItem.getDefaultMaxStackSize() >= 16)
                    ? Math.min(12, 2 + cleared / 2)
                    : Math.min(3, 1 + cleared / 4);
            emitItem(out, "l2artifacts:random_" + tier, randCount);
            emitItem(out, "l2artifacts:boost_main_" + tier, Math.min(8, 1 + cleared / 2));
            emitItem(out, "l2artifacts:boost_sub_" + tier, Math.min(8, 1 + cleared / 2));
            emitItem(out, "l2artifacts:stat_container_" + tier, Math.min(6, 1 + cleared / 4));
            emitHostilityLoot(def, tier, stars, cleared, false, random, out);
            return;
        }

        // 2. Targeted complete L2Artifacts sets + abundant tier-matched artifact experience
        List<String> eligibleSets = collectEligibleSets(def.artifact_sets, tier);
        if (!eligibleSets.isEmpty()) {
            List<String> multiPieceSets = new ArrayList<>();
            List<String> singlePieceSets = new ArrayList<>();
            for (String setId : eligibleSets) {
                List<String> slots = SPECIAL_SLOTS.getOrDefault(setId, ALL_FIVE_SLOTS);
                if (slots.size() >= 3) {
                    multiPieceSets.add(setId);
                } else {
                    singlePieceSets.add(setId);
                }
            }
            shuffle(multiPieceSets, random);
            shuffle(singlePieceSets, random);

            if (compactForSimulator) {
                // Simulator has 9 output slots: 1 complete set (<=5 slots) + exp (1) + 1 crystal (1) + container (1) <= 8
                String chosen = !multiPieceSets.isEmpty() ? multiPieceSets.get(0) : eligibleSets.get(random.nextInt(eligibleSets.size()));
                emitCompleteSet(out, chosen, tier);
                int expCount = (stars == 3) ? 48 : (stars == 2 ? 36 : 24);
                emitItem(out, "l2artifacts:artifact_experience_" + tier, expCount);
                String crystal = random.nextBoolean()
                        ? "l2artifacts:boost_main_" + tier
                        : "l2artifacts:boost_sub_" + tier;
                emitItem(out, crystal, stars);
                emitItem(out, "l2artifacts:stat_container_" + tier, stars >= 3 ? 2 : 1);
            } else {
                // Direct clear / Lootr: 1★/2★ grants 1 full multi-piece set; 3★ grants up to 2 full sets
                int multiCount = (stars >= 3) ? Math.min(2, multiPieceSets.size()) : Math.min(1, multiPieceSets.size());
                for (int i = 0; i < multiCount; i++) {
                    emitCompleteSet(out, multiPieceSets.get(i), tier);
                }
                if (multiCount == 0 && !singlePieceSets.isEmpty()) {
                    emitCompleteSet(out, singlePieceSets.get(0), tier);
                } else if (!singlePieceSets.isEmpty() && (stars >= 2 || random.nextFloat() < 0.5F)) {
                    emitCompleteSet(out, singlePieceSets.get(0), tier);
                }
                int expCount = (stars == 3) ? 48 : (stars == 2 ? 36 : 24);
                emitItem(out, "l2artifacts:artifact_experience_" + tier, expCount);
                emitItem(out, "l2artifacts:boost_main_" + tier, stars);
                emitItem(out, "l2artifacts:boost_sub_" + tier, stars);
                emitItem(out, "l2artifacts:stat_container_" + tier, stars >= 3 ? 2 : 1);
            }
        } else {
            // Boss Domains (Tiers III-V): full tier-matched 5-piece set + massive tier-matched artifact experience
            int expCount = (stars == 3) ? 64 : (stars == 2 ? 48 : 32);
            if (compactForSimulator) {
                Item randItem = resolveItem("l2artifacts:random_" + tier);
                int randCount = (randItem != Items.AIR && randItem.getDefaultMaxStackSize() >= 5) ? 5 : 2;
                emitItem(out, "l2artifacts:random_" + tier, randCount);
                emitItem(out, "l2artifacts:artifact_experience_" + tier, expCount);
                String crystal = random.nextBoolean()
                        ? "l2artifacts:boost_main_" + tier
                        : "l2artifacts:boost_sub_" + tier;
                emitItem(out, crystal, stars);
                emitItem(out, "l2artifacts:stat_container_" + tier, stars >= 2 ? 2 : 1);
            } else {
                String randomFullSet = ALL_FIVE_PIECE_SETS.get(random.nextInt(ALL_FIVE_PIECE_SETS.size()));
                emitCompleteSet(out, randomFullSet, tier);
                if (stars >= 3) {
                    emitItem(out, "l2artifacts:random_" + tier, 3);
                }
                emitItem(out, "l2artifacts:artifact_experience_" + tier, expCount);
                emitItem(out, "l2artifacts:boost_main_" + tier, stars);
                emitItem(out, "l2artifacts:boost_sub_" + tier, stars);
                emitItem(out, "l2artifacts:stat_container_" + tier, stars >= 2 ? 2 : 1);
            }
        }

        // 3. L2Hostility materials & boss addon signature extras (since mobs inside domains drop zero items)
        emitHostilityLoot(def, tier, stars, 0, compactForSimulator, random, out);
        if (!compactForSimulator && def.category == DomainConfig.DomainCategory.BOSS) {
            emitBossAddonExtras(def.id, random, out);
        }

        // 4. Guaranteed config rewards (e.g., Boss signature drops & Cataclysm music discs)
        if (diff != null && diff.guaranteed_rewards != null) {
            for (DomainConfig.RewardEntry r : diff.guaranteed_rewards) {
                if (r == null || r.item == null || r.item.isBlank()) continue;
                int count = rollCount(random, r.min, r.max);
                emitItem(out, r.item, count);
            }
        }

        // 5. Weighted bonus pool (number of draws scales with achieved stars; capped to 1 in compact simulator mode)
        if (diff != null && diff.bonus_pool != null && !diff.bonus_pool.isEmpty()) {
            int totalWeight = 0;
            for (DomainConfig.RewardEntry r : diff.bonus_pool) {
                if (r != null && r.weight > 0 && r.item != null && !r.item.isBlank()) {
                    totalWeight += r.weight;
                }
            }
            if (totalWeight > 0) {
                int draws = compactForSimulator ? 1 : stars;
                for (int i = 0; i < draws; i++) {
                    int roll = random.nextInt(totalWeight);
                    int acc = 0;
                    for (DomainConfig.RewardEntry r : diff.bonus_pool) {
                        if (r == null || r.weight <= 0 || r.item == null || r.item.isBlank()) continue;
                        acc += r.weight;
                        if (roll < acc) {
                            emitItem(out, r.item, rollCount(random, r.min, r.max));
                            break;
                        }
                    }
                }
            }
        }
    }

    /**
     * Consolidates L2Hostility progression materials into the Lootr reward chest (and automation output)
     * so disabling mob drops inside domains never blocks Miracle Ingot / Chaos Ingot crafting.
     */
    private static void emitHostilityLoot(DomainConfig.DomainDefinition def, int tier, int stars,
                                          int endlessCleared, boolean compactForSimulator,
                                          RandomSource random, Consumer<ItemStack> out) {
        if (def.category == DomainConfig.DomainCategory.ENDLESS) {
            int cleared = Math.max(1, endlessCleared);
            emitItem(out, "l2hostility:hostility_essence", Math.min(16, 2 + cleared));
            emitItem(out, "l2hostility:miracle_powder", Math.min(12, 1 + cleared / 2));
            if (cleared >= 5) {
                emitItem(out, "l2hostility:chaos_ingot", Math.min(4, cleared / 5));
            }
            return;
        }
        if (compactForSimulator) {
            if (tier >= 3) {
                emitItem(out, "l2hostility:miracle_powder", Math.max(1, tier - 2));
            } else {
                emitItem(out, "l2hostility:hostility_essence", tier);
            }
            return;
        }
        if (def.category == DomainConfig.DomainCategory.BOSS) {
            int essenceMin = Math.max(2, tier - 1);
            int essenceMax = essenceMin * 2;
            emitItem(out, "l2hostility:hostility_essence", rollCount(random, essenceMin, essenceMax));
            int miracleMin = Math.max(1, tier - 2);
            int miracleMax = miracleMin * 2;
            emitItem(out, "l2hostility:miracle_powder", rollCount(random, miracleMin, miracleMax));
            if (tier >= 4) {
                emitItem(out, "l2hostility:chaos_ingot", tier >= 5 ? rollCount(random, 1, 2) : 1);
            }
        } else {
            if (tier >= 2) {
                emitItem(out, "l2hostility:hostility_essence", rollCount(random, 1, tier));
            }
            if (tier >= 3) {
                emitItem(out, "l2hostility:miracle_powder", rollCount(random, 1, tier - 1));
            }
            if (tier >= 5 && (stars >= 3 || random.nextBoolean())) {
                emitItem(out, "l2hostility:chaos_ingot", 1);
            }
        }
    }

    /**
     * Consolidates addon boss drops (Goety & Cataclysm, Cataclysm: Spellbooks) into the central Lootr chest
     * so existing Boss Domain configs automatically award them without requiring mob floor drops.
     */
    private static void emitBossAddonExtras(String domainId, RandomSource random, Consumer<ItemStack> out) {
        if (domainId == null || domainId.isBlank()) return;
        switch (domainId) {
            case "boss_leviathan" -> {
                emitItem(out, "goety_cataclysm:abyss_essence", rollCount(random, 2, 4));
                emitItem(out, random.nextBoolean()
                        ? "cataclysm_spellbooks:leviathans_blessing"
                        : "cataclysm_spellbooks:abyssal_manuscript", 1);
            }
            case "boss_ancient_remnant" -> {
                String[] drops = {
                        "cataclysm_spellbooks:desert_spell_book",
                        "cataclysm_spellbooks:hieroglyph_manuscript",
                        "cataclysm_spellbooks:necklace_of_thoth"
                };
                emitItem(out, drops[random.nextInt(drops.length)], 1);
            }
            case "boss_ender_guardian" -> emitItem(out, "cataclysm_spellbooks:oracle_shulker_shell_script", 1);
            case "boss_netherite_monstrosity" -> emitItem(out, "cataclysm_spellbooks:encoded_print", 1);
            case "boss_ignis" -> emitItem(out, "cataclysm_spellbooks:burning_knowledge_fragment", rollCount(random, 1, 2));
            case "boss_harbinger" -> emitItem(out, "cataclysm_spellbooks:strange_disc_fragment", rollCount(random, 1, 2));
            default -> { }
        }
    }

    /** Returns the preview icon item ID for a given artifact set and tier (1..5). */
    public static String previewItemForSet(String setId, int tier) {
        if (setId == null || setId.isBlank()) return "l2artifacts:random_" + Math.max(1, Math.min(5, tier));
        String key = setId.trim().toLowerCase();
        int effectiveTier = "luck_clover".equals(key) ? 4 : Math.max(1, Math.min(5, tier));
        List<String> slots = SPECIAL_SLOTS.getOrDefault(key, ALL_FIVE_SLOTS);
        String slot = slots.get(0);
        return "l2artifacts:" + key + "_" + slot + "_" + effectiveTier;
    }

    private static List<String> collectEligibleSets(List<String> sets, int tier) {
        List<String> out = new ArrayList<>();
        if (sets == null || sets.isEmpty()) return out;
        for (String rawSet : sets) {
            if (rawSet == null || rawSet.isBlank()) continue;
            String setId = rawSet.trim().toLowerCase();
            int effectiveTier = tier;
            if ("luck_clover".equals(setId)) {
                if (tier < 4) continue;
                effectiveTier = 4;
            }
            List<String> slots = SPECIAL_SLOTS.getOrDefault(setId, ALL_FIVE_SLOTS);
            boolean anyValid = false;
            for (String slot : slots) {
                if (resolveItem("l2artifacts:" + setId + "_" + slot + "_" + effectiveTier) != Items.AIR) {
                    anyValid = true;
                    break;
                }
            }
            if (anyValid && !out.contains(setId)) {
                out.add(setId);
            }
        }
        return out;
    }

    private static boolean emitCompleteSet(Consumer<ItemStack> out, String setId, int tier) {
        if (setId == null || setId.isBlank()) return false;
        String key = setId.trim().toLowerCase();
        int effectiveTier = tier;
        if ("luck_clover".equals(key)) {
            if (tier < 4) return false;
            effectiveTier = 4;
        }
        List<String> slots = SPECIAL_SLOTS.getOrDefault(key, ALL_FIVE_SLOTS);
        boolean emitted = false;
        for (String slot : slots) {
            String id = "l2artifacts:" + key + "_" + slot + "_" + effectiveTier;
            if (resolveItem(id) != Items.AIR) {
                emitItem(out, id, 1);
                emitted = true;
            }
        }
        return emitted;
    }

    private static void shuffle(List<String> list, RandomSource random) {
        for (int i = list.size() - 1; i > 0; i--) {
            int j = random.nextInt(i + 1);
            String tmp = list.get(i);
            list.set(i, list.get(j));
            list.set(j, tmp);
        }
    }

    private static int rollCount(RandomSource random, int min, int max) {
        int lo = Math.max(1, min);
        int hi = Math.max(lo, max);
        return lo == hi ? lo : lo + random.nextInt(hi - lo + 1);
    }

    private static void mergeInto(List<ItemStack> list, ItemStack stack) {
        if (stack == null || stack.isEmpty()) return;
        int remaining = stack.getCount();
        int maxStack = Math.max(1, stack.getMaxStackSize());
        for (ItemStack existing : list) {
            if (remaining <= 0) break;
            if (ItemStack.isSameItemSameComponents(existing, stack) && existing.getCount() < maxStack) {
                int move = Math.min(remaining, maxStack - existing.getCount());
                existing.grow(move);
                remaining -= move;
            }
        }
        while (remaining > 0) {
            int n = Math.min(maxStack, remaining);
            list.add(stack.copyWithCount(n));
            remaining -= n;
        }
    }

    private static void emitItem(Consumer<ItemStack> out, String itemId, int count) {
        if (count <= 0) return;
        Item item = resolveItem(itemId);
        if (item == Items.AIR) return;
        int maxStack = Math.max(1, item.getDefaultMaxStackSize());
        int remaining = count;
        while (remaining > 0) {
            int n = Math.min(maxStack, remaining);
            out.accept(new ItemStack(item, n));
            remaining -= n;
        }
    }

    private static Item resolveItem(String id) {
        if (id == null || id.isBlank()) return Items.AIR;
        ResourceLocation loc = ResourceLocation.tryParse(id.trim());
        if (loc == null) return Items.AIR;
        return BuiltInRegistries.ITEM.get(loc);
    }
}
