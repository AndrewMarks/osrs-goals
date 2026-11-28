package com.osrsgoals;

import com.google.gson.annotations.SerializedName;
import java.time.Duration;
import java.time.Instant;
import java.time.format.DateTimeParseException;
import java.util.List;
import java.util.Locale;
import java.util.regex.Pattern;

/** What the app sends the plugin: the player's own next steps and the latest Feed lines. Read only. */
class PanelData
{
	String rsn;
	String at;
	List<Step> next;
	List<Line> feed;

	static class Step
	{
		@SerializedName("goal_id")
		String goalId;                                    // stable across renames (a number or text from the app)
		String goal;
		String step;
		String detail;
		Bar bar;
		String icon;                                      // a wiki file name, e.g. Cooking_icon.png
		String skill;                                     // on level steps: RuneLite's skill name
		Integer target;                                   // on level steps: the level to reach
		Method method;                                    // on level steps, when the board has one: the training unit
		String kind;                                      // skill, quest, diary, item, boss, activity, qp, currency, ...
		List<Use> materials;                              // what the step needs in all, when its goal lists it
		List<Step> open;                                  // the steps the player could do now, this one first (same fields)
		Boolean starred;                                  // among the first three unfinished goals of the player's own order
		List<Method> methods;                             // on level steps: the training stages to the target, in order

		/** Which goal this is, for the focus: its id, or its name from an app that doesn't send ids. */
		String key()
		{
			return goalId != null && !goalId.isEmpty() ? "id:" + goalId : "name:" + (goal == null ? "" : goal);
		}
	}

	/** The step a goal shows: the one the player picked among its open steps, with the goal's name and key; else its own. */
	static Step shown(Step item, String picked)
	{
		if (item == null || picked == null || item.open == null || picked.equals(item.step))
		{
			return item;
		}
		for (Step o : item.open)
		{
			if (o != null && picked.equals(o.step))
			{
				Step s = new Step();
				s.goalId = item.goalId;
				s.goal = item.goal;
				s.open = item.open;
				s.step = o.step;
				s.detail = o.detail;
				s.bar = o.bar;
				s.icon = o.icon;
				s.skill = o.skill;
				s.target = o.target;
				s.method = o.method;
				s.kind = o.kind;
				s.materials = o.materials;
				s.methods = o.methods;                    // a picked level step keeps its training stages
				return s;
			}
		}
		return item;                                      // done since: the app's current step
	}

	/** The goals at the top of the player's board: the ones the app starred, in order; without stars (an older app), the first
	 * three. */
	static List<Step> top(PanelData data)
	{
		List<Step> out = new java.util.ArrayList<>();
		if (data == null || data.next == null)
		{
			return out;
		}
		boolean stars = data.next.stream().anyMatch(s -> s != null && s.starred != null);
		for (Step s : data.next)
		{
			if (s != null && (stars ? Boolean.TRUE.equals(s.starred) : out.size() < 3))
			{
				out.add(s);
			}
		}
		return out;
	}

	/** The goal on screen: the focus setting's goal; when it's empty or that goal left the board, the first starred
	 * (else the first) goal; "none" means nothing. */
	static String focusKey(String setting, PanelData data)
	{
		if (data == null || data.next == null || "none".equals(setting))
		{
			return null;
		}
		if (setting != null && !setting.isEmpty())
		{
			for (Step s : data.next)
			{
				if (s != null && setting.equals(s.key()))
				{
					return setting;
				}
			}
		}
		List<Step> top = top(data);
		Step first = !top.isEmpty() ? top.get(0) : data.next.stream().filter(java.util.Objects::nonNull).findFirst().orElse(null);
		return first == null ? null : first.key();
	}

	/** How far along a step is, in a few characters for a one-line row: "53 to 70", "117 / 150", "0 / 3.2m", "Not
	 * started"; empty when there's nothing short to say. */
	static String progress(Step s)
	{
		if (s == null)
		{
			return "";
		}
		if (s.bar != null && s.bar.max > 0)
		{
			return s.bar.level ? (long) s.bar.value + " to " + (long) s.bar.max : shortNumber((long) s.bar.value) + " / " + shortNumber((long) s.bar.max);
		}
		return s.detail != null && s.detail.length() <= 14 ? s.detail : "";
	}

	private static String shortNumber(long n)
	{
		if (n >= 1_000_000)
		{
			String m = String.format(java.util.Locale.US, "%.1f", n / 1_000_000.0);
			return (m.endsWith(".0") ? m.substring(0, m.length() - 2) : m) + "m";
		}
		if (n >= 100_000)
		{
			return n / 1000 + "k";
		}
		return String.format(java.util.Locale.US, "%,d", n);
	}

	/** Where the picked step is among the goal's open steps; 0 (its own) when it isn't there. */
	static int index(Step item, String picked)
	{
		if (item == null || item.open == null || picked == null)
		{
			return 0;
		}
		for (int i = 0; i < item.open.size(); i++)
		{
			if (item.open.get(i) != null && picked.equals(item.open.get(i).step))
			{
				return i;
			}
		}
		return 0;
	}

	/** The training unit the board uses for a level step: "swordfish", 140 XP each. */
	static class Method
	{
		String name;
		double xp;                                        // can be fractional: yew logs give 202.5
		List<Use> uses;                                   // what one action uses up; empty or missing for gathering
		Integer to;                                       // in methods: the level this stage ends at (the last: the target)
	}

	/** An item and how many: per action in a method's uses, in all in a step's materials. */
	static class Use
	{
		Integer id;                                       // the unnoted item id; null when the wiki doesn't know it
		String name;
		double qty;                                       // can be fractional: 0.2 of a thread per d'hide body
	}

	static class Bar
	{
		int value;
		int max;
		String text;
		double fill;
		boolean level;

		/** The bar's ends, like RuneLite's XP Tracker: where you are on the left, where you're going on the right. */
		String left()
		{
			return level ? "Lvl. " + value : String.format(Locale.US, "%,d", value);
		}

		String right()
		{
			return level ? "Lvl. " + max : String.format(Locale.US, "%,d", max);
		}

		/** How full, out of 1000: a level step fills by XP, as the app's own bars do. */
		int permille()
		{
			return (int) Math.round(Math.max(0, Math.min(1, fill)) * 1000);
		}
	}

	static class Line
	{
		long id;
		String at;
		String kind;
		String who;
		boolean claude;
		String text;
		@SerializedName("reply_to")
		Long replyTo;
		List<Level> levels;
		List<Drop> drops;
		List<String> goals;
	}

	static class Level
	{
		String skill;
		int to;
		boolean max;
	}

	static class Drop
	{
		String name;
		Long value;
	}

	static final String BASE = "https://osrs-in.burribo.com/panel/";
	private static final Pattern KEY = Pattern.compile("[A-Za-z0-9_-]{3,64}");

	/** How long ago, the way the app's Feed says it: now, 25m, 10h, 3d. */
	static String ago(String at, Instant now)
	{
		if (at == null)
		{
			return "";
		}
		try
		{
			long minutes = Duration.between(Instant.parse(at), now).toMinutes();
			if (minutes < 1)
			{
				return "now";
			}
			if (minutes < 60)
			{
				return minutes + "m";
			}
			if (minutes < 24 * 60)
			{
				return minutes / 60 + "h";
			}
			return minutes / (24 * 60) + "d";
		}
		catch (DateTimeParseException e)
		{
			return "";
		}
	}

	/** A line short enough for two rows of the panel, cut at a word; the whole line opens on a click. */
	static String clamp(String text, int most)
	{
		String s = text == null ? "" : text.trim();
		if (s.length() <= most)
		{
			return s;
		}
		int cut = s.lastIndexOf(' ', most);
		String kept = (cut > most / 2 ? s.substring(0, cut) : s.substring(0, most)).replaceAll("[\\s,.;:—-]+$", "");
		return kept + "…";
	}

	/** Whether two display names are the same account, as the app judges it: case, and a space, no-break space, hyphen
	 * or underscore, are all the same. */
	static boolean sameAccount(String a, String b)
	{
		return a != null && b != null && account(a).equals(account(b));
	}

	private static String account(String name)
	{
		return name.replaceAll("[\\s\\u00A0_-]+", " ").trim().toLowerCase(Locale.ROOT);
	}

	/** The pasted link, only when it is our own panel address: the plugin never asks anywhere else. */
	static String link(String typed)
	{
		String s = typed == null ? "" : typed.trim();
		if (!s.startsWith(BASE) || !KEY.matcher(s.substring(BASE.length())).matches())
		{
			return null;
		}
		return s;
	}
}
