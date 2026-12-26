package io.github.lounode.ae2pattern.common.menu;

import org.junit.jupiter.api.Test;

import appeng.parts.encoding.EncodingMode;

import io.github.lounode.ae2pattern.common.menu.pattern.DiskMarkRules;
import io.github.lounode.ae2pattern.common.menu.pattern.IdentifierCatalystMarks;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * 守三个模组的标识符催化剂标记规则：前缀正文是「催化剂名-类别标题」，三个类别各有固定标题键，
 * 且神秘学五芒星阵的名字键与 Occultism 自己渲染时用的是同一个。
 */
class IdentifierCatalystMarksTest {

    @Test
    void threeCategoriesAreRecognisedWithFixedTitleKeys() {
        assertTrue(IdentifierCatalystMarks.isAdaptedCategory(IdentifierCatalystMarks.AE_INSCRIBER_CATEGORY_ID));
        assertTrue(IdentifierCatalystMarks.isAdaptedCategory(IdentifierCatalystMarks.OCCULTISM_RITUAL_CATEGORY_ID));
        assertTrue(IdentifierCatalystMarks.isAdaptedCategory(
                IdentifierCatalystMarks.KENERGY_COMPRESSOR_CATEGORY_ID));
        assertFalse(IdentifierCatalystMarks.isAdaptedCategory("minecraft:crafting"));
        assertFalse(IdentifierCatalystMarks.isAdaptedCategory(null));

        assertEquals("block.ae2.inscriber",
                IdentifierCatalystMarks.titleKeyOf(IdentifierCatalystMarks.AE_INSCRIBER_CATEGORY_ID));
        assertEquals("occultism.jei.ritual",
                IdentifierCatalystMarks.titleKeyOf(IdentifierCatalystMarks.OCCULTISM_RITUAL_CATEGORY_ID));
        assertEquals("block.kenergyengineering.machine_compressor",
                IdentifierCatalystMarks.titleKeyOf(IdentifierCatalystMarks.KENERGY_COMPRESSOR_CATEGORY_ID));
        assertNull(IdentifierCatalystMarks.titleKeyOf("occultism:crushing"));
    }

    @Test
    void pentacleNameKeyMatchesOccultismMultiblockKey() {
        assertEquals("multiblock.occultism.summon_afrit",
                IdentifierCatalystMarks.pentacleNameKey("occultism", "summon_afrit"));
        assertEquals("multiblock.addon.some_ritual",
                IdentifierCatalystMarks.pentacleNameKey(" addon ", " some_ritual "));
        assertNull(IdentifierCatalystMarks.pentacleNameKey("occultism", " "));
        assertNull(IdentifierCatalystMarks.pentacleNameKey(null, "summon_afrit"));
    }

    @Test
    void kenergyMouldIdFallbackRecognisesOnlyMouldItems() {
        assertTrue(IdentifierCatalystMarks.isKenergyMouldId("kenergyengineering:mould_plate"));
        assertTrue(IdentifierCatalystMarks.isKenergyMouldId("kenergyengineering:mould_compressed_large"));
        assertFalse(IdentifierCatalystMarks.isKenergyMouldId("kenergyengineering:copper_plate"));
        assertFalse(IdentifierCatalystMarks.isKenergyMouldId("other:mould_plate"));
        assertFalse(IdentifierCatalystMarks.isKenergyMouldId(null));
    }

    @Test
    void prefixedMarkJoinsCatalystNameAndCategoryTitle() {
        assertEquals("硅压印模板-压印器",
                IdentifierCatalystMarks.prefixedMark("硅压印模板", "压印器"));
        assertEquals("阿布拉召唤术-神秘仪式",
                IdentifierCatalystMarks.prefixedMark("阿布拉召唤术", "神秘仪式"));
        assertEquals("板模具-压缩机",
                IdentifierCatalystMarks.prefixedMark("板模具", "压缩机"));
        assertEquals("硅压印模板-压印器",
                IdentifierCatalystMarks.prefixedMark("  硅压印模板 ", " 压印器 "));
        assertEquals("", IdentifierCatalystMarks.prefixedMark("", "压印器"),
                "没有催化剂就不造前缀，调用方保持原类别 id");
        assertEquals("", IdentifierCatalystMarks.prefixedMark("硅压印模板", null));
        assertEquals("", IdentifierCatalystMarks.prefixedMark(null, " "));
    }

    @Test
    void catalystPrefixMarkRoundTripsAsOneMark() {
        var mark = DiskMarkRules.deriveMarkId("硅压印模板-压印器", EncodingMode.PROCESSING);

        assertEquals("#硅压印模板-压印器", mark);
        assertEquals("硅压印模板-压印器", DiskMarkRules.categoryIdOfMark(mark));
        assertNull(DiskMarkRules.patternTypeForMark(mark),
                "前缀标记认不出档位，选盘时由类型锁兜底");
    }
}