package io.github.lounode.ae2pattern.common.logic;

import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.util.List;

import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.Tag;
import net.minecraft.world.item.ItemStack;
import net.neoforged.fml.ModList;

import org.jetbrains.annotations.Nullable;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import appeng.api.upgrades.IUpgradeInventory;
import appeng.api.upgrades.IUpgradeableObject;
import appeng.api.upgrades.UpgradeInventories;
import appeng.helpers.patternprovider.PatternProviderLogic;
import appeng.helpers.patternprovider.PatternProviderLogicHost;

import io.github.lounode.ae2pattern.integration.appflux.AppFluxInductionCard;

/**
 * 本模组供应器自己的公共升级库存。
 *
 * <p>供应器原来借用 Applied Flux 给 {@code PatternProviderLogic} 挂出来的那一格库存，但 ExtendedAE Plus
 * 会把那一格扩成两格，导致升级槽数量与设备实际能装的卡不匹配。这里按设备可用的卡数自建库存，并把
 * 库存对象换进 AppFlux 的 {@code af_upgrades} 与 ExtendedAE Plus 的 {@code eap$compatUpgrades} 字段：
 * 两个模组的卡效果、存档、掉落与清空仍走它们自己的逻辑，不会因为换了库存而失联。</p>
 *
 * <p>两个模组都缺席时，库存用本类自己的 NBT 键存档、掉落与清空。</p>
 */
public final class ProviderUpgrades {

    private static final Logger LOGGER = LoggerFactory.getLogger(ProviderUpgrades.class);

    /** 自存模式下的 NBT 键；不叫 {@code upgrades}，避免与 AppFlux 自己的字段撞车。 */
    public static final String NBT_KEY = "ae2_pattern_disk_upgrades";

    /** 旧版 AppFlux / 本模组自装配库存使用的 NBT 键，仅作迁移读取。 */
    private static final String LEGACY_NBT_KEY = "upgrades";

    private static final String APPFLUX_FIELD = "af_upgrades";
    private static final String EAP_FIELD = "eap$compatUpgrades";

    private final PatternProviderLogic logic;
    private final PatternProviderLogicHost host;
    private final IUpgradeInventory inventory;
    private final boolean managedByMixin;

    private ProviderUpgrades(PatternProviderLogic logic, PatternProviderLogicHost host,
            IUpgradeInventory inventory, boolean managedByMixin) {
        this.logic = logic;
        this.host = host;
        this.inventory = inventory;
        this.managedByMixin = managedByMixin;
    }

    /**
     * 建立库存并把 AppFlux / ExtendedAE Plus 的字段换成同一对象。
     *
     * @param slots 设备可用升级卡的张数上限之和（也就是应显示的升级槽数）
     */
    public static ProviderUpgrades create(PatternProviderLogic logic, PatternProviderLogicHost host, int slots,
            Runnable onChange) {
        if (slots <= 0) {
            return new ProviderUpgrades(logic, host, UpgradeInventories.empty(), false);
        }

        var created = new ProviderUpgrades[1];
        var inventory = UpgradeInventories.forMachine(host.getTerminalIcon().getItem(), slots,
                () -> created[0].changed(onChange));
        boolean appFluxPresent = ModList.get().isLoaded("appflux");
        boolean appFluxAdopted = replaceField(logic, APPFLUX_FIELD, inventory);
        // 只在 AppFlux 缺席时接管 ExtendedAE Plus 的本地库存字段：ExtendedAE Plus 判断
        // “AppFlux 库存是否还在”的条件是 getUpgrades() != eap$compatUpgrades，两个字段指向同一对象
        // 会被它当成没有可用升级、虚拟合成卡与频道卡随之失效。
        boolean eapLocalAdopted = !appFluxPresent && replaceField(logic, EAP_FIELD, inventory);

        if (appFluxPresent && !appFluxAdopted) {
            LOGGER.warn("Could not attach the shared upgrade inventory to Applied Flux's {} field; "
                    + "the induction card may not supply power", APPFLUX_FIELD);
        }

        // AppFlux 在场时它负责存档/掉落/清空 af_upgrades；不在场时 ExtendedAE Plus 的本地库存
        // 才走它自己的存档通道。两者都没有才由本类自管。
        boolean managedByMixin = appFluxAdopted || eapLocalAdopted;
        var result = new ProviderUpgrades(logic, host, inventory, managedByMixin);
        created[0] = result;
        return result;
    }

    public IUpgradeInventory inventory() {
        return inventory;
    }

    /** 玩家在菜单里改动卡牌后：先通知宿主存档，再把两个集成模组的缓存状态刷新。 */
    private void changed(Runnable onChange) {
        try {
            onChange.run();
        } catch (RuntimeException e) {
            LOGGER.debug("Provider upgrade change callback failed", e);
        }
        notifyIntegrations();
    }

    private void notifyIntegrations() {
        boolean appFluxHandled = invokeNoArg(logic, "af_onUpgradesChanged");
        if (!appFluxHandled) {
            // AppFlux 不在或调用失败时至少把宿主存一下。
            try {
                host.saveChanges();
            } catch (RuntimeException e) {
                LOGGER.debug("Failed to save provider host after upgrade change", e);
            }
        }
        invokeNoArg(logic, "eap$onCompatUpgradesChangedHook");
    }

    public void writeToNBT(CompoundTag tag, HolderLookup.Provider registries) {
        if (managedByMixin || isEmpty()) {
            return;
        }
        inventory.writeToNBT(tag, NBT_KEY, registries);
    }

    public void readFromNBT(CompoundTag tag, HolderLookup.Provider registries) {
        if (isEmpty()) {
            return;
        }
        if (managedByMixin) {
            // 集成模组的读档注入已经从各自的键把内容读进这个库存；只有旧存档只有一个键、
            // 而当前由另一个模组接管时才补读另一个键。
            if (!tag.contains(LEGACY_NBT_KEY, Tag.TAG_COMPOUND)
                    && tag.contains(NBT_KEY, Tag.TAG_COMPOUND)) {
                inventory.readFromNBT(tag, NBT_KEY, registries);
            }
        } else if (tag.contains(NBT_KEY, Tag.TAG_COMPOUND)) {
            inventory.readFromNBT(tag, NBT_KEY, registries);
        } else if (tag.contains(LEGACY_NBT_KEY, Tag.TAG_COMPOUND)) {
            inventory.readFromNBT(tag, LEGACY_NBT_KEY, registries);
        }
        notifyIntegrations();
    }

    public void addDrops(List<ItemStack> drops) {
        if (managedByMixin) {
            // AppFlux / ExtendedAE Plus 的掉落注入已经把同一份库存掉出去了。
            return;
        }
        for (ItemStack stack : inventory) {
            if (!stack.isEmpty()) {
                drops.add(stack.copy());
            }
        }
    }

    public void clear() {
        if (managedByMixin) {
            return;
        }
        inventory.clear();
    }

    private boolean isEmpty() {
        return inventory == UpgradeInventories.empty();
    }

    /**
     * 取宿主当前生效的升级库存：优先走逻辑自己的 {@link IUpgradeableObject} 实现，
     * 兼容没有显式实现该接口的旧逻辑（退回 AppFlux 的反射路径）。
     */
    @Nullable
    public static IUpgradeInventory upgradesOf(PatternProviderLogicHost host) {
        if (host.getLogic() instanceof IUpgradeableObject upgradeable) {
            return upgradeable.getUpgrades();
        }
        return AppFluxInductionCard.upgradesOf(host);
    }

    private static boolean replaceField(Object target, String fieldName, IUpgradeInventory replacement) {
        Class<?> type = target.getClass();
        while (type != null) {
            try {
                Field field = type.getDeclaredField(fieldName);
                field.setAccessible(true);
                field.set(target, replacement);
                return true;
            } catch (NoSuchFieldException ignored) {
                type = type.getSuperclass();
            } catch (ReflectiveOperationException | RuntimeException e) {
                LOGGER.debug("Failed to replace field {}", fieldName, e);
                return false;
            }
        }
        return false;
    }

    private static boolean invokeNoArg(Object target, String methodName) {
        Class<?> type = target.getClass();
        while (type != null) {
            try {
                Method method = type.getDeclaredMethod(methodName);
                method.setAccessible(true);
                method.invoke(target);
                return true;
            } catch (NoSuchMethodException ignored) {
                type = type.getSuperclass();
            } catch (ReflectiveOperationException | RuntimeException e) {
                LOGGER.debug("Failed to invoke {}", methodName, e);
                return false;
            }
        }
        return false;
    }
}