---
navigation:
  parent: index.md
  title: ECO - FD 智能样板磁盘总线
  icon: eco_fd_pattern_disk_bus
  position: 1090
item_ids:
- ae2_pattern_disk:eco_fd_pattern_disk_bus
categories:
- devices
required_mods:
- neoecoae
---

# ECO - FD 智能样板磁盘总线

<BlockImage id="eco_fd_pattern_disk_bus" scale="8" />

NEO ECO 可拓展合成子系统的样板总线部件，按普通样板总线参与多方块成型。每个总线提供 9 个样板磁盘槽，只接受样板磁盘，不提供普通样板槽。

## 界面与使用

右键打开单行界面：一排 9 个样板磁盘槽，下方是物品栏与快捷栏，只保留这一行磁盘槽。磁盘里的样板按 ECO 原有方式参与合成，磁盘可在 [ME样板磁盘管理终端](pattern_disk_management_terminal.md) 中统一管理。

可拓展合成子系统整理或迁移样板时，会优先写进已锁定同类型的样板磁盘，其次写进未定型磁盘。拆掉总线时，槽里的样板磁盘原样掉落。
