package io.github.lounode.ae2pattern.common.logic;

import java.util.ArrayList;
import java.util.List;

import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;

import appeng.api.inventories.InternalInventory;
import appeng.api.networking.IGrid;
import appeng.blockentity.AEBaseBlockEntity;
import appeng.helpers.patternprovider.PatternProviderLogicHost;

/** Converts a block-form pattern provider in place and sends its stored patterns back to its ME network. */
public final class ProviderUpgradeService {

    private ProviderUpgradeService() {}

    /**
     * @param targetId block id of the pattern-disk version, already resolved from the recipe table
     * @return 1 if the block was replaced, 0 if the clicked block is not a usable pattern provider
     */
    public static int upgradeProvider(ServerLevel level, BlockPos pos, ServerPlayer player, ItemStack upgradeStack,
            net.minecraft.resources.ResourceLocation targetId) {
        Block targetBlock = net.minecraft.core.registries.BuiltInRegistries.BLOCK.get(targetId);
        if (targetBlock == null) {
            return 0;
        }
        BlockEntity be = level.getBlockEntity(pos);
        if (!(be instanceof PatternProviderLogicHost host)) {
            return 0;
        }
        BlockState oldState = level.getBlockState(pos);
        IGrid grid = host.getGrid();
        List<ItemStack> drops = new ArrayList<>();

        if (be instanceof AEBaseBlockEntity aeBe) {
            // Covers plain AE2 providers, optional-mod subclasses, and this mod's disk providers:
            // disk providers override addAdditionalDrops to return their disks/upgrades and clear the mirror.
            aeBe.addAdditionalDrops(level, pos, drops);
            aeBe.clearContent();
        } else {
            InternalInventory patterns = host.getLogic().getPatternInv();
            UpgradeItemSupport.collectInventory(patterns, drops);
            UpgradeItemSupport.clearInventory(patterns);
            host.getLogic().addDrops(drops);
            host.getLogic().clearContent();
        }

        UpgradeItemSupport.returnToNetwork(level, pos, grid, player, drops);
        BlockState newState = UpgradeItemSupport.copySharedProperties(oldState, targetBlock.defaultBlockState());
        level.setBlock(pos, newState, Block.UPDATE_ALL);
        return 1;
    }
}
