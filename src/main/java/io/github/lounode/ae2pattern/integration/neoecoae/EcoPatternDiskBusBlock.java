package io.github.lounode.ae2pattern.integration.neoecoae;

import cn.dancingsnow.neoecoae.blocks.crafting.ECOCraftingPatternBus;

import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;

/**
 * ECO - FD 智能样板磁盘总线。沿用 ECO 样板总线方块的朝向与成型属性，右键打开本模组的单行样板磁盘界面。
 */
public class EcoPatternDiskBusBlock extends ECOCraftingPatternBus {

    public EcoPatternDiskBusBlock(Properties properties) {
        super(properties);
    }

    @Override
    protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player,
            BlockHitResult hitResult) {
        if (player instanceof ServerPlayer serverPlayer
                && level.getBlockEntity(pos) instanceof EcoPatternDiskBusBlockEntity bus) {
            EcoPatternDiskBusMenu.open(serverPlayer, bus);
            return InteractionResult.CONSUME;
        }
        return InteractionResult.SUCCESS;
    }
}
