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

import java.awt.Color;
import java.awt.Component;
import java.awt.Dimension;
import java.awt.GridLayout;
import java.util.function.IntConsumer;
import javax.swing.BorderFactory;
import javax.swing.JButton;
import javax.swing.JPanel;
import net.runelite.client.ui.ColorScheme;
import net.runelite.client.ui.FontManager;

/** The panel's buttons: single ones, and rows of which one is chosen. */
final class Buttons
{
	private static final int BUTTON_HEIGHT = 26;
	static final Color WARNING = new Color(163, 45, 45);

	private Buttons()
	{
	}

	static JButton button(String text, Color background, Runnable clicked)
	{
		JButton button = new JButton(text);
		button.setFont(FontManager.getRunescapeFont());
		button.setBorder(BorderFactory.createEmptyBorder());
		button.setFocusable(false);
		button.setAlignmentX(Component.LEFT_ALIGNMENT);
		button.setPreferredSize(new Dimension(0, BUTTON_HEIGHT));
		button.setMaximumSize(new Dimension(Integer.MAX_VALUE, BUTTON_HEIGHT));
		button.addActionListener(e -> clicked.run());
		paint(button, background);
		return button;
	}

	static void paint(JButton button, Color background)
	{
		button.setBackground(background);
		button.setForeground(background == ColorScheme.BRAND_ORANGE ? Color.BLACK : Color.WHITE);
	}

	static class Row extends JPanel
	{
		int chosen;
		private int alert = -1;

		Row(IntConsumer picked, String... names)
		{
			super(new GridLayout(1, 0, 2, 0));
			setOpaque(false);
			setAlignmentX(LEFT_ALIGNMENT);
			for (int i = 0; i < names.length; i++)
			{
				int index = i;
				add(button(names[i], ColorScheme.DARKER_GRAY_COLOR, () ->
				{
					choose(index);
					picked.accept(index);
				}));
			}
			choose(0);
		}

		void choose(int index)
		{
			chosen = index;
			colour();
		}

		/** Has a button call for a look while another one is chosen; -1 for none. */
		void alert(int index)
		{
			if (alert != index)
			{
				alert = index;
				colour();
			}
		}

		private void colour()
		{
			for (int i = 0; i < getComponentCount(); i++)
			{
				Buttons.paint((JButton) getComponent(i), i == chosen ? ColorScheme.BRAND_ORANGE : i == alert ? WARNING : ColorScheme.DARKER_GRAY_COLOR);
			}
		}

		@Override
		public Dimension getMaximumSize()
		{
			return new Dimension(Integer.MAX_VALUE, BUTTON_HEIGHT);
		}
	}
}
