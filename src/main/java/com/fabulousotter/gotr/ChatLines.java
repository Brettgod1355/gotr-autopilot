/*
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
package com.fabulousotter.gotr;

import java.util.ArrayDeque;
import java.util.Deque;
import javax.inject.Inject;
import javax.inject.Singleton;
import net.runelite.api.ChatMessageType;
import net.runelite.api.Client;
import net.runelite.api.MessageNode;
import net.runelite.api.events.ResizeableChanged;
import net.runelite.api.events.VarbitChanged;
import net.runelite.api.gameval.VarbitID;
import net.runelite.client.eventbus.Subscribe;

/**
 * What the plugin says in chat, in a colour that can be read on the chat box as it is: yellow on the
 * transparent one, dark red on the parchment. The recent lines are kept, to be coloured again when
 * the player switches between the two.
 */
@Singleton
class ChatLines
{
	/** Stands where the colour starts, and has to be said again after a line break. */
	static final String COLOUR = "<col>";
	static final String ON_TRANSPARENT = "<col=ffff00>";
	static final String ON_PARCHMENT = "<col=7f0000>";
	/** As many as the game itself keeps of one type. */
	static final int KEPT = 100;

	private final Client client;
	private final Deque<Line> lines = new ArrayDeque<>();
	private boolean transparent;

	@Inject
	ChatLines(Client client)
	{
		this.client = client;
	}

	void say(String text)
	{
		// Also when no switch was seen, such as one made while logged out.
		recolour();
		MessageNode node = client.addChatMessage(ChatMessageType.GAMEMESSAGE, "", coloured(text), null);
		if (node == null)
		{
			return;
		}
		lines.addLast(new Line(node, text));
		if (lines.size() > KEPT)
		{
			lines.removeFirst();
		}
	}

	void clear()
	{
		lines.clear();
	}

	@Subscribe
	public void onVarbitChanged(VarbitChanged event)
	{
		if (event.getVarbitId() == VarbitID.CHATBOX_TRANSPARENCY)
		{
			recolour();
		}
	}

	@Subscribe
	public void onResizeableChanged(ResizeableChanged event)
	{
		recolour();
	}

	private void recolour()
	{
		// In fixed mode the chat box is parchment whatever the setting says.
		boolean now = client.isResized() && client.getVarbitValue(VarbitID.CHATBOX_TRANSPARENCY) != 0;
		if (now == transparent)
		{
			return;
		}
		transparent = now;
		if (lines.isEmpty())
		{
			return;
		}
		for (Line line : lines)
		{
			line.node.setValue(coloured(line.text));
		}
		client.refreshChat();
	}

	private String coloured(String text)
	{
		return text.replace(COLOUR, transparent ? ON_TRANSPARENT : ON_PARCHMENT);
	}

	private static final class Line
	{
		private final MessageNode node;
		private final String text;

		private Line(MessageNode node, String text)
		{
			this.node = node;
			this.text = text;
		}
	}
}
