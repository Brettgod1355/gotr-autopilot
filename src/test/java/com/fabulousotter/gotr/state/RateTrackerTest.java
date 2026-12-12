package com.fabulousotter.gotr.state;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;
import org.junit.Test;

public class RateTrackerTest
{
	@Test
	public void theOpeningTenPercentIsNoOnesPowerUp()
	{
		// Recorded: the bar went from 0% to its opening 10%, read as the crowd powering up, and the
		// game was expected to close some two minutes in: the opening run was cut at 29 fragments.
		RateTracker rates = new RateTracker();
		rates.samplePower(100, 0);
		for (int t = 101; t < 160; t++)
		{
			rates.samplePower(t, 1000);
		}
		assertEquals(-1, rates.secondsToClose(1000, 10000));
		// The crowd's real rate is still learnt.
		for (int t = 160; t < 260; t++)
		{
			rates.samplePower(t, 1000 + (t - 160) * 10);
		}
		assertTrue(rates.secondsToClose(2000, 10000) > 0);
	}
}
