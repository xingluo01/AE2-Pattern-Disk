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
     * 能装几张：标称容量减欠账，可以减到 0（欠满就是一张也装不下）。
     *
     * <p>不留下限，因为垫出去的空白样板本来就是 ME 网络的：债由所在机器的每秒补扣从网络里扣，网络里一直
     * 没有就一直是 0 格，等网络补上再自己恢复——不需要靠"留一格还能写"来给玩家留台阶。</p>
     */
    static int effectiveCapacity(int capacity, int debt) {
        return Math.max(0, capacity - debt);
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
