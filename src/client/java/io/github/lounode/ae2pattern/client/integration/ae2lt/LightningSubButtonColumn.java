package io.github.lounode.ae2pattern.client.integration.ae2lt;

import java.util.ArrayList;
import java.util.List;

import org.jetbrains.annotations.Nullable;
import org.lwjgl.glfw.GLFW;

import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.renderer.Rect2i;
import net.minecraft.network.chat.Component;

import appeng.client.gui.style.BackgroundGenerator;
import appeng.client.gui.widgets.ITooltip;

/**
 * 闪电科技供应器左侧工具栏的第二列按钮：不需要展开开关，常驻浮在第一列左侧。
 *
 * <p>子按钮不注册进 {@code WidgetContainer}，由宿主屏幕在渲染与鼠标分发时转交，面板外区域不被遮挡，
 * 面板内点击也不会穿透到下面的槽位。整列顶部对齐界面顶部：第一枚按钮与左侧工具栏首钮同高。</p>
 */
public final class LightningSubButtonColumn {

    private static final int BUTTON_W = 18;
    private static final int BUTTON_H = 20;
    private static final int GAP = 2;
    private static final int PADDING = 3;
    private static final int PANEL_GAP = 5;
    private static final int PANEL_W = BUTTON_W + 2 * PADDING;
    /** 左侧工具栏按钮（AE2 IconButton）的宽度，仅用于面板贴近屏幕左缘时翻转方向的兜底。 */
    private static final int TOOLBAR_BUTTON_W = 16;

    private final List<Button> buttons = new ArrayList<>();

    public void add(Button button) {
        this.buttons.add(button);
    }

    private List<Button> visibleButtons() {
        List<Button> visible = new ArrayList<>(this.buttons.size());
        for (Button button : this.buttons) {
            if (button.visible) {
                visible.add(button);
            }
        }
        return visible;
    }

    private static int columnHeight(int rows) {
        if (rows <= 0) {
            return 0;
        }
        return rows * BUTTON_H + (rows - 1) * GAP + 2 * PADDING + 2;
    }

    private static int columnX(int toolbarButtonX) {
        int left = toolbarButtonX - PANEL_GAP - PANEL_W;
        return left >= 0 ? left : toolbarButtonX + TOOLBAR_BUTTON_W + PANEL_GAP;
    }

    /**
     * 顶部对齐界面顶部的其他部件：面板顶边贴 GUI 顶边，第一枚按钮落在 {@code topPos + PADDING}，
     * 与左侧工具栏首钮同高。只有窗口矮到装不下时才上移，避免溢出屏幕。
     */
    private static int columnY(int topPos, int height, int screenHeight) {
        return Math.max(0, Math.min(topPos, screenHeight - height));
    }

    private Rect2i area(int toolbarButtonX, int topPos, int screenHeight) {
        List<Button> visible = visibleButtons();
        int height = columnHeight(visible.size());
        if (height <= 0) {
            return null;
        }
        int x = columnX(toolbarButtonX);
        int y = columnY(topPos, height, screenHeight);
        return new Rect2i(x - 1, y - 1, PANEL_W + 2, height + 2);
    }

    /**
     * 画出常驻列并返回当前悬停子按钮的提示行；提示交给宿主屏幕用 AE2 的
     * {@code drawTooltipWithHeader} 画，第二行起才会按 AE2 的样式自动转灰。
     */
    @Nullable
    public List<Component> render(GuiGraphics guiGraphics, int toolbarButtonX, int topPos, int screenHeight,
            int mouseX, int mouseY, float partialTicks) {
        List<Button> visible = visibleButtons();
        int height = columnHeight(visible.size());
        if (height <= 0) {
            return null;
        }
        int x = columnX(toolbarButtonX);
        int y = columnY(topPos, height, screenHeight);
        BackgroundGenerator.draw(PANEL_W, height, guiGraphics, x, y);

        List<Component> hoveredTooltip = null;
        for (int row = 0; row < visible.size(); row++) {
            Button button = visible.get(row);
            button.setX(x + PADDING + 1);
            button.setY(y + PADDING + row * (BUTTON_H + GAP));
            button.render(guiGraphics, mouseX, mouseY, partialTicks);
            boolean hovered = mouseX >= button.getX() - 1 && mouseX < button.getX() + BUTTON_W - 1
                    && mouseY >= button.getY() && mouseY < button.getY() + BUTTON_H;
            if (hovered && button instanceof ITooltip tooltip && tooltip.isTooltipAreaVisible()) {
                hoveredTooltip = tooltip.getTooltipMessage();
            }
        }
        return hoveredTooltip;
    }

    /** 返回 true 表示本次点击已被面板消费（含面板内空白处）。 */
    public boolean mouseClicked(double mouseX, double mouseY, int mouseButton,
            int toolbarButtonX, int topPos, int screenHeight) {
        Rect2i area = area(toolbarButtonX, topPos, screenHeight);
        if (area == null || !area.contains((int) mouseX, (int) mouseY)) {
            return false;
        }
        if (mouseButton != GLFW.GLFW_MOUSE_BUTTON_LEFT) {
            return true;
        }
        List<Button> visible = visibleButtons();
        int height = columnHeight(visible.size());
        int x = columnX(toolbarButtonX);
        int y = columnY(topPos, height, screenHeight);
        for (int row = 0; row < visible.size(); row++) {
            Button button = visible.get(row);
            button.setX(x + PADDING + 1);
            button.setY(y + PADDING + row * (BUTTON_H + GAP));
        }
        for (Button button : visible) {
            if (button.isMouseOver(mouseX, mouseY)) {
                button.mouseClicked(mouseX, mouseY, mouseButton);
                return true;
            }
        }
        return true;
    }

    @Nullable
    public Rect2i getArea(int toolbarButtonX, int topPos, int screenHeight) {
        return area(toolbarButtonX, topPos, screenHeight);
    }
}
