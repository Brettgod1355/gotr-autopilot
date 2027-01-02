package com.fabulousotter.gotr.overlay;

import com.fabulousotter.gotr.model.PouchType;
import com.fabulousotter.gotr.plan.Instruction;
import com.fabulousotter.gotr.plan.Planner;
import com.fabulousotter.gotr.plan.PlannerSettings;
import com.fabulousotter.gotr.plan.PouchRepair;
import com.fabulousotter.gotr.plan.Spell;
import com.fabulousotter.gotr.plan.Step;
import com.fabulousotter.gotr.plan.Strategy;
import com.fabulousotter.gotr.plan.Target;
import com.fabulousotter.gotr.state.GamePhase;
import com.fabulousotter.gotr.state.Location;
import com.fabulousotter.gotr.state.PouchState;
import com.fabulousotter.gotr.state.Snapshot;
import com.google.common.collect.ImmutableList;
import com.google.common.collect.ImmutableMap;
import net.runelite.api.widgets.Widget;
import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotEquals;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertSame;
import static org.junit.Assert.assertTrue;
import org.junit.Test;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

public class PouchRepairTest
{
	private static Widget widget(String text, Widget... children)
	{
		Widget widget = mock(Widget.class);
		when(widget.getText()).thenReturn(text);
		when(widget.getDynamicChildren()).thenReturn(children);
		return widget;
	}

	@Test
	public void theSpellNeedsItsLevelBookAndRunes()
	{
		Snapshot s = Snapshot.builder().location(Location.TEMPLE).phase(GamePhase.WAITING).lunarSpellbook(true).contactRunes(true).magicLevel(67)
			.pouches(ImmutableList.of(new PouchState(PouchType.GIANT, 0, 9, true))).build();
		Instruction cast = new Planner().plan(s, PlannerSettings.builder().build());
		assertEquals(Step.PRE_REPAIR_POUCHES, cast.getStep());
		assertEquals(Spell.ASTRAL_CONTACT, cast.getSpell());
		for (Snapshot cannot : new Snapshot[]{s.toBuilder().magicLevel(66).build(), s.toBuilder().lunarSpellbook(false).build(), s.toBuilder().contactRunes(false).build()})
		{
			Instruction walk = new Planner().plan(cannot.toBuilder().abyssalPearl(true).build(), PlannerSettings.builder().build());
			assertNull(walk.getSpell());
			assertEquals("Right-click Apprentice Cordelia and choose Repair", walk.getDetail());
		}
	}

	@Test
	public void withoutRunesOrAPearlOneIsFetched()
	{
		// Recorded: the pouch decayed in a game, "It will cost you 1 abyssal pearl to repair pouches" after it, and the next game had begun when the pearl was there.
		PlannerSettings c = PlannerSettings.builder().strategy(Strategy.MASS).depositRunes(true).build();
		Snapshot s = Snapshot.builder().location(Location.TEMPLE).phase(GamePhase.ENDED).pointsCredited(true).depositableRunes(2).unchargedCells(3)
			.pouches(ImmutableList.of(new PouchState(PouchType.COLOSSAL, 0, 35, true))).build();
		Planner planner = new Planner();
		assertEquals(Step.PRE_FETCH_PEARL, planner.plan(s, c).getStep());
		assertEquals(Target.ENTRANCE_BARRIER, planner.plan(s, c).getTarget());
		// Never before the points are in: they are lost to a player who is gone by then.
		for (Strategy strategy : Strategy.values())
		{
			Snapshot closing = s.toBuilder().phase(GamePhase.CLOSING).pointsCredited(false).maxPower(100).power(100).secondsToRiftClose(15).build();
			assertNotEquals(Step.PRE_FETCH_PEARL, planner.plan(closing, c.toBuilder().strategy(strategy).build()).getStep());
			assertEquals(Step.PRE_FETCH_PEARL, planner.plan(closing.toBuilder().pointsCredited(true).secondsToRiftClose(-1).build(), c.toBuilder().strategy(strategy).build()).getStep());
			assertNotEquals(Step.PRE_FETCH_PEARL, planner.plan(closing.toBuilder().phase(GamePhase.ACTIVE).power(50).secondsSinceStart(300).build(), c.toBuilder().strategy(strategy).build()).getStep());
		}
		// Not without the time for it, nor for whoever came back without one.
		Snapshot soon = s.toBuilder().phase(GamePhase.COUNTDOWN).secondsToStart(20).build();
		assertEquals(Step.DEPOSIT_RUNES, planner.plan(soon, c).getStep());
		assertEquals(Step.DEPOSIT_RUNES, planner.plan(s.toBuilder().noPearlToFetch(true).build(), c).getStep());
		Snapshot lobby = s.toBuilder().location(Location.LOBBY).build();
		assertEquals(Step.PRE_FETCH_PEARL, planner.plan(lobby, c).getStep());
		assertEquals(Step.IDLE_LOBBY, planner.plan(lobby.toBuilder().noPearlToFetch(true).build(), c).getStep());
		// The spell works out there as well.
		assertEquals(Spell.ASTRAL_CONTACT, planner.plan(lobby.toBuilder().lunarSpellbook(true).contactRunes(true).magicLevel(67).build(), c).getSpell());
		Instruction back = planner.plan(lobby.toBuilder().abyssalPearl(true).build(), c);
		assertEquals(Step.IDLE_LOBBY, back.getStep());
		assertTrue(back.getDetail(), back.getDetail().contains("have Apprentice Cordelia repair your pouches first"));
		// With the pearl the pouches come before the runes, and as the game begins as well.
		Snapshot pearl = soon.toBuilder().abyssalPearl(true).secondsToStart(5).build();
		assertEquals(Step.PRE_REPAIR_POUCHES, planner.plan(pearl, c).getStep());
		Snapshot begun = pearl.toBuilder().phase(GamePhase.ACTIVE).pointsCredited(false).secondsToStart(-1).secondsSinceStart(6).lastStep(Step.PRE_REPAIR_POUCHES).build();
		assertEquals(Step.PRE_REPAIR_POUCHES, planner.plan(begun, c).getStep());
		assertNotEquals(Step.PRE_REPAIR_POUCHES, planner.plan(begun.toBuilder().secondsSinceStart(40).build(), c).getStep());
		assertNotEquals(Step.PRE_REPAIR_POUCHES, planner.plan(begun.toBuilder().abyssalPearl(false).build(), c).getStep());
		// Solo has its defences to set up.
		assertNotEquals(Step.PRE_REPAIR_POUCHES, planner.plan(begun.toBuilder().lastStep(null).build(), c.toBuilder().strategy(Strategy.SOLO).build()).getStep());
	}

	@Test
	public void theTripForARepairIsSaidInTimeAndHeldTo()
	{
		// Recorded: fully charged with a pouch nearly worn and no runes, sent to the remains, "Go out" 19 s later, and back to the remains on the way out.
		PlannerSettings c = PlannerSettings.builder().strategy(Strategy.MASS).depositRunes(true).build();
		Planner planner = new Planner();
		Snapshot charged = Snapshot.builder().location(Location.TEMPLE).phase(GamePhase.CLOSING).maxPower(100).power(100).secondsToRiftClose(15).freeSlots(10)
			.lunarSpellbook(true).magicLevel(73).pouches(ImmutableList.of(new PouchState(PouchType.COLOSSAL, 0, 16, false))).pouchesWearing(ImmutableList.of("colossal")).build();
		assertEquals(Step.DEPOSIT_RUNES, planner.plan(charged.toBuilder().depositableRunes(2).build(), c).getStep());
		Instruction ready = planner.plan(charged, c);
		assertEquals(Step.WAIT_TO_LEAVE, ready.getStep());
		assertEquals("Get ready to go out for Astral Contact runes", ready.getHeadline());
		assertEquals("Wait by the barrier until it is safe to exit, in ~15s - You get your points when the rift closes", ready.getDetail());
		assertEquals(Target.ENTRANCE_BARRIER, ready.getTarget());
		// With the runes there is no trip.
		assertEquals(Step.PRE_REPAIR_POUCHES, planner.plan(charged.toBuilder().contactRunes(true).build(), c).getStep());
		Snapshot closed = charged.toBuilder().phase(GamePhase.ENDED).power(0).pointsCredited(true).secondsToRiftClose(-1).lastStep(ready.getStep()).build();
		assertEquals(Step.PRE_FETCH_PEARL, planner.plan(closed, c).getStep());
		Snapshot countdown = closed.toBuilder().phase(GamePhase.COUNTDOWN).secondsToStart(30).travelTicks(ImmutableMap.of(Target.ENTRANCE_BARRIER, 20)).build();
		assertNotEquals("begun this late it would not be done in time", Step.PRE_FETCH_PEARL, planner.plan(countdown, c).getStep());
		Snapshot onTheWay = countdown.toBuilder().lastStep(Step.PRE_FETCH_PEARL).build();
		assertEquals(Step.PRE_FETCH_PEARL, planner.plan(onTheWay, c).getStep());
		assertEquals(Step.PRE_FETCH_PEARL, planner.plan(onTheWay.toBuilder().location(Location.LOBBY).secondsToStart(10).build(), c).getStep());
		assertNotEquals("no time to get out", Step.PRE_FETCH_PEARL, planner.plan(onTheWay.toBuilder().secondsToStart(3).build(), c).getStep());
	}

	@Test
	public void theTripForARepairComesBeforeWaitingInThePortal()
	{
		// Recorded: a portal open as the rift was charged, a pouch nearly worn and no runes, and "Enter the portal and wait inside".
		Planner planner = new Planner();
		for (Strategy strategy : new Strategy[]{Strategy.MASS, Strategy.GENERAL})
		{
			PlannerSettings c = PlannerSettings.builder().strategy(strategy).depositRunes(true).build();
			Snapshot charged = Snapshot.builder().location(Location.TEMPLE).phase(GamePhase.CLOSING).maxPower(100).power(100).secondsToRiftClose(15).portalOpen(true).portalSecondsRemaining(20).freeSlots(10)
				.anyPortalThisGame(true).altarVisitedThisGame(true).lunarSpellbook(true).magicLevel(73).pouches(ImmutableList.of(new PouchState(PouchType.COLOSSAL, 0, 16, false)))
				.pouchesWearing(ImmutableList.of("colossal")).build();
			assertEquals("Get ready to go out for Astral Contact runes", planner.plan(charged, c).getHeadline());
			assertEquals(Step.ENTER_PORTAL, planner.plan(charged.toBuilder().contactRunes(true).unchargedCells(10).build(), c).getStep());
			assertEquals(Step.ENTER_PORTAL, planner.plan(charged.toBuilder().pouchesWearing(ImmutableList.of()).unchargedCells(10).build(), c).getStep());
			// Just before it is charged as well, once the runes and stones are in.
			Snapshot nearly = charged.toBuilder().phase(GamePhase.ACTIVE).power(99).secondsToRiftClose(-1).secondsToClose(3).secondsSinceStart(435).build();
			assertEquals("Wait by the barrier until it is safe to exit, in ~22s - You get your points when the rift closes", planner.plan(nearly, c).getDetail());
			assertEquals("Deposit your runes", planner.plan(nearly.toBuilder().depositableRunes(2).build(), c).getHeadline());
			assertEquals(Step.POWER_UP, planner.plan(nearly.toBuilder().catalyticStones(20).build(), c).getStep());
			// Out with the points in, also with the portal still open; not with the next game about to start.
			Snapshot closed = charged.toBuilder().phase(GamePhase.ENDED).power(0).pointsCredited(true).secondsToRiftClose(-1).build();
			assertEquals(Step.PRE_FETCH_PEARL, planner.plan(closed, c).getStep());
			assertEquals(Step.ENTER_PORTAL, planner.plan(closed.toBuilder().phase(GamePhase.COUNTDOWN).secondsToStart(20).unchargedCells(10).build(), c).getStep());
			// Inside already: out again while there is time.
			for (Snapshot s : new Snapshot[]{charged, closed})
			{
				Instruction leave = planner.plan(s.toBuilder().location(Location.HUGE_REMAINS).build(), c);
				assertEquals(Step.LEAVE_HUGE_REMAINS, leave.getStep());
				assertEquals("Then go out for Astral Contact runes: you have a pouch to repair", leave.getDetail());
			}
			assertEquals(Step.WAIT_FOR_PORTAL, planner.plan(closed.toBuilder().location(Location.HUGE_REMAINS).phase(GamePhase.COUNTDOWN).secondsToStart(30).build(), c).getStep());
		}
	}

	@Test
	public void insideThePortalNothingIsSaidOfARepairThatCannotBeDoneThere()
	{
		PlannerSettings c = PlannerSettings.builder().strategy(Strategy.MASS).build();
		Snapshot s = Snapshot.builder().location(Location.HUGE_REMAINS).phase(GamePhase.CLOSING).maxPower(100).power(100).secondsToRiftClose(10).portalOpen(true).portalSecondsRemaining(14)
			.lunarSpellbook(true).magicLevel(73).pouches(ImmutableList.of(new PouchState(PouchType.COLOSSAL, 0, 16, false))).pouchesWearing(ImmutableList.of("colossal")).unchargedCells(10).noPearlToFetch(true).build();
		Planner planner = new Planner();
		for (Location at : new Location[]{Location.HUGE_REMAINS, Location.TEMPLE})
		{
			assertEquals(at == Location.TEMPLE ? Step.ENTER_PORTAL : Step.WAIT_FOR_PORTAL, planner.plan(s.toBuilder().location(at).build(), c).getStep());
			assertFalse(planner.plan(s.toBuilder().location(at).build(), c).getDetail().contains("worn"));
		}
		// With the runes it can be.
		assertEquals(Spell.ASTRAL_CONTACT, planner.plan(s.toBuilder().contactRunes(true).build(), c).getSpell());
	}

	@Test
	public void theWayOfRepairingCanBeChosen()
	{
		PlannerSettings any = PlannerSettings.builder().strategy(Strategy.MASS).build();
		PlannerSettings pearls = any.toBuilder().pouchRepair(PouchRepair.PEARLS).build(), spell = any.toBuilder().pouchRepair(PouchRepair.ASTRAL_CONTACT).build();
		Planner planner = new Planner();
		Snapshot nearly = Snapshot.builder().location(Location.TEMPLE).phase(GamePhase.ENDED).pointsCredited(true).unchargedCells(10)
			.pouches(ImmutableList.of(new PouchState(PouchType.COLOSSAL, 0, 40, false))).pouchesWearing(ImmutableList.of("colossal")).build();
		Snapshot worn = nearly.toBuilder().pouches(ImmutableList.of(new PouchState(PouchType.COLOSSAL, 0, 35, true))).pouchesWearing(ImmutableList.of()).build();
		for (Snapshot s : new Snapshot[]{nearly, worn})
		{
			// Both at hand: each gets the one chosen, and nobody who can cast it needs a pearl.
			Snapshot both = s.toBuilder().lunarSpellbook(true).contactRunes(true).magicLevel(67).abyssalPearl(true).abyssalPearls(3).build();
			assertEquals(Spell.ASTRAL_CONTACT, planner.plan(both, any).getSpell());
			assertEquals(Spell.ASTRAL_CONTACT, planner.plan(both, spell).getSpell());
			assertEquals(Target.APPRENTICE_CORDELIA, planner.plan(both, pearls).getTarget());
			// Neither.
			for (Location at : new Location[]{Location.TEMPLE, Location.LOBBY})
			{
				Snapshot none = s.toBuilder().location(at).build();
				assertEquals(Step.PRE_FETCH_PEARL, planner.plan(none, pearls).getStep());
				assertEquals(Step.PRE_FETCH_PEARL, planner.plan(none, any).getStep());
				assertNotEquals(Step.PRE_FETCH_PEARL, planner.plan(none, spell).getStep());
				// Out once already, or a pearl in hand that is not wanted.
				assertNotEquals(Step.PRE_FETCH_PEARL, planner.plan(none.toBuilder().noPearlToFetch(true).build(), pearls).getStep());
				assertNotEquals(Step.PRE_REPAIR_POUCHES, planner.plan(none.toBuilder().abyssalPearl(true).abyssalPearls(3).build(), spell).getStep());
			}
			// The runes alone are missing: they come from the bank, if the spell is wanted.
			Snapshot chest = s.toBuilder().location(Location.LOBBY).lunarSpellbook(true).magicLevel(67).build();
			for (PlannerSettings c : new PlannerSettings[]{any, spell})
			{
				assertEquals("Get runes for Astral Contact", planner.plan(chest, c).getHeadline());
				assertEquals(c == any, planner.plan(chest, c).getDetail().contains("pearl"));
				assertNotEquals(Step.PRE_FETCH_PEARL, planner.plan(chest.toBuilder().noPearlToFetch(true).build(), c).getStep());
				assertEquals(Step.PRE_REPAIR_POUCHES, planner.plan(chest.toBuilder().contactRunes(true).build(), c).getStep());
			}
			assertEquals("Get an abyssal pearl for your pouches", planner.plan(chest, pearls).getHeadline());
			// Not for one nearly worn with the game about to start.
			assertEquals(s == worn, planner.plan(chest.toBuilder().secondsToStart(20).build(), any).getStep() == Step.PRE_FETCH_PEARL);
			// What the spell still needs is said.
			String pouch = "Your colossal pouch is " + (s == worn ? "" : "nearly ") + "worn: repair it before the game if you can. Astral Contact needs ";
			assertTrue(planner.plan(s.toBuilder().magicLevel(66).build(), spell).getDetail().endsWith(pouch + "67 Magic"));
			assertTrue(planner.plan(s.toBuilder().magicLevel(67).contactRunes(true).build(), spell).getDetail().endsWith(pouch + "the Lunar spellbook"));
			Instruction runes = planner.plan(s.toBuilder().magicLevel(67).lunarSpellbook(true).build(), spell);
			assertEquals("Go out for Astral Contact runes", runes.getHeadline());
			assertTrue(planner.plan(s.toBuilder().magicLevel(67).lunarSpellbook(true).noPearlToFetch(true).build(), spell).getDetail().endsWith(pouch + "an astral, a cosmic and two air runes"));
			assertTrue(planner.plan(s.toBuilder().magicLevel(99).build(), spell).getDetail().endsWith(pouch + "the Lunar spellbook and an astral, a cosmic and two air runes"));
		}
		// Nor before the points are in.
		assertNotEquals(Step.PRE_FETCH_PEARL, planner.plan(nearly.toBuilder().phase(GamePhase.CLOSING).pointsCredited(false).secondsToRiftClose(15).build(), pearls).getStep());
		assertNotEquals(Step.PRE_FETCH_PEARL, planner.plan(nearly.toBuilder().phase(GamePhase.COUNTDOWN).secondsToStart(20).build(), pearls).getStep());
	}

	@Test
	public void onlyTheExactLineIsFound()
	{
		Widget repair = widget("<col=ffffff>Can you repair my pouches?</col>");
		Widget options = widget("Select an option", widget("Can I have a new essence pouch?"), repair, widget("Can you repair my broken Staff of Iban?"));
		assertSame(repair, PouchRepairOverlay.find(options, "Can you repair my pouches?", 1));
		assertNull(PouchRepairOverlay.find(options, "I need your help with something.", 1));
		when(repair.isHidden()).thenReturn(true);
		assertNull(PouchRepairOverlay.find(options, "Can you repair my pouches?", 1));
		assertNull(PouchRepairOverlay.find(null, "Dark Mage", 4));
	}
}
