package io.github.lounode.ae2pattern.common.logic;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;

/** 元件使用顺序：高优先级先、同优先级空元件先、同档保持槽位顺序，且只保留被允许的槽位。 */
class CellBufferOrderTest {

    @Test
    void higherPriorityWinsAndEmptyBreaksTies() {
        int[] priorities = { 0, 10, 10, 5 };
        boolean[] empty = { true, false, true, true };
        boolean[] allowed = { true, true, true, true };

        assertArrayEquals(new int[] { 2, 1, 3, 0 },
                CellBuffer.orderedIndices(priorities, empty, allowed, true));
    }

    @Test
    void sourceFilteredSlotsAreDroppedBeforeOrdering() {
        int[] priorities = { 0, 10, 10, 5 };
        boolean[] empty = { true, false, true, true };
        boolean[] allowed = { true, true, false, true };

        assertArrayEquals(new int[] { 1, 3, 0 },
                CellBuffer.orderedIndices(priorities, empty, allowed, true));
    }

    @Test
    void extractionIgnoresEmptyPreferenceAndKeepsSlotOrderWithinPriority() {
        int[] priorities = { 4, 4, 4 };
        boolean[] empty = { false, true, false };
        boolean[] allowed = { true, true, true };

        assertArrayEquals(new int[] { 0, 1, 2 },
                CellBuffer.orderedIndices(priorities, empty, allowed, false));
    }

    @Test
    void noAllowedSlotsYieldsEmptyOrder() {
        assertArrayEquals(new int[0],
                CellBuffer.orderedIndices(new int[] { 1, 2 }, new boolean[] { false, false },
                        new boolean[] { false, false }, true));
    }
}