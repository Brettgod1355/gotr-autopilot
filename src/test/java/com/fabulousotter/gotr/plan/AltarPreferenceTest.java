package com.fabulousotter.gotr.plan;

import com.fabulousotter.gotr.model.Altar;
import com.fabulousotter.gotr.model.CellTier;
import com.fabulousotter.gotr.state.BarrierState;
import com.fabulousotter.gotr.state.GamePhase;
import com.fabulousotter.gotr.state.Location;
import com.fabulousotter.gotr.state.Snapshot;
import com.google.common.collect.ImmutableList;
import com.google.common.collect.ImmutableMap;
import com.google.common.collect.ImmutableSet;
import java.util.Set;
import net.runelite.api.coords.WorldPoint;
import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNull;
import org.junit.Test;

public class AltarPreferenceTest
{
	private static final Set<Altar> NONE = ImmutableSet.of();

	private static PlannerSettings settings(Strategy strategy, Set<Altar> prefer, Set<Altar> avoid)
	{
		return PlannerSettings.builder().strategy(strategy).preferredAltars(prefer).avoidedAltars(avoid).build();
	}

	private static Snapshot.SnapshotBuilder open(Altar elemental, Altar catalytic)
	{
		return Snapshot.builder().location(Location.TEMPLE).phase(GamePhase.ACTIVE).runecraftLevel(99).essence(24).unchargedCells(5)
			.maxPower(263).power(60).activeElemental(elemental).activeCatalytic(catalytic);
	}

	private static Altar chosen(Snapshot s, PlannerSettings c)
	{
		AltarChoice choice = AltarChooser.choose(s, c);
		return choice == null ? null : choice.getAltar();
	}

	@Test
	public void theListsDecideInMassAndGeneral()
	{
		Snapshot s = open(Altar.FIRE, Altar.MIND).build();
		for (Strategy strategy : new Strategy[]{Strategy.MASS, Strategy.GENERAL})
		{
			assertEquals(Altar.FIRE, chosen(s, settings(strategy, NONE, NONE)));
			assertEquals(Altar.MIND, chosen(s, settings(strategy, ImmutableSet.of(Altar.MIND), NONE)));
			assertEquals(Altar.MIND, chosen(s, settings(strategy, NONE, ImmutableSet.of(Altar.FIRE))));
			assertEquals(Altar.FIRE, chosen(s, settings(strategy, ImmutableSet.of(Altar.FIRE), ImmutableSet.of(Altar.FIRE))));
		}
	}

	@Test
	public void anAvoidedAltarIsStillTakenWhenItIsTheOnlyOne()
	{
		PlannerSettings c = settings(Strategy.MASS, NONE, ImmutableSet.of(Altar.AIR));
		assertEquals(Altar.AIR, chosen(open(Altar.AIR, null).build(), c));
		assertEquals(Altar.AIR, chosen(open(Altar.AIR, Altar.BLOOD).runecraftLevel(41).build(), c));
		assertNull(chosen(open(null, null).build(), c));
	}

	@Test
	public void aPreferredAltarOutOfReachIsNotWaitedFor()
	{
		Snapshot s = open(Altar.FIRE, Altar.MIND).altarSecondsRemaining(6)
			.guardianTravelTicks(ImmutableMap.of(Altar.FIRE, 40, Altar.MIND, 6)).build();
		assertEquals(Altar.MIND, chosen(s, settings(Strategy.MASS, ImmutableSet.of(Altar.FIRE), NONE)));
	}

	@Test
	public void soloTakesTheBetterCellUntilItsDefencesAreGood()
	{
		WorldPoint centre = new WorldPoint(3615, 9510, 0);
		PlannerSettings c = settings(Strategy.SOLO, ImmutableSet.of(Altar.MIND), NONE);
		Snapshot thin = open(Altar.FIRE, Altar.MIND).chisel(true).guardiansActive(1).guardiansMax(2)
			.guardianTiers(ImmutableList.of(CellTier.WEAK)).barriers(ImmutableList.of(new BarrierState(centre, CellTier.WEAK, 50))).build();
		assertEquals(Altar.FIRE, chosen(thin, c));
		Snapshot good = thin.toBuilder().guardiansActive(2).guardianTiers(ImmutableList.of(CellTier.OVERCHARGED, CellTier.STRONG))
			.barriers(ImmutableList.of(new BarrierState(centre, CellTier.OVERCHARGED, 60))).build();
		assertEquals(Altar.MIND, chosen(good, c));
		// Between equal cells the list decides from the start.
		assertEquals(Altar.MIND, chosen(thin.toBuilder().activeElemental(Altar.AIR).build(), c));
	}
}
