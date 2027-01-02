package io.github.lounode.ae2pattern.integration.extendedae;

import java.util.ArrayList;
import java.util.List;

import com.glodblock.github.extendedae.common.me.matrix.ClusterAssemblerMatrix;
import com.glodblock.github.extendedae.common.tileentities.matrix.TileAssemblerMatrixPattern;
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
import appeng.api.networking.IGridNode;
import appeng.api.networking.IManagedGridNode;
import appeng.api.networking.crafting.ICraftingProvider;
import appeng.api.stacks.KeyCounter;
import appeng.blockentity.ServerTickingBlockEntity;
import appeng.blockentity.crafting.IMolecularAssemblerSupportedPattern;
import appeng.util.inv.AppEngInternalInventory;
import appeng.util.inv.filter.IAEItemFilter;

import io.github.lounode.ae2pattern.api.IPatternDisk;
import io.github.lounode.ae2pattern.api.IPatternDiskHost;
import io.github.lounode.ae2pattern.api.PatternDiskApi;
import io.github.lounode.ae2pattern.common.logic.DiskHostSupport;
import io.github.lounode.ae2pattern.common.logic.PatternsFromDisks;

/**
 * 装配矩阵样板磁盘核心的方块实体。
 *
 * <p>继承 EAE 普通样板核心 {@link TileAssemblerMatrixPattern}，因此装配矩阵成型校验的
 * {@code instanceof TileAssemblerMatrixPattern} 判定会把它当作普通样板核心接受，可直接替代普通样板核心参与成型。
 * 它不进入 {@link ClusterAssemblerMatrix#getPatterns()}，因此矩阵总界面不会为它画出 36 格可写样板的普通样板槽；
 * 普通样板库存空置，只通过 9 个样板磁盘槽提供样板，只能由样板磁盘管理终端读写。</p>
 *
 * <p>磁盘上的成品配方按 EAE 普通样板核心同样的口径暴露给装配矩阵：只取可由分子装配台执行的样板，
 * 推配方时直接交给所在集群的合成线程。</p>
 */
public class AssemblerMatrixPatternDiskCoreBlockEntity extends TileAssemblerMatrixPattern
        implements IPatternDiskHost, PatternsFromDisks, ServerTickingBlockEntity {

    /** 每个样板磁盘核心提供的样板磁盘槽数。 */
    public static final int DISK_SLOTS = 9;

    private final List<IPatternDetails> patterns = new ArrayList<>();
    private final AppEngInternalInventory emptyPatternInventory;
    private final DiskHostSupport disks;

    public AssemblerMatrixPatternDiskCoreBlockEntity(BlockPos pos, BlockState state) {
        super(pos, state);
        this.emptyPatternInventory = new AppEngInternalInventory(this, 0, 1);
        this.disks = new DiskHostSupport(new DiskHostSupport.Host() {
            @Override
            public IManagedGridNode getMainNode() {
                return AssemblerMatrixPatternDiskCoreBlockEntity.this.getMainNode();
            }

            @Override
            public Level getLevel() {
                return AssemblerMatrixPatternDiskCoreBlockEntity.this.getLevel();
            }

            @Override
            public void saveChanges() {
                AssemblerMatrixPatternDiskCoreBlockEntity.this.saveChanges();
            }

            @Override
            public boolean isClientSide() {
                return AssemblerMatrixPatternDiskCoreBlockEntity.this.isClientSide();
            }

            @Override
            public IGridNode getActionableNode() {
                return AssemblerMatrixPatternDiskCoreBlockEntity.this.getMainNode().getNode();
            }
        }, () -> this, DISK_SLOTS);
        // 槽里只认样板磁盘；槽位不挂任何对外物品能力，因此外部漏斗/管道/矩阵样板栏都碰不到这 9 格，
        // 只有管理终端通过 IPatternDiskHost#getDiskInventory() 直接写入。
        this.disks.getDiskInventory().setFilter(new IAEItemFilter() {
            @Override
            public boolean allowInsert(InternalInventory inv, int slot, ItemStack stack) {
                return stack.getItem() instanceof IPatternDisk;
            }
        });
        // ICraftingProvider 服务已由父类 TileAssemblerMatrixPattern 的构造器登记，这里不再重复登记。
    }

    @Override
    public BlockEntityType<?> getType() {
        return AssemblerMatrixPatternDiskCoreRegistrations.BE.get();
    }

    // ---- 隐藏普通样板核心的 36 格样板栏 --------------------------------------

    @Override
    public boolean isVisibleInTerminal() {
        return false;
    }

    @Override
    public AppEngInternalInventory getPatternInventory() {
        return emptyPatternInventory;
    }

    @Override
    public AppEngInternalInventory getExposedInventory() {
        return emptyPatternInventory;
    }

    @Override
    public InternalInventory getTerminalPatternInventory() {
        return emptyPatternInventory;
    }

    // ---- IPatternDiskHost ----------------------------------------------------

    @Override
    public InternalInventory getDiskInventory() {
        return disks.getDiskInventory();
    }

    // ---- PatternsFromDisks / DiskHostSupport --------------------------------

    @Override
    public boolean refreshPatternsFromDisks(boolean force) {
        return refreshPatterns();
    }

    /** 本核心没有样板镜像栏，磁盘内容就是唯一真身，无镜像可清。 */
    @Override
    public void clearMirror() {}

    private boolean refreshPatterns() {
        if (level == null) {
            return false;
        }
        this.patterns.clear();
        var inventory = this.disks.getDiskInventory();
        for (int slot = 0; slot < inventory.size(); slot++) {
            var contents = PatternDiskApi.contents(inventory.getStackInSlot(slot));
            if (contents == null) {
                continue;
            }
            for (var encoded : contents.patterns()) {
                var details = PatternDetailsHelper.decodePattern(encoded, this.level);
                if (details instanceof IMolecularAssemblerSupportedPattern) {
                    this.patterns.add(details);
                }
            }
        }
        ICraftingProvider.requestUpdate(this.getMainNode());
        return true;
    }

    // ---- ICraftingProvider ---------------------------------------------------

    @Override
    public List<IPatternDetails> getAvailablePatterns() {
        return this.patterns;
    }

    @Override
    public boolean pushPattern(IPatternDetails patternDetails, KeyCounter[] inputHolder) {
        if (!isFormed() || !this.getMainNode().isActive() || !this.patterns.contains(patternDetails)) {
            return false;
        }
        return this.cluster.pushCraftingJob(patternDetails, inputHolder);
    }

    @Override
    public boolean isBusy() {
        return this.cluster == null || this.cluster.isBusy();
    }

    // ---- TileAssemblerMatrixFunction ----------------------------------------

    /**
     * 不把自己加进集群的样板核心列表：那份列表只接受普通样板核心并驱动矩阵 GUI 的样板槽界面，
     * 本核心的磁盘槽只归管理终端管理。样板仍通过自身的 {@link ICraftingProvider} 服务供矩阵调度。
     */
    @Override
    public void add(ClusterAssemblerMatrix cluster) {
        refreshPatterns();
    }

    // ---- 生命周期与持久化 ----------------------------------------------------

    @Override
    public void onReady() {
        super.onReady();
        refreshPatterns();
    }

    @Override
    public void saveAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.saveAdditional(tag, registries);
        disks.save(tag, registries);
    }

    @Override
    public void loadTag(CompoundTag tag, HolderLookup.Provider registries) {
        super.loadTag(tag, registries);
        disks.load(tag, registries);
    }

    @Override
    public void addAdditionalDrops(Level level, BlockPos pos, List<ItemStack> drops) {
        disks.collectDiskDrops(drops);
        super.addAdditionalDrops(level, pos, drops);
    }

    @Override
    public void clearContent() {
        super.clearContent();
        disks.clearDisks();
    }

    @Override
    public void serverTick() {
        if (level != null && !level.isClientSide() && level.getGameTime() % 20 == 0) {
            disks.settleDebt();
        }
    }
}
