package com.fabulousotter.gotr.sim;

import com.fabulousotter.gotr.plan.Strategy;
import java.util.stream.IntStream;
import static org.junit.Assert.assertEquals;
import org.junit.Test;

/**
 * The simulation against six full Mass games recorded at 54 Runecraft with pouches of 18 (about one
 * fragment a tick, an opening of about 130, games of 502 to 524 s): 555 energy (514 to 590, read off the HUD at the close), 6.3 altar trips,
 * three portals of about 40 essence. Balancing by saved points is left out, as those games were played before it.
 */
public class MassValidationTest
{
	@Test
	public void theSimulationPlaysLikeTheRecordedGames()
	{
		int n = 1000;
		MassGame.STRATEGY = Strategy.MASS;
		MassGame.RATE = .245;
		MassGame.LARGE = 10;
		MassGame.OPENING = 130;
		MassGame.SAVED_E = 0;
		MassGame.SAVED_C = 0;
		try
		{
			double[] r = IntStream.range(0, n).parallel().mapToObj(i ->
			{
				MassGame g = new MassGame(i, 54, 18);
				g.play();
				return new double[]{g.tick * .6, g.elE + g.catE, g.cTrips, g.cPortals, g.portalVisits == 0 ? 0 : (double) g.portalYield / g.portalVisits};
			}).reduce(new double[5], (a, b) -> new double[]{a[0] + b[0], a[1] + b[1], a[2] + b[2], a[3] + b[3], a[4] + b[4]});
			assertEquals("game length", 513, r[0] / n, 30);
			assertEquals("energy", 555, r[1] / n, 56);
			assertEquals("altar trips", 6.3, r[2] / n, 1);
			assertEquals("portals", 3, r[3] / n, .5);
			assertEquals("essence a portal", 40, r[4] / n, 4);
		}
		finally
		{
			MassGame.LARGE = 8;
			MassGame.OPENING = 110;
			MassGame.SAVED_E = -1;
			MassGame.SAVED_C = -1;
			MassGame.RATE = .25;
		}
	}
}
