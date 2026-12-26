package io.github.lounode.ae2pattern.client.integration.neoecoae;

import org.jetbrains.annotations.Nullable;

import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.level.Level;

import io.github.lounode.ae2pattern.common.menu.pattern.EcoWorkstationMarks;

/**
 * 导入配方时的入口：把 ECO 大型集成工作站类别换成按配置优先级选出的<b>单个</b>模块前缀标记
 * （如 {@code 水晶科技-大型集成工作站}），填进搜索栏与磁盘标记的始终只有这一个串。
 *
 * <p>本类不引用任何 neoecoae 类型：真正的解析在 {@link EcoWorkstationMarkResolver}，只有确认
 * neoecoae 在场之后才进得去——ECO 不在场时整个包不能因为缺类而炸。</p>
 *
 * <p>任何一步认不出来都原样返回传入的类别 id（退回旧的 {@code #neoecoae:large_integrated_working_station}），
 * 不让导入流程因为前缀解析失败而中断。</p>
 */
public final class EcoWorkstationMarkBridge {

    private static final org.slf4j.Logger LOGGER =
            org.slf4j.LoggerFactory.getLogger("ae2_pattern_disk.marks");

    /** 解析异常只报一次：同一批配方可能每份都触发，日志不该刷屏。 */
    private static boolean warned;

    private EcoWorkstationMarkBridge() {
    }

    /**
     * 给这次导入的标记正文过一道 ECO 前缀映射；不命中原样返回 {@code categoryId}。
     *
     * @param categoryId    配方查看器报告的类别 id（EMI 类别 id 或 JEI 配方类型 uid）
     * @param jeiRecipeBase JEI 侧的配方对象（ECO 大型工作站时就是 {@code LargeWorkstationRecipe} 本身）
     * @param emiRecipe     EMI 侧的配方对象（ECO 大型工作站时是包着 {@code LargeWorkstationRecipe} 的配方）
     * @param emiRecipeId   EMI 配方 id，万一组对象反射不到时靠它反查配方组
     * @param level         客户端关卡，用来查 ECO 的配方组缓存
     */
    @Nullable
    public static String resolveMark(@Nullable String categoryId,
            @Nullable Object jeiRecipeBase, @Nullable Object emiRecipe, @Nullable ResourceLocation emiRecipeId,
            @Nullable Level level) {
        if (categoryId == null || !EcoWorkstationMarks.LARGE_WORKSTATION_CATEGORY_ID.equals(categoryId)) {
            return categoryId;
        }
        if (!NeoECOClientIntegration.isLoaded()) {
            return categoryId;
        }
        try {
            var mark = EcoWorkstationMarkResolver.resolve(jeiRecipeBase, emiRecipe, emiRecipeId, level);
            return mark == null || mark.isEmpty() ? categoryId : mark;
        } catch (Throwable failed) {
            if (!warned) {
                warned = true;
                LOGGER.warn("解析 ECO 大型集成工作站的升级卡前缀失败，标记退回类别 id {}；后续同类异常不再重复记录",
                        categoryId, failed);
            }
            return categoryId;
        }
    }
}