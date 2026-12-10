package io.github.lounode.ae2pattern.common.logic;

import org.junit.jupiter.api.Test;

import appeng.api.inventories.InternalInventory;

import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.Mockito.mock;

/**
 * 构造期自证的方向：{@code getPatternInv()} 交出的必须<em>不是</em>镜像原件。
 *
 * <p>真机路线（new 一个 Logic 看构造器炸不炸）在纯 JUnit 里走不通：构造链要建
 * {@code AppEngInternalInventory}，那要 MC 注册表；而 NeoForge 的
 * {@code Bootstrap.bootStrap()} 又要 FML 的 mod 加载表，只有真启动才拿得到。所以这里只钉住判据本身：
 * 同一个是原件就炸、不是就放过。判据被写反（{@code !=} 或漏了抛）本用例立刻红。</p>
 *
 * <p>覆盖范围说清楚：它保证判据方向对，<b>不</b>保证每个 Logic 的构造器都调了它——那四条调用点靠代码审读，
 * 以及将来有游戏运行环境时的一次实机启动。构造顺序的坑（视图建晚一步）由
 * {@link PatternDiskProviderLogic} 覆写里的注释说明，不在本用例射程内。</p>
 */
class MirrorReadOnlyGuardTest {

    @Test
    void rawMirrorHandedOutIsRejected() {
        var raw = mock(InternalInventory.class);

        assertThrows(IllegalStateException.class, () -> PatternsFromDisks.verifyMirrorIsReadOnly(raw, raw));
    }

    @Test
    void distinctViewPasses() {
        var raw = mock(InternalInventory.class);
        var view = mock(InternalInventory.class);

        assertDoesNotThrow(() -> PatternsFromDisks.verifyMirrorIsReadOnly(view, raw));
    }
}
