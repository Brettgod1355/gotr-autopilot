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
package com.fabulousotter.gotr.plan;

import com.fabulousotter.gotr.model.Alignment;
import com.fabulousotter.gotr.model.Altar;
import com.fabulousotter.gotr.model.CellTier;
import com.fabulousotter.gotr.model.CombinationRune;
import com.fabulousotter.gotr.state.BarrierState;
import com.fabulousotter.gotr.state.Snapshot;
import java.util.LinkedHashSet;
import java.util.Set;
import javax.annotation.Nullable;

class AltarChooser
{
	/** Mass: within this much energy, one reward point, the two types count as even, and the better cell decides. */
	private static final int EVEN_ENERGY = 100;
	/** To see the advice, click, and step through the guardian. Recorded, the last alone takes some 2 s. */
	private static final int REACTION_SECONDS = 3;
	/** Solo gains nothing by turning down an altar it may just make. */
	private static final int SOLO_REACTION_SECONDS = 2;
	/** Mass: what each energy a type would be ahead of the other weighs against it. The points buy only in pairs. */
	private static final double BALANCE_WEIGHT = 0.2;
	/** A portal stays open for some 26 s: this much after it opens nothing of it is lost yet. */
	static final int LATE_FOR_PORTAL_SECONDS = 5;
	/** The altar the player is on the way to still counts as in time this much later, so that the two do not take turns. */
	private static final int UNDER_WAY_SECONDS = 6;
	/** The load that wins goes by talisman when that trip is no longer than this above the other. */
	private static final int TALISMAN_WORTH_SECONDS = 5;
	/** With less than this left an open altar counts as one for its talisman, if that is carried. */
	private static final int TALISMAN_CLOSING_SECONDS = 15;

	private AltarChooser()
	{
	}

	@Nullable
	static AltarChoice choose(Snapshot s, PlannerSettings c)
	{
		// Solo weighs the distance itself, against what the cell is worth to it.
		return choose(s, c, c.getStrategy() != Strategy.SOLO);
	}

	// An open altar would do, were it not for the altars changing before the player gets there.
	static boolean tooFar(Snapshot s, PlannerSettings c)
	{
		return choose(s, c) == null && choose(s, c, false) != null;
	}

	/**
	 * Whether the walk to an altar ends before the altars change. With either unknown it is taken
	 * to. A trip under way is given a little more, as both figures are rounded to seconds.
	 */
	private static boolean reachable(Altar altar, Snapshot s, PlannerSettings c)
	{
		int left = s.getAltarSecondsRemaining();
		Integer tiles = s.getGuardianTravelTicks().get(altar);
		if (left < 0 || tiles == null)
		{
			return true;
		}
		int walk = (int) Math.round(tiles / 2.0 * 0.6);
		int reaction = c.getStrategy() == Strategy.SOLO ? SOLO_REACTION_SECONDS : REACTION_SECONDS;
		boolean underWay = s.getLastStep() == Step.GO_TO_ALTAR && (s.getLastAltar() == null || altar == s.getLastAltar());
		return underWay ? walk <= left + 2 : walk + reaction <= left;
	}

	@Nullable
	private static AltarChoice choose(Snapshot s, PlannerSettings c, boolean inReach)
	{
		return choose(s, c, inReach, false);
	}

	/** Whether the altar lets the player in however the rotation goes: shut or about to be, and its talisman in the bag. */
	static boolean byTalisman(Altar altar, Snapshot s)
	{
		int left = s.getAltarSecondsRemaining();
		boolean open = altar == s.getActiveElemental() || altar == s.getActiveCatalytic();
		return s.getTalismans().contains(altar) && (!open || (left >= 0 && left < TALISMAN_CLOSING_SECONDS));
	}

	/** Whatever its cell, the shortest trip of those still open on arrival. */
	@Nullable
	static AltarChoice nearestInReach(Snapshot s, PlannerSettings c)
	{
		return choose(s, c, true, true);
	}

	@Nullable
	private static AltarChoice choose(Snapshot s, PlannerSettings c, boolean inReach, boolean nearest)
	{
		Set<Altar> candidates = new LinkedHashSet<>();
		if (s.getActiveElemental() != null)
		{
			candidates.add(s.getActiveElemental());
		}
		if (s.getActiveCatalytic() != null)
		{
			candidates.add(s.getActiveCatalytic());
		}
		candidates.addAll(s.getTalismans());

		int essence = Math.max(1, s.essenceTotal());
		AltarChoice best = null;
		AltarChoice underWay = null;
		double bestScore = Double.NEGATIVE_INFINITY;
		for (Altar altar : candidates)
		{
			if (altar.getLevelRequired() > s.getRunecraftLevel() || s.getQuestLockedAltars().contains(altar))
			{
				continue;
			}
			// Solo still needs the stones and the cell once the energy itself is maxed.
			if (c.getStrategy() != Strategy.SOLO && s.energy(altar.getAlignment()) >= 1000)
			{
				continue;
			}
			boolean viaTalisman = byTalisman(altar, s);
			if (inReach && !viaTalisman && !reachable(altar, s, c))
			{
				continue;
			}
			CombinationRune combo = combinationAt(altar, s, c);
			int perEssence = combo != null ? 3 : 2;
			AltarChoice choice = new AltarChoice(altar, combo, viaTalisman, perEssence, "");
			// Solo keeps to the one the player is on the way to: a little power lost makes the load that wins one that does not.
			if (c.getStrategy() == Strategy.SOLO && s.getLastStep() == Step.GO_TO_ALTAR && altar == s.getLastAltar())
			{
				underWay = choice;
			}
			boolean scored = c.getStrategy() == Strategy.MASS || c.goesForExperience();
			double score = c.goesForExperience() ? experienceScore(choice, s, essence) : scored ? massScore(choice, s, c, essence) : 0;
			int liking = best == null ? 0 : preference(altar, c) - preference(best.getAltar(), c);
			boolean win = best == null || (scored
				? liking > 0 || (liking == 0 && massBetter(choice, score, best, bestScore, s, c, essence))
				: nearest ? sureTripSeconds(s, choice) < sureTripSeconds(s, best)
				: better(choice, best, s, c, essence));
			if (win)
			{
				best = choice;
				bestScore = score;
			}
		}
		if (best == null)
		{
			return null;
		}
		best = underWay == null ? best : underWay;
		return new AltarChoice(best.getAltar(), best.getCombination(), best.isViaTalisman(), best.getEnergyPerEssence(),
			reason(best, essence));
	}

	// 1 for an altar always preferred, -1 for one always avoided; in both lists it is preferred.
	private static int preference(Altar altar, PlannerSettings c)
	{
		return c.getPreferredAltars().contains(altar) ? 1 : c.getAvoidedAltars().contains(altar) ? -1 : 0;
	}

	// Why an open altar cannot be used by this player, or null when it can.
	@Nullable
	static String unusableReason(Altar altar, Snapshot s)
	{
		if (altar.getLevelRequired() > s.getRunecraftLevel())
		{
			return "needs " + altar.getLevelRequired() + " Runecraft";
		}
		if (s.getQuestLockedAltars().contains(altar))
		{
			return "needs " + (altar.getRequiredQuest() == null ? "a quest" : altar.getRequiredQuest().getName());
		}
		if (s.energy(altar.getAlignment()) >= 1000)
		{
			return altar.getAlignment().getLabel().toLowerCase() + " energy is maxed";
		}
		return null;
	}

	@Nullable
	static CombinationRune combinationAt(Altar altar, Snapshot s, PlannerSettings c)
	{
		if (!c.isCombinationRunes() || altar.getAlignment() != Alignment.ELEMENTAL || s.getBaseRune() == null)
		{
			return null;
		}
		CombinationRune combo = CombinationRune.of(altar, s.getBaseRune());
		if (combo == null || combo.getLevelRequired() > s.getRunecraftLevel())
		{
			return null;
		}
		if (s.getBaseRuneCount() <= 0 || !s.isBindingNecklaceWorn() || s.getNecklaceCharges() <= 0)
		{
			return null;
		}
		if (!s.isMagicImbueActive() && !s.canCastMagicImbue() && !s.getCombinationTalismans().contains(s.getBaseRune()))
		{
			return null;
		}
		return combo;
	}

	private static boolean better(AltarChoice a, AltarChoice b, Snapshot s, PlannerSettings c, int essence)
	{
		int likingA = preference(a.getAltar(), c);
		int likingB = preference(b.getAltar(), c);
		boolean likingFirst = likingA != likingB && (c.getStrategy() != Strategy.SOLO || Planner.soloComfortable(s, c));
		if (likingFirst)
		{
			return likingA > likingB;
		}
		// Solo lives off its cells: the strongest one wins, and liking and balance only break a tie.
		int cellA = a.getAltar().getCellTier().getRank();
		int cellB = b.getAltar().getCellTier().getRank();
		if (c.getStrategy() == Strategy.SOLO && cellA != cellB)
		{
			return cellA > cellB;
		}
		if (likingA != likingB)
		{
			return likingA > likingB;
		}
		int tierA = effectiveTier(a);
		int tierB = effectiveTier(b);
		boolean aStrong = tierA >= CellTier.STRONG.getRank() && imbalanceAfter(a, s, c, essence) <= c.getMaxImbalance();
		boolean bStrong = tierB >= CellTier.STRONG.getRank() && imbalanceAfter(b, s, c, essence) <= c.getMaxImbalance();
		if (aStrong != bStrong)
		{
			return aStrong;
		}
		if (aStrong)
		{
			if (tierA != tierB)
			{
				return tierA > tierB;
			}
			return projected(a.getAltar().getAlignment(), s, c) < projected(b.getAltar().getAlignment(), s, c);
		}
		// Neither is a safe high-tier pick: craft the type we are short of.
		int needA = projected(a.getAltar().getAlignment(), s, c);
		int needB = projected(b.getAltar().getAlignment(), s, c);
		if (needA != needB)
		{
			return needA < needB;
		}
		if (tierA != tierB)
		{
			return tierA > tierB;
		}
		return a.getEnergyPerEssence() > b.getEnergyPerEssence();
	}

	private static boolean massBetter(AltarChoice a, double scoreA, AltarChoice b, double scoreB, Snapshot s, PlannerSettings c, int essence)
	{
		// The one the stones can still be handed in from, then the one with the player back for the portal.
		int close = s.getSecondsToClose() < 0 ? s.getSecondsToRiftClose() : s.getSecondsToClose() + Planner.FULL_TO_CLOSE_SECONDS;
		if (handedInInTime(a, s, close) != handedInInTime(b, s, close))
		{
			return handedInInTime(a, s, close);
		}
		int portal = s.getSecondsToNextPortal() < 0 ? -1 : s.getSecondsToNextPortal() + LATE_FOR_PORTAL_SECONDS;
		if (backForPortal(a, s, portal) != backForPortal(b, s, portal))
		{
			return backForPortal(a, s, portal);
		}
		if (c.goesForExperience())
		{
			return scoreA > scoreB;
		}
		if (betterCell(a, b, s, c, essence))
		{
			return true;
		}
		return !betterCell(b, a, s, c, essence) && scoreA > scoreB;
	}

	// Told at the bench which altar comes next, the player is not sent to another as the seconds run down.
	private static boolean backForPortal(AltarChoice choice, Snapshot s, int portal)
	{
		boolean named = s.getLastStep() == Step.CRAFT_ESSENCE && choice.getAltar() == s.getLastAltar();
		return inTime(choice, s, portal < 0 || !named ? portal : portal + UNDER_WAY_SECONDS);
	}

	private static boolean inTime(AltarChoice choice, Snapshot s, int seconds)
	{
		boolean underWay = s.getLastStep() == Step.GO_TO_ALTAR && choice.getAltar() == s.getLastAltar();
		return seconds < 0 || tripSeconds(s, choice.getAltar()) <= seconds + (underWay ? UNDER_WAY_SECONDS : 0);
	}

	private static boolean handedInInTime(AltarChoice choice, Snapshot s, int close)
	{
		return inTime(choice, s, close < 0 ? close : Math.max(0, close - (int) Math.round(handInSeconds(s, choice.getAltar()) - tripSeconds(s, choice.getAltar()))));
	}

	/** A trip up to the stones being handed in: however near the Great Guardian the player is now, it takes a while from the altar's portal. */
	static double handInSeconds(Snapshot s, Altar altar)
	{
		Integer walk = s.getGuardianTravelTicks().get(altar);
		return Math.max(tripSeconds(s, altar), ((walk == null ? 25 : walk) / 2.0 + altar.getInsideTicks() + Planner.HAND_IN_TICKS) * 0.6);
	}

	// Mass, with the points close either way: the altar with the better cell, if one can be charged.
	private static boolean betterCell(AltarChoice a, AltarChoice b, Snapshot s, PlannerSettings c, int essence)
	{
		int even = Math.min(EVEN_ENERGY, c.getMaxImbalance());
		return a.getEnergyPerEssence() == b.getEnergyPerEssence()
			&& imbalanceAfter(a, s, c, essence) <= even && imbalanceAfter(b, s, c, essence) <= even
			&& cellValue(a.getAltar().getCellTier(), s) > cellValue(b.getAltar().getCellTier(), s);
	}

	// What the load and the cell give. Weighing the length of the trip as well gave no more in simulation.
	private static double experienceScore(AltarChoice choice, Snapshot s, int essence)
	{
		Altar altar = choice.getAltar();
		int cell = s.getChargedCell() != null || s.getUnchargedCells() <= 0 ? 0 : altar.getCellTier().getXp();
		return essence * altar.getXpPerEssence() + cell;
	}

	// Score the trip's yield against imbalance and travel time.
	static double massScore(AltarChoice choice, Snapshot s, PlannerSettings c, int essence)
	{
		double energy = choice.getEnergyPerEssence() * essence + cellValue(choice.getAltar().getCellTier(), s);
		int ahead = imbalanceAfter(choice, s, c, essence);
		double excess = Math.max(0, ahead - c.getMaxImbalance()) + BALANCE_WEIGHT * ahead;
		double seconds = tripSeconds(s, choice.getAltar());
		// Fixed opportunity cost: one essence per two ticks, worth two energy.
		double timeCost = seconds * (2.0 / 1.2) * 0.5;
		return energy - excess - timeCost;
	}

	static int cellValue(CellTier tier, Snapshot s)
	{
		if (s.getChargedCell() != null || s.getUnchargedCells() <= 0)
		{
			return 0;
		}
		for (BarrierState barrier : s.getBarriers())
		{
			if (barrier.getTier().getRank() < tier.getRank())
			{
				return 2 * tier.getStrengthenEnergy();
			}
		}
		if (!s.getBarriers().isEmpty())
		{
			return 2 * tier.getRechargeEnergy();
		}
		if (s.getGuardiansActive() < s.getGuardiansMax())
		{
			return tier.getGuardianEnergy();
		}
		// Keep a nonzero value for building when no recharge target exists.
		return s.getEmptyTiles().isEmpty() ? 0 : 4 + tier.getRechargeEnergy();
	}

	// An altar open by talisman does not close on the way there, which is worth a slightly longer walk.
	private static double sureTripSeconds(Snapshot s, AltarChoice choice)
	{
		return tripSeconds(s, choice.getAltar()) - (choice.isViaTalisman() ? TALISMAN_WORTH_SECONDS : 0);
	}

	static double tripSeconds(Snapshot s, Altar altar)
	{
		Integer walk = s.getGuardianTravelTicks().get(altar);
		Integer back = s.getTravelTicks().get(Target.GREAT_GUARDIAN);
		double walkTicks = walk == null ? 25 : walk;
		double backTicks = back == null ? 20 : back;
		return ((walkTicks + backTicks) / 2.0 + altar.getInsideTicks()) * 0.6;
	}

	private static int effectiveTier(AltarChoice choice)
	{
		int tier = choice.getAltar().getCellTier().getRank();
		return choice.getCombination() != null ? Math.min(CellTier.OVERCHARGED.getRank(), tier + 1) : tier;
	}

	static int projected(Alignment alignment, Snapshot s, PlannerSettings c)
	{
		int energy = s.energy(alignment);
		if (s.savedPoints(alignment) >= 0)
		{
			energy += 100 * s.savedPoints(alignment);
		}
		return energy;
	}

	// The trip would leave the altar's type further ahead than the setting allows.
	static boolean overSupplied(AltarChoice choice, Snapshot s, PlannerSettings c, int essence)
	{
		return !c.goesForExperience() && imbalanceAfter(choice, s, c, essence) > c.getMaxImbalance();
	}

	// The open altar of the other type can be used.
	static boolean otherUsable(AltarChoice choice, Snapshot s)
	{
		Altar other = choice.getAltar().getAlignment() == Alignment.ELEMENTAL ? s.getActiveCatalytic() : s.getActiveElemental();
		return other != null && unusableReason(other, s) == null;
	}

	private static int imbalanceAfter(AltarChoice choice, Snapshot s, PlannerSettings c, int essence)
	{
		Alignment alignment = choice.getAltar().getAlignment();
		int mine = projected(alignment, s, c) + choice.getEnergyPerEssence() * essence;
		int other = projected(alignment.other(), s, c);
		return Math.max(0, mine - other);
	}

	/** The trip to this altar, whichever would be chosen. */
	static AltarChoice at(Altar altar, Snapshot s)
	{
		boolean talisman = byTalisman(altar, s);
		return new AltarChoice(altar, null, talisman, 2, reason(new AltarChoice(altar, null, talisman, 2, ""), s.essenceTotal()));
	}

	private static String reason(AltarChoice choice, int essence)
	{
		StringBuilder sb = new StringBuilder();
		sb.append(choice.getAltar().getCellTier().getLabel()).append(" cell");
		if (choice.getCombination() != null)
		{
			sb.append(" - ").append(choice.getCombination().getLabel()).append(" runes, 3 energy each");
		}
		if (choice.isViaTalisman())
		{
			sb.append(" - use your ").append(choice.getAltar().getLabel().toLowerCase()).append(" talisman");
		}
		sb.append(" - +").append(choice.getEnergyPerEssence() * essence).append(' ')
			.append(choice.getAltar().getAlignment().getLabel().toLowerCase());
		return sb.toString();
	}
}
