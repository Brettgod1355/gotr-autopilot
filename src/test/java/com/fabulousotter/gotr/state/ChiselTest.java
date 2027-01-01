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
import org.junit.Test;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

public class ChiselTest
{
	private static boolean chisel(int carried)
	{
		Client client = mock(Client.class);
		Player player = mock(Player.class);
		when(player.getWorldLocation()).thenReturn(new WorldPoint(3612, 9492, 0));
		when(client.getLocalPlayer()).thenReturn(player);
		when(client.getGameState()).thenReturn(GameState.LOGGED_IN);
		when(client.getIntStack()).thenReturn(new int[1000]);
		ItemContainer inventory = mock(ItemContainer.class);
		when(inventory.getItems()).thenReturn(new Item[]{new Item(carried, 1)});
		when(client.getItemContainer(InventoryID.INV)).thenReturn(inventory);
		StateTracker tracker = new StateTracker(client, mock(ClientThread.class), mock(ItemManager.class), mock(ConfigManager.class), mock(GotrAutopilotConfig.class));
		tracker.tick();
		return tracker.snapshot().isChisel();
	}

	@Test
	public void theJewellersChiselCountsAsOne()
	{
		assertTrue(chisel(ItemID.CHISEL));
		assertTrue(chisel(ItemID.JEWELLERS_CHISEL));
		assertFalse(chisel(ItemID.ABYSSAL_PEARL));
	}
}
