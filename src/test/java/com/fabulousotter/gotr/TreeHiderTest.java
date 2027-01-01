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
import net.runelite.api.Client;
import net.runelite.api.GameObject;
import net.runelite.api.Scene;
import net.runelite.api.Tile;
import net.runelite.api.WorldView;
import net.runelite.api.gameval.ObjectID;
import org.junit.Before;
import org.junit.Test;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

public class TreeHiderTest
{
	private static final Snapshot FIRE = Snapshot.builder().location(Location.ALTAR_ROOM).altarRoom(Altar.FIRE).build();

	private final Client client = mock(Client.class);
	private final GotrAutopilotConfig config = mock(GotrAutopilotConfig.class);
	private final Scene scene = mock(Scene.class);
	private final GameObject tree = object(ObjectID.DEADTREE1);
	private final GameObject darkTree = object(ObjectID.DEADTREE2_DARK);
	private final GameObject altar = object(34764);
	private final TreeHider hider = new TreeHider(client, config);

	private static GameObject object(int id)
	{
		GameObject object = mock(GameObject.class);
		when(object.getId()).thenReturn(id);
		return object;
	}

	private static Tile tile(GameObject... objects)
	{
		Tile tile = mock(Tile.class);
		when(tile.getGameObjects()).thenReturn(objects);
		return tile;
	}

	@Before
	public void before()
	{
		WorldView view = mock(WorldView.class);
		when(client.getTopLevelWorldView()).thenReturn(view);
		when(view.getScene()).thenReturn(scene);
		Tile[][][] tiles = {{{tile(tree, null), tile(tree, altar)}, {null, tile(darkTree)}}};
		when(scene.getTiles()).thenReturn(tiles);
		when(config.hideFireTrees()).thenReturn(true);
	}

	@Test
	public void theTreesGoOnceAVisitAndNothingElse()
	{
		hider.tick(FIRE);
		hider.tick(FIRE);
		verify(scene, times(1)).removeGameObject(tree);
		verify(scene, times(1)).removeGameObject(darkTree);
		verify(scene, never()).removeGameObject(altar);
		hider.reset();
		hider.tick(FIRE);
		verify(scene, times(2)).removeGameObject(tree);
	}

	@Test
	public void theyStayElsewhereAndWithTheSettingOff()
	{
		hider.tick(Snapshot.OUTSIDE);
		hider.tick(FIRE.toBuilder().altarRoom(Altar.EARTH).build());
		when(config.hideFireTrees()).thenReturn(false);
		hider.tick(FIRE);
		verify(scene, never()).removeGameObject(any());
	}
}
