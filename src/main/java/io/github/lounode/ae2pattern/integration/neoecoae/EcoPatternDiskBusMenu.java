package io.github.lounode.ae2pattern.integration.neoecoae;

import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.SimpleContainer;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.MenuType;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;

import appeng.api.inventories.InternalInventory;
import appeng.menu.AEBaseMenu;
import appeng.menu.MenuOpener;
import appeng.menu.SlotSemantics;
import appeng.menu.implementations.MenuTypeBuilder;
import appeng.menu.locator.MenuLocators;

import io.github.lounode.ae2pattern.AE2PatternDisk;
import io.github.lounode.ae2pattern.api.IPatternDisk;

/**
 * ECO - FD 智能样板磁盘总线的原生 AE2 菜单：单行 9 个样板磁盘槽，外加玩家物品栏。
 *
 * <p>界面不再是 LDLib2 组件，而是与 AE2 其它界面一样走 {@link AEBaseMenu} + AE 界面 JSON；
 * 槽位本体仍是总线磁盘栏上的 9 个容器槽，只接样板磁盘。</p>
 */
public final class EcoPatternDiskBusMenu extends AEBaseMenu {

    public static final MenuType<EcoPatternDiskBusMenu> TYPE = MenuTypeBuilder
            .create(EcoPatternDiskBusMenu::new, EcoPatternDiskBusBlockEntity.class)
            .withMenuTitle(host -> host.getBlockState().getBlock().getName())
            .buildUnregistered(ResourceLocation.fromNamespaceAndPath(AE2PatternDisk.MOD_ID,
                    EcoPatternDiskBusRegistrations.BLOCK_ID));

    public EcoPatternDiskBusMenu(int id, Inventory playerInventory, EcoPatternDiskBusBlockEntity host) {
        super(TYPE, id, playerInventory, host);
        InternalInventory disks = host.getPatternSlotInventory();
        int count = Math.min(EcoPatternDiskBusAccess.DISK_SLOTS, disks.size());
        for (int slot = 0; slot < count; slot++) {
            addSlot(new DiskSlot(playerInventory.player, host, slot), SlotSemantics.ENCODED_PATTERN);
        }
        createPlayerInventorySlots(playerInventory);
    }

    public static void open(ServerPlayer player, EcoPatternDiskBusBlockEntity bus) {
        MenuOpener.open(TYPE, player, MenuLocators.forBlockEntity(bus));
    }

    /**
     * 9 格之一。客户端沿用父类 {@link SimpleContainer} 承接同步下来的显示栈，
     * 服务端直接把读写落到总线的磁盘栏上。
     */
    private static final class DiskSlot extends Slot {
        private final Player player;
        private final EcoPatternDiskBusBlockEntity bus;
        private final int physicalSlot;

        DiskSlot(Player player, EcoPatternDiskBusBlockEntity bus, int physicalSlot) {
            super(new SimpleContainer(1), 0, 0, 0);
            this.player = player;
            this.bus = bus;
            this.physicalSlot = physicalSlot;
        }

        private boolean clientSide() {
            return player.level().isClientSide;
        }

        private boolean hasPhysicalSlot() {
            return !bus.isRemoved() && physicalSlot >= 0
                    && physicalSlot < bus.getPatternSlotInventory().size();
        }

        @Override
        public ItemStack getItem() {
            if (clientSide()) {
                return super.getItem();
            }
            if (!hasPhysicalSlot()) {
                return ItemStack.EMPTY;
            }
            return bus.getPatternSlotInventory().getStackInSlot(physicalSlot);
        }

        @Override
        public boolean mayPlace(ItemStack stack) {
            if (stack.isEmpty()) {
                return false;
            }
            if (clientSide()) {
                return true;
            }
            if (!hasPhysicalSlot() || !(stack.getItem() instanceof IPatternDisk)) {
                return false;
            }
            var inventory = bus.getPatternSlotInventory();
            if (!inventory.isItemValid(physicalSlot, stack)) {
                return false;
            }
            // 已有磁盘的槽位允许一次换盘；欠账拦截由 mayPickup/remove 与空槽时的试插挡住。
            if (!getItem().isEmpty()) {
                return true;
            }
            return inventory.insertItem(physicalSlot, stack.copyWithCount(1), true).isEmpty();
        }

        @Override
        public boolean mayPickup(Player player) {
            if (clientSide()) {
                return true;
            }
            return hasPhysicalSlot() && !getItem().isEmpty()
                    && !bus.getPatternSlotInventory().extractItem(physicalSlot, 1, true).isEmpty();
        }

        @Override
        public int getMaxStackSize() {
            if (clientSide()) {
                return 1;
            }
            return hasPhysicalSlot() ? bus.getPatternSlotInventory().getSlotLimit(physicalSlot) : 0;
        }

        @Override
        public void set(ItemStack stack) {
            if (clientSide()) {
                super.set(stack);
            } else if (hasPhysicalSlot()) {
                bus.getPatternSlotInventory().setItemDirect(physicalSlot, stack);
            }
        }

        @Override
        public ItemStack remove(int amount) {
            if (clientSide()) {
                return super.remove(amount);
            }
            if (!mayPickup(player)) {
                return ItemStack.EMPTY;
            }
            return bus.getPatternSlotInventory().extractItem(physicalSlot, amount, false);
        }

        @Override
        public ItemStack safeInsert(ItemStack stack, int increment) {
            if (clientSide()) {
                return super.safeInsert(stack, increment);
            }
            if (increment <= 0 || !mayPlace(stack)) {
                return stack;
            }
            int offered = Math.min(stack.getCount(), increment);
            ItemStack remaining = bus.getPatternSlotInventory().insertItem(physicalSlot,
                    stack.copyWithCount(offered), false);
            stack.shrink(offered - remaining.getCount());
            return stack;
        }
    }
}
