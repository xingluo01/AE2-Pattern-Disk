package io.github.lounode.ae2pattern.mixin.neoecoae;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Redirect;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Holder;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.Block;

import cn.dancingsnow.neoecoae.multiblock.calculator.NEIntegratedWorkingStationControllerCalculator;

import io.github.lounode.ae2pattern.integration.neoecoae.EcoPatternDiskBusRegistrations;

/**
 * 让大型集成工作站的样板总线位置同时接受本模组的「大型集成工作站智能样板磁盘总线」。
 *
 * <p>ECO 的结构校验没有可替换部件扩展点，直接在 {@code verifyInternalStructure} 里检查原版
 * 大型集成工作站智能样板总线；这里只把“期望是原版样板总线”的那次判定扩展为两个方块都接受，
 * 其他位置的方块判定保持原样。</p>
 */
@Mixin(value = NEIntegratedWorkingStationControllerCalculator.class, remap = false)
public abstract class NEIntegratedWorkingStationControllerCalculatorMixin {

    private static final ResourceLocation ORIGINAL_INTERFACE_ID = ResourceLocation.fromNamespaceAndPath("neoecoae",
            "large_integrated_working_station_interface");

    @Redirect(method = "verifyInternalStructure", at = @At(value = "INVOKE",
            target = "Lcn/dancingsnow/neoecoae/multiblock/calculator/NEIntegratedWorkingStationControllerCalculator;is(Lnet/minecraft/server/level/ServerLevel;Lnet/minecraft/core/BlockPos;Lnet/minecraft/core/Holder;)Z"))
    private static boolean ae2pattern$acceptPatternDiskBus(ServerLevel level, BlockPos pos, Holder<Block> block) {
        if (level.getBlockState(pos).is(block)) {
            return true;
        }
        boolean expectsOriginalInterface = block.unwrapKey()
                .map(key -> key.location().equals(ORIGINAL_INTERFACE_ID))
                .orElse(false);
        return expectsOriginalInterface
                && EcoPatternDiskBusRegistrations.LARGE_BLOCK != null
                && level.getBlockState(pos).is(EcoPatternDiskBusRegistrations.LARGE_BLOCK.get());
    }
}
