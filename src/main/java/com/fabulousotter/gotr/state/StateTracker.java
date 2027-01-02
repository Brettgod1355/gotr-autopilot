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
import com.fabulousotter.gotr.model.CellTier;
import com.fabulousotter.gotr.model.CombinationRune;
import com.fabulousotter.gotr.model.PouchType;
import com.fabulousotter.gotr.plan.PouchRepair;
import com.fabulousotter.gotr.plan.Strategy;
import com.google.common.collect.ImmutableList;
import com.google.common.collect.ImmutableMap;
import com.google.common.collect.ImmutableSet;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.EnumMap;
import java.util.EnumSet;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.Set;
import javax.annotation.Nullable;
import javax.inject.Inject;
import javax.inject.Singleton;
import lombok.extern.slf4j.Slf4j;
import lombok.Getter;
import net.runelite.api.Animation;
import net.runelite.api.ChatMessageType;
import net.runelite.api.Client;
import net.runelite.api.coords.WorldPoint;
import net.runelite.api.DynamicObject;
import net.runelite.api.events.ChatMessage;
import net.runelite.api.events.DecorativeObjectDespawned;
import net.runelite.api.events.DecorativeObjectSpawned;
import net.runelite.api.events.GameObjectDespawned;
import net.runelite.api.events.GameObjectSpawned;
import net.runelite.api.events.GameStateChanged;
import net.runelite.api.events.GroundObjectDespawned;
import net.runelite.api.events.GroundObjectSpawned;
import net.runelite.api.events.ItemContainerChanged;
import net.runelite.api.events.MenuOptionClicked;
import net.runelite.api.events.NpcDespawned;
import net.runelite.api.events.NpcSpawned;
import net.runelite.api.events.ScriptPreFired;
import net.runelite.api.events.WallObjectDespawned;
import net.runelite.api.events.WallObjectSpawned;
import net.runelite.api.EnumComposition;
import net.runelite.api.EnumID;
import net.runelite.api.GameObject;
import net.runelite.api.GameState;
import net.runelite.api.gameval.AnimationID;
import net.runelite.api.gameval.InterfaceID;
import net.runelite.api.gameval.InventoryID;
import net.runelite.api.gameval.ItemID;
import net.runelite.api.gameval.NpcID;
import net.runelite.api.gameval.ObjectID;
import net.runelite.api.gameval.VarPlayerID;
import net.runelite.api.gameval.VarbitID;
import net.runelite.api.GroundObject;
import net.runelite.api.Item;
import net.runelite.api.ItemComposition;
import net.runelite.api.ItemContainer;
import net.runelite.api.NPC;
import net.runelite.api.ObjectComposition;
import net.runelite.api.Player;
import net.runelite.api.Quest;
import net.runelite.api.QuestState;
import net.runelite.api.Renderable;
import net.runelite.api.Scene;
import net.runelite.api.Skill;
import net.runelite.api.Tile;
import net.runelite.api.TileObject;
import net.runelite.api.widgets.Widget;
import net.runelite.api.WorldView;
import net.runelite.client.callback.ClientThread;
import net.runelite.client.config.ConfigManager;
import net.runelite.client.eventbus.Subscribe;
import net.runelite.client.game.ItemManager;

/**
 * The plugin calls tick() before snapshot() so polling follows the tick's client events.
 */
@Slf4j
@Singleton
public class StateTracker
{
	static final int TEMPLE_REGION = 14484;
	private static final int HUD_SCRIPT = 5980;
	private static final int HUGE_REMAINS_WEST = 3587;
	private static final int HUGE_REMAINS_EAST = 3594;
	private static final int HUGE_REMAINS_NORTH = 9516;
	private static final int HUGE_REMAINS_SOUTH = 9496;
	private static final int FIRST_PORTAL_SECONDS = 160;
	// The creatures attack, and the first altars open, 201 ticks after "The rift becomes active!" in 26 recorded games.
	private static final int FIRST_ALTARS_TICKS = 201;
	// The countdown to the first altars being this far off the start seen means the game was joined under way.
	private static final int JOINED_LATE_TICKS = 5;
	private static final int UNKNOWN_TICK = Integer.MIN_VALUE;
	private static final int PORTAL_INTERVAL_SECONDS = 140;
	private static final int PORTAL_OPEN_TICKS = 43;
	// Away for so long, another game may have got past its opening, which is announced.
	private static final int AWAY_TICKS = 300;
	private static final int LEFT_TICKS = 10;
	private static final int INVENTORY_SIZE = 28;
	private static final int QUEST_REFRESH_TICKS = 100;

	private static final Pattern REWARD_TOTAL = Pattern.compile(
		"Total elemental energy:[^>]+>([\\d,]+).*Total catalytic energy:[^>]+>([\\d,]+)");
	private static final Pattern CHECK_POINTS = Pattern.compile(
		"You have (\\d+) catalytic energy and (\\d+) elemental energy");
	private static final Pattern COUNTDOWN = Pattern.compile("The rift will become active in (\\d+) seconds");

	private static final Set<Integer> RUNE_POUCH_ITEMS = ImmutableSet.of(
		ItemID.BH_RUNE_POUCH,
		ItemID.BH_RUNE_POUCH_TROUVER,
		ItemID.DIVINE_RUNE_POUCH,
		ItemID.DIVINE_RUNE_POUCH_TROUVER
	);
	private static final int[] RUNE_POUCH_TYPES = {VarbitID.RUNE_POUCH_TYPE_1, VarbitID.RUNE_POUCH_TYPE_2, VarbitID.RUNE_POUCH_TYPE_3,
		VarbitID.RUNE_POUCH_TYPE_4, VarbitID.RUNE_POUCH_TYPE_5, VarbitID.RUNE_POUCH_TYPE_6};
	private static final int[] RUNE_POUCH_QUANTITIES = {VarbitID.RUNE_POUCH_QUANTITY_1, VarbitID.RUNE_POUCH_QUANTITY_2, VarbitID.RUNE_POUCH_QUANTITY_3,
		VarbitID.RUNE_POUCH_QUANTITY_4, VarbitID.RUNE_POUCH_QUANTITY_5, VarbitID.RUNE_POUCH_QUANTITY_6};
	// Runes that count as air, and staves that give it without end.
	private static final Set<Integer> AIR_RUNES = ImmutableSet.of(ItemID.AIRRUNE, ItemID.MISTRUNE, ItemID.DUSTRUNE, ItemID.SMOKERUNE);
	private static final Set<Integer> AIR_STAVES = ImmutableSet.of(ItemID.STAFF_OF_AIR, ItemID.AIR_BATTLESTAFF, ItemID.MYSTIC_AIR_STAFF, ItemID.MIST_BATTLESTAFF,
		ItemID.MYSTIC_MIST_BATTLESTAFF, ItemID.DUST_BATTLESTAFF, ItemID.MYSTIC_DUST_BATTLESTAFF, ItemID.SMOKE_BATTLESTAFF, ItemID.MYSTIC_SMOKE_BATTLESTAFF);
	private static final Set<Integer> PARTS_OBJECTS = ImmutableSet.of(
		ObjectID.GOTR_ESSENCE_TIER_1,
		ObjectID.GOTR_ESSENCE_TIER_1B,
		ObjectID.GOTR_ESSENCE_TIER_1_LARGE,
		ObjectID.GOTR_ESSENCE_TIER_1_LARGE_B
	);
	// The timed portal in the temple and its exit inside the huge remains.
	private static final Set<Integer> PORTAL_OBJECTS = ImmutableSet.of(
		ObjectID.GOTR_AGILITY_PORTAL_TOP,
		ObjectID.GOTR_AGILITY_PORTAL_BOTTOM_CHILD,
		ObjectID.GOTR_AGILITY_PORTAL_BOTTOM_PARENT
	);
	private static final Set<Integer> SHORTCUT_OBJECTS = ImmutableSet.of(
		ObjectID.GOTR_AGILITY_SHORTCUT_TOP,
		ObjectID.GOTR_AGILITY_SHORTCUT_MIDDLE,
		ObjectID.GOTR_AGILITY_SHORTCUT_BOTTOM,
		ObjectID.GOTR_AGILITY_SHORTCUT_TOP_NOOP,
		ObjectID.GOTR_AGILITY_SHORTCUT_BOTTOM_NOOP
	);
	private static final Set<Integer> LANDMARK_OBJECTS = ImmutableSet.of(
		ObjectID.GOTR_WORKBENCH,
		ObjectID.GOTR_DEPOSITCHEST,
		ObjectID.GOTR_BANKCHEST,
		ObjectID.GOTR_UNCHARGED_CELLS,
		ObjectID.GOTR_WEAK_CELLS,
		ObjectID.GOTR_GUARDIAN_SPAWN_EAST,
		ObjectID.GOTR_GUARDIAN_SPAWN_WEST,
		ObjectID.GOTR_BARRIER,
		ObjectID.GOTR_BARRIER_CLOSED,
		ObjectID.GOTR_BARRIER_NOENTRY
	);
	private static final Set<Integer> ENTRANCE_BARRIERS = ImmutableSet.of(
		ObjectID.GOTR_BARRIER,
		ObjectID.GOTR_BARRIER_CLOSED,
		ObjectID.GOTR_BARRIER_NOENTRY
	);
	private static final int CLOSING_SECONDS = 30;

	// How far from the entrance barrier or the Rewards Guardian still counts as the lobby.
	private static final int LOBBY_RADIUS = 40;
	// Fallback until a complete intermission has been observed.
	private static final int DEFAULT_BREAK_SECONDS = 120;
	private static final int ALTAR_TICKS = 33;
	private static final String BREAK_KEY = "learnedBreakSeconds";
	private static final String ELEMENTAL_POINTS_KEY = "savedElementalPoints";
	private static final String CATALYTIC_POINTS_KEY = "savedCatalyticPoints";
	private static final Set<Integer> CORDELIA_NPCS = ImmutableSet.of(NpcID.GOTR_CORDELIA, NpcID.GOTR_CORDELIA_1OP, NpcID.GOTR_CORDELIA_2OPS);
	private static final Set<Integer> BROKEN_TILES = ImmutableSet.of(ObjectID.GOTR_CELL_TILE_BROKEN_REPAIRABLE, ObjectID.GOTR_CELL_TILE_BROKEN);
	private static final Set<Integer> EMPTY_TILES = ImmutableSet.of(ObjectID.GOTR_CELL_TILE_INACTIVE, ObjectID.GOTR_CELL_TILE_INACTIVE_NOOP);

	private final Client client;
	private final ClientThread clientThread;
	private final ItemManager itemManager;
	private final ConfigManager configManager;
	private final GotrAutopilotConfig config;

	// HUD script arguments and the tick they were last seen on.
	private int hudElemental;
	private int hudCatalytic;
	private int hudPower;
	private int hudMaxPower;
	private int hudPortalLocation;
	private int hudElementalIndex;
	// The statues show another pair than a tick ago.
	private boolean pairChanged;
	private int hudCatalyticIndex;
	private int hudGuardians;
	private int hudGuardiansMax = 10;
	// The most that stood at once this game.
	private int mostGuardians;
	private int hudGuardianTicks = -1;
	// When the current tick began, for a countdown that runs between ticks.
	private long tickNanos;
	private int hudPortalTicks = -1;
	private int hudTick = -1;
	private Altar observedElemental;
	private Altar observedCatalytic;
	private boolean guardiansObserved;

	private GamePhase phase = GamePhase.WAITING;
	// Before the login for a game joined under way just after it, so a negative tick is a time like any other.
	private int gameStartTick = UNKNOWN_TICK;
	// From "The rift becomes active!" until the first altars open.
	private boolean openingUnderway;
	private int startAtTick = -1;
	private int closingTick = -1;
	// When the Great Guardian was fully charged, until the rift has closed.
	private int fullTick = -1;
	private int gameEndTick = -1;
	private int learnedBreakSeconds = -1;
	// Ticks in a row outside the temple, its altars and the huge remains: nothing is heard of the game there.
	private int ticksAway;
	private boolean awayTooLong;
	// The account the saved points belong to.
	private String pointsProfile;
	private int lastPortalSpawnTick = -1;
	private boolean anyPortalThisGame;
	private boolean altarVisitedThisGame;
	private boolean cellEnergyCapped;
	private boolean portalOpen;
	// The tick the open portal closes on. The HUD drops the portal once the rift closes,
	// but the portal itself stays open for the rest of its time.
	private int portalClosesTick = -1;
	private String portalDirection;
	private boolean scanPending;
	private boolean scannedOnce;
	@Getter
	private int sceneVersion;
	private Set<Altar> questLockedAltars = ImmutableSet.of();
	private int questCheckedTick = -1;

	// Scene.
	@Getter
	private final Map<Altar, GameObject> portalGuardians = new EnumMap<>(Altar.class);
	@Getter
	private final Map<Integer, GameObject> landmarks = new HashMap<>();
	@Getter
	private final List<GameObject> partsRemains = new ArrayList<>();
	@Getter
	private final List<GameObject> largeRemains = new ArrayList<>();
	@Getter
	private final List<GameObject> hugeRemains = new ArrayList<>();
	@Getter
	private final List<TileObject> shortcuts = new ArrayList<>();
	// Both portal objects can be loaded at once.
	private GameObject portal;
	private GameObject hugeExitPortal;
	// The air altar is loaded as well inside the mind altar, so the one near the player is used.
	private final Map<Altar, GameObject> altarObjects = new EnumMap<>(Altar.class);
	// Some altar rooms contain multiple exits; retain the arrival position for selection.
	private final List<GameObject> altarExits = new ArrayList<>();
	private WorldPoint altarArrival;
	private Location lastLocation = Location.OUTSIDE;
	@Getter
	private NPC greatGuardian;
	// The client only keeps NPCs within about 15 tiles, and the guardian never moves, so its
	// position is remembered from the last spawn for use from the far side of the temple.
	@Getter
	private WorldPoint greatGuardianCentre;
	@Getter
	private int greatGuardianSize;
	// The Rewards Guardian in the waiting area outside the barrier.
	private NPC rewardTrader;
	@Getter
	private NPC cordelia;
	@Getter
	private final Map<WorldPoint, GroundObject> cellTiles = new LinkedHashMap<>();
	@Getter
	private final Map<Integer, NPC> barrierNpcs = new HashMap<>();
	private final Map<Integer, NPC> guardianNpcs = new HashMap<>();
	private final GuardianRoster guardianRoster = new GuardianRoster();
	private final BarrierMemory barrierMemory = new BarrierMemory();
	// As last seen in the temple.
	private List<BarrierState> templeBarriers = ImmutableList.of();
	private List<WorldPoint> templeEmptyTiles = ImmutableList.of();
	private List<WorldPoint> templeBrokenTiles = ImmutableList.of();
	private Map<Altar, WorldPoint> templeGuardianPoints = ImmutableMap.of();

	// Inventory and equipment.
	private Item[] inventoryItems;
	private int fragments;
	private int essence;
	private int elementalStones;
	private int catalyticStones;
	private int polyElementalStones;
	private int polyCatalyticStones;
	private CellTier chargedCell;
	private int unchargedCells;
	private boolean chisel;
	private boolean pickaxeInInventory;
	private boolean pickaxeWorn;
	// Pouches do not wear while this is worn: see keepsPouches.
	private boolean pouchesKept;
	private int freeSlots = INVENTORY_SIZE;
	private final Set<Altar> talismans = new HashSet<>();
	private final Set<Altar> combinationTalismans = new HashSet<>();
	private final Map<Integer, Integer> runeStacks = new LinkedHashMap<>();
	// The inventory slots of each rune, a bit per slot as in the game's own list of locked ones.
	private final Map<Integer, Integer> runeSlots = new HashMap<>();
	// Lower-case rune names without the " rune", matched against the runes to keep.
	private final Map<Integer, String> runeNames = new HashMap<>();
	private String keepRunesSetting;
	private Set<String> runesToKeep = ImmutableSet.of();
	private final Map<PouchType, Boolean> pouchesPresent = new EnumMap<>(PouchType.class);
	// What each pouch held at the last tick, and what each degraded pouch held when last seen
	// full: a degraded pouch keeps losing capacity, and seeing it full is the surest measure.
	private final Map<PouchType, Integer> pouchStored = new EnumMap<>(PouchType.class);
	private final Map<PouchType, Integer> pouchSeenFull = new EnumMap<>(PouchType.class);
	private int pouchEssence;
	// The last Fill on a pouch, checked a couple of ticks on: one that moved nothing found it full.
	private PouchType fillClicked;
	private int fillClickTick;
	private int fillClickStored;
	private int fillClickEssence;
	private boolean bindingNecklaceWorn;
	// Worn or carried since the login: one that has crumbled is likely to be replaced.
	private boolean bindingNecklaceSeen;
	private boolean runePouch;
	private boolean airStaff;
	private boolean abyssalPearl;
	private int abyssalPearls;
	private int lastPearls;
	private boolean pearlSpent;
	private boolean outWithBrokenPouch;
	private boolean noPearlToFetch;
	private boolean pouchWorn;

	private int savedElementalPoints = -1;
	private int savedCatalyticPoints = -1;
	private boolean pointsCredited;
	private boolean gameLost;
	private boolean playedGame;

	private final RateTracker rates = new RateTracker();
	private final CloseEstimate massClose = new CloseEstimate();
	private int lastFragments;
	private int lastEssence;
	private int lastStones;
	// Stones handed in that the power does not show yet, and the power it showed then.
	private static final int HAND_IN_SHOWN_TICKS = 3;
	private int handedIn;
	private int handedInTick = -1;
	private int powerAtHandIn;
	private int powerLastTick;
	// The last tick out of the temple, until the HUD has told what is going on inside; -1 once it has.
	private int outTick;
	private boolean cameIn = true;
	private int joinedPercent = -1;

	@Inject
	StateTracker(Client client, ClientThread clientThread, ItemManager itemManager, ConfigManager configManager,
		GotrAutopilotConfig config)
	{
		this.client = client;
		this.clientThread = clientThread;
		this.itemManager = itemManager;
		this.configManager = configManager;
		this.config = config;
	}

	public void reset()
	{
		resetScene();
		readInventory(null);
		readEquipment(null);
		bindingNecklaceSeen = false;
		pouchStored.clear();
		pouchSeenFull.clear();
		fillClicked = null;
		scanPending = false;
		scannedOnce = false;
		lastLocation = Location.OUTSIDE;
		cameIn = true;
		outTick = -1;
		altarArrival = null;
		phase = GamePhase.WAITING;
		startAtTick = -1;
		ticksAway = 0;
		awayTooLong = false;
		outWithBrokenPouch = noPearlToFetch = pouchWorn = false;
		forgetGame();
		loadBreak();
		pointsProfile = null;
		savedElementalPoints = -1;
		savedCatalyticPoints = -1;
		playedGame = false;
		portalDirection = null;
		hudTick = -1;
		hudGuardianTicks = -1;
		hudPortalTicks = -1;
		hudPortalLocation = -1;
		hudPower = 0;
		hudMaxPower = 0;
		hudGuardians = 0;
		mostGuardians = 0;
		handedInTick = -1;
		lastStones = 0;
		guardianRoster.clear();
		barrierMemory.clear();
		questCheckedTick = -1;
	}

	/** What is true of one game only. Another one may be under way when it is next heard of. */
	private void forgetGame()
	{
		mostGuardians = hudGuardians;
		gameStartTick = UNKNOWN_TICK;
		openingUnderway = false;
		pointsCredited = false;
		gameLost = false;
		closingTick = -1;
		fullTick = -1;
		gameEndTick = -1;
		lastPortalSpawnTick = -1;
		anyPortalThisGame = false;
		altarVisitedThisGame = false;
		joinedPercent = -1;
		cellEnergyCapped = false;
		portalOpen = false;
		portalClosesTick = -1;
		rates.reset();
		massClose.reset();
		barrierMemory.forgetHealth();
	}

	private void resetScene()
	{
		sceneVersion++;
		portalGuardians.clear();
		landmarks.clear();
		partsRemains.clear();
		largeRemains.clear();
		hugeRemains.clear();
		shortcuts.clear();
		portal = null;
		hugeExitPortal = null;
		altarObjects.clear();
		altarExits.clear();
		greatGuardian = null;
		greatGuardianCentre = null;
		greatGuardianSize = 0;
		rewardTrader = null;
		cordelia = null;
		cellTiles.clear();
		barrierNpcs.clear();
		guardianNpcs.clear();
		guardianRoster.outOfView();
	}

	public void primeFromClient()
	{
		loadBreak();
		if (client.getGameState() != GameState.LOGGED_IN)
		{
			return;
		}
		readInventory(client.getItemContainer(InventoryID.INV));
		readEquipment(client.getItemContainer(InventoryID.WORN));
		// LOGGED_IN can precede the local player. Defer the initial scan until the next tick.
		if (!scannedOnce)
		{
			scanPending = true;
		}
	}

	// Seed objects when enabled mid-session; subsequent scene loads supply spawn events.
	private void scanScene()
	{
		Player player = client.getLocalPlayer();
		if (player == null)
		{
			return;
		}
		WorldView wv = player.getWorldView();
		Scene scene = wv.getScene();
		if (scene == null)
		{
			return;
		}
		resetScene();
		Tile[][][] tiles = scene.getTiles();
		int plane = wv.getPlane();
		if (plane < 0 || plane >= tiles.length)
		{
			return;
		}
		for (Tile[] row : tiles[plane])
		{
			for (Tile tile : row)
			{
				if (tile == null)
				{
					continue;
				}
				GameObject[] objects = tile.getGameObjects();
				if (objects != null)
				{
					for (GameObject object : objects)
					{
						// Multi-tile objects appear on every tile they cover: keep one entry.
						if (object != null && object.getSceneMinLocation().getX() == tile.getSceneLocation().getX()
							&& object.getSceneMinLocation().getY() == tile.getSceneLocation().getY())
						{
							addGameObject(object);
						}
					}
				}
				GroundObject ground = tile.getGroundObject();
				if (ground != null)
				{
					addGroundObject(ground);
				}
				if (tile.getWallObject() != null)
				{
					addShortcutIfRubble(tile.getWallObject());
				}
				if (tile.getDecorativeObject() != null)
				{
					addShortcutIfRubble(tile.getDecorativeObject());
				}
			}
		}
		for (NPC npc : wv.npcs())
		{
			if (npc != null)
			{
				addNpc(npc);
			}
		}
		log.debug("Scene scan: {} shortcuts, {} large remains, {} parts, {} huge, {} guardians, {} landmarks, {} tiles, {} barriers",
			shortcuts.size(), largeRemains.size(), partsRemains.size(), hugeRemains.size(), portalGuardians.size(),
			landmarks.size(), cellTiles.size(), barrierNpcs.size());
	}

	@Subscribe
	public void onGameStateChanged(GameStateChanged event)
	{
		switch (event.getGameState())
		{
			case LOADING:
				resetScene();
				break;
			case LOGIN_SCREEN:
			case HOPPING:
				reset();
				break;
			case LOGGED_IN:
				clientThread.invokeLater(this::primeFromClient);
				break;
			default:
				break;
		}
	}

	@Subscribe
	public void onScriptPreFired(ScriptPreFired event)
	{
		if (event.getScriptId() != HUD_SCRIPT || event.getScriptEvent() == null)
		{
			return;
		}
		Object[] args = event.getScriptEvent().getArguments();
		if (args == null || args.length < 12)
		{
			return;
		}
		try
		{
			hudElemental = toInt(args[1]);
			hudCatalytic = toInt(args[2]);
			hudPower = toInt(args[3]);
			hudMaxPower = toInt(args[4]);
			int portalLocation = toInt(args[5]);
			hudElementalIndex = toInt(args[6]);
			hudCatalyticIndex = toInt(args[7]);
			hudGuardians = toInt(args[8]);
			mostGuardians = phase == GamePhase.ACTIVE ? Math.max(mostGuardians, hudGuardians) : hudGuardians;
			hudGuardiansMax = toInt(args[9]);
			hudGuardianTicks = toInt(args[10]);
			hudPortalTicks = toInt(args[11]);
			hudTick = client.getTickCount();
			if (awayTooLong && phase != GamePhase.COUNTDOWN && phase != GamePhase.WAITING)
			{
				// Whatever is going on now, the clock and the portals of the game left are not to be relied on.
				forgetGame();
				phase = GamePhase.WAITING;
				hudPortalLocation = -1;
			}
			else if (phase == GamePhase.ENDED && hudPower > 0 && hudPower < hudMaxPower)
			{
				forgetGame();
				hudPortalLocation = -1;
			}
			awayTooLong = false;
			correctStartFromHud();
			if (portalLocation > 0 && hudPortalLocation <= 0)
			{
				lastPortalSpawnTick = hudTick;
				anyPortalThisGame = true;
			}
			hudPortalLocation = portalLocation;
			portalOpen = portalLocation > 0;
			if (portalOpen)
			{
				// The HUD counts it down from the tick after it has opened.
				// The HUD stops counting a tick or two before the portal is gone: it closes now, not at a time unknown.
				portalClosesTick = hudPortalTicks >= 0 ? hudTick + hudPortalTicks : lastPortalSpawnTick == hudTick ? hudTick + PORTAL_OPEN_TICKS
					: portalClosesTick >= 0 && portalClosesTick <= hudTick + 2 ? portalClosesTick : -1;
			}
			updatePhaseFromHud();
		}
		catch (NumberFormatException ex)
		{
			log.debug("Unparseable HUD args", ex);
		}
	}

	// Joined during the opening, "The rift becomes active!" comes on entering. The countdown to the first altars gives the start.
	private void correctStartFromHud()
	{
		// Turned on during the opening it has not heard the start: no pair of altars is open for longer than this.
		if (!openingUnderway && phase == GamePhase.ACTIVE && hudGuardianTicks > ALTAR_TICKS + 2 && hudGuardianTicks <= FIRST_ALTARS_TICKS)
		{
			openingUnderway = true;
			gameStartTick = hudTick + hudGuardianTicks - FIRST_ALTARS_TICKS;
		}
		if (!openingUnderway || phase != GamePhase.ACTIVE || hudGuardianTicks <= 0 || hudGuardianTicks > FIRST_ALTARS_TICKS)
		{
			return;
		}
		int start = hudTick + hudGuardianTicks - FIRST_ALTARS_TICKS;
		if (gameStartTick - start > JOINED_LATE_TICKS)
		{
			gameStartTick = start;
		}
	}

	/** Until the altars change, to the tenth of a second, as "12.3"; empty if unknown. */
	public String altarCountdown()
	{
		if (hudGuardianTicks < 0)
		{
			return "";
		}
		return tenths(altarTicksLeft(client.getTickCount()), (System.nanoTime() - tickNanos) / 1_000_000);
	}

	// The HUD is updated before the client counts the tick it belongs to, so it is a tick less old than it looks. In recorded
	// games the altars close every 33 ticks from the attack on, and the first "dormant" comes on that very tick.
	private int altarTicksLeft(int tick)
	{
		return hudGuardianTicks - Math.max(0, tick - hudTick - 1);
	}

	// A tick that takes longer than it should holds the countdown instead of setting it back with the next one.
	static String tenths(int ticks, long millisIntoTick)
	{
		long millis = Math.max(0, ticks * 600L - Math.max(0, Math.min(600, millisIntoTick)));
		return millis / 1000 + "." + millis % 1000 / 100;
	}

	private static int toInt(Object o)
	{
		return o instanceof Integer ? (Integer) o : Integer.parseInt(String.valueOf(o));
	}

	// Recover from missed chat messages or a mid-game enable.
	private void updatePhaseFromHud()
	{
		if (hudMaxPower <= 0)
		{
			return;
		}
		boolean complete = hudPower >= hudMaxPower;
		boolean lost = hudPower == 0 && hudPortalLocation == -1;
		boolean closed = hudPortalLocation == 0 && hudPower == 0 && hudPortalTicks == -1;
		if (complete || lost)
		{
			if (phase == GamePhase.ACTIVE)
			{
				phase = GamePhase.CLOSING;
				closingTick = client.getTickCount();
				fullTick = complete ? closingTick : -1;
			}
		}
		else if (closed)
		{
			if (phase == GamePhase.ACTIVE || phase == GamePhase.CLOSING)
			{
				phase = GamePhase.ENDED;
				gameEndTick = client.getTickCount();
			}
		}
		else if ((phase == GamePhase.WAITING || phase == GamePhase.ENDED)
			&& (hudPower > 0 || hudElementalIndex > 0 || hudCatalyticIndex > 0))
		{
			phase = GamePhase.ACTIVE;
			pointsCredited = false;
			gameLost = false;
		}
	}

	@Subscribe
	public void onChatMessage(ChatMessage event)
	{
		if (event.getType() != ChatMessageType.GAMEMESSAGE && event.getType() != ChatMessageType.SPAM)
		{
			return;
		}
		String msg = event.getMessage();
		int tick = client.getTickCount();
		Matcher countdown = COUNTDOWN.matcher(msg);
		if (countdown.find())
		{
			startAtTick = tick + Integer.parseInt(countdown.group(1)) * 10 / 6;
			// Never said during a game, so a game thought to be on was not: on an empty world the countdown stops when the
			// player leaves, and starts over on the way back in.
			if (phase == GamePhase.ACTIVE)
			{
				gameStartTick = UNKNOWN_TICK;
				openingUnderway = false;
			}
			// The game to come has had no portal and no altar yet, also after one that ended: the setup before it is an opening.
			lastPortalSpawnTick = -1;
			anyPortalThisGame = false;
			altarVisitedThisGame = false;
			phase = GamePhase.COUNTDOWN;
			learnBreak(startAtTick);
			return;
		}
		if (msg.contains("The rift becomes active!"))
		{
			learnBreak(tick);
			forgetGame();
			awayTooLong = false;
			phase = GamePhase.ACTIVE;
			gameStartTick = tick;
			openingUnderway = true;
			startAtTick = -1;
			return;
		}
		// Two minutes in, every game.
		if (msg.contains("Creatures from the Abyss begin their attack!") && phase == GamePhase.ACTIVE)
		{
			gameStartTick = tick - FIRST_ALTARS_TICKS;
			openingUnderway = false;
			return;
		}
		if (msg.contains("points for using cells this game"))
		{
			cellEnergyCapped = true;
			return;
		}
		// The rifts stay open for another 30 s all the same, and a message about that follows.
		if (msg.contains("The Great Guardian was defeated"))
		{
			gameLost = true;
			return;
		}
		if (msg.contains("The Portal Guardians will keep their rifts open for another 30 seconds"))
		{
			phase = GamePhase.CLOSING;
			closingTick = tick;
			fullTick = -1;
			return;
		}
		// Tempoross and Wintertodt say the same.
		if (msg.contains("You found some loot:") && locatePlayer() != Location.OUTSIDE)
		{
			if (savedElementalPoints > 0)
			{
				savedElementalPoints--;
			}
			if (savedCatalyticPoints > 0)
			{
				savedCatalyticPoints--;
			}
			savePoints();
			return;
		}
		Matcher total = REWARD_TOTAL.matcher(msg);
		if (total.find())
		{
			savedElementalPoints = Integer.parseInt(total.group(1).replace(",", ""));
			savedCatalyticPoints = Integer.parseInt(total.group(2).replace(",", ""));
			pointsCredited = true;
			savePoints();
			log.debug("Reward totals E {} / C {}; rewards varp {}", savedElementalPoints, savedCatalyticPoints,
				client.getVarpValue(VarPlayerID.GOTR_REWARDS_PERM));
		}
	}

	@Subscribe
	public void onGameObjectSpawned(GameObjectSpawned event)
	{
		sceneVersion++;
		addGameObject(event.getGameObject());
	}

	private void addGameObject(GameObject object)
	{
		int id = object.getId();
		Altar guardian = Altar.fromPortalGuardian(id);
		if (guardian != null)
		{
			portalGuardians.put(guardian, object);
			return;
		}
		Altar altar = Altar.fromAltarObject(id);
		if (altar != null)
		{
			altarObjects.put(altar, object);
			return;
		}
		if (Altar.fromExitPortal(id) != null)
		{
			altarExits.add(object);
			return;
		}
		if (PORTAL_OBJECTS.contains(id))
		{
			if (inHugeRemains(object.getWorldLocation()))
			{
				hugeExitPortal = object;
				return;
			}
			portal = object;
			if (!anyPortalThisGame && phase == GamePhase.ACTIVE)
			{
				lastPortalSpawnTick = client.getTickCount();
				anyPortalThisGame = true;
			}
			return;
		}
		if (addShortcutIfRubble(object))
		{
			return;
		}
		if (PARTS_OBJECTS.contains(id))
		{
			partsRemains.add(object);
		}
		else if (id == ObjectID.GOTR_ESSENCE_TIER_2)
		{
			largeRemains.add(object);
		}
		else if (id == ObjectID.GOTR_ESSENCE_TIER_3 || id == ObjectID.GOTR_FALLEN_GUARDIAN)
		{
			hugeRemains.add(object);
		}
		else if (LANDMARK_OBJECTS.contains(id))
		{
			landmarks.put(id, object);
		}
		else if (isPortalNamed(object))
		{
			altarExits.add(object);
		}
	}

	@Subscribe
	public void onGameObjectDespawned(GameObjectDespawned event)
	{
		sceneVersion++;
		GameObject object = event.getGameObject();
		int id = object.getId();
		Altar guardian = Altar.fromPortalGuardian(id);
		if (guardian != null)
		{
			portalGuardians.remove(guardian, object);
			return;
		}
		Altar altar = Altar.fromAltarObject(id);
		if (altar != null)
		{
			altarObjects.remove(altar, object);
		}
		else if (altarExits.remove(object))
		{
			return;
		}
		else if (portal == object)
		{
			portal = null;
		}
		else if (hugeExitPortal == object)
		{
			hugeExitPortal = null;
		}
		else
		{
			partsRemains.remove(object);
			largeRemains.remove(object);
			hugeRemains.remove(object);
			shortcuts.remove(object);
			landmarks.remove(id, object);
		}
	}

	@Subscribe
	public void onGroundObjectSpawned(GroundObjectSpawned event)
	{
		sceneVersion++;
		addGroundObject(event.getGroundObject());
	}

	private void addGroundObject(GroundObject object)
	{
		addShortcutIfRubble(object);
		if (isCellTile(object.getId()))
		{
			cellTiles.put(object.getWorldLocation(), object);
			barrierMemory.tile(object.getWorldLocation(), object.getId(), config.strategy() == Strategy.SOLO);
		}
	}

	@Subscribe
	public void onGroundObjectDespawned(GroundObjectDespawned event)
	{
		sceneVersion++;
		GroundObject object = event.getGroundObject();
		shortcuts.remove(object);
		if (isCellTile(object.getId()))
		{
			cellTiles.remove(object.getWorldLocation(), object);
		}
	}

	// Wall and decorative scenery can be the rubble too.
	@Subscribe
	public void onWallObjectSpawned(WallObjectSpawned event)
	{
		sceneVersion++;
		addShortcutIfRubble(event.getWallObject());
	}

	@Subscribe
	public void onWallObjectDespawned(WallObjectDespawned event)
	{
		sceneVersion++;
		shortcuts.remove(event.getWallObject());
	}

	@Subscribe
	public void onDecorativeObjectSpawned(DecorativeObjectSpawned event)
	{
		sceneVersion++;
		addShortcutIfRubble(event.getDecorativeObject());
	}

	@Subscribe
	public void onDecorativeObjectDespawned(DecorativeObjectDespawned event)
	{
		sceneVersion++;
		shortcuts.remove(event.getDecorativeObject());
	}

	private boolean addShortcutIfRubble(TileObject object)
	{
		int id = object.getId();
		if (!SHORTCUT_OBJECTS.contains(id))
		{
			return false;
		}
		if (!shortcuts.contains(object))
		{
			log.debug("Shortcut object {} at {}", id, object.getWorldLocation());
			shortcuts.add(object);
		}
		return true;
	}

	// Some altar rooms have additional exit objects. Limit the name fallback to GOTR visits.
	private boolean isPortalNamed(GameObject object)
	{
		if (object.getWorldLocation().getRegionID() == TEMPLE_REGION
			|| (phase != GamePhase.ACTIVE && phase != GamePhase.CLOSING && !hudVisible()))
		{
			return false;
		}
		ObjectComposition def = client.getObjectDefinition(object.getId());
		return def != null && "Portal".equals(def.getName());
	}

	@Nullable
	public GameObject getAltarObject()
	{
		Player player = client.getLocalPlayer();
		Altar altar = nearestAltar(altarObjects, player == null ? null : player.getWorldLocation());
		return altar == null ? null : altarObjects.get(altar);
	}

	@Nullable
	static Altar nearestAltar(Map<Altar, GameObject> loaded, @Nullable WorldPoint from)
	{
		Altar best = null;
		int bestDist = Integer.MAX_VALUE;
		for (Map.Entry<Altar, GameObject> entry : loaded.entrySet())
		{
			int d = from == null ? 0 : entry.getValue().getWorldLocation().distanceTo2D(from);
			if (d < bestDist)
			{
				bestDist = d;
				best = entry.getKey();
			}
		}
		return best;
	}

	// From the player to the tile beside the altar.
	private static int altarDistance(@Nullable GameObject altar, @Nullable WorldPoint from)
	{
		return altar == null || from == null ? 0 : Math.max(0, altar.getWorldLocation().distanceTo2D(from) - altar.sizeX() / 2 - 1);
	}

	// Use the arrival position to avoid switching exits as the player moves.
	@Nullable
	public GameObject getAltarExit()
	{
		if (altarExits.isEmpty())
		{
			return null;
		}
		WorldPoint from = altarArrival;
		if (from == null && client.getLocalPlayer() != null)
		{
			from = client.getLocalPlayer().getWorldLocation();
		}
		GameObject best = null;
		int bestDist = Integer.MAX_VALUE;
		for (GameObject exit : altarExits)
		{
			int d = from == null ? 0 : exit.getWorldLocation().distanceTo2D(from);
			if (d < bestDist)
			{
				bestDist = d;
				best = exit;
			}
		}
		return best;
	}

	private static boolean isCellTile(int id)
	{
		return BROKEN_TILES.contains(id) || EMPTY_TILES.contains(id) || CellTier.fromTileObject(id) != null;
	}

	@Subscribe
	public void onNpcSpawned(NpcSpawned event)
	{
		addNpc(event.getNpc());
	}

	private void addNpc(NPC npc)
	{
		int id = npc.getId();
		if (id == NpcID.GOTR_REWARD_TRADER)
		{
			rewardTrader = npc;
		}
		if (id == NpcID.GOTR_GREAT_GUARDIAN)
		{
			greatGuardian = npc;
			greatGuardianCentre = npc.getWorldLocation();
			greatGuardianSize = npc.getComposition() == null ? 1 : Math.max(1, npc.getComposition().getSize());
		}
		else if (CORDELIA_NPCS.contains(id))
		{
			cordelia = npc;
		}
		else if (CellTier.fromBarrierNpc(id) != null)
		{
			barrierNpcs.put(npc.getIndex(), npc);
			barrierMemory.appeared(cellTileNear(npc.getWorldLocation()), client.getTickCount());
		}
		else if (CellTier.fromGuardianNpc(id) != null)
		{
			guardianNpcs.put(npc.getIndex(), npc);
			guardianRoster.seen(npc.getIndex(), CellTier.fromGuardianNpc(id));
		}
	}

	@Subscribe
	public void onNpcDespawned(NpcDespawned event)
	{
		NPC npc = event.getNpc();
		if (npc == rewardTrader)
		{
			rewardTrader = null;
		}
		if (npc == greatGuardian)
		{
			greatGuardian = null;
		}
		else if (npc == cordelia)
		{
			cordelia = null;
		}
		else if (barrierNpcs.remove(npc.getIndex()) == null && CellTier.fromGuardianNpc(npc.getId()) != null)
		{
			guardianNpcs.remove(npc.getIndex());
			guardianRoster.outOfView(npc.getIndex(), npc.isDead());
		}
	}

	@Subscribe
	public void onMenuOptionClicked(MenuOptionClicked event)
	{
		if (!"Fill".equals(event.getMenuOption()))
		{
			return;
		}
		PouchType pouch = PouchType.fromItem(event.getItemId());
		Integer stored = pouch == null ? null : pouchStored.get(pouch);
		if (stored != null)
		{
			fillClicked = pouch;
			fillClickTick = client.getTickCount();
			fillClickStored = stored;
			fillClickEssence = essence;
		}
	}

	@Subscribe
	public void onItemContainerChanged(ItemContainerChanged event)
	{
		if (event.getContainerId() == InventoryID.WORN)
		{
			readEquipment(event.getItemContainer());
		}
	}

	private void readInventory(@Nullable ItemContainer container)
	{
		Item[] items = container == null ? null : container.getItems();
		if (Arrays.equals(inventoryItems, items))
		{
			return;
		}
		inventoryItems = items;
		fragments = 0;
		essence = 0;
		elementalStones = 0;
		catalyticStones = 0;
		polyElementalStones = 0;
		polyCatalyticStones = 0;
		chargedCell = null;
		unchargedCells = 0;
		chisel = false;
		pickaxeInInventory = false;
		runePouch = false;
		abyssalPearl = false;
		abyssalPearls = 0;
		talismans.clear();
		combinationTalismans.clear();
		runeStacks.clear();
		runeSlots.clear();
		runeNames.clear();
		pouchesPresent.clear();
		int used = 0;
		if (items == null)
		{
			freeSlots = INVENTORY_SIZE;
			return;
		}
		for (int slot = 0; slot < items.length; slot++)
		{
			int id = items[slot].getId();
			int qty = items[slot].getQuantity();
			if (id <= 0 || qty <= 0)
			{
				continue;
			}
			used++;
			bindingNecklaceSeen |= id == ItemID.MAGIC_EMERALD_NECKLACE;
			switch (id)
			{
				case ItemID.GOTR_GUARDIAN_FRAGMENT:
					fragments += qty;
					continue;
				case ItemID.GOTR_GUARDIAN_ESSENCE:
					essence += qty;
					continue;
				case ItemID.GOTR_GUARDIAN_STONE_ELEMENTAL:
					elementalStones += qty;
					continue;
				case ItemID.GOTR_GUARDIAN_STONE_CATALYTIC:
					catalyticStones += qty;
					continue;
				case ItemID.GOTR_GUARDIAN_STONE_POLYELEMENTAL:
					polyElementalStones += qty;
					continue;
				case ItemID.GOTR_GUARDIAN_STONE_POLYCATALYTIC:
					polyCatalyticStones += qty;
					continue;
				case ItemID.GOTR_CELL_UNCHARGED:
					unchargedCells += qty;
					continue;
				case ItemID.ABYSSAL_PEARL:
					abyssalPearl = true;
					abyssalPearls += qty;
					continue;
				case ItemID.CHISEL:
				case ItemID.JEWELLERS_CHISEL:
					chisel = true;
					continue;
				case ItemID.AIR_TALISMAN:
					combinationTalismans.add(Altar.AIR);
					continue;
				case ItemID.WATER_TALISMAN:
					combinationTalismans.add(Altar.WATER);
					continue;
				default:
					break;
			}
			CellTier cell = CellTier.fromCellItem(id);
			if (cell != null)
			{
				chargedCell = cell;
				continue;
			}
			Altar talisman = Altar.fromTalisman(id);
			if (talisman != null)
			{
				talismans.add(talisman);
				continue;
			}
			PouchType pouch = PouchType.fromItem(id);
			if (pouch != null)
			{
				pouchesPresent.put(pouch, PouchType.isDegradedItem(id));
				continue;
			}
			if (RUNE_POUCH_ITEMS.contains(id))
			{
				runePouch = true;
				continue;
			}
			Altar rune = Altar.fromRune(id);
			CombinationRune combination = rune == null ? CombinationRune.fromRune(id) : null;
			if (rune != null || combination != null)
			{
				runeStacks.merge(id, qty, Integer::sum);
				runeSlots.merge(id, 1 << slot, (a, b) -> a | b);
				runeNames.put(id, (rune != null ? rune.getLabel() : combination.getLabel()).toLowerCase(Locale.ROOT));
				continue;
			}
			String name = itemName(id);
			if (name.endsWith(" rune"))
			{
				runeStacks.merge(id, qty, Integer::sum);
				runeSlots.merge(id, 1 << slot, (a, b) -> a | b);
				runeNames.put(id, name.substring(0, name.length() - " rune".length()));
			}
			else if (name.contains("pickaxe"))
			{
				pickaxeInInventory = true;
			}
		}
		freeSlots = Math.max(0, INVENTORY_SIZE - used);
	}

	private void readEquipment(@Nullable ItemContainer container)
	{
		bindingNecklaceWorn = false;
		airStaff = false;
		pickaxeWorn = false;
		pouchesKept = false;
		if (container == null)
		{
			return;
		}
		for (Item item : container.getItems())
		{
			int id = item.getId();
			if (id <= 0)
			{
				continue;
			}
			if (id == ItemID.MAGIC_EMERALD_NECKLACE)
			{
				bindingNecklaceWorn = true;
				bindingNecklaceSeen = true;
				continue;
			}
			airStaff |= AIR_STAVES.contains(id);
			String name = itemName(id);
			if (name.contains("pickaxe"))
			{
				pickaxeWorn = true;
			}
			if (keepsPouches(name))
			{
				pouchesKept = true;
			}
		}
	}

	/**
	 * Essence pouches do not wear while a Runecraft cape, a max cape of any kind or an abyssal lantern lit with redwood logs is worn
	 * (OSRS Wiki, Essence pouch and Abyssal lantern). Only worn: a cape at 99 Runecraft left in the bank keeps nothing.
	 */
	static boolean keepsPouches(String name)
	{
		return name.startsWith("runecraft cape") || name.contains("max cape") || name.equals("abyssal lantern (redwood logs)");
	}

	private String itemName(int id)
	{
		ItemComposition comp = itemManager.getItemComposition(id);
		return comp.getName() == null ? "" : comp.getName().toLowerCase(Locale.ROOT);
	}

	public void tick()
	{
		tickNanos = System.nanoTime();
		int tick = client.getTickCount();
		if (scanPending && client.getLocalPlayer() != null)
		{
			scanPending = false;
			scannedOnce = true;
			scanScene();
		}
		Location location = locatePlayer();
		ticksAway = location == Location.OUTSIDE || location == Location.LOBBY ? ticksAway + 1 : 0;
		awayTooLong |= ticksAway >= AWAY_TICKS;
		if (!Objects.equals(pointsProfile, configManager.getRSProfileKey()))
		{
			pointsProfile = configManager.getRSProfileKey();
			loadPoints();
		}
		if (location == Location.OUTSIDE)
		{
			// Pouches filled away from here, at a bank say, say nothing about their capacity.
			pouchStored.clear();
			return;
		}
		if (location == Location.ALTAR_ROOM && phase == GamePhase.ACTIVE)
		{
			altarVisitedThisGame = true;
		}
		playedGame = location != Location.LOBBY && (playedGame || phase == GamePhase.ACTIVE);
		// Poll once after container events, before sampling rates, to recover missed updates.
		readInventory(client.getItemContainer(InventoryID.INV));
		observePouches(tick);
		if (questCheckedTick < 0 || tick - questCheckedTick >= QUEST_REFRESH_TICKS)
		{
			refreshQuestLocks();
			questCheckedTick = tick;
		}
		observeRates();
		observeActiveGuardians();
		for (NPC npc : barrierNpcs.values())
		{
			int ratio = npc.getHealthRatio();
			int scale = npc.getHealthScale();
			barrierMemory.inView(cellTileNear(npc.getWorldLocation()), ratio >= 0 && scale > 0 ? ratio * 100 / scale : -1, tick);
		}
		for (NPC npc : guardianNpcs.values())
		{
			if (npc.getHealthRatio() >= 0 && npc.getHealthScale() > 0)
			{
				guardianRoster.health(npc.getIndex(), npc.getHealthRatio() * 100 / npc.getHealthScale());
			}
		}
		Widget text = client.getWidget(InterfaceID.Messagebox.TEXT);
		if (text != null && text.getText() != null)
		{
			Matcher m = CHECK_POINTS.matcher(text.getText());
			if (m.find())
			{
				savedCatalyticPoints = Integer.parseInt(m.group(1));
				savedElementalPoints = Integer.parseInt(m.group(2));
				savePoints();
			}
		}
		Widget portalText = client.getWidget(InterfaceID.GotrHud.PORTAL_POSITION);
		if (portalText != null && !portalText.isHidden() && portalText.getText() != null)
		{
			portalDirection = portalText.getText().trim();
		}
		else
		{
			portalDirection = null;
		}
		if (phase == GamePhase.COUNTDOWN && startAtTick >= 0 && tick > startAtTick + 20)
		{
			// The start message was missed (chat filtered), if the Great Guardian has any power. Without, nobody was there as
			// the countdown ran out, and no game began.
			boolean started = hudTick > startAtTick && hudPower > 0;
			if (started)
			{
				pointsCredited = false;
				gameLost = false;
				cellEnergyCapped = false;
			}
			phase = started ? GamePhase.ACTIVE : GamePhase.WAITING;
			gameStartTick = started ? startAtTick : UNKNOWN_TICK;
			startAtTick = -1;
		}
		int closeTick = closingTick >= 0 ? closingTick + CLOSING_SECONDS * 10 / 6 : -1;
		if (phase == GamePhase.CLOSING && closeTick >= 0 && tick > closeTick + 10)
		{
			// The rifts have shut whether or not the HUD showed it: the round is over and its
			// points have been credited.
			phase = GamePhase.ENDED;
			gameEndTick = closeTick;
		}
	}

	// Quest.getState runs a client script; cache the results.
	private void refreshQuestLocks()
	{
		if (client.getGameState() != GameState.LOGGED_IN)
		{
			return;
		}
		Set<Altar> locked = new HashSet<>();
		for (Altar altar : Altar.values())
		{
			Quest quest = altar.getRequiredQuest();
			if (quest != null && quest.getState(client) != QuestState.FINISHED)
			{
				locked.add(altar);
			}
		}
		questLockedAltars = ImmutableSet.copyOf(locked);
	}

	/**
	 * Notes what each pouch holds and learns a degraded pouch's capacity by seeing it full: a
	 * fill that left essence in the inventory, or a Fill that moved nothing. The degradation
	 * counters give the capacity directly; this covers a pouch that holds less than they say.
	 */
	private void observePouches(int tick)
	{
		Set<PouchType> rose = EnumSet.noneOf(PouchType.class);
		int added = 0;
		for (PouchType type : PouchType.values())
		{
			Boolean degraded = pouchesPresent.get(type);
			if (degraded == null || !degraded)
			{
				// Gone, intact or repaired: whatever it held when full no longer applies.
				pouchSeenFull.remove(type);
			}
			if (degraded == null)
			{
				pouchStored.remove(type);
				continue;
			}
			int stored = client.getVarbitValue(type.getVarbitId());
			Integer previous = pouchStored.put(type, stored);
			if (previous != null && stored > previous)
			{
				rose.add(type);
				added += stored - previous;
			}
		}
		// Every essence that left the inventory went into a pouch and some is left over, so each
		// pouch that took essence could take no more.
		if (added > 0 && pouchEssence - essence == added && essence > 0)
		{
			for (PouchType type : rose)
			{
				if (pouchesPresent.get(type))
				{
					pouchSeenFull.put(type, pouchStored.get(type));
				}
			}
		}
		if (fillClicked != null && tick - fillClickTick >= 2)
		{
			Integer stored = pouchStored.get(fillClicked);
			if (stored != null && stored == fillClickStored && essence > 0 && essence <= fillClickEssence
				&& Boolean.TRUE.equals(pouchesPresent.get(fillClicked)))
			{
				pouchSeenFull.put(fillClicked, stored);
			}
			fillClicked = null;
		}
		pouchEssence = essence;
	}

	private int pouchWear(PouchType type)
	{
		return type.getDegradationVarp() >= 0 ? client.getVarpValue(type.getDegradationVarp())
			: type.getDegradationVarbit() >= 0 ? client.getVarbitValue(type.getDegradationVarbit()) : 0;
	}

	private int pouchCapacity(PouchType type, int runecraftLevel, boolean degraded, int stored)
	{
		// The item says whether the pouch is degraded at all; the counter says how far.
		int stage = 0;
		if (degraded)
		{
			stage = Math.max(1, type.stage(pouchWear(type)));
		}
		int capacity = type.capacity(runecraftLevel, stage);
		Integer full = pouchSeenFull.get(type);
		if (full != null)
		{
			capacity = Math.min(capacity, full);
		}
		return Math.max(capacity, stored);
	}

	// Object animations update before the HUD script on altar rotations.
	private void observeActiveGuardians()
	{
		Altar elemental = null;
		Altar catalytic = null;
		boolean any = false;
		for (Map.Entry<Altar, GameObject> entry : portalGuardians.entrySet())
		{
			Renderable renderable = entry.getValue().getRenderable();
			if (!(renderable instanceof DynamicObject))
			{
				continue;
			}
			any = true;
			Animation anim = ((DynamicObject) renderable).getAnimation();
			if (anim != null && anim.getId() == AnimationID.STATUE_RUNESTONE01_ACTIVE)
			{
				if (entry.getKey().getAlignment() == Alignment.ELEMENTAL)
				{
					elemental = entry.getKey();
				}
				else
				{
					catalytic = entry.getKey();
				}
			}
		}
		// Back in the temple the statues stand still for a tick or two; until they move the HUD has it right, unless its
		// pair has run out. Before the first altars open it shows them greyed out.
		guardiansObserved = any && (elemental != null || catalytic != null || openingUnderway || hudTick < 0 || altarTicksLeft(client.getTickCount()) <= 0);
		pairChanged = (elemental != null || catalytic != null) && (elemental != observedElemental || catalytic != observedCatalytic);
		observedElemental = elemental;
		observedCatalytic = catalytic;
	}

	private int altarSeconds(int tick)
	{
		if (hudGuardianTicks < 0)
		{
			return -1;
		}
		int left = altarTicksLeft(tick);
		// The statues change a tick before the HUD, whose countdown is still that of the pair before.
		return ticksToSeconds(left <= 0 && guardiansObserved && pairChanged ? ALTAR_TICKS : Math.max(0, left));
	}

	// The stones leave the inventory a tick or two before the power goes up: without them the load that wins seemed too small.
	private int power()
	{
		int since = client.getTickCount() - handedInTick;
		return handedInTick >= 0 && since >= 0 && since < HAND_IN_SHOWN_TICKS && hudPower <= powerAtHandIn && hudPower > 0
			? Math.min(hudMaxPower, hudPower + handedIn) : hudPower;
	}

	// Ignore negative inventory deltas caused by pouch transfers.
	private void observeRates()
	{
		Player player = client.getLocalPlayer();
		int fragDelta = fragments - lastFragments;
		int essDelta = essence - lastEssence;
		lastFragments = fragments;
		lastEssence = essence;
		if (player == null)
		{
			return;
		}
		int stones = elementalStones + catalyticStones + polyElementalStones + polyCatalyticStones;
		if (stones < lastStones)
		{
			rates.noteOwnHandIn(client.getTickCount());
			handedIn = lastStones - stones;
			handedInTick = client.getTickCount();
			// As it was a tick ago: now and then the power goes up in the tick the stones leave.
			powerAtHandIn = powerLastTick;
		}
		lastStones = stones;
		powerLastTick = hudPower;
		if (hudTick >= 0 && hudMaxPower > 0 && phase == GamePhase.ACTIVE)
		{
			rates.samplePower(client.getTickCount(), hudPower);
			massClose.sample(client.getTickCount(), hudPower, hudMaxPower);
		}
		RateTracker.Activity activity = RateTracker.Activity.NONE;
		if (player.getAnimation() != -1)
		{
			WorldPoint at = player.getWorldLocation();
			if (near(at, landmarks.get(ObjectID.GOTR_WORKBENCH), 3))
			{
				activity = RateTracker.Activity.CRAFTING_ESSENCE;
			}
			else if (nearAny(at, hugeRemains, 4))
			{
				activity = RateTracker.Activity.MINING_HUGE;
			}
			else if (nearAny(at, largeRemains, 3))
			{
				activity = RateTracker.Activity.MINING_LARGE;
			}
			else if (nearAny(at, partsRemains, 3))
			{
				activity = RateTracker.Activity.MINING_PARTS;
			}
		}
		rates.tick(activity, fragDelta, essDelta);
	}

	private static boolean near(WorldPoint at, @Nullable GameObject object, int tiles)
	{
		return object != null && object.getWorldLocation().distanceTo2D(at) <= tiles + 1;
	}

	private static boolean nearAny(WorldPoint at, List<GameObject> objects, int tiles)
	{
		for (GameObject object : objects)
		{
			if (near(at, object, tiles))
			{
				return true;
			}
		}
		return false;
	}

	public Snapshot snapshot()
	{
		Player player = client.getLocalPlayer();
		WorldPoint where = player == null ? null : player.getWorldLocation();
		Location location = locate(where);
		followJoining(location);
		if (location == Location.OUTSIDE)
		{
			lastLocation = location;
			return Snapshot.OUTSIDE;
		}
		if (location == Location.ALTAR_ROOM && lastLocation != Location.ALTAR_ROOM)
		{
			altarArrival = where;
		}
		lastLocation = location;
		int tick = client.getTickCount();
		int rc = client.getBoostedSkillLevel(Skill.RUNECRAFT);

		int elemental = hudTick >= 0 ? hudElemental : client.getVarbitValue(VarbitID.GOTR_ELEMENTAL_EARNED_THIS_GAME);
		int catalytic = hudTick >= 0 ? hudCatalytic : client.getVarbitValue(VarbitID.GOTR_CATALYTIC_EARNED_THIS_GAME);

		List<PouchState> pouches = new ArrayList<>();
		List<String> wearing = new ArrayList<>();
		for (Map.Entry<PouchType, Boolean> entry : pouchesPresent.entrySet())
		{
			PouchType type = entry.getKey();
			if (type.getLevelRequired() > rc)
			{
				// One that cannot be used yet holds nothing for the game, even with essence from before in it.
				continue;
			}
			boolean degraded = entry.getValue();
			int stored = client.getVarbitValue(type.getVarbitId());
			pouches.add(new PouchState(type, stored, pouchCapacity(type, rc, degraded, stored), degraded));
			// Nor while something that keeps them is worn; one already degraded still wants its repair.
			if (!degraded && !pouchesKept && type.wearsOutSoon(pouchWear(type), type.capacity(rc, 0)))
			{
				wearing.add(type.name().toLowerCase(Locale.ROOT));
			}
		}

		// Going by the barriers in view alone, one out of view would seem to be gone.
		List<BarrierState> barriers = new ArrayList<>();
		boolean alone = config.strategy() == Strategy.SOLO;
		for (GroundObject tile : cellTiles.values())
		{
			CellTier tier = CellTier.fromTileObject(tile.getId());
			if (tier != null)
			{
				WorldPoint at = tile.getWorldLocation();
				barriers.add(new BarrierState(at, tier, barrierMemory.healthAt(at, tick, alone), barrierMemory.estimateAt(at, tick, alone)));
			}
		}
		for (NPC npc : barrierNpcs.values())
		{
			WorldPoint at = cellTileNear(npc.getWorldLocation());
			CellTier tier = CellTier.fromBarrierNpc(npc.getId());
			if (tier != null && !cellTiles.containsKey(at))
			{
				barriers.add(new BarrierState(at, tier, barrierMemory.healthAt(at, tick, alone), barrierMemory.estimateAt(at, tick, alone)));
			}
		}
		List<WorldPoint> emptyTiles = new ArrayList<>();
		List<WorldPoint> brokenTiles = new ArrayList<>();
		for (GroundObject tile : cellTiles.values())
		{
			if (EMPTY_TILES.contains(tile.getId()))
			{
				emptyTiles.add(tile.getWorldLocation());
			}
			else if (BROKEN_TILES.contains(tile.getId()))
			{
				brokenTiles.add(tile.getWorldLocation());
			}
		}
		Map<Altar, WorldPoint> guardianPoints = new EnumMap<>(Altar.class);
		for (Map.Entry<Altar, GameObject> entry : portalGuardians.entrySet())
		{
			guardianPoints.put(entry.getKey(), entry.getValue().getWorldLocation());
		}
		if (alone && location == Location.ALTAR_ROOM)
		{
			// The temple is another scene: from in here its barriers would all seem to be gone.
			barriers = templeBarriers;
			emptyTiles = templeEmptyTiles;
			brokenTiles = templeBrokenTiles;
			guardianPoints = templeGuardianPoints;
		}
		else if (location == Location.TEMPLE)
		{
			templeBarriers = barriers;
			templeEmptyTiles = emptyTiles;
			templeBrokenTiles = brokenTiles;
			templeGuardianPoints = guardianPoints;
		}

		List<String> depositable = new ArrayList<>();
		int baseCount = 0;
		Altar baseRune = baseRuneCarried();
		Set<String> keep = runesToKeep();
		List<String> locked = new ArrayList<>();
		ImmutableMap.Builder<Integer, String> toLock = ImmutableMap.builder();
		int lockedSlots = client.getVarpValue(VarPlayerID.BANK_LOCKED_SLOTS);
		for (Map.Entry<Integer, Integer> stack : runeStacks.entrySet())
		{
			String name = runeNames.get(stack.getKey());
			// With combination runes turned off, or no binding necklace to make them with, the base runes are runes like any other.
			boolean base = config.combinationRunes() && bindingNecklaceSeen && baseRune != null && stack.getKey() == baseRune.getRuneItemId();
			if (base)
			{
				baseCount = stack.getValue();
			}
			if ((runeSlots.get(stack.getKey()) & ~lockedSlots) == 0)
			{
				locked.add(name);
			}
			else if (keep.contains(name))
			{
				toLock.put(stack.getKey(), name);
			}
			else if (!base)
			{
				depositable.add(name);
			}
		}

		int sinceStart = phase == GamePhase.ACTIVE && gameStartTick != UNKNOWN_TICK ? ticksToSeconds(tick - gameStartTick) : -1;
		int toStart = phase == GamePhase.COUNTDOWN && startAtTick >= 0 ? Math.max(0, ticksToSeconds(startAtTick - tick)) : -1;
		int toNextGame = secondsToNextGame(tick, toStart);
		int sinceLastPortal = lastPortalSpawnTick >= 0 ? ticksToSeconds(tick - lastPortalSpawnTick) : -1;
		int toNextPortal = -1;
		if (phase == GamePhase.ACTIVE && !portalOpen)
		{
			if (!anyPortalThisGame && sinceStart >= 0)
			{
				toNextPortal = Math.max(0, FIRST_PORTAL_SECONDS - sinceStart);
			}
			else if (sinceLastPortal >= 0)
			{
				toNextPortal = Math.max(0, PORTAL_INTERVAL_SECONDS - sinceLastPortal);
			}
		}
		int altarSeconds = altarSeconds(tick);
		// The portal object remains authoritative after HUD updates stop.
		boolean portalStanding = portalOpen || portal != null;
		int portalSeconds = portalStanding && portalClosesTick >= 0 ? Math.max(0, ticksToSeconds(portalClosesTick - tick)) : -1;
		boolean useObserved = guardiansObserved && location == Location.TEMPLE;

		return Snapshot.builder()
			.location(location)
			.altarRoom(location == Location.ALTAR_ROOM ? nearestAltar(altarObjects, where) : null)
			.altarDistance(location == Location.ALTAR_ROOM ? altarDistance(getAltarObject(), where) : 0)
			.playerLocation(where)
			.phase(phase)
			.secondsToStart(toStart)
			.secondsSinceStart(sinceStart)
			.secondsToNextGame(toNextGame)
			.elementalEnergy(elemental)
			.catalyticEnergy(catalytic)
			.power(power())
			.maxPower(hudMaxPower)
			.activeElemental(useObserved ? observedElemental : Altar.fromHud(Alignment.ELEMENTAL, hudElementalIndex))
			.activeCatalytic(useObserved ? observedCatalytic : Altar.fromHud(Alignment.CATALYTIC, hudCatalyticIndex))
			.altarSecondsRemaining(altarSeconds)
			.portalOpen(portalStanding)
			.portalSecondsRemaining(portalSeconds)
			.portalDirection(portalDirection)
			.secondsSinceLastPortal(sinceLastPortal)
			.secondsToNextPortal(toNextPortal)
			.anyPortalThisGame(anyPortalThisGame)
			.altarVisitedThisGame(altarVisitedThisGame)
			.joinedPercent(joinedPercent)
			.cellEnergyCapped(cellEnergyCapped)
			.guardiansActive(hudGuardians)
			.guardianFallen(hudGuardians < mostGuardians)
			.guardianTiers(guardianRoster.standing(hudGuardians))
			.guardians(guardianRoster.guardians(hudGuardians))
			.guardianHealth(guardianRoster.lowestHealth())
			.guardiansMax(hudGuardiansMax > 0 ? hudGuardiansMax : 10)
			.fragments(fragments)
			.essence(essence)
			.elementalStones(elementalStones)
			.catalyticStones(catalyticStones)
			.polyElementalStones(polyElementalStones)
			.polyCatalyticStones(polyCatalyticStones)
			.chargedCell(chargedCell)
			.unchargedCells(unchargedCells)
			.chisel(chisel)
			.pickaxe(pickaxeInInventory || pickaxeWorn)
			.freeSlots(freeSlots)
			.talismans(ImmutableSet.copyOf(talismans))
			.combinationTalismans(ImmutableSet.copyOf(combinationTalismans))
			.depositableRunes(depositable.size())
			.runesToDeposit(depositable)
			.lockedRunes(locked)
			.runesToLock(toLock.build())
			.baseRune(baseRune)
			.baseRuneCount(baseCount)
			.pouches(pouches)
			.pouchesWearing(wearing)
			.bindingNecklaceWorn(bindingNecklaceWorn)
			.necklaceCharges(client.getVarpValue(VarPlayerID.NECKLACE_OF_BINDING))
			.magicImbueActive(client.getVarbitValue(VarbitID.MAGIC_IMBUE_ACTIVE) > 0)
			.lunarSpellbook(client.getVarbitValue(VarbitID.SPELLBOOK) == 2)
			.contactRunes(contactRunes())
			.abyssalPearl(abyssalPearl)
			.noPearlToFetch(noPearlToFetch(location, pouches, wearing))
			.abyssalPearls(abyssalPearls)
			.pearlSpent(pearlSpent(location))
			.runecraftLevel(rc)
			.agilityLevel(client.getRealSkillLevel(Skill.AGILITY))
			.magicLevel(client.getBoostedSkillLevel(Skill.MAGIC))
			.questLockedAltars(questLockedAltars)
			.barriers(barriers)
			.emptyTiles(emptyTiles)
			.brokenTiles(brokenTiles)
			.portalGuardians(guardianPoints)
			.weakCellTablePresent(landmarks.containsKey(ObjectID.GOTR_WEAK_CELLS))
			.savedElementalPoints(savedElementalPoints)
			.pointsCredited(pointsCredited)
			.gameLost(gameLost)
			.playedGame(playedGame)
			.savedCatalyticPoints(savedCatalyticPoints)
			.fragmentsPerTick(rates.largePerTick())
			.partsPerTick(rates.partsPerTick())
			.craftPerTick(rates.craftPerTick())
			.hugePerTick(rates.hugePerTick())
			.secondsToClose(phase == GamePhase.ACTIVE ? secondsToClose(tick) : -1)
			.secondsToRiftClose(riftCloseSeconds())
			.build();
	}

	// Astral Contact takes an astral and a cosmic rune and two of air.
	private boolean contactRunes()
	{
		Map<Integer, Integer> runes = new HashMap<>(runeStacks);
		if (runePouch)
		{
			EnumComposition types = client.getEnum(EnumID.RUNEPOUCH_RUNE);
			for (int i = 0; i < RUNE_POUCH_TYPES.length; i++)
			{
				int type = client.getVarbitValue(RUNE_POUCH_TYPES[i]);
				if (type > 0)
				{
					runes.merge(types.getIntValue(type), client.getVarbitValue(RUNE_POUCH_QUANTITIES[i]), Integer::sum);
				}
			}
		}
		int air = AIR_RUNES.stream().mapToInt(id -> runes.getOrDefault(id, 0)).sum();
		return runes.getOrDefault(ItemID.ASTRALRUNE, 0) > 0 && runes.getOrDefault(ItemID.COSMICRUNE, 0) > 0 && (airStaff || air >= 2);
	}

	// The apprentice takes one for a repair, whatever is left of the pouches.
	private boolean pearlSpent(Location location)
	{
		boolean between = phase != GamePhase.ACTIVE && phase != GamePhase.CLOSING;
		pearlSpent = location == Location.TEMPLE && between && (pearlSpent || abyssalPearls == lastPearls - 1);
		lastPearls = abyssalPearls;
		return pearlSpent;
	}

	// Whoever comes back without a pearl has none to fetch, and is not sent again until the pouches are repaired.
	private boolean noPearlToFetch(Location location, List<PouchState> pouches, List<String> wearing)
	{
		boolean worn = pouches.stream().anyMatch(PouchState::isDegraded);
		// Asked once while it is nearly worn, and once more when it is.
		boolean justWorn = worn && !pouchWorn;
		pouchWorn = worn;
		// A pearl is no help to whoever wants the spell alone, and goes on lacking its runes.
		boolean pearl = abyssalPearl && config.pouchRepair() != PouchRepair.ASTRAL_CONTACT;
		if (pearl || justWorn || (!worn && wearing.isEmpty()))
		{
			outWithBrokenPouch = noPearlToFetch = false;
		}
		else if (location == Location.LOBBY)
		{
			outWithBrokenPouch = true;
		}
		else if (location == Location.TEMPLE)
		{
			noPearlToFetch = outWithBrokenPouch;
		}
		return noPearlToFetch;
	}

	// How far the game was as the player came in. The HUD is as it was left until it is heard of again.
	private void followJoining(Location location)
	{
		if (location == Location.OUTSIDE || location == Location.LOBBY)
		{
			cameIn = true;
			outTick = client.getTickCount();
			joinedPercent = -1;
		}
		else if (cameIn && hudTick > outTick && hudMaxPower > 0)
		{
			cameIn = false;
			joinedPercent = phase == GamePhase.ACTIVE ? 100 * hudPower / hudMaxPower : -1;
		}
	}

	// After fully charged, until the rift closes; -1 otherwise.
	private int riftCloseSeconds()
	{
		if (phase != GamePhase.CLOSING || fullTick < 0)
		{
			return -1;
		}
		return Math.max(0, ticksToSeconds(Snapshot.FULL_TO_CLOSE_TICKS - (client.getTickCount() - fullTick)));
	}

	@Nullable
	public GameObject getPortal()
	{
		Player player = client.getLocalPlayer();
		if (player != null && inHugeRemains(player.getWorldLocation()) && hugeExitPortal != null)
		{
			return hugeExitPortal;
		}
		return portal;
	}

	// The runes listed to keep, as lower-case names without " rune", parsed when the setting changes.
	private Set<String> runesToKeep()
	{
		String setting = config.keepRunes();
		if (setting == null || setting.equals(keepRunesSetting))
		{
			return setting == null ? ImmutableSet.of() : runesToKeep;
		}
		keepRunesSetting = setting;
		Set<String> names = new HashSet<>();
		for (String part : setting.toLowerCase(Locale.ROOT).split("[,;\\n]"))
		{
			String name = part.trim().replaceFirst("\\s+runes?$", "");
			if (!name.isEmpty())
			{
				names.add(name);
			}
		}
		runesToKeep = ImmutableSet.copyOf(names);
		return runesToKeep;
	}

	private Altar baseRuneCarried()
	{
		int air = runeStacks.getOrDefault(Altar.AIR.getRuneItemId(), 0);
		int water = runeStacks.getOrDefault(Altar.WATER.getRuneItemId(), 0);
		return water > air ? Altar.WATER : Altar.AIR;
	}

	private int endTick()
	{
		if (gameEndTick >= 0)
		{
			return gameEndTick;
		}
		return closingTick >= 0 ? closingTick + CLOSING_SECONDS * 10 / 6 : -1;
	}

	private void loadBreak()
	{
		Integer saved = configManager.getConfiguration(GotrAutopilotConfig.GROUP, BREAK_KEY, Integer.class);
		learnedBreakSeconds = saved == null || !plausibleBreak(saved) ? -1 : saved;
	}

	// Banked points are only announced at the end of a game or by the Rewards Guardian, so the last
	// known totals carry over between sessions, for each account by itself.
	private void loadPoints()
	{
		savedElementalPoints = -1;
		savedCatalyticPoints = -1;
		if (pointsProfile == null)
		{
			return;
		}
		Integer elemental = configManager.getRSProfileConfiguration(GotrAutopilotConfig.GROUP, ELEMENTAL_POINTS_KEY, Integer.class);
		Integer catalytic = configManager.getRSProfileConfiguration(GotrAutopilotConfig.GROUP, CATALYTIC_POINTS_KEY, Integer.class);
		if (elemental != null && catalytic != null)
		{
			savedElementalPoints = elemental;
			savedCatalyticPoints = catalytic;
			return;
		}
		// Up to 1.0.4 they were saved for all accounts together: the first one to log in keeps them.
		elemental = configManager.getConfiguration(GotrAutopilotConfig.GROUP, ELEMENTAL_POINTS_KEY, Integer.class);
		catalytic = configManager.getConfiguration(GotrAutopilotConfig.GROUP, CATALYTIC_POINTS_KEY, Integer.class);
		if (elemental != null && catalytic != null)
		{
			savedElementalPoints = elemental;
			savedCatalyticPoints = catalytic;
			savePoints();
			configManager.unsetConfiguration(GotrAutopilotConfig.GROUP, ELEMENTAL_POINTS_KEY);
			configManager.unsetConfiguration(GotrAutopilotConfig.GROUP, CATALYTIC_POINTS_KEY);
		}
	}

	private void savePoints()
	{
		configManager.setRSProfileConfiguration(GotrAutopilotConfig.GROUP, ELEMENTAL_POINTS_KEY, savedElementalPoints);
		configManager.setRSProfileConfiguration(GotrAutopilotConfig.GROUP, CATALYTIC_POINTS_KEY, savedCatalyticPoints);
	}

	// Anything else was not one break seen from end to end.
	private static boolean plausibleBreak(int seconds)
	{
		return seconds >= 20 && seconds <= 180;
	}

	private int breakSeconds()
	{
		return learnedBreakSeconds > 0 ? learnedBreakSeconds : DEFAULT_BREAK_SECONDS;
	}

	// Persist one intermission measurement per cycle.
	private void learnBreak(int startTick)
	{
		int end = endTick();
		if (end < 0 || startTick <= end)
		{
			return;
		}
		int seconds = ticksToSeconds(startTick - end);
		if (seconds != learnedBreakSeconds && plausibleBreak(seconds))
		{
			learnedBreakSeconds = seconds;
			configManager.setConfiguration(GotrAutopilotConfig.GROUP, BREAK_KEY, seconds);
			log.debug("Learned break between games: {}s", seconds);
		}
		closingTick = -1;
		gameEndTick = -1;
	}

	// A small team powers the Great Guardian in its own way, and Solo is the player's own doing.
	private int secondsToClose(int tick)
	{
		return config.strategy() == Strategy.MASS ? massClose.secondsLeft(tick) : rates.secondsToClose(hudPower, hudMaxPower);
	}

	// Returns -1 if neither a countdown nor a close estimate is available.
	private int secondsToNextGame(int tick, int toStart)
	{
		switch (phase)
		{
			case COUNTDOWN:
				return toStart;
			case ACTIVE:
			{
				int toClose = secondsToClose(tick);
				return toClose >= 0 ? toClose + breakSeconds() : -1;
			}
			case CLOSING:
				if (closingTick < 0)
				{
					return -1;
				}
				return Math.max(0, CLOSING_SECONDS - ticksToSeconds(tick - closingTick)) + breakSeconds();
			default:
			{
				int end = endTick();
				return end >= 0 ? Math.max(0, breakSeconds() - ticksToSeconds(tick - end)) : -1;
			}
		}
	}

	@Nullable
	/**
	 * The cell tile a barrier stands on. A wide barrier NPC reports its south-west corner,
	 * which is one tile along the wall from the tile the cell goes on, so the nearest known
	 * tile is used and the NPC's own location only when none is loaded nearby.
	 */
	private WorldPoint cellTileNear(WorldPoint npcAt)
	{
		WorldPoint best = npcAt;
		int bestDist = 3;
		for (WorldPoint tile : cellTiles.keySet())
		{
			int d = tile.distanceTo2D(npcAt);
			if (d < bestDist)
			{
				bestDist = d;
				best = tile;
			}
		}
		return best;
	}

	public GameObject getEntranceBarrier()
	{
		for (int id : ENTRANCE_BARRIERS)
		{
			GameObject barrier = landmarks.get(id);
			if (barrier != null)
			{
				return barrier;
			}
		}
		return null;
	}

	/** On the side of the entrance barrier that is outside the minigame. */
	public boolean inLobby(WorldPoint where)
	{
		GameObject barrier = getEntranceBarrier();
		if (barrier == null)
		{
			return false;
		}
		int barrierY = barrier.getWorldLocation().getY();
		boolean templeNorth = greatGuardian == null || greatGuardian.getWorldLocation().getY() > barrierY;
		return templeNorth ? where.getY() < barrierY : where.getY() > barrierY;
	}

	private static boolean inHugeRemains(@Nullable WorldPoint where)
	{
		return where != null && where.getRegionID() == TEMPLE_REGION
			&& where.getX() > HUGE_REMAINS_WEST && where.getX() < HUGE_REMAINS_EAST
			&& where.getY() > HUGE_REMAINS_SOUTH && where.getY() < HUGE_REMAINS_NORTH;
	}

	private Location locate(@Nullable WorldPoint where)
	{
		if (where == null || client.getGameState() != GameState.LOGGED_IN)
		{
			return Location.OUTSIDE;
		}
		if (where.getRegionID() == TEMPLE_REGION)
		{
			if (inHugeRemains(where))
			{
				return Location.HUGE_REMAINS;
			}
			return inLobby(where) ? Location.LOBBY : Location.TEMPLE;
		}
		// Shared altar scenes require a GOTR HUD or an active round.
		// Nor after leaving in the middle of one: the altars are used outside the minigame too.
		if (!altarObjects.isEmpty() && (hudVisible() || (ticksAway < LEFT_TICKS && (phase == GamePhase.ACTIVE || phase == GamePhase.CLOSING))))
		{
			return Location.ALTAR_ROOM;
		}
		// The waiting area by the Rewards Guardian lies outside the minigame region but is
		// part of the same scene: near the entrance barrier or the trader counts as the lobby.
		GameObject barrier = getEntranceBarrier();
		if (barrier != null && where.distanceTo2D(barrier.getWorldLocation()) <= LOBBY_RADIUS)
		{
			return Location.LOBBY;
		}
		if (rewardTrader != null && where.distanceTo2D(rewardTrader.getWorldLocation()) <= LOBBY_RADIUS)
		{
			return Location.LOBBY;
		}
		return Location.OUTSIDE;
	}

	private Location locatePlayer()
	{
		Player player = client.getLocalPlayer();
		return locate(player == null ? null : player.getWorldLocation());
	}

	private boolean hudVisible()
	{
		Widget hud = client.getWidget(InterfaceID.GotrHud.CONTENT);
		return hud != null && !hud.isHidden();
	}

	private static int ticksToSeconds(int ticks)
	{
		return (int) Math.round(ticks * 0.6);
	}
}
