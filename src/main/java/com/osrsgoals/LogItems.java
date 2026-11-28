package com.osrsgoals;

import java.util.Map;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/** New collection log items: the name from the game's line, and its id from items whose names are known. */
final class LogItems
{
	static final Pattern LINE = Pattern.compile("New item added to your collection log: (.+)");

	private LogItems()
	{
	}

	/** Game text without its colour tags or no-break spaces; "" for none. */
	static String clean(String text)
	{
		return text == null ? "" : net.runelite.client.util.Text.removeTags(text).replace('\u00A0', ' ').trim();
	}

	/** Names waiting for their item's id: looked up from the tick after the line (the drop that caused it is posted
	 * later in the tick), for a few ticks, then let go. Each name once. */
	static final class Pending
	{
		static final int TRIES = 3;
		private final Map<String, Integer> since = new java.util.LinkedHashMap<>();

		synchronized void add(String name, int tick)
		{
			since.putIfAbsent(name, tick);
		}

		synchronized java.util.List<String> ready(int tick)
		{
			java.util.List<String> out = new java.util.ArrayList<>();
			since.forEach((n, t) ->
			{
				if (t < tick)
				{
					out.add(n);
				}
			});
			return out;
		}

		synchronized void resolved(String name)
		{
			since.remove(name);
		}

		synchronized java.util.List<String> expired(int tick)
		{
			java.util.List<String> out = new java.util.ArrayList<>();
			since.entrySet().removeIf(e ->
			{
				boolean old = tick - e.getValue() > TRIES;
				if (old)
				{
					out.add(e.getKey());
				}
				return old;
			});
			return out;
		}

		synchronized void clear()
		{
			since.clear();
		}
	}

	static String name(String text)
	{
		Matcher m = LINE.matcher(text == null ? "" : text);
		return m.matches() ? m.group(1).trim() : null;
	}

	/** The id among these candidates (id → name) whose name is this one, ignoring case; null when none is. */
	static Integer pick(String name, Map<Integer, String> candidates)
	{
		for (Map.Entry<Integer, String> c : candidates.entrySet())
		{
			if (name != null && name.equalsIgnoreCase(c.getValue()))
			{
				return c.getKey();
			}
		}
		return null;
	}
}
