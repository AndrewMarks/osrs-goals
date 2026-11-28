package com.osrsgoals;

import java.util.EnumMap;
import java.util.Map;
import net.runelite.api.Skill;

/** Level-ups: nothing until the warm-up after login takes each skill's level; then a rise is news, once. */
final class LevelWatch
{
	private final Map<Skill, Integer> base = new EnumMap<>(Skill.class);
	private boolean ready;

	synchronized void reset()
	{
		base.clear();
		ready = false;
	}

	synchronized void warm(Map<Skill, Integer> levels)
	{
		base.clear();
		base.putAll(levels);
		ready = true;
	}

	synchronized boolean ready()
	{
		return ready;
	}

	/** The new level when this is a level-up worth sending, else null. */
	synchronized Integer changed(Skill skill, int level)
	{
		if (!ready)
		{
			return null;
		}
		Integer was = base.put(skill, level);
		return was != null && level > was ? level : null;
	}
}
