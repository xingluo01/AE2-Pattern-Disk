package io.github.lounode.ae2pattern.api;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Objects;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;

import io.netty.buffer.ByteBuf;
import net.minecraft.core.component.DataComponentPatch;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.world.item.ItemStack;

/**
 * The content stored on a pattern disk: a typed, capacity-bounded list of encoded patterns.
 *
 * <p><b>欠账（{@code debt}）。</b>这一张盘替 ME 网络垫付了几张空白样板。取走一张样板本该扣网络一张空白样板，
 * 网络里没有时不再拒绝取走，而是把这一张记成盘上的一笔债（见 {@link #takeOut(int)}）。债越多，这张盘的上限越小
 * （{@link #effectiveCapacity()}），结清的方式是往这张盘写样板时把省下的那把空白优先抵债，或由磁盘所在机器从
 * 网络补扣（见 {@code DiskHostSupport#settleDebt}）。债挂在盘上、跟着盘走：盘被销毁，债也就没了。</p>
 *
 * <p>上限按标称容量直接减债（{@code max(0, capacity - debt)}），欠满就是 0 格：垫出去的空白本来就是网络的，
 * 债由所在机器从网络补扣结清，不需要靠"留一格还能写"来自助。</p>
 *
 * <p>The {@code type} is the resource id of the AE2 encoded pattern item this disk is locked to
 * (e.g. {@code ae2:crafting_pattern}). An empty disk has {@code null} type until the first pattern
 * is added, at which point it locks to that pattern's type.</p>
 *
 * <p>Every element of {@code patterns} is an AE2 <em>encoded pattern</em> stack - the item a pattern
 * terminal produces, not the blank it was encoded from. What one of them means (its inputs, its outputs,
 * how it is performed) is not in this record: decode it with
 * {@link PatternDiskApi#decodePattern(ItemStack, Level)}. The distinction matters because a slot can be
 * asked whether a stack is a pattern disk without ever understanding the patterns on it.</p>
 *
 * <p>The {@code patterns} list is copied on construction, so the record itself never changes - but its
 * elements are {@link ItemStack}s, which are mutable. Every write path replaces the whole record rather
 * than editing an element, and consumers that hand these stacks to something that could modify them
 * must copy. Code that memoizes anything against a record instance depends on that: an element edited
 * in place would leave a memo matching its own key while describing different contents.</p>
 *
 * <p>Because every write replaces the whole record, a snapshot is a content version: one taken before a
 * write does not equal one taken after, and two snapshots that {@code equals} each other describe the same
 * patterns. A caller that needs to know whether a disk still holds what it read - to drop a derived list,
 * or to refuse a change request against a stale view - keeps the snapshot and compares, rather than asking
 * for a revision number. It is also why the record is a sound cache key, which is what
 * {@link PatternDiskApi#decodePatterns} uses it as.</p>
 *
 * @param type     the locked encoded-pattern item id, or {@code null} while the disk is untyped
 * @param patterns the encoded pattern stacks currently stored; each is meant to be decoded through
 *                 {@link PatternDiskApi#decodePattern(ItemStack, Level)}, never by item class
 * @param debt     这张盘欠网络的空白样板张数；0 表示不欠。见类注释
 */
public record PatternDiskContents(
        String type,
        int capacity,
        List<ItemStack> patterns,
        int debt) {

    public PatternDiskContents {
        patterns = List.copyOf(Objects.requireNonNull(patterns, "patterns"));
        if (capacity < 1) {
            throw new IllegalArgumentException("capacity must be >= 1");
        }
        if (debt < 0 || debt > capacity) {
            throw new IllegalArgumentException("debt must be within 0..capacity");
        }
        if (type != null && patterns.size() > effectiveCapacity(capacity, debt)) {
            throw new IllegalArgumentException("patterns exceed capacity");
        }
    }

    /** 不欠账的盘：老调用点、老存档（没有 debt 字段）都落到这里。 */
    public PatternDiskContents(String type, int capacity, List<ItemStack> patterns) {
        this(type, capacity, patterns, 0);
    }

    public static final Codec<PatternDiskContents> CODEC = RecordCodecBuilder.create(instance -> instance.group(
            Codec.STRING.optionalFieldOf("type").forGetter(c -> java.util.Optional.ofNullable(c.type)),
            Codec.INT.fieldOf("capacity").forGetter(PatternDiskContents::capacity),
            ItemStack.OPTIONAL_CODEC.listOf().fieldOf("patterns").forGetter(PatternDiskContents::patterns),
            // 老存档没有这一段：缺省即不欠账，读取不需要迁移。
            Codec.INT.optionalFieldOf("debt", 0).forGetter(PatternDiskContents::debt))
            .apply(instance, (type, capacity, patterns, debt) -> new PatternDiskContents(type.orElse(null), capacity,
                    patterns, debt)));

    public static final StreamCodec<RegistryFriendlyByteBuf, PatternDiskContents> STREAM_CODEC = StreamCodec.composite(
            ByteBufCodecs.optional(ByteBufCodecs.STRING_UTF8),
            c -> java.util.Optional.ofNullable(c.type),
            ByteBufCodecs.VAR_INT,
            PatternDiskContents::capacity,
            ItemStack.OPTIONAL_STREAM_CODEC.apply(ByteBufCodecs.list()),
            PatternDiskContents::patterns,
            ByteBufCodecs.VAR_INT,
            PatternDiskContents::debt,
            (type, capacity, patterns, debt) -> new PatternDiskContents(type.orElse(null), capacity, patterns, debt));

    public static PatternDiskContents empty(int capacity) {
        return new PatternDiskContents(null, capacity, List.of(), 0);
    }

    public int used() {
        return patterns.size();
    }

    /**
     * 这张盘现在能装几张：标称容量减去欠的空白样板，可以是 0（欠满就装不下了）。
     *
     * <p>欠满时这张盘暂时写不进样板，债由所在机器从网络补扣来还；网络一直补不上就一直是 0 格。垫出去的空白本来
     * 就是网络的，所以不需要留一格给玩家自助。</p>
     */
    public int effectiveCapacity() {
        return effectiveCapacity(capacity, debt);
    }

    private static int effectiveCapacity(int capacity, int debt) {
        return DiskDebtLedger.effectiveCapacity(capacity, debt);
    }

    public boolean isFull() {
        return patterns.size() >= effectiveCapacity();
    }

    /**
     * Whether a pattern of {@code patternType} could be added at all, ignoring the same-output exclusion.
     *
     * <p>A pure short-circuit, deliberately mirroring the two conditions {@link #add} rejects on. Callers
     * that have a more expensive acceptance test to run afterwards - decoding every stored pattern to check
     * for a matching primary output, say - should ask this first: a disk that is full or locked to another
     * type cannot take the pattern no matter what it already holds, and the cheap answer saves the scan.</p>
     *
     * <p>Keep the conditions here and in {@link #add} in step: if they drift, this stops being a
     * short-circuit and starts accepting patterns the write path then refuses.</p>
     */
    public boolean acceptsType(String patternType) {
        return !isFull() && acceptsTypeOnly(patternType);
    }

    /**
     * 只看类型锁，不看容量。{@link #acceptsType} 是它的容量版；需要分开判断“满了还是锁了”的调用方
     * （例如给玩家一句具体说明）用这个，避免自己再写一遍类型比较而与写入路径走偏。
     */
    public boolean acceptsTypeOnly(String patternType) {
        return type == null || type.equals(patternType);
    }

    public boolean isEmpty() {
        return patterns.isEmpty();
    }

    public boolean isTyped() {
        return type != null;
    }

    /**
     * Adds a single pattern, locking the type if this disk was untyped. Returns the new contents on success,
     * or null if the disk is full or the pattern type does not match.
     */
    public PatternDiskContents add(ItemStack pattern, String patternType) {
        if (!acceptsType(patternType)) {
            return null;
        }
        var newPatterns = new ArrayList<>(patterns);
        newPatterns.add(pattern.copy());
        var newType = type != null ? type : patternType;
        return new PatternDiskContents(newType, capacity, newPatterns, debt);
    }

    /**
     * Inserts a single pattern back at {@code index} (undo of {@link #remove(int)}): restores a pattern
     * to its original position during an AE2 swap rollback. Out-of-range indices clamp to the end. Returns
     * the new contents on success, or null if the disk is full or the pattern type does not match.
     */
    public PatternDiskContents insert(int index, ItemStack pattern, String patternType) {
        if (!acceptsType(patternType)) {
            return null;
        }
        if (index < 0 || index > patterns.size()) {
            index = patterns.size();
        }
        var newPatterns = new ArrayList<>(patterns);
        newPatterns.add(index, pattern.copy());
        var newType = type != null ? type : patternType;
        return new PatternDiskContents(newType, capacity, newPatterns, debt);
    }

    /**
     * Removes the pattern at the given index, if the index is valid, without touching the debt.
     *
     * <p>这是"这张样板不该再放在盘上"的半边：盘间搬运、删除。把样板交到玩家手里要走 {@link #takeOut(int)}，
     * 那一张要记账。</p>
     */
    public PatternDiskContents remove(int index) {
        if (index < 0 || index >= patterns.size()) {
            return this;
        }
        var newPatterns = new ArrayList<>(patterns);
        newPatterns.remove(index);
        var newType = newPatterns.isEmpty() ? null : type;
        return new PatternDiskContents(newType, capacity, newPatterns, debt);
    }

    /**
     * 取走一张样板：从盘里去掉它，并把这一张记成欠网络的一笔债（{@link #debt()} + 1）。
     *
     * <p>这是"网络里没有空白样板时也照取"的那条路。网络里<b>有</b>空白样板时调用方先扣网络，再走
     * {@link #remove(int)}——那种情况下这张盘不欠账。</p>
     *
     * <p>欠账封顶在标称容量：一张盘的债再多也就等于它自己的容量，再往上记也没有意义（上限已经在 1 了）。</p>
     */
    public PatternDiskContents takeOut(int index) {
        if (index < 0 || index >= patterns.size()) {
            return this;
        }
        var newPatterns = new ArrayList<>(patterns);
        newPatterns.remove(index);
        var newType = newPatterns.isEmpty() ? null : type;
        return new PatternDiskContents(newType, capacity, newPatterns, DiskDebtLedger.afterTake(capacity, debt));
    }

    /**
     * 结清 {@code count} 笔债（负数即欠账时调用方已经记过，这里只做"还"）。越界会被夹回合法区间，
     * 所以调用方不必先判。
     */
    public PatternDiskContents withDebt(int newDebt) {
        int clamped = Math.max(0, Math.min(capacity, newDebt));
        if (clamped == debt) {
            return this;
        }
        // 不夹样板：账变多而容不下是调用方的错（该走 takeOut，它同时会少一张样板），构造校验会当场报出来，
        // 偷偷扔样板比抛出来更难查。
        return new PatternDiskContents(type, capacity, patterns, clamped);
    }

    /** 还一笔债；不欠账时原样返回（调用方靠 {@code ==} 判断有没有变动）。 */
    public PatternDiskContents repayOne() {
        int next = DiskDebtLedger.afterRepay(debt);
        return next == debt ? this : withDebt(next);
    }
}
