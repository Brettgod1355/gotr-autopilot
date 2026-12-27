package com.fabulousotter.gotr;

import net.runelite.api.Client;
import net.runelite.api.MessageNode;
import net.runelite.api.events.ResizeableChanged;
import net.runelite.api.events.VarbitChanged;
import net.runelite.api.gameval.VarbitID;
import org.junit.Before;
import org.junit.Test;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

public class ChatLinesTest
{
	private static final String TEXT = "<col>[GOTR]<br><col>* A note";
	private static final String YELLOW = "<col=ffff00>[GOTR]<br><col=ffff00>* A note";
	private static final String RED = "<col=7f0000>[GOTR]<br><col=7f0000>* A note";

	private final Client client = mock(Client.class);
	private final MessageNode node = mock(MessageNode.class);
	private final ChatLines chat = new ChatLines(client);

	@Before
	public void answerWithTheNode()
	{
		when(client.addChatMessage(any(), anyString(), anyString(), any())).thenReturn(node);
	}

	@Test
	public void yellowOnlyOnATransparentChatBoxInResizableMode()
	{
		chatBox(true, 1);
		chat.say(TEXT);
		said(YELLOW, 1);

		chatBox(true, 0);
		chat.say(TEXT);
		said(RED, 1);

		// Fixed mode with the setting still on.
		chatBox(false, 1);
		chat.say(TEXT);
		said(RED, 2);
	}

	@Test
	public void linesAreColouredAgainWhenTheChatBoxSwitches()
	{
		chatBox(true, 1);
		chat.say(TEXT);

		chatBox(true, 0);
		chat.onVarbitChanged(varbit(VarbitID.CHATBOX_TRANSPARENCY));
		verify(node).setValue(RED);

		chatBox(true, 1);
		chat.onVarbitChanged(varbit(VarbitID.CHATBOX_TRANSPARENCY));
		verify(node).setValue(YELLOW);

		chatBox(false, 1);
		chat.onResizeableChanged(new ResizeableChanged());
		verify(node, times(2)).setValue(RED);
		verify(client, times(3)).refreshChat();
	}

	@Test
	public void nothingIsTouchedWithoutASwitch()
	{
		chatBox(true, 1);
		chat.say(TEXT);
		chat.onVarbitChanged(varbit(VarbitID.CHATBOX_TRANSPARENCY));
		chat.onResizeableChanged(new ResizeableChanged());

		chatBox(true, 0);
		chat.onVarbitChanged(varbit(VarbitID.CHATBOX_TRANSPARENCY + 1));
		verify(node, never()).setValue(anyString());
		verify(client, never()).refreshChat();
	}

	@Test
	public void onlyTheLastLinesAreKept()
	{
		MessageNode first = mock(MessageNode.class);
		when(client.addChatMessage(any(), anyString(), anyString(), any())).thenReturn(first, node);
		for (int i = 0; i <= ChatLines.KEPT; i++)
		{
			chat.say(TEXT);
		}
		chatBox(true, 1);
		chat.onResizeableChanged(new ResizeableChanged());
		verify(first, never()).setValue(anyString());
		verify(node, times(ChatLines.KEPT)).setValue(YELLOW);
	}

	private void chatBox(boolean resizable, int transparency)
	{
		when(client.isResized()).thenReturn(resizable);
		when(client.getVarbitValue(VarbitID.CHATBOX_TRANSPARENCY)).thenReturn(transparency);
	}

	private void said(String text, int times)
	{
		verify(client, times(times)).addChatMessage(any(), eq(""), eq(text), any());
	}

	private static VarbitChanged varbit(int id)
	{
		VarbitChanged event = new VarbitChanged();
		event.setVarbitId(id);
		return event;
	}
}
