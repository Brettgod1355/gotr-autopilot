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
import java.awt.Dimension;
import java.awt.Font;
import javax.swing.BorderFactory;
import javax.swing.BoxLayout;
import javax.swing.JPanel;
import javax.swing.JTextArea;
import javax.swing.SwingUtilities;
import net.runelite.client.ui.ColorScheme;

/** One block of the panel, with a gap above it. Hidden, it takes no room. */
class Card extends JPanel
{
	static final int GAP = 8;
	private static final int TEXT_WIDTH = 189;

	Card()
	{
		setLayout(new BoxLayout(this, BoxLayout.Y_AXIS));
		setAlignmentX(LEFT_ALIGNMENT);
		paint(ColorScheme.DARKER_GRAY_COLOR);
	}

	final void paint(Color background)
	{
		setBackground(background);
		setBorder(BorderFactory.createCompoundBorder(BorderFactory.createMatteBorder(GAP, 0, 0, 0, ColorScheme.DARK_GRAY_COLOR),
			BorderFactory.createEmptyBorder(6, GAP, 6, GAP)));
	}

	@Override
	public Dimension getMaximumSize()
	{
		return new Dimension(Integer.MAX_VALUE, getPreferredSize().height);
	}

	// Words take fewer lines or more in another width, and that shows only once they have been laid out in it.
	@Override
	public void setBounds(int x, int y, int width, int height)
	{
		boolean other = width != getWidth();
		super.setBounds(x, y, width, height);
		if (other)
		{
			SwingUtilities.invokeLater(this::revalidate);
		}
	}

	/** Words that go on to the next line where the panel ends. */
	final JTextArea addText(Font font, Color color)
	{
		JTextArea text = new JTextArea();
		text.setLineWrap(true);
		text.setWrapStyleWord(true);
		text.setEditable(false);
		text.setFocusable(false);
		text.setOpaque(false);
		text.setBorder(BorderFactory.createEmptyBorder(2, 0, 2, 0));
		text.setFont(font);
		text.setForeground(color);
		text.setAlignmentX(LEFT_ALIGNMENT);
		add(text);
		return text;
	}

	final void say(JTextArea area, String text)
	{
		if (!text.equals(area.getText()) || area.getWidth() == 0)
		{
			area.setText(text);
			// How high it gets can only be told from how wide it is, and there is more room without a scroll bar.
			area.setSize(getWidth() > 0 ? getWidth() - 2 * GAP : TEXT_WIDTH, Short.MAX_VALUE);
		}
		area.setVisible(!text.isEmpty());
		// The height is worked out again, as the words may have been given more or less room since.
		invalidate();
	}
}
