package io.github.lounode.ae2pattern.mixin;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;

import io.github.lounode.ae2pattern.common.logic.BatchCpuHandover;

/**
 * {@code ExecutingCraftingJob.TaskProgress} 是包级私有内部类，只把它的剩余份数字段暴露出来，
 * 供整批交接读写。通过 {@code targets} 字符串命中，避免在总是加载的类里引用不可见的内部类型。
 */
@Mixin(targets = "appeng.crafting.execution.ExecutingCraftingJob$TaskProgress", remap = false)
public abstract class TaskProgressAccessMixin implements BatchCpuHandover.TaskRemaining {

    @Shadow
    long value;

    @Override
    public long ae2pattern$remaining() {
        return value;
    }

    @Override
    public void ae2pattern$setRemaining(long value) {
        this.value = value;
    }
}