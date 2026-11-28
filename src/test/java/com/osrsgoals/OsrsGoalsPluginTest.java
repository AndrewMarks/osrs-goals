package com.osrsgoals;

import net.runelite.client.RuneLite;
import net.runelite.client.externalplugins.ExternalPluginManager;

public class OsrsGoalsPluginTest
{
	public static void main(String[] args) throws Exception
	{
		ExternalPluginManager.loadBuiltin(OsrsGoalsPlugin.class, OsrsGoalsTestBurst.class);
		RuneLite.main(args);
	}
}
