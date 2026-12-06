package io.github.lounode.ae2pattern.integration.twinstar;

import appeng.api.crafting.IPatternDetails;
import appeng.api.networking.crafting.ICraftingProvider;
import appeng.api.stacks.KeyCounter;

import com.lumina.twinstar.api.PushBatcher;

import io.github.lounode.ae2pattern.common.block.entity.BatchAssemblerBlockEntity;

/**
 * 批处理装配室在双星合成引擎里的整批查询。
 *
 * <p>引擎问两件事：这个 provider 一次能收几份（{@code maxRuns}），以及把多份交给它（{@code push}，材料是
 * 总量，与 {@code acceptPatternBatch} 同口径）。单份派发仍走 AE2 的 {@code pushPattern}，不经过这里。</p>
 */
final class TwinStarBatcher implements PushBatcher {

    /** 别人的 provider 一律答 1（不整批）；本机答元件缓冲还装得下几份。 */
    @Override
    public long maxRuns(ICraftingProvider provider, IPatternDetails pattern, long wanted) {
        if (!(provider instanceof BatchAssemblerBlockEntity machine)) {
            return 1L;
        }
        return batchRuns(wanted, machine.availableParallelSlotsFor(pattern));
    }

    /**
     * 报给引擎的份数：不超过它想要的，也不超过元件缓冲真装得下的。
     *
     * <p>{@code 0} 是合法答案——「这一份也收不下」。上游 {@code PushBatchers.maxRuns} 以 1 为起点、取各
     * 适配器答案的最大值，所以 0 与「不参与整批」同义：引擎把这一轮退回单份 {@code pushPattern}，本机在
     * 自己那条收单口径里再判一次，材料由引擎退走。这里不补成 1，免得把「装不下」说成「能收一份」。</p>
     */
    static long batchRuns(long wanted, long capacity) {
        return Math.min(wanted, capacity);
    }

    /** 全有或全无：拒收时机器自己把已投进元件的部分抽回，引擎照原样退料。 */
    @Override
    public boolean push(ICraftingProvider provider, IPatternDetails pattern, KeyCounter[] inputs, long runs) {
        return provider instanceof BatchAssemblerBlockEntity machine
                && machine.acceptPatternBatch(pattern, inputs, runs);
    }
}
