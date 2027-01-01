package com.fabulousotter.gotr;

import com.fabulousotter.gotr.state.GamePhase;
import com.fabulousotter.gotr.state.Location;
import com.fabulousotter.gotr.state.Snapshot;
import org.junit.Test;

import static org.junit.Assert.assertEquals;

public class StartAlertTest
{
	private final StartAlert alert = new StartAlert();

	private int at(GamePhase phase, int toStart, int estimate, int before)
	{
		return alert.due(Snapshot.builder().phase(phase).secondsToStart(toStart).secondsToNextGame(estimate).build(), before, false);
	}

	// How often it is said while the seconds run down, and with how many left.
	private String countdown(int from, int before)
	{
		StringBuilder said = new StringBuilder();
		for (int left = from; left >= 0; left--)
		{
			int due = at(left > 30 ? GamePhase.ENDED : GamePhase.COUNTDOWN, left > 30 ? -1 : left, left, before);
			said.append(due < 0 ? "" : due + " ");
		}
		return said.toString().trim();
	}

	@Test
	public void itIsSaidOnceAGameAtTheSecondsChosen()
	{
		for (int before : new int[]{1, 5, 10, 30, 31, 45, 60})
		{
			assertEquals("" + before, "" + before, countdown(62, before));
			assertEquals(-1, at(GamePhase.ACTIVE, -1, 400, before));
			assertEquals("the next game", "" + before, countdown(62, before));
			assertEquals(-1, at(GamePhase.CLOSING, -1, 70, before));
		}
	}

	@Test
	public void comingInLateItIsSaidAtOnce()
	{
		assertEquals(3, at(GamePhase.COUNTDOWN, 3, 3, 10));
		assertEquals(-1, at(GamePhase.COUNTDOWN, 2, 2, 10));
	}

	@Test
	public void aCountdownThatStartsOverIsSaidAgain()
	{
		assertEquals(10, at(GamePhase.COUNTDOWN, 10, 10, 10));
		assertEquals(-1, at(GamePhase.COUNTDOWN, 9, 9, 10));
		assertEquals(-1, at(GamePhase.COUNTDOWN, 30, 30, 10));
		assertEquals(10, at(GamePhase.COUNTDOWN, 10, 10, 10));
	}

	@Test
	public void outOnAnEmptyWorldTheCountdownHasStopped()
	{
		Snapshot out = Snapshot.builder().phase(GamePhase.COUNTDOWN).location(Location.LOBBY).secondsToStart(5).build();
		assertEquals(-1, alert.due(out, 5, true));
		// With others inside it goes on.
		assertEquals(5, alert.due(out, 5, false));
		alert.reset();
		assertEquals(5, alert.due(out.toBuilder().location(Location.TEMPLE).build(), 5, true));
	}

	@Test
	public void noGameNoAlarm()
	{
		// Nobody inside: the estimate runs out, and nothing starts.
		for (int left = 62; left >= 0; left--)
		{
			assertEquals(-1, at(GamePhase.ENDED, -1, left, 5));
		}
		assertEquals(-1, at(GamePhase.WAITING, -1, -1, 60));
	}
}
