package com.fabulousotter.gotr.overlay;

import com.fabulousotter.gotr.model.PouchType;
import com.fabulousotter.gotr.plan.Instruction;
import com.fabulousotter.gotr.plan.Planner;
import com.fabulousotter.gotr.plan.PlannerSettings;
import com.fabulousotter.gotr.plan.Spell;
import com.fabulousotter.gotr.plan.Step;
import com.fabulousotter.gotr.state.GamePhase;
import com.fabulousotter.gotr.state.Location;
import com.fabulousotter.gotr.state.PouchState;
import com.fabulousotter.gotr.state.Snapshot;
import com.google.common.collect.ImmutableList;
import net.runelite.api.widgets.Widget;
import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertSame;
import org.junit.Test;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

public class PouchRepairTest
{
	private static Widget widget(String text, Widget... children)
	{
		Widget widget = mock(Widget.class);
		when(widget.getText()).thenReturn(text);
		when(widget.getDynamicChildren()).thenReturn(children);
		return widget;
	}

	@Test
	public void theSpellNeedsItsLevelBookAndRunes()
	{
		Snapshot s = Snapshot.builder().location(Location.TEMPLE).phase(GamePhase.WAITING).lunarSpellbook(true).runePouch(true).magicLevel(67)
			.pouches(ImmutableList.of(new PouchState(PouchType.GIANT, 0, 9, true))).build();
		Instruction cast = new Planner().plan(s, PlannerSettings.builder().build());
		assertEquals(Step.PRE_REPAIR_POUCHES, cast.getStep());
		assertEquals(Spell.ASTRAL_CONTACT, cast.getSpell());
		for (Snapshot cannot : new Snapshot[]{s.toBuilder().magicLevel(66).build(), s.toBuilder().lunarSpellbook(false).build(), s.toBuilder().runePouch(false).build()})
		{
			Instruction walk = new Planner().plan(cannot, PlannerSettings.builder().build());
			assertNull(walk.getSpell());
			assertEquals("Right-click Apprentice Cordelia and choose Repair", walk.getDetail());
		}
	}

	@Test
	public void onlyTheExactLineIsFound()
	{
		Widget repair = widget("<col=ffffff>Can you repair my pouches?</col>");
		Widget options = widget("Select an option", widget("Can I have a new essence pouch?"), repair, widget("Can you repair my broken Staff of Iban?"));
		assertSame(repair, PouchRepairOverlay.find(options, "Can you repair my pouches?", 1));
		assertNull(PouchRepairOverlay.find(options, "I need your help with something.", 1));
		when(repair.isHidden()).thenReturn(true);
		assertNull(PouchRepairOverlay.find(options, "Can you repair my pouches?", 1));
		assertNull(PouchRepairOverlay.find(null, "Dark Mage", 4));
	}
}
