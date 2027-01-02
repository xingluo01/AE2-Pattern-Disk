package io.github.lounode.ae2pattern.integration.extendedae;

import com.glodblock.github.extendedae.common.tileentities.matrix.TileAssemblerMatrixPattern;
import net.minecraft.core.registries.Registries;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.level.block.entity.BlockEntityType;

import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.event.lifecycle.FMLCommonSetupEvent;
import net.neoforged.neoforge.registries.DeferredBlock;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredItem;
import net.neoforged.neoforge.registries.DeferredRegister;

import appeng.blockentity.AEBaseBlockEntity;

import io.github.lounode.ae2pattern.AE2PatternDisk;

/** 装配矩阵样板磁盘核心的整套注册，只在 ExtendedAE 在场时由主类调用。 */
public final class AssemblerMatrixPatternDiskCoreRegistrations {

    private static boolean registered;

    public static DeferredBlock<AssemblerMatrixPatternDiskCoreBlock> BLOCK;
    public static DeferredItem<BlockItem> ITEM;
    public static DeferredHolder<BlockEntityType<?>, BlockEntityType<AssemblerMatrixPatternDiskCoreBlockEntity>> BE;

    private AssemblerMatrixPatternDiskCoreRegistrations() {}

    public static boolean isRegistered() {
        return registered;
    }

    public static void register(IEventBus modBus) {
        if (registered || !ExtendedAESoftDep.isLoaded()) {
            return;
        }
        registered = true;

        var blocks = DeferredRegister.createBlocks(AE2PatternDisk.MOD_ID);
        var items = DeferredRegister.createItems(AE2PatternDisk.MOD_ID);
        var blockEntities = DeferredRegister.create(Registries.BLOCK_ENTITY_TYPE, AE2PatternDisk.MOD_ID);

        BLOCK = blocks.register("assembler_matrix_pattern_disk_core", AssemblerMatrixPatternDiskCoreBlock::new);
        ITEM = items.registerSimpleBlockItem("assembler_matrix_pattern_disk_core", BLOCK);
        BE = blockEntities.register("assembler_matrix_pattern_disk_core", () -> BlockEntityType.Builder
                .of(AssemblerMatrixPatternDiskCoreBlockEntity::new, BLOCK.get())
                .build(null));

        blocks.register(modBus);
        items.register(modBus);
        blockEntities.register(modBus);

        modBus.addListener((FMLCommonSetupEvent event) -> event.enqueueWork(
                () -> AEBaseBlockEntity.registerBlockEntityItem(BE.get(), ITEM.get())));
    }

    /**
     * AE 方块要显式把方块类与方块实体类型绑起来，否则放置出来的方块不会创建方块实体；
     * 同时挂上服务端 ticker，让带欠账的样板磁盘按秒从网络补扣空白样板。
     */
    @SuppressWarnings("unchecked")
    public static void associateBlockEntities() {
        // 本模组方块继承自 EAE 的 BlockAssemblerMatrixPattern，泛型参数固定为 TileAssemblerMatrixPattern；
        // 绑定类用父类以便 AE2 的 getBlockEntity 能识别子类实体，实际方块实体类型仍指向本模组注册的 BE。
        BLOCK.get().setBlockEntity(
                TileAssemblerMatrixPattern.class,
                (BlockEntityType<TileAssemblerMatrixPattern>) (BlockEntityType<?>) BE.get(),
                null,
                (level, pos, state, be) -> ((AssemblerMatrixPatternDiskCoreBlockEntity) be).serverTick());
    }
}
