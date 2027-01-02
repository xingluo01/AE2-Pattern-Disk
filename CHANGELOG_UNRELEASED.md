# 未发布改动

本文件累积下一个版本的玩家可见改动；发版时整段并入 `CHANGELOG.md`，步骤见 [docs/CHANGELOG_STYLE.md](docs/CHANGELOG_STYLE.md) 第一节。

## [未发布]

### 新增

- 新增 **EAE 装配矩阵样板核心**：9 个仅管理终端可用的磁盘槽，可替代普通核心参与成型
- 新增 **天枢物质扭曲矩阵样板磁盘仓**：9 个磁盘槽，优先替换普通仓，旧样板回 ME 网络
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
- 重构**处理模式编码界面**：衍生窗口顶部提供四档页签，高级方向改为行内一览与底部细分编辑
- 面板终端支持升级槽，高级、过载、雕凿与谐振模式按对应升级卡开放
- 处理模式衍生浮窗仅在安装对应升级时显示，间距收紧，滚轮在顶/底仍锁定滚动
- 未启用搜索或标记筛选时不再按标记自动匹配上传磁盘，手动选盘不受影响
- 谐振样板磁盘可右键方块面，按选中输入分配或取消目标面，提示按盘内格子显示且不列材料名
- 面板终端的升级槽与滚动条向左移动
- 移除**附加排序**开关，改由配置文件控制并对所有 AE 界面生效
- 元件管理终端的**快捷标记**改为小按钮，并按面板底边定位
- 改进**自绘子按钮**：统一使用 AE 按钮点击音效
- 改进**谐振样板磁盘**：Shift+滚轮切换槽位，右键只标记该槽，提示与谐振绑定工具一致
- 改进**雕凿样板**：候选列出雕凿配方包含的全部形状与状态目标
- 改进**雕凿样板磁盘的标记**：使用雕凿页的真实配方类别名称
- 改进**样板迁移与整理**：优先把配方放入匹配类型的样板磁盘

### 修复

- 修复**指南兼容页**未安装对应兼容模组时仍显示的问题，索引不再出现缺物品或缺页面的报错
- 修复**谐振样板转换器**无法装入面板终端升级槽，以及升级槽显示重叠的问题

### 调整与依赖

- 调整**各类样板磁盘供应器的配方**：改为对应基础供应器加样板磁盘供应器升级
- 调整**标记式样板磁盘供应器**名称为「标记样板磁盘供应器」

### English

- Added the **ExtendedAE Assembler Matrix Pattern Disk Core**: 9 terminal disk slots; replaces a regular core when forming
- Added the **Tianshu Matter Warping Matrix Pattern Disk Storage**: 9 disk slots; preferred for upgrades; old patterns go to network
- Added the **ECO - FD Smart Pattern Disk Bus**: replaces a regular pattern bus in the crafting subsystem
- Added the **ECO - FD Smart Pattern Disk Bus GUI**: one row of 9 disk slots, pattern disks only
- Added the **Large Integrated Workstation Smart Pattern Disk Bus**: replaces a regular pattern bus in the workstation
- Added the **Large Integrated Workstation Smart Pattern Disk Bus GUI**: one row of 9 disk slots, pattern disks only
- Added the **Pattern Disk Provider Upgrade**: right-click a matching provider to convert it; old patterns return to the ME network
- Supported upgrading ECO crafting subsystems, workstations and Tianshu matrix pattern parts with the **Pattern Disk Provider Upgrade**
- Improved **pattern disk item hover text** to preview the primary outputs of the first 5 stored patterns as item icons
- Improved **Pattern → Disk mode** to accept pattern disks on the left and move their recipes to right-side pattern disks
- Improved **lightning provider configuration buttons** to sit permanently in a second column on the left without an extra toggle
- Reworked **processing encoding**: four tabs in the derived window, with the advanced direction shown inline and edited below
- Panel terminals now support upgrade slots; advanced, overload, chiseling and resonating modes unlock with their matching upgrade
- Show the processing variant window only when its upgrade is installed; tighter spacing and locked scrolling at the top and bottom
- Marked auto-upload stays off until search or mark filtering is active; manual disk selection is unaffected
- Resonating disks can right-click a face to assign or clear a pattern's target using the selected input, with slot-only prompts
- Panel terminal upgrade slots and scrollbar moved left
- Removed the **additional sort** button; the setting now lives in the config file and applies to all AE screens
- The **quick mark** button in the cell management terminal is now small and anchored to the bottom edge
- Improved **custom sub-buttons** to use AE's standard button click sound
- Improved **resonating pattern disks**: Shift+scroll changes slot, right-click marks only that slot; prompts match Resonating Linker
- Improved **chiseling patterns** to list every shape and state target in the chiseling recipe
- Improved **chiseling pattern disk marks** to use the real chiseling recipe category name
- Improved **pattern transfer and tidy-up** to prefer pattern disks matching the recipe type
- Fixed **compatibility guide pages** still showing without their required mod; the index no longer shows missing items or pages
- Fixed the **resonating pattern converter** not fitting panel terminal upgrade slots and overlapping upgrade slot display
- Adjusted **pattern disk provider recipes** to use the matching base provider plus a Pattern Disk Provider Upgrade
- Adjusted the **Marked-style Pattern Disk Provider** name to "Marked Pattern Disk Provider"
