package io.github.lounode.ae2pattern.integration.ae2lt.matrix;

import java.util.ArrayList;
import java.util.List;

import appeng.api.networking.IGrid;

import com.moakiee.ae2lt.blockentity.MatrixPortBlockEntity;

import io.github.lounode.ae2pattern.api.DiskHostCollector;
import io.github.lounode.ae2pattern.api.IPatternDiskHost;

/**
 * 让样板磁盘终端/管理终端发现已绑定到矩阵端口上的天枢物质扭曲矩阵样板磁盘仓。
 * 矩阵仓不是 AE 网格节点，因此从活跃的矩阵端口反查它当前持有的样板仓。
 */
public final class Ae2ltMatrixDiskHostCollector implements DiskHostCollector {

    public Ae2ltMatrixDiskHostCollector() {}

    @Override
    public List<IPatternDiskHost> collect(IGrid grid) {
        var hosts = new ArrayList<IPatternDiskHost>();
        for (Class<?> machineClass : grid.getMachineClasses()) {
            if (!MatrixPortBlockEntity.class.isAssignableFrom(machineClass)) {
                continue;
            }
            @SuppressWarnings("unchecked")
            var portClass = (Class<? extends MatrixPortBlockEntity>) machineClass;
            for (MatrixPortBlockEntity port : grid.getActiveMachines(portClass)) {
                for (var storage : port.getPatternStorages()) {
                    if (storage instanceof MatterWarpingMatrixPatternDiskStorageBlockEntity diskStorage) {
                        hosts.add(diskStorage);
                    }
                }
            }
        }
        return hosts;
    }
}
