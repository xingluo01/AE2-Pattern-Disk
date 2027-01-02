package io.github.lounode.ae2pattern.common.pattern;

/**
 * ME样板转存器「将样板导入样板磁盘」方向下的三种子模式。
 *
 * <ul>
 *   <li>{@link #COPY} 复制：把左侧唯一一张样板磁盘的配方复制到右侧样板磁盘，源盘内容保留。</li>
 *   <li>{@link #TRANSFER} 转存：把左侧的编码样板或样板磁盘的配方转入右侧样板磁盘；编码样板每写入一张向输出槽放一张空白样板，盘间搬运不记账。</li>
 *   <li>{@link #IMPORT} 导入：在转存的基础上，还会从 ME 网络抽取样板与配方写入右侧样板磁盘。</li>
 * </ul>
 */
public enum TransferMode {
    COPY,
    TRANSFER,
    IMPORT,
}