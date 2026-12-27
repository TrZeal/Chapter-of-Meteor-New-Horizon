package dev.simcreative;

import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Block;
import net.neoforged.neoforge.items.IItemHandler;
import net.neoforged.neoforge.items.IItemHandlerModifiable;
import net.neoforged.neoforge.registries.DeferredHolder;

import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/**
 * Reusable server-side unit learning, two-stage activation, and Authority Card sealing engine
 * driving the formed {@code cmnh:naidou_controller} (奶豆核心) multiblock:
 * <ul>
 *   <li>Left 9 (3x3) input slots accept ordinary items, Authority Cards, and blank units; units carrying
 *       recorded data are automatically relocated to the right-side unit slot or ejected.</li>
 *   <li>Right 1 unit slot holds a writable Creative Resource Unit I–V or Creation Authority Unit.</li>
 *   <li>Learning batches up to 64 samples/tick until reaching 32 samples, pauses 0.5 s (10 ticks),
 *       then rolls two-stage activation at 20 items/s using {@link PityData} and a 5 s reset cooldown.</li>
 * </ul>
 */
public final class AuthorityPortEngine {
    public static final int INPUT_SLOTS = 9;
    public static final int UNIT_SLOTS = 1;

    public static final int RESET_COOLDOWN_TICKS = 100;
    public static final int TICKS_PER_SECOND = 20;
    public static final int LEARNING_COMPLETE_PAUSE_TICKS = TICKS_PER_SECOND / 2;

    private static final Map<String, Long> RESET_COOLDOWN = new HashMap<>();

    public record PortSummary(
            int unitCount,
            int learningItems,
            int readyItems,
            int activeItems,
            int writtenAbilities
    ) {
        public static final PortSummary EMPTY = new PortSummary(0, 0, 0, 0, 0);
    }

    private enum ProcessResult { NONE, LEARNING, ACTIVATION, ABILITY_CARD }

    private AuthorityPortEngine() { }

    public static void clearCooldowns() {
        RESET_COOLDOWN.clear();
    }

    public static boolean hasAnyContent(ItemStack stack) {
        return DiskData.hasData(stack);
    }

    public static boolean isWritableUnit(ItemStack stack) {
        return !stack.isEmpty() && (stack.getItem() instanceof ModItems.GeneralDiskItem
                || stack.getItem() instanceof ModItems.AbilityUnitItem);
    }

    /**
     * Runs one server tick of learning, activation, and card sealing for a formed Naidou controller.
     *
     * @return updated {@code activationPauseTicks} to persist on the controller
     */
    public static int serverTick(
            ServerLevel sl,
            BlockPos worldPosition,
            IItemHandlerModifiable inputs,
            IItemHandlerModifiable units,
            int activationPauseTicks,
            Runnable onChanged
    ) {
        if (sl == null || worldPosition == null || inputs == null || units == null) {
            return Math.max(0, activationPauseTicks);
        }

        // Enforce rule: units that already hold data may only reside in the right-side unit slots
        relocateOrEjectDataUnits(sl, worldPosition, inputs, units, onChanged);

        if (activationPauseTicks > 0) {
            int next = activationPauseTicks - 1;
            if (onChanged != null) onChanged.run();
            return next;
        }

        int pause = 0;
        int inputLim = Math.min(INPUT_SLOTS, inputs.getSlots());
        for (int i = 0; i < 64; i++) {
            boolean any = false;
            for (int slot = 0; slot < inputLim; slot++) {
                if (!inputs.getStackInSlot(slot).isEmpty()) {
                    any = true;
                    break;
                }
            }
            if (!any) break;

            int[] outPause = {0};
            ProcessResult result = processOne(sl, worldPosition, inputs, units, outPause, onChanged);
            pause = outPause[0];
            if (result == ProcessResult.NONE) break;
            if (result == ProcessResult.ACTIVATION) break;
            if (pause > 0) break;
        }
        return pause;
    }

    private static void relocateOrEjectDataUnits(
            ServerLevel sl,
            BlockPos pos,
            IItemHandlerModifiable inputs,
            IItemHandlerModifiable units,
            Runnable onChanged
    ) {
        int inputLim = Math.min(INPUT_SLOTS, inputs.getSlots());
        int unitLim = Math.min(UNIT_SLOTS, units.getSlots());
        boolean changed = false;
        for (int i = 0; i < inputLim; i++) {
            ItemStack stack = inputs.getStackInSlot(i);
            if (stack.isEmpty() || !hasAnyContent(stack)) continue;

            ItemStack taken = stack.copy();
            inputs.setStackInSlot(i, ItemStack.EMPTY);
            changed = true;

            boolean placed = false;
            if (isWritableUnit(taken) && taken.getCount() == 1) {
                for (int u = 0; u < unitLim; u++) {
                    if (units.getStackInSlot(u).isEmpty()) {
                        units.setStackInSlot(u, taken);
                        placed = true;
                        break;
                    }
                }
            }
            if (!placed) {
                Block.popResource(sl, pos, taken);
            }
        }
        if (changed && onChanged != null) {
            onChanged.run();
        }
    }

    private static ProcessResult processOne(
            ServerLevel sl,
            BlockPos worldPosition,
            IItemHandlerModifiable inputs,
            IItemHandlerModifiable units,
            int[] outPause,
            Runnable onChanged
    ) {
        int inputLim = Math.min(INPUT_SLOTS, inputs.getSlots());
        for (int input = 0; input < inputLim; input++) {
            ItemStack source = inputs.getStackInSlot(input);
            if (source.isEmpty()) continue;
            if (source.getItem() instanceof ModItems.GeneralDiskItem
                    || source.getItem() instanceof ModItems.AbilityUnitItem
                    || source.getItem() instanceof ModItems.CreativeUnitItem
                    || source.getItem() instanceof ModItems.BindingCardItem) {
                continue;
            }

            String inputId = BuiltInRegistries.ITEM.getKey(source.getItem()).toString();
            boolean abilityCard = source.getItem() instanceof ModItems.ModuleItem;
            if (!abilityCard) {
                Long until = RESET_COOLDOWN.get(inputId);
                if (until != null && sl.getGameTime() < until) continue;
                if (until != null) RESET_COOLDOWN.remove(inputId);
            }

            int target;
            if (abilityCard) {
                ModItems.ModuleItem module = (ModItems.ModuleItem) source.getItem();
                if (!DiskData.ABILITY_IDS.contains(module.ability())) continue;
                target = findEmptyAbilityUnit(units);
            } else {
                target = findGeneralUnit(units, source, inputId);
            }
            if (target < 0) continue;

            ItemStack unit = units.getStackInSlot(target).copy();
            ProcessResult result = ProcessResult.LEARNING;
            if (abilityCard) {
                if (sl.random.nextFloat() < GameplayConfig.abilityCardSuccessChance()) {
                    ModItems.ModuleItem module = (ModItems.ModuleItem) source.getItem();
                    DiskData.setEntries(unit, List.of(module.ability()));
                    notifyNearby(sl, worldPosition, "message.simcreative.ability_success", source.getHoverName());
                    playSound(sl, worldPosition, SoundEvents.PLAYER_LEVELUP, 0.5F, 1.4F);
                    awardNearby(sl, worldPosition, ModStats.ABILITY_WRITTEN);
                    QuestProgress.abilityWritten(sl, worldPosition);
                } else {
                    notifyNearby(sl, worldPosition, "message.simcreative.ability_failed", source.getHoverName());
                    playSound(sl, worldPosition, SoundEvents.VILLAGER_NO, 0.6F, 1.0F);
                    awardNearby(sl, worldPosition, ModStats.ABILITY_FAILED);
                }
                result = ProcessResult.ABILITY_CARD;
            } else if (DiskData.learned(unit).contains(inputId)) {
                PityData pity = PityData.get(sl);
                int previousAttempts = pity.attempts(inputId);
                double triggerChance = GameplayConfig.activationTriggerChance(previousAttempts);
                if (sl.random.nextDouble() >= triggerChance) {
                    int nextAttempts = previousAttempts + 1;
                    pity.setAttempts(inputId, nextAttempts);
                    double nextChance = GameplayConfig.activationTriggerChance(nextAttempts);
                    notifyNearby(sl, worldPosition, "message.simcreative.activation_not_triggered", itemLabel(inputId),
                            percent(triggerChance), percent(nextChance));
                    playSound(sl, worldPosition, SoundEvents.VILLAGER_NO, 0.35F, 1.35F);
                    awardNearby(sl, worldPosition, ModStats.ACTIVATION_FAILED);
                } else {
                    pity.setAttempts(inputId, 0);
                    double roll = sl.random.nextDouble();
                    double success = GameplayConfig.activationSuccessChance();
                    double reset = GameplayConfig.activationResetChance();
                    if (roll < success) {
                        DiskData.removeLearned(unit, inputId);
                        DiskData.addEntry(unit, inputId);
                        notifyNearby(sl, worldPosition, "message.simcreative.activate_success", itemLabel(inputId));
                        playSound(sl, worldPosition, SoundEvents.PLAYER_LEVELUP, 0.7F, 1.2F);
                        awardNearby(sl, worldPosition, ModStats.ACTIVATION_SUCCESS);
                        QuestProgress.activationSucceeded(sl, worldPosition);
                    } else if (roll < success + reset) {
                        DiskData.removeLearned(unit, inputId);
                        DiskData.setLearningProgress(unit, inputId, 0);
                        RESET_COOLDOWN.put(inputId, sl.getGameTime() + RESET_COOLDOWN_TICKS);
                        notifyNearby(sl, worldPosition, "message.simcreative.activate_reset", itemLabel(inputId));
                        playSound(sl, worldPosition, SoundEvents.VILLAGER_NO, 0.8F, 0.8F);
                        awardNearby(sl, worldPosition, ModStats.ACTIVATION_RESET);
                        QuestProgress.activationReset(sl, worldPosition);
                    } else {
                        notifyNearby(sl, worldPosition, "message.simcreative.activate_failed", itemLabel(inputId));
                        playSound(sl, worldPosition, SoundEvents.VILLAGER_NO, 0.5F, 1.1F);
                        awardNearby(sl, worldPosition, ModStats.ACTIVATION_FAILED);
                    }
                }
                result = ProcessResult.ACTIVATION;
            } else {
                int progress = DiskData.learningProgress(unit, inputId) + 1;
                int required = GameplayConfig.learningRequired();
                if (progress >= required) {
                    DiskData.setLearningProgress(unit, inputId, 0);
                    DiskData.addLearned(unit, inputId);
                    outPause[0] = LEARNING_COMPLETE_PAUSE_TICKS;
                    notifyNearby(sl, worldPosition, "message.simcreative.learned", itemLabel(inputId), required, required);
                    playSound(sl, worldPosition, SoundEvents.EXPERIENCE_ORB_PICKUP, 0.6F, 1.2F);
                    awardNearby(sl, worldPosition, ModStats.LEARNED);
                } else {
                    DiskData.setLearningProgress(unit, inputId, progress);
                    notifyNearby(sl, worldPosition, "message.simcreative.learn_progress", itemLabel(inputId), progress, required);
                    playSound(sl, worldPosition, SoundEvents.EXPERIENCE_ORB_PICKUP, 0.15F, 0.8F + 0.4F * progress / required);
                }
            }

            units.setStackInSlot(target, unit);
            ItemStack nextSource = source.copy();
            nextSource.shrink(1);
            inputs.setStackInSlot(input, nextSource.isEmpty() ? ItemStack.EMPTY : nextSource);
            if (onChanged != null) onChanged.run();
            return result;
        }
        return ProcessResult.NONE;
    }

    private static int findEmptyAbilityUnit(IItemHandler units) {
        int lim = Math.min(UNIT_SLOTS, units.getSlots());
        for (int slot = 0; slot < lim; slot++) {
            ItemStack unit = units.getStackInSlot(slot);
            if (unit.getItem() instanceof ModItems.AbilityUnitItem && DiskData.entries(unit).isEmpty()) {
                return slot;
            }
        }
        return -1;
    }

    private static int findGeneralUnit(IItemHandler units, ItemStack source, String itemId) {
        int requiredTier = UnitTierConfig.minTier(source);
        int lim = Math.min(UNIT_SLOTS, units.getSlots());
        for (int slot = 0; slot < lim; slot++) {
            ItemStack unit = units.getStackInSlot(slot);
            if (!(unit.getItem() instanceof ModItems.GeneralDiskItem)) continue;
            if (DiskData.entries(unit).contains(itemId)) continue;
            if (DiskData.learned(unit).contains(itemId)) return slot;
        }
        for (int slot = 0; slot < lim; slot++) {
            ItemStack unit = units.getStackInSlot(slot);
            if (!(unit.getItem() instanceof ModItems.GeneralDiskItem type)) continue;
            List<String> entries = DiskData.entries(unit);
            if (entries.contains(itemId)) continue;
            List<String> learned = DiskData.learned(unit);
            if (learned.contains(itemId)) return slot;
            if (type.tier() < requiredTier) continue;
            if (entries.size() + learned.size() >= type.capacity()) continue;
            return slot;
        }
        return -1;
    }

    /** Sends a chat summary of all learning, pending, and active items stored in the right-side units. */
    public static void sendLearningSummary(ServerPlayer player, IItemHandler units) {
        if (player == null) return;
        player.displayClientMessage(Component.translatable("gui.simcreative.learning_summary.header"), false);
        boolean any = false;
        int required = GameplayConfig.learningRequired();
        if (units != null) {
            int lim = Math.min(UNIT_SLOTS, units.getSlots());
            for (int slot = 0; slot < lim; slot++) {
                ItemStack unit = units.getStackInSlot(slot);
                if (unit.isEmpty()) continue;
                for (Map.Entry<String, Integer> entry : DiskData.learning(unit).entrySet()) {
                    player.displayClientMessage(Component.translatable(
                            "gui.simcreative.learning_summary.pending",
                            itemLabel(entry.getKey()), entry.getValue(), required), false);
                    any = true;
                }
                for (String id : DiskData.learned(unit)) {
                    player.displayClientMessage(Component.translatable(
                            "gui.simcreative.learning_summary.ready", itemLabel(id), required, required), false);
                    any = true;
                }
                if (unit.getItem() instanceof ModItems.GeneralDiskItem) {
                    for (String id : DiskData.entries(unit)) {
                        player.displayClientMessage(Component.translatable(
                                "gui.simcreative.learning_summary.active", itemLabel(id)), false);
                        any = true;
                    }
                } else if (unit.getItem() instanceof ModItems.AbilityUnitItem) {
                    for (String ability : DiskData.entries(unit)) {
                        player.displayClientMessage(Component.translatable(
                                "gui.simcreative.learning_summary.active",
                                Component.translatable("ability.simcreative." + ability)), false);
                        any = true;
                    }
                }
            }
        }
        if (!any) {
            player.displayClientMessage(Component.translatable("gui.simcreative.learning_summary.empty"), false);
        }
    }

    /** Aggregates unit & entry counts for live CRT UI and Jade display. */
    public static PortSummary summarizeUnits(IItemHandler units) {
        if (units == null) return PortSummary.EMPTY;
        int unitCount = 0;
        int learningItems = 0;
        int readyItems = 0;
        int activeItems = 0;
        int writtenAbilities = 0;
        int lim = Math.min(UNIT_SLOTS, units.getSlots());
        for (int slot = 0; slot < lim; slot++) {
            ItemStack unit = units.getStackInSlot(slot);
            if (unit.isEmpty()) continue;
            unitCount++;
            learningItems += DiskData.learning(unit).size();
            readyItems += DiskData.learned(unit).size();
            if (unit.getItem() instanceof ModItems.GeneralDiskItem) {
                activeItems += DiskData.entries(unit).size();
            } else if (unit.getItem() instanceof ModItems.AbilityUnitItem) {
                writtenAbilities += DiskData.entries(unit).size();
            }
        }
        return new PortSummary(unitCount, learningItems, readyItems, activeItems, writtenAbilities);
    }

    private static Component itemLabel(String id) {
        ItemStack stack = AuthorityService.stackForId(id);
        return stack.isEmpty() ? Component.literal(id) : stack.getHoverName();
    }

    private static String percent(double chance) {
        return String.format(Locale.ROOT, "%.2f%%", chance * 100.0);
    }

    private static void notifyNearby(ServerLevel level, BlockPos pos, String key, Object... args) {
        Component message = Component.translatable(key, args);
        double x = pos.getX() + 0.5;
        double y = pos.getY() + 0.5;
        double z = pos.getZ() + 0.5;
        for (ServerPlayer player : level.players()) {
            if (player.distanceToSqr(x, y, z) <= 32.0 * 32.0) player.displayClientMessage(message, true);
        }
    }

    private static void awardNearby(
            ServerLevel level,
            BlockPos pos,
            DeferredHolder<ResourceLocation, ResourceLocation> stat
    ) {
        double x = pos.getX() + 0.5;
        double y = pos.getY() + 0.5;
        double z = pos.getZ() + 0.5;
        for (ServerPlayer player : level.players()) {
            if (player.distanceToSqr(x, y, z) <= 32.0 * 32.0) ModStats.award(player, stat);
        }
    }

    private static void playSound(ServerLevel level, BlockPos pos, SoundEvent sound, float volume, float pitch) {
        level.playSound(null, pos, sound, SoundSource.BLOCKS, volume, pitch);
    }
}
