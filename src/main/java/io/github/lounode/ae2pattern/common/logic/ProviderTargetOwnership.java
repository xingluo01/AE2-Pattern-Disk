package io.github.lounode.ae2pattern.common.logic;

import java.lang.ref.WeakReference;
import java.util.HashMap;
import java.util.Map;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntity;

import org.jetbrains.annotations.Nullable;

import appeng.api.crafting.IPatternDetails;

/**
 * 智能阻挡的目标归属账本：按「相邻坐标 + 接入面」记住该目标上一次成功收下的是哪张样板。
 *
 * <p>判定只看归属和目标里有没有样板输入（见 {@link ProviderBlockingRules}），不扫目标里的其它物品——所以升级卡、
 * 产物、内部缓冲不会把目标锁死。记忆是运行时状态，不落盘；读档、拆机、换阻挡档时清空。</p>
 *
 * <p>归属带方块与方块实体的身份校验：目标被换掉（不同方块或不同方块实体实例）时旧记录当场作废，不会把新机器
 * 当成上一台机器的延续。方块实体只弱引用，避免把失效的目标实体留到区块卸载之后。</p>
 */
final class ProviderTargetOwnership {

    private final Map<TargetKey, Entry> owners = new HashMap<>();

    boolean isOwnedBy(BlockPos targetPos, Direction accessSide, @Nullable BlockEntity targetBe, Block targetBlock,
            IPatternDetails pattern) {
        var key = new TargetKey(targetPos, accessSide);
        var entry = owners.get(key);
        if (entry == null) {
            return false;
        }
        if (!entry.matches(targetBe, targetBlock)) {
            owners.remove(key);
            return false;
        }
        return entry.pattern() == pattern;
    }

    void claim(BlockPos targetPos, Direction accessSide, @Nullable BlockEntity targetBe, Block targetBlock,
            IPatternDetails pattern) {
        owners.put(new TargetKey(targetPos, accessSide),
                new Entry(pattern, targetBlock, targetBe == null ? null : new WeakReference<>(targetBe)));
    }

    void clear() {
        owners.clear();
    }

    private record TargetKey(BlockPos pos, Direction accessSide) {
    }

    private record Entry(IPatternDetails pattern, Block targetBlock,
            @Nullable WeakReference<BlockEntity> targetBe) {

        boolean matches(@Nullable BlockEntity currentBe, Block currentBlock) {
            if (this.targetBlock != currentBlock) {
                return false;
            }
            return (targetBe == null ? null : targetBe.get()) == currentBe;
        }
    }
}