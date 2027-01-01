package com.cmnh.curvymagic.client;

import com.cmnh.curvymagic.CurvyMagicMod;
import com.cmnh.curvymagic.bridge.FluidHatchBarHandler;
import com.cmnh.curvymagic.nailong.NailongControllerManager;
import com.cmnh.curvymagic.sideconfig.HatchSideConfigManager;
import com.cmnh.curvymagic.sideconfig.Mbd2SideConfigUI;
import com.lowdragmc.lowdraglib2.gui.texture.ColorRectTexture;
import com.lowdragmc.lowdraglib2.gui.texture.IGuiTexture;
import com.lowdragmc.lowdraglib2.gui.texture.ItemStackTexture;
import com.lowdragmc.lowdraglib2.gui.texture.SDFRectTexture;
import com.lowdragmc.lowdraglib2.gui.texture.SpriteTexture;
import com.lowdragmc.lowdraglib2.gui.texture.TransformTexture;
import com.lowdragmc.lowdraglib2.gui.ui.UI;
import com.lowdragmc.lowdraglib2.gui.ui.UIElement;
import com.lowdragmc.lowdraglib2.gui.ui.data.Horizontal;
import com.lowdragmc.lowdraglib2.gui.ui.data.TextWrap;
import com.lowdragmc.lowdraglib2.gui.ui.data.Vertical;
import com.lowdragmc.lowdraglib2.gui.ui.elements.FluidSlot;
import com.lowdragmc.lowdraglib2.gui.ui.elements.ItemSlot;
import com.lowdragmc.lowdraglib2.gui.ui.elements.Label;
import com.lowdragmc.lowdraglib2.gui.ui.elements.ProgressBar;
import com.lowdragmc.lowdraglib2.gui.ui.event.UIEvents;
import com.lowdragmc.lowdraglib2.gui.ui.rendering.GUIContext;
import com.lowdragmc.lowdraglib2.gui.ui.style.StyleOrigin;
import com.lowdragmc.mbd2.api.capability.recipe.IO;
import com.lowdragmc.mbd2.common.machine.MBDMachine;
import com.lowdragmc.mbd2.common.machine.definition.config.event.MachineUIEvent;
import net.minecraft.Util;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.api.distmarker.OnlyIn;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.neoforge.common.NeoForge;
import org.joml.Vector4f;

/**
 * Client-only GTL / GTCEu Modern metallic chassis + recessed dark glass CRT
 * display theme for CMNH {@code cmnh:*} MBD2 machines, hatches, and JEI pages.
 *
 * <p>Strictly isolated under {@code @OnlyIn(Dist.CLIENT)}: swaps only visual
 * textures, borders, hover overlays, title icons, and typography — never
 * mutates container slot coordinates so server/client layouts stay 100%
 * identical.</p>
 */
@OnlyIn(Dist.CLIENT)
public final class CmnhModernUITheme {
    // ── GTL / GTCEu Modern Native Metallic Chassis & Dark Glass Display Sprites ──
    private static final IGuiTexture GTL_CHASSIS_BG =
        SpriteTexture.of("ldlib2:textures/gui/background.png").setBorder(4);
    private static final IGuiTexture GTL_BEZEL_BG =
        SpriteTexture.of("ldlib2:textures/gui/background_inverse.png").setBorder(4);
    private static final IGuiTexture GTL_TITLE_BAR_BG =
        SpriteTexture.of("curvy_magic:textures/gui/gtl_title_bar.png").setBorder(4);
    private static final IGuiTexture GTL_DISPLAY_BG =
        SpriteTexture.of("curvy_magic:textures/gui/gtl_display.png").setBorder(0);

    // ── Slots: Classic Silver Chassis Inventory Slots vs. Dark CRT Display Slots ──
    private static final IGuiTexture GTL_SLOT_LIGHT =
        SpriteTexture.of("ldlib2:textures/gui/slot.png").setBorder(1);
    private static final IGuiTexture GTL_SLOT_DARK =
        SpriteTexture.of("curvy_magic:textures/gui/gtl_slot_dark.png").setBorder(1);
    private static final IGuiTexture GTL_SLOT_GOLD_RING =
        sdf(0x00000000, 0xCCDBA33E, 1.0f, 0.5f);
    private static final IGuiTexture SLOT_HOVER_LIGHT = new ColorRectTexture(0x50FFFFFF);
    private static final IGuiTexture SLOT_HOVER_DARK = sdf(0x287CE0FF, 0x887CE0FF, 1.0f, 0.5f);

    // ── Recessed CRT Gauge Frame + Peristaltic Scrolling Resource Bars ──
    private static final IGuiTexture GTL_BAR_TRACK_BG =
        sdf(0xCC0A0E12, 0xFF2B3842, 1.0f, 1.0f);
    private static final IGuiTexture SCROLL_SOURCE = new ScrollingBarTexture(
        repeatingBar("cmnh:textures/gui/source_bar_xp.png"), 11500L, 8500L, 0x2AF3E8FF
    );
    private static final IGuiTexture SCROLL_MANA = new ScrollingBarTexture(
        repeatingBar("cmnh:textures/gui/mana_bar_xp.png"), 9800L, 7500L, 0x3AE0F8FF
    );
    private static final IGuiTexture SCROLL_ENERGY = new ScrollingBarTexture(
        repeatingBar("cmnh:textures/gui/energy_bar_xp.png"), 7800L, 6200L, 0x3EDCFFE4
    );
    private static final IGuiTexture SCROLL_WATER = new ScrollingBarTexture(
        repeatingBar("cmnh:textures/gui/water_bar_xp.png"), 13200L, 9600L, 0x34DBEAFE
    );

    // ── GTL Left Protruding Machine Tab & Industrial Micro-Beveled Controls ──
    private static final IGuiTexture TAB_LEFT_NORMAL =
        SpriteTexture.of("ldlib2:textures/gui/tabs_left.png").setSprite(0, 28, 32, 28).setBorder(0);
    private static final IGuiTexture TAB_LEFT_HOVER =
        SpriteTexture.of("ldlib2:textures/gui/tabs_left.png").setSprite(32, 28, 32, 28).setBorder(0);

    private static final IGuiTexture CLOSE_NORMAL = sdf(0xFF9EA2AA, 0xFF474B54, 1.0f, 1.0f);
    private static final IGuiTexture CLOSE_HOVER = sdf(0xFFD64545, 0xFF6B1E1E, 1.0f, 1.0f);
    private static final IGuiTexture UTIL_NORMAL = sdf(0xFF1A222A, 0xFF425260, 1.0f, 1.0f);
    private static final IGuiTexture UTIL_HOVER = sdf(0xFF25323E, 0xFF7B95AB, 1.0f, 1.0f);

    // ── Industrial 6-Side Matrix Tiles (crisp 1.0f micro-bevel on dark CRT screen) ──
    private static final IGuiTexture SIDE_NONE = sdf(0xFF151C22, 0xFF33424E, 1.0f, 1.0f);
    private static final IGuiTexture SIDE_IN = sdf(0x44E05252, 0xFFE05252, 1.0f, 1.0f);
    private static final IGuiTexture SIDE_OUT = sdf(0x443B82F6, 0xFF3B82F6, 1.0f, 1.0f);
    private static final IGuiTexture SIDE_BOTH = sdf(0x44A855F7, 0xFFA855F7, 1.0f, 1.0f);

    // ── Industrial Micro-Bevel Toggle Switches (radius = 1.5f) ──
    private static final IGuiTexture TOGGLE_OFF = sdf(0xFF242A32, 0xFF4C5664, 1.0f, 1.5f);
    private static final IGuiTexture TOGGLE_EJECT_ON = sdf(0xFF16352A, 0xFF34D399, 1.0f, 1.5f);
    private static final IGuiTexture TOGGLE_PULL_ON = sdf(0xFF153142, 0xFF38BDF8, 1.0f, 1.5f);
    private static final IGuiTexture GH_EJECT_OFF = sdf(0xFF1C242B, 0xFF3B4A54, 1.0f, 1.5f);
    private static final IGuiTexture GH_EJECT_ON = sdf(0xFF16352A, 0xFF34D399, 1.0f, 1.5f);
    private static final IGuiTexture CATALOG_BTN_NORMAL = sdf(0xFF18362B, 0xFF45C98B, 1.0f, 1.5f);
    private static final IGuiTexture CATALOG_BTN_HOVER = sdf(0xFF214A3B, 0xFF7BF5B8, 1.0f, 1.5f);
    private static final IGuiTexture FLUID_BAR_ZONE_HOVER = sdf(0x2238BDF8, 0x777CE0FF, 1.0f, 1.5f);

    private static final int TITLE_CHARCOAL = 0xFF202226;

    private static boolean registered = false;

    private CmnhModernUITheme() {}

    public static void init() {
        if (registered) return;
        registered = true;

        Mbd2SideConfigUI.installClientSkin(
            CmnhModernUITheme::sideTileTexture,
            (isPull, on) -> on ? (isPull ? TOGGLE_PULL_ON : TOGGLE_EJECT_ON) : TOGGLE_OFF,
            on -> on ? GH_EJECT_ON : GH_EJECT_OFF
        );

        NeoForge.EVENT_BUS.addListener(EventPriority.LOW, CmnhModernUITheme::onMachineUI);
        CurvyMagicMod.LOGGER.info("Initialized GTL/GTCEu Modern Metallic Chassis & CRT Display UI Theme.");
    }

    private static SDFRectTexture sdf(int fillArgb, int borderArgb, float strokePx, float radius) {
        return new SDFRectTexture()
            .setColor(fillArgb)
            .setBorderColor(borderArgb)
            .setStroke(strokePx)
            .setRadius(new Vector4f(radius, radius, radius, radius));
    }

    private static SpriteTexture repeatingBar(String path) {
        return SpriteTexture.of(path).setBorder(0).setWrapMode(SpriteTexture.WrapMode.REPEAT);
    }

    public static IGuiTexture sideTileTexture(IO io) {
        if (io == IO.IN) return SIDE_IN;
        if (io == IO.OUT) return SIDE_OUT;
        if (io == IO.BOTH) return SIDE_BOTH;
        return SIDE_NONE;
    }

    private static void onMachineUI(MachineUIEvent event) {
        MBDMachine machine = event.machine;
        UI ui = event.ui;
        if (machine == null || ui == null) return;
        if (machine.getLevel() == null || !machine.getLevel().isClientSide()) return;
        ResourceLocation id = machine.getDefinition().id();
        if (id == null || !"cmnh".equals(id.getNamespace())) return;

        try {
            applyToMachineUI(machine, ui);
        } catch (Throwable t) {
            CurvyMagicMod.LOGGER.error("Failed to apply GTL UI theme to {}", id, t);
        }
    }

    private static void applyToMachineUI(MBDMachine machine, UI ui) {
        UIElement root = ui.rootElement;
        if (root == null) return;

        // 1. Style GTL metallic chassis, inverse bezel, dark glass display, slots & dynamic bars
        applyShellAndCards(root, false);
        styleSlotsAndBars(root, false, false, false);

        // 2. Populate protruding title-bar machine/hatch icon & industrial dark charcoal title text
        Item defItem = machine.getDefinition().item();
        if (defItem != null && defItem != Items.AIR) {
            ItemStack iconStack = new ItemStack(defItem);
            ui.selectId("cmnh_title_icon").forEach(icon ->
                icon.getStyle().backgroundTexture(new ItemStackTexture(iconStack))
            );
        }
        ui.selectId("@machine_name", Label.class).forEach(lbl -> {
            lbl.textStyle(s -> s
                .adaptiveWidth(true)
                .textAlignHorizontal(Horizontal.LEFT)
                .textAlignVertical(Vertical.CENTER)
                .textColor(TITLE_CHARCOAL)
                .textShadow(false));
            lbl.recompute();
        });
        ui.selectId(Mbd2SideConfigUI.ID_PANEL_TITLE, Label.class).forEach(lbl ->
            lbl.textStyle(s -> s.textColor(TITLE_CHARCOAL).textShadow(false))
        );

        // 3. Center greenhouse CRT status & hatch hints; vertically align demo line inside 154px display
        ui.selectId("gh_status", Label.class).forEach(lbl ->
            lbl.textStyle(s -> s
                .adaptiveWidth(false)
                .textAlignHorizontal(Horizontal.CENTER)
                .textAlignVertical(Vertical.CENTER))
        );
        ui.selectId("demo_info", Label.class).forEach(lbl ->
            lbl.textStyle(s -> s
                .adaptiveWidth(false)
                .textAlignVertical(Vertical.CENTER))
        );
        ui.selectId("nailong_status", Label.class).forEach(lbl ->
            lbl.textStyle(s -> s
                .adaptiveWidth(false)
                .textWrap(TextWrap.ROLL)
                .textAlignHorizontal(Horizontal.CENTER)
                .textAlignVertical(Vertical.CENTER))
        );
        ui.selectId("nailong_bookwyrm", Label.class).forEach(lbl ->
            lbl.textStyle(s -> s
                .adaptiveWidth(false)
                .textAlignHorizontal(Horizontal.LEFT)
                .textAlignVertical(Vertical.CENTER))
        );
        bindHoverSkin(
            ui.selectId(NailongControllerManager.ID_OPEN_CATALOG_BTN).findFirst().orElse(null),
            CATALOG_BTN_NORMAL,
            CATALOG_BTN_HOVER
        );
        bindHoverSkin(
            ui.selectId(NailongControllerManager.ID_NAIDOU_SUMMARY_BTN).findFirst().orElse(null),
            CATALOG_BTN_NORMAL,
            CATALOG_BTN_HOVER
        );
        bindHoverSkin(
            ui.selectId(FluidHatchBarHandler.ID_CLICK_ZONE).findFirst().orElse(null),
            IGuiTexture.EMPTY,
            FLUID_BAR_ZONE_HOVER
        );
        normalizeHatchHintLabels(root);

        // 4. Bind GTL left-tab & side-config drawer hover states
        bindHoverSkin(ui.selectId(Mbd2SideConfigUI.ID_TAB_BTN).findFirst().orElse(null), TAB_LEFT_NORMAL, TAB_LEFT_HOVER);
        bindHoverSkin(ui.selectId(Mbd2SideConfigUI.ID_CLOSE_BTN).findFirst().orElse(null), CLOSE_NORMAL, CLOSE_HOVER);
        bindHoverSkin(ui.selectId(Mbd2SideConfigUI.ID_BTN_RESET).findFirst().orElse(null), UTIL_NORMAL, UTIL_HOVER);
        bindHoverSkin(ui.selectId(Mbd2SideConfigUI.ID_BTN_ALL).findFirst().orElse(null), UTIL_NORMAL, UTIL_HOVER);

        ui.selectId(Mbd2SideConfigUI.ID_PANEL).findFirst().ifPresent(panel ->
            panel.getStyle().backgroundTexture(GTL_CHASSIS_BG)
        );
        ui.selectId(Mbd2SideConfigUI.ID_MATRIX_BOX).findFirst().ifPresent(box ->
            box.getStyle().backgroundTexture(GTL_BEZEL_BG)
        );
        ui.selectId(Mbd2SideConfigUI.ID_MATRIX_SCREEN).findFirst().ifPresent(screen ->
            screen.getStyle().backgroundTexture(GTL_DISPLAY_BG)
        );

        // 5. Refresh live side tiles & industrial toggle switches immediately
        if (HatchSideConfigManager.isManagedHatch(machine)) {
            var cfg = HatchSideConfigManager.readConfig(machine);
            for (var rel : HatchSideConfigManager.RelativeSide.values()) {
                ui.selectId(Mbd2SideConfigUI.sideBtnId(rel)).findFirst().ifPresent(btn ->
                    btn.getStyle().backgroundTexture(sideTileTexture(cfg.side(rel)))
                );
            }
            ui.selectId(Mbd2SideConfigUI.ID_BTN_EJECT).findFirst().ifPresent(btn ->
                btn.getStyle().backgroundTexture(cfg.eject() ? TOGGLE_EJECT_ON : TOGGLE_OFF)
            );
            ui.selectId(Mbd2SideConfigUI.ID_BTN_PULL).findFirst().ifPresent(btn ->
                btn.getStyle().backgroundTexture(cfg.pull() ? TOGGLE_PULL_ON : TOGGLE_OFF)
            );
        }
    }

    /**
     * Entry point called from {@code kubejs/client_scripts/mbd2_jei_ui.js} to
     * skin all 3 CMNH JEI recipe pages with the unified GTL metallic frame +
     * recessed CRT glass screen theme.
     */
    public static void applyToRecipeUI(String recipeTypeId, UI ui) {
        if (ui == null || ui.rootElement == null) return;
        applyToRecipeUI(recipeTypeId, ui.rootElement);
    }

    public static void applyToRecipeUI(String recipeTypeId, UIElement root) {
        if (root == null) return;
        try {
            boolean hasGoldCenterSlot = recipeTypeId != null
                && (recipeTypeId.contains("infusion_altar")
                    || recipeTypeId.contains("awakening_altar")
                    || recipeTypeId.contains("dimensional_ascension_eye")
                    || recipeTypeId.contains("dimensional_ascension_station"));
            applyShellAndCards(root, true);
            styleSlotsAndBars(root, true, hasGoldCenterSlot, false);
            normalizeJeiRecipeLabels(root);
        } catch (Throwable t) {
            CurvyMagicMod.LOGGER.error("Failed to apply GTL JEI theme to {}", recipeTypeId, t);
        }
    }

    private static void normalizeJeiRecipeLabels(UIElement root) {
        walkTree(root, el -> {
            if (!(el instanceof Label lbl)) return;
            String lid = lbl.getId();
            if (lid == null) return;
            if ("lbl_jei_catalyst".equals(lid)
                || "lbl_jei_in_title".equals(lid)
                || "lbl_jei_fluid_title".equals(lid)
                || "lbl_jei_out_title".equals(lid)
                || "lbl_jei_note".equals(lid)
                || "lbl_jei_time".equals(lid)
                || "lbl_jei_title".equals(lid)
                || "lbl_altar_center".equals(lid)
                || "lbl_altar_ring".equals(lid)) {
                lbl.textStyle(s -> s
                    .adaptiveWidth(false)
                    .textAlignHorizontal(Horizontal.CENTER)
                    .textAlignVertical(Vertical.CENTER));
                lbl.lss("width", "100%", StyleOrigin.INLINE);
                if ("lbl_jei_time".equals(lid)) {
                    lbl.lss("min-width", "32", StyleOrigin.INLINE);
                }
            } else if ("lbl_route_target".equals(lid)
                || "lbl_route_req".equals(lid)
                || lid.startsWith("lbl_route_")) {
                lbl.textStyle(s -> s
                    .adaptiveWidth(false)
                    .textAlignHorizontal(Horizontal.LEFT)
                    .textAlignVertical(Vertical.CENTER));
                lbl.lss("width", "100%", StyleOrigin.INLINE);
            }
        });
    }

    private static void applyShellAndCards(UIElement root, boolean isRecipeUI) {
        walkTree(root, el -> {
            String id = el.getId();
            if (id == null) return;
            if ("cmnh_gtl_bezel".equals(id)) {
                el.getStyle().backgroundTexture(GTL_BEZEL_BG);
                return;
            }
            if ("cmnh_gtl_display".equals(id)) {
                el.getStyle().backgroundTexture(GTL_DISPLAY_BG);
                return;
            }
            if ("cmnh_title_tab".equals(id)) {
                el.getStyle().backgroundTexture(GTL_TITLE_BAR_BG);
                return;
            }
            if (isRecipeUI) {
                if ("recipe_ui".equals(id)) {
                    el.getStyle().backgroundTexture(GTL_CHASSIS_BG);
                } else if ("gh_jei_demo_panel".equals(id)
                    || "altar_jei_demo_panel".equals(id)
                    || "altar_center_frame".equals(id)) {
                    el.getStyle().backgroundTexture(IGuiTexture.EMPTY);
                }
            } else {
                if ("greenhouse_ui".equals(id)
                    || "chubby_nailong_ui".equals(id)
                    || "muscular_nailong_ui".equals(id)
                    || "naidou_ui".equals(id)
                    || "space_machine_ui".equals(id)
                    || id.endsWith("_hatch_ui")
                    || "trait_ui".equals(id)) {
                    el.getStyle().backgroundTexture(GTL_CHASSIS_BG);
                } else if ("cmnh_inv_card".equals(id)
                    || "gh_demo_panel".equals(id)
                    || "fluid_slot_frame".equals(id)
                    || "nailong_slots_row".equals(id)
                    || "naidou_slots_row".equals(id)) {
                    el.getStyle().backgroundTexture(IGuiTexture.EMPTY);
                } else if (id.endsWith("_panel") && !Mbd2SideConfigUI.ID_PANEL.equals(id)) {
                    el.getStyle().backgroundTexture(IGuiTexture.EMPTY);
                }
            }
        });
    }

    private static void styleSlotsAndBars(UIElement node, boolean isRecipeUI, boolean isAltarJei, boolean insideInvCard) {
        if (node == null) return;
        String id = node.getId();
        boolean inInv = insideInvCard || "cmnh_inv_card".equals(id);

        if (node instanceof ItemSlot slot) {
            if (inInv) {
                slot.getStyle().backgroundTexture(GTL_SLOT_LIGHT);
                slot.slotStyle(s -> s.hoverOverlay(SLOT_HOVER_LIGHT));
            } else {
                slot.getStyle().backgroundTexture(GTL_SLOT_DARK);
                if (isAltarJei && "@item_import_0".equals(id)) {
                    slot.getStyle().overlay(GTL_SLOT_GOLD_RING);
                }
                slot.slotStyle(s -> s.hoverOverlay(SLOT_HOVER_DARK));
            }
        } else if (node instanceof FluidSlot fSlot) {
            fSlot.getStyle().backgroundTexture(GTL_SLOT_DARK);
            fSlot.getStyle().overlay(IGuiTexture.EMPTY);
            fSlot.slotStyle(s -> s.hoverOverlay(SLOT_HOVER_DARK));
            if (isRecipeUI) {
                fSlot.lss("width", "18", StyleOrigin.INLINE);
                fSlot.lss("height", "18", StyleOrigin.INLINE);
                fSlot.lss("min-width", "18", StyleOrigin.INLINE);
                fSlot.lss("max-width", "18", StyleOrigin.INLINE);
                fSlot.lss("min-height", "18", StyleOrigin.INLINE);
                fSlot.lss("max-height", "18", StyleOrigin.INLINE);
                fSlot.lss("flex-shrink", "0", StyleOrigin.INLINE);
            }
        } else if (node instanceof ProgressBar bar) {
            // Keep @progress_bar arrow untouched; style resource bars as GTL dark recessed CRT gauges
            if (!"@progress_bar".equals(id)) {
                bar.barContainer(c -> {
                    c.lss("padding", "0", StyleOrigin.INLINE);
                    c.lss("overflow", "hidden", StyleOrigin.INLINE);
                    c.getStyle().backgroundTexture(GTL_BAR_TRACK_BG);
                    c.getStyle().overlay(IGuiTexture.EMPTY);
                });
                bar.bar(b -> {
                    b.lss("padding", "0", StyleOrigin.INLINE);
                    b.getStyle().backgroundTexture(scrollingBarFor(id));
                });
            }
        }

        for (UIElement child : node.getChildren()) {
            styleSlotsAndBars(child, isRecipeUI, isAltarJei, inInv);
        }
    }

    private static IGuiTexture scrollingBarFor(String barId) {
        if (barId != null) {
            if (barId.contains("source")) return SCROLL_SOURCE;
            if (barId.contains("mana")) return SCROLL_MANA;
            if (barId.contains("energy") || barId.contains("air") || barId.contains("pressure")) return SCROLL_ENERGY;
            if (barId.contains("water") || barId.contains("fluid")) return SCROLL_WATER;
        }
        return SCROLL_WATER;
    }

    /**
     * Smoothly scrolls a {@code 64x7} repeating pixel bar texture horizontally
     * with slow peristaltic easing and overlays a feathered bell-curve gradient
     * sheen PNG (zero hard edges), strictly scissored to the active progress
     * fill width.
     */
    @OnlyIn(Dist.CLIENT)
    private static final class ScrollingBarTexture extends TransformTexture {
        private static final ResourceLocation SHEEN_TEX =
            ResourceLocation.fromNamespaceAndPath(CurvyMagicMod.MODID, "textures/gui/bar_sheen_wave.png");
        private static final float TILE_PERIOD = 64.0f;
        private static final float SHEEN_SPAN = 104.0f;
        private static final float SHEEN_MIN_W = 38.0f;
        private static final float SHEEN_BREATH_W = 10.0f;

        private final IGuiTexture delegate;
        private final long scrollPeriodMs;
        private final long sheenPeriodMs;
        private final int sheenTint;
        private final SpriteTexture sheenWave;

        private ScrollingBarTexture(
            IGuiTexture delegate,
            long scrollPeriodMs,
            long sheenPeriodMs,
            int sheenTint
        ) {
            this.delegate = delegate;
            this.scrollPeriodMs = Math.max(200L, scrollPeriodMs);
            this.sheenPeriodMs = Math.max(200L, sheenPeriodMs);
            this.sheenTint = sheenTint;
            this.sheenWave = SpriteTexture.of(SHEEN_TEX).setBorder(0).setColor(sheenTint);
        }

        private static double peristalticPhase(double u) {
            double p = u + (0.15 / Math.PI) * Math.sin(4.0 * Math.PI * u);
            return ((p % 1.0) + 1.0) % 1.0;
        }

        @Override
        public IGuiTexture copy() {
            return new ScrollingBarTexture(
                this.delegate.copy(),
                this.scrollPeriodMs,
                this.sheenPeriodMs,
                this.sheenTint
            );
        }

        @Override
        protected void drawInternal(GUIContext context, float x, float y, float width, float height) {
            if (width <= 0.25f || height <= 0.25f) return;
            long now = Util.getMillis();
            double u = (double) (now % this.scrollPeriodMs) / (double) this.scrollPeriodMs;
            double su = (double) (now % this.sheenPeriodMs) / (double) this.sheenPeriodMs;
            float shift = (float) (peristalticPhase(u) * TILE_PERIOD);
            float sheenOffset = (float) (peristalticPhase(su) * SHEEN_SPAN);
            float pulse = (float) (0.5 + 0.5 * Math.sin(4.0 * Math.PI * su));
            float waveW = SHEEN_MIN_W + SHEEN_BREATH_W * pulse;

            context.enableScissor(x, y, width, height);
            try {
                this.delegate.draw(context, x - TILE_PERIOD + shift, y, width + TILE_PERIOD, height);
                for (float bx = x - SHEEN_SPAN + sheenOffset; bx < x + width; bx += SHEEN_SPAN) {
                    if (bx + waveW > x) {
                        this.sheenWave.draw(context, bx, y, waveW, height);
                    }
                }
            } finally {
                context.disableScissor();
            }
        }

        @Override
        protected void drawInternal(
            GuiGraphics graphics,
            float mouseX,
            float mouseY,
            float x,
            float y,
            float width,
            float height,
            float partialTicks
        ) {
            if (width <= 0.25f || height <= 0.25f) return;
            long now = Util.getMillis();
            double u = (double) (now % this.scrollPeriodMs) / (double) this.scrollPeriodMs;
            double su = (double) (now % this.sheenPeriodMs) / (double) this.sheenPeriodMs;
            float shift = (float) (peristalticPhase(u) * TILE_PERIOD);
            float sheenOffset = (float) (peristalticPhase(su) * SHEEN_SPAN);
            float pulse = (float) (0.5 + 0.5 * Math.sin(4.0 * Math.PI * su));
            float waveW = SHEEN_MIN_W + SHEEN_BREATH_W * pulse;

            graphics.enableScissor(
                (int) Math.floor(x),
                (int) Math.floor(y),
                (int) Math.ceil(x + width),
                (int) Math.ceil(y + height)
            );
            try {
                this.delegate.draw(graphics, mouseX, mouseY, x - TILE_PERIOD + shift, y, width + TILE_PERIOD, height, partialTicks);
                for (float bx = x - SHEEN_SPAN + sheenOffset; bx < x + width; bx += SHEEN_SPAN) {
                    if (bx + waveW > x) {
                        this.sheenWave.draw(graphics, mouseX, mouseY, bx, y, waveW, height, partialTicks);
                    }
                }
            } finally {
                graphics.disableScissor();
            }
        }
    }

    private static void bindHoverSkin(UIElement el, IGuiTexture normal, IGuiTexture hover) {
        if (el == null) return;
        el.getStyle().backgroundTexture(normal);
        el.addEventListener(UIEvents.MOUSE_ENTER, e -> el.getStyle().backgroundTexture(hover));
        el.addEventListener(UIEvents.MOUSE_LEAVE, e -> el.getStyle().backgroundTexture(normal));
    }

    public static final String ID_PLANTING_HINT = "planting_hatch_ui_hint";

    /**
     * Normalizes single-line {@code *_hint} labels to {@code 154x11} centered styling,
     * strictly excluding {@code planting_hatch_ui_hint} so its {@code 164x24} two-line
     * wrapped status card layout is preserved intact.
     */
    public static void normalizeHatchHintLabels(UIElement root) {
        if (root == null) return;
        walkTree(root, el -> {
            if (el instanceof Label hintLbl) {
                String hid = hintLbl.getId();
                if (hid != null && hid.endsWith("_hint") && !ID_PLANTING_HINT.equals(hid)) {
                    hintLbl.lss("width", "154", StyleOrigin.INLINE);
                    hintLbl.lss("height", "11", StyleOrigin.INLINE);
                    hintLbl.textStyle(s -> s
                        .adaptiveWidth(false)
                        .textAlignHorizontal(Horizontal.CENTER)
                        .textAlignVertical(Vertical.CENTER));
                }
            }
        });
    }

    private static void walkTree(UIElement node, java.util.function.Consumer<UIElement> visitor) {
        if (node == null) return;
        visitor.accept(node);
        for (UIElement child : node.getChildren()) {
            walkTree(child, visitor);
        }
    }
}
