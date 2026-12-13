package com.fabulousotter.gotr.state;

import com.fabulousotter.gotr.model.CellTier;
import com.google.common.collect.ImmutableList;
import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;
import org.junit.Test;

public class GuardianRosterTest
{
	private final GuardianRoster roster = new GuardianRoster();

	@Test
	public void aNewGuardianSurvivesACountThatLags()
	{
		roster.seen(1, CellTier.WEAK);
		roster.seen(2, CellTier.OVERCHARGED);
		assertEquals(2, roster.standing(1).size());
		assertEquals(2, roster.standing(2).size());
	}

	@Test
	public void guardiansAreRememberedOutOfViewAndTheOneWithTheLeastLeftIsDropped()
	{
		// Recorded, 4:42: the weak one had fallen out of sight, and the overcharged one was taken to be gone.
		roster.seen(1, CellTier.WEAK);
		roster.seen(2, CellTier.OVERCHARGED);
		roster.outOfView();
		assertEquals(2, roster.standing(2).size());
		assertEquals(ImmutableList.of(CellTier.OVERCHARGED), roster.standing(1));
		assertTrue(roster.standing(0).isEmpty());
		// A strong one nearly gone goes before a weak one that is not.
		roster.seen(3, CellTier.STRONG);
		roster.seen(4, CellTier.WEAK);
		roster.health(3, 10);
		roster.outOfView();
		assertEquals(ImmutableList.of(CellTier.WEAK), roster.standing(1));
	}

	@Test
	public void theLowestHealthSeenIsRememberedWhileItStands()
	{
		assertEquals(-1, roster.lowestHealth());
		roster.seen(1, CellTier.OVERCHARGED);
		roster.seen(2, CellTier.STRONG);
		roster.health(1, 63);
		roster.health(2, 20);
		roster.health(3, 5);
		assertEquals(20, roster.lowestHealth());
		// Away and back: the same one keeps it until its bar shows again.
		roster.outOfView(2, false);
		roster.seen(2, CellTier.STRONG);
		assertEquals(20, roster.lowestHealth());
		roster.outOfView(2, true);
		assertEquals(63, roster.lowestHealth());
		// A new guardian under an old number starts afresh, and one dropped by the count is forgotten.
		roster.seen(1, CellTier.WEAK);
		assertEquals(-1, roster.lowestHealth());
		roster.health(1, 40);
		roster.outOfView();
		assertTrue(roster.standing(0).isEmpty());
		assertEquals(-1, roster.lowestHealth());
	}

	@Test
	public void eachThatStandsIsListedTheWeakestFirst()
	{
		assertTrue(roster.guardians(2).isEmpty());
		roster.seen(1, CellTier.OVERCHARGED);
		roster.seen(2, CellTier.STRONG);
		// Neither has been hit in sight yet.
		assertEquals(2, roster.guardians(2).size());
		assertEquals(-1, roster.guardians(2).get(0).getHealthPercent());
		roster.health(1, 80);
		assertEquals(ImmutableList.of(new GuardianState(CellTier.OVERCHARGED, 80), new GuardianState(CellTier.STRONG, -1)), roster.guardians(2));
		roster.health(2, 40);
		assertEquals(ImmutableList.of(new GuardianState(CellTier.STRONG, 40), new GuardianState(CellTier.OVERCHARGED, 80)), roster.guardians(2));
		// One falls in view, and one by the count of the game.
		roster.outOfView(2, true);
		assertEquals(ImmutableList.of(new GuardianState(CellTier.OVERCHARGED, 80)), roster.guardians(1));
		roster.outOfView();
		assertTrue(roster.guardians(0).isEmpty());
	}

	@Test
	public void aDeathInViewIsForgottenAtOnce()
	{
		roster.seen(1, CellTier.STRONG);
		roster.outOfView(1, true);
		assertTrue(roster.standing(1).isEmpty());
	}
}
