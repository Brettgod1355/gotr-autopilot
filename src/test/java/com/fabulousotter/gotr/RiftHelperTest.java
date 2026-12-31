package com.fabulousotter.gotr;

import java.util.Collections;
import net.runelite.client.config.ConfigManager;
import net.runelite.client.events.ConfigChanged;
import net.runelite.client.events.PluginChanged;
import net.runelite.client.plugins.Plugin;
import net.runelite.client.plugins.PluginManager;
import org.junit.Test;

import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

public class RiftHelperTest
{
	private final PluginManager plugins = mock(PluginManager.class);
	private final ConfigManager configs = mock(ConfigManager.class);
	private final RiftHelper helper = new RiftHelper(plugins, configs);

	private static Plugin named(String name)
	{
		Plugin plugin = mock(Plugin.class);
		when(plugin.getName()).thenReturn(name);
		return plugin;
	}

	private void runes(String value)
	{
		when(configs.getConfiguration(RiftHelper.GROUP, RiftHelper.SHOWS_RUNES)).thenReturn(value);
		ConfigChanged event = new ConfigChanged();
		event.setGroup(RiftHelper.GROUP);
		event.setKey(RiftHelper.SHOWS_RUNES);
		helper.onConfigChanged(event);
	}

	@Test
	public void itCountsOnlyWhileItIsOn()
	{
		Plugin other = named(RiftHelper.NAME);
		helper.look();
		assertFalse("not installed", helper.isActive() || helper.showsRunes());
		when(plugins.getPlugins()).thenReturn(Collections.singletonList(other));
		helper.look();
		assertFalse("installed and off", helper.isActive() || helper.showsRunes());
		when(plugins.isPluginActive(other)).thenReturn(true);
		helper.look();
		assertTrue("its runes are on unless turned off", helper.isActive() && helper.showsRunes());
		helper.onPluginChanged(new PluginChanged(other, false));
		assertFalse(helper.isActive() || helper.showsRunes());
		helper.onPluginChanged(new PluginChanged(named("GPU"), true));
		assertFalse(helper.isActive());
		helper.onPluginChanged(new PluginChanged(other, true));
		assertTrue(helper.isActive() && helper.showsRunes());
	}

	@Test
	public void withItsRunesOffOnlyTheSecondsAreItsOwn()
	{
		helper.onPluginChanged(new PluginChanged(named(RiftHelper.NAME), true));
		runes("false");
		assertTrue(helper.isActive());
		assertFalse(helper.showsRunes());
		runes("true");
		assertTrue(helper.showsRunes());
	}
}
