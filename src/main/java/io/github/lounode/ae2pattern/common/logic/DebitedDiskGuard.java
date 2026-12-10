package io.github.lounode.ae2pattern.common.logic;

import net.minecraft.core.BlockPos;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.LevelAccessor;
import net.minecraft.world.level.block.entity.BlockEntity;

import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.player.PlayerInteractEvent;
import net.neoforged.neoforge.event.level.BlockEvent;
import net.neoforged.neoforge.event.level.ExplosionEvent;

import appeng.api.parts.IPartHost;
import appeng.util.InteractionUtil;

import io.github.lounode.ae2pattern.AE2PatternDisk;
import io.github.lounode.ae2pattern.api.IPatternDiskHost;
import io.github.lounode.ae2pattern.api.PatternDiskApi;

/**
 * 欠着空白样板的样板磁盘所在容器：不许拆、不许炸。
 *
 * <p>账挂在盘上，盘一旦被"拆掉"就跟着物品走了——容器被破坏时磁盘会掉出来，等于把债一起搬走，所以破坏要在
 * 玩家动手之前拦住。三条口子在这里合起来：左键挖掘（{@link BlockEvent.BreakEvent}）、扳手潜行右键拆除
 * （{@link PlayerInteractEvent.RightClickBlock}，AE2 自己的拆除钩子走的是同一条事件）、爆炸（
 * {@link ExplosionEvent.Detonate} 里把这一格从爆炸波及列表里摘掉）。</p>
 *
 * <p>挡不住也认了的口子（写在这里免得下次重新分析）：活塞推动、命令（{@code /setblock}、{@code /fill} 覆盖）、
 * 别的模组绕过事件直接改方块。这些路径上盘会离开容器，账跟着盘走（盘被销毁即销账），防护的目的只是让"正常
 * 玩法"没有赚头，不是防作弊。</p>
 *
 * <p>盘片本身被别的通道抽走的情形不在这里：那一条由磁盘栏（{@code DiskHostSupport}）挡——存在欠账的容器
 * 整栏不取不放，绕过了也没有别的出口。</p>
 */
@EventBusSubscriber(modid = AE2PatternDisk.MOD_ID)
public final class DebitedDiskGuard {

    private DebitedDiskGuard() {
    }

    /** 左键挖掘（含创造模式）：这一格里有欠账的盘就不许挖。不弹提示——挖不动本身就是回执。 */
    @SubscribeEvent
    public static void onBreak(BlockEvent.BreakEvent event) {
        if (!holdsLockedDisk(event.getLevel(), event.getPos(), null)) {
            return;
        }
        event.setCanceled(true);
    }

    /** 扳手潜行右键拆除：方块与线缆上的面板部件都走这里。同样不弹提示。 */
    @SubscribeEvent
    public static void onWrench(PlayerInteractEvent.RightClickBlock event) {
        var player = event.getEntity();
        if (!InteractionUtil.isInAlternateUseMode(player)
                || !InteractionUtil.canWrenchDisassemble(player.getItemInHand(event.getHand()))) {
            return;
        }
        if (!holdsLockedDisk(event.getLevel(), event.getPos(), event.getFace())) {
            return;
        }
        event.setCanceled(true);
        event.setCancellationResult(net.minecraft.world.InteractionResult.FAIL);
    }

    /** 爆炸：把这一格从波及列表里摘掉（爆炸抗性之外的第二道）。 */
    @SubscribeEvent
    public static void onExplode(ExplosionEvent.Detonate event) {
        var level = event.getLevel();
        event.getAffectedBlocks().removeIf(pos -> holdsLockedDisk(level, pos, null));
    }

    /**
     * @param face 扳手点击的那一面：先看这一面，再看六面与中心部件
     * @return 这一格（方块本体或它上面的任一部件）的磁盘栏里有没有欠账的盘
     */
    private static boolean holdsLockedDisk(LevelAccessor level, BlockPos pos, net.minecraft.core.Direction face) {
        BlockEntity be = level.getBlockEntity(pos);
        if (be instanceof IPatternDiskHost host && anyLocked(host.getDiskInventory())) {
            return true;
        }
        if (!(be instanceof IPartHost partHost)) {
            return false;
        }
        // 线缆本身不是 IPatternDiskHost：面板挂在某个面上，而"挖线缆"与"爆炸"都不带面。
        // 只查 getPart(face) 会漏掉这两个入口——线缆被拆掉时部件会跟着掉，债也就跟着盘走了。
        if (face != null && partLocked(partHost.getPart(face))) {
            return true;
        }
        for (var side : net.minecraft.core.Direction.values()) {
            if (partLocked(partHost.getPart(side))) {
                return true;
            }
        }
        return partLocked(partHost.getPart(null));
    }

    private static boolean partLocked(Object part) {
        return part instanceof IPatternDiskHost host && anyLocked(host.getDiskInventory());
    }

    private static boolean anyLocked(appeng.api.inventories.InternalInventory inventory) {
        if (inventory == null) {
            return false;
        }
        for (int slot = 0; slot < inventory.size(); slot++) {
            ItemStack stack = inventory.getStackInSlot(slot);
            if (PatternDiskApi.isIndebted(stack)) {
                return true;
            }
        }
        return false;
    }
}
