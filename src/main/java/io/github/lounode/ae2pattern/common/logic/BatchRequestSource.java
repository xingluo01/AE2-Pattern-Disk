package io.github.lounode.ae2pattern.common.logic;

/**
 * 合成请求的来源：玩家手动下单，或自动化系统（CPU / 第三方批量接口）下单。
 *
 * <p>只描述「谁发起了这次合成」，不描述具体是哪个玩家或哪台机器。存储元件的接收筛选与它比较，
 * 见 {@link CellSlotSettings#accepts}。{@code null} 表示来源未知，按不筛选处理。</p>
 */
public enum BatchRequestSource {
    PLAYER,
    AUTOMATION
}