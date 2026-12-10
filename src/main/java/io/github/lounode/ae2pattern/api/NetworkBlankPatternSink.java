package io.github.lounode.ae2pattern.api;

import java.util.function.Supplier;

import appeng.api.config.Actionable;
import appeng.api.networking.IGrid;
import appeng.api.networking.security.IActionHost;
import appeng.api.networking.security.IActionSource;
import appeng.api.stacks.AEItemKey;
import appeng.core.definitions.AEItems;

/**
 * {@link BlankPatternSink} backed by the ME network a host is attached to: draws, checks and returns blank
 * patterns through that grid's storage, with the host as the action source.
 *
 * <p>This is the sink a host passes to {@link VirtualPatternAccess} and to {@link PatternDiskApi#insert}, so
 * the accounting those paths do lands on the network the machine actually sits on. It reads the grid through
 * a supplier because a host is routinely off-grid (unloaded chunk, no channel) and must answer "cannot" then
 * rather than hold a stale grid.</p>
 *
 * <p>Server side only: a grid is a server concept, so a client-side call has nothing to draw from and every
 * method answers {@code false}.</p>
 */
public final class NetworkBlankPatternSink implements BlankPatternSink {

    private final Supplier<IGrid> gridSupplier;
    private final IActionSource actionSource;

    /**
     * @param gridSupplier resolves the attached grid lazily; may return {@code null} while off-grid
     * @param machine      the host, used as the action source for every storage call
     */
    public NetworkBlankPatternSink(Supplier<IGrid> gridSupplier, IActionHost machine) {
        this.gridSupplier = gridSupplier;
        this.actionSource = IActionSource.ofMachine(machine);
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
