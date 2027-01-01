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
package com.fabulousotter.gotr.overlay;

import com.fabulousotter.gotr.state.BarrierState;
import com.fabulousotter.gotr.state.GamePhase;
import com.fabulousotter.gotr.state.GuardianState;
import com.fabulousotter.gotr.state.Location;
import com.fabulousotter.gotr.state.Snapshot;
import java.util.ArrayList;
import java.util.List;
import javax.annotation.Nullable;
import lombok.Value;

/** The figures below the step, a name and a value each, for the overlay and the side panel alike. */
public final class Figures
{
	private static final int LOW_BARRIER_PERCENT = 35;
	private static final int LOW_GUARDIAN_PERCENT = 25;
	private static final int LOW_CHARGES = 2;

	@Value
	public static class Line
	{
		String name;
		String value;
		boolean urgent;
	}

	private Figures()
	{
	}

	public static List<Line> timers(Snapshot s)
	{
		List<Line> lines = new ArrayList<>();
		if (s.getPhase() == GamePhase.ACTIVE && s.getSecondsSinceStart() >= 0)
		{
			lines.add(new Line("Game", InstructionOverlay.clock(s.getSecondsSinceStart()), false));
		}
		// The last portal of a round can still be open as the round closes.
		if (s.isPortalOpen())
		{
			lines.add(new Line("Portal", s.getPortalSecondsRemaining() >= 0 ? "open - " + s.getPortalSecondsRemaining() + "s" : "open", true));
		}
		if (s.getPhase() == GamePhase.ACTIVE)
		{
			if (!s.isPortalOpen() && s.getSecondsToNextPortal() >= 0)
			{
				lines.add(new Line("Next portal", "~" + s.getSecondsToNextPortal() + "s", false));
			}
			int close = InstructionOverlay.secondsToClose(s);
			if (close >= 0)
			{
				lines.add(new Line("Rift closes", "~" + InstructionOverlay.clock(close), close < 60));
			}
		}
		else if (s.getPhase() == GamePhase.COUNTDOWN && s.getSecondsToStart() >= 0)
		{
			lines.add(new Line("Starts in", s.getSecondsToStart() + "s", false));
		}
		if (s.getLocation() == Location.LOBBY && s.getPhase() != GamePhase.COUNTDOWN && s.getSecondsToNextGame() >= 0)
		{
			lines.add(new Line("Next game", "~" + InstructionOverlay.clock(s.getSecondsToNextGame()), false));
		}
		return lines;
	}

	/**
	 * Solo: the health of the barrier and of each guardian, always in sight. With ~ the barrier
	 * is out of view, and this is what may be left of it.
	 */
	public static List<Line> defence(Snapshot s, @Nullable BarrierState barrier)
	{
		List<Line> lines = new ArrayList<>();
		if (s.getPhase() != GamePhase.ACTIVE)
		{
			return lines;
		}
		int left = barrier == null ? -1 : barrier.getEstimatedPercent();
		if (left >= 0)
		{
			lines.add(new Line("Barrier", (left < barrier.getHealthPercent() ? "~" : "") + left + "%", left < LOW_BARRIER_PERCENT));
		}
		for (GuardianState guardian : s.getGuardians())
		{
			int health = guardian.getHealthPercent();
			lines.add(new Line(guardian.getTier().getLabel() + " guardian", InstructionOverlay.guardianHealth(guardian), health >= 0 && health <= LOW_GUARDIAN_PERCENT));
		}
		return lines;
	}

	public static List<Line> points(Snapshot s, boolean saved, boolean game, boolean cell, boolean necklace)
	{
		List<Line> lines = new ArrayList<>();
		if (saved && (s.getSavedElementalPoints() >= 0 || s.getSavedCatalyticPoints() >= 0))
		{
			lines.add(new Line("Reward points", InstructionOverlay.rewardPoints(s), false));
		}
		if (game && (s.getPhase() == GamePhase.ACTIVE || (s.getPhase() == GamePhase.CLOSING && !s.isGameLost())))
		{
			lines.add(new Line("This game", InstructionOverlay.gamePoints(s), false));
		}
		if (cell && s.getChargedCell() != null)
		{
			lines.add(new Line("Cell", s.getChargedCell().getLabel(), false));
		}
		if (necklace && s.isBindingNecklaceWorn())
		{
			lines.add(new Line("Necklace", s.getNecklaceCharges() + " charges", s.getNecklaceCharges() <= LOW_CHARGES));
		}
		return lines;
	}
}
