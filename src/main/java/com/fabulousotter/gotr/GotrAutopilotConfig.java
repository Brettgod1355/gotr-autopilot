/*
 * Copyright (c) 2026, FabulousOtter
 * Copyright (c) 2026, Brettgod1355 <github.com/Brettgod1355>
 * All rights reserved.
 *
 * Redistribution and use in source and binary forms, with or without
 * modification, are permitted provided that the following conditions are met:
 *
 * 1. Redistributions of source code must retain the above copyright notice, this
 *    list of conditions and the following disclaimer.
 * 2. Redistributions in binary form must reproduce the above copyright notice,
 *    this list of conditions and the following disclaimer in the documentation
 *    and/or other materials provided with the distribution.
 *
 * THIS SOFTWARE IS PROVIDED BY THE COPYRIGHT HOLDERS AND CONTRIBUTORS "AS IS" AND
 * ANY EXPRESS OR IMPLIED WARRANTIES, INCLUDING, BUT NOT LIMITED TO, THE IMPLIED
 * WARRANTIES OF MERCHANTABILITY AND FITNESS FOR A PARTICULAR PURPOSE ARE
 * DISCLAIMED. IN NO EVENT SHALL THE COPYRIGHT OWNER OR CONTRIBUTORS BE LIABLE FOR
 * ANY DIRECT, INDIRECT, INCIDENTAL, SPECIAL, EXEMPLARY, OR CONSEQUENTIAL DAMAGES
 * (INCLUDING, BUT NOT LIMITED TO, PROCUREMENT OF SUBSTITUTE GOODS OR SERVICES;
 * LOSS OF USE, DATA, OR PROFITS; OR BUSINESS INTERRUPTION) HOWEVER CAUSED AND
 * ON ANY THEORY OF LIABILITY, WHETHER IN CONTRACT, STRICT LIABILITY, OR TORT
 * (INCLUDING NEGLIGENCE OR OTHERWISE) ARISING IN ANY WAY OUT OF THE USE OF THIS
 * SOFTWARE, EVEN IF ADVISED OF THE POSSIBILITY OF SUCH DAMAGE.
 */
package com.fabulousotter.gotr;

import com.fabulousotter.gotr.plan.AltarGoal;
import com.fabulousotter.gotr.plan.PouchRepair;
import com.fabulousotter.gotr.plan.AltarPreference;
import com.fabulousotter.gotr.plan.BarrierPriority;
import com.fabulousotter.gotr.plan.LeaveAfterGame;
import com.fabulousotter.gotr.plan.Strategy;
import java.awt.Color;
import net.runelite.client.config.Alpha;
import net.runelite.client.config.Config;
import net.runelite.client.config.ConfigGroup;
import net.runelite.client.config.ConfigItem;
import net.runelite.client.config.ConfigSection;
import net.runelite.client.config.Notification;
import net.runelite.client.config.Range;
import net.runelite.client.config.Units;

@ConfigGroup(GotrAutopilotConfig.GROUP)
public interface GotrAutopilotConfig extends Config
{
	String GROUP = "gotrautopilot";
	String STRATEGY = "strategy";
	String ALTAR_DESCRIPTION = "Prefer: taken whenever it is open and you can get there.<br>"
		+ "Avoid: taken only when no other altar will do.<br>"
		+ "In Solo the best cell still comes first until your defences are good";

	@ConfigSection(
		name = "Strategy",
		description = "Which plan to follow, and the tuning the plans share",
		position = 0
	)
	String strategySection = "strategy";

	@ConfigSection(
		name = "Notifications",
		description = "Notifications, and what is said in the chat",
		position = 1
	)
	String notificationSection = "notifications";

	@ConfigSection(
		name = "Overlay",
		description = "The panel with the step to take, and what it shows",
		position = 2
	)
	String overlaySection = "overlay";

	@ConfigSection(
		name = "Display",
		description = "Highlights in the game",
		position = 3
	)
	String displaySection = "display";

	@ConfigSection(
		name = "Prevent misclicks",
		description = "Takes away clicks that would only stop you or waste something",
		position = 4
	)
	String misclickSection = "misclicks";

	@ConfigSection(
		name = "Mass only",
		description = "Used only with the Mass strategy",
		position = 5
	)
	String massSection = "mass";

	@ConfigSection(
		name = "General / team only",
		description = "Used only with the General / team strategy",
		position = 6
	)
	String generalSection = "general";

	@ConfigSection(
		name = "Solo only",
		description = "Used only with the Solo strategy",
		position = 7
	)
	String soloSection = "solo";

	@ConfigSection(
		name = "Altar preferences",
		description = "Altars to prefer or avoid",
		position = 8,
		closedByDefault = true
	)
	String altarsSection = "altars";

	@ConfigItem(
		keyName = STRATEGY,
		name = "Strategy",
		description = "Mass for busy worlds, General/team for a smaller group, or<br>"
			+ "the solo single-barrier plan",
		section = strategySection,
		position = 0
	)
	default Strategy strategy()
	{
		return Strategy.MASS;
	}

	@Range(
		min = 20,
		max = 90
	)
	@ConfigItem(
		keyName = "craftWindow",
		name = "Craft window (s)",
		description = "In the opening, stop mining and craft essence this many<br>"
			+ "seconds before the first altars open; later runs mine a<br>"
			+ "full load. The other strategies work it out themselves",
		section = generalSection,
		position = 0
	)
	default int craftWindow()
	{
		return 50;
	}

	@Range(
		min = GotrAutopilotPlugin.GUARDIANS,
		max = 10
	)
	@ConfigItem(
		keyName = "desiredGuardians",
		name = "Guardians wanted",
		description = "Build guardians with strong/overcharged cells<br>"
			+ "until this many are active. The other strategies<br>"
			+ "always want two",
		section = generalSection,
		position = 1
	)
	default int desiredGuardians()
	{
		return GotrAutopilotPlugin.GUARDIANS;
	}

	@Range(
		max = 1000
	)
	@ConfigItem(
		keyName = "maxImbalance",
		name = "Max imbalance",
		description = "With reward points prioritised: skip a high tier altar when<br>"
			+ "it would put one energy type this far ahead of the other.<br>"
			+ "Mass leans to the type you are short of before that, and<br>"
			+ "takes the better cell while they are close. Solo always<br>"
			+ "takes the strongest cell",
		section = strategySection,
		position = 6
	)
	default int maxImbalance()
	{
		return 200;
	}

	@ConfigItem(
		keyName = "altarGoal",
		name = "Prioritise",
		description = "Reward points: keeps your two types even, counting the points<br>"
			+ "you already hold, and may skip an altar for it.<br>"
			+ "XP per hour: the open altar that gives the most Runecraft XP,<br>"
			+ "whichever type it is. A little more XP for fewer searches of<br>"
			+ "the Rewards Guardian. Not used by Solo, which needs its cells",
		section = strategySection,
		position = 5
	)
	default AltarGoal altarGoal()
	{
		return AltarGoal.REWARD_POINTS;
	}

	@ConfigItem(
		keyName = "pouchRepair",
		name = "Repair pouches",
		description = "Automatic: Astral Contact (once NPC Contact) if you can cast it,<br>"
			+ "else an abyssal pearl.<br>"
			+ "Pearls: always at Apprentice Cordelia.<br>"
			+ "Astral Contact: never sends you for pearls, and tells you what the<br>"
			+ "spell still needs.<br>"
			+ "With nothing for it on you, each sends you out between games for the<br>"
			+ "runes or a pearl",
		section = strategySection,
		position = 7
	)
	default PouchRepair pouchRepair()
	{
		return PouchRepair.AUTOMATIC;
	}

	@ConfigItem(
		keyName = "protectRightBarrier",
		name = "Leave right barrier weak",
		description = "Build a weak barrier on the right-most tile and never<br>"
			+ "recharge it, so the 60% explosion does less damage",
		section = soloSection,
		position = 0
	)
	default boolean protectRightBarrier()
	{
		return true;
	}

	@ConfigItem(
		keyName = "secondWeakCell",
		name = "Second weak cell at the start",
		description = "Put a second weak cell on the front barrier before the game.<br>"
			+ "It starts at 60% health instead of 40%, which helps it last<br>"
			+ "until your first good cell",
		section = soloSection,
		position = 1
	)
	default boolean secondWeakCell()
	{
		return true;
	}

	@ConfigItem(
		keyName = "massBuildsBefore",
		name = "Build before the game",
		description = "Between games, fetch weak cells and build barriers or<br>"
			+ "guardians with them. It helps the others, but gives you no<br>"
			+ "energy. Cells from altars are placed during a game either way",
		section = massSection,
		position = 0
	)
	default boolean massBuildsBefore()
	{
		return false;
	}

	@Range(
		max = 60
	)
	@ConfigItem(
		keyName = "leaveMineSeconds",
		name = "Leave mine at (s)",
		description = "How long before the first altars open you stop mining and go<br>"
			+ "to craft. 0 is automatic, the best for most: it works out your<br>"
			+ "way back and how fast you craft, for a first load as the altars<br>"
			+ "open. Take your time and have a large pouch? Try 30 to 40, for<br>"
			+ "a larger first load",
		section = massSection,
		position = 1
	)
	default int leaveMineSeconds()
	{
		return 0;
	}

	@Range(
		min = 1,
		max = 68
	)
	@ConfigItem(
		keyName = "portalMinCapacity",
		name = "Portal min room",
		description = "Only chase a portal when you have room<br>"
			+ "for at least this much essence. With more<br>"
			+ "than your inventory and pouches hold, never",
		section = strategySection,
		position = 8
	)
	default int portalMinCapacity()
	{
		return 10;
	}

	@ConfigItem(
		keyName = "depositRunes",
		name = "Deposit runes",
		description = "Send you to the deposit pool, which banks your runes,<br>"
			+ "to free inventory space. The pool takes every rune unless<br>"
			+ "you lock its slot in the game, and you are not sent there<br>"
			+ "for locked ones. Leave off to keep all your runes, or if you<br>"
			+ "cannot bank (Ultimate Ironman)",
		section = strategySection,
		position = 9
	)
	default boolean depositRunes()
	{
		return false;
	}

	@ConfigItem(
		keyName = "keepRunes",
		name = "Keep these runes (slot lock)",
		description = "Runes to keep when you deposit, separated by commas (for<br>"
			+ "example: air, law, astral). With Deposit runes on you are told<br>"
			+ "to lock their slots, at the bank chest outside or at the pool,<br>"
			+ "as the plugin cannot do that for you. Runes already in locked<br>"
			+ "slots need not be listed",
		section = strategySection,
		position = 10
	)
	default String keepRunes()
	{
		return "";
	}

	@ConfigItem(
		keyName = "mineAfterOpening",
		name = "Mine after the opening",
		description = "Go back to the remains for more fragments once<br>"
			+ "the opening run is done. Off: craft the fragments<br>"
			+ "you have left and wait for the portals instead",
		section = strategySection,
		position = 12
	)
	default boolean mineAfterOpening()
	{
		return true;
	}

	@ConfigItem(
		keyName = "barrierPriority",
		name = "Barrier to tend",
		description = "Lowest health: one under 60% first, then one your cell<br>"
			+ "strengthens (more energy), then the lowest below 90%.<br>"
			+ "Closest: always the one with the shortest walk, there and on<br>"
			+ "to the workbench. Closest or upgrade: the same, unless another<br>"
			+ "is about to break or your cell can strengthen one a little<br>"
			+ "further on. Not used by Solo, which keeps to its one barrier<br>"
			+ "in the middle",
		section = strategySection,
		position = 13
	)
	default BarrierPriority barrierPriority()
	{
		return BarrierPriority.CLOSEST_OR_UPGRADE;
	}

	@ConfigItem(
		keyName = "combinationRunes",
		name = "Combination runes",
		description = "Suggest combination runes when you wear a binding necklace,<br>"
			+ "carry air or water runes, and can cast Magic Imbue or have<br>"
			+ "their talisman. Off: always craft the altar's own runes",
		section = strategySection,
		position = 14
	)
	default boolean combinationRunes()
	{
		return true;
	}

	@ConfigItem(
		keyName = "strategyWarning",
		name = "Warn if it does not fit",
		description = "A line in the overlay and side panel when you use Solo or<br>"
			+ "General / team on a mass world, Solo with many others around, or Mass or<br>"
			+ "General / team with nobody else there",
		section = strategySection,
		position = 1
	)
	default boolean strategyWarning()
	{
		return true;
	}

	@ConfigItem(
		keyName = "leaveGame",
		name = "Leave after each game",
		description = "When a game is over, send you to the entrance barrier to<br>"
			+ "wait there until it is safe to exit, instead of getting you<br>"
			+ "ready for the next game. Solo only: just with the Solo strategy",
		section = strategySection,
		position = 15
	)
	default LeaveAfterGame leaveAfterGame()
	{
		return LeaveAfterGame.OFF;
	}

	@ConfigItem(
		keyName = "altarAir",
		name = "Air",
		description = ALTAR_DESCRIPTION,
		section = altarsSection,
		position = 0
	)
	default AltarPreference altarAir()
	{
		return AltarPreference.NONE;
	}

	@ConfigItem(
		keyName = "altarWater",
		name = "Water",
		description = ALTAR_DESCRIPTION,
		section = altarsSection,
		position = 1
	)
	default AltarPreference altarWater()
	{
		return AltarPreference.NONE;
	}

	@ConfigItem(
		keyName = "altarEarth",
		name = "Earth",
		description = ALTAR_DESCRIPTION,
		section = altarsSection,
		position = 2
	)
	default AltarPreference altarEarth()
	{
		return AltarPreference.NONE;
	}

	@ConfigItem(
		keyName = "altarFire",
		name = "Fire",
		description = ALTAR_DESCRIPTION,
		section = altarsSection,
		position = 3
	)
	default AltarPreference altarFire()
	{
		return AltarPreference.NONE;
	}

	@ConfigItem(
		keyName = "altarMind",
		name = "Mind",
		description = ALTAR_DESCRIPTION,
		section = altarsSection,
		position = 4
	)
	default AltarPreference altarMind()
	{
		return AltarPreference.NONE;
	}

	@ConfigItem(
		keyName = "altarBody",
		name = "Body",
		description = ALTAR_DESCRIPTION,
		section = altarsSection,
		position = 5
	)
	default AltarPreference altarBody()
	{
		return AltarPreference.NONE;
	}

	@ConfigItem(
		keyName = "altarCosmic",
		name = "Cosmic",
		description = ALTAR_DESCRIPTION,
		section = altarsSection,
		position = 6
	)
	default AltarPreference altarCosmic()
	{
		return AltarPreference.NONE;
	}

	@ConfigItem(
		keyName = "altarChaos",
		name = "Chaos",
		description = ALTAR_DESCRIPTION,
		section = altarsSection,
		position = 7
	)
	default AltarPreference altarChaos()
	{
		return AltarPreference.NONE;
	}

	@ConfigItem(
		keyName = "altarNature",
		name = "Nature",
		description = ALTAR_DESCRIPTION,
		section = altarsSection,
		position = 8
	)
	default AltarPreference altarNature()
	{
		return AltarPreference.NONE;
	}

	@ConfigItem(
		keyName = "altarLaw",
		name = "Law",
		description = ALTAR_DESCRIPTION,
		section = altarsSection,
		position = 9
	)
	default AltarPreference altarLaw()
	{
		return AltarPreference.NONE;
	}

	@ConfigItem(
		keyName = "altarDeath",
		name = "Death",
		description = ALTAR_DESCRIPTION,
		section = altarsSection,
		position = 10
	)
	default AltarPreference altarDeath()
	{
		return AltarPreference.NONE;
	}

	@ConfigItem(
		keyName = "altarBlood",
		name = "Blood",
		description = ALTAR_DESCRIPTION,
		section = altarsSection,
		position = 11
	)
	default AltarPreference altarBlood()
	{
		return AltarPreference.NONE;
	}

	@ConfigItem(
		keyName = "showOverlay",
		name = "Show overlay",
		description = "Turn this off to play by the highlights, labels and arrow<br>"
			+ "alone. The other settings here are for the overlay only,<br>"
			+ "except the next step, which is marked in the game as well",
		section = overlaySection,
		position = 0
	)
	default boolean showOverlay()
	{
		return true;
	}

	@ConfigItem(
		keyName = "hideOverlayForPanel",
		name = "Hide while side panel open",
		description = "The side panel shows the same. The overlay comes back as<br>"
			+ "soon as you close the panel or open another one",
		section = overlaySection,
		position = 1
	)
	default boolean hideOverlayForPanel()
	{
		return false;
	}

	@Range(
		min = 50,
		max = 300
	)
	@Units(Units.PERCENT)
	@ConfigItem(
		keyName = "overlaySize",
		name = "Overlay size",
		description = "Larger or smaller text and panel",
		section = overlaySection,
		position = 2
	)
	default int overlaySize()
	{
		return 100;
	}

	@ConfigItem(
		keyName = "compactOverlay",
		name = "Compact layout",
		description = "A narrower panel in the small font with the figures folded<br>"
			+ "onto fewer lines. The size above goes for either layout",
		section = overlaySection,
		position = 3
	)
	default boolean compactOverlay()
	{
		return true;
	}

	@ConfigItem(
		keyName = "overlayDetails",
		name = "Explanation",
		description = "The small lines under the step that say why, or how",
		section = overlaySection,
		position = 4
	)
	default boolean overlayDetails()
	{
		return true;
	}

	@ConfigItem(
		keyName = "showNextStep",
		name = "Next step (Solo)",
		description = "The step after the current one, and a faint mark where it<br>"
			+ "is, when that is all but certain: where your cell goes<br>"
			+ "once you are out of an altar, and setting up before a game",
		section = overlaySection,
		position = 5
	)
	default boolean showNextStep()
	{
		return true;
	}

	@ConfigItem(
		keyName = "showTimers",
		name = "Timers",
		description = "The game clock, the portal, when the rift closes and when<br>"
			+ "the next game starts",
		section = overlaySection,
		position = 6
	)
	default boolean showTimers()
	{
		return true;
	}

	@ConfigItem(
		keyName = "overlayRewardPoints",
		name = "Reward points",
		description = "The points you have saved up",
		section = overlaySection,
		position = 7
	)
	default boolean overlayRewardPoints()
	{
		return true;
	}

	@ConfigItem(
		keyName = "gamePoints",
		name = "Points this game",
		description = "The reward points your energy of this game comes to so far",
		section = overlaySection,
		position = 8
	)
	default boolean gamePoints()
	{
		return true;
	}

	@ConfigItem(
		keyName = "overlayCell",
		name = "Cell in hand",
		description = "The charged cell you carry",
		section = overlaySection,
		position = 9
	)
	default boolean overlayCell()
	{
		return true;
	}

	@ConfigItem(
		keyName = "overlayHealth",
		name = "Barrier and guardians (Solo)",
		description = "The health of your barrier and guardians. With ~ the<br>"
			+ "barrier is out of view, and this is an estimate",
		section = overlaySection,
		position = 10
	)
	default boolean overlayHealth()
	{
		return true;
	}

	@ConfigItem(
		keyName = "overlayNecklace",
		name = "Binding necklace",
		description = "Its charges, while you wear one",
		section = overlaySection,
		position = 11
	)
	default boolean overlayNecklace()
	{
		return true;
	}

	@ConfigItem(
		keyName = "notification",
		name = "Notify on new step",
		description = "Notification when the instruction changes",
		section = notificationSection,
		position = 0
	)
	default Notification notification()
	{
		return Notification.ON;
	}

	@Range(
		max = 300
	)
	@ConfigItem(
		keyName = "notifyAfterSeconds",
		name = "Notify after (s)",
		description = "Only notify when the previous step lasted at least<br>"
			+ "this long (a mining or crafting stint you may have<br>"
			+ "tabbed out of). 0 = always",
		section = notificationSection,
		position = 1
	)
	default int notifyAfterSeconds()
	{
		return 20;
	}

	@ConfigItem(
		keyName = "urgentNotification",
		name = "Notify when urgent",
		description = "Notification when you have to act at once, as for a portal that<br>"
			+ "will not stay open: when the path and the label turn to the<br>"
			+ "urgent colour. About 4 times in a mass game and 12 in a solo one",
		section = notificationSection,
		position = 2
	)
	default Notification urgentNotification()
	{
		return Notification.OFF;
	}

	@ConfigItem(
		keyName = "gameStartNotification",
		name = "Notify before a game",
		description = "Notification shortly before the next game starts. The game<br>"
			+ "announces it inside only, so do not count on it in the lobby",
		section = notificationSection,
		position = 3
	)
	default Notification gameStartNotification()
	{
		return Notification.OFF;
	}

	@Range(
		min = 1,
		max = 60
	)
	@ConfigItem(
		keyName = "gameStartSeconds",
		name = "Before a game (s)",
		description = "How many seconds before the start that notification comes. The<br>"
			+ "game announces the last 30: more than that is an estimate",
		section = notificationSection,
		position = 4
	)
	default int gameStartSeconds()
	{
		return 5;
	}

	@ConfigItem(
		keyName = "showPath",
		name = "Path line",
		description = "Draw the walking route from you to the current target",
		section = displaySection,
		position = 0
	)
	default boolean showPath()
	{
		return true;
	}

	@ConfigItem(
		keyName = "hintArrow",
		name = "Hint arrow",
		description = "Point the game's hint arrow at the current target",
		section = displaySection,
		position = 1
	)
	default boolean hintArrow()
	{
		return true;
	}

	@Alpha
	@ConfigItem(
		keyName = "highlightColor",
		name = "Highlight colour",
		description = "Outline colour for the current target and items",
		section = displaySection,
		position = 2
	)
	default Color highlightColor()
	{
		return new Color(0, 255, 180, 220);
	}

	@Alpha
	@ConfigItem(
		keyName = "urgentColor",
		name = "Urgent colour",
		description = "Outline colour when the step is urgent<br>"
			+ "(broken tile, open portal)",
		section = displaySection,
		position = 3
	)
	default Color urgentColor()
	{
		return new Color(255, 80, 80, 230);
	}

	@ConfigItem(
		keyName = "altarRunes",
		name = "Altar runes",
		description = "The rune of each open altar over its portal guardian, or the<br>"
			+ "talisman you have for one. Not drawn where Guardians of the<br>"
			+ "Rift Helper or Optimizer already draws it",
		section = displaySection,
		position = 4
	)
	default boolean altarRunes()
	{
		return true;
	}

	@ConfigItem(
		keyName = "altarCountdown",
		name = "Altar countdown",
		description = "The seconds an open altar has left, above its rune. In the<br>"
			+ "urgent colour once it closes before you can be there.<br>"
			+ "Not drawn where Guardians of the Rift Helper or Optimizer<br>"
			+ "already draws it",
		section = displaySection,
		position = 5
	)
	default boolean altarCountdown()
	{
		return true;
	}

	@ConfigItem(
		keyName = "showTargetLabel",
		name = "Label on target",
		description = "Draw the current step's text above the object,<br>"
			+ "NPC or tile it points at",
		section = displaySection,
		position = 6
	)
	default boolean showTargetLabel()
	{
		return true;
	}

	@ConfigItem(
		keyName = "warnNotSafeToExit",
		name = "Show 'Not safe to exit'",
		description = "Say so at the entrance barrier while leaving would lose<br>"
			+ "you the points of the game. 'Safe to exit' shows either way",
		section = displaySection,
		position = 7
	)
	default boolean warnNotSafeToExit()
	{
		return true;
	}

	@ConfigItem(
		keyName = "chatSteps",
		name = "Steps in chat",
		description = "Also print each new step as a game message",
		section = notificationSection,
		position = 5
	)
	default boolean chatSteps()
	{
		return false;
	}

	@ConfigItem(
		keyName = "highlightMagicImbue",
		name = "Highlight Magic Imbue",
		description = "Outline Magic Imbue, or the magic tab while your spellbook<br>"
			+ "is closed, when you are about to craft combination runes",
		section = displaySection,
		position = 8
	)
	default boolean highlightMagicImbue()
	{
		return true;
	}

	@ConfigItem(
		keyName = "highlightPouchRepair",
		name = "Highlight pouch repair",
		description = "When your pouches need repair, outline Astral Contact, the<br>"
			+ "Dark Mage in its list and what to say to him",
		section = displaySection,
		position = 9
	)
	default boolean highlightPouchRepair()
	{
		return true;
	}

	@ConfigItem(
		keyName = "highlightWornPouch",
		name = "Highlight worn pouches",
		description = "Mark a pouch in your inventory that needs repair, or will<br>"
			+ "soon: in the lobby, and while you are told to repair it",
		section = displaySection,
		position = 10
	)
	default boolean highlightWornPouch()
	{
		return true;
	}

	@ConfigItem(
		keyName = "updateMessage",
		name = "Say when updated",
		description = "A message in chat the first time you log in after an<br>"
			+ "update, saying what is new",
		section = notificationSection,
		position = 6
	)
	default boolean updateMessage()
	{
		return true;
	}

	@ConfigItem(
		keyName = "hideGuardianForCells",
		name = "Hide guardian for cells",
		description = "Hide the Great Guardian while a cell is to be placed<br>"
			+ "on a tile or barrier, so it cannot be clicked by mistake",
		section = misclickSection,
		position = 0
	)
	default boolean hideGuardianForCells()
	{
		return true;
	}

	@ConfigItem(
		keyName = "hidePowerUp",
		name = "Hide Power-up without stones",
		description = "Remove Power-up from The Great Guardian while you carry no<br>"
			+ "guardian stones, so a click on it does not stop you there",
		section = misclickSection,
		position = 1
	)
	default boolean hidePowerUp()
	{
		return true;
	}

	@ConfigItem(
		keyName = "ignoreEssencePile",
		name = "Hide piles without a cell",
		description = "Hide the essence piles while you carry no charged cell. They<br>"
			+ "do nothing then, and one stands in the way of the workbench.<br>"
			+ "A click there goes to what is behind.<br>"
			+ "Hiding the model needs the GPU plugin or 117 HD",
		section = misclickSection,
		position = 2
	)
	default boolean ignoreEssencePile()
	{
		return true;
	}

	@ConfigItem(
		keyName = "guardCraftRune",
		name = "Right-click only Craft-rune",
		description = "When you are about to make combination runes, take Craft-rune<br>"
			+ "off the altar's left click, so you do not craft the plain runes<br>"
			+ "by mistake. It stays in the right-click menu",
		section = misclickSection,
		position = 3
	)
	default boolean guardCraftRune()
	{
		return false;
	}

	@ConfigItem(
		keyName = "hideFireTrees",
		name = "Hide fire altar trees",
		description = "Hide the dead trees in the fire altar during a game, so you do<br>"
			+ "not chop one on the way. Turned off, they are back the next<br>"
			+ "time you go in",
		section = misclickSection,
		position = 4
	)
	default boolean hideFireTrees()
	{
		return true;
	}

	@ConfigItem(
		keyName = "hideClosedAltars",
		name = "Hide closed altars",
		description = "During a game, show only the portal guardians that are open, or<br>"
			+ "that you have a talisman for, so you do not click another one.<br>"
			+ "Hiding the model needs the GPU plugin or 117 HD",
		section = misclickSection,
		position = 5
	)
	default boolean hideClosedAltars()
	{
		return false;
	}

	@ConfigItem(
		keyName = "guardCellTables",
		name = "Block the other cell table",
		description = "While you are sent to one of the two cell tables, or it is your<br>"
			+ "next step in Solo, clicks go through the other one, so you<br>"
			+ "do not take the wrong cells.<br>"
			+ "The table itself stays in view",
		section = misclickSection,
		position = 6
	)
	default boolean guardCellTables()
	{
		return false;
	}

	String LAST_VERSION = "lastVersion";

	@ConfigItem(
		keyName = LAST_VERSION,
		name = "Last version",
		description = "The version that last said what is new",
		hidden = true
	)
	default String lastVersion()
	{
		return "";
	}
}
