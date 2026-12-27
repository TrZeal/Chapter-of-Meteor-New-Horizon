package dev.simcreative;

import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.inventory.tooltip.ClientTooltipComponent;
import net.minecraft.world.item.ItemStack;

import java.util.List;

/** Client renderer for {@link DiskTooltipComponent}: up to 8 16x16 icons per row plus optional +N overflow badge. */
public final class ClientDiskTooltipComponent implements ClientTooltipComponent {
    private static final int COLS = 8;
    private static final int CELL = 18;
    private static final int PAD_TOP = 2;
    private static final int PAD_BOTTOM = 2;

    private final List<ItemStack> items;
    private final int overflow;

    public ClientDiskTooltipComponent(DiskTooltipComponent data) {
        this.items = data.items();
        this.overflow = data.overflow();
    }

    private int totalCells() {
        return items.size() + (overflow > 0 ? 1 : 0);
    }

    private int rows() {
        int total = totalCells();
        return total == 0 ? 0 : (total + COLS - 1) / COLS;
    }

    @Override
    public int getHeight() {
        int r = rows();
        return r == 0 ? 0 : PAD_TOP + r * CELL + PAD_BOTTOM;
    }

    @Override
    public int getWidth(Font font) {
        int total = totalCells();
        if (total == 0) return 0;
        int cols = Math.min(COLS, total);
        int baseWidth = cols * CELL;
        if (overflow > 0) {
            String badge = "+" + overflow;
            int badgeCol = items.size() % COLS;
            int badgeEnd = badgeCol * CELL + 2 + font.width(badge);
            return Math.max(baseWidth, badgeEnd);
        }
        return baseWidth;
    }

    @Override
    public void renderImage(Font font, int x, int y, GuiGraphics graphics) {
        int count = items.size();
        for (int i = 0; i < count; i++) {
            int col = i % COLS;
            int row = i / COLS;
            int ix = x + col * CELL;
            int iy = y + PAD_TOP + row * CELL;
            graphics.fill(ix, iy, ix + 16, iy + 16, 0x440D1216);
            graphics.renderItem(items.get(i), ix, iy);
        }
        if (overflow > 0) {
            int col = count % COLS;
            int row = count / COLS;
            int tx = x + col * CELL + 2;
            int ty = y + PAD_TOP + row * CELL + 4;
            graphics.drawString(font, "+" + overflow, tx, ty, 0xFFAAAAAA, true);
        }
    }
}
