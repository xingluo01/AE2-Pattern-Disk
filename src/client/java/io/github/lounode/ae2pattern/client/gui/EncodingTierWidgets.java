package io.github.lounode.ae2pattern.client.gui;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.function.BooleanSupplier;
import java.util.function.Consumer;

import org.jetbrains.annotations.Nullable;

import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;

import appeng.client.gui.style.Blitter;
import appeng.parts.encoding.EncodingMode;

import io.github.lounode.ae2pattern.common.item.PatternDiskItem;
import io.github.lounode.ae2pattern.common.menu.pattern.DiskMarkRules;
import io.github.lounode.ae2pattern.common.menu.pattern.PatternDiskEncodingTermMenu;
import io.github.lounode.ae2pattern.common.menu.pattern.ProcessingVariantSupport;

/**
 * 编码终端的「档位 / 模式」控件组：常规四档面板的可见性、额外档注册表，以及常驻模式子按钮的
 * 图标 / 提示语 / 可用性与互斥都收在这里。屏幕只保留 {@code init} / 渲染覆写与一行转调。
 *
 * <p>本类不持有屏幕，构造期只收窄依赖：菜单对象、常规面板表、额外档面板与处理衍生窗口。
 * {@code currentPatternTypeId()} 由磁盘列表控件组以 {@code Supplier} 回调注入，避免两份状态散开。
 * 详见 {@code docs/ENCODING_MODES.md}。</p>
 */
final class EncodingTierWidgets {

    private static final String STATES = "ae2_pattern_disk:textures/guis/states.png";

    // states.png 第 16 行八枚图标（y=16，x=0/16/.../112）：合成/处理/锻造/切石/雕凿/高级/过载/谐振。
    private static final Blitter ICON_CRAFTING = iconAt(0);
    private static final Blitter ICON_PROCESSING = iconAt(16);
    private static final Blitter ICON_SMITHING = iconAt(32);
    private static final Blitter ICON_STONECUTTING = iconAt(48);
    private static final Blitter ICON_CHISELING = iconAt(64);

    private final PatternDiskEncodingTermMenu menu;
    private final Map<EncodingMode, DiskEncodingModePanel> modePanels;
    @Nullable
    private final ProcessingVariantPanel variantPanel;

    /** 额外档注册表（构造器里建好，之后只读）。加一档就在这里加一项。 */
    private final List<ExtraTier> extraTiers;

    EncodingTierWidgets(PatternDiskEncodingTermMenu menu,
            Map<EncodingMode, DiskEncodingModePanel> modePanels,
            @Nullable DiskEncodingModePanel chiselingPanel,
            @Nullable ProcessingVariantPanel variantPanel) {
        this.menu = menu;
        this.modePanels = modePanels;
        this.variantPanel = variantPanel;

        this.extraTiers = List.of(
                new ExtraTier(ICON_CHISELING,
                        "gui.ae2_pattern_disk.encoding_terminal.chiseling_mode",
                        PatternDiskItem.CHISELING_PATTERN,
                        chiselingPanel,
                        () -> menu.chiselingModeAvailable
                                && PatternDiskEncodingTermMenu.CHISELING_TIER_ENABLED,
                        () -> menu.chiselingMode,
                        menu::setChiselingMode));
    }

    /** 每帧同步所有编码模式面板的可见性（均从档位注册表派生）。 */
    void updateBeforeRender() {
        // 根据当前模式切换面板可见性。额外档是并列的：任一开着时四个常规面板全让位。
        var currentMode = menu.getMode();
        var regular = !anyExtraTierActive();
        for (var entry : this.modePanels.entrySet()) {
            entry.getValue().setVisible(regular && entry.getKey() == currentMode);
        }
        for (var tier : this.extraTiers) {
            if (tier.panel() != null) {
                tier.panel().setVisible(tier.active().getAsBoolean());
            }
        }
        if (this.variantPanel != null) {
            boolean hasProcessingVariant = menu.advancedModeAvailable
                    || menu.overloadedModeAvailable
                    || menu.resonatingModeAvailable;
            this.variantPanel.setVisible(regular && currentMode == EncodingMode.PROCESSING && hasProcessingVariant);
        }
    }

    /** 常规四档的图标。 */
    private static Blitter iconFor(EncodingMode mode) {
        return switch (mode) {
            case CRAFTING -> ICON_CRAFTING;
            case PROCESSING -> ICON_PROCESSING;
            case SMITHING_TABLE -> ICON_SMITHING;
            case STONECUTTING -> ICON_STONECUTTING;
        };
    }

    private static Blitter iconAt(int x) {
        return Blitter.texture(ResourceLocation.parse(STATES)).src(x, 16, 16, 16);
    }

    /**
     * 一个额外档的全部声明。顺序 = 常驻模式子按钮里额外档的排列顺序。
     *
     * <p>{@code panel} 为 null 时该档不可用（按钮直接隐藏，不占位）；{@code available}/{@code active} 用
     * Supplier 而不是即时值，因为它们是菜单字段，每帧都可能在变（升级槽里的卡被拿走、服务端回读等）。
     * {@code patternTypeId} 是该档编出的样板物品 id，也就是磁盘类型锁里存的那个串
     * （{@code PatternDiskContents.type}），值取自 {@code PatternDiskItem} 那组常量。</p>
     */
    private record ExtraTier(
            Blitter icon,
            String nameKey,
            @Nullable String patternTypeId,
            @Nullable DiskEncodingModePanel panel,
            BooleanSupplier available,
            BooleanSupplier active,
            Consumer<Boolean> setter) {
    }

    /** 当前开着的是第几个额外档；都没开时返回 -1（即停在常规档）。 */
    private int activeTier() {
        for (int i = 0; i < this.extraTiers.size(); i++) {
            if (this.extraTiers.get(i).active().getAsBoolean()) {
                return i;
            }
        }
        return -1;
    }

    /** 常驻模式子按钮的显示顺序（处理变体由衍生窗口顶部的页签负责，不在这里重复）。 */
    private static final List<EncodingMode> MODE_BUTTON_ORDER = List.of(
            EncodingMode.CRAFTING,
            EncodingMode.PROCESSING,
            EncodingMode.STONECUTTING,
            EncodingMode.SMITHING_TABLE);

    /**
     * 常驻模式子按钮：合成、处理、切石、锻造、雕凿；雕凿按可用性按需显隐。
     *
     * <p>顺序即按钮的列优先顺序（一列最多两行）；不可用项由子界面过滤隐藏，不参与排布。</p>
     */
    List<EncodingModePanel.Choice> modeChoices() {
        var currentMode = menu.getMode();
        var regular = !anyExtraTierActive();

        var choices = new ArrayList<EncodingModePanel.Choice>();
        for (var mode : MODE_BUTTON_ORDER) {
            boolean selected = regular && currentMode == mode;
            choices.add(new EncodingModePanel.Choice(
                    iconFor(mode),
                    List.of(modeName(mode)),
                    selected,
                    true,
                    () -> pickMode(mode)));
        }
        for (int i = 0; i < this.extraTiers.size(); i++) {
            var tier = this.extraTiers.get(i);
            var index = i;
            choices.add(new EncodingModePanel.Choice(
                    tier.icon(),
                    List.of(Component.translatable(tier.nameKey())),
                    tier.active().getAsBoolean(),
                    tier.panel() != null && tier.available().getAsBoolean(),
                    () -> pickExtraTier(index)));
        }
        return choices;
    }

    /**
     * 直接点到某个常规档。
     *
     * <p>档位与额外开关要在**同一帧内**全部落定，否则屏幕会看见一个中间态：{@code mode} 是
     * {@code @GuiSync} 的服务端权威字段，{@code setMode} 在客户端只发包、不本地改，要等一个往返才切过去；
     * 而 {@code advancedMode} / {@code chiselingMode} 在客户端是立即生效的。两者不同步，从额外档切到常规档
     * 时就会先回落到上一次的常规档去（等往返才到目标），看起来像「闪了一下」。所以最后补一句本地赋值。
     * AE2 自己不必补，是因为它四个档全走 {@code mode}，切换只是单次延迟、不存在中间态。</p>
     *
     * <p>赋值必须在 {@code setMode} <b>之后</b>：那个方法内部要读 {@code this.mode != mode} 来决定是否
     * 重算切石配方，先改本地值会把那一步跳过。</p>
     */
    private void pickMode(EncodingMode mode) {
        closeAllExtraTiers();
        menu.closeProcessingVariants();
        menu.setMode(mode);
        // 等一个往返才切过去的话，从额外档回来时会先回落到上一次的常规档，中间那一下看着像「闪了一下」。
        menu.mode = mode;
    }

    /** 切到某一个额外档。互斥由 {@link #closeAllExtraTiers()} 统一收。 */
    private void pickExtraTier(int index) {
        closeAllExtraTiers();
        menu.closeProcessingVariants();
        this.extraTiers.get(index).setter().accept(true);
    }

    /** 收掉所有开着的额外档。只对真正开着的那个发关闭，免得平白多发一次客户端动作。 */
    private void closeAllExtraTiers() {
        for (var tier : this.extraTiers) {
            if (tier.active().getAsBoolean()) {
                tier.setter().accept(false);
            }
        }
    }

    /** 当前是否停在某个额外档上（常规档的高亮与可见性都看它）。 */
    private boolean anyExtraTierActive() {
        return activeTier() >= 0;
    }

    /** 常规档的配方类型名。 */
    private static Component modeName(EncodingMode mode) {
        return switch (mode) {
            case CRAFTING -> Component.translatable("ae2_pattern_disk.tooltip.type.crafting");
            case PROCESSING -> Component.translatable("ae2_pattern_disk.tooltip.type.processing");
            case SMITHING_TABLE -> Component.translatable("ae2_pattern_disk.tooltip.type.smithing");
            case STONECUTTING -> Component.translatable("ae2_pattern_disk.tooltip.type.stonecutting");
        };
    }

    /**
     * 当前档位编出的样板物品 id——本档判「哪张盘属于我这一组」的锚点。
     *
     * <p>额外档各问自己注册表里那一格（雕凿/高级/过载各有各的样板物品，且它们的 {@code mode} 停在
     * 进入本档之前那个常规档，直接问 {@code getMode()} 会答错）；常规四档由模式推，值与映射都在
     * {@code DiskMarkRules}。</p>
     */
    String currentPatternTypeId() {
        // 额外档优先：雕凿档下 mode 仍停着进入前的常规档，直接问它会答错。
        var tier = activeTier();
        if (tier >= 0) {
            return this.extraTiers.get(tier).patternTypeId();
        }
        if (menu.getMode() == EncodingMode.PROCESSING) {
            var variant = menu.getCurrentProcessingVariant();
            if (variant != ProcessingVariantSupport.ProcessingVariant.REGULAR) {
                return variant.patternTypeId();
            }
        }
        return DiskMarkRules.patternTypeForMode(menu.getMode());
    }
}
