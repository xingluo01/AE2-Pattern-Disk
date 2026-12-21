package io.github.lounode.ae2pattern.common.logic;

import java.util.Arrays;

import org.jetbrains.annotations.Nullable;

import appeng.api.config.CpuSelectionMode;

/**
 * 批处理装配室每个存储元件槽的独立配置：使用优先级与可接收的请求来源。
 *
 * <p>优先级高的元件先被使用，低的置后；优先级相同的元件里，空元件优先于已有内容的元件。请求来源的
 * 三态与 AE2 合成 CPU 的筛选开关同口径，直接复用 {@link CpuSelectionMode}：</p>
 * <ul>
 *   <li>{@link CpuSelectionMode#ANY}：玩家与自动化请求都接收；</li>
 *   <li>{@link CpuSelectionMode#PLAYER_ONLY}：只接收玩家请求；</li>
 *   <li>{@link CpuSelectionMode#MACHINE_ONLY}：只接收自动化系统请求。</li>
 * </ul>
 *
 * <p>来源未知（{@code null}）时不筛选，任何元件都接收——这样没有携带来源信息的第三方推送不会因为
 * 某个元件被设成单一来源而突然无处可放。</p>
 */
public final class CellSlotSettings {

    private final int[] priorities;
    private final CpuSelectionMode[] modes;

    public CellSlotSettings(int slotCount) {
        this.priorities = new int[Math.max(0, slotCount)];
        this.modes = new CpuSelectionMode[this.priorities.length];
        Arrays.fill(this.modes, CpuSelectionMode.ANY);
    }

    public int slotCount() {
        return priorities.length;
    }

    public int priority(int slot) {
        return isValidSlot(slot) ? priorities[slot] : 0;
    }

    public void setPriority(int slot, int value) {
        if (isValidSlot(slot)) {
            priorities[slot] = value;
        }
    }

    public CpuSelectionMode mode(int slot) {
        return isValidSlot(slot) ? modes[slot] : CpuSelectionMode.ANY;
    }

    public void setMode(int slot, @Nullable CpuSelectionMode mode) {
        if (isValidSlot(slot)) {
            modes[slot] = mode == null ? CpuSelectionMode.ANY : mode;
        }
    }

    /** 三态轮换：不限 → 只玩家 → 只自动化 → 不限，与 AE2 合成 CPU 的筛选按钮同顺序。 */
    public static CpuSelectionMode nextMode(@Nullable CpuSelectionMode current) {
        if (current == null) {
            return CpuSelectionMode.ANY;
        }
        return switch (current) {
            case ANY -> CpuSelectionMode.PLAYER_ONLY;
            case PLAYER_ONLY -> CpuSelectionMode.MACHINE_ONLY;
            case MACHINE_ONLY -> CpuSelectionMode.ANY;
        };
    }

    /**
     * 元件 {@code slot} 是否接收来自 {@code source} 的原料；来源未知时不筛选。
     */
    public boolean accepts(int slot, @Nullable BatchRequestSource source) {
        return accepts(mode(slot), source);
    }

    public static boolean accepts(CpuSelectionMode mode, @Nullable BatchRequestSource source) {
        if (source == null || mode == null || mode == CpuSelectionMode.ANY) {
            return true;
        }
        return source == BatchRequestSource.PLAYER
                ? mode == CpuSelectionMode.PLAYER_ONLY
                : mode == CpuSelectionMode.MACHINE_ONLY;
    }

    /** 清空全部配置，恢复为优先级 0、来源不限。 */
    public void reset() {
        Arrays.fill(priorities, 0);
        Arrays.fill(modes, CpuSelectionMode.ANY);
    }

    private boolean isValidSlot(int slot) {
        return slot >= 0 && slot < priorities.length;
    }
}