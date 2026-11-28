package com.osrsgoals;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

import com.google.gson.Gson;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import net.runelite.api.EquipmentInventorySlot;
import org.junit.Test;

public class GearBodyTest
{
	@Test
	public void wornUsesTheContractsSlotNames()
	{
		int[] ids = new int[14];
		int[] qtys = new int[14];
		ids[EquipmentInventorySlot.HEAD.getSlotIdx()] = 1163;
		ids[EquipmentInventorySlot.AMULET.getSlotIdx()] = 1712;
		ids[EquipmentInventorySlot.GLOVES.getSlotIdx()] = 7462;
		ids[EquipmentInventorySlot.BOOTS.getSlotIdx()] = 11840;
		ids[EquipmentInventorySlot.AMMO.getSlotIdx()] = 892;
		for (int i = 0; i < 14; i++)
		{
			qtys[i] = ids[i] > 0 ? 1 : 0;
		}
		qtys[EquipmentInventorySlot.AMMO.getSlotIdx()] = 250;
		Map<String, Object> worn = GearBody.worn(ids, qtys);
		assertEquals(Map.of("id", 1163, "qty", 1), worn.get("head"));
		assertEquals(Map.of("id", 1712, "qty", 1), worn.get("neck"));
		assertEquals(Map.of("id", 7462, "qty", 1), worn.get("hands"));
		assertEquals(Map.of("id", 11840, "qty", 1), worn.get("feet"));
		assertEquals(Map.of("id", 892, "qty", 250), worn.get("ammo"));
		assertEquals(5, worn.size());                                          // empty slots left out
	}

	@Test
	public void inventoryIsTwentyEightWithNullsForEmpty()
	{
		List<Map<String, Integer>> inv = GearBody.inventory(new int[]{385, -1, 995}, new int[]{3, 0, 1000});
		assertEquals(28, inv.size());
		assertEquals(Map.of("id", 385, "qty", 3), inv.get(0));
		assertNull(inv.get(1));
		assertEquals(Map.of("id", 995, "qty", 1000), inv.get(2));
		assertNull(inv.get(27));
	}

	@Test
	public void runePouchLeavesOutEmptySlots()
	{
		assertEquals(List.of(Map.of("id", 560, "qty", 900), Map.of("id", 565, "qty", 300)),
			GearBody.runePouch(new int[]{560, 0, 565, 0}, new int[]{900, 0, 300, 0}));
	}

	@Test
	public void anEmptyQuiverAndPouchReplaceWhatTheAppHad()
	{
		assertTrue(GearBody.quiver(0, 0).isEmpty());
		assertTrue(GearBody.quiver(-1, 5).isEmpty());
		assertEquals(Map.of("id", 11212, "qty", 80), GearBody.quiver(11212, 80));
		String json = new Gson().toJson(GearBody.gear(Map.of(), GearBody.inventory(new int[0], new int[0]),
			GearBody.runePouch(new int[0], new int[0]), GearBody.quiver(0, 0)));
		assertTrue(json, json.contains("\"rune_pouch\":[]") && json.contains("\"quiver\":{}") && json.contains("\"worn\":{}"));
	}

	@Test
	public void storageItemsLeaveOutZeroesAndPlaceholders()
	{
		Map<Integer, Integer> counts = new HashMap<>();
		counts.put(526, 5);
		counts.put(995, 0);
		assertEquals(Map.of(526, 5), GearBody.items(counts));
	}

	@Test
	public void notedCountsAsTheItemAndFillersAndPlaceholdersAreLeftOut()
	{
		int[] ids = {385, 386, net.runelite.api.gameval.ItemID.BANK_FILLER, 995, 4151};
		int[] qtys = {10, 90, 1, 0, 1};                                       // 995 a placeholder (quantity 0)
		assertEquals(Map.of(385, 100, 4151, 1), GearBody.counts(ids, qtys, id -> id == 386 ? 385 : id));
	}

	@Test
	public void storageItemsKeepTheBanksOrder()
	{
		Map<Integer, Integer> items = GearBody.items(GearBody.counts(new int[]{4151, 385, 995}, new int[]{1, 20, 5000}, id -> id));
		assertEquals(List.of(4151, 385, 995), new java.util.ArrayList<>(items.keySet()));
	}
}
