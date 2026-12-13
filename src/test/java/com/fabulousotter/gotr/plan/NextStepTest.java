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
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertNull;
import org.junit.Test;

public class NextStepTest
{
	private static final WorldPoint CENTRE = new WorldPoint(3615, 9510, 0);
	private static final PlannerSettings SOLO = PlannerSettings.builder().strategy(Strategy.SOLO).build();

	private final Planner planner = new Planner();

	private static Snapshot.SnapshotBuilder atFire()
	{
		return Snapshot.builder().location(Location.ALTAR_ROOM).altarRoom(Altar.FIRE).phase(GamePhase.ACTIVE).secondsSinceStart(300).maxPower(263).power(80)
			.portalGuardians(ImmutableMap.of(Altar.FIRE, new WorldPoint(3617, 9514, 0), Altar.BLOOD, new WorldPoint(3613, 9514, 0)))
			.barriers(ImmutableList.of(new BarrierState(CENTRE, CellTier.STRONG, 40))).emptyTiles(ImmutableList.of(new WorldPoint(3605, 9508, 0)))
			.guardiansMax(2).guardiansActive(2).guardianTiers(ImmutableList.of(CellTier.OVERCHARGED, CellTier.OVERCHARGED)).guardianHealth(80)
			.anyPortalThisGame(true).altarVisitedThisGame(true).runecraftLevel(50).agilityLevel(59).chisel(true).pickaxe(true)
			.essence(20).freeSlots(0).fragments(120).unchargedCells(5).secondsToNextPortal(60).activeElemental(Altar.FIRE).altarSecondsRemaining(8);
	}

	private Instruction next(Snapshot s, PlannerSettings c)
	{
		return planner.next(s, c, planner.plan(s, c));
	}

	@Test
	public void saysWhereTheCellGoes()
	{
		Instruction guardian = next(atFire().guardiansActive(1).guardianTiers(ImmutableList.of(CellTier.OVERCHARGED)).build(), SOLO);
		assertNotNull(guardian);
		assertEquals(Step.CELL_GUARDIAN, guardian.getStep());
		assertEquals("Make an overcharged", guardian.getHeadline().substring(0, 19));
		Instruction barrier = next(atFire().barriers(ImmutableList.of(new BarrierState(CENTRE, CellTier.STRONG, 20))).build(), SOLO);
		assertNotNull(barrier);
		assertEquals("Strengthen the strong barrier", barrier.getHeadline());
	}

	@Test
	public void saysNothingOfWhatIsNotCertain()
	{
		Snapshot temple = atFire().location(Location.TEMPLE).altarRoom(null).essence(0).freeSlots(20).build();
		for (Step step : new Step[]{Step.MINE_FRAGMENTS, Step.WAIT_FOR_ALTAR, Step.GO_TO_ALTAR, Step.CRAFT_ESSENCE, Step.ENTER_PORTAL, Step.CELL_GUARDIAN})
		{
			assertNull(planner.next(temple, SOLO, Instruction.builder().step(step).headline("").build()));
		}
		// Nor outside Solo, where others use their cells too.
		assertNull(next(atFire().guardiansActive(1).build(), PlannerSettings.builder().strategy(Strategy.MASS).build()));
	}

	@Test
	public void theLastStonesEndTheGame()
	{
		// Recorded, 11:31: "Next: make a strong catalytic guardian" with the winning stones in hand, and then "Use your cell on an empty tile".
		Snapshot s = atFire().location(Location.TEMPLE).altarRoom(null).power(232).essence(0).elementalStones(37).freeSlots(12).chargedCell(CellTier.STRONG)
			.guardiansActive(1).guardianTiers(ImmutableList.of(CellTier.OVERCHARGED)).build();
		Instruction now = planner.plan(s, SOLO);
		assertEquals("This finishes the game", now.getDetail());
		assertEquals("Use your cell on an empty tile", planner.next(s, SOLO, now).getHeadline());
		assertNull(next(s.toBuilder().chargedCell(null).build(), SOLO));
	}

	@Test
	public void saysHowTheSetupGoesOn()
	{
		Snapshot s = Snapshot.builder().location(Location.TEMPLE).phase(GamePhase.COUNTDOWN).secondsToStart(45).maxPower(263).guardiansMax(2).chisel(true).pickaxe(true)
			.unchargedCells(0).freeSlots(20).weakCellTablePresent(true).portalGuardians(ImmutableMap.of(Altar.FIRE, new WorldPoint(3617, 9514, 0), Altar.BLOOD, new WorldPoint(3613, 9514, 0)))
			.emptyTiles(ImmutableList.of(CENTRE, new WorldPoint(3625, 9508, 0))).build();
		assertEquals(Step.PRE_TAKE_WEAK_CELL, next(s, SOLO).getStep());
		assertEquals(Step.PRE_BUILD_BARRIER, next(s.toBuilder().unchargedCells(10).build(), SOLO).getStep());
	}

	@Test
	public void everyStepOfTheSetupNamesTheNext()
	{
		// With one weak cell on the centre barrier or two, before the game and with the last of it in the round.
		for (boolean second : new boolean[]{true, false})
		{
			PlannerSettings c = PlannerSettings.builder().strategy(Strategy.SOLO).secondWeakCell(second).build();
			for (boolean round : new boolean[]{false, true})
			{
				WorldPoint right = new WorldPoint(3625, 9502, 0);
				Snapshot s = Snapshot.builder().location(Location.TEMPLE).phase(round ? GamePhase.ACTIVE : GamePhase.COUNTDOWN).secondsToStart(round ? -1 : 60)
					.secondsSinceStart(round ? 3 : -1).altarSecondsRemaining(round ? 117 : -1).secondsToNextPortal(round ? 157 : -1).maxPower(263).guardiansMax(2)
					.chisel(true).pickaxe(true).unchargedCells(10).freeSlots(20).weakCellTablePresent(true)
					.portalGuardians(ImmutableMap.of(Altar.FIRE, new WorldPoint(3617, 9514, 0), Altar.BLOOD, new WorldPoint(3613, 9514, 0)))
					.emptyTiles(ImmutableList.of(CENTRE, right)).build();
				int weakCells = 0;
				Instruction now = planner.plan(s, c);
				while (now.getStep() != Step.MINE_FRAGMENTS && now.getStep() != Step.PRE_POSITION)
				{
					Instruction next = planner.next(s, c, now);
					assertNotNull(second + " " + round + " " + now.getHeadline(), next);
					weakCells += now.getStep() == Step.PRE_TAKE_WEAK_CELL ? 1 : 0;
					s = StepOutcome.of(s, now);
					now = planner.plan(s, c);
					assertEquals(next.getStep(), now.getStep());
					assertEquals(next.getLocation(), now.getLocation());
				}
				// Before the game one more is fetched, to have in hand.
				assertEquals((second ? 4 : 3) + (round ? 0 : 1), weakCells);
			}
		}
	}
}
