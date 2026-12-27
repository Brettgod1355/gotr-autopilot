package com.fabulousotter.gotr;

import com.fabulousotter.gotr.plan.Instruction;
import com.fabulousotter.gotr.plan.Step;
import com.fabulousotter.gotr.plan.Strategy;
import com.fabulousotter.gotr.plan.Target;
import net.runelite.api.coords.WorldPoint;
import org.junit.Test;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNull;

public class AltarWaitTileTest
{
	@Test
	public void theAltarsAreWaitedForOnTheSideOfTheBestCells()
	{
		Instruction wait = Instruction.builder().step(Step.WAIT_FOR_ALTAR).target(Target.CENTRE_WAIT).build();
		assertEquals(new WorldPoint(3620, 9508, 0), GotrAutopilotPlugin.altarWaitTile(wait, Strategy.SOLO));
		assertEquals(new WorldPoint(3621, 9502, 0), GotrAutopilotPlugin.altarWaitTile(wait, Strategy.MASS));
		assertEquals(new WorldPoint(3621, 9502, 0), GotrAutopilotPlugin.altarWaitTile(wait, Strategy.GENERAL));
		// The portal is waited for by the Great Guardian as before.
		assertNull(GotrAutopilotPlugin.altarWaitTile(wait.toBuilder().step(Step.WAIT_FOR_PORTAL).build(), Strategy.SOLO));
	}
}
