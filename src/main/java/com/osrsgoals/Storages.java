package com.osrsgoals;

import java.util.ArrayList;
import java.util.Collection;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Objects;
import java.util.Set;

/** The bank, the storages and gear: what was last seen of each, what the app last kept, and what is due. A kind goes
 * when something wants it (a close, the hourly send, Update), only if it changed since the app kept it, and at most once
 * a minute; a want within that minute goes when the minute is up. */
final class Storages
{
	static final long GAP = 60_000;

	private final Map<String, Object> seen = new HashMap<>();
	private final Map<String, Object> kept = new HashMap<>();
	private final Map<String, Long> sentAt = new HashMap<>();
	private final Set<String> wanted = new HashSet<>();

	synchronized void saw(String kind, Object value)
	{
		seen.put(kind, value);
	}

	/** Items that are only ever gained, such as the collection log: a new list adds to what was seen this session and
	 * never replaces it, so a filtered search can't stand in for the whole log. */
	@SuppressWarnings("unchecked")
	synchronized void added(String kind, Map<Integer, Integer> items)
	{
		Object old = seen.get(kind);
		Map<Integer, Integer> all = old instanceof Map ? new LinkedHashMap<>((Map<Integer, Integer>) old) : new LinkedHashMap<>();
		all.putAll(items);
		seen.put(kind, all);
	}

	synchronized void wanted(String kind)
	{
		wanted.add(kind);
	}

	/** The kinds to send now, with what to send; each is no longer wanted once handed out. */
	synchronized Map<String, Object> due(long now)
	{
		Map<String, Object> out = new LinkedHashMap<>();
		for (String kind : new HashSet<>(wanted))
		{
			Object value = seen.get(kind);
			if (value == null || same(value, kept.get(kind)))
			{
				wanted.remove(kind);                      // nothing new for the app
			}
			else if (now - sentAt.getOrDefault(kind, Long.MIN_VALUE / 2) >= GAP)
			{
				out.put(kind, value);
				sentAt.put(kind, now);
				wanted.remove(kind);
			}
		}
		return out;
	}

	/** At logout: every one of these kinds that changed since the app kept it, without waiting out its minute. */
	synchronized Map<String, Object> leaving(Collection<String> kinds)
	{
		Map<String, Object> out = new LinkedHashMap<>();
		for (String kind : kinds)
		{
			Object value = seen.get(kind);
			if (value != null && !same(value, kept.get(kind)))
			{
				out.put(kind, value);
			}
		}
		wanted.removeAll(out.keySet());
		return out;
	}

	/** Equal, and for maps in the same order too: moving things in the bank is a change the Bank page shows. */
	private static boolean same(Object a, Object b)
	{
		if (a instanceof Map && b instanceof Map)
		{
			return new ArrayList<>(((Map<?, ?>) a).entrySet()).equals(new ArrayList<>(((Map<?, ?>) b).entrySet()));
		}
		return Objects.equals(a, b);
	}

	/** A new link: it has had none of these, so everything seen goes once more, unchanged or not. */
	synchronized void newLink()
	{
		kept.clear();
		sentAt.clear();
		wanted.addAll(seen.keySet());
	}

	synchronized void kept(String kind, Object value)
	{
		kept.put(kind, value);
	}

	synchronized void clear()
	{
		seen.clear();
		kept.clear();
		sentAt.clear();
		wanted.clear();
	}
}
