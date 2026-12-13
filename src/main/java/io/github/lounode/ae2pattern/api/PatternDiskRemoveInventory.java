package io.github.lounode.ae2pattern.api;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Supplier;

import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;

import appeng.api.inventories.InternalInventory;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * <p><b>Legacy：本模组没有任何宿主再交出这份视图</b>（{@code DiskHostSupport} 与批量装配室的终端栏已改为空栏），
 * 保留仅为二进制兼容和外部自建宿主。它的抽取只判"网络有没有空白样板"，不认欠账、不做抵债——
 * 新代码要取走盘上样板请走 {@link VirtualPatternAccess#take}。</p>
 *
 * Writable {@link InternalInventory} view over the encoded patterns stored across all inserted pattern
 * disks, exposed to AE2 pattern access terminals (PAT) as the provider's terminal inventory.
 *
 * <p>Pattern rows are only ever <em>taken</em> from a terminal: any real extraction first draws one blank
 * pattern from the attached ME network (via {@link BlankPatternSink}) and is refused when the network
 * holds none; simulated operations ({@code simulate=true}) never mutate anything.</p>
 *
 * <p>AE2's PAT swap protocol (carried-item click on a populated row) performs
 * {@code setItemDirect(EMPTY)} then, when the carried item cannot be placed, a restore write-back of
 * the original row stack. Because the two-step take and the swap's first step are indistinguishable
 * here, an extraction is executed immediately (disk pattern physically removed, row emptied in place)
 * while the original stack is cached in {@link #lastRemoved}; the swap's restore write-back then
 * re-inserts the original pattern at its original position and returns the drawn blank pattern, so the
 * swap leaves the disk completely unchanged. Non-restore writes (anything not matching a row this view
 * just took) stay rejected — with one exception, the upload write described below.</p>
 *
 * <p>Row count is frozen per open PAT session (AE2 keeps a fixed slot count per session, so shrinking
 * would desync the open terminal). Removed rows are therefore emptied <em>in place</em>; the real disk
 * contents re-flow, and the next terminal view (a fresh instance re-scanning the disks) shows the
 * compacted layout.</p>
 *
 * <p>Two writes are accepted, and both land on a disk. {@link #insertItem} is the row-scan face: ExtendedAE
 * Plus uploads a pattern to a provider by looking for an empty row and writing into it, and that is honoured
 * only while that mod's policy is installed (see the extendedae_plus integration). {@link #upload} is the
 * direct face, reached through {@link PatternDiskApi#uploadTarget(InternalInventory)}: any caller holding this
 * view may ask for a pattern to be written, whether or not a policy is installed. For this provider the disks
 * are the only place either write can land - the provider's pattern inventory is a mirror with no disk behind
 * it.</p>
 *
 * <p><b>Known limitation: the pattern access terminal's region move.</b> Holding space and clicking a row
 * moves a whole container in one action, and that loop reads every row through {@link #getStackInSlot} while
 * clearing only the row the player acted on. It is written for rows whose read hands out the live stack; this
 * view's read hands out a copy and charges nothing, so the action gives away a copy of every row and, in the
 * same pass, takes the acted-on row out of its disk (drawing a blank pattern for it) without the player
 * receiving it. It cannot be closed from inside the view: the read has to stay a copy for the display path
 * that shares it, and answering empty instead either blanks the terminal or triggers that take while the
 * player receives nothing. Closing it means replacing that loop in the menu with a per-row take. Until then,
 * taking rows one at a time is the path that pays.</p>
 *
 * <p>The disk rows are shared as they come from {@link PatternDiskTerminalView}, whose cached view is what
 * makes a row's take cost the same here as it does anywhere else.</p>
 *
 * @param diskInventory the provider's disk slot inventory; only {@link IPatternDisk} slots count
 * @param blankPatternSink draws/returns one blank pattern from the ME network; {@code null} refuses extraction
 * @param onChange       invoked after a real mutation so the provider can persist and rebuild the view
 * @param levelSupplier  resolves the level lazily, for decoding a pattern before it is written to a disk
 */
public class PatternDiskRemoveInventory implements IPatternDiskUploadTarget {

    /**
     * Rows this view recently took (blank cost drawn, pattern physically removed, row emptied): the
     * original stack plus its flat terminal index so an AE2 swap restore can re-insert it exactly at
     * its former position. Entries whose restore never arrives are harmless (a real take) and are
     * discarded on the next view rebuild.
     */
    private final Map<DiskRef, RemovedRow> lastRemoved = new HashMap<>();

    /**
     * Flat terminal index -> (disk slot, in-disk index), or {@code null} for a row emptied within the
     * current PAT session (removed pattern whose slot is kept so the open terminal's row count stays
     * stable). Rebuilt compactly by {@link #rebuild()} whenever a fresh terminal view is created.
     */
    private DiskRef[] refs = new DiskRef[0];

    private static final Logger LOGGER =
            LoggerFactory.getLogger("ae2_pattern_disk.pattern.PatternDiskRemoveInventory");

    private final InternalInventory diskInventory;
    private final BlankPatternSink blankPatternSink;
    private final Runnable onChange;
    private final Supplier<Level> levelSupplier;

    public PatternDiskRemoveInventory(InternalInventory diskInventory, BlankPatternSink blankPatternSink,
            Runnable onChange, Supplier<Level> levelSupplier) {
        this.diskInventory = diskInventory;
        this.blankPatternSink = blankPatternSink;
        this.onChange = onChange;
        this.levelSupplier = levelSupplier;
        rebuild();
    }

    /** Re-scans the disk slots into a compacted, hole-free row mapping (called by the constructor). */
    private void rebuild() {
        var list = new ArrayList<DiskRef>();
        int freeCapacity = 0;
        boolean emptyDiskSlot = false;
        for (int slot = 0; slot < diskInventory.size(); slot++) {
            var stack = diskInventory.getStackInSlot(slot);
            if (stack.isEmpty() || !(stack.getItem() instanceof IPatternDisk disk)) {
                // 空槽也是容量：插一张盘就有位置，这台机器还没装满。
                emptyDiskSlot |= stack.isEmpty();
                continue;
            }
            var contents = disk.contents(stack);
            for (int idx = 0; idx < contents.patterns().size(); idx++) {
                // A copy, not the live element: PatternDiskContents shares its ItemStack elements and its own
                // javadoc warns they are mutable - a snapshot taken as a live reference would silently follow any
                // in-place rewrite and could then never tell a rewritten recipe from the one this row was built for.
                list.add(new DiskRef(slot, idx, contents.patterns().get(idx).copy()));
            }
            freeCapacity += Math.max(0, contents.capacity() - contents.used());
        }
        var stored = list.toArray(new DiskRef[0]);
        // One trailing null row stands for "this provider still has room". It is not only for an uploader that
        // scans for a free row: AE2's pattern access terminal decides whether a provider is *full* by looking for
        // an empty row in this inventory (`PatternAccessTermMenu#isFull`), and draws one cell per row. A view that
        // listed only the used rows was therefore reported as full from the first encoded pattern on - hidden
        // outright in the "visible and not full" mode - and an empty provider showed no cell at all, unlike the
        // nine empty rows an AE2 pattern provider always offers.
        //
        // One row rather than one per free slot: the caller that looks for a free row walks every row it is
        // offered on paths that do not write, so 9 disks x 1024 slots would become thousands of slot probes per
        // call. All it needs to learn is that a row is free. Every accessor below already answers "empty row" for
        // a null ref, so the stored patterns stay at their flat indices and the free space simply follows them.
        boolean hasRoom = freeCapacity > 0 || emptyDiskSlot;
        if (hasRoom && (levelSupplier != null
                || PatternDiskApi.externalUploadPolicy().wantsFreeRow(false, freeCapacity))) {
            refs = Arrays.copyOf(stored, stored.length + 1);
        } else {
            refs = stored;
        }
        lastRemoved.clear();
    }

    @Override
    public int size() {
        return refs.length;
    }

    @Override
    public ItemStack getStackInSlot(int index) {
        var ref = refAt(index);
        if (ref == null) {
            return ItemStack.EMPTY;
        }
        // Return a copy so a caller that writes back into what it read can never mutate disk contents in place.
        return getPatternAt(ref).copy();
    }

    /**
     * Clearing a slot is the terminal's extraction sink: the source disk pattern is removed (blank
     * pattern drawn first to materialise it) and the row is emptied in place.
     */
    @Override
    public void setItemDirect(int index, ItemStack stack) {
        var ref = refAt(index);
        if (ref == null) {
            return;
        }
        setItemDirectImpl(ref, stack);
    }

    @Override
    public ItemStack extractItem(int index, int amount, boolean simulate) {
        var ref = refAt(index);
        if (ref == null) {
            return ItemStack.EMPTY;
        }
        return extractItemImpl(ref, amount, simulate);
    }

    @Override
    public boolean isItemValid(int slot, ItemStack stack) {
        // This answers the same question the write path does, rather than reporting false and letting a
        // caller that asks first conclude the view takes nothing at all. It takes an encoded pattern
        // whenever an upload policy is installed - insertItem lands it on a disk.
        if (stack == null || stack.isEmpty() || !PatternDiskApi.externalUploadPolicy().isActive()) {
            return false;
        }
        return PatternDiskApi.isEncodedPattern(stack);
    }

    /**
     * Writes one encoded pattern onto a disk, on behalf of a caller that found a free row by scanning the rows
     * this view offers - today ExtendedAE Plus's "upload pattern to a provider" button.
     *
     * <p>That button looks for an empty row in this view and then writes into it (see {@link #rebuild()}
     * for the rows it sees). The write has to land on a disk: the provider's pattern inventory is only a
     * mirror with no disk behind it, so a write landing there would be gone at the next refresh. The
     * blank pattern the upload frees is returned to the ME network, the same accounting the encoding
     * terminal applies when a player writes a disk by hand.</p>
     *
     * <p>Honoured only while {@link ExternalUploadPolicy#isActive()} answers true - i.e. only when the
     * integration that scans rows is installed - so for every other caller the take path stays the only way
     * a pattern leaves this view. This is the gate; {@link #upload} is the same write without it, for a caller
     * that holds the view already.</p>
     *
     * <p>Compatibility shim: its scope and its exit condition are documented on the extendedae_plus
     * integration.</p>
     *
     * <p>The {@code index} belongs to the caller's row scan: rows move between rebuilds and a disk-backed
     * provider decides where a pattern lands, so the index is range-checked but never used to pick a disk.</p>
     *
     * @return {@link ItemStack#EMPTY} when the pattern was taken, otherwise {@code stack} unchanged
     */
    @Override
    public ItemStack insertItem(int index, ItemStack stack, boolean simulate) {
        if (!PatternDiskApi.externalUploadPolicy().isActive()) {
            return stack;
        }
        if (index < 0 || index >= refs.length) {
            return stack; // a row this view no longer has: the caller's snapshot is stale
        }
        return upload(stack, simulate);
    }

    /**
     * Writes one encoded pattern onto the first disk that accepts it, without asking for a row first.
     *
     * <p>This is {@link PatternDiskRemoveInventory}'s half of {@link IPatternDiskUploadTarget#upload} and the
     * body {@link #insertItem} shares, so the guard order lives once: single item, a resolvable level, room
     * for the blank pattern the write frees (asked before anything is written), then the disks in slot order.
     * The policy gate is the caller's business - {@link #insertItem} applies it, this method does not.</p>
     *
     * @return {@link ItemStack#EMPTY} when a disk took it, otherwise {@code stack} unchanged
     */
    @Override
    public ItemStack upload(ItemStack stack, boolean simulate) {
        if (stack == null) {
            return ItemStack.EMPTY; // nothing to write, and returning null would break the contract above
        }
        // Encoded patterns are single items; a stack of them is not something a disk can store, and taking
        // it would drop the surplus.
        if (stack.isEmpty() || stack.getCount() != 1) {
            return stack;
        }
        var level = levelSupplier == null ? null : levelSupplier.get();
        if (level == null) {
            return stack; // not in a level yet: there is no disk state to decode a pattern against
        }
        // Fast-fail before probing every disk; PatternDiskApi.insert asks the same question for the disk
        // it tries.
        if (blankPatternSink != null && !blankPatternSink.hasRoomForBlankPatterns(1)) {
            return stack;
        }
        // The first disk that takes it wins, in slot order: a disk-backed provider decides where a pattern
        // lands, and neither door offers a way to say otherwise.
        for (int slot = 0; slot < diskInventory.size(); slot++) {
            var diskStack = diskInventory.getStackInSlot(slot);
            if (diskStack.isEmpty() || !(diskStack.getItem() instanceof IPatternDisk disk)) {
                continue;
            }
            if (!disk.canInsert(diskStack, stack, level)) {
                continue; // room, locked type and same-result exclusion all live in canInsert
            }
            if (simulate) {
                return ItemStack.EMPTY; // a disk takes it: report as if the write had landed
            }
            var updated = diskStack.copy();
            if (PatternDiskApi.insert(updated, stack, level, blankPatternSink) != ItemStack.EMPTY) {
                continue; // canInsert said yes: a refusal here means the disk changed, so keep looking
            }
            diskInventory.setItemDirect(slot, updated);
            onChange.run(); // rebuild the provider's pattern list and drop the cached view
            return ItemStack.EMPTY;
        }
        // No disk takes it: hand the pattern back so the caller reports a failure. Logged because a caller
        // that ignores the return value looks exactly like a success - and the symptom would be a pattern the
        // player cannot find anywhere: not on a disk, so not in the table, not in the drops either.
        // Only real writes are worth a line: a simulated probe asks the same question and reports the same
        // "nothing took it", and logging that would put an empty-disk machine on the log for every hover.
        if (!simulate) {
            LOGGER.warn("A pattern offered to the disk view found no disk to take it and was handed back: {}",
                    stack.getItem());
        }
        return stack;
    }

    /**
     * {@inheritDoc}
     *
     * <p>Every row of this view is a disk row, including the one row {@link #rebuild()} adds to advertise
     * free disk space - there is no host-owned row here to tell apart.</p>
     */
    @Override
    public boolean isDiskRow(int slot) {
        return slot >= 0 && slot < refs.length;
    }

    /**
     * Returns one blank pattern this view owes the ME network, logging the loss when the network will not
     * take it back.
     *
     * <p>Called by the swap restore path only. The upload path's accounting - and its equivalent log line -
     * lives in {@link PatternDiskApi#writeAndCharge}, which is where uploads are written now; nothing here
     * is reached by an upload. Restore has no pre-check because refusing to restore would lose the disk's
     * own pattern instead, which is the worse trade. Best effort by design: whatever freed the pattern is
     * already done and is not rolled back, since the caller offers no fallback destination for it.</p>
     *
     * @param diskSlot the disk involved, for the log line
     */
    private void returnBlankPattern(int diskSlot) {
        if (blankPatternSink != null && !blankPatternSink.returnBlankPatterns(1)) {
            LOGGER.warn("A blank pattern owed to the ME network could not be returned (disk slot {}); "
                    + "one blank pattern is lost", diskSlot);
        }
    }

    private DiskRef refAt(int index) {
        if (index < 0 || index >= refs.length) {
            return null;
        }
        return refs[index]; // may be null for a session-emptied row
    }

    private ItemStack getPatternAt(DiskRef ref) {
        int index = resolvePatternIndex(ref);
        if (index < 0) {
            return ItemStack.EMPTY;
        }
        var stack = diskInventory.getStackInSlot(ref.diskSlot);
        if (stack.isEmpty() || !(stack.getItem() instanceof IPatternDisk disk)) {
            return ItemStack.EMPTY;
        }
        return disk.contents(stack).patterns().get(index);
    }

    /**
     * 行 → 它在磁盘里的当前位置；找不到返回 -1。
     *
     * <p>下标还对得上时直接用它。开屏之后别处动过这张盘（编码终端写盘、管理终端取走、另一台终端取走）时，
     * 后面的样板整体前移，行里的下标就指向邻居了——旧实现把整行判空，于是"看得见的一张样板，点了没反应、
     * 也不扣账"。这里改成按内容把行找回来：内容还在、只是位置变了，就照新位置办。</p>
     *
     * <p>同一张盘里有<b>多张同款配方</b>时不猜（返回 -1）：猜错等于把玩家没点的那一张递出去，还按它的名字
     * 扣一张空白样板。这种盘让行空着，重开终端会重新扫一份新布局。</p>
     */
    private int resolvePatternIndex(DiskRef ref) {
        var stack = diskInventory.getStackInSlot(ref.diskSlot);
        if (stack.isEmpty() || !(stack.getItem() instanceof IPatternDisk disk)) {
            return -1;
        }
        var patterns = disk.contents(stack).patterns();
        if (ref.patternIndex < patterns.size()
                && ItemStack.isSameItemSameComponents(patterns.get(ref.patternIndex), ref.expected())) {
            return ref.patternIndex;
        }
        int found = -1;
        int matches = 0;
        for (int i = 0; i < patterns.size(); i++) {
            if (ItemStack.isSameItemSameComponents(patterns.get(i), ref.expected())) {
                found = i;
                matches++;
            }
        }
        return matches == 1 ? found : -1;
    }

    private void setItemDirectImpl(DiskRef ref, ItemStack stack) {
        // 磁盘样板槽仅可取出，不可放入。非空写入只能是 AE2 swap 的恢复写回：若该行刚被本视图取出
        // （lastRemoved 命中），把原样板原位插回并返还空白——swap 整体无效果；其余非空写入（如
        // 恶意携带物、非恢复写回）一律拒绝。ExtendedAE Plus 的上传是唯一的另一条写入口，走 insertItem。
        if (!stack.isEmpty()) {
            if (restoreLastRemoval(ref, stack)) {
                return; // swap 回滚成功：磁盘与视图均恢复原状
            }
            return; // 非恢复写回：拒绝
        }
        // EMPTY 清槽 = 取走：空行（占位/无样板）直接早退（防双击/陈旧行白扣）。
        if (getPatternAt(ref).isEmpty()) {
            return;
        }
        if (blankPatternSink == null || !blankPatternSink.drawBlankPatterns(1)) {
            LOGGER.info("[pat] 取走被拒：diskSlot={} idx={} 原因=扣空白失败", ref.diskSlot, ref.patternIndex);
            return;
        }
        // 缓存原样板供 swap 恢复，然后立即真删：磁盘内容移除（退行补位），视图行占位置空
        // （PAT 会话内行数冻结）。无恢复写回到达 = 一次真实的取出。
        removePatternAt(ref);
    }

    /**
     * Tries to roll back the most recent take of {@code ref} (AE2 swap restore): re-inserts the cached
     * original pattern at its original position, returns the drawn blank pattern and re-links the row.
     * Returns true when a matching take existed and was rolled back.
     */
    private boolean restoreLastRemoval(DiskRef ref, ItemStack stack) {
        var removed = lastRemoved.get(ref);
        if (removed == null || removed.stack().isEmpty()) {
            return false;
        }
        // Only a write-back of the very stack this row just gave up is a swap restore. Anything else - an entry
        // left behind by a path that never restores, or a row that merely happens to share the address after a
        // reindex - must not put a recipe back that was already taken.
        if (!ItemStack.matches(removed.stack(), stack)) {
            return false;
        }
        var diskStack = diskInventory.getStackInSlot(ref.diskSlot);
        if (diskStack.isEmpty() || !(diskStack.getItem() instanceof IPatternDisk disk)) {
            return false;
        }
        var contents = disk.contents(diskStack);
        // 恢复的样板来自该盘：类型必为磁盘锁定类型；磁盘若因删空而失去类型则退回按样板本身推断。
        String patternType = contents.type() != null ? contents.type() : inferTypeFromPattern(removed.stack());
        if (patternType == null) {
            return false;
        }
        // 插回的位置是"当时真正删掉的那个下标"，不是行里记的下标：行可能在开屏后漂移过，
        // 而磁盘自那次删除以后再没动过（swap 的两步在同一动作里），原位置就是它。
        int restoreAt = Math.min(removed.patternIndex(), contents.patterns().size());
        var restored = contents.insert(restoreAt, removed.stack(), patternType);
        if (restored == null) {
            return false; // 恢复失败（满/类型异常）：保持已删状态，不强行写回
        }
        PatternDiskComponents.write(diskStack, restored);
        diskInventory.setItemDirect(ref.diskSlot, diskStack);
        // Taking the entry shifted this disk's later rows down by one; putting it back at its original position
        // undoes that, so the rows have to come back too. This row is still null here, which is what keeps it
        // from shifting itself.
        for (int i = 0; i < refs.length; i++) {
            DiskRef other = refs[i];
            if (other != null && other.diskSlot == ref.diskSlot && other.patternIndex >= restoreAt) {
                // Same instance as before, for the reason given in reindexAfterRemoval: DiskRef equality and the
                // lastRemoved lookup are built from it.
                refs[i] = new DiskRef(ref.diskSlot, other.patternIndex + 1, other.expected());
            }
        }
        // 精确填回该行原 flat 位置（磁盘已原位恢复，其它行未动）。
        if (removed.flatIndex() >= 0 && removed.flatIndex() < refs.length && refs[removed.flatIndex()] == null) {
            refs[removed.flatIndex()] = ref;
        }
        lastRemoved.remove(ref);
        returnBlankPattern(ref.diskSlot);
        onChange.run();
        return true;
    }

    /** 从已编码样板物品本身推断磁盘类型键（ae2:crafting_pattern 等），无需 level。 */
    private static String inferTypeFromPattern(ItemStack stack) {
        var itemId = net.minecraft.core.registries.BuiltInRegistries.ITEM.getKey(stack.getItem());
        return itemId == null ? null : itemId.toString();
    }

    /**
     * Extraction with the terminal's flat index resolved to a concrete disk ref. Keeps the guard
     * semantics (blank-pattern cost, all-or-nothing).
     */
    private ItemStack extractItemImpl(DiskRef ref, int amount, boolean simulate) {
        var stack = getPatternAt(ref);
        if (stack.isEmpty() || amount <= 0) {
            return ItemStack.EMPTY;
        }
        // 磁盘样板按单张存储（count=1）；对异常 count>1 的数据拒绝部分提取，避免整行误删。
        if (stack.getCount() != 1) {
            return ItemStack.EMPTY;
        }
        int toTake = Math.min(amount, stack.getCount());
        var result = stack.copy();
        result.setCount(toTake);
        if (simulate) {
            return result;
        }
        if (blankPatternSink == null || !blankPatternSink.drawBlankPatterns(toTake)) {
            return ItemStack.EMPTY;
        }
        // SPLIT/半取路径无 swap 恢复写回；removePatternAt 仍会缓存 lastRemoved（无害残留，
        // 该行已占位置空、rebuild 时清理），磁盘即刻真删。
        removePatternAt(ref);
        // The SPLIT path never writes back, so it must not leave behind a restore entry: a later write aimed at
        // whatever row ends up at this address would otherwise resurrect this recipe and hand out a blank for a
        // take that already happened.
        lastRemoved.remove(ref);
        return result;
    }

    private void removePatternAt(DiskRef ref) {
        // 位置在动手前才定：扣空白那一步之间别处可能改过这张盘，用的还是"行指的那张样板"的当前下标。
        // 找不到就是真被删了（或盘里有多张同款、无法判断是哪一张），此时不动磁盘、也不该有扣账。
        int index = resolvePatternIndex(ref);
        if (index < 0) {
            LOGGER.info("[pat] 取走被拒：diskSlot={} idx={} 原因=样板已不在该盘", ref.diskSlot, ref.patternIndex);
            return;
        }
        var stack = diskInventory.getStackInSlot(ref.diskSlot);
        if (stack.isEmpty() || !(stack.getItem() instanceof IPatternDisk disk)) {
            return;
        }
        var contents = disk.contents(stack);
        var original = contents.patterns().get(index).copy();
        var next = contents.remove(index);
        PatternDiskComponents.write(stack, next);
        diskInventory.setItemDirect(ref.diskSlot, stack);
        // 本行置空（占位），保持 PAT 会话内行数冻结：AE2 PAT 固定每个打开会话的行数，refs 收缩
        // 会使已打开终端与服务端失同步（末尾残留幽灵行）。磁盘内容已真删并自动退行补位，
        // 下一次重建视图（重开 PAT / 新会话 rebuild 扫盘）即呈现紧凑补位布局。
        int flat = markRowEmptied(ref);
        // The entry is gone from the disk, so every later index on that same disk now addresses the next
        // recipe. Leaving the rows alone made them show - and extract - something other than the recipe the
        // row was built for, which is the worst possible failure here: the row the player sees is not the
        // row the delete lands on.
        reindexAfterRemoval(ref.diskSlot, index);
        if (flat >= 0) {
            // 记录原样板与原位置，供 AE2 swap 恢复原位插回。真实取走（无恢复写回到达）时该记录
            // 是仅占内存的无害残留，rebuild（新建视图）时统一清理。
            lastRemoved.put(ref, new RemovedRow(original, flat, index));
        }
        onChange.run();
    }

    /** Marks the terminal row holding {@code ref} as emptied without shrinking the row count.
     * Returns the row's flat index, or -1 when the row was not found. */
    private int markRowEmptied(DiskRef ref) {
        for (int i = 0; i < refs.length; i++) {
            if (ref.equals(refs[i])) {
                refs[i] = null;
                return i;
            }
        }
        return -1;
    }

    /**
     * Shifts the rows of {@code diskSlot} that sat after {@code removedIndex} down one.
     *
     * <p>Rows are addressed by their position inside the disk, and removing an entry moves everything behind it
     * up one. The row count itself stays frozen - the terminal needs that - so only the addresses change. The
     * taken row is already nulled by the caller and is skipped by that.</p>
     */
    private void reindexAfterRemoval(int diskSlot, int removedIndex) {
        for (int i = 0; i < refs.length; i++) {
            DiskRef other = refs[i];
            if (other != null && other.diskSlot == diskSlot && other.patternIndex > removedIndex) {
                // The snapshot travels with the address: the pattern behind the removed one is the same pattern,
                // it just sits one place earlier now.
                // expected stays the same instance: DiskRef equality - and with it the lastRemoved key a later
                // swap restore looks up - is built from it, so copying here would silently break that lookup.
                refs[i] = new DiskRef(diskSlot, other.patternIndex - 1, other.expected());
            }
        }
    }

    /**
     * Returns a single-slot guard wrapper for the terminal's take-path (PAT calls this via
     * {@code getSlotInv(slot)}). {@link #getStackInSlot()} re-checks blank-pattern availability before
     * handing out the pattern sample, so the AE2 PAT two-step take (getStackInSlot → setItemDirect) is
     * aborted early when the network holds no blank pattern — no item copy is emitted and the disk is
     * left untouched. The display path (direct {@link #getStackInSlot(int)}) is unaffected.
     */
    @Override
    public InternalInventory getSlotInv(int index) {
        var ref = refAt(index);
        if (ref == null) {
            return appeng.api.inventories.InternalInventory.empty();
        }
        return new SingleSlotGuard(ref);
    }

    /**
     * Single-slot guard for the PAT take-path: pre-checks blank-pattern availability before handing
     * out the pattern, and delegates mutation to the parent inventory's own guards.
     */
    private final class SingleSlotGuard implements InternalInventory {
        private final DiskRef ref;

        private SingleSlotGuard(DiskRef ref) {
            this.ref = ref;
        }

        @Override
        public int size() {
            return 1;
        }

        @Override
        public ItemStack getStackInSlot(int index) {
            if (index != 0) {
                return ItemStack.EMPTY;
            }
            // 取走路径预检：网络无空白样板时，不发物（PAT 服务端 setCarried 到空栈后自然短路）。
            // 这一步不能省：PAT 的取货是"先读后清"两步，去掉预检就会先把样板递到玩家手上、再在扣账
            // 失败时把磁盘留着——那是白拿一张的口子。静默拦会让玩家以为点了没反应，所以留一行日志。
            if (blankPatternSink == null || !blankPatternSink.hasBlankPatterns(1)) {
                LOGGER.info("[pat] 取走被拒：diskSlot={} idx={} 原因=网络无空白样板",
                        ref.diskSlot, ref.patternIndex);
                return ItemStack.EMPTY;
            }
            // 返回副本，防止调用方 mutate 磁盘内容活引用。
            return PatternDiskRemoveInventory.this.getPatternAt(ref).copy();
        }

        @Override
        public void setItemDirect(int index, ItemStack stack) {
            if (index != 0) {
                return;
            }
            PatternDiskRemoveInventory.this.setItemDirectImpl(ref, stack);
        }

        @Override
        public boolean isItemValid(int slot, ItemStack stack) {
            return false;
        }

        @Override
        public ItemStack extractItem(int index, int amount, boolean simulate) {
            if (index != 0) {
                return ItemStack.EMPTY;
            }
            return PatternDiskRemoveInventory.this.extractItemImpl(ref, amount, simulate);
        }
    }

    private record RemovedRow(ItemStack stack, int flatIndex, int patternIndex) {
    }

    private record DiskRef(int diskSlot, int patternIndex, ItemStack expected) {
    }
}
