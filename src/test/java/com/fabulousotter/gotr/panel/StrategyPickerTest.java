package com.fabulousotter.gotr.panel;

import com.fabulousotter.gotr.plan.Strategy;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import org.junit.Test;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

public class StrategyPickerTest
{
	private Strategy setting = Strategy.MASS;
	private final List<Strategy> changes = new ArrayList<>();
	private final StrategyPicker picker = new StrategyPicker(() -> setting, picked ->
	{
		setting = picked;
		changes.add(picked);
	});

	@Test
	public void eachChoiceSetsItsStrategy()
	{
		picker.box.setSelectedItem("Solo");
		picker.box.setSelectedItem("Team");
		picker.box.setSelectedItem("Mass");
		assertEquals(Arrays.asList(Strategy.SOLO, Strategy.GENERAL, Strategy.MASS), changes);
	}

	@Test
	public void everyStrategyCanBePicked()
	{
		assertEquals(Strategy.values().length, picker.box.getItemCount());
		for (Strategy strategy : Strategy.values())
		{
			setting = strategy;
			picker.refresh();
			assertTrue(picker.box.getSelectedIndex() >= 0);
		}
	}

	@Test
	public void aChangeInTheSettingsShowsAndIsNotSetAgain()
	{
		setting = Strategy.SOLO;
		picker.refresh();
		assertEquals("Solo", picker.box.getSelectedItem());
		assertTrue(changes.isEmpty());
	}
}
