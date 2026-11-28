package com.osrsgoals;

import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import net.runelite.api.gameval.NpcID;
import net.runelite.http.api.loottracker.LootRecordType;
import org.junit.Test;

public class LootRouteTest
{
	@Test
	public void playersKilledAreNeverTaken()
	{
		assertFalse(LootRoute.fromLootReceived(LootRecordType.PLAYER, "Someone Else"));
	}

	@Test
	public void chestsEventsAndPickpocketsAreTaken()
	{
		assertTrue(LootRoute.fromLootReceived(LootRecordType.EVENT, "Barrows"));
		assertTrue(LootRoute.fromLootReceived(LootRecordType.PICKPOCKET, "Master Farmer"));
	}

	@Test
	public void afewBossesOnlyComeThroughTheLootTracker()
	{
		assertTrue(LootRoute.fromLootReceived(LootRecordType.NPC, "Araxxor"));
		assertTrue(LootRoute.fromLootReceived(LootRecordType.NPC, "Corrupted Hunllef"));
		assertFalse(LootRoute.fromLootReceived(LootRecordType.NPC, "Goblin"));          // that comes through NPC loot
	}

	@Test
	public void newerNpcsComeThroughServerLootAndOnlyThere()
	{
		assertTrue(LootRoute.fromServerLoot(15500, "Something new"));
		assertFalse(LootRoute.fromNpcLoot(15500));
		assertTrue(LootRoute.fromServerLoot(NpcID.YAMA, "Yama"));
		assertFalse(LootRoute.fromNpcLoot(NpcID.YAMA));
		assertTrue(LootRoute.fromServerLoot(100, "Hallowed Sepulchre coffin"));
		assertFalse(LootRoute.fromServerLoot(100, "Goblin"));
		assertTrue(LootRoute.fromNpcLoot(100));
	}
}
