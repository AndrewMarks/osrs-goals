package com.osrsgoals;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.function.Function;
import net.runelite.client.hiscore.HiscoreSkill;
import net.runelite.client.hiscore.HiscoreSkillType;

/** Kill counts and best times by the Hiscores' own names, from what RuneLite's Chat Commands plugin saves per account
 * (group "killcount", "personalbest"; lowercased names without ':'), read only. */
final class Kills
{
	/** Every boss and activity on the Hiscores, in their order. */
	static final List<String> NAMES = new ArrayList<>();

	static
	{
		for (HiscoreSkill s : HiscoreSkill.values())
		{
			if (s.getType() == HiscoreSkillType.BOSS || s.getType() == HiscoreSkillType.ACTIVITY)
			{
				NAMES.add(s.getName());
			}
		}
	}

	/** Hiscores names RuneLite saves under another name altogether. */
	private static final Map<String, String> ALIASES = Map.of("Rifts closed", "guardians of the rift");

	private Kills()
	{
	}

	/** The keys RuneLite may save a Hiscores name under: lowercased without ':', then without a leading "the ", then
	 * without a trailing "s" ("Lunar Chests" is saved as "lunar chest"). */
	static List<String> keys(String name)
	{
		Set<String> out = new LinkedHashSet<>();
		if (ALIASES.containsKey(name))
		{
			out.add(ALIASES.get(name));
		}
		String k = name.toLowerCase(Locale.ROOT).replace(":", "").replaceAll("\\s+", " ").trim();
		out.add(k);
		String bare = k.startsWith("the ") ? k.substring(4) : k;
		out.add(bare);
		for (String s : new ArrayList<>(out))
		{
			if (s.endsWith("s"))
			{
				out.add(s.substring(0, s.length() - 1));
			}
		}
		return new ArrayList<>(out);
	}

	/** {name: {kc, pb_seconds}} for every Hiscores name with a saved count or best time above zero, in the Hiscores'
	 * order; each value read through its keys (the first one saved wins). */
	static Map<String, Map<String, Object>> body(Function<String, Integer> kc, Function<String, Double> pb)
	{
		Map<String, Map<String, Object>> out = new LinkedHashMap<>();
		for (String name : NAMES)
		{
			Integer count = null;
			Double best = null;
			for (String key : keys(name))
			{
				count = count != null ? count : kc.apply(key);
				best = best != null ? best : pb.apply(key);
			}
			Map<String, Object> boss = new LinkedHashMap<>();
			if (count != null && count > 0)
			{
				boss.put("kc", count);
			}
			if (best != null && best > 0)
			{
				boss.put("pb_seconds", best);
			}
			if (!boss.isEmpty())
			{
				out.put(name, boss);
			}
		}
		return out;
	}
}
