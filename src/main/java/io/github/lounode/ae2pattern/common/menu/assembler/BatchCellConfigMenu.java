package io.github.lounode.ae2pattern.common.menu.assembler;

import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.player.Inventory;

import appeng.api.config.CpuSelectionMode;
import appeng.api.storage.ISubMenuHost;
import appeng.menu.AEBaseMenu;
import appeng.menu.ISubMenu;
import appeng.menu.guisync.GuiSync;
import appeng.menu.implementations.MenuTypeBuilder;

import io.github.lounode.ae2pattern.common.block.entity.BatchAssemblerBlockEntity;

/**
 * 单个存储元件的配置菜单：复用 AE2 优先级界面的数字输入，再加一个与合成 CPU 同款的三态请求来源开关。
 *
 * <p>一次只编辑一个元件槽；槽位号在打开前暂存在方块实体里，由本菜单的服务端构造器取走并同步给客户端。
 * 优先级与来源改动直接写回方块实体的 {@code CellSlotSettings} 并立刻落盘。</p>
 */
public class BatchCellConfigMenu extends AEBaseMenu implements ISubMenu {

    public static final net.minecraft.world.inventory.MenuType<BatchCellConfigMenu> TYPE = MenuTypeBuilder
            .create(BatchCellConfigMenu::new, BatchAssemblerBlockEntity.class)
            .buildUnregistered(ResourceLocation.parse("ae2_pattern_disk:batch_cell_config"));

    private final BatchAssemblerBlockEntity host;

    @GuiSync(1)
    public int cellIndex;

    @GuiSync(2)
    public int priorityValue;

    @GuiSync(3)
    public int selectionModeOrdinal;

    public BatchCellConfigMenu(int id, Inventory playerInventory, BatchAssemblerBlockEntity host) {
        super(TYPE, id, playerInventory, host);
        this.host = host;

        registerClientAction("set_priority", Integer.class, this::setPriority);
        registerClientAction("cycle_mode", this::cycleSelectionMode);

        if (isServerSide()) {
            cellIndex = host.consumePendingCellConfigSlot();
            refreshFromHost();
        }
    }

    private void refreshFromHost() {
        priorityValue = host.getCellPriority(cellIndex);
        selectionModeOrdinal = host.getCellMode(cellIndex).ordinal();
    }

    public CpuSelectionMode getSelectionMode() {
        CpuSelectionMode[] values = CpuSelectionMode.values();
        return selectionModeOrdinal >= 0 && selectionModeOrdinal < values.length
                ? values[selectionModeOrdinal]
                : CpuSelectionMode.ANY;
    }

    public void setPriority(int value) {
        if (isClientSide()) {
            priorityValue = value;
            sendClientAction("set_priority", value);
            return;
        }
        host.setCellPriority(cellIndex, value);
        refreshFromHost();
    }

    public void cycleSelectionMode() {
        if (isClientSide()) {
            sendClientAction("cycle_mode");
            return;
        }
        host.cycleCellMode(cellIndex);
        refreshFromHost();
    }

    @Override
    public void broadcastChanges() {
        if (isServerSide()) {
            refreshFromHost();
        }
        super.broadcastChanges();
    }

    @Override
    public ISubMenuHost getHost() {
        return host;
    }
}