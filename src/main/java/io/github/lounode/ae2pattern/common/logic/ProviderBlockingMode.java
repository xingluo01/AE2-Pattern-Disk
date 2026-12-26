package io.github.lounode.ae2pattern.common.logic;

/**
 * 样板磁盘供应器的阻挡模式（三档轮换）。
 *
 * <p>AE2 自带的 {@code Settings.BLOCKING_MODE} 只有开关两态，而且判据固定为「目标里出现任一已装样板的输入就挡」。
 * 这里把三档放进本模组自己的字段：{@link #DEFAULT} 与 {@link #ALL} 完全交回父类（同时把 AE2 的开关同步成
 * 对应值，第三方读那个设置时口径一致），{@link #SMART} 才由本类接管投递路径做自己的判据。</p>
 *
 * <p><b>常量顺序即协议</b>：这个枚举经 {@code @GuiSync} 按 ordinal 同步，重排或插队会让客户端读错档位。</p>
 */
public enum ProviderBlockingMode {
    /** 不阻挡：与 AE2 原生「关」一致。 */
    DEFAULT,
    /** 阻挡：目标里只要出现任一已装样板的原材料就换一个目标（AE2 原生「开」）。 */
    ALL,
    /**
     * 智能阻挡：目标按「上一次成功收下的样板」归属，同一张样板可以持续往里堆，别的样板要等目标原料清空。
     *
     * <p>判定不扫描目标里的全部物品，只看两个事实：目标是否归当前样板所有；目标里是否出现任一已装样板的输入。
     * 同归属放行（吃并行/速度升级要靠它）；未归属且含样板输入则换一个目标；未归属但目标空或只有产物/升级卡等
     * 非样板输入物时放行，先到先得。归属记忆不落盘，读档、拆机、换阻挡档时清空。</p>
     */
    SMART;

    public ProviderBlockingMode next() {
        return switch (this) {
            case DEFAULT -> ALL;
            case ALL -> SMART;
            case SMART -> DEFAULT;
        };
    }
}