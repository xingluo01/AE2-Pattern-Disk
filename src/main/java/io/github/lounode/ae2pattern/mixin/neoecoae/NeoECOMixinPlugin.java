package io.github.lounode.ae2pattern.mixin.neoecoae;

import java.util.List;
import java.util.Set;

import org.spongepowered.asm.mixin.extensibility.IMixinConfigPlugin;
import org.spongepowered.asm.mixin.extensibility.IMixinInfo;

import net.neoforged.fml.loading.LoadingModList;

/** 仅在 NEO ECO 在场时应用大型集成工作站结构校验与结果通知混入，缺席时整个可选配置不生效。 */
public class NeoECOMixinPlugin implements IMixinConfigPlugin {

    private boolean neoEcoLoaded;

    @Override
    public void onLoad(String mixinPackage) {
        // Mixin 配置加载早于 ModList 就绪，只能用 LoadingModList 读取模组文件表。
        LoadingModList modList = LoadingModList.get();
        neoEcoLoaded = modList != null && modList.getModFileById("neoecoae") != null;
    }

    @Override
    public String getRefMapperConfig() {
        return null;
    }

    @Override
    public boolean shouldApplyMixin(String targetClassName, String mixinClassName) {
        return neoEcoLoaded;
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
