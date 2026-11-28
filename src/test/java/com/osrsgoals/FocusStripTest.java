package com.osrsgoals;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;
import static org.junit.Assert.assertNotEquals;
import static org.junit.Assert.assertNull;

import java.awt.Dimension;
import java.awt.Graphics2D;
import java.awt.image.BufferedImage;
import java.util.Map;
import net.runelite.api.Skill;
import net.runelite.client.game.SkillIconManager;
import net.runelite.client.ui.overlay.components.ComponentConstants;
import org.junit.BeforeClass;
import org.junit.Test;

public class FocusStripTest
{
	@BeforeClass
	public static void headless()
	{
		System.setProperty("java.awt.headless", "true");
	}

	private static BufferedImage drawn(FocusStrip strip)
	{
		BufferedImage img = new BufferedImage(FocusStrip.WIDTH, FocusStrip.HEIGHT, BufferedImage.TYPE_INT_ARGB);
		Graphics2D g = img.createGraphics();
		strip.draw(g);
		g.dispose();
		return img;
	}

	@Test
	public void noReplyNoStrip()
	{
		FocusStrip strip = new FocusStrip(new SkillIconManager());
		Graphics2D g = new BufferedImage(1, 1, BufferedImage.TYPE_INT_ARGB).createGraphics();
		assertNull(strip.draw(g));
		strip.show(FocusView.of(FocusViewTest.reply(FocusViewTest.COOKING), "id:g12", Map.of()));
		strip.show(null);
		assertNull(strip.draw(g));
	}

	@Test
	public void theStripIsFourHundredTwentyByThirtyEight()
	{
		FocusStrip strip = new FocusStrip(new SkillIconManager());
		strip.show(FocusView.of(FocusViewTest.reply(FocusViewTest.COOKING), "id:g12", Map.of(Skill.COOKING, 136_710)));
		Graphics2D g = new BufferedImage(1, 1, BufferedImage.TYPE_INT_ARGB).createGraphics();
		assertEquals(new Dimension(420, 38), strip.draw(g));
	}

	@Test
	public void aGoalWithoutASkillDrawsWithoutAnIcon()
	{
		int background = drawnBackground();
		FocusStrip strip = new FocusStrip(new SkillIconManager());
		strip.show(FocusView.of(FocusViewTest.reply(FocusViewTest.SLAYER), "id:g7", Map.of()));
		assertEquals(background, drawn(strip).getRGB(19, 18));               // where a skill icon would sit
		strip.show(FocusView.of(FocusViewTest.reply(FocusViewTest.COOKING), "id:g12", Map.of(Skill.COOKING, 136_710)));
		assertNotEquals(background, drawn(strip).getRGB(19, 18));
	}

	private static int drawnBackground()
	{
		BufferedImage img = new BufferedImage(1, 1, BufferedImage.TYPE_INT_ARGB);
		Graphics2D g = img.createGraphics();
		g.setColor(ComponentConstants.STANDARD_BACKGROUND_COLOR);
		g.fillRect(0, 0, 1, 1);
		g.dispose();
		return img.getRGB(0, 0);
	}

	@Test
	public void theBankLineMakesTheStripFortyFourTall()
	{
		Holdings h = new Holdings();
		h.setBank(Map.of(371, 500));
		FocusStrip strip = new FocusStrip(new SkillIconManager());
		strip.show(FocusView.of(FocusViewTest.reply(FocusViewTest.COOKING_USES), "id:g12", Map.of(Skill.COOKING, 139_547), h));
		Graphics2D g = new BufferedImage(1, 1, BufferedImage.TYPE_INT_ARGB).createGraphics();
		assertEquals(new Dimension(420, 44), strip.draw(g));
		assertEquals("Raw swordfish: 500 of 4,272 in your bank", FocusStrip.bankLine(
			FocusView.of(FocusViewTest.reply(FocusViewTest.COOKING_USES), "id:g12", Map.of(Skill.COOKING, 139_547), h)));
	}

	@Test
	public void noNeedsNoBankLine()
	{
		FocusStrip strip = new FocusStrip(new SkillIconManager());
		strip.show(FocusView.of(FocusViewTest.reply(FocusViewTest.SLAYER), "id:g7", Map.of(), new Holdings()));
		Graphics2D g = new BufferedImage(1, 1, BufferedImage.TYPE_INT_ARGB).createGraphics();
		assertEquals(new Dimension(420, 38), strip.draw(g));
	}

	@Test
	public void noBankSeenCountsTheInventoryAndSaysToOpenIt()
	{
		Holdings h = new Holdings();
		h.setInventory(Map.of(371, 28));
		assertEquals("Raw swordfish: 28 of 4,272 · open your bank", FocusStrip.bankLine(
			FocusView.of(FocusViewTest.reply(FocusViewTest.COOKING_USES), "id:g12", Map.of(Skill.COOKING, 139_547), h)));
	}

	@Test
	public void notTheLinksAccountJustSaysWhatsNeeded()
	{
		assertEquals("Raw swordfish: 4,268 needed", FocusStrip.bankLine(                // no live XP: the app's bar estimate
			FocusView.of(FocusViewTest.reply(FocusViewTest.COOKING_USES), "id:g12", Map.of(), null)));
	}

	private static final String JOURNEY = "{\"goal_id\":\"g30\",\"kind\":\"quest\",\"goal\":\"Ardougne Medium Diary\","
		+ "\"step\":\"Enlightened Journey\",\"detail\":\"Not started\",\"bar\":null,\"materials\":["
		+ "{\"id\":970,\"name\":\"Papyrus\",\"qty\":3},{\"id\":1759,\"name\":\"Ball of wool\",\"qty\":1},"
		+ "{\"id\":5438,\"name\":\"Potatoes(10)\",\"qty\":1},{\"id\":5418,\"name\":\"Empty sack\",\"qty\":8},"
		+ "{\"id\":1511,\"name\":\"Logs\",\"qty\":10},{\"id\":null,\"name\":\"Willow branch\",\"qty\":12}]}";

	private static FocusView journey(Holdings h)
	{
		return FocusView.of(FocusViewTest.reply(JOURNEY), "id:g30", Map.of(), h);
	}

	private static Holdings bank(Map<Integer, Integer> items)
	{
		Holdings h = new Holdings();
		h.setBank(items);
		return h;
	}

	@Test
	public void aStepNeedingSeveralItemsSaysHowManyAndWhatsMissing()
	{
		FocusView v = journey(bank(Map.of(1759, 2, 1511, 41)));
		assertEquals("2 of 6 in your bank · missing Papyrus, Potatoes(10), Empty sack, Willow branch",
			FocusStrip.bankLine(v, String::length, 1000));
	}

	@Test
	public void theLineFitsItsRoomAndSaysHowManyMore()
	{
		FocusView v = journey(bank(Map.of(1759, 2, 1511, 41)));
		String line = FocusStrip.bankLine(v, String::length, 50);
		assertTrue(line, line.length() <= 50);
		assertEquals("2 of 6 in your bank · missing Papyrus +3", line);
		assertEquals("2 of 6 in your bank · 4 missing", FocusStrip.bankLine(v, String::length, 36));
	}

	@Test
	public void everythingCoveredSaysSo()
	{
		FocusView v = FocusView.of(FocusViewTest.reply(JOURNEY.replace(",{\"id\":null,\"name\":\"Willow branch\",\"qty\":12}", "")),
			"id:g30", Map.of(), bank(Map.of(970, 3, 1759, 1, 5438, 1, 5418, 8, 1511, 10)));
		assertEquals("All 5 in your bank", FocusStrip.bankLine(v, String::length, 1000));
	}

	@Test
	public void noBankSeenAsksToOpenIt()
	{
		assertEquals("6 items needed · open your bank", FocusStrip.bankLine(journey(new Holdings()), String::length, 1000));
	}

	@Test
	public void notTheLinksAccountSaysOnlyHowManyAreNeeded()
	{
		FocusView v = FocusView.of(FocusViewTest.reply(JOURNEY), "id:g30", Map.of(), null);
		assertEquals("6 items needed", FocusStrip.bankLine(v, String::length, 1000));
	}
}
