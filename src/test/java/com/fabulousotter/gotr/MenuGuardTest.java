package com.fabulousotter.gotr;

import com.fabulousotter.gotr.model.Altar;
import com.fabulousotter.gotr.model.CellTier;
import com.fabulousotter.gotr.plan.Instruction;
import com.fabulousotter.gotr.plan.Planner;
import com.fabulousotter.gotr.plan.PlannerSettings;
import com.fabulousotter.gotr.plan.Step;
import com.fabulousotter.gotr.plan.Strategy;
import com.fabulousotter.gotr.plan.Target;
import com.fabulousotter.gotr.state.GamePhase;
import com.fabulousotter.gotr.state.Location;
import com.fabulousotter.gotr.state.Snapshot;
import com.google.common.collect.ImmutableSet;
import net.runelite.api.Client;
import net.runelite.api.DynamicObject;
import net.runelite.api.GameObject;
import net.runelite.api.Item;
import net.runelite.api.ItemContainer;
import net.runelite.api.Menu;
import net.runelite.api.MenuAction;
import net.runelite.api.MenuEntry;
import net.runelite.api.NPC;
import net.runelite.api.coords.LocalPoint;
import net.runelite.api.events.MenuEntryAdded;
import net.runelite.api.events.MenuOptionClicked;
import net.runelite.api.gameval.InventoryID;
import net.runelite.api.gameval.ItemID;
import net.runelite.api.gameval.NpcID;
import net.runelite.api.gameval.ObjectID;
import org.junit.Before;
import org.junit.Test;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyBoolean;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.mockingDetails;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

public class MenuGuardTest
{
	private final Client client = mock(Client.class);
	private final Menu menu = mock(Menu.class);
	private final GotrAutopilotPlugin plugin = mock(GotrAutopilotPlugin.class);
	private final GotrAutopilotConfig config = mock(GotrAutopilotConfig.class);
	private final AltarHider hider = new AltarHider(config);
	private final MenuGuard guard = new MenuGuard(client, plugin, config, hider);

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
		return add(option, npcId, identifier, npcId >= 0 ? MenuAction.NPC_FIRST_OPTION : MenuAction.GAME_OBJECT_FIRST_OPTION);
	}

	private MenuEntry add(String option, int npcId, int identifier, MenuAction type)
	{
		MenuEntry entry = mock(MenuEntry.class);
		when(entry.getType()).thenReturn(type);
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
	public void onlyOpenAltarsAreEntered()
	{
		Snapshot game = Snapshot.builder().location(Location.TEMPLE).phase(GamePhase.ACTIVE).activeElemental(Altar.AIR).activeCatalytic(Altar.MIND).talismans(ImmutableSet.of(Altar.FIRE)).build();
		hider.tick(game);
		add("Enter", -1, ObjectID.GOTR_PORTAL_WATER);
		verify(menu, never()).removeMenuEntry(any());
		when(config.hideClosedAltars()).thenReturn(true);
		hider.tick(game);
		for (int open : new int[]{ObjectID.GOTR_PORTAL_AIR, ObjectID.GOTR_PORTAL_MIND, ObjectID.GOTR_PORTAL_FIRE, ObjectID.GOTR_WORKBENCH})
		{
			add("Enter", -1, open);
			assertFalse(hider.hides(open));
		}
		// The same number is something else on a widget or an NPC.
		add("Wield", -1, ObjectID.GOTR_PORTAL_WATER, MenuAction.CC_OP);
		verify(menu, never()).removeMenuEntry(any());
		MenuEntry enter = add("Enter", -1, ObjectID.GOTR_PORTAL_WATER);
		verify(menu).removeMenuEntry(enter);
		// Found in game: with Enter gone, this was the left click.
		MenuEntry toggle = add("Toggle-talisman", -1, ObjectID.GOTR_PORTAL_WATER, MenuAction.GAME_OBJECT_SECOND_OPTION);
		verify(menu).removeMenuEntry(toggle);
		MenuEntry examine = add("Examine", -1, ObjectID.GOTR_PORTAL_WATER, MenuAction.EXAMINE_OBJECT);
		verify(menu).removeMenuEntry(examine);
		// Drawn by the frame it goes; as part of the uploaded scene it stays, or it would not come back.
		GameObject guardian = mock(GameObject.class);
		when(guardian.getId()).thenReturn(ObjectID.GOTR_PORTAL_WATER);
		assertFalse(hider.hides(guardian));
		when(guardian.getRenderable()).thenReturn(mock(DynamicObject.class));
		assertTrue(hider.hides(guardian));
		// Known before the player is back from an altar.
		hider.tick(game.toBuilder().location(Location.ALTAR_ROOM).build());
		assertTrue(hider.hides(ObjectID.GOTR_PORTAL_WATER));
		assertFalse(hider.hides(ObjectID.GOTR_PORTAL_AIR));
		// The altars all stay open a while after the game.
		hider.tick(game.toBuilder().phase(GamePhase.CLOSING).build());
		assertFalse(hider.hides(ObjectID.GOTR_PORTAL_WATER));
	}

	private boolean taken(int table, MenuAction type)
	{
		MenuEntry entry = add("Take", -1, table, type);
		return mockingDetails(menu).getInvocations().stream().anyMatch(i -> i.getMethod().getName().equals("removeMenuEntry") && i.getArgument(0) == entry);
	}

	private void sentTo(Target target)
	{
		when(plugin.getInstruction()).thenReturn(Instruction.builder().step(Step.PRE_TAKE_CELLS).headline("").target(target).build());
	}

	private void nextIs(Target target)
	{
		when(plugin.getFollowUp()).thenReturn(Instruction.builder().step(Step.PRE_TAKE_CELLS).headline("").target(target).build());
	}

	@Test
	public void onlyTheOtherCellTableIsBlocked()
	{
		int weak = ObjectID.GOTR_WEAK_CELLS, uncharged = ObjectID.GOTR_UNCHARGED_CELLS;
		carry(ItemID.CHISEL);
		sentTo(Target.WEAK_CELL_TABLE);
		assertFalse("the setting is off", taken(uncharged, MenuAction.GAME_OBJECT_FIRST_OPTION));
		when(config.guardCellTables()).thenReturn(true);
		for (MenuAction type : new MenuAction[]{MenuAction.GAME_OBJECT_FIRST_OPTION, MenuAction.GAME_OBJECT_SECOND_OPTION, MenuAction.EXAMINE_OBJECT})
		{
			sentTo(Target.WEAK_CELL_TABLE);
			assertTrue(taken(uncharged, type));
			assertFalse(taken(weak, type));
			sentTo(Target.UNCHARGED_CELL_TABLE);
			assertTrue(taken(weak, type));
			assertFalse(taken(uncharged, type));
			// Sent to neither, both are there.
			sentTo(Target.WORKBENCH);
			assertFalse(taken(weak, type));
			assertFalse(taken(uncharged, type));
		}
		// Nothing else goes, nor the same number on a widget.
		sentTo(Target.WEAK_CELL_TABLE);
		assertFalse(taken(ObjectID.GOTR_WORKBENCH, MenuAction.GAME_OBJECT_FIRST_OPTION));
		assertFalse(taken(uncharged, MenuAction.CC_OP));
		// The weak cell taken, a moment before the plan knows.
		carry(ItemID.CHISEL, CellTier.WEAK.getCellItemId());
		assertFalse(taken(uncharged, MenuAction.GAME_OBJECT_FIRST_OPTION));
		when(plugin.getInstruction()).thenReturn(null);
		assertFalse(taken(uncharged, MenuAction.GAME_OBJECT_FIRST_OPTION));
	}

	@Test
	public void theCellTableOfTheNextStepCounts()
	{
		int weak = ObjectID.GOTR_WEAK_CELLS, uncharged = ObjectID.GOTR_UNCHARGED_CELLS;
		when(config.guardCellTables()).thenReturn(true);
		// The cell for the barrier is still in hand.
		carry(ItemID.CHISEL, CellTier.WEAK.getCellItemId());
		sentTo(Target.BARRIER);
		assertFalse("no next step known", taken(uncharged, MenuAction.GAME_OBJECT_FIRST_OPTION));
		nextIs(Target.WEAK_CELL_TABLE);
		assertTrue(taken(uncharged, MenuAction.GAME_OBJECT_FIRST_OPTION));
		assertFalse(taken(weak, MenuAction.GAME_OBJECT_FIRST_OPTION));
		nextIs(Target.UNCHARGED_CELL_TABLE);
		assertTrue(taken(weak, MenuAction.GAME_OBJECT_FIRST_OPTION));
		assertFalse(taken(uncharged, MenuAction.GAME_OBJECT_FIRST_OPTION));
		nextIs(Target.WORKBENCH);
		assertFalse(taken(weak, MenuAction.GAME_OBJECT_FIRST_OPTION));
		assertFalse(taken(uncharged, MenuAction.GAME_OBJECT_FIRST_OPTION));
		// The table the player is sent to now is never the blocked one.
		carry(ItemID.CHISEL);
		sentTo(Target.WEAK_CELL_TABLE);
		nextIs(Target.UNCHARGED_CELL_TABLE);
		assertFalse(taken(weak, MenuAction.GAME_OBJECT_FIRST_OPTION));
		assertTrue(taken(uncharged, MenuAction.GAME_OBJECT_FIRST_OPTION));
		when(config.guardCellTables()).thenReturn(false);
		assertFalse(taken(uncharged, MenuAction.GAME_OBJECT_FIRST_OPTION));
	}

	@Test
	public void theTreesOfTheFireAltarAreNotInTheWay()
	{
		when(config.hideFireTrees()).thenReturn(true);
		when(plugin.getSnapshot()).thenReturn(Snapshot.builder().location(Location.ALTAR_ROOM).altarRoom(Altar.FIRE).build());
		verify(add("Chop down", -1, 1282)).setDeprioritized(true);
		verify(add("Use", -1, 1282), never()).setDeprioritized(true);
		when(plugin.getSnapshot()).thenReturn(Snapshot.builder().location(Location.ALTAR_ROOM).altarRoom(Altar.EARTH).build());
		verify(add("Chop down", -1, 1282), never()).setDeprioritized(true);
		when(plugin.getSnapshot()).thenReturn(Snapshot.OUTSIDE);
		verify(add("Chop down", -1, 1282), never()).setDeprioritized(true);
		when(plugin.getSnapshot()).thenReturn(Snapshot.builder().location(Location.ALTAR_ROOM).altarRoom(Altar.FIRE).build());
		when(config.hideFireTrees()).thenReturn(false);
		verify(add("Chop down", -1, 1282), never()).setDeprioritized(true);
	}

	private boolean dropped(String option, int id)
	{
		MenuOptionClicked click = mock(MenuOptionClicked.class);
		when(click.getMenuOption()).thenReturn(option);
		when(click.getId()).thenReturn(id);
		guard.onMenuOptionClicked(click);
		return mockingDetails(click).getInvocations().stream().anyMatch(i -> i.getMethod().getName().equals("consume"));
	}

	@Test
	public void theEssencePileIsIgnoredOnlyWithoutAChargedCell()
	{
		// Recorded: the workbench clicked three times on the run, then the pile that had slid under the mouse.
		when(config.ignoreEssencePile()).thenReturn(true);
		assertFalse("the inventory is not known yet", dropped("Assemble", ObjectID.GOTR_GUARDIAN_SPAWN_EAST));
		carry(ItemID.CHISEL, ItemID.GOTR_CELL_UNCHARGED);
		assertTrue(dropped("Assemble", ObjectID.GOTR_GUARDIAN_SPAWN_EAST));
		assertTrue(dropped("Assemble", ObjectID.GOTR_GUARDIAN_SPAWN_WEST));
		assertFalse(dropped("Work-at", ObjectID.GOTR_WORKBENCH));
		assertFalse(dropped("Examine", ObjectID.GOTR_GUARDIAN_SPAWN_EAST));
		for (CellTier tier : CellTier.values())
		{
			carry(ItemID.CHISEL, tier.getCellItemId());
			assertFalse(tier.name(), dropped("Assemble", ObjectID.GOTR_GUARDIAN_SPAWN_EAST));
		}
		carry(ItemID.CHISEL);
		when(config.ignoreEssencePile()).thenReturn(false);
		assertFalse(dropped("Assemble", ObjectID.GOTR_GUARDIAN_SPAWN_EAST));
	}

	@Test
	public void standingStillAClickGoesThroughTheEssencePile()
	{
		// Recorded, 1:45: up the rubble and five clicks on the pile in front of the workbench, each dropped, with the player standing there.
		when(config.ignoreEssencePile()).thenReturn(true);
		add("Assemble", -1, ObjectID.GOTR_GUARDIAN_SPAWN_EAST);
		carry(ItemID.CHISEL, ItemID.GOTR_CELL_UNCHARGED);
		when(client.getLocalDestinationLocation()).thenReturn(new LocalPoint(6400, 6400, -1));
		add("Assemble", -1, ObjectID.GOTR_GUARDIAN_SPAWN_EAST);
		when(client.getLocalDestinationLocation()).thenReturn(null);
		add("Work-at", -1, ObjectID.GOTR_WORKBENCH);
		carry(ItemID.CHISEL, CellTier.WEAK.getCellItemId());
		add("Assemble", -1, ObjectID.GOTR_GUARDIAN_SPAWN_EAST);
		carry(ItemID.CHISEL);
		when(config.ignoreEssencePile()).thenReturn(false);
		add("Assemble", -1, ObjectID.GOTR_GUARDIAN_SPAWN_EAST);
		verify(menu, never()).removeMenuEntry(any());
		when(config.ignoreEssencePile()).thenReturn(true);
		for (int pile : new int[]{ObjectID.GOTR_GUARDIAN_SPAWN_EAST, ObjectID.GOTR_GUARDIAN_SPAWN_WEST})
		{
			MenuEntry entry = add("Assemble", -1, pile);
			verify(menu).removeMenuEntry(entry);
		}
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
