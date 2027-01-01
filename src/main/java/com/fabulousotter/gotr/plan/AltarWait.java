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
package com.fabulousotter.gotr.plan;

import com.fabulousotter.gotr.state.Snapshot;
import com.google.common.collect.ImmutableSet;
import com.google.common.collect.Sets;
import java.util.Set;

/**
 * Solo: how long the player has been told to wait for a better altar with a load in hand. After a
 * while the wait is over, and for some time a little more power and a lesser altar will do.
 */
public final class AltarWait
{
	private static final int LIMIT_SECONDS = 30;
	// Other advice for a moment does not start the wait anew.
	private static final int GAP_SECONDS = 20;
	// Long enough for the next altar, its trip and the stones.
	private static final int OVER_SECONDS = 90;
	// The way to the altar: nobody is turned round on it.
	private static final Set<Step> TRIP = Sets.immutableEnumSet(ImmutableSet.of(Step.CELL_BARRIER_UPGRADE, Step.CELL_BARRIER_RECHARGE,
		Step.POWER_UP, Step.GO_TO_ALTAR));

	private int from = -1;
	private int last = -1;
	private int overUntil = -1;

	public void told(Snapshot s, Instruction instruction)
	{
		int now = now(s);
		if (now >= 0 && now <= overUntil && TRIP.contains(instruction.getStep()))
		{
			overUntil = Math.max(overUntil, now + GAP_SECONDS);
		}
		if (now < 0 || !instruction.isWaitWithLoad())
		{
			return;
		}
		if (from < 0 || now - last > GAP_SECONDS)
		{
			from = now;
		}
		last = now;
		if (now - from >= LIMIT_SECONDS && now > overUntil)
		{
			overUntil = now + OVER_SECONDS;
		}
	}

	public boolean isOver(Snapshot s)
	{
		int now = now(s);
		return now >= 0 && now <= overUntil;
	}

	public void reset()
	{
		from = -1;
		last = -1;
		overUntil = -1;
	}

	// Outside a game, or in a new one, nothing of the wait before counts.
	private int now(Snapshot s)
	{
		int now = s.getSecondsSinceStart();
		if (now < 0 || now < last)
		{
			reset();
		}
		return now;
	}
}
