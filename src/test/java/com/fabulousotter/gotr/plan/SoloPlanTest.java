package com.fabulousotter.gotr.plan;

import com.fabulousotter.gotr.model.Altar;
import com.fabulousotter.gotr.model.CellTier;
import com.fabulousotter.gotr.model.PouchType;
import com.fabulousotter.gotr.state.BarrierState;
import com.fabulousotter.gotr.state.GamePhase;
import com.fabulousotter.gotr.state.Location;
import com.fabulousotter.gotr.state.PouchState;
import com.fabulousotter.gotr.state.Snapshot;
import com.google.common.collect.ImmutableList;
import com.google.common.collect.ImmutableMap;
import com.google.common.collect.ImmutableSet;
import net.runelite.api.coords.WorldPoint;
import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotEquals;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;
import org.junit.Test;

public class SoloPlanTest
{
	private static final WorldPoint CENTRE = new WorldPoint(3615, 9510, 0);
	private static final WorldPoint LEFT = new WorldPoint(3605, 9508, 0);
	private static final WorldPoint RIGHT = new WorldPoint(3625, 9508, 0);
	private static final PlannerSettings SOLO = PlannerSettings.builder().strategy(Strategy.SOLO).build();
	private static final PlannerSettings MASS = PlannerSettings.builder().strategy(Strategy.MASS).build();

	private final Planner planner = new Planner();

	private static Snapshot.SnapshotBuilder game()
	{
		return Snapshot.builder().location(Location.TEMPLE).phase(GamePhase.ACTIVE)
			.playerLocation(new WorldPoint(3615, 9500, 0))
			.portalGuardians(ImmutableMap.of(Altar.FIRE, new WorldPoint(3617, 9514, 0), Altar.BLOOD, new WorldPoint(3613, 9514, 0)))
			.barriers(ImmutableList.of(new BarrierState(CENTRE, CellTier.STRONG, -1)))
			.emptyTiles(ImmutableList.of(LEFT, RIGHT))
			.anyPortalThisGame(true).altarVisitedThisGame(true)
			.maxPower(100).power(30).guardiansActive(2).guardiansMax(2)
			.runecraftLevel(85).agilityLevel(70).magicLevel(90).chisel(true).pickaxe(true)
			.unchargedCells(5);
	}

	// Whether the defence is too weak for the stones in hand. If not, they are handed in, at once or on the way to the altar.
	private boolean held(Snapshot s)
	{
		Instruction next = planner.plan(s, SOLO);
		return next.getStep() != Step.POWER_UP && !next.getDetail().contains("Hand in your stones later");
	}

	private static Snapshot.SnapshotBuilder loaded()
	{
		return game().essence(24).freeSlots(0).activeElemental(Altar.FIRE).activeCatalytic(Altar.MIND);
	}

	@Test
	public void bankedPointsDoNotSendSoloToAWeakAltar()
	{
		Instruction next = planner.plan(loaded().savedElementalPoints(10).savedCatalyticPoints(4).build(), SOLO);
		assertEquals(Step.GO_TO_ALTAR, next.getStep());
		assertEquals(Altar.FIRE, next.getAltar());
	}

	@Test
	public void cellsAreFetchedBeforeAnAltarTripWithNone()
	{
		assertEquals(Step.PRE_TAKE_CELLS, planner.plan(loaded().unchargedCells(0).build(), SOLO).getStep());
		assertEquals(Step.GO_TO_ALTAR, planner.plan(loaded().unchargedCells(1).build(), SOLO).getStep());
	}

	@Test
	public void cellsAreFetchedBeforeTheyRunOut()
	{
		// Recorded: none left on the way to fire at 9:46, so the trip brought no overcharged cell.
		Snapshot s = ready(50).fragments(158).chargedCell(CellTier.OVERCHARGED).barriers(centre(CellTier.OVERCHARGED, 44)).unchargedCells(1).build();
		Instruction fetch = planner.plan(s, SOLO);
		assertEquals(Step.PRE_TAKE_CELLS, fetch.getStep());
		assertTrue(fetch.getDetail().startsWith("Only 1 left"));
		assertEquals(Step.PRE_TAKE_CELLS, planner.plan(s.toBuilder().unchargedCells(0).build(), SOLO).getStep());
		assertEquals(Step.CRAFT_ESSENCE, planner.plan(s.toBuilder().unchargedCells(3).build(), SOLO).getStep());
		// Never instead of a useful altar, nor for the last few percent.
		Snapshot fire = s.toBuilder().chargedCell(null).activeElemental(Altar.FIRE).altarSecondsRemaining(18).build();
		assertEquals(Step.GO_TO_ALTAR, planner.plan(fire, SOLO).getStep());
		assertNotEquals(Step.PRE_TAKE_CELLS, planner.plan(s.toBuilder().power(250).build(), SOLO).getStep());
	}

	@Test
	public void theLastCellIsUsedBeforeTheRiftCloses()
	{
		PlannerSettings runes = SOLO.toBuilder().depositRunes(true).build();
		// A recorded game ended with an overcharged cell in hand, told to deposit runes for the 19 s the rift took to close.
		Snapshot s = ready(99).phase(GamePhase.CLOSING).power(263).chargedCell(CellTier.OVERCHARGED).depositableRunes(1).unchargedCells(6).build();
		Instruction tile = planner.plan(s, runes);
		assertEquals(Step.CELL_BARRIER_BUILD, tile.getStep());
		assertEquals(LEFT, tile.getLocation());
		Snapshot built = s.toBuilder().emptyTiles(ImmutableList.of()).build();
		assertEquals(Step.CELL_BARRIER_RECHARGE, planner.plan(built, runes).getStep());
		assertEquals(Step.CELL_GUARDIAN, planner.plan(built.toBuilder().guardiansActive(1).build(), runes).getStep());
		// Stones first, then the cell, then the runes. Once closed it is the next game's.
		assertEquals(Step.POWER_UP, planner.plan(s.toBuilder().elementalStones(3).build(), runes).getStep());
		assertEquals(Step.DEPOSIT_RUNES, planner.plan(s.toBuilder().chargedCell(null).build(), runes).getStep());
		assertEquals(Step.DEPOSIT_RUNES, planner.plan(s.toBuilder().power(0).build(), runes).getStep());
		// Cells give at most 450 energy a game.
		assertEquals(Step.DEPOSIT_RUNES, planner.plan(s.toBuilder().cellEnergyCapped(true).build(), runes).getStep());
		// The winning stones never wait for a cell.
		assertEquals(Step.POWER_UP, planner.plan(s.toBuilder().phase(GamePhase.ACTIVE).power(254).elementalStones(9).build(), runes).getStep());
	}

	@Test
	public void oneLoadFromWinningNoCellIsFetched()
	{
		// Recorded, 12:35: 95%, 55 fragments, and sent to the earth altar with 2 essence.
		Snapshot s = recorded(95).fragments(53).essence(2).freeSlots(22).guardiansActive(1).guardianTiers(ImmutableList.of(CellTier.STRONG)).unchargedCells(8)
			.barriers(centre(CellTier.OVERCHARGED, 56)).activeElemental(Altar.EARTH).activeCatalytic(Altar.BODY).altarSecondsRemaining(18).build();
		assertEquals(Step.CRAFT_ESSENCE, planner.plan(s, SOLO).getStep());
		assertEquals(Step.GO_TO_ALTAR, planner.plan(s.toBuilder().essence(17).fragments(38).build(), SOLO).getStep());
		// Nor with no guardian left, but not without the fragments for it.
		assertEquals(Step.CRAFT_ESSENCE, planner.plan(s.toBuilder().guardiansActive(0).guardianTiers(ImmutableList.of()).build(), SOLO).getStep());
		assertEquals(Step.GO_TO_ALTAR, planner.plan(s.toBuilder().fragments(5).build(), SOLO).getStep());
	}

	@Test
	public void theWinningLoadIsCraftedNotMined()
	{
		// Recorded, 14:28: 90%, 82 fragments, the barrier at 18%, and sent into the portal. The barrier broke, and from 92% it was lost.
		Snapshot s = recorded(90).fragments(82).freeSlots(22).guardiansActive(1).guardianTiers(ImmutableList.of(CellTier.OVERCHARGED)).unchargedCells(5)
			.barriers(centre(CellTier.OVERCHARGED, 18)).pouches(ImmutableList.of(new PouchState(PouchType.SMALL, 0, 3, false), new PouchState(PouchType.MEDIUM, 0, 6, false)))
			.secondsSinceStart(868).portalOpen(true).portalSecondsRemaining(15).activeElemental(Altar.FIRE).altarSecondsRemaining(17).build();
		Instruction craft = planner.plan(s, SOLO);
		assertEquals(Step.CRAFT_ESSENCE, craft.getStep());
		assertEquals("Craft your last load: it wins the game", craft.getHeadline());
		assertEquals(Urgency.HIGH, craft.getUrgency());
		assertEquals(Step.GO_TO_ALTAR, planner.plan(s.toBuilder().essence(22).freeSlots(0).fragments(54).pouches(ImmutableList.of(new PouchState(PouchType.SMALL, 3, 3, false), new PouchState(PouchType.MEDIUM, 6, 6, false))).build(), SOLO).getStep());
		// Too few fragments for it: the portal has them.
		assertEquals(Step.ENTER_PORTAL, planner.plan(s.toBuilder().fragments(10).activeElemental(Altar.AIR).build(), SOLO).getStep());
	}

	@Test
	public void aGuardianHalfGoneIsNotReadyForTheRift()
	{
		// Recorded, 7:24: from 55% past 60% with a guardian at 10%. It fell, only medium cells could be had, and from 99% the game was lost.
		Snapshot s = ready(55).fragments(99).elementalStones(30).freeSlots(20).guardianHealth(10).unchargedCells(3).chargedCell(CellTier.OVERCHARGED)
			.guardianTiers(ImmutableList.of(CellTier.OVERCHARGED, CellTier.STRONG)).barriers(centre(CellTier.STRONG, 46))
			.secondsSinceStart(444).activeElemental(Altar.WATER).activeCatalytic(Altar.COSMIC).altarSecondsRemaining(13).build();
		assertTrue(held(s));
		assertFalse(held(s.toBuilder().guardianHealth(80).build()));
	}

	@Test
	public void theFirstPortalIsNotTakenWithAWeakBarrier()
	{
		// Recorded, 2:49: an overcharged and a strong guardian, the weak barrier at 40%. It was at 4% after the portal, and water had opened meanwhile.
		// In another game it was at 8%, and fell.
		Snapshot s = recorded(10).fragments(182).freeSlots(22).unchargedCells(8).barriers(centre(CellTier.WEAK, 40)).runecraftLevel(50)
			.secondsSinceStart(169).portalOpen(true).portalSecondsRemaining(11).activeElemental(Altar.AIR).activeCatalytic(Altar.COSMIC).altarSecondsRemaining(10).build();
		assertNotEquals(Step.ENTER_PORTAL, planner.plan(s, SOLO).getStep());
		assertEquals(Step.ENTER_PORTAL, planner.plan(s.toBuilder().barriers(centre(CellTier.MEDIUM, 48)).build(), SOLO).getStep());
		Snapshot water = s.toBuilder().portalOpen(false).portalSecondsRemaining(-1).activeElemental(Altar.WATER).activeCatalytic(Altar.BODY).altarSecondsRemaining(18).build();
		assertEquals(Altar.WATER, planner.plan(water, SOLO).getAltar());
	}

	@Test
	public void theWaitSaysWhatItIsFor()
	{
		// Recorded, 6:38 to 7:40 with a full load, an overcharged cell and 20 stones: "Your defences are too weak for it".
		Snapshot s = recorded(40).fragments(116).essence(20).freeSlots(0).elementalStones(20).guardianHealth(13).unchargedCells(4).chargedCell(CellTier.OVERCHARGED)
			.pouches(ImmutableList.of(new PouchState(PouchType.SMALL, 3, 3, false), new PouchState(PouchType.MEDIUM, 6, 6, false), new PouchState(PouchType.LARGE, 9, 9, false)))
			.barriers(centre(CellTier.STRONG, 46)).runecraftLevel(50).secondsSinceStart(420).activeElemental(Altar.AIR).activeCatalytic(Altar.DEATH).altarSecondsRemaining(16).build();
		Instruction next = planner.plan(s, SOLO);
		assertEquals("Keep your stones, do not power up yet", next.getHeadline());
		assertEquals("A guardian is down to 13%: your cell replaces it once it falls - Wait here: the altars change in 16s", next.getDetail());
	}

	@Test
	public void aGuardianHalfGoneBehindAStrongBarrierIsNotWaitedFor()
	{
		// Recorded, 7:34 to 9:20: an overcharged guardian at 23% and the other at 43%, a strong cell in hand and the barrier
		// at 100%: "Keep your stones, do not power up yet" for nearly two minutes, the guardian named as the reason.
		Snapshot s = ready(50).guardianHealth(23).barriers(centre(CellTier.OVERCHARGED, 100)).chargedCell(CellTier.STRONG).elementalStones(15)
			.catalyticStones(15).fragments(43).freeSlots(20).activeElemental(Altar.WATER).activeCatalytic(Altar.MIND).altarSecondsRemaining(9)
			.secondsSinceStart(508).lastStep(Step.LEAVE_ALTAR).build();
		// The stones are still kept here, for the fragments to finish the game, and the panel says so.
		Instruction fragments = planner.plan(s, SOLO);
		assertEquals("Keep your stones, do not power up yet", fragments.getHeadline());
		assertTrue(fragments.getDetail(), fragments.getDetail().startsWith("Fragments first"));
		// Without the cell to replace it, or behind a barrier the creatures get through, the guardian is waited for.
		assertTrue(planner.plan(s.toBuilder().chargedCell(null).build(), SOLO).getDetail().startsWith("A guardian is down to 23%"));
		assertTrue(planner.plan(s.toBuilder().barriers(centre(CellTier.OVERCHARGED, 60)).build(), SOLO).getDetail().startsWith("A guardian is down to 23%"));
	}

	@Test
	public void aFirmBarrierAllowsForThePortalWithAWeakGuardian()
	{
		// Recorded, 7:17: a guardian at 23%, the strong cell for it in hand, the strong barrier at 66%, and "Mine nearby" with a portal open. The portal
		// was taken, and the guardian stood until 8:20.
		Snapshot s = ready(50).fragments(103).elementalStones(20).freeSlots(17).unchargedCells(3).chargedCell(CellTier.STRONG).runecraftLevel(53).guardianHealth(23)
			.barriers(centre(CellTier.STRONG, 66)).secondsSinceStart(437).portalOpen(true).portalSecondsRemaining(21)
			.activeElemental(Altar.AIR).activeCatalytic(Altar.MIND).altarSecondsRemaining(19).build();
		assertEquals(Step.ENTER_PORTAL, planner.plan(s, SOLO).getStep());
		assertNotEquals(Step.ENTER_PORTAL, planner.plan(s.toBuilder().barriers(centre(CellTier.STRONG, 45)).build(), SOLO).getStep());
		assertNotEquals(Step.ENTER_PORTAL, planner.plan(s.toBuilder().guardiansActive(1).guardianTiers(ImmutableList.of(CellTier.OVERCHARGED)).build(), SOLO).getStep());
	}

	@Test
	public void aLoadIsNotHeldForAnOverchargedAltarForEver()
	{
		// Recorded, 4:43 to 6:22: a full load and an overcharged cell in hand, two strong guardians, the strong barrier at 48%, and "Mine nearby"
		// for 99 s, through earth twice, until a guardian fell.
		Snapshot s = recorded(27).fragments(106).essence(23).freeSlots(0).unchargedCells(5).chargedCell(CellTier.OVERCHARGED).secondsSinceStart(301)
			.guardianTiers(ImmutableList.of(CellTier.STRONG, CellTier.STRONG)).guardianHealth(83).barriers(centre(CellTier.STRONG, 48))
			.pouches(ImmutableList.of(new PouchState(PouchType.COLOSSAL, 16, 16, false)))
			.activeElemental(Altar.EARTH).activeCatalytic(Altar.COSMIC).questLockedAltars(ImmutableSet.of(Altar.DEATH, Altar.BLOOD))
			.altarSecondsRemaining(17).secondsToNextPortal(-1).secondsSinceLastPortal(1).build();
		Instruction wait = planner.plan(s, SOLO);
		assertEquals("Mine nearby: the altars change in 17s", wait.getHeadline());
		assertTrue(wait.isWaitWithLoad());
		Snapshot over = s.toBuilder().altarWaitOver(true).build();
		Instruction next = planner.plan(over, SOLO);
		assertEquals(Step.CELL_BARRIER_UPGRADE, next.getStep());
		assertEquals("Strengthen the barrier, then run to the earth altar", next.getHeadline());
		// No strong altar open: the load is taken to a lesser one all the same.
		assertEquals(Step.MINE_FRAGMENTS, planner.plan(s.toBuilder().activeElemental(Altar.WATER).build(), SOLO).getStep());
		assertEquals(Step.GO_TO_ALTAR, planner.plan(over.toBuilder().activeElemental(Altar.WATER).build(), SOLO).getStep());
		// Without a load in hand the cell waits for an overcharged altar as before.
		assertNotEquals(Step.CELL_BARRIER_UPGRADE, planner.plan(over.toBuilder().essence(0).freeSlots(23)
			.pouches(ImmutableList.of(new PouchState(PouchType.COLOSSAL, 0, 16, false))).build(), SOLO).getStep());
		// A trip begun goes on when a guardian or the barrier wears meanwhile.
		Snapshot under = over.toBuilder().activeElemental(Altar.WATER).lastStep(Step.GO_TO_ALTAR).lastAltar(Altar.WATER).power(100).build();
		assertEquals(Step.GO_TO_ALTAR, planner.plan(under, SOLO).getStep());
		assertEquals(Step.MINE_FRAGMENTS, planner.plan(under.toBuilder().lastStep(Step.MINE_FRAGMENTS).build(), SOLO).getStep());
	}

	@Test
	public void theRiftIsNotSetBurningWithAGuardianMissing()
	{
		// Recorded, 7:53: one guardian fallen, the overcharged barrier at 37%, a strong cell in hand, and "Power up the Great Guardian", from 46 to 62%.
		// The game was lost.
		Snapshot s = recorded(46).fragments(94).catalyticStones(43).freeSlots(24).unchargedCells(5).chargedCell(CellTier.STRONG).secondsSinceStart(473)
			.guardiansActive(1).guardianTiers(ImmutableList.of(CellTier.OVERCHARGED)).guardianHealth(86).barriers(centre(CellTier.OVERCHARGED, 37))
			.activeElemental(Altar.WATER).activeCatalytic(Altar.NATURE).questLockedAltars(ImmutableSet.of(Altar.DEATH, Altar.BLOOD))
			.altarSecondsRemaining(4).secondsToNextPortal(94).build();
		Instruction next = planner.plan(s, SOLO);
		assertEquals(Step.CELL_GUARDIAN, next.getStep());
		assertTrue(next.getDetail(), next.getDetail().startsWith("Do not power up yet"));
		// Past 60% it burns already, and the stones are not held.
		assertFalse(planner.plan(s.toBuilder().power(66 * 263 / 100).build(), SOLO).getDetail().contains("Do not power up yet"));
	}

	@Test
	public void theLastLoadIsFinishedWithTheCellForALowGuardianInHand()
	{
		// Recorded, 9:01: "Craft your last load: it wins the game", and some 7 essence short of it "Recharge the barrier, power up, then run to the
		// fire altar"; with the stones in, at the altar, the last load again. It was 98% then, and took another load.
		Snapshot s = ready(71).power(188).fragments(42).essence(11).elementalStones(38).freeSlots(12).unchargedCells(8).chargedCell(CellTier.OVERCHARGED)
			.pouches(ImmutableList.of(new PouchState(PouchType.COLOSSAL, 16, 16, false))).guardianHealth(16).barriers(centre(CellTier.OVERCHARGED, 68))
			.activeElemental(Altar.FIRE).activeCatalytic(Altar.MIND).altarSecondsRemaining(15).secondsSinceStart(541).secondsToNextPortal(30)
			.lastStep(Step.CRAFT_ESSENCE).build();
		Instruction next = planner.plan(s, SOLO);
		assertEquals("Craft your last load: it wins the game", next.getHeadline());
		assertTrue(next.getDetail(), next.getDetail().contains("keep your cell ready for it"));
		// A cell that makes no better guardian is no reason to stay.
		assertNotEquals(Step.CRAFT_ESSENCE, planner.plan(s.toBuilder().chargedCell(CellTier.MEDIUM).build(), SOLO).getStep());
	}

	@Test
	public void theWinningLoadGoesStraightToTheAltar()
	{
		// Recorded, 10:38: "Power up, then run to the fire altar - Your load wins the game", and a second later "Recharge the barrier, power up, then
		// run to the fire altar". The altar closed as he got there.
		Snapshot s = ready(78).power(206).fragments(32).essence(8).elementalStones(38).freeSlots(12).unchargedCells(8).chargedCell(CellTier.OVERCHARGED)
			.pouches(ImmutableList.of(new PouchState(PouchType.COLOSSAL, 16, 16, false))).guardianHealth(23).barriers(centre(CellTier.OVERCHARGED, 67))
			.activeElemental(Altar.FIRE).activeCatalytic(Altar.CHAOS).altarSecondsRemaining(16).secondsSinceStart(639).secondsToNextPortal(78)
			.lastStep(Step.CRAFT_ESSENCE).build();
		Instruction next = planner.plan(s, SOLO);
		assertEquals("Power up, then run to the fire altar", next.getHeadline());
		assertEquals("Your load wins the game", next.getDetail());
		// Once said it holds for what a stray creature takes meanwhile, and a walk to the barrier is not broken off.
		assertEquals(Step.POWER_UP, planner.plan(s.toBuilder().power(203).lastStep(Step.POWER_UP).build(), SOLO).getStep());
		assertEquals(Step.CELL_BARRIER_RECHARGE, planner.plan(s.toBuilder().lastStep(Step.CELL_BARRIER_RECHARGE).build(), SOLO).getStep());
	}

	@Test
	public void theCellGoesFirstWhereTheStonesGoInOnTheWay()
	{
		// Recorded, 3:33 and 8:42: "Strengthen the barrier, power up, then run to the fire altar" over "Do not power up yet: your defences are too weak for it".
		Snapshot s = recorded(5).fragments(136).elementalStones(76).freeSlots(18).unchargedCells(6).chargedCell(CellTier.STRONG).secondsSinceStart(213)
			.guardianTiers(ImmutableList.of(CellTier.WEAK, CellTier.STRONG)).guardianHealth(100).barriers(centre(CellTier.MEDIUM, 48))
			.activeElemental(Altar.FIRE).activeCatalytic(Altar.BODY).questLockedAltars(ImmutableSet.of(Altar.DEATH, Altar.BLOOD))
			.altarSecondsRemaining(19).secondsToNextPortal(83).build();
		Instruction next = planner.plan(s, SOLO);
		assertEquals("Strengthen the barrier, power up, then run to the fire altar", next.getHeadline());
		assertEquals("Place your cell first, then power up - Overcharged cell there, and you can carry only one", next.getDetail());
	}

	@Test
	public void theSwapSaysWhichAltarItIsFor()
	{
		// Recorded, 6:40: fire opened with a strong cell in hand, and "Recharge the strong barrier" was left until the load was done, with 5 s left of fire.
		Snapshot s = ready(34).fragments(112).essence(11).freeSlots(8).elementalStones(38).unchargedCells(4).chargedCell(CellTier.STRONG).runecraftLevel(53)
			.barriers(centre(CellTier.STRONG, 42)).guardianHealth(100).secondsSinceStart(400).secondsToNextPortal(31).lastStep(Step.CRAFT_ESSENCE)
			.activeElemental(Altar.FIRE).activeCatalytic(Altar.LAW).altarSecondsRemaining(18).guardianTravelTicks(ImmutableMap.of(Altar.FIRE, 20)).build();
		Instruction next = planner.plan(s, SOLO);
		assertEquals(Step.CELL_BARRIER_RECHARGE, next.getStep());
		assertEquals("Recharge the barrier, power up, then run to the fire altar", next.getHeadline());
		assertEquals("Overcharged cell there, and you can carry only one", next.getDetail());
		// The stones go in on the way, as no altar lets anyone in with them; without stones there is nothing to say of them.
		assertEquals("Recharge the barrier, then run to the fire altar", planner.plan(s.toBuilder().elementalStones(0).build(), SOLO).getHeadline());
		// Kept to on the way, but with fire out of reach the cell is kept after all.
		Snapshot going = s.toBuilder().lastStep(Step.CELL_BARRIER_RECHARGE).altarSecondsRemaining(9).build();
		assertEquals(Step.CELL_BARRIER_RECHARGE, planner.plan(going, SOLO).getStep());
		assertNotEquals(Step.CELL_BARRIER_RECHARGE, planner.plan(going.toBuilder().altarSecondsRemaining(5).barriers(centre(CellTier.STRONG, 60)).build(), SOLO).getStep());
	}

	@Test
	public void thePowerUpSaysWhichAltarItIsFor()
	{
		// Recorded, 8:38: "Power up the Great Guardian" as nature opened, and the load was finished first.
		Snapshot s = ready(67).fragments(88).essence(11).freeSlots(9).elementalStones(31).unchargedCells(10)
			.guardianTiers(ImmutableList.of(CellTier.STRONG, CellTier.MEDIUM)).barriers(centre(CellTier.OVERCHARGED, 50)).guardianHealth(20)
			.runecraftLevel(49).lastStep(Step.CRAFT_ESSENCE).secondsSinceStart(518).activeElemental(Altar.AIR).activeCatalytic(Altar.NATURE).altarSecondsRemaining(19).build();
		Instruction next = planner.plan(s, SOLO);
		assertEquals(Step.POWER_UP, next.getStep());
		assertEquals("Power up, then run to the nature altar", next.getHeadline());
		assertEquals("Strong cell there", next.getDetail());
		// Recorded, 11:13: "then run to the earth altar" with 2 s left of it.
		Snapshot late = recorded(80).fragments(42).essence(20).freeSlots(0).elementalStones(40).unchargedCells(7).runecraftLevel(50).lastStep(Step.POWER_UP)
			.guardianTiers(ImmutableList.of(CellTier.STRONG, CellTier.MEDIUM)).barriers(centre(CellTier.OVERCHARGED, 34))
			.secondsSinceStart(673).activeElemental(Altar.EARTH).activeCatalytic(Altar.BODY).altarSecondsRemaining(2).build();
		assertEquals("Power up the Great Guardian", planner.plan(late, SOLO).getHeadline());
		// The load wins the game: the shorter trip of the two, whatever the cell.
		assertEquals("Power up, then run to the body altar", planner.plan(late.toBuilder().altarSecondsRemaining(18).build(), SOLO).getHeadline());
		// Recorded, 11:46: "Weak cell there", with the load that won the game in hand.
		Instruction winning = planner.plan(late.toBuilder().altarSecondsRemaining(18).activeElemental(Altar.AIR).build(), SOLO);
		assertEquals("Power up, then run to the air altar", winning.getHeadline());
		assertEquals("Run to the air altar", winning.getThen().getHeadline());
		assertEquals("Your load wins the game", winning.getDetail());
	}

	@Test
	public void aTalismanCountsForAnAltarAboutToClose()
	{
		// Recorded, 6:50 to 7:00: to the barrier and then to fire by talisman, "Power up the Great Guardian" as fire itself opened, and back again.
		Snapshot s = ready(43).fragments(61).essence(19).freeSlots(0).elementalStones(20).unchargedCells(10).chargedCell(CellTier.OVERCHARGED)
			.pouches(ImmutableList.of(new PouchState(PouchType.LARGE, 9, 9, false))).guardianTiers(ImmutableList.of(CellTier.OVERCHARGED, CellTier.OVERCHARGED)).guardianHealth(66)
			.barriers(centre(CellTier.OVERCHARGED, 59)).talismans(ImmutableSet.of(Altar.FIRE)).lastStep(Step.CELL_BARRIER_RECHARGE)
			.activeElemental(Altar.WATER).activeCatalytic(Altar.LAW).altarSecondsRemaining(3).build();
		Instruction shut = planner.plan(s, SOLO);
		assertEquals("Recharge the barrier, power up, then run to the fire altar", shut.getHeadline());
		assertTrue(shut.getDetail(), shut.getDetail().contains("Keep your fire talisman, it opens that altar"));
		Snapshot opening = s.toBuilder().activeElemental(Altar.FIRE).activeCatalytic(null).altarSecondsRemaining(0).build();
		assertEquals(shut.getHeadline(), planner.plan(opening, SOLO).getHeadline());
		// With the time to get there it is an open altar like any other.
		assertFalse(planner.plan(opening.toBuilder().altarSecondsRemaining(18).build(), SOLO).getDetail().contains("talisman"));
		assertNotEquals(shut.getHeadline(), planner.plan(opening.toBuilder().talismans(ImmutableSet.of()).build(), SOLO).getHeadline());
	}

	@Test
	public void anEssenceMakesRoomForAWeakCell()
	{
		// Recorded, 5:37: one guardian left, no useful altar, and 20 s of waiting with a full load and the table close by.
		Snapshot s = ready(26).fragments(106).essence(20).freeSlots(0).elementalStones(39).unchargedCells(5).weakCellTablePresent(true)
			.guardiansActive(1).guardianTiers(ImmutableList.of(CellTier.OVERCHARGED)).barriers(centre(CellTier.OVERCHARGED, 45))
			.activeElemental(Altar.AIR).activeCatalytic(null).altarSecondsRemaining(18).lastStep(Step.MINE_FRAGMENTS).build();
		Instruction drop = planner.plan(s, SOLO);
		assertEquals(Step.DROP_ESSENCE, drop.getStep());
		assertEquals("Make a second guardian with it", drop.getDetail());
		assertEquals(Step.PRE_TAKE_WEAK_CELL, planner.plan(s.toBuilder().essence(19).freeSlots(1).lastStep(Step.DROP_ESSENCE).build(), SOLO).getStep());
		// Not with both guardians, nor with nothing to drop.
		assertNotEquals(Step.DROP_ESSENCE, planner.plan(s.toBuilder().guardiansActive(2)
			.guardianTiers(ImmutableList.of(CellTier.OVERCHARGED, CellTier.STRONG)).build(), SOLO).getStep());
		assertNotEquals(Step.DROP_ESSENCE, planner.plan(s.toBuilder().essence(0).build(), SOLO).getStep());
	}

	@Test
	public void outOfAPortalByTheBarrierTheOpenOverchargedAltarIsStillFetched()
	{
		// Recorded, 5:28: "Mine nearby, waiting for an overcharged altar", with fire open for 10 s, 13 tiles from the barrier and a strong
		// cell in hand. Placed all the same, there were 3 s to spare at the fire altar.
		Snapshot s = recorded(34).fragments(124).essence(22).freeSlots(0).unchargedCells(4).runecraftLevel(68).lastStep(Step.LEAVE_HUGE_REMAINS)
			.chargedCell(CellTier.STRONG).guardianTiers(ImmutableList.of(CellTier.STRONG, CellTier.OVERCHARGED)).guardianHealth(50)
			.barriers(centre(CellTier.STRONG, 50)).barrierTicks(ImmutableMap.of(CENTRE, 13)).secondsSinceStart(328).secondsToNextPortal(110)
			.activeElemental(Altar.FIRE).activeCatalytic(Altar.LAW).altarSecondsRemaining(10).guardianTravelTicks(ImmutableMap.of(Altar.FIRE, 11, Altar.LAW, 18)).build();
		Instruction place = planner.plan(s, SOLO);
		assertEquals(Step.CELL_BARRIER_RECHARGE, place.getStep());
		assertEquals("Recharge the barrier, then run to the fire altar", place.getHeadline());
		// From the workbench there is no time for both.
		assertNotEquals(Step.CELL_BARRIER_RECHARGE, planner.plan(s.toBuilder().barrierTicks(ImmutableMap.of(CENTRE, 25)).build(), SOLO).getStep());
	}

	@Test
	public void theCellGoesOnTheBarrierOnTheWayToTheFireAltar()
	{
		// Recorded, 10:05: "Enter the fire portal guardian - keep your cell for the next guardian". The player placed it all the
		// same, 8 tiles away, and came back from fire with an overcharged one for the guardian that fell.
		Snapshot s = recorded(61).fragments(130).essence(39).freeSlots(0).unchargedCells(8).runecraftLevel(74).lastStep(Step.LEAVE_HUGE_REMAINS)
			.chargedCell(CellTier.STRONG).guardianTiers(ImmutableList.of(CellTier.OVERCHARGED, CellTier.OVERCHARGED)).guardianHealth(30)
			.barriers(centre(CellTier.OVERCHARGED, 40)).barrierTicks(ImmutableMap.of(CENTRE, 8)).secondsSinceStart(605).secondsToNextPortal(107)
			.activeElemental(Altar.FIRE).activeCatalytic(Altar.BODY).altarSecondsRemaining(10).guardianTravelTicks(ImmutableMap.of(Altar.FIRE, 6, Altar.BODY, 12)).build();
		Instruction place = planner.plan(s, SOLO);
		assertEquals(Step.CELL_BARRIER_RECHARGE, place.getStep());
		assertEquals("Recharge the barrier, then run to the fire altar", place.getHeadline());
	}

	@Test
	public void theCellIsKeptForAGuardianAboutToFall()
	{
		// Recorded, 6:48: "Strengthen the strong barrier - A guardian was last seen at 0%", and a second later "Make an overcharged guardian".
		Snapshot s = recorded(64).fragments(89).essence(0).freeSlots(22).unchargedCells(3).runecraftLevel(68).lastStep(Step.POWER_UP).chargedCell(CellTier.OVERCHARGED)
			.guardianTiers(ImmutableList.of(CellTier.OVERCHARGED, CellTier.STRONG)).guardianHealth(0).barriers(centre(CellTier.STRONG, 60)).barrierTicks(ImmutableMap.of(CENTRE, 8))
			.secondsSinceStart(408).secondsToNextPortal(29).build();
		Instruction kept = planner.plan(s, SOLO);
		assertNotEquals(Target.CELL_TILE, kept.getTarget());
		assertTrue(kept.getDetail(), kept.getDetail().contains("keep your cell ready for it"));
		// Fallen, it is for the new one. With both sound it goes on the barrier.
		assertEquals(Step.CELL_GUARDIAN, planner.plan(s.toBuilder().guardiansActive(1).guardianTiers(ImmutableList.of(CellTier.OVERCHARGED)).guardianHealth(90).build(), SOLO).getStep());
		assertEquals(Step.CELL_BARRIER_UPGRADE, planner.plan(s.toBuilder().guardianHealth(90).build(), SOLO).getStep());
	}

	@Test
	public void theRunesGoInThePoolBeforeTheWaitForAPortal()
	{
		// Recorded, 4:46 and 6:56: "Mine here until the portal opens", with runes in a slot the portal could have filled.
		Snapshot s = recorded(34).fragments(116).essence(0).freeSlots(20).depositableRunes(2).unchargedCells(4).chargedCell(null).lastStep(Step.LEAVE_ALTAR)
			.guardianTiers(ImmutableList.of(CellTier.STRONG, CellTier.OVERCHARGED)).guardianHealth(60).barriers(centre(CellTier.STRONG, 80)).secondsSinceStart(286)
			.secondsToNextPortal(7).activeElemental(null).activeCatalytic(null).altarSecondsRemaining(12)
			.travelTicks(ImmutableMap.of(Target.DEPOSIT_POOL, 7, Target.GUARDIAN_REMAINS_ENTRANCE, 11, Target.WORKBENCH, 5)).build();
		PlannerSettings deposit = SOLO.toBuilder().depositRunes(true).build();
		assertEquals(Step.DEPOSIT_RUNES, planner.plan(s, deposit).getStep());
		assertEquals("Portal in ~7s", planner.plan(s, deposit).getDetail());
		assertEquals(Step.MINE_FRAGMENTS, planner.plan(s.toBuilder().depositableRunes(0).build(), deposit).getStep());
		// Not with the portal open before the player is there.
		assertEquals(Step.MINE_FRAGMENTS, planner.plan(s.toBuilder().secondsToNextPortal(2).build(), deposit).getStep());
	}

	@Test
	public void aSinglePearlIsForARepairAndThenTheTimerIsReset()
	{
		// Recorded: in with one pearl for a pouch nearly worn, "Collect a weak cell", and out again once it was repaired, for the time to set up.
		Snapshot in = game().phase(GamePhase.COUNTDOWN).secondsSinceStart(-1).secondsToStart(30).chargedCell(null).unchargedCells(0).abyssalPearl(true).abyssalPearls(1)
			.pouches(ImmutableList.of(new PouchState(PouchType.COLOSSAL, 0, 16, false))).travelTicks(ImmutableMap.of(Target.ENTRANCE_BARRIER, 8)).build();
		Instruction repair = planner.plan(in, SOLO);
		assertEquals(Step.PRE_REPAIR_POUCHES, repair.getStep());
		assertEquals(Target.APPRENTICE_CORDELIA, repair.getTarget());
		Snapshot done = in.toBuilder().abyssalPearl(false).abyssalPearls(0).pearlSpent(true).secondsToStart(20).build();
		assertEquals("Go out to reset the timer", planner.plan(done, SOLO).getHeadline());
		assertEquals(Target.ENTRANCE_BARRIER, planner.plan(done, SOLO).getTarget());
		// Too late to be out before the game starts.
		assertNotEquals(Step.LEAVE_GAME, planner.plan(done.toBuilder().secondsToStart(3).build(), SOLO).getStep());
		// A stack is only carried along, unless a pouch is nearly worn.
		Snapshot stack = in.toBuilder().abyssalPearls(14).build();
		assertNotEquals(Step.PRE_REPAIR_POUCHES, planner.plan(stack, SOLO).getStep());
		assertEquals(Step.PRE_REPAIR_POUCHES, planner.plan(stack.toBuilder().pouchesWearing(ImmutableList.of("colossal")).build(), SOLO).getStep());
		// On a busy world the timer goes on without the player.
		PlannerSettings mass = PlannerSettings.builder().strategy(Strategy.MASS).build();
		assertNotEquals(Step.LEAVE_GAME, planner.plan(done, mass).getStep());
	}

	@Test
	public void theAltarNamedWithThePowerUpIsTheOneAfterIt()
	{
		// Recorded, 4:24: "Power up, then run to the earth altar", and with the 40 stones in, "Enter the nature portal guardian".
		Snapshot s = recorded(10).fragments(108).essence(0).freeSlots(20).elementalStones(40).unchargedCells(7).runecraftLevel(68).lastStep(Step.PRE_BUILD_GUARDIAN)
			.elementalEnergy(64).catalyticEnergy(70).savedElementalPoints(0).savedCatalyticPoints(0).chargedCell(null)
			.guardianTiers(ImmutableList.of(CellTier.STRONG, CellTier.MEDIUM)).barriers(centre(CellTier.STRONG, 44)).secondsSinceStart(264)
			.activeElemental(Altar.EARTH).activeCatalytic(Altar.NATURE).altarSecondsRemaining(14)
			.guardianTravelTicks(ImmutableMap.of(Altar.EARTH, 10, Altar.NATURE, 12)).build();
		assertEquals("Power up now, then go to the nature altar", planner.plan(s, SOLO).getHeadline());
		assertTrue(planner.plan(s.toBuilder().lastStep(Step.POWER_UP).build(), SOLO).getHeadline().endsWith("to the nature altar"));
		Snapshot after = s.toBuilder().elementalStones(0).elementalEnergy(144).power(s.getPower() + 40).altarSecondsRemaining(12).lastStep(Step.POWER_UP).build();
		assertEquals("Enter the nature portal guardian", planner.plan(after, SOLO).getHeadline());
	}

	@Test
	public void theWinningLoadGoesByTalisman()
	{
		// Recorded, 11:08: a fire talisman in the bag, and "run to the water altar" with 6 s left of it. It closed on the way.
		Snapshot s = recorded(80).fragments(0).essence(28).freeSlots(0).elementalStones(35).unchargedCells(7).runecraftLevel(62).lastStep(Step.CRAFT_ESSENCE)
			.guardianTiers(ImmutableList.of(CellTier.OVERCHARGED, CellTier.OVERCHARGED)).barriers(centre(CellTier.OVERCHARGED, 86)).secondsSinceStart(658)
			.activeElemental(Altar.WATER).activeCatalytic(Altar.DEATH).altarSecondsRemaining(17).talismans(ImmutableSet.of(Altar.FIRE))
			.guardianTravelTicks(ImmutableMap.of(Altar.WATER, 10, Altar.FIRE, 16)).build();
		assertEquals("Power up, then run to the fire altar", planner.plan(s, SOLO).getHeadline());
		// Recorded, 9:46: named without it, with the altar shut, and the talisman was dropped.
		assertEquals("Your load wins the game - Keep your fire talisman, it opens that altar", planner.plan(s, SOLO).getDetail());
		// Not for a much longer walk, nor without one.
		assertEquals("Power up, then run to the water altar", planner.plan(s.toBuilder()
			.guardianTravelTicks(ImmutableMap.of(Altar.WATER, 10, Altar.FIRE, 40)).build(), SOLO).getHeadline());
		assertEquals("Power up, then run to the water altar", planner.plan(s.toBuilder().talismans(ImmutableSet.of()).build(), SOLO).getHeadline());
	}

	@Test
	public void aTripIsNotForAPortalFarOff()
	{
		// Recorded, 7:43: "To be back for the portal", with the next one 110 s away.
		Snapshot s = ready(44).fragments(80).essence(37).freeSlots(0).unchargedCells(8).chargedCell(CellTier.OVERCHARGED).lastStep(Step.GO_TO_ALTAR).lastAltar(Altar.MIND)
			.barriers(centre(CellTier.OVERCHARGED, 50)).guardianTiers(ImmutableList.of(CellTier.OVERCHARGED, CellTier.STRONG)).guardianHealth(56)
			.activeElemental(Altar.AIR).activeCatalytic(Altar.MIND).altarSecondsRemaining(14).secondsToNextPortal(110).build();
		Instruction trip = planner.plan(s, SOLO);
		assertEquals(Step.GO_TO_ALTAR, trip.getStep());
		assertFalse(trip.getDetail(), trip.getDetail().contains("portal"));
		assertTrue(planner.plan(s.toBuilder().secondsToNextPortal(30).build(), SOLO).getDetail().startsWith("To be back for the portal"));
	}

	@Test
	public void aPouchNearlyWornIsSaidBeforeTheGame()
	{
		// Recorded: the medium pouch was at 338 of 400 at the start, and held 3 from the last load on.
		assertTrue(PouchType.MEDIUM.wearsOutSoon(338, PouchType.MEDIUM.capacity(85, 0)));
		assertFalse(PouchType.MEDIUM.wearsOutSoon(250, PouchType.MEDIUM.capacity(85, 0)));
		assertFalse(PouchType.MEDIUM.wearsOutSoon(400, PouchType.MEDIUM.capacity(85, 0)));
		assertFalse(PouchType.GIANT.wearsOutSoon(50, PouchType.GIANT.capacity(85, 0)));
		assertTrue(PouchType.GIANT.wearsOutSoon(120, PouchType.GIANT.capacity(85, 0)));
		assertFalse(PouchType.SMALL.wearsOutSoon(0, PouchType.SMALL.capacity(85, 0)));
		// The colossal pouch by what it holds: 16 at 50 Runecraft, 20 fills in all, 11 of 27 at 75, and 8 of 40 at 85.
		assertFalse(PouchType.COLOSSAL.wearsOutSoon(160, 16));
		assertTrue(PouchType.COLOSSAL.wearsOutSoon(192, 16));
		assertFalse(PouchType.COLOSSAL.wearsOutSoon(81, 27));
		assertTrue(PouchType.COLOSSAL.wearsOutSoon(108, 27));
		// After any game, then, but not after a repair.
		assertTrue(PouchType.COLOSSAL.wearsOutSoon(40, 40));
		assertFalse(PouchType.COLOSSAL.wearsOutSoon(0, 40));
		Snapshot s = game().phase(GamePhase.COUNTDOWN).secondsToStart(50).unchargedCells(0).freeSlots(20).pouchesWearing(ImmutableList.of("medium")).build();
		// Out for what repairs it, and once back without it is only said.
		assertEquals(Step.PRE_FETCH_PEARL, planner.plan(s, SOLO).getStep());
		assertEquals(Step.PRE_TAKE_CELLS, planner.plan(s.toBuilder().secondsToStart(20).build(), SOLO).getStep());
		s = s.toBuilder().noPearlToFetch(true).build();
		Instruction next = planner.plan(s, SOLO);
		assertEquals(Step.PRE_TAKE_CELLS, next.getStep());
		assertEquals("Your medium pouch is nearly worn: repair it before the game if you can. Apprentice Cordelia takes an abyssal pearl for it", next.getDetail());
	}

	@Test
	public void aChiselIsFetchedFirst()
	{
		// Reported: a first solo game with hardly any essence made, one cell after the other for the barrier, and lost. No chisel in the bag.
		Snapshot s = game().phase(GamePhase.COUNTDOWN).secondsSinceStart(-1).secondsToStart(40).chisel(false).guardiansActive(0).unchargedCells(0).freeSlots(20).weakCellTablePresent(true).build();
		Instruction take = planner.plan(s, SOLO);
		assertEquals(Step.TAKE_CHISEL, take.getStep());
		assertEquals(Target.WEAK_CELL_TABLE, take.getTarget());
		assertTrue(take.getDetail(), take.getDetail().contains("choose Take-chisel"));
		assertEquals(Step.TAKE_CHISEL, planner.plan(s.toBuilder().secondsToStart(-1).phase(GamePhase.WAITING).build(), SOLO).getStep());
		assertTrue(planner.plan(s.toBuilder().freeSlots(0).build(), SOLO).getDetail().startsWith("Make room for it"));
		// The barrier first with the game about to start, then the chisel.
		assertNotEquals(Step.TAKE_CHISEL, planner.plan(s.toBuilder().secondsToStart(8).build(), SOLO).getStep());
		Snapshot begun = s.toBuilder().phase(GamePhase.ACTIVE).secondsToStart(-1).secondsSinceStart(5).altarSecondsRemaining(115).anyPortalThisGame(false).altarVisitedThisGame(false).build();
		assertEquals(Step.TAKE_CHISEL, planner.plan(begun, SOLO).getStep());
		// In the middle of a game once there is a cell for a guardian, but not before a barrier about to fall with a guardian standing.
		Snapshot cell = game().chisel(false).guardiansActive(0).chargedCell(CellTier.STRONG).freeSlots(20).weakCellTablePresent(true).barriers(ImmutableList.of(new BarrierState(CENTRE, CellTier.STRONG, 90))).build();
		assertEquals(Step.TAKE_CHISEL, planner.plan(cell, SOLO).getStep());
		assertEquals(Step.CELL_GUARDIAN, planner.plan(cell.toBuilder().chisel(true).build(), SOLO).getStep());
		assertNotEquals(Step.TAKE_CHISEL, planner.plan(cell.toBuilder().guardiansActive(1).barriers(ImmutableList.of(new BarrierState(CENTRE, CellTier.STRONG, 8))).build(), SOLO).getStep());
		// Outside it is said. Nobody else needs one, nor who wants no guardians.
		Snapshot lobby = s.toBuilder().location(Location.LOBBY).build();
		assertTrue(planner.plan(lobby, SOLO).getDetail().contains("Solo needs a chisel"));
		assertFalse(planner.plan(lobby.toBuilder().chisel(true).build(), SOLO).getDetail().contains("chisel"));
		for (PlannerSettings c : new PlannerSettings[]{PlannerSettings.builder().strategy(Strategy.MASS).build(), PlannerSettings.builder().strategy(Strategy.GENERAL).build(),
			SOLO.toBuilder().desiredGuardians(0).build()})
		{
			for (Snapshot now : new Snapshot[]{s, begun, cell})
			{
				assertNotEquals(Step.TAKE_CHISEL, planner.plan(now, c).getStep());
			}
			assertFalse(planner.plan(lobby, c).getDetail().contains("chisel"));
		}
	}

	@Test
	public void aPouchNearlyWornIsRepairedWithAstralContactIfThereIsTime()
	{
		Snapshot s = game().phase(GamePhase.COUNTDOWN).secondsSinceStart(-1).secondsToStart(50).unchargedCells(0).pouches(ImmutableList.of(new PouchState(PouchType.COLOSSAL, 0, 16, false)))
			.pouchesWearing(ImmutableList.of("colossal")).lunarSpellbook(true).magicLevel(67).contactRunes(true).build();
		assertEquals(Spell.ASTRAL_CONTACT, planner.plan(s, SOLO).getSpell());
		assertNotEquals(Step.PRE_REPAIR_POUCHES, planner.plan(s.toBuilder().secondsToStart(10).build(), SOLO).getStep());
		assertEquals(Step.PRE_REPAIR_POUCHES, planner.plan(s.toBuilder().secondsToStart(10).lastStep(Step.PRE_REPAIR_POUCHES).build(), SOLO).getStep());
		assertNotEquals(Step.PRE_REPAIR_POUCHES, planner.plan(s.toBuilder().pouchesWearing(ImmutableList.of()).build(), SOLO).getStep());
	}

	@Test
	public void twoGoodGuardiansAllowForThePortal()
	{
		// Recorded, 5:19: 30%, two overcharged guardians, the weaker at 53%, a medium barrier at 44%, and told to strengthen it. The portal was taken,
		// and the barrier was at 42% after it.
		Snapshot s = ready(30).fragments(115).elementalStones(32).freeSlots(17).guardianHealth(53).unchargedCells(5).chargedCell(CellTier.OVERCHARGED)
			.barriers(centre(CellTier.MEDIUM, 44)).pouches(ImmutableList.of(new PouchState(PouchType.SMALL, 0, 3, false), new PouchState(PouchType.MEDIUM, 0, 6, false)))
			.secondsSinceStart(319).portalOpen(true).portalSecondsRemaining(11).activeElemental(Altar.WATER).activeCatalytic(Altar.LAW).altarSecondsRemaining(19).build();
		assertEquals(Step.ENTER_PORTAL, planner.plan(s, SOLO).getStep());
		// Not with a guardian about to go, a strong one, a barrier lower still, or the rift burning.
		assertNotEquals(Step.ENTER_PORTAL, planner.plan(s.toBuilder().guardianHealth(40).build(), SOLO).getStep());
		assertNotEquals(Step.ENTER_PORTAL, planner.plan(s.toBuilder().guardianTiers(ImmutableList.of(CellTier.OVERCHARGED, CellTier.STRONG)).build(), SOLO).getStep());
		assertNotEquals(Step.ENTER_PORTAL, planner.plan(s.toBuilder().barriers(centre(CellTier.MEDIUM, 36)).build(), SOLO).getStep());
		assertNotEquals(Step.ENTER_PORTAL, planner.plan(s.toBuilder().power(170).build(), SOLO).getStep());
	}

	@Test
	public void theWinningLoadDoesNotWaitForTheDepositPool()
	{
		PlannerSettings runes = SOLO.toBuilder().depositRunes(true).build();
		// Recorded, 13:08: 90%, one guardian, the barrier at 32%, 87 fragments, and sent to the pool with 31 chaos runes first.
		Snapshot s = recorded(90).fragments(87).freeSlots(21).guardiansActive(1).guardianTiers(ImmutableList.of(CellTier.OVERCHARGED)).unchargedCells(5)
			.barriers(centre(CellTier.OVERCHARGED, 32)).pouches(ImmutableList.of(new PouchState(PouchType.SMALL, 0, 3, false), new PouchState(PouchType.MEDIUM, 0, 6, false)))
			.depositableRunes(1).secondsSinceStart(788).activeElemental(Altar.AIR).activeCatalytic(Altar.MIND).altarSecondsRemaining(17).build();
		Instruction next = planner.plan(s, runes);
		assertEquals(Step.CRAFT_ESSENCE, next.getStep());
		assertEquals("Craft your last load: it wins the game", next.getHeadline());
		// Short of that the slot is worth the walk.
		assertEquals(Step.DEPOSIT_RUNES, planner.plan(s.toBuilder().power(200).build(), runes).getStep());
	}

	@Test
	public void noPowerUpWithTheBarrierNearlyGone()
	{
		// Recorded, 3:19: 10%, the weak barrier at 4%, and the stones handed in with no useful altar open.
		Snapshot s = recorded(10).fragments(98).essence(22).freeSlots(0).elementalStones(22).guardianTiers(ImmutableList.of(CellTier.OVERCHARGED, CellTier.WEAK))
			.barriers(centre(CellTier.WEAK, 4)).secondsSinceStart(195).activeElemental(Altar.WATER).activeCatalytic(Altar.COSMIC).altarSecondsRemaining(12).build();
		assertNotEquals(Step.POWER_UP, planner.plan(s, SOLO).getStep());
	}

	@Test
	public void aGuardianAboutToFallIsWarnedOf()
	{
		Snapshot s = ready(50).fragments(150).guardianHealth(13).unchargedCells(8).build();
		Instruction warned = planner.plan(s, SOLO);
		assertEquals(Step.CRAFT_ESSENCE, warned.getStep());
		assertEquals("A guardian was last seen at 13%", warned.getDetail());
		Snapshot held = s.toBuilder().chargedCell(CellTier.STRONG).build();
		assertEquals("A guardian was last seen at 13%: keep your cell ready for it", planner.plan(held, SOLO).getDetail());
		for (int fine : new int[]{-1, 26, 100})
		{
			assertFalse(planner.plan(held.toBuilder().guardianHealth(fine).build(), SOLO).getDetail().contains("last seen"));
		}
		assertFalse(planner.plan(s, MASS).getDetail().contains("last seen"));
		// The portal is left for it, with or without a cell for the next one, unless the barrier stands the visit.
		Snapshot portal = held.toBuilder().secondsSinceStart(440).portalOpen(true).portalSecondsRemaining(20).barriers(centre(CellTier.STRONG, 45)).build();
		assertNotEquals(Step.ENTER_PORTAL, planner.plan(portal, SOLO).getStep());
		assertNotEquals(Step.ENTER_PORTAL, planner.plan(portal.toBuilder().chargedCell(null).build(), SOLO).getStep());
		assertEquals(Step.ENTER_PORTAL, planner.plan(portal.toBuilder().chargedCell(null).barriers(centre(CellTier.STRONG, 66)).build(), SOLO).getStep());
		assertEquals(Step.ENTER_PORTAL, planner.plan(portal.toBuilder().guardianHealth(60).build(), SOLO).getStep());
		assertEquals(Step.ENTER_PORTAL, planner.plan(portal.toBuilder().lastStep(Step.ENTER_PORTAL).build(), SOLO).getStep());
	}

	@Test
	public void essenceLeftInThePouchesIsNoLoadBegun()
	{
		// Recorded, 11:38: the portal 7 s away, 6 essence in the medium pouch, and told to craft.
		Snapshot s = ready(67).fragments(132).freeSlots(22).unchargedCells(8).chargedCell(CellTier.OVERCHARGED).secondsSinceStart(698).secondsToNextPortal(7)
			.barriers(centre(CellTier.OVERCHARGED, 40)).pouches(ImmutableList.of(new PouchState(PouchType.MEDIUM, 6, 6, false))).build();
		Instruction mine = planner.plan(s, SOLO);
		assertEquals(Step.MINE_FRAGMENTS, mine.getStep());
		assertTrue(mine.getHeadline().startsWith("Mine here until the portal opens"));
		assertEquals(Step.CRAFT_ESSENCE, planner.plan(s.toBuilder().essence(5).build(), SOLO).getStep());
	}

	@Test
	public void thePortalIsLeftForAFallenGuardian()
	{
		// Recorded, 11:56: one fell with an overcharged cell in hand, and the mining went on for 14 s.
		Snapshot s = recorded(67).location(Location.HUGE_REMAINS).essence(16).freeSlots(6).unchargedCells(8).chargedCell(CellTier.OVERCHARGED)
			.guardiansActive(1).guardianTiers(ImmutableList.of(CellTier.OVERCHARGED)).build();
		Instruction leave = planner.plan(s, SOLO);
		assertEquals(Step.LEAVE_HUGE_REMAINS, leave.getStep());
		assertEquals(Urgency.HIGH, leave.getUrgency());
		assertEquals(Step.MINE_HUGE_REMAINS, planner.plan(s.toBuilder().guardiansActive(2).build(), SOLO).getStep());
		assertEquals(Step.MINE_HUGE_REMAINS, planner.plan(s.toBuilder().chargedCell(null).build(), SOLO).getStep());
		assertEquals(Step.MINE_HUGE_REMAINS, planner.plan(s, MASS).getStep());
	}

	@Test
	public void aWaitWithEnoughFragmentsIsSpentCrafting()
	{
		// Recorded, 6:41: 38%, an overcharged cell in hand, 195 fragments, and 37 s of "Wait here".
		Snapshot s = recorded(38).fragments(195).freeSlots(22).unchargedCells(4).chargedCell(CellTier.OVERCHARGED).guardianTiers(ImmutableList.of(CellTier.STRONG, CellTier.WEAK))
			.barriers(centre(CellTier.OVERCHARGED, 42)).activeElemental(Altar.AIR).altarSecondsRemaining(16).build();
		assertEquals(Step.CRAFT_ESSENCE, planner.plan(s, SOLO).getStep());
		assertEquals(Step.WAIT_FOR_ALTAR, planner.plan(s.toBuilder().essence(22).freeSlots(0).fragments(173).build(), SOLO).getStep());
		assertEquals(Step.MINE_FRAGMENTS, planner.plan(s.toBuilder().fragments(90).build(), SOLO).getStep());
	}

	@Test
	public void theBarrierIsWatchedWhereverThePlayerIs()
	{
		// Recorded, 9:38: the portal with the overcharged barrier at 12%, 48 health.
		Snapshot portal = ready(27).fragments(164).freeSlots(22).unchargedCells(9).secondsSinceStart(578).portalOpen(true).portalSecondsRemaining(24)
			.barriers(centre(CellTier.OVERCHARGED, 12)).activeElemental(Altar.AIR).altarSecondsRemaining(15).build();
		assertNotEquals(Step.ENTER_PORTAL, planner.plan(portal, SOLO).getStep());
		assertEquals(Step.ENTER_PORTAL, planner.plan(portal.toBuilder().barriers(centre(CellTier.OVERCHARGED, 40)).build(), SOLO).getStep());
		// Recorded, 11:37: an overcharged cell kept for a guardian with the barrier at 20%.
		Snapshot cell = portal.toBuilder().portalOpen(false).chargedCell(CellTier.OVERCHARGED).barriers(centre(CellTier.OVERCHARGED, 20)).build();
		assertEquals(Step.CELL_BARRIER_RECHARGE, planner.plan(cell, SOLO).getStep());
		// What may be left by now is said, not acted on.
		Snapshot seen = ready(50).fragments(150).freeSlots(22).unchargedCells(9).barriers(ImmutableList.of(new BarrierState(CENTRE, CellTier.OVERCHARGED, 34, 21)))
			.lastStep(Step.CRAFT_ESSENCE).build();
		assertTrue(planner.plan(seen, SOLO).getDetail().contains("last seen at 34%, now about 21%"));
	}

	@Test
	public void noPowerUpForACellNotWantedAfterIt()
	{
		// Recorded, 15:14: 78% and 21 stones, sent to hand them in for the fire altar, and at 86% the cell was no longer wanted.
		Snapshot s = ready(78).fragments(40).elementalStones(21).freeSlots(10).essence(5).unchargedCells(10).activeElemental(Altar.FIRE).altarSecondsRemaining(18)
			.barriers(centre(CellTier.OVERCHARGED, 60)).travelTicks(ImmutableMap.of(Target.GREAT_GUARDIAN, 8)).lastStep(Step.CRAFT_ESSENCE).build();
		assertEquals(Step.CRAFT_ESSENCE, planner.plan(s, SOLO).getStep());
	}

	@Test
	public void theRemainsAreNotMinedBetweenGames()
	{
		// Recorded: after the win told to mine in there, and "There's no need to do that right now".
		Snapshot s = game().phase(GamePhase.CLOSING).location(Location.HUGE_REMAINS).power(0).freeSlots(20).build();
		assertEquals(Step.WAIT_FOR_PORTAL, planner.plan(s, MASS).getStep());
		assertEquals("Starts in 20s", planner.plan(s.toBuilder().phase(GamePhase.COUNTDOWN).secondsToStart(20).build(), MASS).getDetail());
		// Until the rift has closed they can be, but the start of the game takes the essence away.
		assertEquals("Wait inside for the next game", planner.plan(s.toBuilder().power(100).build(), MASS).getHeadline());
	}

	@Test
	public void soloIsNotBegunInsideAPortal()
	{
		// Starting inside a portal gives three to twelve points fewer simulated wins at 50 Runecraft.
		Snapshot inside = game().phase(GamePhase.COUNTDOWN).secondsToStart(20).location(Location.HUGE_REMAINS).freeSlots(20).build();
		assertEquals(Step.LEAVE_HUGE_REMAINS, planner.plan(inside, SOLO).getStep());
		assertEquals(Step.LEAVE_HUGE_REMAINS, planner.plan(inside.toBuilder().phase(GamePhase.CLOSING).secondsToStart(-1).build(), SOLO).getStep());
		assertEquals("Leave and hand in your stones", planner.plan(inside.toBuilder().phase(GamePhase.CLOSING).elementalStones(5).build(), SOLO).getHeadline());
		Snapshot open = game().phase(GamePhase.ENDED).portalOpen(true).portalSecondsRemaining(20).unchargedCells(3).freeSlots(20).build();
		assertEquals(Step.PRE_TAKE_CELLS, planner.plan(open, SOLO).getStep());
		assertEquals(Step.ENTER_PORTAL, planner.plan(open.toBuilder().unchargedCells(10).build(), MASS).getStep());
		assertNotEquals(Step.ENTER_PORTAL, planner.plan(open.toBuilder().unchargedCells(10).build(), SOLO).getStep());
		// Begun in there after all, a load is mined first.
		assertEquals(Step.MINE_HUGE_REMAINS, planner.plan(inside.toBuilder().phase(GamePhase.ACTIVE).secondsToStart(-1).secondsSinceStart(2).build(), SOLO).getStep());
	}

	@Test
	public void theLastFewFragmentsAreCraftedNotAddedTo()
	{
		// Recorded, 16:22: 99%, 7 fragments, a few stones short, and told to mine and wait 20 s for the portal. Both guardians fell.
		Snapshot s = recorded(99).fragments(7).freeSlots(22).unchargedCells(9).chargedCell(CellTier.OVERCHARGED).secondsSinceStart(982).secondsToNextPortal(20)
			.barriers(centre(CellTier.OVERCHARGED, 52)).altarSecondsRemaining(9).activeElemental(Altar.AIR).lastStep(Step.MINE_FRAGMENTS).build();
		Instruction craft = planner.plan(s, SOLO);
		assertEquals(Step.CRAFT_ESSENCE, craft.getStep());
		assertEquals("Craft your last load: it wins the game", craft.getHeadline());
		assertEquals(Step.GO_TO_ALTAR, planner.plan(s.toBuilder().fragments(0).essence(7).altarSecondsRemaining(15).build(), SOLO).getStep());
	}

	@Test
	public void aFrailBarrierIsNotLeftForThePortal()
	{
		// Recorded, 7:33: a rebuilt weak barrier with some 15 health, 27% power, and sent into the portal. It broke there.
		Snapshot s = ready(27).fragments(89).freeSlots(22).unchargedCells(3).secondsSinceStart(453).portalOpen(true).portalSecondsRemaining(20)
			.barriers(centre(CellTier.WEAK, 38)).altarSecondsRemaining(4).activeElemental(Altar.AIR).build();
		assertNotEquals(Step.ENTER_PORTAL, planner.plan(s, SOLO).getStep());
		assertEquals(Step.ENTER_PORTAL, planner.plan(s.toBuilder().barriers(centre(CellTier.STRONG, 50)).build(), SOLO).getStep());
		// Nor is there any more power for it.
		Snapshot stones = s.toBuilder().portalOpen(false).elementalStones(29).altarSecondsRemaining(15).build();
		assertNotEquals(Step.POWER_UP, planner.plan(stones, SOLO).getStep());
		assertFalse(planner.plan(stones, SOLO).getKeep().isEmpty());
		// Recorded, 6:57: with an overcharged guardian standing a strong cell raises it at once, with no wait for the altars.
		Snapshot cell = s.toBuilder().portalOpen(false).guardiansActive(1).guardianTiers(ImmutableList.of(CellTier.OVERCHARGED)).chargedCell(CellTier.STRONG).build();
		assertEquals(Step.CELL_BARRIER_UPGRADE, planner.plan(cell, SOLO).getStep());
	}

	@Test
	public void aLostBarrierIsRebuiltBesideIt()
	{
		// Recorded, 7:07: the barrier gone, a strong cell in hand, standing at the tile with one guardian left.
		Snapshot s = recorded(26).fragments(89).freeSlots(20).guardiansActive(1).guardianTiers(ImmutableList.of(CellTier.OVERCHARGED)).chargedCell(CellTier.STRONG)
			.barriers(ImmutableList.of()).emptyTiles(ImmutableList.of(LEFT, CENTRE)).playerLocation(new WorldPoint(3615, 9509, 0)).build();
		assertEquals(Step.CELL_BARRIER_BUILD, planner.plan(s, SOLO).getStep());
		assertEquals(Step.CELL_GUARDIAN, planner.plan(s.toBuilder().playerLocation(new WorldPoint(3615, 9491, 0)).build(), SOLO).getStep());
		assertEquals(Step.CELL_GUARDIAN, planner.plan(s.toBuilder().guardiansActive(0).guardianTiers(ImmutableList.of()).build(), SOLO).getStep());
	}

	@Test
	public void cellsAreTakenOnTheWayFromOneAltarToTheNext()
	{
		// Recorded, 8:26: one left, the next altar open by talisman, and none for the one after.
		Snapshot s = recorded(30).fragments(77).freeSlots(20).unchargedCells(1).activeElemental(Altar.FIRE).altarSecondsRemaining(18)
			.travelTicks(ImmutableMap.of(Target.UNCHARGED_CELL_TABLE, 5)).build();
		assertEquals(Step.PRE_TAKE_CELLS, planner.plan(s, SOLO).getStep());
		assertEquals(Step.GO_TO_ALTAR, planner.plan(s.toBuilder().altarSecondsRemaining(14).build(), SOLO).getStep());
		assertEquals(Step.GO_TO_ALTAR, planner.plan(s.toBuilder().travelTicks(ImmutableMap.of(Target.UNCHARGED_CELL_TABLE, 25)).build(), SOLO).getStep());
		assertEquals(Step.GO_TO_ALTAR, planner.plan(s.toBuilder().lastStep(Step.GO_TO_ALTAR).build(), SOLO).getStep());
	}

	@Test
	public void aBarrierInDangerComesBeforeMorePower()
	{
		// Recorded, 5:46: an overcharged cell, one overcharged guardian, the strong barrier at 26%. The cell made a second guardian, the
		// power went up to 34%, a load was crafted with the barrier last seen at 22% and water open, and it fell.
		Snapshot s = recorded(22).fragments(144).freeSlots(22).unchargedCells(5).guardiansActive(1).guardianTiers(ImmutableList.of(CellTier.OVERCHARGED))
			.barriers(centre(CellTier.STRONG, 26)).chargedCell(CellTier.OVERCHARGED).build();
		assertEquals(Step.CELL_BARRIER_UPGRADE, planner.plan(s, SOLO).getStep());
		assertEquals(Step.CELL_GUARDIAN, planner.plan(s.toBuilder().barriers(centre(CellTier.STRONG, 45)).build(), SOLO).getStep());
		assertEquals(Step.CELL_GUARDIAN, planner.plan(s.toBuilder().guardianTiers(ImmutableList.of(CellTier.WEAK)).build(), SOLO).getStep());
		Snapshot after = ready(22).fragments(144).elementalStones(31).freeSlots(22).unchargedCells(5).barriers(centre(CellTier.STRONG, 22)).altarSecondsRemaining(17).build();
		Instruction held = planner.plan(after, SOLO);
		assertNotEquals(Step.POWER_UP, held.getStep());
		assertFalse(held.getKeep().isEmpty());
		Snapshot water = after.toBuilder().elementalStones(0).activeElemental(Altar.WATER).build();
		assertEquals(Step.GO_TO_ALTAR, planner.plan(water, SOLO).getStep());
		assertEquals(Step.CRAFT_ESSENCE, planner.plan(water.toBuilder().barriers(centre(CellTier.STRONG, 60)).build(), SOLO).getStep());
	}

	@Test
	public void theCellInHandIsPlacedBeforeATalismanTrip()
	{
		// Recorded, 14:13: a full load, an overcharged cell in hand, and sent to fire by talisman, which would have given no cell.
		Snapshot s = ready(64).fragments(38).essence(29).freeSlots(0).unchargedCells(3).chargedCell(CellTier.OVERCHARGED).talismans(ImmutableSet.of(Altar.FIRE))
			.barriers(centre(CellTier.OVERCHARGED, 36)).altarSecondsRemaining(2).activeElemental(Altar.AIR).build();
		assertEquals(Step.CELL_BARRIER_RECHARGE, planner.plan(s, SOLO).getStep());
		assertEquals(Step.GO_TO_ALTAR, planner.plan(s.toBuilder().chargedCell(null).build(), SOLO).getStep());
		assertEquals(Step.CELL_BARRIER_RECHARGE, planner.plan(s.toBuilder().talismans(ImmutableSet.of()).activeElemental(Altar.FIRE).altarSecondsRemaining(18).build(), SOLO).getStep());
		// Not for a healthy barrier, or with nothing to charge there.
		assertEquals(Step.GO_TO_ALTAR, planner.plan(s.toBuilder().barriers(centre(CellTier.OVERCHARGED, 90)).build(), SOLO).getStep());
		assertEquals(Step.GO_TO_ALTAR, planner.plan(s.toBuilder().unchargedCells(0).build(), SOLO).getStep());
	}

	@Test
	public void stonesAreHandedInOnTheWayToTheNextAltar()
	{
		// Back from an altar, by the workbench: not to the middle and back to craft.
		Snapshot s = ready(40).fragments(100).elementalStones(25).freeSlots(22).unchargedCells(5).travelTicks(ImmutableMap.of(Target.GREAT_GUARDIAN, 8)).build();
		Instruction craft = planner.plan(s, SOLO);
		assertEquals(Step.CRAFT_ESSENCE, craft.getStep());
		assertTrue(craft.getDetail().contains("on the way to the altar"));
		assertTrue(craft.getKeep().isEmpty());
		Snapshot loaded = s.toBuilder().essence(22).freeSlots(0).activeElemental(Altar.FIRE).altarSecondsRemaining(18).lastStep(Step.CRAFT_ESSENCE).build();
		assertEquals(Step.POWER_UP, planner.plan(loaded, SOLO).getStep());
		// Beside the Great Guardian with a cell just placed: later as well, at once only from 60% on.
		Snapshot beside = s.toBuilder().travelTicks(ImmutableMap.of(Target.GREAT_GUARDIAN, 2)).lastStep(Step.CELL_BARRIER_UPGRADE).build();
		assertEquals(Step.CRAFT_ESSENCE, planner.plan(beside, SOLO).getStep());
		assertEquals(Step.POWER_UP, planner.plan(beside.toBuilder().power(170).build(), SOLO).getStep());
		assertEquals(Step.CRAFT_ESSENCE, planner.plan(beside.toBuilder().power(170).lastStep(Step.LEAVE_ALTAR).build(), SOLO).getStep());
		// On the way there, and with the stones that win, at once.
		assertEquals(Step.POWER_UP, planner.plan(s.toBuilder().lastStep(Step.POWER_UP).build(), SOLO).getStep());
		assertEquals(Step.POWER_UP, planner.plan(s.toBuilder().power(240).build(), SOLO).getStep());
		assertEquals(Step.POWER_UP, planner.plan(s, MASS).getStep());
	}

	@Test
	public void aLowBarrierIsNotWaitedWith()
	{
		// Recorded, 7:45: 37%, a strong barrier at 32%, a guardian at 23%, no cell, and told that earth was no use.
		Snapshot fine = recorded(37).fragments(169).essence(29).freeSlots(0).unchargedCells(4).guardianHealth(80)
			.barriers(centre(CellTier.STRONG, 60)).activeElemental(Altar.EARTH).activeCatalytic(Altar.BODY).altarSecondsRemaining(15).build();
		assertEquals(Step.WAIT_FOR_ALTAR, planner.plan(fine.toBuilder().altarSecondsRemaining(9).build(), SOLO).getStep());
		Snapshot low = fine.toBuilder().barriers(centre(CellTier.STRONG, 32)).build();
		Instruction go = planner.plan(low, SOLO);
		assertEquals(Step.GO_TO_ALTAR, go.getStep());
		assertEquals(Altar.EARTH, go.getAltar());
		assertTrue(go.getDetail().startsWith("Your barrier was last seen at 32%"));
		assertEquals(Step.GO_TO_ALTAR, planner.plan(fine.toBuilder().guardianHealth(23).build(), SOLO).getStep());
	}

	@Test
	public void failingBarrierComesBeforeAGuardian()
	{
		Snapshot s = game().chargedCell(CellTier.STRONG).guardiansActive(1)
			.barriers(ImmutableList.of(new BarrierState(CENTRE, CellTier.STRONG, 12))).build();
		assertEquals(Step.CELL_BARRIER_RECHARGE, planner.plan(s, SOLO).getStep());
		// A guardian falling on the way there does not turn the player round for a moment.
		Snapshot near = s.toBuilder().barriers(centre(CellTier.STRONG, 23)).build();
		assertEquals(Step.CELL_GUARDIAN, planner.plan(near, SOLO).getStep());
		assertEquals(Step.CELL_BARRIER_RECHARGE, planner.plan(near.toBuilder().lastStep(Step.CELL_BARRIER_RECHARGE).build(), SOLO).getStep());
	}

	@Test
	public void healthyBarrierLeavesTheCellForAGuardian()
	{
		Snapshot s = game().chargedCell(CellTier.STRONG).guardiansActive(1).build();
		assertEquals(Step.CELL_GUARDIAN, planner.plan(s, SOLO).getStep());
	}

	private static ImmutableList<BarrierState> centre(CellTier tier, int health)
	{
		return ImmutableList.of(new BarrierState(CENTRE, tier, health));
	}

	@Test
	public void aFreshlyRaisedBarrierAtHalfHealthDoesNotStarveTheGuardians()
	{
		Snapshot s = game().chargedCell(CellTier.STRONG).guardiansActive(1).barriers(centre(CellTier.STRONG, 50)).build();
		assertEquals(Step.CELL_GUARDIAN, planner.plan(s, SOLO).getStep());
		assertEquals(Step.CELL_GUARDIAN, planner.plan(s.toBuilder().power(65).build(), SOLO).getStep());
		assertEquals(Step.CELL_GUARDIAN, planner.plan(s.toBuilder().power(65).barriers(centre(CellTier.STRONG, 20)).build(), SOLO).getStep());
		assertEquals(Step.CELL_BARRIER_RECHARGE, planner.plan(s.toBuilder().power(65).barriers(centre(CellTier.STRONG, 8)).build(), SOLO).getStep());
	}

	@Test
	public void withNoGuardianLeftANewOneComesFirst()
	{
		Snapshot s = game().chargedCell(CellTier.STRONG).guardiansActive(0).barriers(centre(CellTier.STRONG, 10)).build();
		assertEquals(Step.CELL_GUARDIAN, planner.plan(s, SOLO).getStep());
		assertEquals(Step.CELL_GUARDIAN, planner.plan(s.toBuilder().chargedCell(CellTier.OVERCHARGED).build(), SOLO).getStep());
	}

	@Test
	public void aGoodCellIsKeptForTheNextGuardian()
	{
		Snapshot s = recorded(35).chargedCell(CellTier.STRONG).fragments(80).barriers(centre(CellTier.STRONG, 60)).build();
		Instruction next = planner.plan(s, SOLO);
		assertEquals(Step.CRAFT_ESSENCE, next.getStep());
		assertTrue(next.getDetail().contains("keep your cell"));
		// The moment one falls it is replaced, and a barrier in trouble or one to raise gets it at once.
		assertEquals(Step.CELL_GUARDIAN, planner.plan(s.toBuilder().guardiansActive(1).build(), SOLO).getStep());
		assertEquals(Step.CELL_BARRIER_RECHARGE, planner.plan(s.toBuilder().barriers(centre(CellTier.STRONG, 15)).build(), SOLO).getStep());
		assertEquals(Step.CELL_BARRIER_RECHARGE, planner.plan(s.toBuilder().chargedCell(CellTier.MEDIUM).build(), SOLO).getStep());
	}

	@Test
	public void anOverchargedCellWaitsForTheWeakerGuardian()
	{
		Snapshot s = recorded(35).chargedCell(CellTier.OVERCHARGED).fragments(80).build();
		assertTrue(planner.plan(s, SOLO).getDetail().contains("keep your cell"));
		assertEquals(Step.CELL_BARRIER_UPGRADE, planner.plan(s.toBuilder().barriers(centre(CellTier.WEAK, 50)).build(), SOLO).getStep());
		assertEquals(Step.CELL_BARRIER_UPGRADE, planner.plan(ready(35).chargedCell(CellTier.OVERCHARGED).build(), SOLO).getStep());
		assertEquals(Step.CELL_BARRIER_UPGRADE, planner.plan(s.toBuilder().power(170).build(), SOLO).getStep());
	}

	@Test
	public void aKeptCellIsPlacedWhenAnOverchargedAltarOpens()
	{
		Snapshot s = recorded(35).chargedCell(CellTier.OVERCHARGED).fragments(80).activeElemental(Altar.FIRE).altarSecondsRemaining(19).build();
		assertEquals(Step.CELL_BARRIER_UPGRADE, planner.plan(s, SOLO).getStep());
		assertEquals(Step.CELL_BARRIER_RECHARGE, planner.plan(s.toBuilder().chargedCell(CellTier.STRONG).build(), SOLO).getStep());
		assertEquals(Step.GO_TO_ALTAR, planner.plan(s.toBuilder().chargedCell(null).altarSecondsRemaining(14).build(), SOLO).getStep());
		// Too late for both, nothing to charge, or an altar no better.
		Snapshot late = s.toBuilder().altarSecondsRemaining(8).guardianTravelTicks(ImmutableMap.of(Altar.FIRE, 20)).build();
		assertTrue(planner.plan(late, SOLO).getDetail().contains("keep your cell"));
		assertEquals(Step.CELL_BARRIER_UPGRADE, planner.plan(late.toBuilder().lastStep(Step.CELL_BARRIER_UPGRADE).build(), SOLO).getStep());
		assertTrue(planner.plan(s.toBuilder().unchargedCells(0).build(), SOLO).getDetail().contains("keep your cell"));
		assertTrue(planner.plan(s.toBuilder().activeElemental(Altar.EARTH).build(), SOLO).getDetail().contains("keep your cell"));
	}

	@Test
	public void thePortalIsLeftEarlyForAnOverchargedAltar()
	{
		Snapshot s = recorded(35).location(Location.HUGE_REMAINS).essence(12).freeSlots(20).activeElemental(Altar.FIRE).altarSecondsRemaining(17).build();
		Instruction leave = planner.plan(s, SOLO);
		assertEquals(Step.LEAVE_HUGE_REMAINS, leave.getStep());
		assertEquals("Leave for the fire altar", leave.getHeadline());
		assertEquals(Step.LEAVE_HUGE_REMAINS, planner.plan(s.toBuilder().altarSecondsRemaining(11).lastStep(Step.LEAVE_HUGE_REMAINS).build(), SOLO).getStep());
		for (Snapshot stay : new Snapshot[]{s.toBuilder().altarSecondsRemaining(11).build(), s.toBuilder().activeElemental(Altar.EARTH).build(),
			s.toBuilder().power(220).build(), s.toBuilder().chargedCell(CellTier.OVERCHARGED).build(), s.toBuilder().unchargedCells(0).build()})
		{
			assertEquals(Step.MINE_HUGE_REMAINS, planner.plan(stay, SOLO).getStep());
		}
		assertEquals(Step.MINE_HUGE_REMAINS, planner.plan(s, MASS).getStep());
	}

	@Test
	public void aMediumCellRaisesAWeakBarrier()
	{
		Snapshot s = recorded(12).fragments(80).barriers(centre(CellTier.WEAK, 50)).activeElemental(Altar.WATER).altarSecondsRemaining(18).build();
		assertEquals(Step.GO_TO_ALTAR, planner.plan(s, SOLO).getStep());
		assertNotEquals(Step.GO_TO_ALTAR, planner.plan(s.toBuilder().barriers(centre(CellTier.MEDIUM, 60)).build(), SOLO).getStep());
	}

	@Test
	public void theFirstGuardianFollowsTheAltarsOnOffer()
	{
		Snapshot s = game().phase(GamePhase.COUNTDOWN).secondsToStart(25).weakCellTablePresent(true).freeSlots(22).unchargedCells(10)
			.guardiansActive(0).chargedCell(CellTier.WEAK).barriers(centre(CellTier.WEAK, 40)).build();
		assertEquals(Target.ESSENCE_PILE_ELEMENTAL, planner.plan(s, SOLO).getTarget());
		assertEquals(Target.ESSENCE_PILE_CATALYTIC, planner.plan(s.toBuilder().runecraftLevel(41).build(), SOLO).getTarget());
	}

	@Test
	public void afterABreakNothingIsCraftedUntilTheDefenceIsBack()
	{
		// Recorded, 10:20: 41%, the barrier rebuilt to medium, one strong guardian and no overcharged one.
		Snapshot s = recorded(41).fragments(72).guardiansActive(2).guardianTiers(ImmutableList.of(CellTier.STRONG, CellTier.MEDIUM))
			.barriers(centre(CellTier.MEDIUM, 48)).activeElemental(Altar.AIR).activeCatalytic(Altar.BLOOD).altarSecondsRemaining(16).build();
		Instruction bide = planner.plan(s, SOLO);
		assertEquals(Step.MINE_FRAGMENTS, bide.getStep());
		assertEquals("Mine nearby: the altars change in 16s", bide.getHeadline());
		// One opens: straight in, before crafting or depositing anything.
		Snapshot fire = s.toBuilder().activeElemental(Altar.FIRE).depositableRunes(3).build();
		Instruction run = planner.plan(fire, SOLO.toBuilder().depositRunes(true).build());
		assertEquals(Step.GO_TO_ALTAR, run.getStep());
		assertEquals(Altar.FIRE, run.getAltar());
		// With the defence back the game goes on: one of the guide's two, and nothing less.
		Snapshot one = s.toBuilder().guardianTiers(ImmutableList.of(CellTier.OVERCHARGED, CellTier.STRONG)).barriers(centre(CellTier.STRONG, 60)).build();
		assertEquals(Step.MINE_FRAGMENTS, planner.plan(one, SOLO).getStep());
		assertEquals(Step.CRAFT_ESSENCE, planner.plan(one.toBuilder().barriers(centre(CellTier.OVERCHARGED, 50)).build(), SOLO).getStep());
		assertEquals(Step.CRAFT_ESSENCE, planner.plan(one.toBuilder().guardianTiers(ImmutableList.of(CellTier.OVERCHARGED, CellTier.OVERCHARGED)).build(), SOLO).getStep());
	}

	// A lost game, 41 Runecraft with a small and a medium pouch: lost at 5:36 from 22%.
	private static Snapshot.SnapshotBuilder third(int power, CellTier... guardians)
	{
		return recorded(power).guardiansActive(guardians.length).guardianTiers(ImmutableList.copyOf(guardians))
			.barriers(ImmutableList.of(new BarrierState(CENTRE, CellTier.MEDIUM, 40), new BarrierState(RIGHT, CellTier.WEAK, -1)))
			.questLockedAltars(ImmutableSet.of(Altar.DEATH, Altar.BLOOD)).unchargedCells(7);
	}

	@Test
	public void anOverchargedCellRaisesALowMediumBarrier()
	{
		// Recorded, 5:40 to 5:58: an overcharged cell in hand, the load full and the medium barrier at 26%, and "Wait here" until it was at 22%.
		Snapshot s = recorded(27).maxPower(253).power(68).fragments(151).essence(20).freeSlots(0).chargedCell(CellTier.OVERCHARGED).unchargedCells(5).guardiansActive(2)
			.guardianTiers(ImmutableList.of(CellTier.OVERCHARGED, CellTier.STRONG)).guardianHealth(-1).barriers(centre(CellTier.MEDIUM, 26))
			.activeElemental(Altar.WATER).activeCatalytic(Altar.BODY).altarSecondsRemaining(19).build();
		assertEquals("Strengthen the medium barrier", planner.plan(s, SOLO).getHeadline());
		// That low also with a guardian that is weak, and kept for one with the barrier in fair health.
		assertEquals(Step.CELL_BARRIER_UPGRADE, planner.plan(s.toBuilder().guardianHealth(40).build(), SOLO).getStep());
		assertNotEquals(Step.CELL_BARRIER_UPGRADE, planner.plan(s.toBuilder().barriers(centre(CellTier.MEDIUM, 50)).build(), SOLO).getStep());
	}

	@Test
	public void theLoadThatWinsGoesToTheNearestAltarStillOpenOnArrival()
	{
		// Recorded, 11:33: 35 essence in hand at 88%, "Enter the cosmic portal guardian" with 1 s left of it, then fire, the further of two.
		Snapshot s = recorded(88).maxPower(253).power(223).fragments(61).essence(17).freeSlots(0).pouches(ImmutableList.of(new PouchState(PouchType.LARGE, 18, 18, false)))
			.unchargedCells(5).guardiansActive(1).guardianTiers(ImmutableList.of(CellTier.OVERCHARGED)).barriers(centre(CellTier.OVERCHARGED, 50)).runecraftLevel(59)
			.questLockedAltars(ImmutableSet.of(Altar.DEATH, Altar.BLOOD)).activeElemental(Altar.AIR).activeCatalytic(Altar.COSMIC).altarSecondsRemaining(1)
			.guardianTravelTicks(ImmutableMap.of(Altar.AIR, 8, Altar.COSMIC, 12)).build();
		assertNotEquals(Step.GO_TO_ALTAR, planner.plan(s, SOLO).getStep());
		Snapshot next = s.toBuilder().activeElemental(Altar.FIRE).activeCatalytic(Altar.NATURE).altarSecondsRemaining(18).guardianTravelTicks(ImmutableMap.of(Altar.FIRE, 24, Altar.NATURE, 14)).build();
		assertEquals(Altar.NATURE, planner.plan(next, SOLO).getAltar());
		// With more than the one load to go it is the better cell, as ever.
		assertEquals(Altar.FIRE, planner.plan(next.toBuilder().power(150).build(), SOLO).getAltar());
	}

	@Test
	public void aFewFragmentsShortIsNoReasonToStandAbout()
	{
		// Recorded, 6:20 to 6:49: 151 fragments, 38 stones, no essence and 18 slots free, and "Wait here", as 8 fragments were wanting to
		// finish the game: too few to go mining for, and enough not to craft.
		Snapshot s = recorded(27).maxPower(253).power(68).fragments(151).essence(0).freeSlots(18).elementalStones(38).chargedCell(CellTier.STRONG).unchargedCells(5)
			.guardiansActive(2).guardianTiers(ImmutableList.of(CellTier.OVERCHARGED, CellTier.STRONG)).guardianHealth(16).barriers(centre(CellTier.STRONG, 50))
			.questLockedAltars(ImmutableSet.of(Altar.DEATH, Altar.BLOOD)).activeElemental(Altar.WATER).activeCatalytic(Altar.BLOOD).altarSecondsRemaining(17)
			.lastStep(Step.LEAVE_ALTAR).build();
		for (int fragments = 100; fragments <= 180; fragments++)
		{
			Step step = planner.plan(s.toBuilder().fragments(fragments).build(), SOLO).getStep();
			assertTrue(fragments + " " + step, step == Step.CRAFT_ESSENCE || step == Step.MINE_FRAGMENTS);
		}
		assertEquals(Step.CRAFT_ESSENCE, planner.plan(s, SOLO).getStep());
		// With the load full there is nothing else.
		assertEquals(Step.WAIT_FOR_ALTAR, planner.plan(s.toBuilder().essence(18).freeSlots(0).pouches(ImmutableList.of()).build(), SOLO).getStep());
	}

	@Test
	public void theWeakCellIsTakenOnTheWayToTheUnchargedOnes()
	{
		// From the entrance the weak cells come first, the uncharged ones two tiles on, and the barrier beyond both.
		Snapshot in = game().phase(GamePhase.COUNTDOWN).secondsToStart(28).weakCellTablePresent(true).freeSlots(22).unchargedCells(0).guardiansActive(0).barriers(ImmutableList.of())
			.emptyTiles(ImmutableList.of(CENTRE, RIGHT)).travelTicks(ImmutableMap.of(Target.WEAK_CELL_TABLE, 4, Target.UNCHARGED_CELL_TABLE, 6)).build();
		assertEquals(Step.PRE_TAKE_WEAK_CELL, planner.plan(in, SOLO).getStep());
		Snapshot holding = in.toBuilder().chargedCell(CellTier.WEAK).freeSlots(21).travelTicks(ImmutableMap.of(Target.WEAK_CELL_TABLE, 1, Target.UNCHARGED_CELL_TABLE, 2)).build();
		assertEquals(Step.PRE_TAKE_CELLS, planner.plan(holding, SOLO).getStep());
		Snapshot both = holding.toBuilder().unchargedCells(10).freeSlots(20).build();
		assertEquals(Step.PRE_BUILD_BARRIER, planner.plan(both, SOLO).getStep());
		// From the other side the uncharged ones are nearer, and Mass builds nothing.
		Snapshot north = in.toBuilder().travelTicks(ImmutableMap.of(Target.WEAK_CELL_TABLE, 10, Target.UNCHARGED_CELL_TABLE, 8)).build();
		assertEquals(Step.PRE_TAKE_CELLS, planner.plan(north, SOLO).getStep());
		assertEquals(Step.PRE_TAKE_CELLS, planner.plan(in, SOLO.toBuilder().strategy(Strategy.MASS).build()).getStep());
	}

	@Test
	public void aStrongCellHealsAWornBarrierUnlessAGuardianIsWeak()
	{
		Snapshot s = recorded(41).fragments(100).freeSlots(20).chargedCell(CellTier.STRONG).guardiansActive(2).guardianTiers(ImmutableList.of(CellTier.OVERCHARGED, CellTier.STRONG))
			.guardianHealth(80).barriers(centre(CellTier.STRONG, 40)).activeElemental(Altar.AIR).activeCatalytic(Altar.MIND).altarSecondsRemaining(15).build();
		assertEquals("Recharge the strong barrier", planner.plan(s, SOLO).getHeadline());
		// A weak guardian, or a barrier in fair health: kept for the next guardian.
		for (Snapshot kept : new Snapshot[]{s.toBuilder().guardianHealth(40).build(), s.toBuilder().barriers(centre(CellTier.STRONG, 60)).build()})
		{
			assertNotEquals(Step.CELL_BARRIER_RECHARGE, planner.plan(kept, SOLO).getStep());
			assertTrue(planner.plan(kept, SOLO).getDetail().contains("keep your cell for the next guardian"));
		}
		// On the way there neither turns the player back.
		Snapshot going = s.toBuilder().lastStep(Step.CELL_BARRIER_RECHARGE).barriers(centre(CellTier.STRONG, 50)).guardianHealth(24).build();
		assertEquals(Step.CELL_BARRIER_RECHARGE, planner.plan(going, SOLO).getStep());
	}

	@Test
	public void anOverchargedAltarIsRunForWithLittleToSpare()
	{
		// Recorded, 8:28: fire open for 10 s more and 6 s away, the stones to be handed in on the way, and "Deposit your runes", then 27 s
		// of crafting. The barrier at 24% fell a minute later.
		Snapshot s = recorded(63).fragments(129).essence(0).freeSlots(20).catalyticStones(40).unchargedCells(4).questLockedAltars(ImmutableSet.of(Altar.DEATH, Altar.BLOOD))
			.guardiansActive(2).guardianTiers(ImmutableList.of(CellTier.STRONG, CellTier.STRONG)).guardianHealth(40).barriers(centre(CellTier.STRONG, 24)).runecraftLevel(59)
			.activeElemental(Altar.FIRE).activeCatalytic(Altar.MIND).guardianTravelTicks(ImmutableMap.of(Altar.FIRE, 20, Altar.MIND, 4)).altarSecondsRemaining(10).build();
		assertEquals("Power up, then run to the fire altar", planner.plan(s, SOLO).getHeadline());
		assertEquals(Altar.FIRE, planner.plan(s.toBuilder().catalyticStones(0).altarSecondsRemaining(9).build(), SOLO).getAltar());
		// Not past hope, and not so for a lesser cell.
		assertNotEquals("Power up, then run to the fire altar", planner.plan(s.toBuilder().altarSecondsRemaining(8).build(), SOLO).getHeadline());
		Snapshot earth = s.toBuilder().activeElemental(Altar.EARTH).guardianTravelTicks(ImmutableMap.of(Altar.EARTH, 20, Altar.MIND, 4)).build();
		assertNotEquals("Power up, then run to the earth altar", planner.plan(earth, SOLO).getHeadline());
	}

	@Test
	public void aStrongAltarIsNotPassedUpWithTheDefenceWornDown()
	{
		// Recorded, 5:38: 20 s beside the open law altar, a full load in hand, with the barrier and a guardian both at 40%. Only fire
		// would have done, and with death and blood locked that is one pair in four.
		Snapshot s = recorded(26).fragments(168).essence(20).freeSlots(0).elementalStones(38).unchargedCells(6).questLockedAltars(ImmutableSet.of(Altar.DEATH, Altar.BLOOD))
			.guardiansActive(2).guardianTiers(ImmutableList.of(CellTier.OVERCHARGED, CellTier.STRONG)).guardianHealth(40).barriers(centre(CellTier.STRONG, 40))
			.runecraftLevel(59).activeElemental(Altar.AIR).activeCatalytic(Altar.LAW).altarSecondsRemaining(19).build();
		assertEquals("Power up now, then go to the law altar", planner.plan(s, SOLO).getHeadline());
		Snapshot sound = s.toBuilder().guardianHealth(80).barriers(centre(CellTier.STRONG, 80)).build();
		assertNotEquals("Power up now, then go to the law altar", planner.plan(sound, SOLO).getHeadline());
		// Either will do.
		assertEquals("Power up now, then go to the law altar", planner.plan(sound.toBuilder().guardianHealth(40).build(), SOLO).getHeadline());
		assertEquals("Power up now, then go to the law altar", planner.plan(sound.toBuilder().barriers(centre(CellTier.STRONG, 40)).build(), SOLO).getHeadline());
	}

	@Test
	public void altarsAboutToChangeAreWaitedFor()
	{
		// Recorded, 3:32: sent to the far remains with 7 s to go, the player went to the water altar, and fire opened a second later.
		Snapshot s = third(11, CellTier.STRONG, CellTier.WEAK).barriers(centre(CellTier.MEDIUM, 60)).fragments(130).essence(26).freeSlots(0)
			.activeElemental(Altar.WATER).activeCatalytic(Altar.DEATH).altarSecondsRemaining(7).lastStep(Step.CRAFT_ESSENCE).build();
		Instruction wait = planner.plan(s, SOLO);
		assertEquals(Step.WAIT_FOR_ALTAR, wait.getStep());
		assertEquals("Wait here: the altars change in 7s", wait.getHeadline());
		// With longer to go it is the remains beside the altars, and once there the change is not walked back for.
		for (Snapshot mine : new Snapshot[]{s.toBuilder().altarSecondsRemaining(17).build(), s.toBuilder().lastStep(Step.MINE_FRAGMENTS).build()})
		{
			assertEquals(Step.MINE_FRAGMENTS, planner.plan(mine, SOLO).getStep());
			assertEquals(Target.GUARDIAN_REMAINS_ENTRANCE, planner.plan(mine, SOLO).getTarget());
		}
		assertEquals(Step.WAIT_FOR_ALTAR, planner.plan(s.toBuilder().altarSecondsRemaining(17).fragments(230).build(), SOLO).getStep());
	}

	@Test
	public void aLostGuardianIsReplacedWithWhateverThereIs()
	{
		// Recorded, 3:58, one left: a weak cell from the table. 4:13, none left: the same. 4:21: chaos opens.
		Snapshot one = third(11, CellTier.STRONG).fragments(130).elementalStones(26).freeSlots(20).activeElemental(Altar.AIR).activeCatalytic(Altar.DEATH)
			.altarSecondsRemaining(17).build();
		assertEquals(Step.PRE_TAKE_WEAK_CELL, planner.plan(one, SOLO).getStep());
		assertEquals(Step.CELL_GUARDIAN, planner.plan(one.toBuilder().chargedCell(CellTier.WEAK).build(), SOLO).getStep());
		Snapshot none = third(22).fragments(115).essence(13).freeSlots(13).activeElemental(Altar.AIR).activeCatalytic(Altar.DEATH).altarSecondsRemaining(6).build();
		Instruction weak = planner.plan(none, SOLO);
		assertEquals(Step.PRE_TAKE_WEAK_CELL, weak.getStep());
		assertEquals(Urgency.HIGH, weak.getUrgency());
		Snapshot chaos = none.toBuilder().activeElemental(Altar.WATER).activeCatalytic(Altar.CHAOS).altarSecondsRemaining(19).build();
		assertEquals(Step.GO_TO_ALTAR, planner.plan(chaos, SOLO).getStep());
		// Also beside an overcharged one: two last longer than one. A good altar comes first, and past 60% it is not worth the walk.
		Snapshot beside = one.toBuilder().guardianTiers(ImmutableList.of(CellTier.OVERCHARGED)).build();
		assertEquals(Step.PRE_TAKE_WEAK_CELL, planner.plan(beside, SOLO).getStep());
		assertEquals(Step.CELL_GUARDIAN, planner.plan(beside.toBuilder().chargedCell(CellTier.MEDIUM).build(), SOLO).getStep());
		Snapshot fire = beside.toBuilder().elementalStones(0).activeElemental(Altar.FIRE).build();
		assertEquals(Step.GO_TO_ALTAR, planner.plan(fire, SOLO).getStep());
		assertNotEquals(Step.PRE_TAKE_WEAK_CELL, planner.plan(beside.toBuilder().power(170).build(), SOLO).getStep());
	}

	@Test
	public void aNeededCellIsNotKeptWaitingForThePouches()
	{
		// Recorded, 4:33: six seconds spent on the last 3 essence, with no guardian. The barrier broke a second after the new one.
		ImmutableList<PouchState> pouch = ImmutableList.of(new PouchState(PouchType.SMALL, 3, 3, false));
		Snapshot s = third(22).location(Location.ALTAR_ROOM).altarRoom(Altar.CHAOS).chargedCell(CellTier.MEDIUM).catalyticStones(23).pouches(pouch).guardiansActive(0)
			.guardianTiers(ImmutableList.of()).build();
		assertEquals(Step.LEAVE_ALTAR, planner.plan(s, SOLO).getStep());
		assertEquals(Step.CRAFT_RUNES, planner.plan(s.toBuilder().essence(3).build(), SOLO).getStep());
		assertEquals(Step.CRAFT_RUNES, planner.plan(ready(50).location(Location.ALTAR_ROOM).altarRoom(Altar.CHAOS).chargedCell(CellTier.MEDIUM).pouches(pouch).build(), SOLO).getStep());
		assertEquals(Step.CRAFT_RUNES, planner.plan(s, MASS).getStep());
		// With a guardian and the barrier standing there is time for them, unless they hold a lot.
		Snapshot calm = recorded(30).location(Location.ALTAR_ROOM).altarRoom(Altar.FIRE).chargedCell(CellTier.OVERCHARGED).elementalStones(22).pouches(pouch).build();
		assertEquals(Step.CRAFT_RUNES, planner.plan(calm, SOLO).getStep());
		assertEquals(Step.CRAFT_RUNES, planner.plan(calm.toBuilder().guardianHealth(20).build(), SOLO).getStep());
		assertEquals(Step.CRAFT_RUNES, planner.plan(calm.toBuilder().barriers(centre(CellTier.STRONG, 30)).build(), SOLO).getStep());
		assertEquals(Step.LEAVE_ALTAR, planner.plan(calm.toBuilder().barriers(centre(CellTier.STRONG, 20)).build(), SOLO).getStep());
		assertEquals(Step.LEAVE_ALTAR, planner.plan(calm.toBuilder().pouches(ImmutableList.of(new PouchState(PouchType.COLOSSAL, 40, 40, false))).build(), SOLO).getStep());
	}

	@Test
	public void thePowerStaysAtTheStartWithoutAStrongGuardian()
	{
		Snapshot s = third(10, CellTier.WEAK, CellTier.WEAK).elementalStones(12).fragments(120).freeSlots(20).altarSecondsRemaining(15)
			.barriers(centre(CellTier.MEDIUM, 50)).build();
		Instruction held = planner.plan(s, SOLO);
		assertEquals("Keep your stones, do not power up yet", held.getHeadline());
		assertFalse(held(s.toBuilder().guardianTiers(ImmutableList.of(CellTier.STRONG, CellTier.WEAK)).build()));
	}

	@Test
	public void aSpareCellIsFetchedOnceTheDefenceIsComplete()
	{
		Snapshot s = ready(50).fragments(200).barriers(centre(CellTier.OVERCHARGED, 70)).activeElemental(Altar.FIRE).altarSecondsRemaining(18).build();
		assertEquals(Step.GO_TO_ALTAR, planner.plan(s, SOLO).getStep());
		assertEquals(Step.CRAFT_ESSENCE, planner.plan(s.toBuilder().power(220).build(), SOLO).getStep());
		assertTrue(planner.plan(s.toBuilder().chargedCell(CellTier.OVERCHARGED).activeElemental(null).build(), SOLO).getDetail().contains("keep your cell"));
	}

	@Test
	public void withEverythingToFinishOneOverchargedGuardianWillDo()
	{
		Snapshot s = recorded(45).fragments(150).elementalStones(32).weakCellTablePresent(false).guardianTiers(ImmutableList.of(CellTier.OVERCHARGED, CellTier.WEAK))
			.barriers(centre(CellTier.OVERCHARGED, 70)).build();
		assertFalse(held(s));
		assertTrue(held(s.toBuilder().fragments(20).build()));
		// But not with nothing beside it: simulated, that loses more games, also behind a sound barrier.
		assertTrue(held(s.toBuilder().guardiansActive(1).guardianTiers(ImmutableList.of(CellTier.OVERCHARGED)).build()));
	}

	@Test
	public void aWeakAltarPassedUpIsNamed()
	{
		Snapshot s = recorded(12).fragments(72).essence(32).freeSlots(0).guardianTiers(ImmutableList.of(CellTier.OVERCHARGED, CellTier.STRONG))
			.barriers(centre(CellTier.MEDIUM, 48)).activeElemental(Altar.AIR).activeCatalytic(Altar.BLOOD).altarSecondsRemaining(16).build();
		Instruction skip = planner.plan(s, SOLO);
		assertEquals("Skip air, better altars in 16s", skip.getHeadline());
		assertTrue(skip.getDetail().contains("Blood: needs 77 Runecraft"));
	}

	@Test
	public void aNearlyFullLoadLeavesInTimeForThePortal()
	{
		Snapshot s = ready(44).fragments(120).essence(29).freeSlots(3).activeElemental(Altar.EARTH).altarSecondsRemaining(18)
			.guardianTravelTicks(ImmutableMap.of(Altar.EARTH, 22)).lastStep(Step.CRAFT_ESSENCE).build();
		assertEquals(Step.CRAFT_ESSENCE, planner.plan(s.toBuilder().secondsToNextPortal(90).build(), SOLO).getStep());
		Instruction now = planner.plan(s.toBuilder().secondsToNextPortal(40).build(), SOLO);
		assertEquals(Step.GO_TO_ALTAR, now.getStep());
		assertTrue(now.getDetail().contains("back for the portal"));
	}

	@Test
	public void aFailingBarrierComesBeforeStonesAndPortal()
	{
		Snapshot s = game().chargedCell(CellTier.STRONG).barriers(centre(CellTier.STRONG, 10)).elementalStones(5)
			.freeSlots(20).portalOpen(true).portalSecondsRemaining(20).build();
		assertEquals(Step.CELL_BARRIER_RECHARGE, planner.plan(s, SOLO).getStep());
	}

	@Test
	public void stonesAreHeldUntilTheDefenceCanTakeThePower()
	{
		Snapshot s = game().power(10).elementalStones(30).fragments(50).freeSlots(20)
			.guardianTiers(ImmutableList.of(CellTier.WEAK)).barriers(centre(CellTier.MEDIUM, -1)).build();
		Instruction held = planner.plan(s, SOLO);
		assertNotEquals(Step.POWER_UP, held.getStep());
		assertTrue(held.getDetail().contains("too weak for it"));
		assertFalse(held(s.toBuilder().elementalStones(5).guardianTiers(ImmutableList.of(CellTier.STRONG)).build()));
		Snapshot firm = s.toBuilder().elementalStones(25).guardianTiers(ImmutableList.of(CellTier.STRONG, CellTier.STRONG)).build();
		assertFalse(held(firm));
		assertFalse(held(firm.toBuilder().guardianTiers(ImmutableList.of(CellTier.OVERCHARGED)).build()));
		// Two strong guardians fell within a minute at 46% and 57% of a recorded game.
		assertTrue(held(firm.toBuilder().power(33).build()));
		assertEquals(Step.POWER_UP, planner.plan(s, MASS).getStep());
	}

	@Test
	public void sixtyPercentNeedsADefenceFromTheGuide()
	{
		Snapshot s = game().power(50).elementalStones(20).fragments(50).freeSlots(20)
			.guardianTiers(ImmutableList.of(CellTier.OVERCHARGED, CellTier.OVERCHARGED)).barriers(centre(CellTier.MEDIUM, -1)).build();
		assertTrue(held(s));
		assertFalse(held(s.toBuilder().barriers(centre(CellTier.STRONG, -1)).build()));
		Snapshot one = s.toBuilder().guardianTiers(ImmutableList.of(CellTier.OVERCHARGED, CellTier.STRONG)).build();
		assertTrue(held(one.toBuilder().barriers(centre(CellTier.STRONG, -1)).build()));
		assertFalse(held(one.toBuilder().barriers(centre(CellTier.OVERCHARGED, -1)).build()));
		// A raise in hand is placed after the explosion, so the stones go first.
		assertFalse(held(s.toBuilder().chargedCell(CellTier.STRONG).build()));
		assertFalse(held(s.toBuilder().power(61).build()));
		assertFalse(held(s.toBuilder().elementalStones(50).build()));
	}

	@Test
	public void heldStonesAreGoneBeforeAnAltarTrip()
	{
		// An altar lets nobody in with stones, so they go in however many, never away.
		Snapshot s = loaded().power(10).elementalStones(30).guardianTiers(ImmutableList.of(CellTier.WEAK)).build();
		Instruction now = planner.plan(s, SOLO);
		assertEquals(Step.POWER_UP, now.getStep());
		assertEquals("Power up now, then go to the fire altar", now.getHeadline());
		assertTrue(now.getKeep().isEmpty());
		// Not for an altar that closes before they are handed in.
		Snapshot late = s.toBuilder().essence(0).freeSlots(20).fragments(50).altarSecondsRemaining(12).guardianTravelTicks(ImmutableMap.of(Altar.FIRE, 30)).build();
		assertNotEquals(Step.POWER_UP, planner.plan(late, SOLO).getStep());
		assertEquals(Step.POWER_UP, planner.plan(late.toBuilder().altarSecondsRemaining(13).build(), SOLO).getStep());
		assertEquals(Step.POWER_UP, planner.plan(late.toBuilder().lastStep(Step.POWER_UP).build(), SOLO).getStep());
		// Without an altar worth the trip they are kept, and marked so whatever the step.
		Snapshot none = s.toBuilder().essence(0).freeSlots(20).fragments(50).activeElemental(null).activeCatalytic(null).build();
		for (Snapshot held : new Snapshot[]{none, none.toBuilder().guardiansActive(1).chargedCell(CellTier.STRONG).build()})
		{
			Instruction next = planner.plan(held, SOLO);
			assertNotEquals(Step.POWER_UP, next.getStep());
			assertTrue(next.getDetail().contains("too weak for it"));
			assertFalse(next.getKeep().isEmpty());
		}
		assertTrue(planner.plan(none.toBuilder().elementalStones(0).build(), SOLO).getKeep().isEmpty());
		assertTrue(planner.plan(none, MASS).getKeep().isEmpty());
	}

	@Test
	public void theRightBarrierIsPlacedFromItsEastForTheShortcut()
	{
		Snapshot s = game().phase(GamePhase.COUNTDOWN).secondsToStart(25).weakCellTablePresent(true).freeSlots(22).unchargedCells(10)
			.guardiansActive(1).chargedCell(CellTier.WEAK).barriers(centre(CellTier.WEAK, 40)).build();
		Instruction right = planner.plan(s, SOLO);
		assertEquals(RIGHT, right.getLocation());
		assertEquals(new WorldPoint(3626, 9508, 0), right.getStandAt());
		// Below 56 Agility there is no shortcut to be pushed towards, and the centre is placed from anywhere.
		assertNull(planner.plan(s.toBuilder().agilityLevel(50).build(), SOLO).getStandAt());
		assertNull(planner.plan(s.toBuilder().barriers(ImmutableList.of()).emptyTiles(ImmutableList.of(LEFT, CENTRE, RIGHT)).build(), SOLO).getStandAt());
	}

	@Test
	public void theFirstPortalIsPassedUpForABetterDefence()
	{
		Snapshot s = game().anyPortalThisGame(true).secondsSinceStart(165).portalOpen(true).portalSecondsRemaining(20)
			.essence(12).freeSlots(13).activeElemental(Altar.FIRE).altarSecondsRemaining(15)
			.guardianTiers(ImmutableList.of(CellTier.OVERCHARGED)).barriers(centre(CellTier.MEDIUM, -1)).build();
		assertEquals(Step.GO_TO_ALTAR, planner.plan(s, SOLO).getStep());
		assertEquals(Step.ENTER_PORTAL, planner.plan(s.toBuilder().activeElemental(Altar.EARTH).build(), SOLO).getStep());
		Snapshot later = s.toBuilder().secondsSinceStart(305).build();
		assertEquals(Step.GO_TO_ALTAR, planner.plan(later, SOLO).getStep());
		assertEquals(Step.ENTER_PORTAL, planner.plan(later.toBuilder().power(85).build(), SOLO).getStep());
		assertEquals(Step.ENTER_PORTAL, planner.plan(later.toBuilder().activeElemental(Altar.EARTH).build(), SOLO).getStep());
		Snapshot thin = s.toBuilder().activeElemental(Altar.EARTH).guardianTiers(ImmutableList.of(CellTier.WEAK)).build();
		assertEquals(Step.GO_TO_ALTAR, planner.plan(thin, SOLO).getStep());
		assertEquals(Step.ENTER_PORTAL, planner.plan(thin.toBuilder().activeElemental(Altar.AIR).build(), SOLO).getStep());
		assertEquals(Step.ENTER_PORTAL, planner.plan(thin, MASS).getStep());
	}

	@Test
	public void aPortalTripIsNotTurnedBackByOneEssence()
	{
		Snapshot s = game().secondsSinceStart(160).portalOpen(true).portalSecondsRemaining(26).essence(0).fragments(79).freeSlots(22)
			.activeElemental(Altar.AIR).altarSecondsRemaining(19)
			.guardianTiers(ImmutableList.of(CellTier.WEAK, CellTier.OVERCHARGED)).barriers(centre(CellTier.MEDIUM, 48)).build();
		assertEquals(Step.ENTER_PORTAL, planner.plan(s, SOLO).getStep());
		s = s.toBuilder().activeElemental(Altar.FIRE).build();
		assertEquals(Step.GO_TO_ALTAR, planner.plan(s, SOLO).getStep());
		Snapshot crafted = s.toBuilder().essence(1).altarSecondsRemaining(11).lastStep(Step.ENTER_PORTAL).build();
		assertEquals(Step.ENTER_PORTAL, planner.plan(crafted, SOLO).getStep());
	}

	@Test
	public void theMineIsChosenOnceBeforeAPortal()
	{
		// Recorded, 6:32: to the large remains with 45 s to the portal, and at 35 s back to the parts by the entrance.
		Snapshot s = ready(46).fragments(79).freeSlots(21).unchargedCells(3).chargedCell(CellTier.STRONG).barriers(centre(CellTier.OVERCHARGED, 48)).runecraftLevel(50)
			.pouches(ImmutableList.of(new PouchState(PouchType.SMALL, 0, 3, false), new PouchState(PouchType.MEDIUM, 0, 6, false), new PouchState(PouchType.LARGE, 0, 9, false)))
			.guardianHealth(93).secondsSinceStart(392).secondsToNextPortal(45).activeElemental(Altar.WATER).activeCatalytic(Altar.CHAOS).altarSecondsRemaining(6)
			.build();
		Instruction begin = planner.plan(s, SOLO);
		assertEquals(Step.MINE_FRAGMENTS, begin.getStep());
		assertEquals(Target.GUARDIAN_REMAINS_ENTRANCE, begin.getTarget());
		// Begun in time, the far one is kept to, on the way and once there.
		assertEquals(Target.LARGE_REMAINS, planner.plan(s.toBuilder().secondsToNextPortal(60).altarSecondsRemaining(-1).build(), SOLO).getTarget());
		// Recorded, 6:04: to the large remains 13 s before the altars changed, and back for fire on arrival.
		assertEquals(Target.GUARDIAN_REMAINS, planner.plan(s.toBuilder().secondsToNextPortal(68).altarSecondsRemaining(13).build(), SOLO).getTarget());
		Snapshot underway = s.toBuilder().secondsToNextPortal(34).lastStep(Step.MINE_FRAGMENTS).lastTarget(Target.LARGE_REMAINS).build();
		assertEquals(Target.LARGE_REMAINS, planner.plan(underway, SOLO).getTarget());
		assertEquals(Target.GUARDIAN_REMAINS_ENTRANCE, planner.plan(underway.toBuilder().secondsToNextPortal(19).build(), SOLO).getTarget());
	}

	@Test
	public void fireOpeningOnTheWayToThePortalIsTaken()
	{
		// Recorded, 4:58: sent to the portal with a second left of water and law, fire opened, and "Leave for the fire altar" came only inside.
		Snapshot s = ready(28).fragments(129).freeSlots(21).unchargedCells(5).barriers(centre(CellTier.OVERCHARGED, 48)).runecraftLevel(50)
			.secondsSinceStart(298).portalOpen(true).portalSecondsRemaining(26).activeElemental(Altar.WATER).activeCatalytic(Altar.LAW).altarSecondsRemaining(1).build();
		assertEquals(Step.ENTER_PORTAL, planner.plan(s, SOLO).getStep());
		Snapshot fire = s.toBuilder().lastStep(Step.ENTER_PORTAL).portalSecondsRemaining(25).activeElemental(Altar.FIRE).activeCatalytic(Altar.CHAOS).altarSecondsRemaining(19).build();
		Instruction next = planner.plan(fire, SOLO);
		assertEquals(Step.GO_TO_ALTAR, next.getStep());
		assertEquals(Altar.FIRE, next.getAltar());
		// And it stays with the altar.
		assertEquals(Step.GO_TO_ALTAR, planner.plan(fire.toBuilder().lastStep(Step.GO_TO_ALTAR).altarSecondsRemaining(9).portalSecondsRemaining(15).build(), SOLO).getStep());
	}

	@Test
	public void aGuardianFallingOnTheWayToThePortalTurnsThePlayerRound()
	{
		// Recorded, 9:45: the guardian fell on the way with an overcharged cell in hand, and "Leave now and make a guardian" came only inside.
		Snapshot s = ready(80).fragments(2).freeSlots(22).unchargedCells(5).chargedCell(CellTier.OVERCHARGED).barriers(centre(CellTier.OVERCHARGED, 100)).guardianHealth(10)
			.secondsSinceStart(583).portalOpen(true).portalSecondsRemaining(26).activeElemental(Altar.WATER).activeCatalytic(Altar.BODY).altarSecondsRemaining(12).build();
		assertEquals(Step.ENTER_PORTAL, planner.plan(s, SOLO).getStep());
		Snapshot fallen = s.toBuilder().lastStep(Step.ENTER_PORTAL).portalSecondsRemaining(24).altarSecondsRemaining(10)
			.guardiansActive(1).guardianTiers(ImmutableList.of(CellTier.OVERCHARGED)).guardianHealth(40).build();
		assertEquals(Step.CELL_GUARDIAN, planner.plan(fallen, SOLO).getStep());
		// Without a cell good enough there is nothing to turn round for.
		assertEquals(Step.ENTER_PORTAL, planner.plan(fallen.toBuilder().chargedCell(CellTier.WEAK).build(), SOLO).getStep());
		assertEquals(Step.ENTER_PORTAL, planner.plan(fallen.toBuilder().chargedCell(null).build(), SOLO).getStep());
		// With the guardian made, the portal is still worth it.
		assertEquals(Step.ENTER_PORTAL, planner.plan(s.toBuilder().chargedCell(null).guardianHealth(40).portalSecondsRemaining(17).altarSecondsRemaining(3).lastStep(Step.CELL_GUARDIAN).build(), SOLO).getStep());
	}

	@Test
	public void onlyACellWorthHavingIsFetchedWithBarelyAnyEssence()
	{
		Snapshot s = game().essence(1).fragments(77).freeSlots(21).activeElemental(Altar.FIRE).altarSecondsRemaining(19)
			.lastStep(Step.CRAFT_ESSENCE)
			.guardianTiers(ImmutableList.of(CellTier.WEAK, CellTier.OVERCHARGED)).barriers(centre(CellTier.MEDIUM, 60)).build();
		assertEquals(Step.GO_TO_ALTAR, planner.plan(s, SOLO).getStep());
		for (Altar altar : new Altar[]{Altar.AIR, Altar.WATER})
		{
			assertEquals(Step.CRAFT_ESSENCE, planner.plan(s.toBuilder().activeElemental(altar).build(), SOLO).getStep());
		}
		Snapshot done = s.toBuilder().power(85).guardianTiers(ImmutableList.of(CellTier.OVERCHARGED, CellTier.OVERCHARGED)).barriers(centre(CellTier.OVERCHARGED, 50)).build();
		assertEquals(Step.CRAFT_ESSENCE, planner.plan(done, SOLO).getStep());
		// With the opening defence unfinished the cell decides the game, and needs no essence.
		Snapshot thin = s.toBuilder().essence(0).guardianTiers(ImmutableList.of(CellTier.WEAK)).build();
		Instruction run = planner.plan(thin, SOLO);
		assertEquals(Step.GO_TO_ALTAR, run.getStep());
		assertTrue(run.getDetail().contains("No essence needed"));
	}

	@Test
	public void aCellIsChargedWithoutEssence()
	{
		Snapshot s = game().location(Location.ALTAR_ROOM).altarRoom(Altar.EARTH).build();
		Instruction charge = planner.plan(s, SOLO);
		assertEquals(Step.CRAFT_RUNES, charge.getStep());
		assertEquals("Charge a cell at the earth altar", charge.getHeadline());
		assertEquals(Step.LEAVE_ALTAR, planner.plan(s.toBuilder().chargedCell(CellTier.STRONG).unchargedCells(4).build(), SOLO).getStep());
		assertEquals(Step.LEAVE_ALTAR, planner.plan(s, MASS).getStep());
	}

	@Test
	public void theOpeningIsMinedUntilItIsTimeToBeBackForTheAltars()
	{
		Snapshot s = game().anyPortalThisGame(false).altarVisitedThisGame(false).fragments(111).freeSlots(22).altarSecondsRemaining(47)
			.lastStep(Step.MINE_FRAGMENTS).guardiansActive(1).guardianTiers(ImmutableList.of(CellTier.WEAK)).barriers(centre(CellTier.WEAK, 50))
			.emptyTiles(ImmutableList.of(LEFT)).build();
		assertEquals(Step.MINE_FRAGMENTS, planner.plan(s, SOLO).getStep());
		assertEquals(Step.MINE_FRAGMENTS, planner.plan(s.toBuilder().fragments(160).altarSecondsRemaining(12).build(), SOLO).getStep());
		assertEquals(Step.WAIT_FOR_ALTAR, planner.plan(s.toBuilder().fragments(170).altarSecondsRemaining(1).build(), SOLO).getStep());
		Snapshot open = s.toBuilder().fragments(170).activeElemental(Altar.EARTH).altarSecondsRemaining(19).build();
		assertEquals(Step.GO_TO_ALTAR, planner.plan(open, SOLO).getStep());
		// A cell kept through the opening is placed just before the altars open, not at the start of the run.
		Snapshot kept = s.toBuilder().chargedCell(CellTier.WEAK).guardiansActive(0).build();
		assertEquals(Step.MINE_FRAGMENTS, planner.plan(kept, SOLO).getStep());
		assertEquals(Step.CELL_GUARDIAN, planner.plan(kept.toBuilder().altarSecondsRemaining(20).build(), SOLO).getStep());
	}

	@Test
	public void theLabelOnTheRemainsSaysHowLongToMine()
	{
		Snapshot s = game().anyPortalThisGame(false).altarVisitedThisGame(false).freeSlots(24).altarSecondsRemaining(110)
			.lastStep(Step.PRE_POSITION).guardianTiers(ImmutableList.of(CellTier.WEAK)).emptyTiles(ImmutableList.of(LEFT)).build();
		// 21 tiles and the rubble between the large remains and the altars: 9 s.
		Snapshot mining = s.toBuilder().agilityLevel(59).travelTicks(ImmutableMap.of(Target.GREAT_GUARDIAN, 21, Target.LARGE_REMAINS, 1, Target.GUARDIAN_REMAINS, 40))
			.lastStep(Step.MINE_FRAGMENTS).lastTarget(Target.LARGE_REMAINS).build();
		Instruction early = planner.plan(mining, SOLO);
		assertEquals("Mine for 101s more", early.getHeadline());
		assertEquals(-1, early.getLeaveInSeconds());
		Instruction soon = planner.plan(mining.toBuilder().fragments(140).altarSecondsRemaining(15).build(), SOLO);
		assertEquals("Mine for 6s more", soon.getHeadline());
		assertEquals(6, soon.getLeaveInSeconds());
		// Back as they open, whichever pair it is, and not sent to the remains again once past the rubble.
		Snapshot leave = mining.toBuilder().fragments(149).altarSecondsRemaining(9).build();
		assertEquals("Run back: the altars open in 9s", planner.plan(leave, SOLO).getHeadline());
		assertEquals(Step.WAIT_FOR_ALTAR, planner.plan(leave.toBuilder().altarSecondsRemaining(6).lastStep(Step.WAIT_FOR_ALTAR)
			.travelTicks(ImmutableMap.of(Target.GREAT_GUARDIAN, 4, Target.LARGE_REMAINS, 35, Target.GUARDIAN_REMAINS, 20)).build(), SOLO).getStep());
		Snapshot before = s.toBuilder().phase(GamePhase.COUNTDOWN).secondsToStart(8).unchargedCells(10).build();
		assertEquals("Get ready to mine until the altars open", planner.plan(before, SOLO).getHeadline());
		assertEquals("Get ready to mine", planner.plan(before, MASS).getHeadline());
	}

	@Test
	public void nothingIsCraftedJustBeforeAPortal()
	{
		// 2:30 of the recorded win: an overcharged guardian made, 165 fragments, the first portal ten seconds away.
		Snapshot s = recorded(10).anyPortalThisGame(false).fragments(165).secondsToNextPortal(10).activeElemental(Altar.AIR).altarSecondsRemaining(15).lastStep(Step.CELL_GUARDIAN).build();
		Instruction wait = planner.plan(s, SOLO);
		assertEquals(Step.MINE_FRAGMENTS, wait.getStep());
		assertEquals(Target.GUARDIAN_REMAINS_ENTRANCE, wait.getTarget());
		assertEquals("Mine here until the portal opens in ~10s", wait.getHeadline());
		assertEquals(Step.CRAFT_ESSENCE, planner.plan(s.toBuilder().secondsToNextPortal(60).build(), SOLO).getStep());
		// A load already begun is finished.
		Snapshot begun = s.toBuilder().essence(8).freeSlots(24).lastStep(Step.CRAFT_ESSENCE).build();
		assertEquals(Step.CRAFT_ESSENCE, planner.plan(begun, SOLO).getStep());
		// The first portal is passed up while the defence does not hold: no waiting for it then.
		Snapshot thin = s.toBuilder().guardianTiers(ImmutableList.of(CellTier.WEAK)).barriers(centre(CellTier.WEAK, 50)).build();
		assertNotEquals(Target.GUARDIAN_REMAINS_ENTRANCE, planner.plan(thin, SOLO).getTarget());
	}

	@Test
	public void theFirstAltarsCountBeforeTheirCountdownStarts()
	{
		Snapshot s = game().anyPortalThisGame(false).altarVisitedThisGame(false).fragments(165).freeSlots(22).activeElemental(Altar.FIRE)
			.altarSecondsRemaining(0).lastStep(Step.MINE_FRAGMENTS).guardianTiers(ImmutableList.of(CellTier.WEAK)).emptyTiles(ImmutableList.of(LEFT)).build();
		assertEquals(Step.GO_TO_ALTAR, planner.plan(s, SOLO).getStep());
	}

	@Test
	public void theCellGoesFirstFromNearAndFar()
	{
		Snapshot s = recorded(32).elementalStones(31).chargedCell(CellTier.MEDIUM).barriers(centre(CellTier.STRONG, -1)).build();
		for (int y = 9485; y <= 9508; y++)
		{
			Snapshot at = s.toBuilder().playerLocation(new WorldPoint(3615, y, 0)).build();
			assertEquals(Step.CELL_BARRIER_RECHARGE, planner.plan(at, SOLO).getStep());
			Snapshot late = at.toBuilder().power(226).chargedCell(CellTier.OVERCHARGED).build();
			assertEquals(Step.CELL_BARRIER_UPGRADE, planner.plan(late, SOLO).getStep());
		}
	}

	@Test
	public void theWinningTripNeedsNoCells()
	{
		Snapshot s = recorded(98).fragments(50).essence(9).freeSlots(22).unchargedCells(0).activeCatalytic(Altar.BODY).altarSecondsRemaining(15).build();
		assertEquals(Step.GO_TO_ALTAR, planner.plan(s, SOLO).getStep());
	}

	@Test
	public void theSetupIsFinishedAfterTheStart()
	{
		Snapshot s = game().anyPortalThisGame(false).altarVisitedThisGame(false).weakCellTablePresent(true).freeSlots(24)
			.secondsSinceStart(5).altarSecondsRemaining(115).guardiansActive(0).barriers(centre(CellTier.WEAK, 50)).lastStep(Step.PRE_POSITION).build();
		assertEquals(Step.PRE_TAKE_WEAK_CELL, planner.plan(s, SOLO).getStep());
		assertEquals(Step.PRE_BUILD_GUARDIAN, planner.plan(s.toBuilder().chargedCell(CellTier.WEAK).build(), SOLO).getStep());
		Snapshot right = s.toBuilder().guardiansActive(1).chargedCell(CellTier.WEAK).altarSecondsRemaining(95).build();
		assertEquals(RIGHT, planner.plan(right, SOLO).getLocation());
		assertEquals(Step.MINE_FRAGMENTS, planner.plan(s.toBuilder().altarSecondsRemaining(50).build(), SOLO).getStep());
		Snapshot before = s.toBuilder().phase(GamePhase.COUNTDOWN).secondsToStart(8).unchargedCells(10).secondsSinceStart(-1).build();
		assertEquals(Step.PRE_TAKE_WEAK_CELL, planner.plan(before, SOLO).getStep());
	}

	@Test
	public void theCellIsPlacedBeforeTheStonesUnlessTheyPassSixtyPercent()
	{
		Snapshot s = recorded(10).elementalStones(59).chargedCell(CellTier.STRONG).guardiansActive(2).barriers(centre(CellTier.MEDIUM, 50)).build();
		assertEquals(Step.CELL_BARRIER_UPGRADE, planner.plan(s, SOLO).getStep());
		assertEquals(Step.POWER_UP, planner.plan(s.toBuilder().chargedCell(null).build(), SOLO).getStep());
		Snapshot crossing = ready(56).elementalStones(58).fragments(83).essence(17).chargedCell(CellTier.MEDIUM).freeSlots(40).build();
		assertEquals(Step.POWER_UP, planner.plan(crossing, SOLO).getStep());
	}

	@Test
	public void aMissingGuardianIsWorthATripWithoutEssence()
	{
		Snapshot s = recorded(33).fragments(153).freeSlots(62).guardiansActive(1).guardianTiers(ImmutableList.of(CellTier.OVERCHARGED))
			.activeElemental(Altar.EARTH).altarSecondsRemaining(18).build();
		assertEquals(Step.GO_TO_ALTAR, planner.plan(s, SOLO).getStep());
		Snapshot full = s.toBuilder().guardiansActive(2).guardianTiers(ImmutableList.of(CellTier.OVERCHARGED, CellTier.STRONG)).build();
		assertEquals(Step.CRAFT_ESSENCE, planner.plan(full, SOLO).getStep());
	}

	@Test
	public void aWeakAltarWillDoOnceTheDefenceIsGood()
	{
		Snapshot s = ready(33).fragments(95).essence(32).freeSlots(0).activeElemental(Altar.AIR).altarSecondsRemaining(12).build();
		assertEquals(Step.GO_TO_ALTAR, planner.plan(s, SOLO).getStep());
		Snapshot thin = s.toBuilder().barriers(centre(CellTier.MEDIUM, 50)).build();
		assertNotEquals(Step.GO_TO_ALTAR, planner.plan(thin, SOLO).getStep());
	}

	@Test
	public void aStrongCellMakesTheGuardianWithoutWaitingForAnOverchargedAltar()
	{
		// It was "Wait 6s by the essence pile", in case fire opened.
		Snapshot s = game().chargedCell(CellTier.STRONG).guardiansActive(1).guardianTiers(ImmutableList.of(CellTier.WEAK))
			.barriers(centre(CellTier.WEAK, 50)).activeElemental(Altar.EARTH).altarSecondsRemaining(6).build();
		Instruction now = planner.plan(s, SOLO);
		assertEquals(Step.CELL_GUARDIAN, now.getStep());
		assertTrue(now.getHeadline().startsWith("Make"));
		// Open already, it is fetched, and the cell in hand goes on the barrier.
		Snapshot fire = s.toBuilder().activeElemental(Altar.FIRE).altarSecondsRemaining(19).build();
		assertEquals(Step.CELL_BARRIER_UPGRADE, planner.plan(fire, SOLO).getStep());
		assertEquals(Step.CELL_GUARDIAN, planner.plan(fire.toBuilder().lastStep(Step.CELL_GUARDIAN).build(), SOLO).getStep());
	}

	@Test
	public void thePouchesAreRepairedAsSoonAsTheRiftHasClosed()
	{
		// Recorded: closed at 12:01, and "Repair your pouches" came with the altars shut, 32 s later.
		Snapshot s = game().phase(GamePhase.CLOSING).power(0).guardiansActive(0).pouchesWearing(ImmutableList.of("colossal")).lunarSpellbook(true).contactRunes(true).build();
		assertNotEquals(Step.PRE_REPAIR_POUCHES, planner.plan(s, SOLO).getStep());
		assertEquals(Step.PRE_REPAIR_POUCHES, planner.plan(s.toBuilder().pointsCredited(true).build(), SOLO).getStep());
	}

	@Test
	public void noPearlIsSpentOnWhatTheSpellHasRepaired()
	{
		// The Dark Mage had just repaired them, and it was "Right-click Apprentice Cordelia" for the one pearl in the bag.
		Snapshot s = game().phase(GamePhase.WAITING).power(0).guardiansActive(0).anyPortalThisGame(false).altarVisitedThisGame(false).freeSlots(20)
			.pouches(ImmutableList.of(new PouchState(PouchType.COLOSSAL, 0, 16, false))).abyssalPearl(true).abyssalPearls(1).build();
		assertEquals(Step.PRE_REPAIR_POUCHES, planner.plan(s, SOLO).getStep());
		assertNotEquals(Step.PRE_REPAIR_POUCHES, planner.plan(s.toBuilder().lunarSpellbook(true).contactRunes(true).build(), SOLO).getStep());
	}

	@Test
	public void nobodyIsSentOutForWhatIsInTheBag()
	{
		// A lost game, with the rifts still open: no repair yet, and "Go out for an abyssal pearl" with one in hand.
		Snapshot lost = game().phase(GamePhase.CLOSING).gameLost(true).power(0).guardiansActive(0).pouchesWearing(ImmutableList.of("colossal"))
			.pouches(ImmutableList.of(new PouchState(PouchType.COLOSSAL, 0, 16, false))).build();
		assertEquals(Step.PRE_FETCH_PEARL, planner.plan(lost, SOLO).getStep());
		assertNotEquals(Step.PRE_FETCH_PEARL, planner.plan(lost.toBuilder().abyssalPearl(true).abyssalPearls(3).build(), SOLO).getStep());
		assertEquals(Step.PRE_REPAIR_POUCHES, planner.plan(lost.toBuilder().lunarSpellbook(true).contactRunes(true).build(), SOLO).getStep());
		// Out just as the start is announced, the trip is still made.
		Snapshot out = lost.toBuilder().location(Location.LOBBY).phase(GamePhase.COUNTDOWN).secondsToStart(28).build();
		assertNotEquals(Step.PRE_FETCH_PEARL, planner.plan(out, SOLO).getStep());
		assertEquals(Step.PRE_FETCH_PEARL, planner.plan(out.toBuilder().lastStep(Step.PRE_FETCH_PEARL).build(), SOLO).getStep());
	}

	@Test
	public void aFullBagIsToldToMakeRoomForACell()
	{
		Snapshot s = game().phase(GamePhase.WAITING).power(0).guardiansActive(0).anyPortalThisGame(false).altarVisitedThisGame(false).weakCellTablePresent(true)
			.freeSlots(0).essence(20).unchargedCells(10).build();
		Instruction weak = planner.plan(s, SOLO);
		assertEquals(Step.PRE_TAKE_WEAK_CELL, weak.getStep());
		assertEquals("Make room for it first: essence you have now is gone when the game starts", weak.getDetail());
		Instruction cells = planner.plan(s.toBuilder().essence(0).unchargedCells(0).build(), SOLO);
		assertEquals(Step.PRE_TAKE_CELLS, cells.getStep());
		assertEquals("Make room for it first", cells.getDetail());
		assertEquals("", planner.plan(s.toBuilder().freeSlots(3).build(), SOLO).getDetail());
	}

	@Test
	public void roomIsMadeForTheChiselFirst()
	{
		Snapshot s = game().phase(GamePhase.COUNTDOWN).secondsToStart(25).power(0).guardiansActive(0).anyPortalThisGame(false).altarVisitedThisGame(false)
			.weakCellTablePresent(true).chisel(false).freeSlots(0).unchargedCells(10).build();
		assertEquals(Step.TAKE_CHISEL, planner.plan(s, SOLO).getStep());
		PlannerSettings deposits = SOLO.toBuilder().depositRunes(true).build();
		assertEquals(Step.DEPOSIT_RUNES, planner.plan(s.toBuilder().depositableRunes(2).build(), deposits).getStep());
		assertNotEquals(Step.TAKE_CHISEL, planner.plan(s.toBuilder().chargedCell(CellTier.WEAK).lastStep(Step.TAKE_CHISEL).build(), SOLO).getStep());
		assertEquals(Step.TAKE_CHISEL, planner.plan(s.toBuilder().chargedCell(CellTier.WEAK).freeSlots(1).build(), SOLO).getStep());
		// A cell with nowhere to go makes no room.
		assertEquals(Step.TAKE_CHISEL, planner.plan(s.toBuilder().chargedCell(CellTier.WEAK).barriers(ImmutableList.of(new BarrierState(CENTRE, CellTier.WEAK, 60)))
			.emptyTiles(ImmutableList.of()).build(), SOLO).getStep());
	}

	@Test
	public void noRunIsNamedThatTheStonesMakeTooLate()
	{
		// Recorded, 11:01 and 8:23: from the workbench with 13 s left of fire, "Recharge the barrier, power up, then run to the fire altar", by turns
		// with the cell alone. Fire closed as he got there.
		Snapshot s = ready(44).freeSlots(0).essence(10).fragments(30).chargedCell(CellTier.OVERCHARGED).unchargedCells(5).barriers(centre(CellTier.OVERCHARGED, 50))
			.activeElemental(Altar.FIRE).altarSecondsRemaining(13).secondsSinceStart(500).elementalStones(39).barrierTicks(ImmutableMap.of(CENTRE, 22))
			.guardianTravelTicks(ImmutableMap.of(Altar.FIRE, 24)).build();
		assertFalse(planner.plan(s, SOLO).getHeadline().contains("then run to"));
		// In time from there, and all the way.
		for (int gone = 0; gone <= 7; gone++)
		{
			Instruction next = planner.plan(s.toBuilder().altarSecondsRemaining(16 - gone).barrierTicks(ImmutableMap.of(CENTRE, 22 - 3 * gone))
				.lastStep(gone == 0 ? null : Step.CELL_BARRIER_RECHARGE).build(), SOLO);
			assertEquals("" + gone, "Recharge the barrier, power up, then run to the fire altar", next.getHeadline());
		}
	}

	@Test
	public void whatFollowsIsShownAsTheNextStep()
	{
		Snapshot s = ready(44).freeSlots(10).fragments(20).chargedCell(CellTier.STRONG).unchargedCells(5).barriers(centre(CellTier.OVERCHARGED, 30))
			.activeElemental(Altar.FIRE).altarSecondsRemaining(18).secondsSinceStart(400).build();
		Instruction both = planner.plan(s, SOLO);
		assertEquals("Recharge the barrier, then run to the fire altar", both.getHeadline());
		Instruction first = Planner.oneAtATime(both);
		assertEquals("Recharge the barrier", first.getHeadline());
		assertEquals(both.getLocation(), first.getLocation());
		assertEquals(Urgency.HIGH, first.getUrgency());
		assertTrue(first.getDetail(), first.getDetail().contains("You can carry only one charged cell") && !first.getDetail().contains("there"));
		assertEquals("Run to the fire altar for an overcharged cell", both.getThen().getHeadline());
		assertEquals(Target.ALTAR_PORTAL, both.getThen().getTarget());
		// With stones The Great Guardian comes between the two.
		both = planner.plan(s.toBuilder().elementalStones(5).build(), SOLO);
		assertEquals("Recharge the barrier, power up, then run to the fire altar", both.getHeadline());
		assertEquals("Recharge the barrier", Planner.oneAtATime(both).getHeadline());
		assertEquals("Power up, then run to the fire altar for an overcharged cell", both.getThen().getHeadline());
		assertEquals(Target.GREAT_GUARDIAN, both.getThen().getTarget());
		// The cell placed.
		both = planner.plan(s.toBuilder().elementalStones(5).chargedCell(null).barriers(centre(CellTier.OVERCHARGED, 60)).lastStep(Step.CELL_BARRIER_RECHARGE).build(), SOLO);
		assertEquals("Power up, then run to the fire altar", both.getHeadline());
		assertEquals("Power up the Great Guardian", Planner.oneAtATime(both).getHeadline());
		assertEquals("Run to the fire altar for an overcharged cell", both.getThen().getHeadline());
		// Nothing to take apart.
		Instruction alone = planner.plan(loaded().build(), SOLO);
		assertEquals(alone, Planner.oneAtATime(alone));
	}

	@Test
	public void anOverchargedAltarAndAFallenGuardianAreUrgent()
	{
		Snapshot run = loaded().altarSecondsRemaining(15).build();
		Instruction fire = planner.plan(run, SOLO);
		assertEquals(Step.GO_TO_ALTAR, fire.getStep());
		assertEquals(Urgency.HIGH, fire.getUrgency());
		// Not for its cell with one in hand, nor an altar with a lesser cell, nor in a mass game.
		Instruction lesser = planner.plan(run.toBuilder().activeElemental(Altar.EARTH).build(), SOLO);
		assertEquals(Altar.EARTH, lesser.getAltar());
		assertEquals(Urgency.NORMAL, lesser.getUrgency());
		assertEquals(Urgency.NORMAL, planner.plan(run, MASS).getUrgency());

		Snapshot first = game().chargedCell(CellTier.STRONG).guardiansActive(1).guardianTiers(ImmutableList.of(CellTier.WEAK)).barriers(centre(CellTier.STRONG, 80))
			.activeElemental(Altar.EARTH).altarSecondsRemaining(15).build();
		assertEquals(Step.CELL_GUARDIAN, planner.plan(first, SOLO).getStep());
		assertEquals(Urgency.NORMAL, planner.plan(first, SOLO).getUrgency());
		assertEquals(Urgency.HIGH, planner.plan(first.toBuilder().guardianFallen(true).build(), SOLO).getUrgency());
	}

	@Test
	public void nobodyIsTurnedRoundAtTheEssencePile()
	{
		// Recorded, 11:55: two seconds from the pile fire opened, and it was "Recharge the overcharged barrier".
		Snapshot s = ready(78).chargedCell(CellTier.STRONG).guardiansActive(1).guardianTiers(ImmutableList.of(CellTier.STRONG)).elementalStones(17).fragments(26)
			.barriers(ImmutableList.of(new BarrierState(CENTRE, CellTier.OVERCHARGED, 36, 31))).activeElemental(Altar.FIRE).altarSecondsRemaining(18)
			.secondsSinceStart(715).build();
		assertEquals(Step.CELL_BARRIER_RECHARGE, planner.plan(s, SOLO).getStep());
		assertEquals(Step.CELL_GUARDIAN, planner.plan(s.toBuilder().lastStep(Step.CELL_GUARDIAN).build(), SOLO).getStep());
	}

	@Test
	public void stonesHandedInOnTheWayDoNotTurnTheRunIntoAPortal()
	{
		// Recorded, 12:01: "Power up, then run to the fire altar" took the power from 75 to 81%, and it was "Enter the portal".
		Snapshot s = ready(81).guardianTiers(ImmutableList.of(CellTier.STRONG, CellTier.STRONG)).fragments(26).unchargedCells(4)
			.barriers(centre(CellTier.OVERCHARGED, 24)).activeElemental(Altar.FIRE).altarSecondsRemaining(12).guardianTravelTicks(ImmutableMap.of(Altar.FIRE, 18))
			.portalOpen(true).portalSecondsRemaining(16).secondsSinceStart(721).build();
		for (Step last : new Step[]{Step.POWER_UP, Step.GO_TO_ALTAR})
		{
			Instruction next = planner.plan(s.toBuilder().lastStep(last).build(), SOLO);
			assertEquals(Step.GO_TO_ALTAR, next.getStep());
			assertEquals(Altar.FIRE, next.getAltar());
		}
		// Nobody is sent there from elsewhere: nearly won, the portal comes first.
		assertEquals(Step.ENTER_PORTAL, planner.plan(s.toBuilder().lastStep(Step.DEPOSIT_RUNES).build(), SOLO).getStep());
	}

	@Test
	public void aTripForACellGoesOnWhileTheAltarIsOpen()
	{
		Snapshot s = game().essence(12).fragments(74).freeSlots(18).activeElemental(Altar.EARTH).altarSecondsRemaining(19)
			.guardianTiers(ImmutableList.of(CellTier.WEAK, CellTier.OVERCHARGED)).barriers(centre(CellTier.MEDIUM, 50)).build();
		assertEquals(Step.GO_TO_ALTAR, planner.plan(s, SOLO).getStep());
		Snapshot late = s.toBuilder().altarSecondsRemaining(2).build();
		assertEquals(Step.CRAFT_ESSENCE, planner.plan(late, SOLO).getStep());
		assertEquals(Step.GO_TO_ALTAR, planner.plan(late.toBuilder().lastStep(Step.GO_TO_ALTAR).build(), SOLO).getStep());
	}

	// 41 Runecraft with a small and a medium pouch: 32 essence a load, 263 stones a game.
	private static Snapshot.SnapshotBuilder recorded(int percent)
	{
		return game().maxPower(263).power(percent * 263 / 100 + 1).runecraftLevel(41).weakCellTablePresent(true)
			.emptyTiles(ImmutableList.of(LEFT)).freeSlots(32).unchargedCells(5)
			.barriers(ImmutableList.of(new BarrierState(CENTRE, CellTier.STRONG, 60), new BarrierState(RIGHT, CellTier.WEAK, -1)))
			.guardianTiers(ImmutableList.of(CellTier.OVERCHARGED, CellTier.STRONG));
	}

	private static Snapshot.SnapshotBuilder ready(int percent)
	{
		return recorded(percent).guardianTiers(ImmutableList.of(CellTier.OVERCHARGED, CellTier.OVERCHARGED));
	}

	@Test
	public void theFragmentsToFinishAreMinedBeforeSixtyPercent()
	{
		Snapshot s = ready(59).fragments(51).build();
		Instruction next = planner.plan(s, SOLO);
		assertEquals(Step.MINE_FRAGMENTS, next.getStep());
		assertTrue(next.getDetail().contains("to finish the game"));
		assertEquals(Step.CRAFT_ESSENCE, planner.plan(s.toBuilder().fragments(110).build(), SOLO).getStep());
		assertEquals(Step.CRAFT_ESSENCE, planner.plan(recorded(35).fragments(51).build(), SOLO).getStep());
		assertEquals(Step.MINE_FRAGMENTS, planner.plan(ready(59).fragments(19).elementalStones(32).build(), SOLO).getStep());
	}

	@Test
	public void theRightBarrierIsBuiltBeforeSixtyPercent()
	{
		Snapshot s = ready(59).fragments(110).emptyTiles(ImmutableList.of(LEFT, RIGHT)).barriers(centre(CellTier.STRONG, 50)).build();
		assertEquals(Step.PRE_TAKE_WEAK_CELL, planner.plan(s, SOLO).getStep());
		Instruction build = planner.plan(s.toBuilder().chargedCell(CellTier.WEAK).build(), SOLO);
		assertEquals(Step.CELL_BARRIER_BUILD, build.getStep());
		assertEquals(RIGHT, build.getLocation());
	}

	@Test
	public void aLostCentreBarrierIsRebuiltBeforeAnythingElse()
	{
		Snapshot broken = recorded(84).fragments(4).barriers(ImmutableList.of()).brokenTiles(ImmutableList.of(CENTRE))
			.portalOpen(true).portalSecondsRemaining(20).elementalStones(3).build();
		assertEquals(Step.MINE_FRAGMENTS_FOR_REPAIR, planner.plan(broken, SOLO).getStep());
		assertEquals(Step.REPAIR_TILE, planner.plan(broken.toBuilder().fragments(12).build(), SOLO).getStep());
		Snapshot repaired = broken.toBuilder().fragments(0).brokenTiles(ImmutableList.of()).emptyTiles(ImmutableList.of(LEFT, CENTRE)).build();
		assertEquals(Step.PRE_TAKE_WEAK_CELL, planner.plan(repaired, SOLO).getStep());
		assertEquals(CENTRE, planner.plan(repaired.toBuilder().chargedCell(CellTier.WEAK).build(), SOLO).getLocation());
		assertEquals(Step.POWER_UP, planner.plan(broken.toBuilder().elementalStones(60).build(), SOLO).getStep());
	}

	@Test
	public void aGoodCellIsNotSpentOnANewWeakBarrier()
	{
		Snapshot s = recorded(82).chargedCell(CellTier.OVERCHARGED).guardiansActive(0).guardianTiers(ImmutableList.of())
			.barriers(ImmutableList.of()).emptyTiles(ImmutableList.of(LEFT, CENTRE)).fragments(20).build();
		assertEquals(Step.CELL_GUARDIAN, planner.plan(s, SOLO).getStep());
		assertEquals(Step.PRE_TAKE_WEAK_CELL, planner.plan(s.toBuilder().chargedCell(null).guardiansActive(1).build(), SOLO).getStep());
		Snapshot broken = s.toBuilder().emptyTiles(ImmutableList.of(LEFT)).brokenTiles(ImmutableList.of(CENTRE)).build();
		assertEquals(Step.CELL_GUARDIAN, planner.plan(broken, SOLO).getStep());
		assertEquals(Step.REPAIR_TILE, planner.plan(broken.toBuilder().chargedCell(CellTier.MEDIUM).build(), SOLO).getStep());
	}

	@Test
	public void pastSixtyPercentWhatThereIsGoesToAnAltar()
	{
		Snapshot s = recorded(84).fragments(19).build();
		assertEquals(Step.CRAFT_ESSENCE, planner.plan(s, SOLO).getStep());
		Snapshot crafted = recorded(84).fragments(0).essence(19).freeSlots(13).activeElemental(Altar.AIR).altarSecondsRemaining(15).build();
		assertEquals(Step.GO_TO_ALTAR, planner.plan(crafted, SOLO).getStep());
	}

	@Test
	public void enoughToWinGoesAtOnceWithAWornDefence()
	{
		Snapshot s = recorded(95).fragments(40).essence(17).freeSlots(15).activeElemental(Altar.AIR).altarSecondsRemaining(15)
			.guardianHealth(30).lastStep(Step.CRAFT_ESSENCE).build();
		assertEquals(Step.GO_TO_ALTAR, planner.plan(s, SOLO).getStep());
	}

	@Test
	public void overchargedCellsAreWantedWhateverThePouches()
	{
		Snapshot s = recorded(40).fragments(60).essence(12).freeSlots(20).activeElemental(Altar.FIRE).altarSecondsRemaining(15).build();
		assertEquals(Step.GO_TO_ALTAR, planner.plan(s, SOLO).getStep());
		assertEquals(Step.GO_TO_ALTAR, planner.plan(s.toBuilder().freeSlots(50).fragments(120).build(), SOLO).getStep());
	}

	@Test
	public void weakAltarsAreWaitedOutUntilTheLastPush()
	{
		Snapshot s = loaded().activeElemental(Altar.AIR).altarSecondsRemaining(15).build();
		assertEquals(Step.WAIT_FOR_ALTAR, planner.plan(s, SOLO).getStep());
		assertEquals(Step.GO_TO_ALTAR, planner.plan(s.toBuilder().power(85).build(), SOLO).getStep());
	}

	@Test
	public void theNewBarrierGetsASecondWeakCell()
	{
		// Recorded: built at 38 to 40% of its health before the game, and down to 4% in the first portal.
		Snapshot s = game().phase(GamePhase.COUNTDOWN).secondsToStart(25).unchargedCells(10).anyPortalThisGame(false).altarVisitedThisGame(false)
			.weakCellTablePresent(true).freeSlots(20).guardiansActive(0).barriers(centre(CellTier.WEAK, 38)).emptyTiles(ImmutableList.of(LEFT, RIGHT)).build();
		Snapshot cell = s.toBuilder().chargedCell(CellTier.WEAK).build();
		Instruction second = planner.plan(cell, SOLO);
		assertEquals(Step.CELL_BARRIER_RECHARGE, second.getStep());
		assertEquals(CENTRE, second.getLocation());
		// Two on it are enough: the guardian is next.
		assertEquals(Step.PRE_BUILD_GUARDIAN, planner.plan(cell.toBuilder().barriers(centre(CellTier.WEAK, 60)).build(), SOLO).getStep());
		// It is worth the first seconds of a round as well, but not a game under way.
		Snapshot round = s.toBuilder().phase(GamePhase.ACTIVE).secondsToStart(-1).secondsSinceStart(5).altarSecondsRemaining(115).build();
		assertEquals(Step.PRE_TAKE_WEAK_CELL, planner.plan(round, SOLO).getStep());
		assertEquals(Step.CELL_BARRIER_RECHARGE, planner.plan(round.toBuilder().chargedCell(CellTier.WEAK).build(), SOLO).getStep());
		assertEquals(Step.MINE_FRAGMENTS, planner.plan(round.toBuilder().altarSecondsRemaining(50).build(), SOLO).getStep());
		PlannerSettings one = PlannerSettings.builder().strategy(Strategy.SOLO).secondWeakCell(false).build();
		assertEquals(Step.PRE_BUILD_GUARDIAN, planner.plan(cell, one).getStep());
	}

	@Test
	public void anOverchargedGuardianCarriesAWornBarrier()
	{
		// Recorded, 4:00: 10% power, 42 stones and a medium barrier at 44%, "Keep your stones, do not power up yet". The player handed them in and won.
		Snapshot s = game().maxPower(263).power(26).elementalStones(42).essence(0).fragments(105).freeSlots(0).chargedCell(CellTier.OVERCHARGED)
			.barriers(centre(CellTier.MEDIUM, 44)).guardiansActive(2).guardianTiers(ImmutableList.of(CellTier.OVERCHARGED, CellTier.WEAK)).guardianHealth(-1)
			.activeElemental(Altar.WATER).activeCatalytic(null).altarSecondsRemaining(18).secondsToNextPortal(60).secondsSinceStart(240).lastStep(Step.CRAFT_ESSENCE).build();
		assertEquals(Step.POWER_UP, planner.plan(s, SOLO).getStep());
		// Not with the barrier in danger, nor behind lesser guardians.
		assertNotEquals(Step.POWER_UP, planner.plan(s.toBuilder().barriers(centre(CellTier.MEDIUM, 25)).build(), SOLO).getStep());
		assertNotEquals(Step.POWER_UP, planner.plan(s.toBuilder().guardianTiers(ImmutableList.of(CellTier.STRONG, CellTier.WEAK)).build(), SOLO).getStep());
	}

	@Test
	public void theLastCellIsForItsEnergyAsSoonAsTheStonesAreIn()
	{
		// Recorded, 10:22: "Recharge the overcharged barrier" for a moment between the winning stones and "Use your cell on an empty tile".
		Snapshot s = game().maxPower(263).power(263).elementalStones(0).chargedCell(CellTier.WEAK).guardiansActive(1).guardianTiers(ImmutableList.of(CellTier.OVERCHARGED))
			.barriers(centre(CellTier.OVERCHARGED, 84)).emptyTiles(ImmutableList.of(LEFT)).lastStep(Step.POWER_UP).build();
		assertEquals("Use your cell on an empty tile", planner.plan(s, SOLO).getHeadline());
	}

	@Test
	public void anAltarThatClosesAsThePlayerArrivesIsNotRunTo()
	{
		// Recorded, 7:53: "Enter the air portal guardian" with 4 s left, 4 s away, and law three seconds later.
		Snapshot s = game().maxPower(263).power(168).essence(20).fragments(68).freeSlots(0).pouches(ImmutableList.of(new PouchState(PouchType.LARGE, 18, 18, false)))
			.activeElemental(Altar.AIR).activeCatalytic(null).altarSecondsRemaining(4).guardianTravelTicks(ImmutableMap.of(Altar.AIR, 13)).secondsToNextPortal(106)
			.guardianTiers(ImmutableList.of(CellTier.OVERCHARGED, CellTier.OVERCHARGED)).barriers(centre(CellTier.OVERCHARGED, 50)).lastStep(Step.CELL_BARRIER_UPGRADE).build();
		assertNotEquals(Step.GO_TO_ALTAR, planner.plan(s, SOLO).getStep());
		assertEquals(Step.GO_TO_ALTAR, planner.plan(s.toBuilder().altarSecondsRemaining(8).build(), SOLO).getStep());
		// On the way there the player is not turned round.
		assertEquals(Step.GO_TO_ALTAR, planner.plan(s.toBuilder().lastStep(Step.GO_TO_ALTAR).lastAltar(Altar.AIR).build(), SOLO).getStep());
	}

	@Test
	public void theCellIsPlacedOnTheWayToAnotherOverchargedOne()
	{
		// Recorded, 7:58: a load of 37 and an overcharged cell, fire open for 18 s, the barrier at 72%: "keep your cell". The player placed it first, and had both.
		Snapshot s = game().maxPower(263).power(146).essence(19).freeSlots(1).fragments(100).pouches(ImmutableList.of(new PouchState(PouchType.LARGE, 18, 18, false)))
			.chargedCell(CellTier.OVERCHARGED).unchargedCells(8).activeElemental(Altar.FIRE).activeCatalytic(null).altarSecondsRemaining(18).secondsToNextPortal(101)
			.guardianTiers(ImmutableList.of(CellTier.OVERCHARGED, CellTier.OVERCHARGED)).guardianHealth(80).barriers(centre(CellTier.OVERCHARGED, 72)).lastStep(Step.POWER_UP).build();
		Instruction place = planner.plan(s, SOLO);
		assertEquals(Step.CELL_BARRIER_RECHARGE, place.getStep());
		assertEquals("Recharge the barrier, then run to the fire altar", place.getHeadline());
		// Not without the time for both, nor for a barrier that is as good as new.
		assertEquals(Step.GO_TO_ALTAR, planner.plan(s.toBuilder().altarSecondsRemaining(10).build(), SOLO).getStep());
		assertEquals(Step.GO_TO_ALTAR, planner.plan(s.toBuilder().barriers(centre(CellTier.OVERCHARGED, 96)).build(), SOLO).getStep());
	}

	@Test
	public void theStonesGoInForAnOverchargedAltarPastSixty()
	{
		// Recorded, 7:25: out of the portal for the fire altar with 41 stones, and then "Keep your stones, do not power up yet - Mine the large guardian remains".
		Snapshot s = game().maxPower(263).power(148).elementalStones(41).essence(4).fragments(29).freeSlots(18).pouches(ImmutableList.of(new PouchState(PouchType.LARGE, 0, 18, false)))
			.chargedCell(null).unchargedCells(6).activeElemental(Altar.FIRE).activeCatalytic(null).altarSecondsRemaining(12).guardianTravelTicks(ImmutableMap.of(Altar.FIRE, 14))
			.guardianTiers(ImmutableList.of(CellTier.OVERCHARGED, CellTier.OVERCHARGED)).guardianHealth(70).barriers(centre(CellTier.STRONG, 72)).portalOpen(true)
			.portalSecondsRemaining(11).secondsToNextPortal(-1).secondsSinceStart(445).lastStep(Step.LEAVE_HUGE_REMAINS).build();
		assertEquals(Step.POWER_UP, planner.plan(s, SOLO).getStep());
		// Without one the fragments to finish come first, as before.
		assertNotEquals(Step.POWER_UP, planner.plan(s.toBuilder().activeElemental(Altar.AIR).portalOpen(false).portalSecondsRemaining(-1).secondsToNextPortal(100).build(), SOLO).getStep());
	}

	@Test
	public void theReasonToLeaveAnAltarEarlyIsTheOneThatHolds()
	{
		// Recorded, 3:46: "Your cell is needed", and outside "keep your cell for the next guardian".
		Snapshot s = game().location(Location.ALTAR_ROOM).altarRoom(Altar.EARTH).maxPower(263).power(26).essence(0).elementalStones(21).fragments(112).freeSlots(18)
			.pouches(ImmutableList.of(new PouchState(PouchType.COLOSSAL, 27, 27, false))).chargedCell(CellTier.OVERCHARGED).unchargedCells(6)
			.guardianTiers(ImmutableList.of(CellTier.OVERCHARGED, CellTier.WEAK)).guardianHealth(-1).barriers(centre(CellTier.MEDIUM, 50)).build();
		Instruction leave = planner.plan(s, SOLO);
		assertEquals("Leave through the portal now", leave.getHeadline());
		assertTrue(leave.getDetail(), leave.getDetail().startsWith("Your defences are not ready for more power"));
		Instruction needed = planner.plan(s.toBuilder().guardiansActive(1).guardianTiers(ImmutableList.of(CellTier.OVERCHARGED)).build(), SOLO);
		assertTrue(needed.getDetail(), needed.getDetail().startsWith("Your cell is needed"));
	}

	@Test
	public void theCentreBarrierIsBuiltBeforeTheFirstGuardian()
	{
		Snapshot s = game().phase(GamePhase.COUNTDOWN).secondsToStart(25).unchargedCells(10).chargedCell(CellTier.WEAK)
			.guardiansActive(0).barriers(ImmutableList.of()).emptyTiles(ImmutableList.of(LEFT, CENTRE, RIGHT)).build();
		assertEquals(CENTRE, planner.plan(s, SOLO).getLocation());
		Snapshot built = s.toBuilder().barriers(centre(CellTier.WEAK, -1)).emptyTiles(ImmutableList.of(LEFT, RIGHT)).build();
		assertEquals(Step.PRE_BUILD_GUARDIAN, planner.plan(built, SOLO).getStep());
		assertEquals(RIGHT, planner.plan(built.toBuilder().guardiansActive(1).build(), SOLO).getLocation());
	}

	@Test
	public void missingBarrierIsRebuiltBeforeAGuardian()
	{
		Snapshot s = game().chargedCell(CellTier.STRONG).guardiansActive(1)
			.barriers(ImmutableList.of()).emptyTiles(ImmutableList.of(LEFT, CENTRE, RIGHT)).build();
		Instruction next = planner.plan(s, SOLO);
		assertEquals(Step.CELL_BARRIER_BUILD, next.getStep());
		assertEquals(CENTRE, next.getLocation());
	}

	@Test
	public void soloKeepsPoweringTheGuardianOnceEnergyIsMaxed()
	{
		Snapshot s = loaded().elementalEnergy(700).catalyticEnergy(600).build();
		assertEquals(Step.GO_TO_ALTAR, planner.plan(s, SOLO).getStep());
		assertEquals(Step.IDLE_DEFEND, planner.plan(s, MASS).getStep());
		Snapshot oneCapped = loaded().elementalEnergy(1000).activeCatalytic(null).build();
		assertEquals(Step.GO_TO_ALTAR, planner.plan(oneCapped, SOLO).getStep());
	}

	@Test
	public void soloDoesNotWaitInsideThePortalForARiftOnlyItCanClose()
	{
		Snapshot s = game().freeSlots(20).portalOpen(true).portalSecondsRemaining(20).secondsToClose(30).power(92).build();
		Instruction next = planner.plan(s, SOLO);
		assertEquals(Step.ENTER_PORTAL, next.getStep());
		assertFalse(next.getHeadline().contains("wait inside"));
	}

	@Test
	public void theBarrierLeftWeakOnPurposeIsNotAnEmergency()
	{
		Snapshot s = game().power(65).chargedCell(CellTier.STRONG).guardiansActive(1)
			.barriers(ImmutableList.of(new BarrierState(CENTRE, CellTier.STRONG, -1), new BarrierState(RIGHT, CellTier.WEAK, 5)))
			.emptyTiles(ImmutableList.of(LEFT)).build();
		assertEquals(Step.CELL_GUARDIAN, planner.plan(s, SOLO).getStep());
	}

	@Test
	public void theLastStonesAreNotHeldForAGracePortal()
	{
		Snapshot s = game().power(95).elementalStones(10).secondsSinceLastPortal(50).freeSlots(15).build();
		assertEquals(Step.POWER_UP, planner.plan(s, SOLO).getStep());
	}

	@Test
	public void theLastFewEssenceAreNotWalkedBackToTheBenchFor()
	{
		// Recorded, 5:39: the stones turned in, 37 essence carried and water open for 18 s, but sent to the workbench for two more.
		Snapshot s = game().activeElemental(Altar.WATER).activeCatalytic(null).altarSecondsRemaining(18).power(42).essence(37).freeSlots(2).fragments(150)
			.barriers(ImmutableList.of(new BarrierState(CENTRE, CellTier.OVERCHARGED, 50))).guardianTiers(ImmutableList.of(CellTier.OVERCHARGED, CellTier.OVERCHARGED)).guardianHealth(43)
			.guardianTravelTicks(ImmutableMap.of(Altar.WATER, 20)).travelTicks(ImmutableMap.of(Target.WORKBENCH, 14, Target.GREAT_GUARDIAN, 2))
			.secondsToNextPortal(101).lastStep(Step.CRAFT_ESSENCE).lastTarget(Target.WORKBENCH).build();
		assertEquals(Step.GO_TO_ALTAR, planner.plan(s, SOLO).getStep());
		assertEquals(Step.GO_TO_ALTAR, planner.plan(s.toBuilder().lastStep(Step.POWER_UP).lastTarget(Target.GREAT_GUARDIAN).build(), SOLO).getStep());
		// At the bench they are finished.
		assertEquals(Step.CRAFT_ESSENCE, planner.plan(s.toBuilder().barriers(centre(CellTier.OVERCHARGED, 60)).travelTicks(ImmutableMap.of(Target.WORKBENCH, 1)).build(), SOLO).getStep());
	}

	@Test
	public void anOverchargedAltarIsLeftForWithACellTheBarrierNeeds()
	{
		// Recorded, 5:18: fire opened with 18 essence in the pouches, but the mining went on until 5 s before it closed.
		Snapshot s = game().location(Location.HUGE_REMAINS).portalOpen(true).portalSecondsRemaining(8).chargedCell(CellTier.OVERCHARGED).activeElemental(Altar.FIRE).activeCatalytic(null)
			.altarSecondsRemaining(19).power(26).essence(0).pouches(ImmutableList.of(new PouchState(PouchType.LARGE, 18, 18, false))).freeSlots(19).fragments(150)
			.barriers(ImmutableList.of(new BarrierState(CENTRE, CellTier.STRONG, 34))).guardianTiers(ImmutableList.of(CellTier.OVERCHARGED, CellTier.OVERCHARGED)).guardianHealth(76)
			.lastStep(Step.MINE_HUGE_REMAINS).build();
		Instruction leave = planner.plan(s, SOLO);
		assertEquals(Step.LEAVE_HUGE_REMAINS, leave.getStep());
		assertEquals("Leave for the fire altar", leave.getHeadline());
		// Too late for both, the barrier well, no load yet, or a lesser altar: the mining goes on.
		assertEquals(Step.MINE_HUGE_REMAINS, planner.plan(s.toBuilder().altarSecondsRemaining(15).build(), SOLO).getStep());
		assertEquals(Step.MINE_HUGE_REMAINS, planner.plan(s.toBuilder().barriers(ImmutableList.of(new BarrierState(CENTRE, CellTier.STRONG, 80))).build(), SOLO).getStep());
		assertEquals(Step.MINE_HUGE_REMAINS, planner.plan(s.toBuilder().pouches(ImmutableList.of(new PouchState(PouchType.LARGE, 0, 18, false))).build(), SOLO).getStep());
		assertEquals(Step.MINE_HUGE_REMAINS, planner.plan(s.toBuilder().activeElemental(Altar.WATER).build(), SOLO).getStep());
	}

	@Test
	public void theCellIsPlacedBeforeTheLastAltar()
	{
		// Recorded, 9:37: the winning load in hand and both guardians sound, but the cell was to be kept for the next one.
		Snapshot s = game().activeElemental(Altar.WATER).activeCatalytic(null).altarSecondsRemaining(18).power(89).essence(35).freeSlots(2).fragments(34)
			.chargedCell(CellTier.OVERCHARGED).barriers(ImmutableList.of(new BarrierState(CENTRE, CellTier.OVERCHARGED, 46)))
			.guardianTiers(ImmutableList.of(CellTier.OVERCHARGED, CellTier.OVERCHARGED)).guardianHealth(76).guardianTravelTicks(ImmutableMap.of(Altar.WATER, 20))
			.lastStep(Step.GO_TO_ALTAR).build();
		assertEquals(Step.CELL_BARRIER_RECHARGE, planner.plan(s, SOLO).getStep());
		assertEquals("For its energy - You get another cell at the altar", planner.plan(s, SOLO).getDetail());
		// Not when the altar would close meanwhile, a guardian is about to fall, or there is no cell left to charge.
		Snapshot sound = s.toBuilder().barriers(ImmutableList.of(new BarrierState(CENTRE, CellTier.OVERCHARGED, 70))).build();
		assertEquals(Step.CELL_BARRIER_RECHARGE, planner.plan(sound, SOLO).getStep());
		assertEquals(Step.GO_TO_ALTAR, planner.plan(sound.toBuilder().altarSecondsRemaining(8).build(), SOLO).getStep());
		// Recorded, 11:10, the barrier at 36%: that comes before an altar about to close.
		assertEquals(Step.CELL_BARRIER_RECHARGE, planner.plan(s.toBuilder().altarSecondsRemaining(5).barriers(ImmutableList.of(new BarrierState(CENTRE, CellTier.OVERCHARGED, 36))).build(), SOLO).getStep());
		assertEquals(Step.GO_TO_ALTAR, planner.plan(s.toBuilder().guardianHealth(20).build(), SOLO).getStep());
		assertEquals(Step.GO_TO_ALTAR, planner.plan(s.toBuilder().unchargedCells(0).build(), SOLO).getStep());
	}

	@Test
	public void theCellIsSwappedAtAnOverchargedAltarWhileTheBarrierIsWorn()
	{
		// Recorded, 9:58: fire open for 17 s, an overcharged cell in hand and the barrier at 36%, but sent to the workbench for a load.
		Snapshot s = game().activeElemental(Altar.FIRE).activeCatalytic(null).altarSecondsRemaining(17).power(62).fragments(100).freeSlots(20)
			.chargedCell(CellTier.OVERCHARGED).barriers(ImmutableList.of(new BarrierState(CENTRE, CellTier.OVERCHARGED, 36)))
			.guardianTiers(ImmutableList.of(CellTier.OVERCHARGED, CellTier.OVERCHARGED)).guardianHealth(76)
			.secondsToNextPortal(110).lastStep(Step.CRAFT_ESSENCE).lastTarget(Target.WORKBENCH).build();
		Instruction swap = planner.plan(s, SOLO);
		assertEquals(Step.CELL_BARRIER_RECHARGE, swap.getStep());
		assertEquals("Recharge the barrier, then run to the fire altar", swap.getHeadline());
		assertEquals(Step.CRAFT_ESSENCE, planner.plan(s.toBuilder().barriers(ImmutableList.of(new BarrierState(CENTRE, CellTier.OVERCHARGED, 65))).build(), SOLO).getStep());
		assertEquals(Step.CRAFT_ESSENCE, planner.plan(s.toBuilder().altarSecondsRemaining(9).build(), SOLO).getStep());
	}

	@Test
	public void aPortalIsLeftAloneWithoutAStrongGuardianAndAHalfStrongBarrier()
	{
		// Recorded, 5:10: in with a medium and a weak guardian and the strong barrier at 46%, out 30 s later with it at 16%, and lost.
		Snapshot s = game().secondsSinceStart(310).portalOpen(true).portalSecondsRemaining(17).power(18).fragments(136).freeSlots(22)
			.activeElemental(Altar.WATER).activeCatalytic(Altar.BODY).altarSecondsRemaining(8)
			.barriers(ImmutableList.of(new BarrierState(CENTRE, CellTier.STRONG, 46))).guardianTiers(ImmutableList.of(CellTier.MEDIUM, CellTier.WEAK)).guardianHealth(93).build();
		assertNotEquals(Step.ENTER_PORTAL, planner.plan(s, SOLO).getStep());
		assertEquals(Step.ENTER_PORTAL, planner.plan(s.toBuilder().barriers(ImmutableList.of(new BarrierState(CENTRE, CellTier.STRONG, 60))).build(), SOLO).getStep());
		assertEquals(Step.ENTER_PORTAL, planner.plan(s.toBuilder().guardianTiers(ImmutableList.of(CellTier.STRONG, CellTier.WEAK)).build(), SOLO).getStep());
	}

	@Test
	public void theRunToAnOverchargedAltarGoesOnPastEightyPercent()
	{
		// Recorded, 8:30: the cell placed "then run to the fire altar", and with the stones handed in on the way, 85%, "Collect uncharged cells".
		Snapshot s = game().activeElemental(Altar.FIRE).activeCatalytic(null).altarSecondsRemaining(7).power(85).fragments(30).freeSlots(12).unchargedCells(2)
			.barriers(centre(CellTier.OVERCHARGED, 52)).guardianTiers(ImmutableList.of(CellTier.OVERCHARGED, CellTier.OVERCHARGED)).guardianHealth(80)
			.guardianTravelTicks(ImmutableMap.of(Altar.FIRE, 10)).secondsToNextPortal(60).lastStep(Step.POWER_UP).build();
		assertEquals(Step.GO_TO_ALTAR, planner.plan(s, SOLO).getStep());
		assertEquals(Step.GO_TO_ALTAR, planner.plan(s.toBuilder().lastStep(Step.GO_TO_ALTAR).build(), SOLO).getStep());
		// Not begun from elsewhere for a spare, but for a guardian at 20%.
		Snapshot later = s.toBuilder().altarSecondsRemaining(17).lastStep(Step.CRAFT_ESSENCE).build();
		assertNotEquals(Step.GO_TO_ALTAR, planner.plan(later, SOLO).getStep());
		assertEquals(Step.GO_TO_ALTAR, planner.plan(later.toBuilder().guardianHealth(20).build(), SOLO).getStep());
	}

	@Test
	public void oneUnchargedCellIsEnoughForTheLastLoad()
	{
		Snapshot s = game().power(85).fragments(56).freeSlots(22).unchargedCells(1).chargedCell(CellTier.OVERCHARGED).activeElemental(Altar.AIR).activeCatalytic(null)
			.altarSecondsRemaining(11).barriers(centre(CellTier.OVERCHARGED, 70)).guardianTiers(ImmutableList.of(CellTier.OVERCHARGED, CellTier.OVERCHARGED)).guardianHealth(80).build();
		assertEquals(Step.CRAFT_ESSENCE, planner.plan(s, SOLO).getStep());
		assertEquals(Step.PRE_TAKE_CELLS, planner.plan(s.toBuilder().unchargedCells(0).build(), SOLO).getStep());
		assertEquals(Step.PRE_TAKE_CELLS, planner.plan(s.toBuilder().power(65).build(), SOLO).getStep());
	}

	@Test
	public void theWayIntoAPortalIsNotLeftForASecondGuardian()
	{
		// Simulated: into the portal, a weak cell, into the portal, as the altars changed on the way there.
		Snapshot s = recorded(9).guardiansActive(1).guardianTiers(ImmutableList.of(CellTier.OVERCHARGED)).barriers(centre(CellTier.MEDIUM, 48)).fragments(123)
			.secondsSinceStart(169).portalOpen(true).portalSecondsRemaining(16).activeElemental(Altar.AIR).activeCatalytic(null).altarSecondsRemaining(19).build();
		assertEquals(Step.PRE_TAKE_WEAK_CELL, planner.plan(s, SOLO).getStep());
		assertEquals(Step.ENTER_PORTAL, planner.plan(s.toBuilder().lastStep(Step.ENTER_PORTAL).build(), SOLO).getStep());
		// With none left there is nothing to mine for.
		assertNotEquals(Step.ENTER_PORTAL, planner.plan(s.toBuilder().lastStep(Step.ENTER_PORTAL).guardiansActive(0).guardianTiers(ImmutableList.of()).build(), SOLO).getStep());
	}

	@Test
	public void noRunIsNamedThatTheWinningLoadComesBefore()
	{
		// Recorded, 9:02: "Recharge the barrier, then run to the fire altar", and with the stones in "Craft your last load".
		Snapshot s = game().activeElemental(Altar.FIRE).activeCatalytic(null).altarSecondsRemaining(14).maxPower(263).power(212).elementalStones(38).fragments(57).freeSlots(20)
			.pouches(ImmutableList.of(new PouchState(PouchType.LARGE, 0, 18, false))).chargedCell(CellTier.STRONG).barriers(centre(CellTier.OVERCHARGED, 56))
			.guardianTiers(ImmutableList.of(CellTier.OVERCHARGED, CellTier.STRONG)).guardianHealth(63).secondsToNextPortal(37).lastStep(Step.LEAVE_ALTAR).build();
		Instruction place = planner.plan(s, SOLO);
		assertEquals(Step.CELL_BARRIER_RECHARGE, place.getStep());
		assertEquals("Recharge the overcharged barrier", place.getHeadline());
		// With more than a load to go the altar is named.
		assertEquals("Recharge the barrier, power up, then run to the fire altar", planner.plan(s.toBuilder().power(120).build(), SOLO).getHeadline());
	}

	@Test
	public void theRunForTheLastGuardiansCellGoesOnWithOneLoadLeft()
	{
		// Recorded, 9:13: the cell placed "then run to the fire altar", the stones in, 88%, guardians at 0% and 6%: "Craft your last load".
		Snapshot s = recorded(88).guardiansActive(1).guardianTiers(ImmutableList.of(CellTier.OVERCHARGED)).guardianHealth(6).barriers(centre(CellTier.OVERCHARGED, 78))
			.fragments(45).freeSlots(22).unchargedCells(9).pouches(ImmutableList.of(new PouchState(PouchType.LARGE, 0, 18, false))).activeElemental(Altar.FIRE)
			.activeCatalytic(null).altarSecondsRemaining(5).guardianTravelTicks(ImmutableMap.of(Altar.FIRE, 6)).lastStep(Step.POWER_UP).build();
		assertEquals(Step.GO_TO_ALTAR, planner.plan(s, SOLO).getStep());
		// With both sound, or from the workbench, the load that wins comes first.
		assertEquals(Step.CRAFT_ESSENCE, planner.plan(s.toBuilder().guardiansActive(2).guardianTiers(ImmutableList.of(CellTier.OVERCHARGED, CellTier.OVERCHARGED)).guardianHealth(70).build(), SOLO).getStep());
		assertEquals(Step.CRAFT_ESSENCE, planner.plan(s.toBuilder().lastStep(Step.CRAFT_ESSENCE).altarSecondsRemaining(17).build(), SOLO).getStep());
	}

	@Test
	public void theWorkbenchIsNotLeftWithStonesJustBeforeAPortal()
	{
		// Recorded, 4:48: at the workbench with 11 stones and 12 s to the portal, sent to the Great Guardian, and back to craft 8 s later.
		Snapshot s = recorded(26).guardianTiers(ImmutableList.of(CellTier.OVERCHARGED, CellTier.WEAK)).barriers(centre(CellTier.OVERCHARGED, 50)).fragments(151).freeSlots(20)
			.elementalStones(11).activeElemental(Altar.WATER).activeCatalytic(Altar.NATURE).altarSecondsRemaining(10).secondsToNextPortal(12).secondsSinceStart(288)
			.travelTicks(ImmutableMap.of(Target.GREAT_GUARDIAN, 14, Target.WORKBENCH, 2)).lastStep(Step.DEPOSIT_RUNES).lastTarget(Target.DEPOSIT_POOL).build();
		assertNotEquals(Step.POWER_UP, planner.plan(s, SOLO).getStep());
		assertNotEquals(Step.POWER_UP, planner.plan(s.toBuilder().lastStep(Step.CRAFT_ESSENCE).lastTarget(Target.WORKBENCH).secondsToNextPortal(9).build(), SOLO).getStep());
	}

	@Test
	public void theWaitForAGoodAltarIsSpentOnALoadWithFragmentsToSpare()
	{
		// Recorded, 4:07: 162 fragments, an overcharged cell in hand and air and nature open: "Mine nearby", and fire came 13 s later.
		Snapshot s = recorded(26).guardianTiers(ImmutableList.of(CellTier.STRONG, CellTier.WEAK)).barriers(centre(CellTier.STRONG, 50)).chargedCell(CellTier.OVERCHARGED)
			.fragments(162).freeSlots(22).activeElemental(Altar.AIR).activeCatalytic(null).altarSecondsRemaining(12).secondsToNextPortal(53).lastStep(Step.LEAVE_ALTAR).build();
		assertEquals(Step.CRAFT_ESSENCE, planner.plan(s, SOLO).getStep());
		// The load is finished with fewer, but not begun.
		assertEquals(Step.CRAFT_ESSENCE, planner.plan(s.toBuilder().fragments(120).lastStep(Step.CRAFT_ESSENCE).build(), SOLO).getStep());
		assertEquals(Step.MINE_FRAGMENTS, planner.plan(s.toBuilder().fragments(120).build(), SOLO).getStep());
	}

	@Test
	public void theBarrierIsLookedAtBeforeTheCellGoesToAGuardian()
	{
		// Recorded, 8:22: back with a second overcharged cell, one overcharged guardian, the strong barrier last seen at 30%, perhaps 22% by now. The
		// cell made a guardian, a load was begun, and 18 s later the barrier fell, and with it the game.
		Snapshot s = recorded(64).guardiansActive(1).guardianTiers(ImmutableList.of(CellTier.OVERCHARGED)).guardianHealth(95).chargedCell(CellTier.OVERCHARGED)
			.barriers(ImmutableList.of(new BarrierState(CENTRE, CellTier.STRONG, 30, 22))).fragments(94).freeSlots(20).lastStep(Step.LEAVE_ALTAR).build();
		Instruction look = planner.plan(s, SOLO);
		assertEquals(Step.CHECK_BARRIER, look.getStep());
		assertEquals(Target.CENTRE_WAIT, look.getTarget());
		assertTrue(look.getDetail().contains("Last seen at 30%, now perhaps 22%"));
		// Seen, it is saved below 40%, and else the guardian comes first.
		Snapshot seen = s.toBuilder().lastStep(Step.CHECK_BARRIER).build();
		assertEquals(Step.CELL_BARRIER_UPGRADE, planner.plan(seen.toBuilder().barriers(centre(CellTier.STRONG, 22)).build(), SOLO).getStep());
		assertEquals(Step.CELL_GUARDIAN, planner.plan(seen.toBuilder().barriers(centre(CellTier.STRONG, 48)).build(), SOLO).getStep());
		// Not once at the piles, nor with a weak cell.
		assertEquals(Step.CELL_GUARDIAN, planner.plan(s.toBuilder().lastStep(Step.CELL_GUARDIAN).barriers(ImmutableList.of(new BarrierState(CENTRE, CellTier.STRONG, 48, 35))).build(), SOLO).getStep());
		assertNotEquals(Step.CHECK_BARRIER, planner.plan(s.toBuilder().chargedCell(CellTier.WEAK).build(), SOLO).getStep());
	}

	@Test
	public void aLowBarrierIsToppedUpWithWeakCells()
	{
		// Recorded, 8:33: both guardians overcharged, the strong barrier perhaps at 15%, no altar of use: "Craft essence at the workbench".
		Snapshot s = recorded(64).guardianTiers(ImmutableList.of(CellTier.OVERCHARGED, CellTier.OVERCHARGED)).guardianHealth(95).barriers(centre(CellTier.STRONG, 30))
			.fragments(90).freeSlots(20).activeElemental(Altar.AIR).activeCatalytic(Altar.DEATH).questLockedAltars(ImmutableSet.of(Altar.DEATH, Altar.BLOOD)).altarSecondsRemaining(10)
			.secondsToNextPortal(60).lastStep(Step.CRAFT_ESSENCE).build();
		Instruction take = planner.plan(s, SOLO);
		assertEquals(Step.PRE_TAKE_WEAK_CELL, take.getStep());
		assertTrue(take.getDetail().contains("For your barrier"));
		assertEquals(Step.CELL_BARRIER_RECHARGE, planner.plan(s.toBuilder().chargedCell(CellTier.WEAK).build(), SOLO).getStep());
		assertEquals(Step.CRAFT_ESSENCE, planner.plan(s.toBuilder().barriers(centre(CellTier.STRONG, 60)).build(), SOLO).getStep());
		// A better cell comes first, and from beside the table the weak one is taken along if there is time.
		Snapshot water = s.toBuilder().activeElemental(Altar.WATER).altarSecondsRemaining(18).guardianTravelTicks(ImmutableMap.of(Altar.WATER, 10)).travelTicks(ImmutableMap.of(Target.WEAK_CELL_TABLE, 5)).build();
		assertEquals("For your barrier, on the way to the water altar", planner.plan(water, SOLO).getDetail().replaceAll(".*(For your.*altar).*", "$1"));
		assertEquals(Step.GO_TO_ALTAR, planner.plan(water.toBuilder().altarSecondsRemaining(11).build(), SOLO).getStep());
		assertEquals(Step.GO_TO_ALTAR, planner.plan(water.toBuilder().travelTicks(ImmutableMap.of(Target.WEAK_CELL_TABLE, 25)).build(), SOLO).getStep());
	}

	@Test
	public void aMediumCellIsWorthTheTripForAWornBarrier()
	{
		Snapshot s = recorded(40).barriers(centre(CellTier.OVERCHARGED, 50)).guardianTiers(ImmutableList.of(CellTier.OVERCHARGED, CellTier.OVERCHARGED)).guardianHealth(80)
			.fragments(90).freeSlots(20).activeElemental(Altar.WATER).activeCatalytic(null).altarSecondsRemaining(18).secondsToNextPortal(80).lastStep(Step.CRAFT_ESSENCE).build();
		assertEquals(Step.GO_TO_ALTAR, planner.plan(s, SOLO).getStep());
		assertNotEquals(Step.GO_TO_ALTAR, planner.plan(s.toBuilder().barriers(centre(CellTier.OVERCHARGED, 60)).build(), SOLO).getStep());
	}

	@Test
	public void noMoreIsMinedThanWinsTheGame()
	{
		// Recorded, 12:49: 98%, 5 fragments, and "Mine the large guardian remains, 5 / 39 fragments" where three more won the game.
		Snapshot s = Snapshot.builder().location(Location.TEMPLE).phase(GamePhase.ACTIVE).anyPortalThisGame(true).altarVisitedThisGame(true)
			.secondsSinceStart(769).maxPower(263).power(258).secondsToNextPortal(100).secondsSinceLastPortal(40)
			.guardiansActive(2).unchargedCells(5).chisel(true).pickaxe(true).freeSlots(21).runecraftLevel(64).agilityLevel(59)
			.activeElemental(Altar.AIR).activeCatalytic(Altar.BLOOD).altarSecondsRemaining(4).fragments(5).barriers(centre(CellTier.OVERCHARGED, 74))
			.pouches(ImmutableList.of(new PouchState(PouchType.LARGE, 0, 18, false)))
			.travelTicks(ImmutableMap.of(Target.GUARDIAN_REMAINS, 12, Target.LARGE_REMAINS, 35, Target.WORKBENCH, 10))
			.returnTicks(ImmutableMap.of(Target.GUARDIAN_REMAINS, 7, Target.LARGE_REMAINS, 45)).lastStep(Step.POWER_UP).build();
		Instruction next = planner.plan(s, SOLO);
		assertEquals(Step.MINE_FRAGMENTS, next.getStep());
		assertEquals(Target.GUARDIAN_REMAINS, next.getTarget());
		assertEquals("5 / 8 fragments - Enough to win the game", next.getDetail());
		// Nothing in hand, and a little more to go.
		assertEquals("0 / 8 fragments - Enough to win the game", planner.plan(s.toBuilder().fragments(0).build(), SOLO).getDetail());
		assertEquals("5 / 16 fragments - Enough to win the game", planner.plan(s.toBuilder().power(250).build(), SOLO).getDetail());
		// Enough in hand is crafted, and earlier in the game a run is a full load.
		assertEquals("Craft your last load: it wins the game", planner.plan(s.toBuilder().fragments(8).build(), SOLO).getHeadline());
		assertEquals("5 / 39 fragments", planner.plan(s.toBuilder().power(180).build(), SOLO).getDetail());
	}

	@Test
	public void aCellIsNotKeptWhileTheBarrierWearsAwayOutOfSight()
	{
		// Recorded, 13:51 to 14:17: "keep your cell for the next guardian" and a load crafted, the barrier seen at 30% and at 14% when it was next.
		Snapshot s = ready(56).fragments(109).freeSlots(21).unchargedCells(6).chargedCell(CellTier.OVERCHARGED).guardianHealth(53).secondsSinceStart(831)
			.barriers(ImmutableList.of(new BarrierState(CENTRE, CellTier.OVERCHARGED, 30, 24))).activeElemental(Altar.EARTH).activeCatalytic(Altar.DEATH)
			.altarSecondsRemaining(18).secondsToNextPortal(30).lastStep(Step.DEPOSIT_RUNES).build();
		assertEquals(Step.CELL_BARRIER_RECHARGE, planner.plan(s, SOLO).getStep());
		Snapshot sound = s.toBuilder().barriers(ImmutableList.of(new BarrierState(CENTRE, CellTier.OVERCHARGED, 44, 40))).build();
		assertNotEquals(Step.CELL_BARRIER_RECHARGE, planner.plan(sound, SOLO).getStep());
		// Better than thought once in view, the cell is placed all the same.
		assertEquals(Step.CELL_BARRIER_RECHARGE, planner.plan(sound.toBuilder().lastStep(Step.CELL_BARRIER_RECHARGE).build(), SOLO).getStep());
	}

	@Test
	public void aPortalIsLeftAloneWithTheGuardiansAboutToFall()
	{
		// Recorded, 14:38: in with both guardians at 20% and the barrier down to some 28%, out with none of them and 18%, and lost.
		Snapshot s = ready(56).fragments(70).freeSlots(19).unchargedCells(5).chargedCell(CellTier.MEDIUM).guardianHealth(20).secondsSinceStart(878)
			.portalOpen(true).portalSecondsRemaining(12).secondsToNextPortal(-1).barriers(ImmutableList.of(new BarrierState(CENTRE, CellTier.OVERCHARGED, 34, 28)))
			.activeElemental(Altar.AIR).activeCatalytic(Altar.LAW).altarSecondsRemaining(15).lastStep(Step.LEAVE_ALTAR).build();
		assertNotEquals(Step.ENTER_PORTAL, planner.plan(s, SOLO).getStep());
		assertEquals(Step.ENTER_PORTAL, planner.plan(s.toBuilder().guardianHealth(60).build(), SOLO).getStep());
		assertEquals(Step.ENTER_PORTAL, planner.plan(s.toBuilder().barriers(ImmutableList.of(new BarrierState(CENTRE, CellTier.OVERCHARGED, 70, 64))).build(), SOLO).getStep());
	}

	@Test
	public void aGuardianThatFallsDoesNotCostTheFireAltar()
	{
		// Recorded, 4:44: on the way to the barrier with a strong cell and then to fire, a weak guardian fell: "Make a strong catalytic guardian", and fire closed.
		Snapshot s = recorded(26).fragments(109).freeSlots(2).essence(20).unchargedCells(8).chargedCell(CellTier.STRONG).guardiansActive(1)
			.guardianTiers(ImmutableList.of(CellTier.WEAK)).guardianHealth(100).secondsSinceStart(284).barriers(centre(CellTier.STRONG, 42))
			.activeElemental(Altar.FIRE).activeCatalytic(Altar.DEATH).altarSecondsRemaining(14).secondsToNextPortal(16).lastStep(Step.CELL_BARRIER_RECHARGE).build();
		assertEquals(Step.CELL_BARRIER_RECHARGE, planner.plan(s, SOLO).getStep());
		// With none left, or no such altar, the guardian comes first.
		assertEquals(Step.CELL_GUARDIAN, planner.plan(s.toBuilder().guardiansActive(0).guardianTiers(ImmutableList.of()).build(), SOLO).getStep());
		assertEquals(Step.CELL_GUARDIAN, planner.plan(s.toBuilder().activeElemental(Altar.WATER).build(), SOLO).getStep());
	}

	@Test
	public void nobodyIsSentToMineAsTheAltarsChange()
	{
		// Recorded, 2:14: an overcharged guardian made, "Mine here until the portal opens in ~20s", and a second later "Enter the cosmic portal guardian".
		Snapshot s = recorded(10).anyPortalThisGame(false).fragments(143).unchargedCells(9).secondsToNextPortal(20).activeElemental(Altar.AIR)
			.activeCatalytic(Altar.MIND).altarSecondsRemaining(1).barriers(centre(CellTier.WEAK, 60)).lastStep(Step.CELL_GUARDIAN).build();
		Instruction wait = planner.plan(s, SOLO);
		assertEquals("Wait here: the altars change in 1s", wait.getHeadline());
		assertEquals(Step.WAIT_FOR_ALTAR, wait.getStep());
		Snapshot waited = s.toBuilder().lastStep(Step.WAIT_FOR_ALTAR).build();
		assertEquals(Step.WAIT_FOR_ALTAR, planner.plan(waited, SOLO).getStep());
		Instruction cosmic = planner.plan(waited.toBuilder().activeCatalytic(Altar.COSMIC).altarSecondsRemaining(19).secondsToNextPortal(19).build(), SOLO);
		assertEquals(Altar.COSMIC, cosmic.getAltar());
		// Nothing worth a cell opened: mining after all, and no load begun this close to the portal.
		assertEquals("Mine here until the portal opens in ~19s",
			planner.plan(waited.toBuilder().altarSecondsRemaining(19).secondsToNextPortal(19).build(), SOLO).getHeadline());
		// Mining already goes on, and with no cell to charge there is nothing to wait for.
		assertEquals(Step.MINE_FRAGMENTS, planner.plan(s.toBuilder().lastStep(Step.MINE_FRAGMENTS).build(), SOLO).getStep());
		assertEquals(Step.PRE_TAKE_CELLS, planner.plan(s.toBuilder().unchargedCells(0).build(), SOLO).getStep());
	}

	@Test
	public void noLoadIsBegunRightBeforeAPortal()
	{
		// Recorded, 4:38: 22 fragments crafted from 16 s before a portal, which then had room for 14 essence only.
		Snapshot s = recorded(19).fragments(81).freeSlots(21).unchargedCells(6).chargedCell(CellTier.OVERCHARGED).guardianHealth(100).barriers(centre(CellTier.STRONG, 50)).secondsSinceStart(278)
			.activeElemental(Altar.WATER).activeCatalytic(Altar.DEATH).altarSecondsRemaining(17).secondsToNextPortal(16).build();
		Instruction next = planner.plan(s, SOLO);
		assertEquals(Step.MINE_FRAGMENTS, next.getStep());
		assertEquals("Mine here until the portal opens in ~16s", next.getHeadline());
		// One begun in time is finished.
		assertEquals(Step.CRAFT_ESSENCE, planner.plan(s.toBuilder().secondsToNextPortal(40).build(), SOLO).getStep());
		assertEquals(Step.CRAFT_ESSENCE, planner.plan(s.toBuilder().essence(9).freeSlots(12).lastStep(Step.CRAFT_ESSENCE).build(), SOLO).getStep());
	}

	@Test
	public void aMediumBarrierIsRaisedOnTheWayToAStrongAltar()
	{
		// Recorded, 3:20 to 4:00: a full load and an overcharged cell in hand, the medium barrier at 50%, and "Mine nearby" through earth and nature.
		Snapshot s = recorded(10).fragments(139).essence(20).freeSlots(0).unchargedCells(7).chargedCell(CellTier.OVERCHARGED).secondsSinceStart(200)
			.guardianTiers(ImmutableList.of(CellTier.STRONG, CellTier.WEAK)).guardianHealth(100).barriers(centre(CellTier.MEDIUM, 50))
			.activeElemental(Altar.EARTH).activeCatalytic(Altar.DEATH).questLockedAltars(ImmutableSet.of(Altar.DEATH, Altar.BLOOD))
			.altarSecondsRemaining(19).secondsToNextPortal(100).build();
		Instruction next = planner.plan(s, SOLO);
		assertEquals(Step.CELL_BARRIER_UPGRADE, next.getStep());
		assertEquals("Strengthen the barrier, then run to the earth altar", next.getHeadline());
		assertTrue(next.getDetail().startsWith("Strong cell there"));
		// Not for a lesser altar, nor for a barrier that is strong already, where only an overcharged one is waited for.
		assertNotEquals(Step.CELL_BARRIER_UPGRADE, planner.plan(s.toBuilder().activeElemental(Altar.WATER).build(), SOLO).getStep());
		Instruction wait = planner.plan(s.toBuilder().barriers(centre(CellTier.STRONG, 60)).build(), SOLO);
		assertNotEquals(Step.CELL_BARRIER_UPGRADE, wait.getStep());
		assertFalse(wait.getDetail(), wait.getDetail().contains("strong or overcharged"));
	}

	@Test
	public void aPortalThatOpensDoesNotCutTheRunToFireShort()
	{
		// Recorded, 7:10: "Recharge the barrier, then run to the fire altar", and three tiles from the barrier "Enter the portal". Both were done in time.
		Snapshot s = ready(60).fragments(108).freeSlots(22).unchargedCells(2).chargedCell(CellTier.OVERCHARGED).guardianHealth(26).secondsSinceStart(430)
			.guardianTiers(ImmutableList.of(CellTier.OVERCHARGED, CellTier.OVERCHARGED)).barriers(centre(CellTier.OVERCHARGED, 50))
			.activeElemental(Altar.FIRE).activeCatalytic(Altar.BLOOD).questLockedAltars(ImmutableSet.of(Altar.DEATH, Altar.BLOOD)).altarSecondsRemaining(7)
			.guardianTravelTicks(ImmutableMap.of(Altar.FIRE, 8)).portalOpen(true).portalSecondsRemaining(25).secondsToNextPortal(-1).lastStep(Step.CELL_BARRIER_RECHARGE).build();
		Instruction place = planner.plan(s, SOLO);
		assertEquals(Step.CELL_BARRIER_RECHARGE, place.getStep());
		assertEquals("Recharge the barrier, then run to the fire altar", place.getHeadline());
		Snapshot placed = s.toBuilder().chargedCell(null).barriers(centre(CellTier.OVERCHARGED, 74)).altarSecondsRemaining(6).build();
		assertEquals(Step.GO_TO_ALTAR, planner.plan(placed, SOLO).getStep());
		// Back with the next cell the portal is entered, and without such an altar at once.
		assertEquals(Step.ENTER_PORTAL, planner.plan(s.toBuilder().activeElemental(Altar.AIR).activeCatalytic(null).altarSecondsRemaining(11)
			.barriers(centre(CellTier.OVERCHARGED, 74)).portalSecondsRemaining(11).lastStep(Step.LEAVE_ALTAR).build(), SOLO).getStep());
		assertEquals(Step.ENTER_PORTAL, planner.plan(s.toBuilder().activeElemental(Altar.AIR).build(), SOLO).getStep());
	}

	@Test
	public void theWinningLoadIsFinishedWhenFireOpens()
	{
		// Recorded, 9:40: "Craft your last load: it wins the game", and half way, as fire opened, "Recharge the overcharged barrier".
		Snapshot s = game().maxPower(263).power(226).fragments(20).essence(20).freeSlots(2).unchargedCells(8).chargedCell(CellTier.OVERCHARGED)
			.pouches(ImmutableList.of(new PouchState(PouchType.COLOSSAL, 0, 16, false))).secondsSinceStart(580).guardianHealth(70)
			.guardianTiers(ImmutableList.of(CellTier.OVERCHARGED, CellTier.OVERCHARGED)).barriers(ImmutableList.of(new BarrierState(CENTRE, CellTier.OVERCHARGED, 48, 47)))
			.activeElemental(Altar.FIRE).activeCatalytic(Altar.NATURE).altarSecondsRemaining(17).portalOpen(true).portalSecondsRemaining(15).secondsToNextPortal(-1)
			.lastStep(Step.CRAFT_ESSENCE).build();
		Instruction next = planner.plan(s, SOLO);
		assertTrue(next.getHeadline(), next.getStep() == Step.CRAFT_ESSENCE || next.getStep() == Step.FILL_POUCHES);
	}

	@Test
	public void theWinningLoadIsFilledUpWhileTheDefenceIsSound()
	{
		// 20 power to go and 24 essence made, with room and fragments for more: the stones over it still give energy.
		Snapshot s = game().maxPower(263).power(243).fragments(30).essence(8).freeSlots(14).unchargedCells(8).chargedCell(CellTier.OVERCHARGED)
			.pouches(ImmutableList.of(new PouchState(PouchType.COLOSSAL, 16, 16, false))).secondsSinceStart(580).guardianHealth(70)
			.guardianTiers(ImmutableList.of(CellTier.OVERCHARGED, CellTier.OVERCHARGED)).barriers(centre(CellTier.OVERCHARGED, 60))
			.activeElemental(Altar.WATER).activeCatalytic(Altar.NATURE).altarSecondsRemaining(17).secondsToNextPortal(90).lastStep(Step.CRAFT_ESSENCE).build();
		Instruction next = planner.plan(s, SOLO);
		assertEquals(Step.CRAFT_ESSENCE, next.getStep());
		assertEquals("Fill up your last load", next.getHeadline());
		assertTrue(next.getDetail(), next.getDetail().startsWith("You have enough to win"));
		// Not with a guardian or the barrier worn, nor once away from the bench.
		assertNotEquals(Step.CRAFT_ESSENCE, planner.plan(s.toBuilder().guardianHealth(30).build(), SOLO).getStep());
		assertNotEquals(Step.CRAFT_ESSENCE, planner.plan(s.toBuilder().barriers(centre(CellTier.OVERCHARGED, 40)).build(), SOLO).getStep());
		assertNotEquals(Step.CRAFT_ESSENCE, planner.plan(s.toBuilder().barriers(centre(CellTier.MEDIUM, 80)).build(), SOLO).getStep());
		assertNotEquals(Step.CRAFT_ESSENCE, planner.plan(s.toBuilder().lastStep(Step.GO_TO_ALTAR).build(), SOLO).getStep());
		// Full, or out of fragments, it goes to the altar.
		assertEquals(Step.GO_TO_ALTAR, planner.plan(s.toBuilder().fragments(0).chargedCell(null).build(), SOLO).getStep());
	}

	@Test
	public void anAltarIsOnlyNamedWhenTheRunFollows()
	{
		// Recorded, 2:42: "Strengthen the barrier, then run to the earth altar", and with the cell placed "Enter the portal".
		Snapshot s = recorded(10).fragments(138).freeSlots(22).unchargedCells(8).chargedCell(CellTier.STRONG).secondsSinceStart(162)
			.guardianTiers(ImmutableList.of(CellTier.STRONG, CellTier.WEAK)).guardianHealth(100).barriers(centre(CellTier.WEAK, 60))
			.activeElemental(Altar.EARTH).activeCatalytic(null).altarSecondsRemaining(17).guardianTravelTicks(ImmutableMap.of(Altar.EARTH, 10))
			.portalOpen(true).portalSecondsRemaining(21).secondsToNextPortal(-1).build();
		assertEquals("Strengthen the weak barrier", planner.plan(s, SOLO).getHeadline());
		Snapshot shut = s.toBuilder().portalOpen(false).portalSecondsRemaining(-1).secondsToNextPortal(100).build();
		assertEquals("Strengthen the barrier, then run to the earth altar", planner.plan(shut, SOLO).getHeadline());
		// Recorded, 4:33: the nature altar named with 5 s left and stones to hand in first.
		Snapshot late = shut.toBuilder().altarSecondsRemaining(8).elementalStones(5).lastStep(Step.CELL_BARRIER_UPGRADE).build();
		assertEquals("Strengthen the weak barrier", planner.plan(late, SOLO).getHeadline());
	}

	@Test
	public void noEssenceIsDroppedAsTheAltarsChange()
	{
		// Recorded, 3:17: "Drop one essence for a weak cell" 2 s before the earth altar opened.
		Snapshot s = recorded(10).fragments(138).essence(20).freeSlots(0).unchargedCells(8).guardiansActive(1).secondsSinceStart(197)
			.guardianTiers(ImmutableList.of(CellTier.STRONG)).guardianHealth(100).barriers(centre(CellTier.MEDIUM, 45))
			.activeElemental(Altar.WATER).activeCatalytic(null).altarSecondsRemaining(2).secondsToNextPortal(99).build();
		assertNotEquals(Step.DROP_ESSENCE, planner.plan(s, SOLO).getStep());
		assertNotEquals(Step.DROP_ESSENCE, planner.plan(s.toBuilder().lastStep(Step.DROP_ESSENCE).build(), SOLO).getStep());
		Snapshot later = s.toBuilder().activeElemental(Altar.AIR).altarSecondsRemaining(15).build();
		assertEquals(Step.DROP_ESSENCE, planner.plan(later, SOLO).getStep());
		// Nor with the barrier at half its health and the strong guardian sound, as it was then.
		Snapshot sound = later.toBuilder().barriers(centre(CellTier.MEDIUM, 50)).build();
		assertNotEquals(Step.DROP_ESSENCE, planner.plan(sound, SOLO).getStep());
		assertEquals(Step.DROP_ESSENCE, planner.plan(sound.toBuilder().guardianHealth(40).build(), SOLO).getStep());
	}

	@Test
	public void aLoadBegunIsFinishedBeforeATalismanIsUsed()
	{
		// Recorded, 8:56: half way through a load "Recharge the barrier, then run to the fire altar", which the talisman kept open.
		Snapshot s = game().maxPower(263).power(176).fragments(30).essence(20).freeSlots(1).unchargedCells(8).chargedCell(CellTier.OVERCHARGED)
			.pouches(ImmutableList.of(new PouchState(PouchType.COLOSSAL, 0, 16, false))).secondsSinceStart(536).guardianHealth(53)
			.guardianTiers(ImmutableList.of(CellTier.OVERCHARGED, CellTier.OVERCHARGED)).barriers(centre(CellTier.OVERCHARGED, 72))
			.activeElemental(Altar.AIR).activeCatalytic(Altar.BODY).altarSecondsRemaining(18).talismans(ImmutableSet.of(Altar.FIRE)).secondsToNextPortal(43)
			.lastStep(Step.CRAFT_ESSENCE).build();
		Step next = planner.plan(s, SOLO).getStep();
		assertTrue(next.name(), next == Step.CRAFT_ESSENCE || next == Step.FILL_POUCHES);
		Instruction full = planner.plan(s.toBuilder().fragments(14).essence(20).freeSlots(0)
			.pouches(ImmutableList.of(new PouchState(PouchType.COLOSSAL, 16, 16, false))).build(), SOLO);
		assertEquals("Recharge the barrier, then run to the fire altar", full.getHeadline());
	}

	@Test
	public void theRunesBeforeAPortalAreDepositedInOneGo()
	{
		// "Mine nearby" and "Deposit your runes" every other tick, from 32 to 24 s before the portal.
		PlannerSettings c = SOLO.toBuilder().depositRunes(true).build();
		Instruction last = null;
		boolean deposited = false;
		for (int eta = 36; eta >= 20; eta--)
		{
			Snapshot s = ready(36).fragments(0).essence(0).freeSlots(20).depositableRunes(2).unchargedCells(8).activeElemental(Altar.AIR).activeCatalytic(Altar.MIND).altarSecondsRemaining(14)
				.anyPortalThisGame(true).altarVisitedThisGame(true).secondsToNextPortal(eta).barriers(centre(CellTier.OVERCHARGED, 95)).build();
			s = last == null ? s : s.toBuilder().lastStep(last.getStep()).lastTarget(last.getTarget()).lastAltar(last.getAltar()).build();
			last = planner.plan(s, c);
			assertTrue(eta + ": " + last.getHeadline(), !deposited || last.getStep() == Step.DEPOSIT_RUNES);
			deposited |= last.getStep() == Step.DEPOSIT_RUNES;
		}
		assertTrue(deposited);
	}
}
