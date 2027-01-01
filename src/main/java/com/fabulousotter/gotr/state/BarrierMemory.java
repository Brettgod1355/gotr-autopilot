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
	// A damaged barrier always shows its health bar, up to four ticks after coming into view: none by then is full health.
	static final int SETTLE_TICKS = 5;

	private final Map<WorldPoint, Integer> tileIds = new HashMap<>();
	private final Map<WorldPoint, Integer> health = new HashMap<>();
	private final Map<WorldPoint, Integer> seenTick = new HashMap<>();
	private final Map<WorldPoint, Integer> appearedTick = new HashMap<>();
	// The tile's object as its health was last seen.
	private final Map<WorldPoint, Integer> healthIds = new HashMap<>();
	// Percent lost a tick, over the last minute or so in view.
	private final Map<WorldPoint, Double> rates = new HashMap<>();

	/**
	 * A tile that changes has had its barrier built, raised or broken. Alone the health is kept all
	 * the same, for when it changes back: back from an altar the scene loads with the tiles empty,
	 * and the barriers follow.
	 */
	void tile(WorldPoint tile, int objectId, boolean alone)
	{
		Integer before = tileIds.put(tile, objectId);
		if (before != null && before != objectId && !alone)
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
			observeRate(tile, percent, tick);
			healthIds.put(tile, tileIds.getOrDefault(tile, -1));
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
		if (seen == null || (alone ? !sameBarrier(tile) : tick - seen > KEEP_TICKS))
		{
			return -1;
		}
		return health.getOrDefault(tile, -1);
	}

	// What is left by now if it goes on as it did, or -1 when not known. One still standing has something left.
	int estimateAt(WorldPoint tile, int tick, boolean alone)
	{
		int last = healthAt(tile, tick, alone);
		return last < 0 ? -1 : (int) Math.max(1, Math.round(last - rates.getOrDefault(tile, 0.0) * (tick - seenTick.get(tile))));
	}

	private boolean sameBarrier(WorldPoint tile)
	{
		return healthIds.getOrDefault(tile, -1).equals(tileIds.getOrDefault(tile, -1));
	}

	private void observeRate(WorldPoint tile, int percent, int tick)
	{
		Integer before = health.get(tile);
		int ticks = tick - seenTick.getOrDefault(tile, tick);
		if (before == null || !sameBarrier(tile))
		{
			rates.remove(tile);
		}
		else if (ticks > 0 && percent <= before)
		{
			double keep = Math.exp(-ticks / (double) KEEP_TICKS);
			rates.put(tile, rates.getOrDefault(tile, 0.0) * keep + (1 - keep) * (before - percent) / ticks);
		}
	}

	void forgetHealth()
	{
		health.clear();
		healthIds.clear();
		rates.clear();
		seenTick.clear();
		appearedTick.clear();
	}

	void clear()
	{
		forgetHealth();
		tileIds.clear();
	}
}
