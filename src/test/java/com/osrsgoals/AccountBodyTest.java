package com.osrsgoals;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

import java.util.List;
import java.util.Map;
import org.junit.Test;

public class AccountBodyTest
{
	@Test
	public void combatAchievementBitsMapToTaskIds()
	{
		assertEquals(List.of(0, 2, 95), AccountBody.caDone(new int[]{0b101, 0, 1 << 31}));
		assertEquals(List.of(), AccountBody.caDone(new int[21]));
	}

	@Test
	public void karamjasEasyToHardCompleteOnlyAtTwo()
	{
		assertFalse(AccountBody.diaryComplete(true, 1));
		assertTrue(AccountBody.diaryComplete(true, 2));
		assertTrue(AccountBody.diaryComplete(false, 1));
		assertFalse(AccountBody.diaryComplete(false, 0));
	}

	@Test
	public void theDiaryTableHasEveryAreaAndTier()
	{
		assertEquals(48, AccountBody.DIARIES.size());
		assertEquals(3, AccountBody.DIARIES.stream().filter(d -> d.karamja).count());
		assertTrue(AccountBody.DIARIES.stream().anyMatch(d -> d.area.equals("Kourend & Kebos") && d.tier.equals("elite")));
	}

	@Test
	public void diariesNestByAreaAndTier()
	{
		AccountBody.Diary varrockEasy = AccountBody.DIARIES.stream()
			.filter(d -> d.area.equals("Varrock") && d.tier.equals("easy")).findFirst().get();
		Map<String, Map<String, Map<String, Object>>> d = AccountBody.diaries(Map.of(varrockEasy, 1));
		assertEquals(true, d.get("Varrock").get("easy").get("complete"));
	}

	@Test
	public void theLogCountOnlyWithATotal()
	{
		assertNull(AccountBody.logCount(10, 0));
		assertEquals(Map.of("obtained", 10, "total", 1500), AccountBody.logCount(10, 1500));
	}

	@Test
	public void accountOffKillsOnSendsOnlyDrops()
	{
		List<Map<String, Object>> drops = List.of(Map.of("source", "Goblin"));
		assertEquals(Map.of("drops", drops), AccountBody.body(null, drops));
		assertEquals(Map.of("qp", 40), AccountBody.body(Map.of("qp", 40), null));
		assertEquals(Map.of("qp", 40, "drops", drops), AccountBody.body(Map.of("qp", 40), drops));
		assertNull(AccountBody.body(null, List.of()));
		assertNull(AccountBody.body(null, null));
	}
}
