package io.github.lounode.ae2pattern.common.logic;

import java.util.ArrayList;
import java.util.List;
import java.util.Set;

import org.jetbrains.annotations.Nullable;

import net.minecraft.core.BlockPos;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;

import appeng.util.inv.AppEngInternalInventory;

import io.github.lounode.ae2pattern.api.PatternClassifier;
import io.github.lounode.ae2pattern.common.block.entity.PatternTransfererBlockEntity;
import io.github.lounode.ae2pattern.common.item.PatternDiskItem;
import io.github.lounode.ae2pattern.common.pattern.TransferDirection;
import io.github.lounode.ae2pattern.common.pattern.TransferMode;

/**
 * 转存器的槽位准入规则与切换模式后的物品迁移。
 *
 * <p>菜单槽位（玩家手放/快捷移动）与对外物品处理器共用这里的 {@link #mayPlace}，两边不会各说各话。</p>
 *
 * <p>槽位规则按方向与子模式分：</p>
 * <ul>
 *   <li>倒出：左侧只放样板磁盘，右侧仅可取出（禁止放入）；</li>
 *   <li>复制：左侧只放样板磁盘且最多一张，右侧只放样板磁盘；</li>
 *   <li>转存：左侧放编码样板或样板磁盘，右侧只放样板磁盘；</li>
 *   <li>导入：左侧只放编码样板，右侧只放样板磁盘且最多一张；</li>
 *   <li>底部空样板输出槽始终只收空白样板。</li>
 * </ul>
 */
public final class TransferSlotRules {

    /** 这些类型的样板可以从 ME 存储网络直接抽取编码样板实物（其余类型只能从同类型样板磁盘抽取配方）。 */
    private static final Set<String> STORAGE_EXTRACTABLE_TYPES = Set.of(
            PatternDiskItem.CRAFTING_PATTERN,
            PatternDiskItem.STONECUTTING_PATTERN,
            PatternDiskItem.SMITHING_PATTERN,
            PatternDiskItem.CHISELING_PATTERN);

    private TransferSlotRules() {
    }

    public static boolean isInputSlot(int slot) {
        return slot >= PatternTransfererBlockEntity.INPUT_START
                && slot < PatternTransfererBlockEntity.INPUT_START + PatternTransfererBlockEntity.INPUT_SLOT_COUNT;
    }

    public static boolean isApplicationSlot(int slot) {
        return slot >= PatternTransfererBlockEntity.APPLICATION_START
                && slot < PatternTransfererBlockEntity.APPLICATION_START
                        + PatternTransfererBlockEntity.APPLICATION_SLOT_COUNT;
    }

    public static boolean isOutputSlot(int slot) {
        return slot == PatternTransfererBlockEntity.OUTPUT_SLOT;
    }

    /** 该磁盘锁定的样板类型是否属于「合成 / 切石 / 锻造 / 雕凿」组（可从 ME 存储抽编码样板实物）。 */
    public static boolean acceptsStoragePatterns(@Nullable String type) {
        return type != null && STORAGE_EXTRACTABLE_TYPES.contains(type);
    }

    /**
     * 当前方向与模式下，{@code stack} 能否放进 {@code slot}。
     *
     * @param inventory 宿主库存，用来检查复制模式「左侧最多一张磁盘」的动态约束
     */
    public static boolean mayPlace(TransferDirection direction, TransferMode mode, int slot, ItemStack stack,
            AppEngInternalInventory inventory) {
        if (stack == null || stack.isEmpty()) {
            return false;
        }
        if (isOutputSlot(slot)) {
            return PatternClassifier.isBlankPattern(stack);
        }
        if (isInputSlot(slot)) {
            if (direction == TransferDirection.EXPORT) {
                return isPatternDisk(stack);
            }
            if (mode == TransferMode.COPY) {
                if (!isPatternDisk(stack)) {
                    return false;
                }
                return !hasPatternDiskOnLeft(inventory, slot);
            }
            if (mode == TransferMode.TRANSFER) {
                return isPatternDisk(stack) || PatternClassifier.isEncodedPatternStack(stack);
            }
            return PatternClassifier.isEncodedPatternStack(stack);
        }
        if (isApplicationSlot(slot)) {
            if (direction == TransferDirection.EXPORT) {
                return false; // 倒出时右侧仅取出
            }
            if (!isPatternDisk(stack)) {
                return false;
            }
            if (mode == TransferMode.IMPORT) {
                return !hasPatternDiskOnRight(inventory, slot);
            }
            return true;
        }
        return false;
    }

    private static boolean isPatternDisk(ItemStack stack) {
        return stack.getItem() instanceof PatternDiskItem;
    }

    private static boolean hasPatternDiskOnLeft(AppEngInternalInventory inventory, int excludedSlot) {
        for (int i = 0; i < PatternTransfererBlockEntity.INPUT_SLOT_COUNT; i++) {
            int slot = PatternTransfererBlockEntity.inputSlot(i);
            if (slot == excludedSlot) {
                continue;
            }
            if (isPatternDisk(inventory.getStackInSlot(slot))) {
                return true;
            }
        }
        return false;
    }

    private static boolean hasPatternDiskOnRight(AppEngInternalInventory inventory, int excludedSlot) {
        for (int i = 0; i < PatternTransfererBlockEntity.APPLICATION_SLOT_COUNT; i++) {
            int slot = PatternTransfererBlockEntity.applicationSlot(i);
            if (slot == excludedSlot) {
                continue;
            }
            if (isPatternDisk(inventory.getStackInSlot(slot))) {
                return true;
            }
        }
        return false;
    }

    /**
     * 切换方向或子模式后，把不符合新规则的物品迁到合规槽位；机内放不下的退回玩家背包，再放不下就掉在方块处。
     *
     * @return 库存是否发生过变化
     */
    public static boolean migrate(TransferDirection direction, TransferMode mode,
            AppEngInternalInventory inventory, @Nullable Level level, @Nullable Player player, BlockPos pos) {
        List<ItemStack> overflow = new ArrayList<>();
        boolean changed = false;

        // 先挑出不合规的：按槽位顺序处理，复制模式左侧第一张盘保留、多余的才会被挑出
        for (int slot = 0; slot < PatternTransfererBlockEntity.TOTAL_SLOTS; slot++) {
            ItemStack stack = inventory.getStackInSlot(slot);
            if (stack.isEmpty()) {
                continue;
            }
            if (mayPlace(direction, mode, slot, stack, inventory)) {
                continue;
            }
            inventory.setItemDirect(slot, ItemStack.EMPTY);
            overflow.add(stack);
            changed = true;
        }

        for (ItemStack stack : overflow) {
            ItemStack rest = insertIntoValidSlot(direction, mode, inventory, stack);
            if (rest.isEmpty()) {
                continue;
            }
            changed = true;
            Level dropLevel = level != null ? level : (player != null ? player.level() : null);
            if (player != null) {
                player.getInventory().add(rest);
            }
            if (!rest.isEmpty() && dropLevel != null && !dropLevel.isClientSide) {
                net.minecraft.world.level.block.Block.popResource(dropLevel, pos, rest);
            }
        }
        return changed;
    }

    /** 把一张不合规的栈塞进机内第一个合规的格子；放不下返回剩余部分。 */
    private static ItemStack insertIntoValidSlot(TransferDirection direction, TransferMode mode,
            AppEngInternalInventory inventory, ItemStack stack) {
        ItemStack remaining = stack.copy();
        for (int slot = 0; slot < PatternTransfererBlockEntity.TOTAL_SLOTS; slot++) {
            if (!inventory.getStackInSlot(slot).isEmpty()) {
                continue;
            }
            if (!mayPlace(direction, mode, slot, remaining, inventory)) {
                continue;
            }
            int move = Math.min(remaining.getCount(), remaining.getMaxStackSize());
            inventory.setItemDirect(slot, remaining.copyWithCount(move));
            remaining.shrink(move);
            if (remaining.isEmpty()) {
                return ItemStack.EMPTY;
            }
        }
        for (int slot = 0; slot < PatternTransfererBlockEntity.TOTAL_SLOTS; slot++) {
            ItemStack current = inventory.getStackInSlot(slot);
            if (current.isEmpty() || !ItemStack.isSameItemSameComponents(current, remaining)) {
                continue;
            }
            int space = current.getMaxStackSize() - current.getCount();
            if (space <= 0 || !mayPlace(direction, mode, slot, remaining, inventory)) {
                continue;
            }
            int move = Math.min(space, remaining.getCount());
            current.grow(move);
            inventory.setItemDirect(slot, current);
            remaining.shrink(move);
            if (remaining.isEmpty()) {
                return ItemStack.EMPTY;
            }
        }
        return remaining;
    }
}