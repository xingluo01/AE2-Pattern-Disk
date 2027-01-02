package io.github.lounode.ae2pattern.mixin.ae2lt;

import java.util.ArrayDeque;
import java.util.List;
import java.util.Map;

import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;

import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

import com.llamalad7.mixinextras.sugar.Local;
import com.moakiee.ae2lt.blockentity.MatrixPatternStorageBlockEntity;

import appeng.api.stacks.AEItemKey;

import io.github.lounode.ae2pattern.api.PatternDiskApi;
import io.github.lounode.ae2pattern.integration.ae2lt.matrix.MatterWarpingMatrixPatternDiskStorageBlockEntity;
import io.github.lounode.ae2pattern.integration.ae2lt.matrix.MatrixMigrationTargetSlot;

/**
 * 让 AE2LT 矩阵的样板迁移把矩阵样板磁盘仓当成写入目标：
 * 已锁定为当前配方类型的样板磁盘优先，其次才是未定型盘与普通样板仓。
 */
@Mixin(targets = "com.moakiee.ae2lt.logic.craft.migration.MatrixPatternMigration$Task", remap = false)
public abstract class MatrixPatternMigrationDiskTargetMixin {

    @Shadow @Final private List<MatrixPatternStorageBlockEntity> storages;
    @Shadow @Final private Map<AEItemKey, Integer> definitions;
    @SuppressWarnings("rawtypes")
    @Shadow @Final private ArrayDeque emptySlots;

    @Unique private ItemStack ae2pattern$currentPattern = ItemStack.EMPTY;
    @Unique private Object ae2pattern$pushedDiskTarget;

    @Inject(method = "slice",
            at = @At(value = "INVOKE",
                    target = "Lcom/moakiee/ae2lt/logic/craft/migration/MatrixPatternMigration$Task;findEmptySlot()Lcom/moakiee/ae2lt/logic/craft/migration/MatrixPatternMigration$TargetSlot;",
                    shift = At.Shift.BEFORE))
    private void ae2pattern$rememberMigrationPattern(ServerPlayer player, long deadline, CallbackInfo ci,
            @Local ItemStack stack) {
        this.ae2pattern$currentPattern = stack;
    }

    @Inject(method = "findEmptySlot", at = @At("HEAD"), cancellable = true)
    private void ae2pattern$preferDiskStorage(CallbackInfoReturnable<Object> cir) {
        this.ae2pattern$discardStaleTarget();
        var pattern = this.ae2pattern$currentPattern;
        if (pattern == null || pattern.isEmpty()) {
            return;
        }
        Object fallback = null;
        for (var storage : this.storages) {
            if (!(storage instanceof MatterWarpingMatrixPatternDiskStorageBlockEntity diskStorage)) {
                continue;
            }
            if (diskStorage.hasMatchingTypeDiskFor(pattern)) {
                var target = MatrixMigrationTargetSlot.create(diskStorage, 0);
                this.ae2pattern$returnDiskTarget(cir, target);
                return;
            }
            if (fallback == null && diskStorage.canAcceptPatternForMigration(pattern)) {
                fallback = MatrixMigrationTargetSlot.create(diskStorage, 0);
            }
        }
        if (fallback != null) {
            this.ae2pattern$returnDiskTarget(cir, fallback);
        }
    }

    @Inject(method = "resetIndex", at = @At("TAIL"))
    private void ae2pattern$indexDiskDefinitions(CallbackInfo ci) {
        for (var storage : this.storages) {
            if (!(storage instanceof MatterWarpingMatrixPatternDiskStorageBlockEntity diskStorage)) {
                continue;
            }
            var inventory = diskStorage.getDiskInventory();
            for (int slot = 0; slot < inventory.size(); slot++) {
                var contents = PatternDiskApi.contents(inventory.getStackInSlot(slot));
                if (contents == null) {
                    continue;
                }
                for (var encoded : contents.patterns()) {
                    var key = AEItemKey.of(encoded);
                    if (key != null) {
                        this.definitions.merge(key, 1, Integer::sum);
                    }
                }
            }
        }
    }

    @Unique
    private void ae2pattern$returnDiskTarget(CallbackInfoReturnable<Object> cir, Object target) {
        // 迁移器在 MOVED 分支会对 emptySlots.removeFirst()，把本次选中的目标放到队首让它自己摘掉。
        this.emptySlots.addFirst(target);
        this.ae2pattern$pushedDiskTarget = target;
        cir.setReturnValue(target);
    }

    @Unique
    private void ae2pattern$discardStaleTarget() {
        var pushed = this.ae2pattern$pushedDiskTarget;
        if (pushed == null) {
            return;
        }
        if (!this.emptySlots.isEmpty() && this.emptySlots.peekFirst() == pushed) {
            // 上一次目标没走成 MOVED（试算失败或被挡），残留在队首会遮住普通槽，先摘掉再重选。
            this.emptySlots.removeFirst();
        }
        this.ae2pattern$pushedDiskTarget = null;
    }
}
