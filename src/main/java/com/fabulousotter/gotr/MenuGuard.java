/*
 * Copyright (c) 2026, FabulousOtter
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

import com.fabulousotter.gotr.model.Altar;
import com.fabulousotter.gotr.model.CellTier;
import com.fabulousotter.gotr.plan.Instruction;
import com.fabulousotter.gotr.plan.Target;
import com.fabulousotter.gotr.state.Location;
import com.google.common.collect.ImmutableSet;
import com.google.common.collect.Sets;
import java.util.Arrays;
import java.util.Set;
import java.util.stream.Collectors;
import javax.annotation.Nullable;
import javax.inject.Inject;
import net.runelite.api.Client;
import net.runelite.api.Item;
import net.runelite.api.ItemContainer;
import net.runelite.api.MenuAction;
import net.runelite.api.MenuEntry;
import net.runelite.api.NPC;
import net.runelite.api.events.MenuEntryAdded;
import net.runelite.api.events.MenuOptionClicked;
import net.runelite.api.gameval.InventoryID;
import net.runelite.api.gameval.ItemID;
import net.runelite.api.gameval.NpcID;
import net.runelite.api.gameval.ObjectID;
import net.runelite.client.eventbus.Subscribe;

/**
 * Keeps six clicks from being made by mistake, each behind a setting. None adds an option or
 * saves a click.
 */
class MenuGuard
{
	private static final String POWER_UP = "Power-up";
	private static final String CRAFT_RUNE = "Craft-rune";
	private static final String ASSEMBLE = "Assemble";
	private static final String CHOP_DOWN = "Chop down";
	private static final Set<Integer> PILES = ImmutableSet.of(ObjectID.GOTR_GUARDIAN_SPAWN_EAST, ObjectID.GOTR_GUARDIAN_SPAWN_WEST);
	private static final Set<Integer> STONES = ImmutableSet.of(
		ItemID.GOTR_GUARDIAN_STONE_ELEMENTAL,
		ItemID.GOTR_GUARDIAN_STONE_CATALYTIC,
		ItemID.GOTR_GUARDIAN_STONE_POLYELEMENTAL,
		ItemID.GOTR_GUARDIAN_STONE_POLYCATALYTIC
	);

	private static final Set<MenuAction> OBJECT_OPTIONS = Sets.immutableEnumSet(
		MenuAction.GAME_OBJECT_FIRST_OPTION,
		MenuAction.GAME_OBJECT_SECOND_OPTION,
		MenuAction.GAME_OBJECT_THIRD_OPTION,
		MenuAction.GAME_OBJECT_FOURTH_OPTION,
		MenuAction.GAME_OBJECT_FIFTH_OPTION,
		MenuAction.WIDGET_TARGET_ON_GAME_OBJECT,
		MenuAction.EXAMINE_OBJECT
	);

	private static final Set<Integer> CHARGED_CELLS = Arrays.stream(CellTier.values()).map(CellTier::getCellItemId).collect(Collectors.toSet());

	private final Client client;
	private final GotrAutopilotPlugin plugin;
	private final GotrAutopilotConfig config;
	private final AltarHider altarHider;

	@Inject
	MenuGuard(Client client, GotrAutopilotPlugin plugin, GotrAutopilotConfig config, AltarHider altarHider)
	{
		this.client = client;
		this.plugin = plugin;
		this.config = config;
		this.altarHider = altarHider;
	}

	@Subscribe
	public void onMenuEntryAdded(MenuEntryAdded event)
	{
		MenuEntry entry = event.getMenuEntry();
		// All of them: without Enter, Toggle-talisman takes the left click.
		if (OBJECT_OPTIONS.contains(entry.getType()) && (altarHider.hides(entry.getIdentifier()) || otherCellTable(entry.getIdentifier())))
		{
			client.getMenu().removeMenuEntry(entry);
			return;
		}
		// Standing still there is no run to keep up: the click takes the workbench behind the pile, or walks towards it.
		if (uselessPile(entry.getOption(), entry.getIdentifier()) && client.getLocalDestinationLocation() == null)
		{
			client.getMenu().removeMenuEntry(entry);
			return;
		}
		if (POWER_UP.equals(entry.getOption()))
		{
			NPC npc = entry.getNpc();
			if (config.hidePowerUp() && npc != null && npc.getId() == NpcID.GOTR_GREAT_GUARDIAN && !carrying(STONES))
			{
				client.getMenu().removeMenuEntry(entry);
			}
		}
		else if (CRAFT_RUNE.equals(entry.getOption()) && config.guardCraftRune() && combinationAt(Altar.fromAltarObject(entry.getIdentifier())))
		{
			// The option stays in the right-click menu; a left click walks instead.
			entry.setDeprioritized(true);
		}
		else if (CHOP_DOWN.equals(entry.getOption()) && config.hideFireTrees() && TreeHider.inFireAltar(plugin.getSnapshot()))
		{
			// Until they are hidden, a left click takes the altar or the portal behind the tree, or walks.
			entry.setDeprioritized(true);
		}
	}

	/**
	 * Running to the workbench with the camera still turning, the essence pile slides under the mouse, and one click
	 * more sends the player there. It does nothing without a charged cell, so that click is dropped and the run goes on.
	 */
	@Subscribe
	public void onMenuOptionClicked(MenuOptionClicked event)
	{
		if (uselessPile(event.getMenuOption(), event.getId()))
		{
			event.consume();
		}
	}

	private boolean uselessPile(String option, int objectId)
	{
		return config.ignoreEssencePile() && ASSEMBLE.equals(option) && PILES.contains(objectId)
			&& client.getItemContainer(InventoryID.INV) != null && !carrying(CHARGED_CELLS);
	}

	/**
	 * The two cell tables stand side by side. They are drawn once with the scene, so the other one cannot be hidden for a
	 * while; without its options a click goes through it.
	 */
	private boolean otherCellTable(int objectId)
	{
		boolean weak = objectId == ObjectID.GOTR_WEAK_CELLS;
		if ((!weak && objectId != ObjectID.GOTR_UNCHARGED_CELLS) || !config.guardCellTables())
		{
			return false;
		}
		Target other = weak ? Target.UNCHARGED_CELL_TABLE : Target.WEAK_CELL_TABLE;
		Instruction now = plugin.getInstruction();
		if (sentToCells(now))
		{
			// With the weak cell just taken the uncharged ones may come next, and the plan is up to a tick behind.
			return now.getTarget() == other && (weak || !carrying(CHARGED_CELLS));
		}
		// The click for the next step is often made during this one, with the cell for a barrier still in hand.
		Instruction then = plugin.getFollowUp();
		return sentToCells(then) && then.getTarget() == other;
	}

	private static boolean sentToCells(@Nullable Instruction instruction)
	{
		return instruction != null && (instruction.getTarget() == Target.WEAK_CELL_TABLE || instruction.getTarget() == Target.UNCHARGED_CELL_TABLE);
	}

	// Read from the inventory, as the plan is up to a tick behind.
	private boolean carrying(Set<Integer> items)
	{
		ItemContainer inventory = client.getItemContainer(InventoryID.INV);
		if (inventory == null)
		{
			return false;
		}
		for (Item item : inventory.getItems())
		{
			if (items.contains(item.getId()))
			{
				return true;
			}
		}
		return false;
	}

	// Going by the instruction, a cell charged without essence keeps its left click.
	private boolean combinationAt(Altar altar)
	{
		Instruction instruction = plugin.getInstruction();
		return altar != null && plugin.getSnapshot().getLocation() == Location.ALTAR_ROOM
			&& instruction.isCombination() && instruction.getAltar() == altar;
	}
}
