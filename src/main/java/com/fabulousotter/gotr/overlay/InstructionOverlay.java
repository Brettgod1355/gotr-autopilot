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
import com.fabulousotter.gotr.plan.Planner;
import com.fabulousotter.gotr.plan.Step;
import com.fabulousotter.gotr.plan.Strategy;
import com.fabulousotter.gotr.plan.Urgency;
import com.fabulousotter.gotr.state.BarrierState;
import com.fabulousotter.gotr.state.GamePhase;
import com.fabulousotter.gotr.state.GuardianState;
import com.fabulousotter.gotr.state.Location;
import com.fabulousotter.gotr.state.Snapshot;
import java.awt.Color;
import java.awt.Dimension;
import java.awt.Font;
import java.awt.FontMetrics;
import java.awt.Graphics2D;
import java.awt.Point;
import java.awt.Rectangle;
import java.awt.RenderingHints;
import java.awt.geom.AffineTransform;
import java.util.List;
import javax.annotation.Nullable;
import javax.inject.Inject;
import net.runelite.client.ui.FontManager;
import net.runelite.client.ui.overlay.components.LayoutableRenderableEntity;
import net.runelite.client.ui.overlay.components.LineComponent;
import net.runelite.client.ui.overlay.components.TitleComponent;
import net.runelite.client.ui.overlay.OverlayPanel;
import net.runelite.client.ui.overlay.OverlayPosition;

public class InstructionOverlay extends OverlayPanel
{
	private static final Color INFO = new Color(200, 200, 200);
	/** Mass games last some ten minutes: an estimate far beyond is noise. */
	private static final int MAX_CLOSE_SHOWN_SECONDS = 15 * 60;
	// The step to come, apart from the one to do now and its details.
	private static final Color NEXT = new Color(110, 200, 255);
	private static final Color NORMAL = new Color(120, 255, 200);
	private static final Color HIGH = new Color(255, 120, 120);
	private static final int FULL_WIDTH = 200;
	private static final int FULL_BORDER = 5;
	private static final int LOW_BARRIER_PERCENT = 35;
	private static final int LOW_GUARDIAN_PERCENT = 25;

	private final GotrAutopilotPlugin plugin;
	private final GotrAutopilotConfig config;
	private String detail = "";
	private String[] detailLines = new String[0];

	@Inject
	InstructionOverlay(GotrAutopilotPlugin plugin, GotrAutopilotConfig config)
	{
		this.plugin = plugin;
		this.config = config;
		setPosition(OverlayPosition.TOP_LEFT);
		setPriority(PRIORITY_HIGH);
	}

	@Override
	public Dimension render(Graphics2D graphics)
	{
		Instruction instruction = plugin.getInstruction();
		if (!config.showOverlay() || instruction.getStep() == Step.NOT_IN_GAME)
		{
			return null;
		}
		boolean compact = config.compactOverlay();
		Font small = FontManager.getRunescapeSmallFont();
		panelComponent.setPreferredSize(new Dimension(compact ? 180 : FULL_WIDTH, 0));
		panelComponent.setBorder(compact ? new Rectangle(4, 3, 4, 3) : new Rectangle(FULL_BORDER, FULL_BORDER, FULL_BORDER, FULL_BORDER));
		panelComponent.setGap(new Point(0, compact ? 1 : 0));
		Color color = instruction.getUrgency() == Urgency.HIGH ? HIGH : instruction.getUrgency() == Urgency.INFO ? INFO : NORMAL;
		if (compact)
		{
			// A line rather than a title so a long headline wraps instead of running off the panel.
			panelComponent.getChildren().add(LineComponent.builder().left(instruction.getHeadline()).leftColor(color).leftFont(small).build());
		}
		else
		{
			title(graphics.getFontMetrics(), instruction.getHeadline(), color);
		}
		if (!detail.equals(instruction.getDetail()))
		{
			detail = instruction.getDetail();
			detailLines = detail.split(" - ");
		}
		for (String part : detailLines)
		{
			if (!part.isEmpty() && config.overlayDetails())
			{
				panelComponent.getChildren().add(LineComponent.builder().left(part).leftFont(small).build());
			}
		}
		Instruction then = plugin.getFollowUp();
		if (then != null && config.showNextStep())
		{
			String headline = then.getHeadline();
			panelComponent.getChildren().add(LineComponent.builder()
				.left("Next: " + headline.substring(0, 1).toLowerCase() + headline.substring(1)).leftColor(NEXT).leftFont(small).build());
		}
		if (plugin.getStrategyWarning() != null)
		{
			panelComponent.getChildren().add(LineComponent.builder().left(plugin.getStrategyWarning()).leftColor(HIGH).leftFont(small).build());
		}
		Snapshot s = plugin.getSnapshot();
		if (compact)
		{
			compactFigures(s);
			soloHealth(s, true);
		}
		else
		{
			List<LayoutableRenderableEntity> children = panelComponent.getChildren();
			int text = children.size();
			timers(s);
			figures(s);
			soloHealth(s, false);
			if (children.size() > text)
			{
				// A gap between the step's text and the figures below it.
				children.add(text, LineComponent.builder().left(" ").build());
			}
		}
		return renderScaled(graphics, config.overlaySize());
	}

	// A title does not wrap by itself: one wider than the panel is put on more lines.
	private void title(FontMetrics font, String headline, Color color)
	{
		Dimension dragged = getPreferredSize();
		int room = (dragged == null ? FULL_WIDTH : dragged.width * 100 / config.overlaySize()) - 2 * FULL_BORDER;
		String line = "";
		for (String word : headline.split(" "))
		{
			String longer = line.isEmpty() ? word : line + " " + word;
			if (!line.isEmpty() && font.stringWidth(longer) > room)
			{
				panelComponent.getChildren().add(TitleComponent.builder().text(line).color(color).build());
				longer = word;
			}
			line = longer;
		}
		panelComponent.getChildren().add(TitleComponent.builder().text(line).color(color).build());
	}

	private Dimension renderScaled(Graphics2D graphics, int percent)
	{
		if (percent == 100)
		{
			return super.render(graphics);
		}
		double scale = percent / 100.0;
		AffineTransform transform = graphics.getTransform();
		Object smoothing = graphics.getRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING);
		// A width the player dragged it to is meant for the panel as it is seen.
		Dimension dragged = getPreferredSize();
		try
		{
			if (dragged != null)
			{
				setPreferredSize(new Dimension((int) Math.round(dragged.width / scale), (int) Math.round(dragged.height / scale)));
			}
			graphics.scale(scale, scale);
			if (percent % 100 != 0)
			{
				// The game's font is made of whole pixels, and uneven without this.
				graphics.setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING, RenderingHints.VALUE_TEXT_ANTIALIAS_ON);
			}
			Dimension size = super.render(graphics);
			return new Dimension((int) Math.ceil(size.width * scale), (int) Math.ceil(size.height * scale));
		}
		finally
		{
			setPreferredSize(dragged);
			graphics.setTransform(transform);
			if (smoothing != null)
			{
				graphics.setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING, smoothing);
			}
		}
	}

	/**
	 * Solo: the health of the barrier and of each guardian, always in sight. With ~ the barrier
	 * is out of view, and this is what may be left of it.
	 */
	private void soloHealth(Snapshot s, boolean compact)
	{
		BarrierState barrier = plugin.getSoloBarrier();
		if (!config.overlayHealth() || s.getPhase() != GamePhase.ACTIVE || config.strategy() != Strategy.SOLO)
		{
			return;
		}
		int left = barrier == null ? -1 : barrier.getEstimatedPercent();
		if (left >= 0)
		{
			healthLine("Barrier", (left < barrier.getHealthPercent() ? "~" : "") + left + "%", left < LOW_BARRIER_PERCENT, compact);
		}
		for (GuardianState guardian : s.getGuardians())
		{
			int health = guardian.getHealthPercent();
			healthLine(guardian.getTier().getLabel() + " guardian", guardianHealth(guardian), health >= 0 && health <= LOW_GUARDIAN_PERCENT, compact);
		}
	}

	// Its bar shows once it is hit: until then it is as good as new, as far as anyone can tell.
	static String guardianHealth(GuardianState guardian)
	{
		return guardian.getHealthPercent() < 0 ? "~100%" : guardian.getHealthPercent() + "%";
	}

	private void healthLine(String name, String value, boolean low, boolean compact)
	{
		if (compact)
		{
			smallLine(name, value, low ? HIGH : null);
		}
		else
		{
			line(name, value, low ? HIGH : null);
		}
	}

	/**
	 * The figures in small rows: the game clock and portal on the first, the reward points and
	 * the cell on the second, then those of the game under way, and the necklace only while it is worn.
	 */
	private void compactFigures(Snapshot s)
	{
		if (config.showTimers())
		{
			compactTimers(s);
		}
		String left = config.overlayRewardPoints() && (s.getSavedElementalPoints() >= 0 || s.getSavedCatalyticPoints() >= 0) ? "Points " + rewardPoints(s) : null;
		String right = config.overlayCell() && s.getChargedCell() != null ? s.getChargedCell().getLabel() + " cell" : null;
		if (left != null || right != null)
		{
			smallLine(left, right, null);
		}
		if (showsGamePoints(s))
		{
			smallLine("This game", gamePoints(s), null);
		}
		if (config.overlayNecklace() && s.isBindingNecklaceWorn())
		{
			smallLine("Necklace", s.getNecklaceCharges() + " charges", s.getNecklaceCharges() <= 2 ? HIGH : null);
		}
	}

	private void compactTimers(Snapshot s)
	{
		String left = null;
		String right = null;
		Color rightColor = null;
		if (s.getPhase() == GamePhase.ACTIVE)
		{
			StringBuilder sb = new StringBuilder();
			if (s.getSecondsSinceStart() >= 0)
			{
				sb.append(clock(s.getSecondsSinceStart()));
			}
			int close = secondsToClose(s);
			if (close >= 0)
			{
				sb.append(sb.length() > 0 ? "  " : "").append("closes ~").append(clock(close));
			}
			left = sb.toString();
			if (!s.isPortalOpen() && s.getSecondsToNextPortal() >= 0)
			{
				right = "portal ~" + s.getSecondsToNextPortal() + "s";
			}
		}
		else if (s.getPhase() == GamePhase.COUNTDOWN && s.getSecondsToStart() >= 0)
		{
			left = "starts in " + s.getSecondsToStart() + "s";
		}
		else if (s.getLocation() == Location.LOBBY && s.getSecondsToNextGame() >= 0)
		{
			left = "next game ~" + clock(s.getSecondsToNextGame());
		}
		// An open portal matters in any phase: the last one of a round is entered as it closes.
		if (s.isPortalOpen())
		{
			right = s.getPortalSecondsRemaining() >= 0 ? "portal " + s.getPortalSecondsRemaining() + "s" : "portal open";
			rightColor = HIGH;
		}
		if (left != null || right != null)
		{
			smallLine(left, right, rightColor);
		}
	}

	private boolean showsGamePoints(Snapshot s)
	{
		return config.gamePoints() && (s.getPhase() == GamePhase.ACTIVE || (s.getPhase() == GamePhase.CLOSING && !s.isGameLost()));
	}

	/** A hundred energy is a point, and what is left over the chance of one more. Rounded down, as a point is not yet made at 99. */
	static String gamePoints(Snapshot s)
	{
		return "E " + points(s.getElementalEnergy()) + " / C " + points(s.getCatalyticEnergy());
	}

	private static String points(int energy)
	{
		return energy / 100 + "." + energy % 100 / 10;
	}

	private static String rewardPoints(Snapshot s)
	{
		return "E " + Math.max(0, s.getSavedElementalPoints()) + " / C " + Math.max(0, s.getSavedCatalyticPoints());
	}

	// The rift closes some 19 s after fully charged. Early on, with little power gained yet, the
	// estimate runs to hours: that is noise, not a time, and -1.
	private static int secondsToClose(Snapshot s)
	{
		int close = s.getSecondsToClose() >= 0 ? s.getSecondsToClose() + Planner.FULL_TO_CLOSE_SECONDS : s.getSecondsToRiftClose();
		return close <= MAX_CLOSE_SHOWN_SECONDS ? close : -1;
	}

	private void smallLine(@Nullable String left, @Nullable String right, @Nullable Color rightColor)
	{
		Font small = FontManager.getRunescapeSmallFont();
		LineComponent.LineComponentBuilder builder = LineComponent.builder().leftFont(small).rightFont(small);
		if (left != null)
		{
			builder.left(left);
		}
		if (right != null)
		{
			builder.right(right);
		}
		if (rightColor != null)
		{
			builder.rightColor(rightColor);
		}
		panelComponent.getChildren().add(builder.build());
	}

	private void timers(Snapshot s)
	{
		if (!config.showTimers())
		{
			return;
		}
		if (s.getPhase() != GamePhase.ACTIVE && s.isPortalOpen())
		{
			// The last portal of a round can still be open as the round closes.
			line("Portal", s.getPortalSecondsRemaining() >= 0 ? "open - " + s.getPortalSecondsRemaining() + "s" : "open", HIGH);
		}
		if (s.getPhase() == GamePhase.ACTIVE)
		{
			if (s.getSecondsSinceStart() >= 0)
			{
				line("Game", clock(s.getSecondsSinceStart()));
			}
			if (s.isPortalOpen())
			{
				line("Portal", s.getPortalSecondsRemaining() >= 0 ? "open - " + s.getPortalSecondsRemaining() + "s" : "open", HIGH);
			}
			else if (s.getSecondsToNextPortal() >= 0)
			{
				line("Next portal", "~" + s.getSecondsToNextPortal() + "s");
			}
			int close = secondsToClose(s);
			if (close >= 0)
			{
				line("Rift closes", "~" + clock(close), close < 60 ? HIGH : null);
			}
		}
		else if (s.getPhase() == GamePhase.COUNTDOWN && s.getSecondsToStart() >= 0)
		{
			line("Starts in", s.getSecondsToStart() + "s");
		}
		if (s.getLocation() == Location.LOBBY && s.getPhase() != GamePhase.COUNTDOWN && s.getSecondsToNextGame() >= 0)
		{
			line("Next game", "~" + clock(s.getSecondsToNextGame()));
		}
	}

	private void figures(Snapshot s)
	{
		if (config.overlayRewardPoints() && (s.getSavedElementalPoints() >= 0 || s.getSavedCatalyticPoints() >= 0))
		{
			line("Reward points", rewardPoints(s));
		}
		if (showsGamePoints(s))
		{
			line("This game", gamePoints(s));
		}
		if (config.overlayCell() && s.getChargedCell() != null)
		{
			line("Cell", s.getChargedCell().getLabel());
		}
		if (config.overlayNecklace() && s.isBindingNecklaceWorn())
		{
			line("Necklace", s.getNecklaceCharges() + " charges", s.getNecklaceCharges() <= 2 ? HIGH : null);
		}
	}

	private void line(String left, String right)
	{
		line(left, right, null);
	}

	private void line(String left, String right, @Nullable Color rightColor)
	{
		LineComponent.LineComponentBuilder builder = LineComponent.builder().left(left).right(right);
		if (rightColor != null)
		{
			builder.rightColor(rightColor);
		}
		panelComponent.getChildren().add(builder.build());
	}

	private static String clock(int seconds)
	{
		int remainder = seconds % 60;
		return seconds / 60 + (remainder < 10 ? ":0" : ":") + remainder;
	}
}
