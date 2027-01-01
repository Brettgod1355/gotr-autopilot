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
import com.fabulousotter.gotr.state.Location;
import com.fabulousotter.gotr.state.Snapshot;
import com.google.common.collect.ImmutableSet;
import java.util.LinkedHashSet;
import java.util.Set;
import javax.inject.Inject;
import net.runelite.api.Client;
import net.runelite.api.GameObject;
import net.runelite.api.Scene;
import net.runelite.api.Tile;
import net.runelite.api.WorldView;
import net.runelite.api.gameval.ObjectID;

/** Takes the dead trees of the fire altar out of the scene: they stand between the altar and the portal. */
class TreeHider
{
	private static final Set<Integer> TREES = ImmutableSet.of(ObjectID.DEADTREE1, ObjectID.DEADTREE2_DARK);

	private final Client client;
	private final GotrAutopilotConfig config;
	// The scene is loaded anew on every visit, the trees with it.
	private Scene cleared;

	@Inject
	TreeHider(Client client, GotrAutopilotConfig config)
	{
		this.client = client;
		this.config = config;
	}

	static boolean inFireAltar(Snapshot s)
	{
		return s.getLocation() == Location.ALTAR_ROOM && s.getAltarRoom() == Altar.FIRE;
	}

	void reset()
	{
		cleared = null;
	}

	void tick(Snapshot s)
	{
		if (!config.hideFireTrees() || !inFireAltar(s))
		{
			return;
		}
		WorldView view = client.getTopLevelWorldView();
		Scene scene = view == null ? null : view.getScene();
		if (scene == null || scene == cleared)
		{
			return;
		}
		cleared = scene;
		// Found first and removed after, as a removal changes the tiles.
		Set<GameObject> trees = new LinkedHashSet<>();
		for (Tile[] row : scene.getTiles()[view.getPlane()])
		{
			for (Tile tile : row)
			{
				GameObject[] objects = tile == null ? null : tile.getGameObjects();
				if (objects == null)
				{
					continue;
				}
				for (GameObject object : objects)
				{
					if (object != null && TREES.contains(object.getId()))
					{
						trees.add(object);
					}
				}
			}
		}
		trees.forEach(scene::removeGameObject);
	}
}
