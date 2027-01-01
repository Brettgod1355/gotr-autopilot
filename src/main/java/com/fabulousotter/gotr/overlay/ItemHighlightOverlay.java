/*
 * Copyright (c) 2026, FabulousOtter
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
package com.fabulousotter.gotr.overlay;

import com.fabulousotter.gotr.GotrAutopilotConfig;
import com.fabulousotter.gotr.GotrAutopilotPlugin;
import com.fabulousotter.gotr.plan.Instruction;
import com.fabulousotter.gotr.plan.Step;
import com.fabulousotter.gotr.plan.Urgency;
import com.fabulousotter.gotr.state.Location;
import com.fabulousotter.gotr.state.PouchState;
import com.fabulousotter.gotr.state.Snapshot;
import java.awt.BasicStroke;
import java.awt.Color;
import java.awt.FontMetrics;
import java.awt.Graphics2D;
import java.awt.Rectangle;
import java.awt.Stroke;
import java.util.Locale;
import javax.annotation.Nullable;
import javax.inject.Inject;
import net.runelite.api.Client;
import net.runelite.api.Item;
import net.runelite.api.ItemContainer;
import net.runelite.api.Point;
import net.runelite.api.gameval.InterfaceID;
import net.runelite.api.gameval.InventoryID;
import net.runelite.api.gameval.ItemID;
import net.runelite.api.widgets.Widget;
import net.runelite.api.widgets.WidgetItem;
import net.runelite.api.widgets.WidgetUtil;
import net.runelite.client.ui.overlay.OverlayUtil;
import net.runelite.client.ui.overlay.WidgetItemOverlay;

public class ItemHighlightOverlay extends WidgetItemOverlay
{
	private static final Stroke STROKE = new BasicStroke(2f);
	private static final String DROP_LABEL = "DROP";
	private static final String KEEP_LABEL = "KEEP";
	private static final String LOCK_LABEL = "LOCK";
	private static final String REPAIR_LABEL = "FIX";
	private static final String LOCK_HOW = "Right-click: Lock-slot";
	private static final Color LOCK_HOW_BACKGROUND = new Color(0, 0, 0, 190);

	private final Client client;
	private final GotrAutopilotPlugin plugin;
	private final GotrAutopilotConfig config;

	// The slot of the essence to drop, looked up once per game tick rather than per item drawn.
	private int dropSlotTick = -1;
	private int dropSlot = -1;

	@Inject
	ItemHighlightOverlay(Client client, GotrAutopilotPlugin plugin, GotrAutopilotConfig config)
	{
		this.client = client;
		this.plugin = plugin;
		this.config = config;
		showOnInventory();
	}

	@Override
	public void renderItemOverlay(Graphics2D graphics, int itemId, WidgetItem item)
	{
		Instruction instruction = plugin.getInstruction();
		boolean keep = instruction.getKeep().contains(itemId);
		boolean lock = instruction.getLock().contains(itemId);
		boolean repair = config.highlightWornPouch() && marksRepair(plugin.getSnapshot(), instruction.getStep(), itemId);
		if (!keep && !lock && !repair && !instruction.getItems().contains(itemId))
		{
			return;
		}
		Rectangle bounds = item.getCanvasBounds();
		if (bounds == null)
		{
			return;
		}
		if (lock)
		{
			warn(graphics, bounds, LOCK_LABEL);
			// Once, by the first of them.
			if (itemId == instruction.getLock().iterator().next())
			{
				lockHow(graphics, bounds, item.getWidget());
			}
			return;
		}
		if (keep)
		{
			warn(graphics, bounds, KEEP_LABEL);
			return;
		}
		if (repair)
		{
			warn(graphics, bounds, REPAIR_LABEL);
			return;
		}
		if (toDrop(instruction, itemId))
		{
			// Only one essence goes: mark the first stack in the bag and nothing else.
			if (item.getWidget() == null || item.getWidget().getIndex() != firstSlotOf(itemId))
			{
				return;
			}
			warn(graphics, bounds, DROP_LABEL);
			return;
		}
		Color color = instruction.getUrgency() == Urgency.HIGH ? config.urgentColor() : config.highlightColor();
		outline(graphics, bounds, color);
	}

	// At the altar the essence is named to be crafted: outlined like any other item.
	static boolean toDrop(Instruction instruction, int itemId)
	{
		return itemId == ItemID.GOTR_GUARDIAN_ESSENCE && instruction.getStep() != Step.CRAFT_RUNES;
	}

	// In the lobby there is time to see to it, and during the repair it shows which pouch is meant.
	static boolean marksRepair(Snapshot s, Step step, int itemId)
	{
		if (s.getLocation() != Location.LOBBY && step != Step.PRE_REPAIR_POUCHES)
		{
			return false;
		}
		for (PouchState pouch : s.getPouches())
		{
			if (pouch.getItemId() == itemId)
			{
				return pouch.isDegraded() || s.getPouchesWearing().contains(pouch.getType().name().toLowerCase(Locale.ROOT));
			}
		}
		return false;
	}

	// Slots can be locked only beside an open bank or on the pool's deposit screen.
	private static void lockHow(Graphics2D graphics, Rectangle bounds, @Nullable Widget slot)
	{
		int group = slot == null ? -1 : WidgetUtil.componentToInterface(slot.getId());
		Widget inventory = group == InterfaceID.BANKSIDE || group == InterfaceID.BANK_DEPOSITBOX ? slot.getParent() : null;
		if (inventory == null || inventory.getBounds() == null)
		{
			return;
		}
		FontMetrics metrics = graphics.getFontMetrics();
		Rectangle text = beside(bounds, inventory.getBounds(), metrics.stringWidth(LOCK_HOW) + 4, metrics.getHeight() + 2);
		graphics.setColor(LOCK_HOW_BACKGROUND);
		graphics.fill(text);
		OverlayUtil.renderTextLocation(graphics, new Point(text.x + 2, text.y + metrics.getAscent() + 1), LOCK_HOW, Color.WHITE);
	}

	// Below the slot, or above it in the last row, and never past the sides of the inventory.
	static Rectangle beside(Rectangle slot, Rectangle inventory, int width, int height)
	{
		int x = Math.max(inventory.x, Math.min(slot.x, inventory.x + inventory.width - width));
		int below = slot.y + slot.height + 2;
		return new Rectangle(x, below + height <= inventory.y + inventory.height ? below : slot.y - height - 2, width, height);
	}

	private static void warn(Graphics2D graphics, Rectangle bounds, String label)
	{
		outline(graphics, bounds, Color.RED);
		FontMetrics metrics = graphics.getFontMetrics();
		int x = bounds.x + (bounds.width - metrics.stringWidth(label)) / 2;
		int y = bounds.y + (bounds.height + metrics.getAscent()) / 2 - 1;
		OverlayUtil.renderTextLocation(graphics, new Point(x, y), label, Color.RED);
	}

	private static void outline(Graphics2D graphics, Rectangle bounds, Color color)
	{
		Stroke old = graphics.getStroke();
		graphics.setStroke(STROKE);
		graphics.setColor(color);
		graphics.drawRect(bounds.x, bounds.y, bounds.width, bounds.height);
		graphics.setStroke(old);
	}

	private int firstSlotOf(int itemId)
	{
		int tick = client.getTickCount();
		if (tick == dropSlotTick)
		{
			return dropSlot;
		}
		dropSlotTick = tick;
		dropSlot = -1;
		ItemContainer inventory = client.getItemContainer(InventoryID.INV);
		if (inventory == null)
		{
			return dropSlot;
		}
		Item[] items = inventory.getItems();
		for (int i = 0; i < items.length; i++)
		{
			if (items[i].getId() == itemId)
			{
				dropSlot = i;
				break;
			}
		}
		return dropSlot;
	}
}
