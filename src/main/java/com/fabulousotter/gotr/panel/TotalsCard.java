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

import com.fabulousotter.gotr.history.Totals;
import com.fabulousotter.gotr.overlay.Figures;
import java.awt.Color;
import java.awt.Dimension;
import java.awt.GridLayout;
import java.util.Arrays;
import java.util.Collections;
import javax.swing.Box;
import javax.swing.BoxLayout;
import javax.swing.JButton;
import javax.swing.JLabel;
import javax.swing.JPanel;
import net.runelite.client.ui.ColorScheme;

/** What the games shown come to, with the records folded up below. */
class TotalsCard extends JPanel
{
	private final JPanel sums = new JPanel(new GridLayout(1, 3, 2, 0));
	private final FigureCard records = new FigureCard();
	final JButton fold = Buttons.button("", ColorScheme.DARKER_GRAY_COLOR, this::fold);
	private boolean open;
	private Totals totals;

	TotalsCard()
	{
		setLayout(new BoxLayout(this, BoxLayout.Y_AXIS));
		setOpaque(false);
		setAlignmentX(LEFT_ALIGNMENT);
		sums.setOpaque(false);
		sums.setAlignmentX(LEFT_ALIGNMENT);
		add(sums);
		add(Box.createVerticalStrut(Card.GAP));
		add(fold);
		add(records);
	}

	private void fold()
	{
		open = !open;
		show(totals);
	}

	void show(Totals totals)
	{
		this.totals = totals;
		sums.removeAll();
		sum(totals.getWon() + " of " + totals.getGames(), "won", GameCard.WON);
		sum(GameCard.number(totals.getPoints()), "points", Color.WHITE);
		sum(GameCard.number(totals.getXp()), "XP", Color.WHITE);
		sums.setMaximumSize(new Dimension(Integer.MAX_VALUE, sums.getPreferredSize().height));
		fold.setText(open ? "Records -" : "Records +");
		records.show(!open ? Collections.emptyList() : Arrays.asList(
			new Figures.Line("Fastest win", totals.getFastest() == 0 ? "-" : GameCard.clock(totals.getFastest()), false),
			new Figures.Line("Most points", String.valueOf(totals.getMostPoints()), false),
			new Figures.Line("Best win streak", String.valueOf(totals.getStreak()), false),
			new Figures.Line("XP per hour", GameCard.number(totals.getXpPerHour()), false)));
		revalidate();
		repaint();
	}

	private void sum(String value, String name, Color colour)
	{
		JPanel box = new JPanel(new GridLayout(2, 1));
		box.setBackground(ColorScheme.DARKER_GRAY_COLOR);
		JLabel top = new JLabel(value, JLabel.CENTER);
		top.setForeground(colour);
		JLabel bottom = new JLabel(name, JLabel.CENTER);
		bottom.setForeground(ColorScheme.LIGHT_GRAY_COLOR);
		box.add(top);
		box.add(bottom);
		sums.add(box);
	}
}
