package io.github.lounode.ae2pattern.integration.twinstar;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import com.lumina.twinstar.api.PushBatchers;

/**
 * 双星合成引擎集成的落地点：把批处理装配室登记进它的 {@code PushBatchers}。
 *
 * <p><b>只在 {@link TwinStarSoftDep#isSupported()} 时加载</b>——本类与 {@link TwinStarBatcher} 编译期
 * 引用它的类型，缺席时加载会 {@code NoClassDefFoundError}。</p>
 */
public final class TwinStarIntegration {

    private static final Logger LOGGER = LoggerFactory.getLogger("ae2_pattern_disk.integration.twinstar");

    private TwinStarIntegration() {}

    /** 登记适配器。任何失败都只让这一个集成退场，机器回到逐份派发。 */
    public static void register() {
        try {
            PushBatchers.register(new TwinStarBatcher());
            LOGGER.info("[AE2-Pattern-Disk] Batch assembler registered for Twin-Star batch pushes");
        } catch (Throwable absent) {
            LOGGER.warn("[AE2-Pattern-Disk] Twin-Star batch pushes could not be registered; the batch "
                    + "assembler keeps one-craft dispatch", absent);
        }
    }
}
