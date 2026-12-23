package dev.simcreative;

import appeng.menu.AEBaseMenu;
import appeng.menu.SlotSemantics;
import net.minecraft.world.Container;
import net.minecraft.world.SimpleContainer;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;

/** Six input slots and six creation-unit slots in two IO-Port-style 2x3 grids, then AE2's player inventory. */
public class AuthorityPortMenu extends AEBaseMenu {
    private final AuthorityPortBlockEntity port;

    /** Client constructor from the menu type factory. */
    public AuthorityPortMenu(int containerId, Inventory inventory) {
        this(containerId, inventory, null);
    }

    public AuthorityPortMenu(int containerId, Inventory inventory, AuthorityPortBlockEntity port) {
        super(ModRegistry.PORT_MENU.get(), containerId, inventory, port);
        this.port = port;
        Container container = port != null ? port : new SimpleContainer(AuthorityPortBlockEntity.SIZE);
        for (int i = 0; i < AuthorityPortBlockEntity.SIZE; i++) {
            addSlot(restricted(container, i), i < AuthorityPortBlockEntity.INPUT_SLOTS
                    ? SlotSemantics.MACHINE_INPUT : SlotSemantics.MACHINE_OUTPUT);
        }
        createPlayerInventorySlots(inventory);
    }

    private static Slot restricted(Container container, int slot) {
        return new Slot(container, slot, 0, 0) {
            @Override
            public boolean mayPlace(ItemStack stack) {
                return AuthorityPortBlockEntity.isValidSlot(this.getContainerSlot(), stack);
            }
        };
    }

    @Override
    public boolean stillValid(Player player) {
        return this.port == null || this.port.stillValid(player);
    }

}
