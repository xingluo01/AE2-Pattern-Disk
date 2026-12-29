package io.github.lounode.ae2pattern.integration.ae2lt.overloaded;

import java.util.List;

import org.jetbrains.annotations.Nullable;

import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.component.DataComponentMap;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.component.ItemContainerContents;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;

import appeng.api.ids.AEComponents;
import appeng.api.inventories.InternalInventory;
import appeng.api.stacks.AEItemKey;
import appeng.helpers.patternprovider.PatternProviderLogic;
import appeng.menu.ISubMenu;
import appeng.menu.MenuOpener;
import appeng.menu.locator.MenuHostLocator;
import appeng.util.SettingsFrom;
import appeng.util.inv.AppEngInternalInventory;
import appeng.util.inv.InternalInventoryHost;

import com.moakiee.ae2lt.api.pattern.PatternProviderUiProfile;
import com.moakiee.ae2lt.blockentity.OverloadedPatternProviderBlockEntity;

import io.github.lounode.ae2pattern.common.block.entity.PatternDiskProviderHost;
import io.github.lounode.ae2pattern.common.logic.DiskHostSupport;
import io.github.lounode.ae2pattern.common.logic.PatternsFromDisks;

/**
 * 过载样板磁盘供应器的方块实体：继承闪电科技的过载供应器，样板来自 9 个磁盘槽。
 *
 * <p>磁盘栏、掉落、内存卡与终端视图的行为照 {@code AbstractDiskPatternProviderBlockEntity} 抄一份：
 * 那台设备的父类已经被 AE2 的供应器占住，这里换成闪电科技的供应器，组合方式不变。</p>
 */
public class OverloadedPatternDiskProviderBlockEntity extends OverloadedPatternProviderBlockEntity
        implements PatternProviderUiProfile, PatternDiskProviderHost, DiskHostSupport.Host, InternalInventoryHost {

    public static final int DISK_SLOT_COUNT = 9;
    /** 9 张 256K 档磁盘的上限；构造期父类要用它建样板栏，所以是常量。 */
    public static final int PATTERN_CAPACITY = DISK_SLOT_COUNT * 1024;

    private final DiskHostSupport disks;
    /** 上游 saveAdditional 会在 hasVacuum() 为真时序列化它自己的私有真空槽；我们已改用公共槽，写入期间要让这个判断返回 false。 */
    private boolean skippingLegacyVacuumCardSave;

    public OverloadedPatternDiskProviderBlockEntity(BlockPos pos, BlockState state) {
        super(OverloadedPatternDiskProviderRegistrations.BE.get(), pos, state);
        this.disks = new DiskHostSupport(this, this::currentLogic, DISK_SLOT_COUNT);
    }

    @Override
    protected PatternProviderLogic createLogic() {
        return new OverloadedPatternDiskProviderLogic(
                getMainNode(), this, getTotalPatternCapacity(), this::getDiskInventory);
    }

    @Override
    public int getTotalPatternCapacity() {
        return PATTERN_CAPACITY;
    }

    private @Nullable PatternsFromDisks currentLogic() {
        return getLogic() instanceof OverloadedPatternDiskProviderLogic logic ? logic : null;
    }

    // ---- 磁盘栏 -------------------------------------------------------------

    @Override
    public AppEngInternalInventory getDiskInventory() {
        return disks.getDiskInventory();
    }

    @Override
    public InternalInventory getTerminalPatternInventory() {
        return disks.getTerminalPatternInventory();
    }

    // ---- 生命周期 -----------------------------------------------------------

    /**
     * 上游过载供应器的 ticker 是父类的静态方法，子类没有可以 override 的位置，只能在注册时改绑这一个：
     * 先跑上游，再按秒把盘上的债从本机所在网络补扣掉。
     *
     * <p>漏了这一步，这台机器里的欠债盘就永远还不清：债挂在盘上、上限一直缩水，而容器又因为欠账拒绝取盘，
     * 最后只剩毁块一条路。</p>
     */
    public static void tick(Level level, BlockPos pos, BlockState state, OverloadedPatternDiskProviderBlockEntity be) {
        OverloadedPatternProviderBlockEntity.serverTick(level, pos, state, be);
        if (level.getGameTime() % 20 == 0) {
            be.disks.settleDebt();
        }
    }

    @Override
    public void onLoad() {
        super.onLoad();
        disks.refreshFromDisks();
        OverloadedVacuumCompat.migrateLegacyVacuumCard(this);
    }

    /**
     * 3.0.0+ 中上游只认自己的私有真空卡库存；本模组的真空卡装在公共升级槽里，这里改走兼容层判定
     * （公共槽里的卡，或旧存档迁移前留在原独立槽里的卡）。2.x 没有这个方法，不会被调用。
     */
    @Override
    public boolean hasVacuum() {
        if (skippingLegacyVacuumCardSave) {
            return false;
        }
        return OverloadedVacuumCompat.vacuumCardInstalled(this);
    }

    @Override
    public void onChangeInventory(AppEngInternalInventory inv, int slot) {
        disks.onChangeInventory(inv, slot);
    }

    @Override
    public void saveChangedInventory(AppEngInternalInventory inv) {
        disks.saveChangedInventory(inv);
    }

    @Override
    public boolean isClientSide() {
        return level != null && level.isClientSide();
    }

    @Override
    public void saveAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        // 上游过载供应器在 hasVacuum() 为真时会无条件 save() 它私有的真空槽；
        // 真空卡现在装在公共升级槽里，私有槽是空的，直接调 save() 会抛
        // "Cannot encode empty ItemStack" 导致整块方块实体存不了档。私有槽为空时把
        // hasVacuum() 暂时压回 false，跳过那个旧字段即可；私有槽里还有没迁走的旧卡时
        // 保持原行为（卡非空，可以正常序列化，也不会丢）。
        skippingLegacyVacuumCardSave = !OverloadedVacuumCompat.legacyVacuumSlotHasCard(this);
        try {
            super.saveAdditional(tag, registries);
        } finally {
            skippingLegacyVacuumCardSave = false;
        }
        disks.save(tag, registries);
    }

    @Override
    public void loadTag(CompoundTag tag, HolderLookup.Provider registries) {
        super.loadTag(tag, registries);
        disks.load(tag, registries);
    }

    @Override
    public void addAdditionalDrops(Level level, BlockPos pos, List<ItemStack> drops) {
        // 不调 super：父类会把镜像样板栏当成真实内容掉出来，而真身只有磁盘。
        disks.collectDiskDrops(drops);
        disks.clearMirror();
        // 走上游的 addAdditionalDrops：样板栏此时已空，封包侧还会掉核心订单与适配卡。
        super.addAdditionalDrops(level, pos, drops);
        clearContent();
    }

    @Override
    public void importSettings(SettingsFrom mode, DataComponentMap input, @Nullable Player player) {
        var cleanInput = DiskHostSupport.withoutPatterns(input);
        if (mode == SettingsFrom.MEMORY_CARD) {
            disks.clearMirror();
        }
        super.importSettings(mode, cleanInput, player);
        if (mode == SettingsFrom.MEMORY_CARD) {
            disks.refreshFromDisks(true);
        }
    }

    @Override
    public void exportSettings(SettingsFrom mode, DataComponentMap.Builder builder, @Nullable Player player) {
        super.exportSettings(mode, builder, player);
        if (mode == SettingsFrom.MEMORY_CARD) {
            builder.set(AEComponents.EXPORTED_PATTERNS, ItemContainerContents.EMPTY);
        }
    }

    @Override
    public void clearContent() {
        super.clearContent();
        disks.clearDisks();
    }

    // ---- 菜单与图标 ---------------------------------------------------------

    @Override
    public void openMenu(Player player, MenuHostLocator locator) {
        if (level instanceof net.minecraft.server.level.ServerLevel) {
            clearInvalidConnections();
        }
        MenuOpener.open(OverloadedPatternDiskProviderMenu.TYPE, player, locator);
    }

    @Override
    public void returnToMainMenu(Player player, ISubMenu subMenu) {
        MenuOpener.returnTo(OverloadedPatternDiskProviderMenu.TYPE, player, subMenu.getLocator());
    }

    @Override
    public AEItemKey getTerminalIcon() {
        return AEItemKey.of(OverloadedPatternDiskProviderRegistrations.ITEM.get());
    }

    @Override
    public ItemStack getMainMenuIcon() {
        return new ItemStack(OverloadedPatternDiskProviderRegistrations.ITEM.get());
    }

    @Override
    protected Item getItemFromBlockEntity() {
        return OverloadedPatternDiskProviderRegistrations.ITEM.get().asItem();
    }

    @Override
    public String ae2lt$titleTranslationKey() {
        return "gui.ae2_pattern_disk.overloaded_pattern_disk_provider";
    }
}