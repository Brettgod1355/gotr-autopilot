package com.fabulousotter.gotr.plan;

import com.fabulousotter.gotr.model.PouchType;
import com.fabulousotter.gotr.state.GamePhase;
import com.fabulousotter.gotr.state.Location;
import com.fabulousotter.gotr.state.PouchState;
import com.fabulousotter.gotr.state.Snapshot;
import com.google.common.collect.ImmutableList;
import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;
import org.junit.Test;

public class LateJoinTest
{
	private static final String LATE = "Too late for reward points", PERHAPS = "you may not reach the 300 energy";
	private static final PlannerSettings MASS = PlannerSettings.builder().strategy(Strategy.MASS).depositRunes(true).build();

	private final Planner planner = new Planner();

	private static Snapshot joined(int percent)
	{
		return Snapshot.builder().location(Location.TEMPLE).phase(GamePhase.ACTIVE).joinedPercent(percent).maxPower(100).power(percent)
			.guardiansActive(10).runecraftLevel(70).pickaxe(true).freeSlots(20).unchargedCells(10).build();
	}

	private boolean tooLate(Snapshot s, PlannerSettings c)
	{
		return planner.plan(s, c).getDetail().startsWith(LATE);
	}

	@Test
	public void fromFortyPercentOnTheNextGameIsPreparedFor()
	{
		assertFalse(tooLate(joined(39), MASS));
		assertTrue(tooLate(joined(40), MASS));
		Snapshot s = joined(54);
		assertEquals("Wait for the portal", planner.plan(s, MASS).getHeadline());
		assertEquals(Step.PRE_TAKE_CELLS, planner.plan(s.toBuilder().unchargedCells(0).build(), MASS).getStep());
		assertEquals(Step.DEPOSIT_RUNES, planner.plan(s.toBuilder().unchargedCells(0).depositableRunes(2).build(), MASS).getStep());
		Instruction portal = planner.plan(s.toBuilder().portalOpen(true).build(), MASS);
		assertEquals(Step.ENTER_PORTAL, portal.getStep());
		assertTrue(portal.getDetail(), portal.getDetail().endsWith("Wait inside for the next game"));
		Instruction inside = planner.plan(s.toBuilder().location(Location.HUGE_REMAINS).build(), MASS);
		assertEquals(Step.WAIT_FOR_PORTAL, inside.getStep());
		assertEquals("Wait inside for the next game", inside.getHeadline());
	}

	@Test
	public void thePouchesComeFirst()
	{
		Snapshot s = joined(54).toBuilder().portalOpen(true).depositableRunes(2).lunarSpellbook(true).magicLevel(67)
			.pouches(ImmutableList.of(new PouchState(PouchType.COLOSSAL, 0, 16, false))).pouchesWearing(ImmutableList.of("colossal")).build();
		// With no points to lose there is no need to wait for the end.
		assertEquals("Go out for Astral Contact runes", planner.plan(s, MASS).getHeadline());
		Snapshot runes = s.toBuilder().contactRunes(true).build();
		assertEquals(Step.ENTER_PORTAL, planner.plan(runes, MASS).getStep());
		assertEquals(Spell.ASTRAL_CONTACT, planner.plan(runes.toBuilder().location(Location.HUGE_REMAINS).build(), MASS).getSpell());
		assertEquals(Spell.ASTRAL_CONTACT, planner.plan(runes.toBuilder().portalOpen(false).build(), MASS).getSpell());
	}

	@Test
	public void earlierItIsOnlyAWarning()
	{
		for (int percent : new int[]{-1, 10, 19})
		{
			assertFalse(planner.plan(joined(percent), MASS).getDetail().contains(PERHAPS));
		}
		for (int percent : new int[]{20, 39})
		{
			Instruction warned = planner.plan(joined(percent), MASS);
			assertTrue(warned.getDetail(), warned.getDetail().contains(PERHAPS));
			assertEquals(planner.plan(joined(-1).toBuilder().power(percent).build(), MASS).getStep(), warned.getStep());
		}
	}

	@Test
	public void whoeverPlaysOnIsHelpedWithIt()
	{
		assertFalse(tooLate(joined(54).toBuilder().catalyticEnergy(20).build(), MASS));
		assertFalse(tooLate(joined(54).toBuilder().altarVisitedThisGame(true).build(), MASS));
		assertFalse(tooLate(joined(54), MASS.toBuilder().altarGoal(AltarGoal.EXPERIENCE).build()));
		assertFalse(tooLate(joined(54), MASS.toBuilder().leaveAfterGame(true).build()));
		assertFalse(tooLate(joined(54), MASS.toBuilder().strategy(Strategy.GENERAL).build()));
		assertFalse(tooLate(joined(54), MASS.toBuilder().strategy(Strategy.SOLO).build()));
		// There from the start, or in time, the power says nothing.
		assertFalse(tooLate(joined(10).toBuilder().power(54).build(), MASS));
	}
}
