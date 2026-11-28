package com.osrsgoals;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

import java.util.Map;
import org.junit.Test;

public class StoragesTest
{
	private static final long T = 1_800_000_000_000L;
	private static final Map<Integer, Integer> A = Map.of(526, 5);
	private static final Map<Integer, Integer> B = Map.of(526, 6);

	@Test
	public void aWantedStorageGoesOnceUntilItChanges()
	{
		Storages s = new Storages();
		s.saw("bank", A);
		s.wanted("bank");
		assertEquals(Map.of("bank", A), s.due(T));
		s.kept("bank", A);
		s.wanted("bank");
		assertTrue(s.due(T + 120_000).isEmpty());                            // the app has it already
	}

	@Test
	public void aSecondCloseWithinAMinuteWaitsThenGoes()
	{
		Storages s = new Storages();
		s.saw("bank", A);
		s.wanted("bank");
		s.due(T);
		s.kept("bank", A);
		s.saw("bank", B);
		s.wanted("bank");
		assertTrue(s.due(T + 10_000).isEmpty());
		assertEquals(Map.of("bank", B), s.due(T + Storages.GAP + 1));
	}

	@Test
	public void aFailedSendGoesAgainAtTheNextWant()
	{
		Storages s = new Storages();
		s.saw("bank", A);
		s.wanted("bank");
		assertEquals(1, s.due(T).size());                                     // sent, never kept
		assertTrue(s.due(T + 120_000).isEmpty());                            // not wanted again yet
		s.wanted("bank");
		assertEquals(Map.of("bank", A), s.due(T + 120_000));
	}

	@Test
	public void nothingGoesBeforeItsSeen()
	{
		Storages s = new Storages();
		s.wanted("bank");
		assertTrue(s.due(T).isEmpty());
	}

	@Test
	public void clearForgetsEverything()
	{
		Storages s = new Storages();
		s.saw("bank", A);
		s.wanted("bank");
		s.clear();
		assertTrue(s.due(T).isEmpty());
	}

	@Test
	public void kindsWaitApart()
	{
		Storages s = new Storages();
		s.saw("bank", A);
		s.saw("potion_storage", B);
		s.wanted("bank");
		s.due(T);
		s.wanted("potion_storage");
		assertEquals(Map.of("potion_storage", B), s.due(T + 5_000));
	}

	@Test
	public void atLogoutWhatChangedGoesWithoutWaitingOutTheMinute()
	{
		Storages s = new Storages();
		s.saw("bank", A);
		s.wanted("bank");
		s.due(T);
		s.kept("bank", A);
		s.saw("bank", B);                                                     // closed again, still in its minute
		s.saw("seed_vault", A);
		s.kept("seed_vault", A);                                              // unchanged: stays
		s.saw("gear", B);
		assertEquals(Map.of("bank", B), s.leaving(java.util.List.of("bank", "seed_vault", "potion_storage")));
	}

	@Test
	public void aReorderedBankGoesAgain()
	{
		Map<Integer, Integer> ab = new java.util.LinkedHashMap<>();
		ab.put(526, 5);
		ab.put(995, 10);
		Map<Integer, Integer> ba = new java.util.LinkedHashMap<>();
		ba.put(995, 10);
		ba.put(526, 5);
		Storages s = new Storages();
		s.saw("bank", ab);
		s.wanted("bank");
		s.due(T);
		s.kept("bank", ab);
		s.saw("bank", ba);                                                    // same counts, moved in the bank
		s.wanted("bank");
		assertEquals(Map.of("bank", ba), s.due(T + Storages.GAP));
	}

	@Test
	public void aNewLinkGetsEveryKindOnceEvenUnchanged()
	{
		Storages s = new Storages();
		s.saw("gear", A);
		s.wanted("gear");
		s.kept("gear", s.due(T).get("gear"));                                // kept by the test link
		s.newLink();
		assertEquals(Map.of("gear", A), s.due(T + 1_000));                    // the real link has never had it
	}

	@Test
	public void aFilteredSearchAddsToTheLogNeverReplacesIt()
	{
		Storages s = new Storages();
		s.added("collection_log", Map.of(11920, 1, 12002, 3));               // the whole log, not sent yet
		s.added("collection_log", Map.of(12002, 4));                         // then a filtered search
		s.wanted("collection_log");
		assertEquals(Map.of("collection_log", Map.of(11920, 1, 12002, 4)), s.due(T));
	}

	@Test
	public void aFilteredSearchWithNothingNewSendsNothing()
	{
		Storages s = new Storages();
		s.added("collection_log", Map.of(11920, 1, 12002, 3));
		s.wanted("collection_log");
		s.kept("collection_log", s.due(T).get("collection_log"));
		s.added("collection_log", Map.of(12002, 3));
		s.wanted("collection_log");
		assertTrue(s.due(T + 120_000).isEmpty());
	}
}
