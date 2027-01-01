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

import com.fabulousotter.gotr.model.CellTier;
import com.google.common.collect.ImmutableList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;

/**
 * The rift guardians seen this game, by NPC index. They leave view whenever the player does, so
 * they are remembered until the game's own count says that one has fallen.
 */
class GuardianRoster
{
	// About what a guardian of each tier stands, by the hits in recorded games.
	private static final int[] HEALTH = {10, 20, 30, 45};
	private final Map<Integer, CellTier> guardians = new HashMap<>();
	private final Set<Integer> visible = new HashSet<>();
	private final Map<Integer, Integer> health = new HashMap<>();

	void seen(int index, CellTier tier)
	{
		if (guardians.put(index, tier) != tier)
		{
			health.remove(index);
		}
		visible.add(index);
	}

	// The game sends a guardian's health only while its bar shows, so the last one seen is kept.
	void health(int index, int percent)
	{
		if (guardians.containsKey(index))
		{
			health.put(index, percent);
		}
	}

	// The lowest health last seen among the guardians that stand, or -1 with none seen.
	int lowestHealth()
	{
		int lowest = -1;
		for (Map.Entry<Integer, Integer> entry : health.entrySet())
		{
			if (guardians.containsKey(entry.getKey()) && (lowest < 0 || entry.getValue() < lowest))
			{
				lowest = entry.getValue();
			}
		}
		return lowest;
	}

	// Those that stand, the weakest first and one whose health is not known last.
	List<GuardianState> guardians(int count)
	{
		standing(count);
		return guardians.entrySet().stream()
			.map(entry -> new GuardianState(entry.getValue(), health.getOrDefault(entry.getKey(), -1)))
			.sorted(Comparator.comparingInt(guardian -> guardian.getHealthPercent() < 0 ? Integer.MAX_VALUE : guardian.getHealthPercent()))
			.collect(Collectors.toList());
	}

	void outOfView(int index, boolean dead)
	{
		visible.remove(index);
		if (dead)
		{
			guardians.remove(index);
			health.remove(index);
		}
	}

	void outOfView()
	{
		visible.clear();
	}

	void clear()
	{
		guardians.clear();
		visible.clear();
		health.clear();
	}

	// What is left of it as last seen, and all of it with no health bar seen yet.
	private int pointsLeft(int index)
	{
		return HEALTH[guardians.get(index).ordinal()] * health.getOrDefault(index, 100) / 100;
	}

	// With more remembered than stand, the ones out of view are dropped, the one with the least health left first: that
	// was the one that had fallen in five of six recorded cases, and the strongest in one of three. One in view stands,
	// even while the count has yet to include it.
	List<CellTier> standing(int count)
	{
		while (guardians.size() > count && guardians.size() > visible.size())
		{
			Integer gone = null;
			for (Map.Entry<Integer, CellTier> entry : guardians.entrySet())
			{
				if (!visible.contains(entry.getKey()) && (gone == null || pointsLeft(entry.getKey()) < pointsLeft(gone)))
				{
					gone = entry.getKey();
				}
			}
			guardians.remove(gone);
			health.remove(gone);
		}
		return ImmutableList.copyOf(guardians.values());
	}
}
