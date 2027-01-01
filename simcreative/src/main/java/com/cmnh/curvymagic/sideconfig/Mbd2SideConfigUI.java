package com.cmnh.curvymagic.sideconfig;

import com.cmnh.curvymagic.CurvyMagicMod;
import com.cmnh.curvymagic.sideconfig.HatchSideConfigManager.HatchSpec;
import com.cmnh.curvymagic.sideconfig.HatchSideConfigManager.RelativeSide;
import com.cmnh.curvymagic.sideconfig.HatchSideConfigManager.SideConfigSnapshot;
import com.lowdragmc.lowdraglib2.gui.sync.bindings.impl.DataBindingBuilder;
import com.lowdragmc.lowdraglib2.gui.texture.IGuiTexture;
import com.lowdragmc.lowdraglib2.gui.texture.ItemStackTexture;
import com.lowdragmc.lowdraglib2.gui.texture.SpriteTexture;
import com.lowdragmc.lowdraglib2.gui.ui.UI;
import com.lowdragmc.lowdraglib2.gui.ui.UIElement;
import com.lowdragmc.lowdraglib2.gui.ui.data.Horizontal;
import com.lowdragmc.lowdraglib2.gui.ui.data.Vertical;
import com.lowdragmc.lowdraglib2.gui.ui.elements.Label;
import com.lowdragmc.lowdraglib2.gui.ui.event.HoverTooltips;
import com.lowdragmc.lowdraglib2.gui.ui.event.UIEvents;
import com.lowdragmc.lowdraglib2.gui.ui.style.StyleOrigin;
import com.lowdragmc.lowdraglib2.gui.ui.styletemplate.Sprites;
import com.lowdragmc.mbd2.api.capability.recipe.IO;
import com.lowdragmc.mbd2.common.machine.MBDMachine;
import com.lowdragmc.mbd2.common.machine.definition.config.event.MachineUIEvent;
import java.util.ArrayList;
import java.util.EnumMap;
import java.util.List;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.concurrent.atomic.AtomicReference;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;

/**
 * Mekanism-style foldable Side Configuration &amp; Auto-Eject/Pull UI for all 6
 * CMNH MBD2 hatches, plus a quick Auto-Eject batch toggle on the Starlight
 * Greenhouse controller header.
 *
 * <p>Uses custom beveled pixel-art GUI sprites bundled in {@code curvy_magic}
 * and explicit label box dimensions so every glyph and block icon is cleanly
 * centered with balanced spacing.</p>
 */
public final class Mbd2SideConfigUI {
    public static final String ID_TAB_BTN = "cmnh_side_tab_btn";
    public static final String ID_PANEL = "cmnh_side_panel";
    public static final String ID_PANEL_TITLE = "cmnh_side_title";
    public static final String ID_CLOSE_BTN = "cmnh_side_close_btn";
    public static final String ID_MATRIX_BOX = "cmnh_side_matrix_box";
    public static final String ID_MATRIX_SCREEN = "cmnh_side_matrix_screen";
    public static final String ID_BTN_RESET = "cmnh_side_btn_reset";
    public static final String ID_BTN_ALL = "cmnh_side_btn_all";
    public static final String ID_BTN_EJECT = "cmnh_side_btn_eject";
    public static final String ID_BTN_PULL = "cmnh_side_btn_pull";
    public static final String ID_LBL_EJECT = "cmnh_side_lbl_eject";
    public static final String ID_LBL_PULL = "cmnh_side_lbl_pull";

    public static final String ID_GH_EJECT_BTN = "cmnh_gh_eject_btn";
    public static final String ID_GH_EJECT_LBL = "cmnh_gh_eject_lbl";

    public static final String ID_PLANTING_ROOT = "planting_hatch_ui";
    public static final String ID_PLANTING_RIGHT_COL = "planting_right_col";

    public static final int PANEL_WIDTH = 78;
    public static final int PANEL_HEIGHT = 106;
    private static final int PANEL_INNER_WIDTH = 68;

    public static final int DEFAULT_TAB_LEFT = -21;
    public static final int DEFAULT_TAB_TOP = 8;
    public static final int DEFAULT_PANEL_LEFT = -(PANEL_WIDTH + 2);
    public static final int DEFAULT_PANEL_TOP = 0;

    // In-bounds right-column coordinates strictly for planting_hatch_ui (366x184 body, <=198 total height):
    // tabBtn sits at top-right [338..360] x [6..28], drawer centers in right column [233..311] x [36..142].
    public static final int PLANTING_TAB_LEFT = 338;
    public static final int PLANTING_TAB_TOP = 6;
    public static final int PLANTING_PANEL_LEFT = 233;
    public static final int PLANTING_PANEL_TOP = 36;

    private static final IGuiTexture TEX_GTL_CHASSIS = SpriteTexture.of("ldlib2:textures/gui/background.png").setBorder(4);
    private static final IGuiTexture TEX_GTL_BEZEL = SpriteTexture.of("ldlib2:textures/gui/background_inverse.png").setBorder(4);
    private static final IGuiTexture TEX_GTL_DISPLAY = SpriteTexture.of("curvy_magic:textures/gui/gtl_display.png").setBorder(0);
    private static final IGuiTexture TEX_TAB_BTN = SpriteTexture.of("ldlib2:textures/gui/tabs_left.png").setSprite(0, 28, 32, 28).setBorder(0);
    private static final IGuiTexture TEX_BTN_CLOSE = sprite("curvy_magic:textures/gui/side_btn_close.png");

    private static final IGuiTexture TEX_SIDE_NONE = sprite("curvy_magic:textures/gui/side_btn_none.png");
    private static final IGuiTexture TEX_SIDE_IN = sprite("curvy_magic:textures/gui/side_btn_in.png");
    private static final IGuiTexture TEX_SIDE_OUT = sprite("curvy_magic:textures/gui/side_btn_out.png");
    private static final IGuiTexture TEX_SIDE_BOTH = sprite("curvy_magic:textures/gui/side_btn_both.png");
    private static final IGuiTexture TEX_SIDE_UTIL = sprite("curvy_magic:textures/gui/side_btn_util.png");

    private static final IGuiTexture TEX_TOGGLE_OFF = sprite("curvy_magic:textures/gui/side_toggle_off.png");
    private static final IGuiTexture TEX_TOGGLE_EJECT_ON = sprite("curvy_magic:textures/gui/side_toggle_eject_on.png");
    private static final IGuiTexture TEX_TOGGLE_PULL_ON = sprite("curvy_magic:textures/gui/side_toggle_pull_on.png");
    private static final IGuiTexture TEX_GH_OFF = sprite("curvy_magic:textures/gui/side_toggle_gh_off.png");
    private static final IGuiTexture TEX_GH_ON = sprite("curvy_magic:textures/gui/side_toggle_gh_on.png");

    // Client-only SDF theme skin delegates (installed by CmnhModernUITheme on Dist.CLIENT; never references client classes on server)
    private static volatile java.util.function.Function<IO, IGuiTexture> clientSideTileSkin = null;
    private static volatile java.util.function.BiFunction<Boolean, Boolean, IGuiTexture> clientToggleSkin = null;
    private static volatile java.util.function.Function<Boolean, IGuiTexture> clientGhToggleSkin = null;

    public static void installClientSkin(
        java.util.function.Function<IO, IGuiTexture> sideTileSkin,
        java.util.function.BiFunction<Boolean, Boolean, IGuiTexture> toggleSkin,
        java.util.function.Function<Boolean, IGuiTexture> ghToggleSkin
    ) {
        clientSideTileSkin = sideTileSkin;
        clientToggleSkin = toggleSkin;
        clientGhToggleSkin = ghToggleSkin;
    }

    private Mbd2SideConfigUI() {}

    private static IGuiTexture sprite(String path) {
        return SpriteTexture.of(path).setBorder(0);
    }

    public static String sideBtnId(RelativeSide rel) {
        return "cmnh_side_btn_" + rel.key;
    }

    public static String sideIconId(RelativeSide rel) {
        return "cmnh_side_icon_" + rel.key;
    }

    public static String sideLabelId(RelativeSide rel) {
        return "cmnh_side_lbl_" + rel.key;
    }

    private static void lss(UIElement el, String prop, String value) {
        el.lss(prop, value, StyleOrigin.INLINE);
    }

    private static void setVisible(UIElement el, boolean visible) {
        lss(el, "display", visible ? "flex" : "none");
    }

    private static Label makeCenteredLabel(String id, String text, int width, int height) {
        Label lbl = new Label();
        if (id != null && !id.isEmpty()) {
            lbl.setId(id);
        }
        lss(lbl, "width", String.valueOf(width));
        lss(lbl, "height", String.valueOf(height));
        lss(lbl, "padding-bottom", "1");
        lbl.textStyle(s -> s.textAlignHorizontal(Horizontal.CENTER).textAlignVertical(Vertical.CENTER));
        lbl.setText(Component.literal(text));
        return lbl;
    }

    private static void setSubtreeActive(UIElement node, boolean active) {
        if (node == null) return;
        node.setActive(active);
        for (UIElement child : node.getChildren()) {
            setSubtreeActive(child, active);
        }
    }

    private static UIElement findById(UIElement node, String id) {
        if (node == null || id == null) return null;
        if (id.equals(node.getId())) return node;
        for (UIElement child : node.getChildren()) {
            UIElement hit = findById(child, id);
            if (hit != null) return hit;
        }
        return null;
    }

    public static boolean isPlantingHatchRoot(UIElement root) {
        return root != null && ID_PLANTING_ROOT.equals(root.getId());
    }

    /**
     * Toggles drawer visibility and active state. For {@code planting_hatch_ui} ONLY, hides and
     * disables the occluded right-column container ({@code planting_right_col}, including status
     * card and player inventory slots) while the drawer is open, and restores it cleanly on close.
     */
    public static void applyPlantingDrawerVisibility(
        UIElement root,
        UIElement panel,
        UIElement tabBtn,
        boolean open
    ) {
        if (panel != null) {
            setVisible(panel, open);
            setSubtreeActive(panel, open);
        }
        if (tabBtn != null) {
            setVisible(tabBtn, !open);
            setSubtreeActive(tabBtn, !open);
        }
        if (isPlantingHatchRoot(root)) {
            UIElement rightCol = findById(root, ID_PLANTING_RIGHT_COL);
            if (rightCol != null) {
                setVisible(rightCol, !open);
                setSubtreeActive(rightCol, !open);
            }
        }
    }

    // ── 1. Startup UITemplate DOM Installers (identical tree on client & server) ──

    public static void installHatchSideTab(UIElement root) {
        boolean planting = isPlantingHatchRoot(root);

        // GTL-style machine tab (for planting_hatch_ui, placed in-bounds at top-right; all other hatches keep left -21)
        UIElement tabBtn = new UIElement();
        tabBtn.setId(ID_TAB_BTN);
        lss(tabBtn, "position", "absolute");
        lss(tabBtn, "left", String.valueOf(planting ? PLANTING_TAB_LEFT : DEFAULT_TAB_LEFT));
        lss(tabBtn, "top", String.valueOf(planting ? PLANTING_TAB_TOP : DEFAULT_TAB_TOP));
        lss(tabBtn, "width", "22");
        lss(tabBtn, "height", "22");
        lss(tabBtn, "align-items", "center");
        lss(tabBtn, "justify-content", "center");
        tabBtn.getStyle().backgroundTexture(TEX_TAB_BTN);
        tabBtn.addChild(makeCenteredLabel(null, "§6⚙", 22, 22));
        root.addChild(tabBtn);

        // Compact GTL metallic foldable Side Configuration drawer (78x106).
        // For planting_hatch_ui, anchored strictly inside right column [233..311] x [36..142] so narrow screens never clip.
        UIElement panel = new UIElement();
        panel.setId(ID_PANEL);
        lss(panel, "position", "absolute");
        lss(panel, "left", String.valueOf(planting ? PLANTING_PANEL_LEFT : DEFAULT_PANEL_LEFT));
        lss(panel, "top", String.valueOf(planting ? PLANTING_PANEL_TOP : DEFAULT_PANEL_TOP));
        lss(panel, "width", String.valueOf(PANEL_WIDTH));
        lss(panel, "padding", "5");
        lss(panel, "gap", "3");
        lss(panel, "flex-direction", "column");
        panel.getStyle().backgroundTexture(TEX_GTL_CHASSIS);
        setVisible(panel, false);
        panel.setActive(false);

        // Header row: dark charcoal industrial title + 12x12 beveled close button (68x12)
        UIElement header = new UIElement();
        lss(header, "width", String.valueOf(PANEL_INNER_WIDTH));
        lss(header, "height", "12");
        lss(header, "flex-direction", "row");
        lss(header, "align-items", "center");
        lss(header, "justify-content", "space-between");

        Label title = new Label();
        title.setId(ID_PANEL_TITLE);
        lss(title, "width", "54");
        lss(title, "height", "12");
        lss(title, "padding-bottom", "1");
        title.textStyle(s -> s
            .textColor(0xFF202226)
            .textShadow(false)
            .textAlignHorizontal(Horizontal.LEFT)
            .textAlignVertical(Vertical.CENTER));
        title.setText(Component.literal("⚙ 配置"));
        header.addChild(title);

        UIElement closeBtn = new UIElement();
        closeBtn.setId(ID_CLOSE_BTN);
        lss(closeBtn, "width", "12");
        lss(closeBtn, "height", "12");
        lss(closeBtn, "align-items", "center");
        lss(closeBtn, "justify-content", "center");
        closeBtn.getStyle().backgroundTexture(TEX_BTN_CLOSE);
        Label closeLbl = makeCenteredLabel(null, "§c×", 12, 12);
        closeLbl.textStyle(s -> s.textShadow(false));
        closeBtn.addChild(closeLbl);
        header.addChild(closeBtn);
        panel.addChild(header);

        // 3x3 orientation matrix inside GTL inverse metallic bezel + dark CRT glass screen (68x66)
        UIElement matrixBox = new UIElement();
        matrixBox.setId(ID_MATRIX_BOX);
        lss(matrixBox, "width", String.valueOf(PANEL_INNER_WIDTH));
        lss(matrixBox, "height", "66");
        lss(matrixBox, "padding", "3");
        lss(matrixBox, "align-items", "center");
        lss(matrixBox, "justify-content", "center");
        matrixBox.getStyle().backgroundTexture(TEX_GTL_BEZEL);

        UIElement matrixScreen = new UIElement();
        matrixScreen.setId(ID_MATRIX_SCREEN);
        lss(matrixScreen, "width", "62");
        lss(matrixScreen, "height", "60");
        lss(matrixScreen, "padding", "1");
        lss(matrixScreen, "gap", "2");
        lss(matrixScreen, "flex-direction", "column");
        lss(matrixScreen, "align-items", "center");
        lss(matrixScreen, "justify-content", "center");
        matrixScreen.getStyle().backgroundTexture(TEX_GTL_DISPLAY);

        // Row 0: [spacer] [UP] [RESET]
        UIElement row0 = makeMatrixRow();
        row0.addChild(makeSpacerCell());
        row0.addChild(makeSideCell(RelativeSide.UP));
        row0.addChild(makeUtilCell(ID_BTN_RESET, "§e重"));
        matrixScreen.addChild(row0);

        // Row 1: [LEFT] [FRONT] [RIGHT]
        UIElement row1 = makeMatrixRow();
        row1.addChild(makeSideCell(RelativeSide.LEFT));
        row1.addChild(makeSideCell(RelativeSide.FRONT));
        row1.addChild(makeSideCell(RelativeSide.RIGHT));
        matrixScreen.addChild(row1);

        // Row 2: [BACK] [DOWN] [CLEAR]
        UIElement row2 = makeMatrixRow();
        row2.addChild(makeSideCell(RelativeSide.BACK));
        row2.addChild(makeSideCell(RelativeSide.DOWN));
        row2.addChild(makeUtilCell(ID_BTN_ALL, "§b清"));
        matrixScreen.addChild(row2);

        matrixBox.addChild(matrixScreen);
        panel.addChild(matrixBox);

        // Bottom Auto-Eject / Auto-Pull industrial toggle buttons (32 + 4 + 32 = 68, height 12)
        UIElement toggleRow = new UIElement();
        lss(toggleRow, "width", String.valueOf(PANEL_INNER_WIDTH));
        lss(toggleRow, "height", "12");
        lss(toggleRow, "gap", "4");
        lss(toggleRow, "flex-direction", "row");
        lss(toggleRow, "align-items", "center");

        toggleRow.addChild(makeToggleBtn(ID_BTN_EJECT, ID_LBL_EJECT, "§7弹出"));
        toggleRow.addChild(makeToggleBtn(ID_BTN_PULL, ID_LBL_PULL, "§7吸入"));
        panel.addChild(toggleRow);

        root.addChild(panel);
    }

    public static void installGreenhouseEjectButton(UIElement titleRow) {
        UIElement btn = new UIElement();
        btn.setId(ID_GH_EJECT_BTN);
        lss(btn, "width", "58");
        lss(btn, "height", "13");
        lss(btn, "flex-shrink", "0");
        lss(btn, "align-items", "center");
        lss(btn, "justify-content", "center");
        btn.getStyle().backgroundTexture(TEX_GH_OFF);
        btn.addChild(makeCenteredLabel(ID_GH_EJECT_LBL, "§7自动弹出: 关", 58, 13));
        titleRow.addChild(btn);
    }

    private static UIElement makeMatrixRow() {
        UIElement row = new UIElement();
        lss(row, "flex-direction", "row");
        lss(row, "gap", "2");
        lss(row, "align-items", "center");
        return row;
    }

    private static UIElement makeSpacerCell() {
        UIElement sp = new UIElement();
        lss(sp, "width", "18");
        lss(sp, "height", "18");
        return sp;
    }

    private static UIElement makeSideCell(RelativeSide rel) {
        UIElement cell = new UIElement();
        cell.setId(sideBtnId(rel));
        lss(cell, "width", "18");
        lss(cell, "height", "18");
        lss(cell, "align-items", "center");
        lss(cell, "justify-content", "center");
        cell.getStyle().backgroundTexture(TEX_SIDE_NONE);

        UIElement icon = new UIElement();
        icon.setId(sideIconId(rel));
        lss(icon, "width", "16");
        lss(icon, "height", "16");
        setVisible(icon, false);
        cell.addChild(icon);

        cell.addChild(makeCenteredLabel(sideLabelId(rel), "§f" + rel.shortZh, 18, 18));
        return cell;
    }

    private static UIElement makeUtilCell(String id, String text) {
        UIElement cell = new UIElement();
        cell.setId(id);
        lss(cell, "width", "18");
        lss(cell, "height", "18");
        lss(cell, "align-items", "center");
        lss(cell, "justify-content", "center");
        cell.getStyle().backgroundTexture(TEX_SIDE_UTIL);
        cell.addChild(makeCenteredLabel(null, text, 18, 18));
        return cell;
    }

    private static UIElement makeToggleBtn(String btnId, String lblId, String defaultText) {
        UIElement btn = new UIElement();
        btn.setId(btnId);
        lss(btn, "width", "32");
        lss(btn, "height", "12");
        lss(btn, "align-items", "center");
        lss(btn, "justify-content", "center");
        btn.getStyle().backgroundTexture(TEX_TOGGLE_OFF);
        btn.addChild(makeCenteredLabel(lblId, defaultText, 32, 12));
        return btn;
    }

    private static IGuiTexture sideTexture(IO io) {
        var hook = clientSideTileSkin;
        if (hook != null) return hook.apply(io);
        if (io == IO.IN) return TEX_SIDE_IN;
        if (io == IO.OUT) return TEX_SIDE_OUT;
        if (io == IO.BOTH) return TEX_SIDE_BOTH;
        return TEX_SIDE_NONE;
    }

    private static IGuiTexture toggleTexture(boolean isPull, boolean on) {
        var hook = clientToggleSkin;
        if (hook != null) return hook.apply(isPull, on);
        if (!on) return TEX_TOGGLE_OFF;
        return isPull ? TEX_TOGGLE_PULL_ON : TEX_TOGGLE_EJECT_ON;
    }

    private static IGuiTexture ghToggleTexture(boolean on) {
        var hook = clientGhToggleSkin;
        if (hook != null) return hook.apply(on);
        return on ? TEX_GH_ON : TEX_GH_OFF;
    }

    // ── 2. Dual-side MachineUIEvent Binding (runs identically on client & server) ──

    public static void onMachineUI(MachineUIEvent event) {
        MBDMachine machine = event.machine;
        UI ui = event.ui;
        if (machine == null || ui == null) return;
        try {
            if (HatchSideConfigManager.isManagedHatch(machine)) {
                bindHatchSideUI(machine, ui, event.player);
            }
        } catch (Throwable t) {
            CurvyMagicMod.LOGGER.error("Failed to bind CMNH side-config UI for {}", machine.getDefinition().id(), t);
        }
    }

    /** Public convenience bridge for scripts if invoked directly. */
    public static void attachToHatchUI(MBDMachine machine, UI ui) {
        if (machine == null || ui == null || !HatchSideConfigManager.isManagedHatch(machine)) return;
        bindHatchSideUI(machine, ui, null);
    }

    private static void bindHatchSideUI(MBDMachine machine, UI ui, Player player) {
        HatchSpec spec = HatchSideConfigManager.getSpec(machine);
        if (spec == null) return;

        UIElement tabBtn = ui.selectId(ID_TAB_BTN).findFirst().orElse(null);
        UIElement panel = ui.selectId(ID_PANEL).findFirst().orElse(null);
        if (tabBtn == null || panel == null) return;

        AtomicReference<SideConfigSnapshot> syncedCfg = new AtomicReference<>(HatchSideConfigManager.readConfig(machine));
        AtomicBoolean panelOpen = new AtomicBoolean(false);

        // Instant S2C config sync over the open menu channel
        var cfgBinding = DataBindingBuilder.tagS2C(() -> HatchSideConfigManager.readConfigTag(machine))
            .remoteSetter(tag -> {
                if (tag instanceof CompoundTag ct) {
                    syncedCfg.set(HatchSideConfigManager.readConfigFromTag(ct, spec));
                }
            })
            .build();
        panel.addSyncValue(cfgBinding.getSyncValue());

        // 6 directional buttons
        EnumMap<RelativeSide, UIElement> sideButtons = new EnumMap<>(RelativeSide.class);
        EnumMap<RelativeSide, UIElement> sideIcons = new EnumMap<>(RelativeSide.class);
        EnumMap<RelativeSide, Label> sideLabels = new EnumMap<>(RelativeSide.class);
        EnumMap<RelativeSide, IO> lastRenderedIO = new EnumMap<>(RelativeSide.class);
        EnumMap<RelativeSide, BlockState> lastNeighborState = new EnumMap<>(RelativeSide.class);

        for (RelativeSide rel : RelativeSide.values()) {
            UIElement btn = ui.selectId(sideBtnId(rel)).findFirst().orElse(null);
            if (btn == null) continue;
            sideButtons.put(rel, btn);
            ui.selectId(sideIconId(rel)).findFirst().ifPresent(ic -> sideIcons.put(rel, ic));
            ui.selectId(sideLabelId(rel), Label.class).findFirst().ifPresent(lb -> sideLabels.put(rel, lb));

            // Server RPC click: left = move single port to this face or cycle its IO, right/shift+left = NONE
            btn.addServerEventListener(UIEvents.MOUSE_DOWN, e -> {
                if (e.button == 1 || (e.button == 0 && e.isShiftDown())) {
                    HatchSideConfigManager.setSide(machine, rel, IO.NONE);
                } else if (e.button == 0) {
                    HatchSideConfigManager.selectOrCycleSide(machine, rel);
                }
            });

            // Dynamic tooltip with compass direction, IO mode, and adjacent block name
            btn.addEventListener(UIEvents.HOVER_TOOLTIPS, e -> {
                SideConfigSnapshot cfg = syncedCfg.get();
                IO io = cfg.side(rel);
                Direction front = HatchSideConfigManager.resolveFront(machine);
                Direction worldDir = HatchSideConfigManager.toWorldDirection(front, rel);
                Component neighborName = resolveNeighborName(machine, worldDir);

                List<Component> lines = new ArrayList<>(4);
                lines.add(Component.literal(rel.fullZh + " · " + HatchSideConfigManager.directionZh(worldDir)).withStyle(ChatFormatting.WHITE));
                lines.add(Component.literal("■ " + HatchSideConfigManager.ioNameZh(io))
                    .withStyle(HatchSideConfigManager.ioChatColor(io)));
                lines.add(Component.literal("邻接方块：").withStyle(ChatFormatting.GRAY).append(neighborName));
                lines.add(Component.literal(io == IO.NONE
                    ? "左键：设为唯一接口面"
                    : "左键：切换模式 ｜ 右键：禁用").withStyle(ChatFormatting.DARK_GRAY));
                e.hoverTooltips = new HoverTooltips(lines, null, null, null);
            });
        }

        // Reset button
        ui.selectId(ID_BTN_RESET).findFirst().ifPresent(resetBtn -> {
            resetBtn.addServerEventListener(UIEvents.MOUSE_DOWN, e -> {
                if (e.button == 0) {
                    HatchSideConfigManager.resetDefault(machine);
                }
            });
            resetBtn.addEventListener(UIEvents.HOVER_TOOLTIPS, e -> {
                e.hoverTooltips = new HoverTooltips(List.of(
                    Component.literal("§e恢复默认"),
                    Component.literal("§7仅正面设为 " + HatchSideConfigManager.ioNameZh(spec.defaultIO()) + "，其余五面禁用")
                ), null, null, null);
            });
        });

        // Clear all sides button
        ui.selectId(ID_BTN_ALL).findFirst().ifPresent(allBtn -> {
            allBtn.addServerEventListener(UIEvents.MOUSE_DOWN, e -> {
                if (e.button == 0 || e.button == 1) {
                    HatchSideConfigManager.clearAllSides(machine);
                }
            });
            allBtn.addEventListener(UIEvents.HOVER_TOOLTIPS, e -> {
                e.hoverTooltips = new HoverTooltips(List.of(
                    Component.literal("§b清空全部面"),
                    Component.literal("§7将全部六面设为禁用")
                ), null, null, null);
            });
        });

        // Auto-Eject toggle button
        UIElement ejectBtn = ui.selectId(ID_BTN_EJECT).findFirst().orElse(null);
        Label ejectLbl = ui.selectId(ID_LBL_EJECT, Label.class).findFirst().orElse(null);
        if (ejectBtn != null) {
            ejectBtn.addServerEventListener(UIEvents.MOUSE_DOWN, e -> {
                if (e.button == 0) {
                    HatchSideConfigManager.toggleEject(machine);
                }
            });
            ejectBtn.addEventListener(UIEvents.HOVER_TOOLTIPS, e -> {
                boolean on = syncedCfg.get().eject();
                e.hoverTooltips = new HoverTooltips(List.of(
                    Component.literal(on ? "§b自动弹出：已开启" : "§7自动弹出：已关闭"),
                    Component.literal("§7开启后自动向所有「输出/双向」面邻接容器与管道推送")
                ), null, null, null);
            });
        }

        // Auto-Pull toggle button
        UIElement pullBtn = ui.selectId(ID_BTN_PULL).findFirst().orElse(null);
        Label pullLbl = ui.selectId(ID_LBL_PULL, Label.class).findFirst().orElse(null);
        if (pullBtn != null) {
            pullBtn.addServerEventListener(UIEvents.MOUSE_DOWN, e -> {
                if (e.button == 0) {
                    HatchSideConfigManager.togglePull(machine);
                }
            });
            pullBtn.addEventListener(UIEvents.HOVER_TOOLTIPS, e -> {
                boolean on = syncedCfg.get().pull();
                e.hoverTooltips = new HoverTooltips(List.of(
                    Component.literal(on ? "§c自动吸入：已开启" : "§7自动吸入：已关闭"),
                    Component.literal("§7开启后自动从所有「输入/双向」面邻接容器抽取")
                ), null, null, null);
            });
        }

        // Visual refresh helper (updates beveled IO textures, real neighbor icons, and backlit toggles)
        AtomicReference<Boolean> lastEjectVis = new AtomicReference<>(null);
        AtomicReference<Boolean> lastPullVis = new AtomicReference<>(null);
        Runnable refreshVisuals = () -> {
            SideConfigSnapshot cfg = syncedCfg.get();
            Direction front = HatchSideConfigManager.resolveFront(machine);
            Level level = machine.getLevel();
            BlockPos pos = machine.getPos();

            for (RelativeSide rel : RelativeSide.values()) {
                UIElement btn = sideButtons.get(rel);
                if (btn == null) continue;
                IO io = cfg.side(rel);
                if (lastRenderedIO.get(rel) != io) {
                    lastRenderedIO.put(rel, io);
                    btn.getStyle().backgroundTexture(sideTexture(io));
                }

                if (level != null) {
                    Direction worldDir = HatchSideConfigManager.toWorldDirection(front, rel);
                    BlockState ns = level.getBlockState(pos.relative(worldDir));
                    if (lastNeighborState.get(rel) != ns) {
                        lastNeighborState.put(rel, ns);
                        UIElement iconEl = sideIcons.get(rel);
                        Label lblEl = sideLabels.get(rel);
                        ItemStack stack = (!ns.isAir() && ns.getBlock().asItem() != Items.AIR)
                            ? new ItemStack(ns.getBlock().asItem())
                            : ItemStack.EMPTY;
                        if (!stack.isEmpty() && iconEl != null) {
                            iconEl.getStyle().backgroundTexture(new ItemStackTexture(stack));
                            setVisible(iconEl, true);
                            if (lblEl != null) setVisible(lblEl, false);
                        } else {
                            if (iconEl != null) {
                                iconEl.getStyle().backgroundTexture(IGuiTexture.EMPTY);
                                setVisible(iconEl, false);
                            }
                            if (lblEl != null) setVisible(lblEl, true);
                        }
                    }
                }
            }

            if (lastEjectVis.get() == null || lastEjectVis.get() != cfg.eject()) {
                lastEjectVis.set(cfg.eject());
                if (ejectBtn != null) ejectBtn.getStyle().backgroundTexture(toggleTexture(false, cfg.eject()));
                if (ejectLbl != null) ejectLbl.setText(Component.literal(cfg.eject() ? "§a弹出" : "§7弹出"));
            }
            if (lastPullVis.get() == null || lastPullVis.get() != cfg.pull()) {
                lastPullVis.set(cfg.pull());
                if (pullBtn != null) pullBtn.getStyle().backgroundTexture(toggleTexture(true, cfg.pull()));
                if (pullLbl != null) pullLbl.setText(Component.literal(cfg.pull() ? "§b吸入" : "§7吸入"));
            }
        };

        // Local toggle: open/close foldable panel with instant visual refresh
        UIElement plantingRoot = ui.selectId(ID_PLANTING_ROOT).findFirst().orElse(null);
        applyPlantingDrawerVisibility(plantingRoot, panel, tabBtn, false);

        tabBtn.addEventListener(UIEvents.MOUSE_DOWN, e -> {
            if (e.button == 0) {
                boolean next = !panelOpen.get();
                panelOpen.set(next);
                if (next) refreshVisuals.run();
                applyPlantingDrawerVisibility(plantingRoot, panel, tabBtn, next);
            }
        });
        tabBtn.addEventListener(UIEvents.HOVER_TOOLTIPS, e -> {
            e.hoverTooltips = new HoverTooltips(List.of(
                Component.literal("§6⚙ 侧面配置与自动弹出"),
                Component.literal("§7点击展开/收起六面方向性 IO 面板")
            ), null, null, null);
        });

        ui.selectId(ID_CLOSE_BTN).findFirst().ifPresent(closeBtn -> {
            closeBtn.addEventListener(UIEvents.MOUSE_DOWN, e -> {
                if (e.button == 0) {
                    panelOpen.set(false);
                    applyPlantingDrawerVisibility(plantingRoot, panel, tabBtn, false);
                }
            });
            closeBtn.addEventListener(UIEvents.HOVER_TOOLTIPS, e -> {
                e.hoverTooltips = new HoverTooltips(List.of(
                    Component.literal("§7收起侧面配置面板")
                ), null, null, null);
            });
        });

        panel.addEventListener(UIEvents.TICK, e -> refreshVisuals.run());
        refreshVisuals.run();
    }

    private static void bindGreenhouseEjectUI(MBDMachine machine, UI ui, Player player) {
        UIElement btn = ui.selectId(ID_GH_EJECT_BTN).findFirst().orElse(null);
        Label lbl = ui.selectId(ID_GH_EJECT_LBL, Label.class).findFirst().orElse(null);
        if (btn == null || lbl == null) return;

        AtomicBoolean ejectState = new AtomicBoolean(HatchSideConfigManager.isGreenhouseAnyEjectOn(machine));
        AtomicReference<Boolean> lastVis = new AtomicReference<>(null);

        var sync = DataBindingBuilder.intValS2C(() -> HatchSideConfigManager.isGreenhouseAnyEjectOn(machine) ? 1 : 0)
            .remoteSetter(v -> ejectState.set(v != null && v != 0))
            .build();
        btn.addSyncValue(sync.getSyncValue());

        btn.addServerEventListener(UIEvents.MOUSE_DOWN, e -> {
            if (e.button == 0) {
                HatchSideConfigManager.toggleGreenhouseAutoEject(machine);
            }
        });

        btn.addEventListener(UIEvents.TICK, e -> {
            boolean on = ejectState.get();
            if (lastVis.get() == null || lastVis.get() != on) {
                lastVis.set(on);
                btn.getStyle().backgroundTexture(ghToggleTexture(on));
                lbl.setText(Component.literal(on ? "§a自动弹出: 开" : "§7自动弹出: 关"));
            }
        });

        btn.addEventListener(UIEvents.HOVER_TOOLTIPS, e -> {
            boolean on = ejectState.get();
            e.hoverTooltips = new HoverTooltips(List.of(
                Component.literal(on ? "§a温室自动弹出：已开启" : "§7温室自动弹出：已关闭"),
                Component.literal("§7一键切换全部已成型「物品输出仓」的自动弹出开关"),
                Component.literal("§8提示：也可右键任意仓口点击左侧 ⚙ 单独配置六面方向与自动吸入")
            ), null, null, null);
        });
    }

    private static Component resolveNeighborName(MBDMachine machine, Direction worldDir) {
        Level level = machine.getLevel();
        if (level == null) return Component.literal("未知").withStyle(ChatFormatting.DARK_GRAY);
        BlockPos np = machine.getPos().relative(worldDir);
        BlockState ns = level.getBlockState(np);
        if (ns.isAir()) {
            return Component.literal("空气").withStyle(ChatFormatting.DARK_GRAY);
        }
        return ns.getBlock().getName().copy().withStyle(ChatFormatting.WHITE);
    }
}
