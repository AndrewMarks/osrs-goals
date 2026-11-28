package com.osrsgoals;

import java.util.Set;
import net.runelite.api.gameval.NpcID;
import net.runelite.http.api.loottracker.LootRecordType;

/** Which of RuneLite's loot events a drop is taken from, so each drop counts once and nothing about another player is
 * ever taken. Follows Dink's routing (BSD-2): newer NPCs, Yama and Hespori come only through the server's own loot list;
 * a few bosses only through the loot tracker; chests, events and pickpockets through the loot tracker; never a player. */
final class LootRoute
{
	static final int SERVER_LOOT_FROM = 15000;
	private static final Set<Integer> SERVER_LOOT_IDS = Set.of(NpcID.YAMA, NpcID.HESPORI);
	private static final Set<String> TRACKER_ONLY = Set.of("The Whisperer", "Araxxor", "Branda the Fire Queen",
		"Eldric the Ice King", "Crystalline Hunllef", "Corrupted Hunllef");

	private LootRoute()
	{
	}

	static boolean fromServerLoot(int npcId, String name)
	{
		return serverOnly(npcId) || name != null && name.startsWith("Hallowed Sepulchre");
	}

	static boolean fromNpcLoot(int npcId)
	{
		return !serverOnly(npcId);
	}

	/** The loot tracker's event: chests, events and pickpockets, and the few bosses only it reports. Never PLAYER: that
	 * one carries the name of the player killed. */
	static boolean fromLootReceived(LootRecordType type, String name)
	{
		return type == LootRecordType.EVENT || type == LootRecordType.PICKPOCKET
			|| type == LootRecordType.NPC && TRACKER_ONLY.contains(name);
	}

	private static boolean serverOnly(int npcId)
	{
		return npcId >= SERVER_LOOT_FROM || SERVER_LOOT_IDS.contains(npcId);
	}
}
