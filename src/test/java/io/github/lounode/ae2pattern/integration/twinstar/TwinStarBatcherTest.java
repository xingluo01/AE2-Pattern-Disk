package io.github.lounode.ae2pattern.integration.twinstar;

import org.apache.maven.artifact.versioning.DefaultArtifactVersion;
import org.junit.jupiter.api.Test;

import appeng.api.crafting.IPatternDetails;
import appeng.api.networking.crafting.ICraftingProvider;
import appeng.api.stacks.KeyCounter;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.mock;

class TwinStarBatcherTest {

    @Test
    void otherProvidersAreNotBatched() {
        var batcher = new TwinStarBatcher();
        var other = mock(ICraftingProvider.class);

        assertEquals(1L, batcher.maxRuns(other, mock(IPatternDetails.class), 500L));
        assertFalse(batcher.push(other, mock(IPatternDetails.class), new KeyCounter[0], 500L));
    }

    @Test
    void enginesWithoutABatchPushAreLeftAlone() {
        assertFalse(TwinStarSoftDep.hasBatchPush(new DefaultArtifactVersion("21.0.1.1")));
        assertTrue(TwinStarSoftDep.hasBatchPush(new DefaultArtifactVersion("21.0.1.2")));
        assertTrue(TwinStarSoftDep.hasBatchPush(new DefaultArtifactVersion("21.0.2.0")));
    }
}
