package io.github.lounode.ae2pattern.mixin;

import java.util.LinkedHashMap;
import java.util.Map;

import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;

import appeng.api.config.Actionable;
import appeng.api.crafting.IPatternDetails;
import appeng.api.stacks.AEKey;
import appeng.api.stacks.AEKeyType;
import appeng.crafting.execution.ElapsedTimeTracker;
import appeng.crafting.execution.ExecutingCraftingJob;
import appeng.crafting.inv.ListCraftingInventory;

import io.github.lounode.ae2pattern.common.logic.BatchCpuHandover;

/**
 * 把 {@code ExecutingCraftingJob} 的包级私有任务表与记账入口暴露给整批交接逻辑。
 *
 * <p>任务值 {@code TaskProgress} 本身是不可见的包级私有类，所以这里用原始 {@code Map} 只读遍历，
 * 再把值转成 {@link BatchCpuHandover.TaskRemaining}（由 {@link TaskProgressAccessMixin} 实现），
 * 不在总是加载的代码里引用那个内部类型。</p>
 */
@Mixin(value = ExecutingCraftingJob.class, remap = false)
public abstract class ExecutingCraftingJobBatchMixin implements BatchCpuHandover.CpuJobAccess {

    @Shadow
    @Final
    @SuppressWarnings("rawtypes")
    private Map tasks;

    @Shadow
    @Final
    private ListCraftingInventory waitingFor;

    @Shadow
    @Final
    private ElapsedTimeTracker timeTracker;

    @Shadow
    private Integer playerId;

    @Override
    public boolean ae2pattern$isPlayerRequest() {
        return playerId != null;
    }

    @Override
    public Map<IPatternDetails, Long> ae2pattern$taskSnapshot() {
        var snapshot = new LinkedHashMap<IPatternDetails, Long>();
        for (Object raw : tasks.entrySet()) {
            var entry = (Map.Entry<?, ?>) raw;
            if (entry.getKey() instanceof IPatternDetails pattern
                    && entry.getValue() instanceof BatchCpuHandover.TaskRemaining remaining) {
                snapshot.put(pattern, remaining.ae2pattern$remaining());
            }
        }
        return snapshot;
    }

    @Override
    public void ae2pattern$setTaskRemaining(IPatternDetails pattern, long remaining) {
        if (remaining <= 0) {
            tasks.remove(pattern);
            return;
        }
        Object value = tasks.get(pattern);
        if (value instanceof BatchCpuHandover.TaskRemaining progress) {
            progress.ae2pattern$setRemaining(remaining);
        }
    }

    @Override
    public void ae2pattern$addWaitingOutput(AEKey key, long amount) {
        waitingFor.insert(key, amount, Actionable.MODULATE);
    }

    @Override
    public void ae2pattern$addContainerItem(long amount, AEKeyType type) {
        if (timeTracker instanceof BatchCpuHandover.ContainerTimeAccess access) {
            access.ae2pattern$addMaxItems(amount, type);
        }
    }
}