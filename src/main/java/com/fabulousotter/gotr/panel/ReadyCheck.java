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
package com.fabulousotter.gotr.panel;

import com.fabulousotter.gotr.overlay.Figures;
import com.fabulousotter.gotr.plan.PouchRepair;
import com.fabulousotter.gotr.plan.Strategy;
import com.fabulousotter.gotr.state.GamePhase;
import com.fabulousotter.gotr.state.Location;
import com.fabulousotter.gotr.state.Snapshot;
import java.util.ArrayList;
import java.util.List;

/** Between games: whether all that the strategy needs is there. */
final class ReadyCheck
{
	private ReadyCheck()
	{
	}

	static List<Figures.Line> lines(Snapshot s, Strategy strategy, PouchRepair repair)
	{
		List<Figures.Line> lines = new ArrayList<>();
		if (s.getLocation() == Location.OUTSIDE || s.getPhase() == GamePhase.ACTIVE || s.getPhase() == GamePhase.CLOSING)
		{
			return lines;
		}
		check(lines, "Pickaxe", s.isPickaxe(), "missing");
		if (strategy == Strategy.SOLO)
		{
			check(lines, "Chisel", s.isChisel(), "missing");
		}
		if (!s.getPouches().isEmpty())
		{
			check(lines, "Pouches", !s.anyPouchDegraded() && s.getPouchesWearing().isEmpty(), "repair them");
			if (repair != PouchRepair.PEARLS && s.knowsAstralContact())
			{
				check(lines, "Astral Contact", s.isContactRunes(), "no runes");
			}
		}
		long missing = lines.stream().filter(Figures.Line::isUrgent).count();
		lines.add(0, new Figures.Line("Ready check", missing == 0 ? "all set" : missing + " to fix", missing > 0));
		return lines;
	}

	private static void check(List<Figures.Line> lines, String name, boolean fine, String otherwise)
	{
		lines.add(new Figures.Line(name, fine ? "OK" : otherwise, !fine));
	}
}
