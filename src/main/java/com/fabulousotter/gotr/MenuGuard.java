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
import com.fabulousotter.gotr.plan.Instruction;
import com.fabulousotter.gotr.state.Location;
import com.google.common.collect.ImmutableSet;
import java.util.Set;
import javax.inject.Inject;
import net.runelite.api.Client;
import net.runelite.api.Item;
import net.runelite.api.ItemContainer;
import net.runelite.api.MenuEntry;
import net.runelite.api.NPC;
import net.runelite.api.events.MenuEntryAdded;
import net.runelite.api.gameval.InventoryID;
import net.runelite.api.gameval.ItemID;
import net.runelite.api.gameval.NpcID;
import net.runelite.client.eventbus.Subscribe;

/**
 * Keeps two clicks from being made by mistake, each behind a setting that starts off. Neither
 * adds an option or saves a click.
 */
class MenuGuard
{
	private static final String POWER_UP = "Power-up";
	private static final String CRAFT_RUNE = "Craft-rune";
	private static final Set<Integer> STONES = ImmutableSet.of(
		ItemID.GOTR_GUARDIAN_STONE_ELEMENTAL,
		ItemID.GOTR_GUARDIAN_STONE_CATALYTIC,
		ItemID.GOTR_GUARDIAN_STONE_POLYELEMENTAL,
		ItemID.GOTR_GUARDIAN_STONE_POLYCATALYTIC
	);

	private final Client client;
	private final GotrAutopilotPlugin plugin;
	private final GotrAutopilotConfig config;

	@Inject
	MenuGuard(Client client, GotrAutopilotPlugin plugin, GotrAutopilotConfig config)
	{
		this.client = client;
		this.plugin = plugin;
		this.config = config;
	}

	@Subscribe
	public void onMenuEntryAdded(MenuEntryAdded event)
	{
		MenuEntry entry = event.getMenuEntry();
		if (POWER_UP.equals(entry.getOption()))
		{
			NPC npc = entry.getNpc();
			if (config.hidePowerUp() && npc != null && npc.getId() == NpcID.GOTR_GREAT_GUARDIAN && !carryingStones())
			{
				client.getMenu().removeMenuEntry(entry);
			}
		}
		else if (CRAFT_RUNE.equals(entry.getOption()) && config.guardCraftRune() && combinationAt(Altar.fromAltarObject(entry.getIdentifier())))
		{
			// The option stays in the right-click menu; a left click walks instead.
			entry.setDeprioritized(true);
		}
	}

	// Read from the inventory, as the plan is up to a tick behind.
	private boolean carryingStones()
	{
		ItemContainer inventory = client.getItemContainer(InventoryID.INV);
		if (inventory == null)
		{
			return false;
		}
		for (Item item : inventory.getItems())
		{
			if (STONES.contains(item.getId()))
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
