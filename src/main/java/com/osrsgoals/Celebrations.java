package com.osrsgoals;

import java.util.ArrayList;
import java.util.Iterator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/** Which of friends' news sets off fireworks, and when: never the player's own, never twice, at once unless a burst is
 * still on screen (what waits is merged), never while busy, and news over ten minutes old lapses. */
final class Celebrations
{
	// Only the burst still on screen holds back the next: news shows as soon as it is read.
	static final long GAP = FireworksOverlay.LENGTH;
	static final long LAPSE = 10 * 60_000L;
	static final long REMEMBER = 30 * 60_000L;           // the app folds a friend's news into one line for half an hour

	private long lastId = -1;
	private long lastShown = Long.MIN_VALUE / 2;
	private final List<long[]> waitingAt = new ArrayList<>();
	private final List<String> waiting = new ArrayList<>();
	private final Map<String, Long> celebrated = new LinkedHashMap<>();

	/** Reads a new copy of the Feed and returns the news in it for this mode, each once; {@link #queue} sets it waiting
	 * for a burst. The first read only sets where the Feed stands, so nothing from before is celebrated. */
	synchronized List<String> seen(PanelData data, FireworksMode mode, long now)
	{
		List<String> news = new ArrayList<>();
		if (data == null || data.feed == null)
		{
			return news;
		}
		long top = lastId;
		for (PanelData.Line line : data.feed)
		{
			if (line == null)
			{
				continue;
			}
			top = Math.max(top, line.id);
			if (lastId < 0 || line.id <= lastId || mode == FireworksMode.OFF || !"pulse".equals(line.kind)
				|| line.who == null || line.who.equalsIgnoreCase(data.rsn))
			{
				continue;
			}
			for (String text : events(line, mode))
			{
				Long when = celebrated.get(text);
				if (when != null && now - when < REMEMBER)
				{
					continue;
				}
				celebrated.put(text, now);
				news.add(text);
			}
		}
		lastId = Math.max(top, 0);
		celebrated.values().removeIf(when -> now - when >= REMEMBER);
		return news;
	}

	/** Sets news waiting for the next burst; none while Fireworks is Off. Returns what now waits from this call, the
	 * lines the chat line may show. */
	synchronized List<String> queue(List<String> news, FireworksMode mode, long now)
	{
		List<String> set = new ArrayList<>();
		if (news == null || mode == FireworksMode.OFF)
		{
			return set;
		}
		for (String text : news)
		{
			if (text != null)
			{
				waiting.add(text);
				waitingAt.add(new long[]{now});
				set.add(text);
			}
		}
		return set;
	}

	/** Forgets where the Feed stood and what waits: after a stop, a new link or Connect switched, the next read is a
	 * baseline again, so nothing from while it was away is replayed. What was celebrated in the last half hour is kept,
	 * so a reposted line still doesn't fire twice. */
	synchronized void reset()
	{
		lastId = -1;
		waiting.clear();
		waitingAt.clear();
	}

	private static List<String> events(PanelData.Line line, FireworksMode mode)
	{
		List<String> out = new ArrayList<>();
		if (line.levels != null)
		{
			for (PanelData.Level l : line.levels)
			{
				if (l != null && l.skill != null && (l.max || mode == FireworksMode.ALL))
				{
					out.add(line.who + " reached " + l.skill + " " + l.to + "!");
				}
			}
		}
		if (line.drops != null)
		{
			for (PanelData.Drop d : line.drops)
			{
				if (d != null)
				{
					out.add(line.who + " got " + article(d.name) + "!");
				}
			}
		}
		if (line.goals != null)
		{
			for (String g : line.goals)
			{
				if (g != null && !g.isEmpty())
				{
					out.add(line.who + " finished " + g + "!");
				}
			}
		}
		return out;
	}

	private static String article(String name)
	{
		if (name == null || name.isEmpty())
		{
			return "a big drop";
		}
		return ("AEIOUaeiou".indexOf(name.charAt(0)) >= 0 ? "an " : "a ") + name;
	}

	/** How long until a burst may show again, in milliseconds: 0 when one could show now. */
	synchronized long nextBurstIn(long now)
	{
		return Math.max(0, lastShown + GAP - now);
	}

	/** The burst to show now, or null: what waits, merged into one line, once the last burst has left the screen. Off
	 * drops it. */
	synchronized String due(FireworksMode mode, long now, boolean busy)
	{
		if (mode == FireworksMode.OFF)
		{
			waiting.clear();
			waitingAt.clear();
			return null;
		}
		Iterator<long[]> at = waitingAt.iterator();
		Iterator<String> text = waiting.iterator();
		while (at.hasNext())
		{
			text.next();
			if (now - at.next()[0] > LAPSE)
			{
				at.remove();
				text.remove();
			}
		}
		if (waiting.isEmpty() || busy || nextBurstIn(now) > 0)
		{
			return null;
		}
		String first = waiting.get(0);
		String out = waiting.size() == 1 ? first : first + " (+" + (waiting.size() - 1) + " more)";
		waiting.clear();
		waitingAt.clear();
		lastShown = now;
		return out;
	}
}
