package io.github.lounode.ae2pattern.common.logic;

import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.Map;

import org.jetbrains.annotations.Nullable;

import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.level.block.state.BlockState;

/**
 * Right-click targets of the pattern disk provider upgrade item.
 *
 * <p>Kept as resource-location tables on purpose: optional-mod blocks are looked up lazily through the
 * block registry, so this always-loaded class never links against optional neighbor types.</p>
 */
public final class ProviderUpgradeInteractions {

    private static final Map<ResourceLocation, ResourceLocation> PROVIDER_CONVERSIONS = new HashMap<>();
    private static final Map<ResourceLocation, UpgradeUseHandler> SPECIAL_HANDLERS = new LinkedHashMap<>();

    private static boolean bootstrapped;

    private ProviderUpgradeInteractions() {}

    /** Registers the in-world provider conversions that mirror the crafting recipes. */
    public static void bootstrap() {
        if (bootstrapped) {
            return;
        }
        bootstrapped = true;

        registerProviderConversion("ae2:pattern_provider", "ae2_pattern_disk:pattern_disk_provider");
        registerProviderConversion("ae2_pattern_disk:pattern_disk_provider",
                "ae2_pattern_disk:marked_pattern_disk_provider");
        registerProviderConversion("ae2lt:overloaded_pattern_provider",
                "ae2_pattern_disk:overloaded_pattern_disk_provider");
        registerProviderConversion("ae2ltpp:packaged_pattern_provider",
                "ae2_pattern_disk:packaged_pattern_disk_provider");
        registerProviderConversion("ae2ltpp:wireless_packaged_pattern_provider",
                "ae2_pattern_disk:wireless_packaged_pattern_disk_provider");
        registerProviderConversion("ae2cs:resonating_pattern_provider",
                "ae2_pattern_disk:resonating_pattern_disk_provider");
        registerProviderConversion("ae2cs:meteorite_pattern_provider",
                "ae2_pattern_disk:meteorite_pattern_provider");
    }

    public static void registerProviderConversion(String sourceBlockId, String targetBlockId) {
        PROVIDER_CONVERSIONS.put(ResourceLocation.parse(sourceBlockId), ResourceLocation.parse(targetBlockId));
    }

    public static void registerSpecialHandler(String clickedBlockId, UpgradeUseHandler handler) {
        SPECIAL_HANDLERS.put(ResourceLocation.parse(clickedBlockId), handler);
    }

    /** @return target provider block id, or {@code null} if this block is not a convertible provider */
    public static @Nullable ResourceLocation providerTargetId(BlockState state) {
        return PROVIDER_CONVERSIONS.get(BuiltInRegistries.BLOCK.getKey(state.getBlock()));
    }

    /** @return special multiblock handler, or {@code null} if this block has no special interaction */
    public static @Nullable UpgradeUseHandler specialHandler(BlockState state) {
        return SPECIAL_HANDLERS.get(BuiltInRegistries.BLOCK.getKey(state.getBlock()));
    }

    /** Used on the client to stop the target's own GUI from opening on the same click. */
    public static boolean isKnownTarget(BlockState state) {
        ResourceLocation id = BuiltInRegistries.BLOCK.getKey(state.getBlock());
        return PROVIDER_CONVERSIONS.containsKey(id) || SPECIAL_HANDLERS.containsKey(id);
    }
}
