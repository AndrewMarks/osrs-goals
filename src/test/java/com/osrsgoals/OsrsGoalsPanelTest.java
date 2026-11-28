package com.osrsgoals;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

import com.google.gson.Gson;
import java.awt.Component;
import java.awt.Container;
import java.awt.event.MouseEvent;
import java.awt.event.MouseListener;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import net.runelite.api.Skill;
import javax.swing.JButton;
import javax.swing.JComponent;
import javax.swing.JLabel;
import javax.swing.border.Border;
import javax.swing.border.CompoundBorder;
import javax.swing.border.LineBorder;
import javax.swing.text.JTextComponent;
import net.runelite.client.ui.components.materialtabs.MaterialTab;
import org.junit.BeforeClass;
import org.junit.Test;

public class OsrsGoalsPanelTest
{
	private static final String DATA = "{\"rsn\":\"Pale Heron\",\"at\":\"2026-11-27T20:00:00Z\",\"next\":[{\"goal\":\"Slayer Rewards\","
		+ "\"step\":\"400 Slayer points\",\"bar\":{\"value\":337,\"max\":400,\"fill\":0.843}}],\"feed\":[{\"id\":5,\"at\":\"2026-11-27T19:35:00Z\","
		+ "\"kind\":\"message\",\"who\":\"Mossy Toad\",\"text\":\"gz all\"}]}";

	@BeforeClass
	public static void headless()
	{
		System.setProperty("java.awt.headless", "true");
	}

	private static <T> List<T> all(Component c, Class<T> type, List<T> out)
	{
		if (type.isInstance(c))
		{
			out.add(type.cast(c));
		}
		if (c instanceof Container)
		{
			for (Component child : ((Container) c).getComponents())
			{
				all(child, type, out);
			}
		}
		return out;
	}

	private static String text(Component root)
	{
		StringBuilder s = new StringBuilder();
		for (JLabel l : all(root, JLabel.class, new ArrayList<>()))
		{
			if (l.isShowing() || l.getParent() != null)
			{
				s.append(l.getText()).append('|');
			}
		}
		for (JTextComponent t : all(root, JTextComponent.class, new ArrayList<>()))
		{
			s.append(t.getText()).append('|');
		}
		return s.toString();
	}

	/** Presses a tab the way a mouse does: RuneLite switches the content on the press. */
	static void click(Component c)
	{
		MouseEvent e = new MouseEvent(c, MouseEvent.MOUSE_PRESSED, 0, 0, 1, 1, 1, false, MouseEvent.BUTTON1);
		for (MouseListener l : c.getMouseListeners())
		{
			l.mousePressed(e);
			l.mouseReleased(e);
			l.mouseClicked(e);
		}
	}

	@Test
	public void goalsAndTheFeedAreTwoTabsOpeningOnGoals()
	{
		OsrsGoalsPanel panel = new OsrsGoalsPanel(null, k -> {}, new Holdings());
		PanelData data = new Gson().fromJson(DATA, PanelData.class);
		panel.load(data, Instant.parse(DATA.substring(DATA.indexOf("2026"), DATA.indexOf("2026") + 20)));
		List<MaterialTab> tabs = all(panel, MaterialTab.class, new ArrayList<>());
		assertEquals(List.of("Goals", "Feed"), List.of(tabs.get(0).getText(), tabs.get(1).getText()));
		assertTrue(tabs.get(0).isSelected());
		assertTrue(text(panel).contains("Slayer Rewards"));
		assertFalse(text(panel).contains("gz all"));

		click(tabs.get(1));
		assertTrue(text(panel).contains("gz all"));
		assertFalse(text(panel).contains("Slayer Rewards"));

		panel.load(data, Instant.parse("2026-11-27T20:01:00Z"));               // a refresh keeps the tab you're on
		assertTrue(all(panel, MaterialTab.class, new ArrayList<>()).get(1).isSelected());
		assertTrue(text(panel).contains("gz all"));
	}

	private static final String TWO_GOALS = "{\"rsn\":\"Pale Heron\",\"next\":[" + FocusViewTest.SLAYER + ","
		+ FocusViewTest.PIETY + "],\"feed\":[]}";

	private static List<JButton> targets(Component root, String tip)
	{
		List<JButton> out = new ArrayList<>();
		for (JButton b : all(root, JButton.class, new ArrayList<>()))
		{
			if (tip.equals(b.getToolTipText()))
			{
				out.add(b);
			}
		}
		return out;
	}

	private static boolean outlinedGold(Border b)
	{
		if (b instanceof CompoundBorder)
		{
			return outlinedGold(((CompoundBorder) b).getOutsideBorder()) || outlinedGold(((CompoundBorder) b).getInsideBorder());
		}
		return b instanceof LineBorder && OsrsGoalsPanel.GOLD.equals(((LineBorder) b).getLineColor());
	}

	private static OsrsGoalsPanel twoGoals(List<String> asked)
	{
		OsrsGoalsPanel panel = new OsrsGoalsPanel(null, asked::add, new Holdings());
		panel.load(new Gson().fromJson(TWO_GOALS, PanelData.class), Instant.parse("2026-11-27T20:00:00Z"));
		return panel;
	}

	@Test
	public void clickingATargetAsksToFocusThatGoal()
	{
		List<String> asked = new ArrayList<>();
		OsrsGoalsPanel panel = twoGoals(asked);
		panel.setFocus("none");                                              // nothing on screen
		List<JButton> off = targets(panel, "Show on screen");
		assertEquals(2, off.size());
		off.get(1).doClick();                                                // Piety, not the top goal
		assertEquals(List.of("name:Piety"), asked);
	}

	@Test
	public void clickingTheGoldTargetAsksToClear()
	{
		List<String> asked = new ArrayList<>();
		OsrsGoalsPanel panel = twoGoals(asked);
		panel.setFocus("id:g7");
		targets(panel, "Stop showing").get(0).doClick();
		assertEquals(1, asked.size());
		assertNull(asked.get(0));
	}

	@Test
	public void theFocusedCardIsOutlinedAndOnlyOne()
	{
		OsrsGoalsPanel panel = twoGoals(new ArrayList<>());
		panel.setFocus("name:Piety");
		assertEquals(1, targets(panel, "Stop showing").size());
		assertEquals(1, targets(panel, "Show on screen").size());
		long outlined = all(panel, JComponent.class, new ArrayList<>()).stream().filter(c -> outlinedGold(c.getBorder())).count();
		assertEquals(1, outlined);
		panel.setFocus("none");
		assertEquals(2, targets(panel, "Show on screen").size());
		assertEquals(0, all(panel, JComponent.class, new ArrayList<>()).stream().filter(c -> outlinedGold(c.getBorder())).count());
		panel.setFocus(null);                                                // the default: the top goal
		assertEquals(1, targets(panel, "Stop showing").size());
	}

	/** The panel's words in the order they're laid out, the way a player reads them. */
	private static String inOrder(Component c)
	{
		StringBuilder s = new StringBuilder();
		if (c instanceof JLabel)
		{
			s.append(((JLabel) c).getText()).append('|');
		}
		if (c instanceof JTextComponent)
		{
			s.append(((JTextComponent) c).getText()).append('|');
		}
		if (c instanceof Container && c.isVisible())
		{
			for (Component child : ((Container) c).getComponents())
			{
				s.append(inOrder(child));
			}
		}
		return s.toString();
	}

	/** A step the app didn't star, so it sits in its part as one line. */
	static String unstarred(String step)
	{
		return "{\"starred\":false," + step.substring(1);
	}

	private static final String PIETY_QUEST = FocusViewTest.PIETY.replace("{\"goal\":", "{\"kind\":\"quest\",\"goal\":");

	private static OsrsGoalsPanel board(Holdings h, String... steps)
	{
		OsrsGoalsPanel panel = new OsrsGoalsPanel(null, k -> {}, h);
		panel.load(new Gson().fromJson("{\"rsn\":\"Pale Heron\",\"next\":[" + String.join(",", steps) + "],\"feed\":[]}",
			PanelData.class), Instant.parse("2026-11-27T20:00:00Z"));
		return panel;
	}

	@Test
	public void partsInOrderSkillsQuestsPointsAndTasks()
	{
		String t = inOrder(board(new Holdings(), unstarred(FocusViewTest.GOD_SPELLS), unstarred(PIETY_QUEST),
			unstarred(FocusViewTest.COOKING_USES), unstarred(FocusViewTest.RUNECRAFT)));
		int skills = t.indexOf("|Skills|"), quests = t.indexOf("|Quests|"), other = t.indexOf("|Points and tasks|");
		assertTrue(t, skills >= 0 && skills < t.indexOf("Barrows Gloves"));
		assertTrue(t.indexOf("Barrows Gloves") < t.indexOf("Neitiznot faceguard"));
		assertTrue(t.indexOf("Neitiznot faceguard") < quests && quests < t.indexOf("Piety"));
		assertTrue(t.indexOf("Piety") < other && other < t.indexOf("Imbued god cape"));
	}

	@Test
	public void aSkillCardShowsItsActionsAndIngredients()
	{
		Holdings h = new Holdings();
		h.setBank(Map.of(371, 500));
		OsrsGoalsPanel panel = board(h, FocusViewTest.COOKING_USES);
		panel.refresh(Map.of(Skill.COOKING, 139_547), h);
		String t = inOrder(panel);
		assertTrue(t, t.contains("4,272 raw swordfish to cook"));
		assertTrue(t, t.contains("Raw swordfish|500 / 4,272"));
		assertFalse(t, t.contains("Open your bank to count it"));
	}

	@Test
	public void noBankYetSaysOpenIt()
	{
		String t = inOrder(board(new Holdings(), FocusViewTest.COOKING_USES, FocusViewTest.GOD_SPELLS));
		assertEquals(t.indexOf("Open your bank to count it"), t.lastIndexOf("Open your bank to count it"));
		assertTrue(t, t.contains("Open your bank to count it"));
	}

	@Test
	public void noKindGoesUnderPointsAndTasks()
	{
		String t = inOrder(board(new Holdings(), unstarred(FocusViewTest.SLAYER)));
		assertTrue(t, t.contains("|Points and tasks|"));
		assertFalse(t, t.contains("|Skills|"));
		assertFalse(t, t.contains("|Quests|"));
	}

	@Test
	public void aNewReplyCarriesItsCountsWithIt()
	{
		Holdings h = new Holdings();
		h.setBank(Map.of(371, 500));
		OsrsGoalsPanel panel = new OsrsGoalsPanel(null, k -> {}, new Holdings());
		panel.load(new Gson().fromJson("{\"rsn\":\"Pale Heron\",\"next\":[" + FocusViewTest.COOKING_USES + "],\"feed\":[]}",
			PanelData.class), Instant.parse("2026-11-27T20:00:00Z"), Map.of(Skill.COOKING, 139_547), h);
		String t = inOrder(panel);
		assertTrue(t, t.contains("4,272 raw swordfish to cook"));
		assertTrue(t, t.contains("Raw swordfish|500 / 4,272"));
	}

	private static Component find(Component root, String text)
	{
		for (JTextComponent t : all(root, JTextComponent.class, new ArrayList<>()))
		{
			if (t.getText().contains(text))
			{
				return t;
			}
		}
		return null;
	}

	@Test
	public void aRefreshLeavesTheFeedAloneAndSkipsWhenNothingChanged()
	{
		Holdings h = new Holdings();
		h.setBank(Map.of(371, 500));
		OsrsGoalsPanel panel = new OsrsGoalsPanel(null, k -> {}, h);
		panel.load(new Gson().fromJson("{\"rsn\":\"Pale Heron\",\"next\":[" + FocusViewTest.COOKING_USES + "],\"feed\":"
			+ "[{\"id\":5,\"kind\":\"message\",\"who\":\"Mossy Toad\",\"text\":\"gz all\"}]}", PanelData.class),
			Instant.parse("2026-11-27T20:00:00Z"), Map.of(Skill.COOKING, 139_547), h);
		Component feedLine = find(panel, "gz all");
		Component target = targets(panel, "Stop showing").get(0);               // the top goal, on screen by default
		panel.refresh(Map.of(Skill.COOKING, 139_547), h);                     // nothing changed
		assertTrue(feedLine == find(panel, "gz all"));
		assertTrue(target == targets(panel, "Stop showing").get(0));
		panel.refresh(Map.of(Skill.COOKING, 139_687), h);                     // one more fish cooked
		assertTrue(feedLine == find(panel, "gz all"));                        // the Feed is never rebuilt by a refresh
		assertTrue(inOrder(panel).contains("4,271 raw swordfish to cook"));
	}

	@Test
	public void anUpdateButtonAndASentLine()
	{
		int[] pressed = {0};
		OsrsGoalsPanel panel = board(new Holdings(), FocusViewTest.COOKING_USES);
		panel.onUpdate(() -> pressed[0]++);
		targets(panel, "Send your account and read your board now").get(0).doClick();
		assertEquals(1, pressed[0]);
		assertFalse(inOrder(panel).contains("Sent your account"));
		panel.sentAt(Instant.now().minusSeconds(240));
		assertTrue(inOrder(panel), inOrder(panel).contains("Sent your account 4m ago"));
	}

	@Test
	public void aGoalWithSeveralOpenStepsHasArrows()
	{
		OsrsGoalsPanel panel = board(new Holdings(), OpenStepsTest.BARROWS_OPEN);
		assertTrue(text(panel), text(panel).contains("1 of 3 you could do now"));
		assertEquals(1, targets(panel, "Next step").size());
		assertEquals(1, targets(panel, "Previous step").size());
	}

	@Test
	public void nextShowsTheSecondStepAndRemembersIt()
	{
		List<String> picked = new ArrayList<>();
		OsrsGoalsPanel panel = board(new Holdings(), OpenStepsTest.BARROWS_OPEN);
		panel.onPick((key, step) -> picked.add(key + "=" + step));
		targets(panel, "Next step").get(0).doClick();
		assertTrue(text(panel), text(panel).contains("2 of 3 you could do now") && text(panel).contains("175 Quest Points"));
		assertEquals(List.of("id:g12=175 Quest Points"), picked);
		targets(panel, "Previous step").get(0).doClick();
		assertEquals("id:g12=null", picked.get(1));                          // back on the app's own step: no pick
	}

	@Test
	public void backFromTheFirstGoesToTheLast()
	{
		OsrsGoalsPanel panel = board(new Holdings(), OpenStepsTest.BARROWS_OPEN);
		targets(panel, "Previous step").get(0).doClick();
		assertTrue(text(panel), text(panel).contains("3 of 3 you could do now") && text(panel).contains("The Golem"));
	}

	@Test
	public void flippingOntoAQuestKeepsTheCardUnderSkills()
	{
		OsrsGoalsPanel panel = board(new Holdings(), TopThreeTest.goal("1", "Alpha", true), unstarred(OpenStepsTest.BARROWS_OPEN));
		panel.setPicks(Map.of("id:g12", "The Golem"));
		rows(panel).get(0).doClick();
		String t = inOrder(panel);
		assertTrue(t, t.contains("|Skills|") && !t.contains("|Quests|") && t.indexOf("|Skills|") < t.indexOf("The Golem"));
	}

	@Test
	public void noOpenListNoArrows()
	{
		OsrsGoalsPanel panel = board(new Holdings(), FocusViewTest.COOKING_USES);
		assertFalse(text(panel).contains("you could do now"));
		assertTrue(targets(panel, "Next step").isEmpty());
	}

	@Test
	public void theArrowsAreEasyToHit()
	{
		OsrsGoalsPanel panel = board(new Holdings(), OpenStepsTest.BARROWS_OPEN);
		JButton next = targets(panel, "Next step").get(0);
		assertEquals(java.awt.Cursor.HAND_CURSOR, next.getCursor().getType());
		assertEquals("Next step", next.getAccessibleContext().getAccessibleName());
		java.awt.Insets in = next.getBorder().getBorderInsets(next);
		assertTrue(in.left >= 8 && in.top >= 2);
	}

	/** The goals folded to one line. */
	private static List<JButton> rows(Component root)
	{
		List<JButton> out = new ArrayList<>();
		for (JButton b : all(root, JButton.class, new ArrayList<>()))
		{
			if (b.getClientProperty(OsrsGoalsPanel.ROW) != null)
			{
				out.add(b);
			}
		}
		return out;
	}

	private static OsrsGoalsPanel five()
	{
		return board(new Holdings(), TopThreeTest.goal("1", "Alpha", true), TopThreeTest.goal("2", "Bravo", true),
			TopThreeTest.goal("3", "Charlie", true), FocusViewTest.COOKING_USES.replace("{\"goal_id\"", "{\"starred\":false,\"goal_id\""),
			TopThreeTest.goal("5", "Echo", false));
	}

	@Test
	public void theTopThreeOpenTheRestOneLine()
	{
		String t = inOrder(five());
		assertTrue(t, t.contains("|Top of your board|") && t.indexOf("|Top of your board|") < t.indexOf("Step of Alpha"));
		assertTrue(t, t.contains("Step of Charlie") && t.contains("|Skills|") && t.contains("Barrows Gloves|53 to 70|"));
		assertFalse(t, t.contains("70 Cooking") || t.contains("Step of Echo"));   // one line each, not open
		assertTrue(t, t.contains("Echo|"));
	}

	@Test
	public void tappingARowOpensItAndItsNameFoldsIt()
	{
		OsrsGoalsPanel panel = five();
		rows(panel).get(0).doClick();
		assertTrue(inOrder(panel).contains("70 Cooking"));
		targets(panel, "Fold").get(0).doClick();
		assertFalse(inOrder(panel).contains("70 Cooking"));
	}

	@Test
	public void theFirstStarredIsOnScreenUntilAnotherIsPicked()
	{
		OsrsGoalsPanel panel = five();
		panel.setFocus("");
		assertEquals(1, targets(panel, "Stop showing").size());              // Alpha's gold target
		panel.setFocus("none");
		assertTrue(targets(panel, "Stop showing").isEmpty());
		panel.setFocus("id:5");                                              // a folded row, outlined gold
		assertTrue(rows(panel).stream().anyMatch(b -> outlinedGold(b.getBorder())));
		assertTrue(targets(panel, "Stop showing").isEmpty());
	}

	@Test
	public void aRowPaintsItsStripInRuneLitesLook() throws Exception
	{
		javax.swing.LookAndFeel before = javax.swing.UIManager.getLookAndFeel();
		javax.swing.UIManager.setLookAndFeel(new net.runelite.client.ui.laf.RuneLiteLAF());
		try
		{
			JButton row = rows(five()).get(0);
			row.setSize(200, 20);
			row.doLayout();
			java.awt.image.BufferedImage img = new java.awt.image.BufferedImage(200, 20, java.awt.image.BufferedImage.TYPE_INT_RGB);
			java.awt.Graphics2D g = img.createGraphics();
			row.paint(g);
			g.dispose();
			assertEquals(net.runelite.client.ui.ColorScheme.DARKER_GRAY_COLOR.getRGB(), img.getRGB(2, 10));
		}
		finally
		{
			javax.swing.UIManager.setLookAndFeel(before);
		}
	}

	@Test
	public void aRowLightsUpUnderTheMouse()
	{
		JButton row = rows(five()).get(0);
		row.getModel().setRollover(true);
		assertEquals(net.runelite.client.ui.ColorScheme.DARKER_GRAY_HOVER_COLOR, row.getBackground());
		row.getModel().setRollover(false);
		assertEquals(net.runelite.client.ui.ColorScheme.DARKER_GRAY_COLOR, row.getBackground());
	}

	@Test
	public void aRowSaysItsWholeNameAndProgress()
	{
		OsrsGoalsPanel panel = board(new Holdings(), TopThreeTest.goal("1", "Alpha", true),
			unstarred(TopThreeTest.goal("2", "Imbued Fremennik rings & slayer helm", null).replace("}",
				",\"bar\":{\"value\":12500,\"max\":320000,\"fill\":0.04}}")));
		JButton row = all(panel, JButton.class, new ArrayList<>()).stream()
			.filter(b -> "Imbued Fremennik rings & slayer helm".equals(b.getToolTipText())).findFirst().orElse(null);
		assertTrue(row != null);
		assertEquals("Open Imbued Fremennik rings & slayer helm, 12,500 / 320k", row.getAccessibleContext().getAccessibleName());
		row.setSize(205, 20);
		layoutAll(row);
		JLabel progress = all(row, JLabel.class, new ArrayList<>()).get(1);
		assertEquals(progress.getPreferredSize().width, progress.getWidth());            // a long name never squeezes it
		assertTrue(progress.getX() + progress.getWidth() <= row.getWidth());
	}

	private static void layoutAll(Component c)
	{
		c.doLayout();
		if (c instanceof Container)
		{
			for (Component k : ((Container) c).getComponents())
			{
				layoutAll(k);
			}
		}
	}

	@Test
	public void aBoardOfTwoIsAllOpen()
	{
		String t = inOrder(board(new Holdings(), FocusViewTest.SLAYER, FocusViewTest.COOKING_USES));
		assertTrue(t, t.contains("|Top of your board|") && t.contains("70 Cooking") && t.contains("400 Slayer points"));
		assertFalse(t, t.contains("|Skills|") || t.contains("|Quests|") || t.contains("|Points and tasks|"));
	}

	@Test
	public void tappingTheTopGoalsTargetFollowsTheTopAgain()
	{
		List<String> asked = new ArrayList<>();
		OsrsGoalsPanel panel = new OsrsGoalsPanel(null, asked::add, new Holdings());
		panel.load(new Gson().fromJson("{\"rsn\":\"Pale Heron\",\"next\":[" + TopThreeTest.goal("1", "Alpha", true) + ","
			+ TopThreeTest.goal("2", "Bravo", true) + "],\"feed\":[]}", PanelData.class), Instant.parse("2026-11-27T20:00:00Z"));
		panel.setFocus("none");
		targets(panel, "Show on screen").get(0).doClick();                    // Alpha, the top of the board
		targets(panel, "Show on screen").get(1).doClick();                    // Bravo
		assertEquals(List.of("", "id:2"), asked);
	}

	@Test
	public void theGoalsTabSaysHowToBringAGoalUp()
	{
		assertTrue(inOrder(five()).contains("Drag a goal to the top of your board on the web to bring it up here."));
	}

	@Test
	public void atTheLoginScreenThePanelSaysWhoseBoardItIs()
	{
		OsrsGoalsPanel panel = board(new Holdings(), FocusViewTest.SLAYER);
		panel.setLoggedIn(false);
		assertTrue(text(panel), text(panel).contains("Showing Pale Heron's board until you log in"));
		panel.setLoggedIn(true);
		assertFalse(text(panel).contains("until you log in"));
	}

	@Test
	public void theWholeStageLineWraps()
	{
		OsrsGoalsPanel panel = board(new Holdings(), FocusViewTest.HUNTER);
		assertTrue(all(panel, JTextComponent.class, new ArrayList<>()).stream()
			.anyMatch(t -> t.getText().contains("then") && t.getText().endsWith("mahogany logs to go")));
	}

	@Test
	public void aRowsProgressNeverRendersAsHtml()
	{
		OsrsGoalsPanel panel = board(new Holdings(), TopThreeTest.goal("1", "Alpha", true),
			unstarred("{\"goal_id\":\"2\",\"goal\":\"Bravo\",\"step\":\"s\",\"detail\":\"<html><u>Done!\"}"));
		assertTrue(all(panel, JLabel.class, new ArrayList<>()).stream()
			.noneMatch(l -> l.getText() != null && l.getText().regionMatches(true, 0, "<html", 0, 5)));
	}
}
