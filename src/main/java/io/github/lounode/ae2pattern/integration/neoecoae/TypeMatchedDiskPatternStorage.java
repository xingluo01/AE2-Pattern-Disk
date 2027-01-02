package io.github.lounode.ae2pattern.integration.neoecoae;

import net.minecraft.world.item.ItemStack;

/**
 * ECO 样板目录在挑选辅助样板写入目标时使用的补充判据：
 * 该宿主是否存在已锁定为这份样板类型、且当前收得下它的样板磁盘。
 *
 * <p>ECO 上游只按总线粒度判断“是否已经有辅助样板”，会先填到一条只带未定型盘的总线上；
 * 实现了本接口的磁盘宿主让目录可以先按磁盘锁定类型匹配，再回落到普通辅助判断。</p>
 */
public interface TypeMatchedDiskPatternStorage {

    boolean hasMatchingTypeDiskFor(ItemStack pattern);
}
