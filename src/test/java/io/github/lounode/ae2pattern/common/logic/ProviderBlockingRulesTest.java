package io.github.lounode.ae2pattern.common.logic;

import java.util.List;

import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

import net.minecraft.SharedConstants;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.Bootstrap;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.neoforged.fml.loading.LoadingModList;

import appeng.api.crafting.IPatternDetails;
import appeng.api.stacks.AEItemKey;
import appeng.api.stacks.GenericStack;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

/**
 * 智能阻挡的判定与支撑状态：
 *
 * <ul>
 * <li>归属判定四象限（同归属放行、未归属且含样板输入才挡）；</li>
 * <li>目标归属记账：按坐标 + 接入面、方块/方块实体换掉即失效；</li>
 * <li>样板身份规范化：重建时等价新对象沿用旧代表，重复样板收成一个，认不出的退回自身。</li>
 * </ul>
 */
class ProviderBlockingRulesTest {

    @BeforeAll
    static void bootstrap() {
        SharedConstants.tryDetectVersion();
        try (var loading = mockStatic(LoadingModList.class)) {
            var mods = mock(LoadingModList.class);
            when(mods.getModFiles()).thenReturn(List.of());
            loading.when(LoadingModList::get).thenReturn(mods);
            Bootstrap.bootStrap();
        }
    }

    @Test
    void onlyUnownedTargetsWithPatternInputsAreBlocked() {
        assertFalse(ProviderBlockingRules.isBlocked(true, true),
                "同归属放行：同配方可以继续堆，吃满并行与速度升级");
        assertFalse(ProviderBlockingRules.isBlocked(true, false));
        assertFalse(ProviderBlockingRules.isBlocked(false, false),
                "未归属但目标里没有样板输入（空、或只有产物/升级卡）时先到先得");
        assertTrue(ProviderBlockingRules.isBlocked(false, true),
                "未归属且目标里已有别的样板的输入时换目标");
    }

    @Test
    void ownershipIsPerTargetSideAndPattern() {
        var ownership = new ProviderTargetOwnership();
        var pos = new BlockPos(1, 2, 3);
        var first = new TestPattern(1);
        var second = new TestPattern(2);
        var be = mock(BlockEntity.class);

        assertFalse(ownership.isOwnedBy(pos, Direction.NORTH, be, Blocks.IRON_BLOCK, first));

        ownership.claim(pos, Direction.NORTH, be, Blocks.IRON_BLOCK, first);
        assertTrue(ownership.isOwnedBy(pos, Direction.NORTH, be, Blocks.IRON_BLOCK, first));
        assertFalse(ownership.isOwnedBy(pos, Direction.NORTH, be, Blocks.IRON_BLOCK, second),
                "归属只认上次成功的那张样板");
        assertFalse(ownership.isOwnedBy(pos, Direction.SOUTH, be, Blocks.IRON_BLOCK, first),
                "不同接入面各自记账");
        assertFalse(ownership.isOwnedBy(new BlockPos(4, 5, 6), Direction.NORTH, be, Blocks.IRON_BLOCK, first),
                "不同目标坐标各自记账");
    }

    @Test
    void ownershipIsInvalidatedWhenTargetChanges() {
        var ownership = new ProviderTargetOwnership();
        var pos = new BlockPos(1, 2, 3);
        var pattern = new TestPattern(1);
        var be = mock(BlockEntity.class);
        var newBe = mock(BlockEntity.class);

        ownership.claim(pos, Direction.NORTH, be, Blocks.IRON_BLOCK, pattern);
        assertFalse(ownership.isOwnedBy(pos, Direction.NORTH, newBe, Blocks.IRON_BLOCK, pattern),
                "换成另一个方块实体实例后，旧归属作废");
        assertFalse(ownership.isOwnedBy(pos, Direction.NORTH, be, Blocks.GOLD_BLOCK, pattern),
                "目标方块换成别的方块后，旧归属作废");

        ownership.claim(pos, Direction.NORTH, be, Blocks.IRON_BLOCK, pattern);
        ownership.clear();
        assertFalse(ownership.isOwnedBy(pos, Direction.NORTH, be, Blocks.IRON_BLOCK, pattern),
                "clear 后不保留归属");
    }

    @Test
    void ownershipWorksForTargetsWithoutBlockEntity() {
        var ownership = new ProviderTargetOwnership();
        var pos = new BlockPos(1, 2, 3);
        var pattern = new TestPattern(1);

        ownership.claim(pos, Direction.NORTH, null, Blocks.IRON_BLOCK, pattern);
        assertTrue(ownership.isOwnedBy(pos, Direction.NORTH, null, Blocks.IRON_BLOCK, pattern),
                "只暴露能力、没有方块实体的目标也能记归属");
        assertFalse(ownership.isOwnedBy(pos, Direction.NORTH, mock(BlockEntity.class), Blocks.IRON_BLOCK, pattern),
                "之后出现方块实体说明目标变了");
    }

    @Test
    void canonicalPatternsReuseIdentityAcrossRebuilds() {
        var canonical = new CanonicalPatterns();
        var first = new TestPattern(7);
        canonical.rebuild(List.of(first));
        assertSame(first, canonical.resolve(first));

        var redecoded = new TestPattern(7);
        canonical.rebuild(List.of(redecoded));
        assertSame(first, canonical.resolve(redecoded),
                "重建后等价的新解码对象必须认回旧代表，归属记忆才接得上");

        var duplicate = new TestPattern(7);
        var other = new TestPattern(8);
        canonical.rebuild(List.of(new TestPattern(7), duplicate, other));
        assertSame(first, canonical.resolve(duplicate), "同一批里的重复样板收成一个代表");
        assertSame(other, canonical.resolve(other));
        assertNotSame(first, canonical.resolve(other));
        assertSame(first, canonical.resolve(new TestPattern(7)), "等价但不在集合里的入参也能解析到代表");

        canonical.clear();
        var fresh = new TestPattern(7);
        assertSame(fresh, canonical.resolve(fresh), "清空后不带旧记忆");
    }

    @Test
    void canonicalPatternsFallBackToIdentityWithoutEquals() {
        var canonical = new CanonicalPatterns();
        var a = mock(IPatternDetails.class);
        var b = mock(IPatternDetails.class);
        canonical.rebuild(List.of(a));
        canonical.rebuild(List.of(b));
        assertSame(b, canonical.resolve(b));
        assertSame(a, canonical.resolve(a),
                "不实现 equals 的样板识别不出等价，只会退回自身身份，不会错认成别的样板");
    }

    /** 等价按 id 判定的样板替身：与 AE2 样板实现 equals/hashCode 的契约一致。 */
    private record TestPattern(int id) implements IPatternDetails {

        @Override
        public AEItemKey getDefinition() {
            return null;
        }

        @Override
        public IInput[] getInputs() {
            return new IInput[0];
        }

        @Override
        public List<GenericStack> getOutputs() {
            return List.of();
        }
    }
}