package com.osrsgoals;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNull;

import com.google.gson.Gson;
import java.util.List;
import java.util.Map;
import net.runelite.api.Skill;
import org.junit.Test;

public class FocusViewTest
{
	static final String COOKING = "{\"goal_id\":\"g12\",\"goal\":\"Barrows Gloves\",\"step\":\"70 Cooking\",\"icon\":\"Cooking_icon.png\","
		+ "\"skill\":\"Cooking\",\"target\":70,\"method\":{\"name\":\"swordfish\",\"xp\":140},"
		+ "\"bar\":{\"value\":53,\"max\":70,\"text\":\"Level 53 of 70\",\"fill\":0.185,\"level\":true}}";
	static final String COOKING_NO_METHOD = COOKING.replace(",\"method\":{\"name\":\"swordfish\",\"xp\":140}", "");
	static final String SLAYER = "{\"goal_id\":\"g7\",\"goal\":\"Slayer Rewards\",\"step\":\"400 Slayer points\","
		+ "\"bar\":{\"value\":337,\"max\":400,\"text\":\"337 / 400\",\"fill\":0.8425}}";
	static final String PIETY = "{\"goal\":\"Piety\",\"step\":\"Murder Mystery\",\"detail\":\"Not started\",\"bar\":null}";

	static final String COOKING_USES = "{\"goal_id\":\"g12\",\"kind\":\"skill\",\"goal\":\"Barrows Gloves\",\"step\":\"70 Cooking\","
		+ "\"skill\":\"Cooking\",\"target\":70,\"method\":{\"name\":\"Raw swordfish\",\"xp\":140,"
		+ "\"uses\":[{\"id\":371,\"name\":\"Raw swordfish\",\"qty\":1}]},"
		+ "\"bar\":{\"value\":53,\"max\":70,\"text\":\"Level 53 of 70\",\"fill\":0.19,\"level\":true}}";
	static final String RUNECRAFT = "{\"goal_id\":\"g20\",\"kind\":\"skill\",\"goal\":\"Neitiznot faceguard\",\"step\":\"55 Runecraft\","
		+ "\"skill\":\"Runecraft\",\"target\":55,\"method\":null,"
		+ "\"bar\":{\"value\":34,\"max\":55,\"text\":\"Level 34 of 55\",\"fill\":0.13,\"level\":true}}";
	static final String GOD_SPELLS = "{\"goal_id\":\"g9\",\"kind\":\"custom\",\"goal\":\"Imbued god cape\","
		+ "\"step\":\"Cast each god spell 100 times in the Arena\",\"materials\":[{\"id\":565,\"name\":\"Blood rune\",\"qty\":600},"
		+ "{\"id\":556,\"name\":\"Air rune\",\"qty\":900},{\"id\":null,\"name\":\"Mystery dust\",\"qty\":3}],\"bar\":null}";

	static PanelData.Step step(String json)
	{
		return reply(json).next.get(0);
	}

	static PanelData reply(String... steps)
	{
		return new Gson().fromJson("{\"rsn\":\"Pale Heron\",\"next\":[" + String.join(",", steps) + "],\"feed\":[]}",
			PanelData.class);
	}

	@Test
	public void aSkillStepFillsByLiveXp()
	{
		FocusView v = FocusView.of(reply(SLAYER, COOKING), "id:g12", Map.of(Skill.COOKING, 136_710));
		assertEquals("Barrows Gloves", v.goal);
		assertEquals("70 Cooking", v.step);
		assertEquals(185, v.permille);
		assertEquals("Lvl. 53", v.left);
		assertEquals("Lvl. 70", v.right);
		assertEquals("4,293 swordfish", v.center);
		assertEquals(Skill.COOKING, v.skill);
	}

	@Test
	public void theMethodReadsInTheSentence()
	{
		String raw = COOKING.replace("\"name\":\"swordfish\"", "\"name\":\"Raw swordfish\"");
		assertEquals("4,293 raw swordfish", FocusView.of(reply(raw), "id:g12", Map.of(Skill.COOKING, 136_710)).center);
		String acronym = COOKING.replace("\"name\":\"swordfish\"", "\"name\":\"GotR games\"");
		assertEquals("4,293 GotR games", FocusView.of(reply(acronym), "id:g12", Map.of(Skill.COOKING, 136_710)).center);
	}

	@Test
	public void aFractionalTrainingUnitIsRead()
	{
		String yew = COOKING.replace("{\"name\":\"swordfish\",\"xp\":140}", "{\"name\":\"Yew logs\",\"xp\":202.5}");
		assertEquals("2,968 yew logs", FocusView.of(reply(yew), "id:g12", Map.of(Skill.COOKING, 136_710)).center);
	}

	@Test
	public void withoutAMethodItSaysXpToGo()
	{
		assertEquals("600,917 XP to go", FocusView.of(reply(COOKING_NO_METHOD), "id:g12", Map.of(Skill.COOKING, 136_710)).center);
	}

	@Test
	public void xpPastTheTargetShowsDone()
	{
		FocusView v = FocusView.of(reply(COOKING), "id:g12", Map.of(Skill.COOKING, 800_000));
		assertEquals(1000, v.permille);
		assertEquals("Done", v.center);
		assertEquals("Lvl. 70", v.left);
	}

	@Test
	public void noLiveXpUsesTheReplysBar()
	{
		FocusView v = FocusView.of(reply(COOKING), "id:g12", Map.of());
		assertEquals(185, v.permille);
		assertEquals("Lvl. 53", v.left);
		assertEquals("Lvl. 70", v.right);
		assertEquals("Level 53 of 70", v.center);
	}

	@Test
	public void aPointsStepUsesTheReplysBar()
	{
		FocusView v = FocusView.of(reply(SLAYER), "id:g7", Map.of(Skill.COOKING, 136_710));
		assertEquals("337", v.left);
		assertEquals("400", v.right);
		assertEquals(843, v.permille);
		assertEquals("337 / 400", v.center);
		assertNull(v.skill);
	}

	@Test
	public void aStepWithoutABarShowsItsDetail()
	{
		FocusView v = FocusView.of(reply(PIETY), "name:Piety", Map.of());
		assertEquals("Murder Mystery", v.step);
		assertEquals(0, v.permille);
		assertEquals("Not started", v.center);
	}

	@Test
	public void aMissingFocusShowsNothing()
	{
		assertNull(FocusView.of(reply(COOKING), "id:gone", Map.of()));
		assertNull(FocusView.of(reply(COOKING), "", Map.of()));
		assertNull(FocusView.of(reply(COOKING), null, Map.of()));
		assertNull(FocusView.of(null, "id:g12", Map.of()));
	}

	@Test
	public void theKeyFallsBackToTheGoalName()
	{
		PanelData data = reply(PIETY, COOKING);
		assertEquals("name:Piety", data.next.get(0).key());
		assertEquals("id:g12", data.next.get(1).key());
		assertEquals("Piety", FocusView.of(data, "name:Piety", Map.of()).goal);
	}

	@Test
	public void aSkillStepListsItsIngredientsAgainstHoldings()
	{
		Holdings h = new Holdings();
		h.setBank(Map.of(371, 500));
		FocusView v = FocusView.ofStep(step(COOKING_USES), Map.of(Skill.COOKING, 139_547), h);
		assertEquals("4,272 raw swordfish to cook", v.actions);
		assertEquals("4,272 raw swordfish", v.center);
		assertEquals(1, v.needs.size());
		assertEquals("Raw swordfish", v.needs.get(0).name);
		assertEquals(500, v.needs.get(0).have);
		assertEquals(4272, v.needs.get(0).need);
	}

	@Test
	public void aFractionalUseRoundsUp()
	{
		String crafting = COOKING_USES.replace("\"xp\":140", "\"xp\":100")
			.replace("{\"id\":371,\"name\":\"Raw swordfish\",\"qty\":1}", "{\"id\":1734,\"name\":\"Thread\",\"qty\":0.2}");
		FocusView v = FocusView.ofStep(step(crafting), Map.of(Skill.COOKING, 737_627 - 101 * 100 + 50), new Holdings());
		assertEquals(21, v.needs.get(0).need);                                   // 0.2 x 101 actions = 20.2
	}

	@Test
	public void materialsAreWholeTotals()
	{
		Holdings h = new Holdings();
		h.setBank(Map.of(565, 250));
		h.setInventory(Map.of(556, 1000));
		FocusView v = FocusView.ofStep(step(GOD_SPELLS), Map.of(), h);
		assertEquals(250, v.needs.get(0).have);
		assertEquals(600, v.needs.get(0).need);
		assertEquals(1000, v.needs.get(1).have);
		assertEquals(900, v.needs.get(1).need);
	}

	@Test
	public void anUnknownIdHasNoCount()
	{
		FocusView.Need dust = FocusView.ofStep(step(GOD_SPELLS), Map.of(), new Holdings()).needs.get(2);
		assertEquals("Mystery dust", dust.name);
		assertEquals(-1, dust.have);
		assertEquals(3, dust.need);
	}

	@Test
	public void gatheringShowsXpToGo()
	{
		FocusView v = FocusView.ofStep(step(RUNECRAFT), Map.of(Skill.RUNECRAFT, 22_224), new Holdings());
		assertEquals("144,412 XP to go", v.actions);
		assertEquals(0, v.needs.size());
	}

	@Test
	public void aMethodNamedForAnInputCountsThatInput()
	{
		String bodies = "{\"goal_id\":\"g30\",\"kind\":\"skill\",\"goal\":\"Crafting cape\",\"step\":\"70 Crafting\","
			+ "\"skill\":\"Crafting\",\"target\":70,\"method\":{\"name\":\"Green dragon leather\",\"xp\":186,"
			+ "\"uses\":[{\"id\":1745,\"name\":\"Green dragon leather\",\"qty\":3},{\"id\":1734,\"name\":\"Thread\",\"qty\":0.2}]},"
			+ "\"bar\":null}";
		FocusView v = FocusView.ofStep(step(bodies), Map.of(Skill.CRAFTING, 737_627 - 500 * 186), new Holdings());
		assertEquals("1,500 green dragon leather to craft", v.actions);              // 500 bodies, 3 leather each
		assertEquals("1,500 green dragon leather", v.center);
		assertEquals(1500, v.needs.get(0).need);
		assertEquals(100, v.needs.get(1).need);
	}

	@Test
	public void xpForLevelIsTheGamesTable()
	{
		assertEquals(0, FocusView.xpForLevel(1));
		assertEquals(150_872, FocusView.xpForLevel(54));
		assertEquals(737_627, FocusView.xpForLevel(70));
		assertEquals(13_034_431, FocusView.xpForLevel(99));
	}

	private static String stage(String log, int id, double xp, int to)
	{
		return "{\"name\":\"" + log + "\",\"xp\":" + xp + ",\"to\":" + to + ",\"uses\":[{\"id\":" + id + ",\"name\":\"" + log
			+ "\",\"qty\":1},{\"id\":null,\"name\":\"Hop seed\",\"qty\":10}]}";
	}

	/** Base 50 Stats' Hunter step: bird houses, teak to 44, maple to 49, mahogany to 50 (the board's own numbers). */
	static final String HUNTER = "{\"goal_id\":\"g40\",\"kind\":\"skill\",\"goal\":\"Base 50 Stats\",\"step\":\"50 Hunter\","
		+ "\"skill\":\"Hunter\",\"target\":50,\"method\":" + stage("Teak logs", 6333, 280, 44) + ",\"methods\":["
		+ stage("Teak logs", 6333, 280, 44) + "," + stage("Maple logs", 1517, 369, 49) + "," + stage("Mahogany logs", 6332, 480, 50)
		+ "],\"bar\":{\"value\":39,\"max\":50,\"fill\":0.5,\"level\":true}}";

	@Test
	public void aStepWithStagesCountsEachStageFromLiveXp()
	{
		int xp = FocusView.xpForLevel(39);
		long teak = (long) Math.ceil((FocusView.xpForLevel(44) - xp) / 280.0);
		long maple = (long) Math.ceil((FocusView.xpForLevel(49) - FocusView.xpForLevel(44)) / 369.0);
		long mahogany = (long) Math.ceil((FocusView.xpForLevel(50) - FocusView.xpForLevel(49)) / 480.0);
		FocusView v = FocusView.of(reply(HUNTER), "id:g40", Map.of(Skill.HUNTER, xp));
		assertEquals(teak + " teak logs, then " + maple + " maple logs, then " + mahogany + " mahogany logs to go", v.actions);
		assertEquals(teak + " teak logs", v.center);                          // the strip names the stage you're in
		assertEquals(List.of("Teak logs", "Hop seed", "Maple logs", "Mahogany logs"),
			v.needs.stream().map(n -> n.name).collect(java.util.stream.Collectors.toList()));
		assertEquals((int) (10 * (teak + maple + mahogany)), v.needs.get(1).need);   // uncountable seeds: one row, added up
	}

	@Test
	public void aStagePassedIsLeftOut()
	{
		int xp = FocusView.xpForLevel(46);
		long maple = (long) Math.ceil((FocusView.xpForLevel(49) - xp) / 369.0);
		long mahogany = (long) Math.ceil((FocusView.xpForLevel(50) - FocusView.xpForLevel(49)) / 480.0);
		FocusView v = FocusView.of(reply(HUNTER), "id:g40", Map.of(Skill.HUNTER, xp));
		assertEquals(maple + " maple logs, then " + mahogany + " mahogany logs to go", v.actions);
	}

	@Test
	public void theLastStageAloneReadsAsBefore()
	{
		int xp = FocusView.xpForLevel(49) + 100;
		long mahogany = (long) Math.ceil((FocusView.xpForLevel(50) - xp) / 480.0);
		FocusView v = FocusView.of(reply(HUNTER), "id:g40", Map.of(Skill.HUNTER, xp));
		assertEquals(mahogany + " mahogany logs to go", v.actions);
		assertEquals(mahogany + " mahogany logs", v.center);
	}

	@Test
	public void pastEveryStageButShortOfTheTargetSaysXpToGo()
	{
		String short49 = HUNTER.replace(",\"methods\":[", ",\"methods\":[" ).replace("," + "{\"name\":\"Mahogany logs\"", ",{\"name\":\"Mahogany logs\"");
		short49 = short49.substring(0, short49.lastIndexOf(",{\"name\":\"Mahogany logs\"")) + "],\"bar\":{\"value\":39,\"max\":50,\"fill\":0.5,\"level\":true}}";
		int xp = FocusView.xpForLevel(49) + 10;
		FocusView v = FocusView.of(reply(short49), "id:g40", Map.of(Skill.HUNTER, xp));
		assertEquals(String.format(java.util.Locale.US, "%,d XP to go", FocusView.xpForLevel(50) - xp), v.actions);
	}
}
