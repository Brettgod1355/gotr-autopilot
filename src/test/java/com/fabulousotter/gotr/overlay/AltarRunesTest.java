package com.fabulousotter.gotr.overlay;

import com.fabulousotter.gotr.GotrAutopilotConfig;
import com.fabulousotter.gotr.RiftHelper;
import org.junit.Test;

import static org.junit.Assert.assertEquals;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

public class AltarRunesTest
{
	private static void check(boolean runes, boolean talismans, boolean setting, boolean otherOn, boolean otherRunes)
	{
		GotrAutopilotConfig config = mock(GotrAutopilotConfig.class);
		when(config.altarRunes()).thenReturn(setting);
		RiftHelper other = mock(RiftHelper.class);
		when(other.isActive()).thenReturn(otherOn);
		when(other.showsRunes()).thenReturn(otherOn && otherRunes);
		assertEquals(runes, SceneOverlay.drawsIcon(config, other, true));
		assertEquals(talismans, SceneOverlay.drawsIcon(config, other, false));
	}

	@Test
	public void eachIconIsDrawnOnceUnlessTurnedOff()
	{
		check(true, true, true, false, false);
		check(false, false, true, true, true);
		check(true, false, true, true, false);
		for (boolean on : new boolean[]{true, false})
		{
			check(false, false, false, on, true);
		}
	}
}
