package io.github.lounode.ae2pattern.integration.neoecoae;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;

import appeng.api.networking.IGrid;
import appeng.api.upgrades.IUpgradeInventory;

import cn.dancingsnow.neoecoae.api.multiblock.ECOMultiblockReplacement;
import cn.dancingsnow.neoecoae.blocks.entity.ECOLargeIntegratedWorkingStationBlockEntity;
import cn.dancingsnow.neoecoae.blocks.entity.ECOLargeIntegratedWorkingStationInterfaceBlockEntity;
import cn.dancingsnow.neoecoae.blocks.entity.LargeWorkstationPatternProvider;
import cn.dancingsnow.neoecoae.blocks.entity.crafting.ECOCraftingPatternBusBlockEntity;
import cn.dancingsnow.neoecoae.blocks.entity.crafting.ECOCraftingSystemBlockEntity;
import cn.dancingsnow.neoecoae.multiblock.cluster.NECraftingCluster;
import cn.dancingsnow.neoecoae.multiblock.cluster.NEIntegratedWorkingStationCluster;

import io.github.lounode.ae2pattern.common.logic.ProviderUpgradeInteractions;
import io.github.lounode.ae2pattern.common.logic.UpgradeItemSupport;
import io.github.lounode.ae2pattern.common.logic.UpgradeUseHandler;

/**
 * NEO ECO multiblock targets of the pattern disk provider upgrade item.
 *
 * <p>Only loaded when NEO ECO is present (registered from the guarded branch in the mod constructor).</p>
 */
public final class NeoECOUpgradeHandlers {

    private static final ResourceLocation CRAFTING_PATTERN_BUS_ID = ResourceLocation
            .parse("neoecoae:crafting_pattern_bus");
    private static final ResourceLocation LARGE_STATION_INTERFACE_ID = ResourceLocation
            .parse("neoecoae:large_integrated_working_station_interface");

    private NeoECOUpgradeHandlers() {}

    public static void register() {
        ProviderUpgradeInteractions.registerSpecialHandler("neoecoae:crafting_system_l4",
                new CraftingSystemHandler());
        ProviderUpgradeInteractions.registerSpecialHandler("neoecoae:crafting_system_l6",
                new CraftingSystemHandler());
        ProviderUpgradeInteractions.registerSpecialHandler("neoecoae:crafting_system_l9",
                new CraftingSystemHandler());
        ProviderUpgradeInteractions.registerSpecialHandler("neoecoae:integrated_working_station",
                new LargeWorkstationHandler());
    }

    /** ECO - 可拓展合成子系统主机：把普通样板总线替换为 ECO - FD 智能样板磁盘总线。 */
    private static final class CraftingSystemHandler implements UpgradeUseHandler {

        @Override
        public int upgrade(ServerLevel level, BlockPos clickedPos, ServerPlayer player, ItemStack stack,
                boolean bulk) {
            if (!(level.getBlockEntity(clickedPos) instanceof ECOCraftingSystemBlockEntity controller)
                    || !controller.isFormed()) {
                return 0;
            }
            NECraftingCluster cluster = controller.getCluster();
            if (cluster == null || cluster.isDestroyed()) {
                return 0;
            }

            List<BlockPos> candidates = new ArrayList<>();
            var members = cluster.getBlockEntities();
            while (members.hasNext()) {
                BlockEntity member = members.next();
                if (member instanceof ECOCraftingPatternBusBlockEntity
                        && !(member instanceof EcoPatternDiskBusBlockEntity)
                        && CRAFTING_PATTERN_BUS_ID
                                .equals(BuiltInRegistries.BLOCK.getKey(member.getBlockState().getBlock()))) {
                    candidates.add(member.getBlockPos());
                }
            }
            Collections.sort(candidates);

            int limit = UpgradeItemSupport.maxReplacements(player, stack, candidates.size(), bulk);
            if (limit <= 0 || !EcoPatternDiskBusRegistrations.isRegistered()) {
                return 0;
            }
            var diskBusBlock = EcoPatternDiskBusRegistrations.BLOCK.get();
            if (diskBusBlock == null) {
                return 0;
            }

            // 必须在销毁集群之前收集：集群销毁后旧总线的主节点可能已脱离网络，届时再取 grid 会拿不到存储。
            List<BusContent> contents = new ArrayList<>(candidates.size());
            for (BlockPos pos : candidates) {
                if (level.getBlockEntity(pos) instanceof ECOCraftingPatternBusBlockEntity bus
                        && !(bus instanceof EcoPatternDiskBusBlockEntity)) {
                    List<ItemStack> drops = new ArrayList<>();
                    UpgradeItemSupport.collectInventory(bus.getPatternSlotInventory(), drops);
                    contents.add(new BusContent(pos, bus.getMainNode().getGrid(), drops));
                }
            }
            if (contents.isEmpty()) {
                return 0;
            }
            limit = Math.min(limit, contents.size());

            ECOMultiblockReplacement.Session session;
            try {
                session = ECOMultiblockReplacement.begin(level, clickedPos,
                        contents.stream().map(BusContent::pos).toList(), 20);
            } catch (IllegalStateException e) {
                return 0;
            }

            int replaced = 0;
            try {
                for (BusContent content : contents) {
                    if (replaced >= limit) {
                        break;
                    }
                    BlockPos pos = content.pos();
                    BlockState expected = level.getBlockState(pos);
                    if (!CRAFTING_PATTERN_BUS_ID.equals(BuiltInRegistries.BLOCK.getKey(expected.getBlock()))) {
                        continue;
                    }
                    BlockEntity be = level.getBlockEntity(pos);
                    if (!(be instanceof ECOCraftingPatternBusBlockEntity bus)
                            || be instanceof EcoPatternDiskBusBlockEntity) {
                        continue;
                    }

                    BlockState replacement = UpgradeItemSupport.copySharedProperties(expected,
                            diskBusBlock.defaultBlockState());
                    if (!session.replace(pos, expected, replacement)) {
                        continue;
                    }
                    UpgradeItemSupport.returnToNetwork(level, pos, content.grid(), player, content.drops());
                    replaced++;
                }
            } finally {
                session.close();
            }
            return replaced;
        }

        private record BusContent(BlockPos pos, IGrid grid, List<ItemStack> drops) {}
    }

    /** 已成型的 ECO - 集成工作站：把通信接口位置替换为大型集成工作站智能样板磁盘总线。 */
    private static final class LargeWorkstationHandler implements UpgradeUseHandler {

        @Override
        public int upgrade(ServerLevel level, BlockPos clickedPos, ServerPlayer player, ItemStack stack,
                boolean bulk) {
            if (!(level.getBlockEntity(clickedPos) instanceof ECOLargeIntegratedWorkingStationBlockEntity controller)
                    || !controller.isFormed()) {
                return 0;
            }
            NEIntegratedWorkingStationCluster cluster = controller.getCluster();
            if (cluster == null || cluster.isDestroyed()) {
                return 0;
            }
            if (!(cluster.getCommunication() instanceof ECOLargeIntegratedWorkingStationInterfaceBlockEntity iface)) {
                return 0;
            }
            BlockPos pos = iface.getBlockPos();
            BlockState expected = level.getBlockState(pos);
            if (!LARGE_STATION_INTERFACE_ID.equals(BuiltInRegistries.BLOCK.getKey(expected.getBlock()))
                    || !EcoPatternDiskBusRegistrations.isRegistered()) {
                return 0;
            }
            var diskBusBlock = EcoPatternDiskBusRegistrations.LARGE_BLOCK.get();
            if (diskBusBlock == null) {
                return 0;
            }

            List<ItemStack> drops = new ArrayList<>();
            LargeWorkstationPatternProvider provider = iface.getWorkstationProvider();
            var patterns = provider.getMenuPatternInventory();
            UpgradeItemSupport.collectInventory(patterns, drops);
            UpgradeItemSupport.clearInventory(patterns);
            provider.addDrops(drops);
            provider.clearContent();
            IUpgradeInventory upgrades = iface.getUpgrades();
            UpgradeItemSupport.collectInventory(upgrades, drops);
            UpgradeItemSupport.clearInventory(upgrades);
            IGrid grid = iface.getMainNode().getGrid();
            UpgradeItemSupport.returnToNetwork(level, pos, grid, player, drops);

            controller.disconnect(false);
            BlockState replacement = UpgradeItemSupport.copySharedProperties(expected,
                    diskBusBlock.defaultBlockState());
            if (!level.setBlock(pos, replacement, Block.UPDATE_ALL)) {
                controller.rebuildMultiblock();
                return 0;
            }
            controller.rebuildMultiblock();
            return 1;
        }
    }
}
