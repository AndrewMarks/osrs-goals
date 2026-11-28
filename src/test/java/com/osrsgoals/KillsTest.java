package com.osrsgoals;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import org.junit.Test;

public class KillsTest
{
	@Test
	public void eachHiscoresNameHasTheKeysRuneLiteSavesItUnder()
	{
		assertTrue(Kills.keys("Chambers of Xeric: Challenge Mode").contains("chambers of xeric challenge mode"));
		assertTrue(Kills.keys("Theatre of Blood: Hard Mode").contains("theatre of blood hard mode"));
		assertTrue(Kills.keys("The Gauntlet").contains("gauntlet"));
		assertTrue(Kills.keys("The Corrupted Gauntlet").contains("corrupted gauntlet"));
		assertTrue(Kills.keys("Lunar Chests").contains("lunar chest"));
		assertTrue(Kills.keys("Barrows Chests").contains("barrows chests"));
		assertTrue(Kills.keys("Kree'Arra").contains("kree'arra"));
		assertTrue(Kills.keys("TzKal-Zuk").contains("tzkal-zuk"));
	}

	@Test
	public void noTwoNamesShareAKey()
	{
		Map<String, String> seen = new HashMap<>();
		for (String name : Kills.NAMES)
		{
			for (String key : Kills.keys(name))
			{
				String was = seen.put(key, name);
				assertTrue(key + " is both " + was + " and " + name, was == null);
			}
		}
		assertTrue(Kills.NAMES.contains("Chambers of Xeric: Challenge Mode") && Kills.NAMES.contains("TzKal-Zuk"));
	}

	@Test
	public void theBodyHasCountsAndBestTimesByHiscoresName()
	{
		Map<String, Integer> kc = new HashMap<>();
		kc.put("chambers of xeric challenge mode", 138);
		kc.put("chambers of xeric 3", 50);                                    // a team-size key: no Hiscores row
		kc.put("zulrah", 0);
		Map<String, Double> pb = new HashMap<>();
		pb.put("chambers of xeric challenge mode", 1856.4);
		pb.put("vorkath", 92.0);
		Map<String, Map<String, Object>> body = Kills.body(kc::get, pb::get);
		assertEquals(Map.of("kc", 138, "pb_seconds", 1856.4), body.get("Chambers of Xeric: Challenge Mode"));
		assertEquals(Map.of("pb_seconds", 92.0), body.get("Vorkath"));
		assertEquals(2, body.size());
		assertEquals(List.copyOf(body.keySet()), List.copyOf(Kills.body(kc::get, pb::get).keySet()));   // a steady order
	}

	@Test
	public void riftsClosedIsSavedAsGuardiansOfTheRift()
	{
		org.junit.Assert.assertTrue(Kills.keys("Rifts closed").contains("guardians of the rift"));
		Map<String, Integer> kc = Map.of("guardians of the rift", 412);
		assertEquals(Map.of("kc", 412), Kills.body(kc::get, k -> null).get("Rifts closed"));
	}
}
