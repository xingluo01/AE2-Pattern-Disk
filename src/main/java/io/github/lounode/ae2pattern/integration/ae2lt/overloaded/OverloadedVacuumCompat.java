package io.github.lounode.ae2pattern.integration.ae2lt.overloaded;

import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.ItemLike;

import org.jetbrains.annotations.Nullable;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import appeng.api.upgrades.IUpgradeInventory;
import appeng.api.upgrades.Upgrades;

import com.moakiee.ae2lt.blockentity.OverloadedPatternProviderBlockEntity;

import io.github.lounode.ae2pattern.common.logic.ProviderUpgrades;

/**
 * 闪电科技 3.0.0 起过载供应器新增真空卡：方块实体多了 {@code vacuum} 收集器、真空卡库存与
 * {@code hasVacuum()} / {@code vacuumAllows(AEKey)}。
 *
 * <p>{@code mods.toml} 的地板仍是 2.1.2，2.x 上没有这些成员；这里先用反射探测
 * {@code getVacuumCardInventory} 是否存在，只有 3.0.0+ 才加载 {@link Modern} 直接调用新类型，
 * 旧版上不出现真空卡入口、同步状态保持 -1，与原先完全一致。</p>
 *
 * <p>真空卡在本模组里不占独立卡槽，而是走公共升级槽（AppFlux 挂出来的那一格）。上游
 * {@code hasVacuum()} 只读自己的私有库存，所以方块实体覆写它，改用本类的判定：公共升级槽里
 * 装着真空卡，或旧版独立槽里还留着真空卡。</p>
 */
public final class OverloadedVacuumCompat {

    private static final Logger LOGGER = LoggerFactory.getLogger("ae2_pattern_disk.integration.ae2lt.overloaded");

    /** 真空卡物品 id；3.0.0 才注册，旧版上查不到。 */
    private static final ResourceLocation VACUUM_CARD_ID = ResourceLocation.parse("ae2lt:vacuum_card");

    private static final boolean SUPPORTED;

    static {
        boolean found;
        try {
            OverloadedPatternProviderBlockEntity.class.getMethod("getVacuumCardInventory");
            found = true;
        } catch (NoSuchMethodException e) {
            found = false;
        }
        SUPPORTED = found;
    }

    private OverloadedVacuumCompat() {
    }

    public static boolean isSupported() {
        return SUPPORTED;
    }

    /** 真空卡是否可用（0 或 1），用于决定过载供应器的升级槽数量。 */
    public static int availableCardCount() {
        if (!SUPPORTED) {
            return 0;
        }
        return vacuumCard() != null ? 1 : 0;
    }

    public static boolean isVacuumCard(ItemStack stack) {
        return stack != null && !stack.isEmpty()
                && VACUUM_CARD_ID.equals(BuiltInRegistries.ITEM.getKey(stack.getItem()));
    }

    /**
     * 把真空卡登记进机器可装的升级表，公共升级槽（AppFlux 那一格）才收得下它。
     *
     * <p>要在模组初始化结束前调用（与 AE2 其他 {@code Upgrades.add} 一样，运行期再改这张表行为未定义）。</p>
     */
    public static void registerVacuumCard(ItemLike machine) {
        if (!SUPPORTED) {
            return;
        }
        var card = vacuumCard();
        if (card == null) {
            LOGGER.debug("AE2LT is loaded but {} is not registered; skipping the vacuum card",
                    VACUUM_CARD_ID);
            return;
        }
        Upgrades.add(card, machine, 1);
        if (Upgrades.getMaxInstallable(card, machine) < 1) {
            LOGGER.warn("AE2LT's vacuum card did not register for {}; its upgrade slot will show "
                    + "up but stay unusable", BuiltInRegistries.ITEM.getKey(machine.asItem()));
        }
    }

    /** 3.0.0+ 公共升级槽（或迁移前的旧独立槽）里是否装着真空卡。 */
    public static boolean vacuumCardInstalled(OverloadedPatternDiskProviderBlockEntity host) {
        if (!SUPPORTED) {
            return false;
        }
        var card = vacuumCard();
        if (card == null) {
            return false;
        }
        IUpgradeInventory upgrades = ProviderUpgrades.upgradesOf(host);
        if (upgrades != null && upgrades.isInstalled(card)) {
            return true;
        }
        return isVacuumCard(Modern.vacuumStack(host));
    }

    /** 3.0.0+ 上游私有真空槽里是否还留着一张没迁走的真空卡。 */
    public static boolean legacyVacuumSlotHasCard(OverloadedPatternDiskProviderBlockEntity host) {
        return SUPPORTED && isVacuumCard(Modern.vacuumStack(host));
    }

    /**
     * 旧版把真空卡放在上游私有槽里；换成公共槽后把那叠卡搬过去，旧存档里的卡不会失联。
     * 公共槽已有卡或没有公共槽时保持原样。
     */
    public static void migrateLegacyVacuumCard(OverloadedPatternDiskProviderBlockEntity host) {
        if (!SUPPORTED) {
            return;
        }
        var card = vacuumCard();
        if (card == null) {
            return;
        }
        var legacy = Modern.vacuumStack(host);
        if (!isVacuumCard(legacy)) {
            return;
        }
        IUpgradeInventory upgrades = ProviderUpgrades.upgradesOf(host);
        if (upgrades == null || upgrades.isInstalled(card)) {
            return;
        }
        for (int i = 0; i < upgrades.size(); i++) {
            if (!upgrades.getStackInSlot(i).isEmpty()) {
                continue;
            }
            ItemStack remainder = upgrades.insertItem(i, legacy.copy(), false);
            if (remainder.isEmpty()) {
                Modern.setVacuumStack(host, ItemStack.EMPTY);
                host.saveChanges();
                return;
            }
        }
    }

    /** 3.0.0+ 返回真空面板用的状态位；2.x 返回 -1（菜单不显示入口）。 */
    public static long vacuumState(OverloadedPatternDiskProviderBlockEntity host) {
        return SUPPORTED ? Modern.vacuumState(host) : -1L;
    }

    /** 3.0.0+ 执行真空面板动作；返回是否改动了状态（需要存档与同步）。 */
    public static boolean applyVacuumAction(OverloadedPatternDiskProviderBlockEntity host, int action) {
        return SUPPORTED && Modern.applyVacuumAction(host, action);
    }

    @Nullable
    private static Item vacuumCard() {
        var card = BuiltInRegistries.ITEM.get(VACUUM_CARD_ID);
        return card == Items.AIR ? null : card;
    }

    /** 只在 3.0.0+ 才被加载的直连层：避免旧版 ae2lt 解析到不存在的字段/方法。 */
    private static final class Modern {
        private static ItemStack vacuumStack(OverloadedPatternDiskProviderBlockEntity host) {
            return host.getVacuumCardInventory().getStackInSlot(0);
        }

        private static void setVacuumStack(OverloadedPatternDiskProviderBlockEntity host, ItemStack stack) {
            host.getVacuumCardInventory().setItemDirect(0, stack);
        }

        private static long vacuumState(OverloadedPatternDiskProviderBlockEntity host) {
            return host.vacuum.status(host.hasVacuum(),
                    host.vacuumAllows(com.moakiee.ae2lt.registry.LiquidExperience.key()));
        }

        private static boolean applyVacuumAction(OverloadedPatternDiskProviderBlockEntity host, int action) {
            return host.vacuum.action(action);
        }
    }
}