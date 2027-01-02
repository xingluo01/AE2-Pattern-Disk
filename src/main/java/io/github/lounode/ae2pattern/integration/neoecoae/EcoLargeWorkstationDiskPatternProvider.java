package io.github.lounode.ae2pattern.integration.neoecoae;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.UUID;

import org.jetbrains.annotations.Nullable;

import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.item.ItemStack;

import appeng.api.config.LockCraftingMode;
import appeng.api.config.Setting;
import appeng.api.config.Settings;
import appeng.api.config.YesNo;
import appeng.api.crafting.IPatternDetails;
import appeng.api.crafting.PatternDetailsHelper;
import appeng.api.implementations.blockentities.PatternContainerGroup;
import appeng.api.networking.crafting.ICraftingProvider;
import appeng.api.stacks.AEItemKey;
import appeng.api.stacks.AEKey;
import appeng.api.stacks.GenericStack;
import appeng.api.stacks.KeyCounter;
import appeng.helpers.patternprovider.PatternProviderLogic;
import appeng.util.inv.AppEngInternalInventory;

import cn.dancingsnow.neoecoae.api.me.diagnostics.ECOProcessingTargetProvider;
import cn.dancingsnow.neoecoae.api.me.provider.ECOParallelCraftingProvider;
import cn.dancingsnow.neoecoae.blocks.entity.ECOLargeIntegratedWorkingStationBlockEntity;
import cn.dancingsnow.neoecoae.integration.extendedaeplus.ECOExtendedAEPlusBlocking;
import cn.dancingsnow.neoecoae.mixins.ae2.accessor.PatternProviderLogicAccessor;
import cn.dancingsnow.neoecoae.multiblock.cluster.NEIntegratedWorkingStationCluster;
import cn.dancingsnow.neoecoae.recipe.LargeWorkstationRecipes;

import io.github.lounode.ae2pattern.common.logic.ProviderBlockingMode;
import io.github.lounode.ae2pattern.common.logic.ProviderBlockingRules;

/**
 * 大型集成工作站智能样板磁盘总线的样板派发逻辑。
 *
 * <p>派发规则与 ECO 自带的 {@code LargeWorkstationPatternProvider} 相同：样板交给已成型工作站的控制器，
 * 支持整批并行与解锁锁存；区别是本机没有任何普通样板槽或容量卡，可用样板全部来自 9 个样板磁盘槽。
 * ECO 自带的供应商是 final 且与界面方块实体强绑定，不能直接继承，这里复制精简后的派发逻辑。</p>
 */
public final class EcoLargeWorkstationDiskPatternProvider extends PatternProviderLogic
        implements ECOParallelCraftingProvider, ECOProcessingTargetProvider {

    private static final String NBT_BLOCKING_MODE = "blockingMode";
    private final EcoLargeIntegratedWorkingStationPatternDiskBusBlockEntity host;
    private boolean diskPatternsDirty = true;
    private List<IPatternDetails> compatibleDiskPatterns = List.of();
    private Set<IPatternDetails> compatiblePatternSet = Set.of();
    private List<IPatternDetails> compatiblePatterns = List.of();
    private Set<AEItemKey> advertisedKeys = Set.of();
    private int advertisementRevision;
    private boolean compatiblePatternsDirty = true;
    private Object lastRecipes;
    @Nullable
    private ECOLargeIntegratedWorkingStationBlockEntity lastController;
    @Nullable
    private Target processingTarget;
    private long lastDiskRevision = Long.MIN_VALUE;
    private ProviderBlockingMode blockingMode = ProviderBlockingMode.DEFAULT;
    /** 智能阻挡：当前工作站最近一次成功收下的样板，用于判断目标归属。 */
    @Nullable
    private IPatternDetails smartOwnedPattern;

    public EcoLargeWorkstationDiskPatternProvider(EcoLargeIntegratedWorkingStationPatternDiskBusBlockEntity host) {
        super(host.getMainNode(), host, EcoPatternDiskBusAccess.DISK_SLOTS);
        this.host = host;
        syncAe2BlockingSwitch();
    }

    public ProviderBlockingMode getBlockingMode() {
        return blockingMode;
    }

    public void setBlockingMode(@Nullable ProviderBlockingMode mode) {
        if (mode == null || mode == blockingMode) {
            return;
        }
        blockingMode = mode;
        syncAe2BlockingSwitch();
        smartOwnedPattern = null;
        host.saveChanges();
    }

    public void cycleBlockingMode() {
        setBlockingMode(blockingMode.next());
    }

    private void syncAe2BlockingSwitch() {
        getConfigManager().putSetting(Settings.BLOCKING_MODE,
                blockingMode == ProviderBlockingMode.DEFAULT ? YesNo.NO : YesNo.YES);
    }

    @Override
    public @Nullable Target neoecoae$getProcessingTarget() {
        return processingTarget;
    }

    public int getAdvertisementRevision() {
        getAvailablePatterns();
        return advertisementRevision;
    }

    public boolean advertises(ItemStack stack) {
        getAvailablePatterns();
        AEItemKey key = AEItemKey.of(stack);
        return key != null && advertisedKeys.contains(key);
    }

    public boolean accepts(ItemStack stack) {
        var controller = controller();
        if (controller == null || host.getLevel() == null) {
            return false;
        }
        IPatternDetails pattern = PatternDetailsHelper.decodePattern(stack, host.getLevel());
        return pattern != null && controller.acceptPattern(pattern, null, false);
    }

    @Override
    public void readFromNBT(CompoundTag tag, HolderLookup.Provider registries) {
        super.readFromNBT(tag, registries);
        blockingMode = parseBlockingMode(tag.getString(NBT_BLOCKING_MODE));
        syncAe2BlockingSwitch();
        smartOwnedPattern = null;
        diskPatternsDirty = true;
        disableSmartDoubling();
    }

    @Override
    public void writeToNBT(CompoundTag tag, HolderLookup.Provider registries) {
        super.writeToNBT(tag, registries);
        tag.putString(NBT_BLOCKING_MODE, blockingMode.name());
    }

    private static ProviderBlockingMode parseBlockingMode(String name) {
        for (var mode : ProviderBlockingMode.values()) {
            if (mode.name().equals(name)) {
                return mode;
            }
        }
        return ProviderBlockingMode.DEFAULT;
    }

    @Nullable
    private ECOLargeIntegratedWorkingStationBlockEntity controller() {
        return host.getCluster() instanceof NEIntegratedWorkingStationCluster cluster ? cluster.getController() : null;
    }

    @Override
    public PatternContainerGroup getTerminalGroup() {
        return host.getTerminalGroup();
    }

    @Override
    public void onChangeInventory(AppEngInternalInventory inv, int slot) {
        host.saveChanges();
        host.onDiskSlotsChanged(slot);
    }

    @Override
    public void updatePatterns() {
        diskPatternsDirty = true;
        refreshPatternList();
    }

    /** 磁盘内容变化后重算磁盘上的可用样板，并向 AE2 重新请求声明。 */
    public void refreshDiskPatterns() {
        diskPatternsDirty = true;
        refreshPatternList();
    }

    private void refreshPatternList() {
        disableSmartDoubling();
        smartOwnedPattern = null;
        compatiblePatternsDirty = true;
        ICraftingProvider.requestUpdate(host.getMainNode());
    }

    private void disableSmartDoubling() {
        var manager = getConfigManager();
        for (var setting : manager.getSettings()) {
            if ("smart_doubling".equals(setting.getName())) {
                @SuppressWarnings("unchecked")
                var toggle = (Setting<YesNo>) setting;
                if (manager.getSetting(toggle) != YesNo.NO) {
                    manager.putSetting(toggle, YesNo.NO);
                }
            }
        }
    }

    @Override
    public List<IPatternDetails> getAvailablePatterns() {
        var controller = controller();
        if (host.getLevel() == null || controller == null) {
            if (lastController != null || !compatiblePatterns.isEmpty()) {
                advertisementRevision++;
            }
            lastController = null;
            compatiblePatterns = List.of();
            compatiblePatternSet = Set.of();
            advertisedKeys = Set.of();
            return List.of();
        }
        Object recipes = LargeWorkstationRecipes.getSupportedRecipes(host.getLevel());
        long diskRevision = host.diskRevision();
        if (!compatiblePatternsDirty && lastController == controller && lastRecipes == recipes
                && lastDiskRevision == diskRevision) {
            return compatiblePatterns;
        }
        boolean contextChanged = lastController != controller || lastRecipes != recipes;
        if (contextChanged || diskPatternsDirty || lastDiskRevision != diskRevision) {
            compatibleDiskPatterns = host.decodeDiskPatterns().stream()
                    .filter(pattern -> controller.acceptPattern(pattern, null, false)).toList();
            diskPatternsDirty = false;
        }
        boolean sourceChanged = contextChanged || lastDiskRevision != diskRevision;
        compatiblePatterns = List.copyOf(compatibleDiskPatterns);
        compatiblePatternSet = new HashSet<>(compatiblePatterns);
        Set<AEItemKey> keys = new HashSet<>();
        for (IPatternDetails pattern : compatiblePatterns) {
            keys.add(pattern.getDefinition());
        }
        advertisedKeys = keys;
        if (sourceChanged) {
            advertisementRevision++;
        }
        compatiblePatternsDirty = false;
        lastController = controller;
        lastRecipes = recipes;
        lastDiskRevision = diskRevision;
        return compatiblePatterns;
    }

    @Override
    public boolean pushPattern(IPatternDetails pattern, KeyCounter[] inputs) {
        var controller = controller();
        if (!canDispatch(controller, pattern)) {
            return false;
        }
        boolean accepted = controller.acceptPattern(pattern, inputs, true);
        if (accepted) {
            onPatternAccepted(pattern);
        }
        return accepted;
    }

    @Override
    public int eco$getAvailableParallelSlots() {
        var controller = controller();
        return controller == null || !host.getMainNode().isActive() || !controller.canAcceptPattern()
                || isCraftingLocked()
                || getAvailablePatterns().isEmpty()
                ? 0 : controller.getMaxBatchParallelism();
    }

    @Override
    public boolean eco$pushPatternBatch(IPatternDetails pattern, KeyCounter[] inputTotal, long craftCount,
            @Nullable UUID craftingJobId) {
        var controller = controller();
        if (!canDispatch(controller, pattern)) {
            return false;
        }
        boolean accepted = controller.acceptPatternBatch(pattern, inputTotal, craftCount, craftingJobId);
        if (accepted) {
            onPatternAccepted(pattern);
        }
        return accepted;
    }

    @Override
    public boolean isBusy() {
        var controller = controller();
        return controller == null || !controller.canAcceptPattern() || isCraftingLocked();
    }

    public void onPatternResult(@Nullable GenericStack result) {
        if (result == null) {
            return;
        }
        GenericStack unlockStack = getUnlockStack();
        if (unlockStack == null || !unlockStack.what().equals(result.what())
                || result.amount() < unlockStack.amount()) {
            return;
        }
        resetCraftingLock();
    }

    public void onPatternAborted(@Nullable GenericStack expectedResult) {
        if (expectedResult == null) {
            return;
        }
        GenericStack unlockStack = getUnlockStack();
        if (unlockStack != null && unlockStack.what().equals(expectedResult.what())
                && unlockStack.amount() == expectedResult.amount()) {
            resetCraftingLock();
        }
    }

    private boolean canDispatch(@Nullable ECOLargeIntegratedWorkingStationBlockEntity controller,
            IPatternDetails pattern) {
        if (controller == null || !host.getMainNode().isActive() || isCraftingLocked()) {
            return false;
        }
        getAvailablePatterns();
        if (!compatiblePatternSet.contains(pattern)) {
            return false;
        }
        return switch (blockingMode) {
            case DEFAULT -> true;
            case ALL -> allowsAllBlocking(controller, pattern);
            case SMART -> allowsSmartBlocking(controller, pattern);
        };
    }

    private boolean allowsAllBlocking(ECOLargeIntegratedWorkingStationBlockEntity controller, IPatternDetails pattern) {
        if (ECOExtendedAEPlusBlocking.isEnabled(getConfigManager())
                && ECOExtendedAEPlusBlocking.matchesPendingInputs(pattern, controller::containsPendingPatternInput)) {
            return true;
        }
        return !controller.containsPendingPatternInput(patternInputKeys(pattern));
    }

    private boolean allowsSmartBlocking(ECOLargeIntegratedWorkingStationBlockEntity controller,
            IPatternDetails pattern) {
        boolean owned = smartOwnedPattern == pattern;
        boolean hasPatternInputs = false;
        if (!owned) {
            hasPatternInputs = controller.containsPendingPatternInput(allPatternInputKeys());
        }
        return !ProviderBlockingRules.isBlocked(owned, hasPatternInputs);
    }

    private Set<AEKey> allPatternInputKeys() {
        Set<AEKey> result = new HashSet<>();
        for (IPatternDetails available : getAvailablePatterns()) {
            result.addAll(patternInputKeys(available));
        }
        return result;
    }

    private boolean isCraftingLocked() {
        return getCraftingLockedReason() != LockCraftingMode.NONE;
    }

    private static Set<AEKey> patternInputKeys(IPatternDetails pattern) {
        Set<AEKey> result = new HashSet<>();
        IPatternDetails.IInput[] inputs = pattern.getInputs();
        if (inputs == null) {
            return result;
        }
        for (IPatternDetails.IInput input : inputs) {
            if (input == null || input.getPossibleInputs() == null) {
                continue;
            }
            for (GenericStack candidate : input.getPossibleInputs()) {
                if (candidate != null && candidate.what() != null) {
                    result.add(candidate.what().dropSecondary());
                }
            }
        }
        return result;
    }

    private void onPatternAccepted(IPatternDetails pattern) {
        if (blockingMode == ProviderBlockingMode.SMART) {
            smartOwnedPattern = pattern;
        }
        var controller = controller();
        if (controller != null && host.getLevel() != null) {
            processingTarget = new Target(host.getLevel().dimension().location(), controller.getBlockPos());
        }
        ((PatternProviderLogicAccessor) (Object) this).neoecoae$onPushPatternSuccess(pattern);
    }
}
