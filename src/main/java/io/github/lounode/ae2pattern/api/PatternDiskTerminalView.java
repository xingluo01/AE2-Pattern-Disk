package io.github.lounode.ae2pattern.api;

import java.util.function.Supplier;

import net.minecraft.world.level.Level;

import appeng.api.config.Actionable;
import appeng.api.inventories.InternalInventory;
import appeng.api.networking.IGrid;
import appeng.api.networking.security.IActionHost;
import appeng.api.networking.security.IActionSource;
import appeng.api.stacks.AEItemKey;
import appeng.core.definitions.AEItems;

/**
 * <p><b>Legacy：本模组已不再把这份视图交给 AE2。</b>保留它只为二进制兼容与"自己造一台宿主"的外部适配；本模组的
 * 编码/管理终端走 {@link VirtualPatternAccess}。它不认欠账与只读镜像这两条新规则，别拿它当取走样板的通路。</p>
 *
 * Terminal-facing view of the disks held by an ME pattern disk provider, shared by both of its forms
 * (the in-world block and the cable-attached panel part).
 *
 * <p>The provider logic keeps an internal pattern inventory that is only a <em>derived copy</em> of the
 * patterns stored on the disks. Exposing that copy to AE2's pattern access terminal would let a player
 * take an encoded pattern without touching the disk it came from - the take would be undone by the next
 * rebuild, and the disk would still hold the pattern. Both hosts therefore expose
 * {@link PatternDiskRemoveInventory} instead, which expands reads from the disks, charges a blank
 * pattern from the network for every take and physically removes the recipe from its disk. Neither write it
 * lets through - ExtendedAE Plus's row-scan upload ({@link PatternDiskRemoveInventory#insertItem}) and the
 * direct {@link IPatternDiskUploadTarget#upload} - lands on this copy; both go to a disk.</p>
 *
 * <p>The disk inventory is small, but the view is rebuilt from scratch by the constructor and by
 * {@link #invalidate()}, and its row layout must stay stable while a terminal is open - so the view is
 * cached between rebuilds and only replaced when the disks actually change.</p>
 *
 * <p><b>行数冻结是有意的，不要改成动态同步。</b>已经打开的样板访问终端拿着开屏时那一份实例，行数也跟着冻住；
 * 中途中把行数拉高会超出终端客户端的固定槽数而崩服务端（AE2 的限制）。所以磁盘一变只作废缓存，下一次打开重扫
 * 成紧凑的新行，已开的那份不动。</p>
 */
public final class PatternDiskTerminalView implements BlankPatternSink {

    private final InternalInventory diskInventory;
    private final Supplier<IGrid> gridSupplier;
    private final IActionSource actionSource;
    private final Runnable onChanged;
    private final Supplier<Level> levelSupplier;

    private PatternDiskRemoveInventory view;

    /**
     * @param diskInventory the slots holding pattern disks; only the slots that hold one are used, and
     *                      the view writes back through {@code setItemDirect} when a pattern is taken,
     *                      uploaded or rolled back, so the inventory must actually persist writes
     * @param gridSupplier  resolves the attached grid lazily; may return {@code null} while off-grid
     * @param machine       the host, used as the action source for blank-pattern accounting
     * @param onChanged     invoked after a real mutation so the host can persist and rebuild
     * @param levelSupplier resolves the level lazily, for decoding a pattern before it is written to a disk
     */
    public PatternDiskTerminalView(InternalInventory diskInventory, Supplier<IGrid> gridSupplier,
            IActionHost machine, Runnable onChanged, Supplier<Level> levelSupplier) {
        this.diskInventory = diskInventory;
        this.gridSupplier = gridSupplier;
        this.actionSource = IActionSource.ofMachine(machine);
        this.onChanged = onChanged;
        this.levelSupplier = levelSupplier;
    }

    /** @return the current terminal view, rebuilding it if the disks changed since the last call. */
    public InternalInventory view() {
        if (view == null) {
            view = new PatternDiskRemoveInventory(diskInventory, this, onChanged, levelSupplier);
        }
        return view;
    }

    /** Drops the cached view so the next terminal session re-scans the disks into a fresh layout. */
    public void invalidate() {
        view = null;
    }

    @Override
    public boolean drawBlankPatterns(int count) {
        // All-or-nothing: check first, then take in a single modulating extract.
        if (!hasBlankPatterns(count)) {
            return false;
        }
        var grid = gridSupplier.get();
        if (grid == null) {
            return false;
        }
        var storage = grid.getStorageService().getInventory();
        var blank = AEItemKey.of(AEItems.BLANK_PATTERN);
        return storage.extract(blank, count, Actionable.MODULATE, actionSource) == count;
    }

    @Override
    public boolean hasBlankPatterns(int count) {
        var grid = gridSupplier.get();
        if (grid == null || count <= 0) {
            return false;
        }
        var storage = grid.getStorageService().getInventory();
        var blank = AEItemKey.of(AEItems.BLANK_PATTERN);
        return storage.extract(blank, count, Actionable.SIMULATE, actionSource) == count;
    }

    @Override
    public boolean returnBlankPatterns(int count) {
        var grid = gridSupplier.get();
        if (grid == null || count <= 0) {
            return false;
        }
        var storage = grid.getStorageService().getInventory();
        var blank = AEItemKey.of(AEItems.BLANK_PATTERN);
        return storage.insert(blank, count, Actionable.MODULATE, actionSource) == count;
    }

    @Override
    public boolean hasRoomForBlankPatterns(int count) {
        var grid = gridSupplier.get();
        if (grid == null || count <= 0) {
            return false;
        }
        var storage = grid.getStorageService().getInventory();
        var blank = AEItemKey.of(AEItems.BLANK_PATTERN);
        // 与真正退还同一套参数，只是不动库存：写入路径靠这一问决定“写不写”，问错了才会吞掉那张空白样板。
        return storage.insert(blank, count, Actionable.SIMULATE, actionSource) == count;
    }
}
