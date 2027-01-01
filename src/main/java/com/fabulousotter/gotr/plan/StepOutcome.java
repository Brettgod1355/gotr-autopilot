/*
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
package com.fabulousotter.gotr.plan;

import com.fabulousotter.gotr.model.Alignment;
import com.fabulousotter.gotr.model.Altar;
import com.fabulousotter.gotr.model.CellTier;
import com.fabulousotter.gotr.state.BarrierState;
import com.fabulousotter.gotr.state.GamePhase;
import com.fabulousotter.gotr.state.Location;
import com.fabulousotter.gotr.state.PouchState;
import com.fabulousotter.gotr.state.Snapshot;
import com.google.common.collect.ImmutableList;
import com.google.common.collect.ImmutableMap;
import java.util.ArrayList;
import java.util.List;
import javax.annotation.Nullable;
import net.runelite.api.coords.WorldPoint;

/**
 * The game as it stands once a solo step is done, to plan the one after it. Only for steps whose
 * follow-up can be told: where the cell of an altar goes, and setting up before a game.
 */
final class StepOutcome
{
	// Where the altars bring the player back to.
	private static final WorldPoint BACK_FROM_ALTAR = new WorldPoint(3615, 9491, 0);
	private static final int NEW_BARRIER_PERCENT = 40;
	// What a weak cell gives a weak barrier.
	private static final int WEAK_CELL_PERCENT = 20;
	// A step of the setup takes no longer than this.
	private static final int SETUP_STEP_SECONDS = 15;

	private StepOutcome()
	{
	}

	@Nullable
	static Snapshot of(Snapshot s, Instruction now)
	{
		Snapshot.SnapshotBuilder after = s.toBuilder().lastStep(now.getStep()).lastTarget(now.getTarget()).lastAltar(now.getAltar())
			.lastUntilPortal(now.isUntilPortal());
		CellTier cell = s.getChargedCell();
		switch (now.getStep())
		{
			case CRAFT_RUNES:
			case LEAVE_ALTAR:
				return s.getAltarRoom() == null ? null : outOfAltar(s, now.getStep() == Step.CRAFT_RUNES, after);
			case POWER_UP:
				boolean won = s.getMaxPower() > 0 && s.getPower() + s.stonesTotal() >= s.getMaxPower();
				return after.elementalEnergy(s.energyWithStones(Alignment.ELEMENTAL)).catalyticEnergy(s.energyWithStones(Alignment.CATALYTIC))
					.phase(won ? GamePhase.CLOSING : s.getPhase()).power(Math.min(s.getMaxPower(), s.getPower() + s.stonesTotal()))
					.elementalStones(0).catalyticStones(0).polyElementalStones(0).polyCatalyticStones(0).freeSlots(s.getFreeSlots() + 1).build();
			case PRE_TAKE_CELLS:
				return after.unchargedCells(10).build();
			case PRE_TAKE_WEAK_CELL:
				return after.chargedCell(CellTier.WEAK).freeSlots(Math.max(0, s.getFreeSlots() - 1)).build();
			case PRE_BUILD_GUARDIAN:
				return cell == null ? null : after.chargedCell(null).freeSlots(s.getFreeSlots() + 1).guardiansActive(s.getGuardiansActive() + 1)
					.guardianTiers(ImmutableList.<CellTier>builder().addAll(s.getGuardianTiers()).add(cell).build()).build();
			case PRE_BUILD_BARRIER:
				return cell == null || now.getLocation() == null ? null : built(s, now.getLocation(), after);
			case CELL_BARRIER_RECHARGE:
				return cell == CellTier.WEAK && settingUp(s) && now.getLocation() != null ? recharged(s, now.getLocation(), after) : null;
			default:
				return null;
		}
	}

	/**
	 * What may be different by then: the distances, the altars and a portal. A follow-up is certain
	 * enough to show only if it is the same for all of them.
	 */
	static List<Snapshot> variations(Snapshot after)
	{
		Snapshot far = after.toBuilder().travelTicks(ImmutableMap.of()).guardianTravelTicks(ImmutableMap.of()).returnTicks(ImmutableMap.of()).build();
		if (settingUp(after))
		{
			// No altar opens meanwhile, and there is no portal yet: only the time goes on.
			int left = after.getAltarSecondsRemaining();
			return ImmutableList.of(far, after.toBuilder().altarSecondsRemaining(left < 0 ? left : Math.max(0, left - SETUP_STEP_SECONDS)).build());
		}
		return ImmutableList.of(far,
			far.toBuilder().activeElemental(null).activeCatalytic(null).altarSecondsRemaining(-1).build(),
			after.toBuilder().activeElemental(Altar.AIR).activeCatalytic(Altar.MIND).altarSecondsRemaining(18).build(),
			after.toBuilder().activeElemental(Altar.FIRE).activeCatalytic(Altar.MIND).altarSecondsRemaining(18).build(),
			after.toBuilder().portalOpen(after.getSecondsSinceStart() >= 0).portalSecondsRemaining(after.getSecondsSinceStart() >= 0 ? 22 : -1).build());
	}

	// Solo: before the game, or so early in it that the first altars are still closed.
	static boolean settingUp(Snapshot s)
	{
		return s.getActiveElemental() == null && s.getActiveCatalytic() == null && !s.isAnyPortalThisGame() && !s.isAltarVisitedThisGame()
			&& (s.getPhase() == GamePhase.WAITING || s.getPhase() == GamePhase.COUNTDOWN || s.getPhase() == GamePhase.ACTIVE);
	}

	private static Snapshot recharged(Snapshot s, WorldPoint tile, Snapshot.SnapshotBuilder after)
	{
		ImmutableList.Builder<BarrierState> barriers = ImmutableList.builder();
		for (BarrierState barrier : s.getBarriers())
		{
			barriers.add(barrier.getLocation().equals(tile) ? new BarrierState(tile, barrier.getTier(), barrier.getHealthPercent() + WEAK_CELL_PERCENT) : barrier);
		}
		return after.chargedCell(null).freeSlots(s.getFreeSlots() + 1).barriers(barriers.build()).build();
	}

	private static Snapshot outOfAltar(Snapshot s, boolean crafted, Snapshot.SnapshotBuilder after)
	{
		after.location(Location.TEMPLE).altarRoom(null).altarVisitedThisGame(true).playerLocation(BACK_FROM_ALTAR).weakCellTablePresent(true);
		if (crafted)
		{
			boolean elemental = s.getAltarRoom().getAlignment() == Alignment.ELEMENTAL;
			List<PouchState> empty = new ArrayList<>();
			for (PouchState pouch : s.getPouches())
			{
				empty.add(new PouchState(pouch.getType(), 0, pouch.getCapacity(), pouch.isDegraded()));
			}
			after.elementalStones(s.getElementalStones() + (elemental ? s.essenceTotal() : 0))
				.catalyticStones(s.getCatalyticStones() + (elemental ? 0 : s.essenceTotal()))
				// The runes and the stones take a slot each.
				.essence(0).pouches(empty).freeSlots(s.getFreeSlots() + Math.max(0, s.getEssence() - 2));
			if (s.getChargedCell() == null && s.getUnchargedCells() > 0)
			{
				after.chargedCell(s.getAltarRoom().getCellTier()).unchargedCells(s.getUnchargedCells() - 1);
			}
		}
		return after.build();
	}

	private static Snapshot built(Snapshot s, WorldPoint tile, Snapshot.SnapshotBuilder after)
	{
		List<WorldPoint> tiles = new ArrayList<>(s.getEmptyTiles());
		tiles.remove(tile);
		return after.chargedCell(null).freeSlots(s.getFreeSlots() + 1).emptyTiles(tiles)
			.barriers(ImmutableList.<BarrierState>builder().addAll(s.getBarriers()).add(new BarrierState(tile, CellTier.WEAK, NEW_BARRIER_PERCENT)).build()).build();
	}
}
