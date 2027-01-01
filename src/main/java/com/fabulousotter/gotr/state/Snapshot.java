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

import com.fabulousotter.gotr.model.Alignment;
import com.fabulousotter.gotr.model.Altar;
import com.fabulousotter.gotr.model.CellTier;
import com.fabulousotter.gotr.plan.Step;
import com.fabulousotter.gotr.plan.Target;
import com.google.common.collect.ImmutableList;
import com.google.common.collect.ImmutableMap;
import com.google.common.collect.ImmutableSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import javax.annotation.Nullable;
import lombok.Builder;
import lombok.Value;
import net.runelite.api.coords.WorldPoint;

/**
 * Planner input captured once per game tick. Times are seconds; -1 means unknown.
 */
@Value
@Builder(toBuilder = true)
public class Snapshot
{
	public static final Snapshot OUTSIDE = Snapshot.builder().build();
	private static final int MAGIC_IMBUE_LEVEL = 82;
	private static final int ASTRAL_CONTACT_LEVEL = 67;

	@Builder.Default
	Location location = Location.OUTSIDE;
	@Nullable
	Altar altarRoom;
	// Tiles still to walk to the altar inside one; 0 if unknown.
	int altarDistance;
	@Nullable
	WorldPoint playerLocation;

	@Builder.Default
	GamePhase phase = GamePhase.WAITING;
	@Builder.Default
	int secondsToStart = -1;
	@Builder.Default
	int secondsSinceStart = -1;
	@Builder.Default
	int secondsToNextGame = -1;
	int elementalEnergy;
	int catalyticEnergy;
	int power;
	int maxPower;
	@Nullable
	Altar activeElemental;
	@Nullable
	Altar activeCatalytic;
	@Builder.Default
	int altarSecondsRemaining = -1;
	boolean portalOpen;
	@Builder.Default
	int portalSecondsRemaining = -1;
	@Nullable
	String portalDirection;
	@Builder.Default
	int secondsSinceLastPortal = -1;
	@Builder.Default
	int secondsToNextPortal = -1;
	boolean anyPortalThisGame;
	// Whether the player has been inside an altar this game: the opening run is over.
	boolean altarVisitedThisGame;
	// The Great Guardian's power in percent as the player came in to a game under way; -1 when there from the start.
	@Builder.Default
	int joinedPercent = -1;
	// Cells give no more energy this game: the game allows 450 for them.
	boolean cellEnergyCapped;
	int guardiansActive;
	// Fewer stand than did earlier in this game.
	boolean guardianFallen;
	// Tiers of the guardians seen so far that still stand; may be fewer than guardiansActive.
	@Builder.Default
	List<CellTier> guardianTiers = ImmutableList.of();
	// The same with the health of each, the weakest first.
	@Builder.Default
	List<GuardianState> guardians = ImmutableList.of();
	// The lowest health last seen of those, in percent; -1 unknown.
	@Builder.Default
	int guardianHealth = -1;
	@Builder.Default
	int guardiansMax = 10;

	int fragments;
	int essence;
	int elementalStones;
	int catalyticStones;
	int polyElementalStones;
	int polyCatalyticStones;
	@Nullable
	CellTier chargedCell;
	int unchargedCells;
	boolean chisel;
	boolean pickaxe;
	int freeSlots;
	@Builder.Default
	Set<Altar> talismans = ImmutableSet.of();
	// Base runes whose ordinary talisman is carried, for combination runes without Magic Imbue.
	@Builder.Default
	Set<Altar> combinationTalismans = ImmutableSet.of();
	int depositableRunes;
	// The same runes by lower-case name ("earth", "astral").
	@Builder.Default
	List<String> runesToDeposit = ImmutableList.of();
	// Runes carried whose inventory slots are locked in the game, by name: the deposit pool leaves them.
	@Builder.Default
	List<String> lockedRunes = ImmutableList.of();
	// Runes carried that the settings say to keep, whose slots are not locked yet: name by item id.
	@Builder.Default
	Map<Integer, String> runesToLock = ImmutableMap.of();
	@Nullable
	Altar baseRune;
	int baseRuneCount;
	@Builder.Default
	List<PouchState> pouches = ImmutableList.of();
	// Pouches that may start to hold less during the next game, by lower-case name ("medium").
	@Builder.Default
	List<String> pouchesWearing = ImmutableList.of();

	boolean bindingNecklaceWorn;
	int necklaceCharges;
	boolean magicImbueActive;
	boolean lunarSpellbook;
	// The runes for one Astral Contact, carried, in the rune pouch or from a staff.
	boolean contactRunes;
	boolean abyssalPearl;
	int abyssalPearls;
	// One was handed over in the temple before the game, and the player has not been out since.
	boolean pearlSpent;
	// The player has been out of the temple with a pouch to repair, and came back without a pearl for it.
	boolean noPearlToFetch;
	@Builder.Default
	int runecraftLevel = 1;
	@Builder.Default
	int agilityLevel = 1;
	@Builder.Default
	int magicLevel = 1;
	@Builder.Default
	Set<Altar> questLockedAltars = ImmutableSet.of();

	@Builder.Default
	List<BarrierState> barriers = ImmutableList.of();
	@Builder.Default
	List<WorldPoint> emptyTiles = ImmutableList.of();
	@Builder.Default
	List<WorldPoint> brokenTiles = ImmutableList.of();
	@Builder.Default
	Map<Altar, WorldPoint> portalGuardians = ImmutableMap.of();
	// Retain the previous target to avoid switching as distances change.
	@Nullable
	WorldPoint chosenTile;
	// Preserve in-progress actions when timing estimates fluctuate.
	@Nullable
	Step lastStep;
	@Nullable
	Target lastTarget;
	@Nullable
	Altar lastAltar;
	boolean lastUntilPortal;
	/** Solo: the player has waited long enough for a better altar with a load in hand. */
	boolean altarWaitOver;
	boolean weakCellTablePresent;

	@Builder.Default
	int savedElementalPoints = -1;
	@Builder.Default
	int savedCatalyticPoints = -1;
	boolean pointsCredited;
	// The last game ended with the Great Guardian defeated: no points come of it.
	boolean gameLost;
	// In the minigame since a game that has been played, as opposed to having come in after it.
	boolean playedGame;

	// Measured throughput (per game tick) and the crowd's projected rift close.
	@Builder.Default
	double fragmentsPerTick = 0.6;
	@Builder.Default
	double partsPerTick = 0.4;
	@Builder.Default
	double craftPerTick = 1.0;
	@Builder.Default
	double hugePerTick = 1.3;
	/** From fully charged to the rift closing: 32 ticks in every recorded game. Power-ups count until then. */
	public static final int FULL_TO_CLOSE_TICKS = 32;

	// Until fully charged, from the crowd's rate; the rift closes 19 s after that.
	@Builder.Default
	int secondsToClose = -1;
	// Once fully charged: until the rift closes, as power-ups still count until then.
	@Builder.Default
	int secondsToRiftClose = -1;
	// Walking distances are in tiles; absent entries are unknown.
	@Builder.Default
	Map<Target, Integer> travelTicks = ImmutableMap.of();
	@Builder.Default
	Map<Altar, Integer> guardianTravelTicks = ImmutableMap.of();
	// Distance in tiles to each barrier's cell tile, and from there to the workbench, with a cell in hand.
	@Builder.Default
	Map<WorldPoint, Integer> barrierTicks = ImmutableMap.of();
	@Builder.Default
	Map<WorldPoint, Integer> barrierReturnTicks = ImmutableMap.of();
	// Remains-to-workbench distance in tiles.
	@Builder.Default
	Map<Target, Integer> returnTicks = ImmutableMap.of();
	// Distance in tiles from each errand to the open portal.
	@Builder.Default
	Map<Target, Integer> portalTicks = ImmutableMap.of();

	public int pouchStored()
	{
		int n = 0;
		for (PouchState pouch : pouches)
		{
			n += pouch.getStored();
		}
		return n;
	}

	public int pouchSpace()
	{
		int n = 0;
		for (PouchState pouch : pouches)
		{
			n += pouch.space();
		}
		return n;
	}

	public boolean anyPouchDegraded()
	{
		for (PouchState pouch : pouches)
		{
			if (pouch.isDegraded())
			{
				return true;
			}
		}
		return false;
	}

	public int essenceTotal()
	{
		return essence + pouchStored();
	}

	public int capacity()
	{
		return freeSlots + pouchSpace();
	}

	public int stonesTotal()
	{
		return elementalStones + catalyticStones + polyElementalStones + polyCatalyticStones;
	}

	public boolean hasStones()
	{
		return stonesTotal() > 0;
	}

	public int energy(Alignment alignment)
	{
		return alignment == Alignment.ELEMENTAL ? elementalEnergy : catalyticEnergy;
	}

	/** With the stones in hand handed in: two for each, three for one of a combination rune. */
	public int energyWithStones(Alignment alignment)
	{
		return alignment == Alignment.ELEMENTAL ? elementalEnergy + 2 * elementalStones + 3 * polyElementalStones
			: catalyticEnergy + 2 * catalyticStones + 3 * polyCatalyticStones;
	}

	public int savedPoints(Alignment alignment)
	{
		return alignment == Alignment.ELEMENTAL ? savedElementalPoints : savedCatalyticPoints;
	}

	public int powerPercent()
	{
		return maxPower <= 0 ? 0 : (int) Math.round(100.0 * power / maxPower);
	}

	// The Dark Mage does it for nothing, Apprentice Cordelia for an abyssal pearl.
	public boolean canRepairPouches()
	{
		return canCastAstralContact() || abyssalPearl;
	}

	public boolean canCastMagicImbue()
	{
		return lunarSpellbook && magicLevel >= MAGIC_IMBUE_LEVEL;
	}

	public boolean canCastAstralContact()
	{
		return contactRunes && knowsAstralContact();
	}

	/** All it takes but the runes. */
	public boolean knowsAstralContact()
	{
		return lunarSpellbook && magicLevel >= ASTRAL_CONTACT_LEVEL;
	}

	/** What the player lacks for Astral Contact, named for the panel. */
	public List<String> missingForAstralContact()
	{
		if (magicLevel < ASTRAL_CONTACT_LEVEL)
		{
			return ImmutableList.of(ASTRAL_CONTACT_LEVEL + " Magic");
		}
		ImmutableList.Builder<String> missing = ImmutableList.builder();
		if (!lunarSpellbook)
		{
			missing.add("the Lunar spellbook");
		}
		if (!contactRunes)
		{
			missing.add("an astral, a cosmic and two air runes");
		}
		return missing.build();
	}

	public boolean energyCapped()
	{
		return (elementalEnergy >= 1000 && catalyticEnergy >= 1000) || elementalEnergy + catalyticEnergy >= 1200;
	}
}
