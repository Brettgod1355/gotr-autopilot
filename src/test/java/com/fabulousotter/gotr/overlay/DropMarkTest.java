package com.fabulousotter.gotr.overlay;

import com.fabulousotter.gotr.model.Altar;
import com.fabulousotter.gotr.plan.Instruction;
import com.fabulousotter.gotr.plan.Planner;
import com.fabulousotter.gotr.plan.PlannerSettings;
import com.fabulousotter.gotr.plan.Step;
import com.fabulousotter.gotr.state.GamePhase;
import com.fabulousotter.gotr.state.Location;
import com.fabulousotter.gotr.state.Snapshot;
import com.google.common.collect.ImmutableSet;
import net.runelite.api.gameval.ItemID;
import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;
import org.junit.Test;

public class DropMarkTest
{
	@Test
	public void essenceToCraftAtTheAltarIsNotMarkedToDrop()
	{
		Instruction craft = new Planner().plan(Snapshot.builder().phase(GamePhase.ACTIVE).location(Location.ALTAR_ROOM)
			.altarRoom(Altar.COSMIC).essence(22).build(), PlannerSettings.builder().build());
		assertEquals(Step.CRAFT_RUNES, craft.getStep());
		assertFalse(craft.getItems().contains(ItemID.GOTR_GUARDIAN_ESSENCE));
		assertFalse(ItemHighlightOverlay.toDrop(craft, ItemID.GOTR_GUARDIAN_ESSENCE));
	}

	@Test
	public void essenceToDropIsMarkedOnTheWayAndAtTheRemains()
	{
		for (Step step : new Step[]{Step.MINE_FRAGMENTS, Step.DROP_ESSENCE})
		{
			Instruction drop = Instruction.builder().step(step).headline("").items(ImmutableSet.of(ItemID.GOTR_GUARDIAN_ESSENCE)).build();
			assertTrue(step.name(), ItemHighlightOverlay.toDrop(drop, ItemID.GOTR_GUARDIAN_ESSENCE));
			assertFalse(step.name(), ItemHighlightOverlay.toDrop(drop, ItemID.GOTR_GUARDIAN_FRAGMENT));
		}
	}
}
