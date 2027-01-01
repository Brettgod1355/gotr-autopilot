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

import com.fabulousotter.gotr.overlay.Figures;
import com.fabulousotter.gotr.overlay.InstructionOverlay;
import java.awt.BorderLayout;
import java.awt.Color;
import java.util.List;
import javax.swing.JLabel;
import javax.swing.JPanel;
import net.runelite.client.ui.ColorScheme;

/** A name and a value on each line. Without lines it is not there. */
class FigureCard extends Card
{
	void show(List<Figures.Line> lines)
	{
		while (getComponentCount() > lines.size())
		{
			remove(getComponentCount() - 1);
		}
		while (getComponentCount() < lines.size())
		{
			JPanel row = new JPanel(new BorderLayout(GAP, 0));
			row.setOpaque(false);
			row.setAlignmentX(LEFT_ALIGNMENT);
			JLabel name = new JLabel();
			name.setForeground(ColorScheme.TEXT_COLOR);
			row.add(name, BorderLayout.WEST);
			row.add(new JLabel(), BorderLayout.EAST);
			add(row);
		}
		for (int i = 0; i < lines.size(); i++)
		{
			Figures.Line line = lines.get(i);
			JPanel row = (JPanel) getComponent(i);
			((JLabel) row.getComponent(0)).setText(line.getName());
			JLabel value = (JLabel) row.getComponent(1);
			value.setText(line.getValue());
			value.setForeground(line.isUrgent() ? InstructionOverlay.HIGH : Color.WHITE);
		}
		setVisible(!lines.isEmpty());
	}
}
