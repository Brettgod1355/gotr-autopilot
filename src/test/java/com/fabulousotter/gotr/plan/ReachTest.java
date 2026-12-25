package com.fabulousotter.gotr.plan;

import com.fabulousotter.gotr.model.Altar;
import com.fabulousotter.gotr.state.GamePhase;
import com.fabulousotter.gotr.state.Location;
import com.fabulousotter.gotr.state.Snapshot;
import com.google.common.collect.ImmutableMap;
import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNotEquals;
import org.junit.Test;

public class ReachTest
{
	private final Planner planner = new Planner();

	private static PlannerSettings settings(Strategy strategy)
	{
		return PlannerSettings.builder().strategy(strategy).build();
	}

	private static Snapshot.SnapshotBuilder game()
	{
		return Snapshot.builder().location(Location.TEMPLE).phase(GamePhase.ACTIVE).anyPortalThisGame(true).altarVisitedThisGame(true)
			.maxPower(1000).power(400).guardiansActive(10).runecraftLevel(85).agilityLevel(70).pickaxe(true).chisel(true).unchargedCells(5);
	}

	private static Snapshot loaded(int tiles, int left, Step last)
	{
		return game().essence(24).freeSlots(0).activeElemental(Altar.FIRE).altarSecondsRemaining(left)
			.guardianTravelTicks(ImmutableMap.of(Altar.FIRE, tiles)).lastStep(last).build();
	}

	private static Snapshot portal(int tiles, int left, Step last)
	{
		return game().freeSlots(20).portalOpen(true).portalSecondsRemaining(left)
			.travelTicks(ImmutableMap.of(Target.PORTAL, tiles)).lastStep(last).build();
	}

	@Test
	public void anAltarOutOfReachIsWaitedOut()
	{
		for (Strategy strategy : new Strategy[]{Strategy.MASS, Strategy.GENERAL})
		{
			assertEquals(Step.GO_TO_ALTAR, planner.plan(loaded(30, 12, null), settings(strategy)).getStep());
			Instruction wait = planner.plan(loaded(30, 6, null), settings(strategy));
			assertEquals(Step.WAIT_FOR_ALTAR, wait.getStep());
			assertEquals("Altars change in 6s", wait.getHeadline());
		}
	}

	@Test
	public void theWalkToAnAltarLeavesTimeForTheClick()
	{
		// Recorded, 2:14: sent to an altar 6 s away that closed in 7, reached as it closed.
		for (Strategy strategy : new Strategy[]{Strategy.MASS, Strategy.GENERAL})
		{
			assertNotEquals(Step.GO_TO_ALTAR, planner.plan(loaded(20, 8, null), settings(strategy)).getStep());
			assertEquals(Step.GO_TO_ALTAR, planner.plan(loaded(20, 9, null), settings(strategy)).getStep());
			assertEquals(Step.GO_TO_ALTAR, planner.plan(loaded(20, 5, Step.GO_TO_ALTAR), settings(strategy)).getStep());
		}
	}

	@Test
	public void aPortalOutOfReachIsIgnored()
	{
		for (Strategy strategy : Strategy.values())
		{
			assertEquals(Step.ENTER_PORTAL, planner.plan(portal(30, 12, null), settings(strategy)).getStep());
			assertNotEquals(Step.ENTER_PORTAL, planner.plan(portal(40, 5, null), settings(strategy)).getStep());
		}
		assertEquals(Step.ENTER_PORTAL, planner.plan(portal(30, -1, null), settings(Strategy.MASS)).getStep());
	}

	@Test
	public void aRunUnderWayIsNotTurnedBackByRounding()
	{
		for (Strategy strategy : new Strategy[]{Strategy.MASS, Strategy.GENERAL})
		{
			for (int start = 10; start <= 50; start++)
			{
				// The least time in which the trip is begun at all, two more for an altar, then two tiles and 0.6 s a tick.
				int seconds = (int) Math.round(start / 2.0 * 0.6) + 1;
				Step toAltar = null;
				Step toPortal = null;
				for (int tick = 0; start - 2 * tick >= 0; tick++)
				{
					int left = (int) (seconds - tick * 0.6);
					toAltar = planner.plan(loaded(start - 2 * tick, left + 2, toAltar), settings(strategy)).getStep();
					toPortal = planner.plan(portal(start - 2 * tick, left, toPortal), settings(strategy)).getStep();
					assertEquals("altar from " + start + " at tick " + tick, Step.GO_TO_ALTAR, toAltar);
					assertEquals("portal from " + start + " at tick " + tick, Step.ENTER_PORTAL, toPortal);
				}
			}
		}
	}
}
