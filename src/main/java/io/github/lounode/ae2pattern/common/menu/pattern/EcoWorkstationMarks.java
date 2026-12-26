package io.github.lounode.ae2pattern.common.menu.pattern;

import java.util.List;

import org.jetbrains.annotations.Nullable;

import net.minecraft.resources.ResourceLocation;

/**
 * ECO 大型集成工作站的磁盘标记规则：一个配方组可能被多个模块（配方升级卡）解锁，磁盘上却只落一个标记。
 *
 * <p>ECO 只注册了一个配方类别（{@code neoecoae:large_integrated_working_station}），类别 id 里看不出
 * 升级卡；模块要从配方组上问。本类只放不依赖 ECO 类型的纯字符串规则，查组、取模块短名与拼出最终标记在
 * {@code client/integration/neoecoae} 那边做。</p>
 *
 * <p><b>只落一个</b>：选模块按配置列表的顺序来，第一个在配方支持列表里的模块胜出，后面的候选不再看——
 * 这样每次导入填到搜索栏里的只有一个前缀标记，不会因为支持多张卡就拼出好几个。</p>
 */
public final class EcoWorkstationMarks {

    /** ECO 大型集成工作站的 JEI 配方类型 uid 与 EMI 类别 id（两边一致）。 */
    public static final String LARGE_WORKSTATION_CATEGORY_ID = "neoecoae:large_integrated_working_station";

    /** 模块短名与类别标题之间的分隔符，与自动上传的写法一致：{@code 水晶科技-大型集成工作站}。 */
    private static final String TITLE_SEPARATOR = "-";

    private EcoWorkstationMarks() {
    }

    /**
     * 从配方支持的模块里选出唯一一个。
     *
     * <p>配置列表的顺序就是优先级：先列出的模块赢；配置里没提到的模块排在后面，按候选自己的顺序兜底
     * （ECO 的 {@code supportedModules()} 已排好序，结果对同一份配方稳定）。没有候选时返回空——这份配方
     * 不需要升级卡，调用方照旧用类别 id，不凭空造前缀。</p>
     *
     * @param priority         配置里按优先级排列的模块 id（坏条目单独跳过）
     * @param supportedModules 配方组 {@code supportedModules()} 给出的候选 id
     */
    @Nullable
    public static String selectModule(@Nullable List<? extends String> priority,
            @Nullable List<String> supportedModules) {
        if (supportedModules == null || supportedModules.isEmpty()) {
            return null;
        }
        if (priority != null) {
            for (var raw : priority) {
                var id = parseModuleId(raw);
                if (id != null && supportedModules.contains(id)) {
                    return id;
                }
            }
        }
        return supportedModules.get(0);
    }

    /**
     * 前缀标记正文（{@code #} 之后那一段）：模块短名 + '-' + 类别标题。
     * 任一侧为空时退回另一侧，两侧都空时才返回空串。
     */
    public static String prefixedMark(@Nullable String moduleShortTitle, @Nullable String categoryTitle) {
        var module = moduleShortTitle == null ? "" : moduleShortTitle.strip();
        var title = categoryTitle == null ? "" : categoryTitle.strip();
        if (module.isEmpty()) {
            return title;
        }
        if (title.isEmpty()) {
            return module;
        }
        return module + TITLE_SEPARATOR + title;
    }

    /**
     * 这个标记是不是本模组给 ECO 大型集成工作站写的前缀标记（{@code #<模块短名>-<类别标题>}）；
     * 是就返回大型工作站的类别 id，否则返回空。
     *
     * <p>供标记找图标时用：前缀标记按类别标题做子串匹配会同时命中「大型集成工作站」与它的短名
     * 「集成工作站」（那是单方块那台机器的类别），必须在这里明确归到大型工作站。</p>
     */
    @Nullable
    public static ResourceLocation prefixedCategoryOf(@Nullable String mark, @Nullable String categoryTitle) {
        if (mark == null || !mark.startsWith("#") || categoryTitle == null) {
            return null;
        }
        var title = categoryTitle.strip();
        if (title.isEmpty()) {
            return null;
        }
        var body = mark.substring(1);
        var suffix = TITLE_SEPARATOR + title;
        if (body.length() <= suffix.length() || !body.endsWith(suffix)) {
            return null;
        }
        return ResourceLocation.tryParse(LARGE_WORKSTATION_CATEGORY_ID);
    }

    @Nullable
    private static String parseModuleId(@Nullable String raw) {
        if (raw == null) {
            return null;
        }
        var parsed = ResourceLocation.tryParse(raw.strip());
        return parsed == null ? null : parsed.toString();
    }
}