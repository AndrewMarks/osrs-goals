package com.osrsgoals;

import java.util.ArrayList;
import java.util.EnumMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import net.runelite.api.Skill;

/** What the focus strip shows for the goal the player picked: a skill step fills from the live XP in the game, any
 * other step from the app's own bar. Nothing here reads or sends anything. */
final class FocusView
{
	final String goal;
	final String step;
	final String left;
	final String right;
	final String center;
	final int permille;
	final Skill skill;
	final String actions;                                   // the line under a skill's bar: "4,272 raw swordfish to cook"
	final List<Need> needs;                                 // what the step uses or needs, against what the player holds
	final boolean bankSeen;                                 // whether the counts include a bank (else the inventory only)

	/** One item a step needs, against what the player holds; have is -1 when the item can't be counted. */
	static final class Need
	{
		final String name;
		final Integer id;
		final int have;
		final int need;

		Need(String name, Integer id, int have, int need)
		{
			this.name = name;
			this.id = id;
			this.have = have;
			this.need = need;
		}
	}

	private static final Map<Skill, String> VERBS = new EnumMap<>(Skill.class);

	static
	{
		VERBS.put(Skill.COOKING, "cook");
		VERBS.put(Skill.HERBLORE, "make");
		VERBS.put(Skill.PRAYER, "offer");
		VERBS.put(Skill.FLETCHING, "fletch");
		VERBS.put(Skill.SMITHING, "smith");
		VERBS.put(Skill.CRAFTING, "craft");
		VERBS.put(Skill.CONSTRUCTION, "build");
		VERBS.put(Skill.FIREMAKING, "burn");
		VERBS.put(Skill.MAGIC, "cast");
		VERBS.put(Skill.RUNECRAFT, "craft");
	}

	private FocusView(String goal, String step, String left, String right, String center, int permille, Skill skill,
		String actions, List<Need> needs, boolean bankSeen)
	{
		this.actions = actions;
		this.needs = needs;
		this.bankSeen = bankSeen;
		this.goal = goal;
		this.step = step;
		this.left = left;
		this.right = right;
		this.center = center;
		this.permille = permille;
		this.skill = skill;
	}

	/** The strip for the step whose goal has this key, or null when there's no focus or the goal isn't in the reply. */
	static FocusView of(PanelData data, String key, Map<Skill, Integer> liveXp)
	{
		return of(data, key, liveXp, new Holdings());
	}

	/** As above, counting what the step needs against what the player holds. */
	static FocusView of(PanelData data, String key, Map<Skill, Integer> liveXp, Holdings holdings)
	{
		return of(data, key, liveXp, holdings, Map.of());
	}

	/** As above, for the step the player picked on that goal (picks by goal key; the app's step when none). */
	static FocusView of(PanelData data, String key, Map<Skill, Integer> liveXp, Holdings holdings, Map<String, String> picks)
	{
		if (data == null || data.next == null || key == null || key.isEmpty())
		{
			return null;
		}
		for (PanelData.Step s : data.next)
		{
			if (s != null && key.equals(s.key()))
			{
				return ofStep(PanelData.shown(s, picks == null ? null : picks.get(key)), liveXp, holdings);
			}
		}
		return null;
	}

	/** What a step shows: its bar (from live XP for a skill step, else the app's), the actions left, and what it uses or
	 * needs against what the player holds. */
	static FocusView ofStep(PanelData.Step s, Map<Skill, Integer> liveXp, Holdings holdings)
	{
		String goal = s.goal == null ? "" : s.goal;
		String step = s.step == null ? "" : s.step;
		Skill skill = skill(s.skill);
		boolean levelStep = skill != null && s.target != null && s.target > 1 && s.target <= 126;
		Integer live = skill == null || liveXp == null ? null : liveXp.get(skill);
		Integer xp = live;
		if (xp == null && levelStep && s.bar != null && s.bar.level)
		{
			xp = (int) Math.round(Math.max(0, Math.min(1, s.bar.fill)) * xpForLevel(s.target));   // logged out: the app's bar
		}
		List<Need> needs = new ArrayList<>();
		boolean seen = holdings != null && holdings.bankSeen();
		if (levelStep && xp != null)
		{
			int goalXp = xpForLevel(s.target);
			int permille = (int) Math.round(Math.min(1.0, Math.max(0, xp) / (double) goalXp) * 1000);
			boolean method = s.method != null && s.method.xp > 0 && s.method.name != null && !s.method.name.isEmpty();
			long left = xp >= goalXp ? 0 : method ? (long) Math.ceil((goalXp - xp) / s.method.xp) : goalXp - xp;
			String center;
			String actions;
			List<Need> stageNeeds = new ArrayList<>();
			List<String> parts = xp >= goalXp ? List.of() : stages(s, xp, stageNeeds, holdings);   // "79 teak logs", ...
			if (xp >= goalXp)
			{
				center = "Done";
				actions = "Done";
			}
			else if (!parts.isEmpty())
			{
				center = parts.get(0);                            // the strip: the stage you're in
				actions = String.join(", then ", parts) + " to " + VERBS.getOrDefault(skill, "go");
				needs.addAll(stageNeeds);
			}
			else if (s.methods != null && !s.methods.isEmpty())
			{
				center = number(goalXp - xp) + " XP to go";          // past every stage the app counted
				actions = center;
			}
			else if (method)
			{
				center = number(unitsFor(s.method, left)) + " " + inSentence(s.method.name);
				actions = center + " to " + VERBS.getOrDefault(skill, "go");
				addUses(needs, s.method.uses, left, holdings);
			}
			else
			{
				center = number(left) + " XP to go";
				actions = center;
			}
			addMaterials(needs, s.materials, holdings);
			if (live != null)
			{
				return new FocusView(goal, step, "Lvl. " + levelFor(xp), "Lvl. " + s.target, center, permille, skill,
					actions, needs, seen);
			}
			if (s.bar != null && s.bar.max > 0)
			{
				return new FocusView(goal, step, s.bar.left(), s.bar.right(), s.bar.text == null ? "" : s.bar.text,
					s.bar.permille(), skill, actions, needs, seen);
			}
		}
		addMaterials(needs, s.materials, holdings);
		if (s.bar != null && s.bar.max > 0)
		{
			return new FocusView(goal, step, s.bar.left(), s.bar.right(), s.bar.text == null ? "" : s.bar.text,
				s.bar.permille(), skill, "", needs, seen);
		}
		return new FocusView(goal, step, "", "", s.detail == null ? "" : s.detail, 0, skill, "", needs, seen);
	}

	/** How many of the method's unit the actions left take: when the unit is the first thing an action uses up and an
	 * action takes several (3 leather a d'hide body), it's that many times the actions. */
	private static long unitsFor(PanelData.Method m, long actions)
	{
		if (m.uses != null && !m.uses.isEmpty() && m.uses.get(0) != null && m.uses.get(0).qty > 0
			&& m.name.equalsIgnoreCase(m.uses.get(0).name))
		{
			return (long) Math.ceil(m.uses.get(0).qty * actions - 1e-9);
		}
		return actions;
	}

	/** The training stages still ahead of this XP, each as "79 teak logs", their uses added to needs (an item used in
	 * several stages one row, added up); empty when the step has no stages or the XP is past them all. */
	private static List<String> stages(PanelData.Step s, int xp, List<Need> needs, Holdings holdings)
	{
		List<String> parts = new ArrayList<>();
		if (s.methods == null || s.target == null)
		{
			return parts;
		}
		long at = xp;
		for (int i = 0; i < s.methods.size(); i++)
		{
			PanelData.Method m = s.methods.get(i);
			boolean lastStage = i == s.methods.size() - 1;
			if (m == null || m.xp <= 0 || m.name == null || m.name.isEmpty() || m.to == null && !lastStage)
			{
				continue;                                     // only the last stage may end where the goal does
			}
			int end = xpForLevel(Math.min(m.to == null ? s.target : m.to, s.target));
			if (at >= end)
			{
				continue;                                     // a stage already passed
			}
			long acts = (long) Math.ceil((end - at) / m.xp);
			parts.add(number(unitsFor(m, acts)) + " " + inSentence(m.name));
			addUses(needs, m.uses, acts, holdings);
			at = end;
		}
		return parts;
	}

	private static void addUses(List<Need> out, List<PanelData.Use> uses, long actions, Holdings holdings)
	{
		if (uses == null)
		{
			return;
		}
		for (PanelData.Use u : uses)
		{
			if (u != null && u.qty > 0 && actions > 0)
			{
				int more = (int) Math.ceil(u.qty * actions - 1e-9);
				int i = indexOf(out, u);
				if (i >= 0)
				{
					Need n = out.get(i);                          // the same item in another stage: one row, added up
					out.set(i, new Need(n.name, n.id, n.have, n.need + more));
				}
				else
				{
					out.add(need(u, more, holdings));
				}
			}
		}
	}

	/** The row for this item: by id, or for an item with no id (it can't be counted), by the same name. */
	private static int indexOf(List<Need> needs, PanelData.Use u)
	{
		for (int i = 0; i < needs.size(); i++)
		{
			Need n = needs.get(i);
			if (u.id != null ? u.id.equals(n.id) : n.id == null && u.name != null && u.name.equalsIgnoreCase(n.name))
			{
				return i;
			}
		}
		return -1;
	}

	private static void addMaterials(List<Need> out, List<PanelData.Use> materials, Holdings holdings)
	{
		if (materials == null)
		{
			return;
		}
		for (PanelData.Use m : materials)
		{
			if (m != null && m.qty > 0)
			{
				out.add(need(m, (int) Math.ceil(m.qty - 1e-9), holdings));
			}
		}
	}

	private static Need need(PanelData.Use u, int need, Holdings holdings)
	{
		int have = u.id == null || holdings == null ? -1 : holdings.count(u.id);
		return new Need(u.name == null ? "" : u.name, u.id, have, need);
	}

	private static final int[] TABLE = new int[127];       // levels 1 to 126, worked out once

	static
	{
		long points = 0;
		for (int level = 1; level < TABLE.length; level++)
		{
			TABLE[level] = (int) (points / 4);
			points += (long) Math.floor(level + 300 * Math.pow(2, level / 7.0));
		}
	}

	/** The game's experience table: the XP at which a level is reached. */
	static int xpForLevel(int level)
	{
		return TABLE[Math.max(1, Math.min(126, level))];
	}

	private static int levelFor(int xp)
	{
		int level = 1;
		while (level < 99 && xpForLevel(level + 1) <= xp)
		{
			level++;
		}
		return level;
	}

	private static Skill skill(String name)
	{
		if (name == null || name.isEmpty())
		{
			return null;
		}
		try
		{
			return Skill.valueOf(name.trim().toUpperCase(Locale.ROOT));
		}
		catch (IllegalArgumentException e)
		{
			return null;
		}
	}

	/** "Raw swordfish" reads "raw swordfish" after a number; a first word with capitals inside (GotR) stays. */
	private static String inSentence(String name)
	{
		String first = name.split(" ", 2)[0];
		if (first.length() > 1 && first.substring(1).equals(first.substring(1).toLowerCase(Locale.ROOT)))
		{
			return Character.toLowerCase(name.charAt(0)) + name.substring(1);
		}
		return name;
	}

	private static String number(long n)
	{
		return String.format(Locale.US, "%,d", n);
	}
}
