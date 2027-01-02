package io.github.lounode.ae2pattern.integration.ae2lt.matrix;

import java.util.ArrayList;
import java.util.List;
import java.util.Objects;

import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;

import appeng.api.crafting.IPatternDetails;
import appeng.api.crafting.PatternDetailsHelper;
import appeng.api.inventories.InternalInventory;
import appeng.api.networking.IGrid;
import appeng.api.networking.IGridNode;
import appeng.api.networking.security.IActionHost;
import appeng.api.stacks.AEItemKey;
import appeng.blockentity.crafting.IMolecularAssemblerSupportedPattern;
import appeng.util.inv.filter.IAEItemFilter;

import com.moakiee.ae2lt.blockentity.MatrixControllerBlockEntity;
import com.moakiee.ae2lt.blockentity.MatrixPatternStorageBlockEntity;
import com.moakiee.ae2lt.blockentity.MatrixPortBlockEntity;
import com.moakiee.thunderbolt.core.crafting.support.CraftingPatternDelegates;

import io.github.lounode.ae2pattern.api.IPatternDisk;
import io.github.lounode.ae2pattern.api.IPatternDiskHost;
import io.github.lounode.ae2pattern.api.PatternDiskApi;
import io.github.lounode.ae2pattern.common.logic.DiskHostSupport;
import io.github.lounode.ae2pattern.common.logic.PatternsFromDisks;

/**
 * 天枢物质扭曲矩阵样板磁盘仓的方块实体。
 *
 * <p>继承上游 {@link MatrixPatternStorageBlockEntity} 以留在矩阵的样板仓列表里，但把普通样板容量压成 0，
 * 只通过 9 个样板磁盘槽提供样板：结构扫描、端口绑定与矩阵合成都按普通样板仓原样接管，
 * 终端与端口看不到任何普通样板格，磁盘只由样板磁盘管理终端读写。</p>
 */
public class MatterWarpingMatrixPatternDiskStorageBlockEntity extends MatrixPatternStorageBlockEntity
        implements IPatternDiskHost, PatternsFromDisks {

    /** 每个样板磁盘仓提供的样板磁盘槽数。 */
    public static final int DISK_SLOTS = 9;

    private final DiskHostSupport disks;
    private final List<IPatternDetails> diskPatterns = new ArrayList<>();
    private boolean diskPatternsDirty = true;
    private MatrixPortBlockEntity boundPort;

    public MatterWarpingMatrixPatternDiskStorageBlockEntity(BlockPos pos, BlockState state) {
        super(pos, state);
        this.disks = new DiskHostSupport(
                this::resolveGrid,
                new IActionHost() {
                    @Override
                    public IGridNode getActionableNode() {
                        var port = boundPort;
                        if (port == null) {
                            return null;
                        }
                        var node = port.getMainNode();
                        return node == null ? null : node.getNode();
                    }
                },
                this::getLevel,
                this::setChanged,
                () -> level != null && level.isClientSide,
                () -> this,
                DISK_SLOTS);
        this.disks.getDiskInventory().setFilter(new IAEItemFilter() {
            @Override
            public boolean allowInsert(InternalInventory inv, int slot, ItemStack stack) {
                return stack.getItem() instanceof IPatternDisk;
            }
        });
    }

    private IGrid resolveGrid() {
        var port = boundPort;
        if (port != null) {
            var node = port.getMainNode();
            if (node != null && node.getGrid() != null) {
                return node.getGrid();
            }
        }
        return getGrid();
    }

    // ---- IPatternDiskHost ----------------------------------------------------

    @Override
    public InternalInventory getDiskInventory() {
        return disks.getDiskInventory();
    }

    // ---- 与普通样板仓的隔离 ---------------------------------------------------

    /** 不再接收普通样板：容量归零后所有普通样板槽都不可见也不可写。 */
    @Override
    public int capacity() {
        return 0;
    }

    @Override
    public void loadContents(List<ItemStack> contents) {
        // 磁盘仓不保存普通样板内容。
    }

    @Override
    public boolean isVisibleInTerminal() {
        return false;
    }

    // ---- 矩阵样板迁移目标 -----------------------------------------------------

    /**
     * 让漏斗/矩阵迁移把配方直接写入样板磁盘：已锁定同类型的盘优先，其次未定型盘。
     * 普通槽容量固定为 0，因此接收与否完全由磁盘库存决定。
     */
    @Override
    public ItemStack insertMigrationPattern(int slot, ItemStack stack, IPatternDetails prepared, boolean simulate) {
        if (level == null || level.isClientSide || stack == null || stack.isEmpty() || stack.getCount() != 1
                || prepared == null || !(prepared instanceof IMolecularAssemblerSupportedPattern)
                || !PatternDetailsHelper.isEncodedPattern(stack)
                || !Objects.equals(prepared.getDefinition(), AEItemKey.of(stack))) {
            return stack;
        }
        try {
            return disks.insertMigrationPattern(stack, simulate);
        } catch (RuntimeException e) {
            // 迁移器在异常时会回头核对普通槽内容；磁盘仓没有普通槽，直接按未写入处理避免抛进批量迁移。
            return stack;
        }
    }

    /** 是否已有锁定为这份样板类型的磁盘能收下它（供矩阵迁移按类型优先选目标）。 */
    public boolean hasMatchingTypeDiskFor(ItemStack pattern) {
        return disks.canAcceptMatchingType(pattern);
    }

    /** 是否有任意样板磁盘能收下它（同类型锁定盘或未定型盘）。 */
    public boolean canAcceptPatternForMigration(ItemStack pattern) {
        return disks.canAcceptPattern(pattern);
    }

    // ---- PatternsFromDisks / DiskHostSupport --------------------------------

    @Override
    public boolean refreshPatternsFromDisks(boolean force) {
        diskPatternsDirty = true;
        if (!rebuildDiskPatterns()) {
            return false;
        }
        notifyMatrixPatternsChanged();
        return true;
    }

    /** 本仓没有普通样板镜像栏，磁盘内容就是唯一真身，无镜像可清。 */
    @Override
    public void clearMirror() {}

    private boolean rebuildDiskPatterns() {
        if (level == null) {
            diskPatternsDirty = true;
            return false;
        }
        diskPatterns.clear();
        var inventory = this.disks.getDiskInventory();
        for (int slot = 0; slot < inventory.size(); slot++) {
            var contents = PatternDiskApi.contents(inventory.getStackInSlot(slot));
            if (contents == null) {
                continue;
            }
            for (var encoded : contents.patterns()) {
                var details = PatternDetailsHelper.decodePattern(encoded, this.level);
                if (details instanceof IMolecularAssemblerSupportedPattern) {
                    diskPatterns.add(details);
                }
            }
        }
        diskPatternsDirty = false;
        return true;
    }

    @Override
    public List<IPatternDetails> getAvailablePatterns() {
        ensureDiskPatterns();
        return diskPatterns;
    }

    @Override
    public List<IPatternDetails> getPatternsByDefinition(AEItemKey definition) {
        ensureDiskPatterns();
        if (definition == null) {
            return List.of();
        }
        List<IPatternDetails> matches = new ArrayList<>();
        for (var pattern : diskPatterns) {
            if (definition.equals(pattern.getDefinition())) {
                matches.add(pattern);
            }
        }
        return matches;
    }

    @Override
    public IPatternDetails patternByDefinition(AEItemKey definition) {
        var matches = getPatternsByDefinition(definition);
        return matches.isEmpty() ? null : matches.get(0);
    }

    @Override
    public boolean hasPattern(IPatternDetails pattern) {
        ensureDiskPatterns();
        if (pattern == null) {
            return false;
        }
        for (var stored : diskPatterns) {
            if (stored == pattern || stored.equals(pattern)) {
                return true;
            }
        }
        var delegated = CraftingPatternDelegates.forProviderLookup(pattern);
        for (var stored : diskPatterns) {
            if (stored == delegated || stored.equals(delegated)) {
                return true;
            }
        }
        return false;
    }

    private void ensureDiskPatterns() {
        if (diskPatternsDirty && level != null) {
            rebuildDiskPatterns();
        }
    }

    /** 磁盘变化后走与上游样板仓相同的通知链：先让矩阵端口记脏，再请求刷新合成缓存。 */
    private void notifyMatrixPatternsChanged() {
        if (level == null || level.isClientSide) {
            return;
        }
        var controllerPos = getControllerPos();
        if (controllerPos != null && level.getBlockEntity(controllerPos) instanceof MatrixControllerBlockEntity controller) {
            var portPos = controller.getPortPos();
            if (portPos != null && level.getBlockEntity(portPos) instanceof MatrixPortBlockEntity port) {
                port.patternsChanged(this);
            }
        }
        requestCraftingUpdate();
    }

    // ---- 矩阵绑定 -------------------------------------------------------------

    @Override
    public void bindToController(BlockPos controllerPos, MatrixPortBlockEntity port) {
        this.boundPort = port;
        super.bindToController(controllerPos, port);
    }

    // ---- 生命周期与持久化 ----------------------------------------------------

    @Override
    protected void saveAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.saveAdditional(tag, registries);
        disks.save(tag, registries);
    }

    @Override
    protected void loadAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.loadAdditional(tag, registries);
        diskPatternsDirty = true;
        disks.load(tag, registries);
    }

    @Override
    public BlockEntityType<?> getType() {
        return Ae2ltMatrixPatternDiskStorageRegistrations.BE.get();
    }

    @Override
    public void setRemoved() {
        super.setRemoved();
        this.boundPort = null;
    }

    public void serverTick() {
        if (level != null && !level.isClientSide && level.getGameTime() % 20 == 0) {
            disks.settleDebt();
        }
    }

    /** 方块被拆除/替换时，把 9 个磁盘槽里的样板磁盘掉出来（替代普通样板仓的 contents 掉落）。 */
    public void dropDisks(Level level, BlockPos pos) {
        var inventory = disks.getDiskInventory();
        for (int slot = 0; slot < inventory.size(); slot++) {
            var stack = inventory.getStackInSlot(slot);
            if (!stack.isEmpty()) {
                net.minecraft.world.level.block.Block.popResource(level, pos, stack);
                inventory.setItemDirect(slot, ItemStack.EMPTY);
            }
        }
    }
}
