package com.osrsgoals;

import java.util.LinkedHashMap;
import java.util.Map;

/** The collection log, read when the player presses the log's own Search: the game then lists every obtained item
 * through its script 4100, and three ticks after the last one the list is ready to send. The plugin presses nothing. */
final class LogSync
{
	static final int SETTLE = 3;                              // ticks after the last item (Temple's: larger logs need it)

	private final Map<Integer, Integer> items = new LinkedHashMap<>();
	private int lastAt = -1;

	/** One obtained item as the game lists it; the first one of a search begins its list. */
	synchronized void item(int id, int qty, int tick)
	{
		if (id <= 0 || qty <= 0)
		{
			return;
		}
		items.put(id, qty);
		lastAt = tick;
	}

	/** The whole list once it has settled, else null; each search gives one list. */
	synchronized Map<Integer, Integer> due(int tick)
	{
		if (lastAt < 0 || tick - lastAt < SETTLE)
		{
			return null;
		}
		Map<Integer, Integer> out = new LinkedHashMap<>(items);
		stop();
		return out;
	}

	synchronized void stop()
	{
		items.clear();
		lastAt = -1;
	}
}
