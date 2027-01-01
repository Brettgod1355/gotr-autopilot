package com.fabulousotter.gotr.history;

import com.google.gson.Gson;
import java.io.File;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.StandardOpenOption;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;
import java.util.concurrent.ScheduledExecutorService;
import net.runelite.client.util.Filepath;
import org.junit.Before;
import org.junit.Rule;
import org.junit.Test;
import org.junit.rules.TemporaryFolder;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.doAnswer;
import static org.mockito.Mockito.mock;

public class GameStoreTest
{
	@Rule
	public final TemporaryFolder folder = new TemporaryFolder();
	private final ScheduledExecutorService executor = mock(ScheduledExecutorService.class);
	private final List<String> reports = new ArrayList<>();
	private int changes;

	@Before
	public void atOnce()
	{
		doAnswer(call ->
		{
			((Runnable) call.getArgument(0)).run();
			return null;
		}).when(executor).execute(any());
	}

	private GameStore open()
	{
		GameStore store = new GameStore(new Gson(), executor);
		store.open(Filepath.Unchecked.getRooted(folder.getRoot().toPath()), () -> changes++);
		return store;
	}

	private static Game game(String account, long at)
	{
		return TotalsTest.game(Game.Result.WON, 500).account(account).name("Name of " + account).at(at).build();
	}

	@Test
	public void gamesAreThereTheNextTimeTheLatestFirst()
	{
		GameStore store = open();
		store.add(game("a", 1), "first");
		store.add(game("b", 2), "second");
		store.add(game("a", 3), "third\nin two lines");
		assertEquals(4, changes);
		List<Game> expected = Arrays.asList(game("a", 3), game("b", 2), game("a", 1));
		assertEquals(expected, store.games());
		GameStore again = open();
		assertEquals(expected, again.games());
		again.report(game("a", 3), reports::add);
		assertEquals(Collections.singletonList("third\nin two lines"), reports);
	}

	@Test
	public void theFolderIsMadeForTheFirstGame()
	{
		Filepath none = Filepath.Unchecked.getRooted(folder.getRoot().toPath().resolve("plugin-data").resolve("gotr-autopilot"));
		GameStore store = new GameStore(new Gson(), executor);
		store.open(none, () -> changes++);
		assertEquals(Collections.emptyList(), store.games());
		store.add(game("a", 1), "first");
		GameStore again = new GameStore(new Gson(), executor);
		again.open(none, () -> changes++);
		assertEquals(Collections.singletonList(game("a", 1)), again.games());
		again.report(game("a", 1), reports::add);
		assertEquals(Collections.singletonList("first"), reports);
	}

	@Test
	public void aSpoiltLineCostsThatGameAlone() throws Exception
	{
		GameStore store = open();
		store.add(game("a", 1), "");
		Files.write(new File(folder.getRoot(), "a.jsonl").toPath(), "\n{\"account\":\"a\",\"na\nnull\n{}".getBytes(StandardCharsets.UTF_8), StandardOpenOption.APPEND);
		store.add(game("a", 2), "");
		assertEquals(Arrays.asList(game("a", 2), game("a", 1)), open().games());
	}

	@Test
	public void onlyTheLatestReportsAreKept()
	{
		GameStore store = open();
		store.add(game("b", 1), "another's");
		for (int i = 1; i <= GameStore.REPORTS + 2; i++)
		{
			store.add(game("a", i), "report " + i);
		}
		assertEquals(GameStore.REPORTS + 3, store.games().size());
		for (Game game : Arrays.asList(game("a", 1), game("a", 2), game("a", 3), game("b", 1)))
		{
			store.report(game, reports::add);
		}
		assertEquals(Arrays.asList(null, null, "report 3", "another's"), reports);
	}

	@Test
	public void clearingOneCharacterLeavesTheOthers()
	{
		GameStore store = open();
		store.add(game("a", 1), "");
		store.add(game("ab", 2), "");
		store.clear("a");
		assertEquals(Collections.singletonList(game("ab", 2)), store.games());
		assertEquals(Collections.singletonList(game("ab", 2)), open().games());
		assertEquals(2, folder.getRoot().list().length);
		store.clear(null);
		assertTrue(store.games().isEmpty());
		assertEquals(0, folder.getRoot().list().length);
	}

	@Test
	public void withoutAFolderTheGamesAreStillShown()
	{
		GameStore store = new GameStore(new Gson(), executor);
		store.open(null, () -> changes++);
		store.add(game("a", 1), "report");
		assertEquals(1, store.games().size());
		store.report(game("a", 1), reports::add);
		assertEquals(Collections.singletonList(null), reports);
		store.clear(null);
		assertTrue(store.games().isEmpty());
	}

	@Test
	public void twoClientsAtOnceKeepEachOthersGames()
	{
		GameStore one = open();
		GameStore two = open();
		one.add(game("a", 1), "");
		two.add(game("a", 2), "");
		one.add(game("a", 3), "");
		assertEquals(Arrays.asList(game("a", 3), game("a", 2), game("a", 1)), open().games());
	}
}
