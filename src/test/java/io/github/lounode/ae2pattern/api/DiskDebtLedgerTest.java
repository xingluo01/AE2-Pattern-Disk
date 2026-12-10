package io.github.lounode.ae2pattern.api;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;

/**
 * 欠账算术：取走记一张、上限随债缩小、抵满也要留一格、还到 0 不为负。
 *
 * <p>只测 {@link DiskDebtLedger}：{@code PatternDiskContents} 一加载就会初始化它的 {@code CODEC}
 * （连带 {@code ItemStack}），纯 JUnit 起不来（见 ARCHITECTURE §3.1 末尾同一条边界）。</p>
 */
class DiskDebtLedgerTest {

    @Test
    void effectiveCapacityShrinksByDebt() {
        assertEquals(4, DiskDebtLedger.effectiveCapacity(4, 0));
        assertEquals(3, DiskDebtLedger.effectiveCapacity(4, 1));
        assertEquals(1, DiskDebtLedger.effectiveCapacity(4, 3));
    }

    @Test
    void effectiveCapacityKeepsOneSlotWhenDebtFillsTheDisk() {
        assertEquals(1, DiskDebtLedger.effectiveCapacity(4, 4), "抵满也要留一格，否则没法写一张进来抵债");
        assertEquals(1, DiskDebtLedger.effectiveCapacity(1, 1));
    }

    @Test
    void takingAddsOneDebtUpToCapacity() {
        assertEquals(1, DiskDebtLedger.afterTake(4, 0));
        assertEquals(4, DiskDebtLedger.afterTake(4, 3));
        assertEquals(4, DiskDebtLedger.afterTake(4, 4), "封顶在标称容量");
    }

    @Test
    void repayingLowersDebtButNeverBelowZero() {
        assertEquals(1, DiskDebtLedger.afterRepay(2));
        assertEquals(0, DiskDebtLedger.afterRepay(1));
        assertEquals(0, DiskDebtLedger.afterRepay(0));
    }
}
