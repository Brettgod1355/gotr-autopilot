package com.fabulousotter.gotr.overlay;

import com.fabulousotter.gotr.GotrAutopilotConfig;
import com.fabulousotter.gotr.GotrAutopilotPlugin;
import com.fabulousotter.gotr.model.CellTier;
import com.fabulousotter.gotr.plan.Instruction;
import com.fabulousotter.gotr.plan.Step;
import com.fabulousotter.gotr.plan.Strategy;
import com.fabulousotter.gotr.state.BarrierState;
import com.fabulousotter.gotr.state.GamePhase;
import com.fabulousotter.gotr.state.Location;
import com.fabulousotter.gotr.state.Snapshot;
import java.awt.Dimension;
import java.awt.Graphics2D;
import java.awt.image.BufferedImage;
import net.runelite.api.coords.WorldPoint;
import net.runelite.client.ui.FontManager;
import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;
import org.junit.Before;
import org.junit.Test;
import static org.mockito.Mockito.CALLS_REAL_METHODS;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

public class OverlaySettingsTest
{
	private final GotrAutopilotPlugin plugin = mock(GotrAutopilotPlugin.class);
	private final GotrAutopilotConfig config = mock(GotrAutopilotConfig.class, CALLS_REAL_METHODS);
	private InstructionOverlay overlay;
	private BufferedImage image;

	@Before
	public void aGameUnderWay()
	{
		overlay = new InstructionOverlay(plugin, config);
		when(config.strategy()).thenReturn(Strategy.SOLO);
		when(plugin.getInstruction()).thenReturn(Instruction.builder().step(Step.GO_TO_ALTAR).headline("Enter the fire portal guardian")
			.detail("For the cell: your defences come first - Overcharged cell").build());
		when(plugin.getFollowUp()).thenReturn(Instruction.builder().step(Step.CELL_GUARDIAN).headline("Make an overcharged guardian").build());
		when(plugin.getSoloBarrier()).thenReturn(new BarrierState(new WorldPoint(3614, 9511, 0), CellTier.STRONG, 62, 58));
		when(plugin.getSnapshot()).thenReturn(Snapshot.builder().location(Location.TEMPLE).phase(GamePhase.ACTIVE).secondsSinceStart(200).secondsToNextPortal(90)
			.savedElementalPoints(5).savedCatalyticPoints(3).elementalEnergy(120).chargedCell(CellTier.STRONG).bindingNecklaceWorn(true).necklaceCharges(9).build());
	}

	private Dimension draw()
	{
		image = new BufferedImage(1000, 1200, BufferedImage.TYPE_INT_ARGB);
		Graphics2D graphics = image.createGraphics();
		graphics.setFont(FontManager.getRunescapeFont());
		// A panel takes its size from the frame before.
		overlay.render(graphics);
		Dimension size = overlay.render(graphics);
		assertTrue("left as it was", graphics.getTransform().isIdentity());
		graphics.dispose();
		return size;
	}

	@Test
	public void itCanBeTurnedOff()
	{
		assertTrue(draw().height > 0);
		when(config.showOverlay()).thenReturn(false);
		assertNull(draw());
	}

	@Test
	public void itMakesWayForTheSidePanel()
	{
		when(plugin.isAdviceInPanel()).thenReturn(true);
		assertNull(draw());
		when(plugin.isAdviceInPanel()).thenReturn(false);
		assertTrue(draw().height > 0);
	}

	@Test
	public void howToSwitchStrategyIsSaidAsWell()
	{
		when(plugin.getStrategyWarning()).thenReturn("You're alone here.");
		int without = draw().height;
		when(plugin.getStrategyFit()).thenReturn(Strategy.SOLO);
		assertTrue(draw().height > without);
	}

	@Test
	public void aStrategyThatDoesNotFitIsSaidInEitherLayout()
	{
		for (boolean compact : new boolean[]{true, false})
		{
			when(config.compactOverlay()).thenReturn(compact);
			when(plugin.getStrategyWarning()).thenReturn(null);
			int without = draw().height;
			when(plugin.getStrategyWarning()).thenReturn("You're alone here.");
			assertTrue(draw().height > without);
		}
	}

	@Test
	public void theSizeGoesForEitherLayout()
	{
		// Short lines: between the whole sizes the letters are a little wider, and a full line may wrap.
		when(plugin.getInstruction()).thenReturn(Instruction.builder().step(Step.GO_TO_ALTAR).headline("Enter the fire portal guardian").detail("Overcharged cell").build());
		when(plugin.getFollowUp()).thenReturn(Instruction.builder().step(Step.CELL_GUARDIAN).headline("Make a guardian").build());
		for (boolean compact : new boolean[]{true, false})
		{
			when(config.compactOverlay()).thenReturn(compact);
			when(config.overlaySize()).thenReturn(100);
			Dimension normal = draw();
			when(config.overlaySize()).thenReturn(200);
			assertEquals(new Dimension(2 * normal.width, 2 * normal.height), draw());
			when(config.overlaySize()).thenReturn(75);
			Dimension small = draw();
			assertEquals(normal.width * 0.75, small.width, 1);
			assertEquals(normal.height * 0.75, small.height, 1);
		}
	}

	@Test
	public void aWidthDraggedToIsKeptAtAnySize()
	{
		Dimension dragged = new Dimension(300, 0);
		overlay.setPreferredSize(dragged);
		for (int percent : new int[]{100, 150, 200})
		{
			when(config.overlaySize()).thenReturn(percent);
			assertEquals(300, draw().width, 2);
			assertEquals(dragged, overlay.getPreferredSize());
		}
	}

	@Test
	public void eachBoxTakesItsLineAway()
	{
		when(config.compactOverlay()).thenReturn(false);
		int all = draw().height;
		when(config.overlayDetails()).thenReturn(false);
		all = shorter(all);
		// The next step is also worked out for the cell tables alone.
		when(config.showNextStep()).thenReturn(false);
		all = shorter(all);
		when(config.showTimers()).thenReturn(false);
		all = shorter(all);
		when(config.overlayRewardPoints()).thenReturn(false);
		all = shorter(all);
		when(config.gamePoints()).thenReturn(false);
		all = shorter(all);
		when(config.overlayCell()).thenReturn(false);
		all = shorter(all);
		when(config.overlayHealth()).thenReturn(false);
		all = shorter(all);
		when(config.overlayNecklace()).thenReturn(false);
		shorter(all);
	}

	// Recorded, 7:20: this title ran over both edges of the full layout.
	@Test
	public void aTitleWiderThanThePanelTakesASecondLine()
	{
		when(config.compactOverlay()).thenReturn(false);
		for (int percent : new int[]{75, 100, 200})
		{
			when(config.overlaySize()).thenReturn(percent);
			assertEquals("a short one takes one line", titled("Enter the portal", percent), titled("Enter the fire portal guardian", percent), 1);
			assertTrue(titled("Recharge the barrier, then run to the fire altar", percent) > titled("Enter the portal", percent) + 8 * percent / 100);
		}
		// Dragged wider it fits again.
		when(config.overlaySize()).thenReturn(100);
		overlay.setPreferredSize(new Dimension(400, 0));
		assertEquals(titled("Enter the portal", 100), titled("Recharge the barrier, then run to the fire altar", 100));
	}

	private int titled(String headline, int percent)
	{
		when(plugin.getInstruction()).thenReturn(Instruction.builder().step(Step.GO_TO_ALTAR).headline(headline).build());
		return draw().height;
	}

	private int shorter(int before)
	{
		int now = draw().height;
		assertTrue(now + " under " + before, now < before);
		return now;
	}
}
