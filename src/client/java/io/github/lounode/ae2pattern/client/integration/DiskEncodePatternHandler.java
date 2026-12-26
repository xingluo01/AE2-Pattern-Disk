package io.github.lounode.ae2pattern.client.integration;

import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import java.util.stream.Collectors;

import net.minecraft.world.item.crafting.RecipeHolder;

import dev.emi.emi.api.recipe.EmiRecipe;

import appeng.api.stacks.AEItemKey;
import appeng.api.stacks.AEKey;
import appeng.api.stacks.GenericStack;
import appeng.core.localization.ItemModText;
import appeng.integration.modules.emi.EmiStackHelper;
import appeng.menu.me.common.GridInventoryEntry;

import io.github.lounode.ae2pattern.client.integration.neoecoae.EcoWorkstationMarkBridge;
import io.github.lounode.ae2pattern.common.menu.pattern.PatternDiskEncodingTermMenu;

/**
 * 处理样板磁盘编码终端中通过 EMI 配方页的 + 按钮导入配方（编码到网格）。
 * 移植自 AE2 {@code EmiEncodePatternHandler}，绑定 {@link PatternDiskEncodingTermMenu}。
 */
public class DiskEncodePatternHandler extends AbstractDiskRecipeHandler<PatternDiskEncodingTermMenu> {

    public DiskEncodePatternHandler() {
        super(PatternDiskEncodingTermMenu.class);
    }

    /**
     * 绑定管理终端的菜单类：它与编码菜单共用同一套转移逻辑（管理菜单继承编码菜单），但 EMI 的
     * 登记键要精确到具体类，所以单独传一个。
     */
    @SuppressWarnings("unchecked")
    public DiskEncodePatternHandler(Class<? extends PatternDiskEncodingTermMenu> containerClass) {
        super((Class<PatternDiskEncodingTermMenu>) containerClass);
    }

    @Override
    protected Result transferRecipe(PatternDiskEncodingTermMenu menu, RecipeHolder<?> holder, EmiRecipe emiRecipe,
            boolean doTransfer) {

        var recipeId = holder != null ? holder.id() : null;
        var recipe = holder != null ? holder.value() : null;

        // 合成配方槽不分组，必须能塞进 3x3 网格。
        boolean craftingRecipe = isCraftingRecipe(recipe, emiRecipe);
        if (craftingRecipe && !fitsIn3x3Grid(recipe, emiRecipe)) {
            return Result.createFailed(ItemModText.RECIPE_TOO_LARGE.text());
        }

        // 导入前先把档位调到这份配方对应的那一档（映射表见 docs/ENCODING_MODES.md）。雕凿那条先试
        // （输入产物一对，配不上则返回 false 按普通路径继续导），它会先把三个额外档关掉。
        if (doTransfer) {
            var chiselingInputs = EmiStackHelper.ofInputs(emiRecipe);
            var chiselingOutputs = EmiStackHelper.ofOutputs(emiRecipe);
            var handledAsChiseling = DiskEncodingHelper.selectChiselingTierForImport(menu,
                    chiselingInputs, chiselingOutputs);
            if (!handledAsChiseling) {
                DiskEncodingHelper.selectTierForImport(menu, recipe);
            } else {
                // 雕凿的导入已经在上面做完了：这里直接结束，不能再往下走
                // （下面那段 encodeProcessingRecipe 内部会 setMode(PROCESSING)，把刚设好的雕凿档覆盖掉）。
                var chiselingCategory = emiRecipe.getCategory();
                var chiselingCategoryId = chiselingCategory == null ? null : chiselingCategory.getId().toString();
                menu.setPendingRecipeCategory(chiselingCategoryId);
                menu.noteCategoryImported(chiselingCategoryId);
                return Result.createSuccessful();
            }
        }
        // 探问阶段（doTransfer == false）不改任何状态，只回答「能不能转移」。

        if (doTransfer) {
            var recipeInputs = EmiStackHelper.ofInputs(emiRecipe);
            if (craftingRecipe && recipeId != null) {
                DiskEncodingHelper.encodeCraftingRecipe(menu,
                        new RecipeHolder<>(recipeId, recipe),
                        getGuiIngredientsForCrafting(emiRecipe),
                        stack -> true);
            } else {
                DiskEncodingHelper.encodeProcessingRecipe(menu,
                        recipeInputs,
                        EmiStackHelper.ofOutputs(emiRecipe));
            }

            // 记下这份配方来自哪个类别：磁盘标记要写的就是它，而它只在客户端可见。必须放在编码之后
            // ——编码会先 setMode，而手动换模式时会丢弃旧的类别，先设的会被那一下清掉。
            // 先看标识符型催化剂（AE 压印模板 / 神秘学五芒星阵 / 科能工程模具），再套 ECO 前缀。
            var category = emiRecipe.getCategory();
            var categoryId = category == null ? null : category.getId().toString();
            categoryId = CatalystMarkBridge.resolveMark(
                    categoryId, null, recipe, emiRecipe, recipeInputs);
            // ECO 大型集成工作站只注册了一个类别，升级卡区分不出：按配置优先级选唯一一个模块，换成前缀标记。
            categoryId = EcoWorkstationMarkBridge.resolveMark(
                    categoryId, null, emiRecipe, emiRecipe.getId(), menu.getPlayer().level());
            menu.setPendingRecipeCategory(categoryId);
            // 记一笔「导入过」并留下这次导入的类别：搜索栏只认这个入口填自己（见 noteCategoryImported）。
            menu.noteCategoryImported(categoryId);
        } else {
            var repo = menu.getClientRepo();
            Set<AEKey> craftableKeys = repo != null ? repo.getAllEntries().stream()
                    .filter(GridInventoryEntry::isCraftable)
                    .map(GridInventoryEntry::getWhat)
                    .collect(Collectors.toSet()) : Set.of();

            return new Result.EncodeWithCraftables(craftableKeys);
        }

        return Result.createSuccessful();
    }

    /**
     * 若配方未报告输入，则使用 EMI GUI 上显示的输入代替。
     */
    private List<List<GenericStack>> getGuiIngredientsForCrafting(EmiRecipe emiRecipe) {
        var result = new ArrayList<List<GenericStack>>(CRAFTING_GRID_WIDTH * CRAFTING_GRID_HEIGHT);
        for (int i = 0; i < CRAFTING_GRID_WIDTH * CRAFTING_GRID_HEIGHT; i++) {
            var stacks = new ArrayList<GenericStack>();

            if (i < emiRecipe.getInputs().size()) {
                for (var emiStack : emiRecipe.getInputs().get(i).getEmiStacks()) {
                    var genericStack = EmiStackHelper.toGenericStack(emiStack);
                    if (genericStack != null && genericStack.what() instanceof AEItemKey) {
                        stacks.add(genericStack);
                    }
                }
            }

            result.add(stacks);
        }

        return result;
    }
}