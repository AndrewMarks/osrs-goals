package com.osrsgoals;

import com.google.gson.Gson;
import com.google.gson.JsonObject;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.HashSet;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.function.Consumer;
import java.util.function.IntConsumer;

/** Sends to the app's one address for a link, in the contract's envelope, and reads its replies: never in a loop, never
 * to another host, nothing at all without a link. */
final class SyncSender
{
	static final long HOLD = 60_000;                       // after "too fast", no send of any kind for a minute

	/** How a post reaches the app: OkHttp in the plugin, a recorder in tests. */
	interface Transport
	{
		void post(String url, String json, IntConsumer onCode, Runnable onFailure);
	}

	private final Gson gson;
	private final Transport transport;
	private long quietUntil;
	private final Set<String> stopped = new HashSet<>();    // a cancelled link, or a link with a name it refused

	SyncSender(Gson gson, Transport transport)
	{
		this.gson = gson;
		this.transport = transport;
	}

	/** The sync address for a panel link: the same key, /sync/ in place of /panel/. Null for anything else. */
	static String syncUrl(String panelLink)
	{
		String link = PanelData.link(panelLink);
		return link == null ? null : link.replace("/panel/", "/sync/");
	}

	String envelope(String kind, Instant at, String rsn, String profile, Object body)
	{
		JsonObject e = new JsonObject();
		e.addProperty("v", 1);
		e.addProperty("kind", kind);
		e.addProperty("at", at.truncatedTo(ChronoUnit.SECONDS).toString());       // the app reads whole seconds
		e.addProperty("rsn", rsn);
		e.addProperty("profile", profile);
		e.add("body", gson.toJsonTree(body));
		return gson.toJson(e);
	}

	synchronized boolean mayPost(String link, String rsn, long now)
	{
		return link != null && !stopped.contains(link) && !stopped.contains(link + "|" + name(rsn)) && now >= quietUntil;
	}

	private static String name(String rsn)
	{
		return rsn == null ? "" : rsn.replaceAll("[\\s\\u00A0_-]+", " ").trim().toLowerCase(Locale.ROOT);
	}

	synchronized SendState read(String link, String rsn, int code, long now)
	{
		switch (code)
		{
			case 204:
				return SendState.OK;
			case 401:
				stopped.add(link + "|" + name(rsn));            // this link, for this name only
				return SendState.WRONG_ACCOUNT;
			case 404:
				stopped.add(link);
				return SendState.CANCELLED;
			case 413:
				return SendState.TOO_BIG;
			case 429:
				quietUntil = now + HOLD;
				return SendState.TOO_FAST;
			case 400:
				return SendState.UNREADABLE;
			default:
				return SendState.FAILED;
		}
	}

	/** Posts one send, or answers HELD without posting; {@code done} hears what became of it (on OkHttp's thread). */
	void send(String link, String kind, Instant at, String rsn, String profile, Object body, long now,
		Consumer<SendState> done)
	{
		if (!"STANDARD".equals(profile))
		{
			done.accept(SendState.OK);                        // Leagues, beta, Deadman...: the app keeps none of it
			return;
		}
		String url = syncUrl(link);
		if (url == null || rsn == null || !mayPost(link, rsn, now))
		{
			done.accept(SendState.HELD);
			return;
		}
		transport.post(url, envelope(kind, at, rsn, profile, body), code -> done.accept(read(link, rsn, code, now)),
			() -> done.accept(SendState.FAILED));
	}
}
