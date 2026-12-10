package io.github.lounode.ae2pattern.common.logic;

import appeng.api.inventories.InternalInventory;

/**
 * 一个能从磁盘重建样板列表的供应器逻辑。
 *
 * <p>磁盘栏组件（{@link DiskHostSupport}）只需要这两件事，不关心逻辑的父类是谁：本模组自己的
 * {@link PatternDiskProviderLogic} 实现它，继承闪电科技供应器逻辑的那几台设备也实现它。两个方法都是
 * 既有公开方法，接口只用来收窄依赖面。</p>
 */
public interface PatternsFromDisks {

    /**
     * @param force 磁盘没动也强制重建（内存卡导入会改写镜像而磁盘原地不动）
     * @return 是否真的重建了
     */
    boolean refreshPatternsFromDisks(boolean force);

    /** 清空镜像样板栏而不触发逐槽通知；掉落与导入前调用。 */
    void clearMirror();

    /**
     * 构造期自证：{@code getPatternInv()} 必须已经交出一份与原件<em>不是同一个对象</em>的视图。
     *
     * <p>删掉那处覆写不会编译失败——它会静默退回继承来的镜像原件，样板访问终端于是直接读写这份派生副本：
     * 写进来的样板进网络却不进磁盘，磁盘一变就被抹掉。所以每个建好只读视图的构造器末尾问一次，不成立
     * 就当场炸，而不是让它到运行期表现成另一种行为。</p>
     *
     * <p><b>只能在自己类的构造器末尾调用。</b>放进基类构造会问到子类字段尚未初始化时的 {@code getPatternInv()}
     * ——那时视图必然还是空的，校验变成误报。</p>
     *
     * @param exposed {@code getPatternInv()} 当前交出的视图
     * @param raw     镜像原件，即构造时从 {@code super.getPatternInv()} 抓到的那个
     */
    static void verifyMirrorIsReadOnly(InternalInventory exposed, InternalInventory raw) {
        if (exposed == raw) {
            throw new IllegalStateException("getPatternInv() is still handing out the raw mirror: the read-only "
                    + "override is gone or its view was never built, so a terminal write would vanish at the "
                    + "next rebuild instead of landing on a disk");
        }
    }
}