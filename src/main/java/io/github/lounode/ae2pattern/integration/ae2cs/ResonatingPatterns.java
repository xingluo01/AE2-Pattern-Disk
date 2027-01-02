package io.github.lounode.ae2pattern.integration.ae2cs;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import net.minecraft.ChatFormatting;
import net.minecraft.core.GlobalPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.context.UseOnContext;

import org.jetbrains.annotations.Nullable;

import appeng.api.crafting.IPatternDetails;
import appeng.api.stacks.GenericStack;

import io.github.lounode.ae2pattern.AEPatternRegistries;
import io.github.lounode.ae2pattern.api.PatternClassifier;
import io.github.lounode.ae2pattern.api.PatternDiskContents;
import io.github.lounode.ae2pattern.common.item.PatternDiskItem;
import io.github.lounode.ae2cs.common.init.AECSDataComponents;
import io.github.lounode.ae2cs.common.init.AECSItems;
import io.github.lounode.ae2cs.common.me.crafting.EncodedResonatingPattern;
import io.github.lounode.ae2cs.common.me.crafting.ResonatingPatternDetails;

/**
 * AE2 Crystal Science 谐振样板的可选集成。
 *
 * <p>本类只在 {@link AecsSoftDep#supportsResonatingProvider()} 通过后才会被调用；
 * 缺少该模组时不能触碰下面这些 AECS 类型。</p>
 */
public final class ResonatingPatterns {

    private static final ResourceLocation RESONATING_PATTERN_ID = ResourceLocation.parse(PatternDiskItem.RESONATING_PATTERN);
    @Nullable
    private static Boolean available;

    private ResonatingPatterns() {
    }

    /** 谐振样板是否可用：需要 AE2CS 已加载且物品已注册。 */
    public static boolean isAvailable() {
        if (available == null) {
            available = AecsSoftDep.supportsResonatingProvider()
                    && BuiltInRegistries.ITEM.containsKey(RESONATING_PATTERN_ID);
        }
        return available;
    }

    public static boolean isResonating(@Nullable IPatternDetails details) {
        if (details == null) {
            return false;
        }
        return PatternDiskItem.RESONATING_PATTERN.equals(PatternClassifier.typeOf(details));
    }

    /** 手持物是不是一张装着谐振配方的谐振样板磁盘。 */
    public static boolean isResonatingDisk(ItemStack stack) {
        if (!isAvailable() || !(stack.getItem() instanceof PatternDiskItem disk)) {
            return false;
        }
        var contents = disk.contents(stack);
        return PatternDiskItem.RESONATING_PATTERN.equals(contents.type()) && !contents.patterns().isEmpty();
    }

    /** 世界高亮用的一条绑定目标；selected 表示它绑在配方的当前选中输入上。 */
    public record DisplayTarget(EncodedResonatingPattern.Target target, boolean selected) {
    }

    /**
     * 谐振样板磁盘的目标面高亮：按磁盘当前选中槽位决定亮色。
     *
     * <p>盘内每个格子只取该格配方当前选中输入对应的发配位置；选中的盘内槽位亮绿，其余格子的已标记目标暗蓝。</p>
     */
    public static List<DisplayTarget> boundTargets(ItemStack diskStack) {
        if (!isResonatingDisk(diskStack)) {
            return List.of();
        }
        var disk = (PatternDiskItem) diskStack.getItem();
        var contents = disk.contents(diskStack);
        int selectedSlot = selectedSlotIndex(diskStack, contents.patterns().size());
        Map<EncodedResonatingPattern.Target, Boolean> targets = new LinkedHashMap<>();
        for (int slot = 0; slot < contents.patterns().size(); slot++) {
            var pattern = contents.patterns().get(slot);
            var encoded = pattern.get(AECSDataComponents.ENCODED_RESONATING_PATTERN.get());
            if (encoded == null) {
                continue;
            }
            int selected = resolveSelectedForDisplay(pattern, encoded);
            if (selected < 0) {
                continue;
            }
            var target = encoded.targetOfSparseInput(selected);
            if (target.isEmpty()) {
                continue;
            }
            targets.merge(target.get(), slot == selectedSlot, Boolean::logicalOr);
        }
        List<DisplayTarget> result = new ArrayList<>(targets.size());
        for (var entry : targets.entrySet()) {
            result.add(new DisplayTarget(entry.getKey(), entry.getValue()));
        }
        return result;
    }

    @Nullable
    public static List<GenericStack> sparseInputs(IPatternDetails details) {
        if (details instanceof ResonatingPatternDetails resonating) {
            return resonating.getSparseInputs();
        }
        return null;
    }

    @Nullable
    public static List<GenericStack> sparseOutputs(IPatternDetails details) {
        if (details instanceof ResonatingPatternDetails resonating) {
            return resonating.getSparseOutputs();
        }
        return null;
    }

    @Nullable
    public static ItemStack encode(List<GenericStack> sparseInputs, List<GenericStack> sparseOutputs) {
        if (!isAvailable() || sparseInputs.isEmpty() || sparseOutputs.isEmpty()) {
            return null;
        }
        try {
            ItemStack stack = AECSItems.RESONATING_PATTERN.get().getDefaultInstance();
            ResonatingPatternDetails.encode(stack, sparseInputs, sparseOutputs);
            return stack;
        } catch (RuntimeException | LinkageError e) {
            return null;
        }
    }

    /**
     * 让谐振类型样板磁盘像单个谐振样板一样，用右键方块面来分配/取消当前选中槽位的目标面。
     *
     * <p>盘内每个格子有自己的发配位置：先在盘内选中一个槽位，右键时只处理该槽配方当前选中输入的发配位置；
     * 已绑在同一方块面则该格取消，否则改绑到该面。弹出提示只看盘内槽位对应与变化结果，不读取材料名。
     * 语义与 AECS {@code ResonatingPatternItem#onItemUseFirst} 对齐：点到已绑定的同一方块面即取消绑定。</p>
     */
    public static InteractionResult tryMarkFace(ItemStack diskStack, UseOnContext context) {
        if (!isAvailable() || !(diskStack.getItem() instanceof PatternDiskItem disk)) {
            return InteractionResult.PASS;
        }
        Player player = context.getPlayer();
        if (player == null || context.getHand() != InteractionHand.MAIN_HAND) {
            return InteractionResult.PASS;
        }
        var contents = disk.contents(diskStack);
        if (!PatternDiskItem.RESONATING_PATTERN.equals(contents.type()) || contents.patterns().isEmpty()) {
            return InteractionResult.PASS;
        }
        if (appeng.util.InteractionUtil.isInAlternateUseMode(player)) {
            return InteractionResult.PASS;
        }
        var level = context.getLevel();
        if (level.isClientSide()) {
            return InteractionResult.SUCCESS;
        }
        int totalSlots = contents.patterns().size();
        int slot = selectedSlotIndex(diskStack, totalSlots);
        var copy = contents.patterns().get(slot).copy();
        var encoded = copy.get(AECSDataComponents.ENCODED_RESONATING_PATTERN.get());
        int selected = encoded == null ? -1 : resolveSelectedNonEmpty(copy, encoded);
        if (selected < 0) {
            player.displayClientMessage(Component.translatable("ae2cs.msg.resonating_pattern.no_valid_inputs")
                    .withStyle(ChatFormatting.RED), true);
            return InteractionResult.CONSUME;
        }
        var target = new EncodedResonatingPattern.Target(
                GlobalPos.of(level.dimension(), context.getClickedPos()), context.getClickedFace());
        var existing = encoded.targetOfSparseInput(selected);
        boolean unmark = existing.isPresent() && existing.get().equals(target);
        EncodedResonatingPattern.Target nextTarget = unmark ? null : target;
        var updated = encoded.withTarget(selected, nextTarget);
        if (updated.equals(encoded)) {
            return InteractionResult.CONSUME;
        }
        copy.set(AECSDataComponents.ENCODED_RESONATING_PATTERN.get(), updated);
        var patterns = new ArrayList<ItemStack>(contents.patterns());
        patterns.set(slot, copy);
        diskStack.set(AEPatternRegistries.DISK_CONTENTS.get(),
                new PatternDiskContents(contents.type(), contents.capacity(), patterns, contents.debt()));
        Component message;
        if (unmark) {
            message = Component.translatable("ae2cs.msg.resonating_provider.unmarked", slot + 1, totalSlots);
        } else {
            var pos = context.getClickedPos();
            message = Component.translatable("ae2cs.msg.resonating_provider.marked",
                    slot + 1, totalSlots, pos.getX(), pos.getY(), pos.getZ(), context.getClickedFace().getName());
        }
        player.displayClientMessage(message.copy().withStyle(unmark ? ChatFormatting.GRAY : ChatFormatting.GREEN), true);
        return InteractionResult.CONSUME;
    }

    /**
     * 按住 AE 替代使用模式滚动时，在盘内各槽位之间切换当前选中的槽位。
     *
     * <p>提示直接沿用 AECS 谐振绑定工具的供应器槽位提示系统（selected_marked / selected_unmarked），
     * 标记状态取该槽配方当前选中输入的发配位置是否存在，不读取槽内材料名。</p>
     */
    public static void scrollSelectedSlot(Player player, ItemStack diskStack, boolean next) {
        if (!isAvailable() || !(diskStack.getItem() instanceof PatternDiskItem disk)) {
            return;
        }
        var contents = disk.contents(diskStack);
        if (!PatternDiskItem.RESONATING_PATTERN.equals(contents.type()) || contents.patterns().isEmpty()) {
            return;
        }
        int totalSlots = contents.patterns().size();
        int current = selectedSlotIndex(diskStack, totalSlots);
        int chosen = Math.floorMod(current + (next ? 1 : -1), totalSlots);
        diskStack.set(AEPatternRegistries.RESONATING_DISK_SELECTED_SLOT.get(), chosen);
        var target = slotTarget(contents.patterns().get(chosen));
        Component message;
        if (target.isPresent()) {
            var pos = target.get().pos().pos();
            message = Component.translatable("ae2cs.msg.resonating_provider.selected_marked",
                    chosen + 1, totalSlots, pos.getX(), pos.getY(), pos.getZ(), target.get().face().getName());
        } else {
            message = Component.translatable("ae2cs.msg.resonating_provider.selected_unmarked",
                    chosen + 1, totalSlots);
        }
        player.displayClientMessage(message.copy().withStyle(ChatFormatting.GRAY), true);
    }

    /** 磁盘当前选中的槽位下标；越界时按盘内现有配方数夹回，空盘返回 0。 */
    public static int selectedSlotIndex(ItemStack diskStack, int totalSlots) {
        if (totalSlots <= 0) {
            return 0;
        }
        int raw = diskStack.getOrDefault(AEPatternRegistries.RESONATING_DISK_SELECTED_SLOT.get(), 0);
        return Math.floorMod(raw, totalSlots);
    }

    /** 该槽位对应的样板在其当前选中输入上的发配位置；未标记或无效时返回空。 */
    private static java.util.Optional<EncodedResonatingPattern.Target> slotTarget(ItemStack pattern) {
        var encoded = pattern.get(AECSDataComponents.ENCODED_RESONATING_PATTERN.get());
        if (encoded == null) {
            return java.util.Optional.empty();
        }
        int selected = resolveSelectedForDisplay(pattern, encoded);
        return selected >= 0 ? encoded.targetOfSparseInput(selected) : java.util.Optional.empty();
    }

    private static int resolveSelectedForDisplay(ItemStack patternStack, EncodedResonatingPattern encoded) {
        int size = encoded.sparseInputs().size();
        if (size <= 0) {
            return -1;
        }
        int selected = ResonatingPatternDetails.clampSelected(
                patternStack.getOrDefault(AECSDataComponents.RESONATING_PATTERN_SELECTED_INPUT.get(), 0), size);
        if (isNonEmptySparseInput(encoded, selected)) {
            return selected;
        }
        for (int step = 1; step <= size; step++) {
            int index = Math.floorMod(selected - 1 + step, size);
            if (isNonEmptySparseInput(encoded, index)) {
                return index;
            }
        }
        return -1;
    }

    private static int findNextNonEmpty(EncodedResonatingPattern encoded, int current) {
        int size = encoded.sparseInputs().size();
        for (int step = 1; step <= size; step++) {
            int index = Math.floorMod(current + step, size);
            if (isNonEmptySparseInput(encoded, index)) {
                return index;
            }
        }
        return -1;
    }

    private static int findPrevNonEmpty(EncodedResonatingPattern encoded, int current) {
        int size = encoded.sparseInputs().size();
        for (int step = 1; step <= size; step++) {
            int index = Math.floorMod(current - step, size);
            if (isNonEmptySparseInput(encoded, index)) {
                return index;
            }
        }
        return -1;
    }

    private static int resolveSelectedNonEmpty(ItemStack patternStack, EncodedResonatingPattern encoded) {
        int size = encoded.sparseInputs().size();
        if (size <= 0) {
            return -1;
        }
        int selected = ResonatingPatternDetails.clampSelected(
                patternStack.getOrDefault(AECSDataComponents.RESONATING_PATTERN_SELECTED_INPUT.get(), 0), size);
        if (isNonEmptySparseInput(encoded, selected)) {
            return selected;
        }
        for (int step = 1; step <= size; step++) {
            int index = Math.floorMod(selected - 1 + step, size);
            if (isNonEmptySparseInput(encoded, index)) {
                patternStack.set(AECSDataComponents.RESONATING_PATTERN_SELECTED_INPUT.get(), index);
                return index;
            }
        }
        return -1;
    }

    private static boolean isNonEmptySparseInput(EncodedResonatingPattern encoded, int index) {
        if (index < 0 || index >= encoded.sparseInputs().size()) {
            return false;
        }
        GenericStack stack = encoded.sparseInputs().get(index);
        return stack != null && stack.amount() > 0;
    }

    private static int countNonEmpty(EncodedResonatingPattern encoded) {
        int count = 0;
        for (int i = 0; i < encoded.sparseInputs().size(); i++) {
            if (isNonEmptySparseInput(encoded, i)) {
                count++;
            }
        }
        return count;
    }

    private static int ordinalOfNonEmpty(EncodedResonatingPattern encoded, int index) {
        if (!isNonEmptySparseInput(encoded, index)) {
            return 0;
        }
        int count = 0;
        for (int i = 0; i <= index && i < encoded.sparseInputs().size(); i++) {
            if (isNonEmptySparseInput(encoded, i)) {
                count++;
            }
        }
        return count;
    }
}
