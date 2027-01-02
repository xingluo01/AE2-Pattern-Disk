package io.github.lounode.ae2pattern.client.integration.ae2cs;

import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.client.event.InputEvent;
import net.neoforged.neoforge.network.PacketDistributor;

import appeng.util.InteractionUtil;

import io.github.lounode.ae2pattern.integration.ae2cs.ResonatingPatterns;
import io.github.lounode.ae2pattern.network.ScrollResonatingDiskPayload;

/**
 * 谐振样板磁盘的客户端滚轮交互：AE 替代使用模式（默认 Shift）下滚动切换盘内当前选中槽位。
 */
public final class ResonatingDiskClientEvents {

    private ResonatingDiskClientEvents() {
    }

    public static void onMouseScroll(InputEvent.MouseScrollingEvent event) {
        if (Minecraft.getInstance().screen != null) {
            return;
        }
        LocalPlayer player = Minecraft.getInstance().player;
        if (player == null || !InteractionUtil.isInAlternateUseMode(player)) {
            return;
        }
        ItemStack mainHand = player.getMainHandItem();
        if (!ResonatingPatterns.isResonatingDisk(mainHand)) {
            return;
        }
        double delta = event.getScrollDeltaY();
        if (delta == 0) {
            return;
        }
        event.setCanceled(true);
        PacketDistributor.sendToServer(new ScrollResonatingDiskPayload(delta < 0));
    }
}
