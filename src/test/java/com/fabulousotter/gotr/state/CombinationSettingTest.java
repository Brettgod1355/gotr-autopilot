package com.fabulousotter.gotr.state;

import com.fabulousotter.gotr.GotrAutopilotConfig;
import net.runelite.api.Client;
import net.runelite.api.GameState;
import net.runelite.api.Item;
import net.runelite.api.ItemContainer;
import net.runelite.api.Player;
import net.runelite.api.coords.WorldPoint;
import net.runelite.api.gameval.InventoryID;
import net.runelite.api.gameval.ItemID;
import net.runelite.client.callback.ClientThread;
import net.runelite.client.config.ConfigManager;
import net.runelite.client.game.ItemManager;
import static org.junit.Assert.assertEquals;
import org.junit.Test;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

public class CombinationSettingTest
{
	private static Snapshot carryingAirRunes(boolean combinations)
	{
		Client client = mock(Client.class);
		Player player = mock(Player.class);
		when(player.getWorldLocation()).thenReturn(new WorldPoint(3612, 9492, 0));
		when(client.getLocalPlayer()).thenReturn(player);
		when(client.getGameState()).thenReturn(GameState.LOGGED_IN);
		when(client.getIntStack()).thenReturn(new int[1000]);
		ItemContainer inventory = mock(ItemContainer.class);
		when(inventory.getItems()).thenReturn(new Item[]{new Item(ItemID.AIRRUNE, 500), new Item(ItemID.LAWRUNE, 20)});
		when(client.getItemContainer(InventoryID.INV)).thenReturn(inventory);
		GotrAutopilotConfig config = mock(GotrAutopilotConfig.class);
		when(config.combinationRunes()).thenReturn(combinations);
		when(config.keepRunes()).thenReturn("");
		StateTracker tracker = new StateTracker(client, mock(ClientThread.class), mock(ItemManager.class), mock(ConfigManager.class), config);
		tracker.tick();
		return tracker.snapshot();
	}

	@Test
	public void turnedOffTheAirRunesAreDepositedLikeAnyOther()
	{
		Snapshot on = carryingAirRunes(true);
		assertEquals(500, on.getBaseRuneCount());
		assertEquals(1, on.getDepositableRunes());
		Snapshot off = carryingAirRunes(false);
		assertEquals(0, off.getBaseRuneCount());
		assertEquals(2, off.getDepositableRunes());
	}
}
