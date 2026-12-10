package io.github.lounode.ae2pattern.api;

import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;

/**
 * A pattern disk, as seen by code that must not name the concrete item - this mod's own disk
 * inventory, and any addon that wants to treat a slot as "something that holds patterns".
 *
 * <p>Implementing this is not required to <em>use</em> a disk: {@link PatternDiskApi#contents(ItemStack)}
 * answers the same questions for any stack. This interface exists so a caller can hold a disk-typed
 * reference without depending on {@code common.item.PatternDiskItem}.</p>
 *
 * <p>It is a consumer-side type: a caller holds one, it does not provide one. In practice only this mod's disk
 * item can implement it anyway - the content it reports lives in a data component this mod registers, so an
 * item from elsewhere would have nowhere to keep it. Implementing it would not make such an item fit this
 * mod's disk slots either, since the slot filters still ask for the disk item itself.</p>
 *
 * <p>{@link PatternDiskContents} is an immutable snapshot; every write returns a new record rather than
 * editing one in place. A disk that refuses a write returns {@code false} from {@link #tryInsert} without
 * having changed anything.</p>
 */
public interface IPatternDisk {

    /**
     * @return what {@code stack} holds; an empty contents sized to this disk's capacity when it holds
     *         nothing yet - never {@code null}
     */
    PatternDiskContents contents(ItemStack stack);

    /**
     * Whether {@code pattern} could be written to {@code disk}: capacity, the disk's locked type and the
     * duplicate-output rule all have to pass. Answering {@code true} does not reserve the slot.
     */
    boolean canInsert(ItemStack disk, ItemStack pattern, Level level);

    /**
     * Writes {@code pattern} to {@code disk}, exactly as {@link #canInsert} would allow.
     *
     * @return whether anything was written; {@code false} leaves {@code disk} untouched
     */
    boolean tryInsert(ItemStack disk, ItemStack pattern, Level level);

    /**
     * 取走 {@code index} 处那条样板，并把这一张记成这张盘的债；下标越界则什么都不做。
     *
     * <p>删除就意味着"网络少了一张空白样板"，所以它不白删：债记在盘上，上限随之缩水、容器随之收回存储接口。
     * 要"先扣网络、再取走"的正规顺序，走 {@code VirtualPatternAccess#take}，那条路付过账，债不会增加。</p>
     */
    void removeAt(ItemStack disk, int index);
}
