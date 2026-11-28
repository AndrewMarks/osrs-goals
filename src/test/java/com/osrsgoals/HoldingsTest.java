package com.osrsgoals;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import java.util.Map;
import org.junit.Test;

public class HoldingsTest
{
	@Test
	public void holdingsAddBankAndInventory()
	{
		Holdings h = new Holdings();
		assertFalse(h.bankSeen());
		h.setInventory(Map.of(371, 20));
		assertEquals(20, h.count(371));
		h.setBank(Map.of(371, 500));
		assertTrue(h.bankSeen());
		assertEquals(520, h.count(371));
		assertEquals(0, h.count(565));
	}
}
