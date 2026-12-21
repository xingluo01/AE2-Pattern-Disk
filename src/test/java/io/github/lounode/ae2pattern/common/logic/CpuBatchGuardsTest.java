package io.github.lounode.ae2pattern.common.logic;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

/**
 * 外来 CPU 注入的回退闸：精确探针、不透明接管者与探针异常都必须让本模组让路。
 */
class CpuBatchGuardsTest {

    @AfterEach
    void cleanUp() {
        CpuBatchGuards.resetForTests();
    }

    @Test
    void probeReportsOwnershipByCpuAndJob() {
        Object cpu = new Object();
        Object job = new Object();
        CpuBatchGuards.registerProbe("test", (c, j) -> c == cpu && j == job);

        assertTrue(CpuBatchGuards.isExternallyInjected(cpu, job));
        assertFalse(CpuBatchGuards.isExternallyInjected(new Object(), job));
        assertFalse(CpuBatchGuards.isDisabled());
    }

    @Test
    void probeFailureFallsBackToTheOtherMod() {
        CpuBatchGuards.registerProbe("broken", (cpu, job) -> {
            throw new IllegalStateException("neighbour api changed");
        });

        assertTrue(CpuBatchGuards.isExternallyInjected(new Object(), new Object()));
    }

    @Test
    void opaqueInjectorDisablesInjectionGloballyWithoutConsultingProbes() {
        boolean[] probeCalled = { false };
        CpuBatchGuards.registerProbe("test", (cpu, job) -> {
            probeCalled[0] = true;
            return false;
        });

        CpuBatchGuards.disable("thunderbolt");

        assertTrue(CpuBatchGuards.isDisabled());
        assertEquals("thunderbolt", CpuBatchGuards.disabledBy());
        assertTrue(CpuBatchGuards.isExternallyInjected(new Object(), new Object()));
        assertFalse(probeCalled[0], "不透明接管者已让本注入整体退场，不必再问探针");
    }

    @Test
    void firstOpaqueInjectorStaysOnRecord() {
        CpuBatchGuards.disable("ae2lt");
        CpuBatchGuards.disable("insaneae");

        assertEquals("ae2lt", CpuBatchGuards.disabledBy());
    }
}