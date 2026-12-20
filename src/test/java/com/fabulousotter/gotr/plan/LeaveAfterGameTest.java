package com.fabulousotter.gotr.plan;

import com.fabulousotter.gotr.model.CellTier;
import com.fabulousotter.gotr.state.GamePhase;
import com.fabulousotter.gotr.state.Location;
import com.fabulousotter.gotr.state.Snapshot;
import com.google.common.collect.ImmutableList;
import net.runelite.api.coords.WorldPoint;
import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNotEquals;
import org.junit.Test;

public class LeaveAfterGameTest
{
	private final Planner planner = new Planner();

	private static PlannerSettings leaving(Strategy strategy)
	{
		return PlannerSettings.builder().strategy(strategy).leaveAfterGame(true).build();
	}

	private static Snapshot.SnapshotBuilder over(GamePhase phase)
	{
		return Snapshot.builder().location(Location.TEMPLE).phase(phase).playedGame(true).maxPower(100).power(phase == GamePhase.CLOSING ? 100 : 0)
			.elementalEnergy(400).chisel(true).pickaxe(true).freeSlots(20).unchargedCells(3).guardiansMax(2).guardiansActive(2);
	}

	@Test
	public void waitsByTheBarrierUntilThePointsAreIn()
	{
		for (Strategy strategy : Strategy.values())
		{
			PlannerSettings c = leaving(strategy);
			Instruction wait = planner.plan(over(GamePhase.CLOSING).build(), c);
			assertEquals(Step.WAIT_TO_LEAVE, wait.getStep());
			assertEquals(Target.ENTRANCE_BARRIER, wait.getTarget());
			assertEquals(Urgency.HIGH, wait.getUrgency());
			Snapshot[] safe = {over(GamePhase.CLOSING).pointsCredited(true).build(), over(GamePhase.ENDED).build(), over(GamePhase.COUNTDOWN).secondsToStart(20).build()};
			for (Snapshot s : safe)
			{
				Instruction leave = planner.plan(s, c);
				assertEquals(Step.LEAVE_GAME, leave.getStep());
				assertEquals("Safe to exit now", leave.getHeadline());
			}
		}
	}

	@Test
	public void theLastOfTheGameComesFirst()
	{
		PlannerSettings solo = leaving(Strategy.SOLO);
		assertEquals(Step.POWER_UP, planner.plan(over(GamePhase.CLOSING).elementalStones(5).build(), solo).getStep());
		assertEquals(Step.POWER_UP, planner.plan(over(GamePhase.CLOSING).elementalStones(5).portalOpen(true).portalSecondsRemaining(20).build(), leaving(Strategy.MASS)).getStep());
		assertEquals(Step.CELL_BARRIER_BUILD, planner.plan(over(GamePhase.CLOSING).chargedCell(CellTier.STRONG)
			.emptyTiles(ImmutableList.of(new WorldPoint(3605, 9508, 0))).build(), solo).getStep());
		assertEquals(Step.DEPOSIT_RUNES, planner.plan(over(GamePhase.CLOSING).depositableRunes(1).build(), solo.toBuilder().depositRunes(true).build()).getStep());
		assertEquals(Step.LEAVE_HUGE_REMAINS, planner.plan(over(GamePhase.CLOSING).location(Location.HUGE_REMAINS).build(), leaving(Strategy.MASS)).getStep());
	}

	@Test
	public void aLostGameIsLeftAtOnce()
	{
		// Recorded: "Wait by the barrier, not safe to exit yet" for half a minute after a defeat, which gives no points.
		for (Strategy strategy : Strategy.values())
		{
			Snapshot lost = over(GamePhase.CLOSING).gameLost(true).elementalStones(5).chargedCell(CellTier.STRONG).build();
			assertEquals(Step.LEAVE_GAME, planner.plan(lost, leaving(strategy)).getStep());
			assertNotEquals(Step.POWER_UP, planner.plan(lost, PlannerSettings.builder().strategy(strategy).build()).getStep());
		}
	}

	@Test
	public void onlyAfterAGamePlayedAndWithTheSettingOn()
	{
		// Come in for the next game: get ready as ever.
		assertEquals(Step.PRE_TAKE_CELLS, planner.plan(over(GamePhase.ENDED).playedGame(false).pointsCredited(true).build(), leaving(Strategy.SOLO)).getStep());
		assertEquals(Step.PRE_TAKE_CELLS, planner.plan(over(GamePhase.ENDED).build(), PlannerSettings.builder().strategy(Strategy.SOLO).build()).getStep());
	}

	@Test
	public void theDropdownCanKeepItToSolo()
	{
		for (Strategy strategy : Strategy.values())
		{
			assertEquals(false, LeaveAfterGame.OFF.appliesTo(strategy));
			assertEquals(true, LeaveAfterGame.ON.appliesTo(strategy));
			assertEquals(strategy == Strategy.SOLO, LeaveAfterGame.SOLO_ONLY.appliesTo(strategy));
		}
		assertEquals("Solo only", LeaveAfterGame.SOLO_ONLY.toString());
	}

	@Test
	public void noPortalToWaitInForTheNextGame()
	{
		Snapshot open = over(GamePhase.ENDED).portalOpen(true).portalSecondsRemaining(20).unchargedCells(10).build();
		assertEquals(Step.LEAVE_GAME, planner.plan(open, leaving(Strategy.MASS)).getStep());
		Snapshot closing = over(GamePhase.ACTIVE).power(95).secondsToClose(10).portalOpen(true).portalSecondsRemaining(20).freeSlots(5).anyPortalThisGame(true).altarVisitedThisGame(true).build();
		assertEquals("Enter the portal and wait inside", planner.plan(closing.toBuilder().unchargedCells(10).build(), PlannerSettings.builder().strategy(Strategy.MASS).build()).getHeadline());
		assertNotEquals("Enter the portal and wait inside", planner.plan(closing.toBuilder().unchargedCells(10).build(), leaving(Strategy.MASS)).getHeadline());
	}
}
