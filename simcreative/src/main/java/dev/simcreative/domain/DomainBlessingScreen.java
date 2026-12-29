package dev.simcreative.domain;

import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import net.minecraft.util.FormattedCharSequence;
import net.neoforged.neoforge.network.PacketDistributor;

import java.util.List;

/** Clean 3-card Astral Blessing selection UI shown between Endless Abyss floors. */
public final class DomainBlessingScreen extends Screen {
    private static final int PANEL_W = 360;
    private static final int PANEL_H = 166;
    private static final int CARD_W = 104;
    private static final int CARD_H = 92;

    private static final int BG_OUTER = 0xEE12101E;
    private static final int BG_CARD = 0xDD1E1832;
    private static final int BG_CARD_HOV = 0xEE362A59;
    private static final int BORDER_MAIN = 0xFF6B539E;
    private static final int BORDER_GOLD = 0xFFD9AE54;
    private static final int TEXT_MAIN = 0xFFF3EEFF;
    private static final int TEXT_MUTED = 0xFFA69CB8;
    private static final int TEXT_GOLD = 0xFFF5D57A;

    private final DomainBlessingPayload.Offer offer;
    private int left;
    private int top;

    public DomainBlessingScreen(DomainBlessingPayload.Offer offer) {
        super(Component.translatable("gui.simcreative.domain.blessing_title", offer.clearedFloor()));
        this.offer = offer;
    }

    @Override
    protected void init() {
        this.left = (this.width - PANEL_W) / 2;
        this.top = (this.height - PANEL_H) / 2;
    }

    @Override
    public boolean isPauseScreen() {
        return false;
    }

    @Override
    public void render(GuiGraphics g, int mouseX, int mouseY, float partialTick) {
        renderBackground(g, mouseX, mouseY, partialTick);
        g.fill(left, top, left + PANEL_W, top + PANEL_H, BG_OUTER);
        drawBorder(g, left, top, PANEL_W, PANEL_H, BORDER_MAIN);
        g.fill(left + 1, top + 24, left + PANEL_W - 1, top + 25, BORDER_GOLD);

        g.drawCenteredString(font, title, left + PANEL_W / 2, top + 8, TEXT_GOLD);

        int count = Math.min(3, offer.blessingIds().size());
        int totalCardsW = count * CARD_W + (count - 1) * 10;
        int startX = left + (PANEL_W - totalCardsW) / 2;
        int cardY = top + 34;

        for (int i = 0; i < count; i++) {
            DomainBlessing b = DomainBlessing.byId(offer.blessingIds().get(i));
            if (b == null) continue;
            int cx = startX + i * (CARD_W + 10);
            boolean hov = inRect(mouseX, mouseY, cx, cardY, CARD_W, CARD_H);
            g.fill(cx, cardY, cx + CARD_W, cardY + CARD_H, hov ? BG_CARD_HOV : BG_CARD);
            drawBorder(g, cx, cardY, CARD_W, CARD_H, hov ? BORDER_GOLD : BORDER_MAIN);

            g.drawCenteredString(font, Component.translatable(b.titleKey), cx + CARD_W / 2, cardY + 12, TEXT_GOLD);
            List<FormattedCharSequence> lines = font.split(Component.translatable(b.descKey), CARD_W - 14);
            int ty = cardY + 32;
            for (int li = 0; li < Math.min(4, lines.size()); li++) {
                g.drawCenteredString(font, lines.get(li), cx + CARD_W / 2, ty, TEXT_MAIN);
                ty += 11;
            }
            g.drawCenteredString(font, Component.translatable("gui.simcreative.domain.blessing_pick_hint"),
                    cx + CARD_W / 2, cardY + CARD_H - 14, hov ? 0xFF7BFF9A : TEXT_MUTED);
        }

        // Bottom cash-out button so players can stop and claim Lootr rewards scaled by cleared floors
        int btnW = 148;
        int btnH = 20;
        int btnX = left + (PANEL_W - btnW) / 2;
        int btnY = top + PANEL_H - 28;
        boolean hovCash = inRect(mouseX, mouseY, btnX, btnY, btnW, btnH);
        g.fill(btnX, btnY, btnX + btnW, btnY + btnH, hovCash ? 0xEE4A3878 : 0xDD2B2145);
        drawBorder(g, btnX, btnY, btnW, btnH, BORDER_GOLD);
        g.drawCenteredString(font, Component.translatable("gui.simcreative.domain.btn_cashout"),
                btnX + btnW / 2, btnY + 6, TEXT_GOLD);
    }

    @Override
    public boolean mouseClicked(double mouseX, double mouseY, int button) {
        if (button != 0) return super.mouseClicked(mouseX, mouseY, button);
        int mx = (int) mouseX;
        int my = (int) mouseY;

        int count = Math.min(3, offer.blessingIds().size());
        int totalCardsW = count * CARD_W + (count - 1) * 10;
        int startX = left + (PANEL_W - totalCardsW) / 2;
        int cardY = top + 34;

        for (int i = 0; i < count; i++) {
            int cx = startX + i * (CARD_W + 10);
            if (inRect(mx, my, cx, cardY, CARD_W, CARD_H)) {
                PacketDistributor.sendToServer(new DomainBlessingPayload.Pick(offer.blessingIds().get(i), false));
                onClose();
                return true;
            }
        }

        int btnW = 148;
        int btnH = 20;
        int btnX = left + (PANEL_W - btnW) / 2;
        int btnY = top + PANEL_H - 28;
        if (inRect(mx, my, btnX, btnY, btnW, btnH)) {
            PacketDistributor.sendToServer(new DomainBlessingPayload.Pick("", true));
            onClose();
            return true;
        }
        return super.mouseClicked(mouseX, mouseY, button);
    }

    private static void drawBorder(GuiGraphics g, int x, int y, int w, int h, int color) {
        g.fill(x, y, x + w, y + 1, color);
        g.fill(x, y + h - 1, x + w, y + h, color);
        g.fill(x, y, x + 1, y + h, color);
        g.fill(x + w - 1, y, x + w, y + h, color);
    }

    private static boolean inRect(int mx, int my, int x, int y, int w, int h) {
        return mx >= x && mx < x + w && my >= y && my < y + h;
    }
}
