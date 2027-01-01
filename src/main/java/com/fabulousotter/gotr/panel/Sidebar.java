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
package com.fabulousotter.gotr.panel;

import com.fabulousotter.gotr.GotrAutopilotConfig;
import com.fabulousotter.gotr.GotrAutopilotPlugin;
import com.fabulousotter.gotr.history.Game;
import com.fabulousotter.gotr.history.GameRecorder;
import com.fabulousotter.gotr.history.GameStore;
import com.fabulousotter.gotr.overlay.Figures;
import com.fabulousotter.gotr.plan.Instruction;
import com.fabulousotter.gotr.plan.Strategy;
import com.fabulousotter.gotr.state.Snapshot;
import java.awt.Toolkit;
import java.awt.datatransfer.StringSelection;
import java.awt.image.BufferedImage;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;
import java.util.Locale;
import java.util.function.Consumer;
import java.util.stream.Collectors;
import javax.inject.Inject;
import javax.inject.Singleton;
import javax.swing.SwingUtilities;
import net.runelite.api.Client;
import net.runelite.api.GameState;
import net.runelite.api.Skill;
import net.runelite.api.events.GameStateChanged;
import net.runelite.api.events.GameTick;
import net.runelite.client.callback.ClientThread;
import net.runelite.client.config.ConfigManager;
import net.runelite.client.eventbus.Subscribe;
import net.runelite.client.events.ConfigChanged;
import net.runelite.client.events.ProfileChanged;
import net.runelite.client.ui.ClientToolbar;
import net.runelite.client.ui.NavigationButton;
import net.runelite.client.util.ImageUtil;

/**
 * The side panel's button in RuneLite's sidebar, and all the rest of the plugin knows of the panel.
 * Each feature of the panel is a class of its own in this package, put in its place by {@link SidePanel}.
 */
@Singleton
public class Sidebar
{
	private static final int PRIORITY = 7;

	private final GotrAutopilotPlugin plugin;
	private final ClientToolbar toolbar;
	private final ConfigManager configManager;
	private final GotrAutopilotConfig config;
	private final Client client;
	private final ClientThread clientThread;
	private final GameRecorder recorder;
	private final GameStore store;

	private volatile SidePanel panel;
	private NavigationButton button;
	// Who was last logged in, for the history.
	private volatile String account;
	private volatile String name = "";

	@Inject
	Sidebar(GotrAutopilotPlugin plugin, ClientToolbar toolbar, ConfigManager configManager, GotrAutopilotConfig config,
		Client client, ClientThread clientThread, GameRecorder recorder, GameStore store)
	{
		this.client = client;
		this.clientThread = clientThread;
		this.recorder = recorder;
		this.store = store;
		this.plugin = plugin;
		this.toolbar = toolbar;
		this.configManager = configManager;
		this.config = config;
	}

	/** On the Swing thread, as plugins are started and stopped there. */
	public void show()
	{
		panel = new SidePanel(config::strategy, this::choose, () -> clientThread.invokeLater(recorder::mark), this::copy, store::clear);
		panel.show(content(Instruction.NOT_IN_GAME, Snapshot.OUTSIDE));
		button = NavigationButton.builder().tooltip("GOTR Autopilot").icon(icon()).priority(PRIORITY).panel(panel).build();
		toolbar.addNavigation(button);
	}

	public void hide()
	{
		toolbar.removeNavigation(button);
		button = null;
		panel = null;
	}

	boolean isOpen()
	{
		SidePanel panel = this.panel;
		return panel != null && panel.isOpen();
	}

	/** Whether the step to take can be read in the panel. */
	public boolean isAdvising()
	{
		SidePanel panel = this.panel;
		return panel != null && panel.isAdvising();
	}

	// After the plugin has worked out the step.
	@Subscribe(priority = -2)
	public void onGameTick(GameTick event)
	{
		if (isOpen())
		{
			if (!recorder.account().equals(account) || !recorder.getName().equals(name))
			{
				account = recorder.account();
				name = recorder.getName();
				showHistory();
			}
			show(content(plugin.getInstruction(), plugin.getSnapshot()));
		}
	}

	@Subscribe
	public void onGameStateChanged(GameStateChanged event)
	{
		if (event.getGameState() == GameState.LOGIN_SCREEN || event.getGameState() == GameState.HOPPING)
		{
			show(content(Instruction.NOT_IN_GAME, Snapshot.OUTSIDE));
		}
	}

	private void show(NowTab.Content content)
	{
		SwingUtilities.invokeLater(() ->
		{
			if (panel != null)
			{
				panel.show(content);
			}
		});
	}

	/** After a game, and once the games are read. */
	public void showHistory()
	{
		SwingUtilities.invokeLater(() ->
		{
			if (panel != null)
			{
				panel.history.show(store.games(), account, name);
			}
		});
	}

	private void copy(Game game, Consumer<Boolean> done)
	{
		store.report(game, report -> SwingUtilities.invokeLater(() ->
		{
			if (report != null)
			{
				Toolkit.getDefaultToolkit().getSystemClipboard().setContents(new StringSelection(report), null);
			}
			done.accept(report != null);
		}));
	}

	private NowTab.Content content(Instruction step, Snapshot s)
	{
		boolean away = step == Instruction.NOT_IN_GAME;
		Strategy strategy = config.strategy();
		List<Game> games = away ? Collections.emptyList() : store.games().stream().filter(game -> game.getAccount().equals(account)).collect(Collectors.toList());
		List<Figures.Line> points = Figures.points(s, true, true, true, true);
		if (!away && recorder.isRecording())
		{
			points.add(new Figures.Line("XP this game", GameCard.number(recorder.xpThisGame()), false));
		}
		List<Figures.Line> ready = ReadyCheck.lines(s, strategy, config.pouchRepair());
		return NowTab.Content.builder().step(step)
			.next(!away && config.showNextStep() ? plugin.getFollowUp() : null)
			.warning(away ? null : plugin.getStrategyWarning())
			.fit(away ? null : plugin.getStrategyFit())
			.timers(Figures.timers(s))
			.defence(strategy == Strategy.SOLO ? Figures.defence(s, plugin.getSoloBarrier()) : Collections.emptyList())
			.points(points).ready(ready)
			.goals(ready.isEmpty() ? ready : Goals.lines(s, client.getSkillExperience(Skill.RUNECRAFT), games))
			.lastGame(games.isEmpty() ? Collections.emptyList() : lastGame(games.get(0)))
			.recording(!away && recorder.isRecording()).build();
	}

	private static List<Figures.Line> lastGame(Game game)
	{
		return Arrays.asList(new Figures.Line("Last game", GameCard.strategy(game.getStrategy()) + ", " + GameCard.result(game).toLowerCase(Locale.ROOT) + " " + GameCard.clock(game.getSeconds()), false),
			new Figures.Line("Points", String.valueOf(game.points()), false), new Figures.Line("XP", GameCard.number(game.getXp()), false));
	}

	static BufferedImage icon()
	{
		return ImageUtil.loadImageResource(Sidebar.class, "sidebar_icon.png");
	}

	private void choose(Strategy strategy)
	{
		configManager.setConfiguration(GotrAutopilotConfig.GROUP, GotrAutopilotConfig.STRATEGY, strategy);
	}

	@Subscribe
	public void onConfigChanged(ConfigChanged event)
	{
		if (GotrAutopilotConfig.GROUP.equals(event.getGroup()) && GotrAutopilotConfig.STRATEGY.equals(event.getKey()))
		{
			SwingUtilities.invokeLater(this::refresh);
		}
	}

	@Subscribe
	public void onProfileChanged(ProfileChanged event)
	{
		SwingUtilities.invokeLater(this::refresh);
	}

	// The plugin may have been turned off since this was asked for.
	void refresh()
	{
		if (panel != null)
		{
			panel.refresh();
		}
	}
}
