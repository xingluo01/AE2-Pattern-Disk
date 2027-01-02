package io.github.lounode.ae2pattern.common.menu.pattern;

import java.util.List;

import org.jetbrains.annotations.Nullable;

import net.minecraft.world.item.ItemStack;

import it.unimi.dsi.fastutil.longs.Long2ObjectOpenHashMap;
import it.unimi.dsi.fastutil.longs.LongOpenHashSet;

import appeng.api.config.ShowPatternProviders;

import io.github.lounode.ae2pattern.network.DiskContentPayload;
import io.github.lounode.ae2pattern.network.DiskHostListPayload;

/**
 * 管理终端的客户端视图镜像：服务端下发的分组清单、显示状态五元组与按需推送的磁盘内容都缓存在这里。
 *
 * <p>这一整块状态纯属客户端只读镜像，对菜单零引用：元组的编解码是静态纯函数，「沿用当前显示档 / 折叠开关」
 * 由调用方以快照参数传进来。客户端动作名与发包口仍留在菜单类，本类只收/存/编解码。</p>
 */
final class DiskClientView {

    /** 视图状态解码结果：一次视图状态上报。 */
    record ViewState(boolean hideEmptySlots, long selectedSerial,
            DiskEncodingLogic.SearchScope searchScope,
            ShowPatternProviders shownProviders, boolean collapseVirtualPatterns) {
    }

    /** 客户端侧：服务端推送的分组清单（Screen 每帧读）。 */
    private List<DiskHostListPayload.HostGroup> hostList = List.of();

    /** 客户端侧：服务端最近一次是按哪种显示模式筛的清单，屏幕用它回显按钮图标。 */
    private ShowPatternProviders shownProviders = ShowPatternProviders.VISIBLE;
    /** 服务端下发的“是否隐藏空槽位”当前值（屏幕开关的初值，不再由客户端自行默认）。 */
    private boolean viewHideEmptySlots = true;
    /** 服务端下发的「折叠虚拟样板」当前值（屏幕开关的初值，默认关闭＝正常展开）。 */
    private boolean viewCollapseVirtualPatterns;
    /** 服务端下发的当前选中盘序列号，0 = 未选中。 */
    private long viewSelectedSerial;
    /** 服务端下发的样板内容搜索范围（新搜索栏那枚轮换按钮的当前档）。 */
    private DiskEncodingLogic.SearchScope viewSearchScope = DiskEncodingLogic.SearchScope.BOTH;

    /** 客户端侧：按序列号缓存的磁盘内容（Screen 每帧读）。 */
    private final Long2ObjectOpenHashMap<List<ItemStack>> diskContents = new Long2ObjectOpenHashMap<>();

    void receiveHostList(List<DiskHostListPayload.HostGroup> hosts, ShowPatternProviders shownProviders,
            boolean hideEmptySlots, long selectedSerial, DiskEncodingLogic.SearchScope searchScope,
            boolean collapseVirtualPatterns) {
        this.hostList = List.copyOf(hosts);
        this.shownProviders = shownProviders;
        this.viewHideEmptySlots = hideEmptySlots;
        this.viewSelectedSerial = selectedSerial;
        this.viewSearchScope = searchScope;
        this.viewCollapseVirtualPatterns = collapseVirtualPatterns;
    }

    /** 屏幕开屏时读它恢复样板内容搜索范围。 */
    DiskEncodingLogic.SearchScope viewSearchScope() {
        return this.viewSearchScope;
    }

    /** 屏幕开屏时读它初始化「隐藏空槽位」开关，保证重开回到上次的值。 */
    boolean viewHideEmptySlots() {
        return this.viewHideEmptySlots;
    }

    /** 屏幕开屏时读它初始化「折叠虚拟样板」开关，保证重开回到上次的值。 */
    boolean viewCollapseVirtualPatterns() {
        return this.viewCollapseVirtualPatterns;
    }

    /** 屏幕开屏时读它恢复选中的那张盘（0 = 未选中）。 */
    long viewSelectedSerial() {
        return this.viewSelectedSerial;
    }

    /** 服务端最近一次筛清单用的显示模式；屏幕拿它回显按钮图标。 */
    ShowPatternProviders shownProviders() {
        return shownProviders;
    }

    List<DiskHostListPayload.HostGroup> getHostList() {
        return hostList;
    }

    void receiveDiskContents(List<DiskContentPayload.Entry> entries) {
        for (var entry : entries) {
            diskContents.put(entry.serial(), List.copyOf(entry.patterns()));
        }
        // 清单里已经没有的盘丢掉缓存，否则一张被换走的盘会一直留着旧内容。
        var live = new LongOpenHashSet();
        for (var group : hostList) {
            for (var disk : group.disks()) {
                live.add(disk.serial());
            }
        }
        diskContents.keySet().removeIf(serial -> !live.contains(serial));
    }

    /** @return the cached patterns of {@code serial}, or {@code null} when the server has not sent them yet. */
    @Nullable
    List<ItemStack> getDiskContents(long serial) {
        return diskContents.get(serial);
    }

    /**
     * 客户端：把显示状态编成五元组回传。格式与 {@link #decodeViewState} 配对，不能改。
     *
     * <p>第 5 段「折叠虚拟样板」是后加的，只追加在末尾：服务端解旧口径时按缺段处理。第 4 段显示档现在排在
     * 搜索范围之后（原「附加排序」段已随按钮移除，开关改由客户端配置控制，不再过网）。</p>
     */
    static String encodeViewState(boolean hideEmptySlots, long selectedSerial,
            DiskEncodingLogic.SearchScope searchScope,
            ShowPatternProviders shownProviders, boolean collapseVirtualPatterns) {
        return hideEmptySlots + ";" + selectedSerial + ";" + searchScope.name()
                + ";" + shownProviders.name() + ";" + collapseVirtualPatterns;
    }

    /**
     * 服务端侧：解析 {@link PatternDiskManagementTermMenu#sendViewStateToServer} 发来的五元组；
     * 旧口径（含已移除的附加排序段的四/五/六元组）照样收，只忽略那一段。
     *
     * @param current         服务端当前显示档：缺段或该段是坏值时沿用它，不退回写死的默认档
     * @param currentCollapse 服务端当前「折叠虚拟样板」值：缺段或该段是坏值时沿用它
     */
    static @Nullable ViewState decodeViewState(String encoded, ShowPatternProviders current,
            boolean currentCollapse) {
        var parts = encoded.split(";", -1);
        if (parts.length < 3) {
            return null;
        }
        var scope = DiskEncodingLogic.SearchScope.BOTH;
        try {
            scope = DiskEncodingLogic.SearchScope.valueOf(parts[2]);
        } catch (IllegalArgumentException ignored) {
            // 档位名读不回来就用默认，不让一个坏值把状态卡死。
        }
        long serial = 0L;
        try {
            serial = Long.parseLong(parts[1]);
        } catch (NumberFormatException ignored) {
            // 同上。
        }
        // 旧口径的第四段是已移除的布尔型「附加排序」；新口径第四段直接是显示档枚举。
        boolean legacyBoolean = parts.length > 3
                && (parts[3].equalsIgnoreCase("true") || parts[3].equalsIgnoreCase("false"));
        int shownIndex = legacyBoolean ? 4 : 3;
        int collapseIndex = legacyBoolean ? 5 : 4;
        // 缺段或坏值一律沿用当前档/现值，不让一次旧客户端动作把玩家已选的重置掉。
        var shownProviders = current;
        if (parts.length > shownIndex) {
            try {
                shownProviders = ShowPatternProviders.valueOf(parts[shownIndex]);
            } catch (IllegalArgumentException ignored) {
                // 读不回来就继续沿用当前档。
            }
        }
        var collapseVirtualPatterns = currentCollapse;
        if (parts.length > collapseIndex
                && (parts[collapseIndex].equalsIgnoreCase("true") || parts[collapseIndex].equalsIgnoreCase("false"))) {
            collapseVirtualPatterns = Boolean.parseBoolean(parts[collapseIndex]);
        }
        return new ViewState(Boolean.parseBoolean(parts[0]), serial, scope,
                shownProviders, collapseVirtualPatterns);
    }
}
