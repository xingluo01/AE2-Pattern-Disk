---
navigation:
  parent: index.md
  title: Overloaded Pattern Disk Provider
  icon: overloaded_pattern_disk_provider
  position: 1050
item_ids:
- ae2_pattern_disk:overloaded_pattern_disk_provider
categories:
- devices
required_mods:
- ae2lt
---

# Overloaded Pattern Disk Provider

<BlockImage id="overloaded_pattern_disk_provider" scale="8" />

An <ItemLink id="ae2lt:overloaded_pattern_provider" /> that takes its patterns from pattern disks instead of pattern slots. Nine disk slots, up to 9216 patterns, and the overloaded dispatch path of AE2 Lightning Tech unchanged.

Upgraded from the matching Overloaded Pattern Provider (see JEI / EMI for the recipe).

## How patterns reach the network

Each disk keeps its own type lock. Only disks locked to `ae2lt:overload_pattern` contribute patterns; the overloaded dispatch path only runs overloaded patterns. The disk's contents are mirrored into the provider's own pattern slots and rebuilt whenever a disk changes - the disks remain the only place the patterns are stored.

Taking a disk out removes its patterns from the network at once. Breaking the block returns the disks.

## Toolbar

The left toolbar carries the AE2 Lightning Tech set instead of this mod's three provider toggles.
The first column holds the blocking mode and common buttons; the configuration buttons sit permanently
in a second column floating to the left of the first one, top-aligned with it and without a toggle:

- **Blocking mode** - off, normal, or same-pattern.
- **Frequency binding** - the same binding screen as the original provider.
- **Auto return** - off, auto, or eject.
- **Mode** - normal or wireless dispatch.
- **Adaptive batch** - the same toggle as the original.
- **Input filter** - accept only materials the provider expects.
- **Cog** - advanced settings: input filter and machine parallelism.

## Differences from the original

- Pattern capacity follows the disks, not a fixed 36 slots, so the paging controls are gone. The interface shows nine disk slots instead.
- The advanced settings page covers input filtering and machine parallelism; the wireless strategy and speed toggles stay on the main screen's mode and frequency controls.
- Everything else - dispatch, wireless connections, returned-items inventory, memory card settings - comes from the original provider's logic.