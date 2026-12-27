package com.fabulousotter.gotr;

import java.nio.file.Files;
import java.nio.file.Paths;
import org.junit.Test;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

public class WhatsNewTest
{
	@Test
	public void versionMatchesTheProperties() throws Exception
	{
		assertTrue(Files.readAllLines(Paths.get("runelite-plugin.properties")).contains("version=" + WhatsNew.VERSION));
	}

	@Test
	public void anUpdateIsSaidOnceAndAFreshInstallHearsNothing()
	{
		String message = WhatsNew.message("", true);
		assertNotNull(message);
		assertEquals(message, WhatsNew.message(null, true));
		assertEquals(message, WhatsNew.message("1.0.9", false));
		assertNull(WhatsNew.message("", false));
		assertNull(WhatsNew.message(WhatsNew.VERSION, true));
	}

	@Test
	public void everyNoteIsALineOfItsOwnInTheSameColour()
	{
		String[] lines = WhatsNew.message("", true).split("<br>");
		assertEquals(1 + WhatsNew.NOTES.length, lines.length);
		assertEquals(ChatLines.COLOUR + "GOTR Autopilot updated to " + WhatsNew.VERSION + ":", lines[0]);
		for (int i = 0; i < WhatsNew.NOTES.length; i++)
		{
			assertEquals(ChatLines.COLOUR + "* " + WhatsNew.NOTES[i], lines[i + 1]);
		}
	}
}
