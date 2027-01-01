package com.fabulousotter.gotr.panel;

import com.fabulousotter.gotr.GotrAutopilotConfig;
import com.fabulousotter.gotr.plan.Strategy;
import javax.swing.JComboBox;
import javax.swing.SwingUtilities;
import net.runelite.client.config.ConfigManager;
import net.runelite.client.events.ConfigChanged;
import net.runelite.client.events.ProfileChanged;
import net.runelite.client.ui.ClientToolbar;
import net.runelite.client.ui.NavigationButton;
import org.junit.Before;
import org.junit.Test;
import org.mockito.ArgumentCaptor;

import static org.junit.Assert.assertEquals;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

public class SidebarTest
{
	private final ClientToolbar toolbar = mock(ClientToolbar.class);
	private final ConfigManager configManager = mock(ConfigManager.class);
	private final GotrAutopilotConfig config = mock(GotrAutopilotConfig.class);
	private final Sidebar sidebar = new Sidebar(toolbar, configManager, config);

	@Before
	public void onMass()
	{
		when(config.strategy()).thenReturn(Strategy.MASS);
	}

	private NavigationButton shown()
	{
		ArgumentCaptor<NavigationButton> button = ArgumentCaptor.forClass(NavigationButton.class);
		verify(toolbar).addNavigation(button.capture());
		return button.getValue();
	}

	private static JComboBox<String> box(NavigationButton button)
	{
		return ((StrategyPicker) button.getPanel().getComponent(1)).box;
	}

	private static ConfigChanged changed(String group, String key)
	{
		ConfigChanged event = new ConfigChanged();
		event.setGroup(group);
		event.setKey(key);
		return event;
	}

	@Test
	public void theButtonComesAndGoesWithThePlugin()
	{
		sidebar.show();
		NavigationButton button = shown();
		sidebar.hide();
		verify(toolbar).removeNavigation(button);
	}

	@Test
	public void pickingAStrategySetsTheSetting()
	{
		sidebar.show();
		box(shown()).setSelectedItem("Solo");
		verify(configManager).setConfiguration(GotrAutopilotConfig.GROUP, "strategy", Strategy.SOLO);
	}

	@Test
	public void aStrategySetElsewhereShowsInThePanel() throws Exception
	{
		sidebar.show();
		JComboBox<String> box = box(shown());
		when(config.strategy()).thenReturn(Strategy.SOLO);
		sidebar.onConfigChanged(changed("another", "strategy"));
		sidebar.onConfigChanged(changed(GotrAutopilotConfig.GROUP, "another"));
		SwingUtilities.invokeAndWait(() -> { });
		assertEquals("Mass", box.getSelectedItem());
		sidebar.onConfigChanged(changed(GotrAutopilotConfig.GROUP, "strategy"));
		SwingUtilities.invokeAndWait(() -> { });
		assertEquals("Solo", box.getSelectedItem());
		when(config.strategy()).thenReturn(Strategy.GENERAL);
		sidebar.onProfileChanged(new ProfileChanged());
		SwingUtilities.invokeAndWait(() -> { });
		assertEquals("Team", box.getSelectedItem());
		verify(configManager, never()).setConfiguration(any(), any(), (Object) any());
	}

	@Test
	public void aChangeAsThePluginIsTurnedOffDoesNothing() throws Exception
	{
		sidebar.show();
		sidebar.onConfigChanged(changed(GotrAutopilotConfig.GROUP, "strategy"));
		sidebar.hide();
		sidebar.refresh();
		SwingUtilities.invokeAndWait(() -> { });
	}

	@Test
	public void theIconIsTheSizeRuneLiteDrawsItAt()
	{
		assertEquals(16, Sidebar.icon().getWidth());
		assertEquals(16, Sidebar.icon().getHeight());
	}
}
