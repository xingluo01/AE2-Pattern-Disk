package io.github.lounode.ae2pattern.common.logic;

import java.util.concurrent.atomic.AtomicInteger;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;

/** 加速卡决定同时承纳的样板下单线程（也是分析线程）数：每张翻倍，四张封顶 16。 */
class BatchPatternAnalyserTest {

    @Test
    void concurrencyDoublesPerCardAndCapsAtSixteen() {
        var cards = new AtomicInteger();
        var analyser = new BatchPatternAnalyser(cards::get, () -> null);

        for (int expected : new int[] { 1, 2, 4, 8, 16 }) {
            cards.set(Integer.numberOfTrailingZeros(expected));
            assertEquals(expected, analyser.maxThreads());
        }
        cards.set(9);
        assertEquals(16, analyser.maxThreads(), "超过四张卡仍夹在 16 条线程");
        cards.set(-1);
        assertEquals(1, analyser.maxThreads());
    }
}