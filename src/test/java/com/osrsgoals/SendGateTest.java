package com.osrsgoals;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

import com.google.gson.Gson;
import org.junit.Test;

public class SendGateTest
{
	private static final String MAIN = "https://osrs-in.burribo.com/panel/mainkey";
	private static final String ALT = "https://osrs-in.burribo.com/panel/altkey";

	private static PanelData readFor(String rsn)
	{
		return new Gson().fromJson("{\"rsn\":\"" + rsn + "\",\"next\":[],\"feed\":[]}", PanelData.class);
	}

	@Test
	public void theLinkThatWasReadIsTheOneSentTo()
	{
		assertEquals(MAIN, SendGate.linkToSend(readFor("Pale Heron"), MAIN, " " + MAIN + " ", "Pale Heron"));
	}

	@Test
	public void aLinkChangedBeforeItsReadSendsNothing()
	{
		assertNull(SendGate.linkToSend(readFor("Pale Heron"), MAIN, ALT, "Pale Heron"));
	}

	@Test
	public void mainThenAltThenMain()
	{
		assertEquals(MAIN, SendGate.linkToSend(readFor("Pale Heron"), MAIN, MAIN, "Pale Heron"));
		assertNull(SendGate.linkToSend(readFor("Pale Heron"), MAIN, MAIN, "Brindle Fox"));     // the alt, main's link
		assertEquals(ALT, SendGate.linkToSend(readFor("Brindle Fox"), ALT, ALT, "Brindle Fox"));
		assertNull(SendGate.linkToSend(readFor("Brindle Fox"), ALT, ALT, "Pale Heron"));     // back on main, alt's read
	}

	@Test
	public void nothingReadNothingSent()
	{
		assertNull(SendGate.linkToSend(null, MAIN, MAIN, "Pale Heron"));
		assertNull(SendGate.linkToSend(readFor("Pale Heron"), null, MAIN, "Pale Heron"));
		assertNull(SendGate.linkToSend(readFor("Pale Heron"), MAIN, "", "Pale Heron"));
		assertNull(SendGate.linkToSend(readFor("Pale Heron"), MAIN, MAIN, null));
	}

	@Test
	public void updateAtMostOnceAMinute()
	{
		assertTrue(SendGate.mayUpdate(60_000, 0));
		assertFalse(SendGate.mayUpdate(59_999, 0));
	}

	@Test
	public void clearingTheFieldWhileLoggedInUnlinksTheAccount()
	{
		assertTrue(SendGate.unlinks(null, "link", "", "Pale Heron"));
		assertTrue(SendGate.unlinks(null, "link", null, "Pale Heron"));
		assertFalse(SendGate.unlinks("rsprofile.abc", "link", "", "Pale Heron"));   // RuneLite's own per-account write
		assertFalse(SendGate.unlinks(null, "link", "", null));                       // at the login screen
		assertFalse(SendGate.unlinks(null, "link", MAIN, "Pale Heron"));
		assertFalse(SendGate.unlinks(null, "focus", "", "Pale Heron"));
	}

	@Test
	public void theHourlySendCountsFromTheLastCadenceWhetherOrNotAnythingWent()
	{
		long t = 1_800_000_000_000L;
		org.junit.Assert.assertFalse(SendGate.hourly(t + 59 * 60_000L, t));
		org.junit.Assert.assertTrue(SendGate.hourly(t + 60 * 60_000L, t));
	}

	@Test
	public void updateReadsTheBoardAgainAtMostEveryTenSeconds()
	{
		long t = 1_800_000_000_000L;
		org.junit.Assert.assertTrue(SendGate.mayRead(t, 0));
		org.junit.Assert.assertFalse(SendGate.mayRead(t + 9_000, t));
		org.junit.Assert.assertTrue(SendGate.mayRead(t + 10_000, t));
	}
}
