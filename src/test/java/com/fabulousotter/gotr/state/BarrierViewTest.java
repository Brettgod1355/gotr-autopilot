package com.fabulousotter.gotr.state;

import com.fabulousotter.gotr.GotrAutopilotConfig;
import com.fabulousotter.gotr.model.Altar;
import com.fabulousotter.gotr.model.CellTier;
import com.fabulousotter.gotr.plan.Strategy;
import java.util.List;
import net.runelite.api.ChatMessageType;
import net.runelite.api.Client;
import net.runelite.api.GameObject;
import net.runelite.api.GameState;
import net.runelite.api.GroundObject;
import net.runelite.api.NPC;
import net.runelite.api.Player;
import net.runelite.api.coords.WorldPoint;
import net.runelite.api.events.ChatMessage;
import net.runelite.api.events.GameObjectSpawned;
import net.runelite.api.events.GameStateChanged;
import net.runelite.api.events.GroundObjectDespawned;
import net.runelite.api.events.GroundObjectSpawned;
import net.runelite.api.events.NpcDespawned;
import net.runelite.api.events.NpcSpawned;
import net.runelite.client.callback.ClientThread;
import net.runelite.client.config.ConfigManager;
import net.runelite.client.game.ItemManager;
import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;
import org.junit.Before;
import org.junit.Test;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

/** The tiles and barrier positions are those of a recorded solo game. */
public class BarrierViewTest
{
	private static final WorldPoint CENTRE = new WorldPoint(3615, 9510, 0);
	private static final WorldPoint NEXT = new WorldPoint(3611, 9509, 0);
	private static final WorldPoint BARRIER = new WorldPoint(3614, 9511, 0);

	private final Client client = mock(Client.class);
	private final GotrAutopilotConfig config = mock(GotrAutopilotConfig.class);
	private final ChatMessage message = mock(ChatMessage.class);
	private final Player player = mock(Player.class);
	private StateTracker tracker;

	@Before
	public void before()
	{
		when(player.getWorldLocation()).thenReturn(new WorldPoint(3612, 9492, 0));
		when(client.getLocalPlayer()).thenReturn(player);
		when(client.getGameState()).thenReturn(GameState.LOGGED_IN);
		tracker = new StateTracker(client, mock(ClientThread.class), mock(ItemManager.class), mock(ConfigManager.class),
			config);
	}

	private static GroundObject tile(WorldPoint at, int id)
	{
		GroundObject tile = mock(GroundObject.class);
		when(tile.getWorldLocation()).thenReturn(at);
		when(tile.getId()).thenReturn(id);
		return tile;
	}

	private void add(GroundObject tile)
	{
		GroundObjectSpawned event = new GroundObjectSpawned();
		event.setGroundObject(tile);
		tracker.onGroundObjectSpawned(event);
	}

	private void swap(GroundObject from, GroundObject to)
	{
		GroundObjectDespawned event = new GroundObjectDespawned();
		event.setGroundObject(from);
		tracker.onGroundObjectDespawned(event);
		add(to);
	}

	@Test
	public void aBarrierOutOfViewStillStands()
	{
		add(tile(CENTRE, CellTier.WEAK.getTileObjectId()));
		add(tile(NEXT, 43739));
		List<BarrierState> far = tracker.snapshot().getBarriers();
		assertEquals(1, far.size());
		assertEquals(CENTRE, far.get(0).getLocation());

		NPC npc = mock(NPC.class);
		when(npc.getId()).thenReturn(11419);
		when(npc.getWorldLocation()).thenReturn(BARRIER);
		tracker.onNpcSpawned(new NpcSpawned(npc));
		assertEquals(far, tracker.snapshot().getBarriers());
		tracker.onNpcDespawned(new NpcDespawned(npc));
		assertEquals(far, tracker.snapshot().getBarriers());
		assertEquals(1, tracker.snapshot().getEmptyTiles().size());
	}

	@Test
	public void insideAnAltarTheTempleIsRememberedAlone()
	{
		when(config.strategy()).thenReturn(Strategy.SOLO);
		when(message.getType()).thenReturn(ChatMessageType.GAMEMESSAGE);
		when(message.getMessage()).thenReturn("The rift becomes active!");
		tracker.onChatMessage(message);
		add(tile(CENTRE, CellTier.STRONG.getTileObjectId()));
		add(tile(NEXT, 43739));
		Snapshot temple = tracker.snapshot();
		assertEquals(1, temple.getBarriers().size());

		GameStateChanged loading = new GameStateChanged();
		loading.setGameState(GameState.LOADING);
		tracker.onGameStateChanged(loading);
		GameObject altar = mock(GameObject.class);
		when(altar.getId()).thenReturn(Altar.FIRE.getAltarObjectId());
		when(altar.getWorldLocation()).thenReturn(new WorldPoint(2585, 4838, 0));
		GameObjectSpawned spawned = new GameObjectSpawned();
		spawned.setGameObject(altar);
		tracker.onGameObjectSpawned(spawned);
		when(player.getWorldLocation()).thenReturn(new WorldPoint(2577, 4845, 0));
		Snapshot inside = tracker.snapshot();
		assertEquals(Location.ALTAR_ROOM, inside.getLocation());
		assertEquals(temple.getBarriers(), inside.getBarriers());
		assertEquals(temple.getEmptyTiles(), inside.getEmptyTiles());
		when(config.strategy()).thenReturn(Strategy.MASS);
		assertTrue(tracker.snapshot().getBarriers().isEmpty());
	}

	@Test
	public void insideTheMindAltarTheAirAltarBesideItIsNotMeant()
	{
		// Recorded, 6:43: "Craft at the air altar" inside mind and no line to it, as air loads after it.
		when(message.getType()).thenReturn(ChatMessageType.GAMEMESSAGE);
		when(message.getMessage()).thenReturn("The rift becomes active!");
		tracker.onChatMessage(message);
		GameObject mind = altar(Altar.MIND, new WorldPoint(2786, 4841, 0));
		GameObject air = altar(Altar.AIR, new WorldPoint(2844, 4834, 0));
		when(player.getWorldLocation()).thenReturn(new WorldPoint(2793, 4828, 0));
		assertEquals(Altar.MIND, tracker.snapshot().getAltarRoom());
		assertEquals(mind, tracker.getAltarObject());
		when(player.getWorldLocation()).thenReturn(new WorldPoint(2841, 4829, 0));
		assertEquals(Altar.AIR, tracker.snapshot().getAltarRoom());
		assertEquals(air, tracker.getAltarObject());
	}

	private GameObject altar(Altar altar, WorldPoint at)
	{
		GameObject object = mock(GameObject.class);
		when(object.getId()).thenReturn(altar.getAltarObjectId());
		when(object.getWorldLocation()).thenReturn(at);
		GameObjectSpawned spawned = new GameObjectSpawned();
		spawned.setGameObject(object);
		tracker.onGameObjectSpawned(spawned);
		return object;
	}

	@Test
	public void aRaisedOrBrokenTileChangesTheBarrier()
	{
		GroundObject weak = tile(CENTRE, CellTier.WEAK.getTileObjectId());
		GroundObject medium = tile(CENTRE, CellTier.MEDIUM.getTileObjectId());
		add(weak);
		swap(weak, medium);
		assertEquals(CellTier.MEDIUM, tracker.snapshot().getBarriers().get(0).getTier());
		swap(medium, tile(CENTRE, 43739));
		assertTrue(tracker.snapshot().getBarriers().isEmpty());
	}

	@Test
	public void aloneItIsRememberedThroughAnAltarTrip()
	{
		// Recorded, 8:17: 28%, then the fire altar, and nothing known of it until it was at 14%.
		BarrierMemory memory = new BarrierMemory();
		memory.tile(CENTRE, 4, true);
		memory.appeared(CENTRE, 0);
		memory.inView(CENTRE, 34, 1);
		for (int tick = 2; tick <= 40; tick++)
		{
			memory.inView(CENTRE, 34 - tick * 6 / 40, tick);
		}
		assertEquals(28, memory.healthAt(CENTRE, 40, true));
		// Back in the temple the tile is empty for a moment, then the same barrier again.
		memory.tile(CENTRE, 1, true);
		assertEquals(-1, memory.healthAt(CENTRE, 70, true));
		memory.tile(CENTRE, 4, true);
		assertEquals(28, memory.healthAt(CENTRE, 70, true));
		int later = memory.estimateAt(CENTRE, 120, true);
		assertTrue("" + later, later < 28 && later > 10);
		assertEquals(1, memory.estimateAt(CENTRE, 5000, true));
		// Raised, it is another barrier.
		memory.tile(CENTRE, 5, true);
		assertEquals(-1, memory.healthAt(CENTRE, 121, true));
		assertEquals(-1, memory.estimateAt(CENTRE, 121, true));
		memory.inView(CENTRE, 50, 122);
		assertEquals(50, memory.estimateAt(CENTRE, 200, true));
		// Among others it may have been healed or lost since.
		memory.tile(CENTRE, 1, false);
		memory.tile(CENTRE, 5, false);
		assertEquals(-1, memory.healthAt(CENTRE, 123, false));
	}

	@Test
	public void healthIsRememberedForAWhileAndUntilTheTileChanges()
	{
		BarrierMemory memory = new BarrierMemory();
		memory.tile(CENTRE, 1, false);
		memory.appeared(CENTRE, 0);
		memory.inView(CENTRE, 30, 1);
		assertEquals(30, memory.healthAt(CENTRE, 50, false));
		assertEquals(-1, memory.healthAt(CENTRE, 200, false));
		assertEquals(30, memory.healthAt(CENTRE, 200, true));
		memory.appeared(CENTRE, 60);
		memory.inView(CENTRE, -1, 60);
		assertEquals(30, memory.healthAt(CENTRE, 60, false));
		// Recorded, 6:26: the health bar came four ticks after the barrier, which was taken for a full one at the third.
		memory.inView(CENTRE, -1, 63);
		assertEquals(30, memory.healthAt(CENTRE, 63, false));
		memory.inView(CENTRE, -1, 64);
		assertEquals(30, memory.healthAt(CENTRE, 64, false));
		memory.inView(CENTRE, -1, 65);
		assertEquals(-1, memory.healthAt(CENTRE, 65, false));
		memory.inView(CENTRE, 40, 66);
		memory.tile(CENTRE, 1, false);
		assertEquals(40, memory.healthAt(CENTRE, 66, false));
		memory.tile(CENTRE, 2, false);
		assertEquals(-1, memory.healthAt(CENTRE, 66, false));
	}
}
