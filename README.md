# GOTR Autopilot

GOTR Autopilot aims to make Guardians of the Rift as brain-off as possible, for people who just want to get their needle, lantern and Raiments of the Eye set without having to track timings or figure out where they need to be or what they need to be doing.

**Never done a solo game? You do not need to know how.** Pick the Solo strategy and it tells you every step as you go: what to build before the game, which altar to run to, when to use a cell, and when to power up The Great Guardian. No guide to read first, just follow along.

[![Join the Discord](https://img.shields.io/badge/Discord-Join%20the%20chat-5865F2?logo=discord&logoColor=white)](https://discord.gg/c85DK83jWx)

**Questions, ideas, a bug, or advice that looked wrong? [Come and tell me on Discord](https://discord.gg/c85DK83jWx).** It is the easiest way to reach me, and you do not need a GitHub account.

[![Click to watch: a Solo game from start to finish with GOTR Autopilot](.github/images/header.jpg)](https://youtu.be/SUw522Xx_Kc)

*A Solo game at 65 Runecraft from start to finish, with notes on screen about what the plugin does and why. Click to watch it on YouTube.*

## Features

- Automatically adjusts the 'route' based on the current minigame state, your stats, your position, and what you have equipped and in your inventory.
- Simple instruction panel with the current step, and timers the game does not show: game clock, next portal, projected rift close, saved reward points, the points of this game so far, Binding necklace charges. Make it larger or smaller, choose what it shows, or turn it off and play by the highlights alone.
- The rune of each open altar over its portal guardian, with the seconds it has left. Each can be turned off. If you also use Guardians of the Rift Helper or Optimizer, what they already draw there is not drawn twice.
- The current objective outlined, with a path drawn taking you there.
- Item highlights for what the current step uses (essence, cells, pouches, runes).
- A hint arrow and an optional notification when the step changes after a longer AFK stint, another before a game starts, as many seconds ahead as you like, and one for when you have to act at once.
- Tells you when it's safe to exit after a game, and when it's not, to avoid losing points. Optionally has you wait by the barrier and leave after each game.
- Hides The Great Guardian when a cell is to be placed on a tile to avoid mis-clicks.
- Leaves out portals and altars you cannot reach in time.
- Has you wait for the altars on the side of the temple where the best cells are.
- Late in a game you mine by the workbench, unless the large remains are clearly worth the walk.
- Tends the closest barrier, the closest or one to upgrade, or the one with the lowest health, and always prefers or avoids the altars you choose.
- Goes for reward points, keeping your two types even, or for XP per hour, in the Mass and General strategies.
- Optionally sends you to the deposit pool when runes take up space. Runes in locked slots are left alone, and you are shown how to lock the ones you want to keep.
- Highlights Magic Imbue for combination runes.
- Knows how you can repair a worn pouch: Astral Contact and the Dark Mage with the runes for it, Apprentice Cordelia with an abyssal pearl, and with neither it sends you to the bank for the runes or a pearl once your points are safe. In Solo it then has you go out once more to reset the countdown, if there is time. Or choose pearls or Astral Contact yourself in the settings.
- Has you repair a pouch that is nearly worn before the next game, if you have Astral Contact or a pearl for it, and points you to the bank for one while you are in the lobby. It is marked in your inventory in the lobby and during the repair.
- Guards against mis-clicks: Power-up without guardian stones, the essence piles without a charged cell, the dead trees in the fire altar, and optionally the portal guardians that are closed, the cell table you are not sent to, and Craft-rune when you mean to make combination runes.

## Strategies

Selectable in the Strategy settings. The panel tells you when you use Solo or General on a mass world, or Mass or General with nobody else there.

- **Mass** (default): Perfect for mass worlds, best for adapting to larger groups of players. It works out how long to mine before the first altars and has you back in time for them (or choose the time yourself), or has you mine until the first portal if you joined late. Joined too late for reward points, it has you get ready for the next game and wait for it in the portal. It takes the better cell while your points are even and the type you are short of otherwise, and passes up an altar when you have plenty of its type and the next pair is close.
- **General / team**: Uses the Wiki strategy as a base for what you should be doing and when.
- **Solo**: Made to be followed without knowing how solo games work. A single-barrier strat that leaves the right-most barrier weak. It sets up the barrier with two weak cells (one if you prefer, in the Solo settings) and a guardian before the game, has you back from the rocks as the first altars open, fetches good cells first, keeps a spare one while a guardian is weak and heals the barrier with it otherwise, and only powers up The Great Guardian as far as your guardians and barrier can take. The panel shows the health of your barrier and of each guardian, and the next step when that is all but certain. It takes a chisel to make guardians: without one it sends you to the weak cell table, which has one.

## Installing

In RuneLite, open the Plugin Hub from the configuration panel, search for "GOTR Autopilot" and press Install.

## Feedback and bugs

**[Join the Discord](https://discord.gg/c85DK83jWx)** for anything about the plugin: questions, suggestions, bugs, or just how your games are going. If you prefer GitHub, [open an issue](https://github.com/Brettgod1355/gotr-autopilot/issues) instead.

Feedback from real games is one of the best ways to help improve the plugin. If the advice looks wrong, it helps to include what you have of this:

- **A video of the full game, if you can (preferred).** It shows what the plugin said, when, and what led up to it. An unlisted YouTube link works well. Keep the instruction panel and your inventory in view, and hide your chat if you do not want it seen.
- Without a video: a screenshot, and roughly when in the game it was.
- The strategy you use (Mass, General or Solo), your Runecraft level, and which pouches you have.

Lost games help the most, but videos of games that went well are useful too.

## Credits

GOTR Autopilot was created by [FabulousOtter](https://github.com/FabulousOtter/gotr-autopilot). This plugin is now maintained by [BrettG](https://github.com/Brettgod1355).
