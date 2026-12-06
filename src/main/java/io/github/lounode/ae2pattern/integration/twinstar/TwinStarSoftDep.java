package io.github.lounode.ae2pattern.integration.twinstar;

import org.apache.maven.artifact.versioning.ArtifactVersion;
import org.apache.maven.artifact.versioning.DefaultArtifactVersion;

import net.neoforged.fml.ModList;

/**
 * 双星合成引擎接口模组（{@code twinstar_api}，随 AE2 Gravity Tech 内嵌分发）的软依赖入口。
 */
public final class TwinStarSoftDep {

    /** 目标模组 id。 */
    public static final String MOD_ID = "twinstar_api";

    /**
     * 整批推送口 {@code PushBatcher.push} 出现的版本。更早的引擎照样能登记适配器，却会把多份材料塞进
     * {@code pushPattern}，而本机只记一份——所以版本不够时绝不能登记。
     *
     * <p>与 {@code build.gradle} 里的 {@code twinstarVersion} 是同一个数，升版本时两处一起改。</p>
     */
    private static final ArtifactVersion FIRST_WITH_BATCH_PUSH = new DefaultArtifactVersion("21.0.1.2");

    private TwinStarSoftDep() {}

    /** 目标模组在场且带整批推送口。集成类是否加载，以它为前提。 */
    public static boolean isSupported() {
        return ModList.get().getModContainerById(MOD_ID)
                .map(mod -> hasBatchPush(mod.getModInfo().getVersion()))
                .orElse(false);
    }

    static boolean hasBatchPush(ArtifactVersion version) {
        return version.compareTo(FIRST_WITH_BATCH_PUSH) >= 0;
    }
}
