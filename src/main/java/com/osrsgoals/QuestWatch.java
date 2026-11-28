package com.osrsgoals;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/** Quests by RuneLite's own names: nothing until the warm-up takes every quest's state; then a quest newly FINISHED is
 * news, once. */
final class QuestWatch
{
	private Map<String, String> states;

	synchronized void reset()
	{
		states = null;
	}

	synchronized void warm(Map<String, String> now)
	{
		states = new HashMap<>(now);
	}

	synchronized List<String> finished(Map<String, String> now)
	{
		List<String> out = new ArrayList<>();
		if (states == null)
		{
			return out;
		}
		now.forEach((name, state) ->
		{
			if ("FINISHED".equals(state) && !"FINISHED".equals(states.get(name)))
			{
				out.add(name);
			}
		});
		states.putAll(now);
		return out;
	}
}
