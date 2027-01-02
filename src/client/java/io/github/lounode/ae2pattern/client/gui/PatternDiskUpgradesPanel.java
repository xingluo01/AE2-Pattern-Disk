package io.github.lounode.ae2pattern.client.gui;

import java.util.ArrayList;
import java.util.List;
import java.util.function.Consumer;
import java.util.function.Supplier;

import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.AbstractWidget;
import net.minecraft.client.renderer.Rect2i;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.inventory.Slot;

import appeng.api.upgrades.IUpgradeInventory;
import appeng.api.upgrades.Upgrades;
import appeng.client.Point;
import appeng.client.gui.AEBaseScreen;
import appeng.client.gui.ICompositeWidget;
import appeng.client.gui.Rects;
import appeng.client.gui.Tooltip;
import appeng.client.gui.WidgetContainer;
import appeng.client.gui.style.Blitter;
import appeng.client.gui.widgets.Scrollbar;
import appeng.core.localization.GuiText;
import appeng.menu.slot.AppEngSlot;

/**
 * 本模组自己的滚动升级槽面板：只引用 AE2WTLib 滚动升级槽的纹理资源，按同一套坐标口径自绘。
 *
 * <p>上游面板把列表首槽硬编码成奇点槽；面板版的两个样板磁盘终端与样板转存器只需要 4 个真实升级槽，
 * 所以重写一份，不声明奇点槽，也不依赖上游面板类。样板磁盘终端同时显示 2 槽，样板转存器显示 3 槽。</p>
 */
public final class PatternDiskUpgradesPanel implements ICompositeWidget {

    private static final int SLOT_SIZE = 18;
    private static final int PADDING = 5;
    private static final int SCROLLBAR_WIDTH = 5;

    /** 样板转存器默认同时显示的槽位数：4 个升级槽滚 3 个。 */
    public static final int DEFAULT_VISIBLE_ROWS = 3;

    /** 面板版样板磁盘终端同时显示的槽位数：4 个升级槽滚 2 个。 */
    public static final int TERMINAL_VISIBLE_ROWS = 2;

    // AE2WTLib 的滚动升级槽底图：ae2:textures/wtlib/guis/icons.png（128×128）
    private static final Blitter FIXED_TOP = wtlibIcon(77, 62, 23, 23);
    private static final Blitter FIXED_MIDDLE = wtlibIcon(77, 85, 23, 18);
    private static final Blitter FIXED_BOTTOM = wtlibIcon(77, 103, 23, 25);
    private static final Blitter SCROLLING_TOP = wtlibIcon(48, 62, 29, 23);
    private static final Blitter SCROLLING_MIDDLE = wtlibIcon(48, 85, 29, 18);
    private static final Blitter SCROLLING_BOTTOM = wtlibIcon(48, 103, 29, 25);

    private final List<Slot> slots;
    private final Supplier<IUpgradeInventory> upgrades;

    private Point screenOrigin = Point.ZERO;
    private int x;
    private int y;
    private int maxRows = DEFAULT_VISIBLE_ROWS;

    private final Scrollbar scrollbar;
    private final List<Component> tooltips;

    private static Blitter wtlibIcon(int x, int y, int width, int height) {
        return Blitter.texture(ResourceLocation.parse("ae2:textures/wtlib/guis/icons.png"), 128, 128)
                .src(x, y, width, height);
    }

    public PatternDiskUpgradesPanel(List<Slot> upgradeSlots, Supplier<IUpgradeInventory> upgrades,
            WidgetContainer widgets) {
        this.slots = new ArrayList<>(upgradeSlots);
        this.upgrades = upgrades;

        var upgradableItem = upgrades.get().getUpgradableItem();
        this.tooltips = upgradableItem != null
                ? new ArrayList<>(Upgrades.getTooltipLinesForMachine(upgradableItem))
                : new ArrayList<>();
        this.tooltips.add(0, GuiText.CompatibleUpgrades.text());

        this.scrollbar = widgets.addScrollBar("upgradeScrollbar", Scrollbar.SMALL);
        this.scrollbar.setCaptureMouseWheel(false);
        setMaxRows(DEFAULT_VISIBLE_ROWS);
    }

    public void setMaxRows(int maxRows) {
        this.maxRows = Math.max(1, maxRows);
        updateScrollbar();
        this.scrollbar.setHeight(Math.max(0, visibleSlotCount() * SLOT_SIZE - 2));
    }

    private int upgradeSlotCount() {
        int count = 0;
        for (Slot slot : this.slots) {
            if (slot instanceof AppEngSlot) {
                count++;
            }
        }
        return count;
    }

    private int visibleSlotCount() {
        return Math.min(this.maxRows, upgradeSlotCount());
    }

    private boolean scrolling() {
        return upgradeSlotCount() > this.maxRows;
    }

    private void updateScrollbar() {
        this.scrollbar.setRange(0, Math.max(0, upgradeSlotCount() - visibleSlotCount()), 1);
        this.scrollbar.setVisible(scrolling());
    }

    @Override
    public void setPosition(Point position) {
        this.x = position.getX();
        this.y = position.getY();
    }

    @Override
    public void setSize(int width, int height) {
    }

    @Override
    public Rect2i getBounds() {
        int width = 28 + (scrolling() ? SCROLLBAR_WIDTH : 0);
        int height = 10 + visibleSlotCount() * SLOT_SIZE;
        return new Rect2i(this.x, this.y, width, height);
    }

    @Override
    public void populateScreen(Consumer<AbstractWidget> addWidget, Rect2i bounds, AEBaseScreen<?> screen) {
        this.screenOrigin = Point.fromTopLeft(bounds);
    }

    @Override
    public void updateBeforeRender() {
        int slotX = this.x;
        int slotY = this.y + PADDING;
        int scroll = this.scrollbar.getCurrentScroll();
        updateScrollbar();

        int index = 0;
        for (Slot slot : this.slots) {
            if (!(slot instanceof AppEngSlot appEngSlot)) {
                continue;
            }
            boolean visible = index >= scroll && index < scroll + this.maxRows;
            appEngSlot.setSlotEnabled(visible);
            index++;
            if (!appEngSlot.isActive()) {
                continue;
            }
            appEngSlot.x = slotX + 1;
            appEngSlot.y = slotY + 1;
            slotY += SLOT_SIZE;
        }
    }

    @Override
    public void drawBackgroundLayer(GuiGraphics guiGraphics, Rect2i screenBounds, Point mouse) {
        int visible = visibleSlotCount();
        if (visible <= 0) {
            return;
        }
        int originX = this.screenOrigin.getX() + this.x;
        int originY = this.screenOrigin.getY() + this.y + PADDING;
        boolean scroll = scrolling();
        Blitter top = scroll ? SCROLLING_TOP : FIXED_TOP;
        Blitter middle = scroll ? SCROLLING_MIDDLE : FIXED_MIDDLE;
        Blitter bottom = scroll ? SCROLLING_BOTTOM : FIXED_BOTTOM;

        top.dest(originX, originY - PADDING).blit(guiGraphics);
        for (int row = 1; row < visible - 1; row++) {
            middle.dest(originX, originY + row * SLOT_SIZE).blit(guiGraphics);
        }
        bottom.dest(originX, originY + (visible - 1) * SLOT_SIZE).blit(guiGraphics);
    }

    @Override
    public void addExclusionZones(List<Rect2i> exclusionZones, Rect2i screenBounds) {
        exclusionZones.add(Rects.expand(
                Rects.move(getBounds(), screenBounds.getX(), screenBounds.getY()), 2));
    }

    @Override
    public Tooltip getTooltip(int mouseX, int mouseY) {
        if (upgradeSlotCount() == 0) {
            return null;
        }
        return new Tooltip(this.tooltips);
    }

    @Override
    public boolean onMouseWheel(Point mousePos, double delta) {
        return this.scrollbar.onMouseWheel(mousePos, delta);
    }
}
