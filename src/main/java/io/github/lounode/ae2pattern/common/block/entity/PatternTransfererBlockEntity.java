package io.github.lounode.ae2pattern.common.block.entity;

import java.util.List;

import org.jetbrains.annotations.Nullable;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;

import appeng.api.networking.GridFlags;
import appeng.api.networking.IManagedGridNode;
import appeng.api.networking.security.IActionSource;
import appeng.api.upgrades.IUpgradeInventory;
import appeng.api.upgrades.IUpgradeableObject;
import appeng.api.upgrades.UpgradeInventories;
import appeng.blockentity.grid.AENetworkedBlockEntity;
import appeng.me.helpers.MachineSource;
import appeng.util.inv.AppEngInternalInventory;
import appeng.util.inv.InternalInventoryHost;

import io.github.lounode.ae2pattern.AEPatternRegistries;
import io.github.lounode.ae2pattern.common.logic.TransferSlotRules;
import io.github.lounode.ae2pattern.common.logic.TransfererItemHandler;
import io.github.lounode.ae2pattern.common.logic.TransfererOperations;
import io.github.lounode.ae2pattern.common.pattern.TransferDirection;
import io.github.lounode.ae2pattern.common.pattern.TransferMode;

/**
 * Block entity for the pattern transferer.
 *
 * <p>Inventory layout (6 input + 6 application + 1 output):</p>
 * <ul>
 *   <li>6 input slots (index 0..5): left side; holds encoded patterns or pattern disks depending on the mode.</li>
 *   <li>6 application slots (index 6..11): right side; target pattern disks, or the export output in EXPORT direction.</li>
 *   <li>1 output slot (index 12): temporary storage for blank patterns produced when patterns are written to disks.</li>
 * </ul>
 *
 * <p>方向与子模式决定各槽位收什么、搬运怎么做，规则统一在 {@link TransferSlotRules} 与
 * {@link TransfererOperations}。对外自动化经 {@link #getItemHandler(Direction)} 全向暴露；
 * 面开关只决定倒出方向下哪些面允许自动弹出产物。</p>
 */
public class PatternTransfererBlockEntity extends AENetworkedBlockEntity
        implements InternalInventoryHost, IUpgradeableObject, appeng.blockentity.ServerTickingBlockEntity {

    public static final int INPUT_SLOT_COUNT = 6;
    public static final int INPUT_START = 0;

    public static final int APPLICATION_SLOT_COUNT = 6;
    public static final int APPLICATION_START = INPUT_SLOT_COUNT;

    public static final int OUTPUT_SLOT = INPUT_SLOT_COUNT + APPLICATION_SLOT_COUNT;
    public static final int TOTAL_SLOTS = OUTPUT_SLOT + 1;

    /** Number of upgrade slots (accelerator/speed cards). */
    public static final int UPGRADE_SLOT_COUNT = 4;

    /** 六个面全部允许自动弹出的面掩码。 */
    public static final int ALL_FACE_MASK = (1 << 6) - 1;

    /** 默认所有面都不自动弹出，由玩家在输出配置里开启。 */
    public static final int DEFAULT_OUTPUT_FACE_MASK = 0;

    /** 转存器搬运方向（倒出样板 / 将样板导入样板磁盘）。 */
    private TransferDirection direction = TransferDirection.IMPORT;

    /** 「将样板导入样板磁盘」方向下的子模式（复制 / 转存 / 导入）。 */
    private TransferMode mode = TransferMode.TRANSFER;

    /** 输出配置：按 {@link Direction#ordinal()} 置位，置位的面允许自动弹出产物，默认全部关闭。 */
    private int faceMask = DEFAULT_OUTPUT_FACE_MASK;

    public TransferDirection getDirection() {
        return direction;
    }

    public TransferMode getMode() {
        return mode;
    }

    public boolean setDirection(TransferDirection direction, @Nullable Player player) {
        return changeMode(direction, this.mode, player);
    }

    public boolean setTransferMode(TransferMode mode, @Nullable Player player) {
        return changeMode(this.direction, mode, player);
    }

    /**
     * 切换方向或子模式：不合规物品迁到合规侧，机内放不下就退回玩家背包，再不行掉在方块处。
     *
     * @return 模式是否真的发生了变化
     */
    private boolean changeMode(TransferDirection newDirection, TransferMode newMode, @Nullable Player player) {
        if (this.direction == newDirection && this.mode == newMode) {
            return false;
        }
        this.direction = newDirection;
        this.mode = newMode;
        if (level != null && !level.isClientSide) {
            TransferSlotRules.migrate(newDirection, newMode, inventory, level, player, worldPosition);
            saveChanges();
        }
        return true;
    }

    public int getFaceMask() {
        return faceMask;
    }

    /** 该面是否允许自动弹出；{@code null} 视为不限定面。 */
    public boolean isFaceEnabled(@Nullable Direction face) {
        if (face == null) {
            return true;
        }
        return (faceMask & (1 << face.ordinal())) != 0;
    }

    public void toggleFace(Direction face) {
        faceMask ^= 1 << face.ordinal();
        saveChanges();
    }

    public void setAllFaces(boolean enabled) {
        faceMask = enabled ? ALL_FACE_MASK : 0;
        saveChanges();
    }

    /** 客户端侧 ME 节点状态的镜像；经方块实体流同步。 */
    private boolean isActive = false;

    private final AppEngInternalInventory inventory = new AppEngInternalInventory(this, TOTAL_SLOTS);
    private final IActionSource actionSource = new MachineSource(this);
    private final IUpgradeInventory upgrades;

    /** 搬运操作、速率累积与空样板回送都在 {@link TransfererOperations} 里，这里只持有它。 */
    private final TransfererOperations ops;

    /** 对外物品处理器：槽位规则随当前模式实时判断，所有面都可访问。 */
    private final TransfererItemHandler itemHandler = new TransfererItemHandler(this);

    public PatternTransfererBlockEntity(BlockPos pos, BlockState blockState) {
        super(AEPatternRegistries.BE_TRANSFERER.get(), pos, blockState);
        this.upgrades = UpgradeInventories.forMachine(
                AEPatternRegistries.BLOCK_TRANSFERER.get(),
                UPGRADE_SLOT_COUNT,
                this::onUpgradesChanged);
        this.getMainNode()
                .setFlags(GridFlags.REQUIRE_CHANNEL)
                .setIdlePowerUsage(0.5)
                // In-world node so adjacent AE2 cables can connect (getGridNode returns non-null).
                .setInWorldNode(true)
                .setExposedOnSides(java.util.Set.of(Direction.values()));
        // 网格与世界都是拿调用时刻的实况，所以给 Supplier：节点晚于构造器建立，level 则可能为空。
        this.ops = new TransfererOperations(inventory, upgrades, actionSource, this,
                () -> getMainNode().getGrid(), () -> this.level, this::getBlockPos);
    }

    private void onUpgradesChanged() {
        saveChanges();
    }

    @Override
    public IUpgradeInventory getUpgrades() {
        return upgrades;
    }

    @Override
    protected IManagedGridNode createMainNode() {
        return super.createMainNode().setVisualRepresentation(AEPatternRegistries.ITEM_TRANSFERER.get());
    }

    @Override
    public appeng.api.util.AECableType getCableConnectionType(Direction direction) {
        return appeng.api.util.AECableType.SMART;
    }

    @Override
    public java.util.Set<Direction> getGridConnectableSides(appeng.api.orientation.BlockOrientation orientation) {
        // The transferer can be connected to cables from all sides.
        return java.util.EnumSet.allOf(Direction.class);
    }

    @Override
    public void onMainNodeStateChanged(appeng.api.networking.IGridNodeListener.State state) {
        // Mark for client update on grid changes so the (re)connected state is reflected.
        // GRID_BOOT is skipped like AE2's IO port: the node state is not settled yet, and
        // AENetworkedBlockEntity.onReady() aligns the block state once the node exists.
        if (state != appeng.api.networking.IGridNodeListener.State.GRID_BOOT) {
            markForUpdate();
        }
    }

    /**
     * Whether the ME node is online, which drives the block's powered state (off/on model).
     *
     * <p>The server reads the live node state; the client uses the value pushed through
     * {@link #writeToStream}/{@link #readFromStream}, because a client-side grid node is not
     * authoritative. Same approach as AE2's IO port.</p>
     */
    public boolean isActive() {
        if (level != null && !level.isClientSide()) {
            return this.getMainNode().isOnline();
        }
        return this.isActive;
    }

    @Override
    protected void writeToStream(net.minecraft.network.RegistryFriendlyByteBuf data) {
        super.writeToStream(data);
        data.writeBoolean(this.isActive());
    }

    @Override
    protected boolean readFromStream(net.minecraft.network.RegistryFriendlyByteBuf data) {
        boolean changed = super.readFromStream(data);

        boolean active = data.readBoolean();
        changed = active != this.isActive || changed;
        this.isActive = active;

        return changed;
    }

    public AppEngInternalInventory getInventory() {
        return inventory;
    }

    /** 对外物品处理器：六面一律可访问，不再按面限制 IO。 */
    public TransfererItemHandler getItemHandler(@Nullable Direction face) {
        return itemHandler;
    }

    public static int inputSlot(int index) {
        return INPUT_START + index;
    }

    public static int applicationSlot(int index) {
        return APPLICATION_START + index;
    }

    /**
     * Server tick: perform one work cycle per tick.
     */
    @Override
    public void serverTick() {
        if (level == null || level.isClientSide()) {
            return;
        }
        tickTransfer();
    }

    /**
     * 跑一个搬运周期。速率（每 tick 几个）、空样板回送与各模式的搬运都在 {@link TransfererOperations}。
     */
    private void tickTransfer() {
        if (ops.tick(direction, mode, faceMask)) {
            saveChanges();
        }
    }

    @Override
    public void onChangeInventory(AppEngInternalInventory inv, int slot) {
        saveChanges();
    }

    @Override
    public void saveChangedInventory(AppEngInternalInventory inv) {
        saveChanges();
    }

    @Override
    public boolean isClientSide() {
        return level != null && level.isClientSide();
    }

    @Override
    public void saveAdditional(CompoundTag tag, net.minecraft.core.HolderLookup.Provider registries) {
        super.saveAdditional(tag, registries);
        inventory.writeToNBT(tag, "inv", registries);
        upgrades.writeToNBT(tag, "upgrades", registries);
        tag.putString("direction", direction.name());
        tag.putString("mode", mode.name());
        tag.putInt("outputFaceMask", faceMask);
        ops.writeToNbt(tag, "patternAccumulator");
    }

    @Override
    public void loadTag(CompoundTag tag, net.minecraft.core.HolderLookup.Provider registries) {
        super.loadTag(tag, registries);
        inventory.readFromNBT(tag, "inv", registries);
        upgrades.readFromNBT(tag, "upgrades", registries);
        String modeName = tag.getString("mode");
        if (tag.contains("direction")) {
            direction = parseDirection(tag.getString("direction"));
            mode = parseMode(modeName);
        } else {
            // 老存档只有 mode：STORE 对应 导入方向的转存，COPY 对应 导入方向的复制
            direction = TransferDirection.IMPORT;
            if ("COPY".equals(modeName)) {
                mode = TransferMode.COPY;
            } else {
                mode = TransferMode.TRANSFER;
            }
        }
        faceMask = tag.contains("outputFaceMask")
                ? tag.getInt("outputFaceMask") & ALL_FACE_MASK
                : DEFAULT_OUTPUT_FACE_MASK;
        ops.readFromNbt(tag, "patternAccumulator");
    }

    private static TransferDirection parseDirection(String name) {
        try {
            return TransferDirection.valueOf(name);
        } catch (IllegalArgumentException e) {
            return TransferDirection.IMPORT;
        }
    }

    private static TransferMode parseMode(String name) {
        try {
            return TransferMode.valueOf(name);
        } catch (IllegalArgumentException e) {
            return TransferMode.TRANSFER;
        }
    }

    @Override
    public void addAdditionalDrops(Level level, BlockPos pos, List<ItemStack> drops) {
        super.addAdditionalDrops(level, pos, drops);
        for (int i = 0; i < inventory.size(); i++) {
            drops.add(inventory.getStackInSlot(i));
        }
        for (int i = 0; i < upgrades.size(); i++) {
            drops.add(upgrades.getStackInSlot(i));
        }
    }

    @Override
    public void clearContent() {
        super.clearContent();
        inventory.clear();
    }

    public void openMenu(net.minecraft.world.entity.player.Player player, appeng.menu.locator.MenuHostLocator locator) {
        appeng.menu.MenuOpener.open(io.github.lounode.ae2pattern.common.menu.PatternTransfererMenu.TYPE, player, locator);
    }
}