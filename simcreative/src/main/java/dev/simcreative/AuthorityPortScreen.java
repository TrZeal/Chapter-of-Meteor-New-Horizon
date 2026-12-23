package dev.simcreative;

import appeng.client.gui.AEBaseScreen;
import appeng.client.gui.style.StyleManager;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.item.ItemStack;

import java.util.Map;

/**
 * The port uses AE2's own IO Port background and two 2x3 grids of binding-card
 * slots. Like the vanilla IO Port, the gap between both grids shows a cell-like
 * icon on the left and a drive icon on the right.
 */
public class AuthorityPortScreen extends AEBaseScreen<AuthorityPortMenu> {
    public AuthorityPortScreen(AuthorityPortMenu menu, Inventory inventory, Component title) {
        super(menu, inventory, title, StyleManager.loadStyleDoc("/screens/simcreative_authority_port.json"));
    }

    @Override
    protected boolean shouldAddToolbar() {
        return false;
    }

    @Override
    public void drawBG(GuiGraphics graphics, int offsetX, int offsetY, int mouseX, int mouseY, float partialTicks) {
        super.drawBG(graphics, offsetX, offsetY, mouseX, mouseY, partialTicks);
        this.drawItem(graphics, offsetX + 58, offsetY + 17, new ItemStack(ModRegistry.GENERAL_DISK_1.get()));
        this.drawItem(graphics, offsetX + 102, offsetY + 17, new ItemStack(ModRegistry.DRIVE_ITEM.get()));
    }

    /**
     * Left slots intentionally stay visually empty after insertion. Clicking an
     * empty left slot reports the learning/activation progress stored on the
     * six output units instead of showing a lingering input icon.
     */
    @Override
    public boolean mouseClicked(double mouseX, double mouseY, int button) {
        if (button == 0 && this.menu.getCarried().isEmpty()
                && mouseX >= this.leftPos + 19 && mouseX < this.leftPos + 55
                && mouseY >= this.topPos + 17 && mouseY < this.topPos + 71) {
            this.showLearningProgress();
        }
        return super.mouseClicked(mouseX, mouseY, button);
    }

    private void showLearningProgress() {
        if (this.minecraft == null || this.minecraft.player == null) return;
        this.minecraft.player.displayClientMessage(
                Component.translatable("gui.simcreative.learning_summary.header"), false);
        boolean any = false;
        for (int slot = AuthorityPortBlockEntity.INPUT_SLOTS; slot < AuthorityPortBlockEntity.SIZE; slot++) {
            ItemStack unit = this.menu.getSlot(slot).getItem();
            if (unit.isEmpty()) continue;
            int required = GameplayConfig.learningRequired();
            for (Map.Entry<String, Integer> entry : DiskData.learning(unit).entrySet()) {
                this.minecraft.player.displayClientMessage(Component.translatable(
                        "gui.simcreative.learning_summary.pending",
                        itemName(entry.getKey()), entry.getValue(), required), false);
                any = true;
            }
            for (String id : DiskData.learned(unit)) {
                this.minecraft.player.displayClientMessage(Component.translatable(
                        "gui.simcreative.learning_summary.ready", itemName(id), required, required), false);
                any = true;
            }
            if (unit.getItem() instanceof ModItems.GeneralDiskItem) {
                for (String id : DiskData.entries(unit)) {
                    this.minecraft.player.displayClientMessage(Component.translatable(
                            "gui.simcreative.learning_summary.active", itemName(id)), false);
                    any = true;
                }
            }
        }
        if (!any) {
            this.minecraft.player.displayClientMessage(
                    Component.translatable("gui.simcreative.learning_summary.empty"), false);
        }
    }

    private static Component itemName(String id) {
        try {
            return BuiltInRegistries.ITEM.get(ResourceLocation.parse(id)).getDescription();
        } catch (RuntimeException ignored) {
            return Component.literal(id);
        }
    }

    @Override
    public boolean isPauseScreen() {
        return false;
    }
}
