package io.github.lounode.ae2pattern.common.logic;

import java.util.List;
import java.util.concurrent.CopyOnWriteArrayList;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * 原版 CPU 批量注入的回退闸：别的模组已经接管了 CPU 派发时，本模组的 {@code executeCrafting}
 * 注入必须原样让路，回退到它们（或原版）的逐份/批量路径。
 *
 * <p>两类外来注入分开处理，宁可少接管也不抢别人的派发：</p>
 * <ul>
 *   <li><b>能精确问所有权的邻居</b>：由各自的集成类在加载期登记探针，每次注入前问一句
 *       「这次派发归你吗」。NEO ECO 的 {@code ECOExternalCrafting.ownsDispatch} 与
 *       {@code ECOExternalCpuJob} 走这一类；万象构序只在它自己占有的 CPU 上返回真。</li>
 *   <li><b>会改 CPU 但没有所有权查询口的邻居</b>：登记为不透明接管者，本模组立即全局停用注入，
 *       回到原版单份推送。像 Thunderbolt、InsaneAE 这类直接包住或改写
 *       {@code executeCrafting}、却不提供「这次是不是我处理」查询的模组只能这样保守回退。</li>
 * </ul>
 *
 * <p>本类总在加载，不能引用任何可选邻居的类型；探针由只在邻居在场时加载的集成类传入。
 * 探针抛异常按「已接管」处理，异常也不能把 CPU 的 tick 带崩。</p>
 */
public final class CpuBatchGuards {

    @FunctionalInterface
    public interface OwnershipProbe {
        boolean owns(Object cpuLogic, Object job);
    }

    private static final Logger LOGGER = LoggerFactory.getLogger("ae2_pattern_disk.cpu_batch");

    private static final List<ProbeEntry> PROBES = new CopyOnWriteArrayList<>();

    private static volatile String opaqueOwner;

    private CpuBatchGuards() {}

    /** 登记一个能精确回答「这次 CPU 派发是否归它」的邻居。 */
    public static void registerProbe(String source, OwnershipProbe probe) {
        if (source == null || probe == null) {
            return;
        }
        PROBES.removeIf(entry -> entry.source().equals(source));
        PROBES.add(new ProbeEntry(source, probe));
    }

    /** 登记一个会改 CPU、却没有所有权查询口的邻居；此后本模组的 CPU 注入全局停用。 */
    public static void disable(String source) {
        String name = source == null ? "unknown" : source;
        if (opaqueOwner != null) {
            if (!opaqueOwner.equals(name)) {
                LOGGER.info("[AE2-Pattern-Disk] CPU batch injection stays off (already yielded to {})",
                        opaqueOwner);
            }
            return;
        }
        opaqueOwner = name;
        LOGGER.info("[AE2-Pattern-Disk] CPU batch injection yields to {}; batch assembler falls back to the "
                + "neighbour's / vanilla dispatch", name);
    }

    /** 是否已有不透明接管者让本模组的 CPU 注入全局退场。 */
    public static boolean isDisabled() {
        return opaqueOwner != null;
    }

    /** 供日志与诊断读取的退场原因；没有时为 {@code null}。 */
    public static String disabledBy() {
        return opaqueOwner;
    }

    /** 这次 CPU 派发是否已被别的模组接管；任何探针异常都按已接管回退。 */
    public static boolean isExternallyInjected(Object cpuLogic, Object job) {
        if (opaqueOwner != null) {
            return true;
        }
        for (var entry : PROBES) {
            try {
                if (entry.probe().owns(cpuLogic, job)) {
                    return true;
                }
            } catch (Throwable broken) {
                LOGGER.warn("[AE2-Pattern-Disk] CPU dispatch ownership probe '{}' failed; "
                        + "falling back to the neighbour's dispatch", entry.source(), broken);
                return true;
            }
        }
        return false;
    }

    /** 测试用：清掉已登记的探针与不透明接管者，避免用例之间互相污染。 */
    static void resetForTests() {
        PROBES.clear();
        opaqueOwner = null;
    }

    private record ProbeEntry(String source, OwnershipProbe probe) {}
}