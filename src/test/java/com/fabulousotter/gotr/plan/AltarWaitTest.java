package com.fabulousotter.gotr.plan;

import com.fabulousotter.gotr.state.Snapshot;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;
import org.junit.Test;

public class AltarWaitTest
{
	private static final Instruction WAIT = Instruction.builder().step(Step.MINE_FRAGMENTS).headline("").waitWithLoad(true).build();
	private static final Instruction OTHER = Instruction.builder().step(Step.MINE_FRAGMENTS).headline("").build();

	private final AltarWait wait = new AltarWait();

	private static Snapshot at(int seconds)
	{
		return Snapshot.builder().secondsSinceStart(seconds).build();
	}

	private void told(int from, int to, Instruction instruction)
	{
		for (int second = from; second <= to; second++)
		{
			wait.told(at(second), instruction);
		}
	}

	@Test
	public void theWaitIsOverAfterHalfAMinuteAndForAWhile()
	{
		told(300, 329, WAIT);
		assertFalse(wait.isOver(at(330)));
		told(330, 330, WAIT);
		assertTrue(wait.isOver(at(331)));
		// The trip that follows is not a wait, and has its time.
		told(331, 420, OTHER);
		assertTrue(wait.isOver(at(420)));
		assertFalse(wait.isOver(at(421)));
	}

	@Test
	public void nobodyIsTurnedRoundOnTheWay()
	{
		told(300, 330, WAIT);
		told(331, 410, OTHER);
		told(411, 430, Instruction.builder().step(Step.GO_TO_ALTAR).headline("").build());
		assertTrue(wait.isOver(at(431)));
		assertFalse(wait.isOver(at(451)));
	}

	@Test
	public void otherAdviceForAMomentDoesNotStartItAnew()
	{
		told(300, 315, WAIT);
		told(316, 325, OTHER);
		told(326, 330, WAIT);
		assertTrue(wait.isOver(at(331)));
	}

	@Test
	public void aLongerBreakStartsItAnew()
	{
		told(300, 325, WAIT);
		told(326, 350, OTHER);
		told(351, 380, WAIT);
		assertFalse(wait.isOver(at(380)));
		told(381, 381, WAIT);
		assertTrue(wait.isOver(at(381)));
	}

	@Test
	public void onlyAWaitWithALoadCounts()
	{
		told(300, 400, OTHER);
		assertFalse(wait.isOver(at(401)));
	}

	@Test
	public void theNextGameBeginsWithoutIt()
	{
		told(300, 335, WAIT);
		assertTrue(wait.isOver(at(336)));
		// Between two games, and in one begun without a look in between.
		assertFalse(wait.isOver(at(-1)));
		assertFalse(wait.isOver(at(336)));
		told(300, 335, WAIT);
		assertFalse(wait.isOver(at(10)));
		assertFalse(wait.isOver(at(340)));
	}
}
