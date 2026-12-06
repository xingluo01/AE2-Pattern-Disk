package io.github.lounode.ae2pattern.integration.twinstar;

import appeng.api.crafting.IPatternDetails;
import appeng.api.networking.crafting.ICraftingProvider;
import appeng.api.stacks.KeyCounter;

import com.lumina.twinstar.api.PushBatcher;

import io.github.lounode.ae2pattern.common.block.entity.BatchAssemblerBlockEntity;

/**
 * 批处理装配室在雙星合成引擎里的整批查询。
 *
 * <p>引擎问两件事：这个 provider 一次能收几份（{@code maxRuns}），以及把多份交给它（{@code push}，材料是
 * 总量，与 {@code acceptPatternBatch} 同口径）。单份派发仍走 AE2 的 {@code pushPattern}，不经过这里。</p>
 */
final class TwinStarBatcher implements PushBatcher {

    /** 别人的 provider 一律答 1（不整批）；本机答元件缓冲还装得下几份。 */
    @Override
    public long maxRuns(ICraftingProvider provider, IPatternDetails pattern, long wanted) {
        if (provider instanceof BatchAssemblerBlockEntity machine && !machine.isBusy()) {
            return Math.max(1L, Math.min(wanted, machine.availableParallelSlotsFor(pattern)));
        }
        return 1L;
    }

    /** 全有或全无：拒收时机器自己把已投进元件的部分抽回，引擎照原样退料。 */
    @Override
    public boolean push(ICraftingProvider provider, IPatternDetails pattern, KeyCounter[] inputs, long runs) {
        return provider instanceof BatchAssemblerBlockEntity machine
                && machine.acceptPatternBatch(pattern, inputs, runs);
    }
}
