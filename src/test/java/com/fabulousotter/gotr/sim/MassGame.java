package com.fabulousotter.gotr.sim;

import com.fabulousotter.gotr.model.*;
import com.fabulousotter.gotr.plan.*;
import com.fabulousotter.gotr.state.*;
import com.google.common.collect.*;
import java.io.*;
import java.util.*;
import java.util.stream.Collectors;
import net.runelite.api.coords.WorldPoint;

/**
 * A game on a busy world played by the advice: the others power the Great Guardian and keep the defences up, and what counts is the
 * player's own energy. Places are those of {@link SoloGame}. Good for comparing one plan with another and for finding advice that
 * changes its mind.
 */
class MassGame
{
	static WorldPoint p(int x, int y)
	{
		return new WorldPoint(x, y, 0);
	}
	static final List<WorldPoint> TILES = ImmutableList.of(p(3622, 9503), p(3621, 9507), p(3619, 9509), p(3615, 9510), p(3610, 9509), p(3608, 9507),
		p(3606, 9503));
	static final WorldPoint[] PORTALS = {p(3603, 9493), p(3615, 9487), p(3627, 9493), p(3627, 9503)};
	WorldPoint portalAt = PORTALS[0];
	/** The tick at which each percent from 11 to 100 was reached, in recorded games: the crowd comes in bursts. */
	static final List<int[]> RECORDED = recorded();
	/** With more than 0 the others add this many percent a second throughout, instead of one of the recorded games. */
	static double RATE = 0;
	// The share of ticks the player is slow.
	static int SLOW = 0;
	static int OPENING = 110, SAVED_E = -1, SAVED_C = -1;
	static double HUGE = 4.0 / 3;
	/** Out of an altar until the first step: with the walk, the stones are handed in 8 or 9 ticks after it, as in 87 recorded trips. */
	static int BACK_TICKS = 3;
	private int backUntil = Integer.MIN_VALUE;
	static Strategy STRATEGY = Strategy.MASS;
	boolean forXp;
	static BarrierPriority PRIORITY = BarrierPriority.CLOSEST_OR_UPGRADE;

	final Random r;
	final int rc, pouch;
	int tick = -50, frags, ess, pouched, el, cat, elE, catE, cells, portalEnd = -1000, rotAt = 200, change, idle, active = 10, entered, leaving = -1;
	final Set<Altar> talismans = new LinkedHashSet<>();
	private final Random luckyFind = new Random();
	int byTalisman;
	int fullAt = -1, hold, standing, since, stay;
	String told = "", doneKey = "";
	Instruction doing;
	Location doingAt;
	double xp;
	int cellXp;
	double hugeAcc;
	int stoneE, cellE, essCrafted, portalYield, portalVisits, tripLoad, tripLoads, smallTrips, cTrips, cPortals, cCells, cPower, openFrags = -1, firstEss = -1;
	boolean inAltarCounted;
	double power = 10;
	final int[] reached;
	final CloseEstimate closing = new CloseEstimate();
	CellTier cell;
	Location loc = Location.TEMPLE;
	Altar room, elAltar, catAltar;
	WorldPoint me = p(3615, 9480), lastTile;
	Step last = Step.NOT_IN_GAME;
	Target lastTarget;
	boolean lastUntilPortal;
	Altar lastAltar;
	final Set<Altar> runes = new LinkedHashSet<>();
	final int[] health = {90, 80, 95, 70, 85, 100, 75};
	final CellTier[] tiers = new CellTier[7];
	final double rate;
	final List<String> flips = new ArrayList<>();
	final StringBuilder log = new StringBuilder();
	boolean visited;

	MassGame(long seed, int rc, int pouch)
	{
		r = new Random(seed);
		luckyFind.setSeed(seed * 17 + 3);
		this.rc = rc;
		this.pouch = pouch;
		for (int i = 0; i < 7; i++)
			tiers[i] = CellTier.values()[r.nextInt(3)];
		rate = RATE * (.8 + .4 * r.nextDouble());
		reached = RATE > 0 ? null : RECORDED.get(r.nextInt(RECORDED.size()));
	}

	static List<int[]> recorded()
	{
		try (BufferedReader in = new BufferedReader(new InputStreamReader(MassGame.class.getResourceAsStream("mass-power.txt"))))
		{
			return in.lines().map(l -> Arrays.stream(l.split(" ")).mapToInt(Integer::parseInt).toArray()).collect(Collectors.toList());
		}
		catch (IOException e)
		{
			throw new UncheckedIOException(e);
		}
	}

	private double recordedPower()
	{
		if (tick >= reached[reached.length - 1])
			return 100;
		int i = 0;
		while (reached[i] <= tick)
			i++;
		int from = i == 0 ? Math.min(200, reached[0] - 1) : reached[i - 1];
		return 10 + i + (double) Math.max(0, tick - from) / (reached[i] - from);
	}

	int free()
	{
		return 23 - ess - (frags > 0 ? 1 : 0) - (el > 0 ? 1 : 0) - (cat > 0 ? 1 : 0) - (cell != null ? 1 : 0) - (cells > 0 ? 0 : -1) - runes.size() - talismans.size();
	}

	Snapshot snap()
	{
		Map<Target, Integer> tr = new HashMap<>(), ret = new HashMap<>(), pt = new HashMap<>();
		SoloGame.AT.forEach((t, w) ->
		{
			tr.put(t, t == Target.GREAT_GUARDIAN ? Math.max(0, SoloGame.d(me, SoloGame.besideGuardian(me)) - 1) : SoloGame.d(me, w));
			ret.put(t, SoloGame.d(w, SoloGame.AT.get(Target.WORKBENCH)));
		});
		Map<Altar, Integer> ga = new HashMap<>();
		SoloGame.ALTARS.forEach((x, w) -> ga.put(x, SoloGame.d(me, w)));
		List<BarrierState> b = new ArrayList<>();
		for (int i = 0; i < TILES.size(); i++)
			b.add(new BarrierState(TILES.get(i), tiers[i], health[i]));
		boolean portal = portalEnd > tick;
		tr.remove(Target.PORTAL);
		if (portal)
			tr.put(Target.PORTAL, SoloGame.d(me, portalAt));
		int sec = (int) (tick * 0.6);
		int next = sec < 160 ? 160 - sec : 140 - (sec - 160) % 140;
		boolean temple = loc == Location.TEMPLE;
		if (portal)
			SoloGame.AT.forEach((t, w) -> pt.put(t, SoloGame.d(w, portalAt)));
		if (tick >= 0 && fullAt < 0)
			closing.sample(tick, (int) (100 * power), 10000);
		int close = fullAt >= 0 ? -1 : closing.secondsLeft(tick);
		return Snapshot.builder().location(loc).altarRoom(room).playerLocation(me)
			.phase(tick < 0 ? GamePhase.COUNTDOWN : fullAt >= 0 ? GamePhase.CLOSING : GamePhase.ACTIVE)
			.secondsToRiftClose(fullAt >= 0 ? (int) ((Snapshot.FULL_TO_CLOSE_TICKS - (tick - fullAt)) * .6) : -1)
			.secondsToStart(tick < 0 ? (int) (-tick * .6) : -1).secondsSinceStart(tick >= 0 ? sec : -1).maxPower(10000).power((int) (100 * power))
			.secondsToClose(close).activeElemental(elAltar).activeCatalytic(catAltar).altarSecondsRemaining(tick >= 0 ? (int) ((rotAt - tick) * .6) : -1)
			.portalOpen(portal).portalSecondsRemaining(portal ? (int) ((portalEnd - tick) * .6) : -1).secondsToNextPortal(tick >= 0 && !portal ? next : -1)
			.secondsSinceLastPortal(sec >= 160 ? (sec - 160) % 140 : -1).anyPortalThisGame(sec >= 160).altarVisitedThisGame(visited).guardiansActive(active)
			.guardiansMax(10).fragments(frags).essence(ess).elementalStones(el).catalyticStones(cat).elementalEnergy(elE).catalyticEnergy(catE)
			.chargedCell(cell).unchargedCells(cells).fragmentsPerTick(.97).hugePerTick(HUGE).savedElementalPoints(SAVED_E)
			.savedCatalyticPoints(SAVED_C).chisel(true).pickaxe(true).freeSlots(Math.max(0, free()))
			.pouches(ImmutableList.of(new PouchState(PouchType.GIANT, pouched, pouch, false))).runecraftLevel(rc).agilityLevel(59).magicLevel(50)
			.depositableRunes(runes.size()).questLockedAltars(ImmutableSet.of(Altar.LAW, Altar.DEATH, Altar.BLOOD)).talismans(ImmutableSet.copyOf(talismans)).barriers(b).weakCellTablePresent(temple)
			.travelTicks(temple ? tr : ImmutableMap.of()).returnTicks(temple ? ret : ImmutableMap.of()).guardianTravelTicks(temple ? ga : ImmutableMap.of())
			.portalTicks(pt).barrierTicks(near(me)).barrierReturnTicks(near(SoloGame.AT.get(Target.WORKBENCH))).chosenTile(lastTile)
			.lastStep(room == null ? last : null).lastTarget(room == null ? lastTarget : null).lastAltar(room == null ? lastAltar : null).lastUntilPortal(room == null && lastUntilPortal).build();
	}

	private static Map<WorldPoint, Integer> near(WorldPoint from)
	{
		Map<WorldPoint, Integer> m = new HashMap<>();
		for (WorldPoint t : TILES)
			m.put(t, SoloGame.d(from, t));
		return m;
	}

	void world()
	{
		if (tick < 0)
			return;
		if (tick == 0)
			elE = catE = cellE = 0; // What was placed between games does not count.
		if (tick == rotAt)
		{
			elAltar = SoloGame.next(elAltar, 0, 4, r);
			catAltar = SoloGame.next(catAltar, 4, 8, r);
			rotAt = tick + 33;
			change++;
		}
		int sec = (int) (tick * .6);
		if (sec >= 160 && (sec - 160) % 140 == 0 && portalEnd < tick - 20)
		{
			portalEnd = tick + 43;
			portalAt = PORTALS[r.nextInt(4)];
			change++;
		}
		if (portalEnd == tick)
			change++;
		if (power >= 100 && fullAt < 0)
		{
			power = 100;
			fullAt = tick;
		}
		if (tick > 200 && fullAt < 0)
		{
			power = reached == null ? power + .6 * rate : recordedPower();
			if (tick % 17 == 0)
			{
				active = Math.max(4, Math.min(10, active + r.nextInt(3) - 1));
				int i = r.nextInt(7);
				if (r.nextInt(3) == 0)
					tiers[i] = CellTier.values()[Math.min(3, tiers[i].ordinal() + 1)];
				health[i] = Math.max(30, Math.min(100, health[i] + r.nextInt(31) - 15));
			}
		}
	}

	void act(Instruction n)
	{
		if (tick < backUntil)
			return;
		if (n.getStep() == Step.IDLE_DEFEND || n.getStep() == Step.WAIT_FOR_PORTAL || n.getStep() == Step.WAIT_FOR_ALTAR || n.getStep() == Step.HOLD_STONES)
			idle++;
		if (r.nextInt(100) < SLOW)
			return;
		// The essence is dropped on the run.
		if (n.getStep() == Step.MINE_FRAGMENTS && !n.getItems().isEmpty())
		{
			ess--;
			change++;
		}
		WorldPoint to = n.getTarget() == Target.ALTAR_PORTAL
			? SoloGame.ALTARS.get(n.getAltar())
			: n.getTarget() == Target.CELL_TILE ? n.getLocation() : n.getTarget() == Target.PORTAL ? portalAt : SoloGame.AT.get(n.getTarget());
		switch (n.getStep())
		{
			case CRAFT_RUNES :
				if (tick - since >= stay * .55)
				{
					if (!inAltarCounted)
					{
						cTrips++;
						inAltarCounted = true;
					}
					if (ess == 0)
					{
						ess = pouched;
						pouched = 0;
					}
					if (room.getAlignment() == Alignment.ELEMENTAL)
						el += ess;
					else
						cat += ess;
					if (ess > 0)
						runes.add(room);
					if (SoloGame.finds(ess, luckyFind) && SoloGame.TALISMANS && room.getCellTier().isAtLeast(CellTier.MEDIUM))
						talismans.add(room);
					xp += ess * room.getXpPerEssence();
					ess = 0;
					if (cell == null && cells > 0)
					{
						cells--;
						cell = room.getCellTier();
					}
					change++;
				}
				return;
			case LEAVE_ALTAR :
				if (tick - since >= stay)
				{
					loc = Location.TEMPLE;
					me = p(3615, 9491);
					room = null;
					backUntil = tick + BACK_TICKS;
					change++;
				}
				return;
			// 13 recorded visits: the first essence 5 ticks after the click, then 4 every 3 ticks.
			case MINE_HUGE_REMAINS :
				if (tick - entered >= 5 && tick >= 0)
				{
					hugeAcc += HUGE;
					int got = (int) hugeAcc;
					hugeAcc -= got;
					ess += Math.min(Math.max(0, free()), got);
				}
				change++;
				return;
			case FILL_POUCHES :
			{
				int m = Math.min(ess, pouch - pouched);
				pouched += m;
				ess -= m;
				change++;
				return;
			}
			case LEAVE_HUGE_REMAINS :
				if (leaving < 0)
					leaving = tick;
				if (tick - leaving < 4)
					return;
				portalYield += ess + pouched;
				portalVisits++;
				leaving = -1;
				loc = Location.TEMPLE;
				me = portalAt;
				change++;
				return;
			default :
				break;
		}
		String what = n.getStep() + "" + n.getTarget() + n.getAltar();
		if (!what.equals(doneKey))
		{
			doneKey = what;
			standing = 0;
		}
		if (to == null || !SoloGameWalk(to))
			return;
		switch (n.getStep())
		{
			case PRE_TAKE_CELLS :
				cells = 10;
				change++;
				break;
			case PRE_TAKE_WEAK_CELL :
				cell = CellTier.WEAK;
				change++;
				break;
			case DEPOSIT_RUNES :
				runes.clear();
				change++;
				break;
			case PRE_BUILD_GUARDIAN :
			case CELL_GUARDIAN :
				if (++standing < SoloGame.PILE_TICKS)
					break;
				placed();
				energy(cell.getGuardianEnergy(), n.getTarget() != Target.ESSENCE_PILE_ELEMENTAL);
				cell = null;
				active = Math.min(10, active + 1);
				change++;
				break;
			case PRE_BUILD_BARRIER :
			case CELL_BARRIER_BUILD :
			case CELL_BARRIER_UPGRADE :
			case CELL_BARRIER_RECHARGE :
			{
				cCells++;
				placed();
				int i = TILES.indexOf(n.getLocation());
				boolean up = i >= 0 && tiers[i].ordinal() < cell.ordinal();
				int e = up ? cell.getStrengthenEnergy() : cell.getRechargeEnergy();
				elE += e;
				catE += e;
				cellE += 2 * e;
				if (up)
					tiers[i] = CellTier.values()[tiers[i].ordinal() + 1];
				else if (i >= 0)
					health[i] = Math.min(100, health[i] + 20);
				cell = null;
			}
				change++;
				break;
			case MINE_FRAGMENTS :
				if (tick >= 0)
				{
					frags += (n.getTarget() == Target.LARGE_REMAINS ? tick % 33 == 0 : tick % 3 == 0) ? 0 : 1;
					change++;
				}
				break;
			case CRAFT_ESSENCE :
				if (frags > 0 && free() > 0)
				{
					if (firstEss < 0)
					{
						firstEss = tick;
						openFrags = frags;
					}
					frags--;
					ess++;
					change++;
				}
				break;
			case POWER_UP :
				cPower++;
				stoneE += 2 * (el + cat);
				xp += 5 * Math.min(40, el + cat);
				elE += 2 * el;
				catE += 2 * cat;
				el = cat = 0;
				change++;
				break;
			case GO_TO_ALTAR :
				if (++standing < SoloGame.GUARDIAN_TICKS)
					break;
				boolean open = n.getAltar() == elAltar || n.getAltar() == catAltar;
				if (open || talismans.remove(n.getAltar()))
				{
					byTalisman += open ? 0 : 1;
					since = tick;
					stay = SoloGame.INSIDE.get(n.getAltar())[ess + pouched > 0 ? 1 : 0];
					inAltarCounted = false;
					tripLoad += ess + pouched;
					tripLoads++;
					if (ess + pouched < 25)
						smallTrips++;
					loc = Location.ALTAR_ROOM;
					room = n.getAltar();
					visited = true;
					change++;
				}
				break;
			case ENTER_PORTAL :
				if (++standing < SoloGame.PORTAL_TICKS)
					break;
				cPortals++;
				loc = Location.HUGE_REMAINS;
				entered = tick;
				leaving = -1;
				change++;
				break;
			default :
				break;
		}
	}

	// At most 2,500 a game for cells, and what is placed before it counts for nothing here.
	private void placed()
	{
		int now = tick < 0 ? 0 : Math.min(2500 - cellXp, cell.getXp());
		cellXp += now;
		xp += now;
	}

	private void energy(int amount, boolean catalytic)
	{
		if (catalytic)
			catE += amount;
		else
			elE += amount;
	}

	private boolean SoloGameWalk(WorldPoint to)
	{
		if (to == SoloGame.AT.get(Target.GREAT_GUARDIAN))
			to = SoloGame.besideGuardian(me);
		int dist = SoloGame.d(me, to);
		if (dist <= 1)
			return true;
		int s = Math.min(2, dist);
		me = p(me.getX() + Integer.signum(to.getX() - me.getX()) * Math.min(s, Math.abs(to.getX() - me.getX())),
			me.getY() + Integer.signum(to.getY() - me.getY()) * Math.min(s, Math.abs(to.getY() - me.getY())));
		return false;
	}

	void play()
	{
		Planner planner = new Planner();
		PlannerSettings c = PlannerSettings.builder().strategy(STRATEGY).openingFragmentTarget(OPENING < 0 ? 23 + pouch : OPENING).depositRunes(true)
			.barrierPriority(PRIORITY).altarGoal(forXp ? AltarGoal.EXPERIENCE : AltarGoal.REWARD_POINTS).build();
		Deque<Object[]> recent = new ArrayDeque<>();
		String prev = "";
		// Power-ups count until the rift closes, 32 ticks after fully charged.
		for (; tick < 3000 && (fullAt < 0 || tick < fullAt + Snapshot.FULL_TO_CLOSE_TICKS); tick++)
		{
			world();
			Snapshot s = snap();
			Instruction n = planner.plan(s, c);
			String key = n.getStep() + "@" + n.getTarget() + (n.getAltar() == null ? "" : n.getAltar());
			if (!key.equals(prev))
			{
				log.append(
					String.format("%4ds p%d%% close %d portal %d f%d e%d s%d r%d c%s E%d/%d %s | %s%n", (int) (tick * .6), (int) power, s.getSecondsToClose(),
						s.getSecondsToNextPortal(), frags, ess + pouched, el + cat, runes.size(), cell, elE, catE, n.getHeadline(), n.getDetail()));
				recent.addLast(new Object[]{key, change, tick});
				if (recent.size() > 3)
					recent.removeFirst();
				if (recent.size() == 3)
				{
					Object[][] q = recent.toArray(new Object[0][]);
					if (q[0][0].equals(q[2][0]) && (int) q[2][1] - (int) q[1][1] <= 0 && loc == Location.TEMPLE)
						flips.add(q[0][0] + " <> " + q[1][0]);
				}
				// Sent the other way before getting there, without anything having changed.
				if (recent.size() >= 2)
				{
					Object[][] q = recent.toArray(new Object[0][]);
					Object[] a = q[q.length - 2];
					if ((int) q[q.length - 1][1] == (int) a[1] && loc == Location.TEMPLE && tick >= 0 && (int) q[q.length - 1][2] - (int) a[2] >= 4)
						flips.add("TURNED " + a[0] + " > " + key);
				}
				prev = key;
			}
			last = n.getStep();
			lastTarget = n.getTarget();
			lastUntilPortal = n.isUntilPortal();
			lastAltar = n.getAltar();
			lastTile = n.getTarget() == Target.CELL_TILE ? n.getLocation() : null;
			// New advice is followed a moment later, as in SoloGame.
			String now = key + loc + (lastTile == null ? "" : lastTile);
			if (!now.equals(told))
			{
				told = now;
				hold = tick < 200 || loc != Location.TEMPLE ? 0
					: (n.getStep() == Step.GO_TO_ALTAR ? SoloGame.REACTION : SoloGame.KNOWN)[r.nextInt(SoloGame.REACTION.length)];
			}
			if (hold > 0)
			{
				hold--;
				Step d = doing == null || doingAt != loc ? null : doing.getStep();
				if (d == Step.GO_TO_ALTAR || d == Step.MINE_FRAGMENTS || (d == Step.CRAFT_ESSENCE && n.getStep() != Step.GO_TO_ALTAR))
					act(doing);
				continue;
			}
			doing = n;
			doingAt = loc;
			act(n);
		}
	}
}
