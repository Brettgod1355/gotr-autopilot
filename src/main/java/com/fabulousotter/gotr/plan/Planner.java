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
package com.fabulousotter.gotr.plan;

import com.fabulousotter.gotr.model.Alignment;
import com.fabulousotter.gotr.model.Altar;
import com.fabulousotter.gotr.model.CellTier;
import com.fabulousotter.gotr.model.CombinationRune;
import com.fabulousotter.gotr.state.BarrierState;
import com.fabulousotter.gotr.state.GamePhase;
import com.fabulousotter.gotr.state.Location;
import com.fabulousotter.gotr.state.PouchState;
import com.fabulousotter.gotr.state.Snapshot;
import com.google.common.collect.ImmutableMap;
import com.google.common.collect.ImmutableSet;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collection;
import java.util.HashSet;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Objects;
import java.util.Set;
import javax.annotation.Nullable;
import net.runelite.api.coords.WorldPoint;
import net.runelite.api.gameval.ItemID;

/**
 * Selects an instruction from a snapshot without accessing the client or retaining state.
 */
public class Planner
{
	private static final Set<Integer> STONE_ITEMS = ImmutableSet.of(
		ItemID.GOTR_GUARDIAN_STONE_ELEMENTAL,
		ItemID.GOTR_GUARDIAN_STONE_CATALYTIC,
		ItemID.GOTR_GUARDIAN_STONE_POLYELEMENTAL,
		ItemID.GOTR_GUARDIAN_STONE_POLYCATALYTIC
	);
	private static final Set<Integer> FRAGMENT_ITEM = ImmutableSet.of(ItemID.GOTR_GUARDIAN_FRAGMENT);
	private static final Set<Integer> ESSENCE_ITEM = ImmutableSet.of(ItemID.GOTR_GUARDIAN_ESSENCE);
	private static final int TILE_REPAIR_FRAGMENTS = 12;
	private static final int RUMBLE_PERCENT = 60;
	/** Solo: fragments beyond the stones still needed, for one tile repair and the odd loss of power. */
	private static final int SOLO_SPARE_FRAGMENTS = TILE_REPAIR_FRAGMENTS;
	/**
	 * Solo: the power the defence can take without a strong guardian, with one, and with an
	 * overcharged or two strong ones. The game starts at 10%, where few creatures come, and they
	 * grow with the power: strong guardians alone fall within a minute or two above this. Fitted
	 * to recorded games, and in line with how the wiki's solo guide is played.
	 */
	private static final int SOLO_BARE_PERCENT = 12;
	private static final int SOLO_THIN_PERCENT = 18;
	private static final int SOLO_FIRM_PERCENT = 40;
	/** Solo: this much more after a long wait for a better altar with a load in hand. */
	private static final int SOLO_WAITED_PERCENT = 10;
	/** Solo: barrier health below which it takes the cell from an empty guardian slot, before and after 60%. */
	private static final int SOLO_BARRIER_FIRST_PERCENT = 20;
	private static final int SOLO_BARRIER_FIRST_LATE_PERCENT = 20;
	/** Solo: with an overcharged guardian standing, barrier health below which a better cell raises it before it makes a guardian. */
	private static final int SOLO_BARRIER_SAVE_PERCENT = 40;
	/** Solo: perhaps below this by now, and this much down since it was seen, it is looked at before a good cell is used. */
	private static final int SOLO_LOOK_PERCENT = 40;
	private static final int SOLO_LOOK_DROP_PERCENT = 8;
	/** Solo: below this it gets a weak cell from the table whenever there is nothing but fragments and essence to see to. */
	private static final int SOLO_TOP_UP_PERCENT = 40;
	/** Solo: below this a weak cell is taken along to it on the way to an altar, with this long to the next change. */
	private static final int SOLO_WEAK_CELL_ALONG_PERCENT = 35;
	private static final int SOLO_WEAK_CELL_ALONG_SECONDS = 13;
	private static final int SOLO_BY_THE_TABLE_SECONDS = 2;
	/** Solo: barrier health above which a good cell is kept for the next guardian. */
	private static final int SOLO_KEEP_CELL_PERCENT = 25;
	/** The same for what may be left of it by now. */
	private static final int SOLO_KEEP_CELL_LEFT_PERCENT = 35;
	/** Solo: barrier health below which an overcharged cell is not wasted on an overcharged barrier, which it gives a quarter. */
	private static final int SOLO_HEAL_PERCENT = 90;
	/** Solo: a load with no more room than this goes to the altar as it is. */
	private static final int SOLO_NEARLY_LOADED_ROOM = 12;
	/** Solo: with the defence complete, barrier health below which the cell in hand is swapped for a new one also without a load. */
	private static final int SOLO_SWAP_FOR_BARRIER_PERCENT = 60;
	/** Solo: time the altars must have left to place the cell in hand and still fetch an overcharged one. */
	private static final int SOLO_SWAP_CELL_SECONDS = 12;
	/** Solo: the same beyond the walk to the barrier. The overcharged altars are all beside it. */
	private static final int SOLO_SWAP_AT_THE_BARRIER_SECONDS = 5;
	/** Solo: the same for the stones in hand, which go to The Great Guardian in between. */
	private static final int SOLO_SWAP_WITH_STONES_SECONDS = 3;
	/** Solo: time the altars must have left to come out of the portal for an overcharged one, wherever it stands. */
	private static final int SOLO_LEAVE_PORTAL_SECONDS = 13;
	/** Solo: what placing the cell in hand adds to that, or to the walk to an altar. */
	private static final int SOLO_PLACE_ON_THE_WAY_SECONDS = 4;
	/** Solo: from here the game is nearly won, and a portal's load is worth more than an overcharged cell. */
	private static final int SOLO_NEARLY_WON_PERCENT = 80;
	/** Solo: the cell and the stones after an altar trip, before the portal can be entered. */
	private static final int SOLO_AFTER_TRIP_SECONDS = 12;
	/** Solo: a guardian last seen with no more health than this is about to fall. */
	private static final int SOLO_GUARDIAN_LOW_PERCENT = 25;
	/** Solo: with no more than this it falls within seconds, and a good cell in hand waits for that. */
	private static final int SOLO_GUARDIAN_FALLING_PERCENT = 10;
	/** Solo: with the barrier last seen below this any cell that heals it is fetched, rather than waiting for a better one. */
	private static final int SOLO_BARRIER_LOW_PERCENT = 55;
	/** Solo: a medium barrier below this takes an overcharged cell that would be kept for a guardian. */
	private static final int SOLO_RAISE_MEDIUM_PERCENT = 35;
	/** Solo: from here down its health is named with whatever else there is to do. */
	private static final int SOLO_BARRIER_NAMED_PERCENT = 35;
	/** Solo: with a guardian or the barrier down to this a strong cell is fetched, rather than waiting for an overcharged one. */
	private static final int SOLO_GUARDIAN_WORN_PERCENT = 40;
	private static final int SOLO_BARRIER_WORN_PERCENT = 45;
	/** Solo: with the weakest guardian at this or better a strong cell heals a worn barrier, rather than being kept for one. */
	private static final int SOLO_GUARDIAN_SOUND_PERCENT = 60;
	/** Solo: below this no power is added, and early in the game a better cell raises it, to half health, before it makes a second guardian. */
	private static final int SOLO_BARRIER_DANGER_PERCENT = 30;
	/** Solo: the health points a barrier needs to be left for a portal, to take more power, and not to be raised before a second guardian is made. */
	private static final int SOLO_BARRIER_PORTAL_POINTS = 80;
	/** The same, for a portal, without a strong guardian to keep the creatures off it. */
	private static final int SOLO_BARRIER_ALONE_POINTS = 110;
	/** The same with two overcharged guardians at this health or better, before the rift burns. */
	private static final int SOLO_BARRIER_GUARDED_POINTS = 40;
	private static final int SOLO_GUARDED_PERCENT = 50;
	/** Solo: from this barrier health on, with a strong cell or better in hand, a guardian half gone is no reason to hold the stones. */
	private static final int SOLO_REPLACED_BARRIER_PERCENT = 80;
	private static final int SOLO_BARRIER_FRAIL_POINTS = 45;
	/** The same for the power it can take, behind an overcharged guardian. */
	private static final int SOLO_BARRIER_FRAIL_GUARDED_POINTS = 30;
	/** Solo: the health points with which it lasts a portal visit even if a guardian falls meanwhile. */
	private static final int SOLO_BARRIER_STANDS_POINTS = 100;
	/** Solo: the health points it may still have with which it is left for a portal while a guardian is about to fall. */
	private static final int SOLO_BARRIER_LEFT_POINTS = 130;
	private static final int SOLO_BARRIER_RAISE_POINTS = 30;
	/** Solo: this close to the centre tile a lost barrier is rebuilt with the cell in hand, whatever it is. */
	private static final int SOLO_AT_THE_BARRIER_TILES = 6;
	/** Solo: the table of uncharged cells is on the way when no further than this. */
	private static final int SOLO_TABLE_NEAR_SECONDS = 3;
	/** Solo: more essence than this left in the pouches is more power than a defence not yet ready should get at once. */
	private static final int SOLO_BIG_POUCHES = 20;
	/** Solo: with this few uncharged cells left more are fetched while the player is by the table anyway. */
	private static final int SOLO_FEW_CELLS = 2;
	/** Solo: altars this close to changing are waited for beside them. */
	private static final int SOLO_WAIT_FOR_ALTARS_SECONDS = 10;
	/** Solo: from here one overcharged guardian behind an overcharged barrier will do, with all the fragments to finish. */
	private static final int SOLO_FINISH_PERCENT = 30;
	/** Solo: with a portal this close no run to the far remains is begun, and one begun goes on until this before it. */
	private static final int SOLO_STAY_FOR_PORTAL_SECONDS = 50;
	private static final int SOLO_LEAVE_REMAINS_SECONDS = 20;
	/** Solo: with this many fragments a wait for a good altar is spent on a load, and a load begun is finished down to the second. */
	private static final int SOLO_CRAFT_MEANWHILE_FRAGMENTS = 130;
	private static final int SOLO_CRAFT_ON_FRAGMENTS = 85;
	/** Solo: handing in the stones on the way to an altar, which lets nobody in with them. */
	private static final int SOLO_HAND_IN_SECONDS = 4;
	/** Solo: the least to spare on the way to an overcharged altar with empty hands. */
	private static final int SOLO_DASH_SECONDS = 2;
	/** Solo: no essence is dropped for a weak cell this close to the next altars, which may have a better one. */
	private static final int SOLO_DROP_BEFORE_CHANGE_SECONDS = 4;
	/** Solo: nor with the barrier and a strong guardian at this health or better. */
	private static final int SOLO_DROP_HEALTH_PERCENT = 50;
	/** Solo: the seconds the altars must have left for a strong cell to go on the barrier and an overcharged one still to be fetched. */
	private static final int SOLO_OVERCHARGED_AFTER_SECONDS = 8;
	/** Solo: time before the first altars in which a cell kept through the opening is placed. */
	private static final int SOLO_PLACE_CELL_SECONDS = 25;
	/** Solo: about what the opening yields, to choose between the large remains and the parts. */
	private static final int SOLO_OPENING_FRAGMENTS = 120;
	/** A whole altar rotation: Mass skips an altar of the type over the balance when nothing of the other is usable. */
	private static final int BALANCE_WAIT_SECONDS = 20;
	private static final int SKIP_SPARE_SECONDS = 10;
	/** The first altars open two minutes into a game. */
	private static final int FIRST_ALTARS_SECONDS = 120;
	/** Solo: the health of the guardians and the barrier with which the load that wins the game is filled up for its energy. */
	private static final int SOLO_FILL_UP_GUARDIAN_PERCENT = 40;
	private static final int SOLO_FILL_UP_BARRIER_PERCENT = 45;
	/** Solo: too close to the next portal to begin crafting: the fragments last longer, and as many games are won. */
	private static final int SOLO_PORTAL_SOON_SECONDS = 24;
	/** Solo: the setup is left for the remains once the first altars are this close. */
	private static final int SOLO_SETUP_UNTIL_SECONDS = 60;
	/** Solo: a barrier is built at 40% of its health, and a weak cell gives a weak one another 20%. */
	private static final int SOLO_NEW_BARRIER_PERCENT = 50;
	/** The first portal opens 160 s into the game and closes within half a minute. */
	private static final int FIRST_PORTAL_OVER_SECONDS = 200;
	private static final int CRITICAL_PERCENT = 25;
	/** How many tiles a cell is carried further for each energy it gives more there, of both types. */
	private static final int TILES_PER_CELL_ENERGY = 3;
	private static final int MIN_TRIP_ESSENCE = 10;
	/** Mass: a trip before a portal goes on with this many, if crafting took longer than reckoned. */
	private static final int MIN_BEGUN_TRIP_ESSENCE = 7;
	private static final String POWER_UP_ON_THE_WAY = "power up, ";
	private static final String CELL_THERE = " cell there";
	private static final String CELL_BEFORE_POWER = "Place your cell first, then power up";
	// Hysteresis prevents close-time jitter from alternating mine and craft instructions.
	private static final int MIN_MINING_LEG = 8;
	/** From here on the large remains must save this much over the parts, and leave time to use what is mined. */
	private static final int LATE_MINING_PERCENT = 60;
	private static final int LATE_MINING_SAVED_SECONDS = 20;
	// craftingUnderway() lets an existing run finish below this threshold.
	private static final int MIN_TOPUP = 5;
	private static final int GRACE_MARGIN_SECONDS = 20;
	private static final int DROP_ESSENCE_WAIT_SECONDS = 30;
	/** This close to the remains nothing can be mined before an essence is dropped. */
	private static final int DROP_AT_THE_REMAINS_SECONDS = 1;
	private static final int SPARE_CELL_TILES = 10;
	/** A barrier at or above this is as good as full: a cell on it is a spare, placed on the nearest. */
	private static final int NEEDS_CELL_PERCENT = 90;
	/** Smallest load worth an altar trip squeezed in before the last portal of the round. */
	private static final int MIN_PRE_PORTAL_TRIP = 15;
	/** Shortest stint at the parts worth walking over for while the altars are closed. */
	private static final int MIN_PARTS_STINT_SECONDS = 10;
	// The least mining worth the walk to the parts before a portal opens.
	private static final int MIN_PORTAL_STINT_SECONDS = 3;
	/** With a load in hand, altars that change this soon are waited for although a portal is near. */
	private static final int ALTARS_BEFORE_PORTAL_SECONDS = 5;
	// Mass, after the opening: with this many fragments, or any this close to a portal, no new run for more is begun.
	private static final int MIN_LOAD_IN_HAND = 20;
	// Mass, the opening run: it ends in time to craft this much before the first altars open, whatever the pouches hold. The
	// rest is crafted once they are, until the first portal. A quick player does best with less still, a slow one
	// with large pouches with more.
	private static final int OPENING_LOAD = 16;
	/** Back from an altar this long before the portal opens. It stays open for some 26 s more, so a slip on the way is no loss. */
	private static final int BACK_FOR_PORTAL_SECONDS = 3;
	/** A small load goes to an altar only if the player is in there this long before the portal opens. */
	private static final int INSIDE_BEFORE_PORTAL_SECONDS = 2;
	/** Joined late, with fragments short, back this long after it opens: enough of its 26 s is left to mine in there. */
	private static final int LATE_BACK_SECONDS = 8;
	// Climbing the rubble counts as a few steps of the path, but takes some three seconds more: 11 s from the first
	// click on it to the bench in recorded games, and the first essence two seconds later.
	private static final int RUBBLE_SECONDS = 3;
	private static final int OPENING_NOTICE_SECONDS = 20;
	private static final int STAY_SLACK_FRAGMENTS = 10;
	// Back in the centre this long before the first altars open, with a load already in hand.
	private static final int FIRST_ALTAR_SPARE_SECONDS = 3;
	// The longest walk back for which the mining goes on until the altars open. They change after 20 s.
	private static final int STAY_WALK_SECONDS = 13;
	private static final int CRAFT_BEFORE_PORTAL_SECONDS = 52;
	private static final int MIN_CRAFT_BEFORE_PORTAL_SECONDS = 8;
	private static final int STAY_NEAR_PORTAL_SECONDS = 45;
	/** From fully charged to the rift closing. */
	public static final int FULL_TO_CLOSE_SECONDS = (int) Math.round(Snapshot.FULL_TO_CLOSE_TICKS * 0.6);
	/** From stepping out of an altar to the stones being handed in: 551 recorded times, mostly 8 or 9. */
	static final int HAND_IN_TICKS = 8;
	/** From the huge remains out to an altar and the stones handed in: 23 s in a recorded game. */
	private static final int LAST_LOAD_SECONDS = 24;
	/** With a full load in hand the next altars are waited for this long, rather than taking it into the last portal. */
	private static final int NEXT_ALTARS_SECONDS = 6;
	private static final int LAST_LOAD_NOTICE_SECONDS = 2;
	/** About how long a portal leaves for mining in the huge remains, after the walk in and the pouches. */
	private static final int PORTAL_MINING_TICKS = 32;
	/** A load up to this the portal fills by itself in the time it is open: 40 took 16 to 18 s in recorded games. */
	private static final int PORTAL_FILLS_ESSENCE = 42;
	/** An altar comes before an open portal if it leaves this much of it, enough to fill the bag inside. */
	private static final int LEFT_OF_PORTAL_SECONDS = 10;
	private static final int PORTAL_OPEN_SECONDS = 25;
	/** Mass: how much longer the way to an open portal may get by handing the runes in first. */
	private static final int POOL_DETOUR_SECONDS = 4;
	/** The workbench never moves. */
	private static final WorldPoint WORKBENCH = new WorldPoint(3611, 9486, 0);
	/** Seconds before the game starts at which the plan moves to the remains regardless of cells. */
	private static final int POSITION_SECONDS = 10;
	/** Portal cadence and the time one costs: the walk in, the 30 s inside and the altar trip for the essence. */
	private static final int PORTAL_INTERVAL_SECONDS = 140;
	private static final int PORTAL_VISIT_SECONDS = 40;
	/** Out to the bank or the Rewards Guardian and back in: 30 s in a recorded game. */
	private static final int PEARL_TRIP_SECONDS = 35;
	/** The same from inside the portal. */
	private static final int PEARL_TRIP_FROM_INSIDE_SECONDS = 45;
	/** Solo: from the barrier to the apprentice and the talk with her, 14 s in a recorded game. */
	private static final int PEARL_REPAIR_SECONDS = 15;
	/** From the click on Apprentice Cordelia to the pouches being repaired, as recorded. */
	private static final int REPAIR_SECONDS = 7;
	private static final int REPAIR_AFTER_START_SECONDS = 30;
	/** Joined later in the opening, a nearly worn pouch is still repaired on the way past. */
	private static final int REPAIR_JOINED_LATE_SECONDS = 100;
	/** With less than this to go, a repair can wait until after the game. */
	private static final int REPAIR_BEFORE_CLOSE_SECONDS = 90;
	/**
	 * Mass: joined at this much power or more, no points come of it, as they take about 300 energy. In simulated games 2 to 28%
	 * get there from 40 to 49%, next to none from 50% on, and from the lower one 31 to 82%.
	 */
	private static final int TOO_LATE_PERCENT = 40;
	private static final int MAY_BE_TOO_LATE_PERCENT = 20;
	/** Seconds before the game starts under which runes are no longer locked just for later. */
	private static final int LOCK_RUNES_SECONDS = 40;
	// Solo: this close to the start the barrier comes before a chisel, which can still be fetched after it.
	private static final int CHISEL_BEFORE_START_SECONDS = 12;
	// Solo: the steps that follow from the one before in at least 95 of 100 simulated games.
	private static final Set<Step> CERTAIN_ENOUGH = ImmutableSet.of(Step.CELL_GUARDIAN, Step.CELL_BARRIER_BUILD, Step.CELL_BARRIER_UPGRADE,
		Step.CELL_BARRIER_RECHARGE, Step.PRE_TAKE_WEAK_CELL, Step.PRE_BUILD_GUARDIAN, Step.PRE_BUILD_BARRIER);
	// Solo: while setting up these are certain as well.
	private static final Set<Step> AFTER_SETUP = ImmutableSet.of(Step.PRE_TAKE_CELLS, Step.PRE_POSITION, Step.MINE_FRAGMENTS);
	private static final String NO_CHISEL = "no chisel to make a guardian";
	private static final String TOO_LATE = "Too late for reward points in this game";
	private static final String MAY_NOT_REACH = "Joined this late, you may not reach the 300 energy for rewards";
	private static final String KEEP_WEAK = "Never recharge it: the 60% explosion then does it little harm";

	public Instruction plan(Snapshot s, PlannerSettings c)
	{
		s = withRepairChoice(s, c);
		if (!c.isDepositRunes() && (s.getDepositableRunes() > 0 || !s.getRunesToLock().isEmpty()))
		{
			// The runes stay where they are and simply take their inventory slots.
			s = s.toBuilder().depositableRunes(0).runesToLock(ImmutableMap.of()).build();
		}
		if (s.isPortalOpen() && s.getLocation() == Location.TEMPLE && !portalReachable(s))
		{
			// It closes before the player gets there: the plan goes on as if it were shut.
			s = s.toBuilder().portalOpen(false).portalSecondsRemaining(-1).build();
		}
		if (s.getLocation() == Location.OUTSIDE)
		{
			return Instruction.builder().step(Step.NOT_IN_GAME).headline("").urgency(Urgency.INFO).build();
		}
		if (s.getLocation() == Location.LOBBY)
		{
			return withPouchWarning(s, c, lobby(s, c));
		}
		switch (s.getPhase())
		{
			case ACTIVE:
				if (tooLateForPoints(s, c))
				{
					Instruction ready = forTheNextGame(s, c);
					return ready.toBuilder().detail(ready.getDetail().isEmpty() ? TOO_LATE : TOO_LATE + " - " + ready.getDetail()).build();
				}
				Instruction now = pressing(s, c, active(s, c));
				return !joinedLate(s, c, MAY_BE_TOO_LATE_PERCENT) ? now
					: now.toBuilder().detail(now.getDetail().isEmpty() ? MAY_NOT_REACH : now.getDetail() + " - " + MAY_NOT_REACH).build();
			case CLOSING:
			case ENDED:
				return ended(s, c);
			default:
				return leaves(s, c) ? leaveGame(s, c) : withPouchWarning(s, c, preGame(s, c));
		}
	}

	// Until something has come of the game: whoever plays on regardless is helped with it.
	private static boolean joinedLate(Snapshot s, PlannerSettings c, int percent)
	{
		return c.getStrategy() == Strategy.MASS && s.getJoinedPercent() >= percent && s.getLocation() != Location.ALTAR_ROOM
			&& !s.isAltarVisitedThisGame() && s.getElementalEnergy() + s.getCatalyticEnergy() == 0;
	}

	// For the experience every rune counts, and whoever leaves after the game has no next one.
	private static boolean tooLateForPoints(Snapshot s, PlannerSettings c)
	{
		return joinedLate(s, c, TOO_LATE_PERCENT) && c.getAltarGoal() == AltarGoal.REWARD_POINTS && !c.isLeaveAfterGame();
	}

	/** Mass, joined too late: with no points to lose the pouches are seen to first, then a portal is the place to wait. */
	private Instruction forTheNextGame(Snapshot s, PlannerSettings c)
	{
		if (s.getLocation() == Location.HUGE_REMAINS)
		{
			return pouchesWantRepair(s) && s.canCastAstralContact() ? repairPouches(s) : goesOutFirst(s, c, PEARL_TRIP_FROM_INSIDE_SECONDS) ? leavePortalForRepair(s, c)
				: Instruction.builder().step(Step.WAIT_FOR_PORTAL).headline("Wait inside for the next game").detail("").urgency(Urgency.INFO).build();
		}
		if (pouchesWantRepair(s) && s.canRepairPouches() && !(s.isPortalOpen() && s.canCastAstralContact()))
		{
			return repairPouches(s);
		}
		if (wantsPearl(s, c) && !s.canRepairPouches())
		{
			return goOutForRepair(s, c);
		}
		if (s.isPortalOpen())
		{
			Instruction prep = graceResupply(s);
			return prep != null ? prep : Instruction.builder().step(Step.ENTER_PORTAL).headline("Enter the portal and wait inside" + direction(s))
				.detail(waitInside(s)).target(Target.PORTAL).urgency(Urgency.HIGH).build();
		}
		if (s.getDepositableRunes() > 0 || !s.getRunesToLock().isEmpty())
		{
			return depositRunes(s);
		}
		if (s.getUnchargedCells() < 10 && s.getFreeSlots() > 0)
		{
			return Instruction.builder().step(Step.PRE_TAKE_CELLS).headline("Collect uncharged cells")
				.detail("").target(Target.UNCHARGED_CELL_TABLE).build();
		}
		return Instruction.builder().step(Step.WAIT_FOR_PORTAL).headline("Wait for the portal")
			.detail("Then wait inside for the next game").urgency(Urgency.INFO).build();
	}

	/** Mass and General: a worn pouch costs essence all through the next game, so the trip for its repair comes before waiting in the portal. */
	private static boolean goesOutFirst(Snapshot s, PlannerSettings c, int secondsNeeded)
	{
		int t = s.getSecondsToStart();
		// Once begun it goes on, though the countdown has come: a start missed by some seconds costs less than a worn pouch all game.
		boolean onTheWay = s.getLastStep() == Step.PRE_FETCH_PEARL && t > walkSeconds(s, Target.ENTRANCE_BARRIER, 0);
		return c.getStrategy() != Strategy.SOLO && !c.isLeaveAfterGame() && wantsPearl(s, c) && !s.canRepairPouches() && (t < 0 || t >= secondsNeeded || onTheWay);
	}

	// Said before it is safe: a walk to the remains or into the portal meanwhile would only have to be made back.
	private static Instruction readyToGoOut(Snapshot s, PlannerSettings c)
	{
		int left = s.getSecondsToRiftClose() >= 0 ? s.getSecondsToRiftClose() : s.getPhase() == GamePhase.ACTIVE && s.getSecondsToClose() >= 0 ? s.getSecondsToClose() + FULL_TO_CLOSE_SECONDS : -1;
		return Instruction.builder().step(Step.WAIT_TO_LEAVE).headline("Get ready to go out for " + repairNeeds(s, c))
			.detail("Wait by the barrier until it is safe to exit" + (left < 0 ? "" : ", in ~" + left + "s") + " - You get your points when the rift closes")
			.target(Target.ENTRANCE_BARRIER).build();
	}

	private static String repairNeeds(Snapshot s, PlannerSettings c)
	{
		return wantsRunes(s, c) ? "Astral Contact runes" : "an abyssal pearl";
	}

	private static Instruction leavePortalForRepair(Snapshot s, PlannerSettings c)
	{
		return Instruction.builder().step(Step.LEAVE_HUGE_REMAINS).headline("Leave through the portal")
			.detail("Then go out for " + repairNeeds(s, c) + ": you have a pouch to repair").target(Target.PORTAL).build();
	}

	private static Instruction goOutForRepair(Snapshot s, PlannerSettings c)
	{
		return fetchRepair(s, c, Target.ENTRANCE_BARRIER, "Go out for an abyssal pearl",
			"Apprentice Cordelia repairs your pouches for one - It comes from the Rewards Guardian, or your bank", "Go out for Astral Contact runes");
	}

	/**
	 * Solo: an overcharged altar shuts within seconds, and one guardian does not last without the other. Neither holds for
	 * the first guardians, made before the creatures come, nor with a talisman, which opens its altar at any time.
	 */
	private static Instruction pressing(Snapshot s, PlannerSettings c, Instruction next)
	{
		if (c.getStrategy() != Strategy.SOLO || next.getUrgency() != Urgency.NORMAL)
		{
			return next;
		}
		boolean run = next.getStep() == Step.GO_TO_ALTAR && next.getAltar() != null && next.getItems().isEmpty()
			&& next.getAltar().getCellTier() == CellTier.OVERCHARGED && s.getChargedCell() == null && s.getUnchargedCells() > 0;
		return run || (next.getStep() == Step.CELL_GUARDIAN && s.isGuardianFallen())
			? next.toBuilder().urgency(Urgency.HIGH).quietInPassing(true).build() : next;
	}

	private static Instruction runTo(Altar altar, boolean forCell)
	{
		String cell = (altar.getCellTier() == CellTier.OVERCHARGED ? "an " : "a ") + altar.getCellTier().getLabel().toLowerCase() + " cell";
		return Instruction.builder().step(Step.GO_TO_ALTAR).target(Target.ALTAR_PORTAL).altar(altar)
			.headline("Run to the " + altar.getLabel().toLowerCase() + " altar" + (forCell ? " for " + cell : "")).build();
	}

	/** "Recharge the barrier, power up, then run to the fire altar" as its first step alone, for when what follows is shown as the next one. */
	public static Instruction oneAtATime(Instruction now)
	{
		if (now.getThen() == null)
		{
			return now;
		}
		List<String> detail = new ArrayList<>();
		for (String part : now.getDetail().split(" - "))
		{
			// What the next step says.
			if (part.endsWith("carry only one"))
			{
				detail.add("You can carry only one charged cell");
			}
			else if (!part.isEmpty() && !part.endsWith(CELL_THERE) && !part.equals(CELL_BEFORE_POWER))
			{
				detail.add(part);
			}
		}
		return now.toBuilder().detail(String.join(" - ", detail))
			.headline(now.getStep() == Step.POWER_UP ? powerUp("").getHeadline() : now.getHeadline().substring(0, now.getHeadline().indexOf(','))).build();
	}

	// The same for what is done on the way to such an altar.
	private static Instruction onTheRun(Instruction next, Altar altar, boolean talisman)
	{
		return altar.getCellTier() == CellTier.OVERCHARGED && !talisman ? next.toBuilder().urgency(Urgency.HIGH).quietInPassing(true).build() : next;
	}

	// The way of repairing that the player does not want is not there for the plan.
	private static Snapshot withRepairChoice(Snapshot s, PlannerSettings c)
	{
		if (c.getPouchRepair() == PouchRepair.PEARLS && s.isContactRunes())
		{
			return s.toBuilder().contactRunes(false).build();
		}
		return c.getPouchRepair() == PouchRepair.ASTRAL_CONTACT
			? s.toBuilder().abyssalPearl(false).abyssalPearls(0).pearlSpent(false).build() : s;
	}

	/**
	 * Solo: the step after the current one, or null when it is not certain enough to say. What turns
	 * out different looks like a change of mind.
	 */
	@Nullable
	public Instruction next(Snapshot s, PlannerSettings c, Instruction now)
	{
		Snapshot after = c.getStrategy() == Strategy.SOLO ? StepOutcome.of(s, now) : null;
		Instruction next = after == null ? null : plan(after, c);
		// What a weak cell fetched in the middle of a game is for may have changed by the time it is in hand.
		boolean settingUp = after != null && StepOutcome.settingUp(after);
		if (next == null || !(CERTAIN_ENOUGH.contains(next.getStep()) || (settingUp && AFTER_SETUP.contains(next.getStep())))
			|| (!settingUp && now.getStep() == Step.PRE_TAKE_WEAK_CELL && (next.getStep() == Step.CELL_GUARDIAN || next.getStep() == Step.CELL_BARRIER_RECHARGE)))
		{
			return null;
		}
		for (Snapshot other : StepOutcome.variations(after))
		{
			Instruction then = plan(other, c);
			if (then.getStep() != next.getStep() || then.getTarget() != next.getTarget() || !Objects.equals(then.getLocation(), next.getLocation()))
			{
				return null;
			}
		}
		// Without the seconds, which run on until then.
		return next.getStep() == Step.MINE_FRAGMENTS ? next.toBuilder().headline("Mine until the altars are about to open").build() : next;
	}

	private static String makeGuardian(CellTier tier, Alignment alignment)
	{
		return "Make " + (tier == CellTier.OVERCHARGED ? "an " : "a ") + tier.getLabel().toLowerCase() + " " + alignment.getLabel().toLowerCase() + " guardian";
	}

	private static boolean leaves(Snapshot s, PlannerSettings c)
	{
		return c.isLeaveAfterGame() && s.isPlayedGame() && s.getLocation() == Location.TEMPLE;
	}

	// The points are credited when the rift closes, and lost to a player who is gone by then.
	private static boolean safeToLeave(Snapshot s)
	{
		return s.getPhase() != GamePhase.ACTIVE && (s.getPhase() != GamePhase.CLOSING || s.isPointsCredited() || s.isGameLost());
	}

	private Instruction leaveGame(Snapshot s, PlannerSettings c)
	{
		if (s.getDepositableRunes() > 0)
		{
			return depositRunes(s);
		}
		return safeToLeave(s)
			? Instruction.builder().step(Step.LEAVE_GAME).headline("Safe to exit now")
				.detail("Leave through the barrier").target(Target.ENTRANCE_BARRIER).build()
			: Instruction.builder().step(Step.WAIT_TO_LEAVE).headline("Wait by the barrier, not safe to exit yet")
				.detail("You get your points when the rift closes").target(Target.ENTRANCE_BARRIER).urgency(Urgency.HIGH).build();
	}

	// A pouch that holds less from the middle of a game on costs more than a repair before it.
	private static Instruction withPouchWarning(Snapshot s, PlannerSettings c, Instruction next)
	{
		// With the spell alone wanted, nothing else is said of a pouch already worn while it cannot be cast.
		boolean contactOnly = c.getPouchRepair() == PouchRepair.ASTRAL_CONTACT;
		List<String> worn = new ArrayList<>();
		for (PouchState pouch : s.getPouches())
		{
			if (contactOnly && pouch.isDegraded())
			{
				worn.add(pouch.getType().name().toLowerCase(Locale.ROOT));
			}
		}
		List<String> pouches = worn.isEmpty() ? s.getPouchesWearing() : worn;
		if (pouches.isEmpty() || next.getStep() == Step.PRE_REPAIR_POUCHES || next.getStep() == Step.PRE_FETCH_PEARL || next.getStep() == Step.WAIT_TO_LEAVE
			// Sent into the portal, or in there already, the repair waits for the game after: the start in there is worth more.
			|| next.getStep() == Step.ENTER_PORTAL || s.getLocation() == Location.HUGE_REMAINS)
		{
			return next;
		}
		boolean one = pouches.size() == 1;
		String warning = "Your " + names(pouches) + (one ? " pouch is" : " pouches are") + (worn.isEmpty() ? " nearly" : "") + " worn: repair " + (one ? "it" : "them") + " before the game if you can"
			+ (s.canCastAstralContact() ? ", with Astral Contact" : contactOnly ? ". Astral Contact needs " + String.join(" and ", s.missingForAstralContact()) : s.isAbyssalPearl() ? ", at Apprentice Cordelia"
			: wantsRunes(s, c) ? ". Astral Contact takes an astral, a cosmic and two air runes, Apprentice Cordelia an abyssal pearl" : ". Apprentice Cordelia takes an abyssal pearl for it");
		return next.toBuilder().detail(next.getDetail().isEmpty() ? warning : next.getDetail() + " - " + warning).build();
	}

	// Unknown times count as reachable, and a walk under way is given a little more, as both are rounded to seconds.
	private static boolean portalReachable(Snapshot s)
	{
		int left = s.getPortalSecondsRemaining();
		int walk = walkSeconds(s, Target.PORTAL, 0);
		return left < 0 || (s.getLastStep() == Step.ENTER_PORTAL ? walk <= left + 2 : walk + 1 <= left);
	}

	private static Instruction repairPouches(Snapshot s)
	{
		boolean contact = s.canCastAstralContact();
		return Instruction.builder().step(Step.PRE_REPAIR_POUCHES).headline("Repair your pouches")
			.detail(contact ? "Cast Astral Contact and choose the Dark Mage" : "Right-click Apprentice Cordelia and choose Repair")
			.target(contact ? Target.NONE : Target.APPRENTICE_CORDELIA).items(degradedPouches(s)).spell(contact ? Spell.ASTRAL_CONTACT : null).build();
	}

	/** Worn, or about to be: both ways of repairing also take a pouch that does not show it yet, which else holds less from the middle of the game on. */
	private static boolean pouchesWantRepair(Snapshot s)
	{
		return s.anyPouchDegraded() || !s.getPouchesWearing().isEmpty();
	}

	// Also before the pouch is worn: nearly worn, it holds less from the middle of the next game on.
	private static boolean wantsPearl(Snapshot s, PlannerSettings c)
	{
		return pouchesWantRepair(s) && canFetchRepair(s, c);
	}

	// Astral Contact for want of its runes alone: those are fetched as easily as a pearl.
	private static boolean wantsRunes(Snapshot s, PlannerSettings c)
	{
		return c.getPouchRepair() != PouchRepair.PEARLS && s.knowsAstralContact() && !s.isContactRunes();
	}

	// Once out and back in with nothing for it, the player has none.
	private static boolean canFetchRepair(Snapshot s, PlannerSettings c)
	{
		return !s.isNoPearlToFetch() && (c.getPouchRepair() != PouchRepair.ASTRAL_CONTACT || wantsRunes(s, c));
	}

	private static Instruction fetchRepair(Snapshot s, PlannerSettings c, Target target, String pearl, String pearlDetail, String runes)
	{
		boolean spell = wantsRunes(s, c);
		return Instruction.builder().step(Step.PRE_FETCH_PEARL).headline(spell ? runes : pearl)
			.detail(spell ? "An astral, a cosmic and two air runes, from your bank" + (c.getPouchRepair() == PouchRepair.ASTRAL_CONTACT ? "" : " - Or an abyssal pearl for Apprentice Cordelia")
				: pearlDetail)
			.target(target).items(degradedPouches(s)).build();
	}

	// Said before going in, so that nobody stays out for it.
	private static String waitInside(Snapshot s)
	{
		return "Wait inside for the next game" + (pouchesWantRepair(s) && s.canCastAstralContact() ? " - Repair your pouches in there, with Astral Contact" : "");
	}

	private static boolean besideCordelia(Snapshot s)
	{
		return walkSeconds(s, Target.APPRENTICE_CORDELIA, 99) <= (s.getLastStep() == Step.PRE_REPAIR_POUCHES ? 8 : 5);
	}

	/**
	 * In a game under way with nothing in hand the repair costs only its few seconds: between two loads for a pouch that holds
	 * less already, and for one nearly worn only before the first, as at high levels every load makes it that.
	 */
	private static boolean repairsEmptyHanded(Snapshot s)
	{
		// A portal about to open is still open after it; one already open has to be reached in time.
		boolean repairing = s.getLastStep() == Step.PRE_REPAIR_POUCHES;
		int left = (s.getPortalSecondsRemaining() < 0 && repairing ? PORTAL_OPEN_SECONDS : s.getPortalSecondsRemaining()) + (repairing ? 4 : 0);
		return ((pearlForWornPouch(s) && !s.isAltarVisitedThisGame()) || (s.anyPouchDegraded() && s.isAbyssalPearl())) && besideCordelia(s)
			&& (!s.isPortalOpen() || errandFits(s, Target.APPRENTICE_CORDELIA, 15, REPAIR_SECONDS, left))
			&& s.getFragments() == 0 && s.essenceTotal() == 0 && !s.hasStones() && s.getChargedCell() == null
			&& (s.getSecondsToClose() < 0 || s.getSecondsToClose() >= REPAIR_BEFORE_CLOSE_SECONDS);
	}

	private static boolean pearlForWornPouch(Snapshot s)
	{
		return s.isAbyssalPearl() && !s.getPouchesWearing().isEmpty();
	}

	/**
	 * Solo: whoever comes in with a single pearl is there for the repair, also of pouches not worn yet. After it the time for
	 * the setup is short. On an empty world the countdown stops when the player leaves, and starts over on the way back in.
	 */
	@Nullable
	private static Instruction soloPearl(Snapshot s, int toStart)
	{
		// Whoever can cast Astral Contact has no need of it.
		boolean forRepair = !s.canCastAstralContact() && (s.getAbyssalPearls() == 1 || (s.getAbyssalPearls() > 1 && !s.getPouchesWearing().isEmpty()));
		if (forRepair && !s.getPouches().isEmpty() && (toStart < 0 || toStart >= PEARL_REPAIR_SECONDS || s.getLastStep() == Step.PRE_REPAIR_POUCHES))
		{
			return Instruction.builder().step(Step.PRE_REPAIR_POUCHES).headline("Repair your pouches")
				.detail("Right-click Apprentice Cordelia and choose Repair").target(Target.APPRENTICE_CORDELIA).build();
		}
		if (s.isPearlSpent() && !s.hasStones() && (toStart < 0 || toStart > walkSeconds(s, Target.ENTRANCE_BARRIER, 5) + 1))
		{
			return Instruction.builder().step(Step.LEAVE_GAME).headline("Go out to reset the timer")
				.detail("With nobody inside, the countdown starts over when you come back in").target(Target.ENTRANCE_BARRIER).build();
		}
		return null;
	}

	/** Solo is won behind its guardians, and none is made without a chisel. */
	public static boolean lacksChisel(Snapshot s, PlannerSettings c)
	{
		return c.getStrategy() == Strategy.SOLO && !s.isChisel() && c.getDesiredGuardians() > 0;
	}

	private static Instruction takeChisel(Snapshot s)
	{
		return Instruction.builder().step(Step.TAKE_CHISEL).headline("Take a chisel from the weak cell table")
			.detail((s.getFreeSlots() > 0 ? "" : "Make room for it - ") + "Right-click the weak cells and choose Take-chisel - Without one you cannot make guardians, and solo is lost without them")
			.how("Right-click: Take-chisel").target(Target.WEAK_CELL_TABLE).urgency(Urgency.HIGH).build();
	}

	private Instruction lobby(Snapshot s, PlannerSettings c)
	{
		if (pouchesWantRepair(s) && s.canCastAstralContact())
		{
			return repairPouches(s);
		}
		// The bank chest is at hand, so a pouch only nearly worn is reason enough, unless the game is about to start.
		boolean time = s.anyPouchDegraded() || s.getSecondsToStart() < 0 || s.getSecondsToStart() >= PEARL_TRIP_SECONDS || s.getLastStep() == Step.PRE_FETCH_PEARL;
		if (wantsPearl(s, c) && time && !s.isAbyssalPearl())
		{
			return fetchRepair(s, c, Target.BANK_CHEST, "Get an abyssal pearl for your pouches",
				"Search the Rewards Guardian, or look in your bank - Apprentice Cordelia, inside, takes one for a repair (25 the first time)",
				"Get runes for Astral Contact");
		}
		if (!s.getRunesToLock().isEmpty())
		{
			// Outside there is time for it, and the bank chest is at hand.
			return Instruction.builder().step(Step.LOCK_RUNES).headline("Lock your " + names(s.getRunesToLock().values()) + " runes at the bank")
				.detail("Open the bank chest - Then right-click the runes in your inventory and choose Lock-slot")
				.how("Open the bank, then right-click the runes")
				.target(Target.BANK_CHEST).lock(s.getRunesToLock().keySet()).build();
		}
		String detail;
		switch (s.getPhase())
		{
			case ACTIVE:
			case CLOSING:
				detail = "A game is in progress";
				break;
			case COUNTDOWN:
				detail = "Starting soon";
				break;
			default:
				detail = "";
				break;
		}
		if (s.getDepositableRunes() > 0 && !s.getRunesToDeposit().isEmpty())
		{
			String unlocked = "Your " + names(s.getRunesToDeposit()) + " runes are not locked: the deposit pool will take them";
			detail = detail.isEmpty() ? unlocked : detail + " - " + unlocked;
		}
		if (s.anyPouchDegraded() && s.isAbyssalPearl())
		{
			String repair = "Once inside, have Apprentice Cordelia repair your pouches first";
			detail = detail.isEmpty() ? repair : detail + " - " + repair;
		}
		if (lacksChisel(s, c))
		{
			String chisel = "Solo needs a chisel, to make guardians: bring one, or take one from the weak cell table inside";
			detail = detail.isEmpty() ? chisel : detail + " - " + chisel;
		}
		return Instruction.builder().step(Step.IDLE_LOBBY).headline("Waiting for the next game")
			.detail(detail).urgency(Urgency.INFO).build();
	}

	private Instruction preGame(Snapshot s, PlannerSettings c)
	{
		int t = s.getSecondsToStart();
		String when = "";
		if (s.getLocation() == Location.ALTAR_ROOM)
		{
			return Instruction.builder().step(Step.LEAVE_ALTAR).headline("Leave the altar")
				.detail(when).target(Target.ALTAR_EXIT).build();
		}
		// Solo: the barrier and the first guardian are made before the game, which is worth more than a load at its start.
		boolean solo = c.getStrategy() == Strategy.SOLO;
		if (s.getLocation() == Location.HUGE_REMAINS)
		{
			if ((solo || c.isLeaveAfterGame()) && (!s.hasStones() || s.isGameLost()))
			{
				return Instruction.builder().step(Step.LEAVE_HUGE_REMAINS).headline("Leave through the portal")
					.detail(c.isLeaveAfterGame() ? "" : "Set up your barrier and guardian for the next game").target(Target.PORTAL).build();
			}
			// Through the grace portal: fill up for the next round, then wait where you are.
			return inHugeRemains(s, c, true);
		}
		if (s.isPortalOpen() && !solo && !c.isLeaveAfterGame() && !goesOutFirst(s, c, PEARL_TRIP_SECONDS))
		{
			// A portal between rounds: only what fits before it closes, then wait inside.
			Instruction prep = graceResupply(s);
			if (prep != null)
			{
				return prep;
			}
			return Instruction.builder().step(Step.ENTER_PORTAL).headline("Enter the portal and wait inside" + direction(s))
				.detail(waitInside(s)).target(Target.PORTAL).urgency(Urgency.HIGH).build();
		}
		// With nothing to deposit yet, runes to keep are locked while there is time, for the deposits to come.
		boolean timeToLock = t < 0 || t >= (s.getLastStep() == Step.DEPOSIT_RUNES ? LOCK_RUNES_SECONDS / 2 : LOCK_RUNES_SECONDS);
		// Without a slot for it, the runes and the cell in hand go first.
		boolean room = s.getFreeSlots() > 0 || (s.getDepositableRunes() == 0 && (s.getChargedCell() == null || spendCellBeforeGame(s, c, when) == null));
		if (lacksChisel(s, c) && room && s.getPhase() != GamePhase.ACTIVE && s.isWeakCellTablePresent()
			&& (t < 0 || t >= CHISEL_BEFORE_START_SECONDS || s.getLastStep() == Step.TAKE_CHISEL))
		{
			return takeChisel(s);
		}
		// The pouches first: the runes can go in the pool at any time, and a pouch that holds less costs essence on every trip.
		if (s.anyPouchDegraded() && s.canRepairPouches())
		{
			return repairPouches(s);
		}
		// Nor is one only nearly worn left for the middle of the next game. Solo needs the last seconds before it for the setup.
		if (s.getPhase() != GamePhase.ACTIVE && pouchesWantRepair(s) && (solo
			? s.canCastAstralContact() && (s.getPhase() != GamePhase.CLOSING || safeToLeave(s)) && (t < 0 || t >= PEARL_REPAIR_SECONDS || s.getLastStep() == Step.PRE_REPAIR_POUCHES)
			: s.canRepairPouches()))
		{
			return repairPouches(s);
		}
		if (solo && s.getPhase() != GamePhase.ACTIVE && s.getPhase() != GamePhase.CLOSING)
		{
			Instruction pearl = soloPearl(s, t);
			if (pearl != null)
			{
				return pearl;
			}
		}
		// With what it takes in hand the repair only waits for the setup, or for the rifts to shut.
		boolean goOut = wantsPearl(s, c) && !s.canRepairPouches();
		if (goOut && safeToLeave(s) && (t < 0 || t >= PEARL_TRIP_SECONDS || goesOutFirst(s, c, PEARL_TRIP_SECONDS)))
		{
			return goOutForRepair(s, c);
		}
		if (s.getDepositableRunes() > 0 || (!s.getRunesToLock().isEmpty() && timeToLock))
		{
			return depositRunes(s);
		}
		if (goOut && (s.getPhase() == GamePhase.CLOSING || (s.getPhase() == GamePhase.ACTIVE && s.getChargedCell() == null && goesOutFirst(s, c, PEARL_TRIP_SECONDS))))
		{
			return readyToGoOut(s, c);
		}
		// Both tables are on the way in, the weak cells first: taken in that order there is no step back.
		Integer weak = s.getTravelTicks().get(Target.WEAK_CELL_TABLE), uncharged = s.getTravelTicks().get(Target.UNCHARGED_CELL_TABLE);
		boolean weakFirst = c.buildsBeforeGame() && s.getChargedCell() == null && s.isWeakCellTablePresent() && s.getFreeSlots() > 1
			&& weak != null && uncharged != null && weak < uncharged && (t < 0 || t > POSITION_SECONDS);
		boolean roundOn = s.getPhase() == GamePhase.ACTIVE;
		// With a load in hand there may be no slot for a cell.
		boolean slot = !roundOn || s.getFreeSlots() > 0;
		String cellDetail = s.getFreeSlots() > 0 ? when : "Make room for it first" + (s.getEssence() > 0 ? ": essence you have now is gone when the game starts" : "");
		if (s.getUnchargedCells() < 10 && !weakFirst && (slot || s.getUnchargedCells() > 0))
		{
			return Instruction.builder().step(Step.PRE_TAKE_CELLS).headline("Collect uncharged cells")
				.detail(s.getUnchargedCells() > 0 ? when : cellDetail).target(Target.UNCHARGED_CELL_TABLE).build();
		}
		// In the final seconds stop collecting or spending a cell and head to the remains.
		// Solo finishes its barriers and guardian first, into the round if need be.
		boolean positioning = t >= 0 && t <= POSITION_SECONDS && !soloSetupLeft(s, c);
		boolean cellReachable = t < 0 || t >= 15 || walkSeconds(s, Target.WEAK_CELL_TABLE, 0) <= t || soloSetupLeft(s, c);
		// While the game goes on a cell still gives its energy.
		if ((c.buildsBeforeGame() || roundOn) && slot && !positioning && s.getChargedCell() == null && s.isWeakCellTablePresent() && cellReachable)
		{
			return Instruction.builder().step(Step.PRE_TAKE_WEAK_CELL).headline("Collect a weak cell")
				.detail(cellDetail).target(Target.WEAK_CELL_TABLE).build();
		}
		if (!positioning && s.getChargedCell() != null && (c.buildsBeforeGame() || roundOn))
		{
			Instruction spend = spendCellBeforeGame(s, c, when);
			if (spend != null)
			{
				return spend;
			}
		}
		// Use the opening target when positioning, not the current top-up size.
		Target remains = miningTarget(s, solo ? SOLO_OPENING_FRAGMENTS : c.getOpeningFragmentTarget());
		return Instruction.builder().step(Step.PRE_POSITION)
			.headline(solo ? "Get ready to mine until the altars open"
				: positioning ? "Get ready to mine" : "Wait by the " + (remains == Target.LARGE_REMAINS ? "large remains" : "remains"))
			.detail(when).target(remains).urgency(Urgency.INFO).build();
	}

	@Nullable
	private Instruction spendCellBeforeGame(Snapshot s, PlannerSettings c, String when)
	{
		Set<Integer> cell = ImmutableSet.of(s.getChargedCell().getCellItemId());
		if (c.getStrategy() == Strategy.SOLO)
		{
			BarrierState made = s.getChargedCell() == CellTier.WEAK ? soloNewBarrier(s, c) : null;
			if (made != null)
			{
				return Instruction.builder().step(Step.CELL_BARRIER_RECHARGE).headline("Add a second weak cell to the barrier")
					.detail("60% health instead of 40%, to last until your first good cell")
					.target(Target.CELL_TILE).location(made.getLocation()).items(cell).build();
			}
			// The centre barrier first: it draws the creatures, and losing it loses the game.
			if (soloTile(s) == null && s.getGuardiansActive() == 0 && s.isChisel())
			{
				// Without the death and blood altars most of the energy will be elemental, from the fire altar.
				boolean catalytic = AltarChooser.unusableReason(Altar.DEATH, s) != null && AltarChooser.unusableReason(Altar.BLOOD, s) != null;
				return Instruction.builder().step(Step.PRE_BUILD_GUARDIAN).headline("Make a weak " + (catalytic ? "catalytic" : "elemental") + " guardian")
					.detail("Use the cell on the " + (catalytic ? "west" : "east") + " essence pile")
					.target(catalytic ? Target.ESSENCE_PILE_CATALYTIC : Target.ESSENCE_PILE_ELEMENTAL).items(cell).build();
			}
			WorldPoint tile = soloTile(s);
			// A cell left from the last trip is lost with the round: in the closing window a
			// guardian is what the wiki suggests for it, once the barrier stands.
			boolean closing = s.getPhase() == GamePhase.CLOSING || s.getPhase() == GamePhase.ENDED;
			if (closing && tile == null && s.getGuardiansActive() < s.getGuardiansMax() && s.isChisel())
			{
				Alignment alignment = shortAlignment(s, c);
				return Instruction.builder().step(Step.PRE_BUILD_GUARDIAN)
					.headline(makeGuardian(s.getChargedCell(), alignment))
					.detail("Use the cell on the essence pile")
					.target(pileFor(alignment)).items(cell).build();
			}
			if (tile != null)
			{
				String noChisel = !s.isChisel() && s.getGuardiansActive() == 0 && c.getDesiredGuardians() > 0 ? NO_CHISEL : "";
				return Instruction.builder().step(Step.PRE_BUILD_BARRIER).headline("Build the centre barrier")
					.detail("Between the fire and blood portals" + (noChisel.isEmpty() ? "" : " - " + noChisel))
					.target(Target.CELL_TILE).location(tile).items(cell).build();
			}
			WorldPoint right = weakRightTile(s, c, s.getChargedCell());
			if (right != null)
			{
				// Placed from its east side, the new barrier pushes the player through, towards the shortcut to the large remains.
				boolean shortcut = miningTarget(s, SOLO_OPENING_FRAGMENTS) == Target.LARGE_REMAINS;
				return Instruction.builder().step(Step.PRE_BUILD_BARRIER).headline("Build a weak barrier on the far right")
					.detail(shortcut ? "From the tile east of it, it pushes you towards the shortcut - " + KEEP_WEAK : KEEP_WEAK)
					.target(Target.CELL_TILE).location(right).standAt(shortcut ? right.dx(1) : null).items(cell).build();
			}
			return null;
		}
		if (!s.getEmptyTiles().isEmpty())
		{
			return Instruction.builder().step(Step.PRE_BUILD_BARRIER).headline("Build a barrier")
				.detail(when)
				.target(Target.CELL_TILE).location(emptyTile(s)).items(cell).build();
		}
		if (s.getGuardiansActive() < Math.max(c.getDesiredGuardians(), s.getGuardiansMax()) && s.isChisel()
			&& s.getGuardiansActive() < s.getGuardiansMax())
		{
			Alignment alignment = shortAlignment(s, c);
			return Instruction.builder().step(Step.PRE_BUILD_GUARDIAN)
				.headline("Make a weak " + alignment.getLabel().toLowerCase() + " guardian")
				.detail("Use the cell on the essence pile")
				.target(pileFor(alignment)).items(cell).build();
		}
		return null;
	}

	private Instruction ended(Snapshot s, PlannerSettings c)
	{
		if (s.isGameLost())
		{
			// Neither stones nor a cell are worth anything now.
			return leaves(s, c) ? leaveGame(s, c) : withPouchWarning(s, c, preGame(s, c));
		}
		// Fully charged, but the rift is still open: a load in an altar is crafted and handed in if there is time.
		if (s.getLocation() == Location.ALTAR_ROOM && s.getAltarRoom() != null && s.essenceTotal() > 0
			// The walk to the altar and two ticks for it, one more with the pouches still to be emptied.
			&& s.getSecondsToRiftClose() >= outAndHandInSeconds(s.getAltarRoom(), (s.getAltarDistance() + 1) / 2 + (s.getEssence() > 0 ? 2 : 3)))
		{
			Instruction craft = inAltar(s, c);
			if (craft.getStep() == Step.CRAFT_RUNES)
			{
				return craft.toBuilder().detail("Then hand in your stones: the rift closes in ~" + s.getSecondsToRiftClose() + "s").urgency(Urgency.HIGH).build();
			}
		}
		// A walk to an altar under way goes on if the stones can still be handed in.
		if (s.getLocation() == Location.TEMPLE && s.getLastStep() == Step.GO_TO_ALTAR && s.essenceTotal() > 0 && !s.hasStones() && s.getSecondsToRiftClose() >= 0)
		{
			AltarChoice choice = AltarChooser.choose(s, c);
			if (choice != null && !backBeforeClose(s, choice))
			{
				// The other one may be nearer.
				choice = AltarChooser.choose(s.toBuilder().lastStep(null).build(), c);
			}
			if (choice != null && backBeforeClose(s, choice))
			{
				return goToAltar(s, choice, "The rift closes in ~" + s.getSecondsToRiftClose() + "s");
			}
		}
		if (s.hasStones() && s.getLocation() == Location.ALTAR_ROOM && s.getAltarRoom() != null && s.getSecondsToRiftClose() >= outAndHandInSeconds(s.getAltarRoom(), 0) - 2)
		{
			return Instruction.builder().step(Step.LEAVE_ALTAR).headline("Leave now and hand in your stones")
				.detail("The rift closes in ~" + s.getSecondsToRiftClose() + "s").target(Target.ALTAR_EXIT).urgency(Urgency.HIGH).build();
		}
		// Before a portal still open too: in there they are lost. Once the rift has closed the Great Guardian takes no more.
		if (s.hasStones() && !s.isPointsCredited() && s.getLocation() == Location.TEMPLE && !(leaves(s, c) && s.getPhase() == GamePhase.ENDED))
		{
			return Instruction.builder().step(Step.POWER_UP).headline("Hand in your stones now")
				.detail("The rift is closing").target(Target.GREAT_GUARDIAN).items(STONE_ITEMS).urgency(Urgency.HIGH).build();
		}
		Instruction last = c.getStrategy() == Strategy.SOLO ? soloLastCell(s, c) : lastCell(s, c);
		if (last == null && leaves(s, c))
		{
			return leaveGame(s, c);
		}
		return last != null ? last : withPouchWarning(s, c, preGame(s, c));
	}

	private static boolean backBeforeClose(Snapshot s, AltarChoice choice)
	{
		return altarWalkSeconds(s, choice) + (int) Math.round((choice.getAltar().getInsideTicks() + HAND_IN_TICKS) * 0.6) <= s.getSecondsToRiftClose();
	}

	// The way out is a little under half the time inside, as recorded for each altar.
	private static int outAndHandInSeconds(Altar altar, int ticksBefore)
	{
		return (int) Math.round((ticksBefore + (altar.getInsideTicks() - 1) / 2 + HAND_IN_TICKS) * 0.6);
	}

	/** Before the runes are deposited and the rest is made ready: a cell gives its energy until the rift closes. */
	@Nullable
	private Instruction lastCell(Snapshot s, PlannerSettings c)
	{
		if (s.getChargedCell() == null || s.getLocation() != Location.TEMPLE || s.isCellEnergyCapped() || s.energyCapped())
		{
			return null;
		}
		Instruction place = cellPlan(s, c);
		if (place == null)
		{
			return null;
		}
		return portalBeforeCell(s, place) || cellWalkSeconds(s, place) + 1 > s.getSecondsToRiftClose() ? null
			: place.toBuilder().detail("For its energy, before the rift closes").urgency(Urgency.HIGH).build();
	}

	// A portal still open is worth more than the cell: there must be time for both. On the way to it the player is not turned round.
	private static boolean portalBeforeCell(Snapshot s, Instruction place)
	{
		return s.isPortalOpen() && s.getPortalSecondsRemaining() < 2 * cellWalkSeconds(s, place) + walkSeconds(s, Target.PORTAL, 10)
			+ (s.getLastStep() == Step.ENTER_PORTAL ? 8 : 3);
	}

	private static int cellWalkSeconds(Snapshot s, Instruction place)
	{
		Integer tiles = place.getLocation() == null ? null : s.getBarrierTicks().get(place.getLocation());
		return tiles == null ? walkSeconds(s, place.getTarget(), 5) : (int) Math.round(tiles / 2.0 * 0.6);
	}

	/**
	 * Solo: a game is won with the last stones, but the rift takes some 19 s more to close, and a
	 * cell still gives its energy until then.
	 */
	@Nullable
	private Instruction soloLastCell(Snapshot s, PlannerSettings c)
	{
		CellTier tier = s.getChargedCell();
		if (c.getStrategy() != Strategy.SOLO || tier == null || s.getLocation() != Location.TEMPLE || s.isCellEnergyCapped() || s.energyCapped()
			|| s.getMaxPower() <= 0 || s.getPower() < s.getMaxPower())
		{
			return null;
		}
		Instruction.InstructionBuilder place = Instruction.builder().items(ImmutableSet.of(tier.getCellItemId())).urgency(Urgency.HIGH)
			.detail("For its energy, before the rift closes");
		// An empty tile gives the most, for any cell, then a guardian.
		if (!s.getEmptyTiles().isEmpty())
		{
			return place.step(Step.CELL_BARRIER_BUILD).headline("Use your cell on an empty tile").target(Target.CELL_TILE).location(emptyTile(s)).build();
		}
		if (s.isChisel() && s.getGuardiansActive() < s.getGuardiansMax())
		{
			return place.step(Step.CELL_GUARDIAN).headline("Use your cell on the essence pile").target(pileFor(shortAlignment(s, c))).build();
		}
		BarrierState barrier = soloBarrier(s, c);
		return barrier == null ? null
			: place.step(Step.CELL_BARRIER_RECHARGE).headline("Use your cell on the barrier").target(Target.CELL_TILE).location(barrier.getLocation()).build();
	}

	private Instruction active(Snapshot s, PlannerSettings c)
	{
		if (s.getLocation() == Location.ALTAR_ROOM)
		{
			return inAltar(s, c);
		}
		if (s.getLocation() == Location.HUGE_REMAINS)
		{
			return inHugeRemains(s, c, false);
		}

		// The winning stones count before the power shows them, and with that the game as won.
		Instruction won = s.hasStones() ? null : soloLastCell(s, c);
		if (won != null)
		{
			return won;
		}
		// A game that starts during the repair, or just before it: the altars are two minutes off, and the pouches are for the whole game.
		boolean contactBegun = s.getLastStep() == Step.PRE_REPAIR_POUCHES && s.canCastAstralContact() && pouchesWantRepair(s);
		if ((contactBegun || (s.anyPouchDegraded() && s.canRepairPouches())) && s.getSecondsSinceStart() >= 0 && s.getSecondsSinceStart() < REPAIR_AFTER_START_SECONDS
			&& (c.getStrategy() != Strategy.SOLO || s.getLastStep() == Step.PRE_REPAIR_POUCHES))
		{
			return repairPouches(s);
		}
		if (c.getStrategy() != Strategy.SOLO && pearlForWornPouch(s) && !pastOpening(s) && s.getSecondsSinceStart() >= 0
			&& (s.getSecondsSinceStart() < REPAIR_AFTER_START_SECONDS || (s.getSecondsSinceStart() < REPAIR_JOINED_LATE_SECONDS
			&& besideCordelia(s))))
		{
			return repairPouches(s);
		}
		if (c.getStrategy() != Strategy.SOLO && repairsEmptyHanded(s))
		{
			return repairPouches(s);
		}
		Instruction setup = soloSetup(s, c);
		if (setup != null)
		{
			return setup;
		}
		Instruction rescue = soloRescue(s, c);
		if (rescue != null)
		{
			return rescue;
		}

		// Run grace-portal preparation before the portal instruction while there is time. The
		// portal comes before a broken tile: it is open for 26 s, the tile keeps.
		if (s.isPortalOpen() && !soloSkipsPortal(s, c))
		{
			int close = s.getSecondsToClose();
			int left = s.getPortalSecondsRemaining();
			if (graceTime(s, c) && !lastLoadFits(s, c))
			{
				// Cells are lost on the way out, so none are fetched for it.
				boolean goesOut = goesOutFirst(s, c, PEARL_TRIP_SECONDS);
				Instruction prep = goesOut ? null : graceResupply(s);
				if (prep != null)
				{
					return prep;
				}
				if (s.hasStones() && !s.energyCapped())
				{
					return powerUp("The rift closes soon");
				}
				Instruction cell = s.getChargedCell() == null || s.isCellEnergyCapped() || s.energyCapped() ? null : cellPlan(s, c);
				if (cell != null && !portalBeforeCell(s, cell))
				{
					return cell;
				}
				if (goesOut)
				{
					return s.getDepositableRunes() > 0 ? depositRunes(s) : readyToGoOut(s, c);
				}
				return Instruction.builder().step(Step.ENTER_PORTAL).headline("Enter the portal and wait inside" + direction(s))
					.detail(waitInside(s))
					.target(Target.PORTAL).urgency(Urgency.HIGH).build();
			}
			if (s.capacity() >= c.getPortalMinCapacity() && !energyDone(s, c) && !(graceTime(s, c) && lastLoadFits(s, c)))
			{
				String leftText = left >= 0 ? left + "s left" : "";
				AltarChoice first = altarBeforePortal(s, c, left);
				if (first != null)
				{
					return goToAltar(s, first, first.getReason() + " - Then the portal, " + leftText);
				}
				if (c.getStrategy() == Strategy.MASS && poolOnTheWay(s))
				{
					return depositRunes(s).toBuilder().headline("Deposit your runes, then enter the portal").urgency(Urgency.HIGH).build();
				}
				return Instruction.builder().step(Step.ENTER_PORTAL).headline("Enter the portal" + direction(s))
					.detail(leftText).target(Target.PORTAL).urgency(Urgency.HIGH).build();
			}
		}

		boolean solo = c.getStrategy() == Strategy.SOLO;
		boolean holding = s.hasStones() && (solo ? soloHoldsStones(s, c) : shouldHoldStones(s, c));
		// Mass: with a crowd at the barriers, a walk to an altar is not broken off for a tile.
		if (!s.getBrokenTiles().isEmpty() && !(c.getStrategy() == Strategy.MASS && s.getLastStep() == Step.GO_TO_ALTAR))
		{
			// The tile chosen is kept while it is broken, so the walk does not change its mind.
			WorldPoint tile = s.getChosenTile() != null && s.getBrokenTiles().contains(s.getChosenTile())
				? s.getChosenTile() : nearest(s.getBrokenTiles(), s.getPlayerLocation());
			Instruction repair = repairTile(s, tile);
			if (repair != null && (repair.getStep() == Step.REPAIR_TILE || !s.hasStones() || (solo && holding)))
			{
				return repair;
			}
		}

		boolean later = !holding && soloHandsInLater(s, c);
		// Apply hold-stones as a modifier so it does not block subsequent instructions.
		if (s.hasStones() && !holding && !later)
		{
			// Solo: the defence first, then the creatures the power brings.
			Instruction first = solo && s.getChargedCell() != null && !soloCrosses(s) ? cellPlan(s, c) : null;
			if (first != null || !solo)
			{
				return first != null ? first : powerUp("");
			}
			Instruction after = afterStones(s, c);
			Altar altar = after.getStep() == Step.GO_TO_ALTAR ? after.getAltar() : null;
			int left = s.getAltarSecondsRemaining();
			boolean talisman = altar != null && AltarChooser.byTalisman(altar, s);
			if (altar == null || (!talisman && left >= 0 && left <= walkSeconds(s, altar)
				+ (altar.getCellTier() == CellTier.OVERCHARGED ? SOLO_DASH_SECONDS + 1 : SOLO_HAND_IN_SECONDS)))
			{
				// Nor is one named that is closed by then.
				return powerUp("");
			}
			// Without the altar it looks like something that can wait, and that one closes meanwhile.
			return onTheRun(powerUp((soloWinsWithEssence(s, c) ? "Your load wins the game" : after.getAltar().getCellTier().getLabel() + CELL_THERE)
				+ (talisman ? keepTalisman(after.getAltar()) : "")).toBuilder()
				.headline("Power up, then run to the " + after.getAltar().getLabel().toLowerCase() + " altar").then(runTo(altar, !soloWinsWithEssence(s, c) && s.getChargedCell() == null && s.getUnchargedCells() > 0)).build(), altar, talisman);
		}
		Instruction next = withCells(s, c, withoutMining(s, c, afterStones(s, c)));
		if (soloTopsUpBarrier(s, c, next))
		{
			next = takeWeakCell(s, "For your barrier: it is low, and no better cell can be had", Urgency.NORMAL);
		}
		else if (soloTakesWeakAlong(s, c, next))
		{
			next = takeWeakCell(s, "For your barrier, on the way to the " + next.getAltar().getLabel().toLowerCase() + " altar", Urgency.NORMAL);
		}
		if (c.getStrategy() == Strategy.SOLO && pastOpening(s) && soloBarrierUnder(s, c, SOLO_BARRIER_NAMED_PERCENT))
		{
			BarrierState barrier = soloBarrier(s, c);
			String low = "Your barrier was last seen at " + barrier.getHealthPercent() + "%"
				+ (barrier.getEstimatedPercent() < barrier.getHealthPercent() ? ", now about " + barrier.getEstimatedPercent() + "%" : "");
			next = next.toBuilder().detail(next.getDetail().isEmpty() ? low : low + " - " + next.getDetail()).build();
		}
		if (next.getStep() == Step.CRAFT_ESSENCE && soloFillsUp(s, c))
		{
			next = next.toBuilder().headline("Fill up your last load")
				.detail("You have enough to win, the rest is for more points" + (next.getDetail().isEmpty() ? "" : " - " + next.getDetail())).build();
		}
		else if (next.getStep() == Step.CRAFT_ESSENCE && soloOneLoadLeft(s, c))
		{
			next = next.toBuilder().headline("Craft your last load: it wins the game").urgency(Urgency.HIGH).build();
		}
		boolean keeps = soloKeepsCell(s, c);
		if (soloGuardianLow(s, c))
		{
			String low = "A guardian was last seen at " + s.getGuardianHealth() + "%" + (keeps ? ": keep your cell ready for it" : "");
			next = next.toBuilder().detail(next.getDetail().isEmpty() ? low : low + " - " + next.getDetail()).build();
		}
		else if (keeps)
		{
			String keep = "keep your cell for the next guardian";
			next = next.toBuilder().detail(next.getDetail().isEmpty() ? keep : next.getDetail() + " - " + keep).build();
		}
		if (later)
		{
			String way = "Hand in your stones later, on the way to the altar";
			return next.toBuilder().detail(next.getDetail().isEmpty() ? way : next.getDetail() + " - " + way).build();
		}
		if (!holding)
		{
			return next;
		}
		if (solo)
		{
			// The altars let nobody in with stones, so they are held only until the next trip. The
			// solo guide would sometimes destroy them instead, which wins hardly more games.
			if (next.getStep() == Step.GO_TO_ALTAR)
			{
				String altar = next.getAltar() == null ? "" : next.getAltar().getLabel().toLowerCase() + " ";
				return powerUp("You cannot enter an altar with stones").toBuilder()
					.headline("Power up now, then go to the " + altar + "altar").build();
			}
			// Where the stones go in on the way, they only wait for the cell.
			String why = next.getHeadline().contains(POWER_UP_ON_THE_WAY) ? CELL_BEFORE_POWER
				: "Do not power up yet: your defences are too weak for it";
			Instruction.InstructionBuilder held = next.toBuilder().keep(STONE_ITEMS);
			if (next.getStep() == Step.MINE_FRAGMENTS || next.getStep() == Step.WAIT_FOR_ALTAR)
			{
				// Easily missed below the headline, with the stones in hand and nothing better to do.
				boolean going = s.getGuardianHealth() >= 0 && s.getGuardianHealth() <= SOLO_GUARDED_PERCENT && !soloReplacesGuardian(s, c);
				String reason = going ? "A guardian is down to " + s.getGuardianHealth() + "%" + (keeps ? ": your cell replaces it once it falls" : "")
					: soloReady(s, c, soloBarrierRank(s, c)) ? "Fragments first: past 60% there is no time to come back for them" : "Your defences are too weak for it, and past " + RUMBLE_PERCENT + "% far more creatures come";
				return held.headline("Keep your stones, do not power up yet").detail(reason + " - " + next.getHeadline()).build();
			}
			return held.detail(next.getDetail().isEmpty() ? why : why + " - " + next.getDetail()).build();
		}
		if (next.getStep() == Step.GO_TO_ALTAR)
		{
			return powerUp("");
		}
		int wait = c.getGracePortalSeconds() - s.getSecondsSinceLastPortal();
		if (next.getStep() == Step.IDLE_DEFEND)
		{
			return Instruction.builder().step(Step.HOLD_STONES).headline("Hold your stones " + wait + "s")
				.detail(next.getHeadline())
				.items(STONE_ITEMS).urgency(Urgency.INFO).build();
		}
		String note = "keep your stones " + wait + "s for the grace portal";
		return next.toBuilder().detail(next.getDetail().isEmpty() ? note : next.getDetail() + " - " + note).build();
	}

	/**
	 * Solo: with a load to craft first the stones wait until the way to the next altar, and with them the
	 * creatures their power brings. Only from 60% on they go in at once when a cell has just been placed on
	 * the barrier, beside the Great Guardian: as many games are won, a little sooner.
	 */
	private boolean soloHandsInLater(Snapshot s, PlannerSettings c)
	{
		if (c.getStrategy() != Strategy.SOLO || !s.hasStones() || !pastOpening(s) || s.getLastStep() == Step.POWER_UP
			|| s.getPower() + s.stonesTotal() >= s.getMaxPower()
			|| (s.getChargedCell() != null && cellPlan(s, c) != null))
		{
			return false;
		}
		Step last = s.getLastStep();
		if (byTheBench(last) && soloBeforePortal(s, c) != null && afterStones(s, c).getStep() == Step.MINE_FRAGMENTS)
		{
			// A portal is about to open: there is no time to walk to the Great Guardian and back, and they can be taken in.
			return true;
		}
		boolean placed = last == Step.CELL_BARRIER_RECHARGE || last == Step.CELL_BARRIER_UPGRADE || last == Step.CELL_BARRIER_BUILD;
		return byTheBench(withCells(s, c, withoutMining(s, c, afterStones(s, c))).getStep())
			&& !(placed && 100 * (s.getPower() + s.stonesTotal()) / s.getMaxPower() >= RUMBLE_PERCENT);
	}

	private static boolean byTheBench(@Nullable Step step)
	{
		return step == Step.CRAFT_ESSENCE || step == Step.FILL_POUCHES || step == Step.DEPOSIT_RUNES || step == Step.PRE_TAKE_CELLS;
	}

	private static Instruction powerUp(String detail)
	{
		return Instruction.builder().step(Step.POWER_UP).headline("Power up the Great Guardian")
			.detail(detail).target(Target.GREAT_GUARDIAN).items(STONE_ITEMS).build();
	}

	@Nullable
	private static Instruction repairTile(Snapshot s, WorldPoint tile)
	{
		if (s.getFragments() >= TILE_REPAIR_FRAGMENTS)
		{
			return Instruction.builder().step(Step.REPAIR_TILE).headline("Repair the broken tile")
				.detail("").target(Target.CELL_TILE).location(tile)
				.items(FRAGMENT_ITEM).urgency(Urgency.HIGH).build();
		}
		// With no slot for a fragment stack the load in hand goes to an altar first.
		if (s.getFragments() == 0 && s.getFreeSlots() == 0)
		{
			return null;
		}
		return Instruction.builder().step(Step.MINE_FRAGMENTS_FOR_REPAIR)
			.headline("Mine " + (TILE_REPAIR_FRAGMENTS - s.getFragments()) + " fragments to repair the tile")
			.detail("").target(miningTarget(s)).urgency(Urgency.HIGH).build();
	}

	// Solo: whether the stones in hand set off the 60% explosion, which a cell is better placed after.
	private static boolean soloCrosses(Snapshot s)
	{
		return s.getMaxPower() > 0 && s.powerPercent() < RUMBLE_PERCENT
			&& 100 * (s.getPower() + s.stonesTotal()) / s.getMaxPower() >= RUMBLE_PERCENT;
	}

	// Solo: the essence in hand wins the game, with a little over as stray creatures take some power.
	private static boolean soloWinsWithEssence(Snapshot s, PlannerSettings c)
	{
		return c.getStrategy() == Strategy.SOLO && s.getMaxPower() > 0 && s.essenceTotal() > 0
			// A trip under way, or the wait for one, is not given up for what a stray creature took.
			&& s.getPower() + s.stonesTotal() + s.essenceTotal()
				>= s.getMaxPower() + (s.getLastStep() == Step.GO_TO_ALTAR || s.getLastStep() == Step.WAIT_FOR_ALTAR ? 0
					// The cell is on its way to the barrier for the altar after it.
					: s.getLastStep() == Step.CELL_BARRIER_RECHARGE ? -3 : 3);
	}

	/**
	 * Solo: one load from the fragments in hand wins the game. It is crafted sooner than a portal
	 * fills it, and comes before another cell, however low the defence.
	 */
	private static boolean soloOneLoadLeft(Snapshot s, PlannerSettings c)
	{
		return c.getStrategy() == Strategy.SOLO && s.getMaxPower() > 0 && s.powerPercent() >= RUMBLE_PERCENT
			// Once begun it is not given up for what a stray creature took.
			&& soloEssenceToWin(s) - (soloCrafting(s) ? 3 : 0) <= s.essenceTotal() + Math.min(s.getFragments(), s.capacity());
	}

	private static boolean soloCrafting(Snapshot s)
	{
		return s.getLastStep() == Step.CRAFT_ESSENCE || s.getLastStep() == Step.FILL_POUCHES;
	}

	/**
	 * Solo: the load being crafted wins the game, and is filled up with the fragments left while the defence is sound. The
	 * stones over what wins still give their energy. With a worn defence more games are lost over the few seconds.
	 */
	private static boolean soloFillsUp(Snapshot s, PlannerSettings c)
	{
		BarrierState barrier = soloBarrier(s, c);
		return soloCrafting(s) && soloWinsWithEssence(s, c) && s.getFragments() > 0 && s.capacity() > 0 && !guardianMissing(s, c)
			&& (s.getGuardianHealth() < 0 || s.getGuardianHealth() >= SOLO_FILL_UP_GUARDIAN_PERCENT)
			&& barrier != null && barrier.getTier().isAtLeast(CellTier.STRONG)
			&& (barrier.getHealthPercent() < 0 || barrier.getEstimatedPercent() >= SOLO_FILL_UP_BARRIER_PERCENT);
	}

	private static int soloEssenceToWin(Snapshot s)
	{
		return s.getMaxPower() - s.getPower() - s.stonesTotal() + 3;
	}

	/**
	 * How many fragments a run is for: a full load, or in Solo no more than win the game. For a handful the parts by the
	 * workbench are quicker than the walk to the large remains.
	 */
	private static int loadFragments(Snapshot s, PlannerSettings c)
	{
		int room = s.capacity();
		if (c.getStrategy() != Strategy.SOLO || s.getMaxPower() <= 0 || s.powerPercent() < RUMBLE_PERCENT)
		{
			return room;
		}
		int wins = soloEssenceToWin(s) - s.essenceTotal();
		return wins > 0 ? Math.min(room, wins) : room;
	}

	// Solo: what is crafted next wins the game, so there is no run for another cell, unless a guardian is about to fall.
	private static boolean soloCraftsLastLoad(Snapshot s, PlannerSettings c)
	{
		// A guardian about to fall does not break it off either, with the cell to replace it in hand.
		return soloOneLoadLeft(s, c) && !soloWinsWithEssence(s, c) && s.getFragments() > 0 && s.capacity() > 0
			&& (!soloGuardianLow(s, c) || (s.getChargedCell() != null && s.getChargedCell().isAtLeast(CellTier.STRONG)));
	}

	/**
	 * Solo: with a portal about to open, essence crafted now only takes the room the portal fills
	 * for nothing, so a load is not begun and the wait is spent mining nearby. One already begun is
	 * finished, which essence left in the pouches is not.
	 */
	@Nullable
	private Instruction soloBeforePortal(Snapshot s, PlannerSettings c)
	{
		int eta = s.getSecondsToNextPortal();
		// Already mining, a little longer is not spent walking to the bench and back.
		int soon = SOLO_PORTAL_SOON_SECONDS + (s.getLastStep() == Step.MINE_FRAGMENTS || s.getLastStep() == Step.DEPOSIT_RUNES ? 8 : 0);
		if (c.getStrategy() != Strategy.SOLO || s.isPortalOpen() || eta < 0 || eta > soon || !pastOpening(s)
			|| (!s.isAnyPortalThisGame() && !soloHolds(s, c)) || s.getEssence() > 0 || s.getFreeSlots() == 0
			// Already waiting by the altars, with nothing to mine for.
			|| (s.getLastStep() == Step.WAIT_FOR_ALTAR && soloBidesAtTheAltars(s, c)))
		{
			return null;
		}
		int rot = s.getAltarSecondsRemaining();
		// One of the next pair may be worth a cell: nobody is sent to the remains to be called back on the way.
		if (rot >= 0 && rot <= SOLO_WAIT_FOR_ALTARS_SECONDS && rot < eta && s.getLastStep() != Step.MINE_FRAGMENTS && s.getLastStep() != Step.DEPOSIT_RUNES
			&& s.getChargedCell() == null && s.getUnchargedCells() > 0 && !soloDone(s, soloBarrierRank(s, c)))
		{
			return Instruction.builder().step(Step.WAIT_FOR_ALTAR).headline("Wait here: the altars change in " + rot + "s")
				.detail("One may be worth a cell before the portal").target(Target.CENTRE_WAIT).build();
		}
		// Each kind of rune takes a slot the portal would fill, and the pool is beside the parts.
		if (s.getDepositableRunes() > 0 && (s.getLastStep() == Step.DEPOSIT_RUNES || eta > walkSeconds(s, Target.DEPOSIT_POOL, 10)))
		{
			return depositRunes(s).toBuilder().detail("Portal in ~" + eta + "s").build();
		}
		return Instruction.builder().step(Step.MINE_FRAGMENTS).headline("Mine here until the portal opens in ~" + eta + "s")
			.detail(s.getFragments() + " fragments - Keep your inventory free for the portal").target(Target.GUARDIAN_REMAINS_ENTRANCE).build();
	}

	private boolean soloBidesAtTheAltars(Snapshot s, PlannerSettings c)
	{
		Instruction bide = soloBide(s, c);
		return bide != null && bide.getStep() == Step.WAIT_FOR_ALTAR;
	}

	// Solo: the centre barrier, the second cell on it, the first guardian or the weak barrier on the far right is still to come.
	private static boolean soloSetupLeft(Snapshot s, PlannerSettings c)
	{
		return c.getStrategy() == Strategy.SOLO
			&& (s.isWeakCellTablePresent() || s.getChargedCell() != null)
			&& (soloTile(s) != null || soloNewBarrier(s, c) != null || (s.getGuardiansActive() == 0 && s.isChisel())
				|| weakRightTile(s, c, CellTier.WEAK) != null);
	}

	/**
	 * Solo: the centre barrier as it was built, for a second weak cell. It has to last until the first good cell raises it,
	 * which can be after the first portal.
	 */
	@Nullable
	private static BarrierState soloNewBarrier(Snapshot s, PlannerSettings c)
	{
		if (!c.isSecondWeakCell() || pastOpening(s) || s.getPhase() == GamePhase.CLOSING || s.getPhase() == GamePhase.ENDED || soloTile(s) != null)
		{
			return null;
		}
		BarrierState barrier = soloBarrier(s, c);
		return barrier != null && barrier.getTier() == CellTier.WEAK && barrier.getHealthPercent() >= 0
			&& barrier.getHealthPercent() < SOLO_NEW_BARRIER_PERCENT ? barrier : null;
	}

	/**
	 * Solo: the setup goes on into the round. It is two minutes before the creatures come, and half
	 * a minute less at the remains costs little against a game without its barriers.
	 */
	@Nullable
	private Instruction soloSetup(Snapshot s, PlannerSettings c)
	{
		int rot = s.getAltarSecondsRemaining();
		boolean early = rot >= 0 ? rot > SOLO_SETUP_UNTIL_SECONDS : s.getSecondsSinceStart() >= 0 && s.getSecondsSinceStart() < 60;
		if (!early || altarsOpen(s) || pastOpening(s))
		{
			return null;
		}
		// The barrier in hand first, then the chisel for the guardian.
		if (lacksChisel(s, c) && s.isWeakCellTablePresent() && s.getFreeSlots() > 0 && (s.getChargedCell() == null || soloTile(s) == null))
		{
			return takeChisel(s);
		}
		if (!soloSetupLeft(s, c))
		{
			return null;
		}
		if (s.getChargedCell() != null)
		{
			return spendCellBeforeGame(s, c, "");
		}
		return canTakeWeakCell(s) ? takeWeakCell(s, "Finish setting up before you mine", Urgency.NORMAL) : null;
	}

	// Named while it is shut, the altar looks like a mistake and the talisman like something to drop.
	private static String keepTalisman(Altar altar)
	{
		return " - Keep your " + altar.getLabel().toLowerCase() + " talisman, it opens that altar";
	}

	private static Instruction takeWeakCell(Snapshot s, String detail, Urgency urgency)
	{
		if (s.getFreeSlots() <= 0)
		{
			return Instruction.builder().step(Step.DROP_ESSENCE).headline("Drop one essence for a weak cell")
				.detail(detail).items(ESSENCE_ITEM).urgency(urgency).build();
		}
		return Instruction.builder().step(Step.PRE_TAKE_WEAK_CELL).headline("Collect a weak cell")
			.detail(detail).target(Target.WEAK_CELL_TABLE).urgency(urgency).build();
	}

	// With a full load an essence makes room for it: the guardian or barrier is worth more.
	private static boolean canTakeWeakCell(Snapshot s)
	{
		return s.getChargedCell() == null && s.isWeakCellTablePresent() && (s.getFreeSlots() > 0 || (pastOpening(s) && s.getEssence() > 0));
	}

	/**
	 * Solo: with the one barrier down the power drains away, so getting it back comes before
	 * everything but the stones that win the game: repair its tile, fetch a weak cell when none is
	 * in hand, and place it. A cell in hand also goes to a barrier about to fall.
	 */
	@Nullable
	private Instruction soloRescue(Snapshot s, PlannerSettings c)
	{
		if (c.getStrategy() != Strategy.SOLO)
		{
			return null;
		}
		if (s.hasStones() && s.getMaxPower() > 0 && s.getPower() + s.stonesTotal() >= s.getMaxPower())
		{
			return powerUp("This finishes the game");
		}
		WorldPoint centre = soloCentre(s);
		if (centre != null && s.getBrokenTiles().contains(centre))
		{
			if (s.getChargedCell() != null && betterAsGuardian(s, c, s.getChargedCell()))
			{
				// The essence piles are on the way from the altars.
				return cellPlan(s, c);
			}
			Instruction repair = repairTile(s, centre);
			if (repair != null)
			{
				return repair;
			}
		}
		boolean down = soloTile(s) != null && !openingRunUnderway(s, c);
		if (down && canTakeWeakCell(s))
		{
			return takeWeakCell(s, "Rebuild the centre barrier with it", Urgency.HIGH);
		}
		if (s.getChargedCell() == null)
		{
			// One guardian does not last alone, and with none the barrier is gone within a minute. Stones
			// on their way to the Great Guardian are handed in first.
			// Nor is a player on the way into a portal turned round for a second one.
			return (s.getLastStep() != Step.POWER_UP || !s.hasStones()) && (s.getLastStep() != Step.ENTER_PORTAL || s.getGuardiansActive() == 0) && soloAnyGuardian(s, c) && pastOpening(s) && canTakeWeakCell(s) && s.powerPercent() < RUMBLE_PERCENT && soloUsefulAltar(s, c) == null
				&& (s.getFreeSlots() > 0 || s.getGuardiansActive() == 0 || soloDropPays(s, c))
				? takeWeakCell(s, s.getGuardiansActive() == 0 ? "Make a guardian with it: you have none" : "Make a second guardian with it", Urgency.HIGH) : null;
		}
		BarrierState barrier = soloBarrier(s, c);
		boolean failing = barrier != null && barrier.getHealthPercent() >= 0 && barrier.getHealthPercent() < CRITICAL_PERCENT;
		Instruction cell = down || failing ? cellPlan(s, c) : null;
		return cell == null ? null : cell.toBuilder().urgency(Urgency.HIGH).build();
	}

	/**
	 * Solo: the first portal is not needed to win, a guardian and barrier that hold are. It is
	 * passed up while a cell in hand is still to be placed for them, or a better one is on offer.
	 */
	private static boolean soloSkipsPortal(Snapshot s, PlannerSettings c)
	{
		int elapsed = s.getSecondsSinceStart();
		// Once sent to the portal the player is on the way: an essence more does not turn them back. Only
		// what they would be sent out again for does: a guardian that has fallen, or such an altar.
		if (c.getStrategy() != Strategy.SOLO || elapsed < 0
			|| (s.getLastStep() == Step.ENTER_PORTAL && !soloReplacesFallen(s, c) && !(soloLeavesPortal(s, c) && soloCellRun(s, c) != null)))
		{
			return false;
		}
		if (soloOneLoadLeft(s, c) || soloFinishesSwap(s, c))
		{
			return true;
		}
		if (elapsed > FIRST_PORTAL_OVER_SECONDS)
		{
			// Later ones for a guardian, as with one missing the barrier does not last the visit, or
			// with one about to fall, the cell for it in hand and a barrier that would not stand it
			// meanwhile, and for an overcharged cell until the game is nearly won.
			// Nearly won, the game may end before the barrier does.
			int enough = s.powerPercent() >= SOLO_NEARLY_WON_PERCENT ? SOLO_BARRIER_FRAIL_POINTS
				: soloGuarded(s, c) ? SOLO_BARRIER_GUARDED_POINTS
				: guardiansOf(s, CellTier.STRONG) == 0 ? SOLO_BARRIER_ALONE_POINTS : SOLO_BARRIER_PORTAL_POINTS;
			if (soloBarrierPoints(s, c) < enough
				|| (soloGuardianLow(s, c) && s.powerPercent() < SOLO_NEARLY_WON_PERCENT && soloBarrierPointsLeft(s, c) < SOLO_BARRIER_LEFT_POINTS))
			{
				return true;
			}
			AltarChoice useful = soloUsefulAltar(s, c);
			return (guardianMissing(s, c) && (s.getChargedCell() != null || useful != null))
				|| (soloGuardianLow(s, c) && s.getChargedCell() != null && s.getChargedCell().isAtLeast(CellTier.STRONG)
					&& soloBarrierPoints(s, c) < SOLO_BARRIER_STANDS_POINTS)
				// Stones handed in on the way there may make it nearly won: the run goes on.
				|| (useful != null && useful.getAltar().getCellTier() == CellTier.OVERCHARGED
					&& (s.powerPercent() < SOLO_NEARLY_WON_PERCENT || s.getLastStep() == Step.POWER_UP || s.getLastStep() == Step.GO_TO_ALTAR));
		}
		if (soloBarrierRank(s, c) < CellTier.MEDIUM.getRank())
		{
			// A weak barrier hardly lasts the visit, and the cell to raise it may open meanwhile.
			return true;
		}
		if (!soloHolds(s, c))
		{
			return s.getChargedCell() != null || soloUsefulAltar(s, c) != null;
		}
		AltarChoice run = soloCellRun(s, c);
		return run != null && run.getAltar().getCellTier() == CellTier.OVERCHARGED;
	}

	// Solo: the cell in hand goes on the barrier, and an overcharged altar gives the next one, before a portal. Without essence
	// that takes half the time it is open, and the cell is worth more than the load.
	private static boolean soloFinishesSwap(Snapshot s, PlannerSettings c)
	{
		BarrierState barrier = soloBarrier(s, c);
		if (s.getChargedCell() == null || barrier == null || guardianMissing(s, c)
			|| s.powerPercent() >= SOLO_NEARLY_WON_PERCENT || !soloSwapsCell(s, c, barrier))
		{
			return false;
		}
		AltarChoice open = AltarChooser.choose(s, c);
		return open != null && open.getAltar().getCellTier() == CellTier.OVERCHARGED;
	}

	// Solo: before the rift burns, two overcharged guardians in fair health keep the creatures off for a portal visit.
	private static boolean soloGuarded(Snapshot s, PlannerSettings c)
	{
		return !guardianMissing(s, c) && guardiansOf(s, CellTier.OVERCHARGED) >= 2 && s.powerPercent() < RUMBLE_PERCENT
			&& (s.getGuardianHealth() < 0 || s.getGuardianHealth() >= SOLO_GUARDED_PERCENT)
			// Far down, the creatures are at the barrier already.
			&& !soloBarrierUnder(s, c, SOLO_BARRIER_NAMED_PERCENT);
	}

	/**
	 * Solo: an altar to leave for at once, for its cell, before crafting, depositing or filling up.
	 * The cells decide the game, and an altar charges one without any essence.
	 */
	@Nullable
	private static AltarChoice soloCellRun(Snapshot s, PlannerSettings c)
	{
		if (s.hasStones() && soloHoldsStones(s, c) && soloReady(s, c, soloBarrierRank(s, c)) && soloShort(s) > 0)
		{
			// The stones would have to go in first, and with them the power past 60% too early.
			return null;
		}
		return soloUsefulAltar(s, c);
	}

	private static boolean guardianMissing(Snapshot s, PlannerSettings c)
	{
		return s.isChisel() && s.getGuardiansActive() < Math.min(c.getDesiredGuardians(), s.getGuardiansMax());
	}

	// Solo: a guardian is missing and a cell good enough for one is in hand, which no portal visit is worth waiting for.
	private static boolean soloReplacesFallen(Snapshot s, PlannerSettings c)
	{
		return c.getStrategy() == Strategy.SOLO && guardianMissing(s, c) && s.getChargedCell() != null && s.getChargedCell().isAtLeast(CellTier.STRONG);
	}

	// Solo: all guardians stand, but one was about to fall when last seen.
	private static boolean soloGuardianLow(Snapshot s, PlannerSettings c)
	{
		return c.getStrategy() == Strategy.SOLO && !guardianMissing(s, c) && s.getGuardiansActive() > 0
			&& s.getGuardianHealth() >= 0 && s.getGuardianHealth() <= SOLO_GUARDIAN_LOW_PERCENT;
	}

	// Solo: not urgent yet, but a strong cell is put to use sooner than an overcharged altar may come round.
	private static boolean soloWearing(Snapshot s, PlannerSettings c)
	{
		return soloGuardianLow(s, c) || (s.getGuardianHealth() >= 0 && s.getGuardianHealth() <= SOLO_GUARDIAN_WORN_PERCENT)
			|| soloBarrierUnder(s, c, SOLO_BARRIER_WORN_PERCENT);
	}

	// Health points rather than percent, as a weak barrier has an eighth of an overcharged one's. Unknown counts as plenty,
	// except for a weak one, which is built with 20.
	private static int soloBarrierPoints(Snapshot s, PlannerSettings c)
	{
		BarrierState barrier = soloBarrier(s, c);
		if (barrier == null || (barrier.getHealthPercent() < 0 && barrier.getTier() != CellTier.WEAK))
		{
			return Integer.MAX_VALUE;
		}
		return barrier.getHealthPercent() < 0 ? 20 : barrier.getTier().getBarrierHealth() * barrier.getHealthPercent() / 100;
	}

	// The same for what may be left by now.
	private static int soloBarrierPointsLeft(Snapshot s, PlannerSettings c)
	{
		BarrierState barrier = soloBarrier(s, c);
		return barrier == null || barrier.getHealthPercent() < 0 ? soloBarrierPoints(s, c)
			: barrier.getTier().getBarrierHealth() * barrier.getEstimatedPercent() / 100;
	}

	private static boolean soloBarrierUnder(Snapshot s, PlannerSettings c, int percent)
	{
		BarrierState barrier = soloBarrier(s, c);
		return barrier != null && barrier.getHealthPercent() >= 0 && barrier.getHealthPercent() < percent;
	}

	// Solo: any cell makes the guardian that is missing, also beside an overcharged one, until the rift burns: two that
	// share the creatures last longer than one, and the next good cell goes to the barrier meanwhile.
	private static boolean soloAnyGuardian(Snapshot s, PlannerSettings c)
	{
		return soloStopgap(s, c) || (c.getStrategy() == Strategy.SOLO && guardianMissing(s, c) && s.powerPercent() < RUMBLE_PERCENT
			&& soloBarrierRank(s, c) >= CellTier.MEDIUM.getRank());
	}

	// Solo: a guardian is missing and none is overcharged, so any cell makes one until a better one can be had.
	private static boolean soloStopgap(Snapshot s, PlannerSettings c)
	{
		return c.getStrategy() == Strategy.SOLO && guardianMissing(s, c) && guardiansOf(s, CellTier.OVERCHARGED) == 0
			&& (s.getGuardiansActive() == 0 || soloBarrierRank(s, c) >= CellTier.MEDIUM.getRank());
	}

	// Solo: any cell makes a new barrier weak, so a good one is a guardian, and a weak one from the table the barrier.
	// Beside the tile, with a guardian still standing, it is not carried away.
	private static boolean betterAsGuardian(Snapshot s, PlannerSettings c, CellTier tier)
	{
		WorldPoint centre = soloCentre(s);
		if (s.getGuardiansActive() > 0 && s.getPlayerLocation() != null && centre != null
			&& s.getPlayerLocation().distanceTo2D(centre) <= SOLO_AT_THE_BARRIER_TILES)
		{
			return false;
		}
		return tier.isAtLeast(CellTier.STRONG) && guardianMissing(s, c) && s.isWeakCellTablePresent();
	}

	// Solo: nothing needs a cell soon, so essence and portals come first.
	static boolean soloComfortable(Snapshot s, PlannerSettings c)
	{
		return !guardianMissing(s, c) && soloReady(s, c, soloBarrierRank(s, c));
	}

	/**
	 * Solo: a strong cell is worth more on the barrier while an overcharged one can be had for the guardian. Nobody waits for
	 * such an altar to open, or is turned round for one on the way to the essence pile: the guardian is worth more now.
	 */
	private static boolean soloStrongCellForBarrier(Snapshot s, PlannerSettings c, CellTier tier)
	{
		if (c.getStrategy() != Strategy.SOLO || tier != CellTier.STRONG || s.getGuardiansActive() == 0 || s.getUnchargedCells() == 0
			|| soloBarrierRank(s, c) == 0 || s.getLastStep() == Step.CELL_GUARDIAN)
		{
			return false;
		}
		AltarChoice open = AltarChooser.choose(s, c);
		int left = s.getAltarSecondsRemaining();
		// On the way to the barrier the player does not turn round as the seconds run down.
		boolean underway = s.getLastStep() == Step.CELL_BARRIER_UPGRADE || s.getLastStep() == Step.CELL_BARRIER_RECHARGE;
		return open != null && open.getAltar().getCellTier() == CellTier.OVERCHARGED && (left < 0 || left > SOLO_OVERCHARGED_AFTER_SECONDS || underway);
	}

	/**
	 * Solo: with the load that wins the game in hand and the guardians sound, the cell is not kept for another: it earns its
	 * energy on the barrier, and the altar gives a new one.
	 */
	private static boolean soloSparesCell(Snapshot s, PlannerSettings c)
	{
		boolean placing = s.getLastStep() == Step.CELL_BARRIER_RECHARGE || s.getLastStep() == Step.CELL_BARRIER_UPGRADE;
		// The guardians are seen again on the way to the barrier.
		int sound = placing ? SOLO_GUARDIAN_LOW_PERCENT : SOLO_GUARDIAN_WORN_PERCENT;
		if (!soloWinsWithEssence(s, c) || soloFillsUp(s, c) || s.getChargedCell() == null || s.getUnchargedCells() == 0 || guardianMissing(s, c)
			|| soloBarrier(s, c) == null || s.hasStones()
			|| (s.getGuardianHealth() >= 0 && s.getGuardianHealth() < sound))
		{
			return false;
		}
		AltarChoice next = AltarChooser.nearestInReach(s, c);
		int left = s.getAltarSecondsRemaining();
		// A walk to either goes on, whatever the seconds say on the way. A worn barrier is worth waiting for the next altars.
		return placing || soloBarrierUnder(s, c, SOLO_BARRIER_WORN_PERCENT) || next == null || left < 0 || left > altarWalkSeconds(s, next) + SOLO_PLACE_ON_THE_WAY_SECONDS + (s.getLastStep() == Step.GO_TO_ALTAR ? 5 : 2);
	}

	private static int altarWalkSeconds(Snapshot s, AltarChoice choice)
	{
		Integer tiles = s.getGuardianTravelTicks().get(choice.getAltar());
		return tiles == null ? 10 : (int) Math.round(tiles / 2.0 * 0.6);
	}

	/**
	 * Solo: an altar within reach whose cell improves the defence. Until the opening defence
	 * holds that is any better cell, then one that brings it nearer to finishing the game: the next
	 * tier up for the barrier, medium for one that is low, strong for a guardian missing or about to
	 * fall, and overcharged for another guardian or to have in hand.
	 */
	@Nullable
	private static AltarChoice soloUsefulAltar(Snapshot s, PlannerSettings c)
	{
		if (c.getStrategy() != Strategy.SOLO || s.getChargedCell() != null || s.getUnchargedCells() == 0
			|| soloNearlyThere(s, c)
			|| (soloOneLoadLeft(s, c) && !soloRunGoesOn(s, c)))
		{
			return null;
		}
		AltarChoice choice = AltarChooser.choose(s, c);
		if (choice == null)
		{
			return null;
		}
		int barrier = soloBarrierRank(s, c);
		CellTier worth = barrier < CellTier.MEDIUM.getRank() || soloStopgap(s, c) || soloBarrierUnder(s, c, SOLO_BARRIER_LOW_PERCENT) ? CellTier.MEDIUM
			: !soloHolds(s, c) || barrier < CellTier.STRONG.getRank() || guardianMissing(s, c) || soloWearing(s, c)
			? CellTier.STRONG : CellTier.OVERCHARGED;
		if (!choice.getAltar().getCellTier().isAtLeast(worth))
		{
			return null;
		}
		int left = s.getAltarSecondsRemaining();
		if (left <= 1 && !pastOpening(s) && s.getLastStep() == Step.MINE_FRAGMENTS)
		{
			// The first altars are open a tick before their countdown starts.
			return choice;
		}
		// A trip under way goes on for as long as the altar is open. From the huge remains the walk is not known.
		// An overcharged cell is worth a run that may come a moment too late; the Great Guardian stands on the way there.
		return choice.isViaTalisman() || left < 0 || left > altarWalkSeconds(s, choice) + soloSpareSeconds(s, choice)
			|| s.getLastStep() == Step.GO_TO_ALTAR || s.getLocation() == Location.HUGE_REMAINS ? choice : null;
	}

	// Solo: whether a second guardian of a weak cell is worth an essence of a full load.
	private static boolean soloDropPays(Snapshot s, PlannerSettings c)
	{
		int left = s.getAltarSecondsRemaining();
		boolean worn = soloBarrierUnder(s, c, SOLO_DROP_HEALTH_PERCENT) || guardiansOf(s, CellTier.STRONG) == 0
			|| (s.getGuardianHealth() >= 0 && s.getGuardianHealth() < SOLO_DROP_HEALTH_PERCENT);
		return worn && (left < 0 || left > SOLO_DROP_BEFORE_CHANGE_SECONDS);
	}

	private static int soloSpareSeconds(Snapshot s, AltarChoice choice)
	{
		boolean handsIn = s.hasStones() && s.getLastStep() != Step.POWER_UP;
		return choice.getAltar().getCellTier() == CellTier.OVERCHARGED ? SOLO_DASH_SECONDS + (handsIn ? 1 : 0)
			: 3 + (handsIn ? SOLO_HAND_IN_SECONDS : 0);
	}

	// Solo: with the cell placed there is still the time for that altar, and a portal that is open does not come first.
	private static boolean soloRunFollows(Snapshot s, BarrierState barrier, AltarChoice open)
	{
		// On the way the time is as it was from the start, or a second or two better.
		int needed = soloSwapSeconds(s, barrier, open) - (open.getAltar().getCellTier() == CellTier.OVERCHARGED ? 2 : 0);
		int left = s.getAltarSecondsRemaining();
		return (!s.isPortalOpen() || open.getAltar().getCellTier() == CellTier.OVERCHARGED)
			&& (open.isViaTalisman() || left < 0 || left >= needed || left > altarWalkSeconds(s, open) + soloSpareSeconds(s, open) + 1);
	}

	// Solo: the last load would win, but the cell in hand was just placed for an overcharged altar, and a guardian is gone or
	// about to fall: without that altar's cell there may be none left by the time the load is in.
	private static boolean soloRunGoesOn(Snapshot s, PlannerSettings c)
	{
		Step last = s.getLastStep();
		if ((last != Step.CELL_BARRIER_RECHARGE && last != Step.POWER_UP && last != Step.GO_TO_ALTAR) || (!guardianMissing(s, c) && !soloGuardianLow(s, c)))
		{
			return false;
		}
		AltarChoice open = AltarChooser.choose(s, c);
		return open != null && open.getAltar().getCellTier() == CellTier.OVERCHARGED;
	}

	// Solo: the defence complete and the game nearly won, so a spare cell is no longer fetched. The stones in hand count, as
	// they go in on the way. A worn guardian still needs one, and a run begun goes on: the cell in hand was placed for it.
	private static boolean soloNearlyThere(Snapshot s, PlannerSettings c)
	{
		Step last = s.getLastStep();
		return !guardianMissing(s, c) && soloDone(s, soloBarrierRank(s, c)) && s.getMaxPower() > 0
			&& 100 * (s.getPower() + s.stonesTotal()) / s.getMaxPower() >= SOLO_NEARLY_WON_PERCENT
			&& (s.getGuardianHealth() < 0 || s.getGuardianHealth() > SOLO_GUARDIAN_WORN_PERCENT)
			&& last != Step.CELL_BARRIER_RECHARGE && last != Step.POWER_UP && last != Step.GO_TO_ALTAR;
	}

	/**
	 * Solo: stones are held back while the creatures their power would bring are more than the
	 * defence can take (see {@link #soloLimit}), and at 60% without the fragments to finish. Past
	 * 60% the game is finished as fast as possible.
	 */
	private static boolean soloHoldsStones(Snapshot s, PlannerSettings c)
	{
		if (s.getMaxPower() <= 0 || s.powerPercent() >= RUMBLE_PERCENT || s.getLastStep() == Step.POWER_UP)
		{
			return false;
		}
		int after = 100 * (s.getPower() + s.stonesTotal()) / s.getMaxPower();
		if (after >= 100)
		{
			return false;
		}
		// A cell that raises the barrier counts already: placed after the 60% explosion, the new
		// barrier does not take its damage.
		BarrierState barrier = soloBarrier(s, c);
		int rank = barrier == null ? 0 : barrier.getTier().getRank();
		if (barrier != null && s.getChargedCell() != null && s.getChargedCell().getRank() > rank
			&& s.getGuardiansActive() >= s.getGuardiansMax())
		{
			rank++;
		}
		if (soloReady(s, c, rank))
		{
			return after >= RUMBLE_PERCENT && soloShort(s) >= MIN_MINING_LEG && !soloOverchargedInReach(s, c);
		}
		return after >= soloLimit(s, c);
	}

	// Solo: no cell in hand, and an overcharged altar open that can be reached. It lets nobody in with stones.
	private static boolean soloOverchargedInReach(Snapshot s, PlannerSettings c)
	{
		if (s.getChargedCell() != null || s.getUnchargedCells() == 0)
		{
			return false;
		}
		AltarChoice open = AltarChooser.choose(s, c);
		int left = s.getAltarSecondsRemaining();
		return open != null && open.getAltar().getCellTier() == CellTier.OVERCHARGED
			&& (open.isViaTalisman() || left < 0 || left > altarWalkSeconds(s, open) + SOLO_HAND_IN_SECONDS);
	}

	// Solo: the power the defence can take, short of one ready for the end.
	private static int soloLimit(Snapshot s, PlannerSettings c)
	{
		int frail = guardiansOf(s, CellTier.OVERCHARGED) >= 1 ? SOLO_BARRIER_FRAIL_GUARDED_POINTS : SOLO_BARRIER_FRAIL_POINTS;
		if (soloBarrierUnder(s, c, SOLO_BARRIER_DANGER_PERCENT) || soloBarrierPoints(s, c) < frail)
		{
			return SOLO_BARE_PERCENT;
		}
		int strong = guardiansOf(s, CellTier.STRONG);
		int limit = guardiansOf(s, CellTier.OVERCHARGED) >= 1 || strong >= 2 ? SOLO_FIRM_PERCENT : strong == 1 ? SOLO_THIN_PERCENT : SOLO_BARE_PERCENT;
		return s.isAltarWaitOver() ? limit + SOLO_WAITED_PERCENT : limit;
	}

	/**
	 * Solo: at the limit of what the defence can take, more power only brings more creatures. The
	 * player keeps what essence there is, adds none, and mines until an altar with a useful cell
	 * opens or a guardian has to be replaced, however far below the limit a broken barrier has
	 * thrown the power back. With a load in hand not for ever (see {@link AltarWait}): it wins no
	 * more games, and the game stands still meanwhile.
	 */
	@Nullable
	private Instruction soloBide(Snapshot s, PlannerSettings c)
	{
		if (c.getStrategy() != Strategy.SOLO || s.getMaxPower() <= 0 || s.powerPercent() >= RUMBLE_PERCENT || !pastOpening(s)
			|| soloReady(s, c, soloBarrierRank(s, c)) || (s.getFragments() == 0 && s.getFreeSlots() == 0))
		{
			return null;
		}
		boolean loaded = s.essenceTotal() >= MIN_TRIP_ESSENCE;
		if (loaded && s.isAltarWaitOver() && s.getLastStep() == Step.GO_TO_ALTAR)
		{
			// Waited long enough: the trip is not given up for what the barrier loses on the way.
			return null;
		}
		int essence = loaded ? s.essenceTotal() : 0;
		// The power slips a little with every stray creature: the wait is not given up for that.
		int slack = miningByEntrance(s) ? 4 : 0;
		if (100 * (s.getPower() + s.stonesTotal() + essence) / s.getMaxPower() < soloLimit(s, c) - slack)
		{
			return null;
		}
		// With the fragments to finish the game there is nothing to mine for, give or take what stray creatures cost.
		int over = s.getFragments() + s.stonesTotal() + s.essenceTotal() + s.getPower() - s.getMaxPower() - SOLO_SPARE_FRAGMENTS;
		// The wait is spent on a load then, which brings no creatures until it is taken to an altar. Also when too few are
		// short to go mining for: there would be nothing left but to stand about.
		boolean mining = s.getLastStep() == Step.MINE_FRAGMENTS;
		boolean enough = over >= (mining ? 0 : -MIN_MINING_LEG);
		// A full opening's fragments last for the cells still to come, and the load makes the next trip count for more than its cell.
		boolean meanwhile = s.getFragments() >= (craftingUnderway(s) ? SOLO_CRAFT_ON_FRAGMENTS : SOLO_CRAFT_MEANWHILE_FRAGMENTS);
		boolean toCraft = loaded || enough || meanwhile;
		if (toCraft && s.capacity() > 0 && s.getFragments() > 0 && (topUpWorthIt(s, s.essenceTotal()) || craftingUnderway(s)))
		{
			return craftEssence(s, c);
		}
		int rot = s.getAltarSecondsRemaining();
		// A run to the remains is not begun for a few seconds, and one under way goes on through the change.
		if (rot >= 0 && ((!mining && rot <= SOLO_WAIT_FOR_ALTARS_SECONDS) || enough))
		{
			return Instruction.builder().step(Step.WAIT_FOR_ALTAR).headline("Wait here: the altars change in " + rot + "s")
				.detail("Only weaker cells now - Be ready to run to " + soloWaitsFor(s, c) + " one")
				.target(Target.CENTRE_WAIT).waitWithLoad(loaded).build();
		}
		// Near the altars and the piles, where the next cell is wanted at once.
		return Instruction.builder().step(Step.MINE_FRAGMENTS)
			.headline(rot >= 0 ? "Mine nearby: the altars change in " + rot + "s" : "Mine nearby until a good altar opens")
			.detail("Get more fragments while you wait: you need them to finish, and your defences are not ready for more power yet - Waiting for " + soloWaitsFor(s, c) + " altar")
			.target(Target.GUARDIAN_REMAINS_ENTRANCE).waitWithLoad(loaded).build();
	}

	/**
	 * Solo: with a load nearly full, leave for the altar in time to place the cell and hand in the
	 * stones before the next portal, instead of filling up the last of it and missing one of them.
	 */
	@Nullable
	private Instruction soloTripBeforePortal(Snapshot s, PlannerSettings c)
	{
		int eta = s.getSecondsToNextPortal();
		if (c.getStrategy() != Strategy.SOLO || s.isPortalOpen() || eta < 0 || s.hasStones()
			|| s.essenceTotal() < Math.max(MIN_TRIP_ESSENCE, soloLoad(s) * 85 / 100))
		{
			return null;
		}
		AltarChoice choice = AltarChooser.choose(s, c);
		boolean ready = soloReady(s, c, soloBarrierRank(s, c));
		if (choice == null || (!ready && s.getLastStep() != Step.GO_TO_ALTAR && 100 * (s.getPower() + s.essenceTotal()) / Math.max(1, s.getMaxPower()) >= soloLimit(s, c))
			|| (!choice.getAltar().getCellTier().isAtLeast(CellTier.STRONG) && !soloComfortable(s, c)))
		{
			return null;
		}
		int trip = (int) Math.round(AltarChooser.tripSeconds(s, choice.getAltar())) + SOLO_AFTER_TRIP_SECONDS;
		int left = s.getAltarSecondsRemaining();
		// Walking shifts every figure here: a trip under way goes on for as long as the altar is open.
		boolean now = s.getLastStep() == Step.GO_TO_ALTAR || s.getLastStep() == Step.PRE_TAKE_CELLS
			|| ((left < 0 || left > altarWalkSeconds(s, choice) + 3) && eta <= trip + 10 && eta >= trip - 5);
		// The same trip goes on when the portal is still far off, but then not for its sake.
		return now ? goToAltar(s, choice, (eta <= trip + 10 ? "To be back for the portal - " : "") + choice.getReason()) : null;
	}

	// Solo: a defence that stands up to the first creatures.
	private static boolean soloHolds(Snapshot s, PlannerSettings c)
	{
		int barrier = soloBarrierRank(s, c);
		return (guardiansOf(s, CellTier.OVERCHARGED) >= 1 && barrier >= CellTier.WEAK.getRank())
			|| (guardiansOf(s, CellTier.STRONG) >= 1 && barrier >= CellTier.MEDIUM.getRank());
	}

	// A full load of essence, inventory and pouches.
	private static int soloLoad(Snapshot s)
	{
		return s.capacity() + s.essenceTotal();
	}

	/**
	 * Solo: how many fragments are missing to finish the game with one more portal's load. Past
	 * 60% there is no time to go back for them.
	 */
	private static int soloShort(Snapshot s)
	{
		int needed = s.getMaxPower() - s.getPower() + SOLO_SPARE_FRAGMENTS;
		return Math.max(0, needed - s.stonesTotal() - s.essenceTotal() - s.getFragments() - soloLoad(s));
	}

	/**
	 * Solo: the last preparations before the load that takes the power past 60%: the weak barrier
	 * on the far right, which softens the explosion, and the fragments to finish the game.
	 */
	@Nullable
	private Instruction soloPrepare(Snapshot s, PlannerSettings c)
	{
		if (c.getStrategy() != Strategy.SOLO || s.getMaxPower() <= 0 || s.powerPercent() >= RUMBLE_PERCENT || !pastOpening(s))
		{
			return null;
		}
		int next = s.getPower() + s.stonesTotal() + Math.min(soloLoad(s), s.essenceTotal() + s.getFragments());
		if (100 * next / s.getMaxPower() < RUMBLE_PERCENT)
		{
			return null;
		}
		WorldPoint right = weakRightTile(s, c, CellTier.WEAK);
		if (right != null && canTakeWeakCell(s) && s.getGuardiansActive() > 0 && !soloBarrierFirst(s, c, CellTier.WEAK))
		{
			return takeWeakCell(s, "For the far right, to soften the 60% explosion", Urgency.NORMAL);
		}
		int missing = soloShort(s);
		// A run under way is finished; one is not begun for a handful.
		if (missing >= (s.getLastStep() == Step.MINE_FRAGMENTS ? 1 : MIN_MINING_LEG) && (s.getFragments() > 0 || s.getFreeSlots() > 0))
		{
			Instruction mine = mineFragments(s, c, s.getFragments() + missing);
			int eta = s.getSecondsToNextPortal();
			// The place is chosen with the walk there in mind, and then kept to: nobody is turned back on the way.
			boolean mining = s.getLastStep() == Step.MINE_FRAGMENTS;
			boolean far = mining && (s.getLastTarget() == Target.LARGE_REMAINS || s.getLastTarget() == Target.GUARDIAN_REMAINS);
			if (far)
			{
				mine = mine.toBuilder().headline(miningHeadline(s.getLastTarget())).target(s.getLastTarget()).build();
			}
			else if (mine.getTarget() == Target.LARGE_REMAINS && changesOnTheTrip(s))
			{
				// A good altar among the next pair would call the player back as they arrive.
				mine = mine.toBuilder().headline(miningHeadline(Target.GUARDIAN_REMAINS)).target(Target.GUARDIAN_REMAINS).build();
			}
			if (eta >= 0 && eta <= (far ? SOLO_LEAVE_REMAINS_SECONDS : SOLO_STAY_FOR_PORTAL_SECONDS))
			{
				mine = mine.toBuilder().headline("Mine here until the portal opens in ~" + eta + "s").target(Target.GUARDIAN_REMAINS_ENTRANCE).build();
			}
			return mine.toBuilder().detail(mine.getDetail() + " - to finish the game once past 60%").build();
		}
		return null;
	}

	// The altars change before a trip to the large remains and back is worth its walk.
	private static boolean changesOnTheTrip(Snapshot s)
	{
		int rot = s.getAltarSecondsRemaining();
		return rot >= 0 && rot <= 2 * walkSeconds(s, Target.LARGE_REMAINS, 15) + 10;
	}

	// Solo: nothing left to improve before the end.
	private static boolean soloDone(Snapshot s, int barrierRank)
	{
		return guardiansOf(s, CellTier.OVERCHARGED) >= 2 && barrierRank >= CellTier.OVERCHARGED.getRank();
	}

	/**
	 * Solo: the least defence to go past 60% power with, by the wiki's solo guide: two overcharged
	 * guardians behind a strong barrier, or an overcharged and a strong one behind an overcharged
	 * barrier. A player who wants only one guardian needs both that and the barrier overcharged.
	 * Those two also do with everything in hand to finish: waiting longer only wears them down, but
	 * short of 60% an empty guardian slot is filled first. No defence is ready while the barrier is
	 * in danger, short of 60%.
	 */
	private static boolean soloReady(Snapshot s, PlannerSettings c, int barrierRank)
	{
		if (s.powerPercent() < RUMBLE_PERCENT && soloBarrierUnder(s, c, SOLO_BARRIER_DANGER_PERCENT))
		{
			return false;
		}
		// A guardian half gone falls soon after the rift burns, so it does not count towards going past
		// 60%. Nobody on the way to an altar is turned back for what they see of it there.
		int going = s.powerPercent() < RUMBLE_PERCENT && s.getGuardianHealth() >= 0 && s.getGuardianHealth() <= SOLO_GUARDED_PERCENT
			&& s.getLastStep() != Step.GO_TO_ALTAR && !soloReplacesGuardian(s, c) ? 1 : 0;
		int overcharged = guardiansOf(s, CellTier.OVERCHARGED) - going;
		if (overcharged >= 1 && barrierRank >= CellTier.OVERCHARGED.getRank() && s.powerPercent() >= SOLO_FINISH_PERCENT && soloShort(s) == 0
			&& (s.powerPercent() >= RUMBLE_PERCENT || !guardianMissing(s, c)))
		{
			return true;
		}
		return overcharged >= 1 && guardiansOf(s, CellTier.STRONG) - going >= Math.min(2, Math.min(c.getDesiredGuardians(), s.getGuardiansMax()))
			&& barrierRank >= (overcharged >= 2 ? CellTier.STRONG : CellTier.OVERCHARGED).getRank();
	}

	/**
	 * Solo: behind a strong barrier the creatures seldom reach a guardian half gone, so waiting for it to fall holds the
	 * power for minutes. With the cell to replace it in hand the stones go in, and the cell follows once it falls.
	 */
	private static boolean soloReplacesGuardian(Snapshot s, PlannerSettings c)
	{
		BarrierState barrier = soloBarrier(s, c);
		return s.getChargedCell() != null && s.getChargedCell().isAtLeast(CellTier.STRONG) && barrier != null
			&& barrier.getTier().isAtLeast(CellTier.STRONG) && barrier.getEstimatedPercent() >= SOLO_REPLACED_BARRIER_PERCENT;
	}

	// Guardians standing of this tier or better.
	private static int guardiansOf(Snapshot s, CellTier tier)
	{
		int n = 0;
		for (CellTier guardian : s.getGuardianTiers())
		{
			if (guardian.isAtLeast(tier))
			{
				n++;
			}
		}
		return n;
	}

	/**
	 * Whether this round is over as far as a portal is concerned: the energy is maxed, or the
	 * rift closes before the portal would, so a visit now is for the next round. Never in solo,
	 * where the rift only closes if the player keeps powering the Great Guardian.
	 */
	private static boolean graceTime(Snapshot s, PlannerSettings c)
	{
		if (c.getStrategy() == Strategy.SOLO || c.isLeaveAfterGame())
		{
			return false;
		}
		// Stones handed in until the rift closes, 19 s after fully charged, still count.
		int close = s.getSecondsToClose() < 0 ? -1 : s.getSecondsToClose() + FULL_TO_CLOSE_SECONDS;
		int left = s.getPortalSecondsRemaining();
		// The close estimate drifts by seconds each tick: once judged, the judgement holds
		// until the estimate has moved a few seconds the other way.
		Step last = s.getLastStep();
		boolean wasGrace = last == Step.WAIT_TO_LEAVE || last == Step.POWER_UP || last == Step.DEPOSIT_RUNES || last == Step.PRE_TAKE_CELLS
			|| last == Step.PRE_REPAIR_POUCHES;
		int slack = wasGrace ? 5 : last == Step.ENTER_PORTAL && s.capacity() >= c.getPortalMinCapacity() ? -5 : 0;
		return s.energyCapped() || (close >= 0 && close <= (left >= 0 ? left : 30) + GRACE_MARGIN_SECONDS + slack);
	}

	// With a full load in hand and the time to craft it and hand it in, an altar is worth more than waiting
	// inside a portal, which has no room left to fill either.
	private static boolean lastLoadFits(Snapshot s, PlannerSettings c)
	{
		if (s.getLocation() != Location.TEMPLE || s.hasStones() || s.energyCapped() || s.getSecondsToClose() < 0
			|| s.essenceTotal() < MIN_TRIP_ESSENCE)
		{
			return false;
		}
		// Sent out with part of one, or in the middle of crafting it as the portal opens, that is the last load.
		boolean begun = s.getLastStep() == Step.LEAVE_HUGE_REMAINS || s.getLastStep() == Step.GO_TO_ALTAR
			|| s.getLastStep() == Step.CRAFT_ESSENCE || s.getLastStep() == Step.FILL_POUCHES;
		if (s.capacity() >= c.getPortalMinCapacity() && !begun)
		{
			return false;
		}
		AltarChoice choice = AltarChooser.choose(s, c);
		// Out of the portal with it the player does not turn back in as the estimate of the close drifts.
		int margin = s.getLastStep() == Step.GO_TO_ALTAR ? -8 : s.getLastStep() == Step.LEAVE_HUGE_REMAINS ? 0 : 5;
		int toClose = s.getSecondsToClose() + FULL_TO_CLOSE_SECONDS;
		if (choice == null)
		{
			// The open pair is out of reach, but the next one opens in a moment, with time for a load from any altar.
			int change = s.getAltarSecondsRemaining();
			return change >= 0 && change <= NEXT_ALTARS_SECONDS
				&& toClose >= change + LAST_LOAD_SECONDS + (s.getLastStep() == Step.WAIT_FOR_ALTAR ? 5 : 10);
		}
		return toClose >= AltarChooser.tripSeconds(s, choice.getAltar()) + margin;
	}

	// Nothing more to earn this round. Solo carries on regardless: nobody else finishes the game.
	private static boolean energyDone(Snapshot s, PlannerSettings c)
	{
		return c.getStrategy() != Strategy.SOLO && s.energyCapped();
	}

	/**
	 * Solo: an altar trip without an uncharged cell brings back nothing to hold the barrier with. They
	 * are fetched before that, on the way to the workbench beside them: with an overcharged altar
	 * open there is no time for it.
	 */
	private static Instruction withCells(Snapshot s, PlannerSettings c, Instruction next)
	{
		// Back from an altar the player lands beside the table: a few seconds then, if the next altar waits for them.
		boolean onTheWay = next.getStep() == Step.GO_TO_ALTAR && walkSeconds(s, Target.UNCHARGED_CELL_TABLE, 30) <= SOLO_TABLE_NEAR_SECONDS
			&& s.getLastStep() != Step.GO_TO_ALTAR && (s.getAltarSecondsRemaining() < 0 || s.getAltarSecondsRemaining() >= SOLO_SWAP_CELL_SECONDS + SOLO_TABLE_NEAR_SECONDS);
		boolean idle = onTheWay || next.getStep() == Step.CRAFT_ESSENCE || next.getStep() == Step.MINE_FRAGMENTS || next.getStep() == Step.DEPOSIT_RUNES;
		if (c.getStrategy() == Strategy.SOLO && idle && pastOpening(s) && s.getUnchargedCells() <= SOLO_FEW_CELLS
			&& (s.getUnchargedCells() > 0 || s.getFreeSlots() > 0) && s.powerPercent() < 100 - MIN_TRIP_ESSENCE
			// One is enough for the last altar.
			&& (s.getUnchargedCells() == 0 || !soloOneLoadLeft(s, c)))
		{
			return Instruction.builder().step(Step.PRE_TAKE_CELLS).headline("Collect uncharged cells")
				.detail(s.getUnchargedCells() == 0 ? "You have none left" : "Only " + s.getUnchargedCells() + " left").target(Target.UNCHARGED_CELL_TABLE).build();
		}
		if (c.getStrategy() != Strategy.SOLO || next.getStep() != Step.GO_TO_ALTAR || !outOfCells(s) || soloWinsWithEssence(s, c))
		{
			return next;
		}
		return Instruction.builder().step(Step.PRE_TAKE_CELLS).headline("Collect uncharged cells")
			.detail("Then go to the altar").target(Target.UNCHARGED_CELL_TABLE).build();
	}

	private static boolean outOfCells(Snapshot s)
	{
		return s.getUnchargedCells() == 0 && s.getChargedCell() == null;
	}

	@Nullable
	private Instruction graceResupply(Snapshot s)
	{
		// With its time unknown the portal is entered as you are: no errand can be timed against it.
		return s.getPortalSecondsRemaining() >= 0 ? graceResupply(s, s.getPortalSecondsRemaining()) : null;
	}

	/**
	 * Next-round resupply that fits in {@code left} seconds before the portal must be entered.
	 * An errand under way keeps a few seconds of grace, as the walk shifts the estimate.
	 */
	@Nullable
	private Instruction graceResupply(Snapshot s, int left)
	{
		Step last = s.getLastStep();
		if (last == Step.POWER_UP || last == Step.DEPOSIT_RUNES || last == Step.PRE_TAKE_CELLS || last == Step.PRE_REPAIR_POUCHES)
		{
			left += 4;
		}
		if (s.hasStones() && errandFits(s, Target.GREAT_GUARDIAN, 10, 2, left))
		{
			return Instruction.builder().step(Step.POWER_UP).headline("Hand in your stones, then enter the portal")
				.detail("").target(Target.GREAT_GUARDIAN).items(STONE_ITEMS).urgency(Urgency.HIGH).build();
		}
		// Not with a slot to lock first: there is time for that after the portal.
		if (s.getDepositableRunes() > 0 && s.getRunesToLock().isEmpty() && errandFits(s, Target.DEPOSIT_POOL, 10, 2, left))
		{
			return depositRunes(s).toBuilder().headline("Deposit your runes, then enter the portal").urgency(Urgency.HIGH).build();
		}
		// Once the portal is open it comes first, and cells are fetched only when none are left,
		// as during a round. Until it opens, the wait is spent topping them up.
		boolean cellsShort = s.isPortalOpen() ? s.getUnchargedCells() == 0 : s.getUnchargedCells() < 10;
		if (cellsShort && errandFits(s, Target.UNCHARGED_CELL_TABLE, 10, 2, left))
		{
			return Instruction.builder().step(Step.PRE_TAKE_CELLS).headline("Collect uncharged cells, then enter the portal")
				.detail("").target(Target.UNCHARGED_CELL_TABLE).urgency(Urgency.HIGH).build();
		}
		// Astral Contact is as good inside: with the portal open it does not keep the player out here.
		if (pouchesWantRepair(s) && (s.canCastAstralContact() ? !s.isPortalOpen()
			: s.isAbyssalPearl() && errandFits(s, Target.APPRENTICE_CORDELIA, 15, REPAIR_SECONDS, left)))
		{
			return repairPouches(s).toBuilder().headline("Repair your pouches, then enter the portal").urgency(Urgency.HIGH).build();
		}
		return null;
	}

	/**
	 * Whether the walk to an errand, the errand itself and the walk on from there to the portal
	 * fit before the portal must be entered. The onward leg is measured from the errand when the
	 * portal is open, as the way there can lead away from it.
	 */
	// The pool is often passed on the way to an open portal, and each stack of runes takes a slot for essence in there. A longer
	// way round costs more than the slots give. Once begun, it is finished.
	// The portal fills all there is room for, so what is crafted for it saves nothing in there.
	private static boolean portalFillsAll(Snapshot s, PlannerSettings c)
	{
		return c.getStrategy() != Strategy.SOLO && s.capacity() + s.essenceTotal() <= PORTAL_FILLS_ESSENCE;
	}

	// With enough for a trip in hand: the altar that still leaves the time to fill the bag in the portal.
	@Nullable
	private static AltarChoice altarBeforePortal(Snapshot s, PlannerSettings c, int left)
	{
		if (left < 0 && s.getLastStep() == Step.GO_TO_ALTAR)
		{
			// Its time is not known yet for the tick in which it opens.
			left = PORTAL_OPEN_SECONDS;
		}
		// The altars let nobody in with stones.
		if (s.hasStones() || left < 0 || s.essenceTotal() < (s.getLastStep() == Step.GO_TO_ALTAR ? MIN_BEGUN_TRIP_ESSENCE : MIN_TRIP_ESSENCE) || !portalFillsAll(s, c))
		{
			return null;
		}
		AltarChoice choice = AltarChooser.choose(s, c);
		// Both run down on the way there, and in steps of their own.
		int needed = LEFT_OF_PORTAL_SECONDS - (s.getLastStep() == Step.GO_TO_ALTAR ? 4 : 0);
		return choice != null && AltarChooser.tripSeconds(s, choice.getAltar()) + needed <= left ? choice : null;
	}

	private static boolean poolOnTheWay(Snapshot s)
	{
		if (s.getDepositableRunes() == 0 || !s.getRunesToLock().isEmpty() || !errandFits(s, Target.DEPOSIT_POOL, 10, 1, s.getPortalSecondsRemaining()))
		{
			return false;
		}
		Integer onward = s.getPortalTicks().get(Target.DEPOSIT_POOL);
		int longer = walkSeconds(s, Target.DEPOSIT_POOL, 10) + 1 + (onward == null ? 10 : (int) Math.round(onward / 2.0 * 0.6)) - walkSeconds(s, Target.PORTAL, 0);
		return longer <= POOL_DETOUR_SECONDS + (s.getLastStep() == Step.DEPOSIT_RUNES ? 3 : 0);
	}

	private static boolean errandFits(Snapshot s, Target errand, int walkDefault, int errandSeconds, int left)
	{
		Integer onward = s.getPortalTicks().get(errand);
		int onwardSeconds = onward == null ? walkSeconds(s, Target.PORTAL, 15) : (int) Math.round(onward / 2.0 * 0.6);
		return walkSeconds(s, errand, walkDefault) + errandSeconds + onwardSeconds + 3 <= left;
	}

	private Instruction afterStones(Snapshot now, PlannerSettings c)
	{
		// Solo: they go in before the altar, so the one named is the one that is best with their energy.
		Snapshot s = c.getStrategy() != Strategy.SOLO || !now.hasStones() ? now
			: now.toBuilder().elementalEnergy(now.energyWithStones(Alignment.ELEMENTAL)).catalyticEnergy(now.energyWithStones(Alignment.CATALYTIC)).build();
		// A cell kept back at the start is spent after the opening run, not on the way out.
		if (s.getChargedCell() != null && (!openingRunUnderway(s, c) || anyBarrierCritical(s, c)))
		{
			Instruction cell = cellPlan(s, c);
			if (cell != null)
			{
				return cell;
			}
		}

		if (energyDone(s, c))
		{
			return Instruction.builder().step(Step.IDLE_DEFEND).headline("Energy maxed")
				.detail("Keep barriers and guardians up").urgency(Urgency.INFO).build();
		}

		if (c.getStrategy() == Strategy.MASS)
		{
			return massPlan(s, c);
		}

		if (soloOneLoadLeft(s, c) && (!soloWinsWithEssence(s, c) || soloFillsUp(s, c)) && s.getFragments() > 0 && s.capacity() > 0
			&& !(soloRunGoesOn(s, c) && soloCellRun(s, c) != null))
		{
			return craftEssence(s, c);
		}
		AltarChoice cellRun = soloCellRun(s, c);
		if (cellRun != null)
		{
			return goToAltar(s, cellRun, "For the cell: your defences come first - "
				+ (s.essenceTotal() > 0 ? cellRun.getReason() : cellRun.getAltar().getCellTier().getLabel() + " cell - No essence needed"));
		}
		if (soloWinsWithEssence(s, c))
		{
			Instruction trip = altarTrip(s, c, s.essenceTotal());
			if (trip.getStep() == Step.GO_TO_ALTAR)
			{
				return trip;
			}
		}
		Instruction inTime = soloTripBeforePortal(s, c);
		if (inTime != null)
		{
			return inTime;
		}
		Instruction wait = soloBeforePortal(s, c);
		if (wait != null)
		{
			return wait;
		}
		Instruction bide = soloBide(s, c);
		if (bide != null)
		{
			return bide;
		}
		Instruction prepare = soloPrepare(s, c);
		if (prepare != null)
		{
			return prepare;
		}

		int essence = s.essenceTotal();
		boolean full = s.capacity() == 0;
		boolean nothingToCraft = s.getFragments() == 0;
		if (essence >= MIN_TRIP_ESSENCE && !craftingUnderway(s)
			&& ((nothingToCraft && s.capacity() < MIN_MINING_LEG) || !topUpWorthIt(s, essence)))
		{
			full = true;
		}
		if (essence > 0 && (full || (nothingToCraft && essence >= MIN_TRIP_ESSENCE)))
		{
			Instruction trip = altarTrip(s, c, essence);
			if (trip.getStep() != Step.WAIT_FOR_ALTAR || AltarChooser.tooFar(s, c))
			{
				return trip;
			}
			if (c.getStrategy() == Strategy.SOLO && AltarChooser.choose(s, c) != null)
			{
				// It says which altar is passed up and why, where a plain wait would look like none being open.
				return trip;
			}
			// Continue mining/crafting while all altars are unavailable.
			if (s.getFragments() > 0 && s.capacity() == 0)
			{
				return mineWhileWaitingForAltar(s, c);
			}
			if (s.getFragments() == 0 && (s.capacity() < MIN_MINING_LEG || soloWaitsOutWeak(s, c)))
			{
				// Preserve the specific weak-altar wait instruction.
				if (AltarChooser.choose(s, c) != null)
				{
					return trip;
				}
				return s.getFreeSlots() > 0 ? mineWhileWaitingForAltar(s, c) : waitForAltar(s, c);
			}
		}

		if (s.getFragments() > 0 && s.capacity() > 0 && (essence == 0 || topUpWorthIt(s, essence) || craftingUnderway(s)))
		{
			if (craftingUnderway(s))
			{
				return craftEssence(s, c);
			}
			Instruction mine = openingMine(s, c);
			if (mine == null)
			{
				mine = midGameMine(s, c);
			}
			if (mine != null)
			{
				return mine;
			}
			return craftEssence(s, c);
		}
		if (s.getFragments() > 0 && s.capacity() == 0)
		{
			boolean deposit = s.getDepositableRunes() > 0;
			return Instruction.builder().step(Step.FREE_SPACE).headline("Make room for essence")
				.detail(deposit ? "Deposit runes or use your cell" : "Use your cell or drop an item")
				.target(deposit ? Target.DEPOSIT_POOL : Target.NONE).build();
		}

		Instruction portalWait = portalWait(s, c);
		if (portalWait != null)
		{
			return portalWait;
		}
		if (c.getStrategy() == Strategy.SOLO && !s.isAnyPortalThisGame() && !altarsOpen(s) && s.getEssence() == 0)
		{
			return soloOpeningMine(s);
		}
		// The opening run is the configured size; with the altars open a run is a load.
		return mineLoad(s, c, s.isAnyPortalThisGame() || altarsOpen(s) ? loadFragments(s, c) : c.getOpeningFragmentTarget());
	}

	private Instruction massPlan(Snapshot s, PlannerSettings c)
	{
		AltarChoice choice = s.essenceTotal() > 0 ? AltarChooser.choose(s, c) : null;
		int rot = s.getAltarSecondsRemaining();
		// Mass: the only usable altar is the type already over the balance, the points of which buy nothing without the
		// other. The next pair, at most 20 s away, often brings one of the other type: meanwhile the rest of the plan goes on.
		if (c.getStrategy() == Strategy.MASS && choice != null && rot >= 0 && rot <= BALANCE_WAIT_SECONDS && s.getLastStep() != Step.GO_TO_ALTAR
			&& !choice.isViaTalisman() && AltarChooser.overSupplied(choice, s, c, s.essenceTotal()) && !AltarChooser.otherUsable(choice, s)
			&& worthSkipping(s, c, choice, rot, s.capacity()))
		{
			Instruction without = massPlan(s, c, true);
			String skip = "Skip " + choice.getAltar().getLabel().toLowerCase();
			String why = "You are short of " + choice.getAltar().getAlignment().other().getLabel().toLowerCase() + " points";
			if (without.getStep() == Step.WAIT_FOR_ALTAR)
			{
				return without.toBuilder().headline(skip + ", next altars in " + rot + "s").detail(why).build();
			}
			// Not said at the bench if the load being crafted will be taken there after all.
			return without.getDetail().isEmpty() && worthSkipping(s, c, choice, rot, s.capacity() - s.getFragments()) ? without.toBuilder().detail(skip + ": " + why.toLowerCase()).build() : without;
		}
		return massPlan(s, c, false);
	}

	/**
	 * Not an overcharged altar, whose cell is worth a trip by itself; not with a full load that would still be in hand
	 * when the next portal opens; and not when the game may end before the next pair's load is handed in.
	 */
	private static boolean worthSkipping(Snapshot s, PlannerSettings c, AltarChoice choice, int rot, int room)
	{
		if (choice.getAltar().getCellTier() == CellTier.OVERCHARGED)
		{
			return false;
		}
		int later = rot + (int) Math.round(AltarChooser.tripSeconds(s, choice.getAltar())) + SKIP_SPARE_SECONDS;
		int eta = s.getSecondsToNextPortal();
		if (room < c.getPortalMinCapacity() && (s.isPortalOpen() || (eta >= 0 && eta <= later)))
		{
			return false;
		}
		return s.getSecondsToClose() < 0 || s.getSecondsToClose() + FULL_TO_CLOSE_SECONDS > later;
	}

	private Instruction massPlan(Snapshot s, PlannerSettings c, boolean skipAltar)
	{
		int essence = s.essenceTotal();
		int room = s.capacity();
		int fragments = s.getFragments();
		// Stones handed in after fully charged still count, until the rift closes. Before the first altars
		// open nobody can power up, so an estimate then is no more than noise.
		int close = s.getSecondsToClose() < 0 || (!altarsOpen(s) && !s.isAnyPortalThisGame()) ? -1 : s.getSecondsToClose() + FULL_TO_CLOSE_SECONDS;

		if (s.getUnchargedCells() == 0 && s.getChargedCell() == null && essence == 0
			&& walkSeconds(s, Target.UNCHARGED_CELL_TABLE, 30) <= 12)
		{
			return Instruction.builder().step(Step.PRE_TAKE_CELLS).headline("Collect uncharged cells")
				.detail("")
				.target(Target.UNCHARGED_CELL_TABLE).build();
		}

		AltarChoice choice = essence > 0 && !skipAltar ? AltarChooser.choose(s, c) : null;
		// The last few essence of a load are finished first: the next pair is seconds away at best.
		boolean finishing = craftingUnderway(s) && fragments > 0 && room > 0;
		if (essence >= MIN_TRIP_ESSENCE && choice == null && !finishing && !topUpWorthIt(s, essence) && (skipAltar || AltarChooser.tooFar(s, c)))
		{
			return waitInCentre(s);
		}
		boolean lastPortal = noTripAfterPortal(s, close);
		Instruction quick = lastPortal ? null : tripBeforePortal(s, c, s.getSecondsToNextPortal(), close);
		if (quick != null)
		{
			return quick;
		}
		// Fall through to mining/crafting when no altar can accept the load.
		if (essence > 0 && choice == null && (room == 0 || (fragments == 0 && room < MIN_MINING_LEG)))
		{
			if (fragments > 0 || s.getFreeSlots() > 0)
			{
				return mineWhileWaitingForAltar(s, c);
			}
			return waitForAltar(s, c);
		}
		if (essence > 0 && choice != null)
		{
			int trip = (int) Math.round(AltarChooser.tripSeconds(s, choice.getAltar()));
			boolean canTopUp = room > 0 && fragments > 0 && (topUpWorthIt(s, essence) || craftingUnderway(s));
			if (canTopUp)
			{
				int craftable = Math.min(fragments, room);
				int craftSeconds = (int) Math.round(craftable / s.getCraftPerTick() * 0.6) + walkSeconds(s, Target.WORKBENCH, 10);
				// Once the trip is under way, walking shifts both estimates by a second or so:
				// there must be comfortable time before the portal and the close alike before the plan
				// turns back from the altar for more; the checklist is as sticky.
				boolean going = s.getLastStep() == Step.GO_TO_ALTAR;
				int slack = going ? 5 : 0;
				int closeSlack = going || preppingForClose(s) || s.getLastStep() == Step.WAIT_FOR_PORTAL ? 5 : 0;
				boolean missesPortal = !lastPortal && s.getSecondsToNextPortal() >= 0 && s.getSecondsToNextPortal() < craftSeconds + trip + slack
					&& room + craftable >= c.getPortalMinCapacity();
				boolean missesClose = close >= 0 && close < craftSeconds + trip + 5 + closeSlack;
				// An in-progress top-up is interrupted only by the portal or close.
				if (!missesPortal && !missesClose)
				{
					// The last load is said as such whether or not all of it fits: the line between the two is crossed with every essence.
					return lastPortal && craftingUnderway(s) ? craftThenGo(s, c, choice, craftable, "Rift closes in ~" + close + "s") : craftEssence(s, c);
				}
				// A trip under way is not turned back for less than a real top-up.
				int minWorth = craftingUnderway(s) ? 1 : s.getLastStep() == Step.GO_TO_ALTAR ? MIN_TOPUP : 3;
				if (missesPortal && missesClose)
				{
					Instruction last = lastPortalOrTrip(s, c, essence, craftable, trip, close);
					if (last != null)
					{
						return last;
					}
				}
				if (!missesPortal && missesClose)
				{
					// The whole load does not fit before the close, but part of it may: craft
					// what the time allows rather than leaving the bench with a few essence.
					int affordable = (int) Math.floor(Math.max(0, close - trip - walkSeconds(s, Target.WORKBENCH, 10) - 3) / 0.6 * s.getCraftPerTick());
					if (affordable >= minWorth)
					{
						return craftThenGo(s, c, choice, Math.min(affordable, craftable), "Rift closes in ~" + close + "s");
					}
					if (essence < MIN_TOPUP && !going)
					{
						// A trip with a handful of essence is worth less than preparing for the next round.
						return stayForClose(s, c, close);
					}
				}
				// Too few for a trip, or no altar to be reached before the portal opens: then the portal comes first.
				int toAltar = walkSeconds(s, choice.getAltar());
				boolean portalFirst = essence < MIN_TRIP_ESSENCE || (!going && s.getSecondsToNextPortal() < toAltar + INSIDE_BEFORE_PORTAL_SECONDS && room >= c.getPortalMinCapacity());
				if (missesPortal && !missesClose && !portalFirst)
				{
					// The whole load does not fit before the portal, but part of it may: crafting goes on until
					// it is time to go and still be back for it.
					int fit = (int) Math.floor(Math.max(0, s.getSecondsToNextPortal() - trip - walkSeconds(s, Target.WORKBENCH, 10) - BACK_FOR_PORTAL_SECONDS) / 0.6 * s.getCraftPerTick());
					if (fit >= minWorth)
					{
						return craftThenGo(s, c, choice, Math.min(fit, craftable), "Before the portal in ~" + s.getSecondsToNextPortal() + "s");
					}
				}
				if (missesPortal && !missesClose && portalFirst)
				{
					// A full load is worth missing the portal for, but a few essence are not:
					// craft for the portal instead and stay near the centre once that is done.
					int eta = s.getSecondsToNextPortal();
					int affordable = (int) Math.floor(Math.max(0, eta - walkSeconds(s, Target.WORKBENCH, 10) - 3) / 0.6 * s.getCraftPerTick());
					// With enough for a trip by then, there is one before the portal.
					int few = MIN_TRIP_ESSENCE - essence;
					if (few > 0 && few <= craftable && craftOnlySeconds(s, few) + walkSeconds(s, Target.WORKBENCH, 10) + toAltar + INSIDE_BEFORE_PORTAL_SECONDS + 2 <= eta)
					{
						return craftThenGo(s, c, choice, few, "Before the portal in ~" + eta + "s");
					}
					if (affordable >= minWorth && (craftingUnderway(s) || !portalFillsAll(s, c)))
					{
						return craftSome(s, c, Math.min(affordable, craftable), "then take the portal", "Portal in ~" + eta + "s");
					}
					return portalPrep(s, c, eta);
				}
			}
			// The close estimate drifts by seconds: a trip under way is not abandoned for a
			// close only just too soon, and the checklist is not left for a trip only just possible.
			int closeSlack = s.getLastStep() == Step.GO_TO_ALTAR ? -5 : preppingForClose(s) ? 5 : 0;
			// The last stones have to be handed in by then as well.
			if (close >= 0 && close < (int) Math.round(AltarChooser.handInSeconds(s, choice.getAltar())) + closeSlack)
			{
				return stayForClose(s, c, close);
			}
			boolean weak = choice.getAltar().getCellTier() == CellTier.WEAK && choice.getCombination() == null;
			int rot = s.getAltarSecondsRemaining();
			// A walk to it under way goes on: turning round on it gains nothing.
			if (weak && !choice.isViaTalisman() && rot >= 0 && rot <= c.getWeakAltarWaitSeconds() && s.getLastStep() != Step.GO_TO_ALTAR)
			{
				return weakAltarWait(s, choice, rot);
			}
			return goToAltar(s, choice, choice.getReason());
		}

		int portalEta = s.getSecondsToNextPortal();
		// Both run down in steps of their own, so what was begun on either side of the line is kept to.
		Step before = s.getLastStep();
		int soonSlack = before == Step.CRAFT_ESSENCE || before == Step.PRE_POSITION || before == Step.PRE_TAKE_WEAK_CELL ? -5 : preppingForClose(s) || before == Step.WAIT_FOR_PORTAL ? 5 : 0;
		boolean portalSoon = portalEta >= 0 && room >= c.getPortalMinCapacity() && !(staysForPortal(s, c) && openingSecondsLeft(s, c) > 0)
			&& portalEta <= walkSeconds(s, Target.PORTAL, 15) + c.getPortalWarningSeconds()
			&& (close < 0 || close > portalEta + 30 - soonSlack);
		if (portalSoon)
		{
			// The last portal of the round: resupply for the next round before it opens. The
			// close estimate drifts, so the judgement sticks once made either way.
			if (lastPortal && fragments > 0 && room > 0)
			{
				// Nothing mined in there would be handed in, so what is in hand goes to an altar first.
				int count = craftableBeforeClose(s, close);
				// The preparation for the next game, once begun, is left only for a load worth it.
				if (count > 0 && essence + count >= (preppingForClose(s) ? MIN_LOAD_IN_HAND : MIN_TRIP_ESSENCE))
				{
					return craftSome(s, c, count, "then go to an altar", "Rift closes in ~" + close + "s");
				}
			}
			int trip = (int) Math.round(AltarChooser.tripSeconds(s, Altar.AIR));
			int lastSlack = preppingForClose(s) ? 5 : s.getLastStep() == Step.WAIT_FOR_PORTAL || s.getLastStep() == Step.MINE_FRAGMENTS ? -5 : 0;
			if (close >= 0 && close < portalEta + PORTAL_VISIT_SECONDS + trip + lastSlack)
			{
				Instruction prep = graceResupply(s, portalEta + 30);
				if (prep != null)
				{
					return prep;
				}
			}
			// Exclude the changing walk distance to avoid alternating instructions while moving.
			int craftSeconds = fragments > 0 ? (int) Math.round(Math.min(fragments, room) / s.getCraftPerTick() * 0.6) : Integer.MAX_VALUE;
			if (fragments > 0 && s.getDepositableRunes() > 0 && s.getFreeSlots() < Math.min(fragments, room))
			{
				craftSeconds += walkSeconds(s, Target.DEPOSIT_POOL, 10) + 3;
			}
			// Once begun it goes on until the portal opens, instead of sending the player off again as the seconds run down.
			// Nor is mining by the entrance broken off for the few fragments it gives.
			// From the pool, where it has yet to begin, only for a few essence at least.
			boolean begun = craftingUnderway(s)
				&& (s.getLastStep() != Step.DEPOSIT_RUNES || portalEta >= walkSeconds(s, Target.WORKBENCH, 10) + MIN_CRAFT_BEFORE_PORTAL_SECONDS);
			if (fragments > 0 && room > 0 && !miningByEntrance(s) && (craftSeconds <= portalEta || begun) && ((begun && essence > 0) || !portalFillsAll(s, c)))
			{
				return beforeThePortal(craftEssence(s, c), portalEta);
			}
			// With a load in hand and new altars before the portal, the player stays near them: the bench, then the centre.
			int rot = s.getAltarSecondsRemaining();
			if (essence >= MIN_TRIP_ESSENCE && choice == null && !skipAltar && rot >= 0 && rot <= ALTARS_BEFORE_PORTAL_SECONDS && rot < portalEta)
			{
				return fragments > 0 && room > 0 && walkSeconds(s, Target.WORKBENCH, 10) < rot ? craftEssence(s, c) : waitInCentre(s);
			}
			return portalPrep(s, c, portalEta);
		}

		if (fragments > 0 && room > 0 && (essence == 0 || topUpWorthIt(s, essence) || craftingUnderway(s)))
		{
			if (craftingUnderway(s))
			{
				return craftEssence(s, c);
			}
			int craftable = Math.min(fragments, room);
			int craftSeconds = (int) Math.round(craftable / s.getCraftPerTick() * 0.6) + walkSeconds(s, Target.WORKBENCH, 10);
			int trip = (int) Math.round(AltarChooser.tripSeconds(s, s.getActiveCatalytic() != null ? s.getActiveCatalytic() : Altar.AIR));
			int eta = s.getSecondsToNextPortal();
			boolean portalBlocks = eta >= 0 && eta < craftSeconds + trip && room + craftable >= c.getPortalMinCapacity();
			// The close estimate drifts: a run under way is not cut short for a close only just
			// too near, and the checklist is not left for a close only just far enough.
			int closeSlack = s.getLastStep() == Step.MINE_FRAGMENTS ? -5 : preppingForClose(s) ? 5 : 0;
			if (portalBlocks && close >= 0 && close < craftSeconds + trip + 5 + closeSlack)
			{
				Instruction last = lastPortalOrTrip(s, c, essence, craftable, trip, close);
				if (last != null)
				{
					return last;
				}
			}
			if (close >= 0 && close < craftSeconds + trip)
			{
				int affordable = (int) Math.floor(Math.max(0, close - trip - walkSeconds(s, Target.WORKBENCH, 10) - 3) / 0.6 * s.getCraftPerTick());
				if (affordable < 3 || (preppingForClose(s) && affordable < MIN_MINING_LEG))
				{
					return stayForClose(s, c, close);
				}
				return craftSome(s, c, Math.min(affordable, craftable), "then go", "Rift closes in ~" + close + "s");
			}
			if (massOpeningRun(s, c))
			{
				// The opening run mines to its target, or until it is time to be back for the first altars.
				if (openingSecondsLeft(s, c) == 0 && (fragments >= PlannerSettings.MIN_FRAGMENTS_TO_CRAFT || staysForPortal(s, c)))
				{
					return craftEssence(s, c);
				}
			}
			else if (!altarsOpen(s) && !s.isAnyPortalThisGame())
			{
				// Before the first altars open: craft once they are within the craft window, but
				// no earlier than the load needs: with the pouches already full, a short craft can wait.
				int rot = s.getAltarSecondsRemaining();
				boolean windowOpen = rot >= 0 && rot <= c.getCraftWindowSeconds() && rot <= craftSeconds + 8;
				if (fragments >= c.getOpeningFragmentTarget() || (windowOpen && fragments >= PlannerSettings.MIN_FRAGMENTS_TO_CRAFT))
				{
					return craftEssence(s, c);
				}
			}
			else
			{
				// With the altars open a run is a full load: they change every 20 s, so there is
				// no pair to craft in time for, and the run is cut short only for the portal.
				int remaining = room - fragments;
				int slack = s.getLastStep() == Step.MINE_FRAGMENTS ? 5 : 0;
				boolean portalTooSoon = s.getSecondsToNextPortal() >= 0
					&& legSeconds(s, remaining) + craftOnlySeconds(s, craftable) + trip > s.getSecondsToNextPortal() + slack;
				// What is in hand is crafted first: a walk back to the remains for the rest of a load is mostly
				// cut short by the next portal, and any amount is worth crafting in the last seconds before one.
				// A run under way is finished.
				// The parts, once begun, are not left for the few fragments they gave.
				boolean beforePortal = s.getSecondsToNextPortal() >= 0 && s.getSecondsToNextPortal() <= CRAFT_BEFORE_PORTAL_SECONDS
					&& !((miningByEntrance(s) || miningParts(s)) && fragments < MIN_LOAD_IN_HAND);
				boolean enoughInHand = fragments >= MIN_LOAD_IN_HAND && s.getLastStep() != Step.MINE_FRAGMENTS;
				if (fragments >= room || enoughInHand || beforePortal
					|| (fragments >= PlannerSettings.MIN_FRAGMENTS_TO_CRAFT && portalTooSoon))
				{
					return beforePortal ? beforeThePortal(craftEssence(s, c), s.getSecondsToNextPortal()) : craftEssence(s, c);
				}
			}
		}

		// The opening run is the configured size, also once the altars open while it is under
		// way; later runs mine what the rest of the game can use, so the remains are visited as
		// few times as possible.
		boolean opening = massOpeningRun(s, c)
			|| (!s.isAnyPortalThisGame() && s.getActiveElemental() == null && s.getActiveCatalytic() == null);
		int target = opening ? c.getOpeningFragmentTarget() : Math.max(room, PlannerSettings.MIN_FRAGMENTS_TO_CRAFT);
		if (close >= 0)
		{
			int affordable = fragmentsUntilClose(s, c, target - fragments, close);
			// Use a higher threshold to start mining than to continue an existing run.
			int floor = fragments == 0 ? MIN_MINING_LEG : 5;
			// Use the same hysteresis when leaving next-round preparation.
			if (fragments + affordable < floor || (preppingForClose(s) && fragments + affordable < 2 * MIN_MINING_LEG))
			{
				return stayForClose(s, c, close);
			}
			if (fragments >= 5 && affordable < MIN_MINING_LEG && room > 0)
			{
				return craftEssence(s, c);
			}
			target = opening ? Math.min(target, Math.max(5, fragments + affordable)) : Math.max(5, fragments + affordable);
		}
		// The large remains are too far to be back from in time for the portal.
		boolean atLarge = s.getLastStep() == Step.MINE_FRAGMENTS && s.getLastTarget() == Target.LARGE_REMAINS;
		if (!opening && !atLarge && portalEta >= 0 && portalEta <= STAY_NEAR_PORTAL_SECONDS && room >= c.getPortalMinCapacity())
		{
			return portalPrep(s, c, portalEta);
		}
		if (fragments > 0 && room > 0 && (fragments >= target || !miningLegWorthIt(s, target - fragments)))
		{
			return craftEssence(s, c);
		}
		Instruction mine = mineFragments(s, c, target);
		if (!massOpeningRun(s, c))
		{
			return mine;
		}
		if (staysForPortal(s, c))
		{
			mine = mine.toBuilder().detail(mine.getDetail() + " - Until the portal").untilPortal(true).build();
		}
		return leaveNotice(mine, openingSecondsLeft(s, c));
	}

	private static Instruction leaveNotice(Instruction mine, int left)
	{
		return left > 0 && left <= OPENING_NOTICE_SECONDS
			? mine.toBuilder().detail(mine.getDetail() + " - Leave in " + left + "s").leaveInSeconds(left).build() : mine;
	}

	/**
	 * Mass: how long the opening run can still go on, to be back at the bench with a small load crafted as
	 * the first altars open; -1 if unknown. The walk is measured from the remains, so it holds on the way back.
	 */
	private static int openingSecondsLeft(Snapshot s, PlannerSettings c)
	{
		if (staysForPortal(s, c))
		{
			return Math.max(0, s.getSecondsToNextPortal() - openingReturnSeconds(s, c) + LATE_BACK_SECONDS);
		}
		if (altarsOpen(s))
		{
			return 0;
		}
		int rot = s.getAltarSecondsRemaining();
		if (rot < 0)
		{
			return -1;
		}
		if (c.getStrategy() == Strategy.MASS && c.getLeaveMineSeconds() > 0)
		{
			return Math.max(0, rot - c.getLeaveMineSeconds());
		}
		return Math.max(0, rot - openingReturnSeconds(s, c) - openingCraftSeconds(s));
	}

	private static int openingReturnSeconds(Snapshot s, PlannerSettings c)
	{
		Target remains = miningTarget(s, c.getOpeningFragmentTarget() - s.getFragments());
		return returnSeconds(s, remains, 15) + (remains == Target.LARGE_REMAINS ? RUBBLE_SECONDS : 0);
	}

	private static int openingCraftSeconds(Snapshot s)
	{
		return craftOnlySeconds(s, Math.min(s.capacity(), OPENING_LOAD));
	}

	/**
	 * Mass, joined during the opening: with less to show than a full load and the small one on top by the time to leave for
	 * the first altars, the mining goes on until the first portal instead. Judged by the fragments there are or would be
	 * at that time, so that it stays as it is while they add up.
	 */
	private static boolean staysForPortal(Snapshot s, PlannerSettings c)
	{
		if (!massOpeningRun(s, c) || s.isPortalOpen() || s.getSecondsToNextPortal() < 0 || s.getSecondsSinceStart() < 0)
		{
			return false;
		}
		double left = FIRST_ALTARS_SECONDS - s.getSecondsSinceStart() - openingReturnSeconds(s, c) - openingCraftSeconds(s);
		// Settled by the time to leave: the rate and the walk it is judged by go on changing a little.
		if (left <= 0 && (s.isLastUntilPortal() || s.getLastStep() == Step.MINE_FRAGMENTS || s.getLastStep() == Step.CRAFT_ESSENCE))
		{
			return s.isLastUntilPortal();
		}
		if (left > 0)
		{
			left = Math.max(0, left - walkSeconds(s, miningTarget(s, c.getOpeningFragmentTarget() - s.getFragments()), 0));
		}
		double then = s.getFragments() + left / 0.6 * s.getFragmentsPerTick();
		return then < s.capacity() + OPENING_LOAD + (s.isLastUntilPortal() ? STAY_SLACK_FRAGMENTS : 0);
	}

	private static boolean preppingForClose(Snapshot s)
	{
		Step last = s.getLastStep();
		return last == Step.DEPOSIT_RUNES || last == Step.PRE_TAKE_CELLS || last == Step.PRE_REPAIR_POUCHES
			|| last == Step.PRE_TAKE_WEAK_CELL || last == Step.PRE_POSITION;
	}

	/**
	 * How many more fragments can still be mined, crafted and taken to an altar before the
	 * close. The first inventory load costs one altar trip; each further load costs another,
	 * and every portal expected before the close takes its visit and its own trip out of
	 * the budget. Only the walk out and back is measured from the remains, so the answer
	 * does not shrink with every step taken towards them.
	 */
	private static int fragmentsUntilClose(Snapshot s, PlannerSettings c, int needed, int close)
	{
		Target remains = miningTarget(s, needed);
		double rate = remains == Target.LARGE_REMAINS ? s.getFragmentsPerTick() : s.getPartsPerTick();
		double perFragment = 0.6 / rate + 0.6 / s.getCraftPerTick();
		int trip = (int) Math.round(AltarChooser.tripSeconds(s, Altar.AIR));
		int overhead = walkSeconds(s, remains, 15) + returnSeconds(s, remains, 15) + trip + 5;
		int eta = s.getSecondsToNextPortal();
		if (eta >= 0)
		{
			// Whether a portal still fits before the close moves the budget by a whole visit,
			// and the close estimate drifts by seconds: lean towards the step under way.
			int slack = preppingForClose(s) ? 10 : s.getLastStep() == Step.MINE_FRAGMENTS ? -10 : 0;
			for (int at = eta; at + PORTAL_VISIT_SECONDS < close + slack; at += PORTAL_INTERVAL_SECONDS)
			{
				overhead += PORTAL_VISIT_SECONDS + trip;
			}
		}
		double available = Math.max(0, close - overhead);
		int load = Math.max(MIN_TOPUP, s.capacity());
		int first = (int) Math.floor(available / perFragment);
		if (first <= load)
		{
			return first;
		}
		return load + (int) Math.floor((available - load * perFragment) / (perFragment + (double) trip / load));
	}

	/** The next portal opens too late for what is mined in it to be handed in. Both estimates drift, so a load begun goes on. */
	private static boolean noTripAfterPortal(Snapshot s, int close)
	{
		int eta = s.getSecondsToNextPortal();
		Step last = s.getLastStep();
		int slack = last == Step.CRAFT_ESSENCE || last == Step.FILL_POUCHES || last == Step.GO_TO_ALTAR ? 6 : 0;
		return eta >= 0 && close >= 0 && close < eta + PORTAL_VISIT_SECONDS + (int) Math.round(AltarChooser.tripSeconds(s, Altar.AIR)) + slack;
	}

	// What can still be crafted, taken to an altar and handed in.
	private static int craftableBeforeClose(Snapshot s, int close)
	{
		int time = close - (int) Math.round(AltarChooser.handInSeconds(s, Altar.AIR)) - walkSeconds(s, Target.WORKBENCH, 10) - 3;
		return Math.min(Math.min(s.getFragments(), s.capacity()), (int) Math.floor(Math.max(0, time) / 0.6 * s.getCraftPerTick()));
	}

	/**
	 * Neither the next portal nor the close leaves time for the whole load and its trip. A trip
	 * with what can still be crafted and taken to an altar before the portal is worth it if
	 * that comes to more than a handful; otherwise this portal is the last of the round, so
	 * the time goes on next-round preparation and the portal is taken. Null means the essence
	 * already in hand justifies the trip on its own.
	 */
	@Nullable
	private Instruction lastPortalOrTrip(Snapshot s, PlannerSettings c, int essence, int craftable, int trip, int close)
	{
		int eta = s.getSecondsToNextPortal();
		if (close >= 0 && (close < eta || (noTripAfterPortal(s, close) && essence + craftableBeforeClose(s, close) >= MIN_TRIP_ESSENCE)))
		{
			// The rift closes before that portal comes, or too soon after it: the close alone sets the time left.
			return null;
		}
		if (s.getLastStep() == Step.GO_TO_ALTAR && essence >= MIN_TRIP_ESSENCE)
		{
			// On the way there with a small load: it goes on.
			return null;
		}
		int fit = (int) Math.floor(Math.max(0, eta - trip - walkSeconds(s, Target.WORKBENCH, 10) - 3) / 0.6 * s.getCraftPerTick());
		int crafted = Math.min(fit, craftable);
		if (essence + crafted > MIN_PRE_PORTAL_TRIP)
		{
			// A trip under way is not turned back for less than a real top-up.
			int minWorth = s.getLastStep() == Step.GO_TO_ALTAR ? MIN_TOPUP : 1;
			return crafted >= minWorth ? craftSome(s, c, crafted, "then go", "Portal in ~" + eta + "s") : null;
		}
		Instruction prep = graceResupply(s, eta + 30);
		return prep != null ? prep : portalPrep(s, c, eta);
	}

	private Instruction stayForClose(Snapshot s, PlannerSettings c, int close)
	{
		Instruction prep = c.isLeaveAfterGame() ? leaveGame(s, c) : preGame(s, c);
		return prep.toBuilder().detail("Rift closes in ~" + close + "s").build();
	}

	private static Instruction depositRunes(Snapshot s)
	{
		if (!s.getRunesToLock().isEmpty())
		{
			return Instruction.builder().step(Step.DEPOSIT_RUNES)
				.headline("Lock your " + names(s.getRunesToLock().values()) + " runes" + (s.getDepositableRunes() > 0 ? ", then deposit the rest" : ""))
				.detail("Right-click the pool and choose Deposit-items - Then right-click the runes and choose Lock-slot")
				.how("Right-click the pool and choose Deposit-items")
				.target(Target.DEPOSIT_POOL).lock(s.getRunesToLock().keySet()).build();
		}
		return Instruction.builder().step(Step.DEPOSIT_RUNES).headline("Deposit your runes")
			.detail(depositDetail(s))
			.target(Target.DEPOSIT_POOL).build();
	}

	// The pool takes every rune whose slot is not locked, the combination base rune included.
	private static String depositDetail(Snapshot s)
	{
		String base = s.getBaseRuneCount() <= 0 ? "" : s.getBaseRune().getLabel().toLowerCase();
		if (!base.isEmpty() && !s.getLockedRunes().contains(base))
		{
			return "To keep your " + base + " runes, lock their slot first - The pool takes every unlocked rune";
		}
		return s.getLockedRunes().isEmpty() || s.getRunesToDeposit().isEmpty() ? ""
			: "Your " + names(s.getRunesToDeposit()) + " runes are not locked";
	}

	// "air", "air and law", "air, law and astral".
	private static String names(Collection<String> runes)
	{
		List<String> all = new ArrayList<>(runes);
		String last = all.remove(all.size() - 1);
		return all.isEmpty() ? last : String.join(", ", all) + " and " + last;
	}

	private static Set<Integer> degradedPouches(Snapshot s)
	{
		Set<Integer> items = new HashSet<>();
		for (PouchState pouch : s.getPouches())
		{
			if (pouch.isDegraded())
			{
				items.add(pouch.getItemId());
			}
		}
		return items;
	}

	private static Set<Integer> pouchesWithSpace(Snapshot s)
	{
		Set<Integer> items = new HashSet<>();
		for (PouchState pouch : s.getPouches())
		{
			if (pouch.space() > 0)
			{
				items.add(pouch.getItemId());
			}
		}
		return items;
	}

	// Use fallback distances when pathfinding is unavailable.
	private static int walkSeconds(Snapshot s, Target target, int defaultSeconds)
	{
		Integer ticks = s.getTravelTicks().get(target);
		return ticks == null ? defaultSeconds : (int) Math.round(ticks / 2.0 * 0.6);
	}

	private static int walkSeconds(Snapshot s, Altar altar)
	{
		Integer tiles = s.getGuardianTravelTicks().get(altar);
		return tiles == null ? 0 : (int) Math.round(tiles / 2.0 * 0.6);
	}

	// Seconds from the target back to the workbench.
	private static int returnSeconds(Snapshot s, Target target, int defaultSeconds)
	{
		Integer ticks = s.getReturnTicks().get(target);
		return ticks == null ? walkSeconds(s, target, defaultSeconds) : (int) Math.round(ticks / 2.0 * 0.6);
	}

	private Instruction portalPrep(Snapshot s, PlannerSettings c, int portalEta)
	{
		// The pool is by the parts, and every rune kept takes a slot the portal's essence could have, if it
		// fills them all: with more room than it fills, a slot is worth less than the walk. Once begun, it is finished.
		if (s.getDepositableRunes() > 0 && (s.getFragments() == 0 || portalFillsAll(s, c) || s.capacity() <= s.getHugePerTick() * PORTAL_MINING_TICKS)
			&& (s.getLastStep() == Step.DEPOSIT_RUNES || portalEta >= walkSeconds(s, Target.DEPOSIT_POOL, 10)))
		{
			return depositRunes(s).toBuilder().detail("Portal in ~" + portalEta + "s").build();
		}
		// The portal is at most a few seconds further from the parts, so mining goes on until it opens.
		if (!miningByEntrance(s) && portalEta <= walkSeconds(s, Target.GUARDIAN_REMAINS_ENTRANCE, 10) + MIN_PORTAL_STINT_SECONDS)
		{
			return waitForPortal(portalEta);
		}
		return Instruction.builder().step(Step.MINE_FRAGMENTS).headline("Mine the guardian parts by the entrance")
			.detail(portalEta > 0 ? "Portal in ~" + portalEta + "s" : "The portal opens any moment")
			.target(Target.GUARDIAN_REMAINS_ENTRANCE).build();
	}

	/**
	 * Essence crafted before a portal is less to mine in it, so a load too big for the portal alone is in hand sooner: better than
	 * mining more fragments by the entrance, which have to be crafted later all the same. The reason is said, as it looks like a waste.
	 */
	private static Instruction beforeThePortal(Instruction craft, int portalEta)
	{
		return craft.getStep() != Step.CRAFT_ESSENCE || !craft.getDetail().isEmpty() ? craft
			: craft.toBuilder().detail("Portal in ~" + portalEta + "s: less to mine in there").build();
	}

	/**
	 * Mass, with fragments and nothing crafted as a portal comes near: a few essence to an altar and back about when it opens, rather
	 * than more fragments, which are mostly left over in the end. Only with a bag that the portal fills in any case. From the first
	 * essence to the last it keeps to the altar it has named.
	 */
	@Nullable
	private Instruction tripBeforePortal(Snapshot s, PlannerSettings c, int eta, int close)
	{
		int essence = s.essenceTotal();
		int craftable = Math.min(s.getFragments(), s.capacity());
		boolean going = s.getLastStep() == Step.GO_TO_ALTAR;
		Altar named = going || s.getLastStep() == Step.CRAFT_ESSENCE ? s.getLastAltar() : null;
		if (eta < 0 || eta > STAY_NEAR_PORTAL_SECONDS || (close >= 0 && close < eta) || craftable <= 0 || (essence >= MIN_TRIP_ESSENCE && named == null)
			|| s.hasStones() || !pastOpening(s) || !portalFillsAll(s, c))
		{
			return null;
		}
		Set<Altar> altars = new LinkedHashSet<>(Arrays.asList(s.getActiveElemental(), s.getActiveCatalytic()));
		altars.addAll(s.getTalismans());
		altars.remove(null);
		// One that shuts before the player is there is no altar, unless its talisman is in the bag.
		altars.removeIf(a -> AltarChooser.unusableReason(a, s) != null
			|| (!AltarChooser.byTalisman(a, s) && s.getAltarSecondsRemaining() >= 0 && walkSeconds(s, a) > s.getAltarSecondsRemaining() + (going ? 2 : 0)));
		if (going)
		{
			// Not called back for more essence.
			AltarChoice on = named == null || !altars.contains(named) || essence < MIN_BEGUN_TRIP_ESSENCE ? null : AltarChooser.at(named, s);
			return on == null ? null : goToAltar(s, on, on.getReason());
		}
		AltarChoice liked = AltarChooser.choose(s.toBuilder().essence(Math.max(s.getEssence(), MIN_TRIP_ESSENCE)).build(), c);
		// Once begun, it is not given up for a second or two lost on the way.
		int least = named != null ? MIN_BEGUN_TRIP_ESSENCE : MIN_TRIP_ESSENCE;
		Altar best = null;
		int most = 0;
		for (Altar altar : altars)
		{
			int load = essence + Math.min(craftable, essenceBeforePortal(s, altar, eta));
			boolean first = altar == named || (best != named && liked != null && altar == liked.getAltar());
			boolean bestFirst = best != null && (best == named || (altar != named && liked != null && best == liked.getAltar()));
			if (load >= least && (best == null || first || (!bestFirst && load > most)))
			{
				most = load;
				best = altar;
			}
		}
		if (best == null)
		{
			return null;
		}
		AltarChoice choice = AltarChooser.at(best, s);
		return most > essence ? craftThenGo(s, c, choice, most - essence, "Before the portal in ~" + eta + "s") : goToAltar(s, choice, choice.getReason());
	}

	// What can still be crafted for this altar, to be there while it is open and back a little after the portal opens at the latest.
	private static int essenceBeforePortal(Snapshot s, Altar altar, int eta)
	{
		Integer tiles = s.getGuardianTravelTicks().get(altar);
		int walk = walkSeconds(s, Target.WORKBENCH, 10) + (tiles == null ? 10 : (int) Math.round(tiles / 2.0 * 0.6)) + 1;
		double left = eta + AltarChooser.LATE_FOR_PORTAL_SECONDS - walk - altar.getInsideTicks() * 0.6;
		if (s.getAltarSecondsRemaining() >= 0 && !AltarChooser.byTalisman(altar, s))
		{
			left = Math.min(left, s.getAltarSecondsRemaining() - walk - 1);
		}
		return (int) Math.floor(Math.max(0, left) / 0.6 * s.getCraftPerTick());
	}

	private static boolean miningByEntrance(Snapshot s)
	{
		return s.getLastStep() == Step.MINE_FRAGMENTS && s.getLastTarget() == Target.GUARDIAN_REMAINS_ENTRANCE;
	}

	private static boolean miningParts(Snapshot s)
	{
		return s.getLastStep() == Step.MINE_FRAGMENTS && s.getLastTarget() == Target.GUARDIAN_REMAINS;
	}

	private static Instruction waitForPortal(int eta)
	{
		return Instruction.builder().step(Step.WAIT_FOR_PORTAL).headline("Portal opens in ~" + eta + "s")
			.detail("Stay by the Great Guardian").target(Target.CENTRE_WAIT).urgency(Urgency.INFO).build();
	}

	// Named only if it is still open by then.
	private Instruction craftThenGo(Snapshot s, PlannerSettings c, AltarChoice choice, int count, String detail)
	{
		int rot = s.getAltarSecondsRemaining();
		boolean open = rot < 0 || choice.isViaTalisman() || rot >= craftOnlySeconds(s, count) + walkSeconds(s, Target.WORKBENCH, 10) + walkSeconds(s, choice.getAltar()) + 2;
		Instruction craft = craftSome(s, c, count, open ? "then go to " + choice.getAltar().getLabel().toLowerCase() : "then go to an altar", detail);
		// Kept to once named, like one the player is on the way to.
		return open && craft.getStep() == Step.CRAFT_ESSENCE ? craft.toBuilder().altar(choice.getAltar()).build() : craft;
	}

	// Craft part of the load, filling pouches first when the inventory is full.
	private Instruction craftSome(Snapshot s, PlannerSettings c, int count, String then, String detail)
	{
		Instruction craft = craftEssence(s, c);
		if (craft.getStep() != Step.CRAFT_ESSENCE)
		{
			return craft;
		}
		return craft.toBuilder().headline("Craft " + count + " essence, " + then).detail(detail).build();
	}

	private static boolean soloAboutToFall(Snapshot s, PlannerSettings c)
	{
		return s.getGuardiansActive() == 0 || soloBarrier(s, c) == null || soloBarrierUnder(s, c, SOLO_KEEP_CELL_PERCENT);
	}

	private Instruction inAltar(Snapshot s, PlannerSettings c)
	{
		Altar altar = s.getAltarRoom();
		if (c.getStrategy() == Strategy.SOLO && altar != null && s.essenceTotal() <= 0 && !s.hasStones()
			&& s.getChargedCell() == null && s.getUnchargedCells() > 0)
		{
			return Instruction.builder().step(Step.CRAFT_RUNES).headline("Charge a cell at the " + altar.getLabel().toLowerCase() + " altar")
				.detail("No essence needed").target(Target.RUNIC_ALTAR).altar(altar).build();
		}
		if (altar != null && c.getStrategy() == Strategy.SOLO && s.getChargedCell() != null && s.getEssence() == 0 && s.pouchStored() > 0
			&& s.powerPercent() < SOLO_NEARLY_WON_PERCENT && !soloReady(s, c, soloBarrierRank(s, c)) && !soloWinsWithEssence(s, c)
			&& (s.pouchStored() > SOLO_BIG_POUCHES || soloAboutToFall(s, c)))
		{
			// What smaller pouches hold is crafted in two seconds, which only a defence about to fall does not have.
			// The same trip also keeps the power down: the cell may well be kept for the next guardian.
			boolean placed = cellPlan(s.toBuilder().location(Location.TEMPLE).altarRoom(null).build(), c) != null;
			return Instruction.builder().step(Step.LEAVE_ALTAR).headline("Leave through the portal now")
				.detail((placed ? "Your cell is needed" : "Your defences are not ready for more power") + " - Keep the essence in your pouches for later").target(Target.ALTAR_EXIT).urgency(Urgency.HIGH).build();
		}
		if (s.essenceTotal() <= 0 || altar == null)
		{
			return Instruction.builder().step(Step.LEAVE_ALTAR).headline("Leave through the portal")
				.detail("")
				.target(Target.ALTAR_EXIT).build();
		}
		// Only what is clicked as well: the altar takes the essence and the cell by itself.
		Set<Integer> items = new HashSet<>();
		StringBuilder detail = new StringBuilder();
		String headline;
		CombinationRune combo = AltarChooser.combinationAt(altar, s, c);
		// Not while the essence is still in the pouches: the spell lasts only twelve seconds.
		Spell spell = combo != null && s.getEssence() > 0 && !s.isMagicImbueActive() && s.canCastMagicImbue() ? Spell.MAGIC_IMBUE : null;
		if (combo != null)
		{
			headline = "Craft " + combo.getLabel().toLowerCase() + " runes";
			String base = s.getBaseRune().getLabel().toLowerCase();
			if (s.isMagicImbueActive() || s.canCastMagicImbue())
			{
				items.add(s.getBaseRune().getRuneItemId());
				detail.append(s.isMagicImbueActive() ? "Use " : "Cast Magic Imbue, then use ").append(base).append(" runes on the altar");
			}
			else
			{
				items.add(CombinationRune.talismanFor(s.getBaseRune()));
				detail.append("Use your ").append(base).append(" talisman on the altar");
			}
		}
		else
		{
			headline = "Craft at the " + altar.getLabel().toLowerCase() + " altar";
		}
		if (s.getEssence() == 0 && s.pouchStored() > 0)
		{
			headline = "Empty your pouches, then craft again";
			items.clear();
			for (PouchState pouch : s.getPouches())
			{
				if (pouch.getStored() > 0)
				{
					items.add(pouch.getItemId());
				}
			}
		}
		else if (s.pouchStored() > 0)
		{
			detail.append(detail.length() > 0 ? " - " : "").append(s.pouchStored()).append(" more in pouches");
		}
		return Instruction.builder().step(Step.CRAFT_RUNES).headline(headline).detail(detail.toString())
			.target(Target.RUNIC_ALTAR).altar(altar).items(items).spell(spell).combination(combo != null).build();
	}

	/**
	 * Inside the huge remains. During a round the load is mined and taken out; between rounds
	 * (the grace portal), or with no time left for a load, the wait is spent inside, to mine from the
	 * moment the next round starts. Nothing is mined for it before: the start takes all essence away.
	 */
	private Instruction inHugeRemains(Snapshot s, PlannerSettings c, boolean betweenRounds)
	{
		if (betweenRounds && s.hasStones() && s.getPhase() == GamePhase.CLOSING && !s.isGameLost() && !s.isPointsCredited())
		{
			return Instruction.builder().step(Step.LEAVE_HUGE_REMAINS).headline("Leave and hand in your stones")
				.detail("Before the rift closes").target(Target.PORTAL).items(STONE_ITEMS).urgency(Urgency.HIGH).build();
		}
		// Inside, what counts is whether a load can still be taken out, crafted and handed in, not when the portal closes.
		int toClose = s.getSecondsToClose() < 0 ? -1 : s.getSecondsToClose() + FULL_TO_CLOSE_SECONDS;
		boolean load = c.getStrategy() != Strategy.SOLO && !c.isLeaveAfterGame() && s.essenceTotal() >= MIN_TRIP_ESSENCE && !s.energyCapped() && toClose >= 0;
		// Back in with a load: no altar was near enough for it.
		boolean backIn = s.getLastStep() == Step.ENTER_PORTAL || toldToStay(s);
		boolean stay = betweenRounds
			|| (load ? toClose < LAST_LOAD_SECONDS + (s.getLastStep() == Step.LEAVE_HUGE_REMAINS ? -5 : backIn ? 12 : 0)
			: graceTime(s, c) || (c.getStrategy() != Strategy.SOLO && !c.isLeaveAfterGame() && tooLateForLoad(s, toClose)));
		Instruction done = stay && goesOutFirst(s, c, PEARL_TRIP_FROM_INSIDE_SECONDS) ? leavePortalForRepair(s, c) : stay
			? Instruction.builder().step(Step.WAIT_FOR_PORTAL).headline("Wait inside for the next game")
				.detail("Essence you have now is gone when it starts").urgency(Urgency.INFO).build()
			: Instruction.builder().step(Step.LEAVE_HUGE_REMAINS).headline("Leave through the portal")
				.detail("").target(Target.PORTAL).build();
		boolean noAltarYet = s.getActiveElemental() == null && s.getActiveCatalytic() == null;
		if (stay && (betweenRounds || s.energyCapped() || tooLateForLoad(s, toClose)))
		{
			int start = s.getSecondsToStart();
			if (pouchesWantRepair(s) && s.canCastAstralContact() && (start < 0 || start >= REPAIR_SECONDS || s.getLastStep() == Step.PRE_REPAIR_POUCHES))
			{
				Instruction cast = repairPouches(s);
				return cast.toBuilder().detail("Stay inside for the next game - " + cast.getDetail()).build();
			}
			if (done.getStep() == Step.LEAVE_HUGE_REMAINS)
			{
				return done;
			}
			// From the moment the rift has closed until the next game the remains cannot be mined.
			return betweenRounds && (s.getMaxPower() <= 0 || s.getPower() < s.getMaxPower())
				? Instruction.builder().step(Step.WAIT_FOR_PORTAL).headline("Wait here, then mine as the game starts")
					.detail(s.getSecondsToStart() >= 0 ? "Starts in " + s.getSecondsToStart() + "s" : "The remains cannot be mined before")
					.target(Target.HUGE_REMAINS).urgency(Urgency.INFO).build()
				: done;
		}
		if ((stay || noAltarYet) && s.getFreeSlots() <= 1 && s.pouchSpace() == 0 && s.getFragments() == 0)
		{
			return done;
		}
		if (!stay && load && toClose < LAST_LOAD_SECONDS + LAST_LOAD_NOTICE_SECONDS + (s.getLastStep() == Step.LEAVE_HUGE_REMAINS ? 10 : 0))
		{
			// More essence would be too late, and what there is now is worth nothing in the next game.
			return done.toBuilder().headline("Leave now, there is time for one more altar").urgency(Urgency.HIGH).build();
		}
		if (!stay && soloReplacesFallen(s, c))
		{
			return done.toBuilder().headline("Leave now and make a guardian")
				.detail("One has fallen, and you have the cell for it").urgency(Urgency.HIGH).build();
		}
		if (!stay && soloLeavesPortal(s, c))
		{
			return done.toBuilder().headline("Leave for the " + AltarChooser.choose(s, c).getAltar().getLabel().toLowerCase() + " altar")
				.detail(s.getChargedCell() == null ? "An overcharged cell is worth more than the rest of this load"
					: "Your barrier needs the cell you have - Place it on the way and get another").urgency(Urgency.HIGH).build();
		}
		if (s.capacity() > 0)
		{
			if (s.getFreeSlots() == 0 && s.pouchSpace() > 0)
			{
				return Instruction.builder().step(Step.FILL_POUCHES).headline("Fill your pouches")
					.detail("").items(pouchesWithSpace(s)).build();
			}
			return Instruction.builder().step(Step.MINE_HUGE_REMAINS).headline("Mine the huge remains")
				.detail("").target(Target.HUGE_REMAINS).build();
		}
		return done;
	}

	// Not even the smallest load can still be mined, taken to an altar and handed in.
	private static boolean tooLateForLoad(Snapshot s, int toClose)
	{
		double mining = Math.max(0, MIN_TRIP_ESSENCE - s.essenceTotal()) / s.getHugePerTick() * 0.6;
		return toClose >= 0 && toClose < LAST_LOAD_SECONDS + mining + (toldToStay(s) ? 15 : 0);
	}

	// Inside the last portal the pouches are repaired while waiting, which is staying all the same.
	private static boolean toldToStay(Snapshot s)
	{
		return s.getLastStep() == Step.WAIT_FOR_PORTAL || s.getLastStep() == Step.PRE_REPAIR_POUCHES;
	}

	// Solo: an overcharged altar opened that the player can still make from the huge remains.
	private static boolean soloLeavesPortal(Snapshot s, PlannerSettings c)
	{
		// The few steps to the way out do not turn the player round.
		int needed = SOLO_LEAVE_PORTAL_SECONDS - (s.getLastStep() == Step.LEAVE_HUGE_REMAINS ? 5 : 0);
		if (s.powerPercent() >= SOLO_NEARLY_WON_PERCENT || s.getAltarSecondsRemaining() < needed)
		{
			return false;
		}
		if (s.getChargedCell() != null)
		{
			// Only one can be carried: the barrier takes this one on the way, and the altar gives the next.
			AltarChoice next = AltarChooser.choose(s, c);
			return next != null && !next.isViaTalisman() && next.getAltar().getCellTier() == CellTier.OVERCHARGED && s.getUnchargedCells() > 0
				&& soloBarrierUnder(s, c, SOLO_BARRIER_WORN_PERCENT) && s.essenceTotal() >= MIN_TRIP_ESSENCE
				&& s.getAltarSecondsRemaining() >= needed + SOLO_PLACE_ON_THE_WAY_SECONDS;
		}
		AltarChoice useful = soloUsefulAltar(s, c);
		return useful != null && !useful.isViaTalisman() && useful.getAltar().getCellTier() == CellTier.OVERCHARGED;
	}

	private Instruction altarTrip(Snapshot s, PlannerSettings c, int essence)
	{
		boolean solo = c.getStrategy() == Strategy.SOLO;
		int rot = s.getAltarSecondsRemaining();
		// The load that wins the game needs no cell, only an altar that is still open.
		boolean wins = soloWinsWithEssence(s, c);
		AltarChoice choice = wins ? AltarChooser.nearestInReach(s, c) : AltarChooser.choose(s, c);
		// Solo weighs the distance where it goes for the cell. With essence alone it is not sent to an altar that closes as it arrives.
		boolean late = solo && !wins && choice != null && !choice.isViaTalisman() && rot >= 0
			&& walkSeconds(s, choice.getAltar()) > rot + (s.getLastStep() == Step.GO_TO_ALTAR ? 2 : -2);
		if (late || (choice == null && (wins ? AltarChooser.choose(s, c) != null : AltarChooser.tooFar(s, c))))
		{
			return waitInCentre(s);
		}
		if (choice == null)
		{
			String why = s.getActiveElemental() == null && s.getActiveCatalytic() == null
				? "No altar is open yet" : "You cannot use either open altar";
			return Instruction.builder().step(Step.WAIT_FOR_ALTAR).headline(why)
				.detail("Wait on the marked tile")
				.target(Target.CENTRE_WAIT).urgency(Urgency.INFO).build();
		}
		boolean weak = choice.getAltar().getCellTier() == CellTier.WEAK && (solo || choice.getCombination() == null);
		if (weak && !choice.isViaTalisman() && rot >= 0 && (solo ? soloWaitsOutWeak(s, c) : rot <= c.getWeakAltarWaitSeconds() && s.getLastStep() != Step.GO_TO_ALTAR))
		{
			return weakAltarWait(s, choice, rot);
		}
		return goToAltar(s, choice, choice.getReason());
	}

	// Solo: essence is kept for an altar with a useful cell, until the defence is good or the last push needs only power.
	private static boolean soloWaitsOutWeak(Snapshot s, PlannerSettings c)
	{
		return c.getStrategy() == Strategy.SOLO && s.powerPercent() < RUMBLE_PERCENT && !soloComfortable(s, c);
	}

	private static Instruction goToAltar(Snapshot s, AltarChoice choice, String detail)
	{
		return Instruction.builder().step(Step.GO_TO_ALTAR)
			.headline("Enter the " + choice.getAltar().getLabel().toLowerCase() + " portal guardian")
			.detail(detail)
			.target(Target.ALTAR_PORTAL).altar(choice.getAltar())
			.items(choice.isViaTalisman() ? ImmutableSet.of(choice.getAltar().getTalismanItemId()) : ImmutableSet.of()).build();
	}

	/**
	 * Solo and general: the opening run, mined to its target or cut at the craft window before
	 * the first altars open, to be crafting as they do. Once they are open a run is sized to
	 * the load instead (see {@link #midGameMine}).
	 */
	@Nullable
	private Instruction openingMine(Snapshot s, PlannerSettings c)
	{
		if (s.isAnyPortalThisGame() || altarsOpen(s) || s.getEssence() > 0)
		{
			return null;
		}
		int target = c.getOpeningFragmentTarget();
		int rot = s.getAltarSecondsRemaining();
		if (c.getStrategy() == Strategy.SOLO)
		{
			return soloOpeningMine(s);
		}
		if (s.getFragments() >= target)
		{
			return null;
		}
		// Craft no earlier than the load needs: with the pouches already full, a short craft can wait.
		int craftSeconds = (int) Math.round(Math.min(s.getFragments(), s.capacity()) / s.getCraftPerTick() * 0.6)
			+ walkSeconds(s, Target.WORKBENCH, 10);
		boolean windowOpen = rot >= 0 && rot <= c.getCraftWindowSeconds() && rot <= craftSeconds + 8
			&& s.getFragments() >= PlannerSettings.MIN_FRAGMENTS_TO_CRAFT;
		if (windowOpen)
		{
			return null;
		}
		return mineFragments(s, c, target);
	}

	/**
	 * With mining after the opening turned off, a walk back to the remains becomes crafting the
	 * fragments left, a trip with the essence in hand, or a wait for the next portal's essence.
	 */
	private Instruction withoutMining(Snapshot s, PlannerSettings c, Instruction next)
	{
		if (c.isMineAfterOpening() || next.getStep() != Step.MINE_FRAGMENTS || !pastOpening(s))
		{
			return next;
		}
		if (s.getFragments() > 0 && s.capacity() > 0)
		{
			return craftEssence(s, c);
		}
		if (s.essenceTotal() > 0)
		{
			return altarTrip(s, c, s.essenceTotal());
		}
		int eta = s.getSecondsToNextPortal();
		if (eta >= 0)
		{
			return waitForPortal(eta);
		}
		return Instruction.builder().step(Step.IDLE_DEFEND).headline("Nothing left to craft")
			.detail("Keep barriers and guardians up").urgency(Urgency.INFO).build();
	}

	// Past the opening: a portal has come, or the first load has been taken to an altar.
	private static boolean pastOpening(Snapshot s)
	{
		return s.isAnyPortalThisGame() || s.isAltarVisitedThisGame();
	}

	// The first altars have opened: from here the altar countdown runs to the next pair, 20 s away at most.
	private static boolean altarsOpen(Snapshot s)
	{
		// The HUD shows the first pair greyed out before they open, and that can read as open.
		int since = s.getSecondsSinceStart();
		if (since >= 0 && since < FIRST_ALTARS_SECONDS && !s.isAnyPortalThisGame() && !s.isAltarVisitedThisGame())
		{
			return false;
		}
		return s.getActiveElemental() != null || s.getActiveCatalytic() != null;
	}

	/**
	 * Mass: mining the opening load, with no essence made yet and short of the opening target.
	 * It runs to its target, or until {@link #openingSecondsLeft} is up, as mass worlds open with
	 * one long run. General cuts it at the craft window instead, to be crafting as the first
	 * altars open, which its shorter games reward.
	 */
	private static boolean massOpeningRun(Snapshot s, PlannerSettings c)
	{
		return !pastOpening(s) && s.essenceTotal() == 0 && s.getFragments() < c.getOpeningFragmentTarget();
	}

	/**
	 * Solo and general, with the altars open: a run is a full load, as the altars change every
	 * 20 s and there is no pair to craft in time for. It is cut short only for a portal the
	 * rest of it would miss, once there is a load worth crafting.
	 */
	@Nullable
	private Instruction midGameMine(Snapshot s, PlannerSettings c)
	{
		if (!s.isAnyPortalThisGame() && !altarsOpen(s))
		{
			return null;
		}
		int room = loadFragments(s, c);
		int fragments = s.getFragments();
		int remaining = room - fragments;
		// The last few that win the game are worth any walk: crafted without them, it takes one more altar.
		if (remaining <= 0 || (room == s.capacity() && !miningLegWorthIt(s, remaining)))
		{
			return null;
		}
		if (c.getStrategy() == Strategy.SOLO && s.powerPercent() >= RUMBLE_PERCENT && fragments >= MIN_TRIP_ESSENCE)
		{
			// Past 60% what there is goes to an altar now: the power and the cell matter more than a full load.
			return null;
		}
		int craftSeconds = craftOnlySeconds(s, Math.min(fragments, room));
		int trip = (int) Math.round(AltarChooser.tripSeconds(s, s.getActiveCatalytic() != null ? s.getActiveCatalytic() : Altar.AIR));
		// A run under way is not cut short for a portal that is only a few seconds too soon.
		int slack = s.getLastStep() == Step.MINE_FRAGMENTS ? 5 : 0;
		boolean portalTooSoon = s.getSecondsToNextPortal() >= 0
			&& legSeconds(s, remaining) + craftSeconds + trip > s.getSecondsToNextPortal() + slack;
		if (portalTooSoon && fragments >= PlannerSettings.MIN_FRAGMENTS_TO_CRAFT)
		{
			return null;
		}
		return mineLoad(s, c, room);
	}

	private Instruction mineLoad(Snapshot s, PlannerSettings c, int target)
	{
		Instruction mine = mineFragments(s, c, target);
		return target < s.capacity() && target == loadFragments(s, c) ? mine.toBuilder().detail(mine.getDetail() + " - Enough to win the game").build() : mine;
	}

	/**
	 * A leg to the remains for {@code remaining} fragments: the walk out, the mining and the
	 * walk back to the bench from there. Measured from the remains rather than from here, the
	 * sum holds steady along the walk out instead of growing with every step taken.
	 */
	private static int legSeconds(Snapshot s, int remaining)
	{
		Target remains = miningTarget(s, remaining);
		double rate = remains == Target.LARGE_REMAINS ? s.getFragmentsPerTick() : s.getPartsPerTick();
		return walkSeconds(s, remains, 15) + (int) Math.round(remaining / rate * 0.6) + returnSeconds(s, remains, 15);
	}

	// The bench work alone, with no walk: the walk is the leg's.
	private static int craftOnlySeconds(Snapshot s, int craftable)
	{
		return (int) Math.round(craftable / s.getCraftPerTick() * 0.6);
	}

	// Keep crafting through close-time jitter; higher-priority interrupts still apply.
	private static boolean craftingUnderway(Snapshot s)
	{
		// The last few essence of a load are finished at the bench, and not walked back to it for.
		if (!topUpWorthIt(s, s.essenceTotal()) && walkSeconds(s, Target.WORKBENCH, 0) > 1)
		{
			return false;
		}
		// Runes are deposited on the way to the bench, so with fragments in hand that is part of it.
		return s.getLastStep() == Step.CRAFT_ESSENCE || s.getLastStep() == Step.FILL_POUCHES
			|| (s.getLastStep() == Step.DEPOSIT_RUNES && s.getPhase() == GamePhase.ACTIVE && s.getFragments() > 0 && s.capacity() > 0);
	}

	private static boolean topUpWorthIt(Snapshot s, int essence)
	{
		int craftable = Math.min(s.getFragments(), s.capacity());
		return craftable > 0 && (craftable >= MIN_TOPUP || essence < MIN_TRIP_ESSENCE);
	}

	private static boolean miningLegWorthIt(Snapshot s, int remaining)
	{
		if (remaining >= MIN_MINING_LEG)
		{
			return true;
		}
		Target remains = miningTarget(s, remaining);
		Integer ticks = s.getTravelTicks().get(remains);
		return ticks != null && ticks <= 2;
	}

	private static Instruction weakAltarWait(Snapshot s, AltarChoice choice, int rot)
	{
		StringBuilder why = new StringBuilder(choice.getAltar().getLabel()).append(" is weak");
		for (Altar open : new Altar[]{s.getActiveElemental(), s.getActiveCatalytic()})
		{
			if (open == null || open == choice.getAltar())
			{
				continue;
			}
			String reason = AltarChooser.unusableReason(open, s);
			why.append(" - ").append(open.getLabel()).append(reason != null ? ": " + reason : " is weak");
		}
		return Instruction.builder().step(Step.WAIT_FOR_ALTAR)
			.headline("Skip " + choice.getAltar().getLabel().toLowerCase() + ", better altars in " + rot + "s")
			.detail(why.toString())
			.target(Target.CENTRE_WAIT).urgency(Urgency.INFO).build();
	}

	private Instruction waitForAltar(Snapshot s, PlannerSettings c)
	{
		int rot = s.getAltarSecondsRemaining();
		String when = rot >= 0 ? altarsIn(s) : "";
		if (s.getUnchargedCells() < 10 && (rot < 0 || rot > walkSeconds(s, Target.UNCHARGED_CELL_TABLE, 10) + 5))
		{
			return Instruction.builder().step(Step.PRE_TAKE_CELLS).headline("Collect uncharged cells")
				.detail(when).target(Target.UNCHARGED_CELL_TABLE).build();
		}
		if (s.getFreeSlots() == 0 && s.getFragments() == 0 && s.getEssence() > 0 && (rot < 0 || rot > DROP_ESSENCE_WAIT_SECONDS))
		{
			// The fragments need a slot. It is made on the run there: that goes on, only what was clicked has to be clicked again.
			Instruction mine = mineWhileWaitingForAltar(s, c);
			if (mine.getStep() != Step.MINE_FRAGMENTS)
			{
				return mine;
			}
			return walkSeconds(s, mine.getTarget(), 10) <= DROP_AT_THE_REMAINS_SECONDS
				? Instruction.builder().step(Step.DROP_ESSENCE).headline("Drop one essence").detail(when).target(mine.getTarget()).items(ESSENCE_ITEM).build()
				: mine.toBuilder().detail("Drop one essence on the way").items(ESSENCE_ITEM).build();
		}
		boolean none = s.getActiveElemental() == null && s.getActiveCatalytic() == null;
		return Instruction.builder().step(Step.WAIT_FOR_ALTAR).headline(none ? "No altar is open yet" : "You cannot use either open altar")
			.detail("Wait on the marked tile")
			.target(Target.CENTRE_WAIT).urgency(Urgency.INFO).build();
	}

	private Instruction mineWhileWaitingForAltar(Snapshot s, PlannerSettings c)
	{
		int rot = s.getAltarSecondsRemaining();
		// A load in hand before the first altars, as after a start inside the portal: the mining goes on until they open, as
		// they stay open longer than the walk. Not from so far that it would take most of that time: be back as they open
		// then. Once begun the walk goes on, as both it and the clock run down.
		boolean first = rot >= 0 && !altarsOpen(s) && !s.isAnyPortalThisGame();
		if (first && s.getLastStep() == Step.MINE_FRAGMENTS && s.getLastTarget() != null && walkSeconds(s, s.getLastTarget(), STAY_WALK_SECONDS) <= 1
			&& walkSeconds(s, Target.GREAT_GUARDIAN, 0) <= STAY_WALK_SECONDS)
		{
			return leaveNotice(Instruction.builder().step(Step.MINE_FRAGMENTS).headline("Mine until the altars open")
				.detail(s.getFragments() + " fragments").target(s.getLastTarget()).build(), rot);
		}
		int leave = first ? rot - walkSeconds(s, Target.GREAT_GUARDIAN, 0) - FIRST_ALTAR_SPARE_SECONDS : -1;
		if (rot >= 0 && (rot <= c.getPortalWarningSeconds()
			|| (first && (leave <= 0 || (s.getLastStep() == Step.WAIT_FOR_ALTAR && rot <= OPENING_NOTICE_SECONDS + c.getPortalWarningSeconds())))))
		{
			return waitInCentre(s);
		}
		int target = s.isAnyPortalThisGame() || altarsOpen(s) ? s.getFragments() + PlannerSettings.MIN_FRAGMENTS_TO_CRAFT
			: Math.max(s.getFragments() + PlannerSettings.MIN_FRAGMENTS_TO_CRAFT, c.getOpeningFragmentTarget());
		Target remains = miningTarget(s, target - s.getFragments());
		if (remains == Target.LARGE_REMAINS && changesOnTheTrip(s))
		{
			remains = Target.GUARDIAN_REMAINS;
		}
		// Walking over to the parts for a few seconds of mining is not worth it: head for the
		// centre instead. Already there, mining continues until the wait proper.
		int toParts = walkSeconds(s, Target.GUARDIAN_REMAINS, 10);
		if (remains == Target.GUARDIAN_REMAINS && rot >= 0 && toParts > 1
			&& rot <= toParts + MIN_PARTS_STINT_SECONDS + c.getPortalWarningSeconds())
		{
			return waitInCentre(s);
		}
		return leaveNotice(Instruction.builder().step(Step.MINE_FRAGMENTS).headline("Mine while you wait for an altar")
			.detail(target >= PlannerSettings.AUTOMATIC_OPENING ? s.getFragments() + " fragments" : s.getFragments() + " / " + target + " fragments")
			.target(remains).build(), leave);
	}

	// Only the first pair opens; from then on one pair changes to the next.
	private static String altarsIn(Snapshot s)
	{
		return "Altars " + (altarsOpen(s) ? "change" : "open") + " in " + s.getAltarSecondsRemaining() + "s";
	}

	private static Instruction waitInCentre(Snapshot s)
	{
		return Instruction.builder().step(Step.WAIT_FOR_ALTAR).headline(altarsIn(s))
			.detail("Wait on the marked tile")
			.target(Target.CENTRE_WAIT).urgency(Urgency.INFO).build();
	}

	/**
	 * Solo mines until it is time to be back as the altars open: the first cell needs no essence, the fragments last the
	 * game, and the seconds gained are worth more than theirs, as the second cell and the first portal follow on the
	 * first. The headline says so, as it is also the label over the remains.
	 */
	private static Instruction soloOpeningMine(Snapshot s)
	{
		int rot = s.getAltarSecondsRemaining();
		Target remains = miningTarget(s, SOLO_OPENING_FRAGMENTS);
		int leave = rot < 0 ? -1 : rot - walkSeconds(s, Target.GREAT_GUARDIAN, 7) - (remains == Target.LARGE_REMAINS ? RUBBLE_SECONDS : 0);
		// Once on the way back the rubble is behind the player, and the walk shorter than it was.
		if (rot >= 0 && (leave <= 0 || (s.getLastStep() == Step.WAIT_FOR_ALTAR && rot <= OPENING_NOTICE_SECONDS)))
		{
			return waitInCentre(s).toBuilder().headline("Run back: the altars open in " + rot + "s").build();
		}
		String fragments = s.getFragments() + " fragments" + (s.isPickaxe() ? "" : " - no pickaxe!");
		return Instruction.builder().step(Step.MINE_FRAGMENTS).headline(rot < 0 ? "Mine until the altars open" : "Mine for " + leave + "s more")
			.detail(rot < 0 ? fragments : fragments + " - The altars open in " + rot + "s")
			.target(remains).leaveInSeconds(leave > 0 && leave <= OPENING_NOTICE_SECONDS ? leave : -1).build();
	}

	private Instruction mineFragments(Snapshot s, PlannerSettings c, int target)
	{
		if (s.getFragments() == 0 && s.getFreeSlots() == 0 && s.getEssence() > 0 && s.pouchSpace() > 0)
		{
			// No slot for the first fragment.
			return Instruction.builder().step(Step.FILL_POUCHES).headline("Fill your pouches").detail("").items(pouchesWithSpace(s)).build();
		}
		StringBuilder detail = new StringBuilder(target >= PlannerSettings.AUTOMATIC_OPENING ? s.getFragments() + " fragments" : s.getFragments() + " / " + target + " fragments");
		if (!s.isPickaxe())
		{
			detail.append(" - no pickaxe!");
		}
		Target remains = miningTarget(s, target - s.getFragments());
		return Instruction.builder().step(Step.MINE_FRAGMENTS).headline(miningHeadline(remains)).detail(detail.toString())
			.target(remains).build();
	}

	private Instruction craftEssence(Snapshot s, PlannerSettings c)
	{
		if (s.getFreeSlots() == 0 && s.pouchSpace() > 0)
		{
			return Instruction.builder().step(Step.FILL_POUCHES).headline("Fill your pouches")
				.detail("").target(Target.WORKBENCH).items(pouchesWithSpace(s)).build();
		}
		// The runes cost essence only when there are more fragments than room: then each stack's slot holds one more. With
		// the pouches full a load is no larger than the free slots, and with room to spare the pool is a walk for nothing.
		// The load that wins a solo game fits as it is, so it is not kept waiting for the pool.
		if (s.getDepositableRunes() > 0 && s.getFragments() > s.capacity() && !soloOneLoadLeft(s, c))
		{
			return depositRunes(s);
		}
		return Instruction.builder().step(Step.CRAFT_ESSENCE).headline("Craft essence at the workbench")
			.detail("")
			.target(Target.WORKBENCH).items(FRAGMENT_ITEM).build();
	}

	@Nullable
	private Instruction portalWait(Snapshot s, PlannerSettings c)
	{
		int eta = s.getSecondsToNextPortal();
		if (eta < 0 || eta > c.getPortalWarningSeconds() || s.capacity() < c.getPortalMinCapacity())
		{
			return null;
		}
		return portalPrep(s, c, eta);
	}

	// Not in Mass, where one player's stones hardly move the end: held, they keep the player out of the altars.
	private boolean shouldHoldStones(Snapshot s, PlannerSettings c)
	{
		// Nor once on the way with them.
		if (c.getStrategy() == Strategy.MASS || s.getLastStep() == Step.POWER_UP || c.isLeaveAfterGame() || !s.isAnyPortalThisGame() || s.getMaxPower() <= 0 || s.getSecondsSinceLastPortal() < 0)
		{
			return false;
		}
		int remaining = s.getMaxPower() - s.getPower();
		// Fully charged, the rift closes with or without them.
		if (remaining <= 0 || s.stonesTotal() < remaining)
		{
			return false;
		}
		if (s.getSecondsSinceLastPortal() >= c.getGracePortalSeconds())
		{
			return false;
		}
		return !anyBarrierCritical(s, c);
	}

	private static boolean anyBarrierCritical(Snapshot s, PlannerSettings c)
	{
		// The solo barrier left weak sits at a sliver of health after the 60% explosion by design.
		BarrierState leftWeak = protectedBarrier(s, c);
		for (BarrierState barrier : s.getBarriers())
		{
			if (barrier != leftWeak && barrier.getHealthPercent() >= 0 && barrier.getHealthPercent() < CRITICAL_PERCENT)
			{
				return true;
			}
		}
		return false;
	}

	// True while the plan was already sending the player out to mine the opening load.
	private static boolean openingRunUnderway(Snapshot s, PlannerSettings c)
	{
		Step last = s.getLastStep();
		if ((last != Step.PRE_POSITION && last != Step.MINE_FRAGMENTS) || s.isAnyPortalThisGame() || s.getEssence() > 0)
		{
			return false;
		}
		if (c.getStrategy() == Strategy.SOLO)
		{
			int rot = s.getAltarSecondsRemaining();
			return !altarsOpen(s) && (rot < 0 || rot > SOLO_PLACE_CELL_SECONDS);
		}
		return s.getFragments() < c.getOpeningFragmentTarget();
	}

	// Target the cell tile; the barrier NPC obscures its own highlight.
	@Nullable
	private Instruction cellPlan(Snapshot s, PlannerSettings c)
	{
		CellTier tier = s.getChargedCell();
		if (soloLooksFirst(s, c))
		{
			return Instruction.builder().step(Step.CHECK_BARRIER).headline("Check your barrier first")
				.detail("Last seen at " + soloBarrier(s, c).getHealthPercent() + "%, now perhaps " + soloBarrier(s, c).getEstimatedPercent() + "% - Your cell may have to save it")
				.target(Target.CENTRE_WAIT).urgency(Urgency.HIGH).build();
		}
		if (soloKeepsCell(s, c))
		{
			return null;
		}
		Set<Integer> cell = ImmutableSet.of(tier.getCellItemId());
		boolean slotFree = s.getGuardiansActive() < s.getGuardiansMax();
		boolean needGuardian = s.getGuardiansActive() < c.getDesiredGuardians();
		boolean strongEnough = tier.isAtLeast(CellTier.STRONG) || s.getGuardiansActive() == 0 || soloAnyGuardian(s, c);
		boolean wantGuardian = slotFree && needGuardian && strongEnough;
		if (wantGuardian && s.isChisel() && !soloStrongCellForBarrier(s, c, tier) && !soloBarrierFirst(s, c, tier))
		{
			Alignment alignment = shortAlignment(s, c);
			return Instruction.builder().step(Step.CELL_GUARDIAN)
				.headline(makeGuardian(tier, alignment))
				.detail("Use the cell on the essence pile")
				.target(pileFor(alignment)).items(cell).build();
		}
		// The table is by the essence piles, so the guardian is only a few seconds later.
		if (wantGuardian && lacksChisel(s, c) && s.isWeakCellTablePresent() && s.getFreeSlots() > 0 && !soloBarrierFirst(s, c, tier))
		{
			return takeChisel(s);
		}
		// Without a chisel the cell goes to a barrier instead; say why, as the guardian was wanted.
		String note = wantGuardian && !s.isChisel() ? NO_CHISEL : "";
		// Solo rebuilds its one barrier whenever it is down, whatever else stands.
		WorldPoint tile = c.getStrategy() == Strategy.SOLO ? soloTile(s) : s.getBarriers().isEmpty() ? emptyTile(s) : null;
		if (tile != null)
		{
			return Instruction.builder().step(Step.CELL_BARRIER_BUILD).headline("Build a barrier")
				.detail(note).target(Target.CELL_TILE).location(tile).items(cell).build();
		}
		BarrierState target = barrierToTend(s, c, tier);
		WorldPoint right = weakRightTile(s, c, tier);
		// The solo barrier is at half health each time it is raised: that alone is no reason to skip the right one.
		boolean urgent = c.getStrategy() == Strategy.SOLO ? soloBarrierFirst(s, c, tier)
			: target != null && target.getHealthPercent() >= 0 && target.getHealthPercent() < 60;
		if (right != null && !urgent)
		{
			return Instruction.builder().step(Step.CELL_BARRIER_BUILD).headline("Build a weak barrier on the far right")
				.detail(KEEP_WEAK).target(Target.CELL_TILE).location(right).items(cell).build();
		}
		if (target != null)
		{
			boolean raises = target.getTier().getRank() < tier.getRank();
			Instruction.InstructionBuilder tend = Instruction.builder().step(raises ? Step.CELL_BARRIER_UPGRADE : Step.CELL_BARRIER_RECHARGE)
				.headline((raises ? "Strengthen the " : "Recharge the ") + target.getTier().getLabel().toLowerCase() + " barrier")
				.detail(note)
				.target(Target.CELL_TILE).location(target.getLocation()).items(cell);
			AltarChoice open = c.getStrategy() == Strategy.SOLO && !guardianMissing(s, c) && s.getPhase() == GamePhase.ACTIVE && soloSwapsCell(s, c, target)
				&& !soloCraftsLastLoad(s, c) ? AltarChooser.choose(s, c) : null;
			if (open != null && soloRunFollows(s, target, open))
			{
				// Only one charged cell can be carried. Without the altar it looks like something that can wait.
				// No altar lets anyone in with stones, so they go in on the way: said now, not as a surprise once the cell is placed.
				tend.headline((raises ? "Strengthen" : "Recharge") + " the barrier, " + (s.hasStones() ? POWER_UP_ON_THE_WAY : "") + "then run to the " + open.getAltar().getLabel().toLowerCase() + " altar")
					.detail(open.getAltar().getCellTier().getLabel() + CELL_THERE + ", and you can carry only one" + (open.isViaTalisman() ? keepTalisman(open.getAltar()) : ""));
				Instruction run = runTo(open.getAltar(), true);
				tend.then(s.hasStones() ? powerUp("").toBuilder().headline("Power up, then " + run.getHeadline().substring(0, 1).toLowerCase() + run.getHeadline().substring(1)).build() : run);
				return onTheRun(tend.build(), open.getAltar(), open.isViaTalisman());
			}
			else if (soloSparesCell(s, c))
			{
				tend.detail("For its energy - You get another cell at the altar");
			}
			return tend.build();
		}
		if (slotFree && s.isChisel() && tier.isAtLeast(CellTier.STRONG))
		{
			Alignment alignment = shortAlignment(s, c);
			return Instruction.builder().step(Step.CELL_GUARDIAN)
				.headline(makeGuardian(tier, alignment))
				.detail("Use the cell on the essence pile")
				.target(pileFor(alignment)).items(cell).build();
		}
		return null;
	}

	/**
	 * Solo: a good cell in hand, and a barrier out of sight long enough that it may be about to fall. Lost, the game is as
	 * good as lost with it: of nine recorded games in which it fell one was won, of seventeen in which it stood sixteen.
	 */
	private static boolean soloLooksFirst(Snapshot s, PlannerSettings c)
	{
		Step last = s.getLastStep();
		// Only while the cell could go either way, and not for a player who is at the piles or on the way to the barrier already.
		if (c.getStrategy() != Strategy.SOLO || s.getGuardiansActive() == 0 || !guardianMissing(s, c) || !s.getChargedCell().isAtLeast(CellTier.STRONG)
			|| last == Step.CELL_GUARDIAN || last == Step.CELL_BARRIER_UPGRADE || last == Step.CELL_BARRIER_RECHARGE || s.getPhase() != GamePhase.ACTIVE)
		{
			return false;
		}
		BarrierState barrier = soloBarrier(s, c);
		return barrier != null && barrier.getHealthPercent() >= 0 && barrier.getEstimatedPercent() < SOLO_LOOK_PERCENT
			&& barrier.getHealthPercent() - barrier.getEstimatedPercent() >= SOLO_LOOK_DROP_PERCENT;
	}

	// Solo: the barrier low, and nothing to do but mine, craft or wait: a weak cell is ten health, a good half minute of what it
	// loses, and loads can be crafted later. A lost barrier is worth more than all of them.
	private static boolean soloTopsUpBarrier(Snapshot s, PlannerSettings c, Instruction next)
	{
		return c.getStrategy() == Strategy.SOLO && pastOpening(s) && canTakeWeakCell(s) && s.getUnchargedCells() > 0
			&& (next.getStep() == Step.MINE_FRAGMENTS || next.getStep() == Step.WAIT_FOR_ALTAR || next.getStep() == Step.CRAFT_ESSENCE)
			&& soloBarrierUnder(s, c, SOLO_TOP_UP_PERCENT + (s.getLastStep() == Step.PRE_TAKE_WEAK_CELL ? 5 : 0)) && !soloOneLoadLeft(s, c);
	}

	// Solo: beside the table, about to leave for an altar with time to spare, and the barrier low: a weak cell is little, but on the way.
	private static boolean soloTakesWeakAlong(Snapshot s, PlannerSettings c, Instruction next)
	{
		return c.getStrategy() == Strategy.SOLO && next.getStep() == Step.GO_TO_ALTAR && s.getLastStep() != Step.GO_TO_ALTAR && pastOpening(s)
			&& s.getChargedCell() == null && canTakeWeakCell(s) && soloBarrierUnder(s, c, SOLO_WEAK_CELL_ALONG_PERCENT)
			&& walkSeconds(s, Target.WEAK_CELL_TABLE, 30) <= SOLO_BY_THE_TABLE_SECONDS && s.getAltarSecondsRemaining() >= SOLO_WEAK_CELL_ALONG_SECONDS - (s.getLastStep() == Step.PRE_TAKE_WEAK_CELL ? 5 : 0);
	}

	/**
	 * Solo: whether the one barrier needs the cell more than an empty guardian slot does: only
	 * when it is about to fall, or when the cell raises one in danger early in the game, with an
	 * overcharged guardian standing. Without guardians the creatures pile up faster than cells can
	 * heal it, so with none left a new one always comes first.
	 */
	private static boolean soloBarrierFirst(Snapshot s, PlannerSettings c, CellTier tier)
	{
		if (c.getStrategy() != Strategy.SOLO)
		{
			return false;
		}
		if (soloTile(s) != null)
		{
			return !betterAsGuardian(s, c, tier);
		}
		BarrierState barrier = soloBarrier(s, c);
		if (barrier != null && tier.getRank() > barrier.getTier().getRank() && guardiansOf(s, CellTier.OVERCHARGED) > 0
			&& (soloBarrierUnder(s, c, SOLO_BARRIER_SAVE_PERCENT + (s.getLastStep() == Step.CELL_BARRIER_UPGRADE ? 5 : 0)) || soloBarrierPoints(s, c) < SOLO_BARRIER_RAISE_POINTS))
		{
			return true;
		}
		// A walk to a barrier nearly that low is not broken off to be taken up again a moment later.
		int slack = s.getLastStep() == Step.CELL_BARRIER_RECHARGE || s.getLastStep() == Step.CELL_BARRIER_UPGRADE ? 5 : 0;
		return barrier != null && barrier.getHealthPercent() >= 0 && s.getGuardiansActive() > 0
			&& barrier.getHealthPercent() < slack + (s.powerPercent() >= RUMBLE_PERCENT ? SOLO_BARRIER_FIRST_LATE_PERCENT : SOLO_BARRIER_FIRST_PERCENT);
	}

	/**
	 * Solo: with both guardians standing and the barrier in fair health, a good cell is worth more
	 * in hand, to replace a guardian the moment it falls. A strong one still raises the barrier, an
	 * overcharged one only a weak barrier until both guardians are overcharged or the power is past
	 * 60%. With an overcharged altar open the cell goes on the barrier after all, to fetch another.
	 */
	private static boolean soloKeepsCell(Snapshot s, PlannerSettings c)
	{
		CellTier tier = s.getChargedCell();
		if (c.getStrategy() != Strategy.SOLO || tier == null || !tier.isAtLeast(CellTier.STRONG) || !s.isChisel() || guardianMissing(s, c)
			|| soloSparesCell(s, c))
		{
			return false;
		}
		BarrierState barrier = soloBarrier(s, c);
		if (barrier == null || (barrier.getHealthPercent() >= 0 && barrier.getHealthPercent() < SOLO_KEEP_CELL_PERCENT) || soloSwapsCell(s, c, barrier))
		{
			return false;
		}
		boolean healing = s.getLastStep() == Step.CELL_BARRIER_RECHARGE || s.getLastStep() == Step.CELL_BARRIER_UPGRADE;
		// About to fall: the cell is for its place. On the way to the barrier already the player does not turn round for it.
		if (!healing && s.getGuardianHealth() >= 0 && s.getGuardianHealth() <= SOLO_GUARDIAN_FALLING_PERCENT)
		{
			return true;
		}
		// Out of sight it goes on losing health, and a cell kept meanwhile is in the way of the next one.
		if (barrier.getHealthPercent() >= 0 && barrier.getEstimatedPercent() < SOLO_KEEP_CELL_LEFT_PERCENT + (healing ? 10 : 0))
		{
			return false;
		}
		// With the guardians in good health a worn barrier comes first. A walk there goes on, whatever is seen on the way.
		// An overcharged cell makes a low medium one strong, with four times the health it had left.
		int worn = tier == CellTier.STRONG ? SOLO_BARRIER_WORN_PERCENT : barrier.getTier() == CellTier.MEDIUM ? SOLO_RAISE_MEDIUM_PERCENT : 0;
		if (worn > 0 && soloBarrierUnder(s, c, worn + (healing ? 10 : 0))
			&& (healing || s.getGuardianHealth() < 0 || s.getGuardianHealth() >= SOLO_GUARDIAN_SOUND_PERCENT))
		{
			return false;
		}
		boolean forGuardian = tier == CellTier.OVERCHARGED && guardiansOf(s, CellTier.OVERCHARGED) < 2 && barrier.getTier().isAtLeast(CellTier.MEDIUM)
			&& s.powerPercent() < RUMBLE_PERCENT;
		return forGuardian || barrier.getTier().getRank() >= tier.getRank();
	}

	// Solo: from a portal by the altars it takes less than from the workbench.
	private static int soloSwapSeconds(Snapshot s, BarrierState barrier, AltarChoice open)
	{
		Integer tiles = s.getBarrierTicks().get(barrier.getLocation());
		return tiles == null || open.getAltar().getCellTier() != CellTier.OVERCHARGED ? SOLO_SWAP_CELL_SECONDS
			: (int) Math.round(tiles / 2.0 * 0.6) + SOLO_SWAP_AT_THE_BARRIER_SECONDS + (s.hasStones() ? SOLO_SWAP_WITH_STONES_SECONDS : 0);
	}

	// Solo: there is time to place the cell in hand and still fetch another at an overcharged altar.
	private static boolean soloSwapsCell(Snapshot s, PlannerSettings c, BarrierState barrier)
	{
		// With the defence complete only for a barrier that is worn, or one it heals and a load that goes there anyway.
		boolean complete = soloDone(s, barrier.getTier().getRank());
		if (soloCrafting(s) && (soloCraftsLastLoad(s, c) || soloFillsUp(s, c)))
		{
			// The load that wins the game is finished once it is begun.
			return false;
		}
		Step last = s.getLastStep();
		boolean placing = last == Step.CELL_BARRIER_RECHARGE || last == Step.CELL_BARRIER_UPGRADE;
		if (!placing && s.essenceTotal() > 0 && s.getPower() + s.stonesTotal() + s.essenceTotal()
			>= s.getMaxPower() + (last == Step.POWER_UP || last == Step.GO_TO_ALTAR ? 0 : 3))
		{
			// With it in hand no other cell is needed, and the altar may close meanwhile. A walk to the barrier under way goes on.
			return false;
		}
		if (s.getLocation() != Location.TEMPLE || s.getUnchargedCells() == 0
			|| (complete && ((!soloBarrierUnder(s, c, SOLO_SWAP_FOR_BARRIER_PERCENT) && (s.capacity() > SOLO_NEARLY_LOADED_ROOM || s.essenceTotal() < MIN_TRIP_ESSENCE))
				|| barrier.getHealthPercent() < 0 || barrier.getHealthPercent() >= SOLO_HEAL_PERCENT)))
		{
			return false;
		}
		AltarChoice open = AltarChooser.choose(s, c);
		if (open != null && open.isViaTalisman() && soloCrafting(s) && s.getFragments() > 0 && s.capacity() > 0)
		{
			// The altar does not close, so a load begun is finished first.
			return false;
		}
		int left = s.getAltarSecondsRemaining();
		// Once on the way to the barrier the player does not turn round as the seconds run down. A talisman has none.
		boolean underway = s.getLastStep() == Step.CELL_BARRIER_RECHARGE || s.getLastStep() == Step.CELL_BARRIER_UPGRADE;
		return open != null && open.getAltar().getCellTier().isAtLeast(soloSwapsFor(s, barrier))
			&& (left < 0 || left >= soloSwapSeconds(s, barrier, open) || (underway && left > altarWalkSeconds(s, open)) || open.isViaTalisman());
	}

	// The least cell worth it: a strong one will do while the cell in hand raises a barrier that is medium or less, and
	// after a long wait with a load a strong one too.
	private static CellTier soloSwapsFor(Snapshot s, @Nullable BarrierState barrier)
	{
		CellTier raised = s.isAltarWaitOver() && s.essenceTotal() >= MIN_TRIP_ESSENCE ? CellTier.STRONG : CellTier.MEDIUM;
		return barrier != null && barrier.getTier().getRank() <= raised.getRank() && s.getChargedCell() != null
			&& s.getChargedCell().getRank() > barrier.getTier().getRank() && s.powerPercent() < RUMBLE_PERCENT ? CellTier.STRONG : CellTier.OVERCHARGED;
	}

	// Solo: the altars worth waiting for. With a cell in hand that is kept, only those it would be swapped at.
	private static String soloWaitsFor(Snapshot s, PlannerSettings c)
	{
		return soloKeepsCell(s, c) && soloSwapsFor(s, soloBarrier(s, c)) == CellTier.OVERCHARGED ? "an overcharged" : "a strong or overcharged";
	}

	// The solo barrier while it stands; with its place unknown, any barrier not left weak on purpose.
	@Nullable
	public static BarrierState soloBarrier(Snapshot s, PlannerSettings c)
	{
		WorldPoint centre = soloCentre(s);
		if (centre != null)
		{
			return barrierAt(s.getBarriers(), centre);
		}
		BarrierState leftWeak = protectedBarrier(s, c);
		for (BarrierState barrier : s.getBarriers())
		{
			if (barrier != leftWeak)
			{
				return barrier;
			}
		}
		return null;
	}

	private static int soloBarrierRank(Snapshot s, PlannerSettings c)
	{
		BarrierState barrier = soloBarrier(s, c);
		return barrier == null ? 0 : barrier.getTier().getRank();
	}

	@Nullable
	private BarrierState barrierToTend(Snapshot s, PlannerSettings c, CellTier tier)
	{
		List<BarrierState> barriers = s.getBarriers();
		if (barriers.isEmpty())
		{
			return null;
		}
		boolean closest = c.getBarrierPriority() != BarrierPriority.LOWEST_HEALTH && c.getStrategy() != Strategy.SOLO;
		boolean upgrade = c.getBarrierPriority() == BarrierPriority.CLOSEST_OR_UPGRADE;
		BarrierState fresh = closest ? closestBarrierToTend(s, upgrade) : freshBarrierToTend(s, c, tier);
		// Keep the previous barrier unless a new target is below 60% health, or it is now left alone.
		BarrierState kept = barrierAt(barriers, s.getChosenTile());
		if (kept == null || kept == fresh || kept == protectedBarrier(s, c))
		{
			return fresh;
		}
		// Closest alone never turns round for another one.
		int alarm = !closest ? 60 : upgrade ? CRITICAL_PERCENT : 0;
		boolean emergency = fresh != null && fresh.getHealthPercent() >= 0 && fresh.getHealthPercent() < alarm
			&& !(kept.getHealthPercent() >= 0 && kept.getHealthPercent() < alarm);
		return emergency ? fresh : kept;
	}

	/**
	 * The barrier with the shortest walk, on to the workbench as well when there is no essence to
	 * take to an altar: a recharge gives the same energy at each of them. With the upgrades, one the
	 * cell strengthens gives more, and is worth some tiles further, and one about to break comes first
	 * wherever it is, the nearest of them if several.
	 */
	@Nullable
	private static BarrierState closestBarrierToTend(Snapshot s, boolean upgrade)
	{
		BarrierState best = null;
		int bestNeed = -1;
		int bestDistance = Integer.MAX_VALUE;
		int bestBack = Integer.MAX_VALUE;
		double bestBenchGap = Double.MAX_VALUE;
		for (BarrierState barrier : s.getBarriers())
		{
			int hp = barrier.getHealthPercent();
			int need = upgrade && hp >= 0 && hp < CRITICAL_PERCENT ? 1 : 0;
			int straight = s.getPlayerLocation() == null ? 0 : barrier.getLocation().distanceTo2D(s.getPlayerLocation());
			int back = s.getBarrierReturnTicks().getOrDefault(barrier.getLocation(), 0);
			int distance = s.getBarrierTicks().getOrDefault(barrier.getLocation(), straight) + (s.essenceTotal() == 0 ? back : 0);
			CellTier cell = s.getChargedCell();
			if (upgrade && cell != null && barrier.getTier().getRank() < cell.getRank())
			{
				distance -= TILES_PER_CELL_ENERGY * (cell.getStrengthenEnergy() - cell.getRechargeEnergy());
			}
			// Even, the one nearer the bench: the way back is the way the next errand starts.
			// Even in steps, as diagonal ones count the same, the one nearer the bench as the crow flies, as it looks.
			double benchGap = Math.hypot(barrier.getLocation().getX() - WORKBENCH.getX(), barrier.getLocation().getY() - WORKBENCH.getY());
			if (need > bestNeed || (need == bestNeed && (distance < bestDistance || (distance == bestDistance
				&& (back < bestBack || (back == bestBack && benchGap < bestBenchGap))))))
			{
				best = barrier;
				bestNeed = need;
				bestDistance = distance;
				bestBack = back;
				bestBenchGap = benchGap;
			}
		}
		return best;
	}

	@Nullable
	private static BarrierState barrierAt(List<BarrierState> barriers, @Nullable WorldPoint tile)
	{
		if (tile == null)
		{
			return null;
		}
		for (BarrierState barrier : barriers)
		{
			if (barrier.getLocation().equals(tile))
			{
				return barrier;
			}
		}
		return null;
	}

	// Retain the previous empty tile to avoid switching targets while walking.
	@Nullable
	private static WorldPoint emptyTile(Snapshot s)
	{
		if (s.getChosenTile() != null && s.getEmptyTiles().contains(s.getChosenTile()))
		{
			return s.getChosenTile();
		}
		return nearest(s.getEmptyTiles(), s.getPlayerLocation());
	}

	/**
	 * The barrier a cell should go on: the one below 60 %, else the lowest tier it can raise,
	 * else the most damaged below 90 %. With nothing in real need the cell is a spare, and
	 * goes on the nearest barrier rather than a far one; before the rumble only one close by.
	 * A barrier with no health bar showing counts as full. Ties go to the nearer barrier.
	 */
	@Nullable
	private BarrierState freshBarrierToTend(Snapshot s, PlannerSettings c, CellTier tier)
	{
		List<BarrierState> barriers = s.getBarriers();
		BarrierState protectedBarrier = protectedBarrier(s, c);
		WorldPoint me = s.getPlayerLocation();
		BarrierState damaged = null;
		BarrierState upgradable = null;
		BarrierState nearest = null;
		int nearestDistance = Integer.MAX_VALUE;
		for (BarrierState barrier : barriers)
		{
			if (barrier == protectedBarrier)
			{
				continue;
			}
			int distance = me == null ? 0 : barrier.getLocation().distanceTo2D(me);
			int hp = barrier.getHealthPercent();
			if (hp >= 0 && hp < NEEDS_CELL_PERCENT && (damaged == null || hp < damaged.getHealthPercent()
				|| (hp == damaged.getHealthPercent() && distance < damaged.getLocation().distanceTo2D(me))))
			{
				damaged = barrier;
			}
			int rank = barrier.getTier().getRank();
			if (rank < tier.getRank() && (upgradable == null || rank < upgradable.getTier().getRank()
				|| (rank == upgradable.getTier().getRank() && distance < upgradable.getLocation().distanceTo2D(me))))
			{
				upgradable = barrier;
			}
			if (distance < nearestDistance)
			{
				nearestDistance = distance;
				nearest = barrier;
			}
		}
		if (damaged != null && damaged.getHealthPercent() < 60)
		{
			return damaged;
		}
		if (upgradable != null)
		{
			return upgradable;
		}
		if (damaged != null)
		{
			return damaged;
		}
		// In solo the one barrier takes every cell: going by the distance would change the plan on the way.
		if (nearest != null && (c.getStrategy() == Strategy.SOLO || s.powerPercent() >= RUMBLE_PERCENT || nearestDistance <= SPARE_CELL_TILES))
		{
			return nearest;
		}
		return null;
	}

	private static Alignment shortAlignment(Snapshot s, PlannerSettings c)
	{
		int elemental = AltarChooser.projected(Alignment.ELEMENTAL, s, c);
		int catalytic = AltarChooser.projected(Alignment.CATALYTIC, s, c);
		return catalytic < elemental ? Alignment.CATALYTIC : Alignment.ELEMENTAL;
	}

	private static Target pileFor(Alignment alignment)
	{
		return alignment == Alignment.ELEMENTAL ? Target.ESSENCE_PILE_ELEMENTAL : Target.ESSENCE_PILE_CATALYTIC;
	}

	// Compare round-trip costs; fall back to agility when distances are unavailable.
	static Target miningTarget(Snapshot s, int needed)
	{
		if (s.getAgilityLevel() < 56)
		{
			return Target.GUARDIAN_REMAINS;
		}
		Integer toLarge = s.getTravelTicks().get(Target.LARGE_REMAINS);
		Integer toParts = s.getTravelTicks().get(Target.GUARDIAN_REMAINS);
		if (toLarge == null || toParts == null || needed <= 0)
		{
			return Target.LARGE_REMAINS;
		}
		int backLarge = s.getReturnTicks().getOrDefault(Target.LARGE_REMAINS, toLarge);
		int backParts = s.getReturnTicks().getOrDefault(Target.GUARDIAN_REMAINS, toParts);
		double largeSeconds = (toLarge + backLarge) / 2.0 * 0.6 + needed / s.getFragmentsPerTick() * 0.6;
		double partsSeconds = (toParts + backParts) / 2.0 * 0.6 + needed / s.getPartsPerTick() * 0.6;
		return largeSeconds <= partsSeconds && largeRemainsPay(s, needed, partsSeconds - largeSeconds) ? Target.LARGE_REMAINS : Target.GUARDIAN_REMAINS;
	}

	/**
	 * Late in a game the large remains have to be worth their long walk: by the parts a load can be cut short at any moment,
	 * and over there it is of no use before the way back. A trip once begun is finished.
	 */
	private static boolean largeRemainsPay(Snapshot s, int needed, double saved)
	{
		boolean begun = s.getLastStep() == Step.MINE_FRAGMENTS && s.getLastTarget() == Target.LARGE_REMAINS;
		if (begun || !pastOpening(s) || s.powerPercent() < LATE_MINING_PERCENT
			|| walkSeconds(s, Target.LARGE_REMAINS, 0) <= walkSeconds(s, Target.GUARDIAN_REMAINS, 0))
		{
			return true;
		}
		if (saved < LATE_MINING_SAVED_SECONDS)
		{
			return false;
		}
		int load = walkSeconds(s, Target.LARGE_REMAINS, 0) + (int) Math.round(needed / s.getFragmentsPerTick() * 0.6) + returnSeconds(s, Target.LARGE_REMAINS, 0)
			+ craftOnlySeconds(s, needed) + (int) Math.round(AltarChooser.tripSeconds(s, Altar.AIR));
		return s.getSecondsToClose() < 0 || load <= s.getSecondsToClose() + FULL_TO_CLOSE_SECONDS;
	}

	private static Target miningTarget(Snapshot s)
	{
		return miningTarget(s, TILE_REPAIR_FRAGMENTS);
	}

	private static String miningHeadline(Target target)
	{
		return target == Target.LARGE_REMAINS ? "Mine the large guardian remains" : "Mine the guardian parts nearby";
	}

	private static String direction(Snapshot s)
	{
		return s.getPortalDirection() == null || s.getPortalDirection().isEmpty() ? "" : " (" + s.getPortalDirection() + ")";
	}

	/**
	 * Where the solo barrier still has to be built, or null once it stands. The strategy keeps
	 * one barrier, between the fire and blood portals, for the creatures to queue at: a second
	 * one near the middle splits them, so a neighbouring tile is never a stand-in.
	 */
	@Nullable
	private static WorldPoint soloTile(Snapshot s)
	{
		WorldPoint centre = soloCentre(s);
		if (centre == null)
		{
			// The portals are out of view: the first barrier goes on the nearest tile, and no more.
			return s.getBarriers().isEmpty() ? nearest(s.getEmptyTiles(), s.getPlayerLocation()) : null;
		}
		return s.getEmptyTiles().contains(centre) ? centre : null;
	}

	// The solo barrier's tile, empty or not: the cell tile nearest the middle of the fire and blood portals.
	@Nullable
	private static WorldPoint soloCentre(Snapshot s)
	{
		WorldPoint fire = s.getPortalGuardians().get(Altar.FIRE);
		WorldPoint blood = s.getPortalGuardians().get(Altar.BLOOD);
		if (fire == null || blood == null)
		{
			return null;
		}
		WorldPoint mid = new WorldPoint((fire.getX() + blood.getX()) / 2, (fire.getY() + blood.getY()) / 2, fire.getPlane());
		return nearest(cellTiles(s), mid);
	}

	/**
	 * Solo: the right-most tile, whose barrier is built weak and never recharged, as the 60%
	 * explosion does at most its health less one to it. Null when it is the solo barrier's own
	 * tile or the setting is off.
	 */
	@Nullable
	private static WorldPoint protectedTile(Snapshot s, PlannerSettings c)
	{
		if (c.getStrategy() != Strategy.SOLO || !c.isProtectRightBarrier())
		{
			return null;
		}
		WorldPoint right = null;
		for (WorldPoint tile : cellTiles(s))
		{
			if (right == null || tile.getX() > right.getX())
			{
				right = tile;
			}
		}
		return right == null || right.equals(soloCentre(s)) ? null : right;
	}

	/**
	 * Solo: the barrier left alone, going by its tile. Going by the barriers that happen to stand,
	 * a stray one to the west of the solo barrier would hand the solo barrier the protection.
	 * Creatures do not attack it, so it is not tended even while it is the only one standing.
	 */
	@Nullable
	private static BarrierState protectedBarrier(Snapshot s, PlannerSettings c)
	{
		WorldPoint tile = protectedTile(s, c);
		// With the solo barrier's place unknown, a lone barrier may well be it.
		if (tile == null || (soloCentre(s) == null && s.getBarriers().size() < 2))
		{
			return null;
		}
		return barrierAt(s.getBarriers(), tile);
	}

	// Solo: the right-most tile while it is empty and a weak cell is in hand, once the solo barrier stands.
	@Nullable
	private static WorldPoint weakRightTile(Snapshot s, PlannerSettings c, CellTier tier)
	{
		WorldPoint right = tier == CellTier.WEAK ? protectedTile(s, c) : null;
		return right != null && s.getEmptyTiles().contains(right) && soloTile(s) == null ? right : null;
	}

	// Every cell tile: empty, broken or under a barrier.
	private static List<WorldPoint> cellTiles(Snapshot s)
	{
		List<WorldPoint> tiles = new ArrayList<>(s.getEmptyTiles());
		tiles.addAll(s.getBrokenTiles());
		for (BarrierState barrier : s.getBarriers())
		{
			tiles.add(barrier.getLocation());
		}
		return tiles;
	}

	@Nullable
	private static WorldPoint nearest(List<WorldPoint> points, @Nullable WorldPoint from)
	{
		if (points.isEmpty())
		{
			return null;
		}
		if (from == null)
		{
			return points.get(0);
		}
		WorldPoint best = null;
		int bestDist = Integer.MAX_VALUE;
		for (WorldPoint point : points)
		{
			int d = point.distanceTo2D(from);
			if (d < bestDist)
			{
				bestDist = d;
				best = point;
			}
		}
		return best;
	}
}
