package com.osrsgoals;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNull;

import com.google.gson.Gson;
import java.util.List;
import org.junit.Test;

public class OutboxTest
{
	private static final long T = 1_800_000_000_000L;

	@Test
	public void oneAtATimeKeptOnlyWhenTheAppKeepsIt()
	{
		Outbox o = new Outbox(1000L);
		o.trade(T, List.of(new Money.Stack(995, 100)), List.of());
		o.death(T, List.of());
		Outbox.Entry first = o.due(T);
		assertEquals("trade", first.kind());
		assertNull(o.due(T + 5_000));                                                 // one out at a time
		o.kept(first);
		assertEquals("death", o.due(T + 5_000).kind());
	}

	@Test
	public void aFailureWaitsAMinuteAndARestartKeepsWholeNumbers()
	{
		Outbox o = new Outbox(1000L);
		o.ge(T, 3, 4151, 1, 1_500_000, 0, 0, "BUYING");
		Outbox.Entry e = o.due(T);
		o.failed(T);
		assertNull(o.due(T + 30_000));
		Outbox back = Outbox.fromJson(new Gson(), o.toJson(new Gson()));
		String json = new Gson().toJson(back.due(T + 60_000).body());
		assertEquals(new Gson().toJson(e.body()), json);
		assertEquals(true, json.contains("\"item\":4151") && json.contains("\"price\":1500000"));
	}

	@Test
	public void idsAreTheSessionsAndCountUp()
	{
		Outbox o = new Outbox(1000L);
		o.death(T, List.of());
		o.death(T, List.of());
		assertEquals("1000-1", ((Money.Death) o.due(T).body()).id);
	}

	@Test
	public void sendsAreFiveSecondsApartAtLeast()
	{
		Outbox o = new Outbox(1000L);
		o.death(T, List.of());
		o.death(T, List.of());
		o.kept(o.due(T));
		assertNull(o.due(T + 3_000));
		org.junit.Assert.assertNotNull(o.due(T + 5_000));
	}
}
