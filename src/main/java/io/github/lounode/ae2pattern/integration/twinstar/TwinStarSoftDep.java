package io.github.lounode.ae2pattern.integration.twinstar;

import org.apache.maven.artifact.versioning.ArtifactVersion;
import org.apache.maven.artifact.versioning.DefaultArtifactVersion;

import net.neoforged.fml.ModList;

/**
 * 双星合成引擎接口模组（{@code twinstar_api}，随 AE2 Gravity Tech 内嵌分发）的软依赖入口。
 *
 * <p>版本低于 21.0.1.2 时没有 {@code PushBatcher.push}，不登记集成，机器保持逐份派发。</p>
 */
public final class TwinStarSoftDep {

    /** 目标模组 id。 */
    public static final String MOD_ID = "twinstar_api";

    /** 整批推送口 {@code PushBatcher.push} 出现的版本；与 {@code build.gradle} 的 {@code twinstarVersion} 同步。 */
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
