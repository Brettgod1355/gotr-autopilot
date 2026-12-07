/*
 * Copyright (c) 2026, FabulousOtter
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
package com.fabulousotter.gotr.state;

import java.util.HashMap;
import java.util.Map;
import net.runelite.api.coords.WorldPoint;

/**
 * Barrier health by cell tile. The barriers themselves are only in view from nearby, while their
 * tiles are always in the scene, so the last health seen is kept for a while after walking away.
 */
class BarrierMemory
{
	static final int KEEP_TICKS = 100;
	// A damaged barrier always shows its health bar: none this long after coming into view is full health.
	static final int SETTLE_TICKS = 3;

	private final Map<WorldPoint, Integer> tileIds = new HashMap<>();
	private final Map<WorldPoint, Integer> health = new HashMap<>();
	private final Map<WorldPoint, Integer> seenTick = new HashMap<>();
	private final Map<WorldPoint, Integer> appearedTick = new HashMap<>();

	// A tile that changes has had its barrier built, raised or broken.
	void tile(WorldPoint tile, int objectId)
	{
		Integer before = tileIds.put(tile, objectId);
		if (before != null && before != objectId)
		{
			health.remove(tile);
		}
	}

	void appeared(WorldPoint tile, int tick)
	{
		appearedTick.put(tile, tick);
	}

	// Once a tick for each barrier in view, with -1 while it shows no health bar.
	void inView(WorldPoint tile, int percent, int tick)
	{
		if (percent >= 0)
		{
			health.put(tile, percent);
			appearedTick.remove(tile);
		}
		else if (tick - appearedTick.getOrDefault(tile, tick) >= SETTLE_TICKS)
		{
			health.remove(tile);
			appearedTick.remove(tile);
		}
		seenTick.put(tile, tick);
	}

	// Percent, or -1 when not known. Alone, nobody else has healed the barrier since it was seen.
	int healthAt(WorldPoint tile, int tick, boolean alone)
	{
		Integer seen = seenTick.get(tile);
		return seen == null || (!alone && tick - seen > KEEP_TICKS) ? -1 : health.getOrDefault(tile, -1);
	}

	void forgetHealth()
	{
		health.clear();
		seenTick.clear();
		appearedTick.clear();
	}

	void clear()
	{
		forgetHealth();
		tileIds.clear();
	}
}
