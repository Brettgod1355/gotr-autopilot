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

import com.fabulousotter.gotr.model.CellTier;
import com.google.common.collect.ImmutableList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * The rift guardians seen this game, by NPC index. They leave view whenever the player does, so
 * they are remembered until the game's own count says that one has fallen.
 */
class GuardianRoster
{
	private final Map<Integer, CellTier> guardians = new HashMap<>();
	private final Set<Integer> visible = new HashSet<>();

	void seen(int index, CellTier tier)
	{
		guardians.put(index, tier);
		visible.add(index);
	}

	void outOfView(int index, boolean dead)
	{
		visible.remove(index);
		if (dead)
		{
			guardians.remove(index);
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
	}

	// With more remembered than stand, the ones out of view are dropped, the strongest first: a
	// defence thought too weak is safer than one thought too strong. One in view stands, even
	// while the count has yet to include it.
	List<CellTier> standing(int count)
	{
		while (guardians.size() > count && guardians.size() > visible.size())
		{
			Integer gone = null;
			for (Map.Entry<Integer, CellTier> entry : guardians.entrySet())
			{
				if (!visible.contains(entry.getKey())
					&& (gone == null || entry.getValue().getRank() > guardians.get(gone).getRank()))
				{
					gone = entry.getKey();
				}
			}
			guardians.remove(gone);
		}
		return ImmutableList.copyOf(guardians.values());
	}
}
