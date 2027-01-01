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

import com.fabulousotter.gotr.model.CellTier;
import com.fabulousotter.gotr.state.Location;
import com.fabulousotter.gotr.state.Snapshot;
import net.runelite.api.DynamicObject;
import net.runelite.api.GameObject;
import net.runelite.api.Model;
import net.runelite.api.Renderable;
import net.runelite.api.gameval.ObjectID;
import org.junit.Test;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

public class PileHiderTest
{
	private final GotrAutopilotConfig config = mock(GotrAutopilotConfig.class);
	private final PileHider hider = new PileHider(config);

	private boolean hidden(int id, Class<? extends Renderable> kind)
	{
		GameObject object = mock(GameObject.class);
		when(object.getId()).thenReturn(id);
		Renderable renderable = mock(kind);
		when(object.getRenderable()).thenReturn(renderable);
		return hider.hides(object);
	}

	@Test
	public void thePilesAreHiddenOnlyWithoutAChargedCell()
	{
		// Up the rubble from the large remains one of them stands before the workbench.
		when(config.ignoreEssencePile()).thenReturn(true);
		Snapshot temple = Snapshot.builder().location(Location.TEMPLE).unchargedCells(10).build();
		assertFalse(hidden(ObjectID.GOTR_GUARDIAN_SPAWN_EAST, DynamicObject.class));
		hider.tick(temple);
		assertTrue(hidden(ObjectID.GOTR_GUARDIAN_SPAWN_EAST, DynamicObject.class));
		assertTrue(hidden(ObjectID.GOTR_GUARDIAN_SPAWN_WEST, DynamicObject.class));
		assertFalse(hidden(ObjectID.GOTR_WORKBENCH, DynamicObject.class));
		assertFalse("left out of the scene for good", hidden(ObjectID.GOTR_GUARDIAN_SPAWN_EAST, Model.class));
		for (CellTier tier : CellTier.values())
		{
			hider.tick(temple.toBuilder().chargedCell(tier).build());
			assertFalse(hidden(ObjectID.GOTR_GUARDIAN_SPAWN_EAST, DynamicObject.class));
		}
		hider.tick(temple);
		hider.reset();
		assertFalse(hidden(ObjectID.GOTR_GUARDIAN_SPAWN_EAST, DynamicObject.class));
		when(config.ignoreEssencePile()).thenReturn(false);
		hider.tick(temple);
		assertFalse(hidden(ObjectID.GOTR_GUARDIAN_SPAWN_EAST, DynamicObject.class));
	}
}
