package io.github.lounode.ae2pattern.integration.twinstar;

import java.lang.reflect.InvocationHandler;
import java.lang.reflect.Proxy;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import appeng.api.crafting.IPatternDetails;
import appeng.api.networking.crafting.ICraftingProvider;
import appeng.api.stacks.KeyCounter;

import io.github.lounode.ae2pattern.common.block.entity.BatchAssemblerBlockEntity;

/**
 * 把批处理装配室登记进雙星合成引擎的 {@code PushBatchers}。
 *
 * <p>引擎问两件事：这个 provider 一次能收几份（{@code maxRuns}），以及把多份交给它（{@code push}，材料是
 * 总量，与 {@code acceptPatternBatch} 同口径）。单份派发仍走 AE2 的 {@code pushPattern}，不经过这里。</p>
 *
 * <p><b>为什么按类名找</b>：它的接口模组嵌在 AE2 Gravity Tech 的 jar 里面，没有可直接引用的构建坐标；
 * 要用到的只有一个接口与一个静态登记口，用动态代理实现即可，本模组的构建不多任何依赖。</p>
 */
public final class TwinStarIntegration {

    private static final String BATCHER = "com.lumina.twinstar.api.PushBatcher";
    private static final String BATCHERS = "com.lumina.twinstar.api.PushBatchers";

    private static final Logger LOGGER = LoggerFactory.getLogger("ae2_pattern_disk.integration.twinstar");

    private TwinStarIntegration() {}

    /** 登记适配器。任何失败都只让这一个集成退场，机器回到逐份派发。 */
    public static void register() {
        try {
            var type = Class.forName(BATCHER);
            // 旧版接口没有整批推送口：它会把多份材料塞进 pushPattern，本机只记一份。那种版本上绝不能登记。
            type.getMethod("push", ICraftingProvider.class, IPatternDetails.class, KeyCounter[].class,
                    long.class);
            Class.forName(BATCHERS).getMethod("register", type).invoke(null, batcher(type));
            LOGGER.info("[AE2-Pattern-Disk] Batch assembler registered for Twin-Star batch pushes");
        } catch (Throwable absent) {
            LOGGER.warn("[AE2-Pattern-Disk] Twin-Star batch pushes could not be registered (needs a newer "
                    + "AE2 Gravity Tech); the batch assembler keeps one-craft dispatch", absent);
        }
    }

    /** 上游 {@code PushBatcher} 的代理实现。 */
    static Object batcher(Class<?> type) {
        InvocationHandler handler = (proxy, method, args) -> switch (method.getName()) {
            case "maxRuns" -> maxRuns(args[0], (IPatternDetails) args[1], (Long) args[2]);
            case "push" -> push(args[0], (IPatternDetails) args[1], (KeyCounter[]) args[2], (Long) args[3]);
            // 登记表用 contains 去重，Object 的三个方法必须答对。
            case "equals" -> proxy == args[0];
            case "hashCode" -> System.identityHashCode(proxy);
            case "toString" -> "ae2_pattern_disk:batch_assembler";
            default -> {
                if (method.isDefault()) {
                    yield InvocationHandler.invokeDefault(proxy, method, args);
                }
                throw new UnsupportedOperationException(method.toString());
            }
        };
        return Proxy.newProxyInstance(type.getClassLoader(), new Class<?>[] { type }, handler);
    }

    /** 别人的 provider 一律答 1（不整批）；本机答元件缓冲还装得下几份。 */
    private static long maxRuns(Object provider, IPatternDetails pattern, long wanted) {
        if (provider instanceof BatchAssemblerBlockEntity machine && !machine.isBusy()) {
            return Math.max(1L, Math.min(wanted, machine.availableParallelSlotsFor(pattern)));
        }
        return 1L;
    }

    /** 全有或全无：拒收时机器自己把已投进元件的部分抽回，引擎照原样退料。 */
    private static boolean push(Object provider, IPatternDetails pattern, KeyCounter[] inputs, long runs) {
        return provider instanceof BatchAssemblerBlockEntity machine
                && machine.acceptPatternBatch(pattern, inputs, runs);
    }
}
