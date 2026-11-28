package io.github.lounode.ae2pattern.common.menu.cell;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

import org.jetbrains.annotations.Nullable;

import net.minecraft.world.item.ItemStack;

import appeng.api.stacks.AEKey;

/**
 * 元件编码槽里「大宗元件压缩截断」的中立入口。
 *
 * <p>菜单与屏幕在总是加载的源集里，不能出现邻居模组的类型名。实现由 {@code integration/neoecoae}
 * 的 {@code EcoBulkCells} 在启动时注册；ECO 缺席时不注册，终端不显示相关按钮。</p>
 *
 * <p><b>一张元件只开一个句柄</b>：大宗元件每解析一次库存，都要把它的压缩账本整个读一遍。聚合要看网络里
 * 每台矩阵的名单、格数与库存，逐样另开会把同一张元件解析三四遍——都走 {@link Site}。</p>
 *
 * <p><b>读走副本</b>：查链与查库存在 ECO 那边不是纯读——生效截断的查询会顺带做历史账户恢复并落盘。
 * 界面在客户端算标记，读必须落在 {@code stack.copy()} 上；写才落在真元件上。</p>
 */
public final class CellBulkCutoffCompat {

    public interface Adapter {
        /**
         * 打开这张元件的句柄。
         *
         * @return 不是该适配器认识的大宗元件时 null
         */
        @Nullable
        Site open(ItemStack cell);
    }

    /** 一张大宗元件的视图：读走副本，写落真元件；写过的内容下一次读就能看见。 */
    public interface Site {

        /** 标记，按配置槽顺序、按压缩链去重（界面用）。 */
        List<Marker> markers();

        /** 同一份名单，但<b>不</b>按链去重：每个非空标记格一条，带着它所属的链。{@code item} 是配置槽里那一枚。 */
        List<Marker> rawMarkers();

        /**
         * 这张矩阵自己的存储优先级（ECO 元件级，玩家在元件的优先级界面里调的就是它）。
         *
         * <p>聚合归属先看它、再看宿主的控制器优先级：同一台控制器下多张矩阵时，玩家给每张盘起的
         * 优先级才是「谁先接」的真正依据。</p>
         */
        int storagePriority();

        /** 现在能标多少条（含空位），随已装的扩容卡变。 */
        int capacity();

        /**
         * 这张元件里<b>实际存着</b>的键（数量 &gt; 0），按链展开后就是「谁占了这台」。
         *
         * <p>上游的元件配置是<b>占了就不能撤</b>的：ECO 在保存配置时会把仍被库存占用的标记塞回去
         * （{@code ECOBulkStorageCell#protectOccupiedMarkers} → {@code canRemoveMarker}）。所以聚合与快捷标记
         * 在<b>计划</b>阶段就要知道这条链在这台上放不放得下——先按「可撤」算，写回去会被上游改回来，账面说
         * 清了 N 条而实际一条没动（实机 21.3.0 就是这样：标记被搬到前一台、后一台的重复标记留着）。
         * 中立的判据只能是这张元件自己的库存：链里任何成员还存着东西，这条链就锁在这一台。</p>
         */
        default Set<AEKey> occupiedKeys() {
            return Set.of();
        }

        /** 这条链能不能从这台撤掉：链上没有还存着东西的成员。 */
        default boolean canRelease(Set<AEKey> chain) {
            for (AEKey key : occupiedKeys()) {
                if (chain.contains(key)) {
                    return false;
                }
            }
            return true;
        }

        /**
         * 这份视图是否可信：上游查询失败时实现必须返回 false。
         *
         * <p>空名单和「读失败」在 {@link #rawMarkers()} 里长得一样，聚合不能把后者当成空盘写回——
         * 那会把元件上真实的标记整份覆盖。{@code siteOf} 因此只收可信的站点。</p>
         */
        boolean trusted();

        /**
         * 把某一格的标记换成链上的上/下一级。
         *
         * @return 是否真的调了；调用方负责落盘与广播
         */
        boolean cycleCutoff(int markerSlot, int delta);

        /**
         * 整份重写标记：前 {@code markers.size()} 格依次写成这些物品，其余清空。
         *
         * @return 是否真的改了格；没改时调用方可以省下落盘与广播
         */
        boolean setMarkers(List<ItemStack> markers);
    }

    /**
     * 一个可切换的标记：配置槽、槽里记着的标记物、这条链是否真的可压缩，它所属的整条链，以及这条链真正生效的
     * 截断层（显示用）。
     *
     * <p>{@code chain} 用集合而不是列表：走链的起点随元件记着的截断点变，只有成员集合是稳定的身份，
     * 跨矩阵判断「这两枚标记是同一条链」靠它。</p>
     *
     * <p><b>{@code item} 是配置槽里那一枚，{@code cutoff} 才是显示用的生效截断层。</b>两者必须分开：写回配置
     * 只能写 {@code item}——拿 {@code cutoff} 去写，等于替玩家把标记改成另一级（历史账本恢复时它们本来就
     * 不一致，上游 {@code getCompressionCutoff} 的注释写明了这一点），而聚合/快捷标记都是整份重写。</p>
     */
    public record Marker(int slot, ItemStack item, boolean compressible, Set<AEKey> chain, ItemStack cutoff) {

        /** 没有「生效截断层 != 配置项」这一区分的实现用：两者取同一枚。 */
        public Marker(int slot, ItemStack item, boolean compressible, Set<AEKey> chain) {
            this(slot, item, compressible, chain, item);
        }
    }

    private static volatile Adapter adapter;

    private CellBulkCutoffCompat() {
    }

    public static void register(Adapter value) {
        adapter = value;
    }

    public static boolean isAvailable() {
        return adapter != null;
    }

    @Nullable
    public static Site open(ItemStack cell) {
        Adapter current = adapter;
        return current == null ? null : current.open(cell);
    }

    /** 一次性读按链去重的名单，给界面用；批量场景自己 {@code open} 一个句柄。 */
    @Nullable
    public static List<Marker> markers(ItemStack cell) {
        Site site = open(cell);
        return site == null ? null : site.markers();
    }

    /** 去重后的名单：每个链集合只留第一条，顺序不变。 */
    public static List<Marker> dedupeByChain(List<Marker> markers) {
        var seen = new HashSet<Set<AEKey>>();
        var result = new ArrayList<Marker>(markers.size());
        for (var marker : markers) {
            if (seen.add(marker.chain())) {
                result.add(marker);
            }
        }
        return List.copyOf(result);
    }
}
