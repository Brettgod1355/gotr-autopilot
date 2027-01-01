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
import javax.annotation.Nullable;
import lombok.Builder;
import lombok.Value;
import net.runelite.api.coords.WorldPoint;

@Value
@Builder(toBuilder = true)
public class Instruction
{
	public static final Instruction NOT_IN_GAME = builder().step(Step.NOT_IN_GAME).headline("").build();

	Step step;
	String headline;
	@Builder.Default
	String detail = "";
	@Builder.Default
	Target target = Target.NONE;
	@Nullable
	Altar altar;
	@Nullable
	WorldPoint location;
	@Builder.Default
	Set<Integer> items = ImmutableSet.of();
	// Items to hold on to for now, whatever the step.
	@Builder.Default
	Set<Integer> keep = ImmutableSet.of();
	// Items whose inventory slots are to be locked.
	@Builder.Default
	Set<Integer> lock = ImmutableSet.of();
	// What to click, below the headline at the target, when that is not plain from the headline.
	@Builder.Default
	String how = "";
	// When to stop and leave, shown above the headline at the target; -1 while there is nothing to say.
	@Builder.Default
	int leaveInSeconds = -1;
	// Mass, joined during the opening: the mining goes on until the first portal.
	boolean untilPortal;
	// Where to stand for the step, when it matters.
	@Nullable
	WorldPoint standAt;
	@Nullable
	Spell spell;
	// The step is to craft a combination rune.
	boolean combination;
	// Solo: a wait for a better altar, with a load in hand.
	boolean waitWithLoad;
	@Builder.Default
	Urgency urgency = Urgency.NORMAL;
	// Urgent, but said aloud only to who is mining, crafting or waiting: anyone else is on the way to it already.
	boolean quietInPassing;
	// Solo: what this step names as following it, where the headline says both. See Planner.oneAtATime.
	@Nullable
	Instruction then;
}
