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

import com.fabulousotter.gotr.overlay.InstructionOverlay;
import com.fabulousotter.gotr.plan.Strategy;
import java.awt.Color;
import java.awt.Dimension;
import java.util.function.Consumer;
import javax.annotation.Nullable;
import javax.swing.JButton;
import javax.swing.JTextArea;
import net.runelite.client.ui.ColorScheme;
import net.runelite.client.ui.FontManager;

/** That something is amiss, mostly that the strategy does not fit who else is there, with a button to switch to the one that does. */
class WarningCard extends Card
{
	final JTextArea warning = addText(FontManager.getRunescapeFont(), InstructionOverlay.HIGH);
	final JButton button = new JButton();
	private Strategy fit;

	WarningCard(Consumer<Strategy> choose)
	{
		paint(StepCard.URGENT);
		button.setAlignmentX(LEFT_ALIGNMENT);
		button.setMaximumSize(new Dimension(Integer.MAX_VALUE, button.getFontMetrics(FontManager.getRunescapeFont()).getHeight() + GAP));
		button.setFocusable(false);
		button.setBackground(ColorScheme.BRAND_ORANGE);
		button.setForeground(Color.BLACK);
		button.addActionListener(e -> choose.accept(fit));
		add(button);
	}

	void show(@Nullable String text, @Nullable Strategy fit)
	{
		this.fit = fit;
		setVisible(text != null);
		say(warning, text == null ? "" : text);
		button.setVisible(fit != null);
		button.setText("Switch to " + fit);
	}
}
