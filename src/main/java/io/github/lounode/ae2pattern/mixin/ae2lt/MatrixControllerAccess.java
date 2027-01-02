package io.github.lounode.ae2pattern.mixin.ae2lt;

import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.block.Block;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Invoker;

import com.moakiee.ae2lt.blockentity.MatrixControllerBlockEntity;
import com.moakiee.ae2lt.blockentity.MatrixPatternStorageBlockEntity;
import com.moakiee.ae2lt.logic.craft.MatrixMultiblockScanAttempt;

/** 矩阵控制器私有成员的访问器，供样板仓升级混入复用上游的扫描/校验链路。 */
@Mixin(value = MatrixControllerBlockEntity.class, remap = false)
public interface MatrixControllerAccess {

    @Invoker("scanCurrent")
    MatrixMultiblockScanAttempt ae2pattern$scanCurrent();

    @Invoker("suspendForUnloadedChunks")
    void ae2pattern$suspendForUnloadedChunks();

    @Invoker("describeIssues")
    String ae2pattern$describeIssues(MatrixMultiblockScanAttempt attempt);
}
