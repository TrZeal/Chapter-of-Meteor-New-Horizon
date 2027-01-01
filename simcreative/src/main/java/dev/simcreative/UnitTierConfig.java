package dev.simcreative;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import net.minecraft.core.component.DataComponentPatch;
import net.minecraft.core.component.DataComponentType;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.tags.TagKey;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.component.CustomData;
import net.neoforged.fml.loading.FMLPaths;

import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;

/**
 * Unified server-authoritative minimum-tier and independent ban policy for ordinary
 * Creative Resource Units (I–V).
 *
 * <ul>
 *   <li>{@code minTier} is strictly integer {@code 1..5}; using {@code 6} to encode a ban is explicitly rejected.</li>
 *   <li>Ordinary-disk bans live in independent {@code banned_items}, {@code banned_tags}, and
 *       {@code banned_namespaces} sections plus a hardcoded safety floor ({@code avaritia:infinity_catalyst},
 *       {@code simcreative:postdoc_certificate}, {@code simcreative:domain_memory_chip}).</li>
 *   <li>General Creative Unit ({@code simcreative:creative_unit}) is completely exempt from this policy.</li>
 *   <li>Strict fail-closed validation: missing file, empty object {@code {}}, legacy empty {@code {"rules":[]}},
 *       missing required top-level {@code rules}/{@code banned_items} arrays, empty {@code rules} or
 *       {@code banned_items}, missing {@code avaritia:infinity_catalyst} in {@code banned_items}, or any
 *       malformed field/type/tier are rejected. On reload error, the last valid snapshot is retained; on cold-start
 *       failure with no valid snapshot, ordinary-disk learning and withdrawal remain halted with an ERROR log.</li>
 * </ul>
 */
public final class UnitTierConfig {
    public static final int MIN_TIER = 1;
    public static final int MAX_TIER = 5;
    public static final ResourceLocation INFINITY_CATALYST_ID =
            ResourceLocation.fromNamespaceAndPath("avaritia", "infinity_catalyst");

    private static final Set<String> HARDCODED_BANNED_ITEMS = Set.of(
            "avaritia:infinity_catalyst",
            "simcreative:postdoc_certificate",
            "simcreative:domain_memory_chip",
            "cmnh:eye_the_nether",
            "cmnh:eye_the_end",
            "cmnh:eye_moon",
            "cmnh:eye_mars",
            "cmnh:eye_venus",
            "cmnh:eye_mercury",
            "cmnh:eye_glacio"
    );

    public enum Eligibility {
        ALLOWED,
        CONFIG_INVALID,
        EMPTY_OR_SPECIAL,
        FOREIGN_DATA,
        BANNED,
        TIER_TOO_LOW
    }

    public record Rule(String match, int minTier) { }

    private record PolicySnapshot(
            boolean loaded,
            List<Rule> rules,
            Set<String> bannedExact,
            List<String> bannedPatterns,
            List<TagKey<Item>> bannedTags,
            Set<String> bannedNamespaces
    ) {
        static final PolicySnapshot UNLOADED = new PolicySnapshot(
                false, List.of(), Set.of(), List.of(), List.of(), Set.of()
        );
    }

    private static volatile PolicySnapshot active = PolicySnapshot.UNLOADED;
    private static volatile PolicySnapshot clientSynced = PolicySnapshot.UNLOADED;
    private static volatile boolean hasClientSync = false;

    private UnitTierConfig() { }

    public static synchronized boolean reload() {
        Path file = FMLPaths.CONFIGDIR.get().resolve("simulated_creative").resolve("unit_tiers.json");
        return reloadFromPath(file);
    }

    /** Public path-parameterized reload used by runtime and offline regression tests. */
    public static synchronized boolean reloadFromPath(Path file) {
        try {
            if (file == null || !Files.exists(file) || !Files.isRegularFile(file)) {
                throw new IllegalStateException("Required config file is missing: " + file);
            }
            String rawText = Files.readString(file, StandardCharsets.UTF_8);
            PolicySnapshot parsed = parseStrict(rawText);
            active = parsed;
            SimCreativeMod.LOGGER.info(
                    "Loaded unit_tiers.json: {} tier rules, {} exact bans, {} pattern bans, {} tag bans, {} namespace bans.",
                    parsed.rules().size(), parsed.bannedExact().size(), parsed.bannedPatterns().size(),
                    parsed.bannedTags().size(), parsed.bannedNamespaces().size()
            );
            return true;
        } catch (Exception e) {
            if (active.loaded()) {
                SimCreativeMod.LOGGER.error(
                        "Rejected invalid {}; retaining previous valid ordinary-disk policy (rules={}, bans={}): {}",
                        file, active.rules().size(), active.bannedExact().size(), e.toString()
                );
            } else {
                SimCreativeMod.LOGGER.error(
                        "Rejected invalid or missing {} on cold start; ordinary-disk learning & withdrawal are HALTED until fixed: {}",
                        file, e.toString()
                );
            }
            try {
                if (file != null && Files.exists(file) && Files.isRegularFile(file)) {
                    Files.writeString(file.resolveSibling("unit_tiers.invalid.json"),
                            Files.readString(file, StandardCharsets.UTF_8), StandardCharsets.UTF_8);
                }
            } catch (Exception ignored) { }
            return false;
        }
    }

    /** Resets server-side active policy snapshot (called on ServerStoppedEvent to prevent cross-session bleed). */
    public static synchronized void clearServerSnapshot() {
        active = PolicySnapshot.UNLOADED;
    }

    /** Resets both server and client policy snapshots for isolated offline tests only. */
    public static synchronized void resetForTest() {
        active = PolicySnapshot.UNLOADED;
        clientSynced = PolicySnapshot.UNLOADED;
        hasClientSync = false;
    }

    public static ModNetwork.TierPolicyPayload toClientPayload() {
        PolicySnapshot snap = active;
        if (!snap.loaded()) {
            return new ModNetwork.TierPolicyPayload(false, List.of(), List.of(), List.of(), List.of(), List.of(), List.of());
        }
        List<String> tagStrings = new ArrayList<>(snap.bannedTags().size());
        for (TagKey<Item> t : snap.bannedTags()) tagStrings.add(t.location().toString());
        List<String> ruleMatches = new ArrayList<>(snap.rules().size());
        List<Integer> ruleTiers = new ArrayList<>(snap.rules().size());
        for (Rule r : snap.rules()) {
            ruleMatches.add(r.match());
            ruleTiers.add(r.minTier());
        }
        return new ModNetwork.TierPolicyPayload(
                true,
                List.copyOf(snap.bannedExact()),
                List.copyOf(snap.bannedPatterns()),
                List.copyOf(tagStrings),
                List.copyOf(snap.bannedNamespaces()),
                List.copyOf(ruleMatches),
                List.copyOf(ruleTiers)
        );
    }

    public static void applyClientSnapshot(ModNetwork.TierPolicyPayload payload) {
        if (payload == null || !payload.valid()) {
            clientSynced = PolicySnapshot.UNLOADED;
            hasClientSync = true;
            return;
        }
        List<Rule> rules = new ArrayList<>();
        int n = Math.min(payload.ruleMatches().size(), payload.ruleTiers().size());
        for (int i = 0; i < n; i++) {
            int t = Math.max(MIN_TIER, Math.min(MAX_TIER, payload.ruleTiers().get(i)));
            rules.add(new Rule(payload.ruleMatches().get(i), t));
        }
        List<TagKey<Item>> tags = new ArrayList<>();
        for (String ts : payload.bannedTags()) {
            ResourceLocation rl = ResourceLocation.tryParse(ts);
            if (rl != null) tags.add(TagKey.create(Registries.ITEM, rl));
        }
        clientSynced = new PolicySnapshot(
                true,
                List.copyOf(rules),
                Set.copyOf(payload.bannedExact()),
                List.copyOf(payload.bannedPatterns()),
                List.copyOf(tags),
                Set.copyOf(payload.bannedNamespaces())
        );
        hasClientSync = true;
    }

    public static void clearClientSnapshot() {
        clientSynced = PolicySnapshot.UNLOADED;
        hasClientSync = false;
    }

    /**
     * Evaluates an entry inside a handheld GeneralDiskItem for client tooltip display.
     * Strictly prefers the current connection's S2C-synced snapshot whenever present (including
     * invalid-policy snapshots!) so a stale singleplayer {@code active} snapshot can never pollute
     * a subsequent remote server session.
     */
    public static Optional<Eligibility> checkForClientTooltip(ItemStack bareStack, int diskTier) {
        if (hasClientSync) {
            if (!clientSynced.loaded()) return Optional.of(Eligibility.CONFIG_INVALID);
            return Optional.of(checkOrdinaryEntryAgainst(clientSynced, bareStack, diskTier));
        }
        if (active.loaded()) {
            return Optional.of(checkOrdinaryEntryAgainst(active, bareStack, diskTier));
        }
        return Optional.empty();
    }

    /** Public strict validator usable both at runtime and in offline contract tests. */
    public static void validateJsonStrict(String rawText) {
        parseStrict(rawText);
    }

    private static PolicySnapshot parseStrict(String rawText) {
        if (rawText == null || rawText.isBlank()) {
            throw new IllegalArgumentException("unit_tiers.json cannot be empty");
        }
        JsonElement elem = JsonParser.parseString(rawText);
        if (elem == null || !elem.isJsonObject()) {
            throw new IllegalArgumentException("Root element must be a JSON object");
        }
        JsonObject root = elem.getAsJsonObject();

        // Require explicit top-level 'rules' and 'banned_items' arrays so {} or legacy {"rules":[]} can never relax rules
        if (!root.has("rules") || !root.get("rules").isJsonArray()) {
            throw new IllegalArgumentException("Missing required top-level JSON array 'rules'");
        }
        if (!root.has("banned_items") || !root.get("banned_items").isJsonArray()) {
            throw new IllegalArgumentException("Missing required top-level JSON array 'banned_items'");
        }

        JsonArray arr = root.getAsJsonArray("rules");
        if (arr.isEmpty()) {
            throw new IllegalArgumentException("'rules' array cannot be empty (refusing to relax tier requirements to Tier I)");
        }
        List<Rule> parsedRules = new ArrayList<>(arr.size());
        for (int i = 0; i < arr.size(); i++) {
            JsonElement entry = arr.get(i);
            if (!entry.isJsonObject()) {
                throw new IllegalArgumentException("rules[" + i + "] must be an object");
            }
            JsonObject obj = entry.getAsJsonObject();
            if (!obj.has("match") || !obj.get("match").isJsonPrimitive() || !obj.get("match").getAsJsonPrimitive().isString()) {
                throw new IllegalArgumentException("rules[" + i + "].match must be a string");
            }
            String match = obj.get("match").getAsString().trim();
            if (match.isEmpty()) {
                throw new IllegalArgumentException("rules[" + i + "].match cannot be blank");
            }
            if (!obj.has("minTier") || !obj.get("minTier").isJsonPrimitive() || !obj.get("minTier").getAsJsonPrimitive().isNumber()) {
                throw new IllegalArgumentException("rules[" + i + "].minTier must be an integer 1..5");
            }
            double rawTier = obj.get("minTier").getAsDouble();
            int tier = (int) rawTier;
            if (rawTier != tier || tier < MIN_TIER || tier > MAX_TIER) {
                throw new IllegalArgumentException(
                        "rules[" + i + "] (" + match + ") has invalid minTier=" + rawTier
                                + "; must be integer 1..5 (use banned_items for bans, never 6)"
                );
            }
            parsedRules.add(new Rule(match, tier));
        }

        List<String> rawBannedItems = readStringArray(root, "banned_items", true);
        if (rawBannedItems.isEmpty()) {
            throw new IllegalArgumentException("'banned_items' array cannot be empty");
        }

        Set<String> bannedExact = new HashSet<>();
        List<String> bannedPatterns = new ArrayList<>();
        List<TagKey<Item>> bannedTags = new ArrayList<>();
        Set<String> bannedNamespaces = new HashSet<>();

        for (String raw : rawBannedItems) {
            if (raw.startsWith("#")) {
                ResourceLocation tagId = ResourceLocation.tryParse(raw.substring(1));
                if (tagId == null) {
                    throw new IllegalArgumentException("Invalid tag in banned_items: " + raw);
                }
                bannedTags.add(TagKey.create(Registries.ITEM, tagId));
            } else if (raw.endsWith(":*")) {
                String ns = raw.substring(0, raw.length() - 2);
                if (ns.isEmpty()) {
                    throw new IllegalArgumentException("Invalid namespace wildcard in banned_items: " + raw);
                }
                bannedNamespaces.add(ns);
            } else if (raw.indexOf('*') >= 0 || raw.indexOf('?') >= 0) {
                bannedPatterns.add(raw);
            } else {
                ResourceLocation rl = ResourceLocation.tryParse(raw);
                if (rl == null) {
                    throw new IllegalArgumentException("Invalid item id in banned_items: " + raw);
                }
                bannedExact.add(rl.toString());
            }
        }

        if (!bannedExact.contains(INFINITY_CATALYST_ID.toString())) {
            throw new IllegalArgumentException("'banned_items' must include " + INFINITY_CATALYST_ID);
        }

        for (String raw : readStringArray(root, "banned_tags", false)) {
            String stripped = raw.startsWith("#") ? raw.substring(1) : raw;
            ResourceLocation tagId = ResourceLocation.tryParse(stripped);
            if (tagId == null) {
                throw new IllegalArgumentException("Invalid tag in banned_tags: " + raw);
            }
            bannedTags.add(TagKey.create(Registries.ITEM, tagId));
        }

        for (String raw : readStringArray(root, "banned_namespaces", false)) {
            String ns = raw.endsWith(":*") ? raw.substring(0, raw.length() - 2) : raw;
            if (ns.isEmpty() || ns.contains(":")) {
                throw new IllegalArgumentException("Invalid namespace in banned_namespaces: " + raw);
            }
            bannedNamespaces.add(ns);
        }

        return new PolicySnapshot(
                true,
                List.copyOf(parsedRules),
                Set.copyOf(bannedExact),
                List.copyOf(bannedPatterns),
                List.copyOf(bannedTags),
                Set.copyOf(bannedNamespaces)
        );
    }

    private static List<String> readStringArray(JsonObject root, String field, boolean required) {
        if (!root.has(field)) {
            if (required) {
                throw new IllegalArgumentException("Missing required field '" + field + "'");
            }
            return List.of();
        }
        if (!root.get(field).isJsonArray()) {
            throw new IllegalArgumentException("'" + field + "' must be a JSON array");
        }
        JsonArray arr = root.getAsJsonArray(field);
        List<String> out = new ArrayList<>(arr.size());
        for (int i = 0; i < arr.size(); i++) {
            JsonElement e = arr.get(i);
            if (!e.isJsonPrimitive() || !e.getAsJsonPrimitive().isString()) {
                throw new IllegalArgumentException(field + "[" + i + "] must be a string");
            }
            String s = e.getAsString().trim();
            if (s.isEmpty()) {
                throw new IllegalArgumentException(field + "[" + i + "] cannot be blank");
            }
            out.add(s);
        }
        return out;
    }

    public static boolean isConfigLoaded() {
        return active.loaded();
    }

    public static boolean isInfinityCatalyst(ItemStack stack) {
        if (stack == null || stack.isEmpty()) return false;
        ResourceLocation id = BuiltInRegistries.ITEM.getKey(stack.getItem());
        return INFINITY_CATALYST_ID.equals(id);
    }

    /** True for SimCreative dedicated cards/units that never act as ordinary item samples. */
    public static boolean isDedicatedNonSample(ItemStack stack) {
        if (stack == null || stack.isEmpty()) return true;
        Item item = stack.getItem();
        return item instanceof ModItems.GeneralDiskItem
                || item instanceof ModItems.AbilityUnitItem
                || item instanceof ModItems.CreativeUnitItem
                || item instanceof ModItems.BindingCardItem
                || item instanceof ModItems.ModuleItem;
    }

    /**
     * True when the stack carries non-default DataComponents (container contents, enchantments,
     * damage > 0, custom name, custom NBT, singularity type, etc.) that cannot be faithfully
     * represented by a bare item ID in an ordinary Creative Resource Unit.
     */
    public static boolean hasForeignData(ItemStack stack) {
        if (stack == null || stack.isEmpty()) return false;
        DataComponentPatch patch = stack.getComponentsPatch();
        if (patch.isEmpty()) return false;
        for (Map.Entry<DataComponentType<?>, Optional<?>> entry : patch.entrySet()) {
            DataComponentType<?> type = entry.getKey();
            Optional<?> opt = entry.getValue();
            if (opt.isEmpty()) {
                return true;
            }
            Object value = opt.get();
            if (type == DataComponents.DAMAGE && value instanceof Integer dmg && dmg == 0) {
                continue;
            }
            if (type == DataComponents.CUSTOM_DATA && value instanceof CustomData cd && cd.isEmpty()) {
                continue;
            }
            return true;
        }
        return false;
    }

    /** True when the item is independently banned from ordinary Creative Resource Units (I–V). */
    public static boolean isBanned(ItemStack stack) {
        return isBannedAgainst(active, stack);
    }

    private static boolean isBannedAgainst(PolicySnapshot snap, ItemStack stack) {
        if (stack == null || stack.isEmpty()) return false;
        ResourceLocation id = BuiltInRegistries.ITEM.getKey(stack.getItem());
        if (id == null) return true;
        String idStr = id.toString();
        if (HARDCODED_BANNED_ITEMS.contains(idStr)) return true;

        if (!snap.loaded()) return true;
        if (snap.bannedExact().contains(idStr)) return true;
        if (snap.bannedNamespaces().contains(id.getNamespace())) return true;
        for (TagKey<Item> tag : snap.bannedTags()) {
            if (stack.is(tag)) return true;
        }
        for (String pattern : snap.bannedPatterns()) {
            if (globMatches(pattern, idStr)) return true;
        }
        return false;
    }

    /** Minimum ordinary Creative Resource Unit tier required (strictly 1..5). */
    public static int minTier(ItemStack stack) {
        return minTierAgainst(active, stack);
    }

    private static int minTierAgainst(PolicySnapshot snap, ItemStack stack) {
        if (stack == null || stack.isEmpty()) return MIN_TIER;
        int tier = MIN_TIER;
        for (Rule rule : snap.rules()) {
            if (matches(stack, rule.match())) {
                tier = Math.max(tier, rule.minTier());
            }
        }
        return Math.max(MIN_TIER, Math.min(MAX_TIER, tier));
    }

    /**
     * Unified eligibility check for an incoming sample stack entering an ordinary Creative Resource Unit
     * (reused across ordinary learning, pending-activation continuation, and catalyst direct activation).
     */
    public static Eligibility checkOrdinarySample(ItemStack stack, int diskTier) {
        if (!active.loaded()) return Eligibility.CONFIG_INVALID;
        if (stack == null || stack.isEmpty() || isDedicatedNonSample(stack)) return Eligibility.EMPTY_OR_SPECIAL;
        if (isBannedAgainst(active, stack)) return Eligibility.BANNED;
        if (hasForeignData(stack)) return Eligibility.FOREIGN_DATA;
        if (diskTier < minTierAgainst(active, stack)) return Eligibility.TIER_TOO_LOW;
        return Eligibility.ALLOWED;
    }

    /**
     * Unified eligibility check for an already-recorded ID inside an ordinary Creative Resource Unit
     * (reused across catalog exposure, terminal withdrawal, and read-only disk inspection).
     * General Creative Unit ({@code simcreative:creative_unit}) bypasses this completely.
     */
    public static Eligibility checkOrdinaryEntry(ItemStack bareStack, int diskTier) {
        return checkOrdinaryEntryAgainst(active, bareStack, diskTier);
    }

    private static Eligibility checkOrdinaryEntryAgainst(PolicySnapshot snap, ItemStack bareStack, int diskTier) {
        if (!snap.loaded()) return Eligibility.CONFIG_INVALID;
        if (bareStack == null || bareStack.isEmpty() || isDedicatedNonSample(bareStack)) {
            return Eligibility.EMPTY_OR_SPECIAL;
        }
        if (isBannedAgainst(snap, bareStack)) return Eligibility.BANNED;
        if (diskTier < minTierAgainst(snap, bareStack)) return Eligibility.TIER_TOO_LOW;
        return Eligibility.ALLOWED;
    }

    public static boolean isAllowedOnGeneralDisk(ItemStack bareStack, int diskTier) {
        return checkOrdinaryEntry(bareStack, diskTier) == Eligibility.ALLOWED;
    }

    public static String tierRoman(int tier) {
        return switch (tier) {
            case 1 -> "I";
            case 2 -> "II";
            case 3 -> "III";
            case 4 -> "IV";
            case 5 -> "V";
            default -> String.valueOf(tier);
        };
    }

    private static boolean matches(ItemStack stack, String pattern) {
        String raw = pattern.trim();
        if (raw.equals("*")) return true;
        if (raw.startsWith("#")) {
            ResourceLocation id = ResourceLocation.tryParse(raw.substring(1));
            if (id == null) return false;
            return stack.is(TagKey.create(Registries.ITEM, id));
        }
        ResourceLocation id = BuiltInRegistries.ITEM.getKey(stack.getItem());
        if (raw.endsWith(":*")) {
            String namespace = raw.substring(0, raw.length() - 2);
            return id != null && id.getNamespace().equals(namespace);
        }
        if (raw.indexOf('*') >= 0 || raw.indexOf('?') >= 0) {
            if (id == null) return false;
            return globMatches(raw, id.toString());
        }
        return id != null && id.toString().equals(raw);
    }

    private static boolean globMatches(String pattern, String value) {
        int p = 0, v = 0, star = -1, mark = 0;
        while (v < value.length()) {
            if (p < pattern.length() && (pattern.charAt(p) == '?' || pattern.charAt(p) == value.charAt(v))) {
                p++;
                v++;
            } else if (p < pattern.length() && pattern.charAt(p) == '*') {
                star = p++;
                mark = v;
            } else if (star >= 0) {
                p = star + 1;
                v = ++mark;
            } else {
                return false;
            }
        }
        while (p < pattern.length() && pattern.charAt(p) == '*') p++;
        return p == pattern.length();
    }
}
