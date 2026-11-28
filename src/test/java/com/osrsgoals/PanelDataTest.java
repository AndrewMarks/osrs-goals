package com.osrsgoals;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;
import static org.junit.Assert.assertNull;

import com.google.gson.Gson;
import java.time.Instant;
import org.junit.Test;

public class PanelDataTest
{
	@Test
	public void readsWhatTheAppSends()
	{
		PanelData p = new Gson().fromJson("{\"rsn\":\"Pale Heron\",\"at\":\"2026-11-27T20:00:00Z\",\"next\":[{\"goal\":\"Slayer Rewards\","
			+ "\"step\":\"400 Slayer points\",\"icon\":\"Slayer_icon.png\",\"detail\":\"337 / 400 slayer points\","
			+ "\"bar\":{\"value\":337,\"max\":400,\"text\":\"337 / 400\"}},{\"goal\":\"Piety\",\"step\":\"Murder Mystery\","
			+ "\"detail\":\"Not started\",\"bar\":null}],\"feed\":[{\"id\":12,\"at\":\"2026-11-27T19:35:00Z\",\"kind\":\"message\","
			+ "\"who\":\"Claude\",\"claude\":true,\"text\":\"Iron Pebble has a point\",\"reply_to\":11}]}", PanelData.class);
		assertEquals("Pale Heron", p.rsn);
		assertEquals(337, p.next.get(0).bar.value);
		assertNull(p.next.get(1).bar);
		assertEquals(Long.valueOf(11), p.feed.get(0).replyTo);
		assertEquals("25m", PanelData.ago(p.feed.get(0).at, Instant.parse("2026-11-27T20:00:00Z")));
	}

	@Test
	public void theNewFieldsAreReadAndOptional()
	{
		PanelData p = new Gson().fromJson("{\"next\":[" + FocusViewTest.COOKING + "," + FocusViewTest.PIETY + "]}", PanelData.class);
		PanelData.Step cooking = p.next.get(0);
		assertEquals("g12", cooking.goalId);
		assertEquals("Cooking", cooking.skill);
		assertEquals(Integer.valueOf(70), cooking.target);
		assertEquals("Cooking_icon.png", cooking.icon);
		assertEquals("swordfish", cooking.method.name);
		assertEquals(140, cooking.method.xp, 0);
		PanelData.Step piety = p.next.get(1);
		assertNull(piety.goalId);
		assertNull(piety.skill);
		assertNull(piety.target);
		assertNull(piety.method);
	}

	@Test
	public void theLoggedInAccountMatchesTheLinksAccountLikeTheAppDoes()
	{
		assertTrue(PanelData.sameAccount("Pale Heron", "pale_heron"));
		assertTrue(PanelData.sameAccount("Pale\u00A0Heron", "Pale Heron"));      // RuneLite's names use a no-break space
		assertTrue(PanelData.sameAccount("Pale-Heron", "Pale Heron"));
		assertFalse(PanelData.sameAccount("Iron Pebble", "Pale Heron"));
		assertFalse(PanelData.sameAccount(null, "Pale Heron"));
		assertFalse(PanelData.sameAccount("Pale Heron", null));
	}

	@Test
	public void agoReadsLikeTheApp()
	{
		Instant now = Instant.parse("2026-11-27T20:00:00Z");
		assertEquals("now", PanelData.ago("2026-11-27T19:59:30Z", now));
		assertEquals("10h", PanelData.ago("2026-11-27T10:00:00Z", now));
		assertEquals("3d", PanelData.ago("2026-11-24T20:00:00Z", now));
		assertEquals("", PanelData.ago("not a time", now));
	}

	@Test
	public void onlyOurOwnAddressIsEverAsked()
	{
		assertEquals("https://osrs-in.burribo.com/panel/abc_DEF-123", PanelData.link(" https://osrs-in.burribo.com/panel/abc_DEF-123 "));
		assertNull(PanelData.link("https://example.com/panel/abc"));
		assertNull(PanelData.link("https://osrs-in.burribo.com/dink/abc"));
		assertNull(PanelData.link("https://osrs-in.burribo.com/panel/abc?x=1"));
		assertNull(PanelData.link(""));
	}

	@Test
	public void barsLabelTheEndsLikeTheXpTracker()
	{
		PanelData.Bar level = new Gson().fromJson("{\"value\":53,\"max\":70,\"fill\":0.185,\"level\":true}", PanelData.Bar.class);
		PanelData.Bar count = new Gson().fromJson("{\"value\":1337,\"max\":4000,\"fill\":0.334}", PanelData.Bar.class);
		assertEquals("Lvl. 53", level.left());
		assertEquals("Lvl. 70", level.right());
		assertEquals(185, level.permille());
		assertEquals("1,337", count.left());
		assertEquals("4,000", count.right());
		assertEquals(334, count.permille());
	}

	@Test
	public void longLinesShowTwoRowsCutAtAWord()
	{
		String line = "Iron Pebble has a point: Wintertodt suits your firemaking, especially since your hitpoints are low and the crates add up";
		String shown = PanelData.clamp(line, 80);
		assertEquals("Iron Pebble has a point: Wintertodt suits your firemaking, especially since your…", shown);
		assertEquals("short", PanelData.clamp("short", 80));
		assertEquals("", PanelData.clamp(null, 80));
		assertEquals("", PanelData.ago(null, Instant.now()));
	}
}
