package io.github.lounode.ae2pattern.common.item;

import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;

import io.github.lounode.ae2pattern.common.logic.ProviderUpgradeInteractions;
import io.github.lounode.ae2pattern.common.logic.ProviderUpgradeService;
import io.github.lounode.ae2pattern.common.logic.UpgradeUseHandler;

/**
 * 样板磁盘供应器升级。右键供应器或对应多方块主机时原地升级，
 * 被替换设备里的样板直接送回 ME 网络，不打开原 GUI。
 */
public class ExtendedPatternDiskProviderUpgradeItem extends Item {

    public ExtendedPatternDiskProviderUpgradeItem(Properties properties) {
        super(properties);
    }

    @Override
    public InteractionResult onItemUseFirst(ItemStack stack, UseOnContext context) {
        Level level = context.getLevel();
        BlockState state = level.getBlockState(context.getClickedPos());
        if (!ProviderUpgradeInteractions.isKnownTarget(state)) {
            return InteractionResult.PASS;
        }
        if (level.isClientSide()) {
            return InteractionResult.SUCCESS;
        }
        if (!(context.getPlayer() instanceof ServerPlayer player) || !(level instanceof ServerLevel serverLevel)) {
            return InteractionResult.PASS;
        }

        BlockPos pos = context.getClickedPos();
        int upgraded;
        ResourceLocation providerTarget = ProviderUpgradeInteractions.providerTargetId(state);
        if (providerTarget != null) {
            upgraded = ProviderUpgradeService.upgradeProvider(serverLevel, pos, player, stack, providerTarget);
        } else {
            UpgradeUseHandler handler = ProviderUpgradeInteractions.specialHandler(state);
            upgraded = handler == null ? 0 : handler.upgrade(serverLevel, pos, player, stack, player.isShiftKeyDown());
        }

        if (upgraded <= 0) {
            player.displayClientMessage(
                    Component.translatable("message.ae2_pattern_disk.upgrade.none").withStyle(ChatFormatting.YELLOW),
                    true);
            return InteractionResult.CONSUME;
        }

        if (!player.getAbilities().instabuild) {
            stack.shrink(Math.min(upgraded, stack.getCount()));
        }
        player.displayClientMessage(
                Component.translatable("message.ae2_pattern_disk.upgrade.replaced", upgraded)
                        .withStyle(ChatFormatting.GREEN),
                true);
        return InteractionResult.CONSUME;
    }
}
