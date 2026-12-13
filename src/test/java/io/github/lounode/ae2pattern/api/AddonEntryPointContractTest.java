package io.github.lounode.ae2pattern.api;

import java.lang.reflect.Method;
import java.util.LinkedHashMap;
import java.util.Map;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.junit.jupiter.api.Assumptions.assumeTrue;

/**
 * 守着附属探测的入口不被悄悄删掉。
 *
 * <p>
 * 附属不按 {@code API_VERSION} 判断兼容——版本常量在编译期就被折进它们自己的类里，运行期读不到本模组装的是哪版。
 * 它们能做的只有反射：按方法名 + 参数个数在 {@link PatternDiskApi} 上找入口，缺一个就整段集成下线，通常还不打
 * 警告。删一个方法只表现为「那台机器突然不认样板磁盘」，没有任何报错能把人引到这里。
 * </p>
 *
 * <p>
 * 0.9.16 删掉 {@code terminalView} 就是这样炸的：NEO ECO AE Extension 21.3.0 的
 * {@code PatternDiskIntegration} 探测清单里列着它，缺了以后整套磁盘集成静默停摆，它那两台持盘机器的样板槽
 * 于是拒收样板磁盘。所以这张表按上游实际探测的清单钉住，不是按「本模组自己还用不用」裁剪。
 * </p>
 *
 * <p>
 * 跳过只允许一种原因：测试环境里没有 AE2（{@link PatternDiskApi} 的签名引用了它）。环境齐了却加载不到本仓的类，
 * 那是类被改名或依赖被夹断，得当失败报。
 * </p>
 */
class AddonEntryPointContractTest {

    private static final String API = "io.github.lounode.ae2pattern.api.PatternDiskApi";
    private static final String ENV_SENTINEL = "appeng.api.inventories.InternalInventory";

    /**
     * NEO ECO AE Extension 21.3.0 的 {@code PatternDiskIntegration.REQUIRED_ENTRY_POINTS}，逐字照抄：
     * 方法名 -> 参数个数。改这张表之前先确认上游是不是已经改了那份清单。
     */
    private static final Map<String, Integer> ECO_PROBES = new LinkedHashMap<>();

    static {
        ECO_PROBES.put("isPatternDisk", 1);
        ECO_PROBES.put("contents", 1);
        ECO_PROBES.put("removeAt", 2);
        ECO_PROBES.put("decodePatterns", 2);
        ECO_PROBES.put("canAccept", 3);
        ECO_PROBES.put("insert", 4);
        ECO_PROBES.put("terminalView", 5);
        ECO_PROBES.put("registerDiskHost", 1);
        ECO_PROBES.put("maxPatterns", 1);
    }

    @Test
    void everyEntryPointNeoEcoProbesForStillExists() throws Exception {
        Class<?> api = loadApi();

        Map<String, Integer> present = new LinkedHashMap<>();
        for (Method method : api.getDeclaredMethods()) {
            present.put(method.getName() + "/" + method.getParameterCount(), 0);
        }

        for (var probe : ECO_PROBES.entrySet()) {
            String signature = probe.getKey() + "/" + probe.getValue();
            assertTrue(present.containsKey(signature),
                    "NEO ECO 探测的入口不见了：" + signature + "；它会让整套磁盘集成静默下线");
        }
    }

    /**
     * {@code terminalView} 背后还有两个类型出现在附属的签名与调用里：返回类型 {@link PatternDiskTerminalView}
     * 和 {@link PatternDiskHostView#of}。方法在、类不在，附属一样会在调用处炸。
     */
    @Test
    void theTerminalViewTypesBehindThatEntryPointStillLoad() throws Exception {
        assumeAe2Present();

        Class<?> terminalView = Class.forName("io.github.lounode.ae2pattern.api.PatternDiskTerminalView");
        Class<?> hostView = Class.forName("io.github.lounode.ae2pattern.api.PatternDiskHostView");
        Class.forName("io.github.lounode.ae2pattern.api.PatternDiskRemoveInventory");
        Class<?> inventory = Class.forName(ENV_SENTINEL);

        // 附属直接调用这三个方法，签名变了就是运行期 NoSuchMethodError。
        assertDoesNotThrow(() -> terminalView.getMethod("view"));
        assertDoesNotThrow(() -> terminalView.getMethod("invalidate"));
        assertDoesNotThrow(() -> hostView.getMethod("of", inventory, terminalView));
    }

    private static Class<?> loadApi() throws Exception {
        assumeAe2Present();
        // 环境齐了再取本仓的类：这一步失败是类被改名，不能算「跳过」。
        return Class.forName(API);
    }

    private static void assumeAe2Present() {
        boolean present = true;
        try {
            Class.forName(ENV_SENTINEL);
        } catch (Throwable missing) {
            present = false;
        }
        assumeTrue(present, "测试环境里没有 AE2，跳过附属入口守卫");
    }
}
