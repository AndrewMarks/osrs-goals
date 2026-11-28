package com.osrsgoals;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNull;

import java.util.List;
import java.util.Map;
import org.junit.Test;

public class LogSyncTest
{
	@Test
	public void itemsListedAfterAClickGoThreeTicksAfterTheLast()
	{
		LogSync s = new LogSync();
		s.item(11920, 1, 100);                                                // no click yet: ignored
		s.start(100);
		s.item(11920, 1, 101);
		s.item(4151, 0, 101);                                                 // not obtained
		s.item(12002, 3, 102);
		assertNull(s.due(104));
		Map<Integer, Integer> items = s.due(105);
		assertEquals(List.of(11920, 12002), List.copyOf(items.keySet()));
		assertEquals(Integer.valueOf(3), items.get(12002));
		assertNull(s.due(106));                                               // once per click
	}

	@Test
	public void aClickWithNothingListedSendsNothingAndStops()
	{
		LogSync s = new LogSync();
		s.start(100);
		assertNull(s.due(200));
		s.item(11920, 1, 700);                                                // long after: not this click's
		assertNull(s.due(800));
	}

	@Test
	public void aClickThatListsNothingSoonStopsListening()
	{
		LogSync s = new LogSync();
		s.start(100);
		s.item(11920, 1, 100 + LogSync.GIVE_UP + 1);                         // a later search, maybe of someone else's log
		assertNull(s.due(200));
		org.junit.Assert.assertTrue(LogSync.GIVE_UP <= 5);
	}

	@Test
	public void theButtonTakesTheFirstFreePlaceLeftOfOtherButtons()
	{
		assertEquals(33, LogSync.buttonX(List.of()));
		assertEquals(109, LogSync.buttonX(List.of(new int[]{33, 71})));               // WikiSync's
		assertEquals(174, LogSync.buttonX(List.of(new int[]{33, 71}, new int[]{109, 60})));   // and Temple's
	}
}
