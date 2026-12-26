package io.github.lounode.ae2pattern.common.logic;

import java.util.HashMap;
import java.util.IdentityHashMap;
import java.util.Map;

import org.jetbrains.annotations.Nullable;

import appeng.api.crafting.IPatternDetails;

/**
 * 样板身份的规范化集合：把每次 {@code updatePatterns()} 重新解码出来的样板对象归一到同一个代表实例。
 *
 * <p>智能阻挡要把「这张目标上次收的是哪张样板」记在目标上，比较必须是稳定的对象身份。镜像栏的样板是磁盘内容
 * 的派生态：磁盘插拔、网格重扫都会让 {@code PatternDetailsHelper.decodePattern} 产出新的
 * {@link IPatternDetails} 实例，即使内容没变。所以这里在重建时按 {@code equals} 让旧样板认领新样板，把新对象
 * 映射回原来的代表实例；同一批里的重复样板（同配方多张）也收成一个代表。</p>
 *
 * <p>依赖样板自身的 {@code equals}/{@code hashCode}（AE2 自带的几种样板按定义物品比较，已覆盖）。不实现
 * {@code equals} 的第三方样板退回对象身份——重建后身份会变，表现只是该目标回退到原版阻挡、等原料清空，不会
 * 放行混料。</p>
 */
final class CanonicalPatterns {

    /** 当前这批解码对象 → 代表实例。按身份查，热路径用。 */
    private Map<IPatternDetails, IPatternDetails> byInstance = new IdentityHashMap<>();

    /** 代表实例 → 代表实例。按 equals 查，供等价但换了实例的入参兜底。 */
    private Map<IPatternDetails, IPatternDetails> byEquality = new HashMap<>();

    /** 用最新一批可用样板重建映射；能被旧代表 equal 认领的新样板继续沿用旧代表。 */
    void rebuild(Iterable<IPatternDetails> patterns) {
        var previous = byEquality;
        var instances = new IdentityHashMap<IPatternDetails, IPatternDetails>();
        var equality = new HashMap<IPatternDetails, IPatternDetails>();
        for (var details : patterns) {
            if (details == null) {
                continue;
            }
            var canonical = equality.get(details);
            if (canonical == null) {
                canonical = previous.get(details);
            }
            if (canonical == null) {
                canonical = details;
            }
            equality.put(canonical, canonical);
            instances.put(details, canonical);
        }
        byInstance = instances;
        byEquality = equality;
    }

    /** @return 入参对应的代表实例；认不出时原样返回，保证调用方拿到的身份不会再变 */
    IPatternDetails resolve(@Nullable IPatternDetails details) {
        if (details == null) {
            return null;
        }
        var canonical = byInstance.get(details);
        if (canonical != null) {
            return canonical;
        }
        canonical = byEquality.get(details);
        return canonical != null ? canonical : details;
    }

    void clear() {
        byInstance.clear();
        byEquality.clear();
    }
}