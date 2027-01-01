package com.fabulousotter.gotr.panel;

import com.fabulousotter.gotr.GotrAutopilotConfig;
import com.fabulousotter.gotr.GotrAutopilotPlugin;
import com.fabulousotter.gotr.history.GameRecorder;
import com.fabulousotter.gotr.history.GameStore;
import com.fabulousotter.gotr.plan.Strategy;
import javax.swing.JComboBox;
import javax.swing.SwingUtilities;
import net.runelite.api.Client;
import net.runelite.api.GameState;
import net.runelite.api.events.GameStateChanged;
import net.runelite.api.events.GameTick;
import net.runelite.client.callback.ClientThread;
import net.runelite.client.config.ConfigManager;
import net.runelite.client.events.ConfigChanged;
import net.runelite.client.events.ProfileChanged;
import net.runelite.client.ui.ClientToolbar;
import net.runelite.client.ui.NavigationButton;
import org.junit.Before;
import org.junit.Test;
import org.mockito.ArgumentCaptor;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

public class SidebarTest
{
	private final GotrAutopilotPlugin plugin = mock(GotrAutopilotPlugin.class);
	private final ClientToolbar toolbar = mock(ClientToolbar.class);
	private final ConfigManager configManager = mock(ConfigManager.class);
	private final GotrAutopilotConfig config = mock(GotrAutopilotConfig.class);
	private final Client client = mock(Client.class);
	private final ClientThread clientThread = mock(ClientThread.class);
	private final GameRecorder recorder = mock(GameRecorder.class);
	private final GameStore store = mock(GameStore.class);
	private final Sidebar sidebar = new Sidebar(plugin, toolbar, configManager, config, client, clientThread, recorder, store);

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
		return ((SidePanel) button.getPanel()).strategyPicker.box;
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

	private static GameStateChanged state(GameState state)
	{
		GameStateChanged event = new GameStateChanged();
		event.setGameState(state);
		return event;
	}

	@Test
	public void nothingIsWorkedOutForAPanelNobodySees()
	{
		sidebar.onGameTick(new GameTick());
		sidebar.show();
		assertFalse(sidebar.isOpen());
		sidebar.onGameTick(new GameTick());
		verify(plugin, never()).getInstruction();
	}

	@Test
	public void theStepIsGoneOnceLoggedOut() throws Exception
	{
		sidebar.show();
		NowTab now = ((SidePanel) shown().getPanel()).now;
		for (GameState state : new GameState[]{GameState.LOGIN_SCREEN, GameState.HOPPING})
		{
			now.step.headline.setText("Enter the portal");
			sidebar.onGameStateChanged(state(GameState.LOADING));
			SwingUtilities.invokeAndWait(() -> { });
			assertEquals("Enter the portal", now.step.headline.getText());
			sidebar.onGameStateChanged(state(state));
			SwingUtilities.invokeAndWait(() -> { });
			assertEquals("Your steps show here at the Guardians of the Rift", now.step.headline.getText());
		}
	}
}
