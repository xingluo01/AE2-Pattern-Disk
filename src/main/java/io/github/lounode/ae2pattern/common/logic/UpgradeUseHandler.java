package io.github.lounode.ae2pattern.common.logic;

import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;

/**
 * Server-side handler for a right-click with the pattern disk provider upgrade item on a special target
 * (a formed multiblock controller, for example).
 *
 * <p>The handler only performs the world changes and reports how many targets were upgraded. The item
 * itself decides how much of the stack to consume, so handlers never touch the item stack.</p>
 */
public interface UpgradeUseHandler {

    /**
     * @param level      server level
     * @param clickedPos block position the player clicked (the target controller / host)
     * @param player     the interacting player
     * @param stack      the upgrade item stack in the used hand; handlers must not modify it
     * @param bulk       true when Shift is held: upgrade as many targets as the stack can pay for
     * @return number of successfully upgraded targets; 0 means nothing changed
     */
    int upgrade(ServerLevel level, BlockPos clickedPos, ServerPlayer player, ItemStack stack, boolean bulk);
}
