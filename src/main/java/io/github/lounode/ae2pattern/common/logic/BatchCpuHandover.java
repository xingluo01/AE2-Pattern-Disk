package io.github.lounode.ae2pattern.common.logic;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import net.minecraft.world.level.Level;

import org.jetbrains.annotations.Nullable;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import appeng.api.config.Actionable;
import appeng.api.config.PowerMultiplier;
import appeng.api.crafting.IPatternDetails;
import appeng.api.networking.crafting.ICraftingProvider;
import appeng.api.networking.energy.IEnergyService;
import appeng.api.stacks.AEKey;
import appeng.api.stacks.AEKeyType;
import appeng.api.stacks.GenericStack;
import appeng.api.stacks.KeyCounter;
import appeng.blockentity.crafting.IMolecularAssemblerSupportedPattern;
import appeng.crafting.execution.CraftingCpuHelper;
import appeng.crafting.execution.InputTemplate;
import appeng.crafting.inv.ListCraftingInventory;
import appeng.me.service.CraftingService;

/**
 * 原版 AE2 CPU 的整批交接：在一次 {@code executeCrafting} 调用里，直接从 CPU 的原料库存
 * 提取 {@code n} 份配方的完整输入，一次交给批处理装配室的元件缓冲，再按 {@code n} 份记账。
 *
 * <p>这里只负责「CPU 侧的提取、整批交给接收方、按份数记账」；世界、网格、方块实体都不碰。
 * CPU 的私有字段由混入类的 {@link CpuJobAccess} 暴露，因此本类可以脱离游戏做单元测试。</p>
 *
 * <h2>整批记账与回退</h2>
 * <p>一次成功交接按 <b>1 次 CPU 操作</b>计（与原生一次 push 占用的操作预算相同），但一次可以
 * 交接多份，这就是大订单不再被 CPU 每 tick 的 {@code (协处理器 + 1) / 4} 次推送卡住的来源。
 * 交接前的失败（材料不够、电力不够、机器拒收、提取异常）一律把已提取的材料原样注回 CPU 库存并
 * 继续处理下一个样板；若这一轮一次都没交接成功，调用方让原版方法照常执行。机器一旦接下整批，
 * 后续记账异常就不能回退材料（否则会复制），只能暂停任务防止重复派发。</p>
 *
 * <p>材料可行性用 CPU 库存的只读模拟先算出来：同一把钥匙被多个输入槽共享时不能各自按全量算，
 * 必须按原版 {@link CraftingCpuHelper} 的提取顺序顺序扣减，再对份数做二分查找。电力也放进同一
 * 可行性判定里，只做模拟提取，不先拿走材料再回滚。</p>
 */
public final class BatchCpuHandover {

    private static final Logger LOGGER = LoggerFactory.getLogger("ae2_pattern_disk.cpu_batch");
    private static final double POWER_EPSILON = 0.01;

    /**
     * 当前正在由 CPU 派发的合成请求来源。整批交接直接读任务记录里的 {@code playerId}；退回原版逐份
     * {@code pushPattern} 时任务对象不再传给接收方，只能靠服务端线程上的这份上下文把来源带过去。
     * 来源未知时为 {@code null}，接收方按不筛选处理。
     */
    private static final ThreadLocal<BatchRequestSource> ACTIVE_SOURCE = new ThreadLocal<>();

    private BatchCpuHandover() {}

    /** 设置当前线程的派发来源；由 CPU 混入在调用原版派发前设置。 */
    public static void setActiveSource(@Nullable BatchRequestSource source) {
        if (source == null) {
            ACTIVE_SOURCE.remove();
        } else {
            ACTIVE_SOURCE.set(source);
        }
    }

    /** 清除当前线程的派发来源。 */
    public static void clearActiveSource() {
        ACTIVE_SOURCE.remove();
    }

    /** 读取当前线程的派发来源；不在 CPU 派发上下文中时返回 {@code null}。 */
    @Nullable
    public static BatchRequestSource activeSource() {
        return ACTIVE_SOURCE.get();
    }

    /** CPU 任务记录与记账入口；由混入类实现在 {@code ExecutingCraftingJob} 上。 */
    public interface CpuJobAccess {
        /** 当前待派发任务的只读快照：样板 → 剩余份数。 */
        Map<IPatternDetails, Long> ae2pattern$taskSnapshot();

        /** 改写某条任务的剩余份数；{@code <= 0} 时从任务表移除。 */
        void ae2pattern$setTaskRemaining(IPatternDetails pattern, long remaining);

        /** 把一批预期产物计入 {@code waitingFor}。 */
        void ae2pattern$addWaitingOutput(AEKey key, long amount);

        /** 把容器返还物计入耗时统计（调用方同时会把它计入 {@code waitingFor}）。 */
        void ae2pattern$addContainerItem(long amount, AEKeyType type);

        /** 该任务是否由玩家发起；默认按自动化处理，兼容未实现该查询的旧访问器。 */
        default boolean ae2pattern$isPlayerRequest() {
            return false;
        }
    }

    /** 单条任务记录里剩余份数的读写口；由混入类实现在 {@code TaskProgress} 上。 */
    public interface TaskRemaining {
        long ae2pattern$remaining();

        void ae2pattern$setRemaining(long value);
    }

    /** 耗时统计里容器返还计数的入口；由混入类实现在 {@code ElapsedTimeTracker} 上。 */
    public interface ContainerTimeAccess {
        void ae2pattern$addMaxItems(long amount, AEKeyType type);
    }

    /**
     * 尝试执行一轮整批交接。
     *
     * @return 实际占用的 CPU 操作数（每次成功整批交接计 1）；0 表示本轮没有任何改动、可以安全回退原版方法
     */
    public static int tryExecute(ListCraftingInventory inventory, CpuJobAccess job, Runnable markDirty,
            Runnable suspendJob, int maxPatterns, CraftingService crafting, IEnergyService energy,
            @Nullable Level level) {
        if (maxPatterns <= 0 || inventory == null || job == null || crafting == null || energy == null) {
            return 0;
        }
        Map<IPatternDetails, Long> tasks;
        try {
            tasks = new LinkedHashMap<>(job.ae2pattern$taskSnapshot());
        } catch (Throwable broken) {
            // 只读快照都拿不到，什么都还没改动：让原版方法照常执行。
            LOGGER.error("[AE2-Pattern-Disk] CPU batch dispatch could not read crafting tasks; "
                    + "falling back to vanilla dispatch", broken);
            return 0;
        }

        int consumed = 0;
        for (var entry : tasks.entrySet()) {
            if (consumed >= maxPatterns) {
                break;
            }
            IPatternDetails pattern = entry.getKey();
            long remaining = entry.getValue() == null ? 0 : entry.getValue();
            if (remaining <= 0) {
                safeSetTaskRemaining(job, pattern, 0);
                continue;
            }
            if (!(pattern instanceof IMolecularAssemblerSupportedPattern)) {
                continue;
            }
            try {
                HandoverTally tally = handOnePattern(inventory, job, markDirty, suspendJob, pattern, remaining,
                        crafting, energy, level);
                consumed += tally.operations();
                if (tally.stop()) {
                    break;
                }
            } catch (Throwable broken) {
                // 单条任务里的意外失败：若已提取而尚未交接，handOnePattern 内部已回滚；这里只记日志并跳过。
                LOGGER.error("[AE2-Pattern-Disk] CPU batch dispatch failed for pattern {}; "
                        + "continuing with the remaining tasks", pattern, broken);
            }
        }
        return consumed;
    }

    private static HandoverTally handOnePattern(ListCraftingInventory inventory, CpuJobAccess job,
            Runnable markDirty, Runnable suspendJob, IPatternDetails pattern, long remaining,
            CraftingService crafting, IEnergyService energy, @Nullable Level level) {
        BatchPatternReceiver receiver = findReceiver(pattern, crafting);
        if (receiver == null) {
            return HandoverTally.NONE;
        }
        long capacity = receiver.availableParallelSlotsFor(pattern);
        if (capacity <= 0) {
            return HandoverTally.NONE;
        }
        PatternShape shape = PatternShape.build(pattern, inventory, level);
        if (shape == null) {
            return HandoverTally.NONE;
        }
        long upper = shape.capCrafts(Math.min(remaining, capacity));
        if (upper <= 0) {
            return HandoverTally.NONE;
        }
        Plan plan = choosePlan(shape, inventory, energy, upper);
        if (plan == null) {
            return HandoverTally.NONE;
        }
        Extracted extracted = extract(shape, plan, inventory);
        if (extracted == null) {
            // 模拟与实提不一致：extract 已把已提取部分注回，退回原版单份路径。
            return HandoverTally.NONE;
        }

        BatchRequestSource source = job.ae2pattern$isPlayerRequest()
                ? BatchRequestSource.PLAYER
                : BatchRequestSource.AUTOMATION;
        boolean accepted;
        try {
            // 整批契约是全有或全无；返回 false 时机器保证没有改动，可以安全把材料注回 CPU。
            accepted = receiver.acceptPatternBatch(pattern, extracted.inputTotal(), plan.crafts(), source);
        } catch (Throwable broken) {
            // 接收方抛异常时无法判断它是否已经收下；既不能注回（可能复制）也不能继续派发，
            // 保持现状并暂停任务，等待人工取消或修复。
            LOGGER.error("[AE2-Pattern-Disk] Batch receiver threw while accepting {} crafts of {}; "
                    + "job suspended to avoid duplicate dispatch", plan.crafts(), pattern, broken);
            safeSuspend(suspendJob);
            return new HandoverTally(0, true);
        }
        if (!accepted) {
            rollback(inventory, extracted.inputTotal());
            return HandoverTally.NONE;
        }

        // 机器已经接下整批：从这里起不能回退材料，任何记账异常都只能暂停任务保一致。
        HandoverTally tally = new HandoverTally(1, false);
        try {
            energy.extractAEPower(plan.power(), Actionable.MODULATE, PowerMultiplier.CONFIG);
            for (var out : extracted.outputs()) {
                job.ae2pattern$addWaitingOutput(out.getKey(), out.getLongValue());
            }
            for (var container : extracted.containers()) {
                job.ae2pattern$addWaitingOutput(container.getKey(), container.getLongValue());
                job.ae2pattern$addContainerItem(container.getLongValue(), container.getKey().getType());
            }
            markDirty.run();
            job.ae2pattern$setTaskRemaining(pattern, remaining - plan.crafts());
        } catch (Throwable broken) {
            LOGGER.error("[AE2-Pattern-Disk] Batch hand-over of {} crafts of {} was accepted but accounting "
                    + "failed; job suspended to keep counts consistent", plan.crafts(), pattern, broken);
            safeSuspend(suspendJob);
            return new HandoverTally(tally.operations(), true);
        }
        return tally;
    }

    private static BatchPatternReceiver findReceiver(IPatternDetails pattern, CraftingService crafting) {
        Iterable<ICraftingProvider> providers = crafting.getProviders(pattern);
        if (providers == null) {
            return null;
        }
        for (ICraftingProvider provider : providers) {
            if (provider == null || provider.isBusy()) {
                continue;
            }
            // 按原版选择顺序：第一个可用供应器不是整批接收方时，整条样板留给原版方法处理，
            // 避免从普通分子装配台 / 其它供应器手里抢走同一份订单。
            return provider instanceof BatchPatternReceiver receiver ? receiver : null;
        }
        return null;
    }

    private static Plan choosePlan(PatternShape shape, ListCraftingInventory inventory, IEnergyService energy,
            long upper) {
        Simulation full = simulate(shape, inventory, upper);
        if (full != null && hasEnoughPower(energy, full.power())) {
            return new Plan(upper, full);
        }
        long low = 1;
        long high = upper - 1;
        long best = 0;
        Simulation bestSimulation = null;
        while (low <= high) {
            long mid = low + ((high - low) >>> 1);
            Simulation simulation = simulate(shape, inventory, mid);
            if (simulation != null && hasEnoughPower(energy, simulation.power())) {
                best = mid;
                bestSimulation = simulation;
                low = mid + 1;
            } else {
                high = mid - 1;
            }
        }
        return best > 0 ? new Plan(best, bestSimulation) : null;
    }

    private static boolean hasEnoughPower(IEnergyService energy, double power) {
        if (power <= 0) {
            return true;
        }
        return energy.extractAEPower(power, Actionable.SIMULATE, PowerMultiplier.CONFIG) >= power - POWER_EPSILON;
    }

    private static Simulation simulate(PatternShape shape, ListCraftingInventory inventory, long crafts) {
        if (crafts <= 0) {
            return null;
        }
        Map<AEKey, Long> available = new HashMap<>();
        for (var entry : inventory.list) {
            long amount = entry.getLongValue();
            if (amount > 0) {
                available.put(entry.getKey(), amount);
            }
        }
        long[][] chosen = new long[shape.inputs.length][];
        double power = 0;
        for (int i = 0; i < shape.inputs.length; i++) {
            List<InputTemplate> templates = shape.templates.get(i);
            chosen[i] = new long[templates.size()];
            long multiplier = shape.multipliers[i];
            if (multiplier <= 0) {
                continue;
            }
            Long needUnits = safeMultiply(multiplier, crafts);
            if (needUnits == null) {
                return null;
            }
            long remainingUnits = needUnits;
            for (int j = 0; j < templates.size() && remainingUnits > 0; j++) {
                InputTemplate template = templates.get(j);
                long amountPerUnit = template.amount();
                if (amountPerUnit <= 0) {
                    continue;
                }
                long have = available.getOrDefault(template.key(), 0L);
                Long want = safeMultiply(amountPerUnit, remainingUnits);
                if (want == null) {
                    return null;
                }
                long take = Math.min(have, want);
                long units = take / amountPerUnit;
                if (units > remainingUnits) {
                    units = remainingUnits;
                }
                if (units <= 0) {
                    continue;
                }
                long consumedAmount = units * amountPerUnit;
                available.put(template.key(), have - consumedAmount);
                chosen[i][j] = units;
                remainingUnits -= units;
                int perOperation = template.key().getAmountPerOperation();
                if (perOperation > 0) {
                    power += (double) consumedAmount / perOperation;
                }
            }
            if (remainingUnits > 0) {
                return null;
            }
        }
        return new Simulation(chosen, power);
    }

    @Nullable
    private static Extracted extract(PatternShape shape, Plan plan, ListCraftingInventory inventory) {
        KeyCounter[] inputTotal = new KeyCounter[shape.inputs.length];
        try {
            for (int i = 0; i < shape.inputs.length; i++) {
                inputTotal[i] = new KeyCounter();
                long multiplier = shape.multipliers[i];
                if (multiplier <= 0) {
                    continue;
                }
                Long needUnits = safeMultiply(multiplier, plan.crafts());
                if (needUnits == null) {
                    rollback(inventory, inputTotal);
                    return null;
                }
                long remainingUnits = needUnits;
                List<InputTemplate> templates = shape.templates.get(i);
                long[] units = plan.simulation().chosen()[i];
                for (int j = 0; j < templates.size() && remainingUnits > 0; j++) {
                    long wantUnits = units[j];
                    if (wantUnits <= 0) {
                        continue;
                    }
                    InputTemplate template = templates.get(j);
                    long extractedUnits = CraftingCpuHelper.extractTemplates(inventory, template, wantUnits);
                    Long amount = extractedUnits > 0 ? safeMultiply(template.amount(), extractedUnits) : 0L;
                    if (amount != null && extractedUnits > 0) {
                        // 先把实际抽出的数量记账，哪怕这一槽抽少了也要能在下面回滚时原样注回。
                        inputTotal[i].add(template.key(), amount);
                    }
                    if (extractedUnits != wantUnits || amount == null) {
                        rollback(inventory, inputTotal);
                        return null;
                    }
                    AEKey remainingKey = shape.inputs[i].getRemainingKey(template.key());
                    if (remainingKey != null) {
                        plan.containers().add(remainingKey, extractedUnits);
                    }
                    remainingUnits -= extractedUnits;
                }
                if (remainingUnits != 0) {
                    rollback(inventory, inputTotal);
                    return null;
                }
            }
            KeyCounter outputs = new KeyCounter();
            for (var perCraft : shape.outputsPerCraft) {
                Long amount = safeMultiply(perCraft.getLongValue(), plan.crafts());
                if (amount == null) {
                    rollback(inventory, inputTotal);
                    return null;
                }
                outputs.add(perCraft.getKey(), amount);
            }
            return new Extracted(inputTotal, outputs, plan.containers());
        } catch (Throwable broken) {
            rollback(inventory, inputTotal);
            LOGGER.error("[AE2-Pattern-Disk] CPU batch input extraction failed before hand-over; "
                    + "inputs restored and vanilla dispatch will run", broken);
            return null;
        }
    }

    private static void rollback(ListCraftingInventory inventory, KeyCounter[] inputTotal) {
        CraftingCpuHelper.reinjectPatternInputs(inventory, inputTotal);
    }

    private static void safeSetTaskRemaining(CpuJobAccess job, IPatternDetails pattern, long remaining) {
        try {
            job.ae2pattern$setTaskRemaining(pattern, remaining);
        } catch (Throwable broken) {
            LOGGER.warn("[AE2-Pattern-Disk] Could not clean up finished CPU task {}", pattern, broken);
        }
    }

    private static void safeSuspend(Runnable suspendJob) {
        try {
            suspendJob.run();
        } catch (Throwable broken) {
            LOGGER.error("[AE2-Pattern-Disk] Could not suspend the crafting CPU after a batch dispatch fault",
                    broken);
        }
    }

    @Nullable
    private static Long safeMultiply(long a, long b) {
        if (a < 0 || b < 0) {
            return null;
        }
        if (a == 0 || b == 0) {
            return 0L;
        }
        if (a > Long.MAX_VALUE / b) {
            return null;
        }
        return a * b;
    }

    private record HandoverTally(int operations, boolean stop) {
        private static final HandoverTally NONE = new HandoverTally(0, false);
    }

    private record Simulation(long[][] chosen, double power) {}

    private record Plan(long crafts, Simulation simulation, KeyCounter containers) {
        Plan(long crafts, Simulation simulation) {
            this(crafts, simulation, new KeyCounter());
        }

        double power() {
            return simulation.power();
        }
    }

    private record Extracted(KeyCounter[] inputTotal, KeyCounter outputs, KeyCounter containers) {}

    /** 一条样板在 CPU 库存上的形状：输入槽、每个槽的候选模板、单份产物与溢出上限。 */
    private static final class PatternShape {
        final IPatternDetails.IInput[] inputs;
        final List<List<InputTemplate>> templates;
        final long[] multipliers;
        final KeyCounter outputsPerCraft;
        final long overflowCap;

        private PatternShape(IPatternDetails.IInput[] inputs, List<List<InputTemplate>> templates,
                long[] multipliers, KeyCounter outputsPerCraft, long overflowCap) {
            this.inputs = inputs;
            this.templates = templates;
            this.multipliers = multipliers;
            this.outputsPerCraft = outputsPerCraft;
            this.overflowCap = overflowCap;
        }

        long capCrafts(long crafts) {
            return Math.min(crafts, overflowCap);
        }

        @Nullable
        static PatternShape build(IPatternDetails pattern, ListCraftingInventory inventory, @Nullable Level level) {
            IPatternDetails.IInput[] inputs = pattern.getInputs();
            if (inputs == null || inputs.length == 0) {
                return null;
            }
            List<List<InputTemplate>> templates = new ArrayList<>(inputs.length);
            long[] multipliers = new long[inputs.length];
            long cap = Long.MAX_VALUE;
            for (int i = 0; i < inputs.length; i++) {
                IPatternDetails.IInput input = inputs[i];
                if (input == null) {
                    return null;
                }
                long multiplier = input.getMultiplier();
                multipliers[i] = multiplier;
                List<InputTemplate> candidates = new ArrayList<>();
                for (InputTemplate template : CraftingCpuHelper.getValidItemTemplates(inventory, input, level)) {
                    if (template == null || template.amount() <= 0) {
                        continue;
                    }
                    candidates.add(template);
                    if (multiplier > 0) {
                        Long perCraft = safeMultiply(template.amount(), multiplier);
                        if (perCraft == null) {
                            return null;
                        }
                        if (perCraft > 0) {
                            cap = Math.min(cap, Long.MAX_VALUE / perCraft);
                        }
                    }
                }
                if (multiplier > 0 && candidates.isEmpty()) {
                    return null;
                }
                templates.add(candidates);
            }

            KeyCounter outputsPerCraft = new KeyCounter();
            var rawOutputs = pattern.getOutputs();
            if (rawOutputs != null) {
                for (GenericStack output : rawOutputs) {
                    if (output != null && output.what() != null && output.amount() > 0) {
                        outputsPerCraft.add(output.what(), output.amount());
                    }
                }
            }
            for (var output : outputsPerCraft) {
                long perCraft = output.getLongValue();
                if (perCraft > 0) {
                    cap = Math.min(cap, Long.MAX_VALUE / perCraft);
                }
            }

            // 容器返还量按每个输入槽的 multiplier 计；同一容器钥匙可能来自多个候选模板，按上限保守估。
            Map<AEKey, Long> maxContainersPerCraft = new HashMap<>();
            for (int i = 0; i < inputs.length; i++) {
                long multiplier = multipliers[i];
                if (multiplier <= 0) {
                    continue;
                }
                for (InputTemplate template : templates.get(i)) {
                    AEKey remainingKey = inputs[i].getRemainingKey(template.key());
                    if (remainingKey != null) {
                        long current = maxContainersPerCraft.getOrDefault(remainingKey, 0L);
                        if (multiplier > Long.MAX_VALUE - current) {
                            return null;
                        }
                        maxContainersPerCraft.put(remainingKey, current + multiplier);
                    }
                }
            }
            for (Long amount : maxContainersPerCraft.values()) {
                if (amount > 0) {
                    cap = Math.min(cap, Long.MAX_VALUE / amount);
                }
            }
            return new PatternShape(inputs, templates, multipliers, outputsPerCraft, cap);
        }
    }
}