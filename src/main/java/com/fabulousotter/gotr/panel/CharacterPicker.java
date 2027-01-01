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
import java.awt.BorderLayout;
import java.awt.Dimension;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import javax.annotation.Nullable;
import javax.swing.BorderFactory;
import javax.swing.JComboBox;
import javax.swing.JLabel;
import javax.swing.JPanel;
import net.runelite.client.ui.ColorScheme;

/** Whose games to show. Only there once a second character has played. */
class CharacterPicker extends JPanel
{
	final JComboBox<String> box = new JComboBox<>();
	// In the order of the box, with null for all of them.
	private final List<String> accounts = new ArrayList<>();
	private String chosen;
	private String current;
	private boolean filling;

	CharacterPicker(Runnable picked)
	{
		super(new BorderLayout(Card.GAP, 0));
		setOpaque(false);
		setAlignmentX(LEFT_ALIGNMENT);
		setBorder(BorderFactory.createEmptyBorder(0, 0, Card.GAP, 0));
		JLabel label = new JLabel("Character");
		label.setForeground(ColorScheme.TEXT_COLOR);
		add(label, BorderLayout.WEST);
		add(box, BorderLayout.CENTER);
		box.setFocusable(false);
		box.addActionListener(e ->
		{
			if (!filling)
			{
				chosen = accounts.get(box.getSelectedIndex());
				picked.run();
			}
		});
	}

	/** The account to show the games of, or null for all. */
	@Nullable
	String chosen()
	{
		return chosen;
	}

	String label()
	{
		return String.valueOf(box.getSelectedItem());
	}

	void show(List<Game> games, @Nullable String account, String name)
	{
		// The latest first, and so the name it goes by now.
		Map<String, String> names = new LinkedHashMap<>();
		if (account != null)
		{
			names.put(account, name);
		}
		games.forEach(game -> names.putIfAbsent(game.getAccount(), game.getName()));
		if (account != null && !account.equals(current))
		{
			current = account;
			chosen = account;
		}
		if (!names.containsKey(chosen) && (chosen != null || current == null))
		{
			chosen = names.isEmpty() ? null : names.keySet().iterator().next();
		}
		filling = true;
		accounts.clear();
		box.removeAllItems();
		names.forEach((key, value) ->
		{
			accounts.add(key);
			box.addItem(value);
		});
		accounts.add(null);
		box.addItem("All characters");
		box.setSelectedIndex(accounts.indexOf(chosen));
		filling = false;
		setVisible(names.size() > 1);
	}

	@Override
	public Dimension getMaximumSize()
	{
		return new Dimension(Integer.MAX_VALUE, getPreferredSize().height);
	}
}
