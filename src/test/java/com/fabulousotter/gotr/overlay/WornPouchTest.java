package com.fabulousotter.gotr.overlay;

import com.fabulousotter.gotr.model.PouchType;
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
		assertEquals(marked, ItemHighlightOverlay.repairInLobby(s, pouch.getItemId()));
		assertEquals(false, ItemHighlightOverlay.repairInLobby(s, PouchType.GIANT.getItemId()));
	}

	@Test
	public void aPouchToRepairIsMarkedInTheLobbyOnly()
	{
		check(true, false, true, Location.LOBBY);
		check(true, true, false, Location.LOBBY);
		check(false, false, false, Location.LOBBY);
		check(false, false, true, Location.TEMPLE);
		check(false, true, false, Location.ALTAR_ROOM);
	}
}
