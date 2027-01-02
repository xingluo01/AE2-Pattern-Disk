package io.github.lounode.ae2pattern.integration.ae2lt.matrix;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;

import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Block;

import appeng.api.stacks.AEItemKey;

import com.moakiee.ae2lt.blockentity.MatrixControllerBlockEntity;
import com.moakiee.ae2lt.blockentity.MatrixPatternStorageBlockEntity;
import com.moakiee.ae2lt.logic.craft.MatrixMultiblockScanAttempt;
import com.moakiee.ae2lt.logic.craft.MatrixPatternStorageTier;

import io.github.lounode.ae2pattern.common.logic.ProviderUpgradeInteractions;
import io.github.lounode.ae2pattern.common.logic.UpgradeItemSupport;
import io.github.lounode.ae2pattern.common.logic.UpgradeUseHandler;
import io.github.lounode.ae2pattern.mixin.ae2lt.MatrixControllerAccess;

/**
 * 天枢物质扭曲矩阵控制器：把矩阵内的 T3 普通样板仓替换为天枢物质扭曲矩阵样板磁盘仓，
 * 旧仓中的样板直接送回矩阵端口所连的 ME 网络。右键替换一个，Shift+右键按手持数量尽量多替换。
 */
public final class Ae2ltMatrixUpgradeHandler implements UpgradeUseHandler {

    public static final Ae2ltMatrixUpgradeHandler INSTANCE = new Ae2ltMatrixUpgradeHandler();

    private Ae2ltMatrixUpgradeHandler() {}

    public static void register() {
        ProviderUpgradeInteractions.registerSpecialHandler("ae2lt:matter_warping_matrix_controller", INSTANCE);
    }

    @Override
    public int upgrade(ServerLevel level, BlockPos clickedPos, ServerPlayer player, ItemStack stack, boolean bulk) {
        if (!(level.getBlockEntity(clickedPos) instanceof MatrixControllerBlockEntity controller)) {
            return 0;
        }
        MatrixControllerAccess access = (MatrixControllerAccess) (Object) controller;
        MatrixMultiblockScanAttempt attempt = access.ae2pattern$scanCurrent();
        if (attempt.chunksUnavailable()) {
            access.ae2pattern$suspendForUnloadedChunks();
            return 0;
        }
        if (!attempt.formed()) {
            return 0;
        }

        List<MatrixPatternStorageBlockEntity> t3 = new ArrayList<>();
        for (var member : attempt.result().patternMembers()) {
            if (level.getBlockEntity(member.worldPos()) instanceof MatrixPatternStorageBlockEntity storage
                    && !(storage instanceof MatterWarpingMatrixPatternDiskStorageBlockEntity)
                    && storage.tier() == MatrixPatternStorageTier.T3) {
                t3.add(storage);
            }
        }
        t3.sort(Comparator.comparing(storage -> storage.getBlockPos()));
        int limit = UpgradeItemSupport.maxReplacements(player, stack, t3.size(), bulk);
        if (limit <= 0) {
            return 0;
        }
        Block diskStorageBlock = Ae2ltMatrixPatternDiskStorageRegistrations.BLOCK.get();
        if (diskStorageBlock == null) {
            return 0;
        }

        int replaced = 0;
        for (int i = 0; i < limit && i < t3.size(); i++) {
            MatrixPatternStorageBlockEntity storage = t3.get(i);
            BlockPos pos = storage.getBlockPos();
            List<ItemStack> oldContents = storage.copyContents();
            for (ItemStack content : oldContents) {
                if (content.isEmpty()) {
                    continue;
                }
                AEItemKey key = AEItemKey.of(content);
                long inserted = key == null ? 0 : controller.insertToNetwork(key, content.getCount());
                int remaining = content.getCount() - (int) Math.max(0L, Math.min(inserted, content.getCount()));
                if (remaining > 0) {
                    Block.popResource(level, pos, content.copyWithCount(remaining));
                }
            }
            level.setBlock(pos, diskStorageBlock.defaultBlockState(), Block.UPDATE_ALL);
            if (level.getBlockEntity(pos) instanceof MatterWarpingMatrixPatternDiskStorageBlockEntity newStorage) {
                newStorage.setControllerPos(controller.getBlockPos());
            }
            replaced++;
        }
        if (replaced > 0) {
            controller.scanAndForm(player);
        }
        return replaced;
    }
}
