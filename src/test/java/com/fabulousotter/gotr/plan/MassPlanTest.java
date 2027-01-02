package com.fabulousotter.gotr.plan;

import com.fabulousotter.gotr.model.Altar;
import com.fabulousotter.gotr.state.BarrierState;
import com.fabulousotter.gotr.state.GamePhase;
import com.fabulousotter.gotr.model.CellTier;
import com.fabulousotter.gotr.state.Location;
import com.fabulousotter.gotr.state.PouchState;
import com.fabulousotter.gotr.model.PouchType;
import com.fabulousotter.gotr.state.Snapshot;
import com.google.common.collect.ImmutableList;
import com.google.common.collect.ImmutableMap;
import com.google.common.collect.ImmutableSet;
import java.util.Set;
import net.runelite.api.coords.WorldPoint;
import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotEquals;
import static org.junit.Assert.assertTrue;
import org.junit.Test;

/** Most of these moments come from recorded Mass games; the times are the game clock. */
public class MassPlanTest
{
	private static final PlannerSettings MASS = PlannerSettings.builder().strategy(Strategy.MASS).build();
	private final Planner planner = new Planner();

	private static Snapshot.SnapshotBuilder game()
	{
		return Snapshot.builder().location(Location.TEMPLE).phase(GamePhase.ACTIVE).anyPortalThisGame(true).altarVisitedThisGame(true)
			.maxPower(1000).power(460).secondsToClose(240).guardiansActive(10).unchargedCells(7).chisel(true).pickaxe(true).freeSlots(20).runecraftLevel(54)
			.activeElemental(Altar.FIRE).activeCatalytic(Altar.NATURE).altarSecondsRemaining(14)
			.pouches(ImmutableList.of(new PouchState(PouchType.LARGE, 0, 18, false)))
			.travelTicks(ImmutableMap.of(Target.GUARDIAN_REMAINS_ENTRANCE, 14, Target.LARGE_REMAINS, 40, Target.WORKBENCH, 12));
	}

	@Test
	public void thePartsAreMinedUntilThePortalOpens()
	{
		// Recorded, 4:44: "Stay by the Great Guardian" with nothing marked, though there was time to mine.
		Snapshot s = game().fragments(0).secondsToNextPortal(10).lastStep(Step.MINE_FRAGMENTS).lastTarget(Target.GUARDIAN_REMAINS_ENTRANCE)
			.travelTicks(ImmutableMap.of(Target.GUARDIAN_REMAINS_ENTRANCE, 1)).build();
		for (int eta = 10; eta >= 0; eta--)
		{
			Instruction next = planner.plan(s.toBuilder().secondsToNextPortal(eta).build(), MASS);
			assertEquals(Step.MINE_FRAGMENTS, next.getStep());
			assertEquals(Target.GUARDIAN_REMAINS_ENTRANCE, next.getTarget());
		}
	}

	@Test
	public void theWaitForAPortalHasASpotMarked()
	{
		// Too late to walk over to the parts for anything.
		Instruction next = planner.plan(game().fragments(0).secondsToNextPortal(5).build(), MASS);
		assertEquals(Step.WAIT_FOR_PORTAL, next.getStep());
		assertEquals(Target.CENTRE_WAIT, next.getTarget());
	}

	@Test
	public void whatIsInHandIsCraftedBeforeMoreIsMined()
	{
		assertEquals(Step.CRAFT_ESSENCE, planner.plan(game().fragments(25).secondsToNextPortal(120).build(), MASS).getStep());
		// Few, with time for a run: mine.
		assertEquals(Step.MINE_FRAGMENTS, planner.plan(game().fragments(12).secondsToNextPortal(120).build(), MASS).getStep());
		// Few, with the portal near: craft them.
		assertEquals(Step.CRAFT_ESSENCE, planner.plan(game().fragments(12).secondsToNextPortal(38).build(), MASS).getStep());
		// A run under way is finished.
		assertEquals(Step.MINE_FRAGMENTS, planner.plan(game().fragments(25).secondsToNextPortal(130).lastStep(Step.MINE_FRAGMENTS).lastTarget(Target.LARGE_REMAINS).build(), MASS).getStep());
	}

	@Test
	public void aWalkToAWeakAltarIsNotTurnedRound()
	{
		Snapshot s = game().essence(20).freeSlots(0).pouches(ImmutableList.of()).activeElemental(Altar.AIR).activeCatalytic(Altar.DEATH).altarSecondsRemaining(6).secondsToNextPortal(100)
			.guardianTravelTicks(ImmutableMap.of(Altar.AIR, 4)).build();
		for (Strategy strategy : new Strategy[]{Strategy.MASS, Strategy.GENERAL})
		{
			PlannerSettings c = PlannerSettings.builder().strategy(strategy).weakAltarWaitSeconds(8).build();
			assertEquals(Step.WAIT_FOR_ALTAR, planner.plan(s, c).getStep());
			assertEquals(Step.GO_TO_ALTAR, planner.plan(s.toBuilder().lastStep(Step.GO_TO_ALTAR).build(), c).getStep());
		}
	}

	@Test
	public void theOpeningRunEndsInTimeForTheFirstAltars()
	{
		Snapshot s = game().anyPortalThisGame(false).altarVisitedThisGame(false).activeElemental(null).activeCatalytic(null).secondsToClose(-1).secondsToNextPortal(80).agilityLevel(59)
			.fragments(70).altarSecondsRemaining(60).lastStep(Step.MINE_FRAGMENTS).lastTarget(Target.LARGE_REMAINS)
			.travelTicks(ImmutableMap.of(Target.LARGE_REMAINS, 1, Target.GUARDIAN_REMAINS, 40)).returnTicks(ImmutableMap.of(Target.LARGE_REMAINS, 50, Target.GUARDIAN_REMAINS, 6)).build();
		// Automatic: 18 s back, with the climb, and 10 s for 16 essence: 28 s before they open.
		Instruction early = planner.plan(s, MASS);
		assertEquals(Step.MINE_FRAGMENTS, early.getStep());
		assertEquals("70 fragments", early.getDetail());
		assertEquals("70 fragments - Leave in 12s", planner.plan(s.toBuilder().altarSecondsRemaining(40).build(), MASS).getDetail());
		// Or at the seconds chosen, by this strategy alone.
		PlannerSettings chosen = MASS.toBuilder().leaveMineSeconds(35).build();
		assertEquals("70 fragments - Leave in 5s", planner.plan(s.toBuilder().altarSecondsRemaining(40).build(), chosen).getDetail());
		assertEquals(Step.MINE_FRAGMENTS, planner.plan(s.toBuilder().altarSecondsRemaining(36).build(), chosen).getStep());
		for (int left = 35; left >= 25; left--)
		{
			assertEquals("" + left, Step.CRAFT_ESSENCE, planner.plan(s.toBuilder().altarSecondsRemaining(left).build(), chosen).getStep());
		}
		assertEquals(Step.MINE_FRAGMENTS, planner.plan(s.toBuilder().altarSecondsRemaining(24).build(), MASS.toBuilder().leaveMineSeconds(20).build()).getStep());
		PlannerSettings general = PlannerSettings.builder().strategy(Strategy.GENERAL).build();
		assertEquals(planner.plan(s.toBuilder().altarSecondsRemaining(60).build(), general), planner.plan(s.toBuilder().altarSecondsRemaining(60).build(), general.toBuilder().leaveMineSeconds(60).build()));
		// Shown on the remains as well.
		assertEquals(12, planner.plan(s.toBuilder().altarSecondsRemaining(40).build(), MASS).getLeaveInSeconds());
		assertEquals(-1, planner.plan(s.toBuilder().altarSecondsRemaining(80).build(), MASS).getLeaveInSeconds());
		// The same with the largest pouches: the rest is crafted once they are open.
		Snapshot colossal = s.toBuilder().pouches(ImmutableList.of(new PouchState(PouchType.COLOSSAL, 0, 40, false))).build();
		assertEquals(12, planner.plan(colossal.toBuilder().altarSecondsRemaining(40).build(), MASS).getLeaveInSeconds());
		// A number set also ends it there.
		assertEquals(Step.CRAFT_ESSENCE, planner.plan(s, MASS.toBuilder().openingFragmentTarget(70).build()).getStep());
		assertEquals("60 / 70 fragments", planner.plan(s.toBuilder().fragments(60).build(), MASS.toBuilder().openingFragmentTarget(70).build()).getDetail());
		Snapshot now = s.toBuilder().altarSecondsRemaining(24).build();
		assertEquals(Step.CRAFT_ESSENCE, planner.plan(now, MASS).getStep());
		// On the way back, and once they are open, it stays so.
		assertEquals(Step.CRAFT_ESSENCE, planner.plan(now.toBuilder().altarSecondsRemaining(12).lastStep(Step.CRAFT_ESSENCE).lastTarget(Target.WORKBENCH)
			.travelTicks(ImmutableMap.of(Target.LARGE_REMAINS, 25, Target.GUARDIAN_REMAINS, 25)).build(), MASS).getStep());
		assertEquals(Step.CRAFT_ESSENCE, planner.plan(now.toBuilder().altarSecondsRemaining(20).activeElemental(Altar.AIR).activeCatalytic(Altar.MIND).build(), MASS).getStep());
		// Too few to be worth the walk back, or the target reached early.
		assertEquals(Step.MINE_FRAGMENTS, planner.plan(now.toBuilder().fragments(12).build(), MASS).getStep());
		assertEquals(Step.CRAFT_ESSENCE, planner.plan(s.toBuilder().fragments(120).build(), MASS.toBuilder().openingFragmentTarget(120).build()).getStep());
		// A number below 30 counts as 30.
		assertEquals(Step.MINE_FRAGMENTS, planner.plan(s.toBuilder().fragments(1).build(), MASS.toBuilder().openingFragmentTarget(1).build()).getStep());
		assertEquals("1 / 30 fragments", planner.plan(s.toBuilder().fragments(1).build(), MASS.toBuilder().openingFragmentTarget(1).build()).getDetail());
		// Automatic has no count to reach.
		assertEquals(Step.MINE_FRAGMENTS, planner.plan(s.toBuilder().fragments(160).build(), MASS).getStep());
	}

	@Test
	public void nobodyIsSentToTheLargeRemainsJustBeforeAPortal()
	{
		// Recorded: off to the large remains with 30 s to go, and back 5 s later.
		Snapshot s = game().agilityLevel(59).fragments(0).secondsToNextPortal(30).build();
		assertEquals(Target.GUARDIAN_REMAINS_ENTRANCE, planner.plan(s, MASS).getTarget());
		assertEquals(Target.LARGE_REMAINS, planner.plan(s.toBuilder().secondsToNextPortal(100).build(), MASS).getTarget());
		// A run there under way is not turned round for it.
		assertEquals(Target.LARGE_REMAINS, planner.plan(s.toBuilder().secondsToNextPortal(40).lastStep(Step.MINE_FRAGMENTS).lastTarget(Target.LARGE_REMAINS).build(), MASS).getTarget());
		// And mining by the entrance is not broken off for one fragment.
		assertEquals(Step.MINE_FRAGMENTS, planner.plan(s.toBuilder().fragments(1).secondsToNextPortal(12).lastStep(Step.MINE_FRAGMENTS)
			.lastTarget(Target.GUARDIAN_REMAINS_ENTRANCE).build(), MASS).getStep());
	}

	@Test
	public void craftingBeforeAPortalSaysWhy()
	{
		// Recorded, 7:05: told to craft with 13 fragments and the portal 16 s off. With more room than the portal
		// fills that is right (less to mine inside, out sooner), but it looked like a waste.
		Snapshot s = game().fragments(13).freeSlots(22).secondsToNextPortal(16).build();
		Snapshot big = s.toBuilder().pouches(ImmutableList.of(new PouchState(PouchType.COLOSSAL, 0, 40, false))).build();
		Instruction craft = planner.plan(big, MASS);
		assertEquals(Step.CRAFT_ESSENCE, craft.getStep());
		assertEquals("Portal in ~16s: less to mine in there", craft.getDetail());
		// A load the portal fills by itself is a waste indeed. What is begun is finished.
		assertEquals(Step.MINE_FRAGMENTS, planner.plan(s, MASS).getStep());
		assertEquals(Step.CRAFT_ESSENCE, planner.plan(s.toBuilder().essence(5).freeSlots(17).lastStep(Step.CRAFT_ESSENCE).lastTarget(Target.WORKBENCH)
			.activeElemental(null).activeCatalytic(null).travelTicks(ImmutableMap.of(Target.WORKBENCH, 0)).build(), MASS).getStep());
	}

	@Test
	public void anAltarCloseByComesBeforeAnOpenPortal()
	{
		// Recorded, 7:22: "Enter the portal" with 16 essence in hand and the mind altar 4 tiles away. Both fitted.
		Snapshot s = game().essence(16).freeSlots(6).fragments(8).activeElemental(Altar.AIR).activeCatalytic(Altar.MIND).altarSecondsRemaining(15)
			.elementalEnergy(387).catalyticEnergy(131).portalOpen(true).portalSecondsRemaining(26).guardianTravelTicks(ImmutableMap.of(Altar.AIR, 6, Altar.MIND, 4))
			.travelTicks(ImmutableMap.of(Target.PORTAL, 9, Target.GREAT_GUARDIAN, 7)).build();
		for (PlannerSettings c : new PlannerSettings[]{MASS, MASS.toBuilder().strategy(Strategy.GENERAL).build()})
		{
			Instruction altar = planner.plan(s, c);
			assertEquals(Step.GO_TO_ALTAR, altar.getStep());
			assertTrue(altar.getDetail(), altar.getDetail().endsWith("Then the portal, 26s left"));
			// On the way there it does not turn round.
			assertEquals(altar.getAltar(), planner.plan(s.toBuilder().portalSecondsRemaining(24).altarSecondsRemaining(13).lastStep(Step.GO_TO_ALTAR).lastAltar(altar.getAltar()).build(), c).getAltar());
			// The portal, with too little of it left after the altar, too few essence, or a bag it does not fill by itself.
			assertEquals(Step.ENTER_PORTAL, planner.plan(s.toBuilder().portalSecondsRemaining(14).build(), c).getStep());
			assertEquals(Step.ENTER_PORTAL, planner.plan(s.toBuilder().essence(9).freeSlots(13).build(), c).getStep());
			assertEquals(Step.ENTER_PORTAL, planner.plan(s.toBuilder().pouches(ImmutableList.of(new PouchState(PouchType.COLOSSAL, 0, 40, false))).build(), c).getStep());
		}
	}

	@Test
	public void forExperienceTheAltarThatGivesTheMostIsTaken()
	{
		PlannerSettings xp = MASS.toBuilder().altarGoal(AltarGoal.EXPERIENCE).build();
		// The one skipped for points in the test below: an altar open is an altar.
		Snapshot s = game().essence(18).freeSlots(0).fragments(0).activeElemental(Altar.AIR).activeCatalytic(Altar.BLOOD).altarSecondsRemaining(15)
			.questLockedAltars(ImmutableSet.of(Altar.BLOOD)).savedElementalPoints(17).savedCatalyticPoints(2).elementalEnergy(280).catalyticEnergy(106)
			.secondsToNextPortal(60).guardianTravelTicks(ImmutableMap.of(Altar.AIR, 12)).build();
		assertEquals(Step.WAIT_FOR_ALTAR, planner.plan(s, MASS).getStep());
		assertEquals(Altar.AIR, planner.plan(s, xp).getAltar());
		// Nature for its runes with a cell in hand; an overcharged cell is worth more than the difference.
		Snapshot both = s.toBuilder().activeElemental(Altar.FIRE).activeCatalytic(Altar.NATURE).questLockedAltars(ImmutableSet.of())
			.guardianTravelTicks(ImmutableMap.of(Altar.FIRE, 12, Altar.NATURE, 12)).build();
		assertEquals(Altar.FIRE, planner.plan(both, xp).getAltar());
		assertEquals(Altar.NATURE, AltarChooser.choose(both.toBuilder().unchargedCells(0).build(), xp).getAltar());
		// An altar the player avoids stays avoided.
		assertEquals(Altar.NATURE, planner.plan(both, xp.toBuilder().avoidedAltars(ImmutableSet.of(Altar.FIRE)).build()).getAltar());
		// Solo is played for its cells either way.
		PlannerSettings solo = PlannerSettings.builder().strategy(Strategy.SOLO).build();
		assertEquals(planner.plan(both, solo), planner.plan(both, solo.toBuilder().altarGoal(AltarGoal.EXPERIENCE).build()));
	}

	@Test
	public void theRunesGoInThePoolOnTheWayToThePortal()
	{
		// Recorded, 6:38: the portal opened to the south with cosmic runes in the bag, and the way there led past the pool.
		PlannerSettings deposit = MASS.toBuilder().depositRunes(true).build();
		Snapshot s = game().fragments(32).freeSlots(22).depositableRunes(1).secondsToNextPortal(-1).portalOpen(true).portalSecondsRemaining(26)
			.travelTicks(ImmutableMap.of(Target.DEPOSIT_POOL, 10, Target.PORTAL, 10, Target.WORKBENCH, 11)).portalTicks(ImmutableMap.of(Target.DEPOSIT_POOL, 5)).build();
		Instruction next = planner.plan(s, deposit);
		assertEquals(Step.DEPOSIT_RUNES, next.getStep());
		assertEquals("Deposit your runes, then enter the portal", next.getHeadline());
		assertEquals(Step.ENTER_PORTAL, planner.plan(s.toBuilder().depositableRunes(0).lastStep(Step.DEPOSIT_RUNES).build(), deposit).getStep());
		// Not with the pool out of the way, with the portal about to close, or with the setting off.
		assertEquals(Step.ENTER_PORTAL, planner.plan(s.toBuilder().travelTicks(ImmutableMap.of(Target.DEPOSIT_POOL, 20, Target.PORTAL, 8)).build(), deposit).getStep());
		assertEquals(Step.ENTER_PORTAL, planner.plan(s.toBuilder().portalSecondsRemaining(7).build(), deposit).getStep());
		assertEquals(Step.ENTER_PORTAL, planner.plan(s, MASS).getStep());
		// All the way there it stays with the one it chose.
		Step last = null;
		for (int tiles = 14; tiles >= 0; tiles -= 2)
		{
			last = planner.plan(s.toBuilder().lastStep(last).travelTicks(ImmutableMap.of(Target.DEPOSIT_POOL, tiles, Target.PORTAL, Math.max(5, tiles))).build(), deposit).getStep();
			assertEquals(Step.DEPOSIT_RUNES, last);
		}
	}

	@Test
	public void theTypeOverTheBalanceWaitsForTheNextPair()
	{
		// Recorded, 6:23: "Enter the air portal guardian" for 13 s, with 17 elemental and 2 catalytic points saved and blood locked.
		// Waiting for the next pair brought body.
		Snapshot s = game().essence(18).freeSlots(0).fragments(0).activeElemental(Altar.AIR).activeCatalytic(Altar.BLOOD).altarSecondsRemaining(15)
			.questLockedAltars(ImmutableSet.of(Altar.BLOOD)).savedElementalPoints(17).savedCatalyticPoints(2).elementalEnergy(280).catalyticEnergy(106)
			.secondsToNextPortal(60).guardianTravelTicks(ImmutableMap.of(Altar.AIR, 12)).build();
		Instruction wait = planner.plan(s, MASS);
		assertEquals(Step.WAIT_FOR_ALTAR, wait.getStep());
		assertEquals("Skip air, next altars in 15s", wait.getHeadline());
		assertEquals("You are short of catalytic points", wait.getDetail());
		// A usable catalytic altar is taken.
		assertEquals(Altar.BODY, planner.plan(s.toBuilder().activeCatalytic(Altar.BODY).build(), MASS).getAltar());
		// In balance, air is fine.
		assertEquals(Step.GO_TO_ALTAR, planner.plan(s.toBuilder().savedElementalPoints(2).elementalEnergy(100).build(), MASS).getStep());
		// A walk already under way goes on.
		assertEquals(Step.GO_TO_ALTAR, planner.plan(s.toBuilder().lastStep(Step.GO_TO_ALTAR).build(), MASS).getStep());
		// Recorded, 4:36: crafting for a portal 15 s off, 8 essence, air and death open. Crafting goes on.
		Snapshot crafting = s.toBuilder().essence(8).freeSlots(14).fragments(40).activeCatalytic(Altar.DEATH).questLockedAltars(ImmutableSet.of(Altar.DEATH))
			.secondsToNextPortal(15).altarSecondsRemaining(19).lastStep(Step.CRAFT_ESSENCE).lastTarget(Target.WORKBENCH).build();
		Instruction craft = planner.plan(crafting, MASS);
		assertEquals(Step.CRAFT_ESSENCE, craft.getStep());
	}

	@Test
	public void aPortalWithTimeForATripAfterItIsNotTheLast()
	{
		// Recorded, 5:53: "Enter the portal and wait inside - Wait inside for the next game", closes ~0:41 and the portal
		// open 25 s more. There was time to come out, craft at the air altar and hand in at 6:26, and it counted.
		Snapshot s = game().power(930).secondsToClose(41).portalOpen(true).portalSecondsRemaining(25).secondsToNextPortal(-1).fragments(0).essence(0)
			.portalTicks(ImmutableMap.of()).travelTicks(ImmutableMap.of(Target.PORTAL, 12)).build();
		Instruction next = planner.plan(s, MASS);
		assertEquals(Step.ENTER_PORTAL, next.getStep());
		assertNotEquals("Wait inside for the next game", next.getDetail());
		// With the close truly near, it is the last.
		assertEquals("Wait inside for the next game", planner.plan(s.toBuilder().secondsToClose(20).build(), MASS).getDetail());
	}

	@Test
	public void aLoadFromThePortalIsBackAsTheFirstAltarsOpen()
	{
		// Recorded, from a start inside the portal: mining on at the large remains with a full load in hand, the
		// walk back was begun 10 s before the altars opened, and "0 / 300 fragments" was shown.
		Snapshot s = game().anyPortalThisGame(false).altarVisitedThisGame(false).activeElemental(null).activeCatalytic(null).secondsToClose(-1).secondsToNextPortal(100)
			.secondsSinceStart(60).agilityLevel(59).essence(22).freeSlots(0).pouches(ImmutableList.of(new PouchState(PouchType.LARGE, 18, 18, false))).fragments(70)
			.altarSecondsRemaining(60).lastStep(Step.MINE_FRAGMENTS).lastTarget(Target.LARGE_REMAINS)
			.travelTicks(ImmutableMap.of(Target.LARGE_REMAINS, 1, Target.GUARDIAN_REMAINS, 45, Target.GREAT_GUARDIAN, 40)).build();
		Instruction mine = planner.plan(s, MASS);
		assertEquals(Step.MINE_FRAGMENTS, mine.getStep());
		assertEquals("70 fragments", mine.getDetail());
		// The walk is 12 s and the altars stay open for 20: the mining goes on until they open.
		for (int rot = 25; rot >= 0; rot--)
		{
			Instruction stay = planner.plan(s.toBuilder().altarSecondsRemaining(rot).build(), MASS);
			assertEquals("Mine until the altars open", stay.getHeadline());
			assertEquals(Target.LARGE_REMAINS, stay.getTarget());
			assertEquals(rot > 0 && rot <= 20 ? rot : -1, stay.getLeaveInSeconds());
		}
		Snapshot open = s.toBuilder().secondsSinceStart(120).altarSecondsRemaining(20).activeElemental(Altar.AIR).activeCatalytic(Altar.MIND).guardianTravelTicks(ImmutableMap.of(Altar.AIR, 40, Altar.MIND, 50)).build();
		assertEquals(Step.GO_TO_ALTAR, planner.plan(open, MASS).getStep());
		// Further away, back as they open: 15 s of walk and 3 to spare.
		s = s.toBuilder().travelTicks(ImmutableMap.of(Target.LARGE_REMAINS, 1, Target.GUARDIAN_REMAINS, 55, Target.GREAT_GUARDIAN, 50)).build();
		assertEquals("70 fragments - Leave in 7s", planner.plan(s.toBuilder().altarSecondsRemaining(25).build(), MASS).getDetail());
		assertEquals(7, planner.plan(s.toBuilder().altarSecondsRemaining(25).build(), MASS).getLeaveInSeconds());
		Snapshot leave = s.toBuilder().altarSecondsRemaining(15).build();
		assertEquals("Altars open in 15s", planner.plan(leave, MASS).getHeadline());
		// On the way, a little ahead of the clock, it does not turn back.
		assertEquals(Step.WAIT_FOR_ALTAR, planner.plan(leave.toBuilder().altarSecondsRemaining(14).lastStep(Step.WAIT_FOR_ALTAR).lastTarget(Target.CENTRE_WAIT)
			.travelTicks(ImmutableMap.of(Target.LARGE_REMAINS, 10, Target.GUARDIAN_REMAINS, 35, Target.GREAT_GUARDIAN, 30)).build(), MASS).getStep());
	}

	@Test
	public void theLastLoadIsSaidInOneWay()
	{
		// Recorded, 6:57 to 7:02: "Craft 31 essence, then go to an altar" and "Craft essence at the workbench" by turns, every second.
		for (int early = -3; early <= 3; early++)
		{
			for (int essence = 9; essence < 22; essence++)
			{
				int seconds = (int) Math.round((essence - 9) * 0.6);
				Snapshot s = game().essence(essence).freeSlots(24 - essence).pouches(ImmutableList.of(new PouchState(PouchType.COLOSSAL, 0, 16, false))).fragments(56 - essence)
					.savedElementalPoints(2).savedCatalyticPoints(0).elementalEnergy(187).catalyticEnergy(312).questLockedAltars(ImmutableSet.of(Altar.DEATH))
					.activeElemental(Altar.EARTH).activeCatalytic(Altar.DEATH).altarSecondsRemaining(20 - seconds).secondsToNextPortal(18 - seconds).secondsToClose(24 + early - seconds)
					.lastStep(Step.CRAFT_ESSENCE).guardianTravelTicks(ImmutableMap.of(Altar.EARTH, 26)).travelTicks(ImmutableMap.of(Target.WORKBENCH, 0, Target.GREAT_GUARDIAN, 14)).build();
				Instruction craft = planner.plan(s, MASS);
				assertEquals(Step.CRAFT_ESSENCE, craft.getStep());
				assertTrue(early + " " + essence + " " + craft.getHeadline(), craft.getHeadline().startsWith("Craft ") && craft.getHeadline().contains(", then go to "));
				assertTrue(craft.getDetail(), craft.getDetail().startsWith("Rift closes in ~"));
			}
		}
	}

	@Test
	public void aSkipIsNotSaidOfALoadThatWillGoThere()
	{
		// Recorded, 4:19: "Skip earth" at the bench, and "Enter the earth portal guardian" once the bag was full, with the portal 30 s off.
		Snapshot s = game().essence(24).freeSlots(0).pouches(ImmutableList.of(new PouchState(PouchType.COLOSSAL, 0, 16, false))).fragments(127)
			.savedElementalPoints(1).savedCatalyticPoints(0).elementalEnergy(174).catalyticEnergy(14).questLockedAltars(ImmutableSet.of(Altar.DEATH))
			.activeElemental(Altar.EARTH).activeCatalytic(Altar.DEATH).altarSecondsRemaining(20).secondsToNextPortal(40).secondsToClose(170)
			.lastStep(Step.CRAFT_ESSENCE).guardianTravelTicks(ImmutableMap.of(Altar.EARTH, 14)).build();
		assertEquals(Step.FILL_POUCHES, planner.plan(s, MASS).getStep());
		assertFalse(planner.plan(s, MASS).getDetail().contains("Skip"));
		// With the portal far enough off it is skipped then as well.
		assertEquals("Skip earth: you are short of catalytic points", planner.plan(s.toBuilder().secondsToNextPortal(100).build(), MASS).getDetail());
	}

	@Test
	public void whatASkipWouldCostIsNotSkipped()
	{
		// From one recorded game, 14 elemental and 0 catalytic points saved, a full load in hand each time.
		Snapshot s = game().essence(22).freeSlots(0).pouches(ImmutableList.of(new PouchState(PouchType.LARGE, 18, 18, false))).fragments(42)
			.savedElementalPoints(14).savedCatalyticPoints(0).elementalEnergy(25).catalyticEnergy(343).questLockedAltars(ImmutableSet.of(Altar.LAW, Altar.DEATH, Altar.BLOOD))
			.activeElemental(Altar.EARTH).activeCatalytic(Altar.LAW).altarSecondsRemaining(18).secondsToNextPortal(100).secondsToClose(150)
			.guardianTravelTicks(ImmutableMap.of(Altar.EARTH, 14, Altar.FIRE, 16)).build();
		assertEquals("Skip earth, next altars in 18s", planner.plan(s, MASS).getHeadline());
		// 7:00, told to skip fire with a portal 22 s away: an overcharged cell, and the load would block the portal.
		assertEquals(Altar.FIRE, planner.plan(s.toBuilder().activeElemental(Altar.FIRE).build(), MASS).getAltar());
		assertEquals(Altar.EARTH, planner.plan(s.toBuilder().secondsToNextPortal(22).build(), MASS).getAltar());
		// 8:04, told to skip earth 34 s before the close: waiting would have left no time to hand in.
		assertEquals(Altar.EARTH, planner.plan(s.toBuilder().altarSecondsRemaining(13).secondsToClose(15).fragments(0).freeSlots(0).build(), MASS).getAltar());
	}

	@Test
	public void aFullLoadLeavesTheHugeRemainsWhileItCanBeHandedIn()
	{
		// Recorded, 7:58: "Wait inside for the next game" with 40 essence and 37 s to the close, enough for the earth altar.
		Snapshot s = game().location(Location.HUGE_REMAINS).essence(22).freeSlots(0).pouches(ImmutableList.of(new PouchState(PouchType.LARGE, 18, 18, false))).fragments(42)
			.power(950).portalOpen(true).portalSecondsRemaining(-1).secondsToNextPortal(-1).secondsToClose(18).build();
		assertEquals(Step.LEAVE_HUGE_REMAINS, planner.plan(s, MASS).getStep());
		assertEquals("Wait inside for the next game", planner.plan(s.toBuilder().secondsToClose(4).build(), MASS).getHeadline());
	}

	@Test
	public void nothingIsBuiltBetweenMassGames()
	{
		// Recorded: a barrier built after a game gave 2 and 2, which went back to 0 as the next one began. On a busy world the
		// others build, so it is off unless asked for.
		PlannerSettings build = MASS.toBuilder().massBuildsBefore(true).build();
		Set<Step> cellSteps = ImmutableSet.of(Step.PRE_TAKE_WEAK_CELL, Step.PRE_BUILD_BARRIER, Step.PRE_BUILD_GUARDIAN);
		Snapshot between = Snapshot.builder().location(Location.TEMPLE).phase(GamePhase.COUNTDOWN).secondsToStart(45).maxPower(1000).guardiansMax(10).chisel(true).pickaxe(true)
			.freeSlots(20).weakCellTablePresent(true).unchargedCells(10).emptyTiles(ImmutableList.of(new WorldPoint(3612, 9512, 0))).build();
		Snapshot holding = between.toBuilder().chargedCell(CellTier.WEAK).build();
		Snapshot full = holding.toBuilder().emptyTiles(ImmutableList.of()).build();
		for (Snapshot s : new Snapshot[]{between, holding, full, between.toBuilder().phase(GamePhase.ENDED).build(), holding.toBuilder().phase(GamePhase.ENDED).build()})
		{
			assertEquals(Step.PRE_POSITION, planner.plan(s, MASS).getStep());
			assertTrue(planner.plan(s, build).getHeadline(), cellSteps.contains(planner.plan(s, build).getStep()));
			// The other plans always do.
			PlannerSettings general = MASS.toBuilder().strategy(Strategy.GENERAL).build();
			assertTrue(cellSteps.contains(planner.plan(s, general).getStep()));
		}
		// Uncharged cells are still fetched.
		assertEquals(Step.PRE_TAKE_CELLS, planner.plan(between.toBuilder().unchargedCells(0).build(), MASS).getStep());
	}

	@Test
	public void theLastCellComesBeforeTheDeposit()
	{
		// Recorded, fully charged at 8:10 with a medium cell: "Deposit your runes". Placed first, the cell still gave 5 and 5.
		WorldPoint tile = new WorldPoint(3617, 9512, 0);
		Snapshot s = game().phase(GamePhase.CLOSING).power(1000).secondsToClose(-1).secondsToRiftClose(18).catalyticStones(37).chargedCell(CellTier.MEDIUM).depositableRunes(1)
			.barriers(ImmutableList.of(new BarrierState(tile, CellTier.OVERCHARGED, 100))).barrierTicks(ImmutableMap.of(tile, 8)).build();
		for (PlannerSettings c : new PlannerSettings[]{MASS.toBuilder().depositRunes(true).build(), MASS.toBuilder().depositRunes(true).strategy(Strategy.GENERAL).build()})
		{
			assertEquals(Step.POWER_UP, planner.plan(s, c).getStep());
			Snapshot handedIn = s.toBuilder().catalyticStones(0).build();
			assertEquals(Step.CELL_BARRIER_RECHARGE, planner.plan(handedIn, c).getStep());
			assertEquals("For its energy, before the rift closes", planner.plan(handedIn, c).getDetail());
			assertEquals(Step.DEPOSIT_RUNES, planner.plan(handedIn.toBuilder().chargedCell(null).build(), c).getStep());
			// Not without the time to get there, nor once it gives nothing, nor at the cost of a portal.
			assertEquals(Step.DEPOSIT_RUNES, planner.plan(handedIn.toBuilder().secondsToRiftClose(2).build(), c).getStep());
			assertEquals(Step.DEPOSIT_RUNES, planner.plan(handedIn.toBuilder().cellEnergyCapped(true).build(), c).getStep());
			assertEquals(Step.ENTER_PORTAL, planner.plan(handedIn.toBuilder().depositableRunes(0).portalOpen(true).portalSecondsRemaining(8)
				.travelTicks(ImmutableMap.of(Target.PORTAL, 12)).build(), c).getStep());
		}
	}

	@Test
	public void noCraftingIsBegunSecondsBeforeThePortal()
	{
		// Recorded, 7:08, from the deposit pool: "Craft essence at the workbench" with the portal 4 s away, and still at 1 s.
		Snapshot s = game().fragments(37).freeSlots(22).depositableRunes(0).secondsToClose(78).secondsToNextPortal(4).lastStep(Step.DEPOSIT_RUNES).lastTarget(Target.DEPOSIT_POOL)
			.travelTicks(ImmutableMap.of(Target.WORKBENCH, 3, Target.GUARDIAN_REMAINS_ENTRANCE, 20)).build();
		assertEquals(Step.WAIT_FOR_PORTAL, planner.plan(s, MASS).getStep());
		// Nor earlier, but with more room than the portal fills. Under way it goes on until the portal opens.
		assertNotEquals(Step.CRAFT_ESSENCE, planner.plan(s.toBuilder().secondsToNextPortal(12).build(), MASS).getStep());
		Snapshot big = s.toBuilder().pouches(ImmutableList.of(new PouchState(PouchType.COLOSSAL, 0, 40, false))).build();
		assertEquals(Step.CRAFT_ESSENCE, planner.plan(big.toBuilder().secondsToNextPortal(12).build(), MASS).getStep());
		assertEquals(Step.CRAFT_ESSENCE, planner.plan(big.toBuilder().lastStep(Step.CRAFT_ESSENCE).build(), MASS).getStep());
	}

	@Test
	public void theRunesGoInThePoolBeforeThePortalRatherThanWaiting()
	{
		// Recorded, 2:35: "Stay by the Great Guardian" with runes in hand, the portal and the pool both 5 s away.
		Snapshot s = game().fragments(130).freeSlots(21).depositableRunes(1).secondsToClose(-1).secondsToNextPortal(5).lastStep(Step.CELL_BARRIER_RECHARGE)
			.travelTicks(ImmutableMap.of(Target.DEPOSIT_POOL, 15, Target.WORKBENCH, 15, Target.GUARDIAN_REMAINS_ENTRANCE, 25)).build();
		PlannerSettings deposit = MASS.toBuilder().depositRunes(true).build();
		assertEquals(Step.DEPOSIT_RUNES, planner.plan(s, deposit).getStep());
		assertEquals(Step.WAIT_FOR_PORTAL, planner.plan(s.toBuilder().secondsToNextPortal(3).build(), deposit).getStep());
	}

	@Test
	public void aSlotIsMadeForThePortalAtAnyMiningSpeed()
	{
		// The rate in the huge remains counts part of the walk, and with it a load of 39 looked like more than the portal gives.
		Snapshot s = game().fragments(60).freeSlots(21).depositableRunes(1).hugePerTick(1.1).activeElemental(null).activeCatalytic(null).secondsToNextPortal(12).lastStep(Step.CELL_BARRIER_RECHARGE)
			.travelTicks(ImmutableMap.of(Target.DEPOSIT_POOL, 15, Target.WORKBENCH, 15, Target.GUARDIAN_REMAINS_ENTRANCE, 25)).build();
		for (PlannerSettings c : new PlannerSettings[]{MASS.toBuilder().depositRunes(true).build(), MASS.toBuilder().depositRunes(true).strategy(Strategy.GENERAL).build()})
		{
			assertEquals(Step.DEPOSIT_RUNES, planner.plan(s, c).getStep());
		}
	}

	@Test
	public void aSmallLoadGoesToTheAltarBeforeThePortalAndTheAdviceSaysSo()
	{
		// Recorded, 7:08: "Craft 17 essence, then take the portal", and with 11 made, "Enter the chaos portal guardian".
		Snapshot s = game().activeElemental(Altar.WATER).activeCatalytic(Altar.CHAOS).elementalEnergy(176).catalyticEnergy(256).savedElementalPoints(0).savedCatalyticPoints(1)
			.guardianTravelTicks(ImmutableMap.of(Altar.WATER, 24, Altar.CHAOS, 12)).essence(3).freeSlots(19).fragments(54).altarSecondsRemaining(19).secondsToNextPortal(16).secondsToClose(81)
			.questLockedAltars(ImmutableSet.of()).craftPerTick(1).lastStep(Step.CRAFT_ESSENCE).lastTarget(Target.WORKBENCH).travelTicks(ImmutableMap.of(Target.WORKBENCH, 1)).build();
		Instruction craft = planner.plan(s, MASS);
		assertEquals(Step.CRAFT_ESSENCE, craft.getStep());
		String altar = AltarChooser.choose(s, MASS).getAltar().getLabel().toLowerCase();
		assertEquals("Craft 7 essence, then go to " + altar, craft.getHeadline());
		assertEquals("Before the portal in ~16s", craft.getDetail());
		// The pair changes before then.
		assertEquals("Craft 7 essence, then go to an altar", planner.plan(s.toBuilder().altarSecondsRemaining(9).build(), MASS).getHeadline());
		// No time to get there: the portal, also with the ten made.
		assertEquals("then take the portal", planner.plan(s.toBuilder().secondsToNextPortal(7).build(), MASS).getHeadline().split(", ")[1]);
		Snapshot ten = s.toBuilder().essence(11).freeSlots(11).build();
		assertEquals(Step.GO_TO_ALTAR, planner.plan(ten.toBuilder().secondsToNextPortal(9).build(), MASS).getStep());
		assertNotEquals(Step.GO_TO_ALTAR, planner.plan(ten.toBuilder().secondsToNextPortal(2).build(), MASS).getStep());
		// Recorded, 7:12: "Craft 1 essence, then go to an altar" 6 s before the portal, earth 3 s later, and the portal 3 s after that.
		Snapshot nine = s.toBuilder().essence(9).freeSlots(13).activeElemental(Altar.EARTH).guardianTravelTicks(ImmutableMap.of(Altar.EARTH, 12, Altar.CHAOS, 12)).altarSecondsRemaining(9).secondsToNextPortal(6).build();
		assertEquals("then take the portal", planner.plan(nine, MASS).getHeadline().split(", ")[1]);
		for (int eta = 5; eta >= 1; eta--)
		{
			assertNotEquals(Step.GO_TO_ALTAR, planner.plan(nine.toBuilder().essence(10).freeSlots(12).altarSecondsRemaining(eta + 3).secondsToNextPortal(eta).build(), MASS).getStep());
		}
		// With the altar about to change it is out of reach, and nothing but the crafting is left to say.
		assertEquals("Craft essence at the workbench", planner.plan(nine.toBuilder().altarSecondsRemaining(5).build(), MASS).getHeadline());
	}

	@Test
	public void theAltarOnTheWayIsKeptAsTheSecondsRunDown()
	{
		// Recorded, 7:13 to 7:15: chaos, water, chaos, as the one was in time for the portal and then was not.
		Snapshot s = game().activeElemental(Altar.WATER).activeCatalytic(Altar.CHAOS).elementalEnergy(176).catalyticEnergy(256).savedElementalPoints(0).savedCatalyticPoints(1)
			.guardianTravelTicks(ImmutableMap.of(Altar.WATER, 30, Altar.CHAOS, 10)).essence(22).freeSlots(0).fragments(40).altarSecondsRemaining(19).secondsToClose(-1).questLockedAltars(ImmutableSet.of()).build();
		int chaos = (int) Math.ceil(AltarChooser.tripSeconds(s, Altar.CHAOS));
		Snapshot begun = s.toBuilder().secondsToNextPortal(chaos - 5).build();
		assertEquals(Altar.CHAOS, AltarChooser.choose(begun, MASS).getAltar());
		Snapshot later = s.toBuilder().secondsToNextPortal(chaos - 8).build();
		assertEquals(Altar.WATER, AltarChooser.choose(later, MASS).getAltar());
		assertEquals(Altar.CHAOS, AltarChooser.choose(later.toBuilder().lastStep(Step.GO_TO_ALTAR).lastAltar(Altar.CHAOS).build(), MASS).getAltar());
	}

	@Test
	public void theLastEssenceOfALoadIsFinishedBeforeTheWalkToTheCentre()
	{
		// Recorded, 5:07: "Altars open in 5s, wait in the centre" with four essence left to craft, the open pair out of reach.
		Snapshot s = game().activeElemental(Altar.FIRE).activeCatalytic(Altar.LAW).altarSecondsRemaining(5).guardianTravelTicks(ImmutableMap.of(Altar.FIRE, 40, Altar.LAW, 40))
			.essence(18).freeSlots(4).pouches(ImmutableList.of(new PouchState(PouchType.LARGE, 18, 18, false))).fragments(57).secondsToClose(119).secondsToNextPortal(51).travelTicks(ImmutableMap.of(Target.WORKBENCH, 1))
			.questLockedAltars(ImmutableSet.of(Altar.LAW)).lastStep(Step.CRAFT_ESSENCE).lastTarget(Target.WORKBENCH).build();
		assertEquals(Step.CRAFT_ESSENCE, planner.plan(s, MASS).getStep());
		assertEquals(Step.WAIT_FOR_ALTAR, planner.plan(s.toBuilder().essence(22).freeSlots(0).altarSecondsRemaining(3).build(), MASS).getStep());
		// Not gone back for from the centre.
		assertEquals(Step.WAIT_FOR_ALTAR, planner.plan(s.toBuilder().lastStep(Step.WAIT_FOR_ALTAR).build(), MASS).getStep());
	}

	@Test
	public void joinedLateTheMiningGoesOnUntilThePortal()
	{
		// Recorded, joined 83 s in: sent back to the bench with 30 fragments as the first altars opened, 39 s before the portal.
		Snapshot s = game().anyPortalThisGame(false).altarVisitedThisGame(false).activeElemental(Altar.EARTH).activeCatalytic(Altar.MIND).secondsToClose(-1).agilityLevel(59)
			.fragments(30).fragmentsPerTick(1).secondsSinceStart(114).altarSecondsRemaining(5).secondsToNextPortal(46).lastStep(Step.MINE_FRAGMENTS).lastTarget(Target.LARGE_REMAINS).lastUntilPortal(true)
			.travelTicks(ImmutableMap.of(Target.LARGE_REMAINS, 1, Target.GUARDIAN_REMAINS, 40)).returnTicks(ImmutableMap.of(Target.LARGE_REMAINS, 28, Target.GUARDIAN_REMAINS, 6)).build();
		Instruction stay = planner.plan(s, MASS);
		assertEquals(Step.MINE_FRAGMENTS, stay.getStep());
		assertEquals("30 fragments - Until the portal", stay.getDetail());
		// Also once the altars are open, and with all that has been mined meanwhile.
		Snapshot later = s.toBuilder().fragments(62).secondsSinceStart(133).altarSecondsRemaining(8).secondsToNextPortal(27).build();
		assertEquals(-1, planner.plan(later, MASS).getLeaveInSeconds());
		Snapshot soon = later.toBuilder().fragments(80).secondsSinceStart(146).altarSecondsRemaining(15).secondsToNextPortal(14).build();
		assertEquals("80 fragments - Until the portal - Leave in 11s", planner.plan(soon, MASS).getDetail());
		// 11 s back, 8 s after it has opened.
		Snapshot leave = soon.toBuilder().fragments(91).secondsSinceStart(157).altarSecondsRemaining(4).secondsToNextPortal(3).build();
		assertNotEquals(Target.LARGE_REMAINS, planner.plan(leave, MASS).getTarget());
		// There from the start, the first altars come first as before.
		Snapshot full = s.toBuilder().lastUntilPortal(false).fragments(90).secondsSinceStart(100).altarSecondsRemaining(20).secondsToNextPortal(60).build();
		assertEquals(Step.CRAFT_ESSENCE, planner.plan(full, MASS).getStep());
		assertEquals("40 fragments", planner.plan(full.toBuilder().fragments(40).secondsSinceStart(40).altarSecondsRemaining(80).secondsToNextPortal(120).build(), MASS).getDetail());
	}

	@Test
	public void theNearerAltarWhenTimeIsShort()
	{
		// Even points, and fire has the better cell, but mind is a step away and fire at the far end.
		Snapshot s = game().essence(22).freeSlots(0).pouches(ImmutableList.of(new PouchState(PouchType.LARGE, 18, 18, false))).savedElementalPoints(0).savedCatalyticPoints(0)
			.elementalEnergy(210).catalyticEnergy(220).barriers(ImmutableList.of(new BarrierState(new WorldPoint(3617, 9512, 0), CellTier.OVERCHARGED, 100)))
			.activeElemental(Altar.FIRE).activeCatalytic(Altar.MIND).altarSecondsRemaining(19).guardianTravelTicks(ImmutableMap.of(Altar.FIRE, 40, Altar.MIND, 4)).secondsToNextPortal(110).build();
		int fire = (int) Math.ceil(AltarChooser.tripSeconds(s, Altar.FIRE)), mind = (int) Math.ceil(AltarChooser.tripSeconds(s, Altar.MIND));
		assertTrue(fire > mind + 5);
		assertEquals(Altar.FIRE, AltarChooser.choose(s, MASS).getAltar());
		// Back for the portal, or the stones in before the rift closes, only from mind.
		assertEquals(Altar.MIND, AltarChooser.choose(s.toBuilder().secondsToNextPortal(mind + 1).build(), MASS).getAltar());
		assertEquals(Altar.MIND, AltarChooser.choose(s.toBuilder().secondsToClose(mind + 4 - Planner.FULL_TO_CLOSE_SECONDS).build(), MASS).getAltar());
		assertEquals(Altar.MIND, AltarChooser.choose(s.toBuilder().secondsToClose(-1).secondsToRiftClose(mind + 1).build(), MASS).getAltar());
		// Late for the portal from both, the better cell again.
		assertEquals(Altar.FIRE, AltarChooser.choose(s.toBuilder().secondsToNextPortal(3).build(), MASS).getAltar());
	}

	@Test
	public void theTypeShortOfPointsOrTheBetterCell()
	{
		WorldPoint tile = new WorldPoint(3617, 9512, 0);
		Snapshot s = game().essence(22).freeSlots(0).pouches(ImmutableList.of(new PouchState(PouchType.LARGE, 18, 18, false))).savedElementalPoints(0).savedCatalyticPoints(0)
			.barriers(ImmutableList.of(new BarrierState(tile, CellTier.OVERCHARGED, 100))).secondsToNextPortal(110)
			.guardianTravelTicks(ImmutableMap.of(Altar.AIR, 8, Altar.COSMIC, 10, Altar.EARTH, 10, Altar.MIND, 10, Altar.FIRE, 10)).build();
		// Recorded, 7:49, the last trip of a game: air advised for its short way, with 273 elemental and 213 catalytic.
		Snapshot last = s.toBuilder().activeElemental(Altar.AIR).activeCatalytic(Altar.COSMIC).elementalEnergy(273).catalyticEnergy(213).secondsToClose(43).build();
		assertEquals(Altar.COSMIC, AltarChooser.choose(last, MASS).getAltar());
		// Close either way, the better cell, whichever type it is of.
		Snapshot even = s.toBuilder().elementalEnergy(220).catalyticEnergy(210).activeElemental(Altar.EARTH).activeCatalytic(Altar.MIND).build();
		assertEquals(Altar.EARTH, AltarChooser.choose(even, MASS).getAltar());
		assertEquals(Altar.COSMIC, AltarChooser.choose(even.toBuilder().activeElemental(Altar.AIR).activeCatalytic(Altar.COSMIC).build(), MASS).getAltar());
		// Further apart, the one that is short, for all its weak cell.
		assertEquals(Altar.MIND, AltarChooser.choose(even.toBuilder().elementalEnergy(422).catalyticEnergy(328).build(), MASS).getAltar());
		// What the player prefers or avoids comes before either.
		assertEquals(Altar.MIND, AltarChooser.choose(even, MASS.toBuilder().preferredAltars(ImmutableSet.of(Altar.MIND)).build()).getAltar());
		assertEquals(Altar.AIR, AltarChooser.choose(last, MASS.toBuilder().avoidedAltars(ImmutableSet.of(Altar.COSMIC)).build()).getAltar());
	}

	@Test
	public void craftingGoesOnUntilItIsTimeToGoAndBeBackForThePortal()
	{
		// Simulated with a colossal pouch: all 49 places left did not fit before the first portal, so the altar was entered with 13.
		Snapshot s = game().anyPortalThisGame(false).altarVisitedThisGame(false).essence(13).fragments(90).freeSlots(9).secondsToNextPortal(38).lastStep(Step.CRAFT_ESSENCE)
			.pouches(ImmutableList.of(new PouchState(PouchType.COLOSSAL, 0, 40, false))).travelTicks(ImmutableMap.of(Target.WORKBENCH, 1, Target.GREAT_GUARDIAN, 14))
			.guardianTravelTicks(ImmutableMap.of(Altar.FIRE, 16, Altar.NATURE, 16)).build();
		Instruction craft = planner.plan(s, MASS);
		assertEquals(Step.CRAFT_ESSENCE, craft.getStep());
		assertEquals("Before the portal in ~38s", craft.getDetail());
		// 17 s for the trip, and three to spare.
		assertEquals(Step.CRAFT_ESSENCE, planner.plan(s.toBuilder().secondsToNextPortal(22).build(), MASS).getStep());
		assertEquals(Step.GO_TO_ALTAR, planner.plan(s.toBuilder().secondsToNextPortal(20).build(), MASS).getStep());
		// On the way there it is not turned back for a few more.
		assertEquals(Step.GO_TO_ALTAR, planner.plan(s.toBuilder().secondsToNextPortal(22).lastStep(Step.GO_TO_ALTAR).build(), MASS).getStep());
	}

	@Test
	public void theNearbyPartsAreNotLeftForAFewFragments()
	{
		// Simulated, 6:33: mine, craft two, mine and craft again with the portal 47 s away.
		Snapshot s = game().fragments(3).freeSlots(10).secondsToNextPortal(47).lastStep(Step.MINE_FRAGMENTS).lastTarget(Target.GUARDIAN_REMAINS)
			.travelTicks(ImmutableMap.of(Target.GUARDIAN_REMAINS, 1, Target.LARGE_REMAINS, 45, Target.WORKBENCH, 6))
			.returnTicks(ImmutableMap.of(Target.GUARDIAN_REMAINS, 6, Target.LARGE_REMAINS, 45)).build();
		assertEquals(Step.MINE_FRAGMENTS, planner.plan(s, MASS).getStep());
		// Enough for a load, or not mining yet: craft it.
		assertEquals(Step.CRAFT_ESSENCE, planner.plan(s.toBuilder().fragments(20).build(), MASS).getStep());
		assertEquals(Step.CRAFT_ESSENCE, planner.plan(s.toBuilder().fragments(20).lastStep(null).lastTarget(null).build(), MASS).getStep());
	}

	@Test
	public void aLoadTakenOutOfThePortalIsNotSentBackIn()
	{
		// Simulated: "Leave through the portal" with a full load, then "Enter the portal and wait inside" a tick later.
		Snapshot out = game().essence(22).freeSlots(0).pouches(ImmutableList.of(new PouchState(PouchType.LARGE, 18, 18, false)))
			.portalOpen(true).portalSecondsRemaining(8).secondsToNextPortal(-1).secondsToClose(6).lastStep(Step.LEAVE_HUGE_REMAINS)
			.guardianTravelTicks(ImmutableMap.of(Altar.FIRE, 14, Altar.NATURE, 14)).build();
		for (PlannerSettings c : new PlannerSettings[]{MASS, MASS.toBuilder().strategy(Strategy.GENERAL).build()})
		{
			assertEquals(Step.GO_TO_ALTAR, planner.plan(out, c).getStep());
			// Without the time for it, or not sent out and with room for what is in there, the portal it is.
			assertEquals(Step.ENTER_PORTAL, planner.plan(out.toBuilder().secondsToClose(0).lastStep(null).build(), c).getStep());
			assertEquals(Step.ENTER_PORTAL, planner.plan(out.toBuilder().essence(0).freeSlots(22).lastStep(null).build(), c).getStep());
			// Sent out with part of one, it goes to the altar as well.
			assertEquals(Step.GO_TO_ALTAR, planner.plan(out.toBuilder().essence(0).freeSlots(22).build(), c).getStep());
			// Inside, the judgement does not turn as the portal's own seconds run out.
			Snapshot in = out.toBuilder().location(Location.HUGE_REMAINS).secondsToClose(3).lastStep(Step.WAIT_FOR_PORTAL).build();
			for (int left = 8; left >= 0; left--)
			{
				assertEquals("" + left, Step.WAIT_FOR_PORTAL, planner.plan(in.toBuilder().portalSecondsRemaining(left).build(), c).getStep());
			}
		}
	}

	@Test
	public void beforeTheLastPortalTheStepBegunIsKept()
	{
		// Simulated: "Craft essence" and "Collect uncharged cells" in turn, as the portal's and the close's seconds ran down.
		Snapshot s = game().fragments(11).secondsToNextPortal(13).secondsToClose(24).unchargedCells(5).altarSecondsRemaining(10)
			.travelTicks(ImmutableMap.of(Target.UNCHARGED_CELL_TABLE, 4, Target.WORKBENCH, 6)).build();
		for (Step begun : new Step[]{Step.CRAFT_ESSENCE, Step.PRE_TAKE_CELLS})
		{
			Step last = begun;
			int[][] clock = {{13, 24}, {12, 24}, {11, 21}, {9, 21}, {8, 18}, {6, 18}};
			for (int[] at : clock)
			{
				Step next = planner.plan(s.toBuilder().secondsToNextPortal(at[0]).secondsToClose(at[1]).lastStep(last).build(), MASS).getStep();
				assertEquals(at[0] + "/" + at[1], begun, next);
				last = next;
			}
		}
	}

	@Test
	public void theGreyedOutAltarsAreNotOpen()
	{
		// Recorded, 0:21: at 30 fragments "Craft essence at the workbench", with the first altars 1:38 away:
		// the HUD's greyed-out pair read as open, so the time to leave had passed.
		Snapshot s = game().anyPortalThisGame(false).altarVisitedThisGame(false).activeElemental(Altar.AIR).activeCatalytic(Altar.MIND).secondsToNextPortal(139)
			.secondsSinceStart(21).fragments(30).altarSecondsRemaining(98).secondsToClose(-1).lastStep(Step.MINE_FRAGMENTS).lastTarget(Target.LARGE_REMAINS).build();
		Instruction next = planner.plan(s, MASS);
		assertEquals(Step.MINE_FRAGMENTS, next.getStep());
		assertEquals("30 fragments", next.getDetail());
	}

	@Test
	public void noCloseIsTrustedBeforeTheFirstAltars()
	{
		// Recorded, 0:22: "29 / 97 fragments - closes ~2:23", then "Craft essence at the workbench". Nobody can power up yet.
		Snapshot s = game().anyPortalThisGame(false).altarVisitedThisGame(false).activeElemental(null).activeCatalytic(null).secondsToNextPortal(138)
			.fragments(29).altarSecondsRemaining(98).secondsToClose(149).lastStep(Step.MINE_FRAGMENTS).lastTarget(Target.LARGE_REMAINS).build();
		Instruction next = planner.plan(s, MASS);
		assertEquals(Step.MINE_FRAGMENTS, next.getStep());
		assertEquals("29 fragments", next.getDetail());
	}

	@Test
	public void runesAreDepositedBeforeAPortal()
	{
		// The runes are deposited while waiting for the portal, before going off to mine.
		PlannerSettings c = MASS.toBuilder().depositRunes(true).build();
		Snapshot s = game().fragments(0).secondsToNextPortal(20).depositableRunes(2).travelTicks(ImmutableMap.of(Target.GUARDIAN_REMAINS_ENTRANCE, 14, Target.DEPOSIT_POOL, 10)).build();
		assertEquals(Step.DEPOSIT_RUNES, planner.plan(s, c).getStep());
		assertEquals(Step.MINE_FRAGMENTS, planner.plan(s.toBuilder().depositableRunes(0).build(), c).getStep());
		// Recorded, 7:10: sent to mine with runes in hand and the portal on its way, 23 fragments. The
		// portal fills all 41 places, so every slot a rune takes is an essence less.
		Snapshot fragments = s.toBuilder().fragments(23).freeSlots(19).secondsToNextPortal(12).hugePerTick(1.3).build();
		assertEquals(Step.DEPOSIT_RUNES, planner.plan(fragments, c).getStep());
		// With more room than the portal fills, the walk is worth more than the slot.
		assertEquals(Step.MINE_FRAGMENTS, planner.plan(fragments.toBuilder().pouches(ImmutableList.of(new PouchState(PouchType.COLOSSAL, 0, 40, false))).build(), c).getStep());
		// Begun, it is finished as the seconds run down.
		assertEquals(Step.DEPOSIT_RUNES, planner.plan(s.toBuilder().secondsToNextPortal(3).lastStep(Step.DEPOSIT_RUNES).lastTarget(Target.DEPOSIT_POOL).build(), c).getStep());
	}

	@Test
	public void theNineteenSecondsAfterFullyChargedCount()
	{
		// Recorded: at 98% "Deposit your runes - Rift closes in ~4s", with a load in hand. The trip was
		// made anyway, and the stones handed in after fully charged raised catalytic energy from 72 to 148.
		Snapshot s = game().power(980).secondsToClose(4).essence(20).freeSlots(0).fragments(0).secondsToNextPortal(90).activeCatalytic(Altar.NATURE).activeElemental(Altar.WATER)
			.guardianTravelTicks(ImmutableMap.of(Altar.NATURE, 12, Altar.WATER, 20)).build();
		assertEquals(Step.GO_TO_ALTAR, planner.plan(s, MASS).getStep());
		// Fully charged on the way: the walk goes on while there is time to hand in.
		Snapshot closing = s.toBuilder().phase(GamePhase.CLOSING).power(1000).secondsToClose(-1).secondsToRiftClose(17).lastStep(Step.GO_TO_ALTAR).build();
		assertEquals(Step.GO_TO_ALTAR, planner.plan(closing, MASS).getStep());
		assertNotEquals(Step.GO_TO_ALTAR, planner.plan(closing.toBuilder().secondsToRiftClose(8).build(), MASS).getStep());
		// In the altar: craft, then hand in.
		Snapshot inside = closing.toBuilder().location(Location.ALTAR_ROOM).altarRoom(Altar.NATURE).secondsToRiftClose(14).build();
		Instruction craft = planner.plan(inside, MASS);
		assertEquals(Step.CRAFT_RUNES, craft.getStep());
		assertEquals("Then hand in your stones: the rift closes in ~14s", craft.getDetail());
		assertEquals(Step.LEAVE_ALTAR, planner.plan(inside.toBuilder().secondsToRiftClose(4).build(), MASS).getStep());
	}

	@Test
	public void theLastStonesAreHandedInBeforeTheRiftCloses()
	{
		// Recorded: into the fire altar 14 s before the close, "Empty your pouches, then craft again" at 9 s, "Leave the altar" at 7 s, and back a
		// second too late with 29 stones. "Hand in your stones now" then stood for 20 s, while the Great Guardian took no more.
		Snapshot walking = game().phase(GamePhase.CLOSING).power(1000).secondsToClose(-1).essence(13).freeSlots(9).fragments(0).activeCatalytic(null).altarSecondsRemaining(19)
			.guardianTravelTicks(ImmutableMap.of(Altar.FIRE, 14)).lastStep(Step.GO_TO_ALTAR).lastAltar(Altar.FIRE).secondsToRiftClose(19).build();
		assertEquals(Step.GO_TO_ALTAR, planner.plan(walking, MASS).getStep());
		assertNotEquals(Step.GO_TO_ALTAR, planner.plan(walking.toBuilder().secondsToRiftClose(18).build(), MASS).getStep());
		Snapshot inside = walking.toBuilder().location(Location.ALTAR_ROOM).altarRoom(Altar.FIRE).essence(0).elementalStones(13)
			.pouches(ImmutableList.of(new PouchState(PouchType.COLOSSAL, 16, 16, false))).build();
		assertEquals(Step.CRAFT_RUNES, planner.plan(inside.toBuilder().secondsToRiftClose(12).build(), MASS).getStep());
		Instruction leave = planner.plan(inside.toBuilder().secondsToRiftClose(9).build(), MASS);
		assertEquals(Step.LEAVE_ALTAR, leave.getStep());
		assertEquals("Leave now and hand in your stones", leave.getHeadline());
		assertEquals("The rift closes in ~9s", leave.getDetail());
		Snapshot back = inside.toBuilder().location(Location.TEMPLE).altarRoom(null).secondsToRiftClose(3).build();
		assertEquals(Step.POWER_UP, planner.plan(back, MASS).getStep());
		for (Strategy strategy : Strategy.values())
		{
			PlannerSettings c = PlannerSettings.builder().strategy(strategy).build();
			assertNotEquals(Step.POWER_UP, planner.plan(back.toBuilder().secondsToRiftClose(-1).pointsCredited(true).build(), c).getStep());
			assertNotEquals("Leave and hand in your stones", planner.plan(back.toBuilder().location(Location.HUGE_REMAINS).secondsToRiftClose(-1).pointsCredited(true).build(), c).getHeadline());
		}
	}

	@Test
	public void noLastTripThatIsBackTooLateToHandIn()
	{
		// Recorded, 7:41: beside the Great Guardian with 24 essence, "Rift closes ~0:21", and off to cosmic. Back three seconds before the
		// close, which is less than the 8 or 9 ticks to the Great Guardian: the stones were lost, and the essence with them.
		Snapshot s = game().power(980).secondsToClose(2).essence(24).freeSlots(0).fragments(57).secondsToNextPortal(-1)
			.activeCatalytic(Altar.COSMIC).activeElemental(null).altarSecondsRemaining(15).elementalEnergy(195).catalyticEnergy(277)
			.pouches(ImmutableList.of(new PouchState(PouchType.COLOSSAL, 0, 16, false)))
			.travelTicks(ImmutableMap.of(Target.GREAT_GUARDIAN, 1)).guardianTravelTicks(ImmutableMap.of(Altar.COSMIC, 12))
			.lastStep(Step.FILL_POUCHES).build();
		assertNotEquals(Step.GO_TO_ALTAR, planner.plan(s, MASS).getStep());
		assertEquals(Step.GO_TO_ALTAR, planner.plan(s.toBuilder().secondsToClose(8).build(), MASS).getStep());
	}

	@Test
	public void theWalkToTheAltarCountsBeforeTheClose()
	{
		// Recorded, the same trip: "Craft at the cosmic altar" for five ticks on the way to it, then "Leave the altar".
		Snapshot in = game().phase(GamePhase.CLOSING).power(1000).secondsToClose(-1).essence(24).freeSlots(0).fragments(57)
			.pouches(ImmutableList.of(new PouchState(PouchType.COLOSSAL, 0, 16, false)))
			.location(Location.ALTAR_ROOM).altarRoom(Altar.COSMIC).altarDistance(18).secondsToRiftClose(16).build();
		assertEquals(Step.LEAVE_ALTAR, planner.plan(in, MASS).getStep());
		// In time for it, the walk uses up no more than it takes.
		for (int left = 20, distance = 18; distance >= 0; left--, distance -= 3)
		{
			assertEquals("distance " + distance, Step.CRAFT_RUNES, planner.plan(in.toBuilder().secondsToRiftClose(left).altarDistance(distance).build(), MASS).getStep());
		}
	}

	@Test
	public void aBrokenTileDoesNotCallTheCrowdBackFromAnAltar()
	{
		// Recorded, 2:22: "Repair the broken tile" for a second, two steps from the cosmic guardian, with a crowd at the barriers.
		WorldPoint tile = new WorldPoint(3615, 9512, 0);
		Snapshot s = game().essence(24).freeSlots(0).fragments(114).pouches(ImmutableList.of(new PouchState(PouchType.COLOSSAL, 16, 16, false))).activeCatalytic(Altar.COSMIC).activeElemental(null).altarSecondsRemaining(17)
			.guardianTravelTicks(ImmutableMap.of(Altar.COSMIC, 4)).brokenTiles(ImmutableList.of(tile)).lastStep(Step.GO_TO_ALTAR).lastAltar(Altar.COSMIC).build();
		assertEquals(Step.GO_TO_ALTAR, planner.plan(s, MASS).getStep());
		assertEquals(Step.REPAIR_TILE, planner.plan(s, PlannerSettings.builder().strategy(Strategy.GENERAL).build()).getStep());
		assertEquals(Step.REPAIR_TILE, planner.plan(s.toBuilder().lastStep(Step.CRAFT_ESSENCE).build(), MASS).getStep());
	}

	@Test
	public void joinedLateTheChoiceBetweenTheBenchAndThePortalIsMadeOnce()
	{
		// Recorded, joined 45 s in, 2:13 to 2:29: "Mine the large guardian remains", "Craft essence at the workbench" and "Mine the guardian
		// parts by the entrance" by turns, with 113 to 137 fragments. Told to leave, the player is not sent back.
		for (int pouch : new int[]{0, 8, 16, 27, 40})
		{
			for (int joined = 0; joined <= 150; joined += 5)
			{
				for (double rate = 0.6; rate <= 1.21; rate += 0.05)
				{
					Instruction last = null;
					for (int second = joined + 10; second < 158; second++)
					{
						// The rate as the plugin sees it wavers a little.
						double seen = rate + 0.04 * Math.sin(second / 3.0);
						Snapshot s = game().anyPortalThisGame(false).altarVisitedThisGame(false).activeElemental(Altar.EARTH).activeCatalytic(Altar.MIND).secondsToClose(-1).agilityLevel(59)
							.pouches(ImmutableList.of(new PouchState(PouchType.COLOSSAL, 0, pouch, false))).freeSlots(24)
							.fragments((int) ((second - joined - 10) / 0.6 * rate)).fragmentsPerTick(seen).secondsSinceStart(second)
							.altarSecondsRemaining(second < 120 ? 120 - second : 20 - second % 20).secondsToNextPortal(160 - second)
							.lastStep(last == null ? Step.PRE_TAKE_CELLS : last.getStep()).lastTarget(last == null ? null : last.getTarget()).lastUntilPortal(last != null && last.isUntilPortal())
							.travelTicks(ImmutableMap.of(Target.LARGE_REMAINS, 1, Target.GUARDIAN_REMAINS, 40, Target.GUARDIAN_REMAINS_ENTRANCE, 34, Target.WORKBENCH, 28))
							.returnTicks(ImmutableMap.of(Target.LARGE_REMAINS, 28, Target.GUARDIAN_REMAINS, 6)).build();
						Instruction next = planner.plan(s, MASS);
						assertFalse("pouch " + pouch + ", joined " + joined + ", rate " + rate + ", second " + second,
							last != null && last.getTarget() != Target.LARGE_REMAINS && next.getTarget() == Target.LARGE_REMAINS);
						last = next;
					}
				}
			}
		}
	}

	@Test
	public void aFewEssenceGoToAnAltarBeforeThePortal()
	{
		// Recorded, 4:00: 24 s of mining by the entrance with 101 fragments in hand, 76 of which were left over in the end.
		Snapshot s = game().fragments(101).essence(0).freeSlots(24).pouches(ImmutableList.of(new PouchState(PouchType.COLOSSAL, 0, 16, false))).runecraftLevel(68)
			.secondsToNextPortal(24).activeElemental(Altar.AIR).activeCatalytic(Altar.COSMIC).altarSecondsRemaining(19).lastStep(Step.DEPOSIT_RUNES).lastTarget(Target.DEPOSIT_POOL)
			.travelTicks(ImmutableMap.of(Target.WORKBENCH, 4, Target.GUARDIAN_REMAINS_ENTRANCE, 8)).guardianTravelTicks(ImmutableMap.of(Altar.AIR, 14, Altar.COSMIC, 16)).build();
		Instruction trip = planner.plan(s, MASS);
		assertEquals(Step.CRAFT_ESSENCE, trip.getStep());
		assertEquals(Altar.AIR, trip.getAltar());
		assertTrue(trip.getHeadline(), trip.getHeadline().endsWith("essence, then go to air"));
		assertEquals("Before the portal in ~24s", trip.getDetail());
		// Too late for ten, nothing to craft, or a bag that the portal does not fill: as before.
		assertNotEquals(Step.CRAFT_ESSENCE, planner.plan(s.toBuilder().secondsToNextPortal(12).build(), MASS).getStep());
		assertNotEquals(Step.CRAFT_ESSENCE, planner.plan(s.toBuilder().fragments(5).build(), MASS).getStep());
		assertNotEquals("Before the portal in ~24s", planner.plan(s.toBuilder().runecraftLevel(85)
			.pouches(ImmutableList.of(new PouchState(PouchType.COLOSSAL, 0, 40, false))).build(), MASS).getDetail());
		// Mass only.
		for (Strategy strategy : new Strategy[]{Strategy.SOLO, Strategy.GENERAL})
		{
			assertNotEquals("Before the portal in ~24s", planner.plan(s, PlannerSettings.builder().strategy(strategy).build()).getDetail());
		}
	}

	@Test
	public void whatIsInHandGoesToAnAltarBeforeTheLastPortal()
	{
		// Recorded, 7:01 to 8:02: "Craft 10 essence, then go to fire", 4 s later "Deposit your runes, then enter the portal", and inside "Wait inside
		// for the next game", with 57 fragments left over.
		Snapshot s = game().fragments(38).essence(0).freeSlots(23).pouches(ImmutableList.of(new PouchState(PouchType.COLOSSAL, 0, 16, false))).runecraftLevel(69)
			.secondsToNextPortal(20).secondsToClose(46).power(880).depositableRunes(1).activeElemental(Altar.FIRE).activeCatalytic(Altar.LAW).altarSecondsRemaining(16)
			.elementalEnergy(285).catalyticEnergy(255).lastStep(Step.CELL_BARRIER_RECHARGE)
			.travelTicks(ImmutableMap.of(Target.WORKBENCH, 9, Target.GUARDIAN_REMAINS_ENTRANCE, 12, Target.DEPOSIT_POOL, 9)).guardianTravelTicks(ImmutableMap.of(Altar.FIRE, 5, Altar.LAW, 6)).build();
		Instruction next = planner.plan(s, MASS);
		assertEquals(Step.CRAFT_ESSENCE, next.getStep());
		// And goes on as the seconds run down, essence by essence.
		for (int second = 1; second <= 14; second++)
		{
			int made = Math.max(0, second - 4) * 2;
			next = planner.plan(s.toBuilder().secondsToNextPortal(20 - second).secondsToClose(46 - second).altarSecondsRemaining((36 - second) % 20).fragments(38 - made).essence(made).freeSlots(23 - made)
				.travelTicks(ImmutableMap.of(Target.WORKBENCH, Math.max(1, 9 - 3 * second), Target.GUARDIAN_REMAINS_ENTRANCE, 5, Target.DEPOSIT_POOL, 4)).guardianTravelTicks(ImmutableMap.of(Altar.FIRE, 23, Altar.LAW, 17))
				.lastStep(next.getStep()).lastTarget(next.getTarget()).lastAltar(next.getAltar()).build(), MASS);
			assertEquals("second " + second + ": " + next.getHeadline(), Step.CRAFT_ESSENCE, next.getStep());
		}
		// Simulated: the portal opens meanwhile, and "Enter the portal and wait inside" with 26 essence that are lost in there.
		assertEquals(Step.CRAFT_ESSENCE, planner.plan(s.toBuilder().portalOpen(true).portalSecondsRemaining(25).secondsToNextPortal(-1).secondsToClose(26).fragments(12).freeSlots(3)
			.pouches(ImmutableList.of(new PouchState(PouchType.COLOSSAL, 16, 16, false))).essence(20).travelTicks(ImmutableMap.of(Target.WORKBENCH, 1, Target.PORTAL, 14))
			.guardianTravelTicks(ImmutableMap.of(Altar.FIRE, 23, Altar.LAW, 17)).lastStep(Step.CRAFT_ESSENCE).build(), MASS).getStep());
		// Too late for ten and the way there and back: the portal, for the start of the next game.
		assertNotEquals(Step.CRAFT_ESSENCE, planner.plan(s.toBuilder().secondsToNextPortal(6).secondsToClose(8).build(), MASS).getStep());
	}

	@Test
	public void aLoadInHandWaitsForNewAltarsBeforeThePortal()
	{
		// Recorded, 4:35: both altars too far for the seconds they had left. "Mine the guardian parts by the entrance" with 24 essence in
		// hand, and 5 s later "Enter the air portal guardian".
		Snapshot s = game().fragments(109).essence(8).freeSlots(16).pouches(ImmutableList.of(new PouchState(PouchType.COLOSSAL, 16, 16, false))).runecraftLevel(69)
			.secondsToNextPortal(18).activeElemental(Altar.FIRE).activeCatalytic(Altar.COSMIC).altarSecondsRemaining(4).lastStep(Step.GO_TO_ALTAR).lastAltar(Altar.FIRE)
			.travelTicks(ImmutableMap.of(Target.WORKBENCH, 3, Target.GUARDIAN_REMAINS_ENTRANCE, 8)).guardianTravelTicks(ImmutableMap.of(Altar.FIRE, 26, Altar.COSMIC, 24)).build();
		assertEquals(Step.CRAFT_ESSENCE, planner.plan(s, MASS).getStep());
		// Nothing to craft, or the bench too far for it: near the guardians.
		assertEquals(Step.WAIT_FOR_ALTAR, planner.plan(s.toBuilder().fragments(0).build(), MASS).getStep());
		assertEquals(Step.WAIT_FOR_ALTAR, planner.plan(s.toBuilder().travelTicks(ImmutableMap.of(Target.WORKBENCH, 12, Target.GUARDIAN_REMAINS_ENTRANCE, 14)).build(), MASS).getStep());
		// The portal is there first, or too little for a trip: as before.
		assertNotEquals(Step.WAIT_FOR_ALTAR, planner.plan(s.toBuilder().secondsToNextPortal(3).build(), MASS).getStep());
		assertEquals(Target.GUARDIAN_REMAINS_ENTRANCE, planner.plan(s.toBuilder().fragments(0).essence(5).freeSlots(19)
			.pouches(ImmutableList.of(new PouchState(PouchType.COLOSSAL, 0, 16, false))).build(), MASS).getTarget());
	}

	@Test
	public void theOtherAltarIsTakenWhenTheOneMeantIsTooFarBeforeTheClose()
	{
		// Recorded, 8:02: fully charged on the way to chaos, too far to be back from. "Collect uncharged cells" with 23 essence, two steps from
		// the earth guardian, from which the stones were handed in six ticks before the close.
		Snapshot s = game().phase(GamePhase.CLOSING).power(1000).secondsToClose(-1).secondsToRiftClose(19).essence(23).freeSlots(0).fragments(76).runecraftLevel(68)
			.pouches(ImmutableList.of(new PouchState(PouchType.COLOSSAL, 0, 16, false))).elementalEnergy(274).catalyticEnergy(134)
			.activeElemental(Altar.EARTH).activeCatalytic(Altar.CHAOS).altarSecondsRemaining(14).lastStep(Step.GO_TO_ALTAR).lastAltar(Altar.CHAOS)
			.travelTicks(ImmutableMap.of(Target.GREAT_GUARDIAN, 6)).guardianTravelTicks(ImmutableMap.of(Altar.EARTH, 2, Altar.CHAOS, 14)).build();
		Instruction next = planner.plan(s, MASS);
		assertEquals(Step.GO_TO_ALTAR, next.getStep());
		assertEquals(Altar.EARTH, next.getAltar());
		assertNotEquals(Step.GO_TO_ALTAR, planner.plan(s.toBuilder().secondsToRiftClose(12).build(), MASS).getStep());
	}

	@Test
	public void theTripBeforeThePortalKeepsToItsAltar()
	{
		// Recorded, 4:41 to 4:55: "Craft 20 essence, then go to body", "then go to fire", "then take the portal", "then go to body", and with the
		// portal just open "Enter the portal" one step from the body guardian.
		for (int lost = 0; lost <= 3; lost++)
		{
			Instruction last = null;
			int essence = 0;
			for (int tick = 0; tick < 24; tick++)
			{
				int eta = 21 - (int) (tick * 0.6), bench = Math.max(0, 6 - 2 * tick);
				boolean walking = last != null && last.getStep() == Step.GO_TO_ALTAR;
				Snapshot s = game().runecraftLevel(69).fragments(118 - essence).essence(essence).freeSlots(24 - essence).pouches(ImmutableList.of(new PouchState(PouchType.COLOSSAL, 0, 16, false)))
					.elementalEnergy(11).catalyticEnergy(171).secondsToClose(180).secondsToNextPortal(eta).altarSecondsRemaining(18 - (int) (tick * 0.6))
					.activeElemental(Altar.FIRE).activeCatalytic(Altar.BODY).guardianTravelTicks(ImmutableMap.of(Altar.FIRE, 18, Altar.BODY, 14))
					.travelTicks(ImmutableMap.of(Target.WORKBENCH, bench, Target.GUARDIAN_REMAINS_ENTRANCE, 8, Target.GREAT_GUARDIAN, 14))
					.lastStep(last == null ? Step.MINE_FRAGMENTS : last.getStep()).lastTarget(last == null ? Target.GUARDIAN_REMAINS_ENTRANCE : last.getTarget()).lastAltar(last == null ? null : last.getAltar()).build();
				Instruction next = planner.plan(s, MASS);
				assertTrue("tick " + tick + ": " + next.getHeadline(), next.getStep() == Step.GO_TO_ALTAR || (!walking && next.getStep() == Step.CRAFT_ESSENCE));
				assertTrue("tick " + tick + ": " + next.getHeadline(), last == null || next.getAltar() == last.getAltar());
				last = next;
				essence += bench == 0 && tick >= 3 + lost && next.getStep() == Step.CRAFT_ESSENCE ? 1 : 0;
			}
			assertEquals(Step.GO_TO_ALTAR, last.getStep());
			assertTrue("essence " + essence, essence >= 7);
			Snapshot open = game().runecraftLevel(69).fragments(100).essence(12).freeSlots(12).pouches(ImmutableList.of(new PouchState(PouchType.COLOSSAL, 0, 16, false)))
				.secondsToNextPortal(-1).portalOpen(true).activeElemental(Altar.FIRE).activeCatalytic(Altar.BODY).altarSecondsRemaining(4)
				.guardianTravelTicks(ImmutableMap.of(Altar.FIRE, 18, Altar.BODY, 1)).travelTicks(ImmutableMap.of(Target.GREAT_GUARDIAN, 12, Target.PORTAL, 30))
				.lastStep(Step.GO_TO_ALTAR).lastTarget(Target.ALTAR_PORTAL).lastAltar(Altar.BODY).build();
			assertEquals(Altar.BODY, planner.plan(open, MASS).getAltar());
			assertEquals(Altar.BODY, planner.plan(open.toBuilder().portalSecondsRemaining(25).build(), MASS).getAltar());
		}
	}

	@Test
	public void betweenTwoLoadsOnlyAPouchThatHoldsLessIsRepaired()
	{
		// At 85 Runecraft every load makes the pouch nearly worn.
		Snapshot s = game().runecraftLevel(85).pouches(ImmutableList.of(new PouchState(PouchType.COLOSSAL, 0, 40, false))).pouchesWearing(ImmutableList.of("colossal"))
			.abyssalPearl(true).abyssalPearls(15).travelTicks(ImmutableMap.of(Target.APPRENTICE_CORDELIA, 4)).secondsSinceStart(300).build();
		assertNotEquals(Step.PRE_REPAIR_POUCHES, planner.plan(s, MASS).getStep());
		Snapshot worn = s.toBuilder().pouches(ImmutableList.of(new PouchState(PouchType.COLOSSAL, 0, 35, true))).pouchesWearing(ImmutableList.of()).build();
		assertEquals(Step.PRE_REPAIR_POUCHES, planner.plan(worn, MASS).getStep());
		assertEquals("joined just now", Step.PRE_REPAIR_POUCHES, planner.plan(s.toBuilder().altarVisitedThisGame(false).build(), MASS).getStep());
	}

	@Test
	public void aNearlyWornPouchIsRepairedBetweenGames()
	{
		PouchState intact = new PouchState(PouchType.COLOSSAL, 0, 35, false), worn = new PouchState(PouchType.COLOSSAL, 0, 30, true);
		Snapshot inside = Snapshot.builder().location(Location.TEMPLE).phase(GamePhase.ENDED).maxPower(1000).power(1000).freeSlots(20).unchargedCells(10).chisel(true).pickaxe(true)
			.runecraftLevel(85).pouches(ImmutableList.of(intact)).pouchesWearing(ImmutableList.of("colossal")).noPearlToFetch(true)
			.travelTicks(ImmutableMap.of(Target.APPRENTICE_CORDELIA, 6, Target.PORTAL, 12)).portalTicks(ImmutableMap.of(Target.APPRENTICE_CORDELIA, 10)).build();
		for (Strategy strategy : new Strategy[]{Strategy.MASS, Strategy.GENERAL})
		{
			PlannerSettings c = PlannerSettings.builder().strategy(strategy).build();
			for (Snapshot s : new Snapshot[]{inside, inside.toBuilder().pouches(ImmutableList.of(worn)).pouchesWearing(ImmutableList.of()).build()})
			{
				Snapshot pearl = s.toBuilder().abyssalPearl(true).abyssalPearls(15).build();
				Snapshot contact = s.toBuilder().lunarSpellbook(true).magicLevel(67).contactRunes(true).build();
				for (Snapshot now : new Snapshot[]{pearl, pearl.toBuilder().phase(GamePhase.CLOSING).secondsToRiftClose(10).build()})
				{
					assertEquals(Target.APPRENTICE_CORDELIA, planner.plan(now, c).getTarget());
				}
				// The last portal is open: first the repair if there is time for both.
				Snapshot open = pearl.toBuilder().portalOpen(true).portalSecondsRemaining(20).build();
				assertEquals("Repair your pouches, then enter the portal", planner.plan(open, c).getHeadline());
				assertEquals(Step.ENTER_PORTAL, planner.plan(open.toBuilder().portalSecondsRemaining(9).build(), c).getStep());
				// The Dark Mage is asked from anywhere, so also in there, but not while the game is about to start.
				for (Snapshot now : new Snapshot[]{contact, contact.toBuilder().phase(GamePhase.COUNTDOWN).secondsToStart(25).build(), contact.toBuilder().location(Location.LOBBY).build(),
					contact.toBuilder().location(Location.HUGE_REMAINS).build(), contact.toBuilder().location(Location.HUGE_REMAINS).phase(GamePhase.COUNTDOWN).secondsToStart(20).build()})
				{
					assertEquals(now.getLocation() + " " + now.getPhase(), Spell.ASTRAL_CONTACT, planner.plan(now, c).getSpell());
				}
				Instruction in = planner.plan(contact.toBuilder().portalOpen(true).portalSecondsRemaining(20).build(), c);
				assertEquals(Step.ENTER_PORTAL, in.getStep());
				assertEquals("Wait inside for the next game - Repair your pouches in there, with Astral Contact", in.getDetail());
				assertEquals("Stay inside for the next game - Cast Astral Contact and choose the Dark Mage",
					planner.plan(contact.toBuilder().location(Location.HUGE_REMAINS).build(), c).getDetail());
				Snapshot soon = contact.toBuilder().location(Location.HUGE_REMAINS).phase(GamePhase.COUNTDOWN).secondsToStart(4).power(0).build();
				assertEquals(Step.WAIT_FOR_PORTAL, planner.plan(soon, c).getStep());
				assertEquals(Step.PRE_REPAIR_POUCHES, planner.plan(soon.toBuilder().lastStep(Step.PRE_REPAIR_POUCHES).build(), c).getStep());
				// In there without the spell, or with nothing to repair, it waits.
				assertEquals(Step.WAIT_FOR_PORTAL, planner.plan(pearl.toBuilder().location(Location.HUGE_REMAINS).build(), c).getStep());
				Snapshot fine = contact.toBuilder().pouches(ImmutableList.of(intact)).pouchesWearing(ImmutableList.of()).build();
				for (Location at : new Location[]{Location.TEMPLE, Location.LOBBY, Location.HUGE_REMAINS})
				{
					assertNotEquals(Step.PRE_REPAIR_POUCHES, planner.plan(fine.toBuilder().location(at).build(), c).getStep());
				}
			}
		}
	}

	@Test
	public void aNearlyWornPouchIsRepairedWithThePearlInHand()
	{
		// Recorded: in with 16 pearls and three fills left in the pouch, and "Collect uncharged cells".
		Snapshot s = Snapshot.builder().location(Location.TEMPLE).phase(GamePhase.COUNTDOWN).secondsToStart(20).freeSlots(24).chisel(true).pickaxe(true).runecraftLevel(69)
			.pouches(ImmutableList.of(new PouchState(PouchType.COLOSSAL, 0, 16, false))).pouchesWearing(ImmutableList.of("colossal")).abyssalPearl(true).abyssalPearls(16)
			.travelTicks(ImmutableMap.of(Target.APPRENTICE_CORDELIA, 10, Target.UNCHARGED_CELL_TABLE, 6)).build();
		Snapshot begun = s.toBuilder().phase(GamePhase.ACTIVE).secondsToStart(-1).secondsSinceStart(1).build();
		for (Strategy strategy : new Strategy[]{Strategy.MASS, Strategy.GENERAL})
		{
			PlannerSettings c = PlannerSettings.builder().strategy(strategy).build();
			for (Snapshot now : new Snapshot[]{s, s.toBuilder().secondsToStart(3).build(), s.toBuilder().phase(GamePhase.WAITING).secondsToStart(-1).build(), begun, begun.toBuilder().secondsSinceStart(70).build()})
			{
				Instruction repair = planner.plan(now, c);
				assertEquals(Step.PRE_REPAIR_POUCHES, repair.getStep());
				assertEquals(Target.APPRENTICE_CORDELIA, repair.getTarget());
				assertNotEquals(Step.PRE_REPAIR_POUCHES, planner.plan(now.toBuilder().pouchesWearing(ImmutableList.of()).build(), c).getStep());
				assertNotEquals(Step.PRE_REPAIR_POUCHES, planner.plan(now.toBuilder().abyssalPearl(false).abyssalPearls(0).build(), c).getStep());
			}
			// Not from the large remains, nor with the altars about to open or the game under way.
			assertNotEquals(Step.PRE_REPAIR_POUCHES, planner.plan(begun.toBuilder().secondsSinceStart(70).travelTicks(ImmutableMap.of(Target.APPRENTICE_CORDELIA, 60)).build(), c).getStep());
			assertNotEquals(Step.PRE_REPAIR_POUCHES, planner.plan(begun.toBuilder().secondsSinceStart(105).fragments(60).build(), c).getStep());
			// Recorded, in at 22% with nothing in hand and 115 s to the next portal: "Collect uncharged cells" again.
			Snapshot joined = begun.toBuilder().secondsSinceStart(-1).anyPortalThisGame(true).secondsToNextPortal(115).secondsToClose(600).maxPower(1000).power(220)
				.activeElemental(Altar.AIR).activeCatalytic(Altar.MIND).altarSecondsRemaining(14).build();
			assertEquals(Step.PRE_REPAIR_POUCHES, planner.plan(joined, c).getStep());
			assertEquals(Step.PRE_REPAIR_POUCHES, planner.plan(joined.toBuilder().pouchesWearing(ImmutableList.of()).pouches(ImmutableList.of(new PouchState(PouchType.COLOSSAL, 0, 14, true))).build(), c).getStep());
			assertEquals(Step.PRE_REPAIR_POUCHES, planner.plan(joined.toBuilder().secondsToNextPortal(8).build(), c).getStep());
			// Recorded, in with the portal open for another 23 s: there is time for both.
			Snapshot open = joined.toBuilder().secondsToNextPortal(-1).portalOpen(true).portalSecondsRemaining(23).portalTicks(ImmutableMap.of(Target.APPRENTICE_CORDELIA, 20)).build();
			assertEquals(Step.PRE_REPAIR_POUCHES, planner.plan(open, c).getStep());
			assertEquals(Step.ENTER_PORTAL, planner.plan(open.toBuilder().pouchesWearing(ImmutableList.of()).build(), c).getStep());
			for (Snapshot busy : new Snapshot[]{joined.toBuilder().fragments(40).build(), joined.toBuilder().essence(20).build(), joined.toBuilder().secondsToClose(40).build(),
				open.toBuilder().portalSecondsRemaining(14).build(), joined.toBuilder().travelTicks(ImmutableMap.of(Target.APPRENTICE_CORDELIA, 40)).build()})
			{
				assertNotEquals(Step.PRE_REPAIR_POUCHES, planner.plan(busy, c).getStep());
			}
		}
	}

	@Test
	public void nothingIsMinedForTheNextGame()
	{
		// Recorded, 7:33 to the next game: "Mine the huge remains", then "Fill your pouches" with 22 essence, all of it gone as the game started.
		Snapshot s = game().location(Location.HUGE_REMAINS).runecraftLevel(69).power(980).secondsToClose(1).secondsToNextPortal(-1).portalOpen(true).portalSecondsRemaining(10)
			.pouches(ImmutableList.of(new PouchState(PouchType.COLOSSAL, 0, 16, false))).freeSlots(22).lastStep(Step.ENTER_PORTAL).build();
		for (int essence = 0; essence <= 22; essence += 11)
		{
			Snapshot now = s.toBuilder().essence(essence).freeSlots(22 - essence).build();
			Instruction wait = planner.plan(now, MASS);
			assertEquals("Wait inside for the next game", wait.getHeadline());
			assertEquals("Essence you have now is gone when it starts", wait.getDetail());
			Snapshot full = now.toBuilder().phase(GamePhase.CLOSING).power(1000).secondsToClose(-1).secondsToRiftClose(10).build();
			assertEquals("Wait inside for the next game", planner.plan(full, MASS).getHeadline());
			Snapshot between = now.toBuilder().phase(GamePhase.COUNTDOWN).power(0).secondsToClose(-1).portalOpen(false).portalSecondsRemaining(-1).secondsToStart(12).build();
			assertEquals("Wait here, then mine as the game starts", planner.plan(between, MASS).getHeadline());
			assertEquals(Target.HUGE_REMAINS, planner.plan(between, MASS).getTarget());
		}
		// The last moment for a load: out with what there is.
		Snapshot last = s.toBuilder().secondsToClose(6).essence(13).freeSlots(9).lastStep(Step.MINE_HUGE_REMAINS).build();
		assertEquals(Step.LEAVE_HUGE_REMAINS, planner.plan(last, MASS).getStep());
		assertEquals(Step.LEAVE_HUGE_REMAINS, planner.plan(last.toBuilder().secondsToClose(3).lastStep(Step.LEAVE_HUGE_REMAINS).build(), MASS).getStep());
		// With time for a load it is mined as before, and from the start of the game on.
		assertEquals(Step.MINE_HUGE_REMAINS, planner.plan(s.toBuilder().power(900).secondsToClose(35).build(), MASS).getStep());
		Snapshot begun = s.toBuilder().phase(GamePhase.ACTIVE).power(0).secondsToClose(-1).anyPortalThisGame(false).altarVisitedThisGame(false).portalOpen(false).portalSecondsRemaining(-1).secondsSinceStart(1)
			.activeElemental(null).activeCatalytic(null).altarSecondsRemaining(119).secondsToNextPortal(159).build();
		assertEquals(Step.MINE_HUGE_REMAINS, planner.plan(begun, MASS).getStep());
	}

	private static Snapshot fed(Snapshot s, Instruction last)
	{
		return last == null ? s : s.toBuilder().lastStep(last.getStep()).lastTarget(last.getTarget()).lastAltar(last.getAltar()).lastUntilPortal(last.isUntilPortal()).build();
	}

	@Test
	public void leavingTheHugeRemainsWithTheLastLoadIsStuckTo()
	{
		// The estimate of the close moves by a second or two: "Fill your pouches", "Leave now" and "Wait inside" by turns.
		Instruction last = null;
		for (int close : new int[]{7, 6, 7, 5, 4, 6, 3, 5})
		{
			Snapshot s = game().location(Location.HUGE_REMAINS).runecraftLevel(69).power(950).essence(24).freeSlots(0).pouches(ImmutableList.of(new PouchState(PouchType.COLOSSAL, 2, 16, false)))
				.secondsToClose(close).portalOpen(true).portalSecondsRemaining(5).build();
			Instruction next = planner.plan(fed(s, last), MASS);
			assertTrue(close + ": " + next.getHeadline(), last == null || last.getStep() != Step.LEAVE_HUGE_REMAINS || next.getStep() == Step.LEAVE_HUGE_REMAINS);
			last = next;
		}
		assertEquals(Step.LEAVE_HUGE_REMAINS, last.getStep());
	}

	@Test
	public void aFullLoadIsNotTakenIntoTheLastPortalJustBeforeTheAltarsChange()
	{
		// Recorded, 7:15: 39 essence, 46 s to the close, earth and blood out of reach for their last second: "Enter the portal and
		// wait inside". Cosmic opened, and the load was handed in with time to spare.
		Snapshot s = game().runecraftLevel(70).power(920).secondsToClose(22).essence(23).freeSlots(0).fragments(20).secondsSinceStart(435)
			.pouches(ImmutableList.of(new PouchState(PouchType.COLOSSAL, 16, 16, false))).activeElemental(Altar.EARTH).activeCatalytic(Altar.BLOOD)
			.guardianTravelTicks(ImmutableMap.of(Altar.EARTH, 24, Altar.BLOOD, 24)).portalOpen(true).portalSecondsRemaining(25).build();
		for (Step last : new Step[]{Step.CRAFT_ESSENCE, Step.WAIT_FOR_ALTAR})
		{
			for (int change = 3; change >= 0; change--)
			{
				assertEquals(Step.WAIT_FOR_ALTAR, planner.plan(s.toBuilder().altarSecondsRemaining(change).lastStep(last).build(), MASS).getStep());
			}
			// Not with too little time for another altar.
			assertEquals(Step.ENTER_PORTAL, planner.plan(s.toBuilder().altarSecondsRemaining(2).secondsToClose(5).lastStep(last).build(), MASS).getStep());
		}
	}

	@Test
	public void repairingInsideTheLastPortalIsStaying()
	{
		Snapshot inside = game().location(Location.HUGE_REMAINS).runecraftLevel(70).magicLevel(76).power(930).portalOpen(true).portalSecondsRemaining(8)
			.pouchesWearing(ImmutableList.of("colossal")).lunarSpellbook(true).contactRunes(true).lastStep(Step.ENTER_PORTAL).build();
		// In with a full load, as no altar was near enough: "Repair your pouches", and two ticks later "Leave now, there is time for one more altar".
		Snapshot full = inside.toBuilder().essence(24).freeSlots(0).pouches(ImmutableList.of(new PouchState(PouchType.COLOSSAL, 16, 16, false))).build();
		// In with nothing, 7:39: "Repair your pouches" for a moment, then "Mine the huge remains".
		Snapshot empty = inside.toBuilder().essence(0).freeSlots(24).pouches(ImmutableList.of(new PouchState(PouchType.COLOSSAL, 0, 16, false))).build();
		for (Snapshot s : new Snapshot[]{full, empty})
		{
			Instruction last = null;
			boolean repairing = false;
			for (int close : new int[]{11, 8, 9, 7, 9, 6, 8, 5, 7, 4, 3})
			{
				Instruction next = planner.plan(fed(s, last).toBuilder().secondsToClose(close).build(), MASS);
				assertTrue(close + ": " + next.getHeadline(), !repairing || next.getStep() == Step.PRE_REPAIR_POUCHES);
				repairing = next.getStep() == Step.PRE_REPAIR_POUCHES;
				last = next;
			}
			assertTrue(repairing);
		}
	}

	@Test
	public void stonesAreHandedInBeforeAPortalAsTheRiftCloses()
	{
		// "Enter the portal and wait inside" with 18 stones, all lost in there.
		Snapshot s = game().phase(GamePhase.CLOSING).power(1000).secondsToClose(-1).secondsToRiftClose(12).elementalStones(18).portalOpen(true).portalSecondsRemaining(9)
			.travelTicks(ImmutableMap.of(Target.GREAT_GUARDIAN, 9, Target.PORTAL, 14)).build();
		for (Strategy strategy : new Strategy[]{Strategy.MASS, Strategy.GENERAL})
		{
			PlannerSettings c = PlannerSettings.builder().strategy(strategy).build();
			assertEquals(Step.POWER_UP, planner.plan(s, c).getStep());
			assertEquals(Step.POWER_UP, planner.plan(s.toBuilder().chargedCell(CellTier.WEAK).build(), c).getStep());
			assertEquals(Step.POWER_UP, planner.plan(s.toBuilder().portalSecondsRemaining(-1).build(), c).getStep());
			// Nor are they taken to an altar, which lets nobody in with them.
			Snapshot early = s.toBuilder().phase(GamePhase.ACTIVE).power(600).secondsToRiftClose(-1).secondsToClose(200).essence(18).freeSlots(3).portalSecondsRemaining(25)
				.pouches(ImmutableList.of(new PouchState(PouchType.COLOSSAL, 0, 16, false))).guardianTravelTicks(ImmutableMap.of(Altar.FIRE, 8, Altar.NATURE, 8)).build();
			assertNotEquals(Step.GO_TO_ALTAR, planner.plan(early, c).getStep());
			Snapshot hold = early.toBuilder().power(985).elementalStones(32).portalOpen(false).portalSecondsRemaining(-1).secondsSinceLastPortal(40).secondsToNextPortal(100).build();
			assertNotEquals(Step.GO_TO_ALTAR, planner.plan(hold, c).getStep());
		}
	}

	@Test
	public void aFullBagInTheLastSecondsDoesNotTurnBackAndForth()
	{
		Snapshot s = game().power(980).secondsToClose(19).essence(22).freeSlots(0).pouches(ImmutableList.of(new PouchState(PouchType.COLOSSAL, 16, 16, false))).portalOpen(true).portalSecondsRemaining(20)
			.altarSecondsRemaining(3).travelTicks(ImmutableMap.of(Target.PORTAL, 14, Target.GREAT_GUARDIAN, 9)).guardianTravelTicks(ImmutableMap.of(Altar.FIRE, 40, Altar.NATURE, 40)).build();
		for (Strategy strategy : new Strategy[]{Strategy.MASS, Strategy.GENERAL})
		{
			PlannerSettings c = PlannerSettings.builder().strategy(strategy).build();
			Instruction last = planner.plan(s, c);
			for (int i = 0; i < 5; i++)
			{
				Instruction next = planner.plan(fed(s, last), c);
				assertEquals(last.getStep(), next.getStep());
				last = next;
			}
		}
	}

	@Test
	public void aTripBegunBeforeThePortalIsNotCalledBack()
	{
		// "Enter the water portal guardian" with 15 essence, and a tick later "Craft 13 essence, then go to an altar".
		Snapshot s = game().runecraftLevel(69).activeElemental(Altar.WATER).essence(15).fragments(24).freeSlots(9).pouches(ImmutableList.of(new PouchState(PouchType.COLOSSAL, 0, 16, false)))
			.secondsToNextPortal(29).altarSecondsRemaining(6).travelTicks(ImmutableMap.of(Target.WORKBENCH, 1, Target.GREAT_GUARDIAN, 9)).guardianTravelTicks(ImmutableMap.of(Altar.WATER, 13, Altar.NATURE, 14))
			.lastStep(Step.CRAFT_ESSENCE).lastAltar(Altar.WATER).build();
		Instruction go = planner.plan(s, MASS);
		assertEquals(Step.GO_TO_ALTAR, go.getStep());
		Instruction on = planner.plan(fed(s.toBuilder().secondsToNextPortal(28).altarSecondsRemaining(5).build(), go), MASS);
		assertEquals(Step.GO_TO_ALTAR, on.getStep());
		assertEquals(go.getAltar(), on.getAltar());
		// With 7 on the way to one that shuts before the player is there: not sent to it.
		Snapshot shut = s.toBuilder().essence(7).freeSlots(17).altarSecondsRemaining(1).build();
		assertNotEquals(Step.GO_TO_ALTAR, planner.plan(shut, MASS).getStep());
		// Its talisman opens it all the same.
		Instruction talisman = planner.plan(s.toBuilder().essence(0).freeSlots(24).secondsToNextPortal(27).altarSecondsRemaining(1).talismans(ImmutableSet.of(Altar.WATER)).lastStep(Step.DEPOSIT_RUNES).lastAltar(null).build(), MASS);
		assertEquals(Altar.WATER, talisman.getAltar());
	}

	@Test
	public void noCellIsFetchedWithoutASlotForIt()
	{
		Snapshot s = game().power(990).secondsToClose(0).essence(24).freeSlots(0).pouches(ImmutableList.of(new PouchState(PouchType.COLOSSAL, 16, 16, false))).unchargedCells(0).weakCellTablePresent(true)
			.activeElemental(null).activeCatalytic(null).secondsToNextPortal(100).travelTicks(ImmutableMap.of(Target.UNCHARGED_CELL_TABLE, 40, Target.WEAK_CELL_TABLE, 40)).build();
		for (int cells : new int[]{0, 10})
		{
			Step step = planner.plan(s.toBuilder().unchargedCells(cells).build(), MASS).getStep();
			assertNotEquals(Step.PRE_TAKE_WEAK_CELL, step);
			assertNotEquals(Step.PRE_TAKE_CELLS, step);
		}
	}
}
