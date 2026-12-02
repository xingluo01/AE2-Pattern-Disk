package io.github.lounode.ae2pattern.integration.twinstar;

import org.junit.jupiter.api.Test;

import appeng.api.crafting.IPatternDetails;
import appeng.api.networking.crafting.ICraftingProvider;
import appeng.api.stacks.KeyCounter;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.mockito.Mockito.mock;

/** 动态代理要满足上游接口的形状：{@code maxRuns}、{@code push} 与登记表去重用的 {@code equals}。 */
class TwinStarBatcherTest {

    /** 与 {@code com.lumina.twinstar.api.PushBatcher} 同形。 */
    public interface Batcher {
        long maxRuns(ICraftingProvider provider, IPatternDetails pattern, long wanted);

        default boolean push(ICraftingProvider provider, IPatternDetails pattern, KeyCounter[] inputs, long runs) {
            return provider.pushPattern(pattern, inputs);
        }
    }

    private static Batcher batcher() {
        return (Batcher) TwinStarIntegration.batcher(Batcher.class);
    }

    @Test
    void otherProvidersAreNotBatched() {
        var other = mock(ICraftingProvider.class);

        assertEquals(1L, batcher().maxRuns(other, mock(IPatternDetails.class), 500L));
        assertFalse(batcher().push(other, mock(IPatternDetails.class), new KeyCounter[0], 500L));
    }

    @Test
    void theProxyKeepsObjectIdentity() {
        var first = batcher();

        assertEquals(first, first);
        assertNotEquals(first, batcher());
    }
}
