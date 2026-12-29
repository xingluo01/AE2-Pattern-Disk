package io.github.lounode.ae2pattern.integration.ae2lt.overloaded;

import java.util.ArrayList;
import java.util.List;
import java.util.function.Supplier;

import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.item.ItemStack;

import appeng.api.inventories.InternalInventory;
import appeng.api.networking.IManagedGridNode;
import appeng.api.upgrades.IUpgradeInventory;
import appeng.api.upgrades.IUpgradeableObject;
import appeng.util.inv.AppEngInternalInventory;

import com.moakiee.ae2lt.logic.provider.OverloadedPatternProviderLogic;

import io.github.lounode.ae2pattern.common.item.PatternDiskItem;
import io.github.lounode.ae2pattern.common.logic.PatternsFromDisks;
import io.github.lounode.ae2pattern.common.logic.ProviderUpgrades;
import io.github.lounode.ae2pattern.common.logic.ReadOnlyPatternInventory;
import io.github.lounode.ae2pattern.common.pattern.DiskSlotVersions;
import io.github.lounode.ae2pattern.integration.ae2utility.Ae2UtilityRedstoneCard;
import io.github.lounode.ae2pattern.integration.appflux.AppFluxInductionCard;

/**
 * 过载样板磁盘供应器的逻辑：在闪电科技过载逻辑之上，把磁盘内容镜像进它自己的样板栏。
 *
 * <p>与 {@code PatternDiskProviderLogic} 同一套做法，只是目标从 AE2 的供应器逻辑换成了闪电科技的。
 * 上游的 {@code updatePatterns()} 读的是样板栏，所以这里写栏、再让它自己重建；本类不碰任何私有字段。</p>
 */
public class OverloadedPatternDiskProviderLogic extends OverloadedPatternProviderLogic
        implements PatternsFromDisks, IUpgradeableObject {

    private final Supplier<AppEngInternalInventory> diskInventorySupplier;
    /** 公共升级库存：感应卡 + 真空卡 + 红石发信卡，各一枚。 */
    private final ProviderUpgrades providerUpgrades;

    private List<Object> lastDiskVersions;

    /** 真正的样板栏原件：重建时写这里，getPatternInv() 对外只交只读视图。 */
    private final InternalInventory patternInventory;
    private final InternalInventory readOnlyPatternInv;

    /** 重建样板栏期间为真：逐槽写入不再触发父类的全量 updatePatterns。 */
    private boolean rebuildingMirror;

    public OverloadedPatternDiskProviderLogic(
            IManagedGridNode mainNode,
            OverloadedPatternDiskProviderBlockEntity host,
            int capacity,
            Supplier<AppEngInternalInventory> diskInventorySupplier) {
        super(mainNode, host, capacity);
        this.diskInventorySupplier = diskInventorySupplier;
        this.patternInventory = super.getPatternInv();
        this.readOnlyPatternInv = new ReadOnlyPatternInventory(this.patternInventory);
        int upgradeSlots = AppFluxInductionCard.availableCardCount()
                + OverloadedVacuumCompat.availableCardCount()
                + Ae2UtilityRedstoneCard.availableCardCount();
        this.providerUpgrades = ProviderUpgrades.create(this, host, upgradeSlots, host::saveChanges);
        PatternsFromDisks.verifyMirrorIsReadOnly(getPatternInv(), patternInventory);
    }

    @Override
    public IUpgradeInventory getUpgrades() {
        return providerUpgrades.inventory();
    }

    @Override
    public void writeToNBT(CompoundTag tag, HolderLookup.Provider registries) {
        super.writeToNBT(tag, registries);
        providerUpgrades.writeToNBT(tag, registries);
    }

    @Override
    public void readFromNBT(CompoundTag tag, HolderLookup.Provider registries) {
        super.readFromNBT(tag, registries);
        providerUpgrades.readFromNBT(tag, registries);
    }

    @Override
    public void addDrops(List<ItemStack> drops) {
        super.addDrops(drops);
        providerUpgrades.addDrops(drops);
    }

    @Override
    public void clearContent() {
        super.clearContent();
        providerUpgrades.clear();
    }

    @Override
    public boolean refreshPatternsFromDisks(boolean force) {
        var diskInventory = diskInventorySupplier.get();
        if (diskInventory == null) {
            return false;
        }

        var versions = DiskSlotVersions.ofInventory(diskInventory);
        if (!force && DiskSlotVersions.sameAs(lastDiskVersions, versions)) {
            return false;
        }

        List<ItemStack> patterns = new ArrayList<>();
        for (int i = 0; i < diskInventory.size(); i++) {
            var diskStack = diskInventory.getStackInSlot(i);
            if (diskStack.isEmpty() || !(diskStack.getItem() instanceof PatternDiskItem disk)) {
                continue;
            }
            patterns.addAll(disk.contents(diskStack).patterns());
        }

        InternalInventory patternInv = patternInventory;
        rebuildingMirror = true;
        try {
            patternInv.clear();
            int limit = Math.min(patterns.size(), patternInv.size());
            for (int i = 0; i < limit; i++) {
                patternInv.setItemDirect(i, patterns.get(i).copy());
            }
        } finally {
            rebuildingMirror = false;
        }

        updatePatterns();
        saveChanges();
        lastDiskVersions = versions;
        return true;
    }

    @Override
    public void clearMirror() {
        InternalInventory patternInv = patternInventory;
        rebuildingMirror = true;
        try {
            for (int i = 0; i < patternInv.size(); i++) {
                patternInv.setItemDirect(i, ItemStack.EMPTY);
            }
        } finally {
            rebuildingMirror = false;
        }
        saveChanges();
    }

    /**
     * 重建期间逐槽写入不触发父类的 updatePatterns：那会按槽数全量重建一次，九千槽的样板栏会变成
     * 上千万次解码。重建结束后由 refreshPatternsFromDisks 调一次。
     */
    @Override
    public void onChangeInventory(AppEngInternalInventory inv, int slot) {
        if (rebuildingMirror) {
            saveChanges();
            return;
        }
        super.onChangeInventory(inv, slot);
    }
    @Override
    public InternalInventory getPatternInv() {
        return readOnlyPatternInv != null ? readOnlyPatternInv : super.getPatternInv();
    }
}
