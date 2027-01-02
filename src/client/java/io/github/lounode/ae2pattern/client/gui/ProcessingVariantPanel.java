package io.github.lounode.ae2pattern.client.gui;

import java.util.List;
import java.util.function.Consumer;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.AbstractWidget;
import net.minecraft.client.renderer.Rect2i;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraft.world.item.ItemStack;

import org.jetbrains.annotations.Nullable;

import appeng.api.stacks.GenericStack;
import appeng.client.Point;
import appeng.client.gui.ICompositeWidget;
import appeng.client.gui.Tooltip;
import appeng.client.gui.style.BackgroundGenerator;
import appeng.client.gui.style.Blitter;
import appeng.parts.encoding.EncodingMode;

import io.github.lounode.ae2pattern.common.menu.pattern.PatternDiskEncodingTermMenu;
import io.github.lounode.ae2pattern.common.menu.pattern.ProcessingVariantSupport.DerivedRow;
import io.github.lounode.ae2pattern.common.menu.pattern.ProcessingVariantSupport.ProcessingVariant;

/**
 * 处理模式左侧衍生窗口。由三块各自带独立背景的部件组成：
 * 顶部处理变体页签（可用项才显示，挤到屏幕边缘时自动换行）、中间三行只读行表、
 * 高级档自动展开的方向细编辑按钮（挤到屏幕边缘时自动换行）。
 *
 * <p>行表覆盖层 {@code pattern_modes_ext.png (0,144,49,68)} 只是盖在底图上的内容层，
 * 不是整块窗口底图；行表槽位仍与处理编码槽三行水平对齐。覆盖层比内容区多出的 1px 是环绕四周的一圈边框，
 * 因此底图的宽高都按包含这一圈后的 49&times;68 计，覆盖层四周仍保持原有内边距。
 * 三块背景统一沿用 {@link EncodingModePanel} 的间距：内容上/左/右内缩 3px、下侧内缩 5px
 * （{@code PADDING * 2 + 2} 的纵向补偿），按钮与覆盖层坐标都从各自背景的 (3,3) 起算。</p>
 */
final class ProcessingVariantPanel implements ICompositeWidget {

    // AE2 VerticalButtonBar 背景左缘在 GUI x=-19，右缘与它留 1px。
    private static final int TOOLBAR_LEFT = -19;
    private static final int EDGE_GAP = 1;
    private static final int ANCHOR_RIGHT = TOOLBAR_LEFT - EDGE_GAP;
    private static final int PADDING = 3;
    private static final int SECTION_GAP = 1;

    private static final int TAB_W = 18;
    private static final int TAB_H = 20;
    private static final int TAB_GAP = 2;

    private static final int LIST_W = 49;
    private static final int LIST_H = 68;
    // 与 EncodingModePanel 同口径：左右上各 3px，下侧多 2px（背景高 = PADDING*2 + 2 + 内容高）。
    private static final int LIST_PANEL_W = PADDING * 2 + LIST_W;
    private static final int LIST_PANEL_H = PADDING * 2 + 2 + LIST_H;

    /** 覆盖层里三行槽位的相对几何（slot 外框 x=5..22、y=7..60，物品内区 x=6..21、y=8..59）。 */
    private static final int SLOT_X = 6;
    private static final int SLOT_Y = 8;
    private static final int SLOT_SIZE = 18;
    private static final int ROWS = 3;

    private static final int SUMMARY_X = 29;
    private static final int SUMMARY_Y = 7;
    private static final int SUMMARY_W = 14;
    private static final int SUMMARY_H = 18;

    private static final int SWITCH_X = 24;
    private static final int SWITCH_W = 22;
    private static final int SWITCH_H = 12;

    // 与样板磁盘列表同一套细滚动按钮：轨道烘在覆盖层 x=1..3,y=7..60；按钮 5x15，比轨道左扩 1px。
    private static final int TRACK_Y = 7;
    private static final int TRACK_H = 53;
    private static final int THUMB_X = 0;
    private static final int THUMB_Y = 7;
    private static final int THUMB_W = 5;
    private static final int THUMB_H = 15;

    private static final int DIR_COLUMNS = 7;
    private static final int DIR_BUTTON_W = 11;
    private static final int DIR_ICON_W = 10;
    private static final int DIR_ICON_H = 14;
    private static final int DIR_ROW_H = 16;
    private static final int DIR_ROW_GAP = 2;

    private static final ProcessingVariant[] TABS = {
            ProcessingVariant.REGULAR,
            ProcessingVariant.ADVANCED,
            ProcessingVariant.OVERLOADED,
            ProcessingVariant.RESONATING,
    };

    // 引用的是本模组 states.png 第 16 行的 16x16 图标，只作为覆盖层画在 AE 标准按钮底板上。
    private static final Blitter[] TAB_ICONS = {
            states(16, 16, 16, 16),
            states(80, 16, 16, 16),
            states(96, 16, 16, 16),
            states(112, 16, 16, 16),
    };

    // 按钮底板统一取 AE2 自己的标准工具栏按钮背景，而不是本模组只放了覆盖层图标的 states.png。
    private static final Blitter TAB_BG = ae2States(176, 128, 18, 20);
    private static final Blitter TAB_BG_SELECTED = ae2States(194, 128, 18, 20);
    private static final Blitter TAB_BG_HOVERED = ae2States(212, 128, 18, 19);

    private static final String[] OPTION_NAMES = { "any", "north", "south", "west", "east", "up", "down" };
    private static final int[] OPTION_SIDES = {
            -1,
            net.minecraft.core.Direction.NORTH.ordinal(),
            net.minecraft.core.Direction.SOUTH.ordinal(),
            net.minecraft.core.Direction.WEST.ordinal(),
            net.minecraft.core.Direction.EAST.ordinal(),
            net.minecraft.core.Direction.UP.ordinal(),
            net.minecraft.core.Direction.DOWN.ordinal(),
    };

    private static final Blitter LIST_OVERLAY = Blitter
            .texture(ResourceLocation.parse("ae2_pattern_disk:textures/guis/pattern_modes_ext.png"))
            .src(0, 144, 49, 68);

    private static final Blitter CHECKBOX_OFF = Blitter
            .texture(ResourceLocation.parse("ae2_pattern_disk:textures/guis/checkbox.png"), 64, 64)
            .src(0, 28, SWITCH_W, SWITCH_H);
    private static final Blitter CHECKBOX_ON = Blitter
            .texture(ResourceLocation.parse("ae2_pattern_disk:textures/guis/checkbox.png"), 64, 64)
            .src(0, 40, SWITCH_W, SWITCH_H);

    private static final Blitter SCROLL_THUMB_NORMAL = Blitter
            .texture(ResourceLocation.parse("ae2_pattern_disk:textures/guis/pattern_modes.png"))
            .src(246, 15, THUMB_W, THUMB_H);
    private static final Blitter SCROLL_THUMB_PRESSED = Blitter
            .texture(ResourceLocation.parse("ae2_pattern_disk:textures/guis/pattern_modes.png"))
            .src(251, 15, THUMB_W, THUMB_H);
    private static final Blitter SCROLL_THUMB_DISABLED = SCROLL_THUMB_NORMAL.copy().color(0.5f, 0.5f, 0.5f);

    private static final Blitter[][] DIR_ICONS = new Blitter[OPTION_NAMES.length][2];

    static {
        for (int column = 0; column < OPTION_NAMES.length; column++) {
            for (int selected = 0; selected < 2; selected++) {
                DIR_ICONS[column][selected] = Blitter
                        .texture(ResourceLocation.parse(
                                "ae2_pattern_disk:textures/guis/adv_button/" + OPTION_NAMES[column] + "_button"
                                        + (selected == 1 ? "_selected" : "") + ".png"),
                                16, 16)
                        .src(0, 0, DIR_ICON_W, DIR_ICON_H);
            }
        }
    }

    private final PatternDiskEncodingTermMenu menu;
    @Nullable
    private final DiskEncodingModePanel anchorPanel;
    private boolean visible;
    private int guiLeft = 160;

    private int listX;
    private int listY;
    private int tabX;
    private int tabY;
    private int tabWidth;
    private int tabHeight;
    private int tabCols = 1;
    private int dirX;
    private int dirY;
    private int dirWidth;
    private int dirHeight;
    private int dirCols = DIR_COLUMNS;

    private List<ProcessingVariant> availableTabs = List.of(TABS);
    private int scroll;
    private int selectedSlot = -1;
    private boolean draggingScrollbar;
    private List<DerivedRow> rows = List.of();
    private Rect2i bounds = new Rect2i(0, 0, 0, 0);

    ProcessingVariantPanel(PatternDiskEncodingTermScreen screen, @Nullable DiskEncodingModePanel anchorPanel) {
        this.menu = screen.getMenu();
        this.anchorPanel = anchorPanel;
        this.listY = anchorPanel == null ? 0 : anchorPanel.getY() - PADDING - 1;
        updateGeometry();
    }

    private boolean directionsExpanded() {
        return menu.getMode() == EncodingMode.PROCESSING
                && menu.getCurrentProcessingVariant() == ProcessingVariant.ADVANCED;
    }

    private int maxScroll() {
        return Math.max(0, rows.size() - ROWS);
    }

    private int overlayX() {
        return listX + PADDING;
    }

    private int overlayY() {
        return listY + PADDING;
    }

    private int alignRightX(int width) {
        int x = ANCHOR_RIGHT - width;
        // 挤到屏幕左缘时至少贴住屏幕左边，不再往屏幕外继续扩。
        return Math.max(x, -guiLeft);
    }

    private int maxPanelWidth() {
        return Math.max(PADDING * 2 + TAB_W, guiLeft + ANCHOR_RIGHT);
    }

    private void updateGeometry() {
        if (anchorPanel != null) {
            // 覆盖层上移到处理编码槽首行 y-1 的对齐位：listY + PADDING = anchorPanel.y - 1。
            this.listY = anchorPanel.getY() - PADDING - 1;
        }
        this.listX = alignRightX(LIST_PANEL_W);

        int maxContentWidth = Math.max(TAB_W, maxPanelWidth() - PADDING * 2);
        if (availableTabs.isEmpty()) {
            this.tabWidth = 0;
            this.tabHeight = 0;
            this.tabCols = 1;
        } else {
            int maxCols = Math.max(1, (maxContentWidth + TAB_GAP) / (TAB_W + TAB_GAP));
            this.tabCols = Math.min(availableTabs.size(), maxCols);
            int tabRows = (availableTabs.size() + tabCols - 1) / tabCols;
            this.tabWidth = PADDING * 2 + tabCols * TAB_W + Math.max(0, tabCols - 1) * TAB_GAP;
            this.tabHeight = PADDING * 2 + 2 + tabRows * TAB_H + Math.max(0, tabRows - 1) * TAB_GAP;
            this.tabX = alignRightX(tabWidth);
            this.tabY = listY - SECTION_GAP - tabHeight;
        }

        if (directionsExpanded()) {
            int maxCols = Math.max(1, Math.min(DIR_COLUMNS, maxContentWidth / DIR_BUTTON_W));
            this.dirCols = maxCols;
            int dirRows = (DIR_COLUMNS + dirCols - 1) / dirCols;
            this.dirWidth = PADDING * 2 + dirCols * DIR_BUTTON_W;
            this.dirHeight = PADDING * 2 + 2 + dirRows * DIR_ROW_H + Math.max(0, dirRows - 1) * DIR_ROW_GAP;
            this.dirX = alignRightX(dirWidth);
            this.dirY = listY + LIST_PANEL_H + SECTION_GAP;
        } else {
            this.dirCols = DIR_COLUMNS;
            this.dirWidth = 0;
            this.dirHeight = 0;
            this.dirX = 0;
            this.dirY = 0;
        }

        this.bounds = unionBounds();
    }

    private Rect2i unionBounds() {
        int minX = listX;
        int minY = listY;
        int maxX = listX + LIST_PANEL_W;
        int maxY = listY + LIST_PANEL_H;
        if (tabWidth > 0 && tabHeight > 0) {
            minX = Math.min(minX, tabX);
            minY = Math.min(minY, tabY);
            maxX = Math.max(maxX, tabX + tabWidth);
            maxY = Math.max(maxY, tabY + tabHeight);
        }
        if (directionsExpanded()) {
            minX = Math.min(minX, dirX);
            maxX = Math.max(maxX, dirX + dirWidth);
            maxY = Math.max(maxY, dirY + dirHeight);
        }
        return new Rect2i(minX, minY, maxX - minX, maxY - minY);
    }

    @Override
    public boolean isVisible() {
        return visible;
    }

    public void setVisible(boolean visible) {
        this.visible = visible;
    }

    @Override
    public void setPosition(Point position) {
        // 几何由主界面的处理面板位置与左侧工具栏宽度换算，样式文档里的占位坐标不参与。
    }

    @Override
    public void setSize(int width, int height) {
    }

    @Override
    public Rect2i getBounds() {
        return bounds;
    }

    @Override
    public void populateScreen(Consumer<AbstractWidget> addWidget, Rect2i bounds, appeng.client.gui.AEBaseScreen<?> screen) {
        this.guiLeft = bounds.getX();
        if (anchorPanel != null) {
            this.listY = anchorPanel.getY() - PADDING - 1;
        }
        updateGeometry();
    }

    @Override
    public void updateBeforeRender() {
        rows = menu.derivedProcessingRows();
        availableTabs = List.of(TABS).stream().filter(tab -> tabAvailable(menu, tab)).toList();
        scroll = Mth.clamp(scroll, 0, maxScroll());
        var variant = menu.getCurrentProcessingVariant();
        if (variant != ProcessingVariant.ADVANCED) {
            selectedSlot = -1;
        } else if (selectedSlot < 0 || !hasSelectedInput()) {
            // 切到高级编码即自动选中第一条输入行，方向细编辑条也随之自动出现。
            selectedSlot = firstInputSlot();
        }
        updateGeometry();
    }

    private boolean hasSelectedInput() {
        for (var row : rows) {
            if (!row.output() && row.slot() == selectedSlot) {
                return true;
            }
        }
        return false;
    }

    private int firstInputSlot() {
        for (var row : rows) {
            if (!row.output()) {
                return row.slot();
            }
        }
        return -1;
    }

    private static boolean tabAvailable(PatternDiskEncodingTermMenu menu, ProcessingVariant variant) {
        return switch (variant) {
            case REGULAR -> true;
            case ADVANCED -> menu.advancedModeAvailable;
            case OVERLOADED -> menu.overloadedModeAvailable;
            case RESONATING -> menu.resonatingModeAvailable;
        };
    }

    private static Component tabName(ProcessingVariant variant) {
        return switch (variant) {
            case REGULAR -> Component.translatable("ae2_pattern_disk.tooltip.type.processing");
            case ADVANCED -> Component.translatable("gui.ae2_pattern_disk.encoding_terminal.advanced_mode");
            case OVERLOADED -> Component.translatable("gui.ae2_pattern_disk.encoding_terminal.overloaded_mode");
            case RESONATING -> Component.translatable("gui.ae2_pattern_disk.encoding_terminal.resonating_mode");
        };
    }

    private int tabAt(int mouseX, int mouseY) {
        if (availableTabs.isEmpty() || tabWidth <= 0) {
            return -1;
        }
        for (int i = 0; i < availableTabs.size(); i++) {
            int x = tabX + PADDING + (i % tabCols) * (TAB_W + TAB_GAP);
            int y = tabY + PADDING + (i / tabCols) * (TAB_H + TAB_GAP);
            if (mouseX >= x && mouseX < x + TAB_W && mouseY >= y && mouseY < y + TAB_H) {
                return i;
            }
        }
        return -1;
    }

    private int summaryRowAt(int mouseX, int mouseY) {
        if (!directionsExpanded()) {
            return -1;
        }
        int localX = mouseX - overlayX();
        int localY = mouseY - overlayY();
        if (localX < SUMMARY_X || localX >= SUMMARY_X + SUMMARY_W) {
            return -1;
        }
        int row = overlayRowAt(localY, SUMMARY_Y);
        return row >= 0 && row < ROWS ? row : -1;
    }

    private int overlayRowAt(int localY, int startY) {
        if (localY < startY || localY >= startY + ROWS * SLOT_SIZE) {
            return -1;
        }
        return (localY - startY) / SLOT_SIZE;
    }

    private int directionIndexAt(int mouseX, int mouseY) {
        if (!directionsExpanded()) {
            return -1;
        }
        for (int i = 0; i < DIR_COLUMNS; i++) {
            int x = dirX + PADDING + (i % dirCols) * DIR_BUTTON_W;
            int y = dirY + PADDING + (i / dirCols) * (DIR_ROW_H + DIR_ROW_GAP);
            if (mouseX >= x && mouseX < x + DIR_BUTTON_W && mouseY >= y && mouseY < y + DIR_ROW_H) {
                return i;
            }
        }
        return -1;
    }

    private static int directionColumn(int side) {
        for (int i = 0; i < OPTION_SIDES.length; i++) {
            if (OPTION_SIDES[i] == side) {
                return i;
            }
        }
        return 0;
    }

    @Override
    public void drawBackgroundLayer(GuiGraphics guiGraphics, Rect2i bounds, Point mouse) {
        if (!visible) {
            return;
        }
        int absLeft = bounds.getX();
        int absTop = bounds.getY();
        int overlayAbsX = absLeft + overlayX();
        int overlayAbsY = absTop + overlayY();

        if (tabWidth > 0 && tabHeight > 0) {
            BackgroundGenerator.draw(tabWidth, tabHeight, guiGraphics,
                    absLeft + tabX, absTop + tabY);
        }
        BackgroundGenerator.draw(LIST_PANEL_W, LIST_PANEL_H, guiGraphics,
                absLeft + listX, absTop + listY);
        LIST_OVERLAY.copy().dest(overlayAbsX, overlayAbsY).blit(guiGraphics);

        var current = menu.getCurrentProcessingVariant();
        drawTabs(guiGraphics, absLeft, absTop, mouse);

        for (int row = 0; row < ROWS; row++) {
            int index = scroll + row;
            if (index >= rows.size()) {
                break;
            }
            var derived = rows.get(index);
            int slotX = overlayAbsX + SLOT_X;
            int slotY = overlayAbsY + SLOT_Y + row * SLOT_SIZE;
            ItemStack stack = GenericStack.wrapInItemStack(derived.stack());
            if (!stack.isEmpty()) {
                guiGraphics.renderItem(stack, slotX, slotY);
                guiGraphics.renderItemDecorations(Minecraft.getInstance().font, stack, slotX, slotY);
            }

            if (current == ProcessingVariant.ADVANCED && !derived.output()) {
                int side = menu.advancedSideAt(derived.slot());
                int column = directionColumn(side);
                boolean selected = derived.slot() == selectedSlot;
                int iconX = overlayAbsX + SUMMARY_X + (SUMMARY_W - DIR_ICON_W) / 2;
                int iconY = overlayAbsY + SUMMARY_Y + row * SLOT_SIZE + (SUMMARY_H - DIR_ICON_H) / 2;
                DIR_ICONS[column][selected ? 1 : 0].copy()
                        .dest(iconX, iconY, DIR_ICON_W, DIR_ICON_H)
                        .blit(guiGraphics);
            }

            if (current == ProcessingVariant.OVERLOADED) {
                boolean ignore = menu.overloadedRowIgnoresComponents(index);
                Blitter checkbox = ignore ? CHECKBOX_ON : CHECKBOX_OFF;
                checkbox.copy()
                        .dest(overlayAbsX + SWITCH_X, slotY + (16 - SWITCH_H) / 2, SWITCH_W, SWITCH_H)
                        .blit(guiGraphics);
            }
        }

        if (directionsExpanded()) {
            BackgroundGenerator.draw(dirWidth, dirHeight, guiGraphics,
                    absLeft + dirX, absTop + dirY);
            int selectedColumn = selectedSlot >= 0 && hasSelectedInput()
                    ? directionColumn(menu.advancedSideAt(selectedSlot))
                    : -1;
            for (int i = 0; i < DIR_COLUMNS; i++) {
                int x = absLeft + dirX + PADDING + (i % dirCols) * DIR_BUTTON_W;
                int y = absTop + dirY + PADDING + (i / dirCols) * (DIR_ROW_H + DIR_ROW_GAP);
                DIR_ICONS[i][i == selectedColumn ? 1 : 0].copy()
                        .dest(x, y + (DIR_ROW_H - DIR_ICON_H) / 2, DIR_ICON_W, DIR_ICON_H)
                        .blit(guiGraphics);
            }
        }

        drawScrollbar(guiGraphics, overlayAbsX, overlayAbsY, mouse);
    }

    private void drawScrollbar(GuiGraphics guiGraphics, int overlayAbsX, int overlayAbsY, Point mouse) {
        var disabled = maxScroll() <= 0;
        var thumbY = overlayAbsY + thumbTrackY();
        boolean hovered = mouse.getX() >= overlayX() + THUMB_X
                && mouse.getX() < overlayX() + THUMB_X + THUMB_W
                && mouse.getY() >= overlayY() + TRACK_Y
                && mouse.getY() < overlayY() + TRACK_Y + TRACK_H;
        var btn = disabled
                ? SCROLL_THUMB_DISABLED
                : (draggingScrollbar || hovered ? SCROLL_THUMB_PRESSED : SCROLL_THUMB_NORMAL);
        btn.dest(overlayAbsX + THUMB_X, thumbY).blit(guiGraphics);
    }

    private int thumbTrackY() {
        int max = maxScroll();
        if (max <= 0) {
            return TRACK_Y;
        }
        int travel = TRACK_H - THUMB_H;
        return TRACK_Y + Math.round((float) Mth.clamp(scroll, 0, max) / max * travel);
    }

    private void drawTabs(GuiGraphics guiGraphics, int absLeft, int absTop, Point mouse) {
        var current = menu.getCurrentProcessingVariant();
        for (int i = 0; i < availableTabs.size(); i++) {
            var variant = availableTabs.get(i);
            int x = absLeft + tabX + PADDING + (i % tabCols) * (TAB_W + TAB_GAP);
            int y = absTop + tabY + PADDING + (i / tabCols) * (TAB_H + TAB_GAP);
            int iconIndex = tabIndex(variant);
            boolean hovered = tabAt(mouse.getX(), mouse.getY()) == i;
            int yOffset = hovered ? 1 : 0;
            var bg = hovered ? TAB_BG_HOVERED : current == variant ? TAB_BG_SELECTED : TAB_BG;
            bg.copy().dest(x, y + yOffset).zOffset(2).blit(guiGraphics);
            TAB_ICONS[iconIndex].copy()
                    .dest(x + 1, y + 1 + yOffset)
                    .zOffset(3)
                    .blit(guiGraphics);
        }
    }

    private static int tabIndex(ProcessingVariant variant) {
        for (int i = 0; i < TABS.length; i++) {
            if (TABS[i] == variant) {
                return i;
            }
        }
        return 0;
    }

    @Override
    public boolean onMouseDown(Point mousePos, int button) {
        if (!visible || button != 0) {
            return false;
        }
        int mouseX = mousePos.getX();
        int mouseY = mousePos.getY();

        int tab = tabAt(mouseX, mouseY);
        if (tab >= 0) {
            ButtonSound.playClick();
            menu.selectProcessingVariant(availableTabs.get(tab));
            return true;
        }

        int localX = mouseX - overlayX();
        int localY = mouseY - overlayY();

        int dirIndex = directionIndexAt(mouseX, mouseY);
        if (dirIndex >= 0 && hasSelectedInput()) {
            ButtonSound.playClick();
            menu.setAdvancedSide(selectedSlot, OPTION_SIDES[dirIndex]);
            return true;
        }

        int summaryRow = summaryRowAt(mouseX, mouseY);
        if (summaryRow >= 0) {
            int index = scroll + summaryRow;
            if (index < rows.size() && !rows.get(index).output()) {
                ButtonSound.playClick();
                selectedSlot = rows.get(index).slot();
                updateGeometry();
                return true;
            }
            return false;
        }

        var current = menu.getCurrentProcessingVariant();
        if (current == ProcessingVariant.OVERLOADED) {
            int row = overlayRowAt(localY, SUMMARY_Y);
            if (row >= 0 && row < ROWS
                    && localX >= SWITCH_X && localX < SWITCH_X + SWITCH_W) {
                int index = scroll + row;
                if (index < rows.size()) {
                    boolean ignore = !menu.overloadedRowIgnoresComponents(index);
                    ButtonSound.playClick();
                    menu.setOverloadedRow(index, rows.get(index).output(), ignore);
                    return true;
                }
            }
        }

        if (localX >= THUMB_X && localX < THUMB_X + THUMB_W
                && localY >= TRACK_Y && localY < TRACK_Y + TRACK_H) {
            draggingScrollbar = true;
            scrollFromTrack(localY);
            return true;
        }
        return false;
    }

    private void scrollFromTrack(int localOverlayY) {
        int max = maxScroll();
        if (max <= 0) {
            scroll = 0;
            return;
        }
        int travel = TRACK_H - THUMB_H;
        int thumbTop = Mth.clamp(localOverlayY - THUMB_H / 2 - TRACK_Y, 0, travel);
        scroll = Mth.clamp(Math.round((float) thumbTop / travel * max), 0, max);
    }

    @Override
    public boolean onMouseUp(Point mousePos, int button) {
        if (draggingScrollbar) {
            draggingScrollbar = false;
            return true;
        }
        return false;
    }

    @Override
    public boolean wantsAllMouseUpEvents() {
        return draggingScrollbar;
    }

    @Override
    public boolean onMouseDrag(Point mousePos, int button) {
        if (draggingScrollbar && button == 0) {
            scrollFromTrack(mousePos.getY() - overlayY());
            return true;
        }
        return false;
    }

    @Override
    public boolean onMouseWheel(Point mousePos, double delta) {
        if (!visible || !bounds.contains(mousePos.getX(), mousePos.getY())) {
            return false;
        }
        // 只要指针还在浮窗上，滚轮就归本窗所有：没有可滚内容或已经到顶/到底也要吞掉，
        // 不能让事件漏给主终端的滚动条。
        if (maxScroll() > 0) {
            scroll = Mth.clamp(scroll + (delta > 0 ? -1 : 1), 0, maxScroll());
        }
        return true;
    }

    @Override
    public Tooltip getTooltip(int mouseX, int mouseY) {
        if (!visible) {
            return null;
        }
        int tab = tabAt(mouseX, mouseY);
        if (tab >= 0) {
            return new Tooltip(tabName(availableTabs.get(tab)));
        }
        if (directionIndexAt(mouseX, mouseY) >= 0) {
            return null;
        }
        int localX = mouseX - overlayX();
        int localY = mouseY - overlayY();
        int row = overlayRowAt(localY, SUMMARY_Y);
        if (row >= 0 && row < ROWS) {
            int index = scroll + row;
            if (index < rows.size()) {
                var current = menu.getCurrentProcessingVariant();
                if (current == ProcessingVariant.OVERLOADED
                        && localX >= SWITCH_X && localX < SWITCH_X + SWITCH_W) {
                    boolean ignore = menu.overloadedRowIgnoresComponents(index);
                    return new Tooltip(Component.translatable(ignore
                            ? "gui.ae2_pattern_disk.encoding_terminal.overloaded_match_ignore"
                            : "gui.ae2_pattern_disk.encoding_terminal.overloaded_match_strict"));
                }
                if (localX >= SLOT_X && localX < SLOT_X + 16) {
                    ItemStack stack = GenericStack.wrapInItemStack(rows.get(index).stack());
                    if (!stack.isEmpty()) {
                        return new Tooltip(stack.getHoverName());
                    }
                }
            }
        }
        return null;
    }

    private static Blitter states(int x, int y, int width, int height) {
        return Blitter.texture(ResourceLocation.parse("ae2_pattern_disk:textures/guis/states.png"))
                .src(x, y, width, height);
    }

    private static Blitter ae2States(int x, int y, int width, int height) {
        return Blitter.texture(ResourceLocation.parse("ae2:textures/guis/states.png"))
                .src(x, y, width, height);
    }
}
