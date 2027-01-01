package com.fabulousotter.gotr.history;

import com.fabulousotter.gotr.plan.Strategy;
import java.util.Arrays;
import java.util.Collections;
import org.junit.Test;

import static org.junit.Assert.assertEquals;

public class TotalsTest
{
	static Game.GameBuilder game(Game.Result result, int seconds)
	{
		return Game.builder().account("a").name("Main").strategy(Strategy.MASS).result(result).seconds(seconds).elemental(2).catalytic(3).xp(6000);
	}

	@Test
	public void addedUpWithTheBest()
	{
		Totals totals = Totals.of(Arrays.asList(
			game(Game.Result.WON, 500).build(),
			game(Game.Result.WON, 300).late(true).build(),
			game(Game.Result.LEFT, 100).elemental(0).catalytic(0).xp(500).build(),
			game(Game.Result.WON, 480).elemental(5).catalytic(4).build(),
			game(Game.Result.WON, 490).build(),
			game(Game.Result.WON, 495).build(),
			game(Game.Result.LOST, 700).elemental(0).catalytic(0).build()));
		assertEquals(7, totals.getGames());
		assertEquals(5, totals.getWon());
		assertEquals(29, totals.getPoints());
		assertEquals(36500, totals.getXp());
		assertEquals("one joined late is no record", 480, totals.getFastest());
		assertEquals(9, totals.getMostPoints());
		assertEquals(3, totals.getStreak());
		assertEquals(36500 * 3600 / 3065, totals.getXpPerHour());
	}

	@Test
	public void noGamesAtAll()
	{
		assertEquals(new Totals(0, 0, 0, 0, 0, 0, 0, 0), Totals.of(Collections.emptyList()));
	}
}
