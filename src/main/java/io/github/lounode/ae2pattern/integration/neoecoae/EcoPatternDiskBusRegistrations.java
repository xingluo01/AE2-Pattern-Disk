package io.github.lounode.ae2pattern.integration.neoecoae;

import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.inventory.MenuType;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockBehaviour;

import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.event.lifecycle.FMLCommonSetupEvent;
import net.neoforged.neoforge.registries.DeferredBlock;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredItem;
import net.neoforged.neoforge.registries.DeferredRegister;

import appeng.blockentity.AEBaseBlockEntity;
import cn.dancingsnow.neoecoae.api.multiblock.ECOMultiblockParts;
import cn.dancingsnow.neoecoae.blocks.entity.crafting.ECOCraftingPatternBusBlockEntity;

import io.github.lounode.ae2pattern.AE2PatternDisk;

/** 两个 ECO 样板磁盘总线方块（ECO - FD / 大型集成工作站）的整套注册，只在 NEO ECO 在场时由主类调用。 */
public final class EcoPatternDiskBusRegistrations {

    public static final String BLOCK_ID = "eco_fd_pattern_disk_bus";
    public static final String LARGE_BLOCK_ID = "large_integrated_working_station_pattern_disk_bus";

    private static boolean registered;

    public static DeferredBlock<EcoPatternDiskBusBlock> BLOCK;
    public static DeferredItem<BlockItem> ITEM;
    public static DeferredHolder<BlockEntityType<?>, BlockEntityType<EcoPatternDiskBusBlockEntity>> BE;
    public static DeferredBlock<EcoLargeIntegratedWorkingStationPatternDiskBusBlock> LARGE_BLOCK;
    public static DeferredItem<BlockItem> LARGE_ITEM;
    public static DeferredHolder<BlockEntityType<?>, BlockEntityType<EcoLargeIntegratedWorkingStationPatternDiskBusBlockEntity>> LARGE_BE;
    public static DeferredHolder<MenuType<?>, MenuType<EcoPatternDiskBusMenu>> MENU;
    public static DeferredHolder<MenuType<?>, MenuType<EcoLargePatternDiskBusMenu>> LARGE_MENU;

    private EcoPatternDiskBusRegistrations() {}

    public static boolean isRegistered() {
        return registered;
    }

    public static void register(IEventBus modBus) {
        if (registered || !NeoECOSoftDep.isLoaded()) {
            return;
        }
        registered = true;

        var blocks = DeferredRegister.createBlocks(AE2PatternDisk.MOD_ID);
        var items = DeferredRegister.createItems(AE2PatternDisk.MOD_ID);
        var blockEntities = DeferredRegister.create(Registries.BLOCK_ENTITY_TYPE, AE2PatternDisk.MOD_ID);
        var menus = DeferredRegister.create(Registries.MENU, AE2PatternDisk.MOD_ID);

        BLOCK = blocks.register(BLOCK_ID, () -> new EcoPatternDiskBusBlock(
                BlockBehaviour.Properties.ofFullCopy(Blocks.IRON_BLOCK)));
        ITEM = items.registerSimpleBlockItem(BLOCK_ID, BLOCK);
        BE = blockEntities.register(BLOCK_ID, () -> BlockEntityType.Builder
                .of(EcoPatternDiskBusBlockEntity::new, BLOCK.get())
                .build(null));

        LARGE_BLOCK = blocks.register(LARGE_BLOCK_ID, () -> new EcoLargeIntegratedWorkingStationPatternDiskBusBlock(
                BlockBehaviour.Properties.ofFullCopy(Blocks.IRON_BLOCK)
                        .strength(5.0F, 6.0F).requiresCorrectToolForDrops()));
        LARGE_ITEM = items.registerSimpleBlockItem(LARGE_BLOCK_ID, LARGE_BLOCK);
        LARGE_BE = blockEntities.register(LARGE_BLOCK_ID, () -> BlockEntityType.Builder
                .of(EcoLargeIntegratedWorkingStationPatternDiskBusBlockEntity::new, LARGE_BLOCK.get())
                .build(null));

        MENU = menus.register(BLOCK_ID, () -> EcoPatternDiskBusMenu.TYPE);
        LARGE_MENU = menus.register(LARGE_BLOCK_ID, () -> EcoLargePatternDiskBusMenu.TYPE);

        blocks.register(modBus);
        items.register(modBus);
        blockEntities.register(modBus);
        menus.register(modBus);

        modBus.addListener((FMLCommonSetupEvent event) -> event.enqueueWork(() -> {
            AEBaseBlockEntity.registerBlockEntityItem(BE.get(), ITEM.get());
            AEBaseBlockEntity.registerBlockEntityItem(LARGE_BE.get(), LARGE_ITEM.get());
            registerMultiblockPart();
        }));
    }

    /** 注册成 ECO 可替换合成子系统的样板仓语义部件，结构校验才会把本方块当成样板总线。 */
    private static void registerMultiblockPart() {
        ECOMultiblockParts.register(ResourceLocation.fromNamespaceAndPath(AE2PatternDisk.MOD_ID, BLOCK_ID), 0,
                context -> context.state().getBlock() == BLOCK.get()
                        ? ECOMultiblockParts.Part.of(ECOMultiblockParts.Role.PATTERN_STORAGE, null)
                        : null);
    }

    /**
     * AE 方块要显式把方块类与方块实体类型绑起来；同时挂服务端 ticker，让磁盘欠账按秒从网络补扣空白样板。
     */
    @SuppressWarnings({"unchecked", "rawtypes"})
    public static void associateBlockEntities() {
        BLOCK.get().setBlockEntity(
                ECOCraftingPatternBusBlockEntity.class,
                (BlockEntityType<ECOCraftingPatternBusBlockEntity>) (BlockEntityType<?>) BE.get(),
                null,
                (level, pos, state, be) -> ((EcoPatternDiskBusBlockEntity) be).serverTick());
        LARGE_BLOCK.get().setBlockEntity(
                (Class) EcoLargeIntegratedWorkingStationPatternDiskBusBlockEntity.class,
                (BlockEntityType) LARGE_BE.get(),
                null,
                (level, pos, state, be) -> ((EcoLargeIntegratedWorkingStationPatternDiskBusBlockEntity) be).serverTick());
    }
}
