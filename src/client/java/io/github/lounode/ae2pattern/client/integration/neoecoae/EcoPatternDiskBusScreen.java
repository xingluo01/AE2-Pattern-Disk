package io.github.lounode.ae2pattern.client.integration.neoecoae;

import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.inventory.Slot;

import appeng.client.gui.AEBaseScreen;
import appeng.client.gui.style.Blitter;
import appeng.client.gui.style.ScreenStyle;
import appeng.menu.AEBaseMenu;
import appeng.menu.SlotSemantics;

import io.github.lounode.ae2pattern.integration.neoecoae.EcoPatternDiskBusMenu;

/** ECO - FD 智能样板磁盘总线的原生 AE 界面，布局由 AE 界面 JSON 描述。 */
public final class EcoPatternDiskBusScreen extends AEBaseScreen<EcoPatternDiskBusMenu> {

    /** 空样板磁盘槽覆盖层：states.png (240,16,16,16)。 */
    static final Blitter DISK_SLOT_OVERLAY = Blitter
            .texture(ResourceLocation.parse("ae2_pattern_disk:textures/guis/states.png"))
            .src(240, 16, 16, 16);

    public EcoPatternDiskBusScreen(EcoPatternDiskBusMenu menu, Inventory playerInventory, Component title,
            ScreenStyle style) {
        super(menu, playerInventory, title, style);
    }

    @Override
    public void renderSlot(GuiGraphics guiGraphics, Slot slot) {
        renderDiskSlotOverlay(guiGraphics, menu, slot);
        super.renderSlot(guiGraphics, slot);
    }

    static void renderDiskSlotOverlay(GuiGraphics guiGraphics, AEBaseMenu menu, Slot slot) {
        if (menu.getSlotSemantic(slot) == SlotSemantics.ENCODED_PATTERN && slot.getItem().isEmpty()) {
            DISK_SLOT_OVERLAY.dest(slot.x, slot.y).zOffset(20).blit(guiGraphics);
        }
    }
}
