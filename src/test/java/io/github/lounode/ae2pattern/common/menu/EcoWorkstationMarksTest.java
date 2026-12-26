package io.github.lounode.ae2pattern.common.menu;

import java.util.Arrays;
import java.util.List;

import org.junit.jupiter.api.Test;

import net.minecraft.resources.ResourceLocation;

import appeng.parts.encoding.EncodingMode;

import io.github.lounode.ae2pattern.common.menu.pattern.DiskMarkRules;
import io.github.lounode.ae2pattern.common.menu.pattern.EcoWorkstationMarks;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;

/**
 * 守 ECO 大型集成工作站的标记规则：一份配方支持多张升级卡时按配置顺序只选一个，拼出来的前缀标记
 * 能明确归回大型工作站类别（不被单方块「集成工作站」的类别抢走）。
 */
class EcoWorkstationMarksTest {

    /** 配方同时被多张卡支持时，配置里排在前面的模块胜出——且只返回这一个。 */
    @Test
    void configuredPriorityPicksSingleModule() {
        var supported = List.of("neoecoae:advanced_ae", "neoecoae:ae2cs", "neoecoae:extendedae");

        assertEquals("neoecoae:ae2cs",
                EcoWorkstationMarks.selectModule(List.of("neoecoae:ae2cs", "neoecoae:extendedae"), supported));
        assertEquals("neoecoae:extendedae",
                EcoWorkstationMarks.selectModule(List.of("neoecoae:extendedae", "neoecoae:ae2cs"), supported));
    }

    /** 配置里没列出的模块排在后面兜底：候选顺序稳定（ECO 的 supportedModules 已排序）。 */
    @Test
    void unlistedModulesFallBackToFirstSupported() {
        var supported = List.of("neoecoae:advanced_ae", "neoecoae:ae2cs");

        assertEquals("neoecoae:advanced_ae", EcoWorkstationMarks.selectModule(List.of(), supported));
        assertEquals("neoecoae:advanced_ae",
                EcoWorkstationMarks.selectModule(List.of("addon:unknown"), supported));
        assertNull(EcoWorkstationMarks.selectModule(List.of("neoecoae:ae2cs"), List.of()));
        assertNull(EcoWorkstationMarks.selectModule(null, null));
    }

    /** 坏条目单独跳过，不影响其余排序。 */
    @Test
    void malformedEntriesAreSkippedOneByOne() {
        var supported = List.of("neoecoae:ae2cs", "neoecoae:extendedae");
        var priority = Arrays.asList("not a valid id", null, "  ", "neoecoae:extendedae");

        assertEquals("neoecoae:extendedae", EcoWorkstationMarks.selectModule(priority, supported));
    }

    /** 前缀标记正文是「模块短名-类别标题」；任一侧为空时退回另一侧。 */
    @Test
    void prefixedMarkJoinsShortTitleAndCategoryTitle() {
        assertEquals("水晶科技-大型集成工作站",
                EcoWorkstationMarks.prefixedMark("水晶科技", "大型集成工作站"));
        assertEquals("Crystal Sci.-Large Integrated Working Station",
                EcoWorkstationMarks.prefixedMark("Crystal Sci.", "Large Integrated Working Station"));
        assertEquals("大型集成工作站", EcoWorkstationMarks.prefixedMark("", "大型集成工作站"));
        assertEquals("水晶科技", EcoWorkstationMarks.prefixedMark("水晶科技", null));
        assertEquals("", EcoWorkstationMarks.prefixedMark(null, " "));
    }

    /** 只有「#<模块短名>-<类别标题>」这种形式才归到大型工作站类别；纯类别标题、前缀为空或其他标题都不算。 */
    @Test
    void prefixedCategoryRecognisesOnlyPrefixedForm() {
        var expected = ResourceLocation.parse(EcoWorkstationMarks.LARGE_WORKSTATION_CATEGORY_ID);

        assertEquals(expected,
                EcoWorkstationMarks.prefixedCategoryOf("#水晶科技-大型集成工作站", "大型集成工作站"));
        assertEquals(expected,
                EcoWorkstationMarks.prefixedCategoryOf("#Crystal Sci.-Large Integrated Working Station",
                        "Large Integrated Working Station"));
        assertNull(EcoWorkstationMarks.prefixedCategoryOf("#大型集成工作站", "大型集成工作站"),
                "只有类别标题（没有模块前缀）要走普通的标题匹配");
        assertNull(EcoWorkstationMarks.prefixedCategoryOf("#-大型集成工作站", "大型集成工作站"),
                "前缀为空不能算前缀标记");
        assertNull(EcoWorkstationMarks.prefixedCategoryOf("#水晶科技-别的机器", "大型集成工作站"));
        assertNull(EcoWorkstationMarks.prefixedCategoryOf("#水晶科技-大型集成工作站", null));
        assertNull(EcoWorkstationMarks.prefixedCategoryOf("水晶科技-大型集成工作站", "大型集成工作站"));
    }

    /** 整个前缀串作为一个标记落盘：deriveMarkId 只加 #；它不是档位标记，类型归组仍走类型锁兜底。 */
    @Test
    void prefixMarkRoundTripsAsOneMark() {
        var mark = DiskMarkRules.deriveMarkId("水晶科技-大型集成工作站", EncodingMode.PROCESSING);

        assertEquals("#水晶科技-大型集成工作站", mark);
        assertEquals("水晶科技-大型集成工作站", DiskMarkRules.categoryIdOfMark(mark));
        assertNull(DiskMarkRules.patternTypeForMark(mark),
                "前缀标记认不出档位，选盘时由类型锁（ae2:processing_pattern）兜底，不该被当成别类样板");
    }
}