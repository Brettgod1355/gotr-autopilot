package com.fabulousotter.gotr.panel;

import com.fabulousotter.gotr.overlay.Figures;
import com.fabulousotter.gotr.overlay.InstructionOverlay;
import com.fabulousotter.gotr.plan.Instruction;
import com.fabulousotter.gotr.plan.Step;
import com.fabulousotter.gotr.plan.Strategy;
import com.fabulousotter.gotr.plan.Urgency;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;
import javax.swing.JLabel;
import javax.swing.JPanel;
import org.junit.Test;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertSame;
import static org.junit.Assert.assertTrue;

public class NowTabTest
{
	private final List<Strategy> chosen = new ArrayList<>();
	private int marks;
	private final NowTab tab = new NowTab(chosen::add, () -> marks++);

	private static NowTab.Content.ContentBuilder content(Instruction step)
	{
		return NowTab.Content.builder().step(step).timers(Collections.emptyList()).defence(Collections.emptyList())
			.points(Collections.emptyList()).ready(Collections.emptyList())
			.goals(Collections.emptyList()).lastGame(Collections.emptyList());
	}

	private static Instruction step(Urgency urgency)
	{
		return Instruction.builder().step(Step.GO_TO_ALTAR).headline("Enter the fire portal guardian").detail("Strong cell - +80 catalytic").urgency(urgency).build();
	}

	@Test
	public void theStepWithItsDetailsAndTheNextOne()
	{
		tab.show(content(step(Urgency.NORMAL)).next(Instruction.builder().step(Step.CELL_GUARDIAN).headline("Make a guardian").build()).build());
		assertEquals("Enter the fire portal guardian", tab.step.headline.getText());
		assertEquals("Strong cell\n+80 catalytic", tab.step.detail.getText());
		assertEquals("Next: make a guardian", tab.step.next.getText());
		tab.show(content(step(Urgency.NORMAL)).build());
		assertFalse(tab.step.next.isVisible());
	}

	@Test
	public void aStepThatCannotWaitTurnsRedAndBack()
	{
		tab.show(content(step(Urgency.HIGH)).build());
		assertEquals(StepCard.URGENT, tab.step.getBackground());
		assertEquals(InstructionOverlay.HIGH, tab.step.headline.getForeground());
		tab.show(content(step(Urgency.NORMAL)).build());
		assertFalse(StepCard.URGENT.equals(tab.step.getBackground()));
	}

	@Test
	public void awayFromTheMinigameItSaysWhatItIsFor()
	{
		tab.show(content(Instruction.NOT_IN_GAME).build());
		assertEquals("Your steps show here at the Guardians of the Rift", tab.step.headline.getText());
		assertFalse(tab.step.detail.isVisible());
		assertFalse(tab.warning.isVisible());
	}

	@Test
	public void theButtonSwitchesToTheStrategyThatFits()
	{
		tab.show(content(step(Urgency.NORMAL)).warning("You're alone here.").fit(Strategy.SOLO).build());
		assertTrue(tab.warning.isVisible());
		assertEquals("Switch to Solo", tab.warning.button.getText());
		tab.warning.button.doClick();
		assertEquals(Collections.singletonList(Strategy.SOLO), chosen);
		// Another warning has nothing to switch to.
		tab.show(content(step(Urgency.NORMAL)).warning("You have no chisel.").build());
		assertFalse(tab.warning.button.isVisible());
	}

	@Test
	public void longWordsGoOnTheNextLine()
	{
		tab.show(content(Instruction.builder().step(Step.GO_TO_ALTAR).headline("Go").build()).build());
		int one = tab.step.headline.getPreferredSize().height;
		tab.show(content(Instruction.builder().step(Step.GO_TO_ALTAR).headline("Recharge the barrier, then run to the fire altar").build()).build());
		assertTrue(tab.step.headline.getPreferredSize().height > one);
	}

	@Test
	public void figuresComeAndGoAndTheLowOnesAreRed()
	{
		FigureCard card = new FigureCard();
		card.show(Arrays.asList(new Figures.Line("Barrier", "18%", true), new Figures.Line("Strong guardian", "84%", false)));
		assertEquals(2, card.getComponentCount());
		JPanel first = (JPanel) card.getComponent(0);
		assertEquals("18%", ((JLabel) first.getComponent(1)).getText());
		assertEquals(InstructionOverlay.HIGH, first.getComponent(1).getForeground());
		card.show(Collections.singletonList(new Figures.Line("Barrier", "80%", false)));
		assertEquals(1, card.getComponentCount());
		assertSame("no new one each tick", first, card.getComponent(0));
		assertFalse(InstructionOverlay.HIGH.equals(first.getComponent(1).getForeground()));
		card.show(Collections.emptyList());
		assertFalse(card.isVisible());
	}

	@Test
	public void wordsTakeTheRoomThereIs()
	{
		String words = "Recharge the barrier, then run";
		tab.step.setSize(60, 400);
		tab.show(content(Instruction.builder().step(Step.GO_TO_ALTAR).headline(words).build()).build());
		int narrow = tab.step.headline.getPreferredSize().height;
		tab.show(content(Instruction.NOT_IN_GAME).build());
		tab.step.setSize(600, 400);
		tab.show(content(Instruction.builder().step(Step.GO_TO_ALTAR).headline(words).build()).build());
		assertTrue(tab.step.headline.getPreferredSize().height < narrow);
	}

	@Test
	public void noLineIsLeftEmptyOnceThereIsMoreRoom()
	{
		NowTab.Content content = content(Instruction.builder().step(Step.GO_TO_ALTAR).headline("Use your cell on it").build())
			.next(Instruction.builder().step(Step.GO_TO_ALTAR).headline("Enter the cosmic portal guardian now").build()).build();
		tab.show(content);
		int before = tab.step.getPreferredSize().height;
		tab.step.setSize(600, 400);
		tab.step.doLayout();
		tab.show(content);
		assertTrue(tab.step.getPreferredSize().height < before);
	}

	@Test
	public void aMomentIsMarkedDuringAGameOnly()
	{
		tab.show(content(step(Urgency.NORMAL)).build());
		assertFalse(tab.mark.isVisible());
		tab.show(content(step(Urgency.NORMAL)).recording(true).build());
		assertTrue(tab.mark.isVisible());
		tab.mark.button.doClick();
		assertEquals(1, marks);
		assertEquals("Marked in the game report", tab.mark.button.getText());
		for (int tick = 0; tick < 5; tick++)
		{
			tab.show(content(step(Urgency.NORMAL)).recording(true).build());
		}
		assertEquals("Something looked wrong", tab.mark.button.getText());
	}
}
