package io.github.lounode.ae2pattern.client.integration.neoecoae;

import java.util.List;

import org.jetbrains.annotations.Nullable;

import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.level.Level;

import net.neoforged.fml.ModList;

import cn.dancingsnow.neoecoae.api.workstation.ECOWorkstationModules;
import cn.dancingsnow.neoecoae.recipe.LargeWorkstationModule;
import cn.dancingsnow.neoecoae.recipe.LargeWorkstationRecipe;
import cn.dancingsnow.neoecoae.recipe.LargeWorkstationRecipes;

import io.github.lounode.ae2pattern.client.integration.EmiMarkNames;
import io.github.lounode.ae2pattern.client.integration.JeiMarkNames;
import io.github.lounode.ae2pattern.common.menu.pattern.EcoWorkstationMarks;
import io.github.lounode.ae2pattern.config.AEPDConfig;

/**
 * 只在 neoecoae 在场时加载的解析器：读取 ECO 大型集成工作站配方组支持哪些模块（升级卡），按配置优先级
 * 选出唯一一个，拼成 {@code <模块短名>-<类别标题>} 的单个前缀标记。
 *
 * <p>模块列表来自配方组而不是单份配方：一份配方可以被多张升级卡解锁，{@code supportedModules()} 才是
 * 「配方存在多个升级卡」时的完整候选；组查不到时才退回配方自己的 {@code sourceType}，且只认需要卡的模块。</p>
 *
 * <p>配方的取法两边不同：JEI 直接把 {@code LargeWorkstationRecipe} 当配方对象传给转移处理器；EMI 的
 * {@code IntegrationWorkingStationEmiRecipe} 把它放在私有字段 {@code largeRecipe} 里且没有读取口，
 * 反射取不到时再按 EMI 配方 id（{@code neoecoae:/large_workstation/<ns>/<path>}）反查。</p>
 */
final class EcoWorkstationMarkResolver {

    private static final String EMI_RECIPE_ID_MARKER = "large_workstation/";

    private EcoWorkstationMarkResolver() {
    }

    @Nullable
    static String resolve(@Nullable Object jeiRecipeBase, @Nullable Object emiRecipe,
            @Nullable ResourceLocation emiRecipeId, @Nullable Level level) {
        var recipe = recipeOf(jeiRecipeBase, emiRecipe);
        var recipeId = recipe != null ? recipe.id() : ecoRecipeIdFromEmi(emiRecipeId);
        var supported = supportedModules(level, recipeId, recipe);
        var selected = EcoWorkstationMarks.selectModule(
                AEPDConfig.ECO_WORKSTATION_MARK_PRIORITY.get(), supported);
        if (selected == null) {
            // 这份配方不需要升级卡（常规/其他兼容）：保持类别 id，不造前缀。
            return null;
        }
        var parsed = ResourceLocation.tryParse(selected);
        if (parsed == null) {
            return null;
        }
        var module = ECOWorkstationModules.resolve(parsed);
        var categoryTitle = largeWorkstationTitle();
        if (categoryTitle == null) {
            return null;
        }
        var mark = EcoWorkstationMarks.prefixedMark(module.shortTitle().getString(), categoryTitle);
        return mark.isEmpty() ? null : mark;
    }

    /** 从 JEI 的配方对象或 EMI 的配方包装里取出 {@code LargeWorkstationRecipe}；取不到返回空。 */
    @Nullable
    private static LargeWorkstationRecipe recipeOf(@Nullable Object jeiRecipeBase, @Nullable Object emiRecipe) {
        if (jeiRecipeBase instanceof LargeWorkstationRecipe recipe) {
            return recipe;
        }
        if (emiRecipe == null) {
            return null;
        }
        for (Class<?> type = emiRecipe.getClass(); type != null; type = type.getSuperclass()) {
            for (var field : type.getDeclaredFields()) {
                if (!LargeWorkstationRecipe.class.isAssignableFrom(field.getType())) {
                    continue;
                }
                try {
                    field.setAccessible(true);
                    if (field.get(emiRecipe) instanceof LargeWorkstationRecipe recipe) {
                        return recipe;
                    }
                } catch (ReflectiveOperationException | RuntimeException ignored) {
                    // 字段改名或不可访问：交给下面按 EMI 配方 id 兜底。
                }
            }
        }
        return null;
    }

    /**
     * EMI 配方 id 反查原配方 id：ECO 用 {@code neoecoae:/large_workstation/<ns>/<path>} 作为包装配方的 id，
     * 去掉前缀就是 {@code LargeWorkstationRecipe.id()}。
     */
    @Nullable
    private static ResourceLocation ecoRecipeIdFromEmi(@Nullable ResourceLocation emiRecipeId) {
        if (emiRecipeId == null || !"neoecoae".equals(emiRecipeId.getNamespace())) {
            return null;
        }
        var path = emiRecipeId.getPath();
        var markerAt = path.indexOf(EMI_RECIPE_ID_MARKER);
        if (markerAt < 0) {
            return null;
        }
        var rest = path.substring(markerAt + EMI_RECIPE_ID_MARKER.length());
        var slash = rest.indexOf('/');
        if (slash <= 0 || slash >= rest.length() - 1) {
            return null;
        }
        return ResourceLocation.tryBuild(rest.substring(0, slash), rest.substring(slash + 1));
    }

    /**
     * 配方组支持的、<b>需要升级卡</b>的模块 id 列表。
     *
     * <p>组查得到时以 {@code supportedModules()} 为准（已按 id 排好序）；组不在了（配方表刚重载、没带关卡）
     * 时才看配方自己的 {@code sourceType}——但常规与「其他兼容」来源本就不需要卡，不应当成卡前缀。</p>
     */
    private static List<String> supportedModules(@Nullable Level level, @Nullable ResourceLocation recipeId,
            @Nullable LargeWorkstationRecipe recipe) {
        if (level != null && recipeId != null) {
            var group = LargeWorkstationRecipes.getGroup(level, recipeId);
            if (group != null) {
                return group.supportedModules().stream().map(ResourceLocation::toString).toList();
            }
        }
        if (recipe != null) {
            var module = ECOWorkstationModules.fromSourceType(recipe.sourceType());
            if (needsUpgradeCard(module)) {
                return List.of(module.id().toString());
            }
        }
        return List.of();
    }

    /** 这个模块是不是要插升级卡才能解锁：自定义模块走自己的卡；内置模块里常规与其他兼容不要卡。 */
    private static boolean needsUpgradeCard(ECOWorkstationModules.Module module) {
        if (module.custom()) {
            return true;
        }
        var legacy = module.legacy();
        return legacy != null && legacy != LargeWorkstationModule.REGULAR && legacy != LargeWorkstationModule.OTHER;
    }

    /** 大型工作站类别标题（本地化文本），前缀的后半段就是它；拿不到时返回空，让调用方退回类别 id。 */
    @Nullable
    private static String largeWorkstationTitle() {
        var categoryId = EcoWorkstationMarks.LARGE_WORKSTATION_CATEGORY_ID;
        try {
            if (ModList.get().isLoaded("emi")) {
                var title = EmiMarkNames.find(categoryId);
                if (title != null && !title.getString().isEmpty()) {
                    return title.getString();
                }
            }
            if (ModList.get().isLoaded("jei")) {
                var title = JeiMarkNames.find(categoryId);
                if (title != null && !title.getString().isEmpty()) {
                    return title.getString();
                }
            }
        } catch (RuntimeException ignored) {
            // 配方查看器还没起来：用 ECO 自己的类别翻译键兜底。
        }
        var fallback = Component.translatable("category.neoecoae.large_integrated_working_station")
                .getString();
        return fallback.isEmpty() ? null : fallback;
    }
}