package io.github.lounode.ae2pattern.client.gui;

import java.util.Locale;

import org.jetbrains.annotations.Nullable;

import net.minecraft.network.chat.Component;
import net.minecraft.world.item.ItemStack;

import net.neoforged.fml.ModList;

import appeng.parts.encoding.EncodingMode;

import io.github.lounode.ae2pattern.AEPatternRegistries;
import io.github.lounode.ae2pattern.client.integration.EmiMarkNames;
import io.github.lounode.ae2pattern.client.integration.JeiMarkNames;
import io.github.lounode.ae2pattern.common.menu.pattern.DiskMarkRules;
import io.github.lounode.ae2pattern.common.menu.pattern.PatternDiskEncodingTermMenu;

/**
 * Turns a disk's mark (the {@code DISK_PREFIX} component) into the line shown in its tooltip.
 *
 * <p>A mark is either an identifier or plain text. Identifiers are written when a recipe is bound to a
 * disk and look like {@code #<recipe category id>} or {@code #mode:<encoding mode>}; plain text is what
 * disks written by older builds carry, and is shown as it is.</p>
 *
 * <p>Recipe category names come from EMI, which is where the machine a recipe belongs to gets its
 * localized name ("精密锯木机", "烟熏", ...). None of that is reachable without EMI, so a missing or
 * broken EMI degrades to showing the identifier rather than failing the tooltip.</p>
 */
public final class PatternDiskMarks {

    private PatternDiskMarks() {
    }

    /** The mark to display for {@code stack}, or {@code null} when it carries none. */
    @Nullable
    public static Component displayName(ItemStack stack) {
        return displayName(stack.get(AEPatternRegistries.DISK_PREFIX.get()));
    }

    /** The mark exactly as stored, for the line shown under vanilla's advanced tooltips. */
    @Nullable
    public static String rawMark(ItemStack stack) {
        var mark = stack.get(AEPatternRegistries.DISK_PREFIX.get());
        return mark == null || mark.isEmpty() ? null : mark;
    }

    /** The readable form of a stored mark, or {@code null} when there is none. */
    @Nullable
    public static Component displayName(@Nullable String mark) {
        if (mark == null || mark.isEmpty()) {
            return null;
        }

        if (mark.startsWith(MODE_PREFIX)) {
            var modeName = mark.substring(MODE_PREFIX.length());
            if (modeName.isEmpty()) {
                // 只有一个 "#mode:"，没有模式名：显示原文，否则 tooltip 里会多出一个空行。
                return Component.literal(mark);
            }
            var mode = parseMode(modeName);
            if (mode == null && CHISELING_MARK_NAME.equalsIgnoreCase(modeName)) {
                // 旧版雕凿标记：沿用雕凿页在配方查看器里的真实类别名，查不到时退回本地化页面名。
                var chiselingName = findCategoryName(DiskMarkRules.CHISELING_CATEGORY_ID);
                return chiselingName != null
                        ? chiselingName
                        : Component.translatable("ae2_pattern_disk.mark.mode." + CHISELING_MARK_NAME);
            }
            if (mode == null) {
                // 认不出是哪个模式（例如玩家自己写下的 #mode:xyz）：显示原文，别丢一串未翻译的键名。
                return Component.literal(modeName);
            }
            // 手动编码写下的盘用的是模式标记，而导入过配方的盘用配方类别。把模式归一到它对应的规范
            // 类别名，两种盘就叫同一个名字（否则切石会同时看到“切石”和“切石样板”），搜索也才搜得到。
            var canonicalId = DiskMarkRules.categoryForMode(mode);
            var canonicalName = canonicalId == null ? null : findCategoryName(canonicalId);
            return canonicalName != null
                    ? canonicalName
                    : Component.translatable("ae2_pattern_disk.mark.mode." + modeName);
        }

        if (mark.startsWith(ID_PREFIX)) {
            var id = mark.substring(1);
            var name = findCategoryName(id);
            if (name != null) {
                return name;
            }
            if (DiskMarkRules.CHISELING_CATEGORY_ID.equals(id)) {
                // 配方查看器缺席时仍给雕凿页一个本地化名字，而不是把类别 id 原样摆给玩家。
                return Component.translatable("ae2_pattern_disk.mark.mode." + CHISELING_MARK_NAME);
            }
            return Component.literal(id);
        }

        return Component.literal(mark);
    }

    /**
     * 旧版雕凿模式标记（{@code #mode:chiseling}）里的模式名。新盘写的是雕凿页的真实类别 id
     * （{@link DiskMarkRules#CHISELING_MARK}），但旧盘仍要能识别并落到同一个显示名。
     *
     * <p>用 {@link DiskMarkRules#CHISELING_MARK_NAME} 而不是另写一份字面量：两份一旦不同步，症状是
     * 「能绑但显示原文、搜不到」，很难查。</p>
     */
    private static final String CHISELING_MARK_NAME = DiskMarkRules.CHISELING_MARK_NAME;

    private static final String MODE_PREFIX = "#mode:";
    private static final String ID_PREFIX = "#";

    /** 模式标记里那个名字对应的模式；认不出来返回 null。 */
    @Nullable
    private static EncodingMode parseMode(String modeName) {
        try {
            return EncodingMode.valueOf(modeName.toUpperCase(Locale.ROOT));
        } catch (IllegalArgumentException unknownMode) {
            return null;
        }
    }

    /** 配方查看器都是可选的，所以它们的类型各自留在自己的分支里（见 {@link EmiMarkNames}、{@link JeiMarkNames}）。 */
    @Nullable
    private static Component findCategoryName(String id) {
        if (ModList.get().isLoaded("emi")) {
            try {
                var name = EmiMarkNames.find(id);
                if (name != null) {
                    return name;
                }
            } catch (Throwable ignored) {
                // An EMI that moved its API still leaves the identifier as a usable label.
            }
        }
        if (ModList.get().isLoaded("jei")) {
            try {
                return JeiMarkNames.find(id);
            } catch (Throwable ignored) {
                // A JEI without a runtime yet still leaves the identifier as a usable label.
            }
        }
        return null;
    }
}
