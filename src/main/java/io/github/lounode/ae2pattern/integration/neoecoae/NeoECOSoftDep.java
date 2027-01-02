package io.github.lounode.ae2pattern.integration.neoecoae;

import net.neoforged.fml.ModList;

/**
 * NEO ECO 的在场判定。本类故意不引用任何 ECO 类型，缺席时也能被总是加载的代码安全调用。
 */
public final class NeoECOSoftDep {

    public static final String MOD_ID = "neoecoae";

    private NeoECOSoftDep() {}

    public static boolean isLoaded() {
        return ModList.get().isLoaded(MOD_ID);
    }
}
