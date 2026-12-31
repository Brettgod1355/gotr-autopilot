package com.fabulousotter.gotr.overlay;

import com.fabulousotter.gotr.model.PouchType;
import com.fabulousotter.gotr.plan.Step;
import com.fabulousotter.gotr.state.Location;
import com.fabulousotter.gotr.state.PouchState;
import com.fabulousotter.gotr.state.Snapshot;
import com.google.common.collect.ImmutableList;
import static org.junit.Assert.assertEquals;
import org.junit.Test;

public class WornPouchTest
{
	private static void check(boolean marked, boolean degraded, boolean wearing, Location location)
	{
		PouchState pouch = new PouchState(PouchType.COLOSSAL, 0, 16, degraded);
		Snapshot s = Snapshot.builder().location(location).pouches(ImmutableList.of(pouch))
			.pouchesWearing(wearing ? ImmutableList.of("colossal") : ImmutableList.of()).build();
		assertEquals(marked, ItemHighlightOverlay.marksRepair(s, Step.PRE_TAKE_CELLS, pouch.getItemId()));
		// During the repair wherever that is, but only a pouch that wants it.
		assertEquals(degraded || wearing, ItemHighlightOverlay.marksRepair(s, Step.PRE_REPAIR_POUCHES, pouch.getItemId()));
		assertEquals(false, ItemHighlightOverlay.marksRepair(s, Step.PRE_REPAIR_POUCHES, PouchType.GIANT.getItemId()));
	}

	@Test
	public void aPouchToRepairIsMarkedInTheLobbyAndDuringTheRepair()
	{
		check(true, false, true, Location.LOBBY);
		check(true, true, false, Location.LOBBY);
		check(false, false, false, Location.LOBBY);
		check(false, false, true, Location.TEMPLE);
		check(false, true, false, Location.ALTAR_ROOM);
	}
}
