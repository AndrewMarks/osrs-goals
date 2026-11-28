package com.osrsgoals;

import java.awt.Color;
import java.awt.Dimension;
import java.awt.FontMetrics;
import java.awt.Graphics2D;
import java.awt.Rectangle;
import java.awt.image.BufferedImage;
import java.util.ArrayList;
import java.util.List;
import java.util.function.ToIntFunction;
import javax.inject.Inject;
import net.runelite.client.game.SkillIconManager;
import net.runelite.client.ui.FontManager;
import net.runelite.client.ui.overlay.Overlay;
import net.runelite.client.ui.overlay.OverlayLayer;
import net.runelite.client.ui.overlay.OverlayPosition;
import net.runelite.client.ui.overlay.components.BackgroundComponent;
import net.runelite.client.ui.overlay.components.ComponentConstants;
import net.runelite.client.ui.overlay.components.ProgressBarComponent;

/** The focus goal in a slim strip above the chatbox: the goal, its next step and a bar. Only the goal the player picked
 * in the panel; nothing at all when there's none. The player can alt-drag it anywhere. */
class FocusStrip extends Overlay
{
	static final int WIDTH = 420;
	static final int HEIGHT = 38;
	static final int TALL = 44;                             // with the bank line under the bar
	private static final int BAR_X = 180;
	private static final Color GOLD = new Color(255, 214, 102);

	private final SkillIconManager icons;
	private volatile FocusView view;

	@Inject
	FocusStrip(SkillIconManager icons)
	{
		this.icons = icons;
		setPosition(OverlayPosition.BOTTOM_LEFT);
		setLayer(OverlayLayer.ABOVE_WIDGETS);
		setMovable(true);
	}

	/** What to show; null hides the strip. */
	void show(FocusView next)
	{
		view = next;
	}

	@Override
	public Dimension render(Graphics2D g)
	{
		return draw(g);
	}

	Dimension draw(Graphics2D g)
	{
		FocusView v = view;
		if (v == null)
		{
			return null;
		}
		if (v != fitted)
		{
			fitLines(v, g);                                   // once per view, not every frame
		}
		String bank = bankFit;
		int height = bank == null ? HEIGHT : TALL;
		new BackgroundComponent(ComponentConstants.STANDARD_BACKGROUND_COLOR, new Rectangle(0, 0, WIDTH, height), true).render(g);
		int textX = 8;
		BufferedImage icon = v.skill == null || icons == null ? null : icons.getSkillImage(v.skill, false);
		if (icon != null)
		{
			g.drawImage(icon, 6, 6, 26, 26, null);
			textX = 38;
		}
		g.setFont(FontManager.getRunescapeBoldFont());
		shadowed(g, icon == null ? goalFit[0] : goalFit[1], textX, 16, Color.WHITE);
		g.setFont(FontManager.getRunescapeFont());
		shadowed(g, icon == null ? stepFit[0] : stepFit[1], textX, 31, GOLD);

		ProgressBarComponent bar = new ProgressBarComponent();
		bar.setMinimum(0);
		bar.setMaximum(1000);
		bar.setValue(v.permille);
		bar.setLabelDisplayMode(ProgressBarComponent.LabelDisplayMode.TEXT_ONLY);
		bar.setLeftLabel(v.left);
		bar.setRightLabel(v.right);
		bar.setCenterLabel(v.center);
		bar.setForegroundColor(new Color(92, 74, 30));
		bar.setBackgroundColor(new Color(40, 34, 26, 200));
		bar.setPreferredSize(new Dimension(WIDTH - BAR_X - 8, 16));
		Graphics2D bg = (Graphics2D) g.create(BAR_X, bank == null ? 11 : 8, WIDTH - BAR_X - 8, 16);
		bar.render(bg);
		bg.dispose();
		if (bank != null)
		{
			g.setFont(FontManager.getRunescapeSmallFont());
			shadowed(g, bank, BAR_X, 38, new Color(200, 200, 200));
		}
		return new Dimension(WIDTH, height);
	}

	private FocusView fitted;                                // the view the lines below were fitted for
	private String[] goalFit = {"", ""};                     // without and with a skill icon
	private String[] stepFit = {"", ""};
	private String bankFit;

	private void fitLines(FocusView v, Graphics2D g)
	{
		FontMetrics bold = g.getFontMetrics(FontManager.getRunescapeBoldFont());
		FontMetrics plain = g.getFontMetrics(FontManager.getRunescapeFont());
		FontMetrics small = g.getFontMetrics(FontManager.getRunescapeSmallFont());
		for (int i = 0; i < 2; i++)
		{
			int room = BAR_X - 8 - (i == 0 ? 8 : 38);
			goalFit[i] = fit(cap(v.goal), bold, room);
			stepFit[i] = fit(cap(v.step), plain, room);
		}
		String bank = bankLine(v, small::stringWidth, WIDTH - BAR_X - 8);
		bankFit = bank == null ? null : fit(cap(bank), small, WIDTH - BAR_X - 8);
		fitted = v;
	}

	/** Names from the board are cut long before fitting, so a very long one costs nothing per frame. */
	private static String cap(String s)
	{
		return s == null ? "" : s.length() > 160 ? s.substring(0, 160) : s;
	}

	/** The line under the bar, with no limit on its width. */
	static String bankLine(FocusView v)
	{
		return bankLine(v, String::length, Integer.MAX_VALUE);
	}

	/** The line under the bar. A step needing several items (no skill): "3 of 12 in your bank · missing Papyrus, Silk
	 * +7", as many names as fit the room. Otherwise the first thing it needs: "Raw swordfish: 500 of 4,272 in your bank". */
	static String bankLine(FocusView v, ToIntFunction<String> width, int room)
	{
		if (v == null || v.needs.isEmpty())
		{
			return null;
		}
		if (v.skill == null && v.needs.size() > 1)
		{
			int n = v.needs.size();
			if (v.needs.stream().allMatch(need -> need.have < 0))
			{
				return n + " items needed";                   // nothing countable here (another account's link)
			}
			if (!v.bankSeen)
			{
				return n + " items needed · open your bank";
			}
			List<String> missing = new ArrayList<>();
			for (FocusView.Need need : v.needs)
			{
				if (need.have < need.need)                // an item it can't count (no id) counts as missing
				{
					missing.add(need.name);
				}
			}
			if (missing.isEmpty())
			{
				return "All " + n + " in your bank";
			}
			String head = (n - missing.size()) + " of " + n + " in your bank · ";
			for (int shown = missing.size(); shown >= 1; shown--)
			{
				String line = head + "missing " + String.join(", ", missing.subList(0, shown))
					+ (shown < missing.size() ? " +" + (missing.size() - shown) : "");
				if (width.applyAsInt(line) <= room)
				{
					return line;
				}
			}
			return head + missing.size() + " missing";
		}
		FocusView.Need n = v.needs.get(0);
		if (n.have < 0)
		{
			return String.format(java.util.Locale.US, "%s: %,d needed", n.name, n.need);
		}
		return v.bankSeen ? String.format(java.util.Locale.US, "%s: %,d of %,d in your bank", n.name, n.have, n.need)
			: String.format(java.util.Locale.US, "%s: %,d of %,d · open your bank", n.name, n.have, n.need);
	}

	private static void shadowed(Graphics2D g, String s, int x, int y, Color c)
	{
		g.setColor(Color.BLACK);
		g.drawString(s, x + 1, y + 1);
		g.setColor(c);
		g.drawString(s, x, y);
	}

	/** The words, cut with an ellipsis when they're wider than the room left of the bar. */
	static String fit(String s, FontMetrics fm, int room)
	{
		if (s == null || fm.stringWidth(s) <= room)
		{
			return s == null ? "" : s;
		}
		String cut = s;
		while (!cut.isEmpty() && fm.stringWidth(cut + "…") > room)
		{
			cut = cut.substring(0, cut.length() - 1);
		}
		return cut.trim() + "…";
	}
}
