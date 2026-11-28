package com.osrsgoals;

import com.google.gson.Gson;
import com.google.gson.reflect.TypeToken;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;

/** Deaths, trades and GE offers waiting to go: one send at a time, at most one each five seconds, a minute's wait after a
 * failure, kept between sessions until the app keeps them (or refuses them for good), let go after an hour. Each carries
 * an id the same on every resend (this session's start in ms, a dash and a counter), so the app keeps it once. */
final class Outbox
{
	static final long GAP = 5_000;                             // at most 12 a minute: the app allows 30 for every kind
	static final long RETRY = 60_000;
	static final long KEEP = 3_600_000;
	static final int MOST = 500;

	/** One waiting send: its kind and its body (exactly one of the three is set). */
	static final class Entry
	{
		final String kind;
		final Money.Death death;
		final Money.Trade trade;
		final Money.Ge ge;

		Entry(String kind, Money.Death death, Money.Trade trade, Money.Ge ge)
		{
			this.kind = kind;
			this.death = death;
			this.trade = trade;
			this.ge = ge;
		}

		String kind()
		{
			return kind;
		}

		Object body()
		{
			return death != null ? death : trade != null ? trade : ge;
		}

		long atMillis()
		{
			String at = death != null ? death.at : trade != null ? trade.at : ge != null ? ge.at : null;
			try
			{
				return at == null ? 0 : Instant.parse(at).toEpochMilli();
			}
			catch (RuntimeException e)
			{
				return 0;
			}
		}
	}

	private final List<Entry> waiting = new ArrayList<>();
	private final long session;
	private int seq;
	private long nextAt = Long.MIN_VALUE;
	private boolean inFlight;
	private long inFlightAt;

	Outbox()
	{
		this(System.currentTimeMillis());
	}

	Outbox(long session)
	{
		this.session = session;
	}

	private String nextId()
	{
		return session + "-" + (++seq);
	}

	private void add(Entry e)
	{
		waiting.add(e);
		while (waiting.size() > MOST)
		{
			waiting.remove(0);
		}
	}

	synchronized void death(long at, List<Money.Stack> lost)
	{
		add(new Entry("death", new Money.Death(nextId(), at, lost), null, null));
	}

	synchronized void trade(long at, List<Money.Stack> given, List<Money.Stack> received)
	{
		add(new Entry("trade", null, new Money.Trade(nextId(), at, given, received), null));
	}

	synchronized void ge(long at, int slot, int item, int qty, long price, long spent, int filled, String state)
	{
		add(new Entry("ge", null, null, new Money.Ge(nextId(), at, slot, item, qty, price, spent, filled, state)));
	}

	/** The oldest waiting, when nothing is out and its wait is over; else null. */
	synchronized Entry due(long now)
	{
		waiting.removeIf(e -> e.body() == null || now - e.atMillis() > KEEP);
		if (inFlight && now - inFlightAt < RETRY)
		{
			return null;
		}
		inFlight = false;
		if (waiting.isEmpty() || now < nextAt)
		{
			return null;
		}
		nextAt = now + GAP;
		inFlight = true;
		inFlightAt = now;
		return waiting.get(0);
	}

	synchronized void kept(Entry e)
	{
		waiting.remove(e);
		inFlight = false;
	}

	synchronized void failed(long now)
	{
		nextAt = now + RETRY;
		inFlight = false;
	}

	synchronized void released()
	{
		inFlight = false;
	}

	synchronized String toJson(Gson gson)
	{
		return gson.toJson(waiting);
	}

	static Outbox fromJson(Gson gson, String json)
	{
		Outbox o = new Outbox();
		if (json == null || json.isEmpty())
		{
			return o;
		}
		try
		{
			List<Entry> saved = gson.fromJson(json, new TypeToken<List<Entry>>()
			{
			}.getType());
			if (saved != null)
			{
				saved.removeIf(e -> e == null || e.kind == null || e.body() == null);
				o.waiting.addAll(saved);
			}
		}
		catch (RuntimeException e)
		{
			// a bad saved list is let go
		}
		return o;
	}
}
