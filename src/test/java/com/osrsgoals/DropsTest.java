package com.osrsgoals;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

import com.google.gson.Gson;
import java.time.Instant;
import java.util.List;
import org.junit.Test;

public class DropsTest
{
	private static final long T = Instant.parse("2026-11-27T23:00:00Z").toEpochMilli();

	private static List<Drops.Item> items(int id, int qty, long value)
	{
		return List.of(new Drops.Item(id, qty, value));
	}

	@Test
	public void aDropWaitsUntilASendCarryingItIsKept()
	{
		Drops d = new Drops();
		d.add("Goblin", T, items(526, 1, 120));
		d.add("Cow", T + 1000, items(1739, 1, 90));
		List<Drops.Drop> sent = d.waiting(T + 2000);
		assertEquals(2, sent.size());
		d.kept(sent.subList(0, 1));
		assertEquals("Cow", d.waiting(T + 3000).get(0).source);
	}

	@Test
	public void aDropAddedWhileSendingStaysForTheNext()
	{
		Drops d = new Drops();
		d.add("Goblin", T, items(526, 1, 120));
		List<Drops.Drop> sent = d.waiting(T);
		d.add("Cow", T + 1000, items(1739, 1, 90));
		d.kept(sent);
		assertEquals(List.of("Cow"), List.of(d.waiting(T + 2000).get(0).source));
	}

	@Test
	public void dropsSurviveARestart()
	{
		Drops d = new Drops();
		d.add("Goblin", T, items(526, 1, 120));
		Drops back = Drops.fromJson(new Gson(), d.toJson(new Gson()));
		assertEquals(d.waiting(T), back.waiting(T));
		assertTrue(Drops.fromJson(new Gson(), "not json").waiting(T).isEmpty());
		assertTrue(Drops.fromJson(new Gson(), null).waiting(T).isEmpty());
	}

	@Test
	public void atMostTwoThousandOldestGoFirst()
	{
		Drops d = new Drops();
		for (int i = 0; i <= 2000; i++)
		{
			d.add(String.valueOf(i), T + i, items(526, 1, 1));
		}
		List<Drops.Drop> w = d.waiting(T + 3000);
		assertEquals(2000, w.size());
		assertEquals("1", w.get(0).source);
	}

	@Test
	public void noneOlderThanAWeek()
	{
		Drops d = new Drops();
		d.add("Goblin", T, items(526, 1, 120));
		assertEquals(1, d.waiting(T + Drops.DAY * 6).size());                // a few days off still sends at the next login
		assertTrue(d.waiting(T + Drops.KEEP + 1000).isEmpty());
	}

	@Test
	public void eachDropHasItsOwnIdThatSurvivesARestart()
	{
		Drops d = new Drops(1_700_000_000_000L);
		d.add("Goblin", T, items(526, 1, 120));
		d.add("Goblin", T, items(526, 1, 120));                               // two identical drops in one second
		List<Drops.Drop> w = d.waiting(T);
		assertEquals(2, w.size());
		assertTrue(!w.get(0).id.equals(w.get(1).id));
		Drops back = Drops.fromJson(new Gson(), d.toJson(new Gson()));
		assertEquals(w.get(0).id, back.waiting(T).get(0).id);
		d.kept(w.subList(0, 1));
		assertEquals(w.get(1).id, d.waiting(T).get(0).id);                    // the other one stays
	}

	@Test
	public void aSendCarriesOnlyWhatFitsUnderTheLimitOldestFirst()
	{
		Drops d = new Drops();
		for (int i = 0; i < 100; i++)
		{
			d.add("Goblin " + i, T + i * 1000L, items(526, 1, 120));
		}
		List<Drops.Drop> all = d.waiting(T + 200_000);
		List<Drops.Drop> fit = Drops.fit(all, new Gson(), 2_000);
		assertTrue(fit.size() > 0 && fit.size() < 100);
		assertEquals("Goblin 0", fit.get(0).source);
		assertTrue(new Gson().toJson(fit).length() <= 2_000);
	}

	@Test
	public void timesAreWholeSeconds()
	{
		Drops d = new Drops();
		d.add("Goblin", T + 456, items(526, 1, 120));
		assertEquals("2026-11-27T23:00:00Z", d.waiting(T + 1000).get(0).at);
	}

	@Test
	public void whatsKeptReadsBackAsWholeNumbers()
	{
		Drops d = new Drops();
		d.add("Goblin", T, items(526, 1, 120));
		String json = Drops.fromJson(new Gson(), d.toJson(new Gson())).toJson(new Gson());
		assertTrue(json, json.contains("\"id\":526") && json.contains("\"qty\":1") && json.contains("\"value\":120"));
	}

	@Test
	public void aKeptOrRefusedSendEndsItsDropsAndAFailureKeepsThem()
	{
		assertTrue(Drops.ends(SendState.OK));
		assertTrue(Drops.ends(SendState.TOO_BIG));                           // the contract: drop that send
		assertTrue(Drops.ends(SendState.UNREADABLE));
		assertTrue(!Drops.ends(SendState.FAILED));
		assertTrue(!Drops.ends(SendState.TOO_FAST));
		assertTrue(!Drops.ends(SendState.WRONG_ACCOUNT));
		assertTrue(!Drops.ends(SendState.CANCELLED));
		assertTrue(!Drops.ends(SendState.HELD));
	}

	@Test
	public void aLongSourceIsCutToEightyCharacters()
	{
		Drops d = new Drops();
		StringBuilder name = new StringBuilder();
		for (int i = 0; i < 100; i++)
		{
			name.append('x');
		}
		d.add(name.toString(), T, items(526, 1, 120));
		assertEquals(80, d.waiting(T).get(0).source.length());
	}

	@Test
	public void aSendCarriesAtMostTwoThousandDrops()
	{
		List<Drops.Drop> many = new java.util.ArrayList<>();
		for (int i = 0; i < 2500; i++)
		{
			many.add(new Drops.Drop("s-" + i, "Goblin", "2026-11-27T23:00:00Z", items(526, 1, 120)));
		}
		assertEquals(Drops.MOST, Drops.fit(many, new Gson(), Drops.BUDGET).size());
	}
}
