package com.osrsgoals;

import java.util.LinkedHashMap;
import java.util.Map;

/** The collection log, read when the player presses the plugin's button in it (as WikiSync does): the game lists every obtained
 * item through its script 4100, and three ticks after the last one the list is ready to send. */
final class LogSync
{
	static final int SETTLE = 3;                              // ticks after the last item (Temple's: larger logs need it)
	static final int GIVE_UP = 5;                             // the items come straight after the click; then stop listening

	private final Map<Integer, Integer> items = new LinkedHashMap<>();
	private int startedAt = -1;
	private int lastAt = -1;

	synchronized void start(int tick)
	{
		items.clear();
		startedAt = tick;
		lastAt = -1;
	}

	/** One obtained item as the game lists it; ignored unless a click started a read. */
	synchronized void item(int id, int qty, int tick)
	{
		if (startedAt >= 0 && lastAt < 0 && tick - startedAt > GIVE_UP)
		{
			startedAt = -1;                                   // a stale click: this list isn't its
		}
		if (startedAt < 0 || id <= 0 || qty <= 0)
		{
			return;
		}
		items.put(id, qty);
		lastAt = tick;
	}

	/** The whole list once it has settled, else null; each click gives one list. */
	synchronized Map<Integer, Integer> due(int tick)
	{
		if (startedAt < 0)
		{
			return null;
		}
		if (lastAt < 0)
		{
			if (tick - startedAt > GIVE_UP)
			{
				startedAt = -1;
			}
			return null;
		}
		if (tick - lastAt < SETTLE)
		{
			return null;
		}
		Map<Integer, Integer> out = new LinkedHashMap<>(items);
		startedAt = -1;
		items.clear();
		return out;
	}

	/** Where our button goes, measured from the log's right edge: 33 px in (beside the close button), or 5 px left of
	 * the leftmost button another plugin put there (each {x from the right, width}): WikiSync's at 33, Temple's at 109. */
	static int buttonX(java.util.List<int[]> taken)
	{
		int x = 33;
		for (int[] t : taken)
		{
			x = Math.max(x, t[0] + t[1] + 5);
		}
		return x;
	}

	synchronized boolean reading()
	{
		return startedAt >= 0;
	}

	synchronized void stop()
	{
		startedAt = -1;
		items.clear();
	}
}
