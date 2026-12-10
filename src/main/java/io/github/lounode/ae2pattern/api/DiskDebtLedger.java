package io.github.lounode.ae2pattern.api;

/**
 * 欠账的三条算术，单独放在一处：不碰 {@code ItemStack}，所以能在纯 JUnit 里钉住。
 *
 * <p>{@code PatternDiskContents} 是 record，类一加载就会初始化它的 {@code CODEC}（连带 {@code ItemStack}），
 * 纯 JUnit 起不来。把会出错的算术挪到这里，是这块唯一能被测试覆盖的部分。</p>
 */
final class DiskDebtLedger {

    private DiskDebtLedger() {
    }

    /**
     * 能装几张：标称容量减欠账，至少留一张。
     *
     * <p>留一张是为了不把盘锁死——抵满债的盘还得能写进一张样板（写盘省下的空白优先抵债），否则这张盘除了拆掉
     * 没有别的出路。</p>
     */
    static int effectiveCapacity(int capacity, int debt) {
        return Math.max(1, capacity - debt);
    }

    /** 取走一张之后欠几张：+1，封顶在标称容量（再多也没有意义，上限已经压到 1 了）。 */
    static int afterTake(int capacity, int debt) {
        return Math.min(capacity, debt + 1);
    }

    /** 还一张之后欠几张：-1，不欠账时保持 0。 */
    static int afterRepay(int debt) {
        return Math.max(0, debt - 1);
    }
}
