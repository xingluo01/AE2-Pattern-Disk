package io.github.lounode.ae2pattern.mixin;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;

import appeng.api.stacks.AEKeyType;
import appeng.crafting.execution.ElapsedTimeTracker;

import io.github.lounode.ae2pattern.common.logic.BatchCpuHandover;

/**
 * {@code ElapsedTimeTracker.addMaxItems} 是包级私有方法；混入的方法会并入目标类，所以用
 * {@code @Shadow} 明确绑定后再转给整批交接逻辑，避免在外部包直接引用不可见方法。
 */
@Mixin(value = ElapsedTimeTracker.class, remap = false)
public abstract class ElapsedTimeTrackerAccessMixin implements BatchCpuHandover.ContainerTimeAccess {

    @Shadow
    abstract void addMaxItems(long amount, AEKeyType type);

    @Override
    public void ae2pattern$addMaxItems(long amount, AEKeyType type) {
        addMaxItems(amount, type);
    }
}