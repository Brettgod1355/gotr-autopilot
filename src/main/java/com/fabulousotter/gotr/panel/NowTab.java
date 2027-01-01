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
import com.fabulousotter.gotr.plan.Instruction;
import com.fabulousotter.gotr.plan.Strategy;
import java.util.List;
import java.util.function.Consumer;
import javax.annotation.Nullable;
import javax.swing.BoxLayout;
import javax.swing.JPanel;
import lombok.Builder;
import lombok.Value;

/** What to do now, with all that the overlay shows. */
class NowTab extends JPanel
{
	/** What there is to show, put together in the game's thread. */
	@Value
	@Builder
	static class Content
	{
		Instruction step;
		@Nullable
		Instruction next;
		@Nullable
		String warning;
		@Nullable
		Strategy fit;
		List<Figures.Line> timers;
		List<Figures.Line> defence;
		List<Figures.Line> points;
		List<Figures.Line> ready;
		List<Figures.Line> goals;
		List<Figures.Line> lastGame;
		boolean recording;
	}

	final WarningCard warning;
	final StepCard step = new StepCard();
	final FigureCard timers = new FigureCard();
	final FigureCard defence = new FigureCard();
	final FigureCard points = new FigureCard();
	final FigureCard ready = new FigureCard();
	final FigureCard goals = new FigureCard();
	final FigureCard lastGame = new FigureCard();
	final MarkCard mark;

	NowTab(Consumer<Strategy> choose, Runnable marked)
	{
		mark = new MarkCard(marked);
		warning = new WarningCard(choose);
		setLayout(new BoxLayout(this, BoxLayout.Y_AXIS));
		setOpaque(false);
		add(warning);
		add(step);
		add(mark);
		add(timers);
		add(ready);
		add(goals);
		add(defence);
		add(points);
		add(lastGame);
	}

	void show(Content content)
	{
		warning.show(content.getWarning(), content.getFit());
		step.show(content.getStep(), content.getNext());
		timers.show(content.getTimers());
		defence.show(content.getDefence());
		points.show(content.getPoints());
		ready.show(content.getReady());
		goals.show(content.getGoals());
		lastGame.show(content.getLastGame());
		mark.update(content.isRecording());
		revalidate();
		repaint();
	}
}
