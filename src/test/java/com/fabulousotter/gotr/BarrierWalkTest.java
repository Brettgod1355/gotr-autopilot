package com.fabulousotter.gotr;

import com.fabulousotter.gotr.model.CellTier;
import com.fabulousotter.gotr.overlay.Pathfinder;
import com.fabulousotter.gotr.plan.Strategy;
import com.fabulousotter.gotr.state.BarrierState;
import com.fabulousotter.gotr.state.Snapshot;
import com.google.common.collect.ImmutableList;
import com.google.common.collect.ImmutableMap;
import java.lang.reflect.Field;
import net.runelite.api.Client;
import net.runelite.api.GameObject;
import net.runelite.api.Player;
import net.runelite.api.WorldView;
import net.runelite.api.coords.WorldPoint;
import org.junit.Before;
import org.junit.Test;
import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

public class BarrierWalkTest
{
	private static final WorldPoint CENTRE = new WorldPoint(3615, 9510, 0);

	private final GotrAutopilotPlugin plugin = new GotrAutopilotPlugin();
	private final GotrAutopilotConfig config = mock(GotrAutopilotConfig.class);
	private final Snapshot s = Snapshot.builder().chargedCell(CellTier.STRONG)
		.barriers(ImmutableList.of(new BarrierState(CENTRE, CellTier.OVERCHARGED, 40))).build();

	@Before
	public void before() throws ReflectiveOperationException
	{
		WorldView view = mock(WorldView.class);
		when(view.getBaseX()).thenReturn(3560);
		when(view.getBaseY()).thenReturn(9450);
		when(view.getSizeX()).thenReturn(104);
		when(view.getSizeY()).thenReturn(104);
		Player player = mock(Player.class);
		when(player.getWorldView()).thenReturn(view);
		Client client = mock(Client.class);
		when(client.getLocalPlayer()).thenReturn(player);
		Pathfinder pathfinder = mock(Pathfinder.class);
		when(pathfinder.distanceTo(anyInt(), anyInt(), anyInt(), anyInt(), any())).thenReturn(8);
		set("client", client);
		set("config", config);
		set("pathfinder", pathfinder);
	}

	private void set(String name, Object value) throws ReflectiveOperationException
	{
		Field field = GotrAutopilotPlugin.class.getDeclaredField(name);
		field.setAccessible(true);
		field.set(plugin, value);
	}

	@Test
	public void theWalkToTheBarrierIsMeasuredInEveryStrategy()
	{
		for (Strategy strategy : Strategy.values())
		{
			when(config.strategy()).thenReturn(strategy);
			assertEquals(strategy.name(), ImmutableMap.of(CENTRE, 8), plugin.barrierTicks(s, null));
		}
	}

	@Test
	public void withoutACellNothingIsMeasured()
	{
		when(config.strategy()).thenReturn(Strategy.SOLO);
		assertTrue(plugin.barrierTicks(s.toBuilder().chargedCell(null).build(), null).isEmpty());
		assertTrue(plugin.barrierTicks(s, mock(GameObject.class)).isEmpty());
	}
}
