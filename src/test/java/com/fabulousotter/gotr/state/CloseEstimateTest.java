package com.fabulousotter.gotr.state;

import java.io.BufferedReader;
import java.io.InputStreamReader;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.stream.Collectors;
import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;
import org.junit.Test;

public class CloseEstimateTest
{
	private final CloseEstimate estimate = new CloseEstimate();

	private static List<int[]> recorded() throws Exception
	{
		try (BufferedReader in = new BufferedReader(new InputStreamReader(CloseEstimateTest.class.getResourceAsStream("/com/fabulousotter/gotr/sim/mass-power.txt"))))
		{
			return in.lines().map(l -> Arrays.stream(l.split(" ")).mapToInt(Integer::parseInt).toArray()).collect(Collectors.toList());
		}
	}

	private static double mean(List<Double> misses)
	{
		return misses.stream().mapToDouble(Math::abs).average().orElse(0);
	}

	@Test
	public void recordedGamesAreForeseen() throws Exception
	{
		// By a steady rate the first of these is off by more than a thousand seconds.
		List<Double> early = new ArrayList<>(), middle = new ArrayList<>(), late = new ArrayList<>();
		for (int[] reached : recorded())
		{
			estimate.reset();
			int full = reached[reached.length - 1], i = 0;
			for (int tick = 0; tick < full; tick++)
			{
				while (reached[i] <= tick)
				{
					i++;
				}
				estimate.sample(tick, 1000 + 100 * i, 10000);
				double left = (full - tick) * 0.6;
				if (i > 0)
				{
					(left > 240 ? early : left > 60 ? middle : late).add(estimate.secondsLeft(tick) - left);
				}
			}
		}
		assertTrue("early " + mean(early), mean(early) < 30);
		assertTrue("middle " + mean(middle), mean(middle) < 13);
		assertTrue("late " + mean(late), mean(late) < 9);
	}

	@Test
	public void nothingIsSaidBeforeTheFirstHandIns()
	{
		estimate.sample(10, 0, 10000);
		estimate.sample(200, 1000, 10000);
		assertEquals(-1, estimate.secondsLeft(200));
		estimate.sample(235, 1100, 10000);
		assertEquals(339, estimate.secondsLeft(235));
		// A new game.
		estimate.sample(900, 0, 10000);
		assertEquals(-1, estimate.secondsLeft(900));
	}

	@Test
	public void aSlowCrowdIsBelieved()
	{
		// Steady, and twice as long as usual: no more than a quarter off for the second half.
		int full = 1400;
		for (int tick = 235; tick < full; tick++)
		{
			estimate.sample(tick, 1100 + 8900 * (tick - 235) / (full - 235), 10000);
			double left = (full - tick) * 0.6;
			if (tick > 820 && left > 30)
			{
				assertEquals("tick " + tick, left, estimate.secondsLeft(tick), left / 4 + 15);
			}
		}
	}

	@Test
	public void joinedUnderWayItKnowsAtOnce()
	{
		estimate.sample(50, 6000, 10000);
		assertEquals(152, estimate.secondsLeft(50));
	}

	@Test
	public void itRunsDownWhileNobodyHandsIn()
	{
		estimate.sample(0, 6000, 10000);
		int before = estimate.secondsLeft(0);
		for (int tick = 1; tick <= 20; tick++)
		{
			estimate.sample(tick, 6000, 10000);
			assertTrue(estimate.secondsLeft(tick) <= before);
			before = estimate.secondsLeft(tick);
		}
		assertEquals(140, before, 2);
	}
}
