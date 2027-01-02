# 更新日志

本文件记录各版本的玩家可见改动。发布时 CI 会取出对应版本的段落，作为 GitHub Release 说明、Modrinth 与 CurseForge 的更新日志。

写法见 [docs/CHANGELOG_STYLE.md](docs/CHANGELOG_STYLE.md)：小节固定、一行一条、句首复用小节名当动词。体例底座是 [Keep a Changelog](https://keepachangelog.com/zh-CN/1.1.0/)，版本号遵循语义化版本。

本文件只留**已发布**的版本；待发的改动累积在 [CHANGELOG_UNRELEASED.md](CHANGELOG_UNRELEASED.md)，发版时整段并入。

## [0.10.0] - 2027-01-02

### 新增

- 新增 **EAE 装配矩阵样板核心**：9 个仅管理终端可用的磁盘槽，可替代普通核心参与成型
- 新增 **天枢物质扭曲矩阵样板磁盘仓**：9 个磁盘槽，仅替换 T3 普通样板仓，旧样板回 ME 网络
- 新增 **ECO - FD 智能样板磁盘总线**：可替换原有样板总线并参与合成子系统成型
- 新增 **ECO - FD 智能样板磁盘总线界面**：单行 9 个磁盘槽，仅接受样板磁盘
- 新增 **大型集成工作站智能样板磁盘总线**：可替换原有样板总线并参与成型
- 新增 **大型集成工作站智能样板磁盘总线界面**：单行 9 个磁盘槽，仅接受样板磁盘
- 新增 **样板磁盘供应器升级**：右键可将对应供应器变为样板磁盘版，旧样板回到 ME 网络

### 支持

- 支持用**样板磁盘供应器升级**替换 ECO 合成子系统、集成工作站与天枢矩阵的样板部件

### 改进

- 改进**样板磁盘的物品提示**：以物品图标预览盘上前 5 个配方的主产物
- 改进**样板 → 磁盘模式**：左侧可放入样板磁盘，将其中配方转入右侧样板磁盘
- 改进**闪电科技三台供应器的配置按钮**：改为左侧常驻第二列，移除「额外配置」开关
- 改进**处理模式编码界面**：衍生窗口顶部提供四档页签，高级方向改为行内一览与底部细分编辑
- 改进**面板终端升级槽**：4 槽可滚动且升级槽与滚动条左移，同时显示 2 槽
- 改进**面板终端模式入口**：高级、过载、雕凿与谐振模式按对应升级卡开放
- 改进**样板转存器升级槽**：4 槽可滚动，同时显示 3 槽
- 改进**网络工具槽位置**：上移对齐玩家物品栏
- 改进**处理模式衍生浮窗**：仅在安装对应升级时显示，间距收紧，滚轮在顶/底仍锁定滚动
- 改进**标记自动匹配上传**：仅在启用搜索或标记筛选时生效，手动选盘不受影响
- 改进**谐振样板磁盘标记**：右键方块面按选中输入分配或取消目标面
- 改进**元件管理终端的快捷标记**：改为小按钮并按面板底边定位
- 改进**自绘子按钮**：统一使用 AE 按钮点击音效
- 改进**谐振样板磁盘**：Shift+滚轮切换槽位，右键只标记该槽，提示与谐振绑定工具一致
- 改进**雕凿样板**：候选列出雕凿配方包含的全部形状与状态目标
- 改进**雕凿样板磁盘的标记**：使用雕凿页的真实配方类别名称
- 改进**样板迁移与整理**：优先把配方放入匹配类型的样板磁盘
- 改进**ECO 与 EAE+ 上传按钮位置**：两个按钮整体上移，避开编码模式子按钮

### 修复

- 修复**指南兼容页**未安装对应兼容模组时仍显示的问题，索引不再出现缺物品或缺页面的报错
- 修复**谐振样板转换器**无法装入面板终端升级槽，以及升级槽显示重叠的问题

### 调整与依赖

- 调整**各类样板磁盘供应器的配方**：改为对应基础供应器加样板磁盘供应器升级
- 调整**标记式样板磁盘供应器**名称为「标记样板磁盘供应器」
- 调整**附加排序**：移除界面按钮，改由配置文件控制并对所有 AE 界面生效

### English

- Added the **ExtendedAE Assembler Matrix Pattern Disk Core**: 9 terminal disk slots; replaces a regular core when forming
- Added the **Tianshu Matter Warping Matrix Pattern Disk Storage**: 9 disk slots; T3 storages only; old patterns go to network
- Added the **ECO - FD Smart Pattern Disk Bus**: replaces a regular pattern bus in the crafting subsystem
- Added the **ECO - FD Smart Pattern Disk Bus GUI**: one row of 9 disk slots, pattern disks only
- Added the **Large Integrated Workstation Smart Pattern Disk Bus**: replaces a regular pattern bus in the workstation
- Added the **Large Integrated Workstation Smart Pattern Disk Bus GUI**: one row of 9 disk slots, pattern disks only
- Added the **Pattern Disk Provider Upgrade**: right-click a matching provider to convert it; old patterns return to the ME network
- Supported upgrading ECO crafting subsystems, workstations and Tianshu matrix pattern parts with the **Pattern Disk Provider Upgrade**
- Improved **pattern disk item hover text** to preview the primary outputs of the first 5 stored patterns as item icons
- Improved **Pattern → Disk mode** to accept pattern disks on the left and move their recipes to right-side pattern disks
- Improved **lightning provider configuration buttons** to sit permanently in a second column on the left without an extra toggle
- Improved **processing encoding**: four tabs in the derived window, with the advanced direction shown inline and edited below
- Improved **panel terminal upgrade slots**: 4 scrollable slots, 2 shown at once, shifted left with the scrollbar
- Improved **panel terminal mode access**: advanced, overload, chiseling and resonating modes unlock with their upgrade cards
- Improved **pattern transferer upgrade slots**: 4 scrollable slots, 3 shown at once
- Improved **network tool slot positions**: moved up to align with the player inventory
- Improved **processing variant window**: shown only with its upgrade installed; tighter spacing and locked scrolling at top and bottom
- Improved **mark-based auto-upload**: active only with search or mark filtering; manual disk selection is unaffected
- Improved **resonating pattern disk marking**: right-click a block face to assign or clear a pattern target using the selected input
- Improved the **quick mark button** in the cell management terminal: now small and anchored to the bottom edge
- Improved **custom sub-buttons** to use AE's standard button click sound
- Improved **resonating pattern disks**: Shift+scroll changes slot, right-click marks only that slot; prompts match Resonating Linker
- Improved **chiseling patterns** to list every shape and state target in the chiseling recipe
- Improved **chiseling pattern disk marks** to use the real chiseling recipe category name
- Improved **pattern transfer and tidy-up** to prefer pattern disks matching the recipe type
- Improved **ECO and EAE+ upload button positions**: both moved up, clear of the encoding mode sub-buttons
- Fixed **compatibility guide pages** still showing without their required mod; the index no longer shows missing items or pages
- Fixed the **resonating pattern converter** not fitting panel terminal upgrade slots and overlapping upgrade slot display
- Adjusted **pattern disk provider recipes** to use the matching base provider plus a Pattern Disk Provider Upgrade
- Adjusted the **Marked-style Pattern Disk Provider** name to "Marked Pattern Disk Provider"
- Adjusted **additional sort**: the button is removed; the setting lives in the config file and applies to all AE screens

## [0.9.24] - 2026-12-29

### 支持

- 支持**闪电科技 3.0.0** 的真空卡与配置面板，过载样板磁盘供应器可安装真空卡
- 支持**封包样板磁盘供应器**（含无线版）安装 Applied Flux 的感应卡
- 支持**过载样板磁盘供应器**安装 AE2 Utility 的红石发信卡
- 支持**普通/标记式样板磁盘供应器**安装 ExtendedAE Plus 的频道卡与虚拟合成卡
- 支持**自装配样板磁盘供应器**安装 AE2 Crystal Science 的晶体催生卡

### 改进

- 改进**供应器左侧工具栏**：顺序对齐样板磁盘供应器，闪电科技按钮收进「额外配置」展开面板
- 改进**供应器升级槽数量**：按可用升级卡匹配，普通/标记式 3 格、过载 3 格、封包（含无线）1 格
- 改进**供应器升级卡登记顺序**：所有供应器使用同一套顺序
- 改进**总览面板子按钮提示**：第二行起恢复 AE2 的灰色说明样式
- 改进**谐振样板磁盘供应器的左侧工具栏**：按钮顺序对齐 ME 样板磁盘供应器
- 改进**过载样板磁盘供应器的真空卡**：改用公共升级槽，仅安装真空卡时显示按钮

### 修复

- 修复安装**闪电科技 3.0.0-pre-alpha.1** 时本模组被依赖版本区间拒载的问题

### English

- Supported the **Vacuum Card** and panel on the overloaded pattern disk provider in Lightning Tech 3.0.0
- Supported the **Applied Flux Induction Card** on both packaged pattern disk providers
- Supported the **AE2 Utility Redstone Signal Card** on the overloaded pattern disk provider
- Supported **ExtendedAE Plus channel and virtual crafting cards** on the standard and marked pattern disk providers
- Supported the **AE2 Crystal Science crystal growth card** on the self-assembling pattern disk provider
- Improved the **provider left toolbar**: matches the pattern disk provider and folds Lightning Tech buttons into Extra Configuration
- Improved **provider upgrade slot counts**: standard/marked have 3, overloaded 3, packaged variants 1
- Improved **provider upgrade card registration order**: all providers use one shared order
- Improved **overview panel sub-button tooltips**: secondary lines use AE2's gray description style again
- Improved the **resonating pattern disk provider's left toolbar**: matches the ME pattern disk provider button order
- Improved the **vacuum card on the overloaded pattern disk provider**: shares the common slot and only shows its button when installed

## [0.9.23] - 2026-12-26

### 新增

- 新增**NEO ECO 大型集成工作站配方标记前缀**，按升级卡模块区分，优先级可在配置文件中调整
- 新增**配方催化剂标记前缀**，支持 AE2 压印模板、神秘学仪式五芒星阵与科能工程模具

### English

- Added **NEO ECO large integrated workstation recipe mark prefixes**, chosen by upgrade module with configurable priority
- Added **catalyst mark prefixes** for AE2 inscriber presses, Occultism rituals and Kenergy Engineering moulds

## [0.9.22] - 2026-12-26

### 改进

- 改进**智能阻挡**：同一目标可持续接收同一张样板，原料清空后才换下一张样板

### 修复

- 修复**智能阻挡**把目标机器里的升级卡、产物等非原料物品当成外来物而停止发配的问题

### English

- Improved **Smart Blocking**: a target keeps accepting the same pattern until its inputs are cleared
- Fixed **Smart Blocking** treating machine upgrades and outputs as foreign and stopping dispatch

## [0.9.21] - 2026-12-21

### 改进

- 改进**批处理装配室的 CPU 送料**：无其它模组接管时整批交接原料，有接管时自动回退
- 改进**批处理装配室的配方核对**：支持可替换输入，按样板声明与实际配方筛选替代品
- 改进**批处理装配室的加速卡**：每条样板独立下单线程与计时，线程数随加速卡翻倍至最多 16 条
- 改进**批处理装配室的存储元件**：逐槽可设优先级与玩家／自动化来源筛选，主界面有齿轮入口
- 改进**终端搜索栏**：磁盘栏专搜标记且无需 `#` 前缀，补全占位与提示文案
- 改进**终端搜索栏**：过滤模式按钮提示改为显示当前档位，额外搜索栏均支持右键清空

### English

- Improved **batch assembler CPU feeding**: batches materials when no mod owns the crafting CPU, falling back automatically
- Improved **batch assembler recipe verification**: supports substitutable inputs and filters valid alternatives
- Improved **batch assembler acceleration cards**: each pattern gets its own order thread and timer, up to 16 with four cards
- Improved **batch assembler storage cells**: per-slot priority and player/automation source filters, with gear buttons
- Improved **terminal search bars**: the disk bar searches marks only without a `#` prefix, with new placeholders and tooltips
- Improved **terminal search bars**: the filter mode tooltip names the current mode, and extra bars clear on right click

## [0.9.20] - 2026-12-19

### 修复

- 修复**智能阻挡**读不到普通机器外部库存、并绕过可接收完整样板计划机器的阻挡检查的问题

### English

- Fixed **Smart Blocking** missing regular machine inventories and skipping blocking on plan-capable machines

## [0.9.19] - 2026-12-19

### 新增

- 新增**输出配置**：分别开关转存器六个面是否自动弹出产物，速率与供应器快速抽取相同

### 改进

- 改进**ME样板转存器**：新增倒出方向，每倒出一张样板扣除一张网络空白样板
- 改进**ME样板转存器**：导入方向分为复制、转存、导入三种模式并限制槽位
- 改进**ME样板转存器**：导入模式可从网络存储和同类型样板磁盘抽取样板或配方
- 改进**ME样板转存器**：切换模式时不合规物品自动挪到合规槽位，放不下退回背包或掉落

### 调整与依赖

- 调整**ME样板转存器**的模式按钮图标
- 调整**标记式样板磁盘供应器**：改用历史橙色全套纹理，含面板形态

### English

- Added **Output Configuration**: toggle auto-eject for each of the transferer's six faces, paced like the provider's fast extraction
- Improved the **ME Pattern Transferer**: added an Export direction that spends one network blank pattern per pattern
- Improved the **ME Pattern Transferer**: the Import direction has Copy, Transfer and Import modes with slot rules
- Improved the **ME Pattern Transferer**: Import mode pulls patterns from network storage and same-type disks
- Improved the **ME Pattern Transferer**: switching modes moves invalid items to valid slots, inventory or drops
- Adjusted **ME Pattern Transferer** mode button icons
- Adjusted the **Marked Pattern Disk Provider** to the historical orange texture set, including the panel form

## [0.9.18] - 2026-12-13

### 修复

- 修复**样板磁盘**无法放进 NEO ECO 的样板总线与大型工作站接口的问题

### English

- Fixed **pattern disks** not being insertable into NEO ECO's pattern bus and large workstation interface

## [0.9.17] - 2026-12-11

### 修复

- 修复**闪电科技与批处理装配室**里的欠债磁盘还不清、上限不恢复的问题

### English

- Fixed **pattern disk debts never being settled in Lightning Tech and Batch Assembler machines**, which kept capacity reduced

## [0.9.16] - 2026-12-11

### 新增

- 新增**空白样板欠账**：网络拿不出空白样板时也能取走，欠的一张记在盘上
- 新增**俄语翻译**，社区贡献
- 新增**繁体中文（台湾与香港）**

### 改进

- 改进**欠债磁盘的容量**：按扣债后的格数报，一张债少一格，欠满为 0 格

### 修复

- 修复在**EMI 配方界面**拖动物品时的崩溃

### 调整与依赖

- 调整**样板访问终端**：样板磁盘上的样板不再显示，只留一格空行供上传
- 调整**取样板的闸口**：网络与终端槽都拿不出空白样板时当场拒绝
- 调整**欠债磁盘**：所在机器不取不放、不能挖拆，也不弹任何提示
- 调整**附属模组接口**：`terminalView` 系列删除，改由 `blankPatternSink` 记账，`API_VERSION` 14

## [0.9.15] - 2026-12-06

### 支持

- 支持**双星合成引擎**的整批派发，批处理装配室可一次接收整批合成

## [0.9.14] - 2026-11-28

### 修复

- 修复**统一压缩管理**只把标记搬到靠前矩阵、未清掉靠后矩阵重复标记的问题
- 修复**快捷标记**写出的分区在元件标记槽里看不到的问题
- 修复**快捷标记**不清理 2.1G／9.2E 这类无效标记的问题
- 修复**空白样板**在清空编辑槽时被重复退还的问题
- 修复**样板写盘**未被磁盘收下时仍清空编辑槽的问题

### 调整与依赖

- NEO ECO AE Extension 最低版本为 **21.3.0**

## [0.9.13] - 2026-11-10

### 改进

- 改进**元件管理终端的 ECO 矩阵顺序**：与存储主机界面里的槽位顺序一致

## [0.9.12] - 2026-11-08

### 支持

- 支持**InsaneAE 量子 CPU**：批处理装配室一次接下整批合成，装 1.1.3 以下版本时维持逐份派发。
- 支持**Thunderbolt 批量派发**：批处理装配室一次接下整批合成，装 2.0.3 以下版本时维持逐份派发。

## [0.9.11] - 2026-11-05

### 新增

- 新增**元件管理终端的「快捷标记」按钮**：把网络里数量超 20000 的物品写进已装好的数字奇点存储
- 新增**ME样板磁盘管理终端的「折叠虚拟样板」按钮**：开启后每张盘只显示第一行样板

### 改进

- 改进**元件管理终端标记区**的 JEI / EMI 拖放：编码槽里没有可编辑元件时不给拖放目标
- 改进**标记式样板磁盘供应器**的面板与线缆物品模型：改用与方块一致的橙色纹理
- 改进**元件管理终端**的 Shift 快捷交互：未选中驱动器时存储元件在背包与编码槽之间互转
- 改进**元件管理终端按钮**：元件编码槽里放了元件时隐藏「统一压缩管理」
- 改进**元件管理终端按钮**：「压缩统一管理」改名为「统一压缩管理」
- 改进**统一压缩管理**：只整理网络里已装好的大宗压缩矩阵

## [0.9.9] - 2026-11-03

### 支持

- 支持**元件管理终端**读写走 AE2 标准驱动器格式的第三方存储设备（格序对不上的不列）

### 修复

- 修复 ECO 存储矩阵可被放进普通 ME 驱动器的元件格，放进去谁也读不出它的内容

## [0.9.8] - 2026-10-31

### 改进

- 改进**标记式样板磁盘供应器**：更新贴图

### 修复

- 修复**进入世界时样板磁盘供应器导致游戏崩溃**的问题

## [0.9.7] - 2026-10-31

### 新增

- 新增**谐振ME样板磁盘供应器**（方块与面板）：以九张样板磁盘为来源，谐振样板按自身目标投递
- 新增**过载样板磁盘供应器**：以九张样板磁盘为样板来源
- 新增**封包与无线封包样板磁盘供应器**：保留适配卡槽

### 支持

- 支持**闪电科技的过载与封包供应器**：对应模组缺席时这三台设备不出现
- 支持**AE2 Crystal Science** 的谐振样板供应器（1.2.1 起）：绑定目标随拆装与内存卡保留
- 支持**Applied Flux** 感应卡：过载样板磁盘供应器多出一格感应卡槽

### 改进

- 改进**批处理装配室**在大订单下的送料卡顿
- 改进**谐振ME样板磁盘供应器**：产物抽取改用样板磁盘三档按钮，只抽样板输出
- 改进**过载与封包样板磁盘供应器**：更新贴图
- 改进**自装配样板磁盘供应器**：更新贴图

### 调整与依赖

- 调整**闪电科技、Thunderbolt Core、闪电科技封包**：改为编译期可选依赖
- 调整**谐振设备**：AE2 Crystal Science 最低版本为 1.2.1，更旧版本只少这台设备

## [0.9.6] - 2026-10-29

### 新增

- 新增**标记式样板磁盘供应器**（方块与面板）：镜像网络上带选中标记的磁盘里的样板

### 支持

- 支持 **ECO 数字奇点物品存储矩阵**在元件管理终端里的大宗按钮（需 Bigger AE2）
- 支持**标记式供应器**的标记搜索走拼音与首字母（需 JustEnoughCharacters）

### 改进

- 改进**内存卡**：带走阻挡模式、分配倍增、产物抽取与标记式供应器的选中标记
- 改进**元件管理终端**的大宗按钮：空盘也能用压缩统一管理，前两枚只在有可压缩链时出现
- 改进**压缩统一管理**：标记按优先级重新归属（矩阵自身优先），其余站点的同链标记被去重

### 修复

- 修复**产物抽取**档位读档后回到「不抽取」

### 调整与依赖

- 调整**标记式样板磁盘供应器**：两种形态可互相转换，配方列在来源物品的无效合成下
- 调整**指南**：各页不再内嵌合成配方，改由 JEI/EMI 呈现
- NEO ECO AE Extension 最低版本为 **21.2.12**，更早的 ECO 上整包停在加载阶段并报出区间

## [0.9.5] - 2026-10-27

### 新增

- 新增**ECO 大宗元件**的压缩截断、标记切换与跨矩阵统一管理三枚按钮（旧版 ECO 不显示）

### 支持

- 支持 **NEO ECO 21.2.11 的 FastPath 大批量入口**，旧版 ECO 仍走兼容路径。

### 改进

- 改进**高效分子装配室的合成速度**：与扩展分子装配室一致，并按加速卡档位实扣能量。
- 改进**批处理装配室的小批作业调度**：大批订单持续送料时，小批作业不必等它停送才开工。
- 改进**元件管理终端**的 ECO 存储主机空格槽底，改用存储矩阵座。
- 改进**终端与样板磁盘的手势提示文案**：一行动作一句话，删掉不再用的那几条。
- 改进**发配倍增与批处理状态的提示文案**：措辞统一，等待那一档改说静默窗口。
- 改进**元件管理终端的元件编码槽**：只接受存储元件与存储矩阵。

### 修复

- 修复**元件升级槽**取出被元件锁住的升级卡时复制一张的问题。
- 修复**配置屏**的标题与各分区按钮没有译文的问题。

### 调整与依赖

- 调整**编码终端的无标记样板磁盘开关**默认为开启。
- 调整**空白样板槽的堆叠上限**为 4 张。
- 调整**编码终端的打标手势**为普通右键，移除手持工作方块右键覆写与中键按标记重命名。

## [0.9.4] - 2026-10-24

### 新增

- 新增**空白样板槽的实物存货**：一格一叠 64 张，由网络补满，可放可取。
- 新增**磁盘标记的物品提示**：标记过的样板磁盘在背包里直接看到它归哪台机器。
- 新增**样板磁盘供应器的智能阻挡**：目标含本样板输入以外的物品时不推入。
- 新增**样板磁盘供应器的发配倍增**：同批原料合并交付，输入栏限制单批份数。
- 新增**样板磁盘供应器的产物抽取**：三档轮换，抽回目标里的样板产物，目标别的面也能读到。

### 改进

- 改进**快捷移动**：已编码样板先进编码槽，空白样板先进空白样板槽，之后才进网络。
- 改进**无标记样板磁盘开关的提示**：标题随状态写常态或强制，状态行只说显隐差别。

### 修复

- 修复**批处理装配室的流体替代消耗**：按容器的实际容量扣料，不再按一份扣。

## [0.9.3] - 2026-10-19

### 改进

- 改进**编码终端的顺序按钮**：按住 Shift 点按改为轮换处理样板的输入顺序（样板推给机器的先后），不按 Shift 时照旧轮换主产物。
- 改进**终端与物品的按键提示**：更短，措辞与结尾句号统一。

## [0.9.2] - 2026-10-19

### 修复

- 修复**处理模式输入/输出过滤槽标不进物品**的问题：左键标记、空手左键清空。
- 修复**从 ExtendedAE Plus 上传样板到自装配样板磁盘供应器**后样板不进磁盘、拆机即消失的问题。

## [0.9.1] - 2026-10-17

### 改进

- 改进**同物品合并的作用面**：输出中的相同物品也随该开关折成一格。
- 改进**管理终端内容搜索栏**：也能右键清空。
- 改进**元件管理终端的打开与取放**：操作响应更快。
- 改进**ECO 系列存储优先级**：可在元件管理终端里直接调整（需 ECO 21.2.6，更早只读）。
- 改进**聊天栏提示**：操作回执与常见误操作不再刷屏，只留需要事后对照的原因。
- 改进**聊天栏提示**：离网、目标消失、驱动器拒收等 AE2 原生不出声的情形也不再提示。

### 修复

- 修复**关闭同物品合并后从 JEI / EMI 导入配方仍被合并**的问题，导入与编码现在按同一个开关走。
- 修复**同物品合并按钮**的悬停提示与开关状态对不上：提示与按钮文字都说明当前状态。
- 修复**开关点开后立即编码偶尔仍按旧值生效**的问题（替换、流体替代与同物品合并）。
- 修复**过载档面板在相同物品占多格时摊错行**的问题。
- 修复**无线终端与管理终端**打开后网络物品不显示的问题。
- 修复**元件管理终端离线时仍能操作网络里的存储元件**的问题（断开时表格被遮罩盖住）。
- 修复**两个管理终端面板底部的外框线被裁掉**的问题。
- 修复**内置指南**：管理终端的指南按钮改指本模组页，配方段不再漏显示。

### 调整与依赖

- 调整**聊天栏消息开关**：可逐条关闭的提示从 52 条减到 12 条。

## [0.9.0] - 2026-10-10

### 新增

- 新增**元件管理终端**：列出驱动器与存储元件，就地取放、调整存储优先级（写不进的除外）。
- 新增**元件管理终端的无线版**，功能与面板版一致。
- 新增**元件管理终端标记区**支持从 JEI 拖入物品。
- 新增**自装配样板磁盘供应器的面板形态**，与方块形态无序互换（需装 AE2 Crystal Science）。
- 新增**批处理装配室的样板优先级**与屏幕上的优先级按钮。
- 新增**聊天栏消息开关**：本模组发到聊天栏的 52 条提示可在配置文件里逐条关闭。

### 支持

- 支持**万象构序的批量派发**（需 2.0.7 或更新）；更旧版本退回逐份派发。
- 支持 **NEO ECO 与 ECO 青春版的驱动器**参与元件管理终端。

### 改进

- 改进**终端提示的位置**：取放元件与存盘的回执改到聊天栏（扳手换向仍在动作栏）。

### 修复

- 修复**模组列表里本模组的配置界面打不开**的问题。
- 修复**无线终端在 FE 设备上充不上电**的问题。
- 修复**两个无线终端在指南里查不到对应页**的问题。

### 调整与依赖

- NEO ECO AE Extension 最低版本为 **21.2.1**

### 更正

- 更正**0.6.3 段里并行交接下限的口径**：并行接收注册表随 21.2.1 进入官方发布。

## [0.8.0] - 2026-10-03

### 变更

- 变更**自动写盘选盘规则**为“剩余空间最多优先”；搜索栏只筛候选，末尾写 `@order` / `@顺位` 可按列表顺序填盘。

### 新增

- 新增**高级编码模式**：装高级样板编码器后可为加工样板逐项指定接入面，编成高级处理样板；未装 AdvancedAE 时不显示。
- 新增**编码终端升级槽**（面板版与无线版），并登记到 AE2WTLib 无线终端。
- 新增**高级处理样板多面输入投递**：供应器按输入声明面接入，失败回退默认路径。
- 新增**Applied Flux 感应卡槽**：供应器两种形态均可使用；未装时照旧。
- 新增**两个无线终端配方**：无线样板磁盘编码 / 管理终端，纵列三格与 AE2 无线合成终端同构。
- 新增**Rechiseled: Applied Energistics 的“雕凿”磁盘类型**：写入时锁为第六种类型，未装时不变。
- 新增**AE2 Lightning Tech 的“过载编码”档**：逐行指定输入 / 输出与忽略组件匹配，编成过载样板；未装或未插卡不显示。
- 新增**（占位）磁盘类型表“万象”**：角标与提示就位，编码路径暂未接。
- 新增**样板输出栏放样板时自动切到对应模式档**；开屏首帧只记基线。
- 新增**JEI / EMI 配方页“+”先切匹配档再填编辑区**；高级与过载档只填普通输入输出。

### 修复

- 修复**自动写盘覆盖磁盘已有标记**：仅在该组只剩一张且无标记时写入。
- 修复**样板输出槽编好的样板可取回**，恢复与 AE2 原版编码终端一致。
- 修复**主产物标记画错模式**：合成侧不画，处理侧按 AE2 规则补上。
- 修复**Inventory Profiles Next 整理终端槽位**：登记为只整理玩家背包。

## [0.7.1] - 2026-09-29

### 新增

- 新增**编码终端多态合成（Polymorph）支持**：多结果时显示配方选择按钮；未装时不变。

### 改进

- 改进**样板镜像写入性能**：重建与清空合并处理，减少重复解析。

### 修复

- 修复**极大订单卡住世界线程**：改为分批摊销并加每 tick 预算。
- 修复**管理终端样板内容搜索不支持拼音**：三处搜索口径统一。
- 修复**导入内存卡后供应器丢失样板**：导入后强制重建。
- 修复**第 1025 个配方起被丢弃**：镜像容量按磁盘槽数与最大容量推导。

## [0.7.0] - 2026-09-29

### 变更

- 变更**两个终端各增无线版**：新增无线样板磁盘编码 / 管理终端，状态随物品保存；AE2WTLib 成为必需前置。
- 变更**无线终端可并入无线通用终端**：无序合成后可在通用终端切换，图标与热键补齐。
- 变更**管理终端新增内容搜索栏**：按样板内容过滤并隐藏未命中机器；未知磁盘不参与隐藏判断。
- 变更**“编写样板”新增快捷上传**：网络仅一张匹配基础类型磁盘时直接写入并标记工作方块。
- 变更**无线终端支持 JEI / EMI 加号**：与方块版、面板版一致。
- 变更**两个无线终端不再注册磁卡**：量子桥卡照旧。
- 变更**附加排序数值序新增可配置名字门槛**：由配置文件决定参与排序的名字，默认任何带数字的名字。
- 变更**附加排序开关提示精简为只报状态**。

## [0.6.3] - 2026-09-27

### 变更

- 变更**高效分子装配室产物回送按页面来源分流**：自执行页只回 ME 网络，供应器派发页先送相邻返回节点再回网络。
- 变更**两个终端写盘目标改为顺位**：编码终端按搜索筛出顺序尝试，管理终端从右键选中盘起顺位同容器磁盘。

### 修复

- 修复**高效分子装配室第二次合成后静止**：产物入输出槽前复制，避免改写样板缓存。
- 修复**产物经网络通道送出后未保存**：送出后立即保存。
- 修复**上传按钮部分组合不出现**：各功能独立判定。

### 说明

- 说明**与 NEO ECO 的并行交接需 21.2.0 或更新**；更旧版本按单次推送工作，不报错也不崩溃。

## [0.6.2] - 2026-09-23

### 变更

- 变更**装 NEO ECO 时并行交接不再有份数上限**：容量按本机缓冲真实空闲空间上报，大单不再明显卡顿。
- 变更**平滑返回默认关闭**：默认一次性交完；可用启动参数恢复分摊。

### 修复

- 修复**大批订单因交接容量估算错误被退回而变慢**：改为按整批共享空间估算。

### 新增

- 新增**ME样板磁盘管理终端合成配方**：AE2 样板访问终端 + 1k 样板磁盘，与编码终端同型。

## [0.6.1] - 2026-09-22

### 修复

- 修复**装 NEO ECO 时可能启动崩溃**；旧版本 ECO 缺方法改为运行时提示，不再影响启动。

### 说明

- 说明**装 ECO 时一次交接整套配方输入 × N 份**，未装时行为不变。

## [0.6.0] - 2026-09-22

### 变更

- 变更**批处理装配室整批只算一次**：按份数乘，产物先与样板声明核对，不符退回逐份。
- 变更**批量不再有份数上限**：不限制每 tick 份数，靠摊销降低成本。
- 变更**混合材料自动部分摊销**：能凑同一变体的整批摊销，凑不齐退回逐份。
- 变更**配合 NEO ECO 并行交接**：ECO 可一次交整套输入 × N 份；未装时行为不变。

### 修复

- 修复**批量路径电量与材料顺序**：先核验配方、扣材料、扣电、记账，失败不留不可撤回账。
- 修复**一格多物品且配方留容器的批量情况**：一律退回逐份，避免容器多还或少还。

## [0.5.1] - 2026-09-22

### 新增

- 新增**管理终端样板格按 R/U 查主产物配方**：非物品产物同样可查，坏样板安静无响应；JEI 需 AE2 JEI 集成。

### 修复

- 修复**高效分子装配室手动样板做一次就哑**：改为要么凑齐、要么一格不取，残留物退回网络。
- 修复**两个终端磁盘搜索栏抢开局焦点**：开局不选中，需点击搜索。
- 修复**磁盘搜索栏补右键清空与提示**。
- 修复**管理终端组头小方块移除**：避免隐藏整台设备后无恢复入口。
- 修复**管理终端玩家背包 / 快捷栏槽位上移 1px**。
- 修复**管理终端开屏报错**。
- 修复**上传样板到 NEO ECO 时不再误吞空白样板**：按结果区分赔偿、不赔、留槽。
- 修复**NEO ECO 上传按钮仅在集成可接时出现**。

### 改进

- 改进**磁盘搜索支持拼音 / 首字母**（装 JECH 时）；未装时降级为小写子串。

## [0.5.0] - 2026-09-21

### 新增

- 新增**JEI 拖物品进样板编辑区**（两终端），只填编辑区不自动写盘。
- 新增**管理终端样板磁盘存回容器**：左键剩余槽位格存入；Shift+左键背包磁盘存入选中盘所在容器，失败在聊天栏说明。
- 新增**背包 Shift+左键不再塞进编码格 / 处理槽**：编码终端按 AE2 常规进编辑槽或网络；管理终端只认样板磁盘。
- 新增**“附加排序”开关（按 mod 排序时出现）**：同系列容量相邻并按数值排序，可配置。
- 新增**管理终端补回排序模式**：排序按钮作用于盘内样板，排序只改显示与命中。
- 新增**管理终端列出所有支持样板磁盘的容器**：含未插盘供应器与空槽，宿主变化触发刷新。
- 新增**管理终端接滚动条**：支持拖拽 / 滚轮 / 点击翻页。
- 新增**管理终端磁盘格提示**：显示名字、容量、标记与五种手势。
- 新增**模式轮换按钮提示报当前类型**；附加排序提示报状态与规则。
- 新增**工具栏按钮次序固定**：管理终端与编码终端按既定顺序排列。
- 新增**样板磁盘供应器扳手调全向 / 定向**：方块形态与 AE2 供应器同手势，面板形态轮换并动作栏提示。
- 新增**ME样板磁盘管理终端**：按机器分组表格展示磁盘与盘内样板，支持内容拉取、搜索、显示模式、隐藏槽位、就地取放与写盘目标选中。
- 新增**管理终端显示模式按钮**：全部 / 可见 / 有空槽，服务端筛选。
- 新增**管理终端隐藏 / 显示槽位按钮**。
- 新增**两个终端开关记忆**：强制显示无标记磁盘与合并相同物品会保存。
- 新增**管理终端就地取放样板与磁盘**：左键取到鼠标、Shift+左键进背包、右键选中 / 填编辑槽；取样板扣网络空白样板。

### 修复

- 修复**管理终端按显示名合并同名容器**：组头显示机器图标与名字，不再写坐标。
- 修复**附加排序按钮提示首行写当前状态**。
- 修复**管理终端滚动条落点**。
- 修复**空样板磁盘供应器不出现在管理终端**。
- 修复**管理终端 Shift+点击不再把背包物品送进 ME 网络**。
- 修复**高效分子装配室翻页后物品不显示**。
- 修复**“编写样板”不再销毁编辑槽样板**：有唯一写盘目标则写入，否则保留。
- 修复**管理终端物品落点与槽位对齐**：修正 1px 偏移。
- 修复**管理终端表格落点与底色按贴图重新对齐**。
- 修复**管理终端开出编码终端界面**。
- 修复**管理终端不提供上传入口**。
- 修复**未装 ExtendedAE Plus 时可能启动崩溃**。

### 变更

- 变更**两个终端排序真正作用于物品网格与盘内样板**。
- 变更**JEI 兼容范围放宽**：适配 19.52.0 至 20.0.0 之前。
- 变更**联机需服务端与客户端同版本**。
- 变更**对外上传时空白样板退不回就不写**：上传失败样板留在发起方。

## [0.4.0] - 2026-09-20

### 新增

- 新增**工作方块右键磁盘按配方类别写标记**：反查 JEI / EMI 类别，原版方块有兜底；无对应类别不写并提示。
- 新增**编码终端精确设置过滤槽数量子屏**。
- 新增**JEI 配方页“编写样板”转移时标记记配方页类别**。
- 新增**编码终端接入 ExtendedAE Plus“上传到供应器”按钮**：无兼容构建时不显示。

### 变更

- 变更**可选依赖版本下限**：JEI ≥19.56.0、EMI ≥1.1.22、ExtendedAE Plus ≥1.6.2、Jade ≥15.10.6、AE2 ≥19.0.0。
- 变更**无标记磁盘开关口径为“一个搜索条件只筛它自己那一维”**。
- 变更**普通右键不再把磁盘冲成模式标记**：无可识别工作方块时聊天栏说明；刻意写模式标记用 Shift+右键 `#mode:...`；工作方块只认鼠标光标。

### 修复

- 修复**JEI 下熔炉 / 烟熏炉被认成燃料类别**。
- 修复**ExtendedAE Plus 与 JEI 同装时客户端崩溃**。

## [0.3.2] - 2026-09-19

### 改进

- 改进**内置指南**：补充磁盘标记、搜索、写盘、空白样板、切石候选与 NEO ECO 上传按钮说明，并提供英文版。

## [0.3.1] - 2026-09-19

### 修复

- 修复**未装 NEO ECO 时启动崩溃**。

## [0.3.0] - 2026-09-19

### 新增

- 新增**样板磁盘标记**：磁盘可记机器 / 配方类别，tooltip 单独显示，不改磁盘名。
- 新增**磁盘列表搜索栏**：按磁盘名搜索，`#` 开头按标记搜索，模式标记归一到类别名。
- 新增**显示无标记磁盘开关**：关闭只列有标记磁盘，打开列出且不受 `#` 搜索影响。
- 新增**磁盘鼠标操作**：左键写入、工作方块右键覆写标记、Shift+右键用搜索栏文本写标记、中键按机器名重命名。
- 新增**编写样板时自动落盘**：搜索筛完恰剩一张时直接写入。
- 新增**写盘结果回执**：成功 / 失败均在聊天栏说明原因。
- 新增**空白样板槽改为网络镜像**：从 ME 网络取，存盘后按网络 → 背包 → 编码槽回退。
- 新增**切石模式配方选项改为三行**，一次显示 12 个。

### 修复

- 修复**唯一匹配时不写盘且无提示**：改为按张数判断。
- 修复**标记粒度退化成只有编码模式**：调整设置顺序。
- 修复**切石出现两种标记**：模式标记按对应类别名显示。
- 修复**磁盘写入后列表刷新滞后**：写入即推送。
- 修复**中键改名读到旧标记**：等权威列表到货后执行。

### 改进

- 改进**样板磁盘槽 tooltip 措辞统一并精简**。
- 改进**搜索栏 tooltip 走 AE2 原生链路**。

## [0.2.3] - 2026-09-18

### 改进

- 改进**批处理装配室**：自适应供料窗口、缓存栏闲置退回与索要键优先返回。
- 改进**编码终端配方输入槽**：补可合成标记与角标提示。

## [0.2.2] - 2026-09-17

### 改进

- 改进**Jade 的批处理装配室配置翻译**。

## [0.2.1] - 2026-09-17

- 首个版本：样板磁盘按类型存放已编码样板，配套样板磁盘供应器与样板转移器。