package io.github.lounode.ae2pattern.common.menu.pattern;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Objects;

import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.RecipeType;
import net.minecraft.world.item.crafting.SingleRecipeInput;
import net.minecraft.world.item.crafting.SmithingRecipeInput;

import org.jetbrains.annotations.Nullable;

import appeng.api.crafting.PatternDetailsHelper;
import appeng.api.stacks.AEItemKey;
import appeng.api.stacks.AEKey;
import appeng.api.stacks.GenericStack;

import io.github.lounode.ae2pattern.integration.advancedae.AdvPatternSupport;
import io.github.lounode.ae2pattern.integration.ae2cs.ResonatingPatterns;
import io.github.lounode.ae2pattern.integration.ae2lt.OverloadPatterns;

/**
 * 四套样板编码：把编码区当前的内容编成一枚样板（合成 / 加工 / 锻造 / 切石）。
 *
 * <p>从 {@code PatternDiskEncodingTermMenu} 抽出来——那里原本同时管着菜单槽位、同步、磁盘写入与四种编码，
 * 1700 多行里这四套编逻辑是唯一可以整块摘走的部分。搬出来之后它只依赖
 * {@link IPatternEncodingHost} 暴露的七样状态，不再碰菜单的任何私有字段。</p>
 *
 * <p>没有搬走的那部分是有意留下的：{@code encode()} 作为入口负责「先编码、再决定写哪张盘、扣网络空白样板、
 * 清空槽位」这一串副作用，与菜单的写盘链路绑得太紧；{@code getAndUpdateOutput()} 会顺带改写缓存，
 * 属菜单状态管理。两者都经宿主接口回调。</p>
 */
public final class PatternEncodingLogic {

    /** 编码区的合成网格是 3&times;3。 */
    private static final int CRAFTING_GRID_SLOTS = 9;

    private final IPatternEncodingHost host;

    public PatternEncodingLogic(IPatternEncodingHost host) {
        this.host = host;
    }

    /** 处理样式板当前编辑区的折叠前输入输出，供高级 / 过载 / 谐振编码共用。 */
    public record ProcessingContent(List<GenericStack> inputs, List<GenericStack> outputs) {
    }

    /**
     * 按当前开关折叠处理样板的输入输出；内容不足（无输入或缺主产物）时返回 null。
     */
    @Nullable
    public ProcessingContent buildProcessingContent() {
        var inputs = this.host.getEncodedInputs();
        var outputsInv = this.host.getEncodedOutputs();

        var rawInputs = new GenericStack[inputs.size()];
        boolean valid = false;
        for (int slot = 0; slot < inputs.size(); slot++) {
            rawInputs[slot] = inputs.getStack(slot);
            if (rawInputs[slot] != null) valid = true;
        }
        if (!valid) return null;

        final boolean mergeSameItems = this.host.isEncodingMergeSameItems();
        List<GenericStack> mergedInputs;
        if (mergeSameItems) {
            var byKey = new LinkedHashMap<AEKey, Long>();
            for (var in : rawInputs) {
                if (in != null) {
                    byKey.merge(in.what(), in.amount(), Long::sum);
                }
            }
            mergedInputs = new ArrayList<>();
            for (var e : byKey.entrySet()) {
                mergedInputs.add(new GenericStack(e.getKey(), e.getValue()));
            }
        } else {
            mergedInputs = new ArrayList<>(Arrays.asList(rawInputs));
            mergedInputs.removeIf(Objects::isNull);
        }

        var rawOutputs = new GenericStack[outputsInv.size()];
        for (int slot = 0; slot < outputsInv.size(); slot++) {
            rawOutputs[slot] = outputsInv.getStack(slot);
        }
        if (rawOutputs[0] == null) return null;

        List<GenericStack> mergedOutputs;
        if (mergeSameItems) {
            var byKey = new LinkedHashMap<AEKey, Long>();
            for (var out : rawOutputs) {
                if (out != null) {
                    byKey.merge(out.what(), out.amount(), Long::sum);
                }
            }
            mergedOutputs = new ArrayList<>();
            for (var e : byKey.entrySet()) {
                mergedOutputs.add(new GenericStack(e.getKey(), e.getValue()));
            }
        } else {
            mergedOutputs = new ArrayList<>(Arrays.asList(rawOutputs));
            mergedOutputs.removeIf(Objects::isNull);
        }
        return new ProcessingContent(mergedInputs, mergedOutputs);
    }

    /**
     * 过载档的编码：以当前处理编辑区的折叠内容编出源处理样板，再按衍生行表的组件匹配开关转成过载样板。
     */
    @Nullable
    public ItemStack encodeOverloadedPattern(ProcessingContent content,
            List<ProcessingVariantSupport.DerivedRow> rows,
            java.util.function.IntPredicate rowIgnoresComponents) {
        if (content == null || content.inputs().isEmpty() || content.outputs().isEmpty() || rows.isEmpty()) {
            return null;
        }
        var source = PatternDetailsHelper.encodeProcessingPattern(content.inputs(), content.outputs());
        if (source == null || source.isEmpty()) {
            return null;
        }
        var inputRowByKey = new java.util.HashMap<AEKey, Integer>();
        var outputRowByKey = new java.util.HashMap<AEKey, Integer>();
        for (int row = 0; row < rows.size(); row++) {
            var derived = rows.get(row);
            (derived.output() ? outputRowByKey : inputRowByKey).putIfAbsent(derived.key(), row);
        }
        int inputCount = content.inputs().size();
        int outputCount = content.outputs().size();
        var isOutput = new boolean[inputCount + outputCount];
        var ignoresComponents = new boolean[inputCount + outputCount];
        for (int i = 0; i < inputCount; i++) {
            var row = inputRowByKey.get(content.inputs().get(i).what());
            ignoresComponents[i] = row != null && rowIgnoresComponents.test(row);
        }
        for (int i = 0; i < outputCount; i++) {
            int index = inputCount + i;
            isOutput[index] = true;
            var row = outputRowByKey.get(content.outputs().get(i).what());
            ignoresComponents[index] = row != null && rowIgnoresComponents.test(row);
        }
        return OverloadPatterns.encode(source, isOutput, ignoresComponents, this.host.getLevel());
    }

    /** 按当前模式编一枚样板；内容不足以编码时返回 null。 */
    @Nullable
    public ItemStack encodePattern() {
        var mode = this.host.getEncodingMode();
        if (mode == appeng.parts.encoding.EncodingMode.PROCESSING
                && (this.host.isAdvancedMode() || this.host.isResonatingMode())) {
            return encodeProcessingPattern();
        }
        return switch (mode) {
            case CRAFTING -> encodeCraftingPattern();
            case PROCESSING -> encodeProcessingPattern();
            case SMITHING_TABLE -> encodeSmithingTablePattern();
            case STONECUTTING -> encodeStonecuttingPattern();
        };
    }

    @Nullable
    private ItemStack encodeCraftingPattern() {
        var ingredients = new ItemStack[CRAFTING_GRID_SLOTS];
        boolean valid = false;
        for (int x = 0; x < ingredients.length; x++) {
            ingredients[x] = this.host.getCraftingIngredient(x);
            if (ingredients[x] == null) return null;
            else if (!ingredients[x].isEmpty()) valid = true;
        }
        if (!valid) return null;
        var result = this.host.updateAndGetCraftingOutput();
        var recipe = this.host.getCurrentCraftingRecipe();
        if (result.isEmpty() || recipe == null) return null;
        return PatternDetailsHelper.encodeCraftingPattern(recipe, ingredients, result,
                this.host.isEncodingSubstitute(), this.host.isEncodingSubstituteFluids());
    }

    @Nullable
    private ItemStack encodeProcessingPattern() {
        var content = buildProcessingContent();
        if (content == null) return null;

        if (this.host.isResonatingMode()) {
            var resonating = ResonatingPatterns.encode(content.inputs(), content.outputs());
            if (resonating != null) {
                return resonating;
            }
            return null;
        }
        if (this.host.isAdvancedMode()) {
            var advanced = AdvPatternSupport.encodeProcessing(content.inputs(), content.outputs(),
                    this.host.advancedSidesByKey());
            if (advanced != null) {
                return advanced;
            }
        }
        return PatternDetailsHelper.encodeProcessingPattern(content.inputs(), content.outputs());
    }

    @Nullable
    private ItemStack encodeSmithingTablePattern() {
        var inputs = this.host.getEncodedInputs();
        if (!(inputs.getKey(0) instanceof AEItemKey template)
                || !(inputs.getKey(1) instanceof AEItemKey base)
                || !(inputs.getKey(2) instanceof AEItemKey addition)) {
            return null;
        }
        var input = new SmithingRecipeInput(template.toStack(), base.toStack(), addition.toStack());
        var level = this.host.getLevel();
        var recipe = level.getRecipeManager().getRecipeFor(RecipeType.SMITHING, input, level).orElse(null);
        if (recipe == null) return null;
        var output = AEItemKey.of(recipe.value().assemble(input, level.registryAccess()));
        return PatternDetailsHelper.encodeSmithingTablePattern(recipe, template, base, addition, output,
                isSubstitution());
    }

    @Nullable
    private ItemStack encodeStonecuttingPattern() {
        var recipeId = this.host.getStonecuttingRecipeId();
        if (recipeId == null) return null;
        if (!(this.host.getEncodedInputs().getKey(0) instanceof AEItemKey input)) return null;
        var recipeInput = new SingleRecipeInput(input.toStack());
        var level = this.host.getLevel();
        var recipe = level.getRecipeManager().getRecipeFor(RecipeType.STONECUTTING, recipeInput, level, recipeId)
                .orElse(null);
        if (recipe == null) return null;
        var output = AEItemKey.of(recipe.value().getResultItem(level.registryAccess()));
        return PatternDetailsHelper.encodeStonecuttingPattern(recipe, input, output, isSubstitution());
    }

    /** 替代开关的统一入口：锻造与切石用的是同一个「替代物」判定。 */
    private boolean isSubstitution() {
        return this.host.isEncodingSubstitute();
    }
}
