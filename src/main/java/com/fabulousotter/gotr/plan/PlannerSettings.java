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

import com.fabulousotter.gotr.model.Altar;
import com.google.common.collect.ImmutableSet;
import java.util.Set;
import lombok.Builder;
import lombok.Value;

@Value
@Builder(toBuilder = true)
public class PlannerSettings
{
	@Builder.Default
	Strategy strategy = Strategy.GENERAL;
	/** What an automatic opening run counts as its target: the time to be back for the first altars ends it first. */
	public static final int AUTOMATIC_OPENING = 300;
	/** The smallest run worth crafting. */
	static final int MIN_FRAGMENTS_TO_CRAFT = 30;

	// 0: automatic, the run ends when it is time to be back for the first altars; otherwise also at this many fragments.
	@Builder.Default
	int openingFragmentTarget = 0;
	// Seconds before the first altars open at which the solo and general opening run stops to craft.
	@Builder.Default
	int craftWindowSeconds = 50;

	// A number below the smallest run worth crafting counts as that run: one fragment would be crafted and mined for again.
	public int getOpeningFragmentTarget()
	{
		return openingFragmentTarget > 0 ? Math.max(openingFragmentTarget, MIN_FRAGMENTS_TO_CRAFT) : AUTOMATIC_OPENING;
	}
	@Builder.Default
	int desiredGuardians = 2;
	@Builder.Default
	boolean combinationRunes = false;
	@Builder.Default
	Altar baseRune = Altar.AIR;
	@Builder.Default
	int maxImbalance = 200;
	@Builder.Default
	AltarGoal altarGoal = AltarGoal.REWARD_POINTS;
	@Builder.Default
	PouchRepair pouchRepair = PouchRepair.AUTOMATIC;

	public boolean goesForExperience()
	{
		return altarGoal == AltarGoal.EXPERIENCE && strategy != Strategy.SOLO;
	}

	@Builder.Default
	boolean protectRightBarrier = true;
	// Solo: the new front barrier gets a second weak cell before the first guardian is made.
	@Builder.Default
	boolean secondWeakCell = true;
	@Builder.Default
	Set<Altar> preferredAltars = ImmutableSet.of();
	@Builder.Default
	Set<Altar> avoidedAltars = ImmutableSet.of();
	@Builder.Default
	BarrierPriority barrierPriority = BarrierPriority.LOWEST_HEALTH;
	@Builder.Default
	int portalMinCapacity = 10;
	// On for players who bank their runes at the deposit pool for the inventory space.
	@Builder.Default
	boolean depositRunes = false;
	// On for players who go after a game instead of getting ready for the next one.
	@Builder.Default
	boolean leaveAfterGame = false;
	// Mass: what is built between games gives no energy, and on a busy world the others see to it.
	@Builder.Default
	boolean massBuildsBefore = false;
	// Mass: the seconds before the first altars at which the opening run ends; 0: worked out.
	@Builder.Default
	int leaveMineSeconds = 0;

	public boolean buildsBeforeGame()
	{
		return strategy != Strategy.MASS || massBuildsBefore;
	}

	// Off: once the opening run is done, fragments come only from what is left and the portals.
	@Builder.Default
	boolean mineAfterOpening = true;
	@Builder.Default
	int gracePortalSeconds = 95;
	// How long to wait for a better altar when only a weak one is usable; 0 never waits. Every
	// altar pays two energy per essence, so the wait only buys a better cell, and points come
	// first: a weak altar is an altar.
	@Builder.Default
	int weakAltarWaitSeconds = 0;
	@Builder.Default
	int portalWarningSeconds = 10;
}
