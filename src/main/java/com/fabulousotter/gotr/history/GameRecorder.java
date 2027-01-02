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
package com.fabulousotter.gotr.history;

import com.fabulousotter.gotr.GotrAutopilotConfig;
import com.fabulousotter.gotr.GotrAutopilotPlugin;
import com.fabulousotter.gotr.WhatsNew;
import com.fabulousotter.gotr.plan.Strategy;
import com.fabulousotter.gotr.state.GamePhase;
import com.fabulousotter.gotr.state.Location;
import com.fabulousotter.gotr.state.PouchState;
import com.fabulousotter.gotr.state.Snapshot;
import com.google.common.collect.ImmutableSet;
import java.time.Instant;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.TreeSet;
import javax.annotation.Nullable;
import javax.inject.Inject;
import javax.inject.Singleton;
import lombok.Getter;
import net.runelite.api.Client;
import net.runelite.api.MenuAction;
import net.runelite.api.Skill;
import net.runelite.api.events.GameTick;
import net.runelite.api.events.MenuOptionClicked;
import net.runelite.client.config.ConfigManager;
import net.runelite.client.eventbus.Subscribe;
import net.runelite.client.events.ClientShutdown;
import net.runelite.client.util.Text;

/** Follows each game the player takes part in, from the start or from joining it, and hands it to the store once it is over. */
@Singleton
public class GameRecorder
{
	/** Out of the minigame for a minute: not coming back to this game. */
	static final int GONE_TICKS = 100;
	/** The game's own clock this far behind is that of a later one. */
	private static final int NEW_START_SECONDS = 30;
	/** Later than this after the start the opening was missed. */
	private static final int LATE_SECONDS = 20;
	// Clicks on things in the game. Those on players and in the chat are nobody's business.
	private static final Set<MenuAction> CLICKS = ImmutableSet.of(
		MenuAction.GAME_OBJECT_FIRST_OPTION, MenuAction.GAME_OBJECT_SECOND_OPTION, MenuAction.GAME_OBJECT_THIRD_OPTION, MenuAction.GAME_OBJECT_FOURTH_OPTION, MenuAction.GAME_OBJECT_FIFTH_OPTION,
		MenuAction.NPC_FIRST_OPTION, MenuAction.NPC_SECOND_OPTION, MenuAction.NPC_THIRD_OPTION, MenuAction.NPC_FOURTH_OPTION, MenuAction.NPC_FIFTH_OPTION,
		MenuAction.WIDGET_TARGET_ON_GAME_OBJECT, MenuAction.WIDGET_TARGET_ON_NPC, MenuAction.WIDGET_TARGET_ON_WIDGET, MenuAction.WALK);

	private final Client client;
	private final GotrAutopilotPlugin plugin;
	private final GotrAutopilotConfig config;
	private final ConfigManager configManager;
	private final GameStore store;

	@Nullable
	private GameReport report;
	private String account;
	@Getter
	private String name = "";
	private int world;
	private Strategy strategy;
	private boolean late;
	// The tick the game began, or would have by the time it says.
	private int startTick;
	private int startXp;
	private int xp;
	private int gone;
	private boolean closing;
	// Set as the game is decided: what comes after does not count.
	@Nullable
	private Game.Result result;
	private int seconds;
	private int elementalBefore;
	private int catalyticBefore;
	private int elemental;
	private int catalytic;
	private int elementalEnergy;
	private int catalyticEnergy;
	private Snapshot last = Snapshot.OUTSIDE;

	@Inject
	GameRecorder(Client client, GotrAutopilotPlugin plugin, GotrAutopilotConfig config, ConfigManager configManager, GameStore store)
	{
		this.client = client;
		this.plugin = plugin;
		this.config = config;
		this.configManager = configManager;
		this.store = store;
	}

	public boolean isRecording()
	{
		return report != null;
	}

	/** Runecraft XP of the game under way, or -1. */
	public int xpThisGame()
	{
		return report == null ? -1 : xp - startXp;
	}

	/** The account logged in to, as its games are kept under. */
	public String account()
	{
		return Long.toHexString(client.getAccountHash());
	}

	// After the plugin has worked out the step, and before the side panel shows it.
	@Subscribe(priority = -1)
	public void onGameTick(GameTick event)
	{
		if (client.getLocalPlayer() != null && client.getLocalPlayer().getName() != null)
		{
			name = client.getLocalPlayer().getName();
		}
		Snapshot s = plugin.getSnapshot();
		boolean inside = s.getLocation() != Location.OUTSIDE && s.getLocation() != Location.LOBBY;
		if (report != null && (world != client.getWorld() || !account.equals(account()) || (inside && isAnotherGame(s))))
		{
			finish();
		}
		if (report == null)
		{
			if (inside && s.getPhase() == GamePhase.ACTIVE)
			{
				begin(s);
			}
			else
			{
				return;
			}
		}
		follow(s, inside);
	}

	// A game is kept until the next one is announced, half a minute after it: the client may be closed before that.
	@Subscribe
	public void onClientShutdown(ClientShutdown event)
	{
		if (report != null)
		{
			finish();
			event.waitFor(store.saved());
		}
	}

	// Out of earshot of the countdown between two games and back in the second, nothing else tells them apart.
	private boolean isAnotherGame(Snapshot s)
	{
		return s.getPhase() == GamePhase.ACTIVE && ((result != null && !s.isPointsCredited() && !s.isGameLost())
			|| (s.getSecondsSinceStart() >= 0 && clock() - s.getSecondsSinceStart() > NEW_START_SECONDS));
	}

	private void begin(Snapshot s)
	{
		report = new GameReport();
		account = account();
		world = client.getWorld();
		int played = Math.max(0, s.getSecondsSinceStart());
		late = s.getSecondsSinceStart() < 0 || played > LATE_SECONDS;
		startTick = client.getTickCount() - played * 10 / 6;
		startXp = client.getSkillExperience(Skill.RUNECRAFT);
		gone = 0;
		closing = false;
		result = null;
		elemental = 0;
		catalytic = 0;
		elementalEnergy = 0;
		catalyticEnergy = 0;
		last = s;
	}

	private int clock()
	{
		return (client.getTickCount() - startTick) * 6 / 10;
	}

	private void follow(Snapshot s, boolean inside)
	{
		gone = s.getLocation() == Location.OUTSIDE ? gone + 1 : 0;
		xp = client.getSkillExperience(Skill.RUNECRAFT);
		GamePhase phase = s.getPhase();
		boolean active = phase == GamePhase.ACTIVE || phase == GamePhase.CLOSING;
		if (inside && active)
		{
			closing = phase == GamePhase.CLOSING;
			strategy = config.strategy();
			if (result == null)
			{
				// The most there was, as it is gone soon after the rift has closed. A cell placed meanwhile adds to it for nothing.
				elementalEnergy = Math.max(elementalEnergy, s.getElementalEnergy());
				catalyticEnergy = Math.max(catalyticEnergy, s.getCatalyticEnergy());
			}
			note(s);
		}
		if (result == null && s.getLocation() != Location.OUTSIDE)
		{
			decide(s, inside);
		}
		if (s.getLocation() != Location.OUTSIDE)
		{
			last = s;
		}
		if (gone > GONE_TICKS || (gone == 0 && !active))
		{
			finish();
		}
	}

	private void note(Snapshot s)
	{
		int now = clock();
		if (s.getElementalEnergy() != last.getElementalEnergy() || s.getCatalyticEnergy() != last.getCatalyticEnergy())
		{
			report.line(now, "ENERGY E" + s.getElementalEnergy() + " C" + s.getCatalyticEnergy());
		}
		if (s.isPortalOpen() != last.isPortalOpen())
		{
			report.line(now, s.isPortalOpen() ? "PORTAL OPENS " + s.getPortalDirection() : "PORTAL SHUTS");
		}
		if (s.getActiveElemental() != last.getActiveElemental() || s.getActiveCatalytic() != last.getActiveCatalytic())
		{
			report.line(now, "ALTARS " + s.getActiveElemental() + "/" + s.getActiveCatalytic());
		}
		if (s.getLocation() != last.getLocation())
		{
			report.line(now, "IN " + (s.getAltarRoom() == null ? s.getLocation() : s.getAltarRoom()));
		}
		if (s.isGuardianFallen() && !last.isGuardianFallen())
		{
			report.line(now, "GUARDIAN FALLEN");
		}
		if (s.getPhase() != last.getPhase())
		{
			report.line(now, s.getPhase().name());
		}
		report.step(now, s, plugin.getSoloBarrier(), plugin.getInstruction(), config.showNextStep() ? plugin.getFollowUp() : null);
	}

	private void decide(Snapshot s, boolean inside)
	{
		boolean credited = s.isPointsCredited();
		boolean over = s.getPhase() != GamePhase.ACTIVE && s.getPhase() != GamePhase.CLOSING;
		if (!credited)
		{
			elementalBefore = s.getSavedElementalPoints();
			catalyticBefore = s.getSavedCatalyticPoints();
		}
		if (!credited && !s.isGameLost() && !over)
		{
			return;
		}
		result = s.isGameLost() ? Game.Result.LOST : inside && (credited || closing) ? Game.Result.WON : Game.Result.LEFT;
		seconds = clock();
		if (result == Game.Result.WON && credited)
		{
			// With none known before the game, by the energy: a hundred is a point.
			elemental = elementalBefore < 0 ? elementalEnergy / 100 : Math.max(0, s.getSavedElementalPoints() - elementalBefore);
			catalytic = catalyticBefore < 0 ? catalyticEnergy / 100 : Math.max(0, s.getSavedCatalyticPoints() - catalyticBefore);
		}
	}

	/** Also as the plugin is turned off. Without any Runecraft XP the player only watched. */
	public void finish()
	{
		if (report == null)
		{
			return;
		}
		if (result == null)
		{
			result = Game.Result.LEFT;
			seconds = clock();
		}
		if (xp > startXp)
		{
			Game game = Game.builder().account(account).name(name).at(Instant.now().toEpochMilli()).strategy(strategy == null ? config.strategy() : strategy).result(result)
				.seconds(seconds).late(late).elemental(elemental).catalytic(catalytic)
				.elementalEnergy(elementalEnergy).catalyticEnergy(catalyticEnergy).xp(xp - startXp).build();
			store.add(game, top(game) + report);
		}
		report = null;
		last = Snapshot.OUTSIDE;
	}

	private String top(Game game)
	{
		StringBuilder top = new StringBuilder("GOTR Autopilot " + WhatsNew.VERSION + " game report\n");
		top.append(game.getStrategy()).append(", ").append(game.getResult().name().toLowerCase(Locale.ROOT)).append(", ").append(GameReport.clock(game.getSeconds()))
			.append(late ? " (joined late)" : "").append(", points ").append(elemental).append('+').append(catalytic).append(", energy E").append(elementalEnergy).append(" C").append(catalyticEnergy).append(", ").append(game.getXp()).append(" XP\n");
		top.append("Runecraft ").append(last.getRunecraftLevel()).append(", Agility ").append(last.getAgilityLevel()).append(", Magic ").append(last.getMagicLevel()).append(", pouches");
		for (PouchState pouch : last.getPouches())
		{
			top.append(' ').append(pouch.getType()).append(' ').append(pouch.getCapacity()).append(pouch.isDegraded() ? " worn" : "");
		}
		top.append("\nSettings:");
		String prefix = GotrAutopilotConfig.GROUP + ".";
		List<String> keys = configManager.getConfigurationKeys(prefix);
		for (String key : new TreeSet<>(keys))
		{
			String setting = key.substring(prefix.length());
			top.append(' ').append(setting).append('=').append(configManager.getConfiguration(GotrAutopilotConfig.GROUP, setting));
		}
		return top.append("\n\n").toString();
	}

	/** The player saw something wrong: the moment is marked in the report. */
	public void mark()
	{
		if (report != null)
		{
			// Twice in a row is twice.
			report.line(clock(), "*** MARKED BY THE PLAYER: something looked wrong *** " + GameReport.state(last, plugin.getSoloBarrier()));
		}
	}

	@Subscribe
	public void onMenuOptionClicked(MenuOptionClicked event)
	{
		// Of a click in the interface only those on items say anything.
		if (report != null && !event.isConsumed() && (CLICKS.contains(event.getMenuAction()) || event.getItemId() > 0))
		{
			report.line(clock(), ("CLICK " + event.getMenuOption() + " " + Text.removeTags(event.getMenuTarget())).trim());
		}
	}
}
