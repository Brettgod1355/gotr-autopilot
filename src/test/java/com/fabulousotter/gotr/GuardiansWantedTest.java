package com.fabulousotter.gotr;

import com.fabulousotter.gotr.plan.Strategy;
import org.junit.Test;

import static org.junit.Assert.assertEquals;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

public class GuardiansWantedTest
{
	@Test
	public void onlyGeneralHasItsOwnNumberAndNeverFewerThanTwo()
	{
		for (Strategy strategy : Strategy.values())
		{
			// 0 and 1 could be set before.
			for (int stored : new int[]{0, 1, 2, 5, 10})
			{
				GotrAutopilotConfig config = mock(GotrAutopilotConfig.class);
				when(config.strategy()).thenReturn(strategy);
				when(config.desiredGuardians()).thenReturn(stored);
				assertEquals(strategy + " " + stored, strategy == Strategy.GENERAL ? Math.max(2, stored) : 2, GotrAutopilotPlugin.guardiansWanted(config));
			}
		}
	}
}
