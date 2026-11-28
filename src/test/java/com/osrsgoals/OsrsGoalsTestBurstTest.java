package com.osrsgoals;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

import org.junit.Test;

public class OsrsGoalsTestBurstTest
{
	@Test
	public void theCommandTakesOneToThreeAndAnythingElseIsOne()
	{
		assertEquals(1, OsrsGoalsTestBurst.count(new String[0]));
		assertEquals(3, OsrsGoalsTestBurst.count(new String[]{"3"}));
		assertEquals(3, OsrsGoalsTestBurst.count(new String[]{"40"}));
		assertEquals(1, OsrsGoalsTestBurst.count(new String[]{"0"}));
		assertEquals(1, OsrsGoalsTestBurst.count(new String[]{"lots"}));
	}

	@Test
	public void itSaysWhenTheBurstWillShow()
	{
		assertEquals("Test burst set: it shows now (and waits while you're in combat, an instance, a raid or the Wilderness).",
			OsrsGoalsTestBurst.when(0));
		assertEquals("Test burst set: it shows in about 2 seconds, after the one on screen (and waits while you're in "
			+ "combat, an instance, a raid or the Wilderness).", OsrsGoalsTestBurst.when(2_400));
		assertTrue(OsrsGoalsTestBurst.when(900).contains("in about 1 second,"));
	}
}
