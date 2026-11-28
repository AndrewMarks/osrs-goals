package com.osrsgoals;

import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;

/** Diary tiers: nothing until the warm-up takes every tier's state; then a tier becoming complete is news, once. */
final class DiaryWatch
{
	private final Map<Integer, AccountBody.Diary> byVarbit = new HashMap<>();
	private final Set<AccountBody.Diary> done = new HashSet<>();
	private boolean ready;

	DiaryWatch()
	{
		for (AccountBody.Diary d : AccountBody.DIARIES)
		{
			byVarbit.put(d.varbit, d);
		}
	}

	synchronized void reset()
	{
		done.clear();
		ready = false;
	}

	synchronized void warm(Map<AccountBody.Diary, Integer> values)
	{
		done.clear();
		values.forEach((d, v) ->
		{
			if (v != null && AccountBody.diaryComplete(d.karamja, v))
			{
				done.add(d);
			}
		});
		ready = true;
	}

	/** The tier this variable completes, when it's newly complete, else null. */
	synchronized AccountBody.Diary changed(int varbit, int value)
	{
		AccountBody.Diary d = byVarbit.get(varbit);
		if (!ready || d == null)
		{
			return null;
		}
		if (!AccountBody.diaryComplete(d.karamja, value))
		{
			done.remove(d);
			return null;
		}
		return done.add(d) ? d : null;
	}
}
