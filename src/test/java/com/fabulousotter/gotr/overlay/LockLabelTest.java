package com.fabulousotter.gotr.overlay;

import java.awt.Rectangle;
import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;
import org.junit.Test;

public class LockLabelTest
{
	private static final Rectangle INVENTORY = new Rectangle(770, 375, 190, 261);

	@Test
	public void theLabelStaysInsideTheInventoryAndOffItsSlot()
	{
		for (int slot = 0; slot < 28; slot++)
		{
			Rectangle at = new Rectangle(786 + slot % 4 * 42, 379 + slot / 4 * 36, 36, 32);
			Rectangle label = ItemHighlightOverlay.beside(at, INVENTORY, 130, 18);
			assertTrue("slot " + slot, INVENTORY.contains(label));
			assertTrue("slot " + slot, !label.intersects(at));
		}
		assertEquals(786, ItemHighlightOverlay.beside(new Rectangle(786, 379, 36, 32), INVENTORY, 130, 18).x);
	}
}
