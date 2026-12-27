package dev.simcreative;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.Items;
import net.neoforged.fml.loading.FMLPaths;

import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/**
 * Player-configurable gameplay numbers. Stored in config/simulated_creative/gameplay.json.
 */
public final class GameplayConfig {
    private static final Gson GSON = new GsonBuilder().setPrettyPrinting().disableHtmlEscaping().create();
    private static volatile Values values = new Values();

    public static final class WithdrawCost {
        public String type = "none";
        public double amount = 0.0;
        public String item = "";
        public int count = 1;
    }

    public static final class Values {
        public int learning_required = 32;
        /** First layer: chance that a pending item is allowed to reach the final activation roll. */
        public double activation_trigger_start_percent = 0.01;
        /** Added to the first-layer chance after every non-triggered pending attempt. */
        public double activation_trigger_step_percent = 0.02;
        public double activation_trigger_max_percent = 5.0;
        /** Final layer: only rolled after the first layer triggers. */
        public double activation_success_percent = 30.0;
        public double activation_reset_percent = 70.0;
        public double ability_card_success_percent = 50.0;
        public int binding_cost_experience_levels = 30;
        public List<WithdrawCost> withdraw_costs = new ArrayList<>(List.of(defaultWithdrawCost()));
    }

    private GameplayConfig() { }

    private static WithdrawCost defaultWithdrawCost() {
        WithdrawCost cost = new WithdrawCost();
        cost.type = "none";
        cost.amount = 0.0;
        return cost;
    }

    private static Values defaults() {
        return new Values();
    }

    public static synchronized void reload() {
        Path file = FMLPaths.CONFIGDIR.get().resolve("simulated_creative").resolve("gameplay.json");
        Values loaded = null;
        boolean writeBack = false;
        try {
            Files.createDirectories(file.getParent());
            if (!Files.exists(file)) Files.writeString(file, GSON.toJson(defaults()), StandardCharsets.UTF_8);
            String raw = Files.readString(file, StandardCharsets.UTF_8);
            loaded = GSON.fromJson(raw, Values.class);
            JsonObject root = JsonParser.parseString(raw).getAsJsonObject();
            writeBack = !root.has("activation_trigger_start_percent")
                    || !root.has("activation_trigger_step_percent")
                    || !root.has("activation_trigger_max_percent");
        } catch (Exception e) {
            SimCreativeMod.LOGGER.error("无法读取 {}，本次使用默认玩法数值: {}", file, e.toString());
            try {
                if (Files.exists(file)) Files.writeString(file.resolveSibling("gameplay.invalid.json"),
                        Files.readString(file), StandardCharsets.UTF_8);
            } catch (Exception ignored) { }
        }
        Values v = loaded == null ? defaults() : loaded;
        v.learning_required = Math.max(1, v.learning_required);
        v.activation_trigger_start_percent = clampPercent(v.activation_trigger_start_percent);
        v.activation_trigger_step_percent = clampPercent(v.activation_trigger_step_percent);
        v.activation_trigger_max_percent = clampPercent(v.activation_trigger_max_percent);
        if (v.activation_trigger_max_percent < v.activation_trigger_start_percent) {
            v.activation_trigger_max_percent = v.activation_trigger_start_percent;
            SimCreativeMod.LOGGER.warn("gameplay.json: 激活触发概率上限低于起始值，上限已限制为 {}%", v.activation_trigger_max_percent);
        }
        v.activation_success_percent = clampPercent(v.activation_success_percent);
        v.activation_reset_percent = clampPercent(v.activation_reset_percent);
        if (v.activation_success_percent + v.activation_reset_percent > 100.0) {
            v.activation_reset_percent = Math.max(0.0, 100.0 - v.activation_success_percent);
            SimCreativeMod.LOGGER.warn("gameplay.json: 激活成功率与重置率之和超过 100%，重置率已限制为 {}%", v.activation_reset_percent);
        }
        v.ability_card_success_percent = clampPercent(v.ability_card_success_percent);
        v.binding_cost_experience_levels = Math.max(0, v.binding_cost_experience_levels);
        List<WithdrawCost> valid = new ArrayList<>();
        if (v.withdraw_costs != null) {
            for (WithdrawCost c : v.withdraw_costs) {
                if (c == null || c.type == null) continue;
                c.type = c.type.trim().toLowerCase(Locale.ROOT);
                if (!c.type.equals("none") && !c.type.equals("ae") && !c.type.equals("xp_levels") && !c.type.equals("me_item")) {
                    SimCreativeMod.LOGGER.warn("gameplay.json: 忽略未知取物代价类型 '{}'", c.type);
                    continue;
                }
                if (!Double.isFinite(c.amount) || c.amount < 0) c.amount = 0;
                if (c.count < 1) c.count = 1;
                if (c.type.equals("me_item")) {
                    ResourceLocation id = c.item == null ? null : ResourceLocation.tryParse(c.item.trim());
                    Item item = id == null ? Items.AIR : BuiltInRegistries.ITEM.get(id);
                    if (item == Items.AIR) {
                        SimCreativeMod.LOGGER.warn("gameplay.json: 忽略无效取物代价物品 '{}'", c.item);
                        continue;
                    }
                }
                valid.add(c);
            }
        }
        v.withdraw_costs = valid;
        values = v;
        if (writeBack && loaded != null) {
            try {
                Files.writeString(file, GSON.toJson(v), StandardCharsets.UTF_8);
            } catch (Exception e) {
                SimCreativeMod.LOGGER.warn("无法把新增的激活触发概率字段写回 {}: {}", file, e.toString());
            }
        }
        SimCreativeMod.LOGGER.info("已加载玩法数值: 学习 {} 个，触发激活 {}% 起每次 +{}% 上限 {}%，终层激活 {}%，重置 {}%，权能卡 {}%，绑定 {} 级经验，取物代价 {} 项",
                v.learning_required, v.activation_trigger_start_percent, v.activation_trigger_step_percent,
                v.activation_trigger_max_percent, v.activation_success_percent, v.activation_reset_percent,
                v.ability_card_success_percent, v.binding_cost_experience_levels, valid.size());
    }

    private static double clampPercent(double value) {
        if (!Double.isFinite(value)) return 0.0;
        return Math.max(0.0, Math.min(100.0, value));
    }

    public static Values values() {
        return values;
    }

    public static int learningRequired() {
        return values.learning_required;
    }

    public static double activationSuccessChance() {
        return values.activation_success_percent / 100.0;
    }

    /** Chance of passing the first, progressive trigger layer on this pending attempt. */
    public static double activationTriggerChance(int previousUntriggeredAttempts) {
        double chance = values.activation_trigger_start_percent
                + values.activation_trigger_step_percent * Math.max(0, previousUntriggeredAttempts);
        return Math.max(0.0, Math.min(values.activation_trigger_max_percent, chance)) / 100.0;
    }

    public static double activationResetChance() {
        return values.activation_reset_percent / 100.0;
    }

    public static double abilityCardSuccessChance() {
        return values.ability_card_success_percent / 100.0;
    }

    public static int bindingCostLevels() {
        return values.binding_cost_experience_levels;
    }

    public static List<WithdrawCost> withdrawCosts() {
        return List.copyOf(values.withdraw_costs);
    }
}
