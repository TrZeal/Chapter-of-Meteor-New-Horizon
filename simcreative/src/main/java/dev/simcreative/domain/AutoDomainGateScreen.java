package dev.simcreative.domain;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.FormattedCharSequence;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.neoforged.neoforge.network.PacketDistributor;

import java.util.ArrayList;
import java.util.List;

/**
 * Configuration screen for the Automated Astral Domain Gate (simcreative:auto_domain_gate):
 * - 2 category tabs (Artifact Domains / Boss Trials)
 * - Scrollable domain selector, clean center details + dedicated button to open DomainIntelScreen
 * - Right tier I-V selector, live nearby robot count, speed/star preview, FE overdrive readout, and Start / Pause buttons
 */
public final class AutoDomainGateScreen extends Screen {
    private static final int PANEL_W = 452;
    private static final int PANEL_H = 254;
    private static final int LIST_W = 140;
    private static final int RIGHT_W = 112;
    private static final int ROW_H = 24;
    private static final int VISIBLE_ROWS = 8;

    private static final int BG_OUTER = 0xEE111521;
    private static final int BG_CARD = 0xCC181E2E;
    private static final int BG_ROW = 0xAA20273B;
    private static final int BG_ROW_SEL = 0xDD25445A;
    private static final int BG_ROW_HOV = 0xCC28334C;
    private static final int BORDER_MAIN = 0xFF47889E;
    private static final int BORDER_GOLD = 0xFFD9AE54;
    private static final int TEXT_MAIN = 0xFFF2F6FF;
    private static final int TEXT_MUTED = 0xFF9EB0C4;
    private static final int TEXT_GOLD = 0xFFF5D57A;
    private static final int TEXT_CYAN = 0xFF7AE8FF;

    private final AutoDomainPayload.OpenScreen data;
    private int activeTab = 0; // 0 = ARTIFACT, 1 = BOSS
    private int scrollOffset = 0;
    private String selectedDomainId;
    private int selectedTier;

    private int left;
    private int top;

    public AutoDomainGateScreen(AutoDomainPayload.OpenScreen data) {
        super(Component.translatable("gui.simcreative.auto_gate.title"));
        this.data = data;
        this.selectedDomainId = data.selectedDomainId();
        this.selectedTier = Math.max(1, Math.min(5, data.selectedTier()));

        if (selectedDomainId != null && !selectedDomainId.isEmpty()) {
            for (DomainLobbyPayload.DomainView d : data.domains()) {
                if (d.id().equals(selectedDomainId)) {
                    this.activeTab = d.categoryOrdinal() == 1 ? 1 : 0;
                    if (this.activeTab == 1 && this.selectedTier < DomainConfig.BOSS_MIN_TIER) {
                        this.selectedTier = DomainConfig.BOSS_MIN_TIER;
                    }
                    break;
                }
            }
        } else {
            selectFirstInTab();
        }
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

    private List<DomainLobbyPayload.DomainView> domainsInTab() {
        List<DomainLobbyPayload.DomainView> out = new ArrayList<>();
        for (DomainLobbyPayload.DomainView d : data.domains()) {
            if (d.categoryOrdinal() == activeTab) out.add(d);
        }
        return out;
    }

    private void selectFirstInTab() {
        scrollOffset = 0;
        List<DomainLobbyPayload.DomainView> list = domainsInTab();
        selectedDomainId = list.isEmpty() ? "" : list.get(0).id();
        if (activeTab == 1 && selectedTier < DomainConfig.BOSS_MIN_TIER) {
            selectedTier = DomainConfig.BOSS_MIN_TIER;
        }
    }

    private DomainLobbyPayload.DomainView selectedDomain() {
        for (DomainLobbyPayload.DomainView d : domainsInTab()) {
            if (d.id().equals(selectedDomainId)) return d;
        }
        List<DomainLobbyPayload.DomainView> list = domainsInTab();
        if (!list.isEmpty()) {
            selectedDomainId = list.get(0).id();
            return list.get(0);
        }
        return null;
    }

    private boolean isBossDomainSelected() {
        DomainLobbyPayload.DomainView d = selectedDomain();
        return d != null && d.categoryOrdinal() == 1;
    }

    private DomainLobbyPayload.TierView tierView(DomainLobbyPayload.DomainView d) {
        if (d == null || d.tiers().isEmpty()) return null;
        for (DomainLobbyPayload.TierView t : d.tiers()) {
            if (t.tier() == selectedTier) return t;
        }
        return d.tiers().get(0);
    }

    @Override
    public void render(GuiGraphics g, int mouseX, int mouseY, float partialTick) {
        renderBackground(g, mouseX, mouseY, partialTick);

        g.fill(left, top, left + PANEL_W, top + PANEL_H, BG_OUTER);
        drawBorder(g, left, top, PANEL_W, PANEL_H, BORDER_MAIN);
        g.fill(left + 1, top + 22, left + PANEL_W - 1, top + 23, BORDER_GOLD);

        g.drawString(font, title, left + 10, top + 7, TEXT_CYAN, false);

        String[] tabKeys = {
                "gui.simcreative.domain.tab_artifact",
                "gui.simcreative.domain.tab_boss"
        };
        int tabX = left + 144;
        for (int i = 0; i < 2; i++) {
            int tw = 104;
            int tx = tabX + i * (tw + 8);
            boolean active = (i == activeTab);
            boolean hov = inRect(mouseX, mouseY, tx, top + 4, tw, 16);
            g.fill(tx, top + 4, tx + tw, top + 20, active ? BG_ROW_SEL : (hov ? BG_ROW_HOV : BG_CARD));
            drawBorder(g, tx, top + 4, tw, 16, active ? BORDER_GOLD : BORDER_MAIN);
            g.drawCenteredString(font, Component.translatable(tabKeys[i]), tx + tw / 2, top + 8, active ? TEXT_GOLD : TEXT_MAIN);
        }

        int contentY = top + 28;
        int contentH = PANEL_H - 36;
        int listX = left + 8;
        int centerX = listX + LIST_W + 6;
        int centerW = PANEL_W - 16 - LIST_W - RIGHT_W - 12;
        int rightX = centerX + centerW + 6;

        renderDomainList(g, listX, contentY, LIST_W, contentH, mouseX, mouseY);
        List<ItemTip> tips = new ArrayList<>();
        renderDetails(g, centerX, contentY, centerW, contentH, mouseX, mouseY, tips);
        renderRightPanel(g, rightX, contentY, RIGHT_W, contentH, mouseX, mouseY);

        for (ItemTip tip : tips) {
            if (inRect(mouseX, mouseY, tip.x, tip.y, 16, 16)) {
                g.renderTooltip(font, tip.stack, mouseX, mouseY);
                break;
            }
        }
    }

    private void renderDomainList(GuiGraphics g, int x, int y, int w, int h, int mx, int my) {
        g.fill(x, y, x + w, y + h, BG_CARD);
        drawBorder(g, x, y, w, h, BORDER_MAIN);

        List<DomainLobbyPayload.DomainView> list = domainsInTab();
        int maxScroll = Math.max(0, list.size() - VISIBLE_ROWS);
        scrollOffset = Math.max(0, Math.min(maxScroll, scrollOffset));
        for (int i = 0; i < VISIBLE_ROWS; i++) {
            int idx = scrollOffset + i;
            if (idx >= list.size()) break;
            DomainLobbyPayload.DomainView d = list.get(idx);
            int ry = y + 4 + i * (ROW_H + 2);
            boolean sel = d.id().equals(selectedDomainId);
            boolean runningThis = data.enabled() && d.id().equals(data.selectedDomainId());
            boolean hov = inRect(mx, my, x + 3, ry, w - 6, ROW_H);
            g.fill(x + 3, ry, x + w - 3, ry + ROW_H, sel ? BG_ROW_SEL : (hov ? BG_ROW_HOV : BG_ROW));
            if (sel) drawBorder(g, x + 3, ry, w - 6, ROW_H, BORDER_GOLD);

            g.renderItem(resolveIcon(d.iconItem()), x + 6, ry + 4);
            String shortName = font.plainSubstrByWidth(d.name(), w - 30);
            g.drawString(font, shortName, x + 25, ry + 4, sel ? TEXT_GOLD : TEXT_MAIN, false);
            Component sub = runningThis
                    ? Component.translatable("gui.simcreative.auto_gate.badge_active")
                    : arenaLabel(d.arenaTypeOrdinal());
            g.drawString(font, sub, x + 25, ry + 14, runningThis ? 0xFF7BFF9A : TEXT_MUTED, false);
        }
    }

    private void renderDetails(GuiGraphics g, int x, int y, int w, int h, int mx, int my, List<ItemTip> tips) {
        g.fill(x, y, x + w, y + h, BG_CARD);
        drawBorder(g, x, y, w, h, BORDER_MAIN);

        DomainLobbyPayload.DomainView d = selectedDomain();
        if (d == null) return;
        DomainLobbyPayload.TierView tv = tierView(d);

        g.enableScissor(x + 2, y + 2, x + w - 2, y + h - 2);
        int cy = y + 7;
        g.drawString(font, font.plainSubstrByWidth(d.name(), w - 14), x + 8, cy, TEXT_GOLD, false);
        cy += 13;

        String meta = arenaLabel(d.arenaTypeOrdinal()).getString();
        if (tv != null && tv.hostilityLevel() > 0) {
            meta += " · " + Component.translatable("gui.simcreative.domain.hostility_lv", tv.hostilityLevel()).getString();
        }
        g.drawString(font, font.plainSubstrByWidth(meta, w - 14), x + 8, cy, TEXT_MUTED, false);
        cy += 15;

        int ticketY = y + h - 28;
        int intelBtnY = ticketY - 24;

        g.drawString(font, Component.translatable("gui.simcreative.domain.rewards_header"), x + 8, cy, TEXT_MAIN, false);
        cy += 12;
        int ix = x + 8;
        if (!d.artifactSets().isEmpty()) {
            for (String setId : d.artifactSets()) {
                if ("luck_clover".equalsIgnoreCase(setId) && selectedTier < 4) continue;
                ItemStack art = resolveIcon(DomainLootGenerator.previewItemForSet(setId, selectedTier));
                g.fill(ix - 1, cy - 1, ix + 17, cy + 17, BG_ROW);
                drawBorder(g, ix - 1, cy - 1, 18, 18, BORDER_MAIN);
                g.renderItem(art, ix, cy);
                tips.add(new ItemTip(art, ix, cy));
                ix += 21;
            }
        } else {
            ItemStack bossDrop = resolveIcon(d.iconItem());
            g.fill(ix - 1, cy - 1, ix + 17, cy + 17, BG_ROW);
            drawBorder(g, ix - 1, cy - 1, 18, 18, BORDER_GOLD);
            g.renderItem(bossDrop, ix, cy);
            tips.add(new ItemTip(bossDrop, ix, cy));
            ix += 21;

            ItemStack bossArt = resolveIcon("l2artifacts:random_" + selectedTier);
            g.fill(ix - 1, cy - 1, ix + 17, cy + 17, BG_ROW);
            drawBorder(g, ix - 1, cy - 1, 18, 18, BORDER_MAIN);
            g.renderItem(bossArt, ix, cy);
            tips.add(new ItemTip(bossArt, ix, cy));
            ix += 21;
        }
        ItemStack expItem = resolveIcon("l2artifacts:artifact_experience_" + selectedTier);
        g.fill(ix - 1, cy - 1, ix + 17, cy + 17, BG_ROW);
        drawBorder(g, ix - 1, cy - 1, 18, 18, BORDER_MAIN);
        g.renderItem(expItem, ix, cy);
        tips.add(new ItemTip(expItem, ix, cy));
        cy += 25;

        g.drawString(font, Component.translatable("gui.simcreative.auto_gate.guide_title"), x + 8, cy, TEXT_CYAN, false);
        cy += 12;
        List<FormattedCharSequence> guideLines = font.split(
                Component.translatable("gui.simcreative.auto_gate.guide_body"), w - 16);
        int maxLines = Math.max(1, Math.min(5, (intelBtnY - cy - 4) / 11));
        for (int i = 0; i < Math.min(maxLines, guideLines.size()); i++) {
            g.drawString(font, guideLines.get(i), x + 8, cy, TEXT_MUTED, false);
            cy += 11;
        }

        // Clean button to open dedicated Spawns & Stats sub-window
        boolean intelHov = inRect(mx, my, x + 6, intelBtnY, w - 12, 17);
        g.fill(x + 6, intelBtnY, x + w - 6, intelBtnY + 17, intelHov ? BG_ROW_SEL : BG_ROW);
        drawBorder(g, x + 6, intelBtnY, w - 12, 17, intelHov ? BORDER_GOLD : BORDER_MAIN);
        g.drawCenteredString(font, Component.translatable("gui.simcreative.domain.btn_open_intel"),
                x + w / 2, intelBtnY + 5, intelHov ? TEXT_GOLD : TEXT_CYAN);

        // Bottom required key strip
        if (tv != null) {
            g.fill(x + 6, ticketY - 2, x + w - 6, ticketY + 22, BG_ROW);
            drawBorder(g, x + 6, ticketY - 2, w - 12, 24, BORDER_MAIN);
            ItemStack ticketStack = resolveIcon(tv.ticketItem());
            g.renderItem(ticketStack, x + 10, ticketY + 2);
            tips.add(new ItemTip(ticketStack, x + 10, ticketY + 2));

            boolean sameAsConfigured = d.id().equals(data.selectedDomainId()) && selectedTier == data.selectedTier();
            String headerLine = sameAsConfigured
                    ? Component.translatable("gui.simcreative.auto_gate.nearby_keys", data.nearbyKeys()).getString()
                    : Component.translatable("gui.simcreative.domain.ticket_label").getString();
            int keyColor = (!sameAsConfigured || data.nearbyKeys() > 0) ? 0xFF7BFF9A : 0xFFFF8888;
            g.drawString(font, font.plainSubstrByWidth(headerLine, w - 38), x + 30, ticketY + 1, TEXT_MUTED, false);
            String costLine = ticketStack.getHoverName().getString() + " ×" + tv.ticketCount();
            g.drawString(font, font.plainSubstrByWidth(costLine, w - 38), x + 30, ticketY + 11, keyColor, false);
        }
        g.disableScissor();
    }

    private void renderRightPanel(GuiGraphics g, int x, int y, int w, int h, int mx, int my) {
        g.fill(x, y, x + w, y + h, BG_CARD);
        drawBorder(g, x, y, w, h, BORDER_MAIN);

        g.drawString(font, Component.translatable("gui.simcreative.domain.tier_header"), x + 6, y + 7, TEXT_MAIN, false);
        boolean bossMinIII = isBossDomainSelected();
        if (bossMinIII && selectedTier < DomainConfig.BOSS_MIN_TIER) {
            selectedTier = DomainConfig.BOSS_MIN_TIER;
        }

        String[] numerals = {"I", "II", "III", "IV", "V"};
        int bw = (w - 16) / 5;
        for (int t = 1; t <= 5; t++) {
            int bx = x + 6 + (t - 1) * (bw + 1);
            int by = y + 19;
            boolean disabled = bossMinIII && t < DomainConfig.BOSS_MIN_TIER;
            boolean sel = !disabled && (t == selectedTier);
            boolean hov = !disabled && inRect(mx, my, bx, by, bw, 16);
            int bg = disabled ? 0x66151320 : (sel ? BG_ROW_SEL : (hov ? BG_ROW_HOV : BG_ROW));
            int border = disabled ? 0xFF342E46 : (sel ? BORDER_GOLD : BORDER_MAIN);
            int txt = disabled ? 0xFF564F6B : (sel ? TEXT_GOLD : TEXT_MAIN);
            g.fill(bx, by, bx + bw, by + 16, bg);
            drawBorder(g, bx, by, bw, 16, border);
            g.drawCenteredString(font, numerals[t - 1], bx + bw / 2, by + 4, txt);
        }

        String rankKey = switch (selectedTier) {
            case 1 -> "gui.simcreative.domain.rank_1";
            case 2 -> "gui.simcreative.domain.rank_2";
            case 3 -> "gui.simcreative.domain.rank_3";
            case 4 -> "gui.simcreative.domain.rank_4";
            default -> "gui.simcreative.domain.rank_5";
        };
        g.drawCenteredString(font, Component.translatable(rankKey), x + w / 2, y + 39, TEXT_GOLD);

        int boxY = y + 53;
        int boxH = 104;
        g.fill(x + 5, boxY, x + w - 5, boxY + boxH, BG_ROW);
        drawBorder(g, x + 5, boxY, w - 10, boxH, BORDER_MAIN);

        int sy = boxY + 6;
        int botColor = data.nearbyBots() > 0 ? 0xFF7BFF9A : 0xFFFF8888;
        g.drawString(font, Component.translatable("gui.simcreative.auto_gate.bots", data.nearbyBots()),
                x + 9, sy, botColor, false);
        sy += 13;

        boolean hasFe = data.energyStored() >= AutoDomainGateBlockEntity.OVERDRIVE_FE_PER_TICK;
        if (data.nearbyBots() > 0) {
            float sec = AutoDomainGateBlockEntity.computeSecondsPerRun(data.nearbyBots(), hasFe);
            int stars = AutoDomainGateBlockEntity.computeStarRating(data.nearbyBots());
            String starStr = stars >= 3 ? "★★★" : "★★☆";
            g.drawString(font, Component.translatable("gui.simcreative.auto_gate.speed",
                    String.format("%.1f", sec), starStr), x + 9, sy, TEXT_GOLD, false);
        } else {
            g.drawString(font, Component.translatable("gui.simcreative.auto_gate.need_bot"),
                    x + 9, sy, TEXT_MUTED, false);
        }
        sy += 13;

        g.drawString(font, Component.translatable(hasFe
                        ? "gui.simcreative.auto_gate.fe_overdrive"
                        : "gui.simcreative.auto_gate.fe_optional"),
                x + 9, sy, hasFe ? TEXT_CYAN : TEXT_MUTED, false);
        sy += 13;

        g.drawString(font, Component.translatable("gui.simcreative.auto_gate.runs", data.totalRuns()),
                x + 9, sy, TEXT_MAIN, false);
        sy += 15;

        Component st = statusComponent(data.status());
        int stColor = switch (data.status()) {
            case AutoDomainGateBlockEntity.STATUS_RUNNING -> 0xFF7BFF9A;
            case AutoDomainGateBlockEntity.STATUS_IDLE -> TEXT_MUTED;
            default -> 0xFFFFA870;
        };
        g.drawString(font, font.plainSubstrByWidth(st.getString(), w - 18), x + 9, sy, stColor, false);
        sy += 13;

        int barX = x + 9;
        int barW = w - 18;
        g.fill(barX, sy, barX + barW, sy + 7, 0xFF141824);
        drawBorder(g, barX, sy, barW, 7, BORDER_MAIN);
        int fw = Math.round((barW - 2) * (data.progressPct() / 100.0F));
        if (fw > 0) {
            g.fill(barX + 1, sy + 1, barX + 1 + fw, sy + 6, 0xFF5EEAD4);
        }

        boolean hasSelection = selectedDomain() != null;
        int startY = y + h - 44;
        int pauseY = y + h - 23;
        drawActionButton(g, x + 6, startY, w - 12, 18,
                Component.translatable("gui.simcreative.auto_gate.btn_start"),
                hasSelection, inRect(mx, my, x + 6, startY, w - 12, 18));
        drawActionButton(g, x + 6, pauseY, w - 12, 18,
                Component.translatable("gui.simcreative.auto_gate.btn_pause"),
                data.enabled(), inRect(mx, my, x + 6, pauseY, w - 12, 18));
    }

    @Override
    public boolean mouseClicked(double mouseX, double mouseY, int button) {
        if (button != 0) return super.mouseClicked(mouseX, mouseY, button);
        int mx = (int) mouseX;
        int my = (int) mouseY;

        int tabX = left + 144;
        for (int i = 0; i < 2; i++) {
            int tx = tabX + i * 112;
            if (inRect(mx, my, tx, top + 4, 104, 16)) {
                if (activeTab != i) {
                    activeTab = i;
                    selectFirstInTab();
                }
                return true;
            }
        }

        int contentY = top + 28;
        int contentH = PANEL_H - 36;
        int listX = left + 8;
        int centerX = listX + LIST_W + 6;
        int centerW = PANEL_W - 16 - LIST_W - RIGHT_W - 12;
        int rightX = centerX + centerW + 6;

        // Center "Open Spawns & Stats Sub-Window" button
        DomainLobbyPayload.DomainView currentSel = selectedDomain();
        int intelBtnY = contentY + contentH - 28 - 24;
        if (currentSel != null && inRect(mx, my, centerX + 6, intelBtnY, centerW - 12, 17)) {
            Minecraft.getInstance().setScreen(new DomainIntelScreen(
                    this, currentSel, selectedTier, 1, true, t -> this.selectedTier = t));
            return true;
        }

        List<DomainLobbyPayload.DomainView> list = domainsInTab();
        for (int i = 0; i < VISIBLE_ROWS; i++) {
            int idx = scrollOffset + i;
            if (idx >= list.size()) break;
            int ry = contentY + 4 + i * (ROW_H + 2);
            if (inRect(mx, my, listX + 3, ry, LIST_W - 6, ROW_H)) {
                DomainLobbyPayload.DomainView clicked = list.get(idx);
                selectedDomainId = clicked.id();
                if (clicked.categoryOrdinal() == 1 && selectedTier < DomainConfig.BOSS_MIN_TIER) {
                    selectedTier = DomainConfig.BOSS_MIN_TIER;
                }
                return true;
            }
        }

        boolean bossMinIII = isBossDomainSelected();
        int bw = (RIGHT_W - 16) / 5;
        for (int t = 1; t <= 5; t++) {
            int bx = rightX + 6 + (t - 1) * (bw + 1);
            if (inRect(mx, my, bx, contentY + 19, bw, 16)) {
                if (bossMinIII && t < DomainConfig.BOSS_MIN_TIER) return true;
                selectedTier = t;
                return true;
            }
        }

        DomainLobbyPayload.DomainView sel = selectedDomain();
        int startY = contentY + contentH - 44;
        int pauseY = contentY + contentH - 23;
        if (sel != null && inRect(mx, my, rightX + 6, startY, RIGHT_W - 12, 18)) {
            PacketDistributor.sendToServer(new AutoDomainPayload.Configure(
                    data.gatePos(), sel.id(), selectedTier, true));
            onClose();
            return true;
        }
        if (data.enabled() && inRect(mx, my, rightX + 6, pauseY, RIGHT_W - 12, 18)) {
            String id = sel != null ? sel.id() : data.selectedDomainId();
            PacketDistributor.sendToServer(new AutoDomainPayload.Configure(
                    data.gatePos(), id, selectedTier, false));
            onClose();
            return true;
        }

        return super.mouseClicked(mouseX, mouseY, button);
    }

    @Override
    public boolean mouseScrolled(double mouseX, double mouseY, double scrollX, double scrollY) {
        int maxScroll = Math.max(0, domainsInTab().size() - VISIBLE_ROWS);
        if (maxScroll > 0) {
            scrollOffset = Math.max(0, Math.min(maxScroll, scrollOffset - (scrollY > 0 ? 1 : -1)));
            return true;
        }
        return super.mouseScrolled(mouseX, mouseY, scrollX, scrollY);
    }

    public static Component statusComponent(int status) {
        return switch (status) {
            case AutoDomainGateBlockEntity.STATUS_RUNNING -> Component.translatable("gui.simcreative.auto_gate.status_running");
            case AutoDomainGateBlockEntity.STATUS_NO_BOT -> Component.translatable("gui.simcreative.auto_gate.status_no_bot");
            case AutoDomainGateBlockEntity.STATUS_NO_KEY -> Component.translatable("gui.simcreative.auto_gate.status_no_key");
            case AutoDomainGateBlockEntity.STATUS_OUTPUT_FULL -> Component.translatable("gui.simcreative.auto_gate.status_full");
            default -> Component.translatable("gui.simcreative.auto_gate.status_idle");
        };
    }

    private Component arenaLabel(int ordinal) {
        return switch (ordinal) {
            case 1 -> Component.translatable("gui.simcreative.domain.arena_structure");
            case 2 -> Component.translatable("gui.simcreative.domain.arena_parkour");
            case 3 -> Component.translatable("gui.simcreative.domain.arena_ocean");
            default -> Component.translatable("gui.simcreative.domain.arena_bowl");
        };
    }

    private void drawActionButton(GuiGraphics g, int x, int y, int w, int h, Component label, boolean enabled, boolean hovered) {
        int bg = !enabled ? 0x88151924 : (hovered ? 0xEE2B5870 : 0xDD1E3E52);
        int border = !enabled ? 0xFF394456 : BORDER_GOLD;
        int txt = !enabled ? 0xFF6B788A : TEXT_GOLD;
        g.fill(x, y, x + w, y + h, bg);
        drawBorder(g, x, y, w, h, border);
        g.drawCenteredString(font, label, x + w / 2, y + 5, txt);
    }

    private static ItemStack resolveIcon(String id) {
        if (id != null && !id.isBlank()) {
            ResourceLocation loc = ResourceLocation.tryParse(id.trim());
            if (loc != null) {
                Item item = BuiltInRegistries.ITEM.get(loc);
                if (item != Items.AIR) return new ItemStack(item);
            }
        }
        return new ItemStack(Items.NETHER_STAR);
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

    private record ItemTip(ItemStack stack, int x, int y) { }
}
