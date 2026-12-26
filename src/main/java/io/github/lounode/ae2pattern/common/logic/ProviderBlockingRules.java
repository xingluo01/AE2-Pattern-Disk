package io.github.lounode.ae2pattern.common.logic;

/**
 * 智能阻挡的判定规则：目标归属 + 原版「目标是否含有已装样板输入」的组合。
 *
 * <p>「智能阻挡」不再是「目标里所有东西都必须属于本样板」的补集判据。现在的口径是：</p>
 * <ul>
 *   <li>目标上一次成功收下的就是当前样板 → 放行，同配方可以继续堆（并行与速度升级要靠它）；</li>
 *   <li>目标尚未归属当前样板，且目标里已有任一已装样板的输入 → 换一个目标（原版阻挡的判据）；</li>
 *   <li>目标尚未归属当前样板，但目标里没有任何样板输入（空、或只有产物/升级卡等）→ 放行，先到先得。</li>
 * </ul>
 *
 * <p>这样目标里的升级卡、产物、内部缓冲不参与判定，不会把机器锁死；重叠配方的区分由「目标归谁」的记忆完成。
 * 目标里是否含有样板输入的检查沿用 AE2 的 {@code containsPatternInput}（对全部已装样板的输入并集，已
 * {@code dropSecondary}），与父类同口径。</p>
 */
public final class ProviderBlockingRules {

    private ProviderBlockingRules() {
    }

    /**
     * @param ownedByCurrentPattern         该目标上一次成功收下的样板是否就是当前样板
     * @param targetContainsAnyPatternInput 目标内容里是否出现任一已装样板的输入
     * @return 是否应当跳过这个目标
     */
    public static boolean isBlocked(boolean ownedByCurrentPattern, boolean targetContainsAnyPatternInput) {
        return !ownedByCurrentPattern && targetContainsAnyPatternInput;
    }
}