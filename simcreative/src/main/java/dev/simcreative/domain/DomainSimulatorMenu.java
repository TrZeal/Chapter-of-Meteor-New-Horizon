package dev.simcreative.domain;

import dev.simcreative.ModRegistry;
import net.minecraft.core.BlockPos;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.ContainerData;
import net.minecraft.world.inventory.ContainerLevelAccess;
import net.minecraft.world.inventory.SimpleContainerData;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.neoforged.neoforge.items.IItemHandler;
import net.neoforged.neoforge.items.ItemStackHandler;
import net.neoforged.neoforge.items.SlotItemHandler;

/** Menu for the Astral Domain Simulator (1 chip slot + 1 key slot + 9 output slots + 36 player slots). */
public final class DomainSimulatorMenu extends AbstractContainerMenu {
    private static final int PLAYER_INV_START = DomainSimulatorBlockEntity.TOTAL_SLOTS; // 11
    private static final int PLAYER_INV_END = PLAYER_INV_START + 36;                    // 47

    private final ContainerLevelAccess access;
    private final ContainerData data;
    private final IItemHandler machineInv;

    public DomainSimulatorMenu(int windowId, Inventory playerInv, FriendlyByteBuf extra) {
        this(windowId, playerInv, resolveBlockEntity(playerInv, extra));
    }

    private static DomainSimulatorBlockEntity resolveBlockEntity(Inventory playerInv, FriendlyByteBuf extra) {
        BlockPos pos = extra.readBlockPos();
        BlockEntity be = playerInv.player.level().getBlockEntity(pos);
        return be instanceof DomainSimulatorBlockEntity sim ? sim : null;
    }

    public DomainSimulatorMenu(int windowId, Inventory playerInv, DomainSimulatorBlockEntity be) {
        super(ModRegistry.DOMAIN_SIMULATOR_MENU.get(), windowId);
        this.access = be == null ? ContainerLevelAccess.NULL : ContainerLevelAccess.create(be.getLevel(), be.getBlockPos());
        this.data = be == null ? new SimpleContainerData(DomainSimulatorBlockEntity.DATA_COUNT) : be.containerData();
        this.machineInv = be == null ? new ItemStackHandler(DomainSimulatorBlockEntity.TOTAL_SLOTS) : be.inventory();

        // Slot 0: Memory Chip slot
        addSlot(new SlotItemHandler(machineInv, DomainSimulatorBlockEntity.SLOT_CHIP, 38, 25) {
            @Override
            public boolean mayPlace(ItemStack stack) {
                return DomainMemoryChipItem.isImprinted(stack);
            }

            @Override
            public int getMaxStackSize() {
                return 1;
            }
        });

        // Slot 1: Tier Key slot
        addSlot(new SlotItemHandler(machineInv, DomainSimulatorBlockEntity.SLOT_KEY, 38, 53) {
            @Override
            public boolean mayPlace(ItemStack stack) {
                if (!(stack.getItem() instanceof DomainKeyItem keyItem)) return false;
                ItemStack chip = machineInv.getStackInSlot(DomainSimulatorBlockEntity.SLOT_CHIP);
                return !DomainMemoryChipItem.isImprinted(chip) || keyItem.tier() == DomainMemoryChipItem.tier(chip);
            }
        });

        // Slots 2..10: 3x3 Output grid
        for (int row = 0; row < 3; row++) {
            for (int col = 0; col < 3; col++) {
                int slotIdx = DomainSimulatorBlockEntity.OUTPUT_START + row * 3 + col;
                addSlot(new SlotItemHandler(machineInv, slotIdx, 110 + col * 18, 22 + row * 18) {
                    @Override
                    public boolean mayPlace(ItemStack stack) {
                        return false;
                    }
                });
            }
        }

        // Player inventory (3x9 + hotbar)
        int invTop = 92;
        for (int row = 0; row < 3; row++) {
            for (int col = 0; col < 9; col++) {
                addSlot(new Slot(playerInv, col + row * 9 + 9, 8 + col * 18, invTop + row * 18));
            }
        }
        for (int col = 0; col < 9; col++) {
            addSlot(new Slot(playerInv, col, 8 + col * 18, invTop + 58));
        }

        addDataSlots(this.data);
    }

    public int progress() { return data.get(0); }
    public int maxProgress() { return Math.max(1, data.get(1)); }
    public int energyStored() { return (data.get(2) & 0xFFFF) | ((data.get(3) & 0xFFFF) << 16); }
    public int fePerTick() { return (data.get(4) & 0xFFFF) | ((data.get(5) & 0xFFFF) << 16); }
    public int status() { return data.get(6); }
    public ItemStack chipStack() { return machineInv.getStackInSlot(DomainSimulatorBlockEntity.SLOT_CHIP); }

    @Override
    public boolean stillValid(Player player) {
        return stillValid(access, player, ModRegistry.DOMAIN_SIMULATOR.get());
    }

    @Override
    public ItemStack quickMoveStack(Player player, int index) {
        Slot slot = slots.get(index);
        if (!slot.hasItem()) return ItemStack.EMPTY;
        ItemStack source = slot.getItem();
        ItemStack copy = source.copy();

        if (index < PLAYER_INV_START) {
            // Move from machine slots to player inventory
            if (!moveItemStackTo(source, PLAYER_INV_START, PLAYER_INV_END, true)) {
                return ItemStack.EMPTY;
            }
        } else {
            // Move from player inventory into chip slot or matching key slot
            if (DomainMemoryChipItem.isImprinted(source)) {
                if (!moveItemStackTo(source, DomainSimulatorBlockEntity.SLOT_CHIP, DomainSimulatorBlockEntity.SLOT_CHIP + 1, false)) {
                    return ItemStack.EMPTY;
                }
            } else if (source.getItem() instanceof DomainKeyItem) {
                if (!moveItemStackTo(source, DomainSimulatorBlockEntity.SLOT_KEY, DomainSimulatorBlockEntity.SLOT_KEY + 1, false)) {
                    return ItemStack.EMPTY;
                }
            } else {
                return ItemStack.EMPTY;
            }
        }

        if (source.isEmpty()) {
            slot.setByPlayer(ItemStack.EMPTY);
        } else {
            slot.setChanged();
        }
        return copy;
    }
}
