package dev.simcreative;

import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.TooltipFlag;
import net.neoforged.neoforge.network.PacketDistributor;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;

/**
 * A vanilla creative-inventory style catalog. Tabs are the real creative-mode tabs that
 * contain items recorded by a granted General Creation Unit; only those recorded items
 * are shown. The server validates every TakeItemPayload against the live permissions.
 */
public class SimCreativeScreen extends AbstractContainerScreen<SimCreativeMenu> {
    private static final int IMAGE_WIDTH = 195;
    private static final int IMAGE_HEIGHT = 136;
    private static final int GRID_X = 9;
    private static final int GRID_Y = 18;
    private static final int COLS = 9;
    private static final int ROWS = 5;
    private static final int CELL = 18;
    private static final int PAGE_SIZE = COLS * ROWS;
    private static final int SCROLLER_X = 175;
    private static final int SCROLLER_Y = 18;
    private static final int SCROLLER_W = 12;
    private static final int SCROLLER_H = 15;
    private static final int SCROLLER_TRAVEL = 112 - SCROLLER_H;
    private static final int TAB_WIDTH = 26;
    private static final int TAB_HEIGHT = 32;
    private static final int TAB_STEP = 27;
    private static final int TOP_TABS = 7;
    private static final int TABS_PER_PAGE = 14;
    private static final int TEXT_COLOR = 0xFF404040;
    private static final int LOCKED_CELL_COLOR = 0xFF7F7F7F;

    private static final ResourceLocation TEXTURE =
            ResourceLocation.withDefaultNamespace("textures/gui/container/creative_inventory/tab_items.png");
    private static final ResourceLocation SCROLLER_SPRITE =
            ResourceLocation.withDefaultNamespace("container/creative_inventory/scroller");
    private static final ResourceLocation[] SELECTED_TOP_TABS = tabSprites("tab_top_selected_");
    private static final ResourceLocation[] UNSELECTED_TOP_TABS = tabSprites("tab_top_unselected_");
    private static final ResourceLocation[] SELECTED_BOTTOM_TABS = tabSprites("tab_bottom_selected_");
    private static final ResourceLocation[] UNSELECTED_BOTTOM_TABS = tabSprites("tab_bottom_unselected_");

    private final Map<String, CatInfo> catById = new HashMap<>();
    private final Map<String, List<CatInfo>> children = new HashMap<>();
    private final Map<String, Tab> tabsById = new HashMap<>();
    private final List<Tab> tabs = new ArrayList<>();
    private final List<CatalogEntry> entries = new ArrayList<>();
    private final Map<String, ItemStack> stackCache = new HashMap<>();

    private ModNetwork.CatalogPayload snapshot;
    private int seenGeneration = Integer.MIN_VALUE;
    private String selectedTabId;
    private int tabPage;
    private float scrollOffs;
    private boolean scrolling;

    private Button prevPageButton;
    private Button nextPageButton;

    private record CatInfo(String id, String parent, Component display, String icon) { }
    private record Tab(CatInfo info, ItemStack icon) { }
    private record CatalogEntry(int index, String id, String category, ItemStack stack, int lockReason, int requiredTier) {
        boolean locked() { return lockReason >= 0; }
    }

    public SimCreativeScreen(SimCreativeMenu menu, Inventory inventory, Component title) {
        super(menu, inventory, title);
        this.imageWidth = IMAGE_WIDTH;
        this.imageHeight = IMAGE_HEIGHT;
    }

    @Override
    protected void init() {
        super.init();
        prevPageButton = addRenderableWidget(Button.builder(Component.literal("<"), b -> changeTabPage(tabPage - 1))
                .bounds(leftPos, topPos - 50, 20, 20).build());
        nextPageButton = addRenderableWidget(Button.builder(Component.literal(">"), b -> changeTabPage(tabPage + 1))
                .bounds(leftPos + IMAGE_WIDTH - 20, topPos - 50, 20, 20).build());
        ensureCatalog();
        updateButtons();
    }

    private void ensureCatalog() {
        ModNetwork.CatalogPayload current = ClientCatalog.snapshot;
        int generation = ClientCatalog.generation;
        if (current == snapshot && generation == seenGeneration) return;
        snapshot = current;
        seenGeneration = generation;
        rebuildModel();
    }

    private void rebuildModel() {
        catById.clear();
        children.clear();
        tabs.clear();
        tabsById.clear();
        entries.clear();
        stackCache.clear();
        if (snapshot == null) {
            selectedTabId = null;
            tabPage = 0;
            scrollOffs = 0;
            updateButtons();
            return;
        }

        List<CatInfo> allCats = new ArrayList<>();
        for (ModNetwork.CatalogPayload.CategoryView view : snapshot.categories()) {
            String parent = view.parent();
            if (parent != null && parent.isBlank()) parent = null;
            String rawDisplay = view.display() == null ? "" : view.display();
            CatInfo info = new CatInfo(view.id(), parent, parseDisplay(rawDisplay, view.id()), view.icon());
            allCats.add(info);
            catById.put(info.id, info);
            children.putIfAbsent(info.id, new ArrayList<>());
        }
        for (CatInfo info : allCats) {
            if (info.parent != null && !info.parent.equals(info.id) && children.containsKey(info.parent)) {
                children.get(info.parent).add(info);
            }
        }
        for (CatInfo info : allCats) {
            if (!snapshot.unlocked().contains(info.id)) continue;
            ItemStack icon = stackForId(info.icon);
            if (icon.isEmpty()) icon = new ItemStack(Items.BOOK);
            Tab tab = new Tab(info, icon);
            tabs.add(tab);
            tabsById.put(info.id, tab);
        }

        if (selectedTabId == null || !tabsById.containsKey(selectedTabId)) {
            selectedTabId = tabs.isEmpty() ? null : tabs.get(0).info().id;
        }
        int selectedIndex = selectedIndex();
        int pages = tabPageCount();
        tabPage = selectedIndex < 0 ? 0 : Mth.clamp(selectedIndex / TABS_PER_PAGE, 0, pages - 1);
        rebuildEntries();
        scrollOffs = 0;
        updateButtons();
    }

    private Component parseDisplay(String raw, String fallbackId) {
        String text = raw == null ? "" : raw;
        try {
            if (!text.isBlank() && this.minecraft != null && this.minecraft.level != null) {
                Component parsed = Component.Serializer.fromJson(text, this.minecraft.level.registryAccess());
                if (parsed != null) return parsed;
            }
        } catch (RuntimeException ignored) {
        }
        return Component.literal(text.isBlank() ? fallbackId : text);
    }

    private int selectedIndex() {
        if (selectedTabId == null) return -1;
        Tab selected = tabsById.get(selectedTabId);
        return selected == null ? -1 : tabs.indexOf(selected);
    }

    private void rebuildEntries() {
        entries.clear();
        if (snapshot == null || selectedTabId == null) return;
        Set<String> allowed = subtreeIds(selectedTabId);
        List<String> ids = snapshot.itemIds();
        List<Integer> indices = snapshot.itemIndices();
        List<String> categories = snapshot.itemCategories();
        Map<String, ModNetwork.CatalogPayload.LockedEntry> locked = new HashMap<>();
        for (ModNetwork.CatalogPayload.LockedEntry le : snapshot.lockedEntries()) {
            locked.put(le.itemId(), le);
        }
        int size = Math.min(ids.size(), Math.min(indices.size(), categories.size()));
        for (int i = 0; i < size; i++) {
            String id = ids.get(i);
            String category = categories.get(i);
            if (!snapshot.unlocked().contains(category)) continue;
            if (!allowed.contains(category)) continue;
            ItemStack stack = stackForId(id);
            if (stack.isEmpty()) continue;
            ModNetwork.CatalogPayload.LockedEntry le = locked.get(id);
            int reason = le == null ? -1 : le.reason();
            int reqTier = le == null ? 0 : le.requiredTier();
            entries.add(new CatalogEntry(indices.get(i), id, category, stack, reason, reqTier));
        }
    }

    private Set<String> subtreeIds(String root) {
        Set<String> out = new HashSet<>();
        ArrayDeque<String> queue = new ArrayDeque<>();
        queue.add(root);
        while (!queue.isEmpty()) {
            String id = queue.poll();
            if (!out.add(id)) continue;
            List<CatInfo> list = children.get(id);
            if (list != null) for (CatInfo child : list) queue.add(child.id());
        }
        return out;
    }

    private ItemStack stackForId(String id) {
        if (id == null || id.isBlank()) return ItemStack.EMPTY;
        return stackCache.computeIfAbsent(id, key -> {
            ResourceLocation location = ResourceLocation.tryParse(key);
            if (location == null) return ItemStack.EMPTY;
            Item item = BuiltInRegistries.ITEM.get(location);
            if (item == ItemStack.EMPTY.getItem() && !"minecraft:air".equals(key)) return ItemStack.EMPTY;
            return new ItemStack(item);
        });
    }

    private List<Tab> visibleTabs() {
        int start = tabPage * TABS_PER_PAGE;
        if (start >= tabs.size()) return List.of();
        int end = Math.min(tabs.size(), start + TABS_PER_PAGE);
        return tabs.subList(start, end);
    }

    private int tabPageCount() {
        return Math.max(1, (tabs.size() + TABS_PER_PAGE - 1) / TABS_PER_PAGE);
    }

    private void updateButtons() {
        if (prevPageButton == null || nextPageButton == null) return;
        int pages = tabPageCount();
        prevPageButton.visible = pages > 1;
        nextPageButton.visible = pages > 1;
        prevPageButton.active = tabPage > 0;
        nextPageButton.active = tabPage < pages - 1;
    }

    private void changeTabPage(int page) {
        tabPage = Mth.clamp(page, 0, tabPageCount() - 1);
        if (selectedTabId == null || tabsById.get(selectedTabId) == null || !visibleTabs().contains(tabsById.get(selectedTabId))) {
            selectedTabId = visibleTabs().isEmpty() ? null : visibleTabs().get(0).info().id;
            rebuildEntries();
        }
        scrollOffs = 0;
        updateButtons();
    }

    private void selectTab(int pageIndex) {
        List<Tab> visible = visibleTabs();
        if (pageIndex < 0 || pageIndex >= visible.size()) return;
        Tab tab = visible.get(pageIndex);
        if (tab.info().id().equals(selectedTabId)) return;
        selectedTabId = tab.info().id();
        rebuildEntries();
        scrollOffs = 0;
    }

    private boolean canScroll() {
        return entries.size() > PAGE_SIZE;
    }

    private int rowCount() {
        return canScroll() ? Math.max(1, (entries.size() + COLS - 1) / COLS - ROWS) : 0;
    }

    private int topRow() {
        int count = rowCount();
        return count <= 0 ? 0 : Mth.clamp((int) (scrollOffs * count + 0.5F), 0, count);
    }

    private void setScrollFromMouse(double mouseY) {
        int count = rowCount();
        if (count <= 0) return;
        scrollOffs = Mth.clamp((float) ((mouseY - (topPos + SCROLLER_Y) - 7.5) / SCROLLER_TRAVEL), 0.0F, 1.0F);
    }

    private int entryAt(double mouseX, double mouseY) {
        double lx = mouseX - (leftPos + GRID_X);
        double ly = mouseY - (topPos + GRID_Y);
        if (lx < 0 || ly < 0 || lx >= COLS * CELL || ly >= ROWS * CELL) return -1;
        int col = (int) (lx / CELL);
        int row = (int) (ly / CELL);
        int index = (topRow() + row) * COLS + col;
        return index < entries.size() ? index : -1;
    }

    private int tabAt(double mouseX, double mouseY) {
        double lx = mouseX - leftPos;
        double ly = mouseY - topPos;
        List<Tab> visible = visibleTabs();
        for (int i = 0; i < visible.size(); i++) {
            boolean top = i < TOP_TABS;
            int col = top ? i : i - TOP_TABS;
            int hitX = col * TAB_STEP;
            int hitY = top ? -TAB_HEIGHT : IMAGE_HEIGHT;
            if (lx >= hitX && lx <= hitX + TAB_WIDTH && ly >= hitY && ly <= hitY + TAB_HEIGHT) {
                return i;
            }
        }
        return -1;
    }

    private boolean onScrollbar(double mouseX, double mouseY) {
        double lx = mouseX - leftPos;
        double ly = mouseY - topPos;
        return lx >= SCROLLER_X && lx < SCROLLER_X + SCROLLER_W && ly >= SCROLLER_Y && ly < SCROLLER_Y + 112;
    }

    private void sendTake(String itemId, int mode) {
        if (itemId != null && !itemId.isEmpty()) {
            PacketDistributor.sendToServer(new ModNetwork.TakeItemPayload(itemId, mode));
        }
    }

    private void renderTabButton(GuiGraphics graphics, Tab tab, int pageIndex) {
        boolean selected = tab.info().id().equals(selectedTabId);
        boolean top = pageIndex < TOP_TABS;
        int col = top ? pageIndex : pageIndex - TOP_TABS;
        int x = leftPos + col * TAB_STEP;
        int y = topPos + (top ? -28 : IMAGE_HEIGHT - 4);
        ResourceLocation[] sprites = top
                ? (selected ? SELECTED_TOP_TABS : UNSELECTED_TOP_TABS)
                : (selected ? SELECTED_BOTTOM_TABS : UNSELECTED_BOTTOM_TABS);
        graphics.blitSprite(sprites[Mth.clamp(col, 0, sprites.length - 1)], x, y, TAB_WIDTH, TAB_HEIGHT);
        graphics.pose().pushPose();
        graphics.pose().translate(0.0F, 0.0F, 100.0F);
        int iconX = x + 5;
        int iconY = y + 8 + (top ? 1 : -1);
        graphics.renderItem(tab.icon(), iconX, iconY);
        graphics.renderItemDecorations(this.font, tab.icon(), iconX, iconY);
        graphics.pose().popPose();
    }

    private void renderItems(GuiGraphics graphics) {
        int start = topRow() * COLS;
        for (int cell = 0; cell < PAGE_SIZE; cell++) {
            int index = start + cell;
            if (index >= entries.size()) break;
            int col = cell % COLS;
            int row = cell / COLS;
            CatalogEntry item = entries.get(index);
            int x = leftPos + GRID_X + col * CELL;
            int y = topPos + GRID_Y + row * CELL;
            if (item.locked()) graphics.fill(x, y, x + 16, y + 16, LOCKED_CELL_COLOR);
            graphics.renderItem(item.stack(), x, y);
            graphics.renderItemDecorations(this.font, entries.get(index).stack(),
                    x, y);
        }
    }

    @Override
    protected void renderBg(GuiGraphics graphics, float partialTick, int mouseX, int mouseY) {
        ensureCatalog();
        List<Tab> visible = visibleTabs();
        for (int i = 0; i < visible.size(); i++) {
            if (!visible.get(i).info().id().equals(selectedTabId)) {
                renderTabButton(graphics, visible.get(i), i);
            }
        }
        graphics.blit(TEXTURE, leftPos, topPos, 0, 0, IMAGE_WIDTH, IMAGE_HEIGHT);
        if (canScroll()) {
            int y = topPos + SCROLLER_Y + (int) (SCROLLER_TRAVEL * scrollOffs);
            graphics.blitSprite(SCROLLER_SPRITE, leftPos + SCROLLER_X, y, SCROLLER_W, SCROLLER_H);
        }
        Tab selected = selectedTabId == null ? null : tabsById.get(selectedTabId);
        if (selected != null) {
            int selectedPageIndex = visible.indexOf(selected);
            if (selectedPageIndex >= 0) {
                renderTabButton(graphics, selected, selectedPageIndex);
            }
        }
        renderItems(graphics);
    }

    @Override
    protected void renderLabels(GuiGraphics graphics, int mouseX, int mouseY) {
        Tab selected = selectedTabId == null ? null : tabsById.get(selectedTabId);
        String label = selected == null ? this.title.getString() : selected.info().display().getString();
        graphics.drawString(this.font, label, 8, 6, TEXT_COLOR, false);
    }

    @Override
    public void render(GuiGraphics graphics, int mouseX, int mouseY, float partialTick) {
        ensureCatalog();
        super.render(graphics, mouseX, mouseY, partialTick);
        int pages = tabPageCount();
        if (pages > 1) {
            String page = (tabPage + 1) + " / " + pages;
            graphics.pose().pushPose();
            graphics.pose().translate(0.0F, 0.0F, 300.0F);
            graphics.drawString(this.font, page, leftPos + IMAGE_WIDTH / 2 - this.font.width(page) / 2,
                    topPos - 44, 0xFFFFFFFF);
            graphics.pose().popPose();
        }
        int hoveredTab = tabAt(mouseX, mouseY);
        if (hoveredTab >= 0) {
            Tab tab = visibleTabs().get(hoveredTab);
            graphics.renderTooltip(this.font, tab.info().display(), mouseX, mouseY);
        }
        int entry = entryAt(mouseX, mouseY);
        if (entry >= 0) {
            CatalogEntry item = entries.get(entry);
            int withinPage = entry - topRow() * COLS;
            int cellX = leftPos + GRID_X + (withinPage % COLS) * CELL;
            int cellY = topPos + GRID_Y + (withinPage / COLS) * CELL;
            if (item.locked()) {
                List<Component> lines = new ArrayList<>(item.stack().getTooltipLines(
                        Item.TooltipContext.of(this.minecraft.level), this.minecraft.player, TooltipFlag.NORMAL));
                lines.add(lockReasonComponent(item).copy().withStyle(ChatFormatting.RED));
                graphics.renderTooltip(this.font, lines, Optional.empty(), mouseX, mouseY);
                return;
            }
            graphics.fill(cellX, cellY, cellX + 16, cellY + 16, 0x50FFFFFF);
            graphics.renderTooltip(this.font, item.stack(), mouseX, mouseY);
        }
    }

    @Override
    public boolean mouseClicked(double mouseX, double mouseY, int button) {
        ensureCatalog();
        int tab = tabAt(mouseX, mouseY);
        if (tab >= 0) {
            if (button == 0) selectTab(tab);
            return true;
        }
        int entry = entryAt(mouseX, mouseY);
        if (entry >= 0) {
            CatalogEntry clicked = entries.get(entry);
            if (clicked.locked()) {
                if (this.minecraft != null && this.minecraft.player != null) {
                    this.minecraft.player.displayClientMessage(lockReasonComponent(clicked).copy().withStyle(ChatFormatting.RED), true);
                }
                return true;
            }
            if (button == 0 || button == 1) {
                boolean single = button == 1 || hasShiftDown();
                sendTake(clicked.id(), single ? 1 : 2);
            }
            return true;
        }
        if (button == 0 && canScroll() && onScrollbar(mouseX, mouseY)) {
            scrolling = true;
            setScrollFromMouse(mouseY);
            return true;
        }
        return super.mouseClicked(mouseX, mouseY, button);
    }

    @Override
    public boolean mouseDragged(double mouseX, double mouseY, int button, double dragX, double dragY) {
        if (scrolling) {
            setScrollFromMouse(mouseY);
            return true;
        }
        return super.mouseDragged(mouseX, mouseY, button, dragX, dragY);
    }

    @Override
    public boolean mouseReleased(double mouseX, double mouseY, int button) {
        if (scrolling) {
            scrolling = false;
            return true;
        }
        return super.mouseReleased(mouseX, mouseY, button);
    }

    @Override
    public boolean mouseScrolled(double mouseX, double mouseY, double scrollX, double scrollY) {
        if (canScroll()) {
            int count = rowCount();
            scrollOffs = Mth.clamp(scrollOffs - (float) scrollY / count, 0.0F, 1.0F);
            return true;
        }
        return super.mouseScrolled(mouseX, mouseY, scrollX, scrollY);
    }

    @Override
    public boolean isPauseScreen() {
        return false;
    }

    private static Component lockReasonComponent(CatalogEntry entry) {
        return switch (entry.lockReason()) {
            case ModNetwork.CatalogPayload.LOCK_BANNED ->
                    Component.translatable("tooltip.simcreative.locked_banned");
            case ModNetwork.CatalogPayload.LOCK_TIER_TOO_LOW ->
                    Component.translatable("tooltip.simcreative.locked_tier_too_low",
                            UnitTierConfig.tierRoman(Math.max(1, entry.requiredTier())));
            case ModNetwork.CatalogPayload.LOCK_POLICY_UNAVAILABLE ->
                    Component.translatable("tooltip.simcreative.locked_policy_unavailable");
            default -> Component.translatable("tooltip.simcreative.needs_activation");
        };
    }

    private static ResourceLocation[] tabSprites(String prefix) {
        ResourceLocation[] sprites = new ResourceLocation[7];
        for (int i = 0; i < sprites.length; i++) {
            sprites[i] = ResourceLocation.withDefaultNamespace("container/creative_inventory/" + prefix + (i + 1));
        }
        return sprites;
    }
}
