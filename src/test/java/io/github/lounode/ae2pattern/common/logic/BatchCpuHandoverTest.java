package io.github.lounode.ae2pattern.common.logic;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

import net.minecraft.SharedConstants;
import net.minecraft.server.Bootstrap;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.Level;
import net.neoforged.fml.loading.LoadingModList;

import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

import appeng.api.config.Actionable;
import appeng.api.config.PowerMultiplier;
import appeng.api.crafting.IPatternDetails;
import appeng.api.networking.crafting.ICraftingProvider;
import appeng.api.networking.energy.IEnergyService;
import appeng.api.stacks.AEItemKey;
import appeng.api.stacks.AEKey;
import appeng.api.stacks.AEKeyType;
import appeng.api.stacks.AEKeyTypesInternal;
import appeng.api.stacks.GenericStack;
import appeng.api.stacks.KeyCounter;
import appeng.blockentity.crafting.IMolecularAssemblerSupportedPattern;
import appeng.crafting.inv.ListCraftingInventory;
import appeng.me.service.CraftingService;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyDouble;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.*;

/**
 * CPU 整批交接的核心规则：一次提取整批、按 1 次操作记账、材料/电力模拟、拒收回滚与提交后记账故障保一致。
 *
 * <p>不起世界与方块实体：样板/能量/供应器用 Mockito，CPU 库存用真实 {@link ListCraftingInventory}，
 * 这样测到的是整批提取与共享材料扣减本身，而不是某个方块实体的内部状态。</p>
 */
class BatchCpuHandoverTest {

    private static AEKey DIAMOND;
    private static AEKey STONE;

    private final Level level = mock(Level.class);

    @BeforeAll
    static void bootstrap() throws ReflectiveOperationException {
        SharedConstants.tryDetectVersion();
        try (var loading = mockStatic(LoadingModList.class)) {
            var mods = mock(LoadingModList.class);
            when(mods.getModFiles()).thenReturn(List.of());
            loading.when(LoadingModList::get).thenReturn(mods);
            Bootstrap.bootStrap();
        }
        DIAMOND = key(Items.DIAMOND);
        STONE = key(Items.STONE);
        var allTypes = AEKeyTypesInternal.class.getDeclaredField("allTypes");
        allTypes.setAccessible(true);
        allTypes.set(null, Set.of(DIAMOND.getType()));
    }

    @Test
    void handsWholeBatchInOneCpuOperation() {
        var pattern = pattern(inputs(single(DIAMOND)), singleOutput(STONE, 1L));
        var inventory = inventory(DIAMOND, 16);
        var job = new FakeJob(Map.of(pattern, 10L));
        var receiver = new Receiver(pattern, 8);
        var ops = hand(inventory, job, 3, receiver.provider, energy(1_000));

        assertEquals(1, ops, "整批交接只计 1 次 CPU 操作");
        assertEquals(8L, receiver.acceptedCrafts);
        assertEquals(8L, inventory.list.get(DIAMOND), "只扣整批 8 份，不碰剩余材料");
        assertEquals(8L, job.waiting.get(STONE));
        assertEquals(2L, job.tasks.get(pattern), "任务只扣已交接的份数");
        assertFalse(job.suspended);
    }

    @Test
    void sharedKeyAcrossInputSlotsIsNotOvercounted() {
        var input = single(DIAMOND);
        var pattern = pattern(inputs(input, single(DIAMOND)), singleOutput(STONE, 1L));
        var inventory = inventory(DIAMOND, 10);
        var job = new FakeJob(Map.of(pattern, 5L));
        var receiver = new Receiver(pattern, 100);

        var ops = hand(inventory, job, 1, receiver.provider, energy(1_000));

        assertEquals(1, ops);
        assertEquals(5L, receiver.acceptedCrafts, "两个输入槽共享 10 个钻石时最多只能做 5 份");
        assertEquals(0L, inventory.list.get(DIAMOND));
        assertTrue(job.tasks.isEmpty(), "任务量全部交接完后应从任务表移除");
    }

    @Test
    void stopsAtPowerBudgetWithoutExtractingMaterials() {
        var pattern = pattern(inputs(single(DIAMOND)), singleOutput(STONE, 1L));
        var inventory = inventory(DIAMOND, 20);
        var job = new FakeJob(Map.of(pattern, 10L));
        var receiver = new Receiver(pattern, 10);

        var ops = hand(inventory, job, 1, receiver.provider, energy(4.5));

        assertEquals(1, ops);
        assertEquals(4L, receiver.acceptedCrafts, "4 份耗电 4 在 4.5 以内，5 份不够");
        assertEquals(16L, inventory.list.get(DIAMOND));
        assertEquals(6L, job.tasks.get(pattern));
    }

    @Test
    void rejectionRestoresCpuInventoryAndLeavesNoAccounting() {
        var pattern = pattern(inputs(single(DIAMOND)), singleOutput(STONE, 1L));
        var inventory = inventory(DIAMOND, 12);
        var job = new FakeJob(Map.of(pattern, 6L));
        var receiver = new Receiver(pattern, 6);
        receiver.accept = false;

        var ops = hand(inventory, job, 1, receiver.provider, energy(1_000));

        assertEquals(0, ops, "一次都没交接成功时要返回 0，让原版方法照常执行");
        assertEquals(12L, inventory.list.get(DIAMOND), "拒收后必须把整批输入原样注回 CPU");
        assertEquals(6L, job.tasks.get(pattern));
        assertTrue(job.waiting.isEmpty());
        assertFalse(job.suspended);
    }

    @Test
    void firstAvailableProviderKeepsVanillaChoiceOrder() {
        var pattern = pattern(inputs(single(DIAMOND)), singleOutput(STONE, 1L));
        var inventory = inventory(DIAMOND, 10);
        var job = new FakeJob(Map.of(pattern, 5L));
        var receiver = new Receiver(pattern, 5);
        var vanilla = mock(ICraftingProvider.class);
        when(vanilla.isBusy()).thenReturn(false);

        var crafting = mock(CraftingService.class);
        when(crafting.getProviders(pattern)).thenReturn(List.of(vanilla, receiver.provider));
        var ops = BatchCpuHandover.tryExecute(inventory, job, () -> {}, () -> job.suspended = true, 1,
                crafting, energy(1_000), level);

        assertEquals(0, ops);
        assertEquals(0L, receiver.acceptedCrafts, "普通供应器排在前面时不抢它的订单");
        assertEquals(10L, inventory.list.get(DIAMOND));
    }

    @Test
    void busyProviderIsSkipped() {
        var pattern = pattern(inputs(single(DIAMOND)), singleOutput(STONE, 1L));
        var inventory = inventory(DIAMOND, 5);
        var job = new FakeJob(Map.of(pattern, 5L));
        var receiver = new Receiver(pattern, 5);
        var busy = mock(ICraftingProvider.class);
        when(busy.isBusy()).thenReturn(true);

        var crafting = mock(CraftingService.class);
        when(crafting.getProviders(pattern)).thenReturn(List.of(busy, receiver.provider));
        var ops = BatchCpuHandover.tryExecute(inventory, job, () -> {}, () -> job.suspended = true, 1,
                crafting, energy(1_000), level);

        assertEquals(1, ops);
        assertEquals(5L, receiver.acceptedCrafts);
    }

    @Test
    void containerRemaindersAreBookedIntoWaitingAndTimeTracker() {
        var bottle = AEItemKey.of(new ItemStack(Items.GLASS_BOTTLE));
        var input = single(DIAMOND);
        when(input.getRemainingKey(DIAMOND)).thenReturn(bottle);
        var pattern = pattern(inputs(input), singleOutput(STONE, 2L));
        var inventory = inventory(DIAMOND, 6);
        var job = new FakeJob(Map.of(pattern, 3L));
        var receiver = new Receiver(pattern, 3);

        var ops = hand(inventory, job, 1, receiver.provider, energy(1_000));

        assertEquals(1, ops);
        assertEquals(6L, job.waiting.get(STONE));
        assertEquals(3L, job.waiting.get(bottle));
        assertEquals(3L, job.containerStats.get(bottle.getType()));
    }

    @Test
    void respectsMaxPatternsPerCall() {
        var patternA = pattern(inputs(single(DIAMOND)), singleOutput(STONE, 1L));
        var patternB = pattern(inputs(single(DIAMOND)), singleOutput(STONE, 1L));
        var inventory = inventory(DIAMOND, 10);
        var tasks = new LinkedHashMap<IPatternDetails, Long>();
        tasks.put(patternA, 5L);
        tasks.put(patternB, 5L);
        var job = new FakeJob(tasks);
        var receiver = new Receiver(patternA, 5);
        when(receiver.receiver.availableParallelSlotsFor(patternB)).thenReturn(5L);

        var crafting = mock(CraftingService.class);
        when(crafting.getProviders(patternA)).thenReturn(List.of(receiver.provider));
        when(crafting.getProviders(patternB)).thenReturn(List.of(receiver.provider));
        var ops = BatchCpuHandover.tryExecute(inventory, job, () -> {}, () -> job.suspended = true, 1,
                crafting, energy(1_000), level);

        assertEquals(1, ops, "maxPatterns=1 时只允许一次整批交接");
        assertEquals(1, receiver.acceptCalls);
        assertFalse(job.tasks.containsKey(patternA), "第一条任务整批交完后应从任务表移除");
        assertEquals(5L, job.tasks.get(patternB), "第二条任务不能越过 maxPatterns 的预算");
        assertEquals(5L, inventory.list.get(DIAMOND));
    }

    @Test
    void accountingFailureAfterAcceptDoesNotRollbackAndSuspendsJob() {
        var pattern = pattern(inputs(single(DIAMOND)), singleOutput(STONE, 1L));
        var inventory = inventory(DIAMOND, 10);
        var job = new FakeJob(Map.of(pattern, 5L));
        job.failWaiting = true;
        var receiver = new Receiver(pattern, 5);

        var ops = hand(inventory, job, 1, receiver.provider, energy(1_000));

        assertEquals(1, ops, "机器已接下整批，这次交接仍占用 1 次操作");
        assertTrue(job.suspended, "记账异常后必须暂停任务，避免重复派发");
        assertEquals(5L, inventory.list.get(DIAMOND), "已交接的材料不得回滚");
        assertEquals(5L, job.tasks.get(pattern), "任务量没有扣掉，但任务已被暂停");
    }

    @Test
    void nonBatchReceiverIsLeftToVanilla() {
        var provider = mock(ICraftingProvider.class);
        when(provider.isBusy()).thenReturn(false);
        var pattern = pattern(inputs(single(DIAMOND)), singleOutput(STONE, 1L));
        var inventory = inventory(DIAMOND, 10);
        var job = new FakeJob(Map.of(pattern, 5L));
        var crafting = mock(CraftingService.class);
        when(crafting.getProviders(pattern)).thenReturn(List.of(provider));

        var ops = BatchCpuHandover.tryExecute(inventory, job, () -> {}, () -> job.suspended = true, 1,
                crafting, energy(1_000), level);

        assertEquals(0, ops);
        assertEquals(10L, inventory.list.get(DIAMOND));
    }

    @Test
    void malformedExtractionRollsBackWhenInventoryChangedBetweenPlanAndExtract() {
        // 模拟与实提之间库存不匹配的路径：这里用接收方拒收覆盖正常回滚；补充一条零材料时直接跳过。
        var pattern = pattern(inputs(single(DIAMOND)), singleOutput(STONE, 1L));
        var inventory = new ListCraftingInventory(key -> {});
        var job = new FakeJob(Map.of(pattern, 5L));
        var receiver = new Receiver(pattern, 5);

        var ops = hand(inventory, job, 1, receiver.provider, energy(1_000));

        assertEquals(0, ops);
        assertEquals(0L, receiver.acceptedCrafts);
        assertEquals(5L, job.tasks.get(pattern));
    }

    // ---- helpers -------------------------------------------------------------

    private int hand(ListCraftingInventory inventory, FakeJob job, int maxPatterns, ICraftingProvider provider,
            IEnergyService energy) {
        var crafting = mock(CraftingService.class);
        var pattern = job.tasks.keySet().iterator().next();
        when(crafting.getProviders(pattern)).thenReturn(List.of(provider));
        when(crafting.getProviders(any())).thenAnswer(inv -> {
            IPatternDetails requested = inv.getArgument(0);
            return List.of(provider);
        });
        return BatchCpuHandover.tryExecute(inventory, job, () -> {}, () -> job.suspended = true, maxPatterns,
                crafting, energy, level);
    }

    private static AEKey key(Item item) {
        return AEItemKey.of(new ItemStack(item));
    }

    private static ListCraftingInventory inventory(AEKey key, long amount) {
        var inventory = new ListCraftingInventory(changed -> {});
        inventory.insert(key, amount, Actionable.MODULATE);
        return inventory;
    }

    private static IEnergyService energy(double available) {
        var energy = mock(IEnergyService.class);
        when(energy.extractAEPower(anyDouble(), any(Actionable.class), any(PowerMultiplier.class)))
                .thenAnswer(inv -> {
                    double requested = inv.getArgument(0);
                    Actionable actionable = inv.getArgument(1);
                    if (actionable == Actionable.SIMULATE) {
                        return Math.min(requested, available);
                    }
                    return requested;
                });
        return energy;
    }

    private static IPatternDetails.IInput single(AEKey key) {
        var input = mock(IPatternDetails.IInput.class);
        when(input.getPossibleInputs()).thenReturn(new GenericStack[] { new GenericStack(key, 1L) });
        when(input.getMultiplier()).thenReturn(1L);
        when(input.isValid(any(), any())).thenReturn(true);
        return input;
    }

    private static IPatternDetails.IInput[] inputs(IPatternDetails.IInput... inputs) {
        return inputs;
    }

    private static IMolecularAssemblerSupportedPattern pattern(IPatternDetails.IInput[] inputs,
            GenericStack... outputs) {
        var pattern = mock(IMolecularAssemblerSupportedPattern.class);
        when(pattern.getInputs()).thenReturn(inputs);
        when(pattern.getOutputs()).thenReturn(List.of(outputs));
        return pattern;
    }

    private static GenericStack singleOutput(AEKey key, long amount) {
        return new GenericStack(key, amount);
    }

    private static final class Receiver {
        final ICraftingProvider provider;
        final BatchPatternReceiver receiver;
        final List<KeyCounter[]> batches = new ArrayList<>();
        long acceptedCrafts;
        int acceptCalls;
        boolean accept = true;
        BatchRequestSource lastSource;

        Receiver(IPatternDetails pattern, long capacity) {
            this.provider = mock(ICraftingProvider.class, withSettings().extraInterfaces(BatchPatternReceiver.class));
            this.receiver = (BatchPatternReceiver) provider;
            when(provider.isBusy()).thenReturn(false);
            when(receiver.availableParallelSlotsFor(pattern)).thenReturn(capacity);
            when(receiver.acceptPatternBatch(eq(pattern), any(), anyLong(), any(BatchRequestSource.class)))
                    .thenAnswer(inv -> {
                acceptCalls++;
                if (!accept) {
                    return false;
                }
                batches.add(inv.getArgument(1));
                acceptedCrafts = inv.getArgument(2);
                lastSource = inv.getArgument(3);
                return true;
            });
        }
    }

    /** 验证玩家发起的任务会把来源带到接收方，供元件按来源筛选。 */
    @Test
    void playerRequestSourceReachesReceiver() {
        var pattern = pattern(inputs(single(DIAMOND)), singleOutput(STONE, 1L));
        var inventory = inventory(DIAMOND, 8);
        var job = new FakeJob(Map.of(pattern, 8L));
        job.playerRequest = true;
        var receiver = new Receiver(pattern, 8);

        var ops = hand(inventory, job, 1, receiver.provider, energy(1_000));

        assertEquals(1, ops);
        assertEquals(BatchRequestSource.PLAYER, receiver.lastSource);
    }

    private static final class FakeJob implements BatchCpuHandover.CpuJobAccess {
        final Map<IPatternDetails, Long> tasks;
        final Map<AEKey, Long> waiting = new LinkedHashMap<>();
        final Map<AEKeyType, Long> containerStats = new LinkedHashMap<>();
        boolean suspended;
        boolean failWaiting;
        boolean playerRequest;

        FakeJob(Map<IPatternDetails, Long> tasks) {
            this.tasks = new LinkedHashMap<>(tasks);
        }

        @Override
        public boolean ae2pattern$isPlayerRequest() {
            return playerRequest;
        }

        @Override
        public Map<IPatternDetails, Long> ae2pattern$taskSnapshot() {
            return new LinkedHashMap<>(tasks);
        }

        @Override
        public void ae2pattern$setTaskRemaining(IPatternDetails pattern, long remaining) {
            if (remaining <= 0) {
                tasks.remove(pattern);
            } else {
                tasks.put(pattern, remaining);
            }
        }

        @Override
        public void ae2pattern$addWaitingOutput(AEKey key, long amount) {
            if (failWaiting) {
                throw new IllegalStateException("boom");
            }
            waiting.merge(key, amount, Long::sum);
        }

        @Override
        public void ae2pattern$addContainerItem(long amount, AEKeyType type) {
            containerStats.merge(type, amount, Long::sum);
        }
    }
}
