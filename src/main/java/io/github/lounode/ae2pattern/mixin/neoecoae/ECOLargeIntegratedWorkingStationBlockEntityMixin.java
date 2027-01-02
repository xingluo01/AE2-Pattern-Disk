package io.github.lounode.ae2pattern.mixin.neoecoae;

import org.jetbrains.annotations.Nullable;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import appeng.api.stacks.GenericStack;

import cn.dancingsnow.neoecoae.blocks.entity.ECOLargeIntegratedWorkingStationBlockEntity;
import cn.dancingsnow.neoecoae.blocks.entity.NEBlockEntity;
import cn.dancingsnow.neoecoae.multiblock.cluster.NEIntegratedWorkingStationCluster;

import io.github.lounode.ae2pattern.integration.neoecoae.EcoLargeIntegratedWorkingStationPatternDiskBusBlockEntity;

/**
 * 让大型集成工作站控制器在配方完成/中止时，除原版样板总线外也通知本模组的样板磁盘总线。
 *
 * <p>ECO 控制器的通知逻辑写死只认原版接口方块实体；本模组的方块实体是独立类型，
 * 若不转发结果，锁定配方的供应器在批次完成后不会解除锁存。</p>
 */
@Mixin(value = ECOLargeIntegratedWorkingStationBlockEntity.class, remap = false)
public abstract class ECOLargeIntegratedWorkingStationBlockEntityMixin {

    @Inject(method = "notifyPatternResult", at = @At("HEAD"), cancellable = true)
    private void ae2pattern$notifyDiskBusResult(@Nullable GenericStack result, CallbackInfo ci) {
        if (result == null) {
            return;
        }
        Object cluster = ((NEBlockEntity<?, ?>) (Object) this).getCluster();
        if (cluster instanceof NEIntegratedWorkingStationCluster stationCluster
                && stationCluster.getCommunication() instanceof EcoLargeIntegratedWorkingStationPatternDiskBusBlockEntity bus) {
            bus.getWorkstationProvider().onPatternResult(result);
            ci.cancel();
        }
    }

    @Inject(method = "notifyPatternAborted", at = @At("HEAD"), cancellable = true)
    private void ae2pattern$notifyDiskBusAborted(@Nullable GenericStack expectedResult, CallbackInfo ci) {
        if (expectedResult == null) {
            return;
        }
        Object cluster = ((NEBlockEntity<?, ?>) (Object) this).getCluster();
        if (cluster instanceof NEIntegratedWorkingStationCluster stationCluster
                && stationCluster.getCommunication() instanceof EcoLargeIntegratedWorkingStationPatternDiskBusBlockEntity bus) {
            bus.getWorkstationProvider().onPatternAborted(expectedResult);
            ci.cancel();
        }
    }
}
