package io.github.lounode.ae2pattern.integration.neoecoae;

import java.util.List;

import cn.dancingsnow.neoecoae.blocks.entity.crafting.ECOCraftingPatternBusBlockEntity;

import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;

import appeng.api.implementations.blockentities.PatternContainerGroup;
import appeng.api.inventories.InternalInventory;
import appeng.api.networking.IGridNode;
import appeng.api.networking.IManagedGridNode;
import appeng.api.stacks.AEItemKey;
import appeng.blockentity.ServerTickingBlockEntity;
import appeng.util.inv.filter.IAEItemFilter;

import io.github.lounode.ae2pattern.api.IPatternDisk;
import io.github.lounode.ae2pattern.api.IPatternDiskHost;
import io.github.lounode.ae2pattern.common.logic.DiskHostSupport;
import io.github.lounode.ae2pattern.common.logic.PatternsFromDisks;

/**
 * ECO - FD 智能样板磁盘总线的方块实体。
 *
 * <p>继承 ECO 样板总线方块实体，保留多方块成型、合成派发与样板访问终端逻辑；
 * 把原来的普通样板栏整个收起（槽位数 0），改由 {@link DiskHostSupport} 提供 9 个只收样板磁盘的槽位。
 * 总线父类自己就会把 {@link #getPatternSlotInventory()} 里的样板磁盘当作辅助样板源，
 * 所以盘上的配方仍按 ECO 的派发链路工作，样板磁盘管理终端也通过
 * {@code PatternDiskIntegration} 的活跃总线查找自动发现这 9 个槽位。</p>
 */
public class EcoPatternDiskBusBlockEntity extends ECOCraftingPatternBusBlockEntity
        implements IPatternDiskHost, PatternsFromDisks, TypeMatchedDiskPatternStorage, ServerTickingBlockEntity,
        EcoPatternDiskBusAccess {

    public static final int DISK_SLOTS = 9;

    private final DiskHostSupport disks;

    public EcoPatternDiskBusBlockEntity(BlockPos pos, BlockState state) {
        super(EcoPatternDiskBusRegistrations.BE.get(), pos, state);
        this.disks = new DiskHostSupport(new DiskHostSupport.Host() {
            @Override
            public IManagedGridNode getMainNode() {
                return EcoPatternDiskBusBlockEntity.this.getMainNode();
            }

            @Override
            public Level getLevel() {
                return EcoPatternDiskBusBlockEntity.this.getLevel();
            }

            @Override
            public void saveChanges() {
                EcoPatternDiskBusBlockEntity.this.saveChanges();
            }

            @Override
            public boolean isClientSide() {
                return EcoPatternDiskBusBlockEntity.this.isClientSide();
            }

            @Override
            public IGridNode getActionableNode() {
                return EcoPatternDiskBusBlockEntity.this.getMainNode().getNode();
            }
        }, () -> this, DISK_SLOTS);
        this.disks.getDiskInventory().setFilter(new IAEItemFilter() {
            @Override
            public boolean allowInsert(InternalInventory inv, int slot, ItemStack stack) {
                return stack.getItem() instanceof IPatternDisk;
            }
        });
    }

    // ---- 用 9 个样板磁盘槽取代父类的普通样板栏 ---------------------------------

    @Override
    public int getPatternSlotCount() {
        return 0;
    }

    @Override
    public InternalInventory getPatternSlotInventory() {
        return disks == null ? super.getPatternSlotInventory() : disks.getDiskInventory();
    }

    @Override
    public InternalInventory getDiskInventory() {
        return getPatternSlotInventory();
    }

    @Override
    public boolean hasMatchingTypeDiskFor(ItemStack pattern) {
        return disks.canAcceptMatchingType(pattern);
    }

    @Override
    public PatternContainerGroup getTerminalGroup() {
        var name = getBlockState().getBlock().getName();
        return new PatternContainerGroup(AEItemKey.of(EcoPatternDiskBusRegistrations.ITEM.get()), name, List.of());
    }

    // ---- 磁盘内容变化后通知父类刷新辅助样板源 ---------------------------------

    @Override
    public boolean refreshPatternsFromDisks(boolean force) {
        if (level == null) {
            return false;
        }
        if (!level.isClientSide) {
            // 父类把 getPatternSlotInventory() 交给 PatternDiskSupport.track，槽位变化需要走它自己的
            // onChangeInventory 通知辅助样板持有人；这里传整栏变化（-1）让它重建磁盘位图并刷新样板。
            super.onChangeInventory(disks.getDiskInventory(), -1);
        }
        return true;
    }

    /** 样板镜像由父类按需从磁盘解码，没有可供清除的独立镜像栏。 */
    @Override
    public void clearMirror() {}

    // ---- 生命周期与持久化 ----------------------------------------------------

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
        if (level != null && !level.isClientSide && level.getGameTime() % 20 == 0) {
            disks.settleDebt();
        }
    }
}
