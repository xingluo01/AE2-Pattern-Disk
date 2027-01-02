---
navigation:
  parent: index.md
  title: Pattern Disk Provider Upgrade
  icon: extended_pattern_disk_provider_upgrade
  position: 1020
item_ids:
- ae2_pattern_disk:extended_pattern_disk_provider_upgrade
categories:
- devices
---

# Pattern Disk Provider Upgrade

<ItemImage id="extended_pattern_disk_provider_upgrade" scale="4" />

A consumable that turns supported providers and compatible multiblock parts into their pattern disk versions in place. Right-click a target with it to upgrade without opening its screen; each upgrade consumes one item, and creative mode consumes none.

## Upgrading providers

Using the upgrade item on any of these block-form providers replaces it in place with its pattern disk version:

- AE2 Pattern Provider → [ME Pattern Disk Provider](pattern_disk_provider.md)
- [ME Pattern Disk Provider](pattern_disk_provider.md) → [Marked Pattern Disk Provider](marked_pattern_disk_provider.md)
- AE2 Lightning Tech Overloaded Pattern Provider → [Overloaded Pattern Disk Provider](overloaded_pattern_disk_provider.md)
- AE2 Lightning Tech Packaged Pattern Provider (wired or wireless) → [Packaged Pattern Disk Provider](packaged_pattern_disk_provider.md)
- AE2 Crystal Science Resonating Pattern Provider → [Resonating Pattern Disk Provider](resonating_pattern_disk_provider.md)
- AE2 Crystal Science Meteorite Pattern Provider → [Meteorite Pattern Disk Provider](meteorite_pattern_provider.md)

Patterns, disks, upgrade cards and returned-items contents from the old provider go to its ME network first, and drop only when the network cannot hold them. Panel forms cannot be upgraded this way.

## Upgrading multiblock controllers

Right-clicking a formed compatible multiblock controller replaces matching parts inside it in place:

- **ECO - F4 / F6 / F9 Expandable Crafting Subsystem Controller**: replaces one regular pattern bus with the [ECO - FD Smart Pattern Disk Bus](eco_fd_pattern_disk_bus.md). **Shift + right-click** upgrades as many as possible, up to the number held and the number of candidates.
- **ECO - Integrated Workstation**: replaces the regular pattern bus in the interface position with the [Large Integrated Workstation Smart Pattern Disk Bus](large_integrated_working_station_pattern_disk_bus.md).
- **Tianshu Matter Warping Matrix Controller**: replaces one T3 regular pattern storage with the [Tianshu Matter Warping Matrix Pattern Disk Storage](matter_warping_matrix_pattern_disk_storage.md). **Shift + right-click** upgrades as many T3 storages as possible, up to the number held.

Patterns in replaced parts go to the ME network connected to the multiblock first, and drop only if it cannot hold them. The item is not consumed when the structure is not formed or no replaceable part is found.
