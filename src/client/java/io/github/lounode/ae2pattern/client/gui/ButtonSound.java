package io.github.lounode.ae2pattern.client.gui;

import net.minecraft.client.Minecraft;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.sounds.SoundEvents;

/**
 * 本模组自绘子按钮的统一点击音效。
 *
 * <p>继承 AE2 {@code IconButton}/原版 {@code Button} 的按钮会自己播放
 * {@code SoundEvents.UI_BUTTON_CLICK}；但画在 {@code ICompositeWidget} 或屏幕自定义命中区里的小按钮
 * 不走原版按钮的 {@code mouseClicked}，需要手动补同一个音效。</p>
 */
final class ButtonSound {

    private ButtonSound() {
    }

    static void playClick() {
        Minecraft.getInstance().getSoundManager()
                .play(SimpleSoundInstance.forUI(SoundEvents.UI_BUTTON_CLICK, 1.0F));
    }
}
