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
import com.fabulousotter.gotr.state.Snapshot;
import java.util.EnumSet;
import java.util.Set;
import javax.inject.Inject;
import javax.inject.Singleton;
import net.runelite.client.config.ConfigManager;
import net.runelite.client.eventbus.Subscribe;
import net.runelite.client.events.ConfigChanged;
import net.runelite.client.events.PluginChanged;
import net.runelite.client.plugins.PluginManager;

/**
 * Other plugins that mark the altars with a rune and the seconds left, in the same place as this one. What one of them
 * draws is left to it. Their settings are only read.
 */
@Singleton
public class OtherPlugins
{
	/** Its seconds have no setting. */
	static final String HELPER = "Guardians of the Rift Helper";
	static final String HELPER_GROUP = "guardiansOfTheRiftHelper";
	static final String HELPER_RUNES = "guardianShowRuneIcons";
	/** Marks only altars the player can use, with settings of their own for the one it likes best and for the rest. */
	static final String OPTIMIZER = "Guardians of the Rift Optimizer";
	static final String OPTIMIZER_GROUP = "guardiansOfTheRiftOptimizer";
	static final String BEST_RUNE = "optimalGuardianSpriteEnabled";
	static final String OTHER_RUNE = "secondaryGuardianSpriteEnabled";
	static final String BEST_SECONDS = "optimalGuardianTimerEnabled";
	static final String OTHER_SECONDS = "secondaryGuardianTimerEnabled";

	private final PluginManager pluginManager;
	private final ConfigManager configManager;

	// Plugins are turned on and off on another thread.
	private volatile boolean helper;
	private volatile boolean helperRunes;
	private volatile boolean optimizer;
	private volatile boolean bestRune;
	private volatile boolean otherRune;
	private volatile boolean bestSeconds;
	private volatile boolean otherSeconds;

	@Inject
	OtherPlugins(PluginManager pluginManager, ConfigManager configManager)
	{
		this.pluginManager = pluginManager;
		this.configManager = configManager;
	}

	void look()
	{
		helper = isOn(HELPER);
		optimizer = isOn(OPTIMIZER);
		readSettings();
	}

	private boolean isOn(String name)
	{
		return pluginManager.getPlugins().stream().anyMatch(plugin -> name.equals(plugin.getName()) && pluginManager.isPluginActive(plugin));
	}

	@Subscribe
	public void onPluginChanged(PluginChanged event)
	{
		String name = event.getPlugin().getName();
		if (HELPER.equals(name))
		{
			helper = event.isLoaded();
			readSettings();
		}
		else if (OPTIMIZER.equals(name))
		{
			optimizer = event.isLoaded();
			readSettings();
		}
	}

	@Subscribe
	public void onConfigChanged(ConfigChanged event)
	{
		if (HELPER_GROUP.equals(event.getGroup()) || OPTIMIZER_GROUP.equals(event.getGroup()))
		{
			readSettings();
		}
	}

	private void readSettings()
	{
		helperRunes = isSet(HELPER_GROUP, HELPER_RUNES);
		bestRune = isSet(OPTIMIZER_GROUP, BEST_RUNE);
		otherRune = isSet(OPTIMIZER_GROUP, OTHER_RUNE);
		bestSeconds = isSet(OPTIMIZER_GROUP, BEST_SECONDS);
		otherSeconds = isSet(OPTIMIZER_GROUP, OTHER_SECONDS);
	}

	// All of them are on unless turned off.
	private boolean isSet(String group, String key)
	{
		return !"false".equals(configManager.getConfiguration(group, key));
	}

	/** Whether one of them draws the rune or talisman of this altar, which is open or has its talisman in the bag. */
	public boolean drawsIcon(Snapshot s, Altar altar)
	{
		// The first draws the talisman of an altar that is not open whatever its setting for the runes says.
		return (helper && (helperRunes || !isOpen(s, altar))) || optimizerDraws(s, altar, bestRune, otherRune);
	}

	/** Whether one of them draws the seconds this open altar has left. */
	public boolean drawsSeconds(Snapshot s, Altar altar)
	{
		return helper || (!s.getTalismans().contains(altar) && optimizerDraws(s, altar, bestSeconds, otherSeconds));
	}

	private boolean optimizerDraws(Snapshot s, Altar altar, boolean best, boolean other)
	{
		if (!optimizer || !isUsable(s, altar))
		{
			return false;
		}
		if (best == other)
		{
			return best;
		}
		// Which one it likes best is known only if there is no other. Else a mark too many is better than one missing.
		Set<Altar> marked = EnumSet.copyOf(s.getTalismans().isEmpty() ? EnumSet.noneOf(Altar.class) : s.getTalismans());
		if (s.getActiveElemental() != null)
		{
			marked.add(s.getActiveElemental());
		}
		if (s.getActiveCatalytic() != null)
		{
			marked.add(s.getActiveCatalytic());
		}
		return best && marked.stream().filter(a -> isUsable(s, a)).count() == 1;
	}

	private static boolean isOpen(Snapshot s, Altar altar)
	{
		return altar == s.getActiveElemental() || altar == s.getActiveCatalytic();
	}

	private static boolean isUsable(Snapshot s, Altar altar)
	{
		return s.getRunecraftLevel() >= altar.getLevelRequired() && !s.getQuestLockedAltars().contains(altar);
	}
}
