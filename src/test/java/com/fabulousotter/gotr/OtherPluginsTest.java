package com.fabulousotter.gotr;

import com.fabulousotter.gotr.model.Altar;
import com.fabulousotter.gotr.state.Snapshot;
import com.google.common.collect.ImmutableSet;
import java.util.Collections;
import net.runelite.client.config.ConfigManager;
import net.runelite.client.events.ConfigChanged;
import net.runelite.client.events.PluginChanged;
import net.runelite.client.plugins.Plugin;
import net.runelite.client.plugins.PluginManager;
import org.junit.Test;

import static org.junit.Assert.assertEquals;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

public class OtherPluginsTest
{
	private static final Snapshot BOTH = Snapshot.builder().runecraftLevel(99).activeElemental(Altar.AIR).activeCatalytic(Altar.BLOOD).build();

	private final PluginManager plugins = mock(PluginManager.class);
	private final ConfigManager configs = mock(ConfigManager.class);
	private final OtherPlugins others = new OtherPlugins(plugins, configs);

	private static Plugin named(String name)
	{
		Plugin plugin = mock(Plugin.class);
		when(plugin.getName()).thenReturn(name);
		return plugin;
	}

	private void turn(String name, boolean on)
	{
		others.onPluginChanged(new PluginChanged(named(name), on));
	}

	private void set(String group, String key, boolean value)
	{
		when(configs.getConfiguration(group, key)).thenReturn(String.valueOf(value));
		ConfigChanged event = new ConfigChanged();
		event.setGroup(group);
		event.setKey(key);
		others.onConfigChanged(event);
	}

	private void check(String why, Snapshot s, Altar altar, boolean icon, boolean seconds)
	{
		assertEquals(why + ", icon", icon, others.drawsIcon(s, altar));
		assertEquals(why + ", seconds", seconds, others.drawsSeconds(s, altar));
	}

	@Test
	public void oneCountsOnlyWhileItIsOn()
	{
		for (String name : new String[]{OtherPlugins.HELPER, OtherPlugins.OPTIMIZER})
		{
			Plugin other = named(name);
			when(plugins.getPlugins()).thenReturn(Collections.emptyList());
			others.look();
			check("not installed", BOTH, Altar.AIR, false, false);
			when(plugins.getPlugins()).thenReturn(Collections.singletonList(other));
			others.look();
			check("installed and off", BOTH, Altar.AIR, false, false);
			when(plugins.isPluginActive(other)).thenReturn(true);
			others.look();
			check("all on unless turned off", BOTH, Altar.AIR, true, true);
			turn(name, false);
			check("turned off", BOTH, Altar.AIR, false, false);
			turn("GPU", true);
			check("another", BOTH, Altar.AIR, false, false);
			turn(name, true);
			check("turned on", BOTH, Altar.AIR, true, true);
			turn(name, false);
		}
	}

	@Test
	public void theHelperHasASettingForItsRunesAlone()
	{
		turn(OtherPlugins.HELPER, true);
		set(OtherPlugins.HELPER_GROUP, OtherPlugins.HELPER_RUNES, false);
		check("only its seconds", BOTH, Altar.AIR, false, true);
		check("the talisman of a shut altar all the same", BOTH.toBuilder().talismans(ImmutableSet.of(Altar.FIRE)).build(), Altar.FIRE, true, true);
		set(OtherPlugins.HELPER_GROUP, OtherPlugins.HELPER_RUNES, true);
		check("both", BOTH, Altar.AIR, true, true);
	}

	@Test
	public void theOptimizerMarksWhatThePlayerCanUse()
	{
		turn(OtherPlugins.OPTIMIZER, true);
		check("level", BOTH.toBuilder().runecraftLevel(69).build(), Altar.BLOOD, false, false);
		check("quest", BOTH.toBuilder().questLockedAltars(ImmutableSet.of(Altar.BLOOD)).build(), Altar.BLOOD, false, false);
		check("the other of the two", BOTH.toBuilder().runecraftLevel(69).build(), Altar.AIR, true, true);
		check("no seconds with a talisman", BOTH.toBuilder().talismans(ImmutableSet.of(Altar.AIR)).build(), Altar.AIR, true, false);
	}

	@Test
	public void theOptimizerHasSettingsForItsBestAndForTheRest()
	{
		turn(OtherPlugins.OPTIMIZER, true);
		Snapshot one = BOTH.toBuilder().runecraftLevel(69).build();
		set(OtherPlugins.OPTIMIZER_GROUP, OtherPlugins.OTHER_RUNE, false);
		set(OtherPlugins.OPTIMIZER_GROUP, OtherPlugins.BEST_SECONDS, false);
		// Not known which of two is its best: nothing goes missing.
		check("either", BOTH, Altar.AIR, false, false);
		check("either", BOTH, Altar.BLOOD, false, false);
		check("the only one is the best", one, Altar.AIR, true, false);
		set(OtherPlugins.OPTIMIZER_GROUP, OtherPlugins.OTHER_SECONDS, false);
		set(OtherPlugins.OPTIMIZER_GROUP, OtherPlugins.BEST_RUNE, false);
		check("all off", BOTH, Altar.AIR, false, false);
		check("all off", one, Altar.AIR, false, false);
	}

	@Test
	public void withBothOnEitherIsEnough()
	{
		turn(OtherPlugins.HELPER, true);
		turn(OtherPlugins.OPTIMIZER, true);
		set(OtherPlugins.HELPER_GROUP, OtherPlugins.HELPER_RUNES, false);
		check("the runes of the one, the seconds of the other", BOTH, Altar.AIR, true, true);
	}
}
