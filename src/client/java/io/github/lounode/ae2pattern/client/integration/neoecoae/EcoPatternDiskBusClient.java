package io.github.lounode.ae2pattern.client.integration.neoecoae;

import net.neoforged.neoforge.client.event.RegisterMenuScreensEvent;

import appeng.init.client.InitScreens;

import io.github.lounode.ae2pattern.integration.neoecoae.EcoLargePatternDiskBusMenu;
import io.github.lounode.ae2pattern.integration.neoecoae.EcoPatternDiskBusMenu;

/** ECO 样板磁盘总线的客户端界面注册，只在 ECO 在场时加载。 */
public final class EcoPatternDiskBusClient {

    private EcoPatternDiskBusClient() {}

    public static void registerScreens(RegisterMenuScreensEvent event) {
        InitScreens.<EcoPatternDiskBusMenu, EcoPatternDiskBusScreen>register(event,
                EcoPatternDiskBusMenu.TYPE,
                (menu, inventory, title, style) -> new EcoPatternDiskBusScreen(menu, inventory, title, style),
                "/screens/ae2_pattern_disk/eco_fd_pattern_disk_bus.json");
        InitScreens.<EcoLargePatternDiskBusMenu, EcoLargePatternDiskBusScreen>register(event,
                EcoLargePatternDiskBusMenu.TYPE,
                (menu, inventory, title, style) -> new EcoLargePatternDiskBusScreen(menu, inventory, title, style),
                "/screens/ae2_pattern_disk/large_workstation_pattern_disk_bus.json");
    }
}
