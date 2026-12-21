package io.github.lounode.ae2pattern.common.logic;

import java.util.List;
import java.util.concurrent.atomic.AtomicReference;

import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;

import net.minecraft.SharedConstants;
import net.minecraft.core.NonNullList;
import net.minecraft.server.Bootstrap;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.Level;
import net.neoforged.fml.loading.LoadingModList;

import appeng.api.config.Actionable;
import appeng.api.crafting.IPatternDetails;
import appeng.api.stacks.AEItemKey;
import appeng.api.stacks.GenericStack;
import appeng.api.stacks.KeyCounter;
import appeng.blockentity.crafting.IMolecularAssemblerSupportedPattern;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

/**
 * 配方核对与可替换配方。
 *
 * <p>AE2 在启用替换时会把原料标签里的所有物品都展开进 {@code getPossibleInputs()}，其中一些候选会被样板
 * 自己的 {@code IInput.isValid} 拒掉——典型是替换后配方产物会变的特种配方。批量摊销和逐件路径都必须
 * 先过这道门槛：否则建格时会装入一个样板不接受的替代品，配方返回空，核对就会误判成「样板声明不实」。</p>
 */
class BatchSubstitutionInputTest {

    @BeforeAll
    static void bootstrap() {
        SharedConstants.tryDetectVersion();
        try (var loading = mockStatic(LoadingModList.class)) {
            var mods = mock(LoadingModList.class);
            when(mods.getModFiles()).thenReturn(List.of());
            loading.when(LoadingModList::get).thenReturn(mods);
            Bootstrap.bootStrap();
        }
    }

    private static BatchSynthesisEngine engineOver(CellBuffer cells, SmoothReturnQueue returns) {
        return new BatchSynthesisEngine(cells, new PatternPlanCache(), returns,
                () -> mock(Level.class), () -> null, () -> true, state -> {
                });
    }

    /**
     * 三个候选：A 是声明候选但缓冲里没有，B 是标签展开但被 isValid 拒掉的替代品，C 是有效的替代品。
     * 批量摊销应跳过 B 并使用 C；只有格子真的装入 C 时配方才返回产物。
     */
    private static IMolecularAssemblerSupportedPattern substitutionPattern(
            AEItemKey declared, AEItemKey rejected, AEItemKey accepted, AEItemKey product,
            AtomicReference<AEItemKey> usedInGrid) {
        var input = mock(IPatternDetails.IInput.class);
        when(input.getPossibleInputs()).thenReturn(new GenericStack[] {
                new GenericStack(declared, 1),
                new GenericStack(rejected, 1),
                new GenericStack(accepted, 1)
        });
        when(input.getMultiplier()).thenReturn(1L);
        when(input.getRemainingKey(any())).thenReturn(null);
        when(input.isValid(eq(declared), any())).thenReturn(true);
        when(input.isValid(eq(rejected), any())).thenReturn(false);
        when(input.isValid(eq(accepted), any())).thenReturn(true);

        var supported = mock(IMolecularAssemblerSupportedPattern.class);
        when(supported.getInputs()).thenReturn(new IPatternDetails.IInput[] { input });
        when(supported.getOutputs()).thenReturn(List.of(new GenericStack(product, 1)));
        when(supported.getRemainingItems(any())).thenReturn(NonNullList.create());
        doAnswer(invocation -> {
            KeyCounter[] table = invocation.getArgument(0);
            var accessor = invocation.getArgument(1, IMolecularAssemblerSupportedPattern.CraftingGridAccessor.class);
            var first = table[0].getFirstEntry();
            if (first != null && first.getKey() instanceof AEItemKey itemKey) {
                usedInGrid.set(itemKey);
                accessor.set(0, itemKey.toStack());
            }
            return null;
        }).when(supported).fillCraftingGrid(any(), any());
        when(supported.assemble(any(), any())).thenAnswer(invocation -> {
            AEItemKey used = usedInGrid.get();
            return accepted.equals(used) ? product.toStack() : ItemStack.EMPTY;
        });
        return supported;
    }

    private static CellBuffer cellsWith(AEItemKey rejected, AEItemKey accepted, long amount) {
        var cells = mock(CellBuffer.class);
        when(cells.extract(any(), anyLong(), any())).thenReturn(0L);
        when(cells.extract(eq(rejected), anyLong(), any()))
                .thenAnswer(invocation -> Math.min(amount, invocation.getArgument(1, Long.class)));
        when(cells.extract(eq(accepted), anyLong(), any()))
                .thenAnswer(invocation -> Math.min(amount, invocation.getArgument(1, Long.class)));
        return cells;
    }

    @Test
    void amortiseSkipsRejectedSubstituteAndChecksRecipeAgainstDeclaredOutput() {
        var declared = AEItemKey.of(new ItemStack(Items.OAK_PLANKS));
        var rejected = AEItemKey.of(new ItemStack(Items.BIRCH_PLANKS));
        var accepted = AEItemKey.of(new ItemStack(Items.SPRUCE_PLANKS));
        var product = AEItemKey.of(new ItemStack(Items.STICK));
        var usedInGrid = new AtomicReference<AEItemKey>();
        var supported = substitutionPattern(declared, rejected, accepted, product, usedInGrid);
        var plan = PatternPlan.of(supported);

        var cells = cellsWith(rejected, accepted, 10L);
        var returns = new SmoothReturnQueue(4, 100);
        var engine = engineOver(cells, returns);

        assertEquals(5L, engine.uniformChunk(plan, 5, 5),
                "被拒的候选不能拿来摊销，但有效替代品够料时整批仍应走摊销");
        // amortise 自己也会重做同一套解析，不能只依赖 uniformChunk 的缓存结论。
        assertTrue(engine.amortise(supported, plan, 5L));
        assertEquals(accepted, usedInGrid.get(), "建格必须使用通过 isValid 的替代品");
        verify(cells, atLeastOnce()).extract(accepted, 5L, Actionable.SIMULATE);
        assertEquals(5L, returns.snapshot().get(product), "产物按批量记五份");
    }

    @Test
    void craftOnceSkipsRejectedSubstitute() {
        var declared = AEItemKey.of(new ItemStack(Items.OAK_PLANKS));
        var rejected = AEItemKey.of(new ItemStack(Items.BIRCH_PLANKS));
        var accepted = AEItemKey.of(new ItemStack(Items.SPRUCE_PLANKS));
        var product = AEItemKey.of(new ItemStack(Items.STICK));
        var usedInGrid = new AtomicReference<AEItemKey>();
        var supported = substitutionPattern(declared, rejected, accepted, product, usedInGrid);
        var plan = PatternPlan.of(supported);

        var cells = cellsWith(rejected, accepted, 1L);
        var returns = new SmoothReturnQueue(4, 100);
        var engine = engineOver(cells, returns);
        var buffer = new KeyCounter();
        buffer.add(rejected, 1L);
        buffer.add(accepted, 1L);

        assertTrue(engine.craftOnce(plan, buffer), "逐件路径同样要跳过被拒候选");
        verify(cells, never()).extract(eq(rejected), anyLong(), eq(Actionable.MODULATE));
        verify(cells).extract(accepted, 1L, Actionable.MODULATE);
        assertEquals(1L, returns.snapshot().get(product));
    }
}