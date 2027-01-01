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
import com.fabulousotter.gotr.overlay.InstructionOverlay;
import com.fabulousotter.gotr.plan.Strategy;
import java.awt.BorderLayout;
import java.awt.Color;
import java.awt.Cursor;
import java.awt.event.MouseAdapter;
import java.awt.event.MouseEvent;
import java.util.function.Consumer;
import javax.swing.JButton;
import javax.swing.JLabel;
import javax.swing.JPanel;
import net.runelite.client.ui.ColorScheme;

/** A game of the history. Opened with a click it has the button that copies its report. */
class GameCard extends Card
{
	static final Color WON = new Color(110, 225, 110);

	/** Asks for the report to be copied, and is told whether there was one. */
	interface Copier
	{
		void copy(Game game, Consumer<Boolean> done);
	}

	GameCard(Game game, boolean named, boolean open, Runnable clicked, Copier copier)
	{
		Color colour = game.getResult() == Game.Result.WON ? WON : game.getResult() == Game.Result.LOST ? InstructionOverlay.HIGH : ColorScheme.LIGHT_GRAY_COLOR;
		JPanel top = row(strategy(game.getStrategy()), Color.WHITE, game.points() == 1 ? "1 point" : game.points() + " points", Color.WHITE);
		JLabel result = new JLabel(result(game));
		result.setForeground(colour);
		top.add(result, BorderLayout.CENTER);
		add(top);
		add(row(clock(game.getSeconds()) + (named ? ", " + game.getName() : ""), ColorScheme.LIGHT_GRAY_COLOR, number(game.getXp()) + " XP", ColorScheme.LIGHT_GRAY_COLOR));
		setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
		addMouseListener(new MouseAdapter()
		{
			@Override
			public void mousePressed(MouseEvent e)
			{
				clicked.run();
			}
		});
		if (open)
		{
			paint(ColorScheme.DARKER_GRAY_HOVER_COLOR);
			add(row("Points", ColorScheme.TEXT_COLOR, game.getElemental() + " elemental, " + game.getCatalytic() + " catalytic", Color.WHITE));
			add(row("Energy", ColorScheme.TEXT_COLOR, "E " + game.getElementalEnergy() + " / C " + game.getCatalyticEnergy(), Color.WHITE));
			JButton[] button = new JButton[1];
			button[0] = Buttons.button("Copy game report", ColorScheme.BRAND_ORANGE, () ->
				copier.copy(game, there -> button[0].setText(there ? "Copied! Now paste it" : "Report no longer saved")));
			add(button[0]);
		}
	}

	private static JPanel row(String left, Color leftColour, String right, Color rightColour)
	{
		JPanel row = new JPanel(new BorderLayout(6, 0));
		row.setOpaque(false);
		row.setAlignmentX(LEFT_ALIGNMENT);
		JLabel first = new JLabel(left);
		first.setForeground(leftColour);
		JLabel second = new JLabel(right);
		second.setForeground(rightColour);
		row.add(first, BorderLayout.WEST);
		row.add(second, BorderLayout.EAST);
		return row;
	}

	static String strategy(Strategy strategy)
	{
		return strategy == Strategy.GENERAL ? "Team" : strategy.toString();
	}

	static String result(Game game)
	{
		return game.getResult() == Game.Result.WON ? "Won" : game.getResult() == Game.Result.LOST ? "Lost" : "Left early";
	}

	static String clock(int seconds)
	{
		return String.format("%d:%02d", seconds / 60, seconds % 60);
	}

	static String number(int number)
	{
		return String.format("%,d", number);
	}
}
