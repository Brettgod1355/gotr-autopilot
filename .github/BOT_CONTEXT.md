# Notes for the helper bot

Helper-Bot (https://github.com/Brettgod1355/Helper-Bot) adds this file to its instructions for the PR audit here.

## What the plugin is

GOTR Autopilot shows the next step in the Guardians of the Rift minigame: a panel, an outline on the target, a path to
it, item highlights and an optional notification. `state/StateTracker` reads the game into an immutable `Snapshot`,
`plan/Planner` turns a `Snapshot` and the settings into one `Instruction` with no client calls, and `overlay/` draws it.
There are three strategies: Mass (the default), General / team and Solo.

## What it does not do, on purpose

- Despite the name it never clicks, types or moves the mouse, and it sends nothing anywhere.
- Menu entries are only taken away to prevent a mis-click (`MenuGuard`): Power-up while no guardian stones are carried,
  and, all off by default, left-click Craft-rune when combination runes are meant, the portal guardians that are closed and
  the cell table the player is not sent to. None is added or reordered to save a click.
- What is of no use at the moment and in the way is not drawn: the Great Guardian while a cell is to be placed beside it, the
  essence piles while no charged cell is carried (`PileHider`; `MenuGuard` removes their options too), closed portal guardians
  (`AltarHider`, off by default). The dead trees in the fire altar are taken out of the scene (`TreeHider`).

## Where bugs have been

- Going into an altar swaps the scene. Neighbouring altars can load with it (air beside mind, death beside cosmic), so
  an object is chosen by its distance to the player, not by which one loaded last.
- The next portal and the rift's close are estimates. A plan that changes its mind with them sends the player back and
  forth, so a step under way is kept unless something real has changed.
- Energy from cells placed after the rift has closed does not count.
