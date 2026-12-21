package io.github.lounode.ae2pattern.integration.neoecoae;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import appeng.crafting.execution.CraftingCpuLogic;

import cn.dancingsnow.neoecoae.api.integration.Integration;
import cn.dancingsnow.neoecoae.api.me.ECOExternalCrafting;
import cn.dancingsnow.neoecoae.api.me.provider.ECOParallelCraftingProviders;
import cn.dancingsnow.neoecoae.grid.crafting.execution.external.ECOExternalCpuJob;

import io.github.lounode.ae2pattern.common.block.entity.BatchAssemblerBlockEntity;
import io.github.lounode.ae2pattern.common.logic.CpuBatchGuards;
import io.github.lounode.ae2pattern.common.menu.cell.CellBulkCutoffCompat;
import io.github.lounode.ae2pattern.common.menu.pattern.PatternDiskEncodingTermMenu;

/**
 * Integration entry point for NEO ECO AE Extension ({@code neoecoae}).
 *
 * <p>NEO ECO's {@code IntegrationManager} discovers this class at startup through
 * {@code @Integration("ae2_pattern_disk")} and calls {@link #apply()}. Each feature is wired in its own step
 * and each step is wrapped on its own: this runs inside NEO ECO's constructor, so a throw from one step must
 * not take the other - or the game - down with it.</p>
 *
 * <h2>The parallel intake contract</h2>
 *
 * <p>NEO ECO's CPU hands a provider that answers its parallel contract a whole batch instead of one craft at
 * a time, and the batch assembler can honour that. It must not name the ECO type itself - NEO ECO is an
 * optional dependency - so it is registered here, keyed by its class, and the contract is reached through
 * {@link BatchAssemblerParallelIntake}. This replaces a mixin that added the interface to the machine
 * directly: that reached the same lookup, but only by touching the machine's class, which then depended on
 * when and whether the mixin was applied. A registration is the same lookup without the class surgery.</p>
 *
 * <h2>The encoding terminal's upload button</h2>
 *
 * <p>NEO ECO's pattern storage reports how an upload ended, which is what lets that button tell "a disk took
 * it" from "nothing happened". Without the report an answer could only be guessed, and a wrong guess hands a
 * blank pattern back for one that was merely moved. So the button stays off when the report is absent -
 * the same rule as before, now checked on its own rather than behind another feature's guard.</p>
 *
 * <h2>What is deliberately absent</h2>
 *
 * <p>The disk side is not wired here. NEO ECO compiles against this mod's {@code PatternDiskApi} and
 * registers its own disk holders and terminal views, so the reflection this class used to carry - the bus
 * accessor, the auxiliary store it called back into, the terminal hook - has been deleted along with the
 * store the bus used to look for.</p>
 */
@Integration("ae2_pattern_disk")
public class NeoECOIntegration {

    private static final Logger LOGGER = LoggerFactory.getLogger("ae2_pattern_disk.integration.neoecoae");

    /**
     * Called once NEO ECO has loaded and this mod is present.
     *
     * <p>Each feature is wired on its own and wrapped on its own, because this runs inside NEO ECO's mod
     * constructor: a throw from here is not a lost feature but a failed game start.</p>
     */
    public void apply() {
        guarded("the encoding terminal upload", NeoECOIntegration::wireEncodingTerminalUpload);
        guarded("the parallel intake registration", NeoECOIntegration::registerParallelIntake);
        guarded("the CPU dispatch ownership guard", NeoECOIntegration::registerCpuDispatchGuard);
        guarded("the bulk cell cutoff bridge", NeoECOIntegration::registerBulkCutoff);
        // 存储矩阵的归属问 ECO 自己的 handler 名单（api.storage.ECOStorageCells），不靠接口名猜；
        // 缺 ECO 时这段不执行，扫描器留在按接口名的兜底上。
        guarded("the storage matrix format probe", () -> EcoCellFormat.register());
        // issue #119 落地后优先级读写走公开契约；本类由 ECO 的 IntegrationManager 调起，ECO 不在场时这段不执行，
        // 所以直接引用契约类型即可，不再按类名探。地板 [21.3.0,) 由 mods.toml 保证（api 面并未变，抬地板是为了
        // FastPath 那条构造器描述符，见 BatchAssemblerParallelIntake 的类注释）：ECO 太旧时整包停在加载
        // 阶段并报出区间，ECO 不在场时这段根本不执行。
        guarded("the storage priority contract", () -> NeoECOStoragePriority.register());
    }

    /** 大宗元件的压缩截断桥：名单、链与生效截断都走 ECO 的公开查询。 */
    private static void registerBulkCutoff() {
        CellBulkCutoffCompat.register(new EcoBulkCells());
        LOGGER.info("[AE2-Pattern-Disk] ECO bulk cutoff wired through the public chain API");
    }

    /**
     * Runs one wiring step, keeping a failure inside it from reaching the mod loader.
     *
     * <p>捕 {@link LinkageError} 不只是防御：邻居模组是可选的，它们的类在旧版里可能不存在或签名不同，
     * 那种失败是 {@code Error}（NoClassDefFoundError / NoSuchMethodError / AbstractMethodError），只捕
     * RuntimeException 会把它放出去——而这一段跑在 ECO 的 mod 构造器里，放出去就是启动失败。</p>
     *
     * <p><b>它只包住 lambda 体，不包参数求值</b>：写 {@code guarded("x", SomeNeighbourClass::wire)} 时，
     * 方法引用本身先于本方法求值（加载那个类）。所以引用邻居类型的那一行要放进 lambda 里取；本类的桥
     * 也一律用 lambda（{@code () -> Bridge.register()}），连桥类自身的加载都落在受保护的那一段里。</p>
     */
    private static void guarded(String what, Runnable step) {
        try {
            step.run();
        } catch (RuntimeException | LinkageError broken) {
            LOGGER.warn("[AE2-Pattern-Disk] {} could not be wired; that feature stays off", what, broken);
        }
    }

    /**
     * Hands NEO ECO the batch assembler's parallel intake.
     *
     * <p>Keyed by class rather than by instance: providers are looked up while a crafting job runs, so the
     * registration has to answer for machines that are created later.</p>
     */
    private static void registerParallelIntake() {
        ECOParallelCraftingProviders.register(BatchAssemblerBlockEntity.class,
                provider -> new BatchAssemblerParallelIntake((BatchAssemblerBlockEntity) provider));
        LOGGER.info("[AE2-Pattern-Disk] Batch assembler registered for NEO ECO parallel intake");
    }

    /**
     * NEO ECO 自己会注入原版 {@code CraftingCpuLogic.executeCrafting} 做 FastPath 派发，并且通过
     * {@code ECOExternalCrafting} 允许外部适配器接管；两种情况都算「这次 CPU 派发已归它」，
     * 本模组的整批注入必须让路，回退到 ECO 的路径（本机器已登记 {@code ECOParallelCraftingProviders}）。
     */
    private static void registerCpuDispatchGuard() {
        CpuBatchGuards.registerProbe("neoecoae", (cpuLogic, job) -> {
            if (cpuLogic instanceof CraftingCpuLogic logic && ECOExternalCrafting.ownsDispatch(logic)) {
                return true;
            }
            return job instanceof ECOExternalCpuJob;
        });
        LOGGER.info("[AE2-Pattern-Disk] CPU dispatch ownership guard registered for NEO ECO");
    }

    private static void wireEncodingTerminalUpload() {
        PatternDiskEncodingTermMenu.uploadHandler = NeoECOUploadHandler.create();
        LOGGER.info("[AE2-Pattern-Disk] Encoding terminal upload button wired");
    }

    /** Client-side initialisation: the terminal screen adds its upload button on its own. */
    public void applyClient() {
    }
}
