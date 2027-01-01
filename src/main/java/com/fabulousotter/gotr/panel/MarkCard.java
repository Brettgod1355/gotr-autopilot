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

import javax.swing.BorderFactory;
import javax.swing.JButton;
import net.runelite.client.ui.ColorScheme;

/** During a game: marks the moment in its report, for when the advice looks wrong. */
class MarkCard extends Card
{
	/** Updates, one each game tick, for which it says that it has. */
	private static final int THANKS = 5;

	final JButton button;
	private int thanks;

	MarkCard(Runnable marked)
	{
		setBorder(BorderFactory.createMatteBorder(GAP, 0, 0, 0, ColorScheme.DARK_GRAY_COLOR));
		button = Buttons.button("", ColorScheme.MEDIUM_GRAY_COLOR, () ->
		{
			marked.run();
			thanks = THANKS + 1;
			update(true);
		});
		button.setToolTipText("Marks this moment in the game report, which you can copy in the History tab");
		add(button);
	}

	void update(boolean recording)
	{
		thanks = Math.max(0, thanks - 1);
		button.setText(thanks > 0 ? "Marked in the game report" : "Something looked wrong");
		setVisible(recording);
	}
}
