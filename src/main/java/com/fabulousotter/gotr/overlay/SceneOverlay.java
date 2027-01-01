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
import com.fabulousotter.gotr.OtherPlugins;
import com.fabulousotter.gotr.plan.Instruction;
import com.fabulousotter.gotr.plan.Step;
import com.fabulousotter.gotr.plan.Target;
import com.fabulousotter.gotr.plan.Urgency;
import com.fabulousotter.gotr.state.GamePhase;
import com.fabulousotter.gotr.state.Location;
import com.fabulousotter.gotr.state.Snapshot;
import java.awt.BasicStroke;
import java.awt.Color;
import java.awt.Dimension;
import java.awt.Graphics2D;
import java.awt.Polygon;
import java.awt.Rectangle;
import java.awt.Stroke;
import java.util.List;
import java.util.Set;
import javax.annotation.Nullable;
import javax.inject.Inject;
import lombok.extern.slf4j.Slf4j;
import com.fabulousotter.gotr.model.Altar;
import java.awt.image.BufferedImage;
import java.util.EnumMap;
import java.util.Map;
import net.runelite.api.Client;
import net.runelite.api.coords.LocalPoint;
import net.runelite.api.coords.WorldPoint;
import net.runelite.api.GameObject;
import net.runelite.api.GroundObject;
import net.runelite.api.NPC;
import net.runelite.api.Perspective;
import net.runelite.api.Player;
import net.runelite.api.Point;
import net.runelite.api.TileObject;
import net.runelite.client.game.ItemManager;
import net.runelite.client.ui.overlay.outline.ModelOutlineRenderer;
import net.runelite.client.ui.overlay.Overlay;
import net.runelite.client.ui.overlay.OverlayLayer;
import net.runelite.client.ui.overlay.OverlayPosition;
import net.runelite.client.ui.overlay.OverlayUtil;

@Slf4j
public class SceneOverlay extends Overlay
{
	private static final Stroke PATH_STROKE = new BasicStroke(3f, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND);
	private static final Stroke CLIMB_STROKE = new BasicStroke(3f, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND, 10f,
		new float[]{8f, 8f}, 0f);
	private static final int PATH_ALPHA = 160;
	// The colour of the next step in the panel, see-through.
	private static final Color NEXT = new Color(110, 200, 255, 130);
	private static final int PATH_RESYNC_TILES = 2;
	private static final int TILE_LABEL_HEIGHT = 40;
	private static final int OBJECT_LABEL_HEIGHT = 120;
	// Height above a portal guardian for its rune sprite, clear of the model.
	private static final int RUNE_ICON_HEIGHT = 260;

	private final Client client;
	private final GotrAutopilotPlugin plugin;
	private Color pathOf;
	private Color pathColor;
	private final GotrAutopilotConfig config;
	private final ModelOutlineRenderer modelOutlineRenderer;
	private final ItemManager itemManager;
	private final OtherPlugins otherPlugins;
	// Rune sprites by altar, fetched once and drawn over the active portal guardians.
	private final Map<Altar, BufferedImage> runeImages = new EnumMap<>(Altar.class);
	private final Map<Altar, BufferedImage> talismanImages = new EnumMap<>(Altar.class);

	@Inject
	SceneOverlay(Client client, GotrAutopilotPlugin plugin, GotrAutopilotConfig config, ModelOutlineRenderer modelOutlineRenderer,
		ItemManager itemManager, OtherPlugins otherPlugins)
	{
		this.otherPlugins = otherPlugins;
		this.itemManager = itemManager;
		this.client = client;
		this.plugin = plugin;
		this.config = config;
		this.modelOutlineRenderer = modelOutlineRenderer;
		setPosition(OverlayPosition.DYNAMIC);
		setLayer(OverlayLayer.ABOVE_SCENE);
	}

	@Override
	public Dimension render(Graphics2D graphics)
	{
		Instruction instruction = plugin.getInstruction();
		if (instruction.getStep() == Step.NOT_IN_GAME)
		{
			return null;
		}
		TileObject countdownAt = drawStartCountdown(graphics, instruction);
		if (instruction.getTarget() != Target.ENTRANCE_BARRIER)
		{
			drawSafeToLeave(graphics);
		}
		drawActiveAltarRunes(graphics);
		drawDoNotPowerUp(graphics, instruction);
		drawNextSpot(graphics);
		if (instruction.getTarget() == Target.NONE)
		{
			return null;
		}
		Color color = instruction.getUrgency() == Urgency.HIGH ? config.urgentColor() : config.highlightColor();
		drawPath(graphics, plugin.getPath(), color);
		if (drawStandFirst(graphics, instruction, color))
		{
			return null;
		}
		NPC npc = plugin.getTargetNpc();
		if (npc != null)
		{
			modelOutlineRenderer.drawOutline(npc, 3, color, 3);
			if (config.showTargetLabel())
			{
				label(graphics, npc.getLocalLocation(), instruction.getHeadline(), color, npc.getLogicalHeight() + 40);
			}
			return null;
		}
		TileObject object = plugin.getTargetObject();
		if (object != null)
		{
			outline(object, color);
			if (object != countdownAt)
			{
				int height = object instanceof GroundObject ? TILE_LABEL_HEIGHT : OBJECT_LABEL_HEIGHT;
				if (config.showTargetLabel())
				{
					label(graphics, object.getLocalLocation(), instruction.getHeadline(), color, height);
					int line = graphics.getFontMetrics().getHeight();
					label(graphics, object.getLocalLocation(), instruction.getHow(), color, height, line);
					// Above, as the hint arrow is drawn below.
					int leave = instruction.getLeaveInSeconds();
					label(graphics, object.getLocalLocation(), leave < 0 ? "" : "Leave in " + leave + "s", leave <= 5 ? config.urgentColor() : color, height, -line);
				}
			}
			return null;
		}
		if (instruction.getLocation() != null)
		{
			LocalPoint lp = LocalPoint.fromWorld(client, instruction.getLocation());
			if (lp != null)
			{
				Polygon poly = Perspective.getCanvasTilePoly(client, lp);
				if (poly != null)
				{
					OverlayUtil.renderPolygon(graphics, poly, color);
				}
				if (config.showTargetLabel())
				{
					label(graphics, lp, instruction.getHeadline(), color, TILE_LABEL_HEIGHT);
				}
			}
		}
		return null;
	}

	// Where the next step is, fainter than the current one and without a path.
	private void drawNextSpot(Graphics2D graphics)
	{
		NPC npc = plugin.getFollowUpNpc();
		if (npc != null)
		{
			// Hidden while a cell is to be placed, it is not drawn in outline either.
			if (!plugin.isHideGuardian())
			{
				modelOutlineRenderer.drawOutline(npc, 3, NEXT, 3);
			}
			// Over The Great Guardian it may say not to power up yet, which is the same.
			if (config.showTargetLabel() && plugin.getInstruction().getKeep().isEmpty())
			{
				label(graphics, npc.getLocalLocation(), "Next", NEXT, npc.getLogicalHeight() + 40);
			}
		}
		TileObject object = plugin.getFollowUpObject();
		if (object == null)
		{
			return;
		}
		outline(object, NEXT);
		if (config.showTargetLabel())
		{
			label(graphics, object.getLocalLocation(), "Next", NEXT, object instanceof GroundObject ? TILE_LABEL_HEIGHT : OBJECT_LABEL_HEIGHT);
		}
	}

	private void drawDoNotPowerUp(Graphics2D graphics, Instruction instruction)
	{
		NPC guardian = plugin.getTracker().getGreatGuardian();
		if (guardian != null && !instruction.getKeep().isEmpty())
		{
			label(graphics, guardian.getLocalLocation(), "Do not power up yet", config.urgentColor(), guardian.getLogicalHeight() + 80);
		}
	}

	// The tile to stand on is the step for now; where the cell goes after that is only faint.
	private boolean drawStandFirst(Graphics2D graphics, Instruction instruction, Color color)
	{
		WorldPoint stand = plugin.getStandFirst();
		if (stand == null)
		{
			return false;
		}
		int bottom = drawTile(graphics, stand, color, "1. Stand here", Integer.MIN_VALUE);
		drawTile(graphics, instruction.getLocation(), NEXT, "2. Then place the cell", bottom);
		return true;
	}

	/**
	 * A tile with its label below it, clear of the hint arrow, and further down where another label ends
	 * at {@code above}: side by side the two would be drawn over each other. Returns where this one ends.
	 */
	private int drawTile(Graphics2D graphics, @Nullable WorldPoint at, Color color, String text, int above)
	{
		LocalPoint lp = at == null ? null : LocalPoint.fromWorld(client, at);
		Polygon poly = lp == null ? null : Perspective.getCanvasTilePoly(client, lp);
		if (poly == null)
		{
			return above;
		}
		OverlayUtil.renderPolygon(graphics, poly, color);
		Rectangle box = poly.getBounds();
		int y = Math.max(box.y + box.height, above) + graphics.getFontMetrics().getHeight();
		int x = box.x + (box.width - graphics.getFontMetrics().stringWidth(text)) / 2;
		OverlayUtil.renderTextLocation(graphics, new Point(x, y), text, color);
		return y;
	}

	// The rune of each open altar over its portal guardian, so the pair can be read from the
	// floor without the HUD.
	private void drawActiveAltarRunes(Graphics2D graphics)
	{
		Snapshot s = plugin.getSnapshot();
		if (s.getPhase() != GamePhase.ACTIVE)
		{
			return;
		}
		// What another plugin draws there already is left to it.
		if (config.altarRunes())
		{
			drawRuneOver(graphics, s, s.getActiveElemental());
			drawRuneOver(graphics, s, s.getActiveCatalytic());
			// A talisman in the bag opens its altar regardless of the rotation: it takes the rune's place.
			for (Altar altar : s.getTalismans())
			{
				if (!otherPlugins.drawsIcon(s, altar))
				{
					drawOverGuardian(graphics, altar, talismanImages.computeIfAbsent(altar, a -> itemManager.getImage(a.getTalismanItemId())));
				}
			}
		}
		if (config.altarCountdown() && s.getAltarSecondsRemaining() >= 0)
		{
			String left = plugin.getTracker().altarCountdown();
			drawCountdown(graphics, s, s.getActiveElemental(), left);
			drawCountdown(graphics, s, s.getActiveCatalytic(), left);
		}
	}

	// How long the altar stays open, above its rune; in the urgent colour once it closes before the player is there.
	private void drawCountdown(Graphics2D graphics, Snapshot s, @Nullable Altar altar, String text)
	{
		GameObject guardian = altar == null ? null : plugin.getTracker().getPortalGuardians().get(altar);
		BufferedImage image = runeImages.get(altar);
		if (guardian == null || otherPlugins.drawsSeconds(s, altar))
		{
			return;
		}
		Point p = Perspective.getCanvasTextLocation(client, graphics, guardian.getLocalLocation(), text, RUNE_ICON_HEIGHT);
		if (p != null)
		{
			int up = image == null || !config.altarRunes() ? 0 : image.getHeight() / 2;
			OverlayUtil.renderTextLocation(graphics, new Point(p.getX(), p.getY() - up), text, outOfReach(s, altar) ? config.urgentColor() : Color.WHITE);
		}
	}

	static boolean outOfReach(Snapshot s, Altar altar)
	{
		Integer tiles = s.getGuardianTravelTicks().get(altar);
		// Two tiles a tick at a run.
		return tiles != null && Math.round(tiles / 2.0 * 0.6) > s.getAltarSecondsRemaining();
	}

	private void drawRuneOver(Graphics2D graphics, Snapshot s, @Nullable Altar altar)
	{
		if (altar == null || s.getTalismans().contains(altar) || otherPlugins.drawsIcon(s, altar))
		{
			return;
		}
		drawOverGuardian(graphics, altar, runeImages.computeIfAbsent(altar, a -> itemManager.getImage(a.getRuneItemId())));
	}

	private void drawOverGuardian(Graphics2D graphics, Altar altar, @Nullable BufferedImage image)
	{
		GameObject guardian = plugin.getTracker().getPortalGuardians().get(altar);
		if (guardian == null || image == null)
		{
			return;
		}
		Point p = Perspective.getCanvasImageLocation(client, guardian.getLocalLocation(), image, RUNE_ICON_HEIGHT);
		if (p != null)
		{
			OverlayUtil.renderImageLocation(graphics, p, image);
		}
	}

	private void drawSafeToLeave(Graphics2D graphics)
	{
		Snapshot s = plugin.getSnapshot();
		boolean safe = safeToLeave(s);
		GameObject barrier = plugin.getTracker().getEntranceBarrier();
		if (barrier != null && (safe || (config.warnNotSafeToExit() && losesPointsByLeaving(s))))
		{
			label(graphics, barrier.getLocalLocation(), safe ? "Safe to exit" : "Not safe to exit",
				safe ? config.highlightColor() : config.urgentColor(), OBJECT_LABEL_HEIGHT);
		}
	}

	static boolean safeToLeave(Snapshot s)
	{
		// Only while still inside: once through the barrier the question is answered.
		// Points are credited when the rift closes, so a finished round counts even when the
		// total message was filtered out of chat. After a lost game there are none to wait for.
		boolean credited = s.isPointsCredited() || s.isGameLost() || s.getPhase() == GamePhase.ENDED;
		return credited && s.getPhase() != GamePhase.ACTIVE && s.getLocation() == Location.TEMPLE;
	}

	// The energy of a game still on, or whose rift has yet to close, is gone for a player who leaves.
	static boolean losesPointsByLeaving(Snapshot s)
	{
		return s.getLocation() == Location.TEMPLE && !safeToLeave(s)
			&& (s.getPhase() == GamePhase.ACTIVE || s.getPhase() == GamePhase.CLOSING)
			&& s.getElementalEnergy() + s.getCatalyticEnergy() > 0;
	}

	/**
	 * The client throws from inside the outline when an object's model is gone, as with an object
	 * of a scene just left (the plugin drops those when the scene loads). Should one slip through,
	 * that frame goes without the outline, but keeps the label and leaves no warning in the log.
	 */
	private void outline(TileObject object, Color color)
	{
		try
		{
			modelOutlineRenderer.drawOutline(object, 3, color, 3);
		}
		catch (NullPointerException ex)
		{
			log.debug("No outline this frame for object {} at {}", object.getId(), object.getWorldLocation());
		}
	}

	@Nullable
	private TileObject drawStartCountdown(Graphics2D graphics, Instruction instruction)
	{
		Snapshot s = plugin.getSnapshot();
		TileObject object = plugin.getCountdownObject();
		if (object == null || s.getPhase() != GamePhase.COUNTDOWN || s.getSecondsToStart() < 0)
		{
			return null;
		}
		String text = "Starts in " + s.getSecondsToStart() + "s";
		if (object == plugin.getTargetObject())
		{
			text = config.showTargetLabel() ? instruction.getHeadline() + " - " + text : text;
		}
		Color color = s.getSecondsToStart() <= 5 ? config.urgentColor() : config.highlightColor();
		label(graphics, object.getLocalLocation(), text, color, OBJECT_LABEL_HEIGHT);
		return object;
	}

	private void drawPath(Graphics2D graphics, Pathfinder.Path path, Color color)
	{
		Player player = client.getLocalPlayer();
		if (path.isEmpty() || player == null)
		{
			return;
		}
		List<WorldPoint> points = path.getPoints();
		WorldPoint here = WorldPoint.fromLocalInstance(client, player.getLocalLocation());
		if (here != null && withinOneTile(here, points.get(points.size() - 1)))
		{
			return;
		}
		Stroke old = graphics.getStroke();
		if (!color.equals(pathOf))
		{
			pathOf = color;
			pathColor = new Color(color.getRed(), color.getGreen(), color.getBlue(), PATH_ALPHA);
		}
		graphics.setColor(pathColor);
		int plane = player.getWorldView().getPlane();
		Point prev = Perspective.localToCanvas(client, player.getLocalLocation(), plane);
		int start = resyncIndex(points, path.getClimbs(), here);
		for (int i = start; i < points.size(); i++)
		{
			WorldPoint wp = points.get(i);
			LocalPoint lp = LocalPoint.fromWorld(client, wp);
			if (lp == null)
			{
				break;
			}
			Point p = Perspective.localToCanvas(client, lp, wp.getPlane());
			if (p != null && prev != null)
			{
				// Only the unskipped first leg can be a player-to-waypoint climb.
				boolean climb = i == start ? start == 0 && path.getClimbs().contains(-1) : path.getClimbs().contains(i - 1);
				graphics.setStroke(climb ? CLIMB_STROKE : PATH_STROKE);
				graphics.drawLine(prev.getX(), prev.getY(), p.getX(), p.getY());
			}
			prev = p;
		}
		graphics.setStroke(old);
	}

	private static boolean withinOneTile(WorldPoint a, WorldPoint b)
	{
		return a.getPlane() == b.getPlane() && Math.abs(a.getX() - b.getX()) <= 1 && Math.abs(a.getY() - b.getY()) <= 1;
	}

	// Skip completed walking legs when client movement has advanced beyond the tick snapshot.
	private static int resyncIndex(List<WorldPoint> points, Set<Integer> climbs, @Nullable WorldPoint here)
	{
		if (here == null)
		{
			return 0;
		}
		int start = 0;
		double nearest = PATH_RESYNC_TILES;
		for (int k = 0; k + 1 < points.size(); k++)
		{
			if (climbs.contains(k) || climbs.contains(k - 1))
			{
				continue;
			}
			double d = distanceToLeg(here, points.get(k), points.get(k + 1));
			if (d <= nearest)
			{
				nearest = d;
				start = k + 1;
			}
		}
		return start;
	}

	private static double distanceToLeg(WorldPoint p, WorldPoint a, WorldPoint b)
	{
		double abx = b.getX() - a.getX();
		double aby = b.getY() - a.getY();
		double apx = p.getX() - a.getX();
		double apy = p.getY() - a.getY();
		double len = abx * abx + aby * aby;
		double t = len == 0 ? 0 : Math.max(0, Math.min(1, (apx * abx + apy * aby) / len));
		double dx = apx - t * abx;
		double dy = apy - t * aby;
		return Math.sqrt(dx * dx + dy * dy);
	}

	// A second line for the label at the same place and height.
	private void label(Graphics2D graphics, @Nullable LocalPoint at, String text, Color color, int height, int down)
	{
		Point p = at == null || text.isEmpty() ? null : Perspective.getCanvasTextLocation(client, graphics, at, text, height);
		if (p != null)
		{
			OverlayUtil.renderTextLocation(graphics, new Point(p.getX(), p.getY() + down), text, color);
		}
	}

	private void label(Graphics2D graphics, @Nullable LocalPoint at, String text, Color color, int height)
	{
		if (at == null)
		{
			return;
		}
		Point p = Perspective.getCanvasTextLocation(client, graphics, at, text, height);
		if (p != null)
		{
			OverlayUtil.renderTextLocation(graphics, p, text, color);
		}
	}
}
