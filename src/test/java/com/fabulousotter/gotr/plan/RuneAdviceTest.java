package com.fabulousotter.gotr.plan;

import com.fabulousotter.gotr.model.Altar;
import com.fabulousotter.gotr.model.PouchType;
import com.fabulousotter.gotr.state.GamePhase;
import com.fabulousotter.gotr.state.Location;
import com.fabulousotter.gotr.state.PouchState;
import com.fabulousotter.gotr.state.Snapshot;
import com.google.common.collect.ImmutableList;
import com.google.common.collect.ImmutableMap;
import com.google.common.collect.ImmutableSet;
import net.runelite.api.gameval.ItemID;
import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;
import org.junit.Test;

public class RuneAdviceTest
{
	private static final PlannerSettings SETTINGS = PlannerSettings.builder().combinationRunes(true).depositRunes(true).build();

	private final Planner planner = new Planner();

	private static Snapshot.SnapshotBuilder atFireAltar()
	{
		return Snapshot.builder().location(Location.ALTAR_ROOM).phase(GamePhase.ACTIVE).altarRoom(Altar.FIRE)
			.essence(20).runecraftLevel(85).baseRune(Altar.AIR).baseRuneCount(500)
			.bindingNecklaceWorn(true).necklaceCharges(10);
	}

	@Test
	public void imbueNeedsTheLevel()
	{
		Instruction cast = planner.plan(atFireAltar().lunarSpellbook(true).magicLevel(82).build(), SETTINGS);
		assertEquals("Craft smoke runes", cast.getHeadline());
		assertEquals("Cast Magic Imbue, then use air runes on the altar", cast.getDetail());
		Instruction plain = planner.plan(atFireAltar().lunarSpellbook(true).magicLevel(81).build(), SETTINGS);
		assertEquals("Craft at the fire altar", plain.getHeadline());
	}

	@Test
	public void theSpellIsPointedAtOnlyWhenItIsTheNextThingToDo()
	{
		Snapshot s = atFireAltar().lunarSpellbook(true).magicLevel(82).build();
		assertEquals(Spell.MAGIC_IMBUE, planner.plan(s, SETTINGS).getSpell());
		assertNull(planner.plan(s.toBuilder().magicImbueActive(true).build(), SETTINGS).getSpell());
		assertNull(planner.plan(s.toBuilder().magicLevel(81).build(), SETTINGS).getSpell());
		assertNull(planner.plan(s.toBuilder().bindingNecklaceWorn(false).build(), SETTINGS).getSpell());
		assertNull(planner.plan(s.toBuilder().lunarSpellbook(false).combinationTalismans(ImmutableSet.of(Altar.AIR)).build(), SETTINGS).getSpell());
		Snapshot emptyFirst = s.toBuilder().essence(0).pouches(ImmutableList.of(new PouchState(PouchType.GIANT, 12, 12, false))).build();
		assertNull(planner.plan(emptyFirst, SETTINGS).getSpell());
	}

	@Test
	public void anActiveImbueIsUsedWhateverTheLevelNow()
	{
		Instruction next = planner.plan(atFireAltar().lunarSpellbook(true).magicLevel(80).magicImbueActive(true).build(), SETTINGS);
		assertEquals("Use air runes on the altar", next.getDetail());
	}

	@Test
	public void aTalismanNeedsNoMagicLevel()
	{
		Instruction next = planner.plan(atFireAltar().combinationTalismans(ImmutableSet.of(Altar.AIR)).magicLevel(1).build(), SETTINGS);
		assertEquals("Craft smoke runes", next.getHeadline());
		assertEquals("Use your air talisman on the altar", next.getDetail());
		assertEquals(ImmutableSet.of(ItemID.AIR_TALISMAN), next.getItems());
	}

	@Test
	public void aPortalTalismanIsNotAnIngredient()
	{
		Instruction next = planner.plan(atFireAltar().talismans(ImmutableSet.of(Altar.AIR)).magicLevel(99).build(), SETTINGS);
		assertEquals("Craft at the fire altar", next.getHeadline());
	}

	@Test
	public void thePouchNoteIsItsOwnLine()
	{
		Instruction next = planner.plan(atFireAltar().lunarSpellbook(true).magicLevel(90)
			.pouches(ImmutableList.of(new PouchState(PouchType.GIANT, 12, 12, false))).build(), SETTINGS);
		assertEquals("Cast Magic Imbue, then use air runes on the altar - 12 more in pouches", next.getDetail());
	}

	@Test
	public void depositAdviceSaysThePoolTakesUnlockedRunes()
	{
		Snapshot s = Snapshot.builder().location(Location.TEMPLE).phase(GamePhase.WAITING).depositableRunes(1)
			.baseRune(Altar.AIR).baseRuneCount(500).build();
		String lock = "To keep your air runes, lock their slot first - The pool takes every unlocked rune";
		assertEquals(lock, planner.plan(s, SETTINGS).getDetail());
		Instruction beforePortal = planner.plan(s.toBuilder().portalOpen(true).portalSecondsRemaining(60).build(), SETTINGS);
		assertEquals(Step.DEPOSIT_RUNES, beforePortal.getStep());
		assertEquals(lock, beforePortal.getDetail());
	}

	@Test
	public void lockedRunesNeedNoReminder()
	{
		Snapshot s = Snapshot.builder().location(Location.TEMPLE).phase(GamePhase.WAITING).depositableRunes(2)
			.runesToDeposit(ImmutableList.of("fire", "earth")).baseRune(Altar.AIR).baseRuneCount(500).lockedRunes(ImmutableList.of("air", "law")).build();
		Instruction next = planner.plan(s, SETTINGS);
		assertEquals(Step.DEPOSIT_RUNES, next.getStep());
		assertEquals("Deposit your runes", next.getHeadline());
		assertEquals("Your fire and earth runes are not locked", next.getDetail());
	}

	@Test
	public void runesToKeepAreLockedAtTheBankOutside()
	{
		Snapshot s = Snapshot.builder().location(Location.LOBBY).phase(GamePhase.ACTIVE).depositableRunes(2)
			.runesToDeposit(ImmutableList.of("fire", "earth")).runesToLock(ImmutableMap.of(556, "air")).build();
		Instruction next = planner.plan(s, SETTINGS);
		assertEquals(Step.LOCK_RUNES, next.getStep());
		assertEquals(Target.BANK_CHEST, next.getTarget());
		assertEquals("Lock your air runes at the bank", next.getHeadline());
		assertEquals("Open the bank, then right-click the runes", next.getHow());
		assertTrue(next.getLock().contains(556));
		// What is kept is the stones, with "Do not power up yet" over the Great Guardian.
		assertTrue(next.getKeep().isEmpty());
		Instruction locked = planner.plan(s.toBuilder().runesToLock(ImmutableMap.of()).lockedRunes(ImmutableList.of("air")).build(), SETTINGS);
		assertEquals(Step.IDLE_LOBBY, locked.getStep());
		assertEquals("A game is in progress - Your fire and earth runes are not locked: the deposit pool will take them", locked.getDetail());
		// Nothing to say with depositing turned off, nor anywhere else in the game.
		assertEquals("A game is in progress", planner.plan(s, SETTINGS.toBuilder().depositRunes(false).build()).getDetail());
		assertEquals(Step.NOT_IN_GAME, planner.plan(s.toBuilder().location(Location.OUTSIDE).build(), SETTINGS).getStep());
	}

	@Test
	public void runesToKeepAreLockedBeforeTheDeposit()
	{
		// Recorded: "air" listed but not locked, with fire and earth runes carried too, and only told to deposit.
		Snapshot s = Snapshot.builder().location(Location.TEMPLE).phase(GamePhase.COUNTDOWN).secondsToStart(30).depositableRunes(2)
			.runesToDeposit(ImmutableList.of("fire", "earth")).baseRune(Altar.AIR).baseRuneCount(500)
			.runesToLock(ImmutableMap.of(556, "air")).build();
		Instruction next = planner.plan(s, SETTINGS);
		assertEquals("Lock your air runes, then deposit the rest", next.getHeadline());
		assertEquals("Right-click the pool and choose Deposit-items", next.getHow());
		assertTrue(next.getLock().contains(556));
		assertTrue(next.getKeep().isEmpty());
		// Nothing to deposit yet: only with time for it, and never with depositing turned off.
		Snapshot alone = s.toBuilder().depositableRunes(0).runesToDeposit(ImmutableList.of()).secondsToStart(50).build();
		assertEquals("Lock your air runes", planner.plan(alone, SETTINGS).getHeadline());
		assertEquals(Step.PRE_TAKE_CELLS, planner.plan(alone.toBuilder().secondsToStart(30).build(), SETTINGS).getStep());
		assertEquals(Step.PRE_TAKE_CELLS, planner.plan(alone, SETTINGS.toBuilder().depositRunes(false).build()).getStep());
	}

	@Test
	public void nothingToKeepNeedsNoWarning()
	{
		Snapshot s = Snapshot.builder().location(Location.TEMPLE).phase(GamePhase.WAITING).depositableRunes(1).build();
		assertTrue(planner.plan(s, SETTINGS).getDetail().isEmpty());
	}
}
