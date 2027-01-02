package io.github.lounode.ae2pattern.mixin.ae2lt;

import java.util.List;
import java.util.Set;

import org.spongepowered.asm.mixin.extensibility.IMixinConfigPlugin;
import org.spongepowered.asm.mixin.extensibility.IMixinInfo;

import net.neoforged.fml.loading.LoadingModList;

/** 仅在 AE2 Lightning Tech 在场时应用矩阵升级混入，缺席时整个可选配置不生效。 */
public class Ae2ltMixinPlugin implements IMixinConfigPlugin {

    private boolean ae2ltLoaded;

    @Override
    public void onLoad(String mixinPackage) {
        // Mixin 配置加载早于 ModList 就绪，只能用 LoadingModList 读取模组文件表。
        LoadingModList modList = LoadingModList.get();
        ae2ltLoaded = modList != null && modList.getModFileById("ae2lt") != null;
    }

    @Override
    public String getRefMapperConfig() {
        return null;
    }

    @Override
    public boolean shouldApplyMixin(String targetClassName, String mixinClassName) {
        return ae2ltLoaded;
    }

    @Override
    public void acceptTargets(Set<String> myTargets, Set<String> otherTargets) {}

    @Override
    public List<String> getMixins() {
        return null;
    }

    @Override
    public void preApply(String targetClassName, org.objectweb.asm.tree.ClassNode targetClass, String mixinClassName,
            IMixinInfo mixinInfo) {}

    @Override
    public void postApply(String targetClassName, org.objectweb.asm.tree.ClassNode targetClass, String mixinClassName,
            IMixinInfo mixinInfo) {}
}
