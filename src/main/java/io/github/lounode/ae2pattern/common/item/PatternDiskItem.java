package io.github.lounode.ae2pattern.common.item;

import java.util.List;
import java.util.Map;

import org.jetbrains.annotations.Nullable;

import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.level.Level;

import appeng.api.crafting.IPatternDetails;

import io.github.lounode.ae2pattern.api.PatternClassifier;
import io.github.lounode.ae2pattern.api.PatternDiskApi;
import io.github.lounode.ae2pattern.api.IPatternDisk;
import io.github.lounode.ae2pattern.api.PatternDiskContents;
import io.github.lounode.ae2pattern.common.pattern.PatternDiskTier;
import io.github.lounode.ae2pattern.AEPatternRegistries;

/**
 * A physical disk that stores up to {@link #capacity()} encoded patterns, all of a single type.
 *
 * <p>Usage:</p>
 * <ul>
 *   <li>{@link #contents(ItemStack)} returns the typed, capacity-bounded pattern list.</li>
 *   <li>{@link #tryInsert(ItemStack, ItemStack, Level)} adds an encoded pattern, locking the type on first use.</li>
 *   <li>Empty disks are untyped; the first inserted pattern determines the locked type.</li>
 * </ul>
 */
public class PatternDiskItem extends Item implements IPatternDisk {

    private final PatternDiskTier tier;

    public PatternDiskItem(Properties properties, PatternDiskTier tier) {
        super(properties.stacksTo(1));
        this.tier = tier;
    }

    public PatternDiskTier tier() {
        return tier;
    }

    public int capacity() {
        return tier.capacity();
    }

    /**
     * Returns the current contents of the disk, or an empty untyped disk if none is stored yet.
     */
    @Override
    public PatternDiskContents contents(ItemStack stack) {
        var contents = stack.get(AEPatternRegistries.DISK_CONTENTS.get());
        return contents != null ? contents : PatternDiskContents.empty(capacity());
    }

    /**
     * The pattern types this mod knows by name, keyed by the locked type id.
     *
     * <p>One table feeds both places that need to know a type: the model override value below and the
     * tooltip's type name. Keeping them apart is how a disk ends up rendering as the right type while
     * its tooltip still shows the raw id.</p>
     *
     * <p>{@code propertyValue} must match the {@code overrides} entries in
     * {@code models/item/pattern_disk_*.json}. Those entries have to stay ascending by value - the last
     * matching override is the one that wins - so a new type always takes a value above every existing
     * one. A type missing here falls back to 0, the same as an untyped disk.</p>
     */
    private record KnownType(float propertyValue, String nameKey) {
    }

    /**
     * 本模组认得（并给过名字）的样板类型 id。它们既是 {@link #KNOWN_TYPES} 的键，也是磁盘类型锁
     * （{@code PatternDiskContents.type}）里存的那个串；菜单与屏幕都引用这里，不要另写一套字面量。
     */
    public static final String CRAFTING_PATTERN = "ae2:crafting_pattern";
    public static final String PROCESSING_PATTERN = "ae2:processing_pattern";
    public static final String SMITHING_PATTERN = "ae2:smithing_table_pattern";
    public static final String STONECUTTING_PATTERN = "ae2:stonecutting_pattern";
    public static final String ADVANCED_PROCESSING_PATTERN = "advanced_ae:adv_processing_pattern";
    public static final String CHISELING_PATTERN = "rechiseledae:chiseling_pattern";
    public static final String OVERLOAD_PATTERN = "ae2lt:overload_pattern";
    public static final String OMNIVERSAL_PATTERN = "useless_mod:omniversal_pattern";

    private static final Map<String, KnownType> KNOWN_TYPES = Map.of(
            CRAFTING_PATTERN, new KnownType(1, "ae2_pattern_disk.tooltip.type.crafting"),
            PROCESSING_PATTERN, new KnownType(2, "ae2_pattern_disk.tooltip.type.processing"),
            SMITHING_PATTERN, new KnownType(3, "ae2_pattern_disk.tooltip.type.smithing"),
            STONECUTTING_PATTERN, new KnownType(4, "ae2_pattern_disk.tooltip.type.stonecutting"),
            // AdvancedAE 的高级处理样板：它是自己的物品（带插入面等组件），不归 AE2 那四种。
            ADVANCED_PROCESSING_PATTERN, new KnownType(5, "ae2_pattern_disk.tooltip.type.adv_processing"),
            // Rechiseled: Applied Energistics 的雕凿样板：同样是自己的物品（普通 IPatternDetails，
            // 在分子装配室里执行），不归 AE2 那四种，也不归高级处理。
            CHISELING_PATTERN, new KnownType(6, "ae2_pattern_disk.tooltip.type.chiseling"),
            // AE2 Lightning Tech 的过载样板：同样是它自己的物品，由本终端的「过载」档编出，每槽带
            // 「输入/输出」与组件匹配模式。
            OVERLOAD_PATTERN, new KnownType(7, "ae2_pattern_disk.tooltip.type.overloaded"),
            // Useless Mod 的万象样板：先占位——类型表与覆盖层就位，编码侧等接上它的
            // OmniversalPatternData 再补。未装该模组时这个类型永远不会出现。
            OMNIVERSAL_PATTERN, new KnownType(8, "ae2_pattern_disk.tooltip.type.omniversal"));

    /**
     * Item property value for the encoded-pattern type, used to drive the disk's rendered model:
     * 0 = untyped/empty or an unrecognized type, otherwise the type's value in {@link #KNOWN_TYPES}.
     */
    public static float typePropertyValue(ItemStack stack) {
        var instance = stack.getItem() instanceof PatternDiskItem disk ? disk : null;
        if (instance == null) {
            return 0;
        }
        var contents = instance.contents(stack);
        if (!contents.isTyped()) {
            return 0;
        }
        var known = KNOWN_TYPES.get(contents.type());
        return known == null ? 0 : known.propertyValue();
    }

    /**
     * Whether {@link #tryInsert} would accept {@code pattern} on this disk, without mutating anything.
     *
     * <p>This is the single source of truth for "can this disk take that pattern": the pattern type
     * must be resolvable, the disk must have room, its locked type (when set) must match, and no stored
     * pattern may already produce the same primary output (same-result mutual exclusion — only one
     * crafting route per output is worth storing).</p>
     *
     * <p>Callers that only need a read-only answer (slot filtering, space probing, pre-checks before a
     * larger multi-step move) should use this instead of re-deriving the rule from
     * {@link PatternDiskContents} directly.</p>
     */
    @Override
    public boolean canInsert(ItemStack disk, ItemStack pattern, Level level) {
        IPatternDetails details = PatternClassifier.decode(pattern, level);
        String patternType = details == null ? null : PatternClassifier.typeOf(details);
        return patternType != null && canInsertAs(contents(disk), patternType, level, details);
    }

    /**
     * 这份样板收不进这张盘的原因，用来给玩家一句能看懂的说明。
     */
    public enum InsertFailure {
        /** 盘满了。 */
        FULL,
        /** 盘已锁定为另一种样板类型。 */
        TYPE_LOCKED,
        /** 盘里已有产出相同的配方（同主产物互斥）。 */
        DUPLICATE_OUTPUT,
        /** 这份样板解不出类型，正常玩法下不会出现。 */
        UNRESOLVABLE,
    }

    /**
     * 为什么这份样板收不进这张盘；能收下就返回 {@code null}。
     *
     * <p>判断与 {@link #canInsert}/{@link #tryInsert} 共用 {@link PatternDiskContents#acceptsTypeOnly}
     * 与 {@link PatternClassifier#hasSamePrimaryOutput}，所以只是把它们的分支顺序拆开来报，不会与
     * 真正写入时的结果分歧。</p>
     */
    @Nullable
    public InsertFailure whyCannotInsert(ItemStack disk, ItemStack pattern, Level level) {
        IPatternDetails details = PatternClassifier.decode(pattern, level);
        String patternType = details == null ? null : PatternClassifier.typeOf(details);
        if (patternType == null) {
            return InsertFailure.UNRESOLVABLE;
        }
        var contents = contents(disk);
        if (contents.isFull()) {
            return InsertFailure.FULL;
        }
        if (!contents.acceptsTypeOnly(patternType)) {
            return InsertFailure.TYPE_LOCKED;
        }
        if (PatternClassifier.hasSamePrimaryOutput(contents, details, level)) {
            return InsertFailure.DUPLICATE_OUTPUT;
        }
        return null;
    }

    /**
     * Attempts to insert an encoded pattern into the disk.
     *
     * <p>The same-result exclusion is enforced <em>here</em> rather than left to callers: every write
     * path ends up in this method, so a path that forgets the pre-check can no longer store a
     * duplicate crafting route for an output the disk already covers.</p>
     *
     * @return {@code true} if the pattern was added and the stack mutated, {@code false} if the pattern
     *         has no resolvable type, the disk is full, its locked type does not match, or a stored
     *         pattern already produces the same primary output
     */
    @Override
    public boolean tryInsert(ItemStack disk, ItemStack pattern, Level level) {
        // Decoded once and reused for both the type key and the primary-output check: asking each of them
        // separately would decode the same candidate pattern twice.
        IPatternDetails details = PatternClassifier.decode(pattern, level);
        String patternType = details == null ? null : PatternClassifier.typeOf(details);
        if (patternType == null) {
            return false;
        }
        var contents = contents(disk);
        if (!canInsertAs(contents, patternType, level, details)) {
            return false;
        }
        var updated = contents.add(pattern, patternType);
        if (updated == null) {
            return false; // defensive: canInsertAs already proved room and type compatibility
        }
        disk.set(AEPatternRegistries.DISK_CONTENTS.get(), updated);
        return true;
    }

    /** Shared acceptance rule used by both the pure check and the write path. */
    private static boolean canInsertAs(PatternDiskContents contents, String patternType, Level level,
            IPatternDetails candidate) {
        // Capacity and type lock first. A full disk, or one locked to another type, cannot take the pattern
        // whatever it already stores, so the expensive half - checking every stored pattern for a matching
        // primary output - is skipped entirely. Both conditions are exactly the ones
        // PatternDiskContents.add rejects on, so this stays a pure short-circuit.
        if (!contents.acceptsType(patternType)) {
            return false;
        }
        return !PatternClassifier.hasSamePrimaryOutput(contents, candidate, level);
    }

    /**
     * Removes the pattern at the given index. No-op if the index is invalid, or if this disk is a
     * read-only mirror (its patterns are frozen: the mirror exists so the machine keeps running while the
     * real disk is gone, not as a second copy to take from).
     */
    @Override
    public void removeAt(ItemStack disk, int index) {
        var contents = contents(disk);
        if (index < 0 || index >= contents.patterns().size()) {
            // Return before touching the stack: writing the component back would make a blank disk differ
            // from an untouched one in the item-key comparison ME storage merges by.
            return;
        }
        var updated = contents.remove(index);
        disk.set(AEPatternRegistries.DISK_CONTENTS.get(), updated);
    }

    /**
     * Returns the current number of stored patterns.
     */
    public int used(ItemStack stack) {
        return contents(stack).used();
    }

    @Override
    public void appendHoverText(ItemStack stack, TooltipContext context, List<Component> tooltip, TooltipFlag flag) {
        super.appendHoverText(stack, context, tooltip, flag);
        var contents = contents(stack);
        tooltip.add(Component.translatable("ae2_pattern_disk.tooltip.capacity", contents.used(),
                contents.effectiveCapacity())
                .withStyle(ChatFormatting.GRAY));
        if (contents.debt() > 0) {
            // 债占的是上限：说清楚欠几张、上限因此缩到多少，玩家才知道"写一张样板进来"能把它还掉。
            tooltip.add(Component.translatable("ae2_pattern_disk.tooltip.debt", contents.debt(),
                    contents.capacity()).withStyle(ChatFormatting.RED));
        }
        if (contents.isTyped()) {
            tooltip.add(Component.translatable("ae2_pattern_disk.tooltip.type", typeName(contents.type()))
                    .withStyle(ChatFormatting.GRAY));
        } else {
            tooltip.add(Component.translatable("ae2_pattern_disk.tooltip.untyped").withStyle(ChatFormatting.DARK_GRAY));
        }
    }

    private static Component typeName(String type) {
        var known = KNOWN_TYPES.get(type);
        // 认不出的类型（别的附加模组的自定义样板）就直接报 id：总比给它编一个名字强。
        return known == null ? Component.literal(type) : Component.translatable(known.nameKey());
    }
}
