package io.github.lounode.ae2pattern.integration.neoecoae;

import cn.dancingsnow.neoecoae.blocks.ECOLargeIntegratedWorkingStationInterface;

import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;

import appeng.menu.MenuOpener;
import appeng.menu.locator.MenuLocators;

/**
 * 大型集成工作站智能样板磁盘总线。作为大型集成工作站的样板总线可替换件参与成型，
 * 右键打开本模组的单行 9 槽样板磁盘界面，不收普通样板。
 */
public class EcoLargeIntegratedWorkingStationPatternDiskBusBlock extends ECOLargeIntegratedWorkingStationInterface {

    public EcoLargeIntegratedWorkingStationPatternDiskBusBlock(Properties properties) {
        super(properties);
    }

    @Override
    protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player,
            BlockHitResult hitResult) {
        if (player instanceof ServerPlayer serverPlayer
                && level.getBlockEntity(pos) instanceof EcoLargeIntegratedWorkingStationPatternDiskBusBlockEntity bus) {
            MenuOpener.open(EcoLargePatternDiskBusMenu.TYPE, serverPlayer, MenuLocators.forBlockEntity(bus));
            return InteractionResult.CONSUME;
        }
        return InteractionResult.SUCCESS;
    }
}
