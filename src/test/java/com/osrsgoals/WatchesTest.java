package com.osrsgoals;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import net.runelite.api.Skill;
import org.junit.Test;

public class WatchesTest
{
	@Test
	public void nothingIsALevelUpBeforeTheWarmUp()
	{
		LevelWatch w = new LevelWatch();
		assertNull(w.changed(Skill.COOKING, 70));                             // the login burst
		w.warm(Map.of(Skill.COOKING, 69));
		assertNull(w.changed(Skill.COOKING, 69));
		assertEquals(Integer.valueOf(70), w.changed(Skill.COOKING, 70));
		assertNull(w.changed(Skill.COOKING, 70));                             // once
		w.reset();
		assertNull(w.changed(Skill.COOKING, 71));                             // logged out: wait for the next warm-up
	}

	@Test
	public void aDiaryTierIsNewsOnceWhenItBecomesComplete()
	{
		AccountBody.Diary varrockEasy = AccountBody.DIARIES.stream().filter(d -> d.area.equals("Varrock") && d.tier.equals("easy"))
			.findFirst().get();
		AccountBody.Diary karamjaEasy = AccountBody.DIARIES.stream().filter(d -> d.area.equals("Karamja") && d.tier.equals("easy"))
			.findFirst().get();
		DiaryWatch w = new DiaryWatch();
		assertNull(w.changed(varrockEasy.varbit, 1));                         // before the warm-up
		Map<AccountBody.Diary, Integer> now = new HashMap<>();
		now.put(varrockEasy, 0);
		now.put(karamjaEasy, 0);
		w.warm(now);
		assertNull(w.changed(karamjaEasy.varbit, 1));                         // Karamja at 1 is only started
		assertEquals(karamjaEasy, w.changed(karamjaEasy.varbit, 2));
		assertEquals(varrockEasy, w.changed(varrockEasy.varbit, 1));
		assertNull(w.changed(varrockEasy.varbit, 1));
	}

	@Test
	public void aQuestIsNewsWhenItTurnsFinished()
	{
		QuestWatch w = new QuestWatch();
		assertTrue(w.finished(Map.of("Cook's Assistant", "FINISHED")).isEmpty());   // no snapshot yet
		w.warm(Map.of("Cook's Assistant", "IN_PROGRESS", "Heroes' Quest", "NOT_STARTED", "Dragon Slayer I", "FINISHED"));
		assertEquals(List.of("Cook's Assistant"), w.finished(Map.of("Cook's Assistant", "FINISHED",
			"Heroes' Quest", "IN_PROGRESS", "Dragon Slayer I", "FINISHED")));
		assertTrue(w.finished(Map.of("Cook's Assistant", "FINISHED")).isEmpty());
	}

	@Test
	public void aPetIsNewsWhenItsNameFollowsWithinFiveTicks()
	{
		PetWatch w = new PetWatch();
		assertNull(w.message("You have a funny feeling like you're being followed.", 100));
		assertEquals("Rocky", w.message("Untradeable drop: Rocky", 102));
		assertNull(w.message("Untradeable drop: Clue scroll (hard)", 103));   // once per pet line
	}

	@Test
	public void aPetWithNoNameInTimeIsNotSent()
	{
		PetWatch w = new PetWatch();
		w.message("You feel something weird sneaking into your backpack.", 100);
		assertNull(w.message("New item added to your collection log: Heron", 106));
	}

	@Test
	public void aPetYouAlreadyHaveIsSkipped()
	{
		PetWatch w = new PetWatch();
		w.message("You have a funny feeling like you would have been followed...", 100);
		assertNull(w.message("Untradeable drop: Heron", 101));
	}

	@Test
	public void aLogItemNameIsReadFromTheGamesLine()
	{
		assertEquals("Dragon pickaxe", LogItems.name("New item added to your collection log: Dragon pickaxe"));
		assertNull(LogItems.name("You catch a shark."));
		assertEquals(Integer.valueOf(11920), LogItems.pick("dragon pickaxe", Map.of(11920, "Dragon pickaxe", 1275, "Rune pickaxe")));
		assertNull(LogItems.pick("Pet heron", Map.of(1275, "Rune pickaxe")));
	}

	@Test
	public void aPetsNameMustBeAPet()
	{
		PetWatch w = new PetWatch();
		w.message("You have a funny feeling like you're being followed.", 100);
		assertNull(w.message("Untradeable drop: Clue scroll (hard)", 101));   // not a pet: keep waiting
		assertEquals("Rocky", w.message("Untradeable drop: Rocky", 102));
		w.message("You have a funny feeling like you're being followed.", 200);
		assertEquals("Pet zilyana", w.named("Pet zilyana", 201));           // from the game's popup
	}

	@Test
	public void aLogItemIsLookedUpFromTheNextTickForAFewTicks()
	{
		LogItems.Pending p = new LogItems.Pending();
		p.add("Ancient shard", 100);
		p.add("Ancient shard", 100);                                        // the popup says it too
		assertTrue(p.ready(100).isEmpty());                                  // this tick's drop isn't known yet
		assertEquals(List.of("Ancient shard"), p.ready(101));
		assertTrue(p.expired(102).isEmpty());
		assertEquals(List.of("Ancient shard"), p.expired(104));
		assertTrue(p.ready(105).isEmpty());
		p.add("Dark totem", 110);
		p.resolved("Dark totem");
		assertTrue(p.ready(111).isEmpty());
	}

	@Test
	public void gameTextIsCleaned()
	{
		assertEquals("", LogItems.clean(null));
		assertEquals("New item: Dragon pickaxe", LogItems.clean("<col=ff0000>New item:</col>\u00A0Dragon pickaxe "));
	}
}
