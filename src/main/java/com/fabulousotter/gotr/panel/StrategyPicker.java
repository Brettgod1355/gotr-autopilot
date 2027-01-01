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

import com.fabulousotter.gotr.plan.Strategy;
import com.google.common.collect.ImmutableList;
import java.awt.BorderLayout;
import java.util.List;
import java.util.function.Consumer;
import java.util.function.Supplier;
import javax.swing.JComboBox;
import javax.swing.JLabel;
import javax.swing.JPanel;
import net.runelite.client.ui.ColorScheme;

/** The Strategy setting, as a dropdown at hand: a change in either one shows in the other. */
class StrategyPicker extends JPanel
{
	private static final List<Strategy> ORDER = ImmutableList.of(Strategy.MASS, Strategy.GENERAL, Strategy.SOLO);

	private final Supplier<Strategy> chosen;
	final JComboBox<String> box = new JComboBox<>(new String[]{"Mass", "Team", "Solo"});

	StrategyPicker(Supplier<Strategy> chosen, Consumer<Strategy> choose)
	{
		super(new BorderLayout(8, 0));
		this.chosen = chosen;
		setOpaque(false);
		JLabel label = new JLabel("Strategy");
		label.setForeground(ColorScheme.TEXT_COLOR);
		add(label, BorderLayout.WEST);
		add(box, BorderLayout.CENTER);
		box.setToolTipText("Mass for busy worlds, Team for a smaller group, Solo when you play alone");
		// Else the game gets no more keys once it was used.
		box.setFocusable(false);
		refresh();
		box.addActionListener(e ->
		{
			Strategy picked = ORDER.get(box.getSelectedIndex());
			// Also called when refresh() selects what is set already.
			if (picked != chosen.get())
			{
				choose.accept(picked);
			}
		});
	}

	void refresh()
	{
		box.setSelectedIndex(ORDER.indexOf(chosen.get()));
	}
}
