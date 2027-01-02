package io.github.lounode.ae2pattern.client.integration.ae2lt;

import java.util.ArrayList;
import java.util.List;

import org.jetbrains.annotations.Nullable;

import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.renderer.Rect2i;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.inventory.Slot;

import guideme.PageAnchor;

import appeng.api.config.LockCraftingMode;
import appeng.api.config.Settings;
import appeng.api.config.YesNo;
import appeng.api.upgrades.Upgrades;
import appeng.client.gui.AEBaseScreen;
import appeng.client.gui.style.Blitter;
import appeng.client.gui.style.ScreenStyle;
import appeng.client.gui.style.StyleManager;
import appeng.client.gui.widgets.SettingToggleButton;
import appeng.client.gui.widgets.ServerSettingToggleButton;
import appeng.client.gui.widgets.ToggleButton;
import appeng.client.gui.widgets.ToolboxPanel;
import appeng.client.gui.widgets.UpgradesPanel;
import appeng.core.localization.GuiText;
import appeng.core.network.ServerboundPacket;
import appeng.core.network.serverbound.ConfigButtonPacket;
import appeng.menu.SlotSemantics;

import net.neoforged.neoforge.network.PacketDistributor;

import io.github.lounode.ae2pattern.client.gui.LockReasonWidget;
import io.github.lounode.ae2pattern.common.menu.pattern.PatternDiskProviderMenu;
import io.github.lounode.ae2pattern.common.logic.ProviderUpgrades;

/**
 * 闪电科技三台供应器共用的屏幕骨架：磁盘槽、返回库存、玩家背包与前身
 * {@code PatternDiskProviderScreen} 相同，只是工具栏交给子类。
 *
 * <p>没有复制那三枚本模组特色按钮（阻挡/倍增/抽取）：本设备只保留闪电科技自己的按钮组。</p>
 */
public abstract class LightningProviderScreen<M extends PatternDiskProviderMenu> extends AEBaseScreen<M> {

    private static final Blitter DISK_SLOT_OVERLAY = Blitter
            .texture(ResourceLocation.parse("ae2_pattern_disk:textures/guis/states.png"))
            .src(240, 16, 16, 16);

    private final SettingToggleButton<LockCraftingMode> lockCraftingModeButton;
    private final ToggleButton showInPatternAccessTerminalButton;
    private final LightningSubButtonColumn subButtonColumn;
    private final LockReasonWidget lockReason;
    /** 左侧工具栏第一列的首枚按钮：第二列常驻按钮靠它定位，构造期由 {@link #addToolbarButton} 记下。 */
    @Nullable
    private Button leftToolbarAnchor;

    protected LightningProviderScreen(M menu, Inventory playerInventory, Component title) {
        this(menu, playerInventory, title,
                StyleManager.loadStyleDoc("/screens/ae2_pattern_disk/pattern_disk_provider.json"));
    }

    protected LightningProviderScreen(M menu, Inventory playerInventory, Component title, ScreenStyle style) {
        super(menu, playerInventory, title, style);

        if (menu.getToolbox().isPresent()) {
            this.widgets.add("toolbox", new ToolboxPanel(style, menu.getToolbox().getName()));
        }

        this.lockCraftingModeButton = new ServerSettingToggleButton<>(Settings.LOCK_CRAFTING_MODE,
                LockCraftingMode.NONE);

        this.showInPatternAccessTerminalButton = new ToggleButton(
                appeng.client.gui.Icon.PATTERN_ACCESS_SHOW,
                appeng.client.gui.Icon.PATTERN_ACCESS_HIDE,
                GuiText.PatternAccessTerminal.text(),
                GuiText.PatternAccessTerminalHint.text(),
                btn -> selectNextPatternProviderMode());

        this.subButtonColumn = new LightningSubButtonColumn();

        this.widgets.addOpenPriorityButton();

        this.lockReason = new LockReasonWidget(menu);
        this.widgets.add("lockReason", this.lockReason);

        var upgradeSlots = menu.getSlots(SlotSemantics.UPGRADE);
        if (!upgradeSlots.isEmpty()) {
            this.widgets.add("upgrades", new UpgradesPanel(upgradeSlots, this::getCompatibleUpgrades));
        }
    }

    /** 子类在这里挂闪电科技的按钮，最后调用 {@link #addCommonToolbarButtons()}。 */
    protected abstract void addLightningToolbar();

    /** 加到左侧工具栏第一列，并记住首枚按钮给第二列定位。 */
    protected final <B extends Button> B addToolbarButton(B button) {
        if (this.leftToolbarAnchor == null) {
            this.leftToolbarAnchor = button;
        }
        return this.addToLeftToolbar(button);
    }

    /** 加到左侧工具栏第二列：常驻浮在第一列左边，不需要展开开关。 */
    protected final void addSubButton(Button button) {
        this.subButtonColumn.add(button);
    }

    /** 样板磁盘供应器的左侧工具栏以此收尾：通用锁定与终端显示按钮排在设备专属按钮之后。 */
    protected final void addCommonToolbarButtons() {
        this.addToolbarButton(this.lockCraftingModeButton);
        this.addToolbarButton(this.showInPatternAccessTerminalButton);
    }

    protected List<Component> getCompatibleUpgrades() {
        var lines = new ArrayList<Component>();
        var upgrades = ProviderUpgrades.upgradesOf(menu.getProvider());
        if (upgrades != null) {
            lines.add(GuiText.CompatibleUpgrades.text());
            lines.addAll(Upgrades.getTooltipLinesForMachine(upgrades.getUpgradableItem()));
        }
        return lines;
    }

    /** 子类各自指向自己的指南页：过载与封包不再共用普通供应器页。 */
    @Override
    protected abstract PageAnchor getHelpTopic();

    @Override
    public void renderSlot(GuiGraphics guiGraphics, Slot slot) {
        if (slot instanceof PatternDiskProviderMenu.DiskSlot diskSlot && diskSlot.getItem().isEmpty()) {
            DISK_SLOT_OVERLAY.dest(diskSlot.x, diskSlot.y).zOffset(20).blit(guiGraphics);
        }
        super.renderSlot(guiGraphics, slot);
    }

    @Override
    protected void updateBeforeRender() {
        super.updateBeforeRender();
        this.lockCraftingModeButton.set(this.menu.getLockCraftingMode());
        this.showInPatternAccessTerminalButton.setState(this.menu.getShowInAccessTerminal() == YesNo.YES);
        this.lockReason.setVisible(this.menu.getLockCraftingMode() != LockCraftingMode.NONE);
    }

    @Override
    public void render(GuiGraphics guiGraphics, int mouseX, int mouseY, float partialTicks) {
        super.render(guiGraphics, mouseX, mouseY, partialTicks);
        var anchor = this.leftToolbarAnchor;
        if (anchor == null) {
            return;
        }
        List<Component> tooltip = this.subButtonColumn.render(guiGraphics, anchor.getX(), this.topPos, this.height,
                mouseX, mouseY, partialTicks);
        if (tooltip != null && !tooltip.isEmpty()) {
            this.drawTooltipWithHeader(guiGraphics, mouseX, mouseY, tooltip);
        }
    }

    @Override
    public boolean mouseClicked(double mouseX, double mouseY, int button) {
        var anchor = this.leftToolbarAnchor;
        if (anchor != null && this.subButtonColumn.mouseClicked(mouseX, mouseY, button,
                anchor.getX(), this.topPos, this.height)) {
            return true;
        }
        return super.mouseClicked(mouseX, mouseY, button);
    }

    @Override
    public List<Rect2i> getExclusionZones() {
        var zones = super.getExclusionZones();
        var anchor = this.leftToolbarAnchor;
        if (anchor != null) {
            var columnArea = this.subButtonColumn.getArea(anchor.getX(), this.topPos, this.height);
            if (columnArea != null) {
                zones.add(columnArea);
            }
        }
        return zones;
    }

    private void selectNextPatternProviderMode() {
        final boolean backwards = isHandlingRightClick();
        ServerboundPacket message = new ConfigButtonPacket(Settings.PATTERN_ACCESS_TERMINAL, backwards);
        PacketDistributor.sendToServer(message);
    }

    /** 子类按钮要发包时共用。 */
    protected void sendMenuAction(String name, @Nullable String json) {
        PacketDistributor.sendToServer(new appeng.core.network.serverbound.GuiActionPacket(
                this.menu.containerId, name, json));
    }
}