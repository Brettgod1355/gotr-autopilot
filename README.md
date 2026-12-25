# GOTR Autopilot

GOTR Autopilot aims to make Guardians of the Rift as brain-off as possible, for people who just want to get their needle, lantern and Raiments of the Eye set without having to track timings or figure out where they need to be or what they need to be doing.

> This is version 1.1, which is still being tested and improved. It is not on the Plugin Hub yet: the version there is 1.0.4. See [Trying 1.1](#trying-11).

[![Video: a Solo game from start to finish with GOTR Autopilot](https://i.ytimg.com/vi/SUw522Xx_Kc/maxresdefault.jpg)](https://youtu.be/SUw522Xx_Kc)

*A Solo game at 65 Runecraft from start to finish, with notes on screen about what the plugin does and why. Click to watch it on YouTube.*

## New in 1.1

- **Solo** is reworked: good cells first, a spare one kept for the next guardian, a worn barrier healed while the guardians are sound, and no more power than your defences can take. The health of your barrier and of each guardian is in the panel.
- **Mass** tells you when to leave the rocks for the first altars, has a plan for a game joined late, fits a small load in before a portal, and keeps your two types of points even.
- A countdown to the tenth of a second over the open altars, and the reward points of the game so far.
- Guards against mis-clicks, each with its own setting.
- Portals and altars you cannot reach in time are left out.
- Late in a game you mine by the workbench, unless the large remains are clearly worth the walk.
- Prefer or avoid any altar, and choose which barrier to tend.
- Over 250 automated tests, which play whole games in a simulator as well.

## Features

- Automatically adjusts the 'route' based on the current minigame state, your stats, your position, and what you have equipped and in your inventory.
- Simple instruction panel with the current step, and timers the game does not show: game clock, next portal, projected rift close, saved reward points, the points of this game so far, Binding necklace charges. Make it larger or smaller, choose what it shows, or turn it off and play by the highlights alone.
- The rune of each open altar over its portal guardian, with the seconds it has left.
- The current objective outlined, with a path drawn taking you there.
- Item highlights for what the current step uses (essence, cells, pouches, runes).
- A hint arrow and an optional notification when the step changes after a longer AFK stint.
- Tells you when it's safe to exit after a game, and when it's not, to avoid losing points. Optionally has you wait by the barrier and leave after each game.
- Hides The Great Guardian when a cell is to be placed on a tile to avoid mis-clicks.
- Leaves out portals and altars you cannot reach in time.
- Tends the closest barrier or the one with the lowest health, and always prefers or avoids the altars you choose.
- Goes for reward points, keeping your two types even, or for XP per hour, in the Mass and General strategies.
- Optionally sends you to the deposit pool when runes take up space. Runes in locked slots are left alone, and you are shown how to lock the ones you want to keep.
- Highlights Magic Imbue for combination runes.
- Knows how you can repair a worn pouch: Astral Contact and the Dark Mage with the runes for it, Apprentice Cordelia with an abyssal pearl, and with neither it sends you out for a pearl once your points are safe.
- Warns you before a game when a pouch is nearly worn, and marks it in your inventory while you are in the lobby.
- Guards against mis-clicks: Power-up without guardian stones, the essence piles without a charged cell, the dead trees in the fire altar, and optionally the portal guardians that are closed, the cell table you are not sent to, and Craft-rune when you mean to make combination runes.

## Strategies

Selectable in the Strategy settings:

- **Mass** (default): Perfect for mass worlds, best for adapting to larger groups of players. It works out how long to mine before the first altars and has you back in time for them, or has you mine until the first portal if you joined late. It takes the better cell while your points are even and the type you are short of otherwise, and passes up an altar when you have plenty of its type and the next pair is close.
- **General / team**: Uses the Wiki strategy as a base for what you should be doing and when.
- **Solo**: Single-barrier strat that leaves the right-most barrier weak. It sets up the barrier with two weak cells (one if you prefer, in the Solo settings) and a guardian before the game, has you back from the rocks as the first altars open, fetches good cells first, keeps a spare one while a guardian is weak and heals the barrier with it otherwise, and only powers up The Great Guardian as far as your guardians and barrier can take. The panel shows the health of your barrier and of each guardian, and the next step when that is all but certain.

## Trying 1.1

Until it is on the Plugin Hub you can run it from source, in a RuneLite client of its own:

1. Install a JDK, version 11 or 17.
2. Get this branch: `git clone -b staging-1.1 https://github.com/Brettgod1355/gotr-autopilot.git`
3. In its folder, run `./gradlew run` (`.\gradlew run` on Windows), or open it in IntelliJ IDEA and run `GotrAutopilotTest`.
4. If you log in with a Jagex account, follow [RuneLite's guide](https://github.com/runelite/runelite/wiki/Using-Jagex-Accounts) first.

Turn off the Plugin Hub version there if you have it installed, as the two would both give advice.

## Feedback

Feedback from real games is one of the best ways to help improve the plugin. Please [open an issue](https://github.com/Brettgod1355/gotr-autopilot/issues) if the advice looks wrong, and include:

- **A video of the full game, if you can (preferred).** It shows what the plugin said, when, and what led up to it. An unlisted YouTube link works well. Keep the instruction panel and your inventory in view, and hide your chat if you do not want it seen.
- Without a video: a screenshot, and roughly when in the game it was.
- The strategy you use (Mass, General or Solo), your Runecraft level, and which pouches you have.

Lost games help the most, but videos of games that went well are useful too.

To ask a question, make a suggestion or talk about a game, join the [Discord](https://discord.gg/c85DK83jWx).

## Credits

GOTR Autopilot was created by [FabulousOtter](https://github.com/FabulousOtter/gotr-autopilot).
