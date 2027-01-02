---
navigation:
  parent: index.md
  title: 天枢物质扭曲矩阵样板磁盘仓
  icon: matter_warping_matrix_pattern_disk_storage
  position: 1055
item_ids:
- ae2_pattern_disk:matter_warping_matrix_pattern_disk_storage
categories:
- devices
required_mods:
- ae2lt
---

# 天枢物质扭曲矩阵样板磁盘仓

<BlockImage id="matter_warping_matrix_pattern_disk_storage" scale="8" />

天枢物质扭曲矩阵的样板仓部件，按 T3 样板仓参与多方块成型。

每个样板磁盘仓提供 9 个样板磁盘槽，只接受样板磁盘，不提供普通样板槽。磁盘槽只通过 [ME样板磁盘管理终端](pattern_disk_management_terminal.md) 读写。分子装配台能执行的样板会提供给矩阵合成；拆掉方块时，槽里的样板磁盘原样掉落。

## 样板迁移与升级

- 矩阵整理或迁移样板时，优先把样板写进已锁定同类型的样板磁盘，其次写进未定型磁盘。
- 背包里带着样板磁盘仓时，矩阵控制器的「升级样板仓」按钮会用它替换矩阵内的 T3 普通样板仓，创造模式不消耗；其余 T1/T2 普通仓仍按原版升级规则用升级材料升级。没有样板磁盘仓时按原版升级规则升级。
- 也可以手持 [样板磁盘供应器升级](extended_pattern_disk_provider_upgrade.md) 右键成型的矩阵控制器：每次替换一座 T3 普通样板仓；Shift+右键按手持数量与可替换数量尽量多替换。

被替换掉的普通样板仓里的样板，优先送回矩阵端口所连的 ME 网络，放不下才掉落。
