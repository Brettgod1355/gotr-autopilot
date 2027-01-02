package com.fabulousotter.gotr.history;

import com.fabulousotter.gotr.GotrAutopilotConfig;
import com.fabulousotter.gotr.GotrAutopilotPlugin;
import com.fabulousotter.gotr.plan.Instruction;
import com.fabulousotter.gotr.plan.Step;
import com.fabulousotter.gotr.plan.Strategy;
import com.fabulousotter.gotr.state.GamePhase;
import com.fabulousotter.gotr.state.Location;
import com.fabulousotter.gotr.state.Snapshot;
import java.util.Arrays;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.Future;
import net.runelite.api.Client;
import net.runelite.api.MenuAction;
import net.runelite.api.MenuEntry;
import net.runelite.api.Player;
import net.runelite.api.Skill;
import net.runelite.api.events.GameTick;
import net.runelite.api.events.MenuOptionClicked;
import net.runelite.client.config.ConfigManager;
import net.runelite.client.events.ClientShutdown;
import org.junit.Before;
import org.junit.Test;
import org.mockito.ArgumentCaptor;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertSame;
import static org.junit.Assert.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.clearInvocations;
import static org.mockito.Mockito.doReturn;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

public class GameRecorderTest
{
	private final Client client = mock(Client.class);
	private final GotrAutopilotPlugin plugin = mock(GotrAutopilotPlugin.class);
	private final GotrAutopilotConfig config = mock(GotrAutopilotConfig.class);
	private final ConfigManager configManager = mock(ConfigManager.class);
	private final GameStore store = mock(GameStore.class);
	private final GameRecorder recorder = new GameRecorder(client, plugin, config, configManager, store);
	private final Snapshot playing = Snapshot.builder().location(Location.TEMPLE).phase(GamePhase.ACTIVE).secondsSinceStart(0).savedElementalPoints(10).savedCatalyticPoints(20).maxPower(1000).build();
	private int tick;
	private int startTick;
	private int xp = 700_000;

	@Before
	public void loggedIn()
	{
		Player player = mock(Player.class);
		when(player.getName()).thenReturn("Some Player");
		when(client.getLocalPlayer()).thenReturn(player);
		when(client.getAccountHash()).thenReturn(255L);
		when(client.getWorld()).thenReturn(400);
		when(client.getTickCount()).thenAnswer(call -> tick);
		when(client.getSkillExperience(Skill.RUNECRAFT)).thenAnswer(call -> xp);
		when(config.strategy()).thenReturn(Strategy.SOLO);
		when(configManager.getConfigurationKeys("gotrautopilot.")).thenReturn(Arrays.asList("gotrautopilot.strategy"));
		when(configManager.getConfiguration("gotrautopilot", "strategy")).thenReturn("SOLO");
		step("Mine the large remains");
	}

	private void step(String headline)
	{
		when(plugin.getInstruction()).thenReturn(Instruction.builder().step(Step.GO_TO_ALTAR).headline(headline).build());
	}

	// The game's clock runs on: from the seconds given, or with 0 from where it was.
	private void ticks(int count, Snapshot s)
	{
		if (s.getSecondsSinceStart() > 0)
		{
			startTick = tick - s.getSecondsSinceStart() * 10 / 6;
		}
		for (int i = 0; i < count; i++)
		{
			boolean runs = s.getPhase() == GamePhase.ACTIVE && s.getSecondsSinceStart() >= 0;
			when(plugin.getSnapshot()).thenReturn(runs ? s.toBuilder().secondsSinceStart((tick - startTick) * 6 / 10).build() : s);
			recorder.onGameTick(new GameTick());
			tick++;
		}
	}

	private Game saved()
	{
		ArgumentCaptor<Game> game = ArgumentCaptor.forClass(Game.class);
		verify(store).add(game.capture(), any());
		return game.getValue();
	}

	private String report()
	{
		ArgumentCaptor<String> report = ArgumentCaptor.forClass(String.class);
		verify(store).add(any(), report.capture());
		return report.getValue();
	}

	private static MenuOptionClicked click(MenuAction action, String option, String target, int item)
	{
		MenuEntry entry = mock(MenuEntry.class);
		when(entry.getType()).thenReturn(action);
		when(entry.getOption()).thenReturn(option);
		when(entry.getTarget()).thenReturn(target);
		when(entry.getItemId()).thenReturn(item);
		return new MenuOptionClicked(entry);
	}

	@Test
	public void aGameWonFromTheStart()
	{
		ticks(1000, playing);
		xp += 8450;
		assertTrue(recorder.isRecording());
		ticks(200, playing.toBuilder().phase(GamePhase.CLOSING).secondsSinceStart(-1).elementalEnergy(437).catalyticEnergy(459).build());
		assertEquals(8450, recorder.xpThisGame());
		Snapshot credited = playing.toBuilder().phase(GamePhase.CLOSING).pointsCredited(true).savedElementalPoints(14).savedCatalyticPoints(25).build();
		ticks(20, credited);
		// Rewards taken before the rifts shut are not taken off.
		ticks(20, credited.toBuilder().savedElementalPoints(13).savedCatalyticPoints(24).build());
		verify(store, never()).add(any(), any());
		ticks(1, credited.toBuilder().phase(GamePhase.ENDED).build());
		Game game = saved();
		assertEquals(437, game.getElementalEnergy());
		assertEquals(459, game.getCatalyticEnergy());
		assertEquals(Game.Result.WON, game.getResult());
		assertEquals(720, game.getSeconds());
		assertFalse(game.isLate());
		assertEquals(4, game.getElemental());
		assertEquals(5, game.getCatalytic());
		assertEquals(8450, game.getXp());
		assertEquals(Strategy.SOLO, game.getStrategy());
		assertEquals("ff", game.getAccount());
		assertEquals("Some Player", game.getName());
		assertFalse(recorder.isRecording());
	}

	@Test
	public void whatIsPlacedAfterTheGameDoesNotCount()
	{
		ticks(100, playing);
		xp += 500;
		Snapshot won = playing.toBuilder().phase(GamePhase.CLOSING).pointsCredited(true).savedElementalPoints(13).savedCatalyticPoints(22).elementalEnergy(350).catalyticEnergy(152).build();
		ticks(5, won);
		ticks(5, won.toBuilder().elementalEnergy(352).catalyticEnergy(154).build());
		ticks(1, won.toBuilder().phase(GamePhase.ENDED).build());
		assertEquals(350, saved().getElementalEnergy());
		assertEquals(152, saved().getCatalyticEnergy());
	}

	@Test
	public void closingTheClientKeepsTheGame()
	{
		Future<?> written = CompletableFuture.completedFuture(null);
		doReturn(written).when(store).saved();
		recorder.onClientShutdown(new ClientShutdown());
		verify(store, never()).add(any(), any());
		ticks(100, playing);
		xp += 500;
		ticks(5, playing.toBuilder().phase(GamePhase.CLOSING).pointsCredited(true).savedElementalPoints(13).build());
		ClientShutdown closing = new ClientShutdown();
		recorder.onClientShutdown(closing);
		assertEquals(Game.Result.WON, saved().getResult());
		assertSame(written, closing.getTasks().peek());
		assertFalse(recorder.isRecording());
	}

	@Test
	public void theNextGameIsOneOfItsOwnWithoutTheCountdownHeard()
	{
		// Out after a win, or in the middle of a game, and back within the minute with the next one under way.
		for (boolean won : new boolean[]{true, false})
		{
			clearInvocations(store);
			startTick = tick;
			ticks(800, playing);
			xp += 5000;
			ticks(40, won ? playing.toBuilder().phase(GamePhase.CLOSING).pointsCredited(true).savedElementalPoints(13).build() : playing.toBuilder().secondsSinceStart(480).build());
			ticks(70, Snapshot.OUTSIDE);
			verify(store, never()).add(any(), any());
			for (int second = 20; second < 400; second++)
			{
				ticks(second % 3 == 0 ? 1 : 2, playing.toBuilder().secondsSinceStart(second).build());
			}
			Game first = saved();
			assertEquals(won ? Game.Result.WON : Game.Result.LEFT, first.getResult());
			assertEquals(5000, first.getXp());
			assertEquals(0, recorder.xpThisGame());
			clearInvocations(store);
			xp += 6000;
			ticks(5, playing.toBuilder().phase(GamePhase.CLOSING).pointsCredited(true).savedElementalPoints(13).build());
			ticks(1, playing.toBuilder().phase(GamePhase.COUNTDOWN).build());
			Game second = saved();
			assertEquals(Game.Result.WON, second.getResult());
			assertEquals(6000, second.getXp());
			assertEquals(400, second.getSeconds(), 15);
		}
	}

	@Test
	public void aGameLostBringsNothing()
	{
		ticks(100, playing);
		xp += 500;
		ticks(1, playing);
		ticks(5, playing.toBuilder().gameLost(true).build());
		ticks(1, playing.toBuilder().gameLost(true).phase(GamePhase.ENDED).build());
		Game game = saved();
		assertEquals(Game.Result.LOST, game.getResult());
		assertEquals(0, game.points());
	}

	@Test
	public void leavingForGoodAndComingBack()
	{
		ticks(50, playing.toBuilder().secondsSinceStart(200).build());
		xp += 500;
		ticks(5, playing);
		// Out for something and back in, or through an altar's fade: the same game.
		ticks(30, playing.toBuilder().location(Location.LOBBY).build());
		ticks(60, Snapshot.OUTSIDE);
		ticks(5, playing);
		verify(store, never()).add(any(), any());
		ticks(GameRecorder.GONE_TICKS + 1, Snapshot.OUTSIDE);
		Game game = saved();
		assertEquals(Game.Result.LEFT, game.getResult());
		assertTrue(game.isLate());
	}

	@Test
	public void wonByTheOthersAfterLeaving()
	{
		ticks(50, playing);
		xp += 500;
		ticks(5, playing);
		ticks(5, playing.toBuilder().location(Location.LOBBY).build());
		ticks(1, playing.toBuilder().location(Location.LOBBY).phase(GamePhase.ENDED).build());
		assertEquals(Game.Result.LEFT, saved().getResult());
	}

	@Test
	public void anotherWorldIsAnotherGame()
	{
		ticks(50, playing);
		xp += 500;
		ticks(5, playing);
		when(client.getWorld()).thenReturn(401);
		ticks(1, playing);
		assertEquals(Game.Result.LEFT, saved().getResult());
		assertTrue(recorder.isRecording());
		assertEquals(0, recorder.xpThisGame());
	}

	@Test
	public void watchingIsNotPlaying()
	{
		ticks(50, playing.toBuilder().location(Location.LOBBY).build());
		assertFalse(recorder.isRecording());
		ticks(50, playing);
		ticks(1, playing.toBuilder().phase(GamePhase.ENDED).build());
		verify(store, never()).add(any(), any());
	}

	@Test
	public void theReportSaysWhatWasShownAndDoneWithoutNames()
	{
		ticks(10, playing);
		recorder.onMenuOptionClicked(click(MenuAction.GAME_OBJECT_FIRST_OPTION, "Mine", "<col=ffff>Large guardian remains", 0));
		recorder.onMenuOptionClicked(click(MenuAction.PLAYER_FIRST_OPTION, "Follow", "Another Player", 0));
		recorder.onMenuOptionClicked(click(MenuAction.CC_OP, "Message", "A Friend", -1));
		recorder.onMenuOptionClicked(click(MenuAction.CC_OP, "Fill", "Colossal pouch", 26784));
		step("Craft 38 essence");
		ticks(1, playing);
		step("Craft 37 essence");
		ticks(1, playing);
		xp += 100;
		ticks(1, playing.toBuilder().elementalEnergy(80).build());
		recorder.mark();
		ticks(1, playing.toBuilder().phase(GamePhase.ENDED).build());
		String report = report();
		assertTrue(report, report.startsWith("GOTR Autopilot "));
		assertTrue(report, report.contains("Settings: strategy=SOLO\n"));
		assertTrue(report, report.contains("SAID Mine the large remains"));
		assertTrue(report, report.contains("0:06 CLICK Mine Large guardian remains\n"));
		assertTrue(report, report.contains("CLICK Fill Colossal pouch\n"));
		assertTrue(report, report.contains("SAID Craft 38 essence"));
		assertFalse("only the number is another", report.contains("Craft 37"));
		assertTrue(report, report.contains("ENERGY E80 C0\n"));
		assertTrue(report, report.contains("MARKED BY THE PLAYER"));
		for (String secret : new String[]{"Some Player", "Another Player", "A Friend", "ff"})
		{
			assertFalse(secret, report.contains(secret));
		}
	}

	@Test
	public void aReportFitsAGitHubIssue()
	{
		GameReport report = new GameReport();
		for (int i = 0; i < 20_000; i++)
		{
			report.line(i, "CLICK something " + i);
		}
		assertTrue(report.toString().length() < 60_000);
		assertTrue(report.toString().endsWith("the rest is left out\n"));
	}
}
