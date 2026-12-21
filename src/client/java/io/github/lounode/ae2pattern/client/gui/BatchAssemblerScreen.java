package io.github.lounode.ae2pattern.client.gui;

import java.util.ArrayList;
import java.util.List;

import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.inventory.ClickType;
import net.minecraft.world.inventory.Slot;

import org.jetbrains.annotations.Nullable;

import appeng.client.gui.Icon;
import appeng.client.gui.implementations.UpgradeableScreen;
import appeng.client.gui.style.Blitter;
import appeng.client.gui.style.StyleManager;
import appeng.client.gui.widgets.IconButton;
import appeng.menu.slot.AppEngSlot;

import io.github.lounode.ae2pattern.AEPatternRegistries;
import io.github.lounode.ae2pattern.common.block.entity.BatchAssemblerBlockEntity;
import io.github.lounode.ae2pattern.common.menu.assembler.BatchAssemblerMenu;

/**
 * Screen of the batch molecular assembler. The layout mirrors the pattern disk provider: pattern disk
 * slots on the top row, cell (buffer) slots on the bottom row. Left toolbar holds the return-to-buffer
 * button and the batch-delay mode toggle.
 */
public class BatchAssemblerScreen extends UpgradeableScreen<BatchAssemblerMenu> {

    private static final ResourceLocation STATES = ResourceLocation
            .parse("ae2_pattern_disk:textures/guis/states.png");

    // 空槽覆盖层：states.png (240,16,16,16) 样板磁盘槽（与ME样板磁盘供应器同款）、(240,48,16,16) 缓存栏槽
    private static final Blitter DISK_SLOT_OVERLAY = Blitter.texture(STATES).src(240, 16, 16, 16);
    private static final Blitter CELL_SLOT_OVERLAY = Blitter.texture(STATES).src(240, 48, 16, 16);

    // states.png (0,48,16,16) 退回缓存图标：存入按钮 (0,32) 的下方
    private static final Blitter RETURN_TO_BUFFER = Blitter.texture(STATES).src(0, 48, 16, 16);

    // states.png (32,32,16,16) 标准 / (48,32,16,16) 极速，紧邻存入、复写图标右侧
    private static final Blitter MODE_STANDARD = Blitter.texture(STATES).src(32, 32, 16, 16);
    private static final Blitter MODE_FAST = Blitter.texture(STATES).src(48, 32, 16, 16);

    // 与ME样板转存器同款切换按钮背景：常态 / 光标选中
    private static final Blitter BG_MODE_NORMAL = Blitter.texture(STATES).src(208, 224, 18, 20);
    private static final Blitter BG_MODE_HOVER = Blitter.texture(STATES).src(226, 224, 18, 20);

    private final StatesToggleButton batchModeButton;
    private final List<Button> cellConfigButtons = new ArrayList<>();

    public BatchAssemblerScreen(BatchAssemblerMenu menu, Inventory playerInventory, Component title) {
        super(menu, playerInventory, title,
                StyleManager.loadStyleDoc("/screens/ae2_pattern_disk/batch_molecular_assembler.json"));

        var returnButton = new StatesToggleButton(RETURN_TO_BUFFER, RETURN_TO_BUFFER,
                state -> menu.cancelCraft());
        returnButton.setBackground(BG_MODE_NORMAL, BG_MODE_HOVER);
        List<Component> cancelTooltip = List.of(
                Component.translatable("gui.ae2_pattern_disk.batch_assembler.cancel"),
                Component.translatable("gui.ae2_pattern_disk.batch_assembler.cancel_desc"));
        returnButton.setTooltipOn(cancelTooltip);
        returnButton.setTooltipOff(cancelTooltip);
        addToLeftToolbar(returnButton);

        // 状态为 true 时显示极速图标，与 fastBatchMode 语义一一对应
        this.batchModeButton = new StatesToggleButton(MODE_FAST, MODE_STANDARD, menu::setFastBatchMode);
        this.batchModeButton.setBackground(BG_MODE_NORMAL, BG_MODE_HOVER);
        this.batchModeButton.setState(menu.isFastBatchMode());
        this.batchModeButton.setTooltipOn(List.of(
                Component.translatable("gui.ae2_pattern_disk.batch_assembler.batch_mode.fast")));
        this.batchModeButton.setTooltipOff(List.of(
                Component.translatable("gui.ae2_pattern_disk.batch_assembler.batch_mode.standard")));
        addToLeftToolbar(this.batchModeButton);

        // 样板优先级（AE2 自带的那个界面）：本机是「供应器 + 装配室」的混合体，这枚按钮改的是它作为供
        // 应器那一面的优先级——同一条产物的多条样板里优先用谁的。真正的生效点在
        // BatchAssemblerBlockEntity.getPatternPriority()。
        // 注意：这枚按钮是照 id 从屏幕样式文档里取控件的（WidgetContainer.add("openPriority") →
        // ScreenStyle.getWidget），样式里少了 widgets.openPriority 就会在构造期抛 IllegalStateException，
        // 表现为打开 GUI 时客户端直接断连。动这行就同步动 batch_molecular_assembler.json。
        widgets.addOpenPriorityButton();

        // 每个存储元件槽正上方的齿轮按钮：照 ME 接口的「设置库存量」按钮布局与纹理（Icon.COG），
        // 点击打开该槽位的优先级与请求来源配置。槽位为空时隐藏，与 ME 接口同款做法。
        for (int i = 0; i < BatchAssemblerBlockEntity.CELL_SLOTS; i++) {
            int index = i;
            var button = new CellConfigButton(b -> {
                var slots = getMenu().getSlots(AEPatternRegistries.BATCH_CELL);
                if (index < slots.size()) {
                    getMenu().requestCellConfig(slots.get(index));
                }
            });
            button.setDisableBackground(true);
            button.setMessage(Component.translatable("gui.ae2_pattern_disk.batch_assembler.cell_config"));
            widgets.add("cellConfig" + (i + 1), button);
            cellConfigButtons.add(button);
        }
    }

    /**
     * 右键点击存储元件槽打开该槽位的优先级与请求来源配置界面；左键行为保持原样。
     */
    @Override
    protected void slotClicked(@Nullable Slot slot, int slotId, int mouseButton, ClickType type) {
        if (mouseButton == 1 && type == ClickType.PICKUP && slot != null && getMenu().requestCellConfig(slot)) {
            return;
        }
        super.slotClicked(slot, slotId, mouseButton, type);
    }

    @Override
    protected void updateBeforeRender() {
        super.updateBeforeRender();
        // GuiSync 值回读：点击后服务端切换模式，图标/tooltip 随之刷新（与ME样板转存器同款做法）
        this.batchModeButton.setState(getMenu().isFastBatchMode());

        // 只为装有存储元件的槽位显示齿轮按钮，空槽不显示（照 ME 接口）。
        var cellSlots = getMenu().getSlots(AEPatternRegistries.BATCH_CELL);
        for (int i = 0; i < cellConfigButtons.size(); i++) {
            cellConfigButtons.get(i).visible = i < cellSlots.size() && !cellSlots.get(i).getItem().isEmpty();
        }
    }

    @Override
    public void renderSlot(GuiGraphics guiGraphics, Slot slot) {
        // 空槽时按槽位身份绘制自定义覆盖层（样板磁盘 / 缓存栏），与底图槽井风格统一
        if (slot instanceof AppEngSlot appEngSlot && appEngSlot.getItem().isEmpty()) {
            var host = getMenu().getHost();
            var inv = appEngSlot.getInventory();
            if (inv == host.getDiskInventory()) {
                DISK_SLOT_OVERLAY.dest(slot.x, slot.y).zOffset(20).blit(guiGraphics);
            } else if (inv == host.getCellInventory()) {
                CELL_SLOT_OVERLAY.dest(slot.x, slot.y).zOffset(20).blit(guiGraphics);
            }
        }
        super.renderSlot(guiGraphics, slot);
    }

    /** 与 ME 接口 {@code SetAmountButton} 同款：悬停高亮齿轮，无按钮背景。 */
    private static final class CellConfigButton extends IconButton {
        private CellConfigButton(Button.OnPress onPress) {
            super(onPress);
        }

        @Override
        protected Icon getIcon() {
            return isHoveredOrFocused() ? Icon.COG : Icon.COG_DISABLED;
        }
    }
}
