package io.github.lounode.ae2pattern;

import com.mojang.serialization.Codec;

import net.minecraft.core.component.DataComponentType;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.world.item.CreativeModeTab;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.inventory.MenuType;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.registries.DeferredBlock;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredItem;
import net.minecraft.world.item.crafting.CustomRecipe;
import net.minecraft.world.item.crafting.RecipeSerializer;
import net.minecraft.world.item.crafting.SimpleCraftingRecipeSerializer;
import net.neoforged.neoforge.registries.DeferredRegister;

import io.github.lounode.ae2pattern.common.recipe.ClearDiskMarkRecipe;

import appeng.items.parts.PartItem;

import appeng.menu.SlotSemantic;
import appeng.menu.SlotSemantics;
import appeng.api.parts.PartModels;

import io.github.lounode.ae2pattern.common.block.BatchAssemblerBlock;
import io.github.lounode.ae2pattern.common.block.PatternDiskAssemblerBlock;
import io.github.lounode.ae2pattern.common.block.MarkedPatternDiskProviderBlock;
import io.github.lounode.ae2pattern.common.block.PatternDiskProviderBlock;
import io.github.lounode.ae2pattern.common.block.PatternTransfererBlock;
import io.github.lounode.ae2pattern.common.block.entity.BatchAssemblerBlockEntity;
import io.github.lounode.ae2pattern.common.block.entity.PatternDiskAssemblerBlockEntity;
import io.github.lounode.ae2pattern.common.block.entity.MarkedPatternDiskProviderBlockEntity;
import io.github.lounode.ae2pattern.common.block.entity.PatternDiskProviderBlockEntity;
import io.github.lounode.ae2pattern.common.block.entity.PatternTransfererBlockEntity;
import io.github.lounode.ae2pattern.common.item.ExtendedPatternDiskProviderUpgradeItem;
import io.github.lounode.ae2pattern.common.item.PatternDiskItem;
import io.github.lounode.ae2pattern.integration.ae2wtlib.WirelessPatternDiskTerminalItem;
import io.github.lounode.ae2pattern.common.menu.assembler.BatchAssemblerMenu;
import io.github.lounode.ae2pattern.common.menu.assembler.BatchCellConfigMenu;
import io.github.lounode.ae2pattern.common.menu.assembler.PatternDiskAssemblerMenu;
import io.github.lounode.ae2pattern.common.menu.pattern.MarkedPatternDiskProviderMenu;
import io.github.lounode.ae2pattern.common.menu.pattern.PatternDiskProviderMenu;
import io.github.lounode.ae2pattern.common.menu.PatternTransfererMenu;
import io.github.lounode.ae2pattern.common.menu.pattern.PatternDiskEncodingTermMenu;
import io.github.lounode.ae2pattern.common.menu.pattern.PatternDiskManagementTermMenu;
import io.github.lounode.ae2pattern.integration.ae2wtlib.PatternDiskWirelessEncodingTermMenu;
import io.github.lounode.ae2pattern.integration.ae2wtlib.PatternDiskWirelessManagementTermMenu;
import io.github.lounode.ae2pattern.integration.ae2wtlib.CellManagementWirelessTermMenu;
import io.github.lounode.ae2pattern.common.part.PatternDiskEncodingTerminalPart;
import io.github.lounode.ae2pattern.common.part.PatternDiskManagementTerminalPart;
import io.github.lounode.ae2pattern.common.menu.cell.CellManagementTermMenu;
import io.github.lounode.ae2pattern.common.part.CellManagementTerminalPart;
import io.github.lounode.ae2pattern.common.part.MarkedPatternDiskProviderPart;
import io.github.lounode.ae2pattern.common.part.PatternDiskProviderPart;
import io.github.lounode.ae2pattern.api.PatternDiskApi;
import io.github.lounode.ae2pattern.api.PatternDiskContents;
import io.github.lounode.ae2pattern.integration.extendedae_plus.ExtendedAEPlusCompat;
import io.github.lounode.ae2pattern.common.pattern.PatternDiskTier;
import io.github.lounode.ae2pattern.common.menu.cell.SlidingInventoryWindow;

/**
 * Single registration entry point for the AE2 Pattern Disk addon: every {@link DeferredRegister}
 * (items, blocks, block entities, menus, data components, creative tab) and the custom AE2 slot
 * semantics live here so the mod entry only needs one registration call.
 *
 * <p>Prefixes disambiguate the otherwise colliding {@code PATTERN_TRANSFERER / PATTERN_DISK_PROVIDER /
 * PATTERN_DISK_ASSEMBLER} names across the item, block, block-entity and menu registries.</p>
 */
public final class AEPatternRegistries {

    private AEPatternRegistries() {
    }

    // ---- Items ---------------------------------------------------------------

    public static final DeferredRegister.Items ITEMS = DeferredRegister.createItems(AE2PatternDisk.MOD_ID);

    /** Pattern disk items, one per capacity tier. */
    public static final DeferredItem<PatternDiskItem> ITEM_DISK_1K = disk(PatternDiskTier.SIZE_1K);
    public static final DeferredItem<PatternDiskItem> ITEM_DISK_4K = disk(PatternDiskTier.SIZE_4K);
    public static final DeferredItem<PatternDiskItem> ITEM_DISK_16K = disk(PatternDiskTier.SIZE_16K);
    public static final DeferredItem<PatternDiskItem> ITEM_DISK_64K = disk(PatternDiskTier.SIZE_64K);
    public static final DeferredItem<PatternDiskItem> ITEM_DISK_256K = disk(PatternDiskTier.SIZE_256K);

    public static final DeferredItem<PartItem<PatternDiskEncodingTerminalPart>> ITEM_PATTERN_DISK_ENCODING_TERMINAL = createEncodingTerminal();

    /**
     * 样板磁盘管理终端：与编码终端同一套逻辑，只是开自己的菜单、用自己那对模型。那对模型的部件贴图已在模组命名
     * 空间下单独存了一份（当前是编码终端那三张的副本，等专用美术出来再换，两边不再互相影响）。
     */
    public static final DeferredItem<PartItem<PatternDiskManagementTerminalPart>> ITEM_PATTERN_DISK_MANAGEMENT_TERMINAL = createManagementTerminal();

    /**
     * 元件管理终端：列网络里各驱动器与它们的存储元件，右上区是标记区（编辑编码槽里那个元件的分区）。
     * 与两个样板终端不共用基座：升级槽数量、编码槽含义与标记区库存都不一样。
     */
    public static final DeferredItem<PartItem<CellManagementTerminalPart>> ITEM_CELL_MANAGEMENT_TERMINAL = createCellManagementTerminal();

    private static DeferredItem<PartItem<CellManagementTerminalPart>> createCellManagementTerminal() {
        PartModels.registerModels(
                CellManagementTerminalPart.MODEL_OFF,
                CellManagementTerminalPart.MODEL_ON);
        return ITEMS.registerItem("cell_management_terminal",
                props -> new PartItem<>(props, CellManagementTerminalPart.class,
                        CellManagementTerminalPart::new));
    }

    private static DeferredItem<PartItem<PatternDiskManagementTerminalPart>> createManagementTerminal() {
        PartModels.registerModels(
                PatternDiskManagementTerminalPart.MODEL_OFF,
                PatternDiskManagementTerminalPart.MODEL_ON);
        return ITEMS.registerItem("pattern_disk_management_terminal",
                props -> new PartItem<>(props, PatternDiskManagementTerminalPart.class,
                        PatternDiskManagementTerminalPart::new));
    }

    private static DeferredItem<PartItem<PatternDiskEncodingTerminalPart>> createEncodingTerminal() {
        PartModels.registerModels(
                PatternDiskEncodingTerminalPart.MODEL_OFF,
                PatternDiskEncodingTerminalPart.MODEL_ON);
        return ITEMS.registerItem("pattern_disk_encoding_terminal",
                props -> new PartItem<>(props, PatternDiskEncodingTerminalPart.class,
                        PatternDiskEncodingTerminalPart::new));
    }

    /**
     * Panel (cable-attached) form of the ME pattern disk provider. Same provider logic as the block,
     * sharing {@code PatternDiskProviderMenu}, but mounted on a cable like AE2's own cable pattern
     * provider.
     */
    public static final DeferredItem<PartItem<PatternDiskProviderPart>> ITEM_CABLE_PATTERN_DISK_PROVIDER = createPanelProvider();

    /** 标记式供应器的面板形态，逻辑与方块版共用。 */
    public static final DeferredItem<PartItem<MarkedPatternDiskProviderPart>> ITEM_CABLE_MARKED_PROVIDER = createMarkedPanelProvider();

    private static DeferredItem<PartItem<MarkedPatternDiskProviderPart>> createMarkedPanelProvider() {
        PartModels.registerModels(MarkedPatternDiskProviderPart.MODEL);
        return ITEMS.registerItem("cable_marked_pattern_disk_provider",
                props -> new PartItem<>(props, MarkedPatternDiskProviderPart.class,
                        MarkedPatternDiskProviderPart::new));
    }

    private static DeferredItem<PartItem<PatternDiskProviderPart>> createPanelProvider() {
        PartModels.registerModels(PatternDiskProviderPart.MODEL);
        return ITEMS.registerItem("cable_pattern_disk_provider",
                props -> new PartItem<>(props, PatternDiskProviderPart.class,
                        PatternDiskProviderPart::new));
    }

    /**
     * 两个终端的无线版：物品形态，走 AE2WTLib 的无线终端体系（电池、通用无线终端里的切换、热键都由它管）。
     * 物品属性由 AE2WTLib 的 {@code ItemWT} 定死，注册时那个 {@code Properties} 参数用不上；两个物品只
     * 差菜单类型，所以共用同一个物品类。
     */
    /**
     * 两个无线物品的实例：<b>懒创建</b>。
     *
     * <p>{@code Item} 的构造器会往物品注册表写一个 intrusive holder，而那只允许在注册表「正在注册」时
     * 进行——mod 构造期注册表已经冻结，在那里 {@code new} 会抛 {@code IllegalStateException: Registry is
     * already frozen}（一次实机启动即此）。物品注册的 supplier 与 AE2WTLib 的登记回调都在 ITEM 的
     * RegisterEvent 里跑到（{@code AE2wtlibAPIEntrypoint} 就是在那个事件里调 {@code AddTerminalEvent.run()}），
     * 那时注册表是开放的，所以两条路都从这里取：谁先跑到，谁就把实例造出来，另一个拿到同一个。
     *
     * <p>物品属性由 AE2WTLib 的 {@code ItemWT} 定死，注册时那个 {@code Properties} 参数用不上；两个物品
     * 只差菜单类型，所以共用同一个物品类。</p>
     */
    private static WirelessPatternDiskTerminalItem wirelessEncodingItem;
    private static WirelessPatternDiskTerminalItem wirelessManagementItem;
    private static WirelessPatternDiskTerminalItem wirelessCellManagementItem;

    public static WirelessPatternDiskTerminalItem wirelessEncodingItem() {
        if (wirelessEncodingItem == null) {
            wirelessEncodingItem = new WirelessPatternDiskTerminalItem(PatternDiskWirelessEncodingTermMenu.TYPE,
                    "item.ae2_pattern_disk.wireless_pattern_disk_encoding_terminal");
        }
        return wirelessEncodingItem;
    }

    public static WirelessPatternDiskTerminalItem wirelessManagementItem() {
        if (wirelessManagementItem == null) {
            wirelessManagementItem = new WirelessPatternDiskTerminalItem(PatternDiskWirelessManagementTermMenu.TYPE,
                    "item.ae2_pattern_disk.wireless_pattern_disk_management_terminal");
        }
        return wirelessManagementItem;
    }

    /** 无线版元件管理终端与上面两个共用同一个物品类，只有菜单类型不同。 */
    public static WirelessPatternDiskTerminalItem wirelessCellManagementItem() {
        if (wirelessCellManagementItem == null) {
            wirelessCellManagementItem = new WirelessPatternDiskTerminalItem(CellManagementWirelessTermMenu.TYPE,
                    "item.ae2_pattern_disk.wireless_cell_management_terminal");
        }
        return wirelessCellManagementItem;
    }

    public static final DeferredItem<WirelessPatternDiskTerminalItem> ITEM_WIRELESS_PATTERN_DISK_ENCODING_TERMINAL = ITEMS
            .registerItem("wireless_pattern_disk_encoding_terminal", props -> wirelessEncodingItem());

    public static final DeferredItem<WirelessPatternDiskTerminalItem> ITEM_WIRELESS_PATTERN_DISK_MANAGEMENT_TERMINAL = ITEMS
            .registerItem("wireless_pattern_disk_management_terminal", props -> wirelessManagementItem());

    public static final DeferredItem<WirelessPatternDiskTerminalItem> ITEM_WIRELESS_CELL_MANAGEMENT_TERMINAL = ITEMS
            .registerItem("wireless_cell_management_terminal", props -> wirelessCellManagementItem());

    /** 样板磁盘供应器升级：物品贴图复用 block 目录下同名贴图。 */
    public static final DeferredItem<Item> ITEM_EXTENDED_PATTERN_DISK_PROVIDER_UPGRADE = ITEMS
            .registerItem("extended_pattern_disk_provider_upgrade", ExtendedPatternDiskProviderUpgradeItem::new);

    /** Reference to AE2's blank pattern, exposed for the transferer's network return. */
    public static ItemStack blankPattern() {
        return blankPattern(1);
    }

    /** 一叠空白样板；{@code count} 非正时给空栈。 */
    public static ItemStack blankPattern(int count) {
        if (count <= 0) {
            return ItemStack.EMPTY;
        }
        return new ItemStack(net.minecraft.core.registries.BuiltInRegistries.ITEM
                .get(net.minecraft.resources.ResourceLocation.parse("ae2:blank_pattern")), count);
    }

    private static DeferredItem<PatternDiskItem> disk(PatternDiskTier tier) {
        return ITEMS.registerItem("pattern_disk_" + tier.pathSuffix(),
                props -> new PatternDiskItem(props, tier));
    }

    // ---- Blocks --------------------------------------------------------------

    public static final DeferredRegister.Blocks BLOCKS = DeferredRegister.createBlocks(AE2PatternDisk.MOD_ID);

    public static final DeferredBlock<PatternTransfererBlock> BLOCK_TRANSFERER = BLOCKS.register(
            "pattern_transferer",
            PatternTransfererBlock::new);

    public static final DeferredBlock<PatternDiskProviderBlock> BLOCK_PROVIDER = BLOCKS.register(
            "pattern_disk_provider",
            PatternDiskProviderBlock::new);

    /** 标记式供应器：没有磁盘槽，镜像网格上带选中标记的磁盘。 */
    public static final DeferredBlock<MarkedPatternDiskProviderBlock> BLOCK_MARKED_PROVIDER = BLOCKS.register(
            "marked_pattern_disk_provider",
            MarkedPatternDiskProviderBlock::new);

    public static final DeferredBlock<PatternDiskAssemblerBlock> BLOCK_ASSEMBLER = BLOCKS.register(
            "pattern_disk_assembler",
            PatternDiskAssemblerBlock::new);

    public static final DeferredBlock<BatchAssemblerBlock> BLOCK_BATCH_ASSEMBLER = BLOCKS.register(
            "batch_molecular_assembler",
            BatchAssemblerBlock::new);

    /** Block items (registered after the blocks they reference). */
    public static final DeferredItem<net.minecraft.world.item.BlockItem> ITEM_TRANSFERER = ITEMS
            .registerSimpleBlockItem("pattern_transferer", BLOCK_TRANSFERER);
    public static final DeferredItem<net.minecraft.world.item.BlockItem> ITEM_PROVIDER = ITEMS
            .registerSimpleBlockItem("pattern_disk_provider", BLOCK_PROVIDER);
    public static final DeferredItem<net.minecraft.world.item.BlockItem> ITEM_MARKED_PROVIDER = ITEMS
            .registerSimpleBlockItem("marked_pattern_disk_provider", BLOCK_MARKED_PROVIDER);
    public static final DeferredItem<net.minecraft.world.item.BlockItem> ITEM_ASSEMBLER = ITEMS
            .registerSimpleBlockItem("pattern_disk_assembler", BLOCK_ASSEMBLER);
    public static final DeferredItem<net.minecraft.world.item.BlockItem> ITEM_BATCH_ASSEMBLER = ITEMS
            .registerSimpleBlockItem("batch_molecular_assembler", BLOCK_BATCH_ASSEMBLER);

    // ---- Block entities ------------------------------------------------------

    public static final DeferredRegister<BlockEntityType<?>> BLOCK_ENTITIES = DeferredRegister.create(
            Registries.BLOCK_ENTITY_TYPE, AE2PatternDisk.MOD_ID);

    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<PatternTransfererBlockEntity>> BE_TRANSFERER = BLOCK_ENTITIES
            .register(
                    "pattern_transferer",
                    () -> BlockEntityType.Builder.of(
                            PatternTransfererBlockEntity::new,
                            BLOCK_TRANSFERER.get())
                            .build(null));

    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<PatternDiskProviderBlockEntity>> BE_PROVIDER = BLOCK_ENTITIES
            .register(
                    "pattern_disk_provider",
                    () -> BlockEntityType.Builder.of(
                            PatternDiskProviderBlockEntity::new,
                            BLOCK_PROVIDER.get())
                            .build(null));

    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<MarkedPatternDiskProviderBlockEntity>> BE_MARKED_PROVIDER = BLOCK_ENTITIES
            .register(
                    "marked_pattern_disk_provider",
                    () -> BlockEntityType.Builder.of(
                            MarkedPatternDiskProviderBlockEntity::new,
                            BLOCK_MARKED_PROVIDER.get())
                            .build(null));

    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<PatternDiskAssemblerBlockEntity>> BE_ASSEMBLER = BLOCK_ENTITIES
            .register(
                    "pattern_disk_assembler",
                    () -> BlockEntityType.Builder.of(
                            PatternDiskAssemblerBlockEntity::new,
                            BLOCK_ASSEMBLER.get())
                            .build(null));

    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<BatchAssemblerBlockEntity>> BE_BATCH_ASSEMBLER = BLOCK_ENTITIES
            .register(
                    "batch_molecular_assembler",
                    () -> BlockEntityType.Builder.of(
                            BatchAssemblerBlockEntity::new,
                            BLOCK_BATCH_ASSEMBLER.get())
                            .build(null));

    // ---- Menus ---------------------------------------------------------------

    public static final DeferredRegister<MenuType<?>> MENUS = DeferredRegister.create(Registries.MENU,
            AE2PatternDisk.MOD_ID);

    public static final DeferredHolder<MenuType<?>, MenuType<PatternTransfererMenu>> MENU_TRANSFERER = MENUS
            .register("pattern_transferer", () -> PatternTransfererMenu.TYPE);

    public static final DeferredHolder<MenuType<?>, MenuType<PatternDiskProviderMenu>> MENU_PROVIDER = MENUS
            .register("pattern_disk_provider", () -> PatternDiskProviderMenu.TYPE);

    public static final DeferredHolder<MenuType<?>, MenuType<MarkedPatternDiskProviderMenu>> MENU_MARKED_PROVIDER = MENUS
            .register("marked_pattern_disk_provider", () -> MarkedPatternDiskProviderMenu.TYPE);

    public static final DeferredHolder<MenuType<?>, MenuType<PatternDiskAssemblerMenu>> MENU_ASSEMBLER = MENUS
            .register("pattern_disk_assembler", () -> PatternDiskAssemblerMenu.TYPE);

    public static final DeferredHolder<MenuType<?>, MenuType<BatchAssemblerMenu>> MENU_BATCH_ASSEMBLER = MENUS
            .register("batch_molecular_assembler", () -> BatchAssemblerMenu.TYPE);

    public static final DeferredHolder<MenuType<?>, MenuType<BatchCellConfigMenu>> MENU_BATCH_CELL_CONFIG = MENUS
            .register("batch_cell_config", () -> BatchCellConfigMenu.TYPE);

    public static final DeferredHolder<MenuType<?>, MenuType<PatternDiskEncodingTermMenu>> MENU_PATTERN_DISK_ENCODING_TERMINAL = MENUS
            .register("pattern_disk_encoding_terminal", () -> PatternDiskEncodingTermMenu.TYPE);

    public static final DeferredHolder<MenuType<?>, MenuType<PatternDiskManagementTermMenu>> MENU_PATTERN_DISK_MANAGEMENT_TERMINAL = MENUS
            .register("pattern_disk_management_terminal", () -> PatternDiskManagementTermMenu.TYPE);

    public static final DeferredHolder<MenuType<?>, MenuType<PatternDiskWirelessEncodingTermMenu>> MENU_WIRELESS_PATTERN_DISK_ENCODING_TERMINAL = MENUS
            .register("wireless_pattern_disk_encoding_terminal", () -> PatternDiskWirelessEncodingTermMenu.TYPE);

    public static final DeferredHolder<MenuType<?>, MenuType<PatternDiskWirelessManagementTermMenu>> MENU_WIRELESS_PATTERN_DISK_MANAGEMENT_TERMINAL = MENUS
            .register("wireless_pattern_disk_management_terminal", () -> PatternDiskWirelessManagementTermMenu.TYPE);

    public static final DeferredHolder<MenuType<?>, MenuType<CellManagementTermMenu>> MENU_CELL_MANAGEMENT_TERMINAL = MENUS
            .register("cell_management_terminal", () -> CellManagementTermMenu.TYPE);

    public static final DeferredHolder<MenuType<?>, MenuType<CellManagementWirelessTermMenu>> MENU_WIRELESS_CELL_MANAGEMENT_TERMINAL = MENUS
            .register("wireless_cell_management_terminal", () -> CellManagementWirelessTermMenu.TYPE);

    // ---- Data components -----------------------------------------------------

    public static final DeferredRegister.DataComponents COMPONENTS = DeferredRegister.createDataComponents(
            Registries.DATA_COMPONENT_TYPE, AE2PatternDisk.MOD_ID);

    /** Whether a disk is locked to a single pattern type. Type value is the AE2 encoded pattern item id. */
    public static final DeferredHolder<DataComponentType<?>, DataComponentType<String>> DISK_TYPE = COMPONENTS
            .registerComponentType(
                    "disk_type",
                    builder -> builder.persistent(Codec.STRING).networkSynchronized(ByteBufCodecs.STRING_UTF8));

    /** Capacity tier of the disk (number of patterns it can hold). */
    public static final DeferredHolder<DataComponentType<?>, DataComponentType<Integer>> DISK_CAPACITY = COMPONENTS
            .registerComponentType(
                    "disk_capacity",
                    builder -> builder.persistent(Codec.INT).networkSynchronized(ByteBufCodecs.VAR_INT));

    /** The typed, capacity-bounded list of encoded patterns stored on a disk. */
    public static final DeferredHolder<DataComponentType<?>, DataComponentType<PatternDiskContents>> DISK_CONTENTS = COMPONENTS
            .registerComponentType(
                    "disk_contents",
                    builder -> builder.persistent(PatternDiskContents.CODEC)
                            .networkSynchronized(PatternDiskContents.STREAM_CODEC));

    /** 谐振样板磁盘当前选中的盘内槽位（0 起，客户端/服务端共用；缺省为 0）。 */
    public static final DeferredHolder<DataComponentType<?>, DataComponentType<Integer>> RESONATING_DISK_SELECTED_SLOT = COMPONENTS
            .registerComponentType(
                    "resonating_disk_selected_slot",
                    builder -> builder.persistent(Codec.INT).networkSynchronized(ByteBufCodecs.VAR_INT));

    /**
     * 内存卡里随卡携带的供应器设置：阻挡三档、发配倍增、产物抽取，以及标记式设备的选中标记。
     * AE2 的 {@code Settings} 枚举装不下这几项，复制/粘贴只能自带一段组件。
     */
    public static final DeferredHolder<DataComponentType<?>, DataComponentType<CompoundTag>> MEMORY_CARD_SETTINGS = COMPONENTS
            .registerComponentType("memory_card_settings",
                    builder -> builder.persistent(CompoundTag.CODEC)
                            .networkSynchronized(ByteBufCodecs.COMPOUND_TAG));

    /** Custom prefix bound to a disk (disk renamed to this prefix, used for prefix-filtering). */
    public static final DeferredHolder<DataComponentType<?>, DataComponentType<String>> DISK_PREFIX = COMPONENTS
            .registerComponentType(
                    "disk_prefix",
                    builder -> builder.persistent(Codec.STRING).networkSynchronized(ByteBufCodecs.STRING_UTF8));

    /**
     * 无线终端的编码状态（网格内容、模式、开关）：存在物品上而不是世界里，于是终端跟着物品走。
     * 面板形态用不上它（那支写部件的 NBT）。
     */
    public static final DeferredHolder<DataComponentType<?>, DataComponentType<CompoundTag>> WIRELESS_TERMINAL_LOGIC = COMPONENTS
            .registerComponentType("wireless_terminal_logic",
                    builder -> builder.persistent(CompoundTag.CODEC)
                            .networkSynchronized(ByteBufCodecs.COMPOUND_TAG));

    /**
     * 无线元件管理终端的状态：编码槽里那张元件（一格）。与 {@link #WIRELESS_TERMINAL_LOGIC} 同构，只是装的
     * 不是样板编码状态。面板形态用不上它（那一支写部件的 NBT）。
     */
    public static final DeferredHolder<DataComponentType<?>, DataComponentType<CompoundTag>> WIRELESS_CELL_TERMINAL = COMPONENTS
            .registerComponentType("wireless_cell_terminal",
                    builder -> builder.persistent(CompoundTag.CODEC)
                            .networkSynchronized(ByteBufCodecs.COMPOUND_TAG));

    // ---- Creative tab --------------------------------------------------------

    /** 配方序列化器：目前只有洗标记这一个（见 ClearDiskMarkRecipe）。 */
    public static final DeferredRegister<RecipeSerializer<?>> RECIPE_SERIALIZERS = DeferredRegister
            .create(Registries.RECIPE_SERIALIZER, AE2PatternDisk.MOD_ID);

    /** 洗掉样板磁盘标记的配方。 */
    public static final DeferredHolder<RecipeSerializer<?>, RecipeSerializer<ClearDiskMarkRecipe>> CLEAR_DISK_MARK = RECIPE_SERIALIZERS
            .register("clear_disk_mark", () -> new SimpleCraftingRecipeSerializer<>(ClearDiskMarkRecipe::new));

    public static final DeferredRegister<CreativeModeTab> TABS = DeferredRegister.create(
            Registries.CREATIVE_MODE_TAB, AE2PatternDisk.MOD_ID);

    public static final DeferredHolder<CreativeModeTab, CreativeModeTab> MAIN_TAB = TABS.register(
            "main",
            () -> CreativeModeTab.builder()
                    .title(Component.translatable("itemGroup.ae2_pattern_disk"))
                    .icon(() -> new ItemStack(ITEM_DISK_1K.get()))
                    .displayItems((params, output) -> {
                        output.accept(ITEM_DISK_1K.get());
                        output.accept(ITEM_DISK_4K.get());
                        output.accept(ITEM_DISK_16K.get());
                        output.accept(ITEM_DISK_64K.get());
                        output.accept(ITEM_DISK_256K.get());
                        output.accept(ITEM_TRANSFERER.get());
                        output.accept(ITEM_PROVIDER.get());
                        output.accept(ITEM_EXTENDED_PATTERN_DISK_PROVIDER_UPGRADE.get());
                        // 面板（贴电缆）形态紧跟它的方块形态；自装配那两件再跟在同族的两形态之后。
                        // 自装配只在 AE2 Crystal Science 在场时注册，创造页也跟着它出现。
                        output.accept(ITEM_CABLE_PATTERN_DISK_PROVIDER.get());
                        output.accept(ITEM_MARKED_PROVIDER.get());
                        output.accept(ITEM_CABLE_MARKED_PROVIDER.get());
                        if (net.neoforged.fml.ModList.get().isLoaded("ae2lt")) {
                            output.accept(io.github.lounode.ae2pattern.integration.ae2lt.overloaded
                                    .OverloadedPatternDiskProviderRegistrations.ITEM.get());
                            if (io.github.lounode.ae2pattern.integration.ae2lt.matrix
                                    .Ae2ltMatrixPatternDiskStorageRegistrations.isRegistered()) {
                                output.accept(io.github.lounode.ae2pattern.integration.ae2lt.matrix
                                        .Ae2ltMatrixPatternDiskStorageRegistrations.ITEM.get());
                            }
                        }
                        if (net.neoforged.fml.ModList.get().isLoaded("ae2ltpp")) {
                            output.accept(io.github.lounode.ae2pattern.integration.ae2lt.packaged
                                    .PackagedPatternDiskProviderRegistrations.ITEM.get());
                            output.accept(io.github.lounode.ae2pattern.integration.ae2lt.packaged
                                    .PackagedPatternDiskProviderRegistrations.ITEM_WIRELESS.get());
                        }
                        if (MeteoritePatternProviderRegistrations.isRegistered()) {
                            output.accept(MeteoritePatternProviderRegistrations.ITEM.get());
                            output.accept(MeteoritePatternProviderRegistrations.ITEM_PART.get());
                        }
                        if (io.github.lounode.ae2pattern.integration.ae2cs.resonating
                                .ResonatingPatternDiskProviderRegistrations.isRegistered()) {
                            output.accept(io.github.lounode.ae2pattern.integration.ae2cs.resonating
                                    .ResonatingPatternDiskProviderRegistrations.ITEM.get());
                            output.accept(io.github.lounode.ae2pattern.integration.ae2cs.resonating
                                    .ResonatingPatternDiskProviderRegistrations.ITEM_PART.get());
                        }
                        if (io.github.lounode.ae2pattern.integration.extendedae
                                .AssemblerMatrixPatternDiskCoreRegistrations.isRegistered()) {
                            output.accept(io.github.lounode.ae2pattern.integration.extendedae
                                    .AssemblerMatrixPatternDiskCoreRegistrations.ITEM.get());
                        }
                        if (io.github.lounode.ae2pattern.integration.neoecoae
                                .EcoPatternDiskBusRegistrations.isRegistered()) {
                            output.accept(io.github.lounode.ae2pattern.integration.neoecoae
                                    .EcoPatternDiskBusRegistrations.ITEM.get());
                            output.accept(io.github.lounode.ae2pattern.integration.neoecoae
                                    .EcoPatternDiskBusRegistrations.LARGE_ITEM.get());
                        }
                        output.accept(ITEM_ASSEMBLER.get());
                        output.accept(ITEM_BATCH_ASSEMBLER.get());
                        output.accept(ITEM_PATTERN_DISK_ENCODING_TERMINAL.get());
                        output.accept(ITEM_PATTERN_DISK_MANAGEMENT_TERMINAL.get());
                        output.accept(ITEM_CELL_MANAGEMENT_TERMINAL.get());
                        output.accept(ITEM_WIRELESS_PATTERN_DISK_ENCODING_TERMINAL.get());
                        output.accept(ITEM_WIRELESS_PATTERN_DISK_MANAGEMENT_TERMINAL.get());
                        output.accept(ITEM_WIRELESS_CELL_MANAGEMENT_TERMINAL.get());
                    })
                    .build());

    // ---- Slot semantics ------------------------------------------------------

    /**
     * Custom slot semantics, using our mod-id prefix as required by AE2's
     * {@link SlotSemantics#register(String, boolean)} contract.
     */
    /** Six input slots: accept encoded patterns or populated pattern disks. */
    public static final SlotSemantic TRANSFER_INPUT = SlotSemantics.register("ae2_pattern_disk:transfer_input", false);

    /** The target pattern disk slot that receives transferred patterns. */
    public static final SlotSemantic TRANSFER_APPLICATION = SlotSemantics.register(
            "ae2_pattern_disk:transfer_application", false);

    /** Temporary output slot for blank patterns before they are returned to the ME network. */
    public static final SlotSemantic TRANSFER_BLANK_OUTPUT = SlotSemantics.register(
            "ae2_pattern_disk:transfer_blank_output", false);

    /** Disk slots on the pattern disk provider. */
    public static final SlotSemantic PROVIDER_DISK = SlotSemantics.register(
            "ae2_pattern_disk:provider_disk", false);

    /**
     * Crafting grid slots of each assembler unit (each unit gets its own semantic so the ScreenStyle
     * JSON can lay out every unit's 3x3 grid at the shared EAE page position).
     */
    public static final SlotSemantic[] ASSEMBLER_GRID = new SlotSemantic[8];

    /**
     * Per-unit encoded-pattern display slot (mirrors what the page is currently assembling), one slot per
     * CraftUnit so each page can show its own sample pattern independently.
     */
    public static final SlotSemantic[] ASSEMBLER_PATTERN = new SlotSemantic[8];

    /**
     * Storage-cell slots of the batch molecular assembler (private material/product buffer). One
     * semantic carries all nine slots so the screen JSON can lay them out as a grid.
     */
    public static final SlotSemantic BATCH_CELL = SlotSemantics.register("ae2_pattern_disk:batch_cell", false);

    /** Pattern-disk slots of the batch molecular assembler (shared recipe pool source). */
    public static final SlotSemantic CHISELING_INPUT = SlotSemantics.register(
            "ae2_pattern_disk:chiseling_input", false);

    public static final SlotSemantic BATCH_DISK = SlotSemantics.register("ae2_pattern_disk:batch_disk", false);

    /** 元件管理终端的元件编码槽（一格：正在编辑的那个元件，标记区改的就是它）。 */
    public static final SlotSemantic CELL_ENCODE = SlotSemantics.register("ae2_pattern_disk:cell_encode", false);

    /** 元件升级槽的 6 个格位由本类自己建（语义是 {@link AEPatternRegistries#CELL_UPGRADE}，不是 AE2 的 UPGRADE）。 */
    public static final SlotSemantic CELL_UPGRADE = SlotSemantics.register(
            "ae2_pattern_disk:cell_upgrade", false);

    /**
     * 元件标记区的 7 个列语义（每列 VERTICAL 三格）。
     *
     * <p>为什么一列一个语义：{@code SlotGridLayout} 只有 3/2/9 列与横竖四种排法，没有 7 列档；要用一条语义
     * 摆出 7&times;3 的窗口，就得在屏幕里每帧手改 {@code Slot.x/y}。列语义让坐标留在样式文档里，滚动只挪窗口
     * 起点（见 {@code SlidingInventoryWindow}）。</p>
     */
    public static final SlotSemantic[] CELL_MARKER_COLUMN = new SlotSemantic[7];

    static {
        for (int i = 0; i < 8; i++) {
            ASSEMBLER_GRID[i] = SlotSemantics.register("ae2_pattern_disk:assembler_grid_" + i, false);
            ASSEMBLER_PATTERN[i] = SlotSemantics.register("ae2_pattern_disk:assembler_pattern_" + i, false);
        }
        for (int i = 0; i < CELL_MARKER_COLUMN.length; i++) {
            CELL_MARKER_COLUMN[i] = SlotSemantics.register("ae2_pattern_disk:cell_marker_c" + i, false);
        }
    }

    /** Registers every DeferredRegister on the given mod event bus. */
    public static void register(IEventBus modBus) {
        ITEMS.register(modBus);
        BLOCKS.register(modBus);
        BLOCK_ENTITIES.register(modBus);
        MENUS.register(modBus);
        COMPONENTS.register(modBus);
        TABS.register(modBus);
        RECIPE_SERIALIZERS.register(modBus);

        // 闪电科技（ae2lt）在场才注册过载样板磁盘供应器。用全限定名调用，主注册类不直接 import 该包，
        // 缺席时这里不会触发那些类的加载。
        if (net.neoforged.fml.ModList.get().isLoaded("ae2lt")) {
            io.github.lounode.ae2pattern.integration.ae2lt.overloaded.OverloadedPatternDiskProviderRegistrations
                    .register(modBus);
            io.github.lounode.ae2pattern.integration.ae2lt.matrix.Ae2ltMatrixPatternDiskStorageRegistrations
                    .register(modBus);
        }
        if (net.neoforged.fml.ModList.get().isLoaded("ae2ltpp")) {
            io.github.lounode.ae2pattern.integration.ae2lt.packaged.PackagedPatternDiskProviderRegistrations
                    .register(modBus);
        }

        // 传方法引用而不是调用结果：物品要等登记回调触发时才构造——物品构造器会往注册表写 intrusive
        // holder，那只允许在注册表「正在注册」时进行，而这里的调用点在模组构造期（注册表已冻结，
        // 立刻 new 会抛 IllegalStateException: Registry is already frozen）。
        io.github.lounode.ae2pattern.integration.ae2wtlib.WirelessTerminalRegistrations.register(
                AEPatternRegistries::wirelessEncodingItem, AEPatternRegistries::wirelessManagementItem,
                AEPatternRegistries::wirelessCellManagementItem);

        // The api resolves the component through the holder, so it is handed the holder itself - a
        // DeferredHolder is not populated until the registry events run, and reads happen after that.
        PatternDiskApi.bindDiskContentsComponent(DISK_CONTENTS);

        PatternDiskApi.setExternalUploadPolicy(ExtendedAEPlusCompat.asUploadPolicy());
    }
}
