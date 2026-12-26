package io.github.lounode.ae2pattern.client.integration;

import java.util.List;
import java.util.Objects;

import org.jetbrains.annotations.Nullable;

import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.tags.TagKey;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.crafting.RecipeHolder;

import appeng.api.stacks.AEItemKey;
import appeng.api.stacks.GenericStack;
import appeng.recipes.handlers.InscriberProcessType;
import appeng.recipes.handlers.InscriberRecipe;

import io.github.lounode.ae2pattern.common.menu.pattern.IdentifierCatalystMarks;

/**
 * 导入配方时的「标识符型催化剂」标记入口：对三个模组的类通用适配。
 *
 * <ul>
 * <li>AE2 压印器（{@code ae2:inscriber}）：{@code INSCRIBE} 模式下上槽的压印模板（不消耗），用它自己的物品名；
 * {@code PRESS} 模式上下槽是会被消耗的印片，不算模板，不造前缀。</li>
 * <li>神秘学仪式（{@code occultism:ritual}）：五芒星阵（{@code pentacle_id}），名字取
 * {@code multiblock.<命名空间>.<路径>} 的本地化文本。Occultism 不是编译期依赖，靠反射读
 * {@code getPentacleId()}。</li>
 * <li>科能工程压缩机（{@code kenergyengineering:compressor}）：查看器输入里命中 {@code c:moulds}
 * （或 {@code kenergyengineering:mould_} 前缀兜底）的模具物品，用它的物品名。</li>
 * </ul>
 *
 * <p>类通用的骨架是 {@link Rule} 列表：每个模组一条规则（类别 id + 固定标题键 + 取催化剂名的函数），
 * 标题、前缀拼接、异常回退都在共用流程里做。新增一个模组只需要加一条规则与一个取名函数。</p>
 *
 * <p>任何一步认不出来（没有模板 / 没有五芒星阵 / 没有模具、标题取不到）都原样返回 {@code categoryId}，
 * 不让导入流程因为前缀解析失败而中断。</p>
 */
public final class CatalystMarkBridge {

    private static final org.slf4j.Logger LOGGER =
            org.slf4j.LoggerFactory.getLogger("ae2_pattern_disk.marks");

    private static final TagKey<Item> MOULDS_TAG = TagKey.create(Registries.ITEM,
            Objects.requireNonNull(ResourceLocation.tryParse(IdentifierCatalystMarks.MOULDS_TAG_ID)));

    /** 解析异常只报一次：同一批配方可能每份都触发，日志不该刷屏。 */
    private static boolean warned;

    private CatalystMarkBridge() {
    }

    /**
     * 给这次导入的标记正文套一层催化剂前缀；不命中规则或认不出催化剂时原样返回 {@code categoryId}。
     *
     * @param categoryId    配方查看器报告的类别 id（EMI 类别 id 或 JEI 配方类型 uid）
     * @param jeiRecipeBase JEI 侧传入的配方对象（可能是 {@link RecipeHolder}，也可能是配方本身）
     * @param javaRecipe    EMI 侧经配方表查回的 {@code RecipeHolder#value()}（取不到时为空）
     * @param emiRecipe     EMI 侧传入的配方包装（反射兜底找原配方用）
     * @param inputs        这次导入收集到的输入（每槽一组候选），科能工程模具从这里面找
     */
    @Nullable
    public static String resolveMark(@Nullable String categoryId,
            @Nullable Object jeiRecipeBase, @Nullable Object javaRecipe, @Nullable Object emiRecipe,
            @Nullable List<List<GenericStack>> inputs) {
        if (categoryId == null) {
            return null;
        }
        var rule = ruleFor(categoryId);
        if (rule == null) {
            return categoryId;
        }
        try {
            var catalystName = rule.extractor().label(jeiRecipeBase, javaRecipe, emiRecipe, inputs);
            if (catalystName == null || catalystName.isBlank()) {
                return categoryId;
            }
            var categoryTitle = categoryTitle(rule);
            if (categoryTitle == null || categoryTitle.isBlank()) {
                return categoryId;
            }
            var mark = IdentifierCatalystMarks.prefixedMark(catalystName, categoryTitle);
            return mark.isEmpty() ? categoryId : mark;
        } catch (Throwable failed) {
            if (!warned) {
                warned = true;
                LOGGER.warn("解析配方标识符催化剂前缀失败，标记退回类别 id {}；后续同类异常不再重复记录",
                        categoryId, failed);
            }
            return categoryId;
        }
    }

    /** 每条规则的取催化剂名函数：四个来源里按需取，取不到返回空。 */
    @FunctionalInterface
    private interface LabelExtractor {
        @Nullable
        String label(@Nullable Object jeiRecipeBase, @Nullable Object javaRecipe,
                @Nullable Object emiRecipe, @Nullable List<List<GenericStack>> inputs);
    }

    /** 一条模组规则：哪个类别、类别标题用哪个固定翻译键、催化剂名怎么取。 */
    private record Rule(String categoryId, String titleKey, LabelExtractor extractor) {
    }

    private static final List<Rule> RULES = List.of(
            new Rule(IdentifierCatalystMarks.AE_INSCRIBER_CATEGORY_ID,
                    IdentifierCatalystMarks.AE_INSCRIBER_TITLE_KEY,
                    CatalystMarkBridge::aePressLabel),
            new Rule(IdentifierCatalystMarks.OCCULTISM_RITUAL_CATEGORY_ID,
                    IdentifierCatalystMarks.OCCULTISM_RITUAL_TITLE_KEY,
                    CatalystMarkBridge::pentacleLabel),
            new Rule(IdentifierCatalystMarks.KENERGY_COMPRESSOR_CATEGORY_ID,
                    IdentifierCatalystMarks.KENERGY_COMPRESSOR_TITLE_KEY,
                    CatalystMarkBridge::kenergyMouldLabel));

    @Nullable
    private static Rule ruleFor(@Nullable String categoryId) {
        for (var rule : RULES) {
            if (rule.categoryId().equals(categoryId)) {
                return rule;
            }
        }
        return null;
    }

    /**
     * 类别标题：优先用规则里的固定翻译键——三个模组的类别标题不随玩家装 EMI 还是 JEI 改变
     * （Occultism 的 EMI 标题是「仪式」、JEI 是「神秘仪式」，不固定就会两套标记）。
     * 翻译键缺失时才退回查看器给的类别标题。
     */
    @Nullable
    private static String categoryTitle(Rule rule) {
        var key = rule.titleKey();
        if (key != null) {
            var translated = Component.translatable(key).getString();
            if (!translated.isBlank() && !key.equals(translated)) {
                return translated;
            }
        }
        return MarkCategoryTitles.find(rule.categoryId());
    }

    /** AE2 压印器：只认 INSCRIBE 模式的上槽压印模板。 */
    @Nullable
    private static String aePressLabel(@Nullable Object jeiRecipeBase, @Nullable Object javaRecipe,
            @Nullable Object emiRecipe, @Nullable List<List<GenericStack>> inputs) {
        var recipe = findRecipe(jeiRecipeBase, javaRecipe, emiRecipe, InscriberRecipe.class);
        if (recipe == null || recipe.getProcessType() != InscriberProcessType.INSCRIBE) {
            return null;
        }
        var press = recipe.getTopOptional();
        if (press == null || press.isEmpty()) {
            return null;
        }
        var items = press.getItems();
        if (items.length == 0 || items[0].isEmpty()) {
            return null;
        }
        return items[0].getHoverName().getString();
    }

    /** 神秘学仪式：五芒星阵的本地化名，翻译键缺失时退回五芒星阵 id 的路径。 */
    @Nullable
    private static String pentacleLabel(@Nullable Object jeiRecipeBase, @Nullable Object javaRecipe,
            @Nullable Object emiRecipe, @Nullable List<List<GenericStack>> inputs) {
        var pentacleId = pentacleId(jeiRecipeBase, javaRecipe, emiRecipe);
        if (pentacleId == null) {
            return null;
        }
        var key = IdentifierCatalystMarks.pentacleNameKey(pentacleId.getNamespace(), pentacleId.getPath());
        if (key != null) {
            var translated = Component.translatable(key).getString();
            if (!translated.isBlank() && !key.equals(translated)) {
                return translated;
            }
        }
        return pentacleId.getPath();
    }

    /** 科能工程压缩机：输入里第一个模具（标签优先，物品 id 前缀兜底）。 */
    @Nullable
    private static String kenergyMouldLabel(@Nullable Object jeiRecipeBase, @Nullable Object javaRecipe,
            @Nullable Object emiRecipe, @Nullable List<List<GenericStack>> inputs) {
        if (inputs == null) {
            return null;
        }
        for (var slot : inputs) {
            if (slot == null) {
                continue;
            }
            for (var stack : slot) {
                if (stack == null || !(stack.what() instanceof AEItemKey key) || !isMould(key)) {
                    continue;
                }
                var name = key.getDisplayName().getString();
                if (!name.isBlank()) {
                    return name;
                }
            }
        }
        return null;
    }

    private static boolean isMould(AEItemKey key) {
        if (key.getReadOnlyStack().is(MOULDS_TAG)) {
            return true;
        }
        var id = key.getId();
        return id != null && IdentifierCatalystMarks.isKenergyMouldId(id.toString());
    }

    /**
     * 从 JEI 的配方对象 / EMI 传进来的原配方 / EMI 包装的字段里找一个指定类型的配方实例。
     * 找到返回，找不到返回空（包一层 {@link RecipeHolder} 的会先拆开）。
     */
    @Nullable
    private static <T> T findRecipe(@Nullable Object jeiRecipeBase, @Nullable Object javaRecipe,
            @Nullable Object emiRecipe, Class<T> recipeType) {
        for (var source : new Object[] { jeiRecipeBase, javaRecipe }) {
            var recipe = unwrap(source);
            if (recipeType.isInstance(recipe)) {
                return recipeType.cast(recipe);
            }
        }
        if (emiRecipe == null) {
            return null;
        }
        // EMI 包装（如 AE2 的 EmiInscriberRecipe）把原配方放在私有字段里且没有读取口，反射扫一层。
        for (var type = emiRecipe.getClass(); type != null && type != Object.class; type = type.getSuperclass()) {
            for (var field : type.getDeclaredFields()) {
                try {
                    field.setAccessible(true);
                    var value = field.get(emiRecipe);
                    if (recipeType.isInstance(value)) {
                        return recipeType.cast(value);
                    }
                    var unwrapped = unwrap(value);
                    if (recipeType.isInstance(unwrapped)) {
                        return recipeType.cast(unwrapped);
                    }
                } catch (ReflectiveOperationException | RuntimeException ignored) {
                    // 字段不可访问：继续找。
                }
            }
        }
        return null;
    }

    @Nullable
    private static ResourceLocation pentacleId(@Nullable Object jeiRecipeBase, @Nullable Object javaRecipe,
            @Nullable Object emiRecipe) {
        for (var source : new Object[] { jeiRecipeBase, javaRecipe }) {
            var id = invokePentacleId(unwrap(source));
            if (id != null) {
                return id;
            }
        }
        if (emiRecipe == null) {
            return null;
        }
        // Occultism 的 EMI 包装（RitualRecipeCategory）把 RitualRecipe 放在私有字段 recipe 里。
        for (var type = emiRecipe.getClass(); type != null && type != Object.class; type = type.getSuperclass()) {
            for (var field : type.getDeclaredFields()) {
                try {
                    field.setAccessible(true);
                    var value = field.get(emiRecipe);
                    var id = invokePentacleId(unwrap(value));
                    if (id != null) {
                        return id;
                    }
                } catch (ReflectiveOperationException | RuntimeException ignored) {
                    // 字段不可访问：继续找。
                }
            }
        }
        return null;
    }

    /** Occultism 不是编译期依赖：反射调 {@code RitualRecipe#getPentacleId()}。 */
    @Nullable
    private static ResourceLocation invokePentacleId(@Nullable Object recipe) {
        if (recipe == null) {
            return null;
        }
        try {
            var method = recipe.getClass().getMethod("getPentacleId");
            if (!ResourceLocation.class.isAssignableFrom(method.getReturnType())) {
                return null;
            }
            var value = method.invoke(recipe);
            return value instanceof ResourceLocation id ? id : null;
        } catch (ReflectiveOperationException | RuntimeException ignored) {
            return null;
        }
    }

    @Nullable
    private static Object unwrap(@Nullable Object source) {
        if (source instanceof RecipeHolder<?> holder) {
            return holder.value();
        }
        return source;
    }
}