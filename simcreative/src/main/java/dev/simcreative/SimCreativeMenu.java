package dev.simcreative;

import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;

/**
 * The vanilla creative-inventory layout: a 9-slot hotbar at the bottom, plus 45 virtual
 * catalog cells drawn and validated by SimCreativeScreen. Only the hotbar is a real container.
 */
public class SimCreativeMenu extends AbstractContainerMenu {
    public SimCreativeMenu(int containerId, Inventory inventory) {
        super(ModRegistry.CREATIVE_MENU.get(), containerId);
        for (int col = 0; col < 9; col++) {
            addSlot(new Slot(inventory, col, 9 + col * 18, 112));
        }
    }

    @Override
    public ItemStack quickMoveStack(Player player, int index) {
        // Vanilla's creative inventory does not shift-click items out of its hotbar either;
        // catalog entries are taken through the validated payload instead.
        return ItemStack.EMPTY;
    }

    @Override
    public boolean stillValid(Player player) {
        return player.isAlive();
    }
}
