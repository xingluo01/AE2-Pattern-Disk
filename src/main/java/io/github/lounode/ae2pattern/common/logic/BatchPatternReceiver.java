package io.github.lounode.ae2pattern.common.logic;

import org.jetbrains.annotations.Nullable;

import appeng.api.crafting.IPatternDetails;
import appeng.api.stacks.KeyCounter;

/**
 * CPU 整批交接的接收方契约：只暴露「按某个样板还能吃下多少份」与「一次接下整批输入」两问。
 *
 * <p>批处理装配室实现它；注入原版 CPU 的批量派发只通过这个接口认机器，不直接认方块实体类型。
 * 这样派发逻辑可以脱离世界做单元测试，也避免把机器的内部状态带进混入类。</p>
 */
public interface BatchPatternReceiver {

    /** 对给定样板，元件缓冲还能完整吃下多少份配方。 */
    long availableParallelSlotsFor(@Nullable IPatternDetails patternDetails);

    /**
     * 一次接下 {@code craftCount} 份配方的总输入。{@code inputTotal} 是整批总量而不是单份输入；
     * 实现必须全有或全无：返回 {@code false} 时不得改动任何内部状态。
     */
    boolean acceptPatternBatch(IPatternDetails patternDetails, KeyCounter[] inputTotal, long craftCount);

    /**
     * 带请求来源的整批交接：来源为玩家或自动化，未知时传 {@code null}。默认实现忽略来源，转发给
     * 三参版本，兼容未追踪来源的第三方接入路径。
     */
    default boolean acceptPatternBatch(IPatternDetails patternDetails, KeyCounter[] inputTotal, long craftCount,
            @Nullable BatchRequestSource source) {
        return acceptPatternBatch(patternDetails, inputTotal, craftCount);
    }
}