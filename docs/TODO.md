# AE2-Pattern-Disk 需求待办表

> 状态图例：⬜ 未完成 | ⏸ 暂缓；优先级：P1 最高 | P2 | P3。
> 本表只放**还没做完、能验收的事**。已完成条目不留档（看 `CHANGELOG.md` 与 git 历史），已放弃与有意不做的取舍去找对应提交与代码注释。
> 写法见 `TODO_STYLE.md`；工程约束见 `ARCHITECTURE.md`；上游请求见 `UPSTREAM_API_REQUESTS.md`；发版流程见 `RELEASE.md`。

## 一、待办

### 空白样板账的两端：取出不扣 / 上传不退 — P2

- ⬜ **新现象（2026-11-28 追问）**：网络里放入的空白样板「直接消失」，怀疑「样板自动拉取」坏了。
- **取证结论（已查清的部分）**：
  - 19.2.19→19.2.20 **只改了 19 个类**（逐类 sha1 比对，无新增/删除类），其中 `appeng/menu/me/items/PatternEncodingTermMenu` 新增了 `public void refillBlank()`：反汇编为「**槽为空时**从网络抽 **1** 张，抽不到就写回空栈」——这是 AE2 自己编码终端的自动补料，只在 AE2 的终端里生效（本模组继承 `MEStorageMenu`，不走它），且 1 张/次、槽满即停，吃不掉一叠。
  - 本模组自己的自动拉取是 `PatternDock.refill()`：**每 tick 把终端空白槽补满到 `BlankPatternSlot.CAPACITY = 4`**。所以「放进网络就消失」最常见的解释是：空白样板被**最近打开的编码 / 管理终端吸进了它自己那一格**（那格不进网络列表），不是被销毁。判据：打开终端看空白槽是否正好 4 张，取出即回网络。
  - 仍然待查的情形：**没有任何终端打开**时放入的空白样板也消失 —— 那要查存储/输出总线、接口把它们搬走，或某个元件分区把它们吸走（ECO 大宗矩阵 + 快捷标记这一路）。
- ⬜ **反馈 A（有视频）**：网络里空白样板清零后，在样板磁盘管理终端「取出」一张磁盘样板，终端空白样板槽里原有 4 张，取完仍是 4 张。**若真的没扣**，这就是刷样板的完整链条：取出（不扣）→ 得到一张编码样板 → 点「清除」/上传再退一张空白 → 每次净 +1。
- ⬜ **反馈 B**：编码好的样板上传时被对方吃掉，但没有退还空白样板（玩家净亏一张）。
- **代码现状**：取出这条路的扣账点是 `PatternDiskTransfer.extract`（`menu.consumeBlankPattern()` 在交付之前），扣的是终端空白样板槽、槽空才向网络要；上传这条路按 `ECOPatternInsertionResult` 三分支——`ALREADY_PRESENT` 退、`consumedSource()==false` 清槽不退、`consumedSource()==true` 退 `blankReplacement`（没给替代物则原样留在槽里）。所以「未减少」只可能是三种之一：①真的没扣；②扣了、下一 tick 被 `refillBlankPatternSlot()` 从网络补满（网络里其实还有空白样板）；③玩家看的不是被扣的那一格。
- **已加取证日志**（2026-11-28，两条都是玩家动作级、不刷屏）：`[encoding] 取出样板 #N：空白样板槽 A -> B（网络余 C），落点 X` 与 `[upload] ECO 应答 result=… consumedSource=… replacement=…`、`[upload] 退还空白样板：编码槽现在…`。复现一次就能把 ①②③ 分开，也能看出 B 是 `consumedSource=false` 误报还是压根没给替代物。
- **下一步**：拿到这两行日志后再决定改哪一侧——① 修扣账；② 说明是观感不是账错；③ 无。若 B 落在 `consumedSource=false`，那是 ECO 的应答语义与「它其实把样板吃掉了」不一致，要按 `UPSTREAM_API_REQUESTS.md` 的方式提上游。

### 极大数（> 2.1G）合成的下单失败 — P2

- ⬜ **现象**：ECO 计算集群与各大 CPU 上，对极大数量的合成请求无法下单；同一批测试里截断调级、矩阵格式探针、存储优先级调节三处正常。
- **现有证据**（ECO 21.3.0 实机日志）：唯一相关日志是 AE2 的 `Exception during crafting calculation. java.lang.InterruptedException`，栈顶为 `CraftingCalculation.handlePausing`（`Object.wait0` → 计算线程在暂停里被 interrupt），栈里只有 `insaneae` / `thunderbolt` / `data_energistics` / `omnisequence` 的 mixin 帧，**没有本模组任何帧**；该次尝试里本模组的派发日志（批量装配室、样板磁盘供应器）一条都没出现，说明作业根本没创建。同一时刻有 `Can't keep up! Running 2570ms or 51 ticks behind` 与 Data Energistics 的 SAFE 模式刷屏。
- **补充现象**（玩家确认）：计算是**跑完了**的，是点「下单」这一步请求没被创建，不是误触离开界面。
- **最可能的代码路径**（反汇编 AE2 19.2.19 `appeng/me/service/CraftingService#submitJob` 得到，属事实而非推测）：该方法第一件事就是
  `if (plan.simulation()) return CraftingSubmitResult.INCOMPLETE_PLAN;`——**模拟计划一律拒收，且不打任何日志**。后面的失败码（`NO_CPU_FOUND` / `NO_SUITABLE_CPU_FOUND`（`findSuitableCraftingCPU`）/ `CPU_BUSY` / `CPU_OFFLINE` / `CPU_TOO_SMALL` / `MISSING_INGREDIENT`）都跟「选中哪台 CPU」有关，不会出现「ECO 与各大 CPU 全都不行」。所以「所有 CPU 都失败 + 无声无息」这条症状只指向 `INCOMPLETE_PLAN`：完整数量的那次精确尝试失败（`runCraftAttempt(false, amount)` 返回 null），AE2 退化成模拟计划（`CraftBranchFailure` → 缺料或数值溢出），而模拟计划不能下单。
- **下一步**：①看下单前的确认界面/计划预览里是不是标了「缺少材料」——那是模拟计划的直接标志；②记下请求数量与网络里该物品的可用量（2.1G / 9.2E 这两档往往是上游 clamp 出来的值，模拟按它算就会「缺料」）；③若确认命中 `INCOMPLETE_PLAN`，真正的修点在「可用量报数」或「模拟计划被拒时该给玩家一句话」，而不是本模组的派发路径（派发日志一条都没出，说明作业从未创建）。19.2.20 没有改这条路径，升级不解决本项。

## 二、暂缓

### 完整紧凑编码（改 `PatternDiskContents` 数据格式）— P3

- ⏸ 破坏存档兼容，留待专轮加迁移。

## 归档索引

- 已完成条目与实现细节：`CHANGELOG.md`、git 历史、`ARCHITECTURE.md` 的模块说明。
- 上游请求与状态（ECO / 青春版 / EAE+ / AE2 / InsaneAE）：`UPSTREAM_API_REQUESTS.md`。
- 发版流程与踩坑：`RELEASE.md`。
- 本表写法：`TODO_STYLE.md`。
