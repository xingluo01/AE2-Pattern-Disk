package io.github.lounode.ae2pattern.integration.neoecoae;

import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.inventory.MenuType;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;

import org.jetbrains.annotations.Nullable;

import appeng.api.inventories.InternalInventory;
import appeng.helpers.patternprovider.PatternProviderLogicHost;
import appeng.menu.SlotSemantic;
import appeng.menu.SlotSemantics;
import appeng.menu.ToolboxMenu;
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

    // 高段编号避开原版与第三方：ExtendedAE Plus 往 PatternProviderMenu 里注入了 20/21/22，
    // 用低号会和它的高级阻挡字段撞同步 id。
    @GuiSync(22020)
    public ProviderBlockingMode providerBlockingMode = ProviderBlockingMode.DEFAULT;

    private final ToolboxMenu toolboxMenu;
    /** 复用第三方已建好的网络工具槽时由它自己 tick，避免同一个 NetworkToolMenuHost 被 tick 两次。 */
    private final boolean ownsToolbox;

    public EcoLargePatternDiskBusMenu(int id, Inventory playerInventory, PatternProviderLogicHost host) {
        super(TYPE, id, playerInventory, host);
        ToolboxMenu inheritedToolbox = findInheritedToolbox();
        if (inheritedToolbox != null) {
            this.toolboxMenu = inheritedToolbox;
            this.ownsToolbox = false;
        } else {
            this.toolboxMenu = new ToolboxMenu(this);
            this.ownsToolbox = true;
        }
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

    /**
     * Applied Flux 会给所有 {@link PatternProviderMenu} 子类注入一个 {@code getToolbox()} 和现成的
     * {@code ToolboxMenu}（并已在父构造器里加好 TOOLBOX 槽）。装了这个模组时直接复用它，不能再 new 一个，
     * 否则会出现两套重叠的网络工具槽；没装时本模组自己建一份，保证网络工具支持不依赖第三方。
     */
    private @Nullable ToolboxMenu findInheritedToolbox() {
        try {
            var method = getClass().getSuperclass().getMethod("getToolbox");
            if (method.getReturnType() == ToolboxMenu.class) {
                Object value = method.invoke(this);
                if (value instanceof ToolboxMenu menu) {
                    return menu;
                }
            }
        } catch (NoSuchMethodException ignored) {
            // 未安装 Applied Flux：父类没有网络工具支持，走本类自建。
        } catch (ReflectiveOperationException e) {
            org.slf4j.LoggerFactory.getLogger(EcoLargePatternDiskBusMenu.class)
                    .warn("Failed to read inherited toolbox menu", e);
        }
        return null;
    }

    public ToolboxMenu getToolbox() {
        return toolboxMenu;
    }

    @Override
    public void broadcastChanges() {
        if (isServerSide() && logic instanceof EcoLargeWorkstationDiskPatternProvider provider) {
            providerBlockingMode = provider.getBlockingMode();
        }
        if (ownsToolbox) {
            toolboxMenu.tick();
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
