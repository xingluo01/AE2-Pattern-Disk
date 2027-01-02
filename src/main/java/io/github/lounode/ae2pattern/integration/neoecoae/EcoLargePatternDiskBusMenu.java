package io.github.lounode.ae2pattern.integration.neoecoae;

import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.inventory.MenuType;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;

import appeng.api.inventories.InternalInventory;
import appeng.helpers.patternprovider.PatternProviderLogicHost;
import appeng.menu.SlotSemantic;
import appeng.menu.SlotSemantics;
import appeng.menu.guisync.GuiSync;
import appeng.menu.implementations.MenuTypeBuilder;
import appeng.menu.implementations.PatternProviderMenu;
import appeng.menu.slot.AppEngSlot;

import io.github.lounode.ae2pattern.AE2PatternDisk;
import io.github.lounode.ae2pattern.api.IPatternDisk;
import io.github.lounode.ae2pattern.common.logic.ProviderBlockingMode;

/**
 * 大型集成工作站智能样板磁盘总线的原生 AE2 样板供应器菜单。
 *
 * <p>继承 AE2 的 {@link PatternProviderMenu} 提供合成锁定、优先级与样板终端可见性等能力，
 * 但使用本模组自己的界面（见 {@code EcoLargePatternDiskBusScreen}）以避开第三方对 AE2
 * {@code PatternProviderScreen} 的按钮注入；只把 {@code ENCODED_PATTERN} / {@code STORAGE} /
 * {@code UPGRADE} 三段替换成一行 9 个样板磁盘槽。</p>
 */
public class EcoLargePatternDiskBusMenu extends PatternProviderMenu {

    public static final MenuType<EcoLargePatternDiskBusMenu> TYPE = MenuTypeBuilder
            .create(EcoLargePatternDiskBusMenu::new, PatternProviderLogicHost.class)
            .buildUnregistered(ResourceLocation.fromNamespaceAndPath(AE2PatternDisk.MOD_ID,
                    EcoPatternDiskBusRegistrations.LARGE_BLOCK_ID));

    @GuiSync(20)
    public ProviderBlockingMode providerBlockingMode = ProviderBlockingMode.DEFAULT;

    public EcoLargePatternDiskBusMenu(int id, Inventory playerInventory, PatternProviderLogicHost host) {
        super(TYPE, id, playerInventory, host);
        if (host instanceof EcoLargeIntegratedWorkingStationPatternDiskBusBlockEntity bus) {
            InternalInventory disks = bus.getPatternSlotInventory();
            int count = Math.min(EcoPatternDiskBusAccess.DISK_SLOTS, disks.size());
            for (int slot = 0; slot < count; slot++) {
                super.addSlot(new DiskSlot(disks, slot), SlotSemantics.ENCODED_PATTERN);
            }
        }
        registerClientAction("cycleProviderBlocking", this::cycleProviderBlocking);
    }

    /** 丢掉父类按普通样板栏生成的 ENCODED_PATTERN / STORAGE 槽位，以及第三方注入的 UPGRADE 槽位。 */
    @Override
    protected Slot addSlot(Slot slot, SlotSemantic semantic) {
        if (semantic == SlotSemantics.ENCODED_PATTERN || semantic == SlotSemantics.STORAGE
                || semantic == SlotSemantics.UPGRADE) {
            return slot;
        }
        return super.addSlot(slot, semantic);
    }

    @Override
    public void broadcastChanges() {
        if (isServerSide() && logic instanceof EcoLargeWorkstationDiskPatternProvider provider) {
            providerBlockingMode = provider.getBlockingMode();
        }
        super.broadcastChanges();
    }

    public ProviderBlockingMode getProviderBlockingMode() {
        return providerBlockingMode;
    }

    private void cycleProviderBlocking() {
        if (logic instanceof EcoLargeWorkstationDiskPatternProvider provider) {
            provider.cycleBlockingMode();
        }
    }

    /** 只接样板磁盘的 AE 槽位。 */
    private static final class DiskSlot extends AppEngSlot {
        DiskSlot(InternalInventory inventory, int index) {
            super(inventory, index);
        }

        @Override
        public boolean mayPlace(ItemStack stack) {
            return !stack.isEmpty() && stack.getItem() instanceof IPatternDisk && super.mayPlace(stack);
        }
    }
}
