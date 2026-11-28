package com.osrsgoals;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

import com.google.gson.Gson;
import com.google.gson.JsonObject;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import org.junit.Test;

public class SyncSenderTest
{
	private static final String LINK = "https://osrs-in.burribo.com/panel/abc_DEF-123";
	private static final String OTHER = "https://osrs-in.burribo.com/panel/zzz999";

	/** Records what would be posted; answers with the code it's told to. */
	static final class Recording implements SyncSender.Transport
	{
		final List<String> urls = new ArrayList<>();
		final List<String> bodies = new ArrayList<>();
		Integer answer = 204;

		@Override
		public void post(String url, String json, java.util.function.IntConsumer onCode, Runnable onFailure)
		{
			urls.add(url);
			bodies.add(json);
			if (answer == null)
			{
				onFailure.run();
			}
			else
			{
				onCode.accept(answer);
			}
		}
	}

	@Test
	public void theEnvelopeIsTheContracts()
	{
		SyncSender s = new SyncSender(new Gson(), new Recording());
		JsonObject e = new Gson().fromJson(s.envelope("account", Instant.parse("2026-11-27T23:00:00Z"), "Pale Heron",
			"STANDARD", Map.of("levels", Map.of("Cooking", 53))), JsonObject.class);
		assertEquals(1, e.get("v").getAsInt());
		assertEquals("account", e.get("kind").getAsString());
		assertEquals("2026-11-27T23:00:00Z", e.get("at").getAsString());
		assertEquals("Pale Heron", e.get("rsn").getAsString());
		assertEquals("STANDARD", e.get("profile").getAsString());
		assertEquals(53, e.getAsJsonObject("body").getAsJsonObject("levels").get("Cooking").getAsInt());
	}

	@Test
	public void theTimeIsWholeSecondsAsTheAppReadsIt()
	{
		SyncSender s = new SyncSender(new Gson(), new Recording());
		JsonObject e = new Gson().fromJson(s.envelope("account", Instant.parse("2026-11-27T23:00:00.123Z"), "Pale Heron",
			"STANDARD", Map.of()), JsonObject.class);
		assertEquals("2026-11-27T23:00:00Z", e.get("at").getAsString());
	}

	@Test
	public void onlyNoContentCountsAsKept()
	{
		SyncSender s = new SyncSender(new Gson(), new Recording());
		assertEquals(SendState.OK, s.read(LINK, "Pale Heron", 204, 0));
		assertEquals(SendState.FAILED, s.read(LINK, "Pale Heron", 200, 0));                 // a redirect followed elsewhere is not "kept"
	}

	@Test
	public void theSyncAddressIsThePanelsKey()
	{
		assertEquals("https://osrs-in.burribo.com/sync/abc_DEF-123", SyncSender.syncUrl(LINK));
		assertNull(SyncSender.syncUrl("https://example.com/panel/abc"));
		assertNull(SyncSender.syncUrl(null));
	}

	@Test
	public void tooFastHoldsEveryKindForAMinute()
	{
		SyncSender s = new SyncSender(new Gson(), new Recording());
		assertEquals(SendState.TOO_FAST, s.read(LINK, "Pale Heron", 429, 1_000));
		assertFalse(s.mayPost(LINK, "Pale Heron", 60_999));
		assertFalse(s.mayPost(OTHER, "Pale Heron", 60_999));
		assertTrue(s.mayPost(LINK, "Pale Heron", 61_000));
	}

	@Test
	public void wrongAccountOrCancelledStopsThatLinkUntilItChanges()
	{
		SyncSender s = new SyncSender(new Gson(), new Recording());
		assertEquals(SendState.WRONG_ACCOUNT, s.read(LINK, "Brindle Fox", 401, 0));
		assertFalse(s.mayPost(LINK, "Brindle\u00A0Fox", 999_999));
		assertTrue(s.mayPost(LINK, "Pale Heron", 0));                   // the same link for its own account still sends
		assertTrue(s.mayPost(OTHER, "Brindle Fox", 0));
		assertEquals(SendState.CANCELLED, s.read(OTHER, "Brindle Fox", 404, 0));
		assertFalse(s.mayPost(OTHER, "Pale Heron", 999_999));            // a cancelled link stops for everyone
	}

	@Test
	public void otherRepliesAreReadAsTheContractSays()
	{
		SyncSender s = new SyncSender(new Gson(), new Recording());
		assertEquals(SendState.TOO_BIG, s.read(LINK, "Pale Heron", 413, 0));
		assertEquals(SendState.UNREADABLE, s.read(LINK, "Pale Heron", 400, 0));
		assertEquals(SendState.FAILED, s.read(LINK, "Pale Heron", 502, 0));
		assertTrue(s.mayPost(LINK, "Pale Heron", 0));                                       // none of those stop anything
	}

	@Test
	public void sendPostsOnlyWithALinkAndNotWhileHeld()
	{
		Recording r = new Recording();
		SyncSender s = new SyncSender(new Gson(), r);
		List<SendState> states = new ArrayList<>();
		s.send(null, "account", Instant.EPOCH, "Pale Heron", "STANDARD", Map.of(), 0, states::add);
		assertTrue(r.urls.isEmpty());
		r.answer = 429;
		s.send(LINK, "account", Instant.EPOCH, "Pale Heron", "STANDARD", Map.of(), 0, states::add);
		s.send(LINK, "bank", Instant.EPOCH, "Pale Heron", "STANDARD", Map.of(), 10, states::add);
		assertEquals(1, r.urls.size());
		assertEquals("https://osrs-in.burribo.com/sync/abc_DEF-123", r.urls.get(0));
		assertEquals(List.of(SendState.HELD, SendState.TOO_FAST, SendState.HELD), states);
	}

	@Test
	public void aNetworkFailureIsKeptForLater()
	{
		Recording r = new Recording();
		r.answer = null;
		SyncSender s = new SyncSender(new Gson(), r);
		List<SendState> states = new ArrayList<>();
		s.send(LINK, "account", Instant.EPOCH, "Pale Heron", "STANDARD", Map.of(), 0, states::add);
		assertEquals(List.of(SendState.FAILED), states);
		assertTrue(s.mayPost(LINK, "Pale Heron", 1));
	}

	@Test
	public void aSendFromAnotherKindOfWorldIsNotPosted()
	{
		Recording r = new Recording();
		SyncSender s = new SyncSender(new Gson(), r);
		List<SendState> states = new ArrayList<>();
		s.send(LINK, "bank", Instant.EPOCH, "Pale Heron", "SEASONAL", Map.of(), 0, states::add);
		assertTrue(r.urls.isEmpty());                                            // the app would only drop it
		assertEquals(List.of(SendState.OK), states);                             // done with, never retried
	}
}
