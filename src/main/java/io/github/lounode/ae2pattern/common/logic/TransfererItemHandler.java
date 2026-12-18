package io.github.lounode.ae2pattern.common.logic;

import org.jetbrains.annotations.NotNull;

import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.items.IItemHandler;

import io.github.lounode.ae2pattern.common.block.entity.PatternTransfererBlockEntity;

/**
 * 转存器对外的物品处理器（漏斗、管道、存储总线等自动化共用），六面一律可用，按当前方向与子模式的槽位规则放行。
 */
public final class TransfererItemHandler implements IItemHandler {

    private final PatternTransfererBlockEntity host;

    public TransfererItemHandler(PatternTransfererBlockEntity host) {
        this.host = host;
    }

    private boolean isValidSlot(int slot) {
        return slot >= 0 && slot < PatternTransfererBlockEntity.TOTAL_SLOTS;
    }

    @Override
    public int getSlots() {
        return PatternTransfererBlockEntity.TOTAL_SLOTS;
    }

    @Override
    @NotNull
    public ItemStack getStackInSlot(int slot) {
        if (!isValidSlot(slot)) {
            return ItemStack.EMPTY;
        }
        return host.getInventory().getStackInSlot(slot);
    }

    @Override
    public int getSlotLimit(int slot) {
        return isValidSlot(slot) ? 64 : 0;
    }

    @Override
    public boolean isItemValid(int slot, @NotNull ItemStack stack) {
        if (!isValidSlot(slot) || stack.isEmpty()) {
            return false;
        }
        return TransferSlotRules.mayPlace(host.getDirection(), host.getMode(), slot, stack, host.getInventory());
    }

    @Override
    @NotNull
    public ItemStack insertItem(int slot, @NotNull ItemStack stack, boolean simulate) {
        if (stack.isEmpty() || !isItemValid(slot, stack)) {
            return stack;
        }
        var inventory = host.getInventory();
        ItemStack current = inventory.getStackInSlot(slot);
        int limit = Math.min(getSlotLimit(slot), stack.getMaxStackSize());
        if (!current.isEmpty()) {
            if (!ItemStack.isSameItemSameComponents(current, stack)) {
                return stack;
            }
            limit = Math.min(limit, current.getMaxStackSize());
        }
        int accepted = current.isEmpty()
                ? Math.min(limit, stack.getCount())
                : Math.min(limit - current.getCount(), stack.getCount());
        if (accepted <= 0) {
            return stack;
        }
        ItemStack remainder = stack.copy();
        remainder.shrink(accepted);
        if (!simulate) {
            if (current.isEmpty()) {
                inventory.setItemDirect(slot, stack.copyWithCount(accepted));
            } else {
                current.grow(accepted);
                inventory.setItemDirect(slot, current);
            }
            host.saveChanges();
        }
        return remainder;
    }

    @Override
    @NotNull
    public ItemStack extractItem(int slot, int amount, boolean simulate) {
        if (!isValidSlot(slot) || amount <= 0) {
            return ItemStack.EMPTY;
        }
        var inventory = host.getInventory();
        ItemStack current = inventory.getStackInSlot(slot);
        if (current.isEmpty()) {
            return ItemStack.EMPTY;
        }
        int extracted = Math.min(amount, current.getCount());
        ItemStack out = current.copyWithCount(extracted);
        if (!simulate) {
            if (extracted >= current.getCount()) {
                inventory.setItemDirect(slot, ItemStack.EMPTY);
            } else {
                current.shrink(extracted);
                inventory.setItemDirect(slot, current);
            }
            host.saveChanges();
        }
        return out;
    }
}