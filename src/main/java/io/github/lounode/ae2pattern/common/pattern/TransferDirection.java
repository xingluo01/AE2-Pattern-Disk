package io.github.lounode.ae2pattern.common.pattern;

/**
 * ME样板转存器的搬运方向。
 *
 * <ul>
 *   <li>{@link #EXPORT} 倒出样板：左侧样板磁盘 → 右侧编码样板，每张从网络扣一张空白样板。</li>
 *   <li>{@link #IMPORT} 将样板导入样板磁盘：左侧编码样板与网络来源 → 右侧样板磁盘，具体的搬运方式由
 *       {@link TransferMode} 决定。</li>
 * </ul>
 */
public enum TransferDirection {
    EXPORT,
    IMPORT,
}