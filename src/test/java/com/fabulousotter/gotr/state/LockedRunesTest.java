package com.fabulousotter.gotr.state;

import com.fabulousotter.gotr.GotrAutopilotConfig;
import com.google.common.collect.ImmutableList;
import com.google.common.collect.ImmutableMap;
import net.runelite.api.Client;
import net.runelite.api.GameState;
import net.runelite.api.Item;
import net.runelite.api.ItemContainer;
import net.runelite.api.Player;
import net.runelite.api.coords.WorldPoint;
import net.runelite.api.gameval.InventoryID;
import net.runelite.api.gameval.ItemID;
import net.runelite.api.gameval.VarPlayerID;
import net.runelite.client.callback.ClientThread;
import net.runelite.client.config.ConfigManager;
import net.runelite.client.game.ItemManager;
import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;
import org.junit.Test;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

public class LockedRunesTest
{
	// As recorded: air in the third slot, fire in the fifth, earth in the sixth. Bit 31 is the "show the option" setting.
	private static Snapshot carrying(String keep, int lockedSlots)
	{
		Client client = mock(Client.class);
		Player player = mock(Player.class);
		when(player.getWorldLocation()).thenReturn(new WorldPoint(3612, 9492, 0));
		when(client.getLocalPlayer()).thenReturn(player);
		when(client.getGameState()).thenReturn(GameState.LOGGED_IN);
		when(client.getIntStack()).thenReturn(new int[1000]);
		when(client.getVarpValue(VarPlayerID.BANK_LOCKED_SLOTS)).thenReturn(lockedSlots | 1 << 31);
		ItemContainer inventory = mock(ItemContainer.class);
		when(inventory.getItems()).thenReturn(new Item[]{new Item(ItemID.RCU_POUCH_SMALL, 1), new Item(ItemID.RCU_POUCH_MEDIUM, 1),
			new Item(ItemID.AIRRUNE, 1079545), new Item(ItemID.CHISEL, 1), new Item(ItemID.FIRERUNE, 1039446), new Item(ItemID.EARTHRUNE, 101887)});
		when(client.getItemContainer(InventoryID.INV)).thenReturn(inventory);
		GotrAutopilotConfig config = mock(GotrAutopilotConfig.class);
		when(config.combinationRunes()).thenReturn(true);
		when(config.keepRunes()).thenReturn(keep);
		StateTracker tracker = new StateTracker(client, mock(ClientThread.class), mock(ItemManager.class), mock(ConfigManager.class), config);
		tracker.tick();
		return tracker.snapshot();
	}

	@Test
	public void runesToKeepAreLockedFirst()
	{
		Snapshot s = carrying("air", 0);
		assertEquals(ImmutableMap.of(ItemID.AIRRUNE, "air"), s.getRunesToLock());
		assertEquals(ImmutableList.of("fire", "earth"), s.getRunesToDeposit());
		assertTrue(s.getLockedRunes().isEmpty());
	}

	@Test
	public void lockedRunesNeedNoListing()
	{
		Snapshot s = carrying("", 1 << 2 | 1 << 4);
		assertEquals(ImmutableList.of("air", "fire"), s.getLockedRunes());
		assertEquals(ImmutableList.of("earth"), s.getRunesToDeposit());
		assertEquals(1, s.getDepositableRunes());
		assertTrue(s.getRunesToLock().isEmpty());
		Snapshot all = carrying("Air runes, fire; earth", 1 << 2 | 1 << 4 | 1 << 5);
		assertEquals(0, all.getDepositableRunes());
		assertTrue(all.getRunesToLock().isEmpty());
	}

	@Test
	public void anotherSlotLockedDoesNotKeepTheRune()
	{
		Snapshot s = carrying("air", 1 << 3);
		assertEquals(ImmutableMap.of(ItemID.AIRRUNE, "air"), s.getRunesToLock());
	}
}
