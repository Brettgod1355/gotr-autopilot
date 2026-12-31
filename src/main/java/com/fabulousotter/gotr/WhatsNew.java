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

/**
 * The one chat message said after an update. Every release changes VERSION and rewrites NOTES to
 * what it brings, a line each and short enough for the chat box, or empties it to say nothing while
 * still remembering the version.
 */
final class WhatsNew
{
	/** The same as the version in runelite-plugin.properties. */
	static final String VERSION = "1.1.1";
	static final String[] NOTES = {
		"Tells you to repair nearly worn pouches before the next game.",
		"Choose pearls or Astral Contact for it in the settings.",
		"Solo tells you to take a chisel: without one you cannot win.",
		"New notifications: before a game, and when to act at once. Off at first.",
		"Mass: choose when to leave the mine, or leave it to the plugin.",
		"No more double runes next to Guardians of the Rift Helper.",
	};

	/**
	 * A setting of 1.0.4 and before, since removed. RuneLite stores every default, so whoever had
	 * one of those versions still has it, and a fresh install does not.
	 */
	static final String OLD_SETTING = "openingFragments";

	private WhatsNew()
	{
	}

	/** The message to say, or null: the version was said already, has nothing to say, or is a fresh install's. */
	static String message(String lastVersion, boolean hadOldVersion)
	{
		boolean fresh = (lastVersion == null || lastVersion.isEmpty()) && !hadOldVersion;
		if (VERSION.equals(lastVersion) || NOTES.length == 0 || fresh)
		{
			return null;
		}
		StringBuilder message = new StringBuilder(ChatLines.COLOUR + "GOTR Autopilot updated to " + VERSION + ":");
		for (String note : NOTES)
		{
			message.append("<br>").append(ChatLines.COLOUR).append("* ").append(note);
		}
		return message.toString();
	}
}
