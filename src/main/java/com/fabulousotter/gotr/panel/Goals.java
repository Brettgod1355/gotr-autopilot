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

import com.fabulousotter.gotr.history.Game;
import com.fabulousotter.gotr.overlay.Figures;
import com.fabulousotter.gotr.state.Snapshot;
import java.util.ArrayList;
import java.util.List;
import net.runelite.api.Experience;

/** Between games: what the games are for. */
final class Goals
{
	/** The latest games tell how much one brings. */
	private static final int LATEST = 10;

	private Goals()
	{
	}

	static List<Figures.Line> lines(Snapshot s, int runecraftXp, List<Game> games)
	{
		List<Figures.Line> lines = new ArrayList<>();
		int level = Experience.getLevelForXp(runecraftXp);
		if (level < Experience.MAX_REAL_LEVEL)
		{
			int left = Experience.getXpForLevel(level + 1) - runecraftXp;
			double each = games.stream().limit(LATEST).mapToInt(Game::getXp).average().orElse(0);
			int more = each > 0 ? (int) Math.ceil(left / each) : 0;
			lines.add(new Figures.Line("Runecraft " + (level + 1), more == 0 ? String.format("%,d XP left", left) : "about " + more + (more == 1 ? " game" : " games"), false));
		}
		int searches = Math.min(s.getSavedElementalPoints(), s.getSavedCatalyticPoints());
		if (searches >= 0)
		{
			lines.add(new Figures.Line("Reward searches", searches + " saved up", false));
		}
		return lines;
	}
}
