package dev.simcreative.domain;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.FormattedCharSequence;
import net.minecraft.world.entity.EntityType;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Optional;
import java.util.function.IntConsumer;

/**
 * Dedicated spacious modal sub-window displaying an Astral Domain's wave spawn roster,
 * live L2Hostility stat scaling table, and arena combat rules without crowding the main lobby.
 */
public final class DomainIntelScreen extends Screen {
    private static final int PANEL_W = 376;
    private static final int PANEL_H = 224;
    private static final int HEADER_H = 26;
    private static final int FOOTER_H = 24;
    private static final int PAD = 8;
    private static final int GAP = 8;
    private static final int LEFT_W = 168;
    private static final int RIGHT_W = PANEL_W - PAD * 2 - GAP - LEFT_W;

    private final Screen parent;
    private final DomainLobbyPayload.DomainView domain;
    private final int partySize;
    private final boolean autoGateTheme;
    private final IntConsumer onTierChanged;

    private int selectedTier;
    private int rosterScroll = 0;
    private int lastRosterMaxScroll = 0;

    private int left;
    private int top;

    public DomainIntelScreen(Screen parent, DomainLobbyPayload.DomainView domain,
                             int initialTier, int partySize, boolean autoGateTheme,
                             IntConsumer onTierChanged) {
        super(Component.translatable("gui.simcreative.domain.intel_window_title"));
        this.parent = parent;
        this.domain = domain;
        this.partySize = Math.max(1, partySize);
        this.autoGateTheme = autoGateTheme;
        this.onTierChanged = onTierChanged;
        this.selectedTier = clampAllowedTier(initialTier);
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
    public void onClose() {
        Minecraft.getInstance().setScreen(parent);
    }

    private boolean isBossDomain() {
        return domain.categoryOrdinal() == 1;
    }

    private int clampAllowedTier(int tier) {
        int min = isBossDomain() ? DomainConfig.BOSS_MIN_TIER : 1;
        return Math.max(min, Math.min(5, tier));
    }

    private DomainLobbyPayload.TierView currentTierView() {
        if (domain.tiers().isEmpty()) return null;
        for (DomainLobbyPayload.TierView tv : domain.tiers()) {
            if (tv.tier() == selectedTier) return tv;
        }
        return domain.tiers().get(0);
    }

    private int bgOuter() { return autoGateTheme ? 0xF2101522 : 0xF212101F; }
    private int bgCard() { return autoGateTheme ? 0xD8171E2E : 0xD81B172D; }
    private int bgCardHeader() { return autoGateTheme ? 0xEE1F2B40 : 0xEE261F3E; }
    private int bgRow() { return autoGateTheme ? 0xAA1F273B : 0xAA221D36; }
    private int bgRowSel() { return autoGateTheme ? 0xDD25445A : 0xDD372B59; }
    private int bgRowHov() { return autoGateTheme ? 0xCC28334C : 0xCC2C2446; }
    private int borderMain() { return autoGateTheme ? 0xFF47889E : 0xFF6B539E; }
    private static final int BORDER_GOLD = 0xFFD9AE54;
    private static final int DIVIDER = 0x557C6DA8;
    private static final int TEXT_MAIN = 0xFFF3EEFF;
    private static final int TEXT_MUTED = 0xFFA69CB8;
    private static final int TEXT_GOLD = 0xFFF5D57A;
    private static final int TEXT_CORAL = 0xFFFF8899;
    private static final int TEXT_CYAN = 0xFF8BE9FD;

    @Override
    public void render(GuiGraphics g, int mouseX, int mouseY, float partialTick) {
        // Dimmed backdrop behind the dedicated sub-window
        g.fill(0, 0, this.width, this.height, 0xB8090810);

        g.fill(left, top, left + PANEL_W, top + PANEL_H, bgOuter());
        drawBorder(g, left, top, PANEL_W, PANEL_H, BORDER_GOLD);
        g.fill(left + 1, top + HEADER_H, left + PANEL_W - 1, top + HEADER_H + 1, borderMain());

        // Header: domain name + live tier switcher pills + close [x]
        String headerName = domain.name() + " · " + DomainInstance.romanTier(selectedTier);
        g.drawString(font, font.plainSubstrByWidth(headerName, 198), left + 10, top + 9, TEXT_GOLD, false);

        int closeX = left + PANEL_W - 22;
        int closeY = top + 5;
        boolean closeHov = inRect(mouseX, mouseY, closeX, closeY, 16, 16);
        g.fill(closeX, closeY, closeX + 16, closeY + 16, closeHov ? 0xDD6A2535 : bgRow());
        drawBorder(g, closeX, closeY, 16, 16, closeHov ? TEXT_CORAL : borderMain());
        g.drawCenteredString(font, "×", closeX + 8, closeY + 4, closeHov ? 0xFFFFFFFF : TEXT_MAIN);

        int pillsStartX = closeX - 102;
        String[] numerals = {"I", "II", "III", "IV", "V"};
        boolean bossMinIII = isBossDomain();
        for (int t = 1; t <= 5; t++) {
            int px = pillsStartX + (t - 1) * 19;
            int py = top + 5;
            boolean disabled = bossMinIII && t < DomainConfig.BOSS_MIN_TIER;
            boolean sel = !disabled && t == selectedTier;
            boolean hov = !disabled && inRect(mouseX, mouseY, px, py, 17, 16);
            int bg = disabled ? 0x55151320 : (sel ? bgRowSel() : (hov ? bgRowHov() : bgRow()));
            int bd = disabled ? 0xFF342E46 : (sel ? BORDER_GOLD : borderMain());
            int tc = disabled ? 0xFF564F6B : (sel ? TEXT_GOLD : TEXT_MAIN);
            g.fill(px, py, px + 17, py + 16, bg);
            drawBorder(g, px, py, 17, 16, bd);
            g.drawCenteredString(font, numerals[t - 1], px + 9, py + 4, tc);
        }

        DomainLobbyPayload.TierView tv = currentTierView();
        int bodyY = top + HEADER_H + 7;
        int bodyH = PANEL_H - HEADER_H - FOOTER_H - 12;
        int leftX = left + PAD;
        int rightX = leftX + LEFT_W + GAP;

        renderRosterCard(g, leftX, bodyY, LEFT_W, bodyH, tv);
        renderStatsCard(g, rightX, bodyY, RIGHT_W, bodyH, tv);

        // Footer bar: Leyline note on left + Return button on right
        int footY = top + PANEL_H - FOOTER_H;
        g.fill(left + 1, footY, left + PANEL_W - 1, footY + 1, DIVIDER);

        String footNote = !domain.leylineTitle().isEmpty()
                ? Component.translatable("gui.simcreative.domain.intel_footer_leyline",
                        domain.leylineTitle(), domain.leylineDesc()).getString()
                : Component.translatable("gui.simcreative.domain.intel_footer_hint").getString();
        g.drawString(font, font.plainSubstrByWidth(footNote, PANEL_W - 92), left + 10, footY + 8, TEXT_MUTED, false);

        int backW = 68;
        int backX = left + PANEL_W - backW - 8;
        int backY = footY + 4;
        boolean backHov = inRect(mouseX, mouseY, backX, backY, backW, 16);
        g.fill(backX, backY, backX + backW, backY + 16, backHov ? bgRowSel() : bgRow());
        drawBorder(g, backX, backY, backW, 16, backHov ? BORDER_GOLD : borderMain());
        g.drawCenteredString(font, Component.translatable("gui.simcreative.domain.intel_btn_back"),
                backX + backW / 2, backY + 4, backHov ? TEXT_GOLD : TEXT_MAIN);
    }

    private void renderRosterCard(GuiGraphics g, int x, int y, int w, int h, DomainLobbyPayload.TierView tv) {
        g.fill(x, y, x + w, y + h, bgCard());
        drawBorder(g, x, y, w, h, borderMain());

        // Card header strip
        g.fill(x + 1, y + 1, x + w - 1, y + 18, bgCardHeader());
        g.fill(x + 1, y + 18, x + w - 1, y + 19, DIVIDER);
        g.drawString(font, Component.translatable("gui.simcreative.domain.intel_roster_header"),
                x + 7, y + 5, TEXT_GOLD, false);

        if (tv != null && domain.categoryOrdinal() != 2) {
            String scaleBadge = Component.translatable("gui.simcreative.domain.intel_scale_badge",
                    fmt2(tv.spawnCountScale())).getString();
            g.drawString(font, scaleBadge, x + w - 7 - font.width(scaleBadge), y + 5, TEXT_CYAN, false);
        }

        int listY = y + 23;
        int listH = h - 27;
        int innerW = w - 16;

        List<RosterRow> rows = buildRosterRows(tv, innerW);
        int rowH = 12;
        int visible = Math.max(1, listH / rowH);
        lastRosterMaxScroll = Math.max(0, rows.size() - visible);
        rosterScroll = Math.max(0, Math.min(lastRosterMaxScroll, rosterScroll));

        g.enableScissor(x + 2, listY - 1, x + w - 2, y + h - 2);
        int cy = listY;
        for (int i = rosterScroll; i < Math.min(rows.size(), rosterScroll + visible); i++) {
            RosterRow r = rows.get(i);
            if (r.wrapped != null) {
                g.drawString(font, r.wrapped, x + 7, cy + 1, r.color, false);
            } else if (r.rightText != null) {
                int rw = font.width(r.rightText);
                int maxLeft = Math.max(24, innerW - rw - 6);
                g.drawString(font, font.plainSubstrByWidth(r.leftText, maxLeft), x + 7, cy + 1, r.color, false);
                g.drawString(font, r.rightText, x + w - 8 - rw, cy + 1, r.rightColor, false);
            } else if (r.leftText != null && !r.leftText.isEmpty()) {
                g.drawString(font, font.plainSubstrByWidth(r.leftText, innerW), x + 7, cy + 1, r.color, false);
            }
            cy += rowH;
        }
        g.disableScissor();

        if (lastRosterMaxScroll > 0) {
            int bx = x + w - 5;
            g.fill(bx, listY, bx + 2, listY + listH, 0x55101018);
            int th = Math.max(14, (int) Math.round(listH * (visible / (double) rows.size())));
            int ty = listY + (int) Math.round((listH - th) * (rosterScroll / (double) lastRosterMaxScroll));
            g.fill(bx, ty, bx + 2, ty + th, BORDER_GOLD);
        }
    }

    private List<RosterRow> buildRosterRows(DomainLobbyPayload.TierView tv, int innerW) {
        List<RosterRow> out = new ArrayList<>();
        if (domain.categoryOrdinal() == 2) {
            for (FormattedCharSequence seq : font.split(
                    Component.translatable("gui.simcreative.domain.intel_endless_roster_1"), innerW)) {
                out.add(RosterRow.wrapped(seq, TEXT_MAIN));
            }
            out.add(RosterRow.spacer());
            for (FormattedCharSequence seq : font.split(
                    Component.translatable("gui.simcreative.domain.intel_endless_roster_2"), innerW)) {
                out.add(RosterRow.wrapped(seq, TEXT_CORAL));
            }
            return out;
        }
        if (tv == null || tv.waves().isEmpty()) {
            out.add(RosterRow.header(Component.translatable("gui.simcreative.domain.intel_roster_empty").getString(), TEXT_MUTED));
            return out;
        }
        for (int wi = 0; wi < tv.waves().size(); wi++) {
            if (wi > 0) out.add(RosterRow.spacer());
            DomainLobbyPayload.WaveView wv = tv.waves().get(wi);
            out.add(RosterRow.header(Component.translatable("gui.simcreative.domain.intel_wave_label", wi + 1).getString(), TEXT_CYAN));
            for (DomainLobbyPayload.SpawnView sv : wv.spawns()) {
                String name = entityDisplayName(sv.entityId());
                String prefix = sv.boss() ? "★ " : "· ";
                out.add(RosterRow.entry(prefix + name, "×" + sv.count(),
                        sv.boss() ? TEXT_CORAL : TEXT_MAIN, sv.boss() ? TEXT_CORAL : TEXT_GOLD));
            }
        }
        return out;
    }

    private void renderStatsCard(GuiGraphics g, int x, int y, int w, int h, DomainLobbyPayload.TierView tv) {
        g.fill(x, y, x + w, y + h, bgCard());
        drawBorder(g, x, y, w, h, borderMain());

        // Card header strip
        g.fill(x + 1, y + 1, x + w - 1, y + 18, bgCardHeader());
        g.fill(x + 1, y + 18, x + w - 1, y + 19, DIVIDER);
        g.drawString(font, Component.translatable("gui.simcreative.domain.intel_stats_header"),
                x + 7, y + 5, TEXT_GOLD, false);

        String partyBadge = Component.translatable("gui.simcreative.domain.intel_party_badge", partySize).getString();
        g.drawString(font, partyBadge, x + w - 7 - font.width(partyBadge), y + 5, TEXT_MUTED, false);

        if (tv == null) return;

        int partyBonus = Math.max(0, partySize - 1) * domain.partyExtraHostility();
        int mobLv = tv.mobHostilityLevel() + partyBonus;
        int bossLv = tv.bossHostilityLevel() > 0 ? (tv.bossHostilityLevel() + partyBonus) : 0;
        double hpF = domain.hostilityHpFactor();
        double dmgF = domain.hostilityDmgFactor();

        int cy = y + 23;
        int step = 12;

        // Section 1: Current Tier Live Multipliers
        drawKvRow(g, x, w, cy,
                Component.translatable("gui.simcreative.domain.intel_kv_mob_lv").getString(),
                "Lv." + mobLv, TEXT_MUTED, TEXT_MAIN);
        cy += step;
        drawKvRow(g, x, w, cy,
                Component.translatable("gui.simcreative.domain.intel_kv_mob_mult").getString(),
                fmt2(1.0 + mobLv * hpF) + "× / " + fmt2(1.0 + mobLv * dmgF) + "×", TEXT_MUTED, TEXT_CYAN);
        cy += step;

        if (bossLv > 0) {
            drawKvRow(g, x, w, cy,
                    Component.translatable("gui.simcreative.domain.intel_kv_boss_lv").getString(),
                    "Lv." + bossLv, TEXT_MUTED, TEXT_CORAL);
            cy += step;
            drawKvRow(g, x, w, cy,
                    Component.translatable("gui.simcreative.domain.intel_kv_boss_mult").getString(),
                    fmt2(1.0 + bossLv * hpF) + "× / " + fmt2(1.0 + bossLv * dmgF) + "×", TEXT_MUTED, TEXT_CORAL);
            cy += step;
        }

        // Divider 1
        cy += 1;
        g.fill(x + 7, cy, x + w - 7, cy + 1, DIVIDER);
        cy += 5;

        // Section 2: Formulas & Scaling
        drawKvRow(g, x, w, cy,
                Component.translatable("gui.simcreative.domain.intel_kv_hp_formula").getString(),
                "1 + " + fmt2(hpF) + " × Lv", TEXT_MUTED, TEXT_MAIN);
        cy += step;
        drawKvRow(g, x, w, cy,
                Component.translatable("gui.simcreative.domain.intel_kv_atk_formula").getString(),
                "1 + " + fmt2(dmgF) + " × Lv", TEXT_MUTED, TEXT_MAIN);
        cy += step;
        drawKvRow(g, x, w, cy,
                Component.translatable("gui.simcreative.domain.intel_kv_scaling").getString(),
                Component.translatable("gui.simcreative.domain.intel_val_scaling",
                        domain.partyExtraHostility(), domain.endlessPerFloorHostility()).getString(),
                TEXT_MUTED, TEXT_GOLD);
        cy += step;

        // Divider 2
        cy += 1;
        g.fill(x + 7, cy, x + w - 7, cy + 1, DIVIDER);
        cy += 5;

        // Section 3: Combat Rules
        drawKvRow(g, x, w, cy,
                Component.translatable("gui.simcreative.domain.intel_kv_traits").getString(),
                Component.translatable("gui.simcreative.domain.intel_val_traits", domain.hostilityMaxTraits()).getString(),
                TEXT_MUTED, TEXT_MAIN);
        cy += step;
        drawKvRow(g, x, w, cy,
                Component.translatable("gui.simcreative.domain.intel_kv_aggro").getString(),
                Component.translatable("gui.simcreative.domain.intel_val_aggro").getString(),
                TEXT_MUTED, TEXT_CYAN);
        cy += step;
        drawKvRow(g, x, w, cy,
                Component.translatable("gui.simcreative.domain.intel_kv_loot").getString(),
                Component.translatable("gui.simcreative.domain.intel_val_loot").getString(),
                TEXT_MUTED, TEXT_GOLD);
    }

    private void drawKvRow(GuiGraphics g, int x, int w, int y, String label, String value, int labelColor, int valueColor) {
        g.drawString(font, label, x + 7, y, labelColor, false);
        int vw = font.width(value);
        g.drawString(font, value, x + w - 7 - vw, y, valueColor, false);
    }

    @Override
    public boolean mouseClicked(double mouseX, double mouseY, int button) {
        if (button != 0) return super.mouseClicked(mouseX, mouseY, button);
        int mx = (int) mouseX;
        int my = (int) mouseY;

        // Click outside the modal window closes it smoothly
        if (!inRect(mx, my, left, top, PANEL_W, PANEL_H)) {
            onClose();
            return true;
        }

        // Top-right [x] close button
        int closeX = left + PANEL_W - 22;
        if (inRect(mx, my, closeX, top + 5, 16, 16)) {
            onClose();
            return true;
        }

        // Bottom-right [Return] button
        int backW = 68;
        int backX = left + PANEL_W - backW - 8;
        int backY = top + PANEL_H - FOOTER_H + 4;
        if (inRect(mx, my, backX, backY, backW, 16)) {
            onClose();
            return true;
        }

        // Header tier switcher pills
        int pillsStartX = closeX - 102;
        boolean bossMinIII = isBossDomain();
        for (int t = 1; t <= 5; t++) {
            int px = pillsStartX + (t - 1) * 19;
            if (inRect(mx, my, px, top + 5, 17, 16)) {
                if (bossMinIII && t < DomainConfig.BOSS_MIN_TIER) return true;
                selectedTier = t;
                rosterScroll = 0;
                if (onTierChanged != null) onTierChanged.accept(t);
                return true;
            }
        }

        return super.mouseClicked(mouseX, mouseY, button);
    }

    @Override
    public boolean mouseScrolled(double mouseX, double mouseY, double scrollX, double scrollY) {
        if (lastRosterMaxScroll > 0) {
            int bodyY = top + HEADER_H + 7;
            int bodyH = PANEL_H - HEADER_H - FOOTER_H - 12;
            if (inRect((int) mouseX, (int) mouseY, left + PAD, bodyY, LEFT_W, bodyH)) {
                rosterScroll = Math.max(0, Math.min(lastRosterMaxScroll, rosterScroll - (scrollY > 0 ? 1 : -1)));
                return true;
            }
        }
        return super.mouseScrolled(mouseX, mouseY, scrollX, scrollY);
    }

    static String entityDisplayName(String entityId) {
        if (entityId == null || entityId.isBlank()) return "?";
        ResourceLocation loc = ResourceLocation.tryParse(entityId.trim());
        if (loc != null) {
            Optional<EntityType<?>> opt = BuiltInRegistries.ENTITY_TYPE.getOptional(loc);
            if (opt.isPresent()) {
                return opt.get().getDescription().getString();
            }
        }
        int colon = entityId.indexOf(':');
        return colon >= 0 ? entityId.substring(colon + 1) : entityId;
    }

    private static String fmt2(double v) {
        return String.format(Locale.ROOT, "%.2f", v);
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

    private record RosterRow(String leftText, String rightText, int color, int rightColor, FormattedCharSequence wrapped) {
        static RosterRow header(String text, int color) { return new RosterRow(text, null, color, color, null); }
        static RosterRow entry(String left, String right, int lc, int rc) { return new RosterRow(left, right, lc, rc, null); }
        static RosterRow wrapped(FormattedCharSequence seq, int color) { return new RosterRow(null, null, color, color, seq); }
        static RosterRow spacer() { return new RosterRow("", null, 0, 0, null); }
    }
}
