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
package com.fabulousotter.gotr.history;

import com.google.gson.Gson;
import com.google.gson.JsonParseException;
import java.io.BufferedReader;
import java.io.IOException;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.concurrent.Future;
import java.util.concurrent.ScheduledExecutorService;
import java.util.function.Consumer;
import java.util.stream.Collectors;
import java.util.stream.Stream;
import javax.annotation.Nullable;
import javax.inject.Inject;
import javax.inject.Singleton;
import lombok.extern.slf4j.Slf4j;
import net.runelite.client.util.Filepath;

/**
 * The games played, in the plugin's folder: a file with a line per game for each account, and a file with the report of
 * each of its latest games. Files are read and written one after the other, apart from the game.
 */
@Slf4j
@Singleton
public class GameStore
{
	/** Reports kept for each account. They are far larger than the games themselves, which are all kept. */
	public static final int REPORTS = 50;
	private static final String GAMES = ".jsonl";

	private final Gson gson;
	private final ScheduledExecutorService executor;

	// The latest first.
	private final List<Game> games = new ArrayList<>();
	@Nullable
	private Filepath folder;
	private Runnable changed = () -> { };

	@Inject
	GameStore(Gson gson, ScheduledExecutorService executor)
	{
		this.gson = gson;
		this.executor = executor;
	}

	/** Without a folder the games are kept for as long as the plugin is on. */
	public void open(@Nullable Filepath folder, Runnable changed)
	{
		executor.execute(() ->
		{
			this.folder = folder;
			this.changed = changed;
			List<Game> read = read();
			synchronized (games)
			{
				games.clear();
				games.addAll(read);
			}
			changed.run();
		});
	}

	public List<Game> games()
	{
		synchronized (games)
		{
			return new ArrayList<>(games);
		}
	}

	private List<Game> read()
	{
		List<Game> read = new ArrayList<>();
		for (Filepath file : files())
		{
			if (!file.getFileName().endsWith(GAMES))
			{
				continue;
			}
			try (BufferedReader reader = file.openBufferedReader())
			{
				for (String line = reader.readLine(); line != null; line = reader.readLine())
				{
					Game game = parse(line);
					if (game != null)
					{
						read.add(game);
					}
				}
			}
			catch (IOException e)
			{
				log.debug("Could not read {}", file, e);
			}
		}
		read.sort(Comparator.comparingLong(Game::getAt).reversed());
		return read;
	}

	// A line cut short by a crash, or from a version to come, costs that game alone.
	@Nullable
	private Game parse(String line)
	{
		try
		{
			Game game = gson.fromJson(line, Game.class);
			return game == null || game.getAccount() == null || game.getName() == null || game.getStrategy() == null || game.getResult() == null ? null : game;
		}
		catch (JsonParseException e)
		{
			return null;
		}
	}

	private List<Filepath> files()
	{
		if (folder == null || !folder.exists())
		{
			return new ArrayList<>();
		}
		try (Stream<Filepath> files = folder.walk(1))
		{
			return files.filter(Filepath::isFile).collect(Collectors.toList());
		}
		catch (IOException e)
		{
			log.debug("Could not look into {}", folder, e);
			return new ArrayList<>();
		}
	}

	public void add(Game game, String report)
	{
		executor.execute(() ->
		{
			List<Game> same;
			synchronized (games)
			{
				games.add(0, game);
				same = games.stream().filter(g -> g.getAccount().equals(game.getAccount())).collect(Collectors.toList());
			}
			try
			{
				if (folder != null)
				{
					// RuneLite only says where it goes.
					folder.createDirectories();
					append(folder.joinSegment(game.getAccount() + GAMES), gson.toJson(game));
					reportFile(game).write(report);
					if (same.size() > REPORTS)
					{
						reportFile(same.get(REPORTS)).deleteIfExists();
					}
				}
			}
			catch (IOException e)
			{
				log.debug("Could not save a game", e);
			}
			changed.run();
		});
	}

	/** Done once all that was added before it is on the disk, as one thread does it all in turn. */
	Future<?> saved()
	{
		return executor.submit(() -> { });
	}

	// Read anew, as another client may have added to it, and written beside it first: a crash while writing costs nothing.
	private void append(Filepath file, String line) throws IOException
	{
		String before = file.exists() ? text(file) : "";
		Filepath whole = folder.createTempFile("games", ".tmp");
		whole.write(before.isEmpty() ? line : before + "\n" + line);
		file.deleteIfExists();
		whole.moveTo(file);
	}

	private static String text(Filepath file) throws IOException
	{
		try (BufferedReader reader = file.openBufferedReader())
		{
			return reader.lines().collect(Collectors.joining("\n"));
		}
	}

	private Filepath reportFile(Game game)
	{
		return folder.joinSegment(game.getAccount() + "-" + game.getAt() + ".txt");
	}

	/** Hands over the report of a game, or null if it is not kept any more. */
	public void report(Game game, Consumer<String> then)
	{
		executor.execute(() ->
		{
			String report = null;
			if (folder != null && reportFile(game).exists())
			{
				try
				{
					report = text(reportFile(game));
				}
				catch (IOException e)
				{
					log.debug("Could not read a report", e);
				}
			}
			then.accept(report);
		});
	}

	/** Forgets the games of an account, or with null those of all. */
	public void clear(@Nullable String account)
	{
		executor.execute(() ->
		{
			synchronized (games)
			{
				games.removeIf(game -> account == null || account.equals(game.getAccount()));
			}
			for (Filepath file : files())
			{
				String name = file.getFileName();
				boolean ours = name.endsWith(GAMES) || name.endsWith(".txt");
				if (ours && (account == null || name.equals(account + GAMES) || name.startsWith(account + "-")))
				{
					try
					{
						file.deleteIfExists();
					}
					catch (IOException e)
					{
						log.debug("Could not delete {}", file, e);
					}
				}
			}
			changed.run();
		});
	}
}
