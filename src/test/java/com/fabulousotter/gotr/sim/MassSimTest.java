package com.fabulousotter.gotr.sim;

import com.fabulousotter.gotr.plan.Strategy;
import java.util.Map;
import java.util.TreeMap;
import static org.junit.Assert.assertTrue;
import org.junit.Test;

public class MassSimTest
{
	// Recorded: from the large remains to the pool, the bench, the pool and the parts by the entrance, in the 40 s before a portal.
	@Test
	public void theWalkToTheBenchIsNotBrokenOff()
	{
		int games = 600, turned = 0, energy = 0;
		Map<String, Integer> what = new TreeMap<>();
		MassGame.STRATEGY = Strategy.MASS;
		for (int i = 0; i < games; i++)
		{
			MassGame game = new MassGame(i, 54, 18);
			game.play();
			energy += game.elE + game.catE;
			for (String flip : game.flips)
			{
				if (flip.contains("DEPOSIT_RUNES") && flip.contains("MINE_FRAGMENTS") && !flip.startsWith("TURNED MINE"))
				{
					turned++;
					what.merge(flip, 1, Integer::sum);
				}
			}
		}
		assertTrue(what.toString(), turned <= games / 50);
		assertTrue("energy " + energy / games, energy / games >= 465);
	}
}
