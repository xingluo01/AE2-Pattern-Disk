package io.github.lounode.ae2pattern.common.menu;

import net.minecraft.core.Direction;
import net.minecraft.world.Container;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.inventory.MenuType;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;

import appeng.menu.guisync.GuiSync;
import appeng.menu.implementations.MenuTypeBuilder;
import appeng.menu.implementations.UpgradeableMenu;

import io.github.lounode.ae2pattern.AEPatternRegistries;
import io.github.lounode.ae2pattern.common.block.entity.PatternTransfererBlockEntity;
import io.github.lounode.ae2pattern.common.logic.TransferSlotRules;
import io.github.lounode.ae2pattern.common.pattern.TransferDirection;
import io.github.lounode.ae2pattern.common.pattern.TransferMode;

/**
 * Menu for the pattern transferer.
 *
 * <p>Slot layout is defined externally via the AE2 ScreenStyle JSON ({@code assets/ae2/screens/ae2_pattern_disk/pattern_transferer.json}):
 * 6 input slots (2x3), 6 application slots (2x3), and 1 blank output slot.</p>
 */
public class PatternTransfererMenu extends UpgradeableMenu<PatternTransfererBlockEntity> {

    public static final MenuType<PatternTransfererMenu> TYPE = MenuTypeBuilder
            .create(PatternTransfererMenu::new, PatternTransfererBlockEntity.class)
            .buildUnregistered(
                    net.minecraft.resources.ResourceLocation.parse("ae2_pattern_disk:pattern_transferer"));

    private final PatternTransfererBlockEntity host;

    @GuiSync(90)
    public TransferMode transferMode = TransferMode.TRANSFER;

    @GuiSync(91)
    public TransferDirection transferDirection = TransferDirection.IMPORT;

    @GuiSync(92)
    public int faceMask = PatternTransfererBlockEntity.DEFAULT_OUTPUT_FACE_MASK;

    public PatternTransfererMenu(int id, Inventory playerInv, PatternTransfererBlockEntity host) {
        super(TYPE, id, playerInv, host);
        this.host = host;
        this.transferMode = host.getMode();
        this.transferDirection = host.getDirection();
        this.faceMask = host.getFaceMask();
        registerClientAction("setTransferMode", TransferMode.class, this::setTransferMode);
        registerClientAction("setTransferDirection", TransferDirection.class, this::setTransferDirection);
        registerClientAction("toggleFace", Direction.class, this::toggleFace);
        registerClientAction("setAllFaces", Boolean.class, this::setAllFaces);
    }

    public void setTransferMode(TransferMode mode) {
        if (isClientSide()) {
            sendClientAction("setTransferMode", mode);
        } else {
            host.setTransferMode(mode, getPlayer());
            syncFromHost();
        }
    }

    public void setTransferDirection(TransferDirection direction) {
        if (isClientSide()) {
            sendClientAction("setTransferDirection", direction);
        } else {
            host.setDirection(direction, getPlayer());
            syncFromHost();
        }
    }

    public void toggleFace(Direction face) {
        if (isClientSide()) {
            sendClientAction("toggleFace", face);
        } else {
            host.toggleFace(face);
            syncFromHost();
        }
    }

    public void setAllFaces(boolean enabled) {
        if (isClientSide()) {
            sendClientAction("setAllFaces", enabled);
        } else {
            host.setAllFaces(enabled);
            syncFromHost();
        }
    }

    private void syncFromHost() {
        this.transferMode = host.getMode();
        this.transferDirection = host.getDirection();
        this.faceMask = host.getFaceMask();
        broadcastChanges();
    }

    public TransferMode getTransferMode() {
        return transferMode;
    }

    public TransferDirection getTransferDirection() {
        return transferDirection;
    }

    public boolean isFaceEnabled(Direction face) {
        return face != null && (faceMask & (1 << face.ordinal())) != 0;
    }

    public boolean isAllFacesEnabled() {
        return faceMask == PatternTransfererBlockEntity.ALL_FACE_MASK;
    }

    @Override
    protected void setupInventorySlots() {
        var host = getHost();
        var inv = host.getInventory().toContainer();

        // 6 input slots (left side).
        for (int i = 0; i < PatternTransfererBlockEntity.INPUT_SLOT_COUNT; i++) {
            this.addSlot(new RuleSlot(inv, this, host, PatternTransfererBlockEntity.inputSlot(i)),
                    AEPatternRegistries.TRANSFER_INPUT);
        }

        // 6 application slots (right side).
        for (int i = 0; i < PatternTransfererBlockEntity.APPLICATION_SLOT_COUNT; i++) {
            this.addSlot(new RuleSlot(inv, this, host, PatternTransfererBlockEntity.applicationSlot(i)),
                    AEPatternRegistries.TRANSFER_APPLICATION);
        }

        // Blank output slot.
        this.addSlot(new RuleSlot(inv, this, host, PatternTransfererBlockEntity.OUTPUT_SLOT),
                AEPatternRegistries.TRANSFER_BLANK_OUTPUT);
    }

    public PatternTransfererBlockEntity getTransferer() {
        return host;
    }

    /**
     * 所有槽位共用同一套准入规则：当前方向与子模式决定该槽收什么（含复制模式左侧最多一张磁盘）。
     */
    private static class RuleSlot extends Slot {
        private final PatternTransfererMenu menu;
        private final PatternTransfererBlockEntity host;

        RuleSlot(Container container, PatternTransfererMenu menu, PatternTransfererBlockEntity host,
                int hostSlotIndex) {
            super(container, hostSlotIndex, 0, 0);
            this.menu = menu;
            this.host = host;
        }

        @Override
        public boolean mayPlace(ItemStack stack) {
            // 用菜单里 GuiSync 同步过的方向与模式，客户端预测与服务端判定才会一致
            return TransferSlotRules.mayPlace(menu.transferDirection, menu.transferMode, getSlotIndex(),
                    stack, host.getInventory());
        }
    }
}