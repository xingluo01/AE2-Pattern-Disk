---
navigation:
  parent: index.md
  title: ECO - FD Smart Pattern Disk Bus
  icon: eco_fd_pattern_disk_bus
  position: 1090
item_ids:
- ae2_pattern_disk:eco_fd_pattern_disk_bus
categories:
- devices
required_mods:
- neoecoae
---

# ECO - FD Smart Pattern Disk Bus

<BlockImage id="eco_fd_pattern_disk_bus" scale="8" />

A replaceable pattern bus for NEO ECO's expandable crafting subsystem, taking part in multiblock formation as a regular pattern bus. Each bus provides nine pattern disk slots that accept pattern disks only and offers no regular pattern slots.

## Screen and use

Right-click to open the single-row screen: nine pattern disk slots with the player inventory and hotbar below, and no other slot rows. Patterns on the disks take part in crafting through ECO's usual dispatch, and the disks can be managed together in the [ME Pattern Disk Management Terminal](pattern_disk_management_terminal.md).

When the expandable crafting subsystem tidies or migrates patterns, it writes to a disk already locked to the matching type first, then to an untyped disk. Breaking the bus drops the pattern disks in its slots unchanged.
