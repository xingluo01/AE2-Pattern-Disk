package io.github.lounode.ae2pattern.game;

import java.util.Arrays;

import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

import appeng.crafting.execution.CraftingCpuLogic;
import appeng.crafting.execution.ElapsedTimeTracker;

import io.github.lounode.ae2pattern.AE2PatternDisk;
import io.github.lounode.ae2pattern.common.logic.BatchCpuHandover;

/**
 * 服务端混入是否真的挂上的运行时断言。
 *
 * <p>默认开发运行期同时装了几个会接管 CPU 派发的邻居，按回退策略本模组的整批注入在那种环境里会让路，
 * 光看游戏能不能启动不能证明混入本身被正确应用。这里直接检查目标类有没有被混入加上访问接口、
 * {@code CraftingCpuLogic} 有没有合入注入处理器——混入签名写错时 {@code require = 0} 会静默失效，
 * 这个 GameTest 就会失败。</p>
 */
@GameTestHolder(AE2PatternDisk.MOD_ID)
@PrefixGameTestTemplate(false)
public final class CpuBatchMixinGameTest {

    @GameTest(template = "empty")
    public static void cpuBatchMixinAccessorsAreApplied(GameTestHelper h) {
        try {
            Class<?> jobClass = Class.forName("appeng.crafting.execution.ExecutingCraftingJob");
            if (!BatchCpuHandover.CpuJobAccess.class.isAssignableFrom(jobClass)) {
                throw new AssertionError("ExecutingCraftingJob 没有混入 CpuJobAccess");
            }
            Class<?> taskClass = Class.forName("appeng.crafting.execution.ExecutingCraftingJob$TaskProgress");
            if (!BatchCpuHandover.TaskRemaining.class.isAssignableFrom(taskClass)) {
                throw new AssertionError("TaskProgress 没有混入 TaskRemaining");
            }
            if (!BatchCpuHandover.ContainerTimeAccess.class.isAssignableFrom(ElapsedTimeTracker.class)) {
                throw new AssertionError("ElapsedTimeTracker 没有混入 ContainerTimeAccess");
            }
            // 混入会把注入处理器合进目标类并改名成 handler$xxx$... 形式，所以按原方法名片段查。
            boolean hasHandler = Arrays.stream(CraftingCpuLogic.class.getDeclaredMethods())
                    .anyMatch(method -> method.getName().contains("batchHandover"));
            if (!hasHandler) {
                throw new AssertionError("CraftingCpuLogic 没有合入 ae2pattern$batchHandover 处理器");
            }
        } catch (ReflectiveOperationException broken) {
            throw new AssertionError("找不到 AE2 的 CPU 目标类", broken);
        }
        h.succeed();
    }
}