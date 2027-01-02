package io.github.lounode.ae2pattern.network;

import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.player.Player;

import io.github.lounode.ae2pattern.integration.ae2cs.AecsSoftDep;
import io.github.lounode.ae2pattern.integration.ae2cs.ResonatingPatterns;

/**
 * 客户端滚轮切换谐振样板磁盘当前选中槽位的上行包。
 *
 * <p>按住 AE 替代使用模式（默认 Shift）滚动时，服务端在盘内各槽位之间循环选中项。</p>
 */
public record ScrollResonatingDiskPayload(boolean next) implements CustomPacketPayload {

    public static final Type<ScrollResonatingDiskPayload> TYPE = new Type<>(
            ResourceLocation.parse("ae2_pattern_disk:scroll_resonating_disk"));

    public static final StreamCodec<RegistryFriendlyByteBuf, ScrollResonatingDiskPayload> STREAM_CODEC = StreamCodec
            .ofMember(ScrollResonatingDiskPayload::write, ScrollResonatingDiskPayload::decode);

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }

    private static ScrollResonatingDiskPayload decode(RegistryFriendlyByteBuf data) {
        return new ScrollResonatingDiskPayload(data.readBoolean());
    }

    private void write(RegistryFriendlyByteBuf data) {
        data.writeBoolean(next);
    }

    public void handleOnServer(Player player) {
        if (!AecsSoftDep.supportsResonatingProvider()) {
            return;
        }
        ResonatingPatterns.scrollSelectedSlot(player, player.getMainHandItem(), next);
    }
}
