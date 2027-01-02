package io.github.lounode.ae2pattern.mixin.neoecoae;

import java.util.List;

import net.minecraft.world.item.ItemStack;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

import cn.dancingsnow.neoecoae.api.ECOPatternInsertionResult;
import cn.dancingsnow.neoecoae.api.ECOPreparedPattern;
import cn.dancingsnow.neoecoae.api.IECOPatternStorage;
import cn.dancingsnow.neoecoae.grid.pattern.PatternCatalog;

import io.github.lounode.ae2pattern.integration.neoecoae.TypeMatchedDiskPatternStorage;

/**
 * 让 ECO 的转移样板 / 整理样板在第一轮先挑“存在同类型样板磁盘”的宿主，
 * 而不是按总线持有关系把配方写进一条只有未定型盘的总线。
 */
@Mixin(value = PatternCatalog.class, remap = false)
public abstract class PatternCatalogMatchingDiskMixin {

    @Shadow private IECOPatternStorage preferredStorage;

    @Shadow private List<IECOPatternStorage> writablePatternStorages() {
        throw new AssertionError();
    }

    @Shadow private static boolean matchesStorageDomain(IECOPatternStorage storage, Object domain) {
        throw new AssertionError();
    }

    @Inject(method = "tryAuxiliaryPass", at = @At("HEAD"), cancellable = true)
    private void ae2pattern$preferMatchingTypeDisk(ItemStack patternItem, ECOPreparedPattern prepared, Object domain,
            CallbackInfoReturnable<ECOPatternInsertionResult> cir) {
        if (patternItem == null || patternItem.isEmpty()) {
            return;
        }
        for (IECOPatternStorage value : this.writablePatternStorages()) {
            if (!(value instanceof TypeMatchedDiskPatternStorage diskAware)) {
                continue;
            }
            if (!matchesStorageDomain(value, domain) || !diskAware.hasMatchingTypeDiskFor(patternItem)
                    || !value.canAcceptIntoAuxiliary(patternItem)) {
                continue;
            }
            switch (value.insertIntoAuxiliary(patternItem, prepared)) {
                case INSERTED -> {
                    this.preferredStorage = value;
                    cir.setReturnValue(ECOPatternInsertionResult.INSERTED);
                    return;
                }
                case ALREADY_PRESENT -> {
                    cir.setReturnValue(ECOPatternInsertionResult.ALREADY_PRESENT);
                    return;
                }
                default -> {}
            }
        }
    }
}
