package com.fabulousotter.gotr;

import com.fabulousotter.gotr.plan.Strategy;
import com.fabulousotter.gotr.state.GamePhase;
import com.fabulousotter.gotr.state.Location;
import com.fabulousotter.gotr.state.Snapshot;
import com.fabulousotter.gotr.state.StateTracker;
import java.util.ArrayList;
import java.util.EnumSet;
import java.util.List;
import net.runelite.api.Client;
import net.runelite.api.IndexedObjectSet;
import net.runelite.api.Player;
import net.runelite.api.WorldView;
import net.runelite.api.coords.WorldPoint;
import net.runelite.client.game.WorldService;
import net.runelite.http.api.worlds.World;
import net.runelite.http.api.worlds.WorldResult;
import net.runelite.http.api.worlds.WorldType;
import org.junit.Before;
import org.junit.Test;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNull;
import static org.mockito.Mockito.doReturn;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

public class StrategyCheckTest
{
	private static final String MASS_WORLD = "You're on Solo, but this is a mass world. Switch Strategy to Mass in the settings.";
	private static final String GENERAL_THERE = "You're on General / team, but this is a mass world. Switch Strategy to Mass in the settings.";
	private static final String SIX_OTHERS = "You're on Solo, but 6 other players are here. Switch Strategy to Mass in the settings.";
	private static final String ALONE = "You're alone here. Switch Strategy to Solo in the settings.";

	private final Client client = mock(Client.class);
	private final WorldService worldService = mock(WorldService.class);
	private final Player me = mock(Player.class);
	private final List<Player> players = new ArrayList<>();
	private final StateTracker tracker = mock(StateTracker.class);
	private final StrategyCheck check = new StrategyCheck(client, worldService, tracker);
	private static final WorldPoint IN_LOBBY = new WorldPoint(3615, 9478, 0);
	private static final WorldPoint INSIDE = new WorldPoint(3615, 9490, 0);

	@Before
	@SuppressWarnings("unchecked")
	public void before()
	{
		WorldResult worlds = new WorldResult();
		List<World> list = new ArrayList<>();
		list.add(World.builder().id(353).types(EnumSet.of(WorldType.MEMBERS)).activity("-").build());
		list.add(World.builder().id(409).types(EnumSet.of(WorldType.MEMBERS)).activity("Guardians of the Rift").build());
		list.add(World.builder().id(635).types(EnumSet.of(WorldType.MEMBERS)).activity("Hardcore World - Guardians of the Rift").build());
		worlds.setWorlds(list);
		when(worldService.getWorlds()).thenReturn(worlds);
		WorldView view = mock(WorldView.class);
		IndexedObjectSet<Player> set = mock(IndexedObjectSet.class);
		when(set.iterator()).thenAnswer(i -> players.iterator());
		doReturn(set).when(view).players();
		when(client.getTopLevelWorldView()).thenReturn(view);
		when(client.getLocalPlayer()).thenReturn(me);
		when(client.getWorld()).thenReturn(353);
		when(tracker.inLobby(IN_LOBBY)).thenReturn(true);
		others(0);
	}

	@Test
	public void soloAndGeneralOnAMassWorldAreWarnedAboutFromTheLobbyOn()
	{
		for (int world : new int[]{409, 635})
		{
			when(client.getWorld()).thenReturn(world);
			assertEquals(MASS_WORLD, check.tick(at(Location.LOBBY, GamePhase.WAITING, -1), Strategy.SOLO));
			assertEquals(MASS_WORLD, check.tick(at(Location.ALTAR_ROOM, GamePhase.ACTIVE, -1), Strategy.SOLO));
			assertNull(check.tick(at(Location.LOBBY, GamePhase.WAITING, -1), Strategy.MASS));
			assertEquals(GENERAL_THERE, check.tick(at(Location.LOBBY, GamePhase.WAITING, -1), Strategy.GENERAL));
			assertEquals(GENERAL_THERE, check.tick(at(Location.TEMPLE, GamePhase.ACTIVE, -1), Strategy.GENERAL));
		}
		when(client.getWorld()).thenReturn(353);
		assertNull(check.tick(at(Location.LOBBY, GamePhase.WAITING, -1), Strategy.SOLO));
	}

	@Test
	public void soloAmongManyIsWarnedAboutOnAnyWorldUntilTheRoundIsOver()
	{
		others(StrategyCheck.MANY - 1);
		assertNull(check.tick(at(Location.TEMPLE, GamePhase.COUNTDOWN, 40), Strategy.SOLO));
		others(6);
		assertEquals(SIX_OTHERS, check.tick(at(Location.TEMPLE, GamePhase.COUNTDOWN, 30), Strategy.SOLO));
		// They spread out, and from inside an altar none of them is seen.
		others(1);
		assertEquals(SIX_OTHERS, check.tick(at(Location.TEMPLE, GamePhase.ACTIVE, -1), Strategy.SOLO));
		others(0);
		assertEquals(SIX_OTHERS, check.tick(at(Location.ALTAR_ROOM, GamePhase.ACTIVE, -1), Strategy.SOLO));
		assertNull(check.tick(at(Location.TEMPLE, GamePhase.ACTIVE, -1), Strategy.MASS));
		assertNull("a team", check.tick(at(Location.TEMPLE, GamePhase.ACTIVE, -1), Strategy.GENERAL));
		check.tick(at(Location.TEMPLE, GamePhase.ENDED, -1), Strategy.SOLO);
		assertNull(check.tick(at(Location.TEMPLE, GamePhase.COUNTDOWN, 50), Strategy.SOLO));
	}

	@Test
	public void massAndGeneralAloneAreToldOfSoloShortlyBeforeTheStart()
	{
		for (int left = 45; left > StrategyCheck.ALONE_SECONDS; left--)
		{
			assertNull(check.tick(at(Location.TEMPLE, GamePhase.COUNTDOWN, left), left % 2 == 0 ? Strategy.MASS : Strategy.GENERAL));
		}
		assertEquals(ALONE, check.tick(at(Location.TEMPLE, GamePhase.COUNTDOWN, StrategyCheck.ALONE_SECONDS), Strategy.MASS));
		assertEquals(ALONE, check.tick(at(Location.TEMPLE, GamePhase.ACTIVE, -1), Strategy.MASS));
		assertNull(check.tick(at(Location.TEMPLE, GamePhase.ACTIVE, -1), Strategy.SOLO));
		assertEquals(ALONE, check.tick(at(Location.TEMPLE, GamePhase.ACTIVE, -1), Strategy.GENERAL));
		// Someone after all.
		others(1);
		assertNull(check.tick(at(Location.TEMPLE, GamePhase.ACTIVE, -1), Strategy.GENERAL));
		assertNull(check.tick(at(Location.TEMPLE, GamePhase.ACTIVE, -1), Strategy.MASS));
		others(0);
		assertNull(check.tick(at(Location.TEMPLE, GamePhase.ACTIVE, -1), Strategy.MASS));
	}

	@Test
	public void aCountdownThatBeginsAsOneComesInMeansNobodyIsThere()
	{
		// Recorded some 40 times: three ticks after the barrier on an empty world.
		for (Strategy strategy : new Strategy[]{Strategy.MASS, Strategy.GENERAL})
		{
			check.reset();
			assertNull(check.tick(at(Location.LOBBY, GamePhase.WAITING, -1), strategy));
			for (int i = 0; i < 3; i++)
			{
				assertNull(check.tick(at(Location.TEMPLE, GamePhase.WAITING, -1), strategy));
			}
			assertEquals(ALONE, check.tick(at(Location.TEMPLE, GamePhase.COUNTDOWN, 30), strategy));
			assertEquals("out again", ALONE, check.tick(at(Location.LOBBY, GamePhase.COUNTDOWN, 28), strategy));
			// A friend after all.
			others(1);
			assertNull(check.tick(at(Location.TEMPLE, GamePhase.COUNTDOWN, 25), strategy));
			others(0);
		}
		// Waiting inside as the game announces the last 30 seconds, and coming in while it counts already.
		check.reset();
		check.tick(at(Location.LOBBY, GamePhase.ENDED, -1), Strategy.MASS);
		for (int i = 0; i < 9; i++)
		{
			assertNull(check.tick(at(Location.TEMPLE, GamePhase.ENDED, -1), Strategy.MASS));
		}
		assertNull(check.tick(at(Location.TEMPLE, GamePhase.COUNTDOWN, 30), Strategy.MASS));
		check.reset();
		check.tick(at(Location.LOBBY, GamePhase.COUNTDOWN, 29), Strategy.MASS);
		assertNull(check.tick(at(Location.TEMPLE, GamePhase.COUNTDOWN, 28), Strategy.MASS));
	}

	@Test
	public void thoseInTheLobbyAreNotInTheGame()
	{
		more(3, IN_LOBBY);
		check.tick(at(Location.LOBBY, GamePhase.WAITING, -1), Strategy.MASS);
		check.tick(at(Location.TEMPLE, GamePhase.WAITING, -1), Strategy.MASS);
		assertEquals(ALONE, check.tick(at(Location.TEMPLE, GamePhase.COUNTDOWN, 30), Strategy.MASS));
		assertEquals(ALONE, check.tick(at(Location.TEMPLE, GamePhase.COUNTDOWN, 29), Strategy.MASS));
		// One of them comes in, and later goes: the next countdown that begins afresh says so.
		more(1, INSIDE);
		assertNull(check.tick(at(Location.TEMPLE, GamePhase.COUNTDOWN, 20), Strategy.MASS));
		others(0);
		more(4, IN_LOBBY);
		assertNull(check.tick(at(Location.LOBBY, GamePhase.COUNTDOWN, 15), Strategy.MASS));
		assertNull(check.tick(at(Location.TEMPLE, GamePhase.COUNTDOWN, 14), Strategy.MASS));
		assertEquals(ALONE, check.tick(at(Location.TEMPLE, GamePhase.COUNTDOWN, 30), Strategy.MASS));
	}

	@Test
	public void nobodySeenIsNotNobodyThere()
	{
		// Just come in, a game joined late, and a mass world not yet full.
		assertNull(check.tick(at(Location.TEMPLE, GamePhase.COUNTDOWN, 5), Strategy.MASS));
		check.reset();
		for (int i = 0; i < 50; i++)
		{
			assertNull(check.tick(at(Location.TEMPLE, GamePhase.ACTIVE, -1), Strategy.MASS));
		}
		when(client.getWorld()).thenReturn(409);
		for (int left = 45; left >= 0; left--)
		{
			assertNull(check.tick(at(Location.TEMPLE, GamePhase.COUNTDOWN, left), Strategy.MASS));
		}
	}

	@Test
	public void withoutTheListOfWorldsItGoesByThePlayers()
	{
		when(worldService.getWorlds()).thenReturn(null);
		when(client.getWorld()).thenReturn(409);
		assertNull(check.tick(at(Location.LOBBY, GamePhase.WAITING, -1), Strategy.SOLO));
		others(6);
		assertEquals(SIX_OTHERS, check.tick(at(Location.LOBBY, GamePhase.WAITING, -1), Strategy.SOLO));
	}

	private void others(int n)
	{
		players.clear();
		players.add(me);
		more(n, INSIDE);
	}

	private void more(int n, WorldPoint where)
	{
		for (int i = 0; i < n; i++)
		{
			Player player = mock(Player.class);
			when(player.getWorldLocation()).thenReturn(where);
			players.add(player);
		}
	}

	private static Snapshot at(Location location, GamePhase phase, int secondsToStart)
	{
		return Snapshot.builder().location(location).phase(phase).secondsToStart(secondsToStart).build();
	}
}
