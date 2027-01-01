package com.fabulousotter.gotr;

import com.fabulousotter.gotr.plan.Instruction;
import com.fabulousotter.gotr.plan.Step;
import com.fabulousotter.gotr.plan.Urgency;
import org.junit.Test;

import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

public class UrgentAlertTest
{
	private final UrgentAlert alert = new UrgentAlert();

	private boolean told(Step step, Urgency urgency)
	{
		return alert.due(Instruction.builder().step(step).headline("").urgency(urgency).build());
	}

	@Test
	public void itIsSaidOnceEachTimeTheAdviceTurnsUrgent()
	{
		assertFalse(told(Step.CRAFT_ESSENCE, Urgency.NORMAL));
		assertTrue(told(Step.DEPOSIT_RUNES, Urgency.HIGH));
		assertFalse(told(Step.DEPOSIT_RUNES, Urgency.HIGH));
		assertFalse("still on the way to the same portal", told(Step.ENTER_PORTAL, Urgency.HIGH));
		assertFalse(told(Step.MINE_HUGE_REMAINS, Urgency.NORMAL));
		assertFalse(told(Step.WAIT_FOR_PORTAL, Urgency.INFO));
		assertTrue(told(Step.LEAVE_HUGE_REMAINS, Urgency.HIGH));
		// The same step may turn urgent later on.
		assertFalse(told(Step.CELL_BARRIER_RECHARGE, Urgency.NORMAL));
		assertTrue(told(Step.CELL_BARRIER_RECHARGE, Urgency.HIGH));
		alert.reset();
		assertTrue("a new visit", told(Step.CELL_BARRIER_RECHARGE, Urgency.HIGH));
	}

	private boolean passing(Step step)
	{
		return alert.due(Instruction.builder().step(step).headline("").urgency(Urgency.HIGH).quietInPassing(true).build());
	}

	@Test
	public void nobodyOnTheWayToItAlreadyIsTold()
	{
		told(Step.LEAVE_ALTAR, Urgency.NORMAL);
		assertFalse("out of the altar with the cell for it", passing(Step.CELL_GUARDIAN));
		assertFalse(passing(Step.CELL_GUARDIAN));
		assertTrue("another matter", told(Step.ENTER_PORTAL, Urgency.HIGH));
		for (Step stint : new Step[]{Step.CRAFT_ESSENCE, Step.MINE_FRAGMENTS, Step.WAIT_FOR_ALTAR})
		{
			told(stint, Urgency.NORMAL);
			assertTrue(passing(Step.GO_TO_ALTAR));
			assertFalse("said already", passing(Step.GO_TO_ALTAR));
		}
	}
}
