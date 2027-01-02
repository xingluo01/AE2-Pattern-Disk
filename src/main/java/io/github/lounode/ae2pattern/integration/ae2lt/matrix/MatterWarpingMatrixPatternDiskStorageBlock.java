package io.github.lounode.ae2pattern.integration.ae2lt.matrix;

import net.minecraft.world.level.block.state.BlockBehaviour;

import com.moakiee.ae2lt.block.MatrixPatternStorageBlock;
import com.moakiee.ae2lt.logic.craft.MatrixMultiblockComponent;

/**
 * 天枢物质扭曲矩阵样板磁盘仓：结构上按 T3 样板仓接受的磁盘仓部件。
 *
 * <p>结构上继承上游 {@link MatrixPatternStorageBlock} 并声明为 {@code PATTERN_STORAGE_T3} 组件，
 * 因此矩阵扫描、成型与校验都把它当作合法的样板仓；实际只提供 9 个样板磁盘槽，由本模组的
 * 样板磁盘管理终端通过 {@code IPatternDiskHost} 发现并放入磁盘，不接收普通样板。</p>
 */
public class MatterWarpingMatrixPatternDiskStorageBlock extends MatrixPatternStorageBlock {

    public MatterWarpingMatrixPatternDiskStorageBlock(BlockBehaviour.Properties properties) {
        super(properties, MatrixMultiblockComponent.PATTERN_STORAGE_T3);
    }

    @Override
    public MatterWarpingMatrixPatternDiskStorageBlockEntity newBlockEntity(net.minecraft.core.BlockPos pos,
            net.minecraft.world.level.block.state.BlockState state) {
        return new MatterWarpingMatrixPatternDiskStorageBlockEntity(pos, state);
    }

    @Override
    public <T extends net.minecraft.world.level.block.entity.BlockEntity> net.minecraft.world.level.block.entity.BlockEntityTicker<T> getTicker(
            net.minecraft.world.level.Level level,
            net.minecraft.world.level.block.state.BlockState state,
            net.minecraft.world.level.block.entity.BlockEntityType<T> type) {
        if (level.isClientSide) {
            return null;
        }
        return (lvl, pos, st, be) -> {
            if (be instanceof MatterWarpingMatrixPatternDiskStorageBlockEntity storage) {
                storage.serverTick();
            }
        };
    }

    @Override
    public void onRemove(net.minecraft.world.level.block.state.BlockState state, net.minecraft.world.level.Level level,
            net.minecraft.core.BlockPos pos, net.minecraft.world.level.block.state.BlockState newState,
            boolean movedByPiston) {
        if (!state.is(newState.getBlock())
                && level.getBlockEntity(pos) instanceof MatterWarpingMatrixPatternDiskStorageBlockEntity storage) {
            storage.dropDisks(level, pos);
        }
        super.onRemove(state, level, pos, newState, movedByPiston);
    }
}
