package com.fabulousotter.gotr.panel;

import com.fabulousotter.gotr.history.Game;
import com.fabulousotter.gotr.overlay.Figures;
import com.fabulousotter.gotr.plan.Strategy;
import com.fabulousotter.gotr.state.Snapshot;
import java.awt.Color;
import java.awt.Component;
import java.awt.event.MouseEvent;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;
import java.util.function.Consumer;
import java.util.stream.Collectors;
import java.util.stream.Stream;
import javax.swing.JButton;
import javax.swing.JPanel;
import javax.swing.SwingUtilities;
import net.runelite.client.ui.FontManager;
import org.junit.Test;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

public class HistoryTabTest
{
	private final List<Game> copied = new ArrayList<>();
	private boolean there = true;
	private final HistoryTab tab = new HistoryTab((Game game, Consumer<Boolean> done) ->
	{
		copied.add(game);
		done.accept(there);
	}, account -> { });

	private static Game game(String account, long at, Strategy strategy)
	{
		return Game.builder().account(account).name(account.toUpperCase()).at(at).strategy(strategy).result(Game.Result.WON).seconds(600).elemental(4).catalytic(5).xp(8000).build();
	}

	private List<GameCard> cards()
	{
		return Stream.of(tab.list.getComponents()).filter(GameCard.class::isInstance).map(GameCard.class::cast).collect(Collectors.toList());
	}

	private static void press(Component c)
	{
		c.dispatchEvent(new MouseEvent(c, MouseEvent.MOUSE_PRESSED, 0, 0, 1, 1, 1, false));
	}

	@Test
	public void theLoggedInCharacterAnotherOrAll()
	{
		List<Game> games = Arrays.asList(game("a", 4, Strategy.MASS), game("b", 3, Strategy.SOLO), game("a", 2, Strategy.SOLO));
		tab.show(games, "a", "New name");
		assertEquals(2, cards().size());
		assertTrue(tab.who.isVisible());
		assertEquals("New name", tab.who.box.getItemAt(0));
		tab.who.box.setSelectedItem("All characters");
		assertEquals(3, cards().size());
		tab.show(games, "a", "New name");
		assertEquals("left as chosen", 3, cards().size());
		tab.show(games, "b", "B");
		assertEquals("another one logged in", 1, cards().size());
	}

	@Test
	public void oneCharacterNeedsNoChoice()
	{
		tab.show(Collections.singletonList(game("a", 1, Strategy.MASS)), null, "");
		assertFalse(tab.who.isVisible());
		assertEquals(1, cards().size());
		tab.show(Collections.emptyList(), null, "");
		assertEquals(0, cards().size());
	}

	@Test
	public void eachStrategyByItself()
	{
		tab.show(Arrays.asList(game("a", 4, Strategy.MASS), game("a", 3, Strategy.SOLO), game("a", 2, Strategy.GENERAL), game("a", 1, Strategy.SOLO)), "a", "A");
		int[] expected = {4, 1, 1, 2};
		for (int i = 0; i < expected.length; i++)
		{
			((JButton) tab.filter.getComponent(i)).doClick();
			assertEquals(expected[i], cards().size());
		}
	}

	@Test
	public void aClickOpensAGameAndItsReportIsCopied()
	{
		tab.show(Arrays.asList(game("a", 4, Strategy.MASS), game("a", 3, Strategy.SOLO)), "a", "A");
		int closed = cards().get(1).getComponentCount();
		press(cards().get(1));
		GameCard open = cards().get(1);
		assertEquals(closed + 3, open.getComponentCount());
		JButton copy = (JButton) open.getComponent(open.getComponentCount() - 1);
		copy.doClick();
		assertEquals(3, copied.get(0).getAt());
		assertEquals("Copied! Now paste it", copy.getText());
		there = false;
		copy.doClick();
		assertEquals("Report no longer saved", copy.getText());
		press(cards().get(1));
		assertEquals(closed, cards().get(1).getComponentCount());
	}

	@Test
	public void aLongHistoryComesInParts()
	{
		List<Game> games = new ArrayList<>();
		for (int i = 0; i < HistoryTab.PAGE + 10; i++)
		{
			games.add(game("a", 1000 - i, Strategy.MASS));
		}
		tab.show(games, "a", "A");
		assertEquals(HistoryTab.PAGE, cards().size());
		((JButton) tab.list.getComponent(tab.list.getComponentCount() - 1)).doClick();
		assertEquals(HistoryTab.PAGE + 10, cards().size());
	}

	@Test
	public void daysByName()
	{
		LocalDate today = LocalDate.of(2027, 1, 1);
		assertEquals("Today", HistoryTab.day(today, today));
		assertEquals("Yesterday", HistoryTab.day(today.minusDays(1), today));
		assertEquals("December 30, 2026", HistoryTab.day(today.minusDays(2), today));
		assertEquals("January 1", HistoryTab.day(today, today.plusDays(5)));
	}

	@Test
	public void goalsGoByTheLatestGames()
	{
		Snapshot s = Snapshot.builder().savedElementalPoints(14).savedCatalyticPoints(12).build();
		// 70 is at 737,627 and 71 at 814,445.
		assertEquals(Arrays.asList(new Figures.Line("Runecraft 71", "about 10 games", false), new Figures.Line("Reward searches", "12 saved up", false)),
			Goals.lines(s, 737_627, Collections.singletonList(game("a", 1, Strategy.MASS))));
		assertEquals("about 1 game", Goals.lines(s, 814_000, Collections.singletonList(game("a", 1, Strategy.MASS))).get(0).getValue());
		assertEquals("76,818 XP left", Goals.lines(s, 737_627, Collections.emptyList()).get(0).getValue());
		assertEquals(1, Goals.lines(s, 13_100_000, Collections.emptyList()).size());
		assertEquals(0, Goals.lines(Snapshot.OUTSIDE, 13_100_000, Collections.emptyList()).size());
	}

	@Test
	public void theButtonsKeepTheirHeight()
	{
		assertEquals(tab.filter.getPreferredSize().height, tab.filter.getMaximumSize().height);
		assertTrue(tab.filter.getMaximumSize().height > 20);
	}

	@Test
	public void wordsInAWiderCardLeaveNoLineEmpty() throws Exception
	{
		Card card = new Card();
		new JPanel().add(card);
		card.say(card.addText(FontManager.getRunescapeFont(), Color.WHITE), "Click a game to copy its report for bugs or ideas in Discord or GitHub.");
		int before = card.getPreferredSize().height;
		card.setSize(600, 400);
		card.doLayout();
		SwingUtilities.invokeAndWait(() -> { });
		assertTrue(card.getPreferredSize().height < before);
	}
}
