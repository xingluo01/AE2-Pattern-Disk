package io.github.lounode.ae2pattern.client.gui;

import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Inventory;

import appeng.api.config.CpuSelectionMode;
import appeng.api.config.Settings;
import appeng.client.gui.AEBaseScreen;
import appeng.client.gui.NumberEntryType;
import appeng.client.gui.implementations.AESubScreen;
import appeng.client.gui.style.ScreenStyle;
import appeng.client.gui.widgets.NumberEntryWidget;
import appeng.client.gui.widgets.SettingToggleButton;

import io.github.lounode.ae2pattern.common.menu.assembler.BatchCellConfigMenu;

/**
 * 单个存储元件的配置界面：复用 AE2 优先级界面的数字输入框，左侧工具栏追加一个 AE2 合成 CPU 同款的
 * 三态请求来源切换按钮（只玩家 / 只自动化 / 不限）。
 */
public class BatchCellConfigScreen extends AEBaseScreen<BatchCellConfigMenu> {

    private final NumberEntryWidget priority;
    private final SettingToggleButton<CpuSelectionMode> selectionModeButton;

    public BatchCellConfigScreen(BatchCellConfigMenu menu, Inventory playerInventory, Component title,
            ScreenStyle style) {
        super(menu, playerInventory, title, style);

        AESubScreen.addBackButton(menu, "back", widgets);

        this.priority = widgets.addNumberEntryWidget("priority", NumberEntryType.UNITLESS);
        this.priority.setTextFieldStyle(style.getWidget("priorityInput"));
        this.priority.setMinValue(Integer.MIN_VALUE);
        this.priority.setLongValue(menu.priorityValue);
        this.priority.setOnChange(this::savePriority);
        this.priority.setOnConfirm(() -> {
            savePriority();
            AESubScreen.goBack();
        });

        // 与 AE2 CraftingCPUScreen 同款的三态切换按钮；图标与提示文字由 AE2 的 Settings.CPU_SELECTION_MODE 注册。
        this.selectionModeButton = new SettingToggleButton<>(Settings.CPU_SELECTION_MODE, menu.getSelectionMode(),
                (button, backwards) -> menu.cycleSelectionMode());
        addToLeftToolbar(this.selectionModeButton);
    }

    private void savePriority() {
        priority.getIntValue().ifPresent(menu::setPriority);
    }

    @Override
    protected void updateBeforeRender() {
        super.updateBeforeRender();
        this.selectionModeButton.set(getMenu().getSelectionMode());
    }
}