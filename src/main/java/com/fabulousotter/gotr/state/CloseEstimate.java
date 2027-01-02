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
package com.fabulousotter.gotr.state;

/**
 * Mass: when the Great Guardian will be fully charged. The crowd does not power it evenly: it comes in bursts, as everyone is
 * back from the same portal or altar, with next to nothing in between. So the time left is that of a usual game from the same
 * power on, stretched to the pace of this one. Made from 27 recorded games; a steady rate was off by many minutes early on.
 */
public class CloseEstimate
{
	// The power in percent, and the seconds from first reaching it until fully charged: the median of the recorded games.
	private static final int[] POWER = {11, 15, 20, 25, 30, 35, 40, 45, 50, 55, 60, 65, 70, 75, 80, 85, 90, 93, 96, 98, 100};
	private static final int[] LEFT = {339, 329, 307, 278, 266, 256, 238, 214, 198, 179, 152, 133, 122, 107, 83, 63, 47, 35, 18, 5, 0};
	/** The usual pace counts for as much as this many seconds seen of the game. */
	private static final double USUAL_SECONDS = 90;
	private static final double SLOWEST = 4;
	private static final double FASTEST = 0.5;
	// Each tick's share of the difference: too late a close costs stones, so an earlier one is believed sooner.
	private static final double SHARE_LATER = 0.02;
	private static final double SHARE_EARLIER = 0.3;

	private int firstTick = -1;
	private double firstPercent;
	private int reachedTick;
	private double percent;
	private int lastTick;
	// In seconds, on the clock of the ticks.
	private double closesAt;

	public void reset()
	{
		firstTick = -1;
	}

	public void sample(int tick, int power, int maxPower)
	{
		double now = maxPower <= 0 ? 0 : 100.0 * power / maxPower;
		// The bar starts at 10%: nobody has handed in anything yet.
		if (now < POWER[0] || (firstTick >= 0 && now < percent))
		{
			reset();
			if (now < POWER[0])
			{
				return;
			}
		}
		boolean first = firstTick < 0;
		if (first)
		{
			firstTick = tick;
			firstPercent = now;
		}
		else if (tick <= lastTick)
		{
			return;
		}
		if (first || now > percent)
		{
			reachedTick = tick;
			percent = now;
		}
		double usual = usualLeft(firstPercent) - usualLeft(percent);
		double pace = Math.max(FASTEST, Math.min(SLOWEST, (USUAL_SECONDS + (reachedTick - firstTick) * 0.6) / (USUAL_SECONDS + usual)));
		// Between two hand-ins the time runs on, but not past half of what the next percent leaves.
		double left = now >= 100 ? 0 : Math.max(pace * usualLeft(percent + 1) / 2, pace * usualLeft(percent) - (tick - reachedTick) * 0.6);
		double at = tick * 0.6 + left;
		double share = first ? 1 : 1 - Math.pow(1 - (at > closesAt ? SHARE_LATER : SHARE_EARLIER), tick - lastTick);
		closesAt = first ? at : closesAt + share * (at - closesAt);
		lastTick = tick;
	}

	/** In seconds, or -1 before the first hand-ins. */
	public int secondsLeft(int tick)
	{
		return firstTick < 0 ? -1 : (int) Math.round(Math.max(0, closesAt - tick * 0.6));
	}

	private static double usualLeft(double percent)
	{
		for (int i = 1; i < POWER.length; i++)
		{
			if (percent <= POWER[i])
			{
				return LEFT[i - 1] + (LEFT[i] - LEFT[i - 1]) * Math.max(0, percent - POWER[i - 1]) / (POWER[i] - POWER[i - 1]);
			}
		}
		return 0;
	}
}
