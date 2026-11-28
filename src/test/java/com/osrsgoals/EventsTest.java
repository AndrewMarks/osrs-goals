package com.osrsgoals;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

import com.google.gson.Gson;
import java.util.List;
import org.junit.Test;

public class EventsTest
{
	private static final long T = 1_800_000_000_000L;

	@Test
	public void eachEventCarriesExactlyItsFields()
	{
		Gson gson = new Gson();
		assertEquals("{\"type\":\"level\",\"at\":\"2027-01-15T08:00:00Z\",\"skill\":\"Cooking\",\"level\":70}",
			gson.toJson(Events.Event.level("Cooking", 70, T)));
		assertEquals("{\"type\":\"quest\",\"at\":\"2027-01-15T08:00:00Z\",\"name\":\"Heroes' Quest\"}".replace("'", "\\u0027"),
			gson.toJson(Events.Event.quest("Heroes' Quest", T)));
		assertEquals("{\"type\":\"diary\",\"at\":\"2027-01-15T08:00:00Z\",\"area\":\"Varrock\",\"tier\":\"easy\"}",
			gson.toJson(Events.Event.diary("Varrock", "easy", T)));
		assertEquals("{\"type\":\"pet\",\"at\":\"2027-01-15T08:00:00Z\",\"name\":\"Rocky\"}", gson.toJson(Events.Event.pet("Rocky", T)));
		assertEquals("{\"type\":\"log_item\",\"at\":\"2027-01-15T08:00:00Z\",\"name\":\"Dragon pickaxe\",\"id\":11920}",
			gson.toJson(Events.Event.logItem("Dragon pickaxe", 11920, T)));
		assertEquals("{\"type\":\"drop\",\"at\":\"2027-01-15T08:00:00Z\",\"source\":\"Vorkath\",\"items\":[{\"id\":22006,\"qty\":1,\"value\":1500000}],"
			+ "\"total\":1500000}", gson.toJson(Events.Event.drop("Vorkath", List.of(new Drops.Item(22006, 1, 1_500_000)), T + 400)));
	}

	@Test
	public void eventsGoAtMostEveryTenSecondsFiftyAtATime()
	{
		Events e = new Events();
		for (int i = 0; i < 60; i++)
		{
			e.add(Events.Event.pet("Pet " + i, T));
		}
		List<Events.Event> first = e.due(T);
		assertEquals(50, first.size());
		e.kept(first);
		assertTrue(e.due(T + 5_000).isEmpty());                                // within ten seconds
		assertEquals(10, e.due(T + Events.GAP).size());
	}

	@Test
	public void aFailedSendWaitsAMinuteAndGoesAgain()
	{
		Events e = new Events();
		e.add(Events.Event.quest("Cook's Assistant", T));
		assertEquals(1, e.due(T).size());
		e.failed(T);
		assertTrue(e.due(T + 30_000).isEmpty());
		assertEquals(1, e.due(T + 60_000).size());
	}

	@Test
	public void unsentEventsSurviveARestartAndGoAfterAnHour()
	{
		Events e = new Events();
		e.add(Events.Event.level("Cooking", 70, T));
		Events back = Events.fromJson(new Gson(), e.toJson(new Gson()));
		assertEquals(e.due(T), back.due(T));
		assertTrue(back.due(T + Events.KEEP + Events.GAP + 1).isEmpty());
	}

	@Test
	public void twoLevelUpsInOneSkillAtOnceSendTheLast()
	{
		Events e = new Events();
		e.add(Events.Event.level("Cooking", 69, T));
		e.add(Events.Event.level("Cooking", 70, T + 600));
		e.add(Events.Event.level("Fishing", 60, T + 600));
		List<Events.Event> due = e.due(T + 1_000);
		assertEquals(List.of(Events.Event.level("Cooking", 70, T + 600), Events.Event.level("Fishing", 60, T + 600)), due);
	}

	@Test
	public void aSendStillOutHoldsTheNext()
	{
		Events e = new Events();
		e.add(Events.Event.pet("Rocky", T));
		assertEquals(1, e.due(T).size());
		assertTrue(e.due(T + Events.GAP).isEmpty());                         // the first hasn't answered
		e.released();
		assertEquals(1, e.due(T + Events.GAP).size());
		assertTrue(e.due(T + Events.GAP * 2).isEmpty());
		assertEquals(1, e.due(T + Events.GAP + Events.RETRY).size());        // an answer that never came
	}

	@Test
	public void aDropIsNewsAtAMillionOrMoreWithItsStacksTogether()
	{
		assertEquals(null, Events.bigDrop("Vorkath", List.of(new Drops.Item(995, 999_999, 999_999)), T));
		Events.Event e = Events.bigDrop("Vorkath", List.of(new Drops.Item(995, 600_000, 600_000), new Drops.Item(536, 2, 4_000),
			new Drops.Item(995, 400_000, 400_000)), T);
		assertEquals(List.of(new Drops.Item(995, 1_000_000, 1_000_000), new Drops.Item(536, 2, 4_000)), e.items);
		assertEquals(Long.valueOf(1_004_000), e.total);
		StringBuilder longName = new StringBuilder();
		for (int i = 0; i < 81; i++)
		{
			longName.append('x');
		}
		assertEquals(80, Events.bigDrop(longName.toString(), List.of(new Drops.Item(995, 1_000_000, 1_000_000)), T).source.length());
	}
}
