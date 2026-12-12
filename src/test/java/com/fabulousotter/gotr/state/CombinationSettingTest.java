package com.fabulousotter.gotr.state;

import com.fabulousotter.gotr.GotrAutopilotConfig;
import net.runelite.api.Client;
import net.runelite.api.GameState;
import net.runelite.api.Item;
import net.runelite.api.ItemComposition;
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
	private static Snapshot carryingAirRunes(boolean combinations, boolean necklace)
	{
		Client client = mock(Client.class);
		Player player = mock(Player.class);
		when(player.getWorldLocation()).thenReturn(new WorldPoint(3612, 9492, 0));
		when(client.getLocalPlayer()).thenReturn(player);
		when(client.getGameState()).thenReturn(GameState.LOGGED_IN);
		when(client.getIntStack()).thenReturn(new int[1000]);
		ItemContainer inventory = mock(ItemContainer.class);
		when(inventory.getItems()).thenReturn(necklace
			? new Item[]{new Item(ItemID.AIRRUNE, 500), new Item(ItemID.LAWRUNE, 20), new Item(ItemID.MAGIC_EMERALD_NECKLACE, 1)}
			: new Item[]{new Item(ItemID.AIRRUNE, 500), new Item(ItemID.LAWRUNE, 20)});
		when(client.getItemContainer(InventoryID.INV)).thenReturn(inventory);
		GotrAutopilotConfig config = mock(GotrAutopilotConfig.class);
		when(config.combinationRunes()).thenReturn(combinations);
		when(config.keepRunes()).thenReturn("");
		ItemManager items = mock(ItemManager.class);
		ItemComposition plain = mock(ItemComposition.class);
		when(plain.getName()).thenReturn("Binding necklace");
		when(items.getItemComposition(ItemID.MAGIC_EMERALD_NECKLACE)).thenReturn(plain);
		StateTracker tracker = new StateTracker(client, mock(ClientThread.class), items, mock(ConfigManager.class), config);
		tracker.tick();
		return tracker.snapshot();
	}

	@Test
	public void turnedOffTheAirRunesAreDepositedLikeAnyOther()
	{
		Snapshot on = carryingAirRunes(true, true);
		assertEquals(500, on.getBaseRuneCount());
		assertEquals(1, on.getDepositableRunes());
		Snapshot off = carryingAirRunes(false, true);
		assertEquals(0, off.getBaseRuneCount());
		assertEquals(2, off.getDepositableRunes());
	}

	@Test
	public void withoutANecklaceTheyAreTooAsThereIsNothingToKeepThemFor()
	{
		// Recorded: a load of air runes taken to the pool after every trip, and never a word of it in the advice.
		Snapshot none = carryingAirRunes(true, false);
		assertEquals(0, none.getBaseRuneCount());
		assertEquals(2, none.getDepositableRunes());
	}
}
