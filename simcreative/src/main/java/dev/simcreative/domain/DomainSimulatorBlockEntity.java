package dev.simcreative.domain;

import dev.simcreative.ModRegistry;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.MenuProvider;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.ContainerData;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.neoforge.energy.EnergyStorage;
import net.neoforged.neoforge.energy.IEnergyStorage;
import net.neoforged.neoforge.items.IItemHandler;
import net.neoforged.neoforge.items.ItemStackHandler;

import java.util.ArrayList;
import java.util.List;

/**
 * BlockEntity for the Astral Domain Simulator (simcreative:domain_simulator):
 * - Slot 0: Imprinted Domain Memory Chip (not consumed).
 * - Slot 1: Matching tier Domain Key (1 consumed per completed cycle; accepts automated pipe/AE2 insertion).
 * - Slots 2..10: 9 output slots (automated extraction via hoppers/pipes/AE2).
 * - Pauses cleanly without wasting keys or FE when outputs are full.
 */
public final class DomainSimulatorBlockEntity extends BlockEntity implements MenuProvider {
    public static final int SLOT_CHIP = 0;
    public static final int SLOT_KEY = 1;
    public static final int OUTPUT_START = 2;
    public static final int OUTPUT_COUNT = 9;
    public static final int TOTAL_SLOTS = OUTPUT_START + OUTPUT_COUNT;

    public static final int PROCESS_TICKS = 400; // 20 seconds per simulation cycle
    public static final int ENERGY_CAPACITY = 8_000_000;
    public static final int MAX_RECEIVE = 512_000;

    public static final int STATUS_NO_CHIP = 0;
    public static final int STATUS_NO_KEY = 1;
    public static final int STATUS_NO_POWER = 2;
    public static final int STATUS_OUTPUT_FULL = 3;
    public static final int STATUS_RUNNING = 4;

    public static final int DATA_COUNT = 8;

    private int progress = 0;
    private int status = STATUS_NO_CHIP;
    private List<ItemStack> pendingOutputs = null;

    private final ItemStackHandler inventory = new ItemStackHandler(TOTAL_SLOTS) {
        @Override
        protected void onContentsChanged(int slot) {
            setChanged();
            if (slot == SLOT_CHIP) {
                progress = 0;
                pendingOutputs = null;
            }
        }

        @Override
        public int getSlotLimit(int slot) {
            return slot == SLOT_CHIP ? 1 : super.getSlotLimit(slot);
        }

        @Override
        public boolean isItemValid(int slot, ItemStack stack) {
            if (slot == SLOT_CHIP) {
                return DomainMemoryChipItem.isImprinted(stack);
            }
            if (slot == SLOT_KEY) {
                return isMatchingKeyForCurrentChip(stack);
            }
            return false;
        }
    };

    private final IItemHandler automationItemHandler = new IItemHandler() {
        @Override
        public int getSlots() {
            return TOTAL_SLOTS;
        }

        @Override
        public ItemStack getStackInSlot(int slot) {
            return inventory.getStackInSlot(slot);
        }

        @Override
        public ItemStack insertItem(int slot, ItemStack stack, boolean simulate) {
            if (slot != SLOT_KEY || !isMatchingKeyForCurrentChip(stack)) return stack;
            return inventory.insertItem(SLOT_KEY, stack, simulate);
        }

        @Override
        public ItemStack extractItem(int slot, int amount, boolean simulate) {
            if (slot < OUTPUT_START) return ItemStack.EMPTY;
            return inventory.extractItem(slot, amount, simulate);
        }

        @Override
        public int getSlotLimit(int slot) {
            return inventory.getSlotLimit(slot);
        }

        @Override
        public boolean isItemValid(int slot, ItemStack stack) {
            return slot == SLOT_KEY && isMatchingKeyForCurrentChip(stack);
        }
    };

    private final SimEnergyStorage energy = new SimEnergyStorage(ENERGY_CAPACITY, MAX_RECEIVE);

    private final ContainerData containerData = new ContainerData() {
        @Override
        public int get(int index) {
            return switch (index) {
                case 0 -> progress;
                case 1 -> PROCESS_TICKS;
                case 2 -> energy.getEnergyStored() & 0xFFFF;
                case 3 -> (energy.getEnergyStored() >>> 16) & 0xFFFF;
                case 4 -> currentFePerTick() & 0xFFFF;
                case 5 -> (currentFePerTick() >>> 16) & 0xFFFF;
                case 6 -> status;
                case 7 -> chipMetaPacked();
                default -> 0;
            };
        }

        @Override
        public void set(int index, int value) {
            // Server-authoritative
        }

        @Override
        public int getCount() {
            return DATA_COUNT;
        }
    };

    public DomainSimulatorBlockEntity(BlockPos pos, BlockState state) {
        super(ModRegistry.DOMAIN_SIMULATOR_BE.get(), pos, state);
    }

    public static int fePerTickFor(int tier, boolean boss) {
        int clamped = Math.max(1, Math.min(5, tier));
        if (boss) {
            return switch (clamped) {
                case 1, 2, 3 -> 48_000;
                case 4 -> 80_000;
                default -> 128_000;
            };
        }
        return switch (clamped) {
            case 1 -> 1_000;
            case 2 -> 4_000;
            case 3 -> 12_000;
            case 4 -> 24_000;
            default -> 32_000;
        };
    }

    public ItemStackHandler inventory() {
        return inventory;
    }

    public IItemHandler automationItemHandler() {
        return automationItemHandler;
    }

    public IEnergyStorage energyStorage() {
        return energy;
    }

    public ContainerData containerData() {
        return containerData;
    }

    public int progress() { return progress; }
    public int status() { return status; }
    public int energyStored() { return energy.getEnergyStored(); }

    public int currentFePerTick() {
        ItemStack chip = inventory.getStackInSlot(SLOT_CHIP);
        if (!DomainMemoryChipItem.isImprinted(chip)) return 0;
        return fePerTickFor(DomainMemoryChipItem.tier(chip), DomainMemoryChipItem.isBoss(chip));
    }

    public ItemStack chipStack() {
        return inventory.getStackInSlot(SLOT_CHIP);
    }

    private int chipMetaPacked() {
        ItemStack chip = inventory.getStackInSlot(SLOT_CHIP);
        if (!DomainMemoryChipItem.isImprinted(chip)) return 0;
        int tier = DomainMemoryChipItem.tier(chip);
        int stars = DomainMemoryChipItem.stars(chip);
        int bossBit = DomainMemoryChipItem.isBoss(chip) ? 1 : 0;
        return (tier & 0xF) | ((stars & 0xF) << 4) | (bossBit << 8);
    }

    public boolean isMatchingKeyForCurrentChip(ItemStack stack) {
        if (stack == null || stack.isEmpty() || !(stack.getItem() instanceof DomainKeyItem keyItem)) return false;
        ItemStack chip = inventory.getStackInSlot(SLOT_CHIP);
        if (!DomainMemoryChipItem.isImprinted(chip)) return false;
        return keyItem.tier() == DomainMemoryChipItem.tier(chip);
    }

    public static void serverTick(Level level, BlockPos pos, BlockState state, DomainSimulatorBlockEntity be) {
        if (!(level instanceof ServerLevel sl)) return;
        be.tickServer(sl, state);
    }

    private void tickServer(ServerLevel sl, BlockState state) {
        ItemStack chip = inventory.getStackInSlot(SLOT_CHIP);
        if (!DomainMemoryChipItem.isImprinted(chip)) {
            progress = 0;
            pendingOutputs = null;
            updateState(sl, state, STATUS_NO_CHIP, false);
            return;
        }

        DomainConfig.DomainDefinition def = DomainConfig.getDomain(DomainMemoryChipItem.domainId(chip));
        if (def == null || def.category == DomainConfig.DomainCategory.ENDLESS) {
            progress = 0;
            pendingOutputs = null;
            updateState(sl, state, STATUS_NO_CHIP, false);
            return;
        }

        int chipTier = DomainConfig.clampTier(def, DomainMemoryChipItem.tier(chip));
        int chipStars = DomainMemoryChipItem.stars(chip);
        boolean isBoss = (def.category == DomainConfig.DomainCategory.BOSS);

        // If waiting to flush completed rewards into outputs, try inserting without spending extra FE/keys
        if (pendingOutputs != null) {
            if (canFitAllOutputs(pendingOutputs)) {
                ItemStack keyStack = inventory.getStackInSlot(SLOT_KEY);
                if (!isMatchingKeyForCurrentChip(keyStack)) {
                    pendingOutputs = null;
                    progress = 0;
                    updateState(sl, state, STATUS_NO_KEY, false);
                    return;
                }
                inventory.extractItem(SLOT_KEY, 1, false);
                insertAllOutputs(pendingOutputs);
                pendingOutputs = null;
                progress = 0;
                setChanged();
                updateState(sl, state, STATUS_RUNNING, true);
            } else {
                updateState(sl, state, STATUS_OUTPUT_FULL, false);
            }
            return;
        }

        ItemStack keyStack = inventory.getStackInSlot(SLOT_KEY);
        if (!isMatchingKeyForCurrentChip(keyStack)) {
            if (progress > 0) {
                progress = 0;
                setChanged();
            }
            updateState(sl, state, STATUS_NO_KEY, false);
            return;
        }

        // Pause cleanly if all 9 output slots are occupied so we don't burn FE needlessly
        if (!hasAnyFreeOutputSlot()) {
            updateState(sl, state, STATUS_OUTPUT_FULL, false);
            return;
        }

        int cost = fePerTickFor(chipTier, isBoss);
        if (energy.getEnergyStored() < cost) {
            updateState(sl, state, STATUS_NO_POWER, false);
            return;
        }

        energy.consumeInternal(cost);
        progress++;
        setChanged();

        if (progress >= PROCESS_TICKS) {
            List<ItemStack> rolled = DomainLootGenerator.rollSimulationRewards(def, chipTier, chipStars, sl.getRandom());
            if (canFitAllOutputs(rolled)) {
                inventory.extractItem(SLOT_KEY, 1, false);
                insertAllOutputs(rolled);
                progress = 0;
                updateState(sl, state, STATUS_RUNNING, true);
            } else {
                // Hold rolled outputs at 100% until room opens; zero wasted key or FE
                pendingOutputs = rolled;
                progress = PROCESS_TICKS;
                updateState(sl, state, STATUS_OUTPUT_FULL, false);
            }
        } else {
            updateState(sl, state, STATUS_RUNNING, true);
        }
    }

    private void updateState(ServerLevel sl, BlockState state, int newStatus, boolean active) {
        if (this.status != newStatus) {
            this.status = newStatus;
            setChanged();
        }
        if (state.hasProperty(DomainSimulatorBlock.ACTIVE) && state.getValue(DomainSimulatorBlock.ACTIVE) != active) {
            sl.setBlock(worldPosition, state.setValue(DomainSimulatorBlock.ACTIVE, active), Block.UPDATE_ALL);
        }
    }

    private boolean hasAnyFreeOutputSlot() {
        for (int i = OUTPUT_START; i < TOTAL_SLOTS; i++) {
            if (inventory.getStackInSlot(i).isEmpty()) return true;
        }
        return false;
    }

    private boolean canFitAllOutputs(List<ItemStack> drops) {
        if (drops == null || drops.isEmpty()) return true;
        List<ItemStack> sim = new ArrayList<>(OUTPUT_COUNT);
        for (int i = OUTPUT_START; i < TOTAL_SLOTS; i++) {
            sim.add(inventory.getStackInSlot(i).copy());
        }
        for (ItemStack drop : drops) {
            if (drop.isEmpty()) continue;
            int remaining = drop.getCount();
            int maxStack = Math.max(1, drop.getMaxStackSize());
            // Merge into matching stacks first
            for (int i = 0; i < sim.size() && remaining > 0; i++) {
                ItemStack cur = sim.get(i);
                if (!cur.isEmpty() && ItemStack.isSameItemSameComponents(cur, drop) && cur.getCount() < maxStack) {
                    int add = Math.min(remaining, maxStack - cur.getCount());
                    cur.grow(add);
                    remaining -= add;
                }
            }
            // Then occupy empty slots
            for (int i = 0; i < sim.size() && remaining > 0; i++) {
                if (sim.get(i).isEmpty()) {
                    int add = Math.min(remaining, maxStack);
                    sim.set(i, drop.copyWithCount(add));
                    remaining -= add;
                }
            }
            if (remaining > 0) return false;
        }
        return true;
    }

    private void insertAllOutputs(List<ItemStack> drops) {
        if (drops == null || drops.isEmpty()) return;
        for (ItemStack drop : drops) {
            if (drop.isEmpty()) continue;
            int remaining = drop.getCount();
            int maxStack = Math.max(1, drop.getMaxStackSize());
            for (int i = OUTPUT_START; i < TOTAL_SLOTS && remaining > 0; i++) {
                ItemStack cur = inventory.getStackInSlot(i);
                if (!cur.isEmpty() && ItemStack.isSameItemSameComponents(cur, drop) && cur.getCount() < maxStack) {
                    int add = Math.min(remaining, maxStack - cur.getCount());
                    cur.grow(add);
                    inventory.setStackInSlot(i, cur);
                    remaining -= add;
                }
            }
            for (int i = OUTPUT_START; i < TOTAL_SLOTS && remaining > 0; i++) {
                if (inventory.getStackInSlot(i).isEmpty()) {
                    int add = Math.min(remaining, maxStack);
                    inventory.setStackInSlot(i, drop.copyWithCount(add));
                    remaining -= add;
                }
            }
        }
    }

    @Override
    public Component getDisplayName() {
        return Component.translatable("block.simcreative.domain_simulator");
    }

    @Override
    public AbstractContainerMenu createMenu(int windowId, Inventory playerInv, Player player) {
        return new DomainSimulatorMenu(windowId, playerInv, this);
    }

    @Override
    protected void saveAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.saveAdditional(tag, registries);
        tag.put("inv", inventory.serializeNBT(registries));
        tag.putInt("energy", energy.getEnergyStored());
        tag.putInt("progress", progress);
        tag.putInt("status", status);
    }

    @Override
    protected void loadAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.loadAdditional(tag, registries);
        if (tag.contains("inv")) inventory.deserializeNBT(registries, tag.getCompound("inv"));
        energy.setStored(tag.getInt("energy"));
        progress = Math.max(0, Math.min(PROCESS_TICKS, tag.getInt("progress")));
        status = tag.getInt("status");
        pendingOutputs = null;
    }

    private final class SimEnergyStorage extends EnergyStorage {
        SimEnergyStorage(int capacity, int maxReceive) {
            super(capacity, maxReceive, 0, 0);
        }

        @Override
        public int receiveEnergy(int toReceive, boolean simulate) {
            int accepted = super.receiveEnergy(toReceive, simulate);
            if (!simulate && accepted > 0) setChanged();
            return accepted;
        }

        void consumeInternal(int amount) {
            this.energy = Math.max(0, this.energy - amount);
        }

        void setStored(int amount) {
            this.energy = Math.max(0, Math.min(this.capacity, amount));
        }
    }
}
