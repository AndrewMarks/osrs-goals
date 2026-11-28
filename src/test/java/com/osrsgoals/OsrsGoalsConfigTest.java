package com.osrsgoals;

import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import org.junit.Test;

public class OsrsGoalsConfigTest
{
	@Test
	public void connectIsOffAndEverySendIsOnUntilAFriendTurnsItOff()
	{
		OsrsGoalsConfig c = new OsrsGoalsConfig()
		{
		};
		assertFalse(c.connect());
		assertTrue(c.sendAccount());
		assertTrue(c.sendBank());
		assertTrue(c.sendLog());
		assertTrue(c.sendKills());
		assertTrue(c.sendNews());
	}

	@Test
	public void deathsTradesAndGeStartOffTheOtherFiveOn()
	{
		OsrsGoalsConfig c = new OsrsGoalsConfig()
		{
		};
		org.junit.Assert.assertFalse(c.sendMoney());
		org.junit.Assert.assertTrue(c.sendAccount() && c.sendBank() && c.sendLog() && c.sendKills() && c.sendNews());
	}
}
