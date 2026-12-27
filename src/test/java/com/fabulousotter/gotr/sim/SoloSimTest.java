package com.fabulousotter.gotr.sim;

import java.nio.file.Files;
import java.nio.file.Paths;
import java.util.Map;
import java.util.TreeMap;
import static org.junit.Assert.assertTrue;
import org.junit.Test;

public class SoloSimTest
{
	@Test
	public void theAdviceDoesNotSwapBackAndForth() throws Exception
	{
		Map<String, Integer> count = new TreeMap<>();
		Map<String, Integer> results = new TreeMap<>();
		StringBuilder out = new StringBuilder();
		for (int[] setup : new int[][]{{41, 9}, {85, 40}})
		{
			for (int seed = 0; seed < 1000; seed++)
			{
				SoloGame game = new SoloGame(seed, setup[0], setup[1]);
				game.play();
				for (String flip : game.flips)
				{
					count.merge(flip, 1, Integer::sum);
				}
				results.merge(setup[0] + " " + game.result.split(" ")[0], 1, Integer::sum);
				if (game.result.startsWith("won"))
				{
					results.merge(setup[0] + " won seconds", game.tick * 6 / 10, Integer::sum);
				}
				results.merge(setup[0] + " barriers lost", game.breaks, Integer::sum);
				if (seed < 2 || (!game.flips.isEmpty() && out.length() < 60000))
				{
					out.append("== rc").append(setup[0]).append(" seed ").append(seed).append(' ').append(game.result)
						.append(' ').append(game.flips).append('\n').append(game.log);
				}
			}
		}
		out.insert(0, "flips " + count + "\nresults " + results + "\n");
		Files.write(Paths.get("build/solo-sim.txt"), out.toString().getBytes("UTF-8"));
		// Once in some 600 games the seconds fall so that it does, and not evenly. A rule that swaps does it far more often.
		assertTrue(count.toString(), count.values().stream().mapToInt(n -> n).sum() <= 10);
	}
}
