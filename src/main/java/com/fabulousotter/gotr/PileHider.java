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

import com.fabulousotter.gotr.state.Location;
import com.fabulousotter.gotr.state.Snapshot;
import com.google.common.collect.ImmutableSet;
import java.util.Set;
import javax.inject.Inject;
import javax.inject.Singleton;
import net.runelite.api.DynamicObject;
import net.runelite.api.GameObject;
import net.runelite.api.TileObject;
import net.runelite.api.gameval.ObjectID;

/** The essence piles are not drawn while no charged cell is carried: they do nothing then, and one stands before the workbench. */
@Singleton
class PileHider
{
	static final Set<Integer> PILES = ImmutableSet.of(ObjectID.GOTR_GUARDIAN_SPAWN_EAST, ObjectID.GOTR_GUARDIAN_SPAWN_WEST);

	private final GotrAutopilotConfig config;
	// Read by the renderer from threads of its own.
	private volatile boolean hidden;

	@Inject
	PileHider(GotrAutopilotConfig config)
	{
		this.config = config;
	}

	void reset()
	{
		hidden = false;
	}

	void tick(Snapshot s)
	{
		hidden = config.ignoreEssencePile() && s.getLocation() == Location.TEMPLE && s.getChargedCell() == null;
	}

	// Only what is drawn anew every frame: anything left out as the scene is uploaded would be gone for good.
	boolean hides(TileObject object)
	{
		return hidden && object instanceof GameObject && PILES.contains(object.getId())
			&& ((GameObject) object).getRenderable() instanceof DynamicObject;
	}
}
