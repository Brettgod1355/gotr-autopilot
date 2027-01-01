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
package com.fabulousotter.gotr;

import com.fabulousotter.gotr.state.GamePhase;
import com.fabulousotter.gotr.state.Location;
import com.fabulousotter.gotr.state.Snapshot;

/** Says once per game that it is about to start. */
class StartAlert
{
	/** The estimate and the countdown the game announces may be this far apart. */
	private static final int SLACK_SECONDS = 5;

	/** From here on the game counts down itself. */
	private static final int ANNOUNCED_SECONDS = 30;

	private boolean said;

	void reset()
	{
		said = false;
	}

	/** Once a tick: the seconds left, if this is the moment to say so, else -1. */
	int due(Snapshot s, int before, boolean alone)
	{
		if (s.getPhase() == GamePhase.ACTIVE || s.getPhase() == GamePhase.CLOSING)
		{
			said = false;
			return -1;
		}
		if (s.getLocation() == Location.LOBBY && alone)
		{
			// With nobody left inside the countdown has stopped.
			return -1;
		}
		int left = s.getSecondsToStart();
		if (left < 0 && s.getSecondsToNextGame() > ANNOUNCED_SECONDS)
		{
			// An estimate. By the last 30 seconds the game has announced them, or there is no game: with nobody inside none starts.
			left = s.getSecondsToNextGame();
		}
		if (left > before + SLACK_SECONDS)
		{
			// Also a countdown that has started over, as when a solo player goes out and in again.
			said = false;
		}
		if (left <= 0 || left > before || said)
		{
			return -1;
		}
		said = true;
		return left;
	}
}
