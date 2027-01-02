# 未发布改动

本文件累积下一个版本的玩家可见改动；发版时整段并入 `CHANGELOG.md`，步骤见 [docs/CHANGELOG_STYLE.md](docs/CHANGELOG_STYLE.md) 第一节。

## [未发布]

### 新增

- 新增 **EAE 装配矩阵样板核心**：9 个仅管理终端可用磁盘槽，替代普通核心参与成型，需 ExtendedAE
- 新增 **天枢物质扭曲矩阵样板磁盘仓**：9 个仅管理终端可用的磁盘槽，优先替换普通仓，旧样板入网
- 新增 **ECO - FD 智能样板磁盘总线**：接入 NEO ECO 可替换合成子系统，参与多方块成型
- 新增 **ECO - FD 智能样板磁盘总线界面**：一行 9 个样板磁盘槽，仅接受样板磁盘
- 新增**大型集成工作站智能样板磁盘总线**：9 个磁盘槽可替换原样板总线参与成型
- 新增**大型集成工作站智能样板磁盘总线界面**：单行 9 个磁盘槽，仅接受样板磁盘
- 新增**样板磁盘供应器升级**：右键可把对应供应器变为样板磁盘版，旧样板回网
- 指南兼容页（自装配、过载、封包、谐振）声明 `required_mods`，由 JarJar 内嵌的 Guide Mod Integration 附属模组在对应兼容模组缺席时整页隐藏；索引页对应条目标记 `OptionalSection`，未装兼容模组时不再出现缺物品/缺页面报错

### 支持

- 支持用**样板磁盘供应器升级**替换 ECO 合成子系统、集成工作站与天枢矩阵的样板部件

### 改进

- 改进**样板磁盘的 tooltip**：以物品图标预览盘上前 5 个配方的主产物
- 改进**样板 → 磁盘模式**：左侧可放入样板磁盘，把其中配方转入右侧样板磁盘
- 改进**闪电科技三台供应器的配置按钮**：改为左侧常驻第二列，去掉「额外配置」开关
- 重构**处理模式编码界面**：衍生窗口顶部四档页签，高级方向改为行内一览 + 底部细编辑
- 面板终端支持升级槽：复用带滚动栏升级面板，高级/过载/雕凿/谐振模式按升级卡开放
- 修正谐振样板转换器无法装入面板终端升级槽，并消除滚动升级面板与默认升级面板的槽位叠加
- 处理模式衍生浮窗仅在装有对应升级时显示，三组件间距收紧为 1px，滚轮在顶/底仍锁定滚动
- 搜索与标记筛选未激活时不再按标记匹配自动选择上传磁盘（显式选盘不受影响）
- 谐振样板磁盘可右键方块面，为盘内全部谐振配方按其选中输入分配或取消目标面；提示改为按盘内格子对应显示，不再列出材料名
- 面板终端的滚动升级槽及滚动条左移 3px
- 移除「附加排序」开关：改由配置 `additional_sort.enabled` 控制，对所有 AE 界面生效
- 元件管理终端的「快捷标记」改为 8x8 小按钮（states.png 64,8），按面板底边定位
- 改进**自绘子按钮**：统一接入 AE 按钮点击音效
- 改进**谐振样板磁盘**：Shift+滚轮切换盘内选中槽位，右键只处理当前选中槽位的目标面，按槽位高亮；提示直接沿用谐振绑定工具的供应器槽位提示系统
- 改进**雕凿样板**：候选列出雕凿配方包含的全部形状与态的目标
- 改进**雕凿样板磁盘的标记**：改用雕凿页的真实配方类别名称
- 改进**样板迁移与整理**：优先把配方放入匹配类型的样板磁盘

### 调整与依赖

- 调整**各类样板磁盘供应器的配方**：改为对应基础供应器加样板磁盘供应器升级
- 调整**标记式样板磁盘供应器**名称为「标记样板磁盘供应器」

### English

- Added the **ExtendedAE Assembler Matrix Pattern Disk Core**: 9 management-terminal-only disk slots; requires ExtendedAE
- Added the **Tianshu Matter Warping Matrix Pattern Disk Storage**: 9 terminal-only disk slots; old patterns go to the ME network
- Added the **ECO - FD Smart Pattern Disk Bus**: integrates into NEO ECO's replaceable crafting subsystem
- Added the **ECO - FD Smart Pattern Disk Bus GUI**: one row of 9 pattern disk slots accepting only pattern disks
- Added the **Large Integrated Workstation Smart Pattern Disk Bus**: 9 disk slots, replaces the original interface
- Added the **Large Integrated Workstation Smart Pattern Disk Bus GUI**: one row of 9 disk slots, pattern disks only
- Added the **Pattern Disk Provider Upgrade**: right-click a matching provider to convert it; old patterns return to the network
- Compatibility guide pages (self-assembling, overloaded, packaged, resonating) now declare `required_mods`, letting the JarJar-bundled Guide Mod Integration companion hide the whole page while the matching mod is absent; their index entries are wrapped in `OptionalSection` so the index no longer shows missing-item or missing-page errors
- Supported upgrading ECO crafting subsystems, workstations and Tianshu matrix pattern parts with the **Pattern Disk Provider Upgrade**
- Improved **pattern disk tooltips** to preview the primary outputs of the first 5 stored patterns as item icons
- Improved **Pattern → Disk mode** to accept pattern disks on the left and transfer their recipes to right-side pattern disks
- Improved **lightning provider configuration buttons** to sit permanently in a second column on the left without a toggle
- Reworked **processing encoding**: derived window tabs and inline direction summary with bottom editor
- Panel terminals get upgrade slots via a scrolling WTLib panel; advanced/overload/chiseling/resonating need their upgrade
- Fix resonating converter insertion and doubled AE2/WTLib upgrade panels
- Show processing variant panel only with its upgrade; 1px gaps and locked wheel scroll
- Disable mark-matched auto-upload until a search filter is active
- Resonating disks can right-click a face to mark every stored resonating pattern; prompts now report disk slot correspondence without material names
- Move panel terminals' scrolling upgrade panel and scrollbar 3px left
- Remove the additional-sort button; config `additional_sort.enabled` now applies it to all AE screens
- Cell management terminal quick mark is now an 8x8 bottom-anchored button (texture 64,8)
- Improved **custom sub-buttons** with AE's standard button click sound
- Improved **resonating pattern disks**: Shift+scroll cycles the selected disk slot; right-click marks only the selected slot and highlights follow it; prompts reuse the Resonating Linker provider-slot messages
- Improved **chiseling patterns** to list every target shape and state in the chiseling recipe
- Improved **chiseling pattern disk marks** to use the real chiseling recipe category name
- Improved **pattern transfer and tidy-up** to prefer pattern disks matching the recipe type
- Adjusted **pattern disk provider recipes** to use the matching base provider plus a Pattern Disk Provider Upgrade
- Adjusted the **Marked-style Pattern Disk Provider** name to "Marked Pattern Disk Provider"
