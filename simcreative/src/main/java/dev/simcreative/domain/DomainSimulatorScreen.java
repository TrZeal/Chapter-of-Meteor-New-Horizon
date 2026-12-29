package dev.simcreative.domain;

import net.minecraft.ChatFormatting;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;

import java.util.List;

/**
 * Clean, restrained GUI screen for the Astral Domain Simulator (176x174):
 * - Left FE energy bar (8,000,000 FE capacity)
 * - Chip slot + Tier Key slot -> horizontal progress bar -> 3x3 output grid
 * - Standard player inventory below
 */
public final class DomainSimulatorScreen extends AbstractContainerScreen<DomainSimulatorMenu> {
    private static final int BG_OUTER = 0xFF282530;
    private static final int BG_INNER = 0xFF332F3D;
    private static final int BORDER_LIGHT = 0xFF565066;
    private static final int BORDER_DARK = 0xFF1A1822;
    private static final int SLOT_BG = 0xFF201D28;
    private static final int TEXT_TITLE = 0xFFEFECE6;
    private static final int TEXT_MUTED = 0xFFACA7B8;

    private static final int ENERGY_X = 12;
    private static final int ENERGY_Y = 22;
    private static final int ENERGY_W = 12;
    private static final int ENERGY_H = 54;

    private static final int BAR_X = 64;
    private static final int BAR_Y = 43;
    private static final int BAR_W = 36;
    private static final int BAR_H = 10;

    public DomainSimulatorScreen(DomainSimulatorMenu menu, Inventory playerInv, Component title) {
        super(menu, playerInv, title);
        this.imageWidth = 176;
        this.imageHeight = 174;
        this.titleLabelX = 8;
        this.titleLabelY = 6;
        this.inventoryLabelX = 8;
        this.inventoryLabelY = 81;
    }

    @Override
    protected void renderBg(GuiGraphics g, float partialTick, int mouseX, int mouseY) {
        int x = leftPos;
        int y = topPos;

        // Soft vanilla-style beveled slate panel
        g.fill(x, y, x + imageWidth, y + imageHeight, BG_OUTER);
        g.fill(x + 2, y + 2, x + imageWidth - 2, y + imageHeight - 2, BG_INNER);
        drawBevel(g, x, y, imageWidth, imageHeight, BORDER_LIGHT, BORDER_DARK);

        // Recessed slot frames matching all registered menu slots
        for (Slot s : menu.slots) {
            int sx = x + s.x - 1;
            int sy = y + s.y - 1;
            g.fill(sx, sy, sx + 18, sy + 18, SLOT_BG);
            drawBevel(g, sx, sy, 18, 18, BORDER_DARK, BORDER_LIGHT);
        }

        // Left FE energy gauge
        int ex = x + ENERGY_X;
        int ey = y + ENERGY_Y;
        g.fill(ex, ey, ex + ENERGY_W, ey + ENERGY_H, SLOT_BG);
        drawBevel(g, ex, ey, ENERGY_W, ENERGY_H, BORDER_DARK, BORDER_LIGHT);
        int stored = menu.energyStored();
        float eRatio = Math.max(0.0F, Math.min(1.0F, stored / (float) DomainSimulatorBlockEntity.ENERGY_CAPACITY));
        int fillH = Math.round(eRatio * (ENERGY_H - 2));
        if (fillH > 0) {
            int fy0 = ey + ENERGY_H - 1 - fillH;
            g.fillGradient(ex + 1, fy0, ex + ENERGY_W - 1, ey + ENERGY_H - 1, 0xFF7DD3FC, 0xFF3B82F6);
        }

        // Center horizontal progress bar
        int bx = x + BAR_X;
        int by = y + BAR_Y;
        g.fill(bx, by, bx + BAR_W, by + BAR_H, SLOT_BG);
        drawBevel(g, bx, by, BAR_W, BAR_H, BORDER_DARK, BORDER_LIGHT);
        float pRatio = Math.max(0.0F, Math.min(1.0F, menu.progress() / (float) menu.maxProgress()));
        int fillW = Math.round(pRatio * (BAR_W - 2));
        if (fillW > 0) {
            g.fill(bx + 1, by + 1, bx + 1 + fillW, by + BAR_H - 1, 0xFFC084FC);
        }
    }

    @Override
    protected void renderLabels(GuiGraphics g, int mouseX, int mouseY) {
        g.drawString(font, title, titleLabelX, titleLabelY, TEXT_TITLE, false);
        g.drawString(font, playerInventoryTitle, inventoryLabelX, inventoryLabelY, TEXT_MUTED, false);

        // Concise status text centered above/below progress bar
        Component statusText = statusComponent(menu.status());
        int statusColor = switch (menu.status()) {
            case DomainSimulatorBlockEntity.STATUS_RUNNING -> 0xFF86EFAC;
            case DomainSimulatorBlockEntity.STATUS_OUTPUT_FULL, DomainSimulatorBlockEntity.STATUS_NO_POWER -> 0xFFFCA5A5;
            default -> TEXT_MUTED;
        };
        g.drawCenteredString(font, statusText, BAR_X + BAR_W / 2, BAR_Y + 14, statusColor);

        // Show imprinted chip domain name cleanly at top-right if present
        ItemStack chip = menu.chipStack();
        if (DomainMemoryChipItem.isImprinted(chip)) {
            String summary = DomainMemoryChipItem.domainName(chip) + " "
                    + DomainInstance.romanTier(DomainMemoryChipItem.tier(chip));
            String trimmed = font.plainSubstrByWidth(summary, 96);
            g.drawString(font, trimmed, imageWidth - 8 - font.width(trimmed), titleLabelY, 0xFFE6CD87, false);
        }
    }

    @Override
    public void render(GuiGraphics g, int mouseX, int mouseY, float partialTick) {
        renderBackground(g, mouseX, mouseY, partialTick);
        super.render(g, mouseX, mouseY, partialTick);
        renderTooltip(g, mouseX, mouseY);

        int relX = mouseX - leftPos;
        int relY = mouseY - topPos;
        // Energy bar tooltip
        if (relX >= ENERGY_X && relX < ENERGY_X + ENERGY_W && relY >= ENERGY_Y && relY < ENERGY_Y + ENERGY_H) {
            int stored = menu.energyStored();
            int rate = menu.fePerTick();
            List<Component> lines = rate > 0
                    ? List.of(
                            Component.translatable("gui.simcreative.simulator.energy",
                                    String.format("%,d", stored),
                                    String.format("%,d", DomainSimulatorBlockEntity.ENERGY_CAPACITY))
                                    .withStyle(ChatFormatting.AQUA),
                            Component.translatable("gui.simcreative.simulator.rate",
                                    String.format("%,d", rate))
                                    .withStyle(ChatFormatting.GRAY))
                    : List.of(Component.translatable("gui.simcreative.simulator.energy",
                            String.format("%,d", stored),
                            String.format("%,d", DomainSimulatorBlockEntity.ENERGY_CAPACITY))
                            .withStyle(ChatFormatting.AQUA));
            g.renderComponentTooltip(font, lines, mouseX, mouseY);
        } else if (relX >= BAR_X && relX < BAR_X + BAR_W && relY >= BAR_Y && relY < BAR_Y + BAR_H) {
            int pct = Math.round(100.0F * menu.progress() / menu.maxProgress());
            g.renderComponentTooltip(font, List.of(
                    Component.translatable("gui.simcreative.simulator.progress", pct)
                            .withStyle(ChatFormatting.LIGHT_PURPLE),
                    statusComponent(menu.status()).copy().withStyle(ChatFormatting.GRAY)
            ), mouseX, mouseY);
        }
    }

    public static Component statusComponent(int status) {
        return switch (status) {
            case DomainSimulatorBlockEntity.STATUS_RUNNING -> Component.translatable("gui.simcreative.simulator.status_running");
            case DomainSimulatorBlockEntity.STATUS_NO_KEY -> Component.translatable("gui.simcreative.simulator.status_no_key");
            case DomainSimulatorBlockEntity.STATUS_NO_POWER -> Component.translatable("gui.simcreative.simulator.status_no_power");
            case DomainSimulatorBlockEntity.STATUS_OUTPUT_FULL -> Component.translatable("gui.simcreative.simulator.status_full");
            default -> Component.translatable("gui.simcreative.simulator.status_no_chip");
        };
    }

    private static void drawBevel(GuiGraphics g, int x, int y, int w, int h, int topLeft, int bottomRight) {
        g.fill(x, y, x + w, y + 1, topLeft);
        g.fill(x, y, x + 1, y + h, topLeft);
        g.fill(x, y + h - 1, x + w, y + h, bottomRight);
        g.fill(x + w - 1, y, x + w, y + h, bottomRight);
    }
}
