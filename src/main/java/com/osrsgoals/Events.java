package com.osrsgoals;

import com.google.gson.Gson;
import com.google.gson.reflect.TypeToken;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;

/** News for the Feed, sent within seconds: at most one send each ten seconds, fifty events at most, kept until a send
 * carrying them is kept (or refused for good), between sessions too, and let go after an hour. */
final class Events
{
	static final int PER_SEND = 50;
	static final long GAP = 10_000;
	static final long RETRY = 60_000;                         // after a failed send
	static final long KEEP = 3_600_000;                       // the contract: resend for up to an hour
	static final int MOST = 500;

	/** One event as the contract has it: type, at, and exactly its type's fields (the rest stay null and aren't sent). */
	static final class Event
	{
		final String type;
		final String at;
		String skill;
		Integer level;
		String source;
		List<Drops.Item> items;
		Long total;
		String name;
		String area;
		String tier;
		Integer id;

		private Event(String type, long at)
		{
			this.type = type;
			this.at = Instant.ofEpochMilli(at).truncatedTo(ChronoUnit.SECONDS).toString();
		}

		static Event level(String skill, int level, long at)
		{
			Event e = new Event("level", at);
			e.skill = skill;
			e.level = level;
			return e;
		}

		static Event drop(String source, List<Drops.Item> items, long at)
		{
			Event e = new Event("drop", at);
			e.source = source;
			e.items = List.copyOf(items);
			e.total = items.stream().mapToLong(i -> i.value).sum();
			return e;
		}

		static Event quest(String name, long at)
		{
			Event e = new Event("quest", at);
			e.name = name;
			return e;
		}

		static Event diary(String area, String tier, long at)
		{
			Event e = new Event("diary", at);
			e.area = area;
			e.tier = tier;
			return e;
		}

		static Event pet(String name, long at)
		{
			Event e = new Event("pet", at);
			e.name = name;
			return e;
		}

		static Event logItem(String name, int id, long at)
		{
			Event e = new Event("log_item", at);
			e.name = name;
			e.id = id;
			return e;
		}

		long atMillis()
		{
			try
			{
				return Instant.parse(at).toEpochMilli();
			}
			catch (RuntimeException ex)
			{
				return 0;
			}
		}

		@Override
		public boolean equals(Object o)
		{
			if (!(o instanceof Event))
			{
				return false;
			}
			Event x = (Event) o;
			return Objects.equals(type, x.type) && Objects.equals(at, x.at) && Objects.equals(skill, x.skill)
				&& Objects.equals(level, x.level) && Objects.equals(source, x.source) && Objects.equals(items, x.items)
				&& Objects.equals(total, x.total) && Objects.equals(name, x.name) && Objects.equals(area, x.area)
				&& Objects.equals(tier, x.tier) && Objects.equals(id, x.id);
		}

		@Override
		public int hashCode()
		{
			return Objects.hash(type, at, skill, level, source, items, total, name, area, tier, id);
		}
	}

	private final List<Event> waiting = new ArrayList<>();
	private long nextAt = Long.MIN_VALUE;
	private boolean inFlight;                                 // a send is out: nothing more until it answers
	private long inFlightAt;

	/** A drop as news: stacks of one item together, when they're worth 1,000,000 or more in all (the app's floor); null
	 * otherwise. The source is cut at 80 characters, as the app takes it. */
	static Event bigDrop(String source, List<Drops.Item> stacks, long at)
	{
		java.util.Map<Integer, long[]> merged = new java.util.LinkedHashMap<>();
		for (Drops.Item s : stacks)
		{
			long[] m = merged.computeIfAbsent(s.id, k -> new long[2]);
			m[0] += s.qty;
			m[1] += s.value;
		}
		long total = merged.values().stream().mapToLong(m -> m[1]).sum();
		if (total < 1_000_000L)
		{
			return null;
		}
		List<Drops.Item> items = new ArrayList<>();
		merged.forEach((id, m) -> items.add(new Drops.Item(id, (int) Math.min(Integer.MAX_VALUE, m[0]), m[1])));
		String name = source == null ? "" : source;
		return Event.drop(name.length() > Drops.SOURCE ? name.substring(0, Drops.SOURCE) : name, items, at);
	}

	/** A level-up replaces the same skill's still waiting within five seconds (a lamp's several levels: the last). */
	synchronized void add(Event e)
	{
		if ("level".equals(e.type))
		{
			waiting.removeIf(w -> "level".equals(w.type) && Objects.equals(w.skill, e.skill)
				&& Math.abs(e.atMillis() - w.atMillis()) <= 5_000);
		}
		waiting.add(e);
		while (waiting.size() > MOST)
		{
			waiting.remove(0);
		}
	}

	/** What to send now: nothing within ten seconds of the last send (a minute after a failure), else the oldest fifty. */
	synchronized List<Event> due(long now)
	{
		waiting.removeIf(w -> now - w.atMillis() > KEEP);
		if (inFlight && now - inFlightAt < RETRY)
		{
			return List.of();                                 // never the same batch twice while one is out
		}
		inFlight = false;
		if (waiting.isEmpty() || now < nextAt)
		{
			return List.of();
		}
		nextAt = now + GAP;
		inFlight = true;
		inFlightAt = now;
		return new ArrayList<>(waiting.subList(0, Math.min(PER_SEND, waiting.size())));
	}

	synchronized void failed(long now)
	{
		nextAt = now + RETRY;
		inFlight = false;
	}

	/** The send answered something that neither keeps nor fails it (held, too fast, a stopped link). */
	synchronized void released()
	{
		inFlight = false;
	}

	synchronized void kept(List<Event> sent)
	{
		inFlight = false;
		for (Event e : sent)
		{
			waiting.remove(e);
		}
	}

	synchronized String toJson(Gson gson)
	{
		return gson.toJson(waiting);
	}

	static Events fromJson(Gson gson, String json)
	{
		Events e = new Events();
		if (json == null || json.isEmpty())
		{
			return e;
		}
		try
		{
			List<Event> saved = gson.fromJson(json, new TypeToken<List<Event>>()
			{
			}.getType());
			if (saved != null)
			{
				saved.removeIf(x -> x == null || x.type == null || x.at == null);
				e.waiting.addAll(saved);
			}
		}
		catch (RuntimeException ex)
		{
			// a bad saved list is let go
		}
		return e;
	}
}
