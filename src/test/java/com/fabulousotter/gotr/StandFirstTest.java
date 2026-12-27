package com.fabulousotter.gotr;

import com.fabulousotter.gotr.plan.Instruction;
import com.fabulousotter.gotr.plan.Step;
import net.runelite.api.coords.WorldPoint;
import org.junit.Test;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNull;

public class StandFirstTest
{
	private static final WorldPoint TILE = new WorldPoint(3625, 9508, 0);
	private static final WorldPoint EAST = TILE.dx(1);

	@Test
	public void theTileToStandOnComesFirstUntilThePlayerIsThere()
	{
		Instruction place = Instruction.builder().step(Step.PRE_BUILD_BARRIER).location(TILE).standAt(EAST).build();
		assertEquals(EAST, GotrAutopilotPlugin.standFirst(place, TILE.dy(-3)));
		assertEquals(EAST, GotrAutopilotPlugin.standFirst(place, null));
		assertNull(GotrAutopilotPlugin.standFirst(place, EAST));
		assertNull(GotrAutopilotPlugin.standFirst(place.toBuilder().standAt(null).build(), TILE));
	}
}
