package com.fabulousotter.gotr.overlay;

import com.fabulousotter.gotr.state.GuardianState;
import com.fabulousotter.gotr.model.CellTier;
import com.fabulousotter.gotr.model.Altar;
import com.fabulousotter.gotr.state.Snapshot;
import com.google.common.collect.ImmutableMap;
import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;
import org.junit.Test;

/** The points of the game under way, and the countdown over the open altars. */
public class GlanceTest
{
	@Test
	public void pointsAreRoundedDown()
	{
		assertEquals("E 0.0 / C 0.0", InstructionOverlay.gamePoints(Snapshot.builder().build()));
		assertEquals("E 1.3 / C 4.5", InstructionOverlay.gamePoints(Snapshot.builder().elementalEnergy(133).catalyticEnergy(451).build()));
		assertEquals("E 0.0 / C 1.9", InstructionOverlay.gamePoints(Snapshot.builder().elementalEnergy(9).catalyticEnergy(199).build()));
		assertEquals("E 2.0 / C 10.0", InstructionOverlay.gamePoints(Snapshot.builder().elementalEnergy(200).catalyticEnergy(1000).build()));
	}

	@Test
	public void theCountdownTurnsUrgentOnceTheAltarCannotBeReached()
	{
		// 20 tiles are 10 ticks, 6 seconds.
		Snapshot s = Snapshot.builder().guardianTravelTicks(ImmutableMap.of(Altar.FIRE, 20)).altarSecondsRemaining(6).build();
		assertFalse(SceneOverlay.outOfReach(s, Altar.FIRE));
		assertTrue(SceneOverlay.outOfReach(s.toBuilder().altarSecondsRemaining(5).build(), Altar.FIRE));
		assertFalse("the way is not known", SceneOverlay.outOfReach(s, Altar.MIND));
	}

	@Test
	public void aGuardianNotHitYetIsAsGoodAsNew()
	{
		assertEquals("~100%", InstructionOverlay.guardianHealth(new GuardianState(CellTier.STRONG, -1)));
		assertEquals("0%", InstructionOverlay.guardianHealth(new GuardianState(CellTier.STRONG, 0)));
		assertEquals("40%", InstructionOverlay.guardianHealth(new GuardianState(CellTier.OVERCHARGED, 40)));
	}
}
