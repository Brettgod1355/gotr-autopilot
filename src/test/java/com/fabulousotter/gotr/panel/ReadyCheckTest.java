package com.fabulousotter.gotr.panel;

import com.fabulousotter.gotr.model.PouchType;
import com.fabulousotter.gotr.overlay.Figures;
import com.fabulousotter.gotr.plan.PouchRepair;
import com.fabulousotter.gotr.plan.Strategy;
import com.fabulousotter.gotr.state.GamePhase;
import com.fabulousotter.gotr.state.Location;
import com.fabulousotter.gotr.state.PouchState;
import com.fabulousotter.gotr.state.Snapshot;
import java.util.Collections;
import java.util.stream.Collectors;
import org.junit.Test;

import static org.junit.Assert.assertEquals;

public class ReadyCheckTest
{
	private final Snapshot lobby = Snapshot.builder().location(Location.LOBBY).phase(GamePhase.WAITING).pickaxe(true).build();

	private static String lines(Snapshot s, Strategy strategy, PouchRepair repair)
	{
		return ReadyCheck.lines(s, strategy, repair).stream().map(line -> line.getName() + ": " + line.getValue() + (line.isUrgent() ? "!" : "")).collect(Collectors.joining(", "));
	}

	private static String lines(Snapshot s, Strategy strategy)
	{
		return lines(s, strategy, PouchRepair.AUTOMATIC);
	}

	@Test
	public void theChiselIsForSoloAlone()
	{
		assertEquals("Ready check: all set, Pickaxe: OK", lines(lobby, Strategy.MASS));
		assertEquals("Ready check: 1 to fix!, Pickaxe: OK, Chisel: missing!", lines(lobby, Strategy.SOLO));
		assertEquals("Ready check: all set, Pickaxe: OK, Chisel: OK", lines(lobby.toBuilder().chisel(true).build(), Strategy.SOLO));
	}

	@Test
	public void pouchesAndWhatRepairsThem()
	{
		Snapshot worn = lobby.toBuilder().pouches(Collections.singletonList(new PouchState(PouchType.COLOSSAL, 0, 35, true))).magicLevel(67).lunarSpellbook(true).build();
		assertEquals("Ready check: 2 to fix!, Pickaxe: OK, Pouches: repair them!, Astral Contact: no runes!", lines(worn, Strategy.MASS));
		assertEquals("Ready check: 1 to fix!, Pickaxe: OK, Pouches: repair them!", lines(worn, Strategy.MASS, PouchRepair.PEARLS));
		Snapshot nearly = lobby.toBuilder().pouches(Collections.singletonList(new PouchState(PouchType.COLOSSAL, 0, 40, false))).pouchesWearing(Collections.singletonList("colossal")).build();
		assertEquals("Ready check: 1 to fix!, Pickaxe: OK, Pouches: repair them!", lines(nearly, Strategy.MASS));
	}

	@Test
	public void onlyBetweenGames()
	{
		assertEquals(Collections.<Figures.Line>emptyList(), ReadyCheck.lines(lobby.toBuilder().phase(GamePhase.ACTIVE).build(), Strategy.MASS, PouchRepair.AUTOMATIC));
		assertEquals("", lines(Snapshot.OUTSIDE, Strategy.SOLO));
	}
}
