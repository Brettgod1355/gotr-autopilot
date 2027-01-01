package com.fabulousotter.gotr.panel;

import java.awt.image.BufferedImage;
import java.nio.file.Files;
import java.nio.file.Paths;
import org.junit.Test;

import static org.junit.Assert.assertArrayEquals;
import static org.junit.Assert.assertEquals;

public class PanelHeaderTest
{
	@Test
	public void theLogosFitTheirSquareWithoutBeingStretched()
	{
		BufferedImage discord = PanelHeader.logo("discord_white.png");
		assertEquals(16, discord.getWidth());
		assertEquals(12, discord.getHeight());
		BufferedImage github = PanelHeader.logo("github_white.png");
		assertEquals(16, github.getWidth());
		assertEquals(16, github.getHeight());
	}

	@Test
	public void nothingMovesUnderTheMouse()
	{
		for (String[] pair : new String[][]{{"discord_white.png", "discord_blurple.png"}, {"github_white.png", "github_green.png"}})
		{
			BufferedImage resting = PanelHeader.logo(pair[0]);
			BufferedImage hovered = PanelHeader.logoLike(pair[1], resting);
			assertEquals(resting.getWidth(), hovered.getWidth());
			assertEquals(resting.getHeight(), hovered.getHeight());
		}
	}

	@Test
	public void theCopiesInTheJarAreTheSame() throws Exception
	{
		for (String file : new String[]{"LICENSE", "THIRD_PARTY_NOTICES.md"})
		{
			assertArrayEquals(file, Files.readAllBytes(Paths.get(file)), Files.readAllBytes(Paths.get("src/main/resources/META-INF", file)));
		}
	}
}
