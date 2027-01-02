package io.github.lounode.ae2pattern.api;

import java.util.ArrayList;
import java.util.Collections;
import java.util.HashSet;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Set;
import java.util.function.Supplier;

import org.jetbrains.annotations.ApiStatus;
import org.jetbrains.annotations.Nullable;

import net.minecraft.core.BlockPos;
import net.minecraft.core.component.DataComponentType;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;

import appeng.api.crafting.IPatternDetails;
import appeng.api.inventories.InternalInventory;
import appeng.api.networking.IGrid;
import appeng.api.networking.security.IActionHost;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * Public entry points for addons that <em>carry</em> pattern disks or <em>serve</em> the patterns stored
 * on them.
 *
 * <p>Everything reachable from this class is stable surface: the methods here, together with every type that
 * appears in their signatures <em>or in this class's body</em>, change only with {@link #API_VERSION} - which
 * an addon can assert once during its own setup, to fail loudly rather than misbehave quietly.</p>
 *
 * <h2>What an addon usually needs</h2>
 *
 * <ul>
 *   <li><b>Reading a disk.</b> {@link #contents(ItemStack)} says what one holds without naming the
 *       disk's item class, so a slot filter can keep a stack opaque and still ask. {@link #isPatternDisk}
 *       answers the same question without exposing the class at all.</li>
 *   <li><b>Decoding what is on a disk.</b> {@link #contents(ItemStack)} returns encoded pattern stacks;
 *       {@link #decodePattern} turns one into its inputs, outputs and how it is performed, and
 *       {@link #patternType} names the pattern's kind. Reading a disk and understanding a pattern on it
 *       are separate questions, and this is the second one. When walking a whole disk - repeatedly, or in
 *       a per-tick path - use {@link #decodePatterns}, which memoizes per contents snapshot.</li>
 *   <li><b>Checking a write before offering it.</b> {@link #canAccept} folds capacity, the disk's locked
 *       type and the same-result exclusion into one answer, so it never disagrees with a real write.</li>
 *   <li><b>Writing a pattern to a disk.</b> {@link #insert} is the counterpart of {@link #canAccept}: a
 *       caller told yes writes here and gets the same answer, plus whatever the disk refused. Writing owes
 *       the ME network a blank pattern, which is what {@link BlankPatternSink} accounts for; pass
 *       {@code null} when the caller has no network to charge. 欠着账的盘写入时不问网络：省下的那张先抵自己欠的账
 *       （见 {@link #isIndebted}），抵完仍有欠账就继续欠着，不会再向网络多要一张。 {@link #removeAt} is the removal half, and
 *       leaves the accounting to the caller.</li>
 *   <li><b>虚拟样板（推荐入口）。</b> {@link VirtualPatternAccess} 是读写"盘上样板"的唯一入口：它自己判欠账与
 *       闸口自己记账，调用方不必知道债务细节。本模组自己的宿主对外只交出一格恒空的上传落点
 *       （{@link #uploadTarget}），不把盘上样板交给任何外来终端——需要适配的设备应改调
 *       {@code VirtualPatternAccess}，而不是自建视图。终端视图这条路（{@link #terminalView}）仍为二进制兼容留着，
 *       给按 12 版及更早编译的附属用（NEO ECO 就是其中之一），本模组已不再把它的行交给 AE2。</li>
 *   <li><b>记账到网络。</b> {@link #blankPatternSink} 给出一个挂在宿主所在网络上的 {@link BlankPatternSink}，
 *       自建宿主与外部适配都能用它完成 {@link #insert} / {@link VirtualPatternAccess} 的空白样板记账。</li>
 *   <li><b>Listing the disks on a grid.</b> {@link #diskHosts} is the same set the encoding and management
 *       terminals build their lists from.</li>
 *   <li><b>Holding a slot as a disk.</b> {@link IPatternDisk} is the same questions as
 *       {@link #contents}/{@link #canAccept}/{@link #insert}/{@link #removeAt}, as an interface - for a
 *       caller that must keep a disk-typed reference without naming the item. Implementing it does
 *       <em>not</em> by itself make an item fit this mod's disk slots; only this mod's own disk item does.</li>
 *   <li><b>Letting players write to those disks.</b> {@link #registerDiskHost} hands this mod's disk
 *       encoding terminal the machines to list, so their disks can be encoded into from there.</li>
 * </ul>
 *
 * <p>{@link ExternalUploadPolicy} is not in that list on purpose: it exists for the integrations shipped
 * with this mod, and installing one from outside would switch the upload gate for everyone.</p>
 */
public final class PatternDiskApi {

    /**
     * Version of this entry point. It changes whenever a signature reachable from this class changes, and
     * also when one is added - so an addon should assert {@code API_VERSION >= <the version it was built
     * against>} rather than equality, or a merely additive release would refuse to start.
     *
     * <p>2 added {@link #diskHosts(IGrid)}.</p>
     *
     * <p>3 added {@link IPatternDisk} and {@link ExternalUploadPolicy}, and moved
     * {@link PatternDiskContents} and the disk views into this package - the old {@code common.pattern}
     * locations are gone, so a 2-era consumer must follow the move even though {@code API_VERSION} still
     * comparing {@code >=} would let it start.</p>
     *
     * <p>4 added the decode entry points - {@link #decodePattern}, {@link #patternType} in both overloads,
     * {@link #isBlankPattern} and {@link #isEncodedPattern} - and moved {@code PatternClassifier} into
     * this package to back them. Its members outside this class are not versioned surface; reach the
     * decode through here.</p>
     *
     * <p>5 added {@link #decodePatterns}, the memoized form of {@link #decodePattern}.</p>
     *
     * <p>6 added the write half - {@link #insert} and the {@link BlankPatternSink} it charges - so a caller
     * that was told {@link #canAccept} can do the write instead of reaching past the api for it. Also in 6,
     * this mod's own provider view answers {@code isItemValid} consistently with its write path rather than
     * always refusing.</p>
     *
     * <p>7 added {@link #removeAt}, the removal half of a write, and the same method on {@link IPatternDisk}.</p>
     *
     * <p>8 added the host view - a host's own rows composed with its disks' rows - so a host that keeps both
     * does not have to route between them itself. 13 removed it again: a disk-backed host now hands out one
     * empty upload row instead of its patterns, so there is nothing left to compose.</p>
     *
     * <p>9 added {@link #maxPatterns}, so a host's capacity can be measured from the disks it actually
     * holds instead of assumed from a constant.</p>
     *
     * <p>10 added {@link IPatternDiskUploadTarget} and {@link #uploadTarget}, the write door for a terminal
     * that shows this mod's disks: a pattern is written onto a disk behind the view, not onto the derived copy
     * the terminal reads. The write itself is the one {@link #insert} already performs, so no rule was
     * duplicated to open it.</p>
     *
     * <p>11 把"网络没有空白样板就拒绝取走"改成欠账：取走一张照样交出去，账记在盘上（{@link #debt}），
     * 盘的上限随债缩小（{@link PatternDiskContents#effectiveCapacity()}）。虚拟样板的取走/写回/搬运收进
     * {@link VirtualPatternAccess}，自建终端与适配设备共用同一份规则。</p>
     *
     * <p>12 added {@link #uploadPolicy}, {@link #supportsTerminalUpload}, {@link #isTerminalDiskRow} and
     * {@link #uploadToTerminalDisks}, the PR #7 upload surface rebuilt on {@code VirtualPatternAccess}.</p>
     *
     * <p>13 removed {@code terminalView} and the three view classes behind it ({@code PatternDiskTerminalView},
     * {@code PatternDiskRemoveInventory}, {@code PatternDiskHostView}) - they expanded disk slots into rows of
     * patterns, which is exactly what no longer reaches a terminal - and added {@link #blankPatternSink} plus
     * {@link NetworkBlankPatternSink}, the accounting half those classes were also carrying.</p>
     *
     * <p>14 给 {@link #removeAt} 改了语义：以前只删不记账，配上 {@link VirtualPatternAccess#patterns} 取副本
     * 就能不付一张空白样板拿到样板；现在删除即"取走"，记成盘上的债（上限随之缩小、容器随之收回存储接口）。
     * 要按正规顺序付账取走，用 {@link VirtualPatternAccess#take}。</p>
     *
     * <p>15 把 13 删掉的 {@link #terminalView} 与它背后的三个视图类（{@link PatternDiskTerminalView}、
     * {@link PatternDiskRemoveInventory}、{@link PatternDiskHostView}）原样放了回来。13 那一步是错的：附属并不
     * 按 {@code API_VERSION} 判断兼容，而是按方法名与参数个数探测，缺一个 {@code terminalView} 就整套集成下线
     * （NEO ECO AE Extension 21.3.0 正是如此，结果它两台持盘机器连样板磁盘都收不进去）。这三个类自 11 起就
     * 只是二进制兼容面，本模组自己的宿主不再用它们。</p>
     */
    public static final int API_VERSION = 15;

    /**
     * @param terminalInventory a host's terminal pattern inventory - what a host returns from
     *                          {@code getTerminalPatternInventory()}, which for this mod's own hosts is the
     *                          single empty upload row
     * @return that same inventory as an upload target, or {@code null} when nothing behind it answers
     *         {@link IPatternDiskUploadTarget} - i.e. there are no disks whose rows a write could land on
     */
    @Nullable
    public static IPatternDiskUploadTarget uploadTarget(@Nullable InternalInventory terminalInventory) {
        return terminalInventory instanceof IPatternDiskUploadTarget target ? target : null;
    }

    /**
     * 判断这份终端库存是不是本模组的"可写盘"视图（空盘也算）。
     *
     * <p>终端侧要区分"这栏背后有盘、可以上传"与"这栏只是个普通样板栏"时问这一个方法，不要自己按类型猜。
     * 空槽也回答 {@code true}——一格空的落点正是上传器要找的东西。</p>
     */
    public static boolean supportsTerminalUpload(@Nullable InternalInventory terminalInventory) {
        return uploadTarget(terminalInventory) != null;
    }

    /**
     * @return {@code terminalInventory} 的第 {@code slot} 行背后是不是盘。视图为上传留的那一格空行也算盘行
     */
    public static boolean isTerminalDiskRow(@Nullable InternalInventory terminalInventory, int slot) {
        var target = uploadTarget(terminalInventory);
        return target != null && target.isDiskRow(slot);
    }

    /**
     * 把一张编码样板写进 {@code terminalInventory} 背后的第一张收得下它的盘。
     *
     * <p>这是 PR #7 那个"终端上传到盘"接口在新实现下的落地：与玩家手动写盘同一套规则（容量、类型锁、同结果
     * 排重、扣空白/抵债），调用方不需要先找空行，也不需要知道盘在哪。没有可写视图时原样返回 {@code pattern}。</p>
     *
     * @return 没被收下的样板；{@link ItemStack#EMPTY} 表示已经落下
     */
    public static ItemStack uploadToTerminalDisks(@Nullable InternalInventory terminalInventory, ItemStack pattern,
            boolean simulate) {
        var target = uploadTarget(terminalInventory);
        return target == null ? pattern : target.upload(pattern, simulate);
    }

    private static final Logger LOGGER = LoggerFactory.getLogger("ae2_pattern_disk.api");

    private PatternDiskApi() {
    }

    /**
     * @return whether {@code stack} is a pattern disk, without exposing its item class. This asks whether the
     *         item implements {@link IPatternDisk}, which today only this mod's own disk item does - it is not
     *         the same question as "does this fit this mod's disk slots", which the slot filters answer by
     *         naming that item directly
     */
    public static boolean isPatternDisk(ItemStack stack) {
        return stack != null && !stack.isEmpty() && stack.getItem() instanceof IPatternDisk;
    }

    /**
     * <p>The pattern stacks inside the returned value are the live ones held by the disk: read them, but
     * do not modify them in place - writes belong to the disk's own insert path.</p>
     *
     * @return what {@code stack} holds, or {@code null} when it is not a pattern disk - a disk that
     *         holds nothing still answers, with an untyped empty set of its own capacity
     */
    @Nullable
    public static PatternDiskContents contents(ItemStack stack) {
        if (stack == null || stack.isEmpty() || !(stack.getItem() instanceof IPatternDisk disk)) {
            return null;
        }
        return disk.contents(stack);
    }

    /**
     * @return 这张盘欠 ME 网络的空白样板张数；不是样板盘、或没欠账时返回 0。见
     *         {@link PatternDiskContents#debt()}
     */
    public static int debt(ItemStack stack) {
        var contents = contents(stack);
        return contents == null ? 0 : contents.debt();
    }

    /**
     * 这张盘欠着账：它不能再被搬动、也不能被取出（欠账跟着盘走，盘一离开槽位就收不回来了）。
     *
     * <p>欠账的盘所在的容器同时会收回自己的存储接口：整栏不取不放，直到债结清。这一条比"只挡欠账那一格"
     * 更狠，换来的是没有绕过的余地——绕过这一格没有额外收益，容器整体都动不了。</p>
     */
    public static boolean isIndebted(ItemStack stack) {
        return debt(stack) > 0;
    }


    /**
     * @return whether the disk would accept {@code pattern} right now. Room, the disk's locked type and
     *         the same-result exclusion all live in this answer, so it never disagrees with a write.
     */
    public static boolean canAccept(ItemStack disk, ItemStack pattern, Level level) {
        return disk != null && !disk.isEmpty() && disk.getItem() instanceof IPatternDisk item
                && item.canInsert(disk, pattern, level);
    }

    /**
     * Writes one encoded pattern onto {@code disk}, reporting what the disk did not take. This is the
     * write half of the api and the counterpart of {@link #canAccept}: a caller told "yes" writes here and
     * gets the same answer. The disk is mutated in place, as any other {@code ItemStack} write.
     *
     * <p>Writing onto a disk owes the ME network one blank pattern back. Pass a {@link BlankPatternSink} to
     * have that accounted for, or {@code null} when the caller has no network to charge - the write is then
     * purely the disk's business. The sink is asked <em>before</em> anything is written, so a network that
     * cannot take a blank pattern back fails this with {@code pattern} still in the caller's hands.</p>
     *
     * <p>This does not look at {@link #setExternalUploadPolicy}: that policy guards this mod's own provider
     * view, which only serves the uploader it was built for. A machine from another mod keeps its own disks
     * in its own slots and writes through here directly.</p>
     *
     * @param disk    the disk to write to, mutated in place on success
     * @param pattern the encoded pattern to write; a stack of more than one is refused, not trimmed
     * @param level   the level to resolve items in; {@code null} refuses the write rather than guessing
     * @param sink    the ME network to charge one blank pattern, or {@code null} to charge nobody
     * @return {@link ItemStack#EMPTY} when the pattern landed, otherwise {@code pattern} unchanged - so test
     *         with {@code == ItemStack#EMPTY} rather than null, and never pass an empty stack as
     *         {@code pattern}, which would be reported as a successful write
     */
    public static ItemStack insert(ItemStack disk, ItemStack pattern, Level level, @Nullable BlankPatternSink sink) {
        if (pattern == null) {
            return ItemStack.EMPTY; // nothing to write, and returning null would break the contract below
        }
        return writeAndCharge(disk, pattern, level, sink) ? ItemStack.EMPTY : pattern;
    }

    /**
     * 取走一条样板但不付账：删除它，并把这一张记成这张盘的债。
     *
     * <p>这是"网络/终端都拿不出空白样板"时的兜底口，不是"可以白拿"的许可：调用方拿到样板物品，账就记在盘上，
     * 上限随之缩水、容器随之收回存储接口。能付账的路径（终端取样板、适配设备用
     * {@link VirtualPatternAccess#take}）先扣一张空白样板，走到这里时债不会增加。</p>
     *
     * <p>语义变更（API 13 → 14）：以前这个方法只删不记账，配合 {@link VirtualPatternAccess#patterns} 取副本
     * 就能不付一张空白样板拿到样板；现在它按"取走"记账。要清理一条不该再放在盘上的样板、又不希望记债，请用
     * 内部路径 {@code PatternDiskContents#remove}，那不在公开面上。</p>
     */
    public static void removeAt(ItemStack disk, int index) {
        if (disk != null && !disk.isEmpty() && disk.getItem() instanceof IPatternDisk patternDisk) {
            patternDisk.removeAt(disk, index);
        }
    }

    /**
     * The write path {@link #insert} and this mod's own provider view share, so the rules - single item,
     * room, type lock, primary-output exclusion and the blank-pattern accounting - exist once.
     *
     * @return whether {@code disk} took the pattern and was updated; when false it is untouched
     */
    static boolean writeAndCharge(ItemStack disk, ItemStack pattern, Level level, @Nullable BlankPatternSink sink) {
        if (disk == null || disk.isEmpty() || !(disk.getItem() instanceof IPatternDisk item)) {
            return false;
        }
        // Encoded patterns are single items; a stack of them is not something a disk can store, and taking
        // it would drop the surplus.
        if (pattern == null || pattern.isEmpty() || pattern.getCount() != 1 || level == null) {
            return false;
        }
        // Ask before writing: a network that cannot take the blank pattern back makes this fail with the
        // pattern still in the caller's hands, rather than letting one evaporate. A disk that owes blank
        // patterns is exempt - its returned blank settles that debt instead of entering the network, so
        // nothing has to fit anywhere.
        int debtBefore = item.contents(disk).debt();
        if (debtBefore <= 0 && sink != null && !sink.hasRoomForBlankPatterns(1)) {
            return false;
        }
        if (!item.canInsert(disk, pattern, level)) {
            return false;
        }
        if (!item.tryInsert(disk, pattern, level)) {
            return false;
        }
        if (debtBefore > 0) {
            // 写盘省下的那张空白先抵这张盘的债：不生成物品，也不进网络。
            PatternDiskComponents.write(disk, item.contents(disk).repayOne());
        } else if (sink != null && !sink.returnBlankPatterns(1)) {
            // Best effort by design: whatever freed the pattern is already done and is not rolled back,
            // since the caller offers no fallback destination for it.
            LOGGER.warn("A blank pattern owed to the ME network could not be returned on a disk write; "
                    + "one blank pattern is lost");
        }
        return true;
    }

    /**
     * @return whether {@code stack} is an AE2 blank pattern - the thing a terminal charges from the
     *         network for every pattern taken off a disk. {@code null} and empty stacks answer
     *         {@code false}
     */
    public static boolean isBlankPattern(ItemStack stack) {
        return PatternClassifier.isBlankPattern(stack);
    }

    /**
     * @return whether {@code stack} is an encoded pattern, i.e. something {@link #decodePattern} can
     *         turn into details; an unencoded or blank stack answers {@code false}
     */
    public static boolean isEncodedPattern(ItemStack stack) {
        return PatternClassifier.isEncodedPatternStack(stack);
    }

    /**
     * Decodes an encoded pattern into what it does: the inputs it consumes, the outputs it produces and
     * how it is performed. This is the "parsing" half of a disk - {@link #contents(ItemStack)} says what
     * patterns are <em>on</em> a disk, this says what one of them means.
     *
     * <p>Not memoized: each call builds the details afresh. A caller that walks the same disk repeatedly -
     * a slot filter, a per-tick scan - should use {@link #decodePatterns(PatternDiskContents, Level)}
     * instead, which reuses a memo keyed by the contents snapshot.</p>
     *
     * @param pattern the stack to decode, typically an element of {@link PatternDiskContents#patterns()}
     * @param level   the level to resolve items in; {@code null} answers {@code null} rather than guessing
     * @return the decoded details; {@code null} when {@code pattern} is not an encoded pattern, and also
     *         when it is encoded but cannot be decoded (a pattern naming a recipe that no longer exists)
     */
    @Nullable
    public static IPatternDetails decodePattern(ItemStack pattern, Level level) {
        return PatternClassifier.decode(pattern, level);
    }

    /**
     * Decodes every pattern on {@code contents}. The result is memoized per (contents snapshot, level)
     * pair and dropped when server data reloads, so walking the same disk in a loop is cheap - the disks
     * themselves are what change, and a changed disk is a different snapshot.
     *
     * <p>A pattern that cannot be decoded is skipped rather than failing the batch, so the returned list
     * can be shorter than {@link PatternDiskContents#patterns()}.</p>
     *
     * @param contents the contents to decode; {@code null} or a {@code null} level yields an empty list
     * @return the decoded patterns, in disk order, each at most once per memo entry
     */
    public static List<IPatternDetails> decodePatterns(PatternDiskContents contents, Level level) {
        if (contents == null) {
            return List.of();
        }
        return PatternClassifier.decodedStored(contents, level);
    }

    /**
     * @return the resource id of the encoded pattern item {@code pattern} is (for example
     *         {@code ae2:crafting_pattern}), or {@code null} when it is not an encoded pattern
     */
    @Nullable
    public static String patternType(ItemStack pattern, Level level) {
        return PatternClassifier.typeOf(pattern, level);
    }

    /**
     * @return the resource id of the encoded pattern item {@code details} was decoded from - the same
     *         value {@link PatternDiskContents#type()} holds once a disk is locked to it; {@code null}
     *         only if {@code details} violates AE2's contract and reports no definition
     */
    @Nullable
    public static String patternType(IPatternDetails details) {
        return PatternClassifier.typeOf(details);
    }

    /**
     * A {@link BlankPatternSink} that draws from, checks and returns to the ME network {@code grid} resolves
     * to, with {@code machine} as the action source.
     *
     * <p>This is the accounting half of {@link #insert} and {@link VirtualPatternAccess}, packaged so a host
     * that keeps disks in its own slots does not have to write it: pass this to either call and the blank
     * pattern a write frees, or a take charges, moves through the network the host sits on.</p>
     *
     * <p>The grid is resolved on every call rather than held, so a host that is off-grid (no channel,
     * unloaded chunk) answers "cannot" instead of drawing from a stale grid.</p>
     *
     * @param grid    resolves the attached grid; may answer {@code null} while off-grid
     * @param machine the host, used as the action source for every storage call
     *
     * @apiNote Server-side only: a grid is a server concept, so a client-side call has nothing to attach to.
     */
    public static BlankPatternSink blankPatternSink(Supplier<IGrid> grid, IActionHost machine) {
        return new NetworkBlankPatternSink(grid, machine);
    }

    /**
     * Wraps slots that hold pattern disks into a view whose rows are the patterns on those disks.
     *
     * <p><b>只给按 12 版及更早编译的附属用（二进制兼容面），本模组自己的宿主不再交这份视图。</b>从 11 版起，
     * 本模组把"网络拿不出空白样板"改成了盘上的债，而这份视图不认债：它取走一张只判网络有没有空白样板，
     * 拿不出就拒绝。新代码要取走盘上样板请走 {@link VirtualPatternAccess#take}；要一格上传落点请用
     * {@link #uploadTarget}。</p>
     *
     * <p>这里仍然给出完整实现，而不是空壳：附属既可能拿 {@code view()} 的行数当槽数，也可能拿
     * {@link PatternDiskHostView#of} 把自家行并进来，交空栏会让它们显示错位或直接崩。NEO ECO AE Extension
     * 21.3.0 就是这样用的。</p>
     *
     * <p>Exposing the slots directly would show a player an undecodable disk item; this view expands it,
     * charges a blank pattern from the network for every pattern taken and removes that recipe from its
     * disk. The returned view caches its row layout, so call {@link PatternDiskTerminalView#invalidate()}
     * when the disks change.</p>
     *
     * <p>Its write path (a pattern being uploaded onto a disk) first checks that the network can take the
     * blank pattern that write frees, and <b>refuses the write</b> when it cannot - so an upload can fail
     * for a full or offline network, and the pattern stays with the caller instead of the blank pattern
     * being lost.</p>
     *
     * @param diskSlots  the slots holding pattern disks (slots holding anything else are ignored). The
     *                   view writes back through {@code setItemDirect} whenever a pattern is taken,
     *                   uploaded or rolled back, so the inventory must actually persist writes
     * @param grid       resolves the attached grid, used to draw and return blank patterns
     * @param machine    the host, used as the action source for that accounting
     * @param onChanged  invoked after a real mutation so the host can persist and rebuild
     * @param level      resolves the level, needed to decode a pattern before it is written to a disk
     *
     * @apiNote Server-side only: a grid is a server concept, so a client-side call has nothing to attach to.
     */
    public static PatternDiskTerminalView terminalView(InternalInventory diskSlots, Supplier<IGrid> grid,
            IActionHost machine, Runnable onChanged, Supplier<Level> level) {
        return new PatternDiskTerminalView(diskSlots, grid, machine, onChanged, level);
    }

    /**
     * Registers a collector of the disk hosts a machine from another mod provides, so this mod's disk
     * encoding terminal lists their disks too. Safe to call from an integration's server-side setup.
     */
    public static void registerDiskHost(DiskHostCollector collector) {
        PatternDiskHostRegistry.register(collector);
    }

    private static @Nullable ExternalUploadPolicy externalUploadPolicy;

    /**
     * Installs the policy that decides how a disk view cooperates with a mod that uploads patterns
     * through it. Called from this mod's own setup; until then {@link ExternalUploadPolicy#NONE} answers,
     * so nothing outside this mod sees a row it did not ask for.
     *
     * <p>First write wins: this is a facade for this mod's own wiring, and letting a later caller replace
     * it would switch the upload gate for every view at once.</p>
     */
    @ApiStatus.Internal
    public static void setExternalUploadPolicy(@Nullable ExternalUploadPolicy policy) {
        if (externalUploadPolicy == null && policy != null) {
            externalUploadPolicy = policy;
        }
    }

    static ExternalUploadPolicy externalUploadPolicy() {
        var installed = externalUploadPolicy;
        return installed == null ? ExternalUploadPolicy.NONE : installed;
    }

    /**
     * Binds the data component a disk uses to store its {@link PatternDiskContents}. Called once during
     * setup by this mod's own registration, which is the only layer that already names the component;
     * an addon reads and writes disks through this mod's disk item instead.
     *
     * <p>First write wins: binding a second component would silently detach the disk views from the
     * component the disks actually store, so views would report a take the disk never saw.</p>
     */
    @ApiStatus.Internal
    public static void bindDiskContentsComponent(
            Supplier<DataComponentType<PatternDiskContents>> componentType) {
        PatternDiskComponents.bind(componentType);
    }

    /**
     * 当前生效的外部上传策略；没人注册时是 {@link ExternalUploadPolicy#NONE}。
     *
     * <p>宿主用它回答一个问题：要不要给"找空行再写"的上传器留一格空行。策略为 {@code NONE} 时不留，
     * 终端栏就是空栏。</p>
     */
    public static ExternalUploadPolicy uploadPolicy() {
        return externalUploadPolicy();
    }

    /**
     * Every disk host currently on {@code grid}: the machines that implement {@link IPatternDiskHost}
     * themselves, plus whatever the registered {@link DiskHostCollector}s report - the latter being how a
     * machine from another mod gets listed without depending on this one.
     *
     * <p>This is the same set the disk encoding and management terminals build their lists from, so an
     * addon that wants to mirror or extend that listing reads it here rather than re-deriving it.</p>
     *
     * @param grid the grid to scan; {@code null} yields an empty list
     * @return the hosts, each at most once (compared by object identity), in machine-then-collector order;
     *         an immutable list, empty on the client side (a grid is a server concept)
     */
    public static List<IPatternDiskHost> diskHosts(@Nullable IGrid grid) {
        if (grid == null) {
            return List.of();
        }
        var seen = Collections.newSetFromMap(new IdentityHashMap<IPatternDiskHost, Boolean>());
        var nativePositions = new HashSet<HostIdentity>();
        var hosts = new ArrayList<IPatternDiskHost>();
        for (var machineClass : grid.getMachineClasses()) {
            if (machineClass == null || !IPatternDiskHost.class.isAssignableFrom(machineClass)) {
                continue;
            }
            for (var machine : grid.getActiveMachines(machineClass)) {
                if (machine instanceof IPatternDiskHost host) {
                    nativePositions.add(new HostIdentity(host.getBlockPos(), host.getIdentitySalt()));
                    if (seen.add(host)) {
                        hosts.add(host);
                    }
                }
            }
        }
        for (var host : PatternDiskHostRegistry.collectExtra(grid)) {
            if (host == null || !seen.add(host)) {
                continue;
            }
            // 外部收集器（例如 NEO ECO 给 ECOCraftingPatternBusBlockEntity 包出的适配器）可能在
            // 同一个方块位置上重复报告一个已经原生实现 IPatternDiskHost 的宿主；按位置与身份盐
            // 认作同一台机器，避免管理终端把它们当成两块盘而出现“影子”磁盘。
            if (nativePositions.contains(new HostIdentity(host.getBlockPos(), host.getIdentitySalt()))) {
                continue;
            }
            hosts.add(host);
        }
        return List.copyOf(hosts);
    }

    /** 原生宿主与收集器适配器共用的位置身份，口径与终端磁盘序列号一致。 */
    private record HostIdentity(BlockPos pos, int identitySalt) {
    }

    /**
     * How many patterns a host can hold right now: the capacity of every disk in its slots, summed.
     *
     * <p>Measured from the disks themselves rather than assumed from a constant. A host is free to hold any
     * number of slots and any tier in them, so neither the slot count nor the largest tier alone answers
     * this - a machine with nine 256k disks answers 9216, one with a single 1k disk answers 4. Empty slots
     * and non-disk items contribute nothing, while a disk counts its full capacity even before anything has
     * been written to it, so this is present capacity, not a design limit.</p>
     *
     * <p>Meant for a host that has to size something of its own from its disks, and for an addon that wants
     * to report or compare host capacity. It is a snapshot: a disk inserted or swapped afterwards changes
     * the answer.</p>
     *
     * @param host the host to measure; {@code null} answers 0
     * @return the total capacity of the disks currently in the host's disk slots
     */
    public static int maxPatterns(@Nullable IPatternDiskHost host) {
        if (host == null) {
            return 0;
        }
        var inventory = host.getDiskInventory();
        if (inventory == null) {
            return 0;
        }
        int total = 0;
        for (int i = 0; i < inventory.size(); i++) {
            var contents = contents(inventory.getStackInSlot(i));
            if (contents != null) {
                // 欠账占的是上限：宿主能装多少要按"还能装几张"报，不是标称容量。
                total += contents.effectiveCapacity();
            }
        }
        return total;
    }
}
