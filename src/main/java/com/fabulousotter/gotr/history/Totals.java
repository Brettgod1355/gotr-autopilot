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

import java.util.List;
import lombok.Value;

/** What a number of games come to, and the best of them. */
@Value
public class Totals
{
	int games;
	int won;
	int points;
	int xp;
	/** In seconds; 0 without a win seen from the start. */
	int fastest;
	int mostPoints;
	int streak;
	int xpPerHour;

	/** Of games in order, the latest first. */
	public static Totals of(List<Game> games)
	{
		int won = 0, points = 0, xp = 0, seconds = 0, fastest = 0, most = 0, streak = 0, run = 0;
		for (Game game : games)
		{
			boolean win = game.getResult() == Game.Result.WON;
			won += win ? 1 : 0;
			run = win ? run + 1 : 0;
			streak = Math.max(streak, run);
			points += game.points();
			most = Math.max(most, game.points());
			xp += game.getXp();
			seconds += game.getSeconds();
			if (win && !game.isLate() && (fastest == 0 || game.getSeconds() < fastest))
			{
				fastest = game.getSeconds();
			}
		}
		return new Totals(games.size(), won, points, xp, fastest, most, streak, seconds == 0 ? 0 : (int) (xp * 3600L / seconds));
	}
}
