package com.osrsgoals;

import java.util.HashMap;
import java.util.Map;

/** What the player holds, counted in their own game: the bank as last seen (RuneLite only sees it once it's opened) and
 * the inventory now, by unnoted item id. Read on the client thread, read from the Swing thread; never sent anywhere. */
final class Holdings
{
	private final Map<Integer, Integer> bank = new HashMap<>();
	private final Map<Integer, Integer> inventory = new HashMap<>();
	private boolean bankSeen;

	synchronized void setBank(Map<Integer, Integer> counts)
	{
		bank.clear();
		bank.putAll(counts);
		bankSeen = true;
	}

	synchronized void setInventory(Map<Integer, Integer> counts)
	{
		inventory.clear();
		inventory.putAll(counts);
	}

	synchronized int count(int id)
	{
		return bank.getOrDefault(id, 0) + inventory.getOrDefault(id, 0);
	}

	synchronized boolean bankSeen()
	{
		return bankSeen;
	}

	/** A copy of the bank as last seen, to keep between sessions. */
	synchronized Map<Integer, Integer> bank()
	{
		return new HashMap<>(bank);
	}

	/** Forgets everything: another account may log in next. */
	synchronized void clear()
	{
		bank.clear();
		inventory.clear();
		bankSeen = false;
	}
}
