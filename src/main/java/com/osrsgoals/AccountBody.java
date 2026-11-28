package com.osrsgoals;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import net.runelite.api.gameval.VarPlayerID;
import net.runelite.api.gameval.VarbitID;

/** The account send's body from the game's own values: pure, so every rule is tested without a client. */
final class AccountBody
{
	/** One achievement diary tier and the game value that says it's done. */
	static final class Diary
	{
		final String area;
		final String tier;
		final int varbit;
		final boolean karamja;                              // Karamja's easy to hard read 0 not started, 1 started, 2 done

		Diary(String area, String tier, int varbit, boolean karamja)
		{
			this.area = area;
			this.tier = tier;
			this.varbit = varbit;
			this.karamja = karamja;
		}
	}

	/** Every diary tier, with the area names the app already reads from Dink. */
	static final List<Diary> DIARIES = List.of(
		new Diary("Ardougne", "easy", VarbitID.ARDOUGNE_DIARY_EASY_COMPLETE, false),
		new Diary("Ardougne", "medium", VarbitID.ARDOUGNE_DIARY_MEDIUM_COMPLETE, false),
		new Diary("Ardougne", "hard", VarbitID.ARDOUGNE_DIARY_HARD_COMPLETE, false),
		new Diary("Ardougne", "elite", VarbitID.ARDOUGNE_DIARY_ELITE_COMPLETE, false),
		new Diary("Desert", "easy", VarbitID.DESERT_DIARY_EASY_COMPLETE, false),
		new Diary("Desert", "medium", VarbitID.DESERT_DIARY_MEDIUM_COMPLETE, false),
		new Diary("Desert", "hard", VarbitID.DESERT_DIARY_HARD_COMPLETE, false),
		new Diary("Desert", "elite", VarbitID.DESERT_DIARY_ELITE_COMPLETE, false),
		new Diary("Falador", "easy", VarbitID.FALADOR_DIARY_EASY_COMPLETE, false),
		new Diary("Falador", "medium", VarbitID.FALADOR_DIARY_MEDIUM_COMPLETE, false),
		new Diary("Falador", "hard", VarbitID.FALADOR_DIARY_HARD_COMPLETE, false),
		new Diary("Falador", "elite", VarbitID.FALADOR_DIARY_ELITE_COMPLETE, false),
		new Diary("Fremennik", "easy", VarbitID.FREMENNIK_DIARY_EASY_COMPLETE, false),
		new Diary("Fremennik", "medium", VarbitID.FREMENNIK_DIARY_MEDIUM_COMPLETE, false),
		new Diary("Fremennik", "hard", VarbitID.FREMENNIK_DIARY_HARD_COMPLETE, false),
		new Diary("Fremennik", "elite", VarbitID.FREMENNIK_DIARY_ELITE_COMPLETE, false),
		new Diary("Kandarin", "easy", VarbitID.KANDARIN_DIARY_EASY_COMPLETE, false),
		new Diary("Kandarin", "medium", VarbitID.KANDARIN_DIARY_MEDIUM_COMPLETE, false),
		new Diary("Kandarin", "hard", VarbitID.KANDARIN_DIARY_HARD_COMPLETE, false),
		new Diary("Kandarin", "elite", VarbitID.KANDARIN_DIARY_ELITE_COMPLETE, false),
		new Diary("Karamja", "easy", VarbitID.ATJUN_EASY_DONE, true),
		new Diary("Karamja", "medium", VarbitID.ATJUN_MED_DONE, true),
		new Diary("Karamja", "hard", VarbitID.ATJUN_HARD_DONE, true),
		new Diary("Karamja", "elite", VarbitID.KARAMJA_DIARY_ELITE_COMPLETE, false),
		new Diary("Kourend & Kebos", "easy", VarbitID.KOUREND_DIARY_EASY_COMPLETE, false),
		new Diary("Kourend & Kebos", "medium", VarbitID.KOUREND_DIARY_MEDIUM_COMPLETE, false),
		new Diary("Kourend & Kebos", "hard", VarbitID.KOUREND_DIARY_HARD_COMPLETE, false),
		new Diary("Kourend & Kebos", "elite", VarbitID.KOUREND_DIARY_ELITE_COMPLETE, false),
		new Diary("Lumbridge & Draynor", "easy", VarbitID.LUMBRIDGE_DIARY_EASY_COMPLETE, false),
		new Diary("Lumbridge & Draynor", "medium", VarbitID.LUMBRIDGE_DIARY_MEDIUM_COMPLETE, false),
		new Diary("Lumbridge & Draynor", "hard", VarbitID.LUMBRIDGE_DIARY_HARD_COMPLETE, false),
		new Diary("Lumbridge & Draynor", "elite", VarbitID.LUMBRIDGE_DIARY_ELITE_COMPLETE, false),
		new Diary("Morytania", "easy", VarbitID.MORYTANIA_DIARY_EASY_COMPLETE, false),
		new Diary("Morytania", "medium", VarbitID.MORYTANIA_DIARY_MEDIUM_COMPLETE, false),
		new Diary("Morytania", "hard", VarbitID.MORYTANIA_DIARY_HARD_COMPLETE, false),
		new Diary("Morytania", "elite", VarbitID.MORYTANIA_DIARY_ELITE_COMPLETE, false),
		new Diary("Varrock", "easy", VarbitID.VARROCK_DIARY_EASY_COMPLETE, false),
		new Diary("Varrock", "medium", VarbitID.VARROCK_DIARY_MEDIUM_COMPLETE, false),
		new Diary("Varrock", "hard", VarbitID.VARROCK_DIARY_HARD_COMPLETE, false),
		new Diary("Varrock", "elite", VarbitID.VARROCK_DIARY_ELITE_COMPLETE, false),
		new Diary("Western Provinces", "easy", VarbitID.WESTERN_DIARY_EASY_COMPLETE, false),
		new Diary("Western Provinces", "medium", VarbitID.WESTERN_DIARY_MEDIUM_COMPLETE, false),
		new Diary("Western Provinces", "hard", VarbitID.WESTERN_DIARY_HARD_COMPLETE, false),
		new Diary("Western Provinces", "elite", VarbitID.WESTERN_DIARY_ELITE_COMPLETE, false),
		new Diary("Wilderness", "easy", VarbitID.WILDERNESS_DIARY_EASY_COMPLETE, false),
		new Diary("Wilderness", "medium", VarbitID.WILDERNESS_DIARY_MEDIUM_COMPLETE, false),
		new Diary("Wilderness", "hard", VarbitID.WILDERNESS_DIARY_HARD_COMPLETE, false),
		new Diary("Wilderness", "elite", VarbitID.WILDERNESS_DIARY_ELITE_COMPLETE, false)
	);

	/** The 21 variables holding combat achievement tasks as bits, in order (their numbers aren't consecutive). */
	static final int[] CA_VARPS = {VarPlayerID.CA_TASK_COMPLETED_0, VarPlayerID.CA_TASK_COMPLETED_1, VarPlayerID.CA_TASK_COMPLETED_2, VarPlayerID.CA_TASK_COMPLETED_3, VarPlayerID.CA_TASK_COMPLETED_4, VarPlayerID.CA_TASK_COMPLETED_5, VarPlayerID.CA_TASK_COMPLETED_6, VarPlayerID.CA_TASK_COMPLETED_7, VarPlayerID.CA_TASK_COMPLETED_8, VarPlayerID.CA_TASK_COMPLETED_9, VarPlayerID.CA_TASK_COMPLETED_10, VarPlayerID.CA_TASK_COMPLETED_11, VarPlayerID.CA_TASK_COMPLETED_12, VarPlayerID.CA_TASK_COMPLETED_13, VarPlayerID.CA_TASK_COMPLETED_14, VarPlayerID.CA_TASK_COMPLETED_15, VarPlayerID.CA_TASK_COMPLETED_16, VarPlayerID.CA_TASK_COMPLETED_17, VarPlayerID.CA_TASK_COMPLETED_18, VarPlayerID.CA_TASK_COMPLETED_19, VarPlayerID.CA_TASK_COMPLETED_20};

	private AccountBody()
	{
	}

	/** Which combat achievement tasks are done: task id = 32 x the variable's place + the bit. */
	static List<Integer> caDone(int[] varps)
	{
		List<Integer> done = new ArrayList<>();
		for (int i = 0; i < varps.length; i++)
		{
			for (int bit = 0; bit < 32; bit++)
			{
				if ((varps[i] & (1 << bit)) != 0)
				{
					done.add(i * 32 + bit);
				}
			}
		}
		return done;
	}

	static boolean diaryComplete(boolean karamja, int value)
	{
		return karamja ? value > 1 : value > 0;
	}

	/** {area: {tier: {complete}}}; the tiers' task counts are left out, and the app keeps what it has for them. */
	static Map<String, Map<String, Map<String, Object>>> diaries(Map<Diary, Integer> values)
	{
		Map<String, Map<String, Map<String, Object>>> out = new LinkedHashMap<>();
		for (Diary d : DIARIES)
		{
			Integer v = values.get(d);
			if (v != null)
			{
				out.computeIfAbsent(d.area, a -> new LinkedHashMap<>()).put(d.tier, Map.of("complete", diaryComplete(d.karamja, v)));
			}
		}
		return out;
	}

	/** The collection log count, only when the game has sent a total (it may not have yet). */
	static Map<String, Object> logCount(int obtained, int total)
	{
		return total > 0 ? Map.of("obtained", obtained, "total", total) : null;
	}

	/** The body: the account's fields (null when its switch is off) and the drops (null when the kills switch is off).
	 * Null when there's nothing to send. */
	static Map<String, Object> body(Map<String, Object> account, List<?> drops)
	{
		Map<String, Object> body = new LinkedHashMap<>();
		if (account != null)
		{
			body.putAll(account);
		}
		if (drops != null && !drops.isEmpty())
		{
			body.put("drops", drops);
		}
		return body.isEmpty() ? null : body;
	}
}
