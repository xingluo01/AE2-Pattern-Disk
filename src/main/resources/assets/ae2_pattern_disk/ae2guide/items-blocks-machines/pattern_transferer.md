---
navigation:
  parent: index.md
  title: ME Pattern Transferer
  icon: pattern_transferer
  position: 1031
item_ids:
- ae2_pattern_disk:pattern_transferer
categories:
- machines
---

# ME Pattern Transferer

<BlockImage id="pattern_transferer" scale="8" />

The ME Pattern Transferer moves patterns between encoded patterns and pattern disks. The 6 left slots are the input side, the 6 right slots are the disk side, and the single bottom slot collects blank patterns freed by disk writes and sends them back to the ME network.

## Two Directions

Switch directions with the button in the middle of the GUI (blank pattern on its left, pattern disk base on its right):

- **Export Patterns**: the left side takes pattern disks only, and the right side is output-only. Each exported pattern costs one blank pattern from the ME network; when the network has no blank patterns, nothing is exported and no debt is recorded.
- **Import Patterns**: the left side takes encoded patterns or pattern disks, and the right side takes pattern disks only. Which of the three modes below is used decides how the work is done.

## Three Modes

The mode switch button appears in the left toolbar while the Import direction is active; click it and pick one of the three modes from the drop-down list:

- **Copy**: the left side holds at most one pattern disk; any other disks can only go on the right. Patterns are copied from the left disk into the right disks, and the source disk keeps its contents.
- **Transfer**: the left side takes encoded patterns or pattern disks and the right side takes pattern disks only. Each written encoded pattern returns one blank pattern to the ME network; when the left side holds a pattern disk, its recipes are moved into the right disks, reducing the source disk without returning blank patterns.
- **Import**: works like Transfer, and also pulls patterns from the network into the right disk; the right side holds at most one pattern disk.
  - When a right disk is locked to a crafting, stonecutting, smithing or chiseling pattern, it pulls encoded patterns of that type from ME storage, and pulls recipes from pattern disks on the network locked to the same type.
  - When a right disk is locked to a processing, advanced processing or overload pattern, it only pulls recipes from pattern disks on the network locked to the same type.
  - Pulling recipes from a pattern disk moves them out of the source disk instead of copying them; pulling encoded patterns from ME storage still returns one blank pattern per pattern.

## Switching Modes

When you switch direction or mode, items that no longer fit are moved to a valid slot for the new mode, then returned to your inventory if the machine has no room, and finally dropped beside the machine if they still do not fit.

## Output Configuration

Click the output configuration button (gear icon) in the left toolbar to open or close the 3×3 face-button grid; click it again to close the grid, and clicking an individual face button leaves the grid open. Output configuration and the Import-direction mode drop-down are mutually exclusive: opening one closes the other. The grid follows a number-pad layout: 2 is top, 4 is left, 5 is front, 6 is right, 7 is back and 8 is bottom. Each button shows the adjacent block on that side, and its background indicates disabled, hovered or enabled. Enabled faces auto-eject items from the right-side output slots into the adjacent container while the Export direction is active; after a successful push it tries every tick, and after a failed push the retry interval doubles up to 20 ticks. Output configuration never blocks item IO: hoppers, pipes, storage buses and other automation can still interact from any face, and cable connections are unaffected.