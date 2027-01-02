package io.github.lounode.ae2pattern.integration.neoecoae;

import appeng.api.inventories.InternalInventory;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;

/**
 * 本模组新增的 ECO 样板磁盘总线方块实体共用的磁盘栏访问面。
 *
 * <p>ECO - FD 智能样板磁盘总线与大型集成工作站智能样板磁盘总线都提供 9 个只收样板磁盘的槽位，
 * 这里只暴露两边都有的磁盘栏和方块位置信息。</p>
 */
public interface EcoPatternDiskBusAccess {

    /** 9 块样板磁盘的固定槽位数。 */
    int DISK_SLOTS = 9;

    InternalInventory getPatternSlotInventory();

    BlockPos getBlockPos();

    Level getLevel();

    boolean isRemoved();

    BlockState getBlockState();
}
