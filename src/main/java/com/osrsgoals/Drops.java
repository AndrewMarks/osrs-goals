package com.osrsgoals;

import com.google.gson.Gson;
import com.google.gson.JsonParseException;
import com.google.gson.reflect.TypeToken;
import java.time.Instant;
import java.time.format.DateTimeParseException;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;

/** Every drop since the last kept send: kept between sessions, handed to the hourly send, forgotten once it's kept. At
 * most 2,000, none older than a week. Never sent anywhere by itself. */
final class Drops
{
	static final int MOST = 2000;
	static final long DAY = 86_400_000L;
	static final long KEEP = 7 * DAY;                     // a week off still sends at the next login
	static final int BUDGET = 900_000;
	static final int SOURCE = 80;                         // the app refuses a longer source                    // what one send may carry, under the app's 1 MB

	/** One drop, as the contract has it: {source, at, items [{id, qty, value}]}. */
	static final class Drop
	{
		final String id;                                  // the same on every resend, so the app counts it once
		final String source;
		final String at;
		final List<Item> items;

		Drop(String id, String source, String at, List<Item> items)
		{
			this.id = id;
			this.source = source;
			this.at = at;
			this.items = items;
		}

		@Override
		public boolean equals(Object o)
		{
			return o instanceof Drop && Objects.equals(id, ((Drop) o).id) && Objects.equals(source, ((Drop) o).source)
				&& Objects.equals(at, ((Drop) o).at)
				&& Objects.equals(items, ((Drop) o).items);
		}

		@Override
		public int hashCode()
		{
			return Objects.hash(id, source, at, items);
		}
	}

	static final class Item
	{
		final int id;
		final int qty;
		final long value;

		Item(int id, int qty, long value)
		{
			this.id = id;
			this.qty = qty;
			this.value = value;
		}

		@Override
		public boolean equals(Object o)
		{
			return o instanceof Item && id == ((Item) o).id && qty == ((Item) o).qty && value == ((Item) o).value;
		}

		@Override
		public int hashCode()
		{
			return Objects.hash(id, qty, value);
		}
	}

	private final List<Drop> waiting = new ArrayList<>();
	private final long session;                           // when this session's drops started: their ids start with it
	private int seq;

	Drops()
	{
		this(System.currentTimeMillis());
	}

	Drops(long session)
	{
		this.session = session;
	}

	synchronized void add(String source, long at, List<Item> items)
	{
		String name = source == null ? "" : source;
		waiting.add(new Drop(session + "-" + (++seq), name.length() > SOURCE ? name.substring(0, SOURCE) : name,
			Instant.ofEpochMilli(at).truncatedTo(ChronoUnit.SECONDS).toString(), List.copyOf(items)));
		while (waiting.size() > MOST)
		{
			waiting.remove(0);
		}
	}

	/** The drops to carry now (a copy), the over-a-day-old let go. */
	synchronized List<Drop> waiting(long now)
	{
		waiting.removeIf(d -> age(d, now) > KEEP);
		return new ArrayList<>(waiting);
	}

	/** A send carrying these was kept: forget exactly those, keeping any added since. */
	synchronized void kept(List<Drop> sent)
	{
		for (Drop d : sent)
		{
			waiting.remove(d);
		}
	}

	/** Whether a send's reply ends the drops it carried: kept, or refused for good (the contract: drop that send). A
	 * failure, a wait or a stop keeps them for the next send. */
	static boolean ends(SendState state)
	{
		return state == SendState.OK || state == SendState.TOO_BIG || state == SendState.UNREADABLE;
	}

	/** The oldest drops that fit in one send's budget, by their size as sent. */
	static List<Drop> fit(List<Drop> drops, Gson gson, int budget)
	{
		List<Drop> out = new ArrayList<>();
		int size = 2;                                     // the list's brackets
		for (Drop d : drops)
		{
			size += gson.toJson(d).length() + 1;
			if (size > budget || out.size() == MOST)          // the app refuses more than 2,000 in one send
			{
				break;
			}
			out.add(d);
		}
		return out;
	}

	synchronized String toJson(Gson gson)
	{
		return gson.toJson(waiting);
	}

	static Drops fromJson(Gson gson, String json)
	{
		Drops d = new Drops();
		if (json == null || json.isEmpty())
		{
			return d;
		}
		try
		{
			List<Drop> saved = gson.fromJson(json, new TypeToken<List<Drop>>()
			{
			}.getType());
			if (saved != null)
			{
				saved.removeIf(x -> x == null || x.items == null || x.id == null);
				d.waiting.addAll(saved);
			}
		}
		catch (JsonParseException e)
		{
			// a damaged copy is let go; nothing else depends on it
		}
		return d;
	}

	private static long age(Drop drop, long now)
	{
		try
		{
			return now - Instant.parse(String.valueOf(drop.at)).toEpochMilli();
		}
		catch (DateTimeParseException e)
		{
			return Long.MAX_VALUE;
		}
	}
}
