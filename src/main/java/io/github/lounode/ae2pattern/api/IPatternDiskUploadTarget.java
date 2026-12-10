package io.github.lounode.ae2pattern.api;

import net.minecraft.world.item.ItemStack;

import appeng.api.inventories.InternalInventory;

/**
 * A terminal inventory that can take an encoded pattern and put it on one of the pattern disks behind it.
 *
 * <p>This is the write door for a machine from another mod that shows this mod's disks in its own terminal:
 * the caller hands over the pattern and the view picks the first disk that accepts it. Capacity, the disk's
 * locked type and the same-result exclusion all apply, exactly as when a player writes a disk by hand - the
 * caller never names a disk, and never has to find a free row first.</p>
 *
 * <p>Writes are charged like {@link PatternDiskApi#insert} charges them: one blank pattern goes back to the
 * ME network, and a view whose network cannot take one refuses the write instead of losing it. A view built
 * without a network ({@code blankPatternSink} is {@code null}) writes without accounting.</p>
 *
 * <p><b>Not gated by {@link ExternalUploadPolicy}.</b> That policy governs whether a provider view advertises the
 * free row a row-scan uploader looks for; this door is for a caller that already holds the view and asks to
 * write, and answers whether or not an integration installed a policy - see
 * {@link PatternDiskApi#uploadTarget(InternalInventory)}. This mod's own views implement it on the one row they
 * advertise ({@code DiskHostSupport.UploadRow}), so both doors exist without duplicating the write rules.</p>
 *
 * <p>Do not implement this interface. It is the shape of this mod's own views; implementing it in another mod
 * attaches no disk to anything.</p>
 *
 * @apiNote Server-side only: a write decodes the pattern against a level, and the accounting needs a grid.
 */
public interface IPatternDiskUploadTarget extends InternalInventory {

    /**
     * Writes {@code pattern} onto the first disk behind this view that accepts it, in disk-slot order.
     *
     * <p>{@code simulate} probes the disks and answers as if the write had landed, without writing and
     * without charging the network. It still answers "refused" when no disk would take the pattern, and also
     * when the network could not take the blank pattern back - that is the same question a real write asks
     * before it starts.</p>
     *
     * @param pattern  the encoded pattern to write; a stack of more than one is refused, not trimmed
     * @param simulate whether to probe instead of write
     * @return {@link ItemStack#EMPTY} when a disk took it, otherwise {@code pattern} unchanged - so test with
     *         {@code == ItemStack#EMPTY} rather than null
     */
    ItemStack upload(ItemStack pattern, boolean simulate);

    /**
     * @param slot a row of this view
     * @return whether that row is backed by a disk rather than by the host's own patterns. The single row a
     *         view advertises for free disk space counts as a disk row, so a caller that filters rows this way
     *         keeps seeing it
     */
    boolean isDiskRow(int slot);
}
