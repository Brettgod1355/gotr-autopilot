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
package com.fabulousotter.gotr.panel;

import java.awt.BorderLayout;
import java.awt.Color;
import java.awt.Cursor;
import java.awt.Dimension;
import java.awt.GridLayout;
import java.awt.event.MouseAdapter;
import java.awt.event.MouseEvent;
import java.awt.image.BufferedImage;
import javax.swing.ImageIcon;
import javax.swing.JLabel;
import javax.swing.JPanel;
import net.runelite.client.ui.FontManager;
import net.runelite.client.util.ImageUtil;
import net.runelite.client.util.LinkBrowser;

/** The plugin's name, with a button each for its Discord and its GitHub page. */
class PanelHeader extends JPanel
{
	static final String DISCORD = "https://discord.gg/c85DK83jWx";
	static final String GITHUB = "https://github.com/Brettgod1355/gotr-autopilot";
	static final int LOGO_SIZE = 16;
	private static final int BUTTON_SIZE = 24;

	PanelHeader()
	{
		super(new BorderLayout());
		setOpaque(false);
		JLabel title = new JLabel("GOTR Autopilot");
		title.setFont(FontManager.getRunescapeBoldFont());
		title.setForeground(Color.WHITE);
		JPanel links = new JPanel(new GridLayout(1, 2, 4, 0));
		links.setOpaque(false);
		links.add(link("discord_white.png", "discord_blurple.png", "Questions, ideas and bug reports on Discord", DISCORD));
		links.add(link("github_white.png", "github_green.png", "Code, bug reports and requests on GitHub", GITHUB));
		add(title, BorderLayout.WEST);
		add(links, BorderLayout.EAST);
	}

	// Both versions are the brands' own files, only scaled: neither allows its logo to be recoloured.
	private static JLabel link(String file, String hoverFile, String tooltip, String url)
	{
		BufferedImage logo = logo(file);
		ImageIcon resting = new ImageIcon(logo);
		ImageIcon hovered = new ImageIcon(logoLike(hoverFile, logo));
		JLabel button = new JLabel(resting, JLabel.CENTER);
		button.setOpaque(true);
		button.setBackground(Color.BLACK);
		button.setPreferredSize(new Dimension(BUTTON_SIZE, BUTTON_SIZE));
		button.setToolTipText(tooltip);
		button.setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
		button.addMouseListener(new MouseAdapter()
		{
			@Override
			public void mousePressed(MouseEvent e)
			{
				LinkBrowser.browse(url);
			}

			@Override
			public void mouseEntered(MouseEvent e)
			{
				button.setIcon(hovered);
			}

			@Override
			public void mouseExited(MouseEvent e)
			{
				button.setIcon(resting);
			}
		});
		return button;
	}

	/** Scaled to fit its square without being stretched. */
	static BufferedImage logo(String file)
	{
		BufferedImage image = ImageUtil.loadImageResource(PanelHeader.class, file);
		double scale = (double) LOGO_SIZE / Math.max(image.getWidth(), image.getHeight());
		return ImageUtil.resizeImage(image, (int) Math.round(image.getWidth() * scale), (int) Math.round(image.getHeight() * scale));
	}

	/** At exactly the size of the other version, so that nothing moves under the mouse. */
	static BufferedImage logoLike(String file, BufferedImage other)
	{
		return ImageUtil.resizeImage(ImageUtil.loadImageResource(PanelHeader.class, file), other.getWidth(), other.getHeight());
	}
}
