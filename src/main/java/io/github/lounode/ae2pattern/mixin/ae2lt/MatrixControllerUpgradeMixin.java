package io.github.lounode.ae2pattern.mixin.ae2lt;

import java.util.ArrayList;
import java.util.List;

import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;

import appeng.api.stacks.AEItemKey;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import com.moakiee.ae2lt.block.MatrixPatternStorageBlock;
import com.moakiee.ae2lt.blockentity.MatrixControllerBlockEntity;
import com.moakiee.ae2lt.blockentity.MatrixPatternStorageBlockEntity;
import com.moakiee.ae2lt.logic.craft.MatrixMultiblockComponent;
import com.moakiee.ae2lt.logic.craft.MatrixMultiblockScanAttempt;
import com.moakiee.ae2lt.logic.craft.MatrixPatternStorageTier;
import com.moakiee.ae2lt.logic.multiblock.MultiblockAutoBuildSupport;
import com.moakiee.ae2lt.registry.ModBlocks;
import com.moakiee.ae2lt.registry.ModItems;

import io.github.lounode.ae2pattern.integration.ae2lt.matrix.Ae2ltMatrixPatternDiskStorageRegistrations;
import io.github.lounode.ae2pattern.integration.ae2lt.matrix.MatterWarpingMatrixPatternDiskStorageBlockEntity;

/**
 * 让矩阵控制器的「升级样板仓」按钮把普通 T3 样板仓替换成
 * 天枢物质扭曲矩阵样板磁盘仓。
 *
 * <p>上游升级流程只识别 T1/T2 与固定升级材料，没有面向 T3 样板仓的替换入口，因此这里在入口处
 * 拦截：玩家背包/创造物品栏里有本模组的样板磁盘仓物品时，先替换矩阵内的 T3 普通样板仓；T1/T2
 * 仍按上游规则用升级材料升级。没有磁盘仓物品时原样放行，保持上游行为不变。</p>
 */
@Mixin(value = MatrixControllerBlockEntity.class, remap = false)
public abstract class MatrixControllerUpgradeMixin {

    private Level ae2pattern$level() {
        return ((net.minecraft.world.level.block.entity.BlockEntity) (Object) this).getLevel();
    }

    private BlockPos ae2pattern$blockPos() {
        return ((net.minecraft.world.level.block.entity.BlockEntity) (Object) this).getBlockPos();
    }

    @Inject(method = "upgradePatternStorage", at = @At("HEAD"), cancellable = true)
    private void ae2pattern$upgradeWithDiskStorage(ServerPlayer player, CallbackInfo ci) {
        var diskStorageItem = Ae2ltMatrixPatternDiskStorageRegistrations.ITEM.get();
        if (diskStorageItem == null) {
            return;
        }
        boolean creative = player.getAbilities().instabuild;
        int diskStorageItems = MultiblockAutoBuildSupport.countItem(player, diskStorageItem);
        if (!creative && diskStorageItems <= 0) {
            return;
        }
        ci.cancel();
        ae2pattern$performUpgrade(player, diskStorageItem, creative, diskStorageItems);
    }

    private void ae2pattern$performUpgrade(ServerPlayer player, net.minecraft.world.item.Item diskStorageItem,
            boolean creative, int diskStorageItems) {
        var level = ae2pattern$level();
        if (level == null) {
            return;
        }
        var access = (MatrixControllerAccess) (Object) this;
        MatrixMultiblockScanAttempt attempt = access.ae2pattern$scanCurrent();
        if (attempt.chunksUnavailable()) {
            access.ae2pattern$suspendForUnloadedChunks();
            return;
        }
        if (!attempt.formed()) {
            player.displayClientMessage(Component
                    .translatable("ae2lt.matrix.scan_failed", access.ae2pattern$describeIssues(attempt))
                    .withStyle(ChatFormatting.RED), true);
            return;
        }

        List<MatrixPatternStorageBlockEntity> t1 = new ArrayList<>();
        List<MatrixPatternStorageBlockEntity> t2 = new ArrayList<>();
        List<MatrixPatternStorageBlockEntity> t3 = new ArrayList<>();
        for (var member : attempt.result().patternMembers()) {
            if (!(level.getBlockEntity(member.worldPos()) instanceof MatrixPatternStorageBlockEntity storage)) {
                continue;
            }
            if (storage instanceof MatterWarpingMatrixPatternDiskStorageBlockEntity) {
                continue;
            }
            if (storage.tier() == MatrixPatternStorageTier.T1) {
                t1.add(storage);
            } else if (storage.tier() == MatrixPatternStorageTier.T2) {
                t2.add(storage);
            } else if (storage.tier() == MatrixPatternStorageTier.T3) {
                t3.add(storage);
            }
        }

        if (t1.isEmpty() && t2.isEmpty() && t3.isEmpty()) {
            player.displayClientMessage(
                    Component.translatable("ae2lt.matrix.upgrade_none").withStyle(ChatFormatting.YELLOW), true);
            return;
        }

        var diskStorageBlock = Ae2ltMatrixPatternDiskStorageRegistrations.BLOCK.get();
        int replaceBudget = creative ? t3.size() : Math.min(diskStorageItems, t3.size());
        int replaced = ae2pattern$replaceFromList(t3, replaceBudget, diskStorageBlock);

        if (!creative && replaced > 0) {
            MultiblockAutoBuildSupport.consumeItem(player, diskStorageItem, replaced);
        }

        int upgradedT1 = 0;
        int upgradedT2 = 0;
        boolean missingUpgradeMaterial = false;
        if (!t1.isEmpty() || !t2.isEmpty()) {
            var upgradeItem = ModItems.MATTER_WARPING_MATRIX_PATTERN_STORAGE_UPGRADE.get();
            var lattice = ModItems.DENSE_TOPOLOGICAL_LATTICE.get();
            int availableT1 = creative ? t1.size() : MultiblockAutoBuildSupport.countItem(player, upgradeItem);
            int availableT2 = creative ? t2.size() : MultiblockAutoBuildSupport.countItem(player, lattice);
            int t1UpgradeCount = Math.min(availableT1, t1.size());
            int t2UpgradeCount = Math.min(availableT2, t2.size());
            if (t1UpgradeCount == 0 && t2UpgradeCount == 0) {
                missingUpgradeMaterial = true;
            } else {
                if (t1UpgradeCount > 0) {
                    upgradedT1 = ae2pattern$upgradeNormal(t1, t1UpgradeCount,
                            ModBlocks.MATTER_WARPING_MATRIX_PATTERN_STORAGE_T2.get());
                    if (!creative && upgradedT1 > 0) {
                        MultiblockAutoBuildSupport.consumeItem(player, upgradeItem, upgradedT1);
                    }
                }
                if (t2UpgradeCount > 0) {
                    upgradedT2 = ae2pattern$upgradeNormal(t2, t2UpgradeCount,
                            ModBlocks.MATTER_WARPING_MATRIX_PATTERN_STORAGE_T3.get());
                    if (!creative && upgradedT2 > 0) {
                        MultiblockAutoBuildSupport.consumeItem(player, lattice, upgradedT2);
                    }
                }
            }
        }

        if (replaced > 0 || upgradedT1 + upgradedT2 > 0) {
            ((MatrixControllerBlockEntity) (Object) this).scanAndForm(player);
        }

        if (replaced > 0) {
            player.displayClientMessage(Component.translatable(
                    "message.ae2_pattern_disk.matrix_replaced_with_disk_storage", replaced)
                    .withStyle(ChatFormatting.GREEN), true);
        }
        if (upgradedT1 + upgradedT2 > 0) {
            player.displayClientMessage(
                    Component.translatable("ae2lt.matrix.upgraded_tiers", upgradedT1, upgradedT2)
                            .withStyle(ChatFormatting.GREEN),
                    true);
        }
        if (missingUpgradeMaterial && replaced == 0) {
            player.displayClientMessage(
                    Component.translatable("ae2lt.matrix.upgrade_missing").withStyle(ChatFormatting.RED), true);
        }
    }

    /** 把列表里的 T3 普通样板仓原地替换为磁盘仓；旧仓的普通样板优先存入矩阵端口所连的 ME 网络，放不下才掉落。 */
    private int ae2pattern$replaceFromList(List<MatrixPatternStorageBlockEntity> storages, int budget,
            Block diskStorageBlock) {
        int count = 0;
        while (count < budget && !storages.isEmpty()) {
            var storage = storages.remove(storages.size() - 1);
            var level = ae2pattern$level();
            if (level == null) {
                continue;
            }
            var pos = storage.getBlockPos();
            var oldContents = storage.copyContents();
            var controller = (MatrixControllerBlockEntity) (Object) this;
            for (var stack : oldContents) {
                if (stack.isEmpty()) {
                    continue;
                }
                var key = AEItemKey.of(stack);
                long inserted = key == null ? 0 : controller.insertToNetwork(key, stack.getCount());
                int remaining = stack.getCount() - (int) Math.max(0, Math.min(inserted, stack.getCount()));
                if (remaining > 0) {
                    Block.popResource(level, pos, stack.copyWithCount(remaining));
                }
            }
            level.setBlock(pos, diskStorageBlock.defaultBlockState(), 3);
            if (level.getBlockEntity(pos) instanceof MatterWarpingMatrixPatternDiskStorageBlockEntity newStorage) {
                newStorage.setControllerPos(ae2pattern$blockPos());
            }
            count++;
        }
        return count;
    }

    /** 按上游原地升级口径，把普通 T1/T2 样板仓连同内部样板升级为下一级。 */
    private int ae2pattern$upgradeNormal(List<MatrixPatternStorageBlockEntity> storages, int budget, Block newBlock) {
        int count = 0;
        while (count < budget && !storages.isEmpty()) {
            var storage = storages.remove(storages.size() - 1);
            var level = ae2pattern$level();
            if (level == null) {
                continue;
            }
            var pos = storage.getBlockPos();
            var oldContents = storage.copyContents();
            level.setBlock(pos, newBlock.defaultBlockState(), 3);
            if (level.getBlockEntity(pos) instanceof MatrixPatternStorageBlockEntity newStorage) {
                newStorage.loadContents(oldContents);
                newStorage.setControllerPos(ae2pattern$blockPos());
            }
            count++;
        }
        return count;
    }
}
