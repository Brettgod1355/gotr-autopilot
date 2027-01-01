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
import java.util.function.Consumer;
import java.util.function.Supplier;
import javax.swing.BorderFactory;
import lombok.Getter;
import net.runelite.client.ui.DynamicGridLayout;
import net.runelite.client.ui.PluginPanel;

/** Puts the features of the side panel below each other. What each of them does is in its own class. */
class SidePanel extends PluginPanel
{
	private static final int EDGE = 10;
	private static final int GAP = 8;

	private final StrategyPicker strategyPicker;
	final NowTab now;
	/** Whether it can be seen, for the game's thread to ask. */
	@Getter
	private volatile boolean open;

	SidePanel(Supplier<Strategy> strategy, Consumer<Strategy> choose)
	{
		setBorder(BorderFactory.createEmptyBorder(EDGE, EDGE, EDGE, EDGE));
		setLayout(new DynamicGridLayout(0, 1, 0, GAP));
		strategyPicker = new StrategyPicker(strategy, choose);
		add(new PanelHeader());
		add(strategyPicker);
		now = new NowTab(choose);
		add(now);
		addHierarchyListener(e -> open = isShowing());
	}

	/** After a setting was changed elsewhere. */
	void refresh()
	{
		strategyPicker.refresh();
	}
}
