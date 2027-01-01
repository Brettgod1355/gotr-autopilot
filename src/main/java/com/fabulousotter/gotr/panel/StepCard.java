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
import com.fabulousotter.gotr.plan.Instruction;
import com.fabulousotter.gotr.plan.Step;
import com.fabulousotter.gotr.plan.Urgency;
import java.awt.Color;
import javax.annotation.Nullable;
import javax.swing.JTextArea;
import net.runelite.client.ui.ColorScheme;
import net.runelite.client.ui.FontManager;

/** The step to take and the one after it. All of it turns red for a step that cannot wait. */
class StepCard extends Card
{
	static final Color URGENT = new Color(74, 26, 26);

	final JTextArea headline = addText(FontManager.getRunescapeBoldFont(), Color.WHITE);
	final JTextArea detail = addText(FontManager.getRunescapeFont(), Color.WHITE);
	final JTextArea next = addText(FontManager.getRunescapeFont(), InstructionOverlay.NEXT);

	void show(Instruction step, @Nullable Instruction then)
	{
		boolean away = step.getStep() == Step.NOT_IN_GAME;
		say(headline, away ? "Your steps show here at the Guardians of the Rift" : step.getHeadline());
		headline.setForeground(away ? InstructionOverlay.INFO : InstructionOverlay.colour(step));
		say(detail, away ? "" : step.getDetail().replace(" - ", "\n"));
		say(next, away || then == null ? "" : InstructionOverlay.next(then));
		Color background = step.getUrgency() == Urgency.HIGH ? URGENT : ColorScheme.DARKER_GRAY_COLOR;
		if (!background.equals(getBackground()))
		{
			paint(background);
		}
	}
}
