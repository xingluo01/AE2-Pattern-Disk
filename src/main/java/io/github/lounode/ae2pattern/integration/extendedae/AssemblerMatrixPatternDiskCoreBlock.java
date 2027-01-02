package io.github.lounode.ae2pattern.integration.extendedae;

import com.glodblock.github.extendedae.common.blocks.matrix.BlockAssemblerMatrixPattern;
import net.minecraft.world.item.Item;

/**
 * 装配矩阵样板磁盘核心：EAE 装配矩阵的内部核心部件，每个核心自带 9 个样板磁盘槽。
 *
 * <p>方块与方块实体都沿用 EAE 普通样板核心的继承线（{@link BlockAssemblerMatrixPattern} /
 * {@code TileAssemblerMatrixPattern}），因此矩阵成型校验会把它当作普通样板核心计入，可直接顶替普通样板核心参与成型。
 * 外观沿用 EAE 普通核心方块的 {@code FORMED}/{@code POWERED} 状态与右键打开矩阵总界面的行为；
 * 磁盘槽不在这套界面里露面，也不对外暴露物品能力，只由样板磁盘管理终端通过
 * {@code IPatternDiskHost} 发现并放入磁盘。</p>
 */
public class AssemblerMatrixPatternDiskCoreBlock extends BlockAssemblerMatrixPattern {

    public AssemblerMatrixPatternDiskCoreBlock() {
        super();
    }

    @Override
    public Item getPresentItem() {
        return AssemblerMatrixPatternDiskCoreRegistrations.ITEM.get();
    }
}
