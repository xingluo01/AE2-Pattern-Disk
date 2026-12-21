package io.github.lounode.ae2pattern.common.logic;

import org.junit.jupiter.api.Test;

import appeng.api.config.CpuSelectionMode;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** 单个存储元件的优先级与请求来源筛选规则。 */
class CellSlotSettingsTest {

    @Test
    void defaultsAreZeroPriorityAndAnySource() {
        var settings = new CellSlotSettings(3);

        for (int slot = 0; slot < 3; slot++) {
            assertEquals(0, settings.priority(slot));
            assertEquals(CpuSelectionMode.ANY, settings.mode(slot));
            assertTrue(settings.accepts(slot, BatchRequestSource.PLAYER));
            assertTrue(settings.accepts(slot, BatchRequestSource.AUTOMATION));
            assertTrue(settings.accepts(slot, null));
        }
    }

    @Test
    void selectionModeFiltersRequestSource() {
        var settings = new CellSlotSettings(3);
        settings.setMode(0, CpuSelectionMode.PLAYER_ONLY);
        settings.setMode(1, CpuSelectionMode.MACHINE_ONLY);
        settings.setMode(2, CpuSelectionMode.ANY);

        assertTrue(settings.accepts(0, BatchRequestSource.PLAYER));
        assertFalse(settings.accepts(0, BatchRequestSource.AUTOMATION));
        assertFalse(settings.accepts(1, BatchRequestSource.PLAYER));
        assertTrue(settings.accepts(1, BatchRequestSource.AUTOMATION));
        assertTrue(settings.accepts(2, BatchRequestSource.PLAYER));
        assertTrue(settings.accepts(2, BatchRequestSource.AUTOMATION));

        // 来源未知时不筛选，避免第三方未传来源的推送被单一来源元件全部挡掉。
        assertTrue(settings.accepts(0, null));
        assertTrue(settings.accepts(1, null));
    }

    @Test
    void priorityIsPerSlotAndInvalidSlotFallsBackToDefaults() {
        var settings = new CellSlotSettings(2);
        settings.setPriority(0, 10);
        settings.setPriority(1, -5);

        assertEquals(10, settings.priority(0));
        assertEquals(-5, settings.priority(1));
        settings.setPriority(9, 100);
        assertEquals(0, settings.priority(9));
        settings.setMode(-1, CpuSelectionMode.PLAYER_ONLY);
        assertEquals(CpuSelectionMode.ANY, settings.mode(-1));

        settings.reset();
        assertEquals(0, settings.priority(0));
        assertEquals(CpuSelectionMode.ANY, settings.mode(0));
    }

    @Test
    void modeCyclesThroughAllThreeStatesInCpuOrder() {
        assertEquals(CpuSelectionMode.PLAYER_ONLY, CellSlotSettings.nextMode(CpuSelectionMode.ANY));
        assertEquals(CpuSelectionMode.MACHINE_ONLY, CellSlotSettings.nextMode(CpuSelectionMode.PLAYER_ONLY));
        assertEquals(CpuSelectionMode.ANY, CellSlotSettings.nextMode(CpuSelectionMode.MACHINE_ONLY));
        assertEquals(CpuSelectionMode.ANY, CellSlotSettings.nextMode(null));
    }
}