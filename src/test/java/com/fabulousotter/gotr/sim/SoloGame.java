package com.fabulousotter.gotr.sim;

import com.fabulousotter.gotr.model.*;
import com.fabulousotter.gotr.plan.*;
import com.fabulousotter.gotr.state.*;
import com.google.common.collect.*;
import java.util.*;
import net.runelite.api.coords.WorldPoint;

/**
 * A solo game played by the advice, with places, barrier health and cell values from recordings and the wiki. The
 * creatures are fitted to 25 recorded games (41 to 59 Runecraft, 17 of them won): how many come and what they do as counted
 * beside the altars, how much that varies from the health the barrier and the guardians lost between two looks, and the rest so
 * that games are won and barriers lost as often as in truth. Still better for comparing one plan with another than for a real
 * chance of winning. It also looks for advice that changes its mind while nothing in the game has changed.
 */
class SoloGame
{
	static WorldPoint p(int x, int y)
	{
		return new WorldPoint(x, y, 0);
	}

	static final WorldPoint CENTRE = p(3615, 9510), LEFT = p(3611, 9509), RIGHT = p(3625, 9505);
	static final Map<Target, WorldPoint> AT = new EnumMap<>(Target.class);
	static final Map<Altar, WorldPoint> ALTARS = new EnumMap<>(Altar.class);
	static
	{
		AT.put(Target.WEAK_CELL_TABLE, p(3618, 9486));
		AT.put(Target.UNCHARGED_CELL_TABLE, p(3618, 9488));
		AT.put(Target.WORKBENCH, p(3611, 9486));
		AT.put(Target.DEPOSIT_POOL, p(3609, 9487));
		AT.put(Target.ESSENCE_PILE_CATALYTIC, p(3611, 9490));
		AT.put(Target.ESSENCE_PILE_ELEMENTAL, p(3618, 9490));
		AT.put(Target.GREAT_GUARDIAN, p(3615, 9503));
		AT.put(Target.LARGE_REMAINS, p(3650, 9498));
		AT.put(Target.GUARDIAN_REMAINS, p(3605, 9488));
		AT.put(Target.GUARDIAN_REMAINS_ENTRANCE, p(3605, 9488));
		AT.put(Target.PORTAL, p(3603, 9493));
		AT.put(Target.CENTRE_WAIT, p(3620, 9508));
		Altar[] a = Altar.values();
		WorldPoint[] w = {p(3617, 9494), p(3623, 9500), p(3623, 9505), p(3617, 9511), p(3612, 9494), p(3608, 9496), p(3621, 9496), p(3606, 9500), p(3621, 9509),
			p(3608, 9509), p(3606, 9505), p(3612, 9511)};
		for (int i = 0; i < a.length; i++)
			ALTARS.put(a[i], w[i]);
	}

	final Random r;
	final int rc, pouch;
	static int slow = 0;
	final List<String> flips = new ArrayList<>();
	final StringBuilder log = new StringBuilder();
	int tick = -50, power = 26, frags, ess, pouched, stones, catalytic, elE, catE, cells, portalEnd = -1000, stonesUsed;
	CellTier cell;
	boolean setupDone;
	boolean chisel = true;
	WorldPoint me = p(3615, 9480);
	Location loc = Location.TEMPLE;
	Altar room, el, cat;
	int rotAt = 200, change;
	CellTier barrier;
	double hp;
	boolean broken;
	CellTier right;
	final List<double[]> guards = new ArrayList<>();
	// The most guardians that stood at once.
	int most;
	Step last = Step.NOT_IN_GAME;
	Target lastTarget;
	Altar lastAltar;
	int entered, leaving = -1;
	// Ticks between the two messages of an altar visit, for its cell alone and with a load: the middle of some 340 recorded visits. Death
	// and blood are a guess.
	static final Map<Altar, int[]> INSIDE = new EnumMap<>(Altar.class);
	static
	{
		int[][] t = {{11, 12}, {13, 15}, {15, 18}, {16, 18}, {17, 20}, {11, 12}, {24, 26}, {15, 18}, {10, 11}, {16, 18}, {10, 12}, {10, 12}};
		for (int i = 0; i < t.length; i++)
			INSIDE.put(Altar.values()[i], t[i]);
	}
	// A portal talisman comes with one essence in 250 (75 of 20183 recorded, none of 280 cells charged alone) and lets the player in once while
	// its altar is shut. Those for a lesser cell are dropped, as the owner of the recordings did.
	static boolean TALISMANS = true;
	final Set<Altar> talismans = new LinkedHashSet<>();
	int byTalisman;
	private final Random luckyFind = new Random();
	static boolean finds(int essence, Random r)
	{
		return essence > 0 && r.nextDouble() > Math.pow(249 / 250.0, essence);
	}
	// Beyond the walk: through a portal guardian, through a portal, and from the pile to a new guardian.
	static final int GUARDIAN_TICKS = 4, PORTAL_TICKS = 3, PILE_TICKS = 7;
	// From new advice to the click on it. Which altar comes next is news, most of the rest is known. So are the setup and the opening.
	static final int[] REACTION = {1, 1, 1, 2, 2, 2, 2, 3, 3, 4}, KNOWN = {0, 0, 0, 0, 0, 1, 1, 1, 2, 3};
	int hold, standing, since, stay;
	String told = "", doneKey = "";
	Instruction doing;
	Location doingAt;
	double mined;
	static boolean START_INSIDE;
	WorldPoint lastTile;
	String result = "timeout";

	SoloGame(long seed, int rc, int pouch)
	{
		r = new Random(seed);
		n.setSeed(seed * 31 + 7);
		luckyFind.setSeed(seed * 17 + 3);
		this.rc = rc;
		this.pouch = pouch;
		if (START_INSIDE)
		{
			loc = Location.HUGE_REMAINS;
			cells = 10;
		}
	}

	int free()
	{
		return 24 - pouchSlots() - ess - (frags > 0 ? 1 : 0) - (stones > 0 ? 1 : 0) - (cell != null ? 1 : 0) - talismans.size();
	}

	int pouchSlots()
	{
		return pouch > 9 ? 0 : 1;
	}

	// None opens twice in a row, but for water at the first change of a game: 4 times in 2160 recorded changes. The others are as likely
	// as each other.
	static Altar next(Altar now, int from, int count, Random r)
	{
		int i = now == null ? r.nextInt(count) : (now.ordinal() - from + 1 + r.nextInt(count - 1)) % count;
		return Altar.values()[from + i];
	}

	static int d(WorldPoint a, WorldPoint b)
	{
		return a.distanceTo2D(b);
	}

	Snapshot snap()
	{
		List<BarrierState> b = new ArrayList<>();
		List<WorldPoint> e = new ArrayList<>(), k = new ArrayList<>();
		e.add(LEFT);
		// Its health is seen from near the altars only, and remembered.
		if (barrier != seenTier || (loc == Location.TEMPLE && d(me, CENTRE) <= 14))
		{
			int gone = tick - seenAt;
			if (barrier != seenTier || seenAt == 0)
				fall = 0;
			else if (gone > 0 && hp <= seenHp)
			{
				double keep = Math.exp(-gone / 100.);
				fall = fall * keep + (1 - keep) * 100 * (seenHp - hp) / gone;
			}
			seenTier = barrier;
			seenHp = hp;
			seenAt = tick;
		}
		if (barrier != null)
			b.add(new BarrierState(CENTRE, barrier, (int) (100 * seenHp), (int) Math.max(1, Math.round(100 * seenHp - fall * (tick - seenAt)))));
		else if (broken)
			k.add(CENTRE);
		else
			e.add(CENTRE);
		if (right != null)
			b.add(new BarrierState(RIGHT, right, 5));
		else
			e.add(RIGHT);
		Map<Target, Integer> tr = new HashMap<>(), ret = new HashMap<>();
		AT.forEach((t, w) ->
		{
			tr.put(t, t == Target.GREAT_GUARDIAN ? Math.max(0, d(me, besideGuardian(me)) - 1) : d(me, w));
			ret.put(t, d(w, AT.get(Target.WORKBENCH)));
		});
		Map<Altar, Integer> ga = new HashMap<>();
		ALTARS.forEach((x, w) -> ga.put(x, d(me, w)));
		List<CellTier> tiers = new ArrayList<>();
		for (double[] g : guards)
			tiers.add(CellTier.values()[(int) g[0]]);
		// Their health is seen from near the altars only, and remembered.
		int low = -1;
		for (double[] g : guards)
		{
			if (loc == Location.TEMPLE && d(me, CENTRE) <= 12)
				g[3] = 100 * g[1];
			if (g[3] >= 0 && (low < 0 || g[3] < low))
				low = (int) g[3];
		}
		boolean portal = portalEnd > tick;
		int sec = (int) (tick * 0.6);
		int next = sec < 160 ? 160 - sec : 140 - (sec - 160) % 140;
		ImmutableList<PouchState> po = ImmutableList.of(new PouchState(PouchType.GIANT, pouched, pouch, false));
		return Snapshot.builder().location(loc).altarRoom(room).playerLocation(me).phase(tick < 0 ? GamePhase.COUNTDOWN : GamePhase.ACTIVE)
			.secondsToStart(tick < 0 ? (int) (-tick * 0.6) : -1).secondsSinceStart(tick >= 0 ? sec : -1).power(power).maxPower(263).activeElemental(el)
			.activeCatalytic(cat).altarSecondsRemaining(tick >= 0 ? (int) ((rotAt - tick) * 0.6) : -1).portalOpen(portal)
			.portalSecondsRemaining(portal ? (int) ((portalEnd - tick) * 0.6) : -1).secondsToNextPortal(tick >= 0 && !portal ? next : -1)
			.secondsSinceLastPortal(sec >= 160 ? (sec - 160) % 140 : -1).anyPortalThisGame(sec >= 160).altarVisitedThisGame(setupDone)
			.guardiansActive(guards.size()).guardianFallen(guards.size() < most).guardiansMax(2).guardianTiers(tiers).guardianHealth(low).fragments(frags).essence(ess).elementalStones(stones - catalytic).catalyticStones(catalytic).elementalEnergy(elE).catalyticEnergy(catE)
			.chargedCell(cell).unchargedCells(cells).chisel(chisel).pickaxe(true).freeSlots(Math.max(0, free())).pouches(po).runecraftLevel(rc).agilityLevel(59)
			.magicLevel(50).questLockedAltars(ImmutableSet.of(Altar.DEATH, Altar.BLOOD)).talismans(ImmutableSet.copyOf(talismans))
			.portalGuardians(ImmutableMap.of(Altar.FIRE, ALTARS.get(Altar.FIRE), Altar.BLOOD, ALTARS.get(Altar.BLOOD))).barriers(b).barrierTicks(ImmutableMap.of(CENTRE, d(me, CENTRE))).emptyTiles(e).brokenTiles(k)
			.weakCellTablePresent(loc == Location.TEMPLE).travelTicks(tr).returnTicks(ret).guardianTravelTicks(ga).chosenTile(lastTile)
			.lastStep(loc == Location.ALTAR_ROOM ? null : last).lastTarget(loc == Location.ALTAR_ROOM ? null : lastTarget).lastAltar(loc == Location.ALTAR_ROOM ? null : lastAltar).build();
	}

	void world()
	{
		if (tick < 0)
			return;
		most = Math.max(most, guards.size());
		if (tick == rotAt)
		{
			el = next(el, 0, 4, r);
			cat = next(cat, 4, 8, r);
			rotAt = tick + 33;
			change++;
		}
		int sec = (int) (tick * 0.6);
		if (sec >= 160 && (sec - 160) % 140 == 0 && portalEnd < tick - 20)
		{
			portalEnd = tick + 43;
			change++;
		}
		if (portalEnd == tick)
			change++;
		if (tick > 200)
		{
			// Creatures come in spells, and some games are harder than others.
			if (luck == 0)
				luck = noise(GAME);
			if (tick >= waveEnd)
			{
				wave = noise(WAVE);
				waveEnd = tick + 35;
			}
			double spawn = STRENGTH * luck * wave * (SPAWN + (power * 100 / 263 >= 60 ? BURN : 0)), kill = 0, all = creatures + through;
			for (double[] g : guards)
				kill += KILL[(int) g[0]];
			// The guardians see to those at the barrier. Those that got past it stay on the Great Guardian, which takes its time.
			creatures *= Math.max(0, 1 - .6 * kill / (creatures + 1));
			through = Math.max(0, through - .6 * GREAT_GUARDIAN_KILL * through / (through + 1));
			// Those that got past a broken barrier stay on the Great Guardian when it is rebuilt.
			if (barrier != null)
			{
				creatures += .6 * spawn;
				int before = band(hp);
				hp -= .6 * HIT * creatures / MAX[barrier.ordinal()];
				if (band(hp) != before)
					change++;
				if (hp <= 0)
				{
					barrier = null;
					broken = true;
					breaks++;
					change++;
					through += creatures;
					creatures = 0;
				}
			}
			else
				through += .6 * spawn;
			drain += .6 * .4 * through;
			power -= (int) drain;
			drain -= (int) drain;
			int n = guards.size();
			for (Iterator<double[]> i = guards.iterator(); i.hasNext();)
			{
				double[] g = i.next();
				g[1] -= .6 * WEAR * g[2] * Math.min(all, CROWD) / n / TOUGH[(int) g[0]];
				if (g[1] <= 0)
				{
					i.remove();
					change++;
				}
			}
		}
	}
	static double[] KILL = {.08, .09, .12, .19}, TOUGH = {.35, .7, 1, 1.5}, MAX = {50, 100, 200, 400}, HEAL = {10, 25, 50, 100};
	// Held against 52 recorded games: of the last 28, played much by this advice, 26 were won, 2 lost a barrier, and 5.8 guardians were
	// made in one. Here 90% are won, 11% lose a barrier, and 5.6 are made. Of all recorded games in which it fell 1 of 9 was won.
	static double STRENGTH = .6, SPAWN = .137, BURN = .12, GREAT_GUARDIAN_KILL = .12, HIT = .1, WEAR = .0125, CROWD = 3, GAME = .08, WAVE = .8,
		HARDY = .5;
	double seenHp, fall;
	int seenAt;
	CellTier seenTier;
	double luck, wave;
	int waveEnd;
	final Random n = new Random();
	double noise(double s)
	{
		return s == 0 ? 1 : Math.exp(s * n.nextGaussian() - s * s / 2);
	}

	double[] guard(int tier)
	{
		return new double[]{tier, 1, noise(HARDY), -1};
	}
	double creatures, through, drain;
	int breaks;
	static int band(double h)
	{
		return h < .25 ? 0 : h < .35 ? 1 : h < .5 ? 2 : h < .6 ? 3 : h < .9 ? 4 : 5;
	}

	// The Great Guardian takes up five by five tiles.
	static WorldPoint besideGuardian(WorldPoint me)
	{
		return p(Math.max(3613, Math.min(3617, me.getX())), Math.max(9501, Math.min(9505, me.getY())));
	}

	boolean walk(WorldPoint to)
	{
		if (to == AT.get(Target.GREAT_GUARDIAN))
			to = besideGuardian(me);
		int dist = d(me, to);
		if (dist <= 1)
			return true;
		int s = Math.min(2, dist);
		me = p(me.getX() + Integer.signum(to.getX() - me.getX()) * Math.min(s, Math.abs(to.getX() - me.getX())),
			me.getY() + Integer.signum(to.getY() - me.getY()) * Math.min(s, Math.abs(to.getY() - me.getY())));
		return false;
	}

	void act(Instruction n)
	{
		if (r.nextInt(100) < slow)
			return;
		// The essence is dropped on the run.
		if (n.getStep() == Step.MINE_FRAGMENTS && !n.getItems().isEmpty())
		{
			ess--;
			change++;
		}
		WorldPoint to = n.getTarget() == Target.ALTAR_PORTAL
			? ALTARS.get(n.getAltar())
			: n.getTarget() == Target.CELL_TILE ? n.getLocation() : AT.get(n.getTarget());
		switch (n.getStep())
		{
			case DROP_ESSENCE :
				ess--;
				change++;
				return;
			case CRAFT_RUNES :
				if (tick - since >= stay * .55)
				{
					if (ess == 0)
					{
						ess = pouched;
						pouched = 0;
					}
					int made = ess;
					if (finds(made, luckyFind) && TALISMANS && room.getCellTier().isAtLeast(CellTier.STRONG))
						talismans.add(room);
					stones += made;
					if (room.getAlignment() == Alignment.CATALYTIC)
						catalytic += made;
					ess = 0;
					if ((cell == null) && cells > 0)
					{
						cells--;
						cell = room.getCellTier();
					}
					change++;
				}
				return;
			case LEAVE_ALTAR :
				if (tick - since >= stay - (pouched > 0 ? 2 : 0))
				{
					loc = Location.TEMPLE;
					me = p(3615, 9491);
					room = null;
					change++;
				}
				return;
			// From recordings: the first essence 6 ticks after the message, then 4 every 3 ticks.
			case MINE_HUGE_REMAINS :
				if (tick - entered >= 6)
				{
					mined += 4 / 3.0;
					ess += Math.min(free(), (int) mined);
					mined -= (int) mined;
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
				leaving = -1;
				loc = Location.TEMPLE;
				me = p(3604, 9493);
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
		if (to == null || !walk(to))
			return;
		switch (n.getStep())
		{
			case PRE_TAKE_CELLS :
				cells = 10;
				change++;
				break;
			case TAKE_CHISEL :
				chisel = true;
				change++;
				break;
			case PRE_TAKE_WEAK_CELL :
				cell = CellTier.WEAK;
				change++;
				break;
			case PRE_BUILD_GUARDIAN :
			case CELL_GUARDIAN :
				if (n.getHeadline().startsWith("Wait"))
					break;
				if (++standing < PILE_TICKS)
					break;
				guards.add(guard(cell.ordinal()));
				if (n.getTarget() == Target.ESSENCE_PILE_ELEMENTAL)
					elE += cell.getGuardianEnergy();
				else
					catE += cell.getGuardianEnergy();
				cell = null;
				change++;
				break;
			case PRE_BUILD_BARRIER :
			case CELL_BARRIER_BUILD :
				if (n.getLocation().equals(CENTRE))
				{
					barrier = CellTier.WEAK;
					hp = .4;
				}
				else if (n.getLocation().equals(RIGHT))
					right = CellTier.WEAK;
				else
					flips.add("stray barrier");
				cell = null;
				change++;
				break;
			case CELL_BARRIER_UPGRADE :
				barrier = CellTier.values()[barrier.ordinal() + 1];
				hp = .5;
				elE += cell.getStrengthenEnergy();
				catE += cell.getStrengthenEnergy();
				cell = null;
				change++;
				break;
			case CELL_BARRIER_RECHARGE :
				hp = Math.min(1, hp + HEAL[cell.ordinal()] / MAX[barrier.ordinal()]);
				elE += cell.getRechargeEnergy();
				catE += cell.getRechargeEnergy();
				cell = null;
				change++;
				break;
			case REPAIR_TILE :
				frags -= 12;
				broken = false;
				change++;
				break;
			case MINE_FRAGMENTS :
			case MINE_FRAGMENTS_FOR_REPAIR :
				if (tick >= 0)
				{
					frags += (n.getTarget() == Target.LARGE_REMAINS ? tick % 33 == 0 : tick % 3 == 0) ? 0 : 1;
					change++;
				}
				break;
			case CRAFT_ESSENCE :
				if (frags > 0 && free() > 0)
				{
					frags--;
					ess++;
					change++;
				}
				break;
			case POWER_UP :
				power += stones;
				stonesUsed += stones;
				if (tick > 0 && (power - stones) * 100 / 263 < 60 && power * 100 / 263 >= 60)
				{
					if (barrier != null)
						hp -= (right != null ? 19 : 50) / MAX[barrier.ordinal()];
				}
				elE += 2 * (stones - catalytic);
				catE += 2 * catalytic;
				stones = catalytic = 0;
				change++;
				break;
			case GO_TO_ALTAR :
				if (++standing < GUARDIAN_TICKS)
					break;
				boolean open = n.getAltar() == el || n.getAltar() == cat;
				if (open || talismans.remove(n.getAltar()))
				{
					byTalisman += open ? 0 : 1;
					since = tick;
					stay = INSIDE.get(n.getAltar())[ess + pouched > 0 ? 1 : 0];
					loc = Location.ALTAR_ROOM;
					room = n.getAltar();
					setupDone = true;
					change++;
				}
				break;
			case ENTER_PORTAL :
				if (++standing < PORTAL_TICKS)
					break;
				loc = Location.HUGE_REMAINS;
				entered = tick;
				leaving = -1;
				change++;
				break;
			default :
				break;
		}
	}

	void play()
	{
		Planner planner = new Planner();
		AltarWait wait = new AltarWait();
		PlannerSettings c = PlannerSettings.builder().strategy(Strategy.SOLO).build();
		Deque<Object[]> recent = new ArrayDeque<>();
		String prev = "";
		for (; tick < 3000; tick++)
		{
			world();
			if (power >= 263)
			{
				result = "won " + (int) (tick * .6) + "s";
				return;
			}
			if (power <= 0)
			{
				result = "lost " + (int) (tick * .6) + "s";
				return;
			}
			Snapshot s = snap();
			s = s.toBuilder().altarWaitOver(wait.isOver(s)).build();
			Instruction n = planner.plan(s, c);
			wait.told(s, n);
			String key = n.getStep() + "@" + n.getTarget() + (n.getAltar() == null ? "" : n.getAltar())
				+ (n.getTarget() == Target.CELL_TILE ? n.getLocation().getX() : "");
			if (!key.equals(prev))
			{
				log.append(String.format("%4ds p%d%% g%d b%s/%d f%d e%d s%d c%s %s | %s%n", (int) (tick * .6), power * 100 / 263, guards.size(), barrier,
					(int) (hp * 100), frags, ess + pouched, stones, cell, n.getHeadline(), n.getDetail()));
				recent.addLast(new Object[]{key, change, tick});
				if (recent.size() > 3)
					recent.removeFirst();
				if (recent.size() == 3)
				{
					Object[][] q = recent.toArray(new Object[0][]);
					if (q[0][0].equals(q[2][0]) && (int) q[2][1] - (int) q[1][1] <= 0 && loc == Location.TEMPLE)
						flips.add(q[0][0] + " <> " + q[1][0]);
				}
				prev = key;
			}
			last = n.getStep();
			lastTarget = n.getTarget();
			lastAltar = n.getAltar();
			lastTile = n.getTarget() == Target.CELL_TILE ? n.getLocation() : null;
			// New advice is followed a moment later. Until then a walk to an altar, mining and crafting go on.
			String now = key + loc;
			if (!now.equals(told))
			{
				told = now;
				hold = tick < 200 || loc != Location.TEMPLE ? 0
					: (n.getStep() == Step.GO_TO_ALTAR ? REACTION : KNOWN)[r.nextInt(REACTION.length)];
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
