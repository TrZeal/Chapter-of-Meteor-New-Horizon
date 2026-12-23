package dev.simcreative;

import appeng.api.inventories.BaseInternalInventory;
import appeng.api.inventories.InternalInventory;
import appeng.menu.AEBaseMenu;
import appeng.menu.SlotSemantics;
import appeng.menu.slot.AppEngSlot;
import net.minecraft.world.Container;
import net.minecraft.world.SimpleContainer;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;

/** 10 个 AE2 驱动器单元的槽位，加 1 个独立的 UPGRADE 语义绑定卡槽。 */
public class AuthorityDriveMenu extends AEBaseMenu {
    private final AuthorityDriveBlockEntity drive;

    /** Client constructor used by the registered menu type. */
    public AuthorityDriveMenu(int containerId, Inventory inventory) {
        this(containerId, inventory, null);
    }

    public AuthorityDriveMenu(int containerId, Inventory inventory, AuthorityDriveBlockEntity drive) {
        super(ModRegistry.DRIVE_MENU.get(), containerId, inventory, drive);
        this.drive = drive;
        Container container = drive != null ? drive : new SimpleContainer(AuthorityDriveBlockEntity.SIZE);
        InternalInventory driveInventory = wrap(container);
        for (int i = 0; i < AuthorityDriveBlockEntity.UNIT_SLOTS; i++) {
            addSlot(restricted(driveInventory, i), SlotSemantics.STORAGE_CELL);
        }
        addSlot(restricted(driveInventory, AuthorityDriveBlockEntity.CARD_SLOT), SlotSemantics.UPGRADE);
        createPlayerInventorySlots(inventory);
    }

    private static InternalInventory wrap(Container container) {
        return new BaseInternalInventory() {
            @Override
            public int size() {
                return container.getContainerSize();
            }

            @Override
            public ItemStack getStackInSlot(int slot) {
                return container.getItem(slot);
            }

            @Override
            public void setItemDirect(int slot, ItemStack stack) {
                container.setItem(slot, stack);
            }
        };
    }

    private static Slot restricted(InternalInventory inventory, int slot) {
        return new AppEngSlot(inventory, slot) {
            @Override
            public boolean mayPlace(ItemStack stack) {
                return AuthorityDriveBlockEntity.isValidSlot(this.getContainerSlot(), stack);
            }
        };
    }

    @Override
    public boolean stillValid(Player player) {
        return this.drive == null || this.drive.stillValid(player);
    }
}
