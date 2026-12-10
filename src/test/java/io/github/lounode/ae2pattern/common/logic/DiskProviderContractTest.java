package io.github.lounode.ae2pattern.common.logic;

import java.lang.reflect.Method;
import java.lang.reflect.Modifier;
import java.util.List;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assumptions.assumeTrue;

/**
 * 守着「默认实现会静默做错事」的那几条契约。
 *
 * <p>
 * 这几条的共同点是：<b>删掉一处覆写不会编译失败，只会在运行期表现成另一种行为</b>。
 * </p>
 *
 * <ul>
 * <li>面板宿主的 {@code getTerminalPatternInventory()}：自 11 号 API 起它交出的<b>不是盘上的样板</b>——样板只能由本模组的
 * 编码/管理终端经 {@code VirtualPatternAccess} 读写，PAT 与外部适配一律看不到盘上的样板；方块侧给出一格恒空的上传落点
 * （或空栏）。这行以覆写形式留在每个
 * 具体面板上，是为了让它有固定落点：谁把它删掉、改成返回镜像，AE2 的默认实现就会把镜像交给终端。方块侧这道锚点
 * 挂在基类的 {@code @Override} 上、由编译期守，面板基类继承 {@code AEBasePart} 挂不住注解，只剩三个具体面板
 * 各自那一行。</li>
 * <li>{@code PatternProviderLogic#clearContent()}：父实现逐槽清镜像，每槽一次通知会把重建量放大成几千万次槽访问；
 * 删掉覆写照样编译通过，只变慢。</li>
 * </ul>
 *
 * <p>
 * 另外三条同源的契约不在这里：镜像只读由四个 Logic 在自己的构造器末尾自证
 * （{@link PatternsFromDisks#verifyMirrorIsReadOnly}），{@code clearMirror} 由 {@link PatternsFromDisks}
 * 接口编译期强制，方块宿主那一行锚点在上面的基类里。
 * </p>
 *
 * <p>
 * 用类名字符串取 {@code Class}，不在测试里写类字面量：这些类会牵进 AE2 与可选邻居的类型，字面量在类校验阶段就会去
 * 解析它们，缺模组的环境下会先炸在加载上，而不是给出「跳过了」。
 * </p>
 *
 * <p>
 * <b>跳过只允许一种原因：测试环境里没有 AE2。</b>环境齐了却加载不到本仓的类，那是类被改名或依赖被夹断，得当失败报——
 * 否则守门测试会在最该响的时候静默变绿。
 * </p>
 */
class DiskProviderContractTest {

    private static final String LOGIC = "io.github.lounode.ae2pattern.common.logic.PatternDiskProviderLogic";
    private static final String SUPPORT = "io.github.lounode.ae2pattern.common.logic.DiskHostSupport";
    private static final String PART_BASE = "io.github.lounode.ae2pattern.common.part.AbstractDiskPatternProviderPart";

    /** 环境哨兵：它在，说明 AE2 在 classpath 上，本仓的类就没有「缺依赖」这个借口。 */
    private static final String ENV_SENTINEL = "appeng.api.inventories.InternalInventory";

    /**
     * 三个具体面板宿主：每个都得自己声明，不能靠基类方法顶替。
     *
     * <p>基类那份实现做的是对的事，但它挂不住 {@code @Override}（{@code AEBasePart} 不实现 {@code PatternContainer}），
     * 所以锚点只能留在具体面板上。新增一台面板供应器时把类名加进来——这张表就是契约的覆盖面。</p>
     */
    private static final List<String> PART_HOSTS = List.of(
            "io.github.lounode.ae2pattern.common.part.PatternDiskProviderPart",
            "io.github.lounode.ae2pattern.common.part.MeteoritePatternProviderPart",
            "io.github.lounode.ae2pattern.common.part.MarkedPatternDiskProviderPart");

    @Test
    void logicKeepsClearContentOverride() {
        var logic = require(LOGIC);

        assertNotNull(declaredMethod(logic, "clearContent"),
                "PatternDiskProviderLogic 必须覆写 clearContent()：父实现逐槽清镜像，每槽一次通知会把重建量放大成"
                        + "几千万次槽访问");
    }

    @Test
    void everyPartHostDeclaresItsOwnTerminalPatternInventory() {
        for (var name : PART_HOSTS) {
            var host = require(name);
            assertNotNull(declaredMethod(host, "getTerminalPatternInventory"),
                    host.getName() + " 必须自己声明 getTerminalPatternInventory()：基类那份方法不是覆盖，"
                            + "AE2 改名时它不会响，只有这一行 @Override 会");
        }
    }

    /**
     * 存档键必须是字面量，改了就丢旧档。
     *
     * <p>这里只能用反射读字段值：两个键都是 {@code static final String} 且由字面量初始化，直接写
     * {@code DiskHostSupport.NBT_DISKS} 会被 javac 折进测试的常量池，断言退化成 {@code "disks" == "disks"}，
     * 字段改成什么都过得去。</p>
     */
    @Test
    void saveFormatKeysStayLiteral() {
        var support = require(SUPPORT);
        assertEquals("disks", staticString(support, "NBT_DISKS"),
                "磁盘栏的 NBT 键是存档协议面：改了名，旧存档里的盘就读不回来");

        var part = require(PART_BASE);
        assertEquals("pushDirection", staticString(part, "NBT_PUSH_DIRECTION"),
                "面板推入方向的 NBT 键同样是存档协议面");
    }

    /**
     * @return 已加载的类；环境缺 AE2 时整条测试跳过，否则加载不到就是失败
     */
    private static Class<?> require(String name) {
        var type = type(name);
        if (type != null) {
            return type;
        }
        assertFalse(envReady(), "测试环境有 AE2，却加载不到 " + name + "：类被改名或依赖被夹断，不能当成跳过");
        assumeTrue(false, "测试环境缺 AE2，跳过");
        return null;
    }

    private static boolean envReady() {
        return type(ENV_SENTINEL) != null;
    }

    private static Class<?> type(String name) {
        try {
            return Class.forName(name, false, DiskProviderContractTest.class.getClassLoader());
        } catch (Throwable missingDependency) {
            return null;
        }
    }

    /** @return 声明在 {@code type} 自身、public 且非 static 的无参方法；缺了、挪走了、改成 private 都返回 {@code null} */
    private static Method declaredMethod(Class<?> type, String name) {
        try {
            var method = type.getDeclaredMethod(name);
            var modifiers = method.getModifiers();
            if (!Modifier.isPublic(modifiers) || Modifier.isStatic(modifiers)) {
                return null;
            }
            return method;
        } catch (NoSuchMethodException e) {
            return null;
        }
    }

    private static String staticString(Class<?> type, String fieldName) {
        try {
            var field = type.getDeclaredField(fieldName);
            field.setAccessible(true);
            return String.valueOf(field.get(null));
        } catch (ReflectiveOperationException e) {
            return "<缺失：" + fieldName + ">";
        }
    }
}
