package com.osrsgoals;

import net.runelite.client.config.Config;
import net.runelite.client.config.ConfigGroup;
import net.runelite.client.config.ConfigItem;
import net.runelite.client.config.ConfigSection;

@ConfigGroup(OsrsGoalsConfig.GROUP)
public interface OsrsGoalsConfig extends Config
{
	String GROUP = "osrsgoals";

	@ConfigSection(name = "What it sends", description = "Each kind of your own game data the plugin sends to OSRS Goals; turn off any you'd rather not share", position = 2)
	String SENDS = "sends";

	@ConfigSection(name = "In game", description = "Fireworks and chat lines for your friends' news", position = 3)
	String IN_GAME = "inGame";

	@ConfigItem(
		keyName = "connect",
		name = "Connect to OSRS Goals",
		description = "Read your board and the Feed from osrs-in.burribo.com, and send what you choose below. Off, the plugin contacts nothing.",
		warning = "This feature submits your IP address to a 3rd-party server not controlled or verified by RuneLite developers",
		position = 0
	)
	default boolean connect()
	{
		return false;
	}

	@ConfigItem(
		keyName = "link",
		name = "OSRS Goals link",
		description = "The plugin link of the account you're logged in as, from Connect RuneLite on its OSRS Goals board. Paste it while logged in; each account keeps its own",
		secret = true,
		position = 1
	)
	default String link()
	{
		return "";
	}

	@ConfigItem(
		keyName = "fireworks",
		name = "Fireworks",
		section = IN_GAME,
		description = "Friends' news that sets off a short burst at the top of the game view: Milestones are 99s, big drops and finished goals",
		position = 2
	)
	default FireworksMode fireworks()
	{
		return FireworksMode.MILESTONES;
	}

	@ConfigItem(
		keyName = "chatLine",
		name = "Chat line",
		section = IN_GAME,
		description = "Also put the news that sets off fireworks in your game chat (none when Fireworks is Off)",
		position = 3
	)
	default boolean chatLine()
	{
		return true;
	}

	@ConfigItem(keyName = "sendAccount", name = "My levels, quests, diaries and tasks", section = SENDS, position = 10,
		description = "Levels, XP, quests, diaries, combat achievements, slayer task and points, minigame points: at login, hourly and on Update")
	default boolean sendAccount()
	{
		return true;
	}

	@ConfigItem(keyName = "sendBank", name = "My bank and gear", section = SENDS, position = 11,
		description = "Your bank, seed vault and potion storage when you close them; gear, inventory, rune pouch and quiver hourly and on Update")
	default boolean sendBank()
	{
		return true;
	}

	@ConfigItem(keyName = "sendLog", name = "My collection log", section = SENDS, position = 12,
		description = "Every item you've logged, when you press the OSRS Goals button at the top of your collection log")
	default boolean sendLog()
	{
		return true;
	}

	@ConfigItem(keyName = "sendKills", name = "My kills, drops and best times", section = SENDS, position = 13,
		description = "Kill counts and best times as RuneLite's Chat Commands plugin keeps them, and every drop, hourly")
	default boolean sendKills()
	{
		return true;
	}

	@ConfigItem(keyName = "sendNews", name = "My news as it happens", section = SENDS, position = 14,
		description = "Level-ups, drops worth 1m or more, quests, diaries, pets and new log items within seconds, for the Feed and fireworks")
	default boolean sendNews()
	{
		return true;
	}

	@ConfigItem(keyName = "sendMoney", name = "My deaths, trades and GE offers", section = SENDS, position = 15,
		description = "Deaths and what was lost, trades (items only, no names) and Grand Exchange offers, as they happen. Off until you turn it on")
	default boolean sendMoney()
	{
		return false;                                     // starts off: the app shows these to no one yet
	}

	@ConfigItem(
		keyName = "focus",
		name = "Focus goal",
		description = "The goal shown in the strip above the chat (empty: the top of your board; none: hidden); set with the target on a goal in the panel",
		hidden = true
	)
	default String focus()
	{
		return "";
	}

	@ConfigItem(
		keyName = "picks",
		name = "Steps followed",
		description = "Which of each goal's open steps you follow; set with the arrows on a goal in the panel",
		hidden = true
	)
	default String picks()
	{
		return "";
	}
}
