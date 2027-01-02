package io.github.lounode.ae2pattern.common.menu.pattern;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;

import net.minecraft.core.Direction;

import org.jetbrains.annotations.Nullable;

import appeng.api.crafting.IPatternDetails;
import appeng.api.stacks.AEKey;
import appeng.api.stacks.GenericStack;
import appeng.crafting.pattern.AEProcessingPattern;
import appeng.util.ConfigInventory;

import io.github.lounode.ae2pattern.api.PatternClassifier;
import io.github.lounode.ae2pattern.common.item.PatternDiskItem;
import io.github.lounode.ae2pattern.integration.advancedae.AdvPatternSupport;
import io.github.lounode.ae2pattern.integration.ae2cs.ResonatingPatterns;

/**
 * 处理模式衍生窗口用的共享规则：处理变体、折叠后的行表，以及从已编码样板回填编辑区。
 *
 * <p>行表与 AE2 处理样板解码时的折叠口径一致：输入按首现顺序合并同 key，输出同理，输入在前输出在后。
 * 衍生窗口的列表、高级方向按钮与过载开关都按这套行表索引，避免界面行号与编码时解析出的行号错位。</p>
 */
public final class ProcessingVariantSupport {

    public enum ProcessingVariant {
        REGULAR,
        ADVANCED,
        OVERLOADED,
        RESONATING;

        @Nullable
        public String patternTypeId() {
            return switch (this) {
                case REGULAR -> PatternDiskItem.PROCESSING_PATTERN;
                case ADVANCED -> PatternDiskItem.ADVANCED_PROCESSING_PATTERN;
                case OVERLOADED -> PatternDiskItem.OVERLOAD_PATTERN;
                case RESONATING -> PatternDiskItem.RESONATING_PATTERN;
            };
        }
    }

    public record DerivedRow(AEKey key, long amount, boolean output, int slot) {
        public GenericStack stack() {
            return new GenericStack(this.key, this.amount);
        }
    }

    private ProcessingVariantSupport() {
    }

    public static ProcessingVariant variantOf(boolean advanced, boolean overloaded, boolean resonating) {
        if (advanced) {
            return ProcessingVariant.ADVANCED;
        }
        if (overloaded) {
            return ProcessingVariant.OVERLOADED;
        }
        if (resonating) {
            return ProcessingVariant.RESONATING;
        }
        return ProcessingVariant.REGULAR;
    }

    /** 按输入在前、输出在后的顺序列出折叠后的有效行。 */
    public static List<DerivedRow> deriveRows(ConfigInventory inputs, ConfigInventory outputs) {
        var rows = new ArrayList<DerivedRow>();
        appendRows(rows, inputs, false);
        appendRows(rows, outputs, true);
        return rows;
    }

    private static void appendRows(List<DerivedRow> rows, ConfigInventory inventory, boolean output) {
        var byKey = new LinkedHashMap<AEKey, long[]>();
        for (int slot = 0; slot < inventory.size(); slot++) {
            var stack = inventory.getStack(slot);
            if (stack == null || stack.what() == null) {
                continue;
            }
            var previous = byKey.get(stack.what());
            if (previous == null) {
                byKey.put(stack.what(), new long[] { stack.amount(), slot });
            } else {
                previous[0] += stack.amount();
            }
        }
        for (var entry : byKey.entrySet()) {
            rows.add(new DerivedRow(entry.getKey(), entry.getValue()[0], output, (int) entry.getValue()[1]));
        }
    }

    public static boolean isGridEmpty(ConfigInventory inputs, ConfigInventory outputs) {
        for (int i = 0; i < inputs.size(); i++) {
            if (inputs.getStack(i) != null) {
                return false;
            }
        }
        for (int i = 0; i < outputs.size(); i++) {
            if (outputs.getStack(i) != null) {
                return false;
            }
        }
        return true;
    }

    public static boolean isProcessingLike(@Nullable IPatternDetails details) {
        if (details == null) {
            return false;
        }
        if (details instanceof AEProcessingPattern || AdvPatternSupport.isEditable(details)) {
            return true;
        }
        if (ResonatingPatterns.isResonating(details)) {
            return true;
        }
        return PatternDiskItem.OVERLOAD_PATTERN.equals(PatternClassifier.typeOf(details));
    }

    @Nullable
    public static List<GenericStack> sparseInputs(IPatternDetails details) {
        if (details instanceof AEProcessingPattern processing) {
            return processing.getSparseInputs();
        }
        if (AdvPatternSupport.isEditable(details)) {
            return AdvPatternSupport.sparseInputs(details);
        }
        if (ResonatingPatterns.isResonating(details)) {
            var sparse = ResonatingPatterns.sparseInputs(details);
            if (sparse != null) {
                return sparse;
            }
        }
        var generic = new ArrayList<GenericStack>();
        for (var input : details.getInputs()) {
            var candidates = input.getPossibleInputs();
            if (candidates.length == 0 || candidates[0] == null || candidates[0].what() == null) {
                continue;
            }
            generic.add(new GenericStack(candidates[0].what(), input.getMultiplier()));
        }
        return generic;
    }

    @Nullable
    public static List<GenericStack> sparseOutputs(IPatternDetails details) {
        if (ResonatingPatterns.isResonating(details)) {
            return ResonatingPatterns.sparseOutputs(details);
        }
        return null;
    }

    public static void fillGrid(ConfigInventory inputInventory, ConfigInventory outputInventory,
            IPatternDetails details) {
        inputInventory.clear();
        outputInventory.clear();
        var inputs = sparseInputs(details);
        if (inputs != null) {
            for (int i = 0; i < inputs.size() && i < inputInventory.size(); i++) {
                inputInventory.setStack(i, inputs.get(i));
            }
        }
        var outputs = sparseOutputs(details);
        if (outputs == null) {
            outputs = details.getOutputs();
        }
        for (int i = 0; i < outputs.size() && i < outputInventory.size(); i++) {
            outputInventory.setStack(i, outputs.get(i));
        }
    }

    @Nullable
    public static String advancedSidesString(IPatternDetails details, ConfigInventory inputs) {
        var existing = AdvPatternSupport.directionMap(details);
        if (existing == null || existing.isEmpty()) {
            return null;
        }
        var builder = new StringBuilder();
        for (int i = 0; i < inputs.size(); i++) {
            if (i > 0) {
                builder.append(',');
            }
            var key = inputs.getKey(i);
            Direction direction = key == null ? null : existing.get(key);
            builder.append(direction == null ? -1 : direction.ordinal());
        }
        return builder.toString();
    }

    public static String flagsString(boolean[] flags) {
        if (flags == null || flags.length == 0) {
            return "";
        }
        var builder = new StringBuilder();
        for (int i = 0; i < flags.length; i++) {
            if (i > 0) {
                builder.append(',');
            }
            builder.append(flags[i] ? 1 : 0);
        }
        return builder.toString();
    }

    /** 从逗号分隔的方向表读出第 slot 个输入的面序号；缺位或非法值按相邻（-1）处理。 */
    public static int advancedSideAt(@Nullable String sides, int slot) {
        var parts = sides == null || sides.isEmpty() ? new String[0] : sides.split(",");
        if (slot < 0 || slot >= parts.length) {
            return -1;
        }
        try {
            return Integer.parseInt(parts[slot].trim());
        } catch (NumberFormatException e) {
            return -1;
        }
    }

    /** 修改某个输入槽的方向，并把同一个物品占用的其它输入槽一并更新。 */
    public static String withAdvancedSide(ConfigInventory inputs, @Nullable String currentSides,
            int input, int side) {
        if (input < 0 || input >= inputs.size()) {
            return currentSides == null ? "" : currentSides;
        }
        var key = inputs.getKey(input);
        if (key == null) {
            return currentSides == null ? "" : currentSides;
        }
        var size = inputs.size();
        var sides = new int[size];
        for (int i = 0; i < size; i++) {
            sides[i] = advancedSideAt(currentSides, i);
        }
        for (int i = 0; i < size; i++) {
            if (key.equals(inputs.getKey(i))) {
                sides[i] = side;
            }
        }
        var out = new StringBuilder();
        for (int value : sides) {
            if (out.length() > 0) {
                out.append(',');
            }
            out.append(value);
        }
        return out.toString();
    }

    /**
     * 服务端广播时同步谐振可用性，并在离开处理模式时收起处理变体。
     */
    static void syncAvailability(EncodingTierMenuState menu, boolean resonatingAvailable) {
        menu.resonatingModeAvailable = resonatingAvailable;
        if (!resonatingAvailable && menu.resonatingMode) {
            menu.setResonatingMode(false);
        }
        if (menu.mode != appeng.parts.encoding.EncodingMode.PROCESSING) {
            menu.closeProcessingVariants();
        }
    }

    /**
     * 服务端数据回读后归一互斥标志：两个及以上同时为真时按优先级只留前一个。
     */
    static void normalizeMutex(EncodingTierMenuState menu) {
        if (menu.advancedMode && menu.chiselingMode) {
            menu.setAdvancedMode(false);
        }
        if (menu.advancedMode && menu.overloadedMode) {
            menu.setAdvancedMode(false);
        }
        if (menu.chiselingMode && menu.overloadedMode) {
            menu.setChiselingMode(false);
        }
        if (menu.advancedMode && menu.resonatingMode) {
            menu.setAdvancedMode(false);
        }
        if (menu.overloadedMode && menu.resonatingMode) {
            menu.setOverloadedMode(false);
        }
        if (menu.chiselingMode && menu.resonatingMode) {
            menu.setChiselingMode(false);
        }
    }
}
