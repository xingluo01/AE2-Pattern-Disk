package io.github.lounode.ae2pattern.integration.twinstar;

import net.neoforged.fml.ModList;

/**
 * 雙星合成引擎接口模组（{@code twinstar_api}，随 AE2 Gravity Tech 内嵌分发）的软依赖入口。
 */
public final class TwinStarSoftDep {

    /** 目标模组 id。产品代码只认这个字符串，不认它的类。 */
    public static final String MOD_ID = "twinstar_api";

    private TwinStarSoftDep() {}

    /** 目标模组是否在场。 */
    public static boolean isLoaded() {
        return ModList.get().isLoaded(MOD_ID);
    }
}
