package com.fabulousotter.gotr.plan;

import com.fabulousotter.gotr.model.Altar;
import com.fabulousotter.gotr.model.CellTier;
import com.fabulousotter.gotr.state.BarrierState;
import com.fabulousotter.gotr.state.GamePhase;
import com.fabulousotter.gotr.state.Location;
import com.fabulousotter.gotr.state.Snapshot;
import com.google.common.collect.ImmutableList;
import com.google.common.collect.ImmutableMap;
import net.runelite.api.coords.WorldPoint;
import static org.junit.Assert.assertEquals;
import org.junit.Test;

public class ClosestBarrierTest
{
	private static final WorldPoint WEST = new WorldPoint(3605, 9506, 0);
	private static final WorldPoint MIDDLE = new WorldPoint(3615, 9510, 0);
	private static final WorldPoint EAST = new WorldPoint(3625, 9506, 0);

	private final Planner planner = new Planner();

	private static PlannerSettings settings(Strategy strategy, BarrierPriority priority)
	{
		return PlannerSettings.builder().strategy(strategy).barrierPriority(priority).desiredGuardians(0).build();
	}

	private static Snapshot.SnapshotBuilder game(int west, int middle, int east)
	{
		return Snapshot.builder().location(Location.TEMPLE).phase(GamePhase.ACTIVE).playerLocation(new WorldPoint(3607, 9498, 0))
			.barriers(ImmutableList.of(new BarrierState(WEST, CellTier.STRONG, west), new BarrierState(MIDDLE, CellTier.STRONG, middle),
				new BarrierState(EAST, CellTier.STRONG, east)))
			.portalGuardians(ImmutableMap.of(Altar.FIRE, new WorldPoint(3617, 9511, 0), Altar.BLOOD, new WorldPoint(3613, 9511, 0)))
			.anyPortalThisGame(true).altarVisitedThisGame(true).maxPower(1000).power(400).guardiansActive(10)
			.chargedCell(CellTier.STRONG).runecraftLevel(85).pickaxe(true).freeSlots(10);
	}

	private WorldPoint tended(Snapshot s, PlannerSettings c)
	{
		return planner.plan(s, c).getLocation();
	}

	@Test
	public void theSettingPicksBetweenNeedAndDistance()
	{
		Snapshot s = game(65, 60, 40).build();
		for (Strategy strategy : new Strategy[]{Strategy.MASS, Strategy.GENERAL})
		{
			assertEquals(EAST, tended(s, settings(strategy, BarrierPriority.LOWEST_HEALTH)));
			assertEquals(WEST, tended(s, settings(strategy, BarrierPriority.CLOSEST)));
		}
	}

	@Test
	public void oneAboutToBreakComesFirst()
	{
		assertEquals(EAST, tended(game(65, 60, 15).build(), settings(Strategy.MASS, BarrierPriority.CLOSEST_OR_UPGRADE)));
		// Also when already on the way to another.
		assertEquals(EAST, tended(game(65, 60, 15).chosenTile(WEST).build(), settings(Strategy.MASS, BarrierPriority.CLOSEST_OR_UPGRADE)));
	}

	@Test
	public void theNearestIsTakenHoweverGoodItsHealth()
	{
		// A recharge gives the same energy at each barrier, so a further one is only a longer walk.
		Snapshot s = game(-1, 60, -1).barriers(ImmutableList.of(new BarrierState(WEST, CellTier.OVERCHARGED, -1),
			new BarrierState(MIDDLE, CellTier.STRONG, 60), new BarrierState(EAST, CellTier.OVERCHARGED, -1))).build();
		assertEquals(WEST, tended(s, settings(Strategy.MASS, BarrierPriority.CLOSEST)));
	}

	@Test
	public void theWalkBackToTheBenchCounts()
	{
		// The left one is nearer to the workbench: from the Great Guardian 7 and 14 tiles, against 9 and 19 for the upper right.
		Snapshot s = game(100, 100, 90).chargedCell(CellTier.WEAK).playerLocation(new WorldPoint(3615, 9500, 0))
			.barrierTicks(ImmutableMap.of(WEST, 7, MIDDLE, 12, EAST, 6)).barrierReturnTicks(ImmutableMap.of(WEST, 14, MIDDLE, 21, EAST, 19)).build();
		PlannerSettings c = settings(Strategy.MASS, BarrierPriority.CLOSEST);
		assertEquals(WEST, tended(s, c));
		// With essence for an altar the bench is not next.
		assertEquals(EAST, tended(s.toBuilder().essence(20).build(), c));
	}

	@Test
	public void anEvenWalkGoesToTheOneNearerTheBench()
	{
		// The barriers in the gaps had no measured walk once, so east and west came out even. From where an altar trip ends it is
		// 11 tiles to either, then 13 back to the bench from the west one and 15 from the east one.
		PlannerSettings c = settings(Strategy.MASS, BarrierPriority.CLOSEST);
		Snapshot s = game(100, 100, 100).chargedCell(CellTier.WEAK).playerLocation(new WorldPoint(3615, 9491, 0)).essence(0)
			.barrierTicks(ImmutableMap.of(WEST, 11, MIDDLE, 19, EAST, 11)).barrierReturnTicks(ImmutableMap.of(WEST, 13, MIDDLE, 22, EAST, 15)).build();
		assertEquals(WEST, tended(s, c));
		// Going to an altar next, the walks are even and the bench still breaks the tie.
		assertEquals(WEST, tended(s.toBuilder().essence(20).build(), c));
		assertEquals(WEST, tended(s.toBuilder().essence(20).barriers(ImmutableList.of(new BarrierState(EAST, CellTier.STRONG, 100), new BarrierState(MIDDLE, CellTier.STRONG, 100),
			new BarrierState(WEST, CellTier.STRONG, 100))).build(), c));
	}

	@Test
	public void anEvenWalkInStepsGoesToTheOneThatLooksNearer()
	{
		// In steps the two are the same, as diagonal steps count as much as straight ones: 7 there from the Great Guardian and 14
		// back to the bench either way. West looks nearer, and is.
		PlannerSettings c = settings(Strategy.MASS, BarrierPriority.CLOSEST);
		WorldPoint west = new WorldPoint(3606, 9503, 0);
		WorldPoint east = new WorldPoint(3624, 9503, 0);
		Snapshot s = game(100, 100, 100).chargedCell(CellTier.WEAK).playerLocation(new WorldPoint(3615, 9500, 0))
			.barriers(ImmutableList.of(new BarrierState(east, CellTier.OVERCHARGED, -1), new BarrierState(west, CellTier.OVERCHARGED, -1)))
			.barrierTicks(ImmutableMap.of(west, 7, east, 7)).barrierReturnTicks(ImmutableMap.of(west, 14, east, 14)).build();
		assertEquals(west, tended(s, c));
		// Unmeasured, the same.
		assertEquals(west, tended(s.toBuilder().barrierTicks(ImmutableMap.of()).barrierReturnTicks(ImmutableMap.of()).build(), c));
	}

	@Test
	public void lowestHealthStrengthensBeforeToppingUp()
	{
		// Strictly the lowest first cost about 10 energy a game in simulation (500 to 490, 565 to 554), so a cell may strengthen one.
		PlannerSettings c = settings(Strategy.MASS, BarrierPriority.LOWEST_HEALTH);
		Snapshot s = game(100, 75, 100).chargedCell(CellTier.STRONG).barriers(ImmutableList.of(new BarrierState(WEST, CellTier.MEDIUM, 100),
			new BarrierState(MIDDLE, CellTier.STRONG, 75), new BarrierState(EAST, CellTier.OVERCHARGED, 85))).build();
		assertEquals(WEST, tended(s, c));
		// Under 60% it comes first.
		assertEquals(MIDDLE, tended(s.toBuilder().barriers(ImmutableList.of(new BarrierState(WEST, CellTier.MEDIUM, 100),
			new BarrierState(MIDDLE, CellTier.STRONG, 55), new BarrierState(EAST, CellTier.OVERCHARGED, 85))).build(), c));
	}

	@Test
	public void aStrongCellIsCarriedALittleFurtherToStrengthen()
	{
		PlannerSettings c = settings(Strategy.MASS, BarrierPriority.CLOSEST_OR_UPGRADE);
		Snapshot s = game(100, 100, 100).barriers(ImmutableList.of(new BarrierState(WEST, CellTier.OVERCHARGED, 100), new BarrierState(MIDDLE, CellTier.MEDIUM, 100),
			new BarrierState(EAST, CellTier.OVERCHARGED, 100))).barrierTicks(ImmutableMap.of(WEST, 7, MIDDLE, 12, EAST, 6)).barrierReturnTicks(ImmutableMap.of(WEST, 14, MIDDLE, 20, EAST, 15)).build();
		assertEquals(MIDDLE, tended(s, c));
		assertEquals(WEST, tended(s.toBuilder().chargedCell(CellTier.WEAK).build(), c));
	}

	@Test
	public void closestAloneGoesNoFurtherForAnything()
	{
		PlannerSettings c = settings(Strategy.MASS, BarrierPriority.CLOSEST);
		// Not for one about to break, nor on the way to another.
		assertEquals(WEST, tended(game(65, 60, 15).build(), c));
		assertEquals(WEST, tended(game(65, 60, 15).chosenTile(WEST).build(), c));
		// Not for one the cell would strengthen.
		Snapshot s = game(100, 100, 100).barriers(ImmutableList.of(new BarrierState(WEST, CellTier.OVERCHARGED, 100), new BarrierState(MIDDLE, CellTier.MEDIUM, 100),
			new BarrierState(EAST, CellTier.OVERCHARGED, 100))).barrierTicks(ImmutableMap.of(WEST, 7, MIDDLE, 12, EAST, 6)).barrierReturnTicks(ImmutableMap.of(WEST, 14, MIDDLE, 20, EAST, 15)).build();
		assertEquals(WEST, tended(s, c));
		// The nearest is strengthened where the cell does that.
		assertEquals(WEST, tended(s.toBuilder().barriers(ImmutableList.of(new BarrierState(WEST, CellTier.WEAK, 100), new BarrierState(MIDDLE, CellTier.MEDIUM, 100))).build(), c));
	}

	@Test
	public void theChoiceHoldsOnTheWay()
	{
		PlannerSettings c = settings(Strategy.MASS, BarrierPriority.CLOSEST);
		WorldPoint chosen = null;
		// A detour around the Great Guardian passes nearer to the others.
		for (int x = 3607; x <= 3630; x++)
		{
			Snapshot s = game(65, 60, 40).playerLocation(new WorldPoint(x, 9502, 0)).chosenTile(chosen).build();
			WorldPoint next = tended(s, c);
			assertEquals(WEST, next);
			chosen = next;
		}
	}

	@Test
	public void soloKeepsToItsOwnBarrier()
	{
		Snapshot s = game(65, 60, 65).build();
		assertEquals(MIDDLE, tended(s.toBuilder().barriers(ImmutableList.of(new BarrierState(WEST, CellTier.OVERCHARGED, -1),
			new BarrierState(MIDDLE, CellTier.STRONG, 60), new BarrierState(EAST, CellTier.WEAK, -1))).build(),
			settings(Strategy.SOLO, BarrierPriority.CLOSEST)));
		assertEquals(tended(s, settings(Strategy.SOLO, BarrierPriority.LOWEST_HEALTH)), tended(s, settings(Strategy.SOLO, BarrierPriority.CLOSEST)));
	}
}
