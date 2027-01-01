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

import com.fabulousotter.gotr.model.Altar;
import com.fabulousotter.gotr.state.GamePhase;
import com.fabulousotter.gotr.state.Location;
import com.fabulousotter.gotr.state.Snapshot;
import com.google.common.collect.Sets;
import java.util.Collections;
import java.util.EnumSet;
import java.util.Set;
import javax.inject.Inject;
import javax.inject.Singleton;
import net.runelite.api.DynamicObject;
import net.runelite.api.GameObject;
import net.runelite.api.TileObject;

/** Which portal guardians are closed, and so neither drawn nor entered. */
@Singleton
class AltarHider
{
	private final GotrAutopilotConfig config;
	// Replaced as a whole, as the renderer reads it from threads of its own.
	private volatile Set<Altar> closed = Collections.emptySet();

	@Inject
	AltarHider(GotrAutopilotConfig config)
	{
		this.config = config;
	}

	void reset()
	{
		closed = Collections.emptySet();
	}

	void tick(Snapshot s)
	{
		// Once the game is over they all stay open a little longer. Inside an altar or the huge remains it is kept up to
		// date, for the first moment back.
		if (!config.hideClosedAltars() || s.getLocation() == Location.OUTSIDE || s.getPhase() != GamePhase.ACTIVE)
		{
			reset();
			return;
		}
		Set<Altar> shut = EnumSet.allOf(Altar.class);
		shut.remove(s.getActiveElemental());
		shut.remove(s.getActiveCatalytic());
		shut.removeAll(s.getTalismans());
		closed = Sets.immutableEnumSet(shut);
	}

	boolean hides(int objectId)
	{
		Set<Altar> shut = closed;
		return !shut.isEmpty() && shut.contains(Altar.fromPortalGuardian(objectId));
	}

	// Only what is drawn anew every frame: anything left out as the scene is uploaded would be gone for good.
	boolean hides(TileObject object)
	{
		return !closed.isEmpty() && object instanceof GameObject && hides(object.getId())
			&& ((GameObject) object).getRenderable() instanceof DynamicObject;
	}
}
