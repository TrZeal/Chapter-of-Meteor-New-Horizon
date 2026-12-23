package dev.simcreative;

import appeng.api.networking.GridFlags;
import appeng.api.networking.GridHelper;
import appeng.api.networking.IGridNodeListener;
import appeng.api.networking.IManagedGridNode;
import appeng.blockentity.grid.AENetworkedBlockEntity;
import appeng.me.helpers.BlockEntityNodeListener;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.NonNullList;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.Container;
import net.minecraft.world.ContainerHelper;
import net.minecraft.world.MenuProvider;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.neoforge.registries.DeferredHolder;

import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;

/**
 * 权能端口：左 6 格投入，右 6 格放可写入的创造资源单元或创造权能单元。
 * 通用物品先按配置学习样本；学习完成后停顿 0.5 秒，再自动继续消耗输入判定激活，
 * 失败可重置该物品的学习进度。
 * 权能卡按配置概率写入空的创造权能单元，不参与普通物品的学习进度。
 * 无论成功失败，每次处理都消耗一份输入。
 */
public class AuthorityPortBlockEntity extends AENetworkedBlockEntity implements Container, MenuProvider {
    public static final int INPUT_SLOTS = 6;
    public static final int UNIT_SLOTS = 6;
    public static final int SIZE = INPUT_SLOTS + UNIT_SLOTS;

    private static final Set<AuthorityPortBlockEntity> LOADED = ConcurrentHashMap.newKeySet();
    /** Consecutive failed activations put an item ID on a short retry cooldown (game ticks). */
    private static final Map<String, Long> RESET_COOLDOWN = new HashMap<>();
    public static final int RESET_COOLDOWN_TICKS = 100;
    public static final int TICKS_PER_SECOND = 20;
    /** 0.5 seconds at 20 server ticks per second. */
    public static final int LEARNING_COMPLETE_PAUSE_TICKS = TICKS_PER_SECOND / 2;
    /** Activation consumes at most one item per tick: 20 items per second. */
    public static final int ACTIVATION_ITEMS_PER_SECOND = 20;

    private final NonNullList<ItemStack> items = NonNullList.withSize(SIZE, ItemStack.EMPTY);
    private boolean isActive = false;
    /**
     * Ticks left before a newly learned item may start rolling for activation.
     * Remaining input stays in the left slots and resumes automatically.
     */
    private int activationPauseTicks = 0;

    private enum ProcessResult { NONE, LEARNING, ACTIVATION, ABILITY_CARD }

    public AuthorityPortBlockEntity(BlockPos pos, BlockState state) {
        super(ModRegistry.PORT_BE.get(), pos, state);
    }

    public static Set<AuthorityPortBlockEntity> loaded() {
        return Collections.unmodifiableSet(LOADED);
    }

    /** Server shutdown invalidates every cached index entry; worlds re-index through setLevel on load. */
    public static void clearLoaded() {
        LOADED.clear();
        RESET_COOLDOWN.clear();
    }

    @Override
    protected IManagedGridNode createMainNode() {
        return GridHelper.createManagedNode(this, BlockEntityNodeListener.INSTANCE)
                .setFlags(GridFlags.REQUIRE_CHANNEL)
                .setIdlePowerUsage(1.0);
    }

    @Override
    public void setLevel(Level level) {
        if (this.level instanceof ServerLevel) LOADED.remove(this);
        super.setLevel(level);
        if (level instanceof ServerLevel) LOADED.add(this);
    }

    @Override
    public void setRemoved() {
        LOADED.remove(this);
        super.setRemoved();
    }

    @Override
    public void onChunkUnloaded() {
        LOADED.remove(this);
        super.onChunkUnloaded();
    }

    @Override
    public void saveChanges() {
        setChanged();
    }

    public boolean isOperational() {
        return level != null && !level.isClientSide && !isRemoved() && level.isLoaded(worldPosition)
                && getMainNode().isReady() && getMainNode().isActive() && getMainNode().isPowered();
    }

    /** Visual online state, following AE2's IOPortBlockEntity: live on the server, streamed to the client. */
    public boolean isActive() {
        if (level != null && !level.isClientSide) {
            return getMainNode().isOnline();
        }
        return isActive;
    }

    @Override
    public void onMainNodeStateChanged(IGridNodeListener.State reason) {
        if (reason != IGridNodeListener.State.GRID_BOOT) {
            markForUpdate();
        }
    }

    /** Left side accepts anything; right side only accepts creation units. */
    public static boolean isValidSlot(int slot, ItemStack stack) {
        if (slot < 0 || slot >= SIZE) return false;
        if (stack.isEmpty()) return true;
        if (slot < INPUT_SLOTS) return !DiskData.hasData(stack);
        return stack.getItem() instanceof ModItems.GeneralDiskItem
                || stack.getItem() instanceof ModItems.AbilityUnitItem;
    }

    public void dropContents() {
        if (level == null) return;
        for (int i = 0; i < SIZE; i++) {
            ItemStack stack = items.get(i);
            if (!stack.isEmpty()) Block.popResource(level, worldPosition, stack);
            items.set(i, ItemStack.EMPTY);
        }
    }

    @Override
    public int getContainerSize() { return SIZE; }

    @Override
    public boolean isEmpty() {
        for (ItemStack stack : items) if (!stack.isEmpty()) return false;
        return true;
    }

    @Override
    public ItemStack getItem(int slot) { return slot >= 0 && slot < SIZE ? items.get(slot) : ItemStack.EMPTY; }

    @Override
    public ItemStack removeItem(int slot, int amount) {
        if (slot < 0 || slot >= SIZE || amount <= 0) return ItemStack.EMPTY;
        ItemStack stack = items.get(slot);
        ItemStack out = stack.split(amount);
        if (!out.isEmpty()) setChanged();
        return out;
    }

    @Override
    public ItemStack removeItemNoUpdate(int slot) {
        if (slot < 0 || slot >= SIZE) return ItemStack.EMPTY;
        ItemStack out = items.get(slot);
        items.set(slot, ItemStack.EMPTY);
        return out;
    }

    @Override
    public void setItem(int slot, ItemStack stack) {
        if (slot < 0 || slot >= SIZE) return;
        if (!isValidSlot(slot, stack)) return;
        items.set(slot, stack);
        setChanged();
    }

    @Override
    public boolean canPlaceItem(int slot, ItemStack stack) {
        return isValidSlot(slot, stack);
    }

    @Override
    public boolean stillValid(Player player) {
        return Container.stillValidBlockEntity(this, player);
    }

    @Override
    public void clearContent() {
        for (int i = 0; i < SIZE; i++) items.set(i, ItemStack.EMPTY);
        activationPauseTicks = 0;
        setChanged();
    }

    @Override
    public void setChanged() {
        super.setChanged();
        if (level instanceof ServerLevel sl && level.isLoaded(worldPosition)) {
            sl.sendBlockUpdated(worldPosition, getBlockState(), getBlockState(), Block.UPDATE_ALL);
        }
    }

    /** Called by the block's server ticker: learning batches quickly, activation runs at 20 items/s. */
    public void serverTick() {
        if (!(level instanceof ServerLevel sl) || !isOperational()) return;
        if (activationPauseTicks > 0) {
            activationPauseTicks--;
            // Persist the countdown without spamming a block update every tick.
            super.setChanged();
            return;
        }
        // Consume a freshly inserted stack in one tick so the six input slots
        // visually return to empty immediately; unfinished items remain tracked
        // as learning progress on the unit, not as a lingering item icon.
        for (int i = 0; i < 64; i++) {
            boolean any = false;
            for (int slot = 0; slot < INPUT_SLOTS; slot++) {
                if (!items.get(slot).isEmpty()) { any = true; break; }
            }
            if (!any) break;
            ProcessResult result = processOne(sl);
            if (result == ProcessResult.NONE) break;
            // One activation attempt per server tick, i.e. 20 items per second.
            if (result == ProcessResult.ACTIVATION) break;
            if (activationPauseTicks > 0) break;
        }
    }

    private ProcessResult processOne(ServerLevel sl) {
        for (int input = 0; input < INPUT_SLOTS; input++) {
            ItemStack source = items.get(input);
            if (source.isEmpty()) continue;
            // Empty storage units may be staged in the left six slots, but they
            // are containers, never samples. Filled units are rejected from the
            // left by isValidSlot and can only live on the right.
            if (source.getItem() instanceof ModItems.GeneralDiskItem
                    || source.getItem() instanceof ModItems.AbilityUnitItem
                    || source.getItem() instanceof ModItems.CreativeUnitItem) {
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
                target = findEmptyAbilityUnit();
            } else {
                target = findGeneralUnit(source, inputId);
            }
            if (target < 0) continue;

            ItemStack unit = items.get(target);
            ProcessResult result = ProcessResult.LEARNING;
            if (abilityCard) {
                if (sl.random.nextFloat() < GameplayConfig.abilityCardSuccessChance()) {
                    ModItems.ModuleItem module = (ModItems.ModuleItem) source.getItem();
                    DiskData.setEntries(unit, List.of(module.ability()));
                    notifyNearby(sl, "message.simcreative.ability_success", source.getHoverName());
                    playSound(sl, SoundEvents.PLAYER_LEVELUP, 0.5F, 1.4F);
                    awardNearby(sl, ModStats.ABILITY_WRITTEN);
                    QuestProgress.abilityWritten(sl, worldPosition);
                } else {
                    notifyNearby(sl, "message.simcreative.ability_failed", source.getHoverName());
                    playSound(sl, SoundEvents.VILLAGER_NO, 0.6F, 1.0F);
                    awardNearby(sl, ModStats.ABILITY_FAILED);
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
                    notifyNearby(sl, "message.simcreative.activation_not_triggered", itemLabel(inputId),
                            percent(triggerChance), percent(nextChance));
                    playSound(sl, SoundEvents.VILLAGER_NO, 0.35F, 1.35F);
                    awardNearby(sl, ModStats.ACTIVATION_FAILED);
                } else {
                    // Passing the first layer consumes this attempt's accumulated
                    // trigger progress. The final 30% / 70% roll decides whether
                    // the item activates or its learning resets.
                    pity.setAttempts(inputId, 0);
                    double roll = sl.random.nextDouble();
                    double success = GameplayConfig.activationSuccessChance();
                    double reset = GameplayConfig.activationResetChance();
                    if (roll < success) {
                        DiskData.removeLearned(unit, inputId);
                        DiskData.addEntry(unit, inputId);
                        notifyNearby(sl, "message.simcreative.activate_success", itemLabel(inputId));
                        playSound(sl, SoundEvents.PLAYER_LEVELUP, 0.7F, 1.2F);
                        awardNearby(sl, ModStats.ACTIVATION_SUCCESS);
                        QuestProgress.activationSucceeded(sl, worldPosition);
                    } else if (roll < success + reset) {
                        DiskData.removeLearned(unit, inputId);
                        DiskData.setLearningProgress(unit, inputId, 0);
                        RESET_COOLDOWN.put(inputId, sl.getGameTime() + RESET_COOLDOWN_TICKS);
                        notifyNearby(sl, "message.simcreative.activate_reset", itemLabel(inputId));
                        playSound(sl, SoundEvents.VILLAGER_NO, 0.8F, 0.8F);
                        awardNearby(sl, ModStats.ACTIVATION_RESET);
                    } else {
                        notifyNearby(sl, "message.simcreative.activate_failed", itemLabel(inputId));
                        playSound(sl, SoundEvents.VILLAGER_NO, 0.5F, 1.1F);
                        awardNearby(sl, ModStats.ACTIVATION_FAILED);
                    }
                }
                result = ProcessResult.ACTIVATION;
            } else {
                int progress = DiskData.learningProgress(unit, inputId) + 1;
                int required = GameplayConfig.learningRequired();
                if (progress >= required) {
                    DiskData.setLearningProgress(unit, inputId, 0);
                    DiskData.addLearned(unit, inputId);
                    activationPauseTicks = LEARNING_COMPLETE_PAUSE_TICKS;
                    notifyNearby(sl, "message.simcreative.learned", itemLabel(inputId), required, required);
                    playSound(sl, SoundEvents.EXPERIENCE_ORB_PICKUP, 0.6F, 1.2F);
                    awardNearby(sl, ModStats.LEARNED);
                } else {
                    DiskData.setLearningProgress(unit, inputId, progress);
                    notifyNearby(sl, "message.simcreative.learn_progress", itemLabel(inputId), progress, required);
                    playSound(sl, SoundEvents.EXPERIENCE_ORB_PICKUP, 0.15F, 0.8F + 0.4F * progress / required);
                }
            }
            source.shrink(1);
            if (source.isEmpty()) items.set(input, ItemStack.EMPTY);
            setChanged();
            return result;
        }
        return ProcessResult.NONE;
    }

    /** Every authority needs its own unit; a unit with any earlier ability is full. */
    private int findEmptyAbilityUnit() {
        for (int slot = INPUT_SLOTS; slot < SIZE; slot++) {
            ItemStack unit = items.get(slot);
            if (unit.getItem() instanceof ModItems.AbilityUnitItem && DiskData.entries(unit).isEmpty()) return slot;
        }
        return -1;
    }

    /** Pending learned items need to target their unit, and count against its capacity, before activation. */
    private int findGeneralUnit(ItemStack source, String itemId) {
        int requiredTier = UnitTierConfig.minTier(source);
        // A pending item must keep targeting the unit that learned it, so it cannot be
        // diverted into an earlier empty unit and restarted from zero learning progress.
        for (int slot = INPUT_SLOTS; slot < SIZE; slot++) {
            ItemStack unit = items.get(slot);
            if (!(unit.getItem() instanceof ModItems.GeneralDiskItem type)) continue;
            if (DiskData.entries(unit).contains(itemId)) continue;
            if (DiskData.learned(unit).contains(itemId)) return slot;
        }
        for (int slot = INPUT_SLOTS; slot < SIZE; slot++) {
            ItemStack unit = items.get(slot);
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

    private static Component itemLabel(String id) {
        ItemStack stack = AuthorityService.stackForId(id);
        return stack.isEmpty() ? Component.literal(id) : stack.getHoverName();
    }

    private static String percent(double chance) {
        return String.format(Locale.ROOT, "%.2f%%", chance * 100.0);
    }

    private void notifyNearby(ServerLevel level, String key, Object... args) {
        Component message = Component.translatable(key, args);
        double x = worldPosition.getX() + 0.5;
        double y = worldPosition.getY() + 0.5;
        double z = worldPosition.getZ() + 0.5;
        for (ServerPlayer player : level.players()) {
            if (player.distanceToSqr(x, y, z) <= 32.0 * 32.0) player.displayClientMessage(message, true);
        }
    }

    private void awardNearby(ServerLevel level, DeferredHolder<ResourceLocation, ResourceLocation> stat) {
        double x = worldPosition.getX() + 0.5;
        double y = worldPosition.getY() + 0.5;
        double z = worldPosition.getZ() + 0.5;
        for (ServerPlayer player : level.players()) {
            if (player.distanceToSqr(x, y, z) <= 32.0 * 32.0) ModStats.award(player, stat);
        }
    }

    private void playSound(ServerLevel level, net.minecraft.sounds.SoundEvent sound, float volume, float pitch) {
        level.playSound(null, worldPosition, sound, SoundSource.BLOCKS, volume, pitch);
    }

    @Override
    public void saveAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.saveAdditional(tag, registries);
        ContainerHelper.saveAllItems(tag, items, registries);
        tag.putInt("ActivationPauseTicks", activationPauseTicks);
    }

    @Override
    public void loadTag(CompoundTag tag, HolderLookup.Provider registries) {
        super.loadTag(tag, registries);
        ContainerHelper.loadAllItems(tag, items, registries);
        activationPauseTicks = Math.max(0, Math.min(LEARNING_COMPLETE_PAUSE_TICKS,
                tag.getInt("ActivationPauseTicks")));
    }

    @Override
    protected void writeToStream(RegistryFriendlyByteBuf data) {
        super.writeToStream(data);
        data.writeBoolean(isActive());
    }

    @Override
    protected boolean readFromStream(RegistryFriendlyByteBuf data) {
        boolean ret = super.readFromStream(data);
        boolean active = data.readBoolean();
        ret = active != isActive || ret;
        isActive = active;
        return ret;
    }

    @Override
    public Component getDisplayName() {
        return Component.translatable("block.simcreative.authority_port");
    }

    @Override
    public AbstractContainerMenu createMenu(int containerId, Inventory inventory, Player player) {
        return new AuthorityPortMenu(containerId, inventory, this);
    }
}
