package com.fabulousotter.gotr;

import java.nio.file.Files;
import java.nio.file.Paths;
import org.junit.Test;

import static org.junit.Assert.assertEquals;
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
		String line = "GOTR Autopilot updated to " + WhatsNew.VERSION + ": " + WhatsNew.NOTE + ".";
		assertEquals(line, WhatsNew.message("", true));
		assertEquals(line, WhatsNew.message(null, true));
		assertEquals(line, WhatsNew.message("1.0.9", false));
		assertNull(WhatsNew.message("", false));
		assertNull(WhatsNew.message(WhatsNew.VERSION, true));
	}
}
