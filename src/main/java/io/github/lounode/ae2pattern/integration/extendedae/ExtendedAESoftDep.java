package io.github.lounode.ae2pattern.integration.extendedae;

import net.neoforged.fml.ModList;

/** ExtendedAE（EAE）在场判定。只碰模组列表，不引用任何 EAE 类型，缺席时加载本类安全。 */
public final class ExtendedAESoftDep {

    public static final String MOD_ID = "extendedae";

    private ExtendedAESoftDep() {}

    public static boolean isLoaded() {
        return ModList.get().isLoaded(MOD_ID);
    }
}
