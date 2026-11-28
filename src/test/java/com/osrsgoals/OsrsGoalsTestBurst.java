package com.osrsgoals;

import java.util.List;
import javax.inject.Inject;
import net.runelite.api.ChatMessageType;
import net.runelite.api.events.CommandExecuted;
import net.runelite.client.chat.ChatMessageManager;
import net.runelite.client.chat.QueuedMessage;
import net.runelite.client.eventbus.Subscribe;
import net.runelite.client.plugins.Plugin;
import net.runelite.client.plugins.PluginDescriptor;
import net.runelite.client.plugins.PluginManager;

/** The test RuneLite only (it lives with the tests, so the Plugin Hub build never has it): typing ::fireworks, or
 * ::fireworks 3, sets made-up friends' news waiting, so a burst can be seen without waiting for a friend to level. It
 * goes through the plugin's own path: Off shows nothing, one burst at a time, never while busy. */
@PluginDescriptor(
	name = "OSRS Goals test burst",
	description = "Test RuneLite only: ::fireworks [1-3] shows a made-up burst",
	developerPlugin = true
)
public class OsrsGoalsTestBurst extends Plugin
{
	static final List<String> NEWS = List.of(
		"Mossy Toad reached Prayer 99!",
		"Iron Pebble got a Twisted bow!",
		"Mossy Toad finished Barrows Gloves!");

	@Inject
	private PluginManager plugins;

	@Inject
	private ChatMessageManager chat;

	@Subscribe
	public void onCommandExecuted(CommandExecuted command)
	{
		if (!"fireworks".equalsIgnoreCase(command.getCommand()))
		{
			return;
		}
		OsrsGoalsPlugin goals = (OsrsGoalsPlugin) plugins.getPlugins().stream()
			.filter(p -> p instanceof OsrsGoalsPlugin && plugins.isPluginActive(p)).findFirst().orElse(null);
		if (goals == null)
		{
			say("Turn on the OSRS Goals plugin first.");
			return;
		}
		if (!goals.announce(NEWS.subList(0, count(command.getArguments()))))
		{
			say("Fireworks is Off in the OSRS Goals settings, so nothing was set.");
			return;
		}
		say(when(goals.nextBurstIn()));
	}

	/** What the command tells the tester: when its burst can show, and what still holds one back. */
	static String when(long wait)
	{
		String first = wait <= 0 ? "Test burst set: it shows now"
			: "Test burst set: it shows in about " + seconds(wait) + ", after the one on screen";
		return first + " (and waits while you're in combat, an instance, a raid or the Wilderness).";
	}

	private static String seconds(long wait)
	{
		long s = Math.max(1, Math.round(wait / 1000.0));
		return s == 1 ? "1 second" : s + " seconds";
	}

	static int count(String[] arguments)
	{
		try
		{
			return arguments.length == 0 ? 1 : Math.max(1, Math.min(NEWS.size(), Integer.parseInt(arguments[0])));
		}
		catch (NumberFormatException e)
		{
			return 1;
		}
	}

	private void say(String text)
	{
		chat.queue(QueuedMessage.builder().type(ChatMessageType.CONSOLE).value(text).build());
	}
}
