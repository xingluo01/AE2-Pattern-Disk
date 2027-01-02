package io.github.lounode.ae2pattern.common.logic;

import java.util.List;
import java.util.function.BooleanSupplier;
import java.util.function.Supplier;

import org.jetbrains.annotations.Nullable;

import net.minecraft.core.HolderLookup;
import net.minecraft.core.component.DataComponentMap;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.component.ItemContainerContents;
import net.minecraft.world.level.Level;

import appeng.api.ids.AEComponents;
import appeng.api.inventories.InternalInventory;
import appeng.api.networking.IGrid;
import appeng.api.networking.IManagedGridNode;
import appeng.api.networking.security.IActionHost;
import appeng.util.inv.AppEngInternalInventory;
import appeng.util.inv.InternalInventoryHost;

import io.github.lounode.ae2pattern.api.BlankPatternSink;
import io.github.lounode.ae2pattern.api.IPatternDisk;
import io.github.lounode.ae2pattern.api.NetworkBlankPatternSink;
import io.github.lounode.ae2pattern.api.PatternDiskApi;

/**
 * 一台「拿样板磁盘当样板栏」的宿主要重复的那几件事，收在一个对象里。
 *
 * <p>
 * 具体是五条语义，每条都容易漏、漏了就是复制或吞样板：磁盘栏与它的 NBT（键 {@code disks}）、空白样板的网络
 * 记账、磁盘一变就重建样板列表、拆机掉落只掉磁盘、内存卡导入导出把样板段摘掉并按空白样板对账。
 * 四份手抄的宿主（供应器方块/面板、自装配供应器方块/面板）原来各写一遍；现在只有这里一份。
 * </p>
 *
 * <p>
 * <b>为什么是组合而不是基类。</b>方块与面板的父类不同（{@code PatternProviderBlockEntity} 对 {@code AEBasePart}），
 * 把两者硬塞进一条继承链只能得到一个什么都认的壳子。这里只认宿主提供的四个回调（节点、世界、保存、侧别）与一个
 * 逻辑解析器，宿主自己保留继承关系与生命周期。批处理装配室不走这条组合：它的样板来自自己的配方池，没有镜像栏，
 * 两边共用的只有终端视图本身。
 * </p>
 *
 * <p>
 * <b>磁盘变更的通知链。</b>本类就是磁盘栏的 {@link InternalInventoryHost}：{@code AppEngInternalInventory} 的每次
 * 真实改动都会走到 {@link #onChangeInventory}，那里重建样板列表并让宿主保存。宿主因此不需要再判「通知的是不是磁盘栏」
 * ——那个判定也在这一处。
 * </p>
 */
public final class DiskHostSupport implements InternalInventoryHost {

    /** 磁盘栏在方块实体/部件 NBT 里的键。改它等于让老存档丢盘，别改。 */
    public static final String NBT_DISKS = "disks";

    /**
     * 宿主需要交出来的最小面。四样都是宿主本来就有的能力，本类不反过来持有宿主类型。
     */
    public interface Host extends IActionHost {
        IManagedGridNode getMainNode();

        @Nullable
        Level getLevel();

        void saveChanges();

        boolean isClientSide();
    }

    /** 网络空白样板记账取网格的入口；构造期不调用，等宿主初始化完成后才解析。 */
    private final Supplier<IGrid> gridSupplier;
    /** 发生网络记账时的可操作节点宿主。 */
    private final IActionHost actionHost;
    /** 宿主所在世界；未放置/已移除时为 null。 */
    private final Supplier<Level> levelSupplier;
    /** 让宿主把改动落盘/标脏。 */
    private final Runnable saveChanges;
    /** 宿主是否处于客户端。 */
    private final BooleanSupplier clientSide;
    /**
     * 延迟解析宿主那份逻辑：方块实体的 {@code createLogic()} 由父构造调用，那时宿主的字段（含本对象）还没赋值，
     * 所以这里只能存一个「到用的时候再问」的入口，构造期不调用。
     */
    private final Supplier<? extends PatternsFromDisks> logicSupplier;
    private final GuardedDiskInventory diskInventory;
    /** 宿主所在网络的空白样板记账：取走扣账、写盘退还、结清抵债都走它。 */
    private final BlankPatternSink blankPatternSink;
    /**
     * 给"找空行再写"的外部上传器留的那一格。格子恒空（读不到任何虚拟样板），只接写，写进去就落到盘上。
     * 没人注册上传策略时大小为 0，等于没有这栏。
     */
    private final UploadRow uploadRow = new UploadRow();

    /**
     * 批处理中为真：这段时间内磁盘栏的逐槽通知不重建样板列表、也不让宿主落盘，由批处理入口在末尾统一重建一次。
     *
     * <p>
     * 两个入口需要它：读存档（AE2 的 {@code readFromNBT} 逐槽写回——不屏住就是每读一槽做一次 9216 槽的全量重建）
     * 与清空（{@link #clearDisks()}）。中间态从来没意义：两者都只关心终态。
     * </p>
     *
     * <p>
     * 屏住期间也不发 {@code saveChanges()}：这两个入口都不需要落盘（一个是刚读完存档，一个是方块/部件即将被移除）。
     * 若日后把 {@link #clearDisks()} 用在活体机器上，得在它末尾补一次保存。
     * </p>
     */
    private boolean suppressRefresh;

    /**
     * @param host           宿主，提供节点、世界、保存与侧别
     * @param logicSupplier  解析宿主当前的供应器逻辑；构造期不会被调用，可以安全地读尚未初始化的字段
     * @param diskSlots      磁盘槽数
     */
    public DiskHostSupport(Host host, Supplier<? extends PatternsFromDisks> logicSupplier, int diskSlots) {
        this(() -> {
            var node = host.getMainNode();
            return node == null ? null : node.getGrid();
        }, host, host::getLevel, host::saveChanges, host::isClientSide, logicSupplier, diskSlots);
    }

    /**
     * 不持有 {@link IManagedGridNode} 的宿主用的构造器（例如矩阵样板仓：网格由矩阵端口提供）。
     */
    public DiskHostSupport(Supplier<IGrid> gridSupplier, IActionHost actionHost, Supplier<Level> levelSupplier,
            Runnable saveChanges, BooleanSupplier clientSide, Supplier<? extends PatternsFromDisks> logicSupplier,
            int diskSlots) {
        this.gridSupplier = gridSupplier;
        this.actionHost = actionHost;
        this.levelSupplier = levelSupplier;
        this.saveChanges = saveChanges;
        this.clientSide = clientSide;
        this.logicSupplier = logicSupplier;
        this.diskInventory = new GuardedDiskInventory(diskSlots);
        // 网络每问一次再解析：机器离网（没频道、区块卸载）时它答"拿不出"，而不是拿着一张过期的网。
        this.blankPatternSink = new NetworkBlankPatternSink(gridSupplier, actionHost);
    }

    // ---- 磁盘栏 --------------------------------------------------------------

    /** @return 磁盘槽库存；只有这些槽里的 {@code PatternDiskItem} 是本模组认的样板来源 */
    public AppEngInternalInventory getDiskInventory() {
        return diskInventory;
    }

    /**
     * 样板访问终端读的那份视图。
     *
     * <p><b>虚拟样板不进任何外来终端。</b>这里交出去的不是盘上的样板，而是一格"上传落点"：格子永远是空的
     * （读不到任何虚拟样板，也取不走），只接写，写进来就落到盘上、照常扣空白样板或抵债。它的存在只为
     * 一类客人：靠"先找一个空行、再往里写"完成上传的外部设备（EAE+ 的供应器侧上传就是这条）。没人注册
     * 上传策略时 {@link UploadRow#size()} 为 0，整栏是空的，等于彻底不露面。</p>
     */
    public InternalInventory getTerminalPatternInventory() {
        return uploadRow;
    }

    // ---- 刷新 ----------------------------------------------------------------

    public void refreshFromDisks() {
        refreshFromDisks(false);
    }

    /**
     * @param force 磁盘没动也强制重建——内存卡导入会改写镜像而磁盘原地不动，状态比较看不出这一点
     */
    public void refreshFromDisks(boolean force) {
        var logic = logic();
        if (logic != null) {
            logic.refreshPatternsFromDisks(force);
        }
    }

    /**
     * 清空镜像样板栏而不触发逐槽通知。调用方只要空终态：掉落前要先空（否则 AE2 会把镜像当真实内容掉出来），
     * 导入前也要先空（随后强制重建）。
     */
    public void clearMirror() {
        var logic = logic();
        if (logic != null) {
            logic.clearMirror();
        }
    }

    /** 把一张编码好的样板落到最合适的磁盘上：已锁定同类型的盘优先，其次未定型盘。 */
    public boolean insertPattern(ItemStack pattern) {
        return land(pattern, false);
    }

    /** 只试算这张样板能不能落到某张磁盘上，不扣空白样板也不改盘。 */
    public boolean canAcceptPattern(ItemStack pattern) {
        return land(pattern, true);
    }

    /** 是否存在已锁定为这份样板类型、且当前收得下它的磁盘。 */
    public boolean canAcceptMatchingType(ItemStack pattern) {
        return findDiskSlot(pattern, true) >= 0;
    }

    /**
     * 给矩阵样板迁移用：把样板直接写入最合适的盘，不向网络扣空白样板（样板物品来自迁移来源）。
     *
     * @return 未能落下时返回原栈；落下时返回余量（单张样板即空栈）
     */
    public ItemStack insertMigrationPattern(ItemStack pattern, boolean simulate) {
        if (pattern == null || pattern.isEmpty() || pattern.getCount() != 1) {
            return pattern;
        }
        int slot = findDiskSlot(pattern, false);
        if (slot < 0) {
            return pattern;
        }
        if (simulate) {
            return ItemStack.EMPTY;
        }
        var level = levelSupplier.get();
        if (level == null) {
            return pattern;
        }
        var updated = diskInventory.getStackInSlot(slot).copy();
        var remainder = PatternDiskApi.insert(updated, pattern, level, null);
        if (remainder != ItemStack.EMPTY) {
            return pattern;
        }
        diskInventory.setItemDirect(slot, updated);
        return ItemStack.EMPTY;
    }

    /** 写入/试算共用的目标选择：同类型锁定盘优先，其次未定型盘；都不行返回 -1。 */
    private int findDiskSlot(ItemStack pattern, boolean requireLockedType) {
        var level = levelSupplier.get();
        if (level == null || pattern == null || pattern.isEmpty() || pattern.getCount() != 1) {
            return -1;
        }
        int emptySlot = -1;
        for (int slot = 0; slot < diskInventory.size(); slot++) {
            var stack = diskInventory.getStackInSlot(slot);
            if (!(stack.getItem() instanceof IPatternDisk)) {
                continue;
            }
            var contents = PatternDiskApi.contents(stack);
            if (contents == null || contents.isFull()) {
                continue;
            }
            if (!PatternDiskApi.canAccept(stack, pattern, level)) {
                continue;
            }
            if (contents.type() != null) {
                // canAccept 已保证锁定类型与样板一致，直接作为最高优先级目标。
                return slot;
            }
            if (!requireLockedType && emptySlot < 0) {
                emptySlot = slot;
            }
        }
        return requireLockedType ? -1 : emptySlot;
    }

    // ---- 掉落、清空与存档 -----------------------------------------------------

    /** 把磁盘槽里的盘逐个交给掉落表；镜像不在这里掉，调用方清完镜像再走 AE2 的 {@code addDrops}。 */
    public void collectDiskDrops(List<ItemStack> drops) {
        for (int slot = 0; slot < diskInventory.size(); slot++) {
            var stack = diskInventory.getStackInSlot(slot);
            if (!stack.isEmpty()) {
                drops.add(stack);
            }
        }
    }

    /**
     * 清空磁盘栏，只重建一次样板列表。宿主自己的 {@code clearContent()} 里调它。
     *
     * <p>末尾的刷新带 {@code force}：清空后的槽位是「全空」而快照可能也已经是全空，非强制刷新会把这一次重建
     * 当成「没变」跳掉，镜像就留在原样。触不到这条路径（能写镜像的口子已经封了）不代表可以写错。</p>
     */
    public void clearDisks() {
        var previous = suppressRefresh;
        suppressRefresh = true;
        try {
            diskInventory.clear();
        } finally {
            suppressRefresh = previous;
        }
        refreshFromDisks(true);
    }

    public void save(CompoundTag tag, HolderLookup.Provider registries) {
        diskInventory.writeToNBT(tag, NBT_DISKS, registries);
    }

    /** 读盘并重建样板列表。读期间的逐槽通知被 {@link #suppressRefresh} 屏住，末尾统一重建一次。 */
    public void load(CompoundTag tag, HolderLookup.Provider registries) {
        var previous = suppressRefresh;
        suppressRefresh = true;
        try {
            diskInventory.readFromNBT(tag, NBT_DISKS, registries);
        } finally {
            suppressRefresh = previous;
        }
        refreshFromDisks();
    }

    /**
     * 把内存卡里的样板段摘掉。旧版本、或 AE2 自己的供应器写出来的卡仍带着样板，导入时那些会被当作真实内容、
     * 为磁盘上已有的配方扣空白样板，然后在下次刷新时被丢掉。
     */
    public static DataComponentMap withoutPatterns(DataComponentMap input) {
        var sanitized = DataComponentMap.builder().addAll(input);
        sanitized.set(AEComponents.EXPORTED_PATTERNS, ItemContainerContents.EMPTY);
        return sanitized.build();
    }

    // ---- InternalInventoryHost（磁盘栏的通知都到这里） -------------------------

    @Override
    public void onChangeInventory(AppEngInternalInventory inv, int slot) {
        if (inv != diskInventory || suppressRefresh) {
            return;
        }
        // 磁盘槽内容变化（含终端取出真删、编码终端写盘、取盘/换盘、加载）：磁盘已是最终状态，
        // 重建样板列表并让宿主落盘。
        refreshFromDisks();
        saveChanges.run();
    }

    @Override
    public void saveChangedInventory(AppEngInternalInventory inv) {
        saveChanges.run();
    }

    @Override
    public boolean isClientSide() {
        return clientSide.getAsBoolean();
    }

    // ---- 欠账 ----------------------------------------------------------------

    /**
     * 磁盘栏里有没有欠着空白样板的盘。
     *
     * <p>有就收回整栏的存储接口：{@link GuardedDiskInventory} 不取不放。债挂在盘上，盘一离开槽位就再也找不回来，
     * 所以拦住的最小单位不是"那一格"，而是这台容器——留一格能拿，就等于留了一条"把债搬走"的路。</p>
     */
    public boolean isIndebted() {
        for (int slot = 0; slot < diskInventory.size(); slot++) {
            if (PatternDiskApi.isIndebted(diskInventory.getStackInSlot(slot))) {
                return true;
            }
        }
        return false;
    }

    /** @return 全盘加起来还能再装几张样板（欠账已经从各盘的上限里扣掉） */
    public int freeCapacity() {
        int free = 0;
        for (int slot = 0; slot < diskInventory.size(); slot++) {
            var contents = PatternDiskApi.contents(diskInventory.getStackInSlot(slot));
            if (contents != null) {
                free += contents.effectiveCapacity() - contents.patterns().size();
            }
        }
        return Math.max(0, free);
    }

    /**
     * 从网络补扣欠账：槽里每张欠着空白样板的盘，还一张。返回这次一共结清了几张。
     *
     * <p>这是债唯一的"自然消失"途径，由宿主按秒调用：方块形态在自己的服务端 tick 里，面板形态在
     * {@code pumpLogic} 里，闪电科技与批处理装配室在各自的 ticker 里。网络里没有空白样板时什么都不做，
     * 债继续挂在那张盘上、继续占它的上限。</p>
     */
    public int settleDebt() {
        return settleDebt(diskInventory, blankPatternSink);
    }

    /**
     * 从 {@code sink} 逐张补扣 {@code disks} 里每张欠着空白样板的盘，返回这次一共结清了几张。
     *
     * <p>结清规则只有这一份。持盘的宿主 tick 各不相同——方块与面板各有一处，闪电科技的两种挂在它自己的
     * 静态 ticker 上，批处理装配室挂在自己的网格 tick 上——谁有 tick 谁按秒调一次，别处不要再写一遍。</p>
     */
    public static int settleDebt(InternalInventory disks, BlankPatternSink sink) {
        int settled = 0;
        for (int slot = 0; slot < disks.size(); slot++) {
            var stack = disks.getStackInSlot(slot);
            if (stack.isEmpty() || !(stack.getItem() instanceof IPatternDisk disk)) {
                continue;
            }
            var contents = disk.contents(stack);
            if (contents.debt() <= 0) {
                continue;
            }
            // 一张一张走：网络只收得下一部分时，结清多少算多少。
            var before = contents;
            while (contents.debt() > 0) {
                if (!sink.drawBlankPatterns(1)) {
                    break;
                }
                contents = contents.repayOne();
                settled++;
            }
            if (contents == before) {
                // 一张都没扣到：盘一个字节都不动。以前这里是照写不误，结果是"欠着账、网络又没空白"的机器
                // 每秒重写一次磁盘栏 → 每秒一次全量重建 + 落盘，账面没变、开销一直在。
                continue;
            }
            var updated = stack.copy();
            updated.set(io.github.lounode.ae2pattern.AEPatternRegistries.DISK_CONTENTS.get(), contents);
            disks.setItemDirect(slot, updated);
        }
        return settled;
    }

    // ---- 内部 ------------------------------------------------------------------

    private @Nullable PatternsFromDisks logic() {
        return logicSupplier.get();
    }

    /**
     * 磁盘栏：欠着账的容器整栏不取不放。
     *
     * <p>为什么挡在这一层：槽位的 {@code mayPickup}/{@code remove}、漏斗与管道的能力都落到
     * {@code extractItem}，一处就覆盖了菜单、Shift 快移和自动化；{@code insertItem} 同理挡住换盘与塞备用盘。
     * 内部路径（结清抵债、写档读档）走 {@link #setItemDirect}，不受影响。</p>
     */
    private final class GuardedDiskInventory extends AppEngInternalInventory {

        private GuardedDiskInventory(int slots) {
            super(DiskHostSupport.this, slots);
        }

        @Override
        public ItemStack extractItem(int slot, int amount, boolean simulate) {
            // 欠账的容器整栏不取。挡在这一层是因为槽位的 mayPickup/remove、Shift 快移、漏斗与管道最终都落到
            // 这个方法；内部路径（结清抵债、写档读档）走 setItemDirect，不受影响。
            if (isIndebted()) {
                return ItemStack.EMPTY;
            }
            return super.extractItem(slot, amount, simulate);
        }

        @Override
        public ItemStack insertItem(int slot, ItemStack stack, boolean simulate) {
            // 同理，欠账的容器也不收：换盘、塞备用盘这些动作等债结清再说。
            if (isIndebted()) {
                return stack;
            }
            return super.insertItem(slot, stack, simulate);
        }
    }

    /**
     * 样板访问终端能看到的那一栏：0 或 1 格，且那一格永远是空的。
     *
     * <p>为什么只给空行：外部上传器（EAE+）的工作方式是"在供应器的样板栏里找一个空行，把编好的样板写进去"。
     * 给它一个空行，它就照常工作；而空行不携带任何盘上样板，读不到、取不走，所以"虚拟样板不对外显示"这条
     * 没有被破。广告与否由 {@link PatternDiskApi#uploadPolicy()} 决定，没人注册上传器时这一栏大小为 0。</p>
     */
    private final class UploadRow implements io.github.lounode.ae2pattern.api.IPatternDiskUploadTarget {

        private static final int THE_ROW = 0;

        @Override
        public int size() {
            return advertisesRow() ? 1 : 0;
        }

        @Override
        public ItemStack getStackInSlot(int slot) {
            // 恒空：这一格是落点，不是盘上样板的窗口。
            return ItemStack.EMPTY;
        }

        @Override
        public void setItemDirect(int slot, ItemStack stack) {
            // 样板访问终端的换手（curried click）走这条路：写进来就照常落到盘上，写空则什么都不做。
            if (stack != null && !stack.isEmpty()) {
                insertItem(slot, stack, false);
            }
        }

        @Override
        public ItemStack extractItem(int slot, int amount, boolean simulate) {
            return ItemStack.EMPTY;
        }

        @Override
        public ItemStack insertItem(int slot, ItemStack stack, boolean simulate) {
            return land(stack, simulate) ? ItemStack.EMPTY : stack;
        }

        @Override
        public ItemStack upload(ItemStack pattern, boolean simulate) {
            return land(pattern, simulate) ? ItemStack.EMPTY : pattern;
        }

        @Override
        public boolean isDiskRow(int slot) {
            return slot == THE_ROW && advertisesRow();
        }
    }

    private boolean advertisesRow() {
        return PatternDiskApi.uploadPolicy().wantsFreeRow(levelSupplier.get() != null, freeCapacity());
    }

    /**
     * 把外部上传器写来的样板落到最合适的盘上：先找已锁定同类型的盘，再找未定型盘。
     *
     * @return 是否已经落下（{@code simulate} 时只回答"能不能落下"，不动盘）
     */
    private boolean land(ItemStack pattern, boolean simulate) {
        var level = levelSupplier.get();
        if (level == null || pattern == null || pattern.isEmpty() || pattern.getCount() != 1) {
            return false;
        }
        int slot = findDiskSlot(pattern, false);
        if (slot < 0) {
            return false;
        }
        if (simulate) {
            return true;
        }
        var stack = diskInventory.getStackInSlot(slot);
        var updated = stack.copy();
        // 扣账/抵债走同一个 API：写盘省下的空白先抵这张盘自己的债，剩下的才向网络要。
        if (io.github.lounode.ae2pattern.api.VirtualPatternAccess.write(updated, pattern, level,
                blankPatternSink) == ItemStack.EMPTY) {
            diskInventory.setItemDirect(slot, updated);
            return true;
        }
        return false;
    }
}
