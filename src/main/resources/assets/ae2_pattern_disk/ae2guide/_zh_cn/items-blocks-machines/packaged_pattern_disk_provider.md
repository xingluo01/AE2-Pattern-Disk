---
navigation:
  parent: index.md
  title: 封包样板磁盘供应器
  icon: packaged_pattern_disk_provider
  position: 1060
item_ids:
- ae2_pattern_disk:packaged_pattern_disk_provider
- ae2_pattern_disk:wireless_packaged_pattern_disk_provider
categories:
- devices
required_mods:
- ae2ltpp
---

# 封包样板磁盘供应器

<Row gap="20">
  <BlockImage id="packaged_pattern_disk_provider" scale="8" />
  <BlockImage id="wireless_packaged_pattern_disk_provider" scale="8" />
</Row>

一台用样板磁盘当样板来源的<ItemLink id="ae2ltpp:packaged_pattern_provider" />。有有线、无线两种形态，都带九个磁盘槽，保留封包供应器把合成派发到其他模组加工系统的能力。

由对应的封包样板供应器（有线或无线）升级得到（合成方式见 JEI / EMI）。

## 适配卡

封包供应器靠适配卡选择目标机器族。这台设备保留了那个槽位，位置在物品返回栏右侧。没插适配卡就什么都不派发，与原版一致。

## 样板

样板是普通的 AE2 处理样板，由封包逻辑交给目标机器执行。锁成 `ae2:processing_pattern` 的磁盘可用；过载样板不适用。

磁盘内容会镜像进供应器的样板栏，磁盘一变就重建。拆机掉落磁盘。

## 工具栏

配置按钮常驻在左侧工具栏第二列（浮在第一列左边，顶部与第一列对齐，不需要展开开关）：

- **频率绑定**：与原版同一个绑定界面。
- **自动返回**：关闭或自动。
- **模式**：普通或无线，形态允许切换时才生效。

无线版只差图标与标题：无线派发、连接上限与频率绑定都来自原版无线供应器的逻辑。