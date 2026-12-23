package dev.simcreative;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.tags.TagKey;
import net.minecraft.world.item.ItemStack;
import net.neoforged.fml.loading.FMLPaths;

import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;

/**
 * Optional minimum-tier rules for items entering general creation units.
 * All matching rules apply and the highest required tier wins. Defaults to tier 1.
 */
public final class UnitTierConfig {
    public static final int MAX_TIER = 5;
    private static final Gson GSON = new GsonBuilder().setPrettyPrinting().disableHtmlEscaping().create();
    private static final String DEFAULT_JSON = "{\n"
            + "  \"_comment\": \"match: exact item id, namespace:*, *, or #tag; minTier: 1-5; highest matching minTier wins\",\n"
            + "  \"rules\": []\n"
            + "}\n";

    public record Rule(String match, int minTier) { }
    private record Root(List<Rule> rules) { }

    private static volatile List<Rule> rules = List.of();

    private UnitTierConfig() { }

    public static synchronized void reload() {
        Path file = FMLPaths.CONFIGDIR.get().resolve("simulated_creative").resolve("unit_tiers.json");
        List<Rule> parsed = new ArrayList<>();
        try {
            Files.createDirectories(file.getParent());
            if (!Files.exists(file)) Files.writeString(file, DEFAULT_JSON, StandardCharsets.UTF_8);
            Root root = GSON.fromJson(Files.readString(file, StandardCharsets.UTF_8), Root.class);
            if (root != null && root.rules() != null) {
                for (Rule rule : root.rules()) {
                    if (rule == null || rule.match() == null || rule.match().isBlank()) continue;
                    int tier = Math.max(1, Math.min(MAX_TIER, rule.minTier()));
                    parsed.add(new Rule(rule.match().trim(), tier));
                }
            }
        } catch (Exception e) {
            SimCreativeMod.LOGGER.error("无法读取 {}，本次所有物品最低阶按 I 级处理: {}", file, e.toString());
            try {
                Files.writeString(file.resolveSibling("unit_tiers.invalid.json"),
                        String.valueOf(Files.readString(file)), StandardCharsets.UTF_8);
            } catch (Exception ignored) { }
        }
        rules = List.copyOf(parsed);
    }

    public static int minTier(ItemStack stack) {
        if (stack.isEmpty()) return 1;
        int tier = 1;
        for (Rule rule : rules) {
            if (matches(stack, rule.match())) tier = Math.max(tier, rule.minTier());
        }
        return tier;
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
