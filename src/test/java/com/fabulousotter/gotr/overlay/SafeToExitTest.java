package com.fabulousotter.gotr.overlay;

import com.fabulousotter.gotr.state.GamePhase;
import com.fabulousotter.gotr.state.Location;
import com.fabulousotter.gotr.state.Snapshot;
import static org.junit.Assert.assertEquals;
import org.junit.Test;

public class SafeToExitTest
{
	private static void check(Boolean safe, Snapshot.SnapshotBuilder b)
	{
		Snapshot s = b.build();
		assertEquals(safe != null && safe, SceneOverlay.safeToLeave(s));
		assertEquals(safe != null && !safe, SceneOverlay.losesPointsByLeaving(s));
	}

	private static Snapshot.SnapshotBuilder in(GamePhase phase, int energy)
	{
		return Snapshot.builder().location(Location.TEMPLE).phase(phase).elementalEnergy(energy);
	}

	@Test
	public void notSafeUntilThePointsAreCredited()
	{
		check(null, in(GamePhase.COUNTDOWN, 0));
		check(null, in(GamePhase.ACTIVE, 0));
		check(false, in(GamePhase.ACTIVE, 40));
		check(false, in(GamePhase.ACTIVE, 40).pointsCredited(true));
		check(false, in(GamePhase.CLOSING, 400));
		check(true, in(GamePhase.CLOSING, 400).pointsCredited(true));
		check(true, in(GamePhase.ENDED, 400));
		check(true, in(GamePhase.COUNTDOWN, 0).pointsCredited(true));
		check(null, in(GamePhase.ACTIVE, 40).location(Location.ALTAR_ROOM));
	}

	@Test
	public void aLostGameHasNoPointsToWaitFor()
	{
		check(true, in(GamePhase.CLOSING, 1000).gameLost(true));
		check(true, in(GamePhase.ENDED, 0).gameLost(true));
	}
}
