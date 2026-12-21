package io.github.lounode.ae2pattern.mixin;

import net.minecraft.world.level.Level;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

import appeng.api.networking.energy.IEnergyService;
import appeng.crafting.execution.CraftingCpuLogic;
import appeng.crafting.execution.ExecutingCraftingJob;
import appeng.me.cluster.implementations.CraftingCPUCluster;
import appeng.me.service.CraftingService;

import io.github.lounode.ae2pattern.common.logic.BatchCpuHandover;
import io.github.lounode.ae2pattern.common.logic.BatchRequestSource;
import io.github.lounode.ae2pattern.common.logic.CpuBatchGuards;

/**
 * 原版 CPU 整批交接的服务端注入。
 *
 * <p>这是继客户端 {@code KeySortersMixin} 之后第二处对 AE2 内部实现的混入，理由与边界：</p>
 * <ul>
 *   <li><b>为什么必须混入</b>：AE2 的 {@code ICraftingProvider.pushPattern} 一次只接收一份配方的输入，
 *       CPU 的库存又是 {@code CraftingCpuLogic} 的私有字段；不注入就无法把「CPU 已缓存的整批原材料」
 *       一次交给批处理装配室。原版 19.2.20 没有暴露批量推送或读取 CPU 库存的公共 API。</li>
 *   <li><b>改动面</b>：只在 {@code executeCrafting} 的 HEAD 尝试一次整批交接；返回 0（没做任何改动）时不取消，
 *       原版方法原样执行。不重写、不重定向原方法。</li>
 *   <li><b>与其他模组的回退</b>：注入前先问 {@link CpuBatchGuards}。NEO ECO / 万象构序按所有权查询让路；
 *       Thunderbolt、InsaneAE、ae2lt 这类没有所有权查询口但会改 CPU 的邻居让本注入全局退场；
 *       邻居先取消时因本混入优先级更低（500）自然也不会执行。</li>
 *   <li><b>失效方式</b>：{@code require = 0} 加混入配置 {@code required: false}；AE2 改签名时只退回原版逐份推送，
 *       不会让游戏起不来。</li>
 * </ul>
 */
@Mixin(value = CraftingCpuLogic.class, remap = false, priority = 500)
public abstract class CraftingCpuLogicBatchMixin {

    private static final Logger LOGGER = LoggerFactory.getLogger("ae2_pattern_disk.cpu_batch");

    @Shadow
    private ExecutingCraftingJob job;

    @Shadow
    @Final
    private CraftingCPUCluster cluster;

    /**
     * 把当前任务记录的请求来源写进派发线程上下文。
     *
     * <p>来源跟踪独立于整批交接的所有权：即使本注入因为别的模组接管 CPU 而让路，原版/接管方随后调用的
     * {@code ICraftingProvider.pushPattern} 仍要能读到「玩家下单还是自动化下单」，否则元件槽的
     * 「只接收玩家 / 只接收自动化」筛选会因为来源为 {@code null} 而被绕过。</p>
     */
    private void ae2pattern$trackJobSource() {
        ExecutingCraftingJob current = this.job;
        if (current instanceof BatchCpuHandover.CpuJobAccess access) {
            BatchCpuHandover.setActiveSource(access.ae2pattern$isPlayerRequest()
                    ? BatchRequestSource.PLAYER
                    : BatchRequestSource.AUTOMATION);
        } else {
            BatchCpuHandover.clearActiveSource();
        }
    }

    /**
     * 在整个 CPU tick 期间保持来源可用：别的模组可能取消或替换 {@code executeCrafting}，此时本混入在
     * {@code executeCrafting} 的 HEAD 仍可能在更早的取消之后才轮到，或根本轮不到；放在 tick 外层兜底后，
     * 只要派发发生在该 CPU 的这一 tick 内，{@code pushPattern} / 批量交接都能读到正确来源。
     */
    @Inject(method = "tickCraftingLogic", at = @At("HEAD"), require = 0)
    private void ae2pattern$trackJobSourceOnTick(IEnergyService energy, CraftingService crafting, CallbackInfo ci) {
        ae2pattern$trackJobSource();
    }

    @Inject(method = "tickCraftingLogic", at = @At("RETURN"), require = 0)
    private void ae2pattern$clearJobSourceOnTick(IEnergyService energy, CraftingService crafting, CallbackInfo ci) {
        BatchCpuHandover.clearActiveSource();
    }

    @Inject(method = "executeCrafting", at = @At("HEAD"), cancellable = true, require = 0)
    private void ae2pattern$batchHandover(int maxPatterns, CraftingService crafting, IEnergyService energy,
            Level level, CallbackInfoReturnable<Integer> callback) {
        // 先记来源，再做任何提前返回：回退到原版或邻居派发时，这条上下文就是 pushPattern 的筛选依据。
        ae2pattern$trackJobSource();
        ExecutingCraftingJob current = this.job;
        if (current == null) {
            return;
        }
        // 未知 job 类型不进：只有原版 ExecutingCraftingJob 且混入访问接口已经挂上时才接管。
        if (current.getClass() != ExecutingCraftingJob.class
                || !(current instanceof BatchCpuHandover.CpuJobAccess access)) {
            return;
        }
        var self = (CraftingCpuLogic) (Object) this;
        if (CpuBatchGuards.isExternallyInjected(self, current)) {
            return;
        }

        int consumed;
        try {
            // 记下本次派发的来源：整批交接直接把它传给接收方，退回原版逐份推送时 pushPattern 仍能从
            // 当前线程读到它。派发结束（含提前返回）时由下面的 RETURN 注入清除。
            BatchCpuHandover.setActiveSource(access.ae2pattern$isPlayerRequest()
                    ? BatchRequestSource.PLAYER
                    : BatchRequestSource.AUTOMATION);
            consumed = BatchCpuHandover.tryExecute(self.getInventory(), access, cluster::markDirty,
                    () -> self.setJobSuspended(true), maxPatterns, crafting, energy, level);
        } catch (Throwable broken) {
            // 交接前失败、尚未改动任何东西：不取消注入，让原版方法继续；来源上下文留给原版派发读取，
            // 这里不能清除，否则回退后的单份推送又会绕过来源筛选。
            LOGGER.error("[AE2-Pattern-Disk] CPU batch dispatch aborted before any hand-over; "
                    + "falling back to vanilla dispatch", broken);
            return;
        }
        if (consumed > 0) {
            BatchCpuHandover.clearActiveSource();
            callback.setReturnValue(consumed);
        }
    }

    @Inject(method = "executeCrafting", at = @At("RETURN"), require = 0)
    private void ae2pattern$clearActiveSource(int maxPatterns, CraftingService crafting, IEnergyService energy,
            Level level, CallbackInfoReturnable<Integer> callback) {
        BatchCpuHandover.clearActiveSource();
    }
}