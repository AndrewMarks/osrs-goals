package com.osrsgoals;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

import com.google.gson.Gson;
import com.google.gson.JsonObject;
import java.util.List;
import java.util.Map;
import java.util.Set;
import org.junit.Test;

public class MoneyTest
{
	private static final long T = 1_800_000_000_000L;

	private static Set<String> keys(Object body)
	{
		return new Gson().toJsonTree(body).getAsJsonObject().keySet();
	}

	@Test
	public void aDeathListsWhatLeftHisInventoryAndGear()
	{
		List<Money.Stack> lost = Money.lost(Map.of(4151, 1, 385, 10, 995, 5000), Map.of(385, 10, 995, 2000));
		assertEquals(List.of(new Money.Stack(995, 3000), new Money.Stack(4151, 1)), lost);
	}

	@Test
	public void eachBodyCarriesExactlyItsContractFields()
	{
		Money.Death d = new Money.Death("1-1", T, List.of(new Money.Stack(4151, 1)));
		assertEquals(Set.of("id", "at", "items_lost"), keys(d));
		Money.Trade t = new Money.Trade("1-2", T, List.of(new Money.Stack(995, 100)), List.of());
		assertEquals(Set.of("id", "at", "given", "received"), keys(t));
		Money.Ge g = new Money.Ge("1-3", T, 2, 4151, 1, 1_500_000, 0, 0, "BUYING");
		assertEquals(Set.of("id", "at", "slot", "item", "qty", "price", "spent", "filled", "state"), keys(g));
		JsonObject o = new Gson().toJsonTree(t).getAsJsonObject();
		assertTrue(o.get("received").getAsJsonArray().size() == 0);              // an empty side is []
		assertEquals("2027-01-15T08:00:00Z", o.get("at").getAsString());
	}

	@Test
	public void aGeOfferAlreadySentIsNotSentAgain()
	{
		Money.GeWatch w = new Money.GeWatch();
		assertTrue(w.changed(2, 4151, 1, 1_500_000, 0, 0, "BUYING", T));
		assertTrue(!w.changed(2, 4151, 1, 1_500_000, 0, 0, "BUYING", T + 60_000));   // the login replay
		assertTrue(w.changed(2, 4151, 1, 1_500_000, 1_480_000, 1, "BOUGHT", T + 61_000));
	}

	@Test
	public void progressGoesAtMostOnceAMinutePerSlotThenTheNewest()
	{
		Money.GeWatch w = new Money.GeWatch();
		assertTrue(w.changed(0, 561, 1000, 200, 0, 0, "SELLING", T));
		assertTrue(!w.changed(0, 561, 1000, 200, 20_000, 100, "SELLING", T + 5_000));  // held
		assertTrue(!w.changed(0, 561, 1000, 200, 40_000, 200, "SELLING", T + 10_000));
		assertTrue(w.held(T + 30_000).isEmpty());                                     // still within the minute
		List<Money.GeWatch.Offer> flush = w.held(T + 60_001);
		assertEquals(1, flush.size());
		assertEquals(200, flush.get(0).filled);                                      // the newest
		assertTrue(w.held(T + 120_000).isEmpty());
	}

	@Test
	public void aDeathInASafeAreaLosesNothing()
	{
		assertTrue(Money.safe(13660));                                                // Last Man Standing
		assertTrue(Money.safe(7512));                                                 // the Gauntlet
		assertTrue(!Money.safe(12850));                                               // Lumbridge
	}

	@Test
	public void theNightmareZoneTheGraveyardAndTheCavesAreSafeToo()
	{
		for (int region : new int[]{9033, 13462, 9551, 9552, 9043, 6997})
		{
			assertTrue("region " + region, Money.safe(region));
		}
	}

	@Test
	public void anotherAccountStartsWithNothingSentOrHeld()
	{
		Money.GeWatch w = new Money.GeWatch();
		w.changed(0, 561, 1000, 200, 0, 0, "SELLING", T);
		w.changed(0, 561, 1000, 200, 20_000, 100, "SELLING", T + 5_000);          // held
		w.clear();
		assertTrue(w.held(T + 120_000).isEmpty());
		assertTrue(w.changed(0, 561, 1000, 200, 0, 0, "SELLING", T + 130_000));     // nothing sent on this account yet
	}

	@Test
	public void anEmptySlotWithNoHistoryIsNotNews()
	{
		Money.GeWatch w = new Money.GeWatch();
		assertTrue(!w.changed(5, 0, 0, 0, 0, 0, "EMPTY", T));                     // a fresh account's first login
		assertTrue(w.changed(5, 4151, 1, 1_500_000, 0, 0, "BUYING", T + 1_000));
		assertTrue(w.changed(5, 0, 0, 0, 0, 0, "EMPTY", T + 120_000));            // collected: that one is news
	}
}
