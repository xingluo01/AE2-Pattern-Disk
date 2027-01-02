package io.github.lounode.ae2pattern.client.gui;

import java.util.List;
import java.util.function.Consumer;
import java.util.function.Supplier;

import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.AbstractWidget;
import net.minecraft.client.renderer.Rect2i;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;

import appeng.client.Point;
import appeng.client.gui.ICompositeWidget;
import appeng.client.gui.Tooltip;
import appeng.client.gui.style.BackgroundGenerator;
import appeng.client.gui.style.Blitter;

/**
 * 编码模式子按钮的常驻子界面：贴在编码 GUI 整体右侧边界外，左缘相对原留白位置向左移 2px；
 * 底边落在网络工具附加面板（AE2 `toolbox` 控件，位于界面右下侧）上方 1px。
 *
 * <p>按钮按列优先排列，一列最多两行（「限制为最高两行」）；仅可用档位参与排布，不可用项直接隐藏。
 * 按钮材质沿用 AE2 工具栏那三张 18×20 底板，选中项用选中底板。</p>
 */
final class EncodingModePanel implements ICompositeWidget {

    /**
     * 一个模式子按钮。
     *
     * @param icon     图标（states.png 的一格）
     * @param tooltip  悬停说明
     * @param selected 是否是当前档位
     * @param enabled  是否可用；不可用时整个按钮隐藏，不占位
     * @param onPick   点击时执行的动作
     */
    record Choice(Blitter icon, List<Component> tooltip, boolean selected, boolean enabled, Runnable onPick) {
        Choice {
            tooltip = List.copyOf(tooltip);
        }
    }

    private static final int EDGE_GAP = 1;
    /** 在原有 EDGE_GAP 基础上再向左平移的像素数（实测反馈向右回调 1px）。 */
    private static final int LEFT_SHIFT = 2;
    /** 与网络工具附加面板上边缘间隔 -1px：底部压住其上边界 1px（相对原 +1px 即整体下移 2px）。 */
    private static final int TOOLBOX_OVERLAP = -1;
    /** 上传按钮列与模式子界面上边缘间隔 -1px：列底边压住面板上边界 1px。 */
    private static final int UPLOAD_OVERLAP = -1;
    /** 两个上传按钮相对上述位置再整体上移的像素数（ECO 与跟随其下沿的 EAE+ 一并上移）。 */
    private static final int UPLOAD_RAISE_PX = 4;
    /** 与 AE2 网络工具附加面板的样式控件同名；两终端样式由 ../common/terminal_toolbox.json 继承。 */
    private static final String TOOLBOX_WIDGET = "toolbox";

    private static final int ITEM_W = 18;
    private static final int ITEM_H = 20;
    private static final int GAP = 2;
    private static final int PADDING = 3;
    private static final int ICON_OFFSET = 1;
    private static final int MAX_ROWS = 2;

    // 与旧下拉列表同一组 AE2 states.png 工具栏按钮底板（AE 标准按钮背景）。
    private static final Blitter ITEM_BG = ae2States(176, 128, 18, 20);
    private static final Blitter ITEM_BG_SELECTED = ae2States(194, 128, 18, 20);
    private static final Blitter ITEM_BG_HOVERED = ae2States(212, 128, 18, 19);

    private final Supplier<List<Choice>> choices;
    private final Runnable geometryChanged;
    private int guiWidth = 195;
    private int guiHeight = 251;
    private int toolboxTop;
    private boolean hasToolboxTop;
    private int panelX;
    private int panelY;
    private int panelWidth;
    private int panelHeight;
    private Rect2i bounds = new Rect2i(0, 0, 0, 0);

    EncodingModePanel(Supplier<List<Choice>> choices) {
        this(choices, () -> {
        });
    }

    EncodingModePanel(Supplier<List<Choice>> choices, Runnable geometryChanged) {
        this.choices = choices;
        this.geometryChanged = geometryChanged;
    }

    private List<Choice> choices() {
        return this.choices.get().stream().filter(Choice::enabled).toList();
    }

    private int rows() {
        return Math.max(1, Math.min(MAX_ROWS, choices().size()));
    }

    private int columns() {
        return Math.max(1, (choices().size() + rows() - 1) / rows());
    }

    private void updateGeometry() {
        if (choices().isEmpty()) {
            this.panelWidth = 0;
            this.panelHeight = 0;
            this.panelX = guiWidth + EDGE_GAP - LEFT_SHIFT;
            this.panelY = EDGE_GAP;
            this.bounds = new Rect2i(this.panelX, this.panelY, 0, 0);
            return;
        }
        var rows = rows();
        var columns = columns();
        this.panelWidth = PADDING * 2 + columns * ITEM_W + Math.max(0, columns - 1) * GAP;
        this.panelHeight = PADDING * 2 + 2 + rows * ITEM_H + Math.max(0, rows - 1) * GAP;
        // 编码 GUI 像素 0..guiWidth-1，整体右边界在 x=guiWidth；面板从 guiWidth+1 再向左移 3px。
        this.panelX = guiWidth + EDGE_GAP - LEFT_SHIFT;
        // 贴在网络工具附加面板上边界，间隔 -1px；样式无 toolbox 时退回左上 1px，不让界面崩。
        this.panelY = hasToolboxTop ? Math.max(0, toolboxTop - TOOLBOX_OVERLAP - panelHeight) : EDGE_GAP;
        this.bounds = new Rect2i(this.panelX, this.panelY, this.panelWidth, this.panelHeight);
    }

    @Override
    public boolean isVisible() {
        return !choices().isEmpty();
    }

    @Override
    public void setPosition(Point position) {
        // 位置固定相对编码 GUI 整体右边界与网络工具附加面板上边界，样式文档里的占位坐标不参与。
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
        // bounds 是绝对 GUI 矩形（含 imageWidth/imageHeight），宽度因编码 / 管理终端而异。
        this.guiWidth = bounds.getWidth();
        this.guiHeight = bounds.getHeight();
        resolveToolboxTop(screen, bounds);
        updateGeometry();
        geometryChanged.run();
    }

    private void resolveToolboxTop(appeng.client.gui.AEBaseScreen<?> screen, Rect2i bounds) {
        try {
            var toolboxStyle = screen.getStyle().getWidget(TOOLBOX_WIDGET);
            this.toolboxTop = toolboxStyle.resolve(bounds).getY() - bounds.getY();
            this.hasToolboxTop = true;
        } catch (RuntimeException e) {
            this.toolboxTop = 0;
            this.hasToolboxTop = false;
        }
    }

    @Override
    public void updateBeforeRender() {
        updateGeometry();
        geometryChanged.run();
    }

    /**
     * 把右侧上传按钮列的底边贴到本子界面上边界（间隔 -1px，即压住上边界 1px）时，该列首个槽距 GUI 底边的距离。
     *
     * <p>终端 GUI 高度由 AE2 的 {@code TerminalStyle} 按终端行数动态算出（本屏运行时为 287，不是底图
     * {@code srcRect} 的 251），所以上传列不能再用写死的距底偏移，必须按本子界面的实际顶边推。</p>
     *
     * @param columnHeight 上传列所有槽的总高
     */
    int uploadBottomOffset(int columnHeight) {
        updateGeometry();
        int columnTop = this.panelY - UPLOAD_OVERLAP - columnHeight - UPLOAD_RAISE_PX;
        return this.guiHeight - columnTop;
    }

    @Override
    public void drawBackgroundLayer(GuiGraphics guiGraphics, Rect2i bounds, Point mouse) {
        updateGeometry();
        var entries = choices();
        if (entries.isEmpty()) {
            return;
        }
        BackgroundGenerator.draw(panelWidth, panelHeight, guiGraphics,
                bounds.getX() + panelX, bounds.getY() + panelY);

        for (int i = 0; i < entries.size(); i++) {
            var entry = entries.get(i);
            int itemX = bounds.getX() + itemX(i);
            int itemY = bounds.getY() + itemY(i);
            boolean hovered = isInItem(mouse.getX(), mouse.getY(), i);
            int yOffset = hovered ? 1 : 0;
            var bg = hovered ? ITEM_BG_HOVERED : entry.selected() ? ITEM_BG_SELECTED : ITEM_BG;
            bg.copy().dest(itemX, itemY + yOffset).zOffset(2).blit(guiGraphics);
            entry.icon().copy()
                    .dest(itemX + ICON_OFFSET, itemY + ICON_OFFSET + yOffset)
                    .zOffset(3)
                    .blit(guiGraphics);
        }
    }

    @Override
    public boolean onMouseDown(Point mousePos, int button) {
        if (button != 0) {
            return false;
        }
        int index = itemAt(mousePos.getX(), mousePos.getY());
        if (index < 0) {
            return false;
        }
        var entry = choices().get(index);
        ButtonSound.playClick();
        entry.onPick().run();
        return true;
    }

    @Override
    public Tooltip getTooltip(int mouseX, int mouseY) {
        int index = itemAt(mouseX, mouseY);
        if (index < 0) {
            return null;
        }
        var tooltip = choices().get(index).tooltip();
        return tooltip.isEmpty() ? null : new Tooltip(tooltip);
    }

    private int itemX(int index) {
        return panelX + PADDING + (index / rows()) * (ITEM_W + GAP);
    }

    private int itemY(int index) {
        return panelY + PADDING + (index % rows()) * (ITEM_H + GAP) + lastColumnYOffset(index);
    }

    private int lastColumnYOffset(int index) {
        var entries = choices().size() % rows();
        if (entries == 0 || index / rows() != columns() - 1) {
            return 0;
        }
        return (rows() - entries) * (ITEM_H + GAP) / 2;
    }

    private boolean isInItem(int mouseX, int mouseY, int index) {
        int x = itemX(index);
        int y = itemY(index);
        return mouseX >= x && mouseX < x + ITEM_W && mouseY >= y && mouseY < y + ITEM_H;
    }

    private int itemAt(int mouseX, int mouseY) {
        for (int i = 0; i < choices().size(); i++) {
            if (isInItem(mouseX, mouseY, i)) {
                return i;
            }
        }
        return -1;
    }

    private static Blitter ae2States(int x, int y, int width, int height) {
        return Blitter.texture(ResourceLocation.parse("ae2:textures/guis/states.png")).src(x, y, width, height);
    }
}
