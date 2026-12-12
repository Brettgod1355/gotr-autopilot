package com.fabulousotter.gotr;

import com.fabulousotter.gotr.model.Altar;
import com.fabulousotter.gotr.plan.AltarPreference;
import java.lang.reflect.Method;
import java.util.EnumSet;
import static org.junit.Assert.assertEquals;
import org.junit.Test;
import static org.mockito.Mockito.CALLS_REAL_METHODS;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

public class AltarSettingsTest
{
	@Test
	public void everyAltarHasItsOwnSetting() throws Exception
	{
		for (Altar altar : Altar.values())
		{
			GotrAutopilotConfig config = mock(GotrAutopilotConfig.class, CALLS_REAL_METHODS);
			assertEquals(EnumSet.noneOf(Altar.class), GotrAutopilotPlugin.altarsWith(AltarPreference.PREFER, config));
			Method setting = GotrAutopilotConfig.class.getMethod("altar" + altar.getLabel());
			when(setting.invoke(config)).thenReturn(AltarPreference.AVOID);
			assertEquals(EnumSet.of(altar), GotrAutopilotPlugin.altarsWith(AltarPreference.AVOID, config));
			assertEquals(EnumSet.noneOf(Altar.class), GotrAutopilotPlugin.altarsWith(AltarPreference.PREFER, config));
		}
	}
}
