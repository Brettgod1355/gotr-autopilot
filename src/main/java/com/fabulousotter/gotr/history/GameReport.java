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
package com.fabulousotter.gotr.history;

import com.fabulousotter.gotr.plan.Instruction;
import com.fabulousotter.gotr.state.BarrierState;
import com.fabulousotter.gotr.state.GuardianState;
import com.fabulousotter.gotr.state.Snapshot;
import java.util.Locale;
import javax.annotation.Nullable;
import net.runelite.api.coords.WorldPoint;

/**
 * A game line by line, for whoever is to find out why the advice was what it was: each step shown with what the plugin
 * knew and expected at that moment, and what the player did. Without names or chat, as it is sent to others.
 */
class GameReport
{
	/** A GitHub issue takes 65,536 characters, and the top of the report and some words are to fit in as well. */
	static final int LIMIT = 58_000;

	private final StringBuilder text = new StringBuilder();
	private String lastStep = "";
	private String lastLine = "";
	private boolean full;

	/** Only when it is another step than before: figures in it change all the time. */
	void step(int seconds, Snapshot s, @Nullable BarrierState barrier, Instruction step, @Nullable Instruction next)
	{
		String kind = step.getHeadline().replaceAll("\\d+", "#") + step.getUrgency() + (next == null ? "" : next.getHeadline().replaceAll("\\d+", "#"));
		if (kind.equals(lastStep))
		{
			return;
		}
		lastStep = kind;
		line(seconds, "SAID " + step.getHeadline() + (step.getDetail().isEmpty() ? "" : " - " + step.getDetail()) + (next == null ? "" : " > " + next.getHeadline())
			+ " [" + step.getUrgency().name().toLowerCase(Locale.ROOT) + "]");
		add("      " + state(s, barrier));
	}

	void line(int seconds, String words)
	{
		if (!words.equals(lastLine))
		{
			lastLine = words;
			add(clock(seconds) + " " + words);
		}
	}

	private void add(String line)
	{
		if (text.length() + line.length() < LIMIT)
		{
			text.append(line).append('\n');
		}
		else if (!full)
		{
			full = true;
			text.append("... too long, the rest is left out\n");
		}
	}

	static String state(Snapshot s, @Nullable BarrierState barrier)
	{
		StringBuilder state = new StringBuilder();
		state.append(s.getMaxPower() > 0 ? 100 * s.getPower() / s.getMaxPower() : 0).append("% E").append(s.getElementalEnergy()).append(" C").append(s.getCatalyticEnergy())
			.append(", essence ").append(s.getEssence()).append('+').append(s.pouchStored()).append(", fragments ").append(s.getFragments())
			.append(", stones ").append(s.getElementalStones() + s.getPolyElementalStones()).append('/').append(s.getCatalyticStones() + s.getPolyCatalyticStones());
		if (s.getActiveElemental() != null || s.getActiveCatalytic() != null)
		{
			state.append(", altars ").append(s.getActiveElemental()).append('/').append(s.getActiveCatalytic()).append(' ').append(s.getAltarSecondsRemaining()).append('s');
		}
		state.append(s.isPortalOpen() ? ", portal open " + s.getPortalSecondsRemaining() : ", portal in " + s.getSecondsToNextPortal()).append('s')
			.append(", full in ").append(s.getSecondsToClose()).append('s').append(", guardians ").append(s.getGuardiansActive());
		for (GuardianState guardian : s.getGuardians())
		{
			state.append(' ').append(guardian.getTier()).append(guardian.getHealthPercent());
		}
		if (barrier != null)
		{
			state.append(", barrier ").append(barrier.getEstimatedPercent());
		}
		if (s.getChargedCell() != null)
		{
			state.append(", cell ").append(s.getChargedCell());
		}
		WorldPoint at = s.getPlayerLocation();
		return state.append(at == null ? "" : ", at " + at.getX() + " " + at.getY()).toString();
	}

	static String clock(int seconds)
	{
		return String.format("%d:%02d", seconds / 60, seconds % 60);
	}

	@Override
	public String toString()
	{
		return text.toString();
	}
}
