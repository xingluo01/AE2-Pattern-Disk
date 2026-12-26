package io.github.lounode.ae2pattern.client.integration;

import org.jetbrains.annotations.Nullable;

import net.neoforged.fml.ModList;

/**
 * 从配方查看器（EMI / JEI）取某个配方类别的可读标题。两边都在场时先 EMI 后 JEI，与 ECO 前缀那边一致。
 *
 * <p>某个查看器没起来或还没准备好时返回空，调用方自行兜底，不抛异常。</p>
 */
public final class MarkCategoryTitles {

    private MarkCategoryTitles() {
    }

    @Nullable
    public static String find(@Nullable String categoryId) {
        if (categoryId == null || categoryId.isBlank()) {
            return null;
        }
        try {
            if (ModList.get().isLoaded("emi")) {
                var title = EmiMarkNames.find(categoryId);
                if (title != null) {
                    var text = title.getString();
                    if (!text.isBlank()) {
                        return text;
                    }
                }
            }
            if (ModList.get().isLoaded("jei")) {
                var title = JeiMarkNames.find(categoryId);
                if (title != null) {
                    var text = title.getString();
                    if (!text.isBlank()) {
                        return text;
                    }
                }
            }
        } catch (RuntimeException ignored) {
            // 配方查看器还没起来：交给调用方兜底。
        }
        return null;
    }
}