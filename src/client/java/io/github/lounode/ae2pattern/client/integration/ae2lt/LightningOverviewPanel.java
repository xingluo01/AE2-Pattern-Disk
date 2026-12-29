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
 * 左侧工具栏的展开子面板：挨着锚点按钮弹出，1 按钮宽，子按钮竖排。
 *
 * <p>沿样板转存器输出面配置面板的做法：不把子按钮注册进 {@code WidgetContainer}，由宿主屏幕在
 * 渲染和鼠标分发时转交，面板外区域不被遮挡，面板内点击也不会穿透到下面的槽位。</p>
 */
public final class LightningOverviewPanel {

    private static final int BUTTON_W = 18;
    private static final int BUTTON_H = 20;
    private static final int GAP = 2;
    private static final int PADDING = 3;
    private static final int PANEL_GAP = 5;
    private static final int PANEL_W = BUTTON_W + 2 * PADDING;

    private final Button anchor;
    private final List<Button> buttons = new ArrayList<>();
    private boolean open;

    public LightningOverviewPanel(Button anchor) {
        this.anchor = anchor;
    }

    public void add(Button button) {
        this.buttons.add(button);
    }

    public boolean isOpen() {
        return this.open;
    }

    public void toggle() {
        this.open = !this.open;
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

    private static int panelHeight(int rows) {
        if (rows <= 0) {
            return 0;
        }
        return rows * BUTTON_H + (rows - 1) * GAP + 2 * PADDING + 2;
    }

    private int panelX() {
        int left = this.anchor.getX() - PANEL_GAP - PANEL_W;
        return left >= 0 ? left : this.anchor.getX() + this.anchor.getWidth() + PANEL_GAP;
    }

    private static int panelY(int panelHeight, int anchorY, int screenHeight) {
        return Math.max(0, Math.min(anchorY, screenHeight - panelHeight));
    }

    private Rect2i area(int screenHeight) {
        if (!this.open) {
            return null;
        }
        List<Button> visible = visibleButtons();
        int height = panelHeight(visible.size());
        if (height <= 0) {
            return null;
        }
        int x = panelX();
        int y = panelY(height, this.anchor.getY(), screenHeight);
        return new Rect2i(x - 1, y - 1, PANEL_W + 2, height + 2);
    }

    /**
     * 画出面板并返回当前悬停子按钮的提示行；提示交给宿主屏幕用 AE2 的
     * {@code drawTooltipWithHeader} 画，第二行起才会按 AE2 的样式自动转灰。
     */
    @Nullable
    public List<Component> render(GuiGraphics guiGraphics, int screenHeight,
            int mouseX, int mouseY, float partialTicks) {
        if (!this.open) {
            return null;
        }
        List<Button> visible = visibleButtons();
        int height = panelHeight(visible.size());
        if (height <= 0) {
            return null;
        }
        int x = panelX();
        int y = panelY(height, this.anchor.getY(), screenHeight);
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
    public boolean mouseClicked(double mouseX, double mouseY, int mouseButton, int screenHeight) {
        Rect2i area = area(screenHeight);
        if (area == null || !area.contains((int) mouseX, (int) mouseY)) {
            return false;
        }
        if (mouseButton != GLFW.GLFW_MOUSE_BUTTON_LEFT) {
            return true;
        }
        List<Button> visible = visibleButtons();
        int height = panelHeight(visible.size());
        int x = panelX();
        int y = panelY(height, this.anchor.getY(), screenHeight);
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

    public Rect2i getArea(int screenHeight) {
        return area(screenHeight);
    }
}