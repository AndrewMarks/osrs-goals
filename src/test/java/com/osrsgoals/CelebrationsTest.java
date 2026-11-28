package com.osrsgoals;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

import com.google.gson.Gson;
import java.util.Arrays;
import java.util.List;
import org.junit.Before;
import org.junit.Test;

public class CelebrationsTest
{
	private static final long MIN = 60_000L;
	private Celebrations c;

	@Before
	public void setUp()
	{
		c = new Celebrations();
	}

	private static PanelData feed(String linesJson)
	{
		return new Gson().fromJson("{\"rsn\":\"Pale Heron\",\"next\":[],\"feed\":[" + linesJson + "]}", PanelData.class);
	}

	/** A read, as the plugin makes one: the news it finds waits for the next burst. */
	private List<String> read(PanelData data, FireworksMode mode, long now)
	{
		List<String> news = c.seen(data, mode, now);
		c.queue(news, mode, now);
		return news;
	}

	private static String level(long id, String who, String skill, int to, boolean max)
	{
		return "{\"id\":" + id + ",\"kind\":\"pulse\",\"who\":\"" + who + "\",\"levels\":[{\"skill\":\"" + skill
			+ "\",\"to\":" + to + ",\"max\":" + max + "}],\"drops\":[],\"goals\":[]}";
	}

	@Test
	public void theFirstReadIsABaselineSoNothingOldIsCelebrated()
	{
		assertTrue(read(feed(level(5, "Mossy Toad", "Prayer", 99, true)), FireworksMode.ALL, 0).isEmpty());
		assertNull(c.due(FireworksMode.ALL, 0, false));
	}

	@Test
	public void milestonesAreNinetyNinesBigDropsAndFinishedGoals()
	{
		c.seen(feed(""), FireworksMode.MILESTONES, 0);
		List<String> news = c.seen(feed(level(6, "Mossy Toad", "Prayer", 85, false) + ","
			+ level(7, "Iron Pebble", "Prayer", 99, true) + ","
			+ "{\"id\":8,\"kind\":\"pulse\",\"who\":\"Mossy Toad\",\"levels\":[],\"drops\":[{\"name\":\"Twisted bow\",\"value\":1200000000}],\"goals\":[]},"
			+ "{\"id\":9,\"kind\":\"pulse\",\"who\":\"Mossy Toad\",\"levels\":[],\"drops\":[],\"goals\":[\"Barrows Gloves\"]},"
			+ "{\"id\":10,\"kind\":\"message\",\"who\":\"Mossy Toad\",\"text\":\"gz\"}"), FireworksMode.MILESTONES, MIN);
		assertEquals(List.of("Iron Pebble reached Prayer 99!", "Mossy Toad got a Twisted bow!",
			"Mossy Toad finished Barrows Gloves!"), news);
	}

	@Test
	public void allIncludesEveryLevelButNeverYourOwnAndOffIsSilent()
	{
		c.seen(feed(""), FireworksMode.ALL, 0);
		assertEquals(List.of("Mossy Toad reached Prayer 85!"), c.seen(feed(level(6, "Mossy Toad", "Prayer", 85, false)
			+ "," + level(7, "pale heron", "Hunter", 70, false)), FireworksMode.ALL, MIN));
		assertTrue(c.seen(feed(level(8, "Mossy Toad", "Prayer", 99, true)), FireworksMode.OFF, 2 * MIN).isEmpty());
	}

	@Test
	public void aRepostedLineIsNotCelebratedTwice()
	{
		c.seen(feed(""), FireworksMode.ALL, 0);
		c.seen(feed(level(6, "Mossy Toad", "Prayer", 99, true)), FireworksMode.ALL, MIN);
		assertTrue(c.seen(feed(level(9, "Mossy Toad", "Prayer", 99, true)), FireworksMode.ALL, 2 * MIN).isEmpty());
	}

	@Test
	public void newsShowsAtOnceMergedAndOnlyWaitsForTheBurstOnScreen()
	{
		c.seen(feed(""), FireworksMode.ALL, 0);
		read(feed(level(6, "Mossy Toad", "Prayer", 85, false) + "," + level(7, "Iron Pebble", "Hunter", 64, false)),
			FireworksMode.ALL, MIN);
		assertEquals("Mossy Toad reached Prayer 85! (+1 more)", c.due(FireworksMode.ALL, MIN, false));
		read(feed(level(8, "Mossy Toad", "Prayer", 86, false)), FireworksMode.ALL, MIN + 1000);
		assertNull(c.due(FireworksMode.ALL, MIN + 1000, false));                                 // the last is still on screen
		assertEquals("Mossy Toad reached Prayer 86!", c.due(FireworksMode.ALL, MIN + 3000, false));
	}

	@Test
	public void nothingWhileBusyAndOldNewsLapses()
	{
		c.seen(feed(""), FireworksMode.ALL, 0);
		read(feed(level(6, "Mossy Toad", "Prayer", 85, false)), FireworksMode.ALL, MIN);
		assertNull(c.due(FireworksMode.ALL, 2 * MIN, true));                                      // in combat or a raid: wait
		assertEquals("Mossy Toad reached Prayer 85!", c.due(FireworksMode.ALL, 3 * MIN, false));     // then at once
		read(feed(level(7, "Mossy Toad", "Prayer", 86, false)), FireworksMode.ALL, 4 * MIN);
		assertNull(c.due(FireworksMode.ALL, 20 * MIN, false));                                    // over ten minutes old: let it go
	}

	@Test
	public void turningFireworksOffDropsWhatWaits()
	{
		c.seen(feed(""), FireworksMode.ALL, 0);
		read(feed(level(6, "Mossy Toad", "Prayer", 85, false)), FireworksMode.ALL, MIN);
		assertNull(c.due(FireworksMode.OFF, 2 * MIN, false));
		assertNull(c.due(FireworksMode.ALL, 3 * MIN, false));
	}

	@Test
	public void aReadOnlyFindsTheNewsAndNothingWaitsUntilItIsQueued()
	{
		c.seen(feed(""), FireworksMode.ALL, 0);
		List<String> news = c.seen(feed(level(6, "Mossy Toad", "Prayer", 99, true)), FireworksMode.ALL, MIN);
		assertNull(c.due(FireworksMode.ALL, MIN, false));
		assertEquals(news, c.queue(news, FireworksMode.ALL, MIN));
		assertEquals("Mossy Toad reached Prayer 99!", c.due(FireworksMode.ALL, MIN, false));
	}

	@Test
	public void queuedNewsFromTheTestCommandMergesLikeARead()
	{
		assertEquals(2, c.queue(Arrays.asList("Mossy Toad reached Prayer 99!", null, "Iron Pebble got a Twisted bow!"),
			FireworksMode.MILESTONES, 0).size());                                                 // a null is skipped
		assertEquals("Mossy Toad reached Prayer 99! (+1 more)", c.due(FireworksMode.MILESTONES, 0, false));
		assertTrue(c.queue(null, FireworksMode.MILESTONES, MIN).isEmpty());
		assertTrue(c.queue(List.of(), FireworksMode.MILESTONES, MIN).isEmpty());
		assertNull(c.due(FireworksMode.MILESTONES, 3 * MIN, false));
	}

	@Test
	public void withFireworksOffNothingIsQueuedSoNothingGoesInTheChat()
	{
		assertTrue(c.queue(List.of("Mossy Toad reached Prayer 99!"), FireworksMode.OFF, 0).isEmpty());
		assertNull(c.due(FireworksMode.ALL, 0, false));
	}

	@Test
	public void afterAStopOrANewLinkTheNextReadIsABaselineAgain()
	{
		c.seen(feed(""), FireworksMode.ALL, 0);
		read(feed(level(6, "Mossy Toad", "Prayer", 85, false)), FireworksMode.ALL, MIN);
		c.reset();
		assertNull(c.due(FireworksMode.ALL, 3 * MIN, false));                                     // what waited is gone
		assertTrue(read(feed(level(6, "Mossy Toad", "Prayer", 85, false) + "," + level(7, "Mossy Toad", "Prayer", 86, false)),
			FireworksMode.ALL, 60 * MIN).isEmpty());                                              // an hour of news, not replayed
		assertEquals(List.of("Mossy Toad reached Prayer 87!"),
			read(feed(level(8, "Mossy Toad", "Prayer", 87, false)), FireworksMode.ALL, 61 * MIN));
	}

	@Test
	public void aResetKeepsTheHalfHourMemorySoARepostIsNotCelebratedAgain()
	{
		c.seen(feed(""), FireworksMode.ALL, 0);
		read(feed(level(6, "Mossy Toad", "Prayer", 99, true)), FireworksMode.ALL, MIN);
		c.reset();
		c.seen(feed(level(6, "Mossy Toad", "Prayer", 99, true)), FireworksMode.ALL, 2 * MIN);     // the baseline again
		assertTrue(read(feed(level(9, "Mossy Toad", "Prayer", 99, true)), FireworksMode.ALL, 3 * MIN).isEmpty());
	}

	@Test
	public void itSaysHowLongUntilTheNextBurstMayShow()
	{
		assertEquals(0, c.nextBurstIn(0));                                                        // none yet: now
		c.queue(List.of("Mossy Toad reached Prayer 99!"), FireworksMode.ALL, 0);
		c.due(FireworksMode.ALL, 0, false);
		assertEquals(2000, c.nextBurstIn(1000));                                                  // the burst on screen
		assertEquals(0, c.nextBurstIn(3000));
	}

	@Test
	public void oddLinesAreSkipped()
	{
		c.seen(feed(""), FireworksMode.ALL, 0);
		List<String> news = c.seen(feed("null,{\"id\":6,\"kind\":\"pulse\",\"who\":\"Mossy Toad\",\"levels\":[null,{\"to\":5}],"
			+ "\"drops\":[{\"value\":5}],\"goals\":[null]}," + level(7, "Mossy Toad", "Prayer", 85, false)), FireworksMode.ALL, MIN);
		assertEquals(List.of("Mossy Toad got a big drop!", "Mossy Toad reached Prayer 85!"), news);
		assertTrue(c.seen(null, FireworksMode.ALL, 2 * MIN).isEmpty());
	}
}
