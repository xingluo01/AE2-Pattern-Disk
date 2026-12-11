package io.github.lounode.ae2pattern.game;

import java.util.List;

import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

import appeng.api.crafting.PatternDetailsHelper;
import appeng.api.stacks.GenericStack;

import io.github.lounode.ae2pattern.AE2PatternDisk;
import io.github.lounode.ae2pattern.AEPatternRegistries;
import io.github.lounode.ae2pattern.api.PatternDiskApi;
import io.github.lounode.ae2pattern.api.VirtualPatternAccess;
import io.github.lounode.ae2pattern.common.block.entity.PatternDiskProviderBlockEntity;
import io.github.lounode.ae2pattern.common.item.PatternDiskItem;
import io.github.lounode.ae2pattern.common.logic.DiskHostSupport;

/**
 * 欠账与上传落点的运行时断言：这两条规则都落在真方块实体或真磁盘组件上，纯 JUnit 摸不到。
 *
 * <p>
 * 三条各守一处「删掉覆写也照样编译」的行为：<b>欠债容器整栏不取不放</b>（守卫在
 * {@code DiskHostSupport.GuardedDiskInventory}）、<b>上传落到盘上且那一格永远读不到</b>（{@code UploadRow} 与
 * PR #7 的 {@code uploadToTerminalDisks}）、<b>欠债盘写入不问网络、省下的空白先抵债</b>
 * （{@code PatternDiskApi#writeAndCharge} 的抵债分支）。
 * </p>
 *
 * <p>
 * 这里刻意不建 ME 网络：抵债与上传两条都选了「欠着账的盘」，正因为盘的债在，记账不必问网络，
 * 用例才能在只有本模组与 AE2 的环境里跑起来而不需要网格夹具。
 * </p>
 */
@GameTestHolder(AE2PatternDisk.MOD_ID)
@PrefixGameTestTemplate(false)
public final class DiskDebtGuardGameTest {

    private static final BlockPos POS = new BlockPos(2, 2, 2);

    /** 欠债的容器整栏不取不放；债一清，同一栏立刻恢复。 */
    @GameTest(template = "empty")
    public static void indebtedContainerRefusesIo(GameTestHelper h) {
        var provider = provider(h);
        provider.getDiskInventory().setItemDirect(0, indebtedDisk(h));
        h.assertTrue(PatternDiskApi.isIndebted(provider.getDiskInventory().getStackInSlot(0)),
                "前置：装进去的盘应欠着 1 张空白样板");

        h.assertTrue(provider.getDiskInventory().extractItem(0, 1, false).isEmpty(),
                "欠债容器不该让盘被取出（盘一离开槽位，债就再也收不回来）");
        h.assertTrue(!provider.getDiskInventory().insertItem(1, new ItemStack(Items.DIAMOND), false).isEmpty(),
                "欠债容器连空格也不该收东西（换盘、塞备用盘都要等债结清）");

        // setItemDirect 是内部路径，守卫不拦：换一张不欠账的盘，接口应当立即恢复。
        provider.getDiskInventory().setItemDirect(0, new ItemStack(AEPatternRegistries.ITEM_DISK_1K.get()));
        h.assertFalse(provider.getDiskInventory().extractItem(0, 1, false).isEmpty(),
                "债结清后同一栏应能取出");
        h.succeed();
    }

    /** 上传落到第一张收得下它的盘上；那一格本身永远读不到东西。 */
    @GameTest(template = "empty")
    public static void uploadLandsOnDiskAndRowStaysEmpty(GameTestHelper h) {
        var provider = provider(h);
        // 盘上剩金→金锭、欠 1 张：上传铁→铁锭既不撞同主产物，也不必向网络要空白样板。
        provider.getDiskInventory().setItemDirect(0, indebtedDisk(h));
        var terminal = provider.getTerminalPatternInventory();

        h.assertTrue(PatternDiskApi.supportsTerminalUpload(terminal), "终端栏应被认成可写盘的一栏");
        h.assertTrue(terminal.getStackInSlot(0).isEmpty(), "落点这一格永远是空的：它不是盘上样板的窗口");

        var rest = PatternDiskApi.uploadToTerminalDisks(terminal, pattern(Items.IRON_ORE, Items.IRON_INGOT), false);
        h.assertTrue(rest.isEmpty(), "上传应被盘收下，实际退回 " + rest.getCount() + " 张");

        var contents = PatternDiskApi.contents(provider.getDiskInventory().getStackInSlot(0));
        h.assertTrue(contents.patterns().size() == 2, "上传的样板应落到盘上，实际盘上有 " + contents.patterns().size() + " 张");
        h.assertTrue(contents.debt() == 0, "写盘省下的那张空白应先抵这张盘的债，实际仍欠 " + contents.debt());
        h.assertTrue(terminal.getStackInSlot(0).isEmpty(), "落盘之后这一格仍是空的");
        h.succeed();
    }

    /** 欠债盘写入不问网络：省下的空白先抵债，抵完还有欠账就继续欠着。 */
    @GameTest(template = "empty")
    public static void writingToIndebtedDiskRepaysInsteadOfAskingNetwork(GameTestHelper h) {
        var disk = indebtedDisk(h);
        var before = PatternDiskApi.contents(disk);

        // sink 传 null：有网络可问的话这里会直接失败，所以"写进去了"本身就证明抵债没去问网络。
        var rest = PatternDiskApi.insert(disk, pattern(Items.COPPER_ORE, Items.COPPER_INGOT), h.getLevel(), null);
        h.assertTrue(rest.isEmpty(), "欠债盘写入应直接收下，实际退回 " + rest.getCount() + " 张");

        var after = PatternDiskApi.contents(disk);
        h.assertTrue(after.debt() == before.debt() - 1,
                "写盘应抵掉 1 张债：" + before.debt() + " → " + after.debt());
        h.assertTrue(after.patterns().size() == before.patterns().size() + 1, "样板数应加 1");
        h.succeed();
    }

    /** 不付账的删除按"取走"记账：删掉一条就欠一张，上限随之少一格。 */
    @GameTest(template = "empty")
    public static void removingWithoutPayingRecordsDebt(GameTestHelper h) {
        var disk = new ItemStack(AEPatternRegistries.ITEM_DISK_1K.get());
        var item = (PatternDiskItem) disk.getItem();
        h.assertTrue(item.tryInsert(disk, pattern(Items.IRON_ORE, Items.IRON_INGOT), h.getLevel()),
                "前置：样板应能写进空磁盘");
        var before = PatternDiskApi.contents(disk);
        h.assertTrue(before.debt() == 0 && before.effectiveCapacity() == before.capacity(),
                "前置：这张盘不该欠账");

        PatternDiskApi.removeAt(disk, 0);
        var after = PatternDiskApi.contents(disk);
        h.assertTrue(after.patterns().isEmpty(), "样板应被删掉，实际还剩 " + after.patterns().size() + " 张");
        h.assertTrue(after.debt() == 1, "删除即取走，应记 1 张债，实际欠 " + after.debt());
        h.assertTrue(after.effectiveCapacity() == before.effectiveCapacity() - 1,
                "上限应随债少一格：" + before.effectiveCapacity() + " → " + after.effectiveCapacity());

        // 下标越界不该动盘，也不该凭空记债。
        PatternDiskApi.removeAt(disk, 99);
        var unchanged = PatternDiskApi.contents(disk);
        h.assertTrue(unchanged.debt() == 1 && unchanged.patterns().isEmpty(), "越界删除应原样返回");
        h.succeed();
    }

    /** 补扣把债从网络一张张还掉，还完这张盘的上限就恢复；网络拿不出时盘一个字节都不动。 */
    @GameTest(template = "empty")
    public static void settlementRepaysDebtFromNetwork(GameTestHelper h) {
        var provider = provider(h);
        provider.getDiskInventory().setItemDirect(0, indebtedDisk(h));

        h.assertTrue(DiskHostSupport.settleDebt(provider.getDiskInventory(), count -> false) == 0,
                "网络拿不出空白样板时不该结清");
        h.assertTrue(PatternDiskApi.debt(provider.getDiskInventory().getStackInSlot(0)) == 1,
                "拿不出时债应原样留着");

        h.assertTrue(DiskHostSupport.settleDebt(provider.getDiskInventory(), count -> true) == 1,
                "网络拿得出时应结清 1 张");
        var contents = PatternDiskApi.contents(provider.getDiskInventory().getStackInSlot(0));
        h.assertTrue(contents.debt() == 0, "债应清零，实际欠 " + contents.debt());
        h.assertTrue(contents.effectiveCapacity() == contents.capacity(),
                "债清完后上限应恢复到标称容量：" + contents.effectiveCapacity() + " / " + contents.capacity());
        h.succeed();
    }

    // ---- 夹具 ------------------------------------------------------------------

    private static PatternDiskProviderBlockEntity provider(GameTestHelper h) {
        h.setBlock(POS, AEPatternRegistries.BLOCK_PROVIDER.get());
        return h.getBlockEntity(POS);
    }

    /**
     * 一张欠着 1 张空白样板、盘上剩「金矿石 → 金锭」的 1k 盘。
     *
     * <p>用 {@link VirtualPatternAccess#take} 的记债档造出来，而不是手搓组件：债只该由取走产生，
     * 夹具走同一条路，将来取走规则改了这里会跟着变，不会留下一个看着像真的、其实不可能的存档状态。</p>
     */
    private static ItemStack indebtedDisk(GameTestHelper h) {
        var disk = new ItemStack(AEPatternRegistries.ITEM_DISK_1K.get());
        var item = (PatternDiskItem) disk.getItem();
        h.assertTrue(item.tryInsert(disk, pattern(Items.IRON_ORE, Items.IRON_INGOT), h.getLevel()),
                "前置：第一张样板应能写进空磁盘");
        h.assertTrue(item.tryInsert(disk, pattern(Items.GOLD_ORE, Items.GOLD_INGOT), h.getLevel()),
                "前置：第二张样板（不同主产物）应能写进同一张盘");

        var take = VirtualPatternAccess.take(disk, 0, null, true);
        h.assertTrue(take.taken() && take.debtAfter() == 1,
                "前置：应从盘上取走一张并记 1 张债，实际 taken=" + take.taken() + " debt=" + take.debtAfter());
        return disk;
    }

    /** 一张最小的处理样板。走 AE2 自己的编码入口，不手搓组件。 */
    private static ItemStack pattern(Item input, Item output) {
        return PatternDetailsHelper.encodeProcessingPattern(
                List.of(GenericStack.fromItemStack(new ItemStack(input))),
                List.of(GenericStack.fromItemStack(new ItemStack(output))));
    }
}
