package io.github.lounode.ae2pattern.integration.twinstar;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import com.lumina.twinstar.api.PushBatchers;

/**
 * 把批处理装配室登记进双星引擎的 {@code PushBatchers}。
 *
 * <p>只在 {@link TwinStarSoftDep#isSupported()} 为真时加载：本类编译期引用上游类型，缺席时加载会
 * {@code NoClassDefFoundError}。</p>
 */
public final class TwinStarIntegration {

    private static final Logger LOGGER = LoggerFactory.getLogger("ae2_pattern_disk.integration.twinstar");

    private TwinStarIntegration() {}

    /** 登记适配器。失败只影响这一个集成，机器保持逐份派发。 */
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
