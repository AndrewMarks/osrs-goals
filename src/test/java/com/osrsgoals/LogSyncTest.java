package com.osrsgoals;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNull;

import java.util.List;
import java.util.Map;
import org.junit.Test;

public class LogSyncTest
{
	@Test
	public void aSearchsListGoesThreeTicksAfterItsLastItem()
	{
		LogSync s = new LogSync();
		s.item(11920, 1, 101);                                                // the player pressed the log's Search
		s.item(4151, 0, 101);                                                 // not obtained
		s.item(12002, 3, 102);
		assertNull(s.due(104));
		Map<Integer, Integer> items = s.due(105);
		assertEquals(List.of(11920, 12002), List.copyOf(items.keySet()));
		assertEquals(Integer.valueOf(3), items.get(12002));
		assertNull(s.due(106));                                               // once per search
	}

	@Test
	public void aLaterSearchIsANewList()
	{
		LogSync s = new LogSync();
		s.item(11920, 1, 100);
		assertEquals(Map.of(11920, 1), s.due(103));
		s.item(12002, 2, 200);
		assertEquals(Map.of(12002, 2), s.due(203));
	}

	@Test
	public void nothingListedNothingDue()
	{
		LogSync s = new LogSync();
		assertNull(s.due(500));
		s.stop();
		assertNull(s.due(600));
	}

	@Test
	public void closingTheLogBeforeItSettlesThrowsTheListAway()
	{
		LogSync s = new LogSync();
		s.item(11920, 1, 100);
		s.stop();
		assertNull(s.due(200));
	}
}
