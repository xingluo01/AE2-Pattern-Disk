package io.github.lounode.ae2pattern.client.integration.neoecoae;

import java.util.ArrayList;
import java.util.List;

import org.jetbrains.annotations.Nullable;

import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.inventory.Slot;

import appeng.api.config.LockCraftingMode;
import appeng.api.config.Settings;
import appeng.api.config.YesNo;
import appeng.client.gui.AEBaseScreen;
import appeng.client.gui.Icon;
import appeng.client.gui.style.Blitter;
import appeng.client.gui.style.ScreenStyle;
import appeng.client.gui.widgets.ServerSettingToggleButton;
import appeng.client.gui.widgets.SettingToggleButton;
import appeng.client.gui.widgets.ToggleButton;
import appeng.client.gui.widgets.ToolboxPanel;
import appeng.core.localization.GuiText;
import appeng.core.network.ServerboundPacket;
import appeng.core.network.serverbound.ConfigButtonPacket;
import appeng.core.network.serverbound.GuiActionPacket;

import net.neoforged.neoforge.network.PacketDistributor;

import io.github.lounode.ae2pattern.client.gui.LockReasonWidget;
import io.github.lounode.ae2pattern.client.gui.StatesIconButton;
import io.github.lounode.ae2pattern.common.logic.ProviderBlockingMode;
import io.github.lounode.ae2pattern.integration.neoecoae.EcoLargePatternDiskBusMenu;

/**
 * 大型集成工作站智能样板磁盘总线的界面。
 *
 * <p>不继承 AE2 的 {@code PatternProviderScreen}：第三方（ExtendedAE Plus、Data Energistics）
 * 向那个类注入了倍增/高级阻挡按钮或升级面板。本类直接基于 {@link AEBaseScreen}，只保留本模组需要的
 * 左侧按钮：三档阻挡（含本模组的智能阻挡）、合成锁定、样板访问终端可见性与优先级。</p>
 */
public final class EcoLargePatternDiskBusScreen extends AEBaseScreen<EcoLargePatternDiskBusMenu> {

    private final StatesIconButton blockingModeButton;
    private final SettingToggleButton<LockCraftingMode> lockCraftingModeButton;
    private final ToggleButton showInPatternAccessTerminalButton;
    private final LockReasonWidget lockReason;

    /** 阻挡模式按钮：前两档沿用 AE2 的阻挡图标，智能阻挡用本模组 states.png (48,48,16,16)。 */
    private static final Blitter SMART_BLOCKING_ICON = Blitter
            .texture(ResourceLocation.parse("ae2_pattern_disk:textures/guis/states.png"))
            .src(48, 48, 16, 16);
    private static final Blitter BUTTON_BG_NORMAL = Blitter
            .texture(ResourceLocation.parse("ae2_pattern_disk:textures/guis/states.png"))
            .src(208, 224, 18, 20);
    private static final Blitter BUTTON_BG_HOVER = Blitter
            .texture(ResourceLocation.parse("ae2_pattern_disk:textures/guis/states.png"))
            .src(226, 224, 18, 20);

    public EcoLargePatternDiskBusScreen(EcoLargePatternDiskBusMenu menu, Inventory playerInventory, Component title,
            ScreenStyle style) {
        super(menu, playerInventory, title, style);

        // 网络工具面板：玩家物品栏里带着网络工具时才出现；槽位与面板位置由界面 JSON 的 toolbox 定义。
        if (menu.getToolbox().isPresent()) {
            this.widgets.add("toolbox", new ToolboxPanel(style, menu.getToolbox().getName()));
        }

        this.blockingModeButton = new StatesIconButton(() -> switch (this.menu.getProviderBlockingMode()) {
            case DEFAULT -> Icon.BLOCKING_MODE_NO.getBlitter();
            case ALL -> Icon.BLOCKING_MODE_YES.getBlitter();
            case SMART -> SMART_BLOCKING_ICON;
        }, btn -> sendAction("cycleProviderBlocking", null));
        this.blockingModeButton.setBackground(BUTTON_BG_NORMAL, BUTTON_BG_HOVER);
        this.blockingModeButton.setTooltip(blockingTooltip());
        this.addToLeftToolbar(this.blockingModeButton);

        this.lockCraftingModeButton = new ServerSettingToggleButton<>(Settings.LOCK_CRAFTING_MODE,
                LockCraftingMode.NONE);
        this.addToLeftToolbar(this.lockCraftingModeButton);

        this.showInPatternAccessTerminalButton = new ToggleButton(
                Icon.PATTERN_ACCESS_SHOW,
                Icon.PATTERN_ACCESS_HIDE,
                GuiText.PatternAccessTerminal.text(),
                GuiText.PatternAccessTerminalHint.text(),
                btn -> selectNextPatternProviderMode());
        this.addToLeftToolbar(this.showInPatternAccessTerminalButton);

        this.widgets.addOpenPriorityButton();

        this.lockReason = new LockReasonWidget(menu);
        this.widgets.add("lockReason", this.lockReason);
    }

    @Override
    public void renderSlot(GuiGraphics guiGraphics, Slot slot) {
        EcoPatternDiskBusScreen.renderDiskSlotOverlay(guiGraphics, menu, slot);
        super.renderSlot(guiGraphics, slot);
    }

    @Override
    protected void updateBeforeRender() {
        super.updateBeforeRender();
        this.blockingModeButton.setTooltip(blockingTooltip());
        this.lockCraftingModeButton.set(this.menu.getLockCraftingMode());
        this.showInPatternAccessTerminalButton.setState(this.menu.getShowInAccessTerminal() == YesNo.YES);
        this.lockReason.setVisible(this.menu.getLockCraftingMode() != LockCraftingMode.NONE);
    }

    private List<Component> blockingTooltip() {
        var lines = new ArrayList<Component>();
        lines.add(Component.translatable("gui.ae2_pattern_disk.provider.blocking"));
        lines.add(switch (this.menu.getProviderBlockingMode()) {
            case DEFAULT -> Component.translatable("gui.ae2_pattern_disk.provider.blocking.default");
            case ALL -> Component.translatable("gui.ae2_pattern_disk.provider.blocking.all");
            case SMART -> Component.translatable("gui.ae2_pattern_disk.provider.blocking.smart");
        });
        return lines;
    }

    private void sendAction(String name, @Nullable String json) {
        PacketDistributor.sendToServer(new GuiActionPacket(this.menu.containerId, name, json));
    }

    private void selectNextPatternProviderMode() {
        final boolean backwards = isHandlingRightClick();
        ServerboundPacket message = new ConfigButtonPacket(Settings.PATTERN_ACCESS_TERMINAL, backwards);
        PacketDistributor.sendToServer(message);
    }
}
