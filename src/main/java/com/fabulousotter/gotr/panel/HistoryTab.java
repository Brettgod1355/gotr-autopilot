/*
 * Copyright (c) 2026, Brettgod1355 <github.com/Brettgod1355>
 * All rights reserved.
 *
 * Redistribution and use in source and binary forms, with or without
 * modification, are permitted provided that the following conditions are met:
 *
 * 1. Redistributions of source code must retain the above copyright notice, this
 *    list of conditions and the following disclaimer.
 * 2. Redistributions in binary form must reproduce the above copyright notice,
 *    this list of conditions and the following disclaimer in the documentation
 *    and/or other materials provided with the distribution.
 *
 * THIS SOFTWARE IS PROVIDED BY THE COPYRIGHT HOLDERS AND CONTRIBUTORS "AS IS" AND
 * ANY EXPRESS OR IMPLIED WARRANTIES, INCLUDING, BUT NOT LIMITED TO, THE IMPLIED
 * WARRANTIES OF MERCHANTABILITY AND FITNESS FOR A PARTICULAR PURPOSE ARE
 * DISCLAIMED. IN NO EVENT SHALL THE COPYRIGHT OWNER OR CONTRIBUTORS BE LIABLE FOR
 * ANY DIRECT, INDIRECT, INCIDENTAL, SPECIAL, EXEMPLARY, OR CONSEQUENTIAL DAMAGES
 * (INCLUDING, BUT NOT LIMITED TO, PROCUREMENT OF SUBSTITUTE GOODS OR SERVICES;
 * LOSS OF USE, DATA, OR PROFITS; OR BUSINESS INTERRUPTION) HOWEVER CAUSED AND
 * ON ANY THEORY OF LIABILITY, WHETHER IN CONTRACT, STRICT LIABILITY, OR TORT
 * (INCLUDING NEGLIGENCE OR OTHERWISE) ARISING IN ANY WAY OUT OF THE USE OF THIS
 * SOFTWARE, EVEN IF ADVISED OF THE POSSIBILITY OF SUCH DAMAGE.
 */
package com.fabulousotter.gotr.panel;

import com.fabulousotter.gotr.history.Game;
import com.fabulousotter.gotr.history.Totals;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.util.Collections;
import java.util.List;
import java.util.Locale;
import java.util.function.Consumer;
import java.util.stream.Collectors;
import javax.annotation.Nullable;
import javax.swing.BorderFactory;
import javax.swing.Box;
import javax.swing.BoxLayout;
import javax.swing.JButton;
import javax.swing.JLabel;
import javax.swing.JOptionPane;
import javax.swing.JPanel;
import net.runelite.client.ui.ColorScheme;
import net.runelite.client.ui.FontManager;

/** The games played, of one character or all, with what they come to. */
class HistoryTab extends JPanel
{
	/** More come with a button, so that a long history does not hold up the client. */
	static final int PAGE = 50;
	private static final DateTimeFormatter DAY = DateTimeFormatter.ofPattern("MMMM d", Locale.ENGLISH);

	final CharacterPicker who = new CharacterPicker(this::again);
	final Buttons.Row filter = new Buttons.Row(i -> again(), "All", "Mass", "Team", "Solo");
	final TotalsCard totals = new TotalsCard();
	final JPanel list = new JPanel();
	private final Card hint = new Card();
	private final JButton clear;
	private final GameCard.Copier copier;
	private List<Game> games = Collections.emptyList();
	private int shown = PAGE;
	private long open;

	HistoryTab(GameCard.Copier copier, Consumer<String> forget)
	{
		this.copier = copier;
		setLayout(new BoxLayout(this, BoxLayout.Y_AXIS));
		setOpaque(false);
		list.setLayout(new BoxLayout(list, BoxLayout.Y_AXIS));
		list.setOpaque(false);
		list.setAlignmentX(LEFT_ALIGNMENT);
		hint.say(hint.addText(FontManager.getRunescapeFont(), ColorScheme.TEXT_COLOR), "Click a game to copy its report for bugs or ideas in Discord or GitHub.");
		clear = Buttons.button("Clear history", ColorScheme.MEDIUM_GRAY_COLOR, () ->
		{
			String whose = who.chosen() == null ? "the games of all characters" : "all games of " + who.label();
			Object[] answers = {"Delete", "Keep"};
			if (JOptionPane.showOptionDialog(this, "Delete " + whose + "? This cannot be undone.", "GOTR Autopilot",
				JOptionPane.DEFAULT_OPTION, JOptionPane.WARNING_MESSAGE, null, answers, answers[1]) == 0)
			{
				forget.accept(who.chosen());
			}
		});
		add(who);
		add(filter);
		add(Box.createVerticalStrut(Card.GAP));
		add(totals);
		add(hint);
		add(list);
		add(Box.createVerticalStrut(Card.GAP));
		add(clear);
	}

	/** With the account logged in to, if any. */
	void show(List<Game> games, @Nullable String account, String name)
	{
		this.games = games;
		who.show(games, account, name);
		draw();
	}

	private void again()
	{
		shown = PAGE;
		open = 0;
		draw();
	}

	private void draw()
	{
		String kind = ((JButton) filter.getComponent(filter.chosen)).getText();
		List<Game> chosen = games.stream().filter(game -> (who.chosen() == null || who.chosen().equals(game.getAccount()))
			&& (filter.chosen == 0 || kind.equals(GameCard.strategy(game.getStrategy())))).collect(Collectors.toList());
		totals.show(Totals.of(chosen));
		hint.setVisible(!chosen.isEmpty());
		clear.setVisible(!games.isEmpty());
		list.removeAll();
		if (chosen.isEmpty())
		{
			Card none = new Card();
			none.say(none.addText(FontManager.getRunescapeFont(), ColorScheme.TEXT_COLOR), games.isEmpty() ? "Your games show here after you finish one." : "No such games yet.");
			list.add(none);
		}
		LocalDate today = LocalDate.now();
		LocalDate before = null;
		for (Game game : chosen.subList(0, Math.min(shown, chosen.size())))
		{
			LocalDate day = Instant.ofEpochMilli(game.getAt()).atZone(ZoneId.systemDefault()).toLocalDate();
			if (!day.equals(before))
			{
				before = day;
				JLabel heading = new JLabel(day(day, today));
				heading.setForeground(ColorScheme.LIGHT_GRAY_COLOR);
				heading.setBorder(BorderFactory.createEmptyBorder(Card.GAP, 0, 0, 0));
				list.add(heading);
			}
			list.add(new GameCard(game, who.chosen() == null, game.getAt() == open, () ->
			{
				open = game.getAt() == open ? 0 : game.getAt();
				draw();
			}, copier));
		}
		if (chosen.size() > shown)
		{
			list.add(Box.createVerticalStrut(Card.GAP));
			list.add(Buttons.button("Show more", ColorScheme.DARKER_GRAY_COLOR, () ->
			{
				shown += PAGE;
				draw();
			}));
		}
		revalidate();
		repaint();
	}

	static String day(LocalDate day, LocalDate today)
	{
		return day.equals(today) ? "Today" : day.equals(today.minusDays(1)) ? "Yesterday" : DAY.format(day) + (day.getYear() == today.getYear() ? "" : ", " + day.getYear());
	}
}
