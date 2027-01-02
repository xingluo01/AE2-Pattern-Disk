package io.github.lounode.ae2pattern.integration.neoecoae;

import java.util.ArrayList;
import java.util.EnumSet;
import java.util.List;

import org.jetbrains.annotations.Nullable;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;

import appeng.api.crafting.IPatternDetails;
import appeng.api.crafting.PatternDetailsHelper;
import appeng.api.implementations.blockentities.PatternContainerGroup;
import appeng.api.inventories.InternalInventory;
import appeng.api.networking.GridFlags;
import appeng.api.networking.IGridNode;
import appeng.api.networking.IGridNodeListener;
import appeng.api.networking.IManagedGridNode;
import appeng.api.stacks.AEItemKey;
import appeng.blockentity.ServerTickingBlockEntity;
import appeng.menu.ISubMenu;
import appeng.menu.locator.MenuHostLocator;
import appeng.menu.locator.MenuLocators;
import appeng.util.inv.filter.IAEItemFilter;

import cn.dancingsnow.neoecoae.api.AuxiliaryPatternHolder;
import cn.dancingsnow.neoecoae.api.ECOPatternInsertionResult;
import cn.dancingsnow.neoecoae.api.ECOPreparedPattern;
import cn.dancingsnow.neoecoae.api.IECOPatternStorage;
import cn.dancingsnow.neoecoae.api.PatternStorageHost;
import cn.dancingsnow.neoecoae.blocks.entity.ECOMachineInterfaceBlockEntity;
import cn.dancingsnow.neoecoae.grid.pattern.PatternCatalog;
import cn.dancingsnow.neoecoae.integration.ae2.AE2PatternIntrospection;
import cn.dancingsnow.neoecoae.multiblock.calculator.NEIntegratedWorkingStationClusterCalculator;
import cn.dancingsnow.neoecoae.multiblock.cluster.NEIntegratedWorkingStationCluster;
import cn.dancingsnow.neoecoae.util.PatternSearchKeywords;
import appeng.helpers.patternprovider.PatternProviderLogic;
import appeng.helpers.patternprovider.PatternProviderLogicHost;

import io.github.lounode.ae2pattern.api.IPatternDisk;
import io.github.lounode.ae2pattern.api.IPatternDiskHost;
import io.github.lounode.ae2pattern.api.PatternDiskApi;
import io.github.lounode.ae2pattern.common.logic.DiskHostSupport;
import io.github.lounode.ae2pattern.common.logic.PatternsFromDisks;

/**
 * 大型集成工作站智能样板磁盘总线的方块实体。
 *
 * <p>继承 ECO 机器接口方块实体，保留多方块成型、工作站的网格节点与集群生命周期；
 * 自身不保存普通样板，只提供 9 个样板磁盘槽（{@link DiskHostSupport}），把盘上配方交给
 * {@link EcoLargeWorkstationDiskPatternProvider} 按大型集成工作站的规则派发。
 * 样板磁盘管理终端通过本模组 {@code IPatternDiskHost} 查找机制发现这 9 个槽位。</p>
 */
public class EcoLargeIntegratedWorkingStationPatternDiskBusBlockEntity
        extends ECOMachineInterfaceBlockEntity<NEIntegratedWorkingStationCluster>
        implements PatternProviderLogicHost, AuxiliaryPatternHolder, PatternStorageHost, IECOPatternStorage,
        IPatternDiskHost, PatternsFromDisks, TypeMatchedDiskPatternStorage, EcoPatternDiskBusAccess,
        ServerTickingBlockEntity {

    private final DiskHostSupport disks;
    private final EcoLargeWorkstationDiskPatternProvider workstationProvider;
    private boolean lifecycleRefreshQueued;
    private int patternSlotRevision;
    private long lastAuxiliaryDiskRevision = Long.MIN_VALUE;
    private int lastAuxiliaryAdvertisementRevision = Integer.MIN_VALUE;
    private long auxiliaryRevision;
    private long diskRevision;

    public EcoLargeIntegratedWorkingStationPatternDiskBusBlockEntity(BlockPos pos, BlockState state) {
        this(EcoPatternDiskBusRegistrations.LARGE_BE.get(), pos, state);
    }

    public EcoLargeIntegratedWorkingStationPatternDiskBusBlockEntity(BlockEntityType<?> type, BlockPos pos,
            BlockState state) {
        super(type, pos, state, NEIntegratedWorkingStationClusterCalculator::new);
        this.disks = new DiskHostSupport(new DiskHostSupport.Host() {
            @Override
            public IManagedGridNode getMainNode() {
                return EcoLargeIntegratedWorkingStationPatternDiskBusBlockEntity.this.getMainNode();
            }

            @Override
            public Level getLevel() {
                return EcoLargeIntegratedWorkingStationPatternDiskBusBlockEntity.this.getLevel();
            }

            @Override
            public void saveChanges() {
                EcoLargeIntegratedWorkingStationPatternDiskBusBlockEntity.this.saveChanges();
            }

            @Override
            public boolean isClientSide() {
                return EcoLargeIntegratedWorkingStationPatternDiskBusBlockEntity.this.isClientSide();
            }

            @Override
            public IGridNode getActionableNode() {
                return EcoLargeIntegratedWorkingStationPatternDiskBusBlockEntity.this.getMainNode().getNode();
            }
        }, () -> this, DISK_SLOTS);
        this.disks.getDiskInventory().setFilter(new IAEItemFilter() {
            @Override
            public boolean allowInsert(InternalInventory inv, int slot, ItemStack stack) {
                return stack.getItem() instanceof IPatternDisk;
            }
        });
        this.workstationProvider = new EcoLargeWorkstationDiskPatternProvider(this);
        getMainNode().setFlags(GridFlags.MULTIBLOCK, GridFlags.REQUIRE_CHANNEL)
                .addService(IECOPatternStorage.class, this);
    }

    public EcoLargeWorkstationDiskPatternProvider getWorkstationProvider() {
        return workstationProvider;
    }

    // ---- 9 个样板磁盘槽 ---------------------------------------------------------

    @Override
    public InternalInventory getDiskInventory() {
        return disks.getDiskInventory();
    }

    @Override
    public InternalInventory getPatternSlotInventory() {
        return disks.getDiskInventory();
    }

    @Override
    public int getPatternSlotCount() {
        return DISK_SLOTS;
    }

    // ---- 磁盘内容读取（供派发逻辑使用） ------------------------------------------

    long diskRevision() {
        return diskRevision;
    }

    /** 把 9 个磁盘槽上的全部编码样板解码成 AE2 样板细节。 */
    public List<IPatternDetails> decodeDiskPatterns() {
        if (!(level instanceof ServerLevel serverLevel)) {
            return List.of();
        }
        List<IPatternDetails> result = new ArrayList<>();
        var inventory = disks.getDiskInventory();
        for (int slot = 0; slot < inventory.size(); slot++) {
            var stack = inventory.getStackInSlot(slot);
            if (stack.isEmpty() || !(stack.getItem() instanceof IPatternDisk)) {
                continue;
            }
            var contents = PatternDiskApi.contents(stack);
            if (contents == null) {
                continue;
            }
            for (var encoded : contents.patterns()) {
                if (encoded == null || encoded.isEmpty()) {
                    continue;
                }
                var details = PatternDetailsHelper.decodePattern(encoded, serverLevel);
                if (details != null) {
                    result.add(details);
                }
            }
        }
        return result;
    }

    @Override
    public boolean refreshPatternsFromDisks(boolean force) {
        if (level == null) {
            return false;
        }
        diskRevision++;
        if (!level.isClientSide) {
            workstationProvider.refreshDiskPatterns();
            patternSlotRevision++;
            var grid = getMainNode().getGrid();
            if (grid != null && grid.getService(cn.dancingsnow.neoecoae.api.IECOPatternStorageService.class)
                    instanceof PatternCatalog catalog) {
                catalog.onHostAuxiliaryChanged(this);
            }
        }
        return true;
    }

    /** 磁盘镜像由磁盘内容按需解码，没有独立的样板镜像栏。 */
    @Override
    public void clearMirror() {}

    void onDiskSlotsChanged(int slot) {
        diskRevision++;
        workstationProvider.refreshDiskPatterns();
        patternSlotRevision++;
        saveChanges();
    }

    // ---- PatternStorageHost / AuxiliaryPatternHolder ---------------------------

    @Override
    public int getPatternContentRevision() {
        return patternSlotRevision + workstationProvider.getAdvertisementRevision();
    }

    @Override
    public void refreshAdvertisedPatterns() {
        workstationProvider.updatePatterns();
    }

    @Override
    public List<IPatternDetails> getAvailablePatterns() {
        return workstationProvider.getAvailablePatterns();
    }

    @Override
    public void refreshPatternDetailsForCatalog() {
        workstationProvider.getAvailablePatterns();
    }

    @Override
    @Nullable
    public IPatternDetails getDecodedPatternDetails(int slot) {
        return null;
    }

    @Override
    public String getPatternSearchKeywords(int slot) {
        return "";
    }

    @Override
    public boolean shouldIndexPattern(ItemStack pattern) {
        return workstationProvider.advertises(pattern);
    }

    @Override
    public boolean ownsAuxiliary(ItemStack stack) {
        return stack != null && stack.getItem() instanceof IPatternDisk;
    }

    @Override
    public boolean hasAuxiliaryRoom() {
        return disks.freeCapacity() > 0;
    }

    @Override
    public List<ItemStack> getAuxiliaryEncodedPatterns() {
        List<ItemStack> advertised = new ArrayList<>();
        var inventory = disks.getDiskInventory();
        for (int slot = 0; slot < inventory.size(); slot++) {
            var stack = inventory.getStackInSlot(slot);
            var contents = PatternDiskApi.contents(stack);
            if (contents == null) {
                continue;
            }
            for (var pattern : contents.patterns()) {
                if (pattern != null && !pattern.isEmpty() && workstationProvider.advertises(pattern)) {
                    advertised.add(pattern);
                }
            }
        }
        return advertised;
    }

    @Override
    public List<String> getAuxiliarySearchKeywords() {
        List<ItemStack> patterns = getAuxiliaryEncodedPatterns();
        List<String> keywords = new ArrayList<>(patterns.size());
        for (ItemStack pattern : patterns) {
            keywords.add(PatternSearchKeywords.build(pattern, PatternDetailsHelper.decodePattern(pattern, getLevel())));
        }
        return keywords;
    }

    @Override
    public long getAuxiliaryRevision() {
        long currentDiskRevision = diskRevision();
        int advertisementRevision = workstationProvider.getAdvertisementRevision();
        if (lastAuxiliaryDiskRevision != currentDiskRevision
                || lastAuxiliaryAdvertisementRevision != advertisementRevision) {
            lastAuxiliaryDiskRevision = currentDiskRevision;
            lastAuxiliaryAdvertisementRevision = advertisementRevision;
            auxiliaryRevision++;
        }
        return auxiliaryRevision;
    }

    // ---- IECOPatternStorage：外部样板目录向磁盘写入样板 ---------------------------

    @Override
    public boolean canAcceptIntoAuxiliary(ItemStack pattern) {
        return workstationProvider.accepts(pattern) && disks.canAcceptPattern(pattern);
    }

    @Override
    public boolean hasMatchingTypeDiskFor(ItemStack pattern) {
        return workstationProvider.accepts(pattern) && disks.canAcceptMatchingType(pattern);
    }

    @Override
    public ECOPatternInsertionResult insertIntoAuxiliary(ItemStack pattern, @Nullable ECOPreparedPattern prepared) {
        if (!workstationProvider.accepts(pattern)) {
            return ECOPatternInsertionResult.INCOMPATIBLE;
        }
        boolean inserted = disks.insertPattern(pattern);
        return inserted ? ECOPatternInsertionResult.INSERTED : ECOPatternInsertionResult.NO_TARGET;
    }

    @Override
    public boolean insertPattern(ItemStack itemStack) {
        return insertPatternWithResult(itemStack) == ECOPatternInsertionResult.INSERTED;
    }

    @Override
    public ECOPatternInsertionResult insertPatternWithResult(ItemStack itemStack) {
        return insertIntoAuxiliary(itemStack, null);
    }

    // ---- 持久化与生命周期 -------------------------------------------------------

    @Override
    public void saveAdditional(CompoundTag data, HolderLookup.Provider registries) {
        super.saveAdditional(data, registries);
        disks.save(data, registries);
        workstationProvider.writeToNBT(data, registries);
    }

    @Override
    public void loadTag(CompoundTag data, HolderLookup.Provider registries) {
        super.loadTag(data, registries);
        workstationProvider.readFromNBT(data, registries);
        disks.load(data, registries);
        workstationProvider.refreshDiskPatterns();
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
    public void onReady() {
        super.onReady();
        refreshProviderLifecycle();
    }

    @Override
    public void tick() {
        super.tick();
        if (level instanceof ServerLevel) {
            workstationProvider.updateRedstoneState();
            refreshDiskAdvertisement();
        }
    }

    @Override
    public void serverTick() {
        tick();
        if (level instanceof ServerLevel serverLevel && serverLevel.getGameTime() % 20 == 0) {
            disks.settleDebt();
        }
    }

    private long advertisedRecipeGeneration = Long.MIN_VALUE;

    private void refreshDiskAdvertisement() {
        long generation = AE2PatternIntrospection.reloadGeneration();
        if (generation != advertisedRecipeGeneration) {
            advertisedRecipeGeneration = generation;
            refreshProviderLifecycle();
        }
    }

    @Override
    protected void onInterfaceTopologyChanged() {
        refreshProviderLifecycle();
    }

    @Override
    protected boolean handleSpecializedMainNodeStateChanged(IGridNodeListener.State reason) {
        if (workstationProvider == null) {
            return true;
        }
        workstationProvider.onMainNodeStateChanged();
        if (reason == IGridNodeListener.State.POWER || reason == IGridNodeListener.State.GRID_BOOT) {
            refreshProviderLifecycle();
        }
        return true;
    }

    private void refreshProviderLifecycle() {
        if (!(level instanceof ServerLevel serverLevel) || isServerStopping() || !getMainNode().isReady()) {
            return;
        }
        workstationProvider.updatePatterns();
        if (lifecycleRefreshQueued) {
            return;
        }
        lifecycleRefreshQueued = true;
        serverLevel.getServer().executeIfPossible(() -> {
            lifecycleRefreshQueued = false;
            if (!isServerStopping() && !isRemoved() && level == serverLevel && getMainNode().isReady()) {
                workstationProvider.updatePatterns();
            }
        });
    }

    // ---- PatternProviderLogicHost ----------------------------------------------

    @Override
    public PatternProviderLogic getLogic() {
        return workstationProvider;
    }

    @Override
    public EcoLargeIntegratedWorkingStationPatternDiskBusBlockEntity getBlockEntity() {
        return this;
    }

    @Override
    public EnumSet<Direction> getTargets() {
        return EnumSet.allOf(Direction.class);
    }

    @Override
    public void saveChanges() {
        setChanged();
        markForUpdate();
    }

    @Override
    public AEItemKey getTerminalIcon() {
        return AEItemKey.of(EcoPatternDiskBusRegistrations.LARGE_ITEM.get());
    }

    @Override
    public InternalInventory getTerminalPatternInventory() {
        return disks.getTerminalPatternInventory();
    }

    @Override
    public PatternContainerGroup getTerminalGroup() {
        return new PatternContainerGroup(getTerminalIcon(), getBlockState().getBlock().getName(), List.of());
    }

    @Override
    public ItemStack getMainMenuIcon() {
        return new ItemStack(EcoPatternDiskBusRegistrations.LARGE_BLOCK.get());
    }

    @Override
    public void openMenu(Player player, MenuHostLocator locator) {
        if (player instanceof ServerPlayer serverPlayer) {
            appeng.menu.MenuOpener.open(EcoLargePatternDiskBusMenu.TYPE, serverPlayer, locator);
        }
    }

    @Override
    public void returnToMainMenu(Player player, ISubMenu subMenu) {
        if (player instanceof ServerPlayer serverPlayer) {
            appeng.menu.MenuOpener.open(EcoLargePatternDiskBusMenu.TYPE, serverPlayer, MenuLocators.forBlockEntity(this));
        }
    }
}
