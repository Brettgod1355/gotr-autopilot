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
package com.fabulousotter.gotr;

import com.fabulousotter.gotr.plan.Instruction;
import com.fabulousotter.gotr.plan.Step;
import com.fabulousotter.gotr.plan.Urgency;
import java.util.EnumSet;
import java.util.Set;

/** Says once that the advice has turned urgent: what is drawn in the urgent colour will not wait. */
class UrgentAlert
{
	// What goes on for a while, often without looking.
	private static final Set<Step> STINTS = EnumSet.of(Step.CRAFT_ESSENCE, Step.MINE_FRAGMENTS, Step.MINE_HUGE_REMAINS,
		Step.WAIT_FOR_ALTAR, Step.WAIT_FOR_PORTAL, Step.IDLE_DEFEND);
	private boolean urgent;
	private Step last;

	void reset()
	{
		urgent = false;
		last = null;
	}

	/** Once a tick. One urgent step after another, as the runes and then the portal, is said once. */
	boolean due(Instruction next)
	{
		boolean before = urgent;
		urgent = next.getUrgency() == Urgency.HIGH && (before || !next.isQuietInPassing() || STINTS.contains(last));
		last = next.getStep();
		return urgent && !before;
	}
}
