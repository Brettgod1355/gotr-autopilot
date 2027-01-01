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

import com.fabulousotter.gotr.plan.Strategy;
import com.fabulousotter.gotr.state.GamePhase;
import com.fabulousotter.gotr.state.Location;
import com.fabulousotter.gotr.state.Snapshot;
import com.fabulousotter.gotr.state.StateTracker;
import java.util.Locale;
import javax.annotation.Nullable;
import javax.inject.Inject;
import javax.inject.Singleton;
import lombok.Getter;
import net.runelite.api.Client;
import net.runelite.api.Player;
import net.runelite.client.game.WorldService;
import net.runelite.http.api.worlds.World;
import net.runelite.http.api.worlds.WorldResult;

/**
 * Whether the chosen strategy fits the company: Solo among many others, General on a mass world, or either of the others with nobody else there,
 * gives advice for a game that is not being played.
 */
@Singleton
class StrategyCheck
{
	/** A friend or two in a Solo game are no crowd. */
	static final int MANY = 5;
	/** Before the start, when everyone who plays is at the tables and the workbench, in sight of each other. */
	static final int ALONE_SECONDS = 20;
	/** Ticks to have looked round before nobody seen means nobody there. */
	static final int ALONE_TICKS = 10;
	/** With nobody inside a countdown of 30 seconds begins three ticks after someone comes in. In a game under way it goes on as it was. */
	static final int FRESH_TICKS = 4;
	static final int FRESH_SECONDS = 28;
	private static final String RIFT = "guardians of the rift";

	private final Client client;
	private final WorldService worldService;
	private final StateTracker tracker;

	private int world = -1;
	private Boolean riftWorld;
	// The most others in sight at once since the last round ended, as they spread out during the game.
	private int most;
	// The same without those in the lobby, who may be there for the Rewards Guardian.
	private int mostInside;
	private int looked;
	private boolean alone;
	private GamePhase lastPhase;
	private Location lastLocation;
	private int lastToStart;
	// Ticks since coming in through the barrier, or -1.
	private int inside;
	/** The strategy to switch to, or null while the one chosen fits. */
	@Getter
	private Strategy fit;

	@Inject
	StrategyCheck(Client client, WorldService worldService, StateTracker tracker)
	{
		this.client = client;
		this.worldService = worldService;
		this.tracker = tracker;
	}

	void reset()
	{
		world = -1;
		riftWorld = null;
		lastPhase = null;
		lastLocation = null;
		lastToStart = -1;
		inside = -1;
		forget();
	}

	private void forget()
	{
		most = 0;
		mostInside = 0;
		looked = 0;
		alone = false;
	}

	/** What to say about the strategy, or null while it fits. Once a tick, wherever the player is in the minigame. */
	@Nullable
	String tick(Snapshot s, Strategy strategy)
	{
		fit = null;
		if (client.getWorld() != world)
		{
			reset();
			world = client.getWorld();
		}
		if (riftWorld == null)
		{
			riftWorld = labelled(world);
		}
		GamePhase phase = s.getPhase();
		boolean over = lastPhase == GamePhase.ACTIVE || lastPhase == GamePhase.CLOSING || lastPhase == GamePhase.ENDED;
		if (over && (phase == GamePhase.WAITING || phase == GamePhase.COUNTDOWN))
		{
			forget();
		}
		lastPhase = phase;
		if (s.getLocation() != Location.TEMPLE)
		{
			inside = -1;
		}
		else if (lastLocation == Location.LOBBY)
		{
			inside = 0;
		}
		else if (inside >= 0)
		{
			inside++;
		}
		lastLocation = s.getLocation();
		int toStart = phase == GamePhase.COUNTDOWN ? s.getSecondsToStart() : -1;
		boolean fresh = inside >= 0 && inside <= FRESH_TICKS && toStart >= FRESH_SECONDS && lastToStart < FRESH_SECONDS;
		lastToStart = toStart;
		if (s.getLocation() == Location.LOBBY || s.getLocation() == Location.TEMPLE)
		{
			int inLobby = 0, others = 0;
			for (Player player : client.getTopLevelWorldView().players())
			{
				if (player != null && player != client.getLocalPlayer())
				{
					others++;
					inLobby += tracker.inLobby(player.getWorldLocation()) ? 1 : 0;
				}
			}
			most = Math.max(most, others);
			// Whoever was inside before has left: else no new countdown had begun.
			mostInside = Math.max(fresh ? 0 : mostInside, others - inLobby);
			looked++;
		}
		if (fresh || (phase == GamePhase.COUNTDOWN && s.getLocation() == Location.TEMPLE && s.getSecondsToStart() >= 0 && s.getSecondsToStart() <= ALONE_SECONDS
			&& looked >= ALONE_TICKS))
		{
			alone = true;
		}
		alone &= mostInside == 0;
		boolean labelled = Boolean.TRUE.equals(riftWorld);
		if (strategy == Strategy.SOLO && (labelled || most >= MANY))
		{
			fit = Strategy.MASS;
			return "You're on Solo, but " + (labelled ? "this is a mass world" : most + " other players are here") + ".";
		}
		// A crowd elsewhere may be the team that General is for.
		if (strategy == Strategy.GENERAL && labelled)
		{
			fit = Strategy.MASS;
			return "You're on " + strategy + ", but this is a mass world.";
		}
		if (strategy == Strategy.SOLO || labelled || !alone)
		{
			return null;
		}
		fit = Strategy.SOLO;
		return "You're alone here.";
	}

	// Null while the list of worlds is not there yet.
	@Nullable
	private Boolean labelled(int id)
	{
		WorldResult worlds = worldService.getWorlds();
		World found = worlds == null ? null : worlds.findWorld(id);
		return found == null ? null : found.getActivity() != null && found.getActivity().toLowerCase(Locale.ROOT).contains(RIFT);
	}
}
