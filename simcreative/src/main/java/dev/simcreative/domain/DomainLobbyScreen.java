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
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.UUID;

/**
 * Astral Domain Gate lobby screen:
 * - 3 category tabs (Artifact Domains / Boss Domains / Endless)
 * - Scrollable domain list with item icons and arena archetype badges
 * - Clean center details panel (L2Artifacts preview, leyline/leaderboard, dedicated button to open DomainIntelScreen)
 * - Right tier I-V selector + FTB Teams / nearby party checkboxes + Solo / Party launch buttons
 */
public final class DomainLobbyScreen extends Screen {
    private static final int PANEL_W = 452;
    private static final int PANEL_H = 254;
    private static final int LIST_W = 140;
    private static final int RIGHT_W = 106;
    private static final int ROW_H = 24;
    private static final int VISIBLE_ROWS = 8;
    private static final int VISIBLE_CANDIDATES = 4;

    private static final int BG_OUTER = 0xEE12101E;
    private static final int BG_CARD = 0xCC1B172C;
    private static final int BG_ROW = 0xAA221D36;
    private static final int BG_ROW_SEL = 0xDD372B59;
    private static final int BG_ROW_HOV = 0xCC2C2446;
    private static final int BORDER_MAIN = 0xFF6B539E;
    private static final int BORDER_GOLD = 0xFFD9AE54;
    private static final int TEXT_MAIN = 0xFFF3EEFF;
    private static final int TEXT_MUTED = 0xFFA69CB8;
    private static final int TEXT_GOLD = 0xFFF5D57A;
    private static final int TEXT_CORAL = 0xFFFF8899;
    private static final int TEXT_CYAN = 0xFF8BE9FD;

    private final DomainLobbyPayload.OpenLobby data;
    private int activeTab = 0; // 0 = ARTIFACT, 1 = BOSS, 2 = ENDLESS
    private int scrollOffset = 0;
    private int candidateScrollOffset = 0;
    private String selectedDomainId = null;
    private int selectedTier = 1;
    private final Set<UUID> selectedMates = new HashSet<>();

    private int left;
    private int top;

    public DomainLobbyScreen(DomainLobbyPayload.OpenLobby data) {
        super(Component.translatable("gui.simcreative.domain.title"));
        this.data = data;
        selectFirstInTab();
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
        selectedDomainId = list.isEmpty() ? null : list.get(0).id();
        if (activeTab == 1 && selectedTier < DomainConfig.BOSS_MIN_TIER) {
            selectedTier = DomainConfig.BOSS_MIN_TIER;
        }
    }

    private boolean isBossDomainSelected() {
        DomainLobbyPayload.DomainView d = selectedDomain();
        return d != null && d.categoryOrdinal() == 1;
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

    private DomainLobbyPayload.TierView tierView(DomainLobbyPayload.DomainView d) {
        if (d == null || d.tiers().isEmpty()) return null;
        for (DomainLobbyPayload.TierView t : d.tiers()) {
            if (t.tier() == selectedTier) return t;
        }
        return d.tiers().get(0);
    }

    private int activePartySize() {
        return 1 + selectedMates.size();
    }

    @Override
    public void render(GuiGraphics g, int mouseX, int mouseY, float partialTick) {
        renderBackground(g, mouseX, mouseY, partialTick);

        g.fill(left, top, left + PANEL_W, top + PANEL_H, BG_OUTER);
        drawBorder(g, left, top, PANEL_W, PANEL_H, BORDER_MAIN);
        g.fill(left + 1, top + 22, left + PANEL_W - 1, top + 23, BORDER_GOLD);

        g.drawString(font, title, left + 10, top + 7, TEXT_GOLD, false);
        String[] tabKeys = {
                "gui.simcreative.domain.tab_artifact",
                "gui.simcreative.domain.tab_boss",
                "gui.simcreative.domain.tab_endless"
        };
        int tabX = left + 124;
        for (int i = 0; i < 3; i++) {
            int tw = 88;
            int tx = tabX + i * (tw + 6);
            boolean active = (i == activeTab);
            boolean hovered = inRect(mouseX, mouseY, tx, top + 4, tw, 16);
            g.fill(tx, top + 4, tx + tw, top + 20, active ? BG_ROW_SEL : (hovered ? BG_ROW_HOV : BG_CARD));
            drawBorder(g, tx, top + 4, tw, 16, active ? BORDER_GOLD : BORDER_MAIN);
            Component label = Component.translatable(tabKeys[i]);
            g.drawCenteredString(font, label, tx + tw / 2, top + 8, active ? TEXT_GOLD : TEXT_MAIN);
        }

        int contentY = top + 28;
        int contentH = PANEL_H - 36;
        int listX = left + 8;
        int centerX = listX + LIST_W + 6;
        int centerW = PANEL_W - 16 - LIST_W - RIGHT_W - 12;
        int rightX = centerX + centerW + 6;

        renderDomainList(g, listX, contentY, LIST_W, contentH, mouseX, mouseY);
        List<ItemStackTooltip> hoverTips = new ArrayList<>();
        renderDetails(g, centerX, contentY, centerW, contentH, mouseX, mouseY, hoverTips);
        renderRightPanel(g, rightX, contentY, RIGHT_W, contentH, mouseX, mouseY);

        for (ItemStackTooltip tip : hoverTips) {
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
        if (list.isEmpty()) {
            Component empty = Component.translatable(activeTab == 2
                    ? "gui.simcreative.domain.endless_coming"
                    : "gui.simcreative.domain.empty_tab");
            g.drawCenteredString(font, empty, x + w / 2, y + h / 2 - 4, TEXT_MUTED);
            return;
        }

        int maxScroll = Math.max(0, list.size() - VISIBLE_ROWS);
        scrollOffset = Math.max(0, Math.min(maxScroll, scrollOffset));
        for (int i = 0; i < VISIBLE_ROWS; i++) {
            int idx = scrollOffset + i;
            if (idx >= list.size()) break;
            DomainLobbyPayload.DomainView d = list.get(idx);
            int ry = y + 4 + i * (ROW_H + 2);
            boolean sel = d.id().equals(selectedDomainId);
            boolean hov = inRect(mx, my, x + 3, ry, w - 6, ROW_H);
            g.fill(x + 3, ry, x + w - 3, ry + ROW_H, sel ? BG_ROW_SEL : (hov ? BG_ROW_HOV : BG_ROW));
            if (sel) drawBorder(g, x + 3, ry, w - 6, ROW_H, BORDER_GOLD);

            ItemStack icon = resolveIcon(d.iconItem());
            g.renderItem(icon, x + 6, ry + 4);
            String shortName = font.plainSubstrByWidth(d.name(), w - 30);
            g.drawString(font, shortName, x + 25, ry + 4, sel ? TEXT_GOLD : TEXT_MAIN, false);
            g.drawString(font, arenaLabel(d.arenaTypeOrdinal()), x + 25, ry + 14, TEXT_MUTED, false);
        }
    }

    private void renderDetails(GuiGraphics g, int x, int y, int w, int h, int mx, int my, List<ItemStackTooltip> tips) {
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
        if (tv != null) {
            meta += " · " + DomainInstance.formatTime(tv.timeLimitSeconds());
            if (tv.waveCount() > 0) {
                meta += " · " + Component.translatable("gui.simcreative.domain.waves", tv.waveCount()).getString();
            }
        }
        g.drawString(font, font.plainSubstrByWidth(meta, w - 14), x + 8, cy, TEXT_MUTED, false);
        cy += 15;

        int ticketY = y + h - 28;
        int intelBtnY = ticketY - 24;

        // Rewards icon strip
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
                tips.add(new ItemStackTooltip(art, ix, cy));
                ix += 21;
            }
        } else {
            ItemStack bossDrop = resolveIcon(d.iconItem());
            g.fill(ix - 1, cy - 1, ix + 17, cy + 17, BG_ROW);
            drawBorder(g, ix - 1, cy - 1, 18, 18, BORDER_GOLD);
            g.renderItem(bossDrop, ix, cy);
            tips.add(new ItemStackTooltip(bossDrop, ix, cy));
            ix += 21;

            ItemStack bossArt = resolveIcon("l2artifacts:random_" + selectedTier);
            g.fill(ix - 1, cy - 1, ix + 17, cy + 17, BG_ROW);
            drawBorder(g, ix - 1, cy - 1, 18, 18, BORDER_MAIN);
            g.renderItem(bossArt, ix, cy);
            tips.add(new ItemStackTooltip(bossArt, ix, cy));
            ix += 21;
        }
        ItemStack expItem = resolveIcon("l2artifacts:artifact_experience_" + selectedTier);
        g.fill(ix - 1, cy - 1, ix + 17, cy + 17, BG_ROW);
        drawBorder(g, ix - 1, cy - 1, 18, 18, BORDER_MAIN);
        g.renderItem(expItem, ix, cy);
        tips.add(new ItemStackTooltip(expItem, ix, cy));
        cy += 25;

        // Middle content: Endless leaderboard OR Leyline Disorder with ample spacing
        if (d.categoryOrdinal() == 2) {
            g.drawString(font, Component.translatable("gui.simcreative.domain.endless_best", data.personalBestFloor()),
                    x + 8, cy, TEXT_GOLD, false);
            cy += 12;
            g.drawString(font, Component.translatable("gui.simcreative.domain.leaderboard_header"),
                    x + 8, cy, TEXT_MAIN, false);
            cy += 11;
            if (data.leaderboard().isEmpty()) {
                g.drawString(font, Component.translatable("gui.simcreative.domain.leaderboard_empty"),
                        x + 8, cy, TEXT_MUTED, false);
            } else {
                int maxRows = Math.max(1, (intelBtnY - cy - 4) / 11);
                int show = Math.min(maxRows, data.leaderboard().size());
                for (int i = 0; i < show; i++) {
                    DomainLobbyPayload.LeaderboardView lb = data.leaderboard().get(i);
                    String row = (i + 1) + ". " + font.plainSubstrByWidth(lb.playerName(), w - 58);
                    String fl = Component.translatable("gui.simcreative.domain.floor_badge", lb.bestFloor()).getString();
                    g.drawString(font, row, x + 8, cy, i == 0 ? TEXT_GOLD : TEXT_MAIN, false);
                    g.drawString(font, fl, x + w - 8 - font.width(fl), cy, 0xFFC59BFF, false);
                    cy += 11;
                }
            }
        } else {
            g.drawString(font, Component.translatable("gui.simcreative.domain.leyline_header"), x + 8, cy, TEXT_MAIN, false);
            cy += 12;
            String leyTitle = d.leylineTitle().isEmpty()
                    ? Component.translatable("gui.simcreative.domain.leyline_none").getString()
                    : d.leylineTitle();
            g.drawString(font, font.plainSubstrByWidth(leyTitle, w - 16), x + 8, cy, 0xFFC59BFF, false);
            cy += 12;
            if (!d.leylineDesc().isEmpty()) {
                List<FormattedCharSequence> wrapped = font.split(Component.literal(d.leylineDesc()), w - 16);
                int maxLines = Math.max(1, Math.min(4, (intelBtnY - cy - 4) / 11));
                for (int i = 0; i < Math.min(maxLines, wrapped.size()); i++) {
                    g.drawString(font, wrapped.get(i), x + 8, cy, TEXT_MUTED, false);
                    cy += 11;
                }
            }
        }

        // Clean button to open dedicated Spawns & Stats sub-window
        boolean intelHov = inRect(mx, my, x + 6, intelBtnY, w - 12, 17);
        g.fill(x + 6, intelBtnY, x + w - 6, intelBtnY + 17, intelHov ? BG_ROW_SEL : BG_ROW);
        drawBorder(g, x + 6, intelBtnY, w - 12, 17, intelHov ? BORDER_GOLD : BORDER_MAIN);
        g.drawCenteredString(font, Component.translatable("gui.simcreative.domain.btn_open_intel"),
                x + w / 2, intelBtnY + 5, intelHov ? TEXT_GOLD : TEXT_CYAN);

        // Bottom ticket cost strip
        if (tv != null) {
            g.fill(x + 6, ticketY - 2, x + w - 6, ticketY + 22, BG_ROW);
            drawBorder(g, x + 6, ticketY - 2, w - 12, 24, BORDER_MAIN);
            ItemStack ticketStack = resolveIcon(tv.ticketItem());
            g.renderItem(ticketStack, x + 10, ticketY + 2);
            tips.add(new ItemStackTooltip(ticketStack, x + 10, ticketY + 2));

            int owned = countClientItem(ticketStack.getItem());
            int color = owned >= tv.ticketCount() ? 0xFF7BFF9A : 0xFFFF8888;
            String headerLine = Component.translatable("gui.simcreative.domain.ticket_owned", owned).getString();
            g.drawString(font, font.plainSubstrByWidth(headerLine, w - 38), x + 30, ticketY + 1, TEXT_MUTED, false);
            String costLine = ticketStack.getHoverName().getString() + " ×" + tv.ticketCount();
            g.drawString(font, font.plainSubstrByWidth(costLine, w - 38), x + 30, ticketY + 11, color, false);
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
        Component rankLabel = Component.translatable(rankKey);
        g.drawCenteredString(font, rankLabel, x + w / 2, y + 39, TEXT_GOLD);

        DomainLobbyPayload.DomainView d = selectedDomain();
        DomainLobbyPayload.TierView tv = tierView(d);
        if (d != null && tv != null && tv.hostilityLevel() > 0) {
            int partyBonus = Math.max(0, activePartySize() - 1) * d.partyExtraHostility();
            int effLv = tv.hostilityLevel() + partyBonus;
            Component lvLabel = Component.translatable("gui.simcreative.domain.hostility_lv", effLv);
            g.drawCenteredString(font, lvLabel, x + w / 2, y + 50, TEXT_CORAL);
        }

        // Party candidates section (scrollable + capped by server maxPartySize)
        int partyY = y + 64;
        int maxExtra = Math.max(0, data.maxPartySize() - 1);
        g.drawString(font, Component.translatable("gui.simcreative.domain.party_header"), x + 6, partyY, TEXT_MAIN, false);
        String capText = selectedMates.size() + "/" + maxExtra;
        g.drawString(font, capText, x + w - 6 - font.width(capText), partyY, TEXT_MUTED, false);
        partyY += 12;
        if (data.candidates().isEmpty()) {
            g.drawString(font, Component.translatable("gui.simcreative.domain.party_empty"), x + 6, partyY + 4, TEXT_MUTED, false);
        } else {
            int totalCands = data.candidates().size();
            int maxCandScroll = Math.max(0, totalCands - VISIBLE_CANDIDATES);
            if (candidateScrollOffset > maxCandScroll) candidateScrollOffset = maxCandScroll;
            int showCount = Math.min(VISIBLE_CANDIDATES, totalCands - candidateScrollOffset);
            for (int i = 0; i < showCount; i++) {
                DomainLobbyPayload.CandidateView c = data.candidates().get(candidateScrollOffset + i);
                int ry = partyY + i * 18;
                boolean checked = selectedMates.contains(c.id());
                boolean capReached = !checked && selectedMates.size() >= maxExtra;
                boolean hov = !capReached && inRect(mx, my, x + 5, ry, w - 10, 16);
                g.fill(x + 5, ry, x + w - 5, ry + 16, checked ? BG_ROW_SEL : (hov ? BG_ROW_HOV : BG_ROW));
                drawBorder(g, x + 5, ry, w - 10, 16, checked ? BORDER_GOLD : BORDER_MAIN);
                String tag = c.ftbTeammate() ? "T " : "";
                String label = (checked ? "✓ " : "  ") + tag + font.plainSubstrByWidth(c.name(), w - 26);
                int txtCol = checked ? 0xFF7BFF9A : (capReached ? TEXT_MUTED : TEXT_MAIN);
                g.drawString(font, label, x + 8, ry + 4, txtCol, false);
            }
            if (totalCands > VISIBLE_CANDIDATES) {
                String scrollHint = (candidateScrollOffset + 1) + "-" + (candidateScrollOffset + showCount) + "/" + totalCands;
                g.drawCenteredString(font, scrollHint, x + w / 2, partyY + VISIBLE_CANDIDATES * 18 + 1, TEXT_MUTED);
            }
        }

        boolean hasSelection = d != null;
        int soloY = y + h - 44;
        int partyBtnY = y + h - 23;
        drawActionButton(g, x + 6, soloY, w - 12, 18,
                Component.translatable("gui.simcreative.domain.btn_solo"),
                hasSelection, inRect(mx, my, x + 6, soloY, w - 12, 18));
        boolean canParty = hasSelection && !selectedMates.isEmpty();
        drawActionButton(g, x + 6, partyBtnY, w - 12, 18,
                Component.translatable("gui.simcreative.domain.btn_party", selectedMates.size()),
                canParty, inRect(mx, my, x + 6, partyBtnY, w - 12, 18));
    }

    private void drawActionButton(GuiGraphics g, int x, int y, int w, int h, Component label, boolean enabled, boolean hovered) {
        int bg = !enabled ? 0x881A1824 : (hovered ? 0xEE4A3878 : 0xDD332556);
        int border = !enabled ? 0xFF423B54 : BORDER_GOLD;
        int txt = !enabled ? 0xFF777088 : TEXT_GOLD;
        g.fill(x, y, x + w, y + h, bg);
        drawBorder(g, x, y, w, h, border);
        g.drawCenteredString(font, label, x + w / 2, y + 5, txt);
    }

    @Override
    public boolean mouseClicked(double mouseX, double mouseY, int button) {
        if (button != 0) return super.mouseClicked(mouseX, mouseY, button);
        int mx = (int) mouseX;
        int my = (int) mouseY;

        int tabX = left + 124;
        for (int i = 0; i < 3; i++) {
            int tx = tabX + i * 94;
            if (inRect(mx, my, tx, top + 4, 88, 16)) {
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

        // Center panel "Open Spawns & Stats Sub-Window" button
        DomainLobbyPayload.DomainView currentSel = selectedDomain();
        int intelBtnY = contentY + contentH - 28 - 24;
        if (currentSel != null && inRect(mx, my, centerX + 6, intelBtnY, centerW - 12, 17)) {
            Minecraft.getInstance().setScreen(new DomainIntelScreen(
                    this, currentSel, selectedTier, activePartySize(), false, t -> this.selectedTier = t));
            return true;
        }

        // Left list click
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

        // Right tier buttons (Boss Domains allow Tiers III-V)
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

        // Party checkboxes (respect scroll offset and server maxPartySize)
        int partyY = contentY + 76;
        int totalCands = data.candidates().size();
        int maxExtra = Math.max(0, data.maxPartySize() - 1);
        int showCount = Math.min(VISIBLE_CANDIDATES, Math.max(0, totalCands - candidateScrollOffset));
        for (int i = 0; i < showCount; i++) {
            int ry = partyY + i * 18;
            if (inRect(mx, my, rightX + 5, ry, RIGHT_W - 10, 16)) {
                UUID cid = data.candidates().get(candidateScrollOffset + i).id();
                if (!selectedMates.remove(cid) && selectedMates.size() < maxExtra) {
                    selectedMates.add(cid);
                }
                return true;
            }
        }

        // Launch buttons
        DomainLobbyPayload.DomainView sel = selectedDomain();
        if (sel != null) {
            int soloY = contentY + contentH - 44;
            int partyBtnY = contentY + contentH - 23;
            if (inRect(mx, my, rightX + 6, soloY, RIGHT_W - 12, 18)) {
                PacketDistributor.sendToServer(new DomainLobbyPayload.LaunchRequest(
                        data.gatePos(), sel.id(), selectedTier, List.of()));
                onClose();
                return true;
            }
            if (!selectedMates.isEmpty() && inRect(mx, my, rightX + 6, partyBtnY, RIGHT_W - 12, 18)) {
                PacketDistributor.sendToServer(new DomainLobbyPayload.LaunchRequest(
                        data.gatePos(), sel.id(), selectedTier, new ArrayList<>(selectedMates)));
                onClose();
                return true;
            }
        }

        return super.mouseClicked(mouseX, mouseY, button);
    }

    @Override
    public boolean mouseScrolled(double mouseX, double mouseY, double scrollX, double scrollY) {
        int listX = left + 8;
        int centerX = listX + LIST_W + 6;
        int centerW = PANEL_W - 16 - LIST_W - RIGHT_W - 12;
        int rightX = centerX + centerW + 6;
        if (mouseX >= rightX && mouseX < rightX + RIGHT_W) {
            int maxCandScroll = Math.max(0, data.candidates().size() - VISIBLE_CANDIDATES);
            if (maxCandScroll > 0) {
                candidateScrollOffset = Math.max(0, Math.min(maxCandScroll, candidateScrollOffset - (scrollY > 0 ? 1 : -1)));
                return true;
            }
        }
        int maxScroll = Math.max(0, domainsInTab().size() - VISIBLE_ROWS);
        if (maxScroll > 0) {
            scrollOffset = Math.max(0, Math.min(maxScroll, scrollOffset - (scrollY > 0 ? 1 : -1)));
            return true;
        }
        return super.mouseScrolled(mouseX, mouseY, scrollX, scrollY);
    }

    private Component arenaLabel(int ordinal) {
        return switch (ordinal) {
            case 1 -> Component.translatable("gui.simcreative.domain.arena_structure");
            case 2 -> Component.translatable("gui.simcreative.domain.arena_parkour");
            case 3 -> Component.translatable("gui.simcreative.domain.arena_ocean");
            default -> Component.translatable("gui.simcreative.domain.arena_bowl");
        };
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

    private static int countClientItem(Item item) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.player == null || item == Items.AIR) return 0;
        int total = 0;
        for (int i = 0; i < mc.player.getInventory().getContainerSize(); i++) {
            ItemStack s = mc.player.getInventory().getItem(i);
            if (!s.isEmpty() && s.is(item)) total += s.getCount();
        }
        return total;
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

    private record ItemStackTooltip(ItemStack stack, int x, int y) { }
}
