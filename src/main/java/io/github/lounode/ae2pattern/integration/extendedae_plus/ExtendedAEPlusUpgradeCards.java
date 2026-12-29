package io.github.lounode.ae2pattern.integration.extendedae_plus;

import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.ItemLike;

import org.jetbrains.annotations.Nullable;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import appeng.api.upgrades.Upgrades;

/**
 * ExtendedAE Plus（{@code extendedae_plus}）的频道卡与虚拟合成卡。
 *
 * <p>那个模组把两张卡登记给了 AE2 自己的一批样板供应器，但没登记到本模组的供应器物品上；不登记的话
 * AE2 的 {@code Upgrades} 准入表不给放。扩展包的 mixin 直接打在 AE2 的 {@code PatternProviderLogic}
 * 上，扫描供应器升级库存里的卡，所以只要本模组把库存交给它（见 {@code ProviderUpgrades}），卡就能生效。</p>
 *
 * <p>只在 ExtendedAE Plus 在场时生效，缺席时安静退场。</p>
 */
public final class ExtendedAEPlusUpgradeCards {

    private static final Logger LOGGER = LoggerFactory.getLogger("ae2_pattern_disk.integration.extendedae_plus");

    private static final ResourceLocation CHANNEL_CARD_ID =
            ResourceLocation.fromNamespaceAndPath(ExtendedAEPlusCompat.MOD_ID, "channel_card");
    private static final ResourceLocation VIRTUAL_CRAFTING_CARD_ID =
            ResourceLocation.fromNamespaceAndPath(ExtendedAEPlusCompat.MOD_ID, "virtual_crafting_card");

    private ExtendedAEPlusUpgradeCards() {
    }

    /** 当前实际可用的卡种数：恰好对应一台普通/标记供应器应显示的升级槽数。 */
    public static int availableCardCount() {
        int count = 0;
        if (channelCard() != null) {
            count++;
        }
        if (virtualCraftingCard() != null) {
            count++;
        }
        return count;
    }

    /** 把频道卡与虚拟合成卡各登记到这些机器上，每种最多一枚。 */
    public static void register(ItemLike... machines) {
        if (!ExtendedAEPlusCompat.isPresent()) {
            return;
        }
        var channel = channelCard();
        var virtualCrafting = virtualCraftingCard();
        if (channel == null) {
            LOGGER.debug("ExtendedAE Plus is loaded but {} is not registered; skipping it", CHANNEL_CARD_ID);
        }
        if (virtualCrafting == null) {
            LOGGER.debug("ExtendedAE Plus is loaded but {} is not registered; skipping it",
                    VIRTUAL_CRAFTING_CARD_ID);
        }
        for (var machine : machines) {
            if (channel != null) {
                Upgrades.add(channel, machine, 1);
            }
            if (virtualCrafting != null) {
                Upgrades.add(virtualCrafting, machine, 1);
            }
            if (channel != null && Upgrades.getMaxInstallable(channel, machine) < 1) {
                LOGGER.warn("ExtendedAE Plus's channel card did not register for {}; its upgrade slot will "
                        + "show up but stay unusable", BuiltInRegistries.ITEM.getKey(machine.asItem()));
            }
            if (virtualCrafting != null && Upgrades.getMaxInstallable(virtualCrafting, machine) < 1) {
                LOGGER.warn("ExtendedAE Plus's virtual crafting card did not register for {}; its upgrade slot "
                        + "will show up but stay unusable", BuiltInRegistries.ITEM.getKey(machine.asItem()));
            }
        }
    }

    @Nullable
    private static Item channelCard() {
        if (!ExtendedAEPlusCompat.isPresent()) {
            return null;
        }
        return card(CHANNEL_CARD_ID);
    }

    @Nullable
    private static Item virtualCraftingCard() {
        if (!ExtendedAEPlusCompat.isPresent()) {
            return null;
        }
        return card(VIRTUAL_CRAFTING_CARD_ID);
    }

    @Nullable
    private static Item card(ResourceLocation id) {
        var card = BuiltInRegistries.ITEM.get(id);
        return card == Items.AIR ? null : card;
    }
}