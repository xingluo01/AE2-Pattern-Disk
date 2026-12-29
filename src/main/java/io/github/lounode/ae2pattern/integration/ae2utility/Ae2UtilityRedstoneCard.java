package io.github.lounode.ae2pattern.integration.ae2utility;

import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.ItemLike;
import net.neoforged.fml.ModList;

import org.jetbrains.annotations.Nullable;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import appeng.api.upgrades.Upgrades;

/**
 * AE2 Utility（modId {@code ae2utility}）的红石发信卡。
 *
 * <p>卡要进本模组过载样板磁盘供应器的公共升级槽（AppFlux 挂着的那一格）。升级槽按
 * {@code Upgrades} 表准入，而 AE2 Utility 只给自己的供应器菜单登记，所以这里把卡登记到本模组的
 * 机器物品上。卡片逻辑侧的识别由 AE2 Utility 自己的 mixin 完成：它扫描供应器逻辑的升级库存
 * （AppFlux 让 {@code PatternProviderLogic} 实现 {@code IUpgradeableObject}），不依赖菜单类型。</p>
 *
 * <p>只在 AE2 Utility 在场时生效，缺席时安静退场。</p>
 */
public final class Ae2UtilityRedstoneCard {

    private static final Logger LOGGER = LoggerFactory.getLogger("ae2_pattern_disk.integration.ae2utility");

    private static final String MOD_ID = "ae2utility";
    private static final ResourceLocation REDSTONE_SIGNAL_CARD_ID =
            ResourceLocation.fromNamespaceAndPath(MOD_ID, "redstone_signal_card");

    private Ae2UtilityRedstoneCard() {
    }

    /**
     * 把红石发信卡登记到这些机器上，每种最多一枚。
     *
     * <p>机器物品必须与 AppFlux 建公共升级库存时用的物品一致——它取宿主的终端图标，也就是传进来的这些。</p>
     *
     * <p>要在模组初始化结束前调用（与 AE2 其他 {@code Upgrades.add} 一样，运行期再改这张表行为未定义）。</p>
     */
    public static void register(ItemLike... machines) {
        if (!ModList.get().isLoaded(MOD_ID)) {
            return;
        }
        var card = card();
        if (card == null) {
            LOGGER.debug("AE2 Utility is loaded but {} is not registered; skipping the redstone signal card",
                    REDSTONE_SIGNAL_CARD_ID);
            return;
        }
        for (var machine : machines) {
            Upgrades.add(card, machine, 1);
        }
        // 回读一次。登记没生效的表现是「槽在那儿、卡放不进」，而玩家那时只会以为卡坏了。
        for (var machine : machines) {
            if (Upgrades.getMaxInstallable(card, machine) < 1) {
                LOGGER.warn("AE2 Utility's redstone signal card did not register for {}; its upgrade slot will "
                        + "show up but stay unusable", BuiltInRegistries.ITEM.getKey(machine.asItem()));
            }
        }
    }

    /** 红石发信卡是否可用（0 或 1），用于决定升级槽数量。 */
    public static int availableCardCount() {
        if (!ModList.get().isLoaded(MOD_ID)) {
            return 0;
        }
        return card() != null ? 1 : 0;
    }

    @Nullable
    private static Item card() {
        var card = BuiltInRegistries.ITEM.get(REDSTONE_SIGNAL_CARD_ID);
        return card == Items.AIR ? null : card;
    }
}