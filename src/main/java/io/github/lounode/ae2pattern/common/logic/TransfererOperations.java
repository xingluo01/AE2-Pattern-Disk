package io.github.lounode.ae2pattern.common.logic;

import java.util.ArrayList;
import java.util.List;
import java.util.function.Supplier;

import org.jetbrains.annotations.Nullable;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;

import appeng.api.config.Actionable;
import appeng.api.inventories.InternalInventory;
import appeng.api.networking.IGrid;
import appeng.api.networking.security.IActionHost;
import appeng.api.networking.security.IActionSource;
import appeng.api.stacks.AEItemKey;
import appeng.api.upgrades.IUpgradeInventory;
import appeng.core.definitions.AEItems;
import appeng.util.inv.AppEngInternalInventory;

import io.github.lounode.ae2pattern.AEPatternRegistries;
import io.github.lounode.ae2pattern.api.BlankPatternSink;
import io.github.lounode.ae2pattern.api.IPatternDiskHost;
import io.github.lounode.ae2pattern.api.NetworkBlankPatternSink;
import io.github.lounode.ae2pattern.api.PatternClassifier;
import io.github.lounode.ae2pattern.api.PatternDiskApi;
import io.github.lounode.ae2pattern.api.VirtualPatternAccess;
import io.github.lounode.ae2pattern.common.block.entity.PatternTransfererBlockEntity;
import io.github.lounode.ae2pattern.common.item.PatternDiskItem;
import io.github.lounode.ae2pattern.common.pattern.TransferDirection;
import io.github.lounode.ae2pattern.common.pattern.TransferMode;

/**
 * 转存器的搬运逻辑：倒出样板、复制磁盘、转存编码样板，以及导入模式的联网抽取。
 *
 * <p>所有搬运都按 {@link PatternTransfererBlockEntity} 的静态槽位索引工作，并在每一份搬运里遵守
 * {@link TransferSlotRules} 定下的槽位归属；消耗与产出的空白样板只走底部输出槽，再由
 * {@link #returnBlanksToNetwork()} 送回网络。</p>
 */
public final class TransfererOperations {

    /** 每秒的 tick 数；搬运速率按它折算。 */
    private static final double TICKS_PER_SECOND = 20.0;

    private final AppEngInternalInventory inventory;
    private final IUpgradeInventory upgrades;
    private final IActionSource actionSource;
    private final BlankPatternSink blankSink;
    private final Supplier<IGrid> grid;
    private final Supplier<Level> level;
    private final Supplier<BlockPos> position;

    /** 上一个搬运周期留下的零头；每 tick 按速率累加。 */
    private double accumulator = 0;

    /** 自动弹出还要等多少 tick 才再试一次；0 表示下一次 tick 就试。 */
    private int outputCooldown = 0;
    /** 自动弹出的当前间隔，退避规则与供应器快速抽取一致。 */
    private int outputInterval = ProviderExtractionPacing.FAST_START_INTERVAL;

    public TransfererOperations(AppEngInternalInventory inventory, IUpgradeInventory upgrades,
            IActionSource actionSource, IActionHost machine, Supplier<IGrid> grid, Supplier<Level> level,
            Supplier<BlockPos> position) {
        this.inventory = inventory;
        this.upgrades = upgrades;
        this.actionSource = actionSource;
        this.grid = grid;
        this.level = level;
        this.position = position;
        this.blankSink = new NetworkBlankPatternSink(grid, machine);
    }

    /**
     * 跑一个搬运周期：先把空样板送回网络，再按方向与子模式搬运，最后按输出配置自动弹出倒出方向的产物。
     *
     * @return 本次是否有改动（调用方据此决定要不要存档）
     */
    public boolean tick(TransferDirection direction, TransferMode mode, int outputFaceMask) {
        boolean changed = returnBlanksToNetwork();
        Level world = level.get();
        if (world == null) {
            return changed;
        }

        int speedCards = installedSpeedCards();
        double perTick = Math.pow(2, 2 * speedCards + 1) / TICKS_PER_SECOND;
        accumulator += perTick;
        int toProcess = (int) accumulator;
        if (toProcess > 0) {
            accumulator -= toProcess;
            switch (direction) {
                case EXPORT -> changed |= exportPatterns(toProcess, world) > 0;
                case IMPORT -> changed |= switch (mode) {
                    case COPY -> copyPatterns(toProcess, world) > 0;
                    case TRANSFER -> transferLocalPatterns(toProcess, world) > 0;
                    case IMPORT -> importPatterns(toProcess, world) > 0;
                };
            }
        }

        changed |= tickAutoOutput(direction, outputFaceMask, world);
        return changed;
    }

    /** 把搬运余量写进存档（与库存同一份标签）。 */
    public void writeToNbt(CompoundTag tag, String key) {
        tag.putDouble(key, accumulator);
    }

    /** 读回搬运余量；弹出节拍是运行时状态，读档后从最快档重新开始。 */
    public void readFromNbt(CompoundTag tag, String key) {
        accumulator = tag.getDouble(key);
        outputCooldown = 0;
        outputInterval = ProviderExtractionPacing.FAST_START_INTERVAL;
    }

    /**
     * 按输出配置把倒出方向右侧输出槽里的产物自动弹到相邻容器。
     * 节拍与供应器的快速抽取相同：推成功一次后每 1 tick 推一次，失败时每次翻倍，最大 20 tick。
     */
    private boolean tickAutoOutput(TransferDirection direction, int outputFaceMask, Level world) {
        if (direction != TransferDirection.EXPORT || outputFaceMask == 0) {
            outputCooldown = 0;
            outputInterval = ProviderExtractionPacing.FAST_START_INTERVAL;
            return false;
        }
        if (!hasOutputItems()) {
            outputCooldown = 0;
            outputInterval = ProviderExtractionPacing.FAST_START_INTERVAL;
            return false;
        }
        if (outputCooldown > 0) {
            outputCooldown = ProviderExtractionPacing.advanceCooldown(outputCooldown);
            if (outputCooldown > 0) {
                return false;
            }
        }
        boolean pushed = pushOutputs(outputFaceMask, world);
        outputInterval = ProviderExtractionPacing.nextInterval(
                ProviderExtractionMode.FAST, outputInterval, pushed);
        outputCooldown = outputInterval;
        return pushed;
    }

    private boolean hasOutputItems() {
        for (int i = 0; i < PatternTransfererBlockEntity.APPLICATION_SLOT_COUNT; i++) {
            if (!inventory.getStackInSlot(PatternTransfererBlockEntity.applicationSlot(i)).isEmpty()) {
                return true;
            }
        }
        return false;
    }

    private boolean pushOutputs(int outputFaceMask, Level world) {
        BlockPos pos = position.get();
        boolean pushed = false;
        for (int i = 0; i < PatternTransfererBlockEntity.APPLICATION_SLOT_COUNT; i++) {
            int slot = PatternTransfererBlockEntity.applicationSlot(i);
            ItemStack stack = inventory.getStackInSlot(slot);
            if (stack.isEmpty()) {
                continue;
            }
            ItemStack remaining = stack.copy();
            for (Direction face : Direction.values()) {
                if (remaining.isEmpty()) {
                    break;
                }
                if ((outputFaceMask & (1 << face.ordinal())) == 0) {
                    continue;
                }
                var adaptor = InternalInventory.wrapExternal(world, pos.relative(face), face.getOpposite());
                if (adaptor == null) {
                    continue;
                }
                int before = remaining.getCount();
                remaining = adaptor.addItems(remaining);
                if (remaining.getCount() != before) {
                    pushed = true;
                }
            }
            if (remaining.getCount() != stack.getCount()) {
                inventory.setItemDirect(slot, remaining.isEmpty() ? ItemStack.EMPTY : remaining);
            }
        }
        return pushed;
    }

    private int installedSpeedCards() {
        return upgrades.getInstalledUpgrades(AEItems.SPEED_CARD);
    }

    /**
     * Moves blank patterns from the output slot back into the connected ME network.
     */
    private boolean returnBlanksToNetwork() {
        ItemStack output = inventory.getStackInSlot(PatternTransfererBlockEntity.OUTPUT_SLOT);
        if (output.isEmpty() || !PatternClassifier.isBlankPattern(output)) {
            return false;
        }
        IGrid connected = grid.get();
        if (connected == null) {
            return false;
        }
        var storage = connected.getStorageService();
        if (storage == null) {
            return false;
        }
        var blankKey = AEItemKey.of(output);
        long toSend = output.getCount();
        long inserted = storage.getInventory().insert(blankKey, toSend, Actionable.MODULATE, actionSource);
        if (inserted > 0) {
            output.shrink((int) inserted);
            if (output.isEmpty()) {
                inventory.setItemDirect(PatternTransfererBlockEntity.OUTPUT_SLOT, ItemStack.EMPTY);
            } else {
                inventory.setItemDirect(PatternTransfererBlockEntity.OUTPUT_SLOT, output);
            }
            return true;
        }
        return false;
    }

    /**
     * 倒出样板：把左侧样板磁盘里的配方依次取出，向网络扣一张空白样板，把编码样板实物放进右侧输出槽。
     * 网络里没有空白样板时不做任何事，也不记欠账。
     */
    private int exportPatterns(int limit, Level world) {
        IGrid connected = grid.get();
        if (connected == null) {
            return 0;
        }
        int exported = 0;
        for (int i = 0; i < PatternTransfererBlockEntity.INPUT_SLOT_COUNT && exported < limit; i++) {
            int slot = PatternTransfererBlockEntity.inputSlot(i);
            while (exported < limit) {
                ItemStack source = inventory.getStackInSlot(slot);
                if (!(source.getItem() instanceof PatternDiskItem sourceDisk)) {
                    break;
                }
                var contents = sourceDisk.contents(source);
                if (contents.isEmpty()) {
                    break;
                }
                ItemStack head = contents.patterns().get(0);
                if (!canAcceptOutputPattern(head) || !blankSink.hasBlankPatterns(1)) {
                    break;
                }
                var take = VirtualPatternAccess.take(source, 0, blankSink, false);
                if (!take.taken()) {
                    break;
                }
                inventory.setItemDirect(slot, source);
                addOutputPattern(take.pattern());
                exported++;
            }
        }
        return exported;
    }

    /** 复制：把左侧源盘的配方复制到右侧样板磁盘，源盘内容保持不变。 */
    private int copyPatterns(int limit, Level world) {
        int copied = 0;
        for (int i = 0; i < PatternTransfererBlockEntity.INPUT_SLOT_COUNT && copied < limit; i++) {
            ItemStack source = inventory.getStackInSlot(PatternTransfererBlockEntity.inputSlot(i));
            if (!(source.getItem() instanceof PatternDiskItem sourceDisk)) {
                continue;
            }
            var sourceContents = sourceDisk.contents(source);
            if (sourceContents.isEmpty()) {
                continue;
            }
            for (var candidate : sourceContents.patterns()) {
                if (copied >= limit) {
                    break;
                }
                for (int s = 0; s < PatternTransfererBlockEntity.APPLICATION_SLOT_COUNT; s++) {
                    int slot = PatternTransfererBlockEntity.applicationSlot(s);
                    ItemStack appDiskStack = inventory.getStackInSlot(slot);
                    if (!(appDiskStack.getItem() instanceof PatternDiskItem appDisk)) {
                        continue;
                    }
                    // 容量/锁定类型/同主产物互斥均由 PatternDiskItem.tryInsert 统一把关
                    if (!appDisk.tryInsert(appDiskStack, candidate, world)) {
                        continue;
                    }
                    inventory.setItemDirect(slot, appDiskStack);
                    copied++;
                    break;
                }
            }
        }
        return copied;
    }

    /**
     * 转存：把左侧的编码样板逐张写入右侧样板磁盘（每写入一张向底部输出槽放一张空白样板）；
     * 左侧若放的是样板磁盘，则把盘里的配方逐张转入右侧样板磁盘（盘间搬运不记账，不退回空白样板）。
     *
     * @return 本次处理的样板张数
     */
    private int transferLocalPatterns(int limit, Level world) {
        int processed = 0;
        for (int i = 0; i < PatternTransfererBlockEntity.INPUT_SLOT_COUNT && processed < limit; i++) {
            int slot = PatternTransfererBlockEntity.inputSlot(i);
            while (processed < limit) {
                ItemStack input = inventory.getStackInSlot(slot);
                if (input.isEmpty()) {
                    break;
                }
                if (input.getItem() instanceof PatternDiskItem) {
                    processed += transferPatternsFromDisk(slot, limit - processed, world);
                    break;
                }
                if (!PatternClassifier.isEncodedPatternStack(input)) {
                    break;
                }
                if (!canAcceptBlank()) {
                    break;
                }
                ItemStack one = input.copyWithCount(1);
                int targetSlot = findPatternTarget(one, world);
                if (targetSlot < 0) {
                    break;
                }
                ItemStack appDiskStack = inventory.getStackInSlot(targetSlot);
                if (!(appDiskStack.getItem() instanceof PatternDiskItem appDisk)
                        || !appDisk.tryInsert(appDiskStack, one, world)) {
                    break;
                }
                inventory.setItemDirect(targetSlot, appDiskStack);
                if (input.getCount() <= 1) {
                    inventory.setItemDirect(slot, ItemStack.EMPTY);
                } else {
                    input.shrink(1);
                    inventory.setItemDirect(slot, input);
                }
                addBlankToOutput();
                processed++;
            }
        }
        return processed;
    }

    /**
     * 把左侧样板磁盘里的配方逐张搬进右侧任意一张收得下的样板磁盘。
     * 目标盘的容量、类型锁与同主产物互斥由 {@code tryInsert} 把关；没搬动的配方留在源盘，不产生空白样板。
     */
    private int transferPatternsFromDisk(int sourceSlot, int limit, Level world) {
        int moved = 0;
        while (moved < limit) {
            ItemStack source = inventory.getStackInSlot(sourceSlot);
            if (!(source.getItem() instanceof PatternDiskItem sourceDisk)) {
                break;
            }
            var sourceContents = sourceDisk.contents(source);
            if (sourceContents.isEmpty()) {
                break;
            }
            boolean movedOne = false;
            for (int idx = 0; idx < sourceContents.patterns().size() && moved < limit; idx++) {
                ItemStack candidate = sourceContents.patterns().get(idx);
                for (int s = 0; s < PatternTransfererBlockEntity.APPLICATION_SLOT_COUNT; s++) {
                    int targetSlot = PatternTransfererBlockEntity.applicationSlot(s);
                    ItemStack target = inventory.getStackInSlot(targetSlot);
                    if (!(target.getItem() instanceof PatternDiskItem targetDisk)) {
                        continue;
                    }
                    if (!targetDisk.canInsert(target, candidate, world)) {
                        continue;
                    }
                    // 先复制再搬：只有目标盘确实收下时才把两边写回槽位，失败时两边都不动。
                    ItemStack sourceCopy = source.copy();
                    ItemStack targetCopy = target.copy();
                    if (!VirtualPatternAccess.move(sourceCopy, idx, targetCopy, world)) {
                        continue;
                    }
                    inventory.setItemDirect(sourceSlot, sourceCopy);
                    inventory.setItemDirect(targetSlot, targetCopy);
                    moved++;
                    movedOne = true;
                    break;
                }
                if (movedOne) {
                    break;
                }
            }
            if (!movedOne) {
                break;
            }
        }
        return moved;
    }

    private int findPatternTarget(ItemStack pattern, Level world) {
        for (int s = 0; s < PatternTransfererBlockEntity.APPLICATION_SLOT_COUNT; s++) {
            int slot = PatternTransfererBlockEntity.applicationSlot(s);
            ItemStack appDiskStack = inventory.getStackInSlot(slot);
            if (!(appDiskStack.getItem() instanceof PatternDiskItem appDisk)) {
                continue;
            }
            if (appDisk.canInsert(appDiskStack, pattern, world)) {
                return slot;
            }
        }
        return -1;
    }

    /**
     * 导入：先像转存一样处理左侧手动放入的编码样板，再从网络抽取样板/配方写入右侧样板磁盘。
     * 右侧磁盘锁定的类型决定来源——
     * <ul>
     *   <li>合成 / 切石 / 锻造 / 雕凿：从同类型样板磁盘抽配方，并从 ME 存储抽对应类型的编码样板实物；</li>
     *   <li>处理 / 高级 / 过载以及未知类型：只从同类型样板磁盘抽配方。</li>
     * </ul>
     * 从样板磁盘抽走配方不记账；从 ME 存储抽出编码样板实物等同于消耗一张编码样板，每张向输出槽放一张空白样板。
     */
    private int importPatterns(int limit, Level world) {
        int processed = transferLocalPatterns(limit, world);
        if (processed < limit) {
            processed += importFromNetwork(limit - processed, world);
        }
        return processed;
    }

    private int importFromNetwork(int limit, Level world) {
        if (limit <= 0) {
            return 0;
        }
        IGrid connected = grid.get();
        if (connected == null) {
            return 0;
        }
        int imported = 0;
        for (int i = 0; i < PatternTransfererBlockEntity.APPLICATION_SLOT_COUNT && imported < limit; i++) {
            int targetSlot = PatternTransfererBlockEntity.applicationSlot(i);
            ItemStack target = inventory.getStackInSlot(targetSlot);
            if (!(target.getItem() instanceof PatternDiskItem targetDisk)) {
                continue;
            }
            var contents = targetDisk.contents(target);
            if (contents.isFull()) {
                continue;
            }
            String type = contents.type();
            if (type == null) {
                // 未写样板（未定型）的磁盘没有可对应的类型标记
                continue;
            }
            imported += extractFromHostDisks(targetSlot, targetDisk, type, limit - imported, world, connected);
            if (imported >= limit) {
                break;
            }
            target = inventory.getStackInSlot(targetSlot);
            if (!(target.getItem() instanceof PatternDiskItem refreshed)) {
                continue;
            }
            if (refreshed.contents(target).isFull()) {
                continue;
            }
            if (TransferSlotRules.acceptsStoragePatterns(type)) {
                imported += extractFromStorage(targetSlot, refreshed, type, limit - imported, world, connected);
            }
        }
        return imported;
    }

    /** 从网络里同类型样板磁盘抽取配方（移走配方，源盘不记账，目标盘不收空白样板）。 */
    private int extractFromHostDisks(int targetSlot, PatternDiskItem targetDisk, String type, int limit,
            Level world, IGrid connected) {
        if (limit <= 0) {
            return 0;
        }
        int imported = 0;
        List<IPatternDiskHost> hosts = PatternDiskApi.diskHosts(connected);
        for (IPatternDiskHost host : hosts) {
            if (imported >= limit) {
                break;
            }
            InternalInventory hostInv = host.getDiskInventory();
            if (hostInv == null) {
                continue;
            }
            int s = 0;
            while (s < hostInv.size() && imported < limit) {
                ItemStack source = hostInv.getStackInSlot(s);
                if (!(source.getItem() instanceof PatternDiskItem sourceDisk)) {
                    s++;
                    continue;
                }
                var sourceContents = sourceDisk.contents(source);
                if (sourceContents.isEmpty() || !type.equals(sourceContents.type())) {
                    s++;
                    continue;
                }
                boolean movedOne = false;
                for (int idx = 0; idx < sourceContents.patterns().size() && imported < limit; idx++) {
                    ItemStack target = inventory.getStackInSlot(targetSlot);
                    if (!(target.getItem() instanceof PatternDiskItem currentTarget)
                            || currentTarget.contents(target).isFull()) {
                        return imported;
                    }
                    ItemStack candidate = sourceContents.patterns().get(idx);
                    if (!currentTarget.canInsert(target, candidate, world)) {
                        continue;
                    }
                    ItemStack sourceCopy = source.copy();
                    if (VirtualPatternAccess.move(sourceCopy, idx, target, world)) {
                        inventory.setItemDirect(targetSlot, target);
                        hostInv.setItemDirect(s, sourceCopy);
                        imported++;
                        movedOne = true;
                        break;
                    }
                }
                if (!movedOne) {
                    s++;
                }
            }
        }
        return imported;
    }

    /** 从 ME 存储网络抽取对应类型的编码样板实物写入目标盘，每张向输出槽放一张空白样板。 */
    private int extractFromStorage(int targetSlot, PatternDiskItem targetDisk, String type, int limit,
            Level world, IGrid connected) {
        if (limit <= 0) {
            return 0;
        }
        var storage = connected.getStorageService().getInventory();
        List<AEItemKey> candidates = new ArrayList<>();
        for (var entry : storage.getAvailableStacks()) {
            if (candidates.size() >= limit) {
                break;
            }
            if (!(entry.getKey() instanceof AEItemKey itemKey) || entry.getLongValue() <= 0) {
                continue;
            }
            ItemStack sample = itemKey.toStack(1);
            if (!PatternClassifier.isEncodedPatternStack(sample)) {
                continue;
            }
            if (!type.equals(PatternClassifier.typeOf(sample, world))) {
                continue;
            }
            candidates.add(itemKey);
        }
        int imported = 0;
        for (AEItemKey key : candidates) {
            if (imported >= limit || !canAcceptBlank()) {
                break;
            }
            ItemStack target = inventory.getStackInSlot(targetSlot);
            if (!(target.getItem() instanceof PatternDiskItem currentTarget)
                    || currentTarget.contents(target).isFull()) {
                break;
            }
            ItemStack sample = key.toStack(1);
            if (!currentTarget.canInsert(target, sample, world)) {
                continue;
            }
            long extracted = storage.extract(key, 1, Actionable.MODULATE, actionSource);
            if (extracted <= 0) {
                continue;
            }
            if (!currentTarget.tryInsert(target, sample, world)) {
                storage.insert(key, extracted, Actionable.MODULATE, actionSource);
                continue;
            }
            inventory.setItemDirect(targetSlot, target);
            addBlankToOutput();
            imported++;
        }
        return imported;
    }

    /** 右侧输出槽能否再放一张编码样板（倒出模式的产物）。 */
    private boolean canAcceptOutputPattern(ItemStack pattern) {
        for (int i = 0; i < PatternTransfererBlockEntity.APPLICATION_SLOT_COUNT; i++) {
            ItemStack out = inventory.getStackInSlot(PatternTransfererBlockEntity.applicationSlot(i));
            if (out.isEmpty()) {
                return true;
            }
            if (ItemStack.isSameItemSameComponents(out, pattern) && out.getCount() < out.getMaxStackSize()) {
                return true;
            }
        }
        return false;
    }

    private void addOutputPattern(ItemStack pattern) {
        for (int i = 0; i < PatternTransfererBlockEntity.APPLICATION_SLOT_COUNT; i++) {
            int slot = PatternTransfererBlockEntity.applicationSlot(i);
            ItemStack out = inventory.getStackInSlot(slot);
            if (out.isEmpty()) {
                inventory.setItemDirect(slot, pattern.copyWithCount(1));
                return;
            }
            if (ItemStack.isSameItemSameComponents(out, pattern) && out.getCount() < out.getMaxStackSize()) {
                out.grow(1);
                inventory.setItemDirect(slot, out);
                return;
            }
        }
    }

    private boolean canAcceptBlank() {
        ItemStack output = inventory.getStackInSlot(PatternTransfererBlockEntity.OUTPUT_SLOT);
        if (output.isEmpty()) {
            return true;
        }
        return PatternClassifier.isBlankPattern(output) && output.getCount() < output.getMaxStackSize();
    }

    private void addBlankToOutput() {
        ItemStack output = inventory.getStackInSlot(PatternTransfererBlockEntity.OUTPUT_SLOT);
        if (output.isEmpty()) {
            inventory.setItemDirect(PatternTransfererBlockEntity.OUTPUT_SLOT, AEPatternRegistries.blankPattern());
        } else if (PatternClassifier.isBlankPattern(output)) {
            output.grow(1);
            inventory.setItemDirect(PatternTransfererBlockEntity.OUTPUT_SLOT, output);
        }
    }
}