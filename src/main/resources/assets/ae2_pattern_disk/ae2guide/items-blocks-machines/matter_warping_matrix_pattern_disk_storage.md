---
navigation:
  parent: index.md
  title: Tianshu Matter Warping Matrix Pattern Disk Storage
  icon: matter_warping_matrix_pattern_disk_storage
  position: 1055
item_ids:
- ae2_pattern_disk:matter_warping_matrix_pattern_disk_storage
categories:
- devices
required_mods:
- ae2lt
---

# Tianshu Matter Warping Matrix Pattern Disk Storage

<BlockImage id="matter_warping_matrix_pattern_disk_storage" scale="8" />

A pattern storage part for the Tianshu Matter Warping Matrix, accepted as a T3 pattern storage during multiblock formation.

Each disk storage offers nine pattern disk slots that accept pattern disks only and offers no regular pattern slots. The disk slots are read and written only through the [ME Pattern Disk Management Terminal](pattern_disk_management_terminal.md). Patterns a molecular assembler can run are offered to matrix crafting; breaking the block drops the pattern disks in its slots unchanged.

## Pattern migration and upgrading

- When the matrix tidies or migrates patterns, it writes to a disk already locked to the matching type first, then to an untyped disk.
- When you carry the disk storage item, the controller's "upgrade pattern storage" button uses it to replace regular T3 pattern storages (creative mode needs none); remaining T1/T2 regular storages are still upgraded with upgrade materials under the normal upgrade rules. Without the item, the button works as usual.
- You can also right-click a formed matrix controller with the [Pattern Disk Provider Upgrade](extended_pattern_disk_provider_upgrade.md): each use replaces one T3 regular pattern storage, and Shift + right-click replaces as many as possible up to the amount held.

Patterns in a replaced regular pattern storage go to the ME network connected to the matrix port first, and drop only if the network cannot hold them.
