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
import com.fabulousotter.gotr.plan.Spell;
import com.fabulousotter.gotr.plan.Step;
import java.awt.BasicStroke;
import java.awt.Color;
import java.awt.Dimension;
import java.awt.Graphics2D;
import java.awt.Rectangle;
import java.awt.Stroke;
import javax.annotation.Nullable;
import javax.inject.Inject;
import net.runelite.api.Client;
import net.runelite.api.gameval.InterfaceID;
import net.runelite.api.widgets.Widget;
import net.runelite.client.ui.overlay.Overlay;
import net.runelite.client.ui.overlay.OverlayLayer;
import net.runelite.client.ui.overlay.OverlayPosition;

/**
 * Outlines the spell a step needs, or the magic tab while the spellbook is closed. With Magic
 * Imbue up it is the inventory tab, as the runes to use on the altar are there.
 */
public class SpellOverlay extends Overlay
{
	private static final Stroke STROKE = new BasicStroke(2f);

	private final Client client;
	private final GotrAutopilotPlugin plugin;
	private final GotrAutopilotConfig config;

	@Inject
	SpellOverlay(Client client, GotrAutopilotPlugin plugin, GotrAutopilotConfig config)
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
		Spell spell = plugin.getInstruction().getSpell();
		if (spell != null && enabled(spell))
		{
			Widget widget = client.getWidget(spell.getWidgetId());
			if (widget == null || widget.isHidden())
			{
				widget = tab(InterfaceID.Toplevel.STONE6, InterfaceID.ToplevelOsrsStretch.STONE6, InterfaceID.ToplevelPreEoc.STONE6);
			}
			outline(graphics, widget, config.highlightColor());
		}
		else if (config.highlightMagicImbue() && plugin.getInstruction().getStep() == Step.CRAFT_RUNES && plugin.getSnapshot().isMagicImbueActive())
		{
			Widget book = client.getWidget(Spell.MAGIC_IMBUE.getWidgetId());
			if (book != null && !book.isHidden())
			{
				outline(graphics, tab(InterfaceID.Toplevel.STONE3, InterfaceID.ToplevelOsrsStretch.STONE3, InterfaceID.ToplevelPreEoc.STONE3),
					config.highlightColor());
			}
		}
		return null;
	}

	private boolean enabled(Spell spell)
	{
		if (spell == Spell.MAGIC_IMBUE)
		{
			return config.highlightMagicImbue();
		}
		// Once cast, the list of contacts and the dialogue are outlined instead.
		return config.highlightPouchRepair() && client.getWidget(InterfaceID.LunarContactNpc.UNIVERSE) == null
			&& client.getWidget(InterfaceID.Chatmenu.OPTIONS) == null;
	}

	// A side panel tab in the layout on screen: fixed, classic resizable or modern resizable.
	@Nullable
	private Widget tab(int fixed, int classic, int modern)
	{
		for (int id : new int[]{fixed, classic, modern})
		{
			Widget widget = client.getWidget(id);
			if (widget != null && !widget.isHidden())
			{
				return widget;
			}
		}
		return null;
	}

	static void outline(Graphics2D graphics, @Nullable Widget widget, Color color)
	{
		Rectangle bounds = widget == null || widget.isHidden() ? null : widget.getBounds();
		if (bounds == null || bounds.isEmpty())
		{
			return;
		}
		Stroke old = graphics.getStroke();
		graphics.setStroke(STROKE);
		graphics.setColor(color);
		graphics.drawRect(bounds.x, bounds.y, bounds.width, bounds.height);
		graphics.setStroke(old);
	}
}
