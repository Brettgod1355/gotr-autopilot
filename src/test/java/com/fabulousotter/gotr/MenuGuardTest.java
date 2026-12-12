package com.fabulousotter.gotr;

import com.fabulousotter.gotr.model.Altar;
import com.fabulousotter.gotr.plan.Instruction;
import com.fabulousotter.gotr.plan.Planner;
import com.fabulousotter.gotr.plan.PlannerSettings;
import com.fabulousotter.gotr.plan.Strategy;
import com.fabulousotter.gotr.state.GamePhase;
import com.fabulousotter.gotr.state.Location;
import com.fabulousotter.gotr.state.Snapshot;
import net.runelite.api.Client;
import net.runelite.api.Item;
import net.runelite.api.ItemContainer;
import net.runelite.api.Menu;
import net.runelite.api.MenuEntry;
import net.runelite.api.NPC;
import net.runelite.api.events.MenuEntryAdded;
import net.runelite.api.gameval.InventoryID;
import net.runelite.api.gameval.ItemID;
import net.runelite.api.gameval.NpcID;
import org.junit.Before;
import org.junit.Test;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyBoolean;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

public class MenuGuardTest
{
	private final Client client = mock(Client.class);
	private final Menu menu = mock(Menu.class);
	private final GotrAutopilotPlugin plugin = mock(GotrAutopilotPlugin.class);
	private final GotrAutopilotConfig config = mock(GotrAutopilotConfig.class);
	private final MenuGuard guard = new MenuGuard(client, plugin, config);

	@Before
	public void before()
	{
		when(client.getMenu()).thenReturn(menu);
		when(config.hidePowerUp()).thenReturn(true);
		when(config.guardCraftRune()).thenReturn(true);
	}

	private void carry(int... ids)
	{
		Item[] items = new Item[ids.length];
		for (int i = 0; i < ids.length; i++)
		{
			items[i] = new Item(ids[i], 1);
		}
		ItemContainer inventory = mock(ItemContainer.class);
		when(inventory.getItems()).thenReturn(items);
		when(client.getItemContainer(InventoryID.INV)).thenReturn(inventory);
	}

	private MenuEntry add(String option, int npcId, int identifier)
	{
		MenuEntry entry = mock(MenuEntry.class);
		when(entry.getOption()).thenReturn(option);
		when(entry.getIdentifier()).thenReturn(identifier);
		if (npcId >= 0)
		{
			NPC npc = mock(NPC.class);
			when(npc.getId()).thenReturn(npcId);
			when(entry.getNpc()).thenReturn(npc);
		}
		guard.onMenuEntryAdded(new MenuEntryAdded(entry));
		return entry;
	}

	private void at(Altar altar, Snapshot.SnapshotBuilder builder)
	{
		Snapshot s = builder.location(Location.ALTAR_ROOM).phase(GamePhase.ACTIVE).altarRoom(altar).runecraftLevel(85)
			.baseRune(Altar.AIR).baseRuneCount(500).bindingNecklaceWorn(true).necklaceCharges(9).lunarSpellbook(true).magicLevel(90).build();
		Instruction next = new Planner().plan(s, PlannerSettings.builder().strategy(Strategy.SOLO).combinationRunes(true).build());
		when(plugin.getSnapshot()).thenReturn(s);
		when(plugin.getInstruction()).thenReturn(next);
	}

	@Test
	public void powerUpGoesOnlyWithoutStones()
	{
		carry(ItemID.CHISEL);
		MenuEntry entry = add("Power-up", NpcID.GOTR_GREAT_GUARDIAN, 0);
		verify(menu).removeMenuEntry(entry);
	}

	@Test
	public void powerUpStaysWithStonesOrWithTheSettingOff()
	{
		carry(ItemID.CHISEL, ItemID.GOTR_GUARDIAN_STONE_POLYELEMENTAL);
		add("Power-up", NpcID.GOTR_GREAT_GUARDIAN, 0);
		carry(ItemID.CHISEL);
		add("Power-up", 1, 0);
		add("Examine", NpcID.GOTR_GREAT_GUARDIAN, 0);
		when(config.hidePowerUp()).thenReturn(false);
		add("Power-up", NpcID.GOTR_GREAT_GUARDIAN, 0);
		verify(menu, never()).removeMenuEntry(any());
	}

	@Test
	public void craftRuneMovesOnlyForACombinationHere()
	{
		at(Altar.FIRE, Snapshot.builder().essence(20));
		verify(add("Craft-rune", -1, Altar.FIRE.getAltarObjectId())).setDeprioritized(true);
		verify(add("Craft-rune", -1, Altar.EARTH.getAltarObjectId()), never()).setDeprioritized(anyBoolean());
		verify(add("Use", -1, Altar.FIRE.getAltarObjectId()), never()).setDeprioritized(anyBoolean());
		when(config.guardCraftRune()).thenReturn(false);
		verify(add("Craft-rune", -1, Altar.FIRE.getAltarObjectId()), never()).setDeprioritized(anyBoolean());
	}

	@Test
	public void chargingACellWithoutEssenceKeepsTheLeftClick()
	{
		at(Altar.FIRE, Snapshot.builder().unchargedCells(5));
		verify(add("Craft-rune", -1, Altar.FIRE.getAltarObjectId()), never()).setDeprioritized(anyBoolean());
	}

	@Test
	public void aCatalyticAltarKeepsTheLeftClick()
	{
		at(Altar.NATURE, Snapshot.builder().essence(20));
		verify(add("Craft-rune", -1, Altar.NATURE.getAltarObjectId()), never()).setDeprioritized(anyBoolean());
	}
}
