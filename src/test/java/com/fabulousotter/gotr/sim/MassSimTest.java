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

	@Test
	public void eachGoalGivesMoreOfItsOwn()
	{
		int games = 400;
		double[] xp = new double[2], even = new double[2];
		MassGame.STRATEGY = Strategy.MASS;
		for (int i = 0; i < games; i++)
		{
			for (int k = 0; k < 2; k++)
			{
				MassGame game = new MassGame(i, 57, 18);
				game.forXp = k == 1;
				game.play();
				xp[k] += game.xp / games;
				even[k] += Math.min(game.elE, game.catE) / (double) games;
			}
		}
		assertTrue("xp " + xp[0] + " " + xp[1], xp[1] > xp[0] + 50);
		assertTrue("points " + even[0] + " " + even[1], even[0] > even[1] + 20);
	}
}
