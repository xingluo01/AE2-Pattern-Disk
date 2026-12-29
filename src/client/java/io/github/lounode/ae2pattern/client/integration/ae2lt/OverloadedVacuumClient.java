package io.github.lounode.ae2pattern.client.integration.ae2lt;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.components.Button;
import net.minecraft.network.chat.Component;

import com.moakiee.ae2lt.client.tianshu.VacuumPanel;
import com.moakiee.ae2lt.client.widgets.ItemIconButton;
import com.moakiee.ae2lt.registry.ModItems;

import io.github.lounode.ae2pattern.integration.ae2lt.overloaded.OverloadedPatternDiskProviderMenu;

/**
 * 闪电科技 3.0.0 过载供应器的真空卡入口（工具栏按钮 + 配置面板）。
 *
 * <p>只在 {@code menu.getVacuumSlot() != null} 时才由屏幕调用，2.x 上这个类不会被加载，
 * 因此直接引用 3.0.0 的 {@link VacuumPanel} / {@link ModItems#VACUUM_CARD} 不会影响旧版兼容。</p>
 */
public final class OverloadedVacuumClient {

    private OverloadedVacuumClient() {
    }

    public static Button createVacuumButton(OverloadedPatternDiskProviderMenu menu) {
        var title = Component.translatable("item.ae2lt.vacuum_card");
        return new ItemIconButton(ModItems.VACUUM_CARD.get(), title, button -> {
            if (menu.vacuumState < 0) {
                return;
            }
            Minecraft.getInstance().pushGuiLayer(
                    new VacuumPanel(menu, () -> menu.vacuumState, menu::vacuum, true));
        });
    }
}