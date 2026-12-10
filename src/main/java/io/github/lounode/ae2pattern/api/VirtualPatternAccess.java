package io.github.lounode.ae2pattern.api;

import java.util.List;

import org.jetbrains.annotations.Nullable;

import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;

/**
 * 与样板磁盘上**虚拟样板**打交道的唯一入口，给适配过的设备用。
 *
 * <p><b>为什么要有这一层。</b>未适配的设备（样板访问终端之类）现在拿到的是空栏，看不见也取不走盘上的虚拟样板；
 * 适配的设备不应该再去自己读写 {@code DISK_CONTENTS} 组件——那会把"取一张要记一笔空白样板账""欠账的盘不能动"
 * 这些规则复制一遍，复制出来的第二份迟早和最权威的那份走偏。取走、写回、盘间搬运在这里各一个方法，规则只有一份。</p>
 *
 * <p><b>三条语义</b>（与自建终端完全一致，见 {@code docs/ARCHITECTURE.md} §2.4、§4.2）：</p>
 * <ul>
 *   <li>取走要么扣一张空白样板，要么（{@code allowDebt}）记成这张盘的债；两者都不许时拒绝，盘原样不动。</li>
 *   <li>写回时省下的那张空白优先抵这张盘的债，抵完才进网络。</li>
 *   <li>盘间搬运不记账：样板只是换了一张盘，没有交到玩家手里。</li>
 * </ul>
 *
 * <p>取走时要么扣一张空白样板，要么（{@code allowDebt}）记成这张盘的债；两者都不许时拒绝，盘原样不动。
 * 欠账的盘仍可以被读、被写（写盘省下的空白先抵债），只是不能被整张搬走——那一条由容器守（不取不放、
 * 不许拆、不许炸）兜着，不在本类里判。</p>
 */
public final class VirtualPatternAccess {

    private VirtualPatternAccess() {
    }

    /**
     * 取走一张虚拟样板的结果。
     *
     * @param pattern           取到的样板；{@link ItemStack#EMPTY} 表示这次没取走（盘被锁、下标越界、或者拿不出账）
     * @param paidByBlankPattern 这次是网络/终端拿出的那张空白样板付的账；为 {@code false} 时记成了盘上的债
     * @param debtAfter          取完之后这张盘还欠几张
     */
    public record Take(ItemStack pattern, boolean paidByBlankPattern, int debtAfter) {

        static final Take REFUSED = new Take(ItemStack.EMPTY, false, 0);

        public boolean taken() {
            return !pattern.isEmpty();
        }
    }

    /**
     * @param disk 样板磁盘；不是盘、或是只读镜像时返回空表
     * @return 盘上样板的副本（调用方随便改，不会影响盘）；这不是活引用
     */
    public static List<ItemStack> patterns(ItemStack disk) {
        var contents = PatternDiskApi.contents(disk);
        if (contents == null) {
            return List.of();
        }
        return contents.patterns().stream().map(ItemStack::copy).toList();
    }

    /**
     * 取走一张虚拟样板，并按约定记账。
     *
     * <p>{@code sink} 拿得出一张空白样板就扣它（{@code paidByBlankPattern = true}）；拿不出时：{@code allowDebt}
     * 为真就把这一张记成这张盘的债，为假就整个拒绝——盘、账都不动。自建终端用的是"先拒绝、债兜底"这两档，
     * 适配设备自己决定用哪档，规则由这里统一执行。</p>
     *
     * @param disk      要取的盘，成功时就地改写（调用方自己负责把这张栈写回槽位）
     * @param index     要取的那张在 {@link PatternDiskContents#patterns()} 里的下标
     * @param sink      付账的 ME 网络，{@code null} 表示没有网络可扣（等价于"直接记债"，但仍要 {@code allowDebt}）
     * @param allowDebt 拿不出空白样板时是否允许记债
     */
    public static Take take(ItemStack disk, int index, @Nullable BlankPatternSink sink, boolean allowDebt) {
        var contents = PatternDiskApi.contents(disk);
        if (contents == null) {
            return Take.REFUSED;
        }
        if (index < 0 || index >= contents.patterns().size()) {
            return Take.REFUSED;
        }
        boolean paid = sink != null && sink.drawBlankPatterns(1);
        if (!paid && !allowDebt) {
            return Take.REFUSED;
        }
        var taken = contents.patterns().get(index).copy();
        // paid 时债不动（这张由网络付了），没付时 takeOut 会 +1 并把上限压下去。
        var after = paid ? contents.remove(index) : contents.takeOut(index);
        PatternDiskComponents.write(disk, after);
        return new Take(taken, paid, after.debt());
    }

    /**
     * 写一张样板进磁盘，并按约定记账：这张盘欠着空白样板时，写盘省下的那张优先抵债；否则退还网络。
     *
     * @return {@link ItemStack#EMPTY} 表示写进去了，否则是原样退回的 {@code pattern}
     */
    public static ItemStack write(ItemStack disk, ItemStack pattern, Level level, @Nullable BlankPatternSink sink) {
        return PatternDiskApi.insert(disk, pattern, level, sink);
    }

    /**
     * 把一张虚拟样板从一张盘搬到另一张盘。**两边都不记账**：样板没有交到玩家手里，网络也没有多出或少掉空白样板。
     *
     * <p>目标盘收不下（满、类型锁、同主产物）就整体失败，源盘原样不动。</p>
     *
     * @return 是否搬过去了
     */
    public static boolean move(ItemStack from, int index, ItemStack to, Level level) {
        var fromContents = PatternDiskApi.contents(from);
        var toContents = PatternDiskApi.contents(to);
        if (fromContents == null || toContents == null) {
            return false;
        }
        if (index < 0 || index >= fromContents.patterns().size()) {
            return false;
        }
        if (!(to.getItem() instanceof IPatternDisk target)) {
            return false;
        }
        var pattern = fromContents.patterns().get(index).copy();
        if (!target.tryInsert(to, pattern, level)) {
            return false;
        }
        // 目标已收下；源盘这一步只删不记账（下标前面校验过，删必定成功）。
        PatternDiskComponents.write(from, fromContents.remove(index));
        return true;
    }
}
