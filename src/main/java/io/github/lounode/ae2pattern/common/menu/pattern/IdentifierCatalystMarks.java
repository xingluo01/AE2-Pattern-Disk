package io.github.lounode.ae2pattern.common.menu.pattern;

import org.jetbrains.annotations.Nullable;

/**
 * 「标识符型催化剂」的磁盘标记规则：同一配方类别下，靠一个标识物（压印模板、仪式五芒星阵、模具……）
 * 区分配方时，用这个标识物的可读名当前缀，拼成 {@code <催化剂名>-<类别标题>}。
 *
 * <p>目前对三个模组做了类通用适配：AE2 压印器（压印模板）、神秘学仪式（五芒星阵）、科能工程压缩机（模具）。
 * 本类只放纯字符串规则；从配方对象或查看器输入里取催化剂名、查类别标题在
 * {@code client/integration/CatalystMarkBridge} 那边做。</p>
 *
 * <p>只落一个前缀：一份配方只找第一个命中的催化剂，不会把多个候选拼成一串。</p>
 */
public final class IdentifierCatalystMarks {

    /** AE2 压印器的 JEI 配方类型 uid 与 EMI 类别 id（两边一致）。 */
    public static final String AE_INSCRIBER_CATEGORY_ID = "ae2:inscriber";
    /** 神秘学仪式（Occultism）的 JEI 配方类型 uid 与 EMI 类别 id。 */
    public static final String OCCULTISM_RITUAL_CATEGORY_ID = "occultism:ritual";
    /** 科能工程压缩机的 JEI 配方类型 uid 与 EMI 类别 id。 */
    public static final String KENERGY_COMPRESSOR_CATEGORY_ID = "kenergyengineering:compressor";

    /** 类别标题的固定翻译键：不随玩家装的是 EMI 还是 JEI 变来变去（神秘学两边标题就不一样）。 */
    public static final String AE_INSCRIBER_TITLE_KEY = "block.ae2.inscriber";
    public static final String OCCULTISM_RITUAL_TITLE_KEY = "occultism.jei.ritual";
    public static final String KENERGY_COMPRESSOR_TITLE_KEY = "block.kenergyengineering.machine_compressor";

    /** 模具物品的通用标签（科能工程压缩机按它认模具）。 */
    public static final String MOULDS_TAG_ID = "c:moulds";
    /** 标签没加载时的兜底：科能工程的模具物品 id 前缀。 */
    public static final String KENERGY_MOULD_ID_PREFIX = "kenergyengineering:mould_";

    private static final String TITLE_SEPARATOR = "-";

    private IdentifierCatalystMarks() {
    }

    /** 这个配方类别是否走标识符催化剂前缀。 */
    public static boolean isAdaptedCategory(@Nullable String categoryId) {
        return titleKeyOf(categoryId) != null;
    }

    /** 这个类别的固定标题翻译键；不在适配列表里返回空。 */
    @Nullable
    public static String titleKeyOf(@Nullable String categoryId) {
        if (categoryId == null) {
            return null;
        }
        return switch (categoryId) {
            case AE_INSCRIBER_CATEGORY_ID -> AE_INSCRIBER_TITLE_KEY;
            case OCCULTISM_RITUAL_CATEGORY_ID -> OCCULTISM_RITUAL_TITLE_KEY;
            case KENERGY_COMPRESSOR_CATEGORY_ID -> KENERGY_COMPRESSOR_TITLE_KEY;
            default -> null;
        };
    }

    /**
     * 神秘学五芒星阵（multiblock）的本地化键：{@code multiblock.<命名空间>.<路径>}，
     * 与 Occultism 自己渲染五芒星阵名字用的是同一个键。
     */
    @Nullable
    public static String pentacleNameKey(@Nullable String namespace, @Nullable String path) {
        if (namespace == null || namespace.isBlank() || path == null || path.isBlank()) {
            return null;
        }
        return "multiblock." + namespace.strip() + "." + path.strip();
    }

    /** 物品 id 是不是科能工程的模具（标签没加载时的兜底判断）。 */
    public static boolean isKenergyMouldId(@Nullable String itemId) {
        return itemId != null && itemId.startsWith(KENERGY_MOULD_ID_PREFIX);
    }

    /**
     * 前缀标记正文（{@code #} 之后那一段）：催化剂名 + '-' + 类别标题。
     * 任一侧为空时返回空串——没有催化剂就不该造前缀，调用方保持原类别 id。
     */
    public static String prefixedMark(@Nullable String catalystName, @Nullable String categoryTitle) {
        var catalyst = catalystName == null ? "" : catalystName.strip();
        var title = categoryTitle == null ? "" : categoryTitle.strip();
        if (catalyst.isEmpty() || title.isEmpty()) {
            return "";
        }
        return catalyst + TITLE_SEPARATOR + title;
    }
}