package io.github.lounode.ae2pattern.common.logic;

import java.util.List;

import org.jetbrains.annotations.Nullable;

import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.Property;

import appeng.api.config.Actionable;
import appeng.api.inventories.InternalInventory;
import appeng.api.networking.IGrid;
import appeng.api.networking.security.IActionSource;
import appeng.api.stacks.AEItemKey;
import appeng.api.storage.MEStorage;

/** Shared plumbing for right-click upgrade interactions: stack budget, inventory collection and network returns. */
public final class UpgradeItemSupport {

    private UpgradeItemSupport() {}

    /** Number of targets one click may upgrade, bounded by the stack size for non-creative bulk upgrades. */
    public static int maxReplacements(ServerPlayer player, ItemStack stack, int available, boolean bulk) {
        if (available <= 0) {
            return 0;
        }
        if (!bulk) {
            return 1;
        }
        return player.getAbilities().instabuild ? available : Math.min(stack.getCount(), available);
    }

    /** Copies all non-empty stacks out of an inventory without modifying it. */
    public static void collectInventory(InternalInventory inventory, List<ItemStack> out) {
        for (int slot = 0; slot < inventory.size(); slot++) {
            ItemStack stack = inventory.getStackInSlot(slot);
            if (!stack.isEmpty()) {
                out.add(stack.copy());
            }
        }
    }

    /** Clears every slot of an inventory through {@code setItemDirect}. */
    public static void clearInventory(InternalInventory inventory) {
        for (int slot = 0; slot < inventory.size(); slot++) {
            inventory.setItemDirect(slot, ItemStack.EMPTY);
        }
    }

    /**
     * Inserts collected stacks directly into the ME network, falling back to dropping only what the
     * network cannot accept. A missing grid behaves the same as a full network.
     */
    public static void returnToNetwork(ServerLevel level, BlockPos pos, @Nullable IGrid grid, Player player,
            List<ItemStack> stacks) {
        if (stacks.isEmpty()) {
            return;
        }
        MEStorage storage = grid == null ? null : grid.getStorageService().getInventory();
        IActionSource source = IActionSource.ofPlayer(player);
        for (ItemStack stack : stacks) {
            if (stack.isEmpty()) {
                continue;
            }
            int remaining = stack.getCount();
            if (storage != null) {
                AEItemKey key = AEItemKey.of(stack);
                if (key != null) {
                    long inserted = storage.insert(key, remaining, Actionable.MODULATE, source);
                    remaining -= (int) Math.max(0L, Math.min(inserted, remaining));
                }
            }
            if (remaining > 0) {
                Block.popResource(level, pos, stack.copyWithCount(remaining));
            }
        }
    }

    /** Copies every block-state property that both blocks share (facing, formed flag, push direction, ...). */
    public static BlockState copySharedProperties(BlockState from, BlockState to) {
        for (Property<?> property : from.getProperties()) {
            if (to.hasProperty(property)) {
                to = copyProperty(from, to, property);
            }
        }
        return to;
    }

    @SuppressWarnings({"unchecked", "rawtypes"})
    private static BlockState copyProperty(BlockState from, BlockState to, Property<?> property) {
        return to.setValue((Property) property, (Comparable) from.getValue((Property) property));
    }
}
