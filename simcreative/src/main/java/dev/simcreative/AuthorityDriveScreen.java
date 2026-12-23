package dev.simcreative;

import appeng.client.gui.AEBaseScreen;
import appeng.client.gui.style.StyleManager;
import appeng.client.gui.widgets.UpgradesPanel;
import appeng.core.localization.GuiText;
import appeng.menu.SlotSemantics;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Inventory;

import java.util.List;

/** 直接使用 AE2 原版 ME 驱动器的背景、槽位和玩家背包样式。 */
public class AuthorityDriveScreen extends AEBaseScreen<AuthorityDriveMenu> {
    public AuthorityDriveScreen(AuthorityDriveMenu menu, Inventory inventory, Component title) {
        super(menu, inventory, title, StyleManager.loadStyleDoc("/screens/simcreative_authority_drive.json"));
        // The binding-card slot is a genuine AE2 upgrade slot: place it with
        // AE2's own UpgradesPanel (the right-side panel used by IO Port etc.)
        // and use AE2's original compatibility tooltip.
        this.widgets.add("upgrades", new UpgradesPanel(
                menu.getSlots(SlotSemantics.UPGRADE),
                () -> List.of(
                        GuiText.CompatibleUpgrades.text(),
                        GuiText.CompatibleUpgrade.text(
                                Component.translatable(ModRegistry.BINDING_CARD.get().getDescriptionId()),
                                1))));
    }

    @Override
    protected boolean shouldAddToolbar() {
        return false;
    }

    @Override
    public boolean isPauseScreen() {
        return false;
    }
}
