package com.osrsgoals;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.function.IntUnaryOperator;
import net.runelite.api.EquipmentInventorySlot;
import net.runelite.api.gameval.ItemID;

/** The contract's shapes for the bank, the storages and gear, from raw slots (ids already canonicalized). */
final class GearBody
{
	private static final Map<EquipmentInventorySlot, String> SLOTS = new LinkedHashMap<>();

	static
	{
		SLOTS.put(EquipmentInventorySlot.HEAD, "head");
		SLOTS.put(EquipmentInventorySlot.CAPE, "cape");
		SLOTS.put(EquipmentInventorySlot.AMULET, "neck");
		SLOTS.put(EquipmentInventorySlot.AMMO, "ammo");
		SLOTS.put(EquipmentInventorySlot.WEAPON, "weapon");
		SLOTS.put(EquipmentInventorySlot.BODY, "body");
		SLOTS.put(EquipmentInventorySlot.SHIELD, "shield");
		SLOTS.put(EquipmentInventorySlot.LEGS, "legs");
		SLOTS.put(EquipmentInventorySlot.GLOVES, "hands");
		SLOTS.put(EquipmentInventorySlot.BOOTS, "feet");
		SLOTS.put(EquipmentInventorySlot.RING, "ring");
	}

	private GearBody()
	{
	}

	/** Worn slots by the contract's names; an empty slot is left out (worn replaces the whole map). */
	static Map<String, Object> worn(int[] ids, int[] qtys)
	{
		Map<String, Object> out = new LinkedHashMap<>();
		for (Map.Entry<EquipmentInventorySlot, String> e : SLOTS.entrySet())
		{
			int i = e.getKey().getSlotIdx();
			if (i < ids.length && ids[i] > 0 && qtys[i] > 0)
			{
				out.put(e.getValue(), stack(ids[i], qtys[i]));
			}
		}
		return out;
	}

	/** All 28 inventory slots in order, null where empty. */
	static List<Map<String, Integer>> inventory(int[] ids, int[] qtys)
	{
		List<Map<String, Integer>> out = new ArrayList<>();
		for (int i = 0; i < 28; i++)
		{
			out.add(i < ids.length && ids[i] > 0 && qtys[i] > 0 ? stack(ids[i], qtys[i]) : null);
		}
		return out;
	}

	static List<Map<String, Integer>> runePouch(int[] ids, int[] qtys)
	{
		List<Map<String, Integer>> out = new ArrayList<>();
		for (int i = 0; i < ids.length; i++)
		{
			if (ids[i] > 0 && qtys[i] > 0)
			{
				out.add(stack(ids[i], qtys[i]));
			}
		}
		return out;
	}

	/** The quiver's ammo, or an empty object when it holds none (so the app forgets what it had). */
	static Map<String, Integer> quiver(int id, int qty)
	{
		return id > 0 && qty > 0 ? stack(id, qty) : Map.of();
	}

	static Map<String, Object> gear(Map<String, Object> worn, List<Map<String, Integer>> inventory,
		List<Map<String, Integer>> runePouch, Map<String, Integer> quiver)
	{
		Map<String, Object> out = new LinkedHashMap<>();
		out.put("worn", worn);
		out.put("inventory", inventory);
		out.put("rune_pouch", runePouch);
		out.put("quiver", quiver);
		return out;
	}

	/** A container's counts by item: noted counted as the item, placeholders (quantity 0) and bank fillers left out. */
	static Map<Integer, Integer> counts(int[] ids, int[] qtys, IntUnaryOperator canonicalize)
	{
		Map<Integer, Integer> out = new LinkedHashMap<>();          // the container's own order: the Bank page shows it
		for (int i = 0; i < ids.length; i++)
		{
			if (ids[i] > 0 && qtys[i] > 0 && ids[i] != ItemID.BANK_FILLER)
			{
				out.merge(canonicalize.applyAsInt(ids[i]), qtys[i], Integer::sum);
			}
		}
		return out;
	}

	/** A storage's items in their own order, without zero quantities (placeholders). */
	static Map<Integer, Integer> items(Map<Integer, Integer> counts)
	{
		Map<Integer, Integer> out = new LinkedHashMap<>();
		counts.forEach((id, qty) ->
		{
			if (id != null && id > 0 && qty != null && qty > 0)
			{
				out.put(id, qty);
			}
		});
		return out;
	}

	private static Map<String, Integer> stack(int id, int qty)
	{
		Map<String, Integer> m = new LinkedHashMap<>();
		m.put("id", id);
		m.put("qty", qty);
		return m;
	}
}
