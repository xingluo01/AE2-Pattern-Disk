package io.github.lounode.ae2pattern.integration.ae2lt.matrix;

import net.minecraft.core.registries.Registries;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.ModList;
import net.neoforged.neoforge.registries.DeferredBlock;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredItem;
import net.neoforged.neoforge.registries.DeferredRegister;

import com.moakiee.ae2lt.registry.ModBlocks;

import io.github.lounode.ae2pattern.AE2PatternDisk;
import io.github.lounode.ae2pattern.api.PatternDiskApi;

/** 天枢物质扭曲矩阵样板磁盘仓的整套注册，只在 AE2 Lightning Tech 在场时调用。 */
public final class Ae2ltMatrixPatternDiskStorageRegistrations {

    private static boolean registered;

    public static DeferredBlock<MatterWarpingMatrixPatternDiskStorageBlock> BLOCK;
    public static DeferredItem<BlockItem> ITEM;
    public static DeferredHolder<BlockEntityType<?>, BlockEntityType<MatterWarpingMatrixPatternDiskStorageBlockEntity>> BE;

    private Ae2ltMatrixPatternDiskStorageRegistrations() {}

    public static boolean isRegistered() {
        return registered;
    }

    public static void register(IEventBus modBus) {
        if (registered || !ModList.get().isLoaded("ae2lt")) {
            return;
        }
        registered = true;

        var blocks = DeferredRegister.createBlocks(AE2PatternDisk.MOD_ID);
        var items = DeferredRegister.createItems(AE2PatternDisk.MOD_ID);
        var blockEntities = DeferredRegister.create(Registries.BLOCK_ENTITY_TYPE, AE2PatternDisk.MOD_ID);

        BLOCK = blocks.register("matter_warping_matrix_pattern_disk_storage", () ->
                new MatterWarpingMatrixPatternDiskStorageBlock(BlockBehaviorProperties.copyT1()));
        ITEM = items.registerSimpleBlockItem("matter_warping_matrix_pattern_disk_storage", BLOCK);
        BE = blockEntities.register("matter_warping_matrix_pattern_disk_storage", () -> BlockEntityType.Builder
                .of(MatterWarpingMatrixPatternDiskStorageBlockEntity::new, BLOCK.get())
                .build(null));

        blocks.register(modBus);
        items.register(modBus);
        blockEntities.register(modBus);

        PatternDiskApi.registerDiskHost(new Ae2ltMatrixDiskHostCollector()::collect);
    }

    /** 仿上游 T1 样板仓的方块属性（上游属性字段是私有的，只能整份复制）。 */
    private static final class BlockBehaviorProperties {
        private BlockBehaviorProperties() {}

        static net.minecraft.world.level.block.state.BlockBehaviour.Properties copyT1() {
            return net.minecraft.world.level.block.state.BlockBehaviour.Properties
                    .ofFullCopy(ModBlocks.MATTER_WARPING_MATRIX_PATTERN_STORAGE_T1.get());
        }
    }
}
