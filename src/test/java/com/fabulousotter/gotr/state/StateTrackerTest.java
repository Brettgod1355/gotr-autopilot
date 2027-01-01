/*
 * Copyright (c) 2026, FabulousOtter
 * Copyright (c) 2026, Brettgod1355 <github.com/Brettgod1355>
 * All rights reserved.
 *
 * Redistribution and use in source and binary forms, with or without
 * modification, are permitted provided that the following conditions are met:
 *
 * 1. Redistributions of source code must retain the above copyright notice, this
 *    list of conditions and the following disclaimer.
 * 2. Redistributions in binary form must reproduce the above copyright notice,
 *    this list of conditions and the following disclaimer in the documentation
 *    and/or other materials provided with the distribution.
 *
 * THIS SOFTWARE IS PROVIDED BY THE COPYRIGHT HOLDERS AND CONTRIBUTORS "AS IS" AND
 * ANY EXPRESS OR IMPLIED WARRANTIES, INCLUDING, BUT NOT LIMITED TO, THE IMPLIED
 * WARRANTIES OF MERCHANTABILITY AND FITNESS FOR A PARTICULAR PURPOSE ARE
 * DISCLAIMED. IN NO EVENT SHALL THE COPYRIGHT OWNER OR CONTRIBUTORS BE LIABLE FOR
 * ANY DIRECT, INDIRECT, INCIDENTAL, SPECIAL, EXEMPLARY, OR CONSEQUENTIAL DAMAGES
 * (INCLUDING, BUT NOT LIMITED TO, PROCUREMENT OF SUBSTITUTE GOODS OR SERVICES;
 * LOSS OF USE, DATA, OR PROFITS; OR BUSINESS INTERRUPTION) HOWEVER CAUSED AND
 * ON ANY THEORY OF LIABILITY, WHETHER IN CONTRACT, STRICT LIABILITY, OR TORT
 * (INCLUDING NEGLIGENCE OR OTHERWISE) ARISING IN ANY WAY OUT OF THE USE OF THIS
 * SOFTWARE, EVEN IF ADVISED OF THE POSSIBILITY OF SUCH DAMAGE.
 */
package com.fabulousotter.gotr.state;

import com.fabulousotter.gotr.GotrAutopilotConfig;
import com.fabulousotter.gotr.model.Alignment;
import com.fabulousotter.gotr.model.Altar;
import java.util.Collections;
import net.runelite.api.Animation;
import net.runelite.api.ChatMessageType;
import net.runelite.api.Client;
import net.runelite.api.DynamicObject;
import net.runelite.api.GameObject;
import net.runelite.api.GameState;
import net.runelite.api.GroundObject;
import net.runelite.api.Item;
import net.runelite.api.ItemComposition;
import net.runelite.api.ItemContainer;
import net.runelite.api.Player;
import net.runelite.api.ScriptEvent;
import net.runelite.api.Tile;
import net.runelite.api.WorldView;
import net.runelite.api.coords.WorldPoint;
import net.runelite.api.events.ChatMessage;
import net.runelite.api.events.GameObjectSpawned;
import net.runelite.api.events.GroundObjectDespawned;
import net.runelite.api.events.GroundObjectSpawned;
import net.runelite.api.events.ItemContainerChanged;
import net.runelite.api.events.ScriptPreFired;
import net.runelite.api.gameval.InventoryID;
import net.runelite.api.gameval.ItemID;
import net.runelite.api.gameval.AnimationID;
import net.runelite.api.gameval.ObjectID;
import net.runelite.client.callback.ClientThread;
import net.runelite.client.config.ConfigManager;
import net.runelite.client.game.ItemManager;
import org.junit.Before;
import org.junit.Test;
import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotEquals;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertSame;
import static org.junit.Assert.assertTrue;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.Mockito.RETURNS_DEEP_STUBS;
import static org.mockito.Mockito.clearInvocations;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

public class StateTrackerTest
{
	private final Client client = mock(Client.class);
	private final Player player = mock(Player.class);
	private final ItemManager items = mock(ItemManager.class);
	private final ConfigManager configManager = mock(ConfigManager.class);
	private final StateTracker tracker = new StateTracker(client, mock(ClientThread.class), items, configManager, mock(GotrAutopilotConfig.class));
	private static final WorldPoint INSIDE = new WorldPoint(3615, 9490, 0);
	private static final WorldPoint ELSEWHERE = new WorldPoint(3200, 3200, 0);

	@Before
	public void setUp()
	{
		when(client.getGameState()).thenReturn(GameState.LOGGED_IN);
		when(client.getLocalPlayer()).thenReturn(player);
		when(player.getWorldLocation()).thenReturn(new WorldPoint(3200, 3200, 0));
		when(player.getAnimation()).thenReturn(-1);
		when(client.getIntStack()).thenReturn(new int[]{2});
	}

	@Test
	public void outsideGotrSkipsInventoryAndQuestPolling()
	{
		tracker.tick();
		assertSame(Snapshot.OUTSIDE, tracker.snapshot());
		verify(client, never()).getItemContainer(anyInt());
		verify(client, never()).getIntStack();
		verify(client, never()).getVarbitValue(anyInt());
		verifyNoInteractions(items);
	}

	@Test
	public void unrelatedSceneryDoesNotLoadDefinitions()
	{
		GameObject object = mock(GameObject.class);
		when(object.getId()).thenReturn(ObjectID.REDWOODTREE_L);
		when(object.getWorldLocation()).thenReturn(new WorldPoint(3200, 3200, 0));
		GameObjectSpawned event = new GameObjectSpawned();
		event.setGameObject(object);
		tracker.onGameObjectSpawned(event);
		verify(client, never()).getObjectDefinition(anyInt());
		assertTrue(tracker.getShortcuts().isEmpty());
	}

	@Test
	public void groundShortcutDespawnRemovesTransportSource()
	{
		GroundObject object = mock(GroundObject.class);
		when(object.getId()).thenReturn(ObjectID.GOTR_AGILITY_SHORTCUT_BOTTOM);
		GroundObjectSpawned spawn = new GroundObjectSpawned();
		spawn.setGroundObject(object);
		tracker.onGroundObjectSpawned(spawn);
		assertEquals(1, tracker.getShortcuts().size());
		int version = tracker.getSceneVersion();
		GroundObjectDespawned despawn = new GroundObjectDespawned();
		despawn.setGroundObject(object);
		tracker.onGroundObjectDespawned(despawn);
		assertTrue(tracker.getShortcuts().isEmpty());
		assertTrue(tracker.getSceneVersion() > version);
		verify(client, never()).getObjectDefinition(anyInt());
	}

	private void chat(int tick, String text)
	{
		when(client.getTickCount()).thenReturn(tick);
		ChatMessage message = mock(ChatMessage.class);
		when(message.getType()).thenReturn(ChatMessageType.GAMEMESSAGE);
		when(message.getMessage()).thenReturn(text);
		tracker.onChatMessage(message);
	}

	private Snapshot hud(int tick, int ticksToAltars)
	{
		return hud(tick, ticksToAltars, 100);
	}

	private Snapshot hud(int tick, int ticksToAltars, int power)
	{
		return hud(tick, ticksToAltars, power, 10);
	}

	private Snapshot hud(int tick, int ticksToAltars, int power, int guardians)
	{
		when(client.getTickCount()).thenReturn(tick);
		ScriptEvent script = mock(ScriptEvent.class);
		when(script.getArguments()).thenReturn(new Object[]{5980, 0, 0, power, 1000, 0, 4, 2, guardians, 10, ticksToAltars, -1});
		ScriptPreFired event = new ScriptPreFired(5980);
		event.setScriptEvent(script);
		tracker.onScriptPreFired(event);
		tracker.tick();
		return tracker.snapshot();
	}

	@Test
	public void theAltarCountdownRunsBetweenTicks()
	{
		assertEquals("", tracker.altarCountdown());
		assertEquals("19.8", StateTracker.tenths(33, 0));
		assertEquals("19.5", StateTracker.tenths(33, 250));
		assertEquals("19.2", StateTracker.tenths(32, 0));
		assertEquals("19.2", StateTracker.tenths(33, 900));
		assertEquals("0.0", StateTracker.tenths(-2, 100));
	}

	private Snapshot at(int tick)
	{
		when(client.getTickCount()).thenReturn(tick);
		tracker.tick();
		return tracker.snapshot();
	}

	@Test
	public void aCountdownLeftOnAnEmptyWorldStartsOver()
	{
		// Recorded, alone on a world: in, out again before the start, and back in two minutes later. A game was taken to be
		// on from then, so that nothing was said of the cells, the barriers and the guardian to set up before it.
		when(player.getWorldLocation()).thenReturn(new WorldPoint(3615, 9490, 0));
		chat(41, "The rift will become active in 30 seconds.");
		assertEquals(GamePhase.COUNTDOWN, at(45).getPhase());
		for (int tick = 46; tick < 160; tick++)
		{
			assertNotEquals("tick " + tick, GamePhase.ACTIVE, at(tick).getPhase());
		}
		chat(162, "The rift will become active in 30 seconds.");
		Snapshot back = at(163);
		assertEquals(GamePhase.COUNTDOWN, back.getPhase());
		assertEquals(29, back.getSecondsToStart(), 1);
		assertEquals(-1, back.getSecondsSinceStart());
		// Also where a game was thought to be on.
		chat(212, "The rift becomes active!");
		assertEquals(GamePhase.ACTIVE, at(213).getPhase());
		chat(260, "The rift will become active in 30 seconds.");
		assertEquals(GamePhase.COUNTDOWN, at(261).getPhase());
		assertEquals(-1, at(262).getSecondsSinceStart());
	}

	@Test
	public void theNextCountdownForgetsThePortalsOfAGameThatEnded()
	{
		// Recorded: a second game in the same session, after a win. The portals of the first counted for the countdown of the
		// second, so the setup was taken to be past its opening, and no second weak cell went on the new barrier.
		when(player.getWorldLocation()).thenReturn(new WorldPoint(3615, 9490, 0));
		chat(100, "The rift becomes active!");
		when(client.getTickCount()).thenReturn(300);
		ScriptEvent script = mock(ScriptEvent.class);
		when(script.getArguments()).thenReturn(new Object[]{5980, 0, 0, 400, 1000, 1, 4, 2, 10, 10, 20, 30});
		ScriptPreFired event = new ScriptPreFired(5980);
		event.setScriptEvent(script);
		tracker.onScriptPreFired(event);
		tracker.tick();
		assertTrue(tracker.snapshot().isAnyPortalThisGame());
		chat(1100, "The Portal Guardians will keep their rifts open for another 30 seconds.");
		assertEquals(GamePhase.ENDED, at(1200).getPhase());
		chat(1300, "The rift will become active in 30 seconds.");
		Snapshot next = at(1301);
		assertEquals(GamePhase.COUNTDOWN, next.getPhase());
		assertFalse(next.isAnyPortalThisGame());
		assertFalse(next.isAltarVisitedThisGame());
	}

	@Test
	public void aCapeOrARedwoodLanternKeepsThePouchesFromWearing()
	{
		// Reported: the worn-pouch warning came up with pouches that cannot wear.
		for (String name : new String[]{"runecraft cape", "runecraft cape(t)", "max cape", "infernal max cape", "masori assembler max cape (l)", "abyssal lantern (redwood logs)"})
		{
			assertTrue(name, StateTracker.keepsPouches(name));
		}
		for (String name : new String[]{"runecraft hood", "max hood", "abyssal lantern (magic logs)", "abyssal lantern", "fire cape", "rune pickaxe"})
		{
			assertFalse(name, StateTracker.keepsPouches(name));
		}
	}

	@Test
	public void aDefeatIsRememberedUntilTheNextGame()
	{
		when(player.getWorldLocation()).thenReturn(new WorldPoint(3615, 9490, 0));
		chat(100, "The rift becomes active!");
		assertFalse(at(101).isGameLost());
		chat(900, "<col=ef1020>The Great Guardian was defeated!</col>");
		chat(900, "The Portal Guardians will keep their rifts open for another 30 seconds.");
		Snapshot lost = at(901);
		assertTrue(lost.isGameLost());
		assertEquals(GamePhase.CLOSING, lost.getPhase());
		chat(1100, "The rift becomes active!");
		assertFalse(at(1101).isGameLost());
	}

	@Test
	public void aStartMissedInChatIsKnownByThePower()
	{
		when(player.getWorldLocation()).thenReturn(new WorldPoint(3615, 9490, 0));
		chat(41, "The rift will become active in 30 seconds.");
		at(60);
		hud(95, 198);
		assertEquals(GamePhase.ACTIVE, at(120).getPhase());
		assertEquals(17, at(120).getSecondsSinceStart(), 1);
	}

	@Test
	public void howFarTheGameWasOnJoiningIsKept()
	{
		when(player.getWorldLocation()).thenReturn(ELSEWHERE);
		at(10);
		when(player.getWorldLocation()).thenReturn(INSIDE);
		assertEquals("nothing heard yet", -1, at(11).getJoinedPercent());
		assertEquals(54, hud(12, 20, 540).getJoinedPercent());
		assertEquals(54, hud(60, 20, 700).getJoinedPercent());
		chat(400, "The rift becomes active!");
		assertEquals(-1, hud(401, 200, 100).getJoinedPercent());
		assertEquals("there from the start", -1, hud(800, 20, 540).getJoinedPercent());
		// Out and back in: what the HUD said before going out is no news.
		when(player.getWorldLocation()).thenReturn(ELSEWHERE);
		at(810);
		when(player.getWorldLocation()).thenReturn(INSIDE);
		assertEquals(-1, at(815).getJoinedPercent());
		assertEquals(60, hud(816, 20, 600).getJoinedPercent());
	}

	@Test
	public void turnedOnDuringTheOpeningTheAltarsAreStillShut()
	{
		// The start was not heard: with 89 s to go the greyed out pair was taken to be open.
		when(player.getWorldLocation()).thenReturn(INSIDE);
		DynamicObject still = mock(DynamicObject.class);
		GameObject water = mock(GameObject.class);
		when(water.getId()).thenReturn(ObjectID.GOTR_PORTAL_WATER);
		when(water.getRenderable()).thenReturn(still);
		when(water.getWorldLocation()).thenReturn(new WorldPoint(3618, 9500, 0));
		GameObjectSpawned spawn = new GameObjectSpawned();
		spawn.setGameObject(water);
		tracker.onGameObjectSpawned(spawn);
		hud(150, 150);
		Snapshot s = hud(151, 149);
		assertEquals(GamePhase.ACTIVE, s.getPhase());
		assertNull(s.getActiveElemental());
		assertEquals(31, s.getSecondsSinceStart(), 1);
		assertNull("the last seconds before", hud(280, 20).getActiveElemental());
		chat(301, "Creatures from the Abyss begin their attack!");
		assertNotNull(hud(310, 24).getActiveElemental());
	}

	@Test
	public void theOpenAltarsAreKnownBeforeTheirStatuesMove()
	{
		when(player.getWorldLocation()).thenReturn(new WorldPoint(3615, 9490, 0));
		// Recorded, 4:26: for a second back from an altar no altar was shown as open, while the HUD had water and body.
		DynamicObject still = mock(DynamicObject.class);
		GameObject water = mock(GameObject.class);
		when(water.getId()).thenReturn(ObjectID.GOTR_PORTAL_WATER);
		when(water.getRenderable()).thenReturn(still);
		when(water.getWorldLocation()).thenReturn(new WorldPoint(3618, 9500, 0));
		chat(100, "The rift becomes active!");
		GameObjectSpawned spawn = new GameObjectSpawned();
		spawn.setGameObject(water);
		tracker.onGameObjectSpawned(spawn);
		assertNull("greyed out before the attack", hud(150, 151).getActiveElemental());
		chat(301, "Creatures from the Abyss begin their attack!");
		Snapshot back = hud(310, 24);
		assertEquals(Altar.fromHud(Alignment.ELEMENTAL, 4), back.getActiveElemental());
		assertNotNull(back.getActiveElemental());
		assertNull("that pair has closed", hud(335, 0).getActiveElemental());
	}

	@Test
	public void aNewPairHasItsWholeTimeBeforeTheHudSaysSo()
	{
		when(player.getWorldLocation()).thenReturn(new WorldPoint(3615, 9490, 0));
		// Recorded, 2:01: "Craft essence at the workbench" for a tick as the first altars opened, earth being open with no time left.
		Animation active = mock(Animation.class);
		when(active.getId()).thenReturn(AnimationID.STATUE_RUNESTONE01_ACTIVE);
		DynamicObject statue = mock(DynamicObject.class);
		GameObject earth = mock(GameObject.class);
		when(earth.getId()).thenReturn(ObjectID.GOTR_PORTAL_EARTH);
		when(earth.getRenderable()).thenReturn(statue);
		when(earth.getWorldLocation()).thenReturn(new WorldPoint(3623, 9505, 0));
		chat(100, "The rift becomes active!");
		GameObjectSpawned spawn = new GameObjectSpawned();
		spawn.setGameObject(earth);
		tracker.onGameObjectSpawned(spawn);
		hud(290, 10);
		chat(301, "Creatures from the Abyss begin their attack!");
		assertEquals(0, at(301).getAltarSecondsRemaining());
		when(statue.getAnimation()).thenReturn(active);
		Snapshot open = at(302);
		assertEquals(Altar.EARTH, open.getActiveElemental());
		assertEquals(20, open.getAltarSecondsRemaining());
		// A pair that is still there with its time up has none left.
		assertEquals(0, at(303).getAltarSecondsRemaining());
	}

	@Test
	public void theAltarCountdownEndsOnTheTickTheyClose()
	{
		when(player.getWorldLocation()).thenReturn(new WorldPoint(3615, 9490, 0));
		// The HUD says 33 ticks while the client still counts 100: that is tick 101, and they close on 134.
		hud(100, 33);
		when(client.getTickCount()).thenReturn(101);
		tracker.tick();
		assertEquals(20, tracker.snapshot().getAltarSecondsRemaining());
		when(client.getTickCount()).thenReturn(133);
		tracker.tick();
		assertEquals(1, tracker.snapshot().getAltarSecondsRemaining());
		assertTrue(tracker.altarCountdown(), tracker.altarCountdown().matches("0\\.[56]"));
		when(client.getTickCount()).thenReturn(134);
		tracker.tick();
		assertEquals(0, tracker.snapshot().getAltarSecondsRemaining());
		assertEquals("0.0", tracker.altarCountdown());
	}

	@Test
	public void theClockOfAGameJoinedLateRunsFromItsStart()
	{
		when(player.getWorldLocation()).thenReturn(new WorldPoint(3615, 9490, 0));
		// Recorded, joined 83 s in and half a minute after logging in: the clock ran from the joining, and was lost as the attack began.
		chat(29, "The rift becomes active!");
		Snapshot joined = hud(36, 56);
		assertEquals(87, joined.getSecondsSinceStart(), 1);
		assertEquals(73, joined.getSecondsToNextPortal(), 1);
		chat(92, "Creatures from the Abyss begin their attack!");
		Snapshot attack = hud(96, 29);
		assertEquals(123, attack.getSecondsSinceStart(), 1);
		assertEquals(37, attack.getSecondsToNextPortal(), 1);
		// There from the start, the message has it right.
		chat(1000, "The rift becomes active!");
		assertEquals(1, hud(1002, 198).getSecondsSinceStart(), 1);
	}

	@Test
	public void inventoryIsSampledOncePerTickEvenWithoutContainerEvents()
	{
		when(player.getWorldLocation()).thenReturn(new WorldPoint(3610, 9500, 0));
		ItemContainer inventory = mock(ItemContainer.class);
		when(client.getItemContainer(InventoryID.INV)).thenReturn(inventory);
		when(inventory.getItems()).thenReturn(new Item[]{new Item(ItemID.GOTR_GUARDIAN_FRAGMENT, 10)});
		ItemContainerChanged event = new ItemContainerChanged(InventoryID.INV, inventory);
		tracker.onItemContainerChanged(event);
		tracker.onItemContainerChanged(event);
		tracker.tick();
		assertEquals(10, tracker.snapshot().getFragments());
		verify(inventory, times(1)).getItems();
		when(inventory.getItems()).thenReturn(new Item[]{new Item(ItemID.GOTR_GUARDIAN_ESSENCE, 6)});
		tracker.tick();
		Snapshot snapshot = tracker.snapshot();
		assertEquals(6, snapshot.getEssence());
		assertEquals(0, snapshot.getFragments());
		assertEquals(27, snapshot.getFreeSlots());
		verify(inventory, times(2)).getItems();
	}

	@Test
	public void stonesHandedInCountBeforeThePowerShowsThem()
	{
		// Recorded, 9:10: the stones gone at 80% and the power at 95% two ticks later, with an altar named in between.
		when(player.getWorldLocation()).thenReturn(new WorldPoint(3615, 9500, 0));
		ItemContainer inventory = mock(ItemContainer.class);
		when(client.getItemContainer(InventoryID.INV)).thenReturn(inventory);
		when(inventory.getItems()).thenReturn(new Item[]{new Item(ItemID.GOTR_GUARDIAN_STONE_ELEMENTAL, 38)});
		chat(10, "The rift becomes active!");
		assertEquals(800, hud(1018, 20, 800).getPower());
		when(inventory.getItems()).thenReturn(new Item[0]);
		assertEquals(838, hud(1019, 19, 800).getPower());
		assertEquals(838, hud(1020, 18, 800).getPower());
		assertEquals(838, hud(1021, 17, 838).getPower());
		assertEquals(838, hud(1030, 8, 838).getPower());
		// Recorded, 9:42: both in the same tick, and the stones counted twice, as if the game were won at 85%.
		when(inventory.getItems()).thenReturn(new Item[]{new Item(ItemID.GOTR_GUARDIAN_STONE_ELEMENTAL, 38)});
		hud(1032, 20, 838);
		when(inventory.getItems()).thenReturn(new Item[0]);
		assertEquals(876, hud(1033, 19, 876).getPower());
		assertEquals(876, hud(1034, 18, 876).getPower());
		hud(1038, 16, 838);
		// Stones that were destroyed add nothing for long.
		when(inventory.getItems()).thenReturn(new Item[]{new Item(ItemID.GOTR_GUARDIAN_STONE_ELEMENTAL, 10)});
		hud(1040, 20, 838);
		when(inventory.getItems()).thenReturn(new Item[0]);
		hud(1041, 19, 838);
		assertEquals(838, hud(1044, 16, 838).getPower());
	}

	@Test
	public void unchangedInventoryDoesNotRepeatItemDefinitionLookups()
	{
		when(player.getWorldLocation()).thenReturn(new WorldPoint(3610, 9500, 0));
		ItemContainer inventory = mock(ItemContainer.class);
		ItemComposition pickaxe = mock(ItemComposition.class);
		when(pickaxe.getName()).thenReturn("Rune pickaxe");
		when(items.getItemComposition(ItemID.RUNE_PICKAXE)).thenReturn(pickaxe);
		when(client.getItemContainer(InventoryID.INV)).thenReturn(inventory);
		when(inventory.getItems()).thenAnswer(invocation -> new Item[]{new Item(ItemID.RUNE_PICKAXE, 1)});
		tracker.tick();
		tracker.tick();
		assertTrue(tracker.snapshot().isPickaxe());
		verify(items, times(1)).getItemComposition(ItemID.RUNE_PICKAXE);
		tracker.reset();
		tracker.tick();
		verify(items, times(2)).getItemComposition(ItemID.RUNE_PICKAXE);
	}

	@Test
	public void reenableSeedsTheSceneAgain()
	{
		WorldView view = mock(WorldView.class, RETURNS_DEEP_STUBS);
		when(player.getWorldView()).thenReturn(view);
		when(view.getScene().getTiles()).thenReturn(new Tile[1][1][1]);
		when(view.npcs().iterator()).thenAnswer(invocation -> Collections.emptyIterator());
		tracker.primeFromClient();
		tracker.tick();
		verify(view.getScene()).getTiles();
		tracker.reset();
		clearInvocations(view.getScene());
		tracker.primeFromClient();
		tracker.tick();
		verify(view.getScene()).getTiles();
	}

	private void away(int from, int to)
	{
		when(player.getWorldLocation()).thenReturn(ELSEWHERE);
		for (int tick = from; tick <= to; tick++)
		{
			at(tick);
		}
		when(player.getWorldLocation()).thenReturn(INSIDE);
	}

	@Test
	public void anotherGameJoinedUnderWayHasNoClockOfTheOneBefore()
	{
		when(player.getWorldLocation()).thenReturn(INSIDE);
		chat(100, "The rift becomes active!");
		chat(101, "points for using cells this game");
		hud(400, 20);
		assertEquals(180, at(400).getSecondsSinceStart(), 1);
		// Out for a minute, and back in the same game: it keeps its clock.
		away(401, 500);
		assertEquals(241, hud(501, 20).getSecondsSinceStart(), 1);
		// Left in the middle, and into another one well under way, whose start nobody announced.
		away(502, 1500);
		Snapshot other = hud(1501, 20);
		assertEquals(GamePhase.ACTIVE, other.getPhase());
		assertEquals(-1, other.getSecondsSinceStart());
		assertEquals(-1, other.getSecondsToNextPortal());
		assertFalse(other.isCellEnergyCapped());
	}

	private Snapshot portal(int tick, int ticksLeft)
	{
		when(client.getTickCount()).thenReturn(tick);
		ScriptEvent script = mock(ScriptEvent.class);
		when(script.getArguments()).thenReturn(new Object[]{5980, 0, 0, 700, 1000, 3, 4, 2, 2, 2, 20, ticksLeft});
		ScriptPreFired event = new ScriptPreFired(5980);
		event.setScriptEvent(script);
		tracker.onScriptPreFired(event);
		tracker.tick();
		return tracker.snapshot();
	}

	@Test
	public void aPortalAboutToGoHasNoTimeLeft()
	{
		// Recorded, 10:01: "Enter the portal (E - 0:00)", with its notification, as it closed.
		when(player.getWorldLocation()).thenReturn(INSIDE);
		chat(100, "The rift becomes active!");
		portal(300, -1);
		assertEquals(25, portal(301, 42).getPortalSecondsRemaining());
		assertEquals(0, portal(343, 0).getPortalSecondsRemaining());
		assertEquals(0, portal(344, -1).getPortalSecondsRemaining());
		assertEquals(0, portal(345, -1).getPortalSecondsRemaining());
	}

	@Test
	public void aGuardianFallenIsOfThisGame()
	{
		when(player.getWorldLocation()).thenReturn(INSIDE);
		chat(100, "The rift becomes active!");
		assertFalse(hud(101, 20, 100, 1).isGuardianFallen());
		assertFalse(hud(102, 20, 100, 2).isGuardianFallen());
		assertTrue(hud(103, 20, 100, 1).isGuardianFallen());
		assertFalse("replaced", hud(104, 20, 100, 2).isGuardianFallen());
		// Into another game under way, with one guardian that never had another beside it.
		away(105, 1500);
		assertFalse(hud(1501, 20, 100, 1).isGuardianFallen());
		assertFalse(hud(1502, 20, 100, 1).isGuardianFallen());
	}

	@Test
	public void aGameAfterOneThatEndedHasNoClockOfItEither()
	{
		when(player.getWorldLocation()).thenReturn(INSIDE);
		chat(100, "The rift becomes active!");
		hud(400, 20);
		chat(900, "The Portal Guardians will keep their rifts open for another 30 seconds");
		at(1000);
		away(1001, 1200);
		Snapshot other = hud(1201, 20);
		assertEquals(GamePhase.ACTIVE, other.getPhase());
		assertEquals(-1, other.getSecondsSinceStart());
	}

	@Test
	public void theCloseIsNotEstimatedFromAnotherWorld()
	{
		when(player.getWorldLocation()).thenReturn(INSIDE);
		int[] close = new int[2];
		for (int hop = 0; hop < 2; hop++)
		{
			tracker.reset();
			if (hop == 1)
			{
				chat(1000, "The rift becomes active!");
				for (int tick = 1001; tick < 1100; tick++)
				{
					hud(tick, 20, 100 + (tick - 1001) * 2);
				}
				tracker.reset();
			}
			for (int tick = 1101; tick < 1172; tick++)
			{
				close[hop] = hud(tick, 20, 600 + (tick - 1101) / 2).getSecondsToClose();
			}
		}
		assertEquals(close[0], close[1]);
	}

	@Test
	public void lootFromElsewhereTakesNoPoints()
	{
		when(configManager.getRSProfileKey()).thenReturn("a");
		when(player.getWorldLocation()).thenReturn(INSIDE);
		at(1);
		chat(2, "Total elemental energy: <col=ef1020>50</col>. Total catalytic energy: <col=ef1020>60</col>.");
		when(player.getWorldLocation()).thenReturn(ELSEWHERE);
		chat(3, "You found some loot: 20 x Raw tuna");
		when(player.getWorldLocation()).thenReturn(INSIDE);
		assertEquals(50, at(4).getSavedElementalPoints());
		chat(5, "You found some loot: 20 x Cosmic rune");
		assertEquals(49, at(6).getSavedElementalPoints());
		assertEquals(59, at(6).getSavedCatalyticPoints());
	}

	@Test
	public void eachAccountHasItsOwnPoints()
	{
		String group = GotrAutopilotConfig.GROUP;
		when(player.getWorldLocation()).thenReturn(INSIDE);
		when(configManager.getRSProfileKey()).thenReturn("a");
		when(configManager.getRSProfileConfiguration(group, "savedElementalPoints", Integer.class)).thenReturn(7);
		when(configManager.getRSProfileConfiguration(group, "savedCatalyticPoints", Integer.class)).thenReturn(8);
		assertEquals(7, at(1).getSavedElementalPoints());
		// Another one with none known: not those of the first.
		tracker.reset();
		when(configManager.getRSProfileKey()).thenReturn("b");
		when(configManager.getRSProfileConfiguration(group, "savedElementalPoints", Integer.class)).thenReturn(null);
		when(configManager.getRSProfileConfiguration(group, "savedCatalyticPoints", Integer.class)).thenReturn(null);
		assertEquals(-1, at(2).getSavedElementalPoints());
		// Saved for all together by an earlier version: they go to the first account that logs in.
		tracker.reset();
		when(configManager.getConfiguration(group, "savedElementalPoints", Integer.class)).thenReturn(3);
		when(configManager.getConfiguration(group, "savedCatalyticPoints", Integer.class)).thenReturn(4);
		assertEquals(3, at(3).getSavedElementalPoints());
		verify(configManager).setRSProfileConfiguration(group, "savedCatalyticPoints", 4);
		verify(configManager).unsetConfiguration(group, "savedElementalPoints");
	}

	@Test
	public void onlyABreakSeenFromEndToEndIsLearned()
	{
		when(player.getWorldLocation()).thenReturn(INSIDE);
		chat(100, "The Portal Guardians will keep their rifts open for another 30 seconds");
		at(200);
		chat(4000, "The rift will become active in 30 seconds.");
		verify(configManager, never()).setConfiguration(GotrAutopilotConfig.GROUP, "learnedBreakSeconds", 2340);
		verify(configManager, never()).setConfiguration(org.mockito.ArgumentMatchers.anyString(), org.mockito.ArgumentMatchers.eq("learnedBreakSeconds"), org.mockito.ArgumentMatchers.anyInt());
	}
}
