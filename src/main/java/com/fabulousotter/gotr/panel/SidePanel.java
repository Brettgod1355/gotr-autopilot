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
import java.awt.BorderLayout;
import java.util.function.Consumer;
import java.util.function.Supplier;
import javax.swing.BorderFactory;
import javax.swing.JPanel;
import lombok.Getter;
import net.runelite.client.ui.DynamicGridLayout;
import net.runelite.client.ui.PluginPanel;

/** Puts the features of the side panel below each other. What each of them does is in its own class. */
class SidePanel extends PluginPanel
{
	private static final int EDGE = 10;

	final StrategyPicker strategyPicker;
	final Buttons.Row tabs = new Buttons.Row(this::open, "Now", "History");
	final NowTab now;
	final HistoryTab history;
	private final JPanel tab = new JPanel(new BorderLayout());
	/** Whether it can be seen, for the game's thread to ask. */
	@Getter
	private volatile boolean open;
	/** The same of the step to take. */
	@Getter
	private volatile boolean advising;

	SidePanel(Supplier<Strategy> strategy, Consumer<Strategy> choose, Runnable mark, GameCard.Copier copier, Consumer<String> forget)
	{
		setBorder(BorderFactory.createEmptyBorder(EDGE, EDGE, EDGE, EDGE));
		setLayout(new DynamicGridLayout(0, 1, 0, Card.GAP));
		strategyPicker = new StrategyPicker(strategy, choose);
		now = new NowTab(choose, mark);
		history = new HistoryTab(copier, forget);
		tab.setOpaque(false);
		add(new PanelHeader());
		add(strategyPicker);
		add(tabs);
		add(tab);
		addHierarchyListener(e -> open = isShowing());
		now.addHierarchyListener(e -> advising = now.isShowing());
		open(0);
	}

	private void open(int index)
	{
		tab.removeAll();
		tab.add(index == 0 ? now : history);
		revalidate();
		repaint();
	}

	void show(NowTab.Content content)
	{
		now.show(content);
		tabs.alert(content.getFit() == null ? -1 : 0);
	}

	/** After a setting was changed elsewhere. */
	void refresh()
	{
		strategyPicker.refresh();
	}
}
