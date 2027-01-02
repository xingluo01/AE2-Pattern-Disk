package io.github.lounode.ae2pattern.client.sort;

import java.util.Comparator;

import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.ItemStack;

import appeng.api.config.SortDir;
import appeng.api.stacks.AEKey;

import io.github.lounode.ae2pattern.config.AEPDConfig;

/**
 * 「附加排序」——按 mod 排序时套用的二级排序口径，以及它是否开启。开关在客户端配置
 * ({@code config/ae2_pattern_disk-client.toml} 的 {@code additional_sort.enabled})，不再挂在某个屏幕上。
 *
 * <p>默认的按 mod 排序在组内比的是名字的字符串（于是 {@code 16k} 排在 {@code 1k} 前面）；打开附加排序后，
 * 组内先按 {@link SortTiers} 里配置的阶层序（基础 &lt; 高级 &lt; 精英…），同阶再按
 * {@link NumericSeries} 的数值序（哪类名字进这一层同样在配置里用正则给定），容量与编号才排得对。开启后对任何
 * AE 界面里按 mod 排序生效（包括 AE2 自己的终端），且跨屏、跨重启持久生效。</p>
 *
 * <p>命名：代码里仍叫 {@code naturalSort}（“自然序开关”），界面上与语言键里叫「附加排序」——
 * 它同时开的是三层（阶层序 + 去数字分组 + 组内数值序），叫附加排序更贴实情；两者指同一件事。</p>
 */
public final class NaturalSort {

    private NaturalSort() {
    }

    /** 客户端配置里的附加排序总开关；配置还没加载时按默认开启处理。 */
    public static boolean isEnabled() {
        try {
            return AEPDConfig.ADDITIONAL_SORT_ENABLED.get();
        } catch (Throwable unavailable) {
            return true;
        }
    }

    /**
     * AE2「按 mod」档在开关打开时用这个，四层口径：
     * <ol>
     *   <li>mod 分组；</li>
     *   <li>配置里的阶层序（{@link SortTiers}；没配到的排在有阶层的后面）；</li>
     *   <li>去掉数字后的文本分组（{@code 1k存储元件} 与 {@code 4k存储元件} 同组，{@code 1k存储组件} 另一组）；</li>
     *   <li>组内按名字的数值序（{@code 1k < 4k < 16k < 64k < 256k < 1M}；参与这一层的名字由
     *       {@link NumericSeries} 按配置里的正则筛出）。</li>
     * </ol>
     */
    public static Comparator<AEKey> aeKeysByMod(SortDir dir) {
        // 模板按名字记一份：一次重排里同一件东西要参与很多次比较，每次重算一遍模板（还要拼字符串）
        // 很浪费。这个 map 活得和比较器一样长——每次重排新建一个，不会跨屏积起来。
        var templates = new java.util.HashMap<String, String>();
        // 阶层序的缓存同理，由这次重排独享（见 SortTiers.ranker）。它夹在 mod 与文本分组之间：命中阶层的
        // 排在没命中的前面，同一阶内再按分组与数值序排。
        var tiers = SortTiers.ranker();
        Comparator<AEKey> ascending = Comparator
                .comparing(AEKey::getModId, String::compareToIgnoreCase)
                .thenComparingInt(tiers::applyAsInt)
                .thenComparing(key -> templates.computeIfAbsent(key.getDisplayName().getString(),
                        NaturalOrder::template), String::compareToIgnoreCase)
                .thenComparing(key -> key.getDisplayName().getString(), NumericSeries.strings());
        return dir == SortDir.DESCENDING ? ascending.reversed() : ascending;
    }

    /** 物品所属 mod 的 id；查不到注册名时给空串（排在所有真 mod 之前，行为与 AE2 的空 id 一致）。 */
    public static String modIdOf(ItemStack stack) {
        ResourceLocation id = BuiltInRegistries.ITEM.getKey(stack.getItem());
        return id == null ? "" : id.getNamespace();
    }

    /**
     * 物品名字的两种口径：{@code natural = false} 是 AE2 那套字面序（大小写不敏感），
     * {@code true} 是数值序（先过 {@link NumericSeries} 的名字门槛，参与的名字排在没参与的前面）。
     * 方向由 {@code dir} 决定。
     */
    public static Comparator<String> names(SortDir dir, boolean natural) {
        Comparator<String> ascending = natural
                ? NumericSeries.strings()
                : String::compareToIgnoreCase;
        return dir == SortDir.DESCENDING ? ascending.reversed() : ascending;
    }
}
