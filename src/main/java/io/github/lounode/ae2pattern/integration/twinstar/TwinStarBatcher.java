package io.github.lounode.ae2pattern.integration.twinstar;

import appeng.api.crafting.IPatternDetails;
import appeng.api.networking.crafting.ICraftingProvider;
import appeng.api.stacks.KeyCounter;

import com.lumina.twinstar.api.PushBatcher;

import io.github.lounode.ae2pattern.common.block.entity.BatchAssemblerBlockEntity;

/**
 * 批处理装配室在双星合成引擎里的整批查询：引擎先问能收几份，再把多份一次性交过来。
 * 单份派发仍走 AE2 的 {@code pushPattern}，不经过这里。
 */
final class TwinStarBatcher implements PushBatcher {

    /** 别人的 provider 答 1（不整批）；本机答元件缓冲还装得下几份。 */
    @Override
    public long maxRuns(ICraftingProvider provider, IPatternDetails pattern, long wanted) {
        if (!(provider instanceof BatchAssemblerBlockEntity machine)) {
            return 1L;
        }
        return batchRuns(wanted, machine.availableParallelSlotsFor(pattern));
    }

    /** 报给引擎的份数：不超过 {@code wanted}，也不超过缓冲容量。装不下时返回 0，上游遇 0 会退回单份派发。 */
    static long batchRuns(long wanted, long capacity) {
        return Math.min(wanted, capacity);
    }

    /** 全有或全无：拒收时机器自己回滚已投进元件的部分，引擎照原样退料。 */
    @Override
    public boolean push(ICraftingProvider provider, IPatternDetails pattern, KeyCounter[] inputs, long runs) {
        return provider instanceof BatchAssemblerBlockEntity machine
                && machine.acceptPatternBatch(pattern, inputs, runs);
    }
}
