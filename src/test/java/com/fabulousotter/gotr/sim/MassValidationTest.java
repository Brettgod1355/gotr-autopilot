package com.fabulousotter.gotr.sim;

import com.fabulousotter.gotr.plan.Strategy;
import java.util.stream.IntStream;
import static org.junit.Assert.assertEquals;
import org.junit.Test;

/**
 * The simulation against eleven full Mass games recorded at 67 and 68 Runecraft with 16 in the pouch: 524 s, 556 energy (450 to 658),
 * 6.6 altar trips, 3.3 portals of 39 essence and an opening of 139 fragments.
 */
public class MassValidationTest
{
	@Test
	public void theSimulationPlaysLikeTheRecordedGames()
	{
		int n = 1000;
		MassGame.STRATEGY = Strategy.MASS;
		MassGame.OPENING = 130;
		MassGame.SAVED_E = 0;
		MassGame.SAVED_C = 0;
		try
		{
			double[] r = IntStream.range(0, n).parallel().mapToObj(i ->
			{
				MassGame g = new MassGame(i, 67, 16);
				g.play();
				return new double[]{g.tick * .6, g.elE + g.catE, g.cTrips, g.cPortals, g.portalVisits == 0 ? 0 : (double) g.portalYield / g.portalVisits};
			}).reduce(new double[5], (a, b) -> new double[]{a[0] + b[0], a[1] + b[1], a[2] + b[2], a[3] + b[3], a[4] + b[4]});
			assertEquals("game length", 524, r[0] / n, 20);
			// 556 as recorded, with the advice of then. The trips before a portal since are worth 13 more in simulation.
			assertEquals("energy", 556 + 13, r[1] / n, 30);
			assertEquals("altar trips", 6.6, r[2] / n, .7);
			assertEquals("portals", 3.3, r[3] / n, .8);
			assertEquals("essence a portal", 39, r[4] / n, 3);
		}
		finally
		{
			MassGame.OPENING = 110;
			MassGame.SAVED_E = -1;
			MassGame.SAVED_C = -1;
		}
	}
}
