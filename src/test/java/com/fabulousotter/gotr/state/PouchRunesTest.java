package com.fabulousotter.gotr.state;

import com.fabulousotter.gotr.GotrAutopilotConfig;
import com.fabulousotter.gotr.plan.PouchRepair;
import com.google.common.collect.ImmutableList;
import net.runelite.api.Client;
import net.runelite.api.EnumComposition;
import net.runelite.api.EnumID;
import net.runelite.api.GameObject;
import net.runelite.api.GameState;
import net.runelite.api.Item;
import net.runelite.api.ItemComposition;
import net.runelite.api.ItemContainer;
import net.runelite.api.Player;
import net.runelite.api.Skill;
import net.runelite.api.coords.WorldPoint;
import net.runelite.api.events.GameObjectSpawned;
import net.runelite.api.events.ItemContainerChanged;
import net.runelite.api.gameval.InventoryID;
import net.runelite.api.gameval.ItemID;
import net.runelite.api.gameval.ObjectID;
import net.runelite.api.gameval.VarbitID;
import net.runelite.client.callback.ClientThread;
import net.runelite.client.config.ConfigManager;
import net.runelite.client.game.ItemManager;
import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;
import org.junit.Before;
import org.junit.Test;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

public class PouchRunesTest
{
	private static final WorldPoint TEMPLE = new WorldPoint(3612, 9492, 0), LOBBY = new WorldPoint(3615, 9478, 0);
	private final Client client = mock(Client.class);
	private final Player player = mock(Player.class);
	private final ItemManager names = mock(ItemManager.class);
	private final GotrAutopilotConfig config = mock(GotrAutopilotConfig.class);
	private final StateTracker tracker = new StateTracker(client, mock(ClientThread.class), names, mock(ConfigManager.class), config);

	@Before
	public void inTheTemple()
	{
		when(client.getLocalPlayer()).thenReturn(player);
		when(client.getGameState()).thenReturn(GameState.LOGGED_IN);
		when(client.getBoostedSkillLevel(Skill.RUNECRAFT)).thenReturn(67);
		when(client.getIntStack()).thenReturn(new int[1000]);
		ItemComposition unnamed = mock(ItemComposition.class);
		when(names.getItemComposition(anyInt())).thenReturn(unnamed);
		GameObject barrier = mock(GameObject.class);
		when(barrier.getId()).thenReturn(ObjectID.GOTR_BARRIER);
		when(barrier.getWorldLocation()).thenReturn(new WorldPoint(3615, 9482, 0));
		GameObjectSpawned spawned = new GameObjectSpawned();
		spawned.setGameObject(barrier);
		tracker.onGameObjectSpawned(spawned);
		EnumComposition types = mock(EnumComposition.class);
		when(types.getIntValue(1)).thenReturn(ItemID.AIRRUNE);
		when(types.getIntValue(11)).thenReturn(ItemID.COSMICRUNE);
		when(types.getIntValue(14)).thenReturn(ItemID.ASTRALRUNE);
		when(client.getEnum(EnumID.RUNEPOUCH_RUNE)).thenReturn(types);
	}

	private Snapshot at(WorldPoint where, int... items)
	{
		when(player.getWorldLocation()).thenReturn(where);
		ItemContainer inventory = mock(ItemContainer.class);
		Item[] slots = new Item[items.length / 2];
		for (int i = 0; i < slots.length; i++)
		{
			slots[i] = new Item(items[2 * i], items[2 * i + 1]);
		}
		when(inventory.getItems()).thenReturn(slots);
		when(client.getItemContainer(InventoryID.INV)).thenReturn(inventory);
		tracker.tick();
		return tracker.snapshot();
	}

	private void pouch(int slotType, int type, int slotQuantity, int quantity)
	{
		when(client.getVarbitValue(slotType)).thenReturn(type);
		when(client.getVarbitValue(slotQuantity)).thenReturn(quantity);
	}

	@Test
	public void theRunesOfTheSpellAreCounted()
	{
		assertFalse(at(TEMPLE, ItemID.BH_RUNE_POUCH, 1).isContactRunes());
		pouch(VarbitID.RUNE_POUCH_TYPE_1, 1, VarbitID.RUNE_POUCH_QUANTITY_1, 1);
		pouch(VarbitID.RUNE_POUCH_TYPE_2, 11, VarbitID.RUNE_POUCH_QUANTITY_2, 5);
		pouch(VarbitID.RUNE_POUCH_TYPE_4, 14, VarbitID.RUNE_POUCH_QUANTITY_4, 5);
		assertFalse("one air rune is too few", at(TEMPLE, ItemID.BH_RUNE_POUCH, 1).isContactRunes());
		assertTrue("another carried", at(TEMPLE, ItemID.BH_RUNE_POUCH, 1, ItemID.AIRRUNE, 1).isContactRunes());
		assertFalse("the rune pouch is in the bank", at(TEMPLE, ItemID.AIRRUNE, 1).isContactRunes());
		pouch(VarbitID.RUNE_POUCH_TYPE_1, 1, VarbitID.RUNE_POUCH_QUANTITY_1, 2);
		assertTrue(at(TEMPLE, ItemID.DIVINE_RUNE_POUCH, 1).isContactRunes());
	}

	@Test
	public void aStaffGivesTheAir()
	{
		pouch(VarbitID.RUNE_POUCH_TYPE_2, 11, VarbitID.RUNE_POUCH_QUANTITY_2, 5);
		pouch(VarbitID.RUNE_POUCH_TYPE_3, 14, VarbitID.RUNE_POUCH_QUANTITY_3, 5);
		assertFalse(at(TEMPLE, ItemID.BH_RUNE_POUCH, 1).isContactRunes());
		ItemContainer worn = mock(ItemContainer.class);
		when(worn.getItems()).thenReturn(new Item[]{new Item(ItemID.MIST_BATTLESTAFF, 1)});
		tracker.onItemContainerChanged(new ItemContainerChanged(InventoryID.WORN, worn));
		assertTrue(at(TEMPLE, ItemID.BH_RUNE_POUCH, 1).isContactRunes());
	}

	@Test
	public void whoeverComesBackWithoutAPearlIsNotSentAgain()
	{
		int broken = ItemID.RCU_POUCH_COLOSSAL_DEGRADE;
		assertFalse(at(TEMPLE, broken, 1).isNoPearlToFetch());
		Snapshot out = at(LOBBY, broken, 1);
		assertEquals(Location.LOBBY, out.getLocation());
		assertFalse(out.isNoPearlToFetch());
		assertTrue(at(TEMPLE, broken, 1).isNoPearlToFetch());
		Snapshot pearl = at(TEMPLE, broken, 1, ItemID.ABYSSAL_PEARL, 3);
		assertTrue(pearl.isAbyssalPearl());
		assertFalse(pearl.isNoPearlToFetch());
		at(TEMPLE, ItemID.RCU_POUCH_COLOSSAL, 1);
		assertFalse(at(TEMPLE, broken, 1).isNoPearlToFetch());
	}

	@Test
	public void beingOutWithAPouchNearlyWornCountsOnceAndOnceMoreWhenItIsWorn()
	{
		int pouch = ItemID.RCU_POUCH_COLOSSAL;
		when(client.getVarbitValue(VarbitID.RCU_POUCH_DEGRADATION_COLOSSAL)).thenReturn(300);
		assertEquals(ImmutableList.of("colossal"), at(TEMPLE, pouch, 1).getPouchesWearing());
		for (PouchRepair chosen : PouchRepair.values())
		{
			when(config.pouchRepair()).thenReturn(chosen);
			at(LOBBY, pouch, 1);
			assertTrue(chosen.toString(), at(TEMPLE, pouch, 1).isNoPearlToFetch());
			// Once it is worn the trip is asked for again.
			assertFalse(at(TEMPLE, ItemID.RCU_POUCH_COLOSSAL_DEGRADE, 1).isNoPearlToFetch());
			at(LOBBY, ItemID.RCU_POUCH_COLOSSAL_DEGRADE, 1);
			assertTrue(at(TEMPLE, ItemID.RCU_POUCH_COLOSSAL_DEGRADE, 1).isNoPearlToFetch());
			// A pearl ends it, but not for whoever wants the spell alone: that went out and in again without end.
			at(LOBBY, pouch, 1);
			at(TEMPLE, pouch, 1);
			assertEquals(chosen.toString(), chosen == PouchRepair.ASTRAL_CONTACT, at(TEMPLE, pouch, 1, ItemID.ABYSSAL_PEARL, 1).isNoPearlToFetch());
		}
	}

	@Test
	public void aPearlHandedOverIsNotedUntilThePlayerIsOut()
	{
		int pouch = ItemID.RCU_POUCH_COLOSSAL;
		assertFalse(at(LOBBY, pouch, 1, ItemID.ABYSSAL_PEARL, 1).isPearlSpent());
		Snapshot in = at(TEMPLE, pouch, 1, ItemID.ABYSSAL_PEARL, 1);
		assertEquals(1, in.getAbyssalPearls());
		assertFalse(in.isPearlSpent());
		assertTrue(at(TEMPLE, pouch, 1).isPearlSpent());
		assertTrue(at(TEMPLE, pouch, 1).isPearlSpent());
		assertFalse(at(LOBBY, pouch, 1).isPearlSpent());
		assertFalse(at(TEMPLE, pouch, 1).isPearlSpent());
	}
}
