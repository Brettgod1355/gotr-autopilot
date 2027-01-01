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
import com.fabulousotter.gotr.plan.Step;
import java.awt.Dimension;
import java.awt.Graphics2D;
import javax.annotation.Nullable;
import javax.inject.Inject;
import net.runelite.api.Client;
import net.runelite.api.gameval.InterfaceID;
import net.runelite.api.widgets.Widget;
import net.runelite.client.ui.overlay.Overlay;
import net.runelite.client.ui.overlay.OverlayLayer;
import net.runelite.client.ui.overlay.OverlayPosition;
import net.runelite.client.util.Text;

/**
 * While the step is to repair the pouches, outlines the Dark Mage in the list of contacts and the
 * lines of his dialogue that lead to the repair.
 */
public class PouchRepairOverlay extends Overlay
{
	private static final String DARK_MAGE = "Dark Mage";
	private static final String ASK_FOR_HELP = "I need your help with something.";
	private static final String ASK_FOR_REPAIR = "Can you repair my pouches?";
	private static final int SEARCH_DEPTH = 4;

	private final Client client;
	private final GotrAutopilotPlugin plugin;
	private final GotrAutopilotConfig config;

	@Inject
	PouchRepairOverlay(Client client, GotrAutopilotPlugin plugin, GotrAutopilotConfig config)
	{
		this.client = client;
		this.plugin = plugin;
		this.config = config;
		setPosition(OverlayPosition.DYNAMIC);
		setLayer(OverlayLayer.ABOVE_WIDGETS);
	}

	@Override
	public Dimension render(Graphics2D graphics)
	{
		if (!config.highlightPouchRepair() || plugin.getInstruction().getStep() != Step.PRE_REPAIR_POUCHES)
		{
			return null;
		}
		SpellOverlay.outline(graphics, find(client.getWidget(InterfaceID.LunarContactNpc.UNIVERSE), DARK_MAGE, SEARCH_DEPTH), config.highlightColor());
		Widget options = client.getWidget(InterfaceID.Chatmenu.OPTIONS);
		Widget line = find(options, ASK_FOR_REPAIR, 1);
		SpellOverlay.outline(graphics, line != null ? line : find(options, ASK_FOR_HELP, 1), config.highlightColor());
		return null;
	}

	// The first visible widget with exactly this text, at most so many levels down.
	@Nullable
	static Widget find(@Nullable Widget widget, String text, int depth)
	{
		if (widget == null || widget.isHidden())
		{
			return null;
		}
		if (widget.getText() != null && text.equalsIgnoreCase(Text.removeTags(widget.getText()).trim()))
		{
			return widget;
		}
		if (depth == 0)
		{
			return null;
		}
		for (Widget[] children : new Widget[][]{widget.getDynamicChildren(), widget.getStaticChildren(), widget.getNestedChildren()})
		{
			if (children == null)
			{
				continue;
			}
			for (Widget child : children)
			{
				Widget found = find(child, text, depth - 1);
				if (found != null)
				{
					return found;
				}
			}
		}
		return null;
	}
}
