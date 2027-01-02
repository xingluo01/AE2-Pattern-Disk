package io.github.lounode.ae2pattern.integration.rechiseledae;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;

import org.jetbrains.annotations.Nullable;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;

import com.supermartijn642.rechiseled.ae.RechiseledAE;
import com.supermartijn642.rechiseled.ae.chiseling_pattern.EncodedChiselingPattern;
import com.supermartijn642.rechiseled.api.chiseling.ChiselingBlockShape;
import com.supermartijn642.rechiseled.api.chiseling.ChiselingRecipeManager;

/**
 * Rechiseled 雕凿配方的读取与雕凿样板的编码。这是本仓唯一直接引用 Rechiseled / RechiseledAE2 类的文件，
 * 单独隔开是为了让它们缺席时只有这个类加载失败——调用方在碰它之前先用 ModList 判前置。
 *
 * <p><b>候选怎么来的。</b>Rechiseled 的一条配方是一个「风格组」，组内每条 entry 最多 6 件物品：三个形状
 * （{@code BLOCK / STAIRS / SLAB}）各有普通态与连接材质态。雕凿机器与 RechiseledAE2 的雕凿样板并不限制
 * 输入和产物必须同形状或同态：配方匹配只看两件物品是否在同一个（合并后的）组里，数量差由 worth 换算。
 * 所以这里的候选就是该组 entries 展开后的<b>全部</b>目标物品——每个形状的普通态与连接态都算，只跳过输入
 * 自己与重复项。客户端与服务端都按 entries 顺序、形状枚举顺序、普通态在连接态之前展开，序号才能对齐。</p>
 *
 * <p>输入不是候选表的一部分，而是查询的入口：终端里那个切石输入槽放着什么，就用
 * {@link ChiselingRecipeManager#getRecipeForItem} 找到它所在的合并组，再列出组内全部目标。</p>
 *
 * <p><b>配方表要按侧取。</b>Rechiseled 自己维护两份：服务端那份在数据重载时填，客户端那份由它整份同步过来
 * （玩家加入时发一次，重载时再发）。CLIENT 副本在收到之前是空的，拿它会抛
 * {@code IllegalStateException}。上游把服务端表**按序**同步，两侧都从同一个输入算，所以候选顺序一致，
 * 可以只传序号。</p>
 */
public final class ChiselingRecipes {

    private static final Logger LOGGER = LoggerFactory.getLogger("ae2_pattern_disk.integration.rechiseledae");

    /** 一项候选：把输入槽里那个物品雕成 {@code output}。输入是查询入口，不进候选项。 */
    public record Candidate(Item output) {
    }

    /** 一枚雕凿样板记下的那一对：把 {@code input} 雕成 {@code output}。 */
    public record Pair(Item input, Item output) {
    }

    /**
     * 读出这枚雕凿样板记的「把谁雕成谁」；不是雕凿样板、或读不出东西时返回 null。
     *
     * <p>给「往样板输出栏放一枚雕凿样板就切到雕凿档、并把输入与候选一起摆好」用——与过载档进档时摊行、
     * 高级档进档时读方向表同一个口径。</p>
     */
    @Nullable
    public static Pair decode(ItemStack stack) {
        if (stack == null || stack.isEmpty()) {
            return null;
        }
        try {
            var pattern = stack.get(EncodedChiselingPattern.COMPONENT_TYPE);
            if (pattern == null || pattern.containsMissingContent()) {
                // 缺内容：上游那件物品被移除过，这一对里会有一个已经不在册，反推没有意义。
                return null;
            }
            var input = pattern.input();
            var output = pattern.output();
            if (input == null || output == null || input == Items.AIR || output == Items.AIR) {
                return null;
            }
            return new Pair(input, output);
        } catch (RuntimeException | LinkageError e) {
            LOGGER.warn("Could not read an encoded chiseling pattern", e);
            return null;
        }
    }

    /**
     * 面板侧：客户端那一份配方表，列出用 {@code input} 雕得出的产物；{@code input} 为 null 时返回空表。
     * 表还没同步到、或前置缺席时也返回空表（面板会显示成空档）。
     */
    public static List<Candidate> clientCandidates(@Nullable Item input) {
        return candidates(true, input);
    }

    /**
     * 落盘侧：按序号在服务端那一份里现查。
     *
     * <p>序号来自客户端选中的那项，两侧顺序一致（见类注释），所以这里直接按下标取；越界返回 null，
     * 调用方给一句提示就完了——比写出一枚错的雕凿样板好。</p>
     */
    @Nullable
    public static Candidate serverCandidateAt(int index, @Nullable Item input) {
        var all = candidates(false, input);
        return index >= 0 && index < all.size() ? all.get(index) : null;
    }

    /**
     * 编一枚雕凿样板：它记住「把 input 雕成 output」。编码失败时返回 {@code null}。
     *
     * <p>失败必须是 null 而不是空栈：调用方把空栈当「编码成功但内容为空」处理，会去清编码槽、
     * 甚至会白扣一张网络空白样板。</p>
     */
    @Nullable
    public static ItemStack encode(Item input, Item output) {
        try {
            var stack = new ItemStack(RechiseledAE.chiseling_pattern);
            stack.set(EncodedChiselingPattern.COMPONENT_TYPE, new EncodedChiselingPattern(input, output));
            return stack;
        } catch (RuntimeException | LinkageError e) {
            LOGGER.warn("Could not encode a chiseling pattern: {} -> {}", input, output, e);
            return null;
        }
    }

    /**
     * 在客户端那份候选表里找 {@code output} 的序号，找不到返回 -1。
     *
     * <p>给配方导入用：JEI/EMI 的 + 要把雕凿档恢复成「输入 = 某方块、选中 = 某个产物」，
     * 而两侧的候选顺序一致，所以只需传一个序号（与 {@link #serverCandidateAt} 同一口径）。</p>
     */
    public static int clientIndexOf(@Nullable Item input, @Nullable Item output) {
        return indexOf(true, input, output);
    }

    /**
     * 在服务端那份候选表里找 {@code output} 的序号，找不到返回 -1。
     *
     * <p>给「放入雕凿样板就切档」用：那一步在服务端（槽内容的权威侧），只能读服务端那份表。</p>
     */
    public static int serverIndexOf(@Nullable Item input, @Nullable Item output) {
        return indexOf(false, input, output);
    }

    private static int indexOf(boolean client, @Nullable Item input, @Nullable Item output) {
        if (input == null || output == null) {
            return -1;
        }
        var all = candidates(client, input);
        for (int i = 0; i < all.size(); i++) {
            if (all.get(i).output() == output) {
                return i;
            }
        }
        return -1;
    }

    private static List<Candidate> candidates(boolean client, @Nullable Item input) {
        if (input == null) {
            return List.of();
        }
        try {
            var recipe = ChiselingRecipeManager.get(client).getRecipeForItem(input);
            if (recipe == null || !recipe.contains(input)) {
                // 这个物品不参与雕凿（没被任何配方收录）。
                return List.of();
            }

            // 真实地展开这条合并配方里的全部目标：全部 entry × 三个形状 × 普通态/连接态。
            // 上游数据里同一件物品可能被多个 entry 给出，去重并跳过输入自己，保证两侧「第 N 项」对齐。
            var result = new ArrayList<Candidate>();
            var seen = new HashSet<Item>();
            seen.add(input);
            for (var entry : recipe.entries()) {
                for (var shape : ChiselingBlockShape.values()) {
                    if (entry.hasRegularItem(shape)) {
                        var regular = entry.getRegularItem(shape);
                        if (regular != null) {
                            addCandidate(result, seen, regular.item());
                        }
                    }
                    if (entry.hasConnectingItem(shape)) {
                        var connectingItem = entry.getConnectingItem(shape);
                        if (connectingItem != null) {
                            addCandidate(result, seen, connectingItem.item());
                        }
                    }
                }
            }
            return result;
        } catch (RuntimeException | LinkageError e) {
            LOGGER.warn("Could not read Rechiseled's chiseling recipes", e);
            return List.of();
        }
    }

    private static void addCandidate(List<Candidate> result, HashSet<Item> seen, @Nullable Item item) {
        if (item == null || item == Items.AIR || !seen.add(item)) {
            return;
        }
        result.add(new Candidate(item));
    }

    private ChiselingRecipes() {
    }
}
