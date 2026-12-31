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
package com.fabulousotter.gotr;

import javax.inject.Inject;
import javax.inject.Singleton;
import lombok.Getter;
import net.runelite.client.config.ConfigManager;
import net.runelite.client.eventbus.Subscribe;
import net.runelite.client.events.ConfigChanged;
import net.runelite.client.events.PluginChanged;
import net.runelite.client.plugins.PluginManager;

/** Whether Guardians of the Rift Helper is on as well: it draws the runes and seconds of the open altars in the same place. */
@Singleton
public class RiftHelper
{
	static final String NAME = "Guardians of the Rift Helper";
	static final String GROUP = "guardiansOfTheRiftHelper";
	static final String SHOWS_RUNES = "guardianShowRuneIcons";

	private final PluginManager pluginManager;
	private final ConfigManager configManager;

	// Plugins are turned on and off on another thread. It has no setting for its seconds, only for the runes.
	@Getter
	private volatile boolean active;
	private volatile boolean runes;

	@Inject
	RiftHelper(PluginManager pluginManager, ConfigManager configManager)
	{
		this.pluginManager = pluginManager;
		this.configManager = configManager;
	}

	void look()
	{
		active = pluginManager.getPlugins().stream().anyMatch(plugin -> NAME.equals(plugin.getName()) && pluginManager.isPluginActive(plugin));
		readRunes();
	}

	@Subscribe
	public void onPluginChanged(PluginChanged event)
	{
		if (NAME.equals(event.getPlugin().getName()))
		{
			active = event.isLoaded();
			readRunes();
		}
	}

	@Subscribe
	public void onConfigChanged(ConfigChanged event)
	{
		if (GROUP.equals(event.getGroup()))
		{
			readRunes();
		}
	}

	// On unless turned off, as in that plugin.
	private void readRunes()
	{
		runes = !"false".equals(configManager.getConfiguration(GROUP, SHOWS_RUNES));
	}

	public boolean showsRunes()
	{
		return active && runes;
	}
}
