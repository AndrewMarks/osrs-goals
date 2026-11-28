package com.osrsgoals;

import java.awt.BorderLayout;
import java.awt.Color;
import java.awt.Cursor;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.event.MouseAdapter;
import java.awt.event.MouseEvent;
import java.awt.image.BufferedImage;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;
import java.util.function.BiConsumer;
import java.util.function.Consumer;
import javax.swing.BorderFactory;
import javax.swing.ImageIcon;
import javax.swing.JButton;
import javax.swing.JComponent;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.JTextArea;
import javax.swing.SwingConstants;
import javax.swing.SwingUtilities;
import javax.swing.border.EmptyBorder;
import net.runelite.api.Skill;
import net.runelite.client.game.SkillIconManager;
import net.runelite.client.ui.ColorScheme;
import net.runelite.client.ui.DynamicGridLayout;
import net.runelite.client.ui.FontManager;
import net.runelite.client.ui.PluginPanel;
import net.runelite.client.ui.components.ProgressBar;
import net.runelite.client.ui.components.materialtabs.MaterialTab;
import net.runelite.client.ui.components.materialtabs.MaterialTabGroup;
import net.runelite.client.util.LinkBrowser;

/** The side panel: the player's next steps and the latest Feed, read only. Nothing here posts anything. */
class OsrsGoalsPanel extends PluginPanel
{
	static final String APP = "https://osrs.burribo.com/";
	private static final int FEED_SHOWN = 25;
	private static final int CLAMP = 70;                         // about two rows at this width
	private static final Color MUTED = new Color(150, 150, 150);
	static final Color GOLD = new Color(255, 214, 102);
	private static final ImageIcon UPDATE_ICON = new ImageIcon(refreshIcon(ColorScheme.LIGHT_GRAY_COLOR, 14));
	static final String ROW = "osrsgoals.row";                    // marks a goal folded to one line (its key)
	private static final Color GREY = new Color(140, 140, 140);

	private final SkillIconManager icons;
	private final Consumer<String> onFocus;
	private final JPanel content = new JPanel(new DynamicGridLayout(0, 1, 0, 5));
	private final JPanel header = new JPanel(new DynamicGridLayout(0, 1, 0, 5));
	private final JPanel display = new JPanel(new BorderLayout());
	private final JPanel goalsBox = new JPanel(new DynamicGridLayout(0, 1, 0, 5));
	private final JPanel feedBox = new JPanel(new DynamicGridLayout(0, 1, 0, 5));
	private final MaterialTabGroup tabs = new MaterialTabGroup(display);
	private PanelData last;
	private String message;
	private Instant at;
	private String focus;
	private Holdings holdings;
	private Map<Skill, Integer> liveXp = Map.of();
	private boolean bankHinted;
	private Runnable onUpdate = () -> { };
	private Map<String, String> picks = new HashMap<>();     // goal key → the open step the player follows, kept by the plugin
	private BiConsumer<String, String> onPick = (key, step) -> { };
	private final Set<String> opened = new HashSet<>();      // goals below the top opened from their line
	private Instant sent;                                    // when the account was last sent, for the header
	private boolean loggedIn = true;                         // false at the login screen: the board is the last one read
	private String drawn = "";                              // the Goals tab as last drawn, in short                             // "Open your bank" shows once per drawing

	/** onFocus hears a goal's key when its target is clicked, "" for the top goal's (follow the top), or null when the
	 * focused one is clicked again (hide). */
	OsrsGoalsPanel(SkillIconManager icons, Consumer<String> onFocus, Holdings holdings)
	{
		this.icons = icons;
		this.onFocus = onFocus;
		this.holdings = holdings;
		setBorder(new EmptyBorder(10, 10, 10, 10));
		setBackground(ColorScheme.DARK_GRAY_COLOR);
		setLayout(new BorderLayout());
		content.setOpaque(false);
		for (JPanel p : new JPanel[]{header, display, goalsBox, feedBox})
		{
			p.setOpaque(false);
		}
		// Goals and the Feed are two tabs, so each reads on its own.
		MaterialTab goalsTab = new MaterialTab("Goals", tabs, goalsBox);
		MaterialTab feedTab = new MaterialTab("Feed", tabs, feedBox);
		tabs.addTab(goalsTab);
		tabs.addTab(feedTab);
		tabs.setBorder(new EmptyBorder(4, 0, 2, 0));
		tabs.select(goalsTab);
		content.add(header);
		content.add(tabs);
		content.add(display);
		add(content, BorderLayout.NORTH);
		rebuild(Instant.now());
	}

	/** A fresh read, with the live XP and holdings to count it against (empty and null when they aren't the link's
	 * account's); any thread. */
	void show(PanelData data, Map<Skill, Integer> xp, Holdings held)
	{
		SwingUtilities.invokeLater(() -> load(data, Instant.now(), xp, held));
	}

	/** Shows a fresh read taken at {@code now}; on the Swing thread. */
	void load(PanelData data, Instant now)
	{
		load(data, now, liveXp, holdings);
	}

	/** Shows a fresh read taken at {@code now}, counted against this XP and these holdings; on the Swing thread. */
	void load(PanelData data, Instant now, Map<Skill, Integer> xp, Holdings held)
	{
		liveXp = xp == null ? Map.of() : Map.copyOf(xp);
		holdings = held;
		last = data;
		message = null;
		at = now;
		rebuild(now);
	}

	/** What the Update button does: send the account now (the plugin keeps it to once a minute). */
	void onUpdate(Runnable r)
	{
		onUpdate = r == null ? () -> { } : r;
		rebuild(Instant.now());
	}

	/** Hears a goal's key and the step the player flipped to (null: back on the app's own step). */
	void onPick(BiConsumer<String, String> c)
	{
		onPick = c == null ? (key, step) -> { } : c;
	}

	/** The steps the player follows, by goal key; on the Swing thread. */
	void setPicks(Map<String, String> p)
	{
		picks = p == null ? new HashMap<>() : new HashMap<>(p);
		rebuild(Instant.now());
	}

	/** Whether an account is logged in; at the login screen the panel says whose board it still shows. Swing thread. */
	void setLoggedIn(boolean in)
	{
		if (loggedIn != in)
		{
			loggedIn = in;
			rebuild(Instant.now());
		}
	}

	/** When the account was last sent; on the Swing thread. */
	void sentAt(Instant when)
	{
		sent = when;
		rebuild(Instant.now());
	}

	/** Redraws the counts from the live XP and what the player holds, without a new read; on the Swing thread. */
	void refresh(Map<Skill, Integer> xp, Holdings held)
	{
		liveXp = xp == null ? Map.of() : Map.copyOf(xp);
		holdings = held;
		if (last == null || goalsSignature().equals(drawn))
		{
			return;                                         // nothing a player would see has changed
		}
		goalsBox.removeAll();
		drawGoals();
		finish();
	}

	/** What the Goals tab would show now, in short: a refresh redraws only when this differs from what's drawn. */
	private String goalsSignature()
	{
		StringBuilder sig = new StringBuilder(String.valueOf(focus)).append('|').append(picks).append('|').append(opened).append('|')
			.append(holdings != null && holdings.bankSeen());
		if (last != null && last.next != null)
		{
			for (PanelData.Step step : last.next)
			{
				if (step != null)
				{
					FocusView v = FocusView.ofStep(PanelData.shown(step, picks.get(step.key())), liveXp, holdings);
					sig.append('|').append(v.left).append(v.right).append(v.permille).append(v.actions);
					for (FocusView.Need n : v.needs)
					{
						sig.append(',').append(n.have).append('/').append(n.need);
					}
				}
			}
		}
		return sig.toString();
	}

	/** Marks the goal with this key as the focus (null: none); on the Swing thread. */
	void setFocus(String key)
	{
		focus = key;
		rebuild(Instant.now());
	}

	void showMessage(String text)
	{
		SwingUtilities.invokeLater(() ->
		{
			message = text;
			rebuild(Instant.now());
		});
	}

	/** Draws the panel as of {@code now}; called on the Swing thread (or directly by the preview). */
	void rebuild(Instant now)
	{
		header.removeAll();
		goalsBox.removeAll();
		feedBox.removeAll();
		JPanel titleRow = new JPanel(new BorderLayout());
		titleRow.setOpaque(false);
		JLabel title = new JLabel("OSRS Goals");
		title.setFont(FontManager.getRunescapeBoldFont());
		title.setForeground(Color.WHITE);
		titleRow.add(title, BorderLayout.WEST);
		JPanel icons = new JPanel(new java.awt.FlowLayout(java.awt.FlowLayout.RIGHT, 4, 0));
		icons.setOpaque(false);
		icons.add(updateIcon());
		icons.add(openIcon());
		titleRow.add(icons, BorderLayout.EAST);
		header.add(titleRow);
		if (last != null)
		{
			header.add(muted(plain(last.rsn) + " · updated " + (at == null ? "now" : PanelData.ago(at.toString(), now))));
			if (!loggedIn)
			{
				header.add(muted("Showing " + plain(last.rsn) + "'s board until you log in"));
			}
			if (sent != null)
			{
				String ago = PanelData.ago(sent.toString(), now);
				header.add(muted("Sent your account " + ("now".equals(ago) ? "just now" : ago + " ago")));
			}
		}
		if (message != null)
		{
			header.add(wrapped(message, Color.WHITE));
		}
		tabs.setVisible(last != null);
		display.setVisible(last != null);
		if (last == null)
		{
			if (message == null)
			{
				header.add(wrapped("Loading your board…", MUTED));
			}
			header.add(openApp());
			finish();
			return;
		}

		drawGoals();

		feedBox.add(muted("Newest first · click a line to read all"));
		List<PanelData.Line> lines = last.feed == null ? List.of() : last.feed;
		if (lines.isEmpty())
		{
			feedBox.add(wrapped("Nothing in the Feed yet.", MUTED));
		}
		for (int i = lines.size() - 1, shown = 0; i >= 0 && shown < FEED_SHOWN; i--)
		{
			if (lines.get(i) != null)
			{
				feedBox.add(feedLine(lines.get(i), now));
				shown++;
			}
		}
		finish();
	}

	/** The Goals tab: the step on each goal, in Skills, Quests, and Points and tasks; on the Swing thread. */
	private void drawGoals()
	{
		goalsBox.add(muted("Next step on each of your goals"));
		if (last.next == null || last.next.isEmpty())
		{
			goalsBox.add(wrapped("No goals on your board yet.", MUTED));
		}
		else
		{
			bankHinted = false;
			String onScreen = PanelData.focusKey(focus, last);
			List<PanelData.Step> top = PanelData.top(last);
			if (!top.isEmpty())
			{
				goalsBox.add(partHeading("Top of your board"));
				for (PanelData.Step step : top)
				{
					goalsBox.add(stepBox(PanelData.shown(step, picks.get(step.key())), step, onScreen, false));
				}
			}
			for (String part : PARTS)
			{
				boolean headed = false;
				for (PanelData.Step step : last.next)
				{
					if (step != null && !top.contains(step) && part.equals(part(step.kind)))
					{
						if (!headed)
						{
							goalsBox.add(partHeading(part));
							headed = true;
						}
						PanelData.Step shown = PanelData.shown(step, picks.get(step.key()));   // stays in its part
						goalsBox.add(opened.contains(step.key()) ? stepBox(shown, step, onScreen, true) : row(shown, step, onScreen));
					}
				}
			}
			goalsBox.add(wrapped("Drag a goal to the top of your board on the web to bring it up here. The top one shows on"
				+ " screen until you tap another's target. Tap a line to open it.", MUTED));
		}
		drawn = goalsSignature();
	}

	private void finish()
	{
		content.revalidate();
		content.repaint();
	}

	/** One goal folded to a line: its name and how far along it is; press it to open the goal's card. */
	private JComponent row(PanelData.Step step, PanelData.Step item, String onScreen)
	{
		boolean focused = item.key().equals(onScreen);
		String progress = PanelData.progress(step);
		JButton row = new JButton()
		{
			@Override
			protected void paintComponent(Graphics g)
			{
				g.setColor(getBackground());                  // RuneLite's look paints no background for this button
				g.fillRect(0, 0, getWidth(), getHeight());
				super.paintComponent(g);
			}
		};
		row.setLayout(new BorderLayout(6, 0));
		row.putClientProperty(ROW, item.key());
		row.setToolTipText(plain(item.goal));                 // the whole name, when the line cuts it
		row.getAccessibleContext().setAccessibleName("Open " + plain(item.goal) + (progress.isEmpty() ? "" : ", " + progress));
		row.setCursor(new Cursor(Cursor.HAND_CURSOR));
		row.setContentAreaFilled(false);
		row.setOpaque(false);
		row.setFocusPainted(false);
		row.setBackground(ColorScheme.DARKER_GRAY_COLOR);
		Runnable light = () -> row.setBackground(row.getModel().isRollover() || row.getModel().isPressed() || row.hasFocus()
			? ColorScheme.DARKER_GRAY_HOVER_COLOR : ColorScheme.DARKER_GRAY_COLOR);
		row.getModel().addChangeListener(e -> light.run());
		row.addFocusListener(new java.awt.event.FocusAdapter()
		{
			@Override
			public void focusGained(java.awt.event.FocusEvent e)
			{
				light.run();
			}

			@Override
			public void focusLost(java.awt.event.FocusEvent e)
			{
				light.run();
			}
		});
		row.setBorder(focused
			? BorderFactory.createCompoundBorder(BorderFactory.createLineBorder(GOLD, 1), new EmptyBorder(2, 5, 2, 5))
			: new EmptyBorder(3, 6, 3, 6));
		JLabel name = new JLabel(plain(item.goal));
		name.setFont(FontManager.getRunescapeSmallFont());
		name.setForeground(Color.WHITE);
		row.add(name, BorderLayout.CENTER);
		row.add(muted(plain(progress)), BorderLayout.EAST);
		row.addActionListener(e -> fold(item.key(), true));
		return row;
	}

	/** Opens or folds a goal that isn't at the top of the board; remembered until the plugin restarts. */
	private void fold(String key, boolean open)
	{
		if (open)
		{
			opened.add(key);
		}
		else
		{
			opened.remove(key);
		}
		goalsBox.removeAll();
		drawGoals();
		finish();
	}

	private JComponent stepBox(PanelData.Step step, PanelData.Step item, String onScreen, boolean foldable)
	{
		boolean focused = step.key().equals(onScreen);
		JPanel box = new JPanel(new BorderLayout(0, 3));
		box.setBackground(ColorScheme.DARKER_GRAY_COLOR);
		box.setBorder(focused
			? BorderFactory.createCompoundBorder(BorderFactory.createLineBorder(GOLD, 1), new EmptyBorder(5, 5, 5, 5))
			: new EmptyBorder(6, 6, 6, 6));
		JPanel titleRow = new JPanel(new BorderLayout(4, 0));
		titleRow.setOpaque(false);
		JLabel goal = new JLabel(plain(step.goal));
		goal.setFont(FontManager.getRunescapeBoldFont());
		goal.setForeground(Color.WHITE);
		if (foldable)
		{
			JButton name = new JButton();                     // the name folds an opened goal back to its line
			name.setLayout(new BorderLayout());
			name.add(goal, BorderLayout.CENTER);
			name.setToolTipText("Fold");
			name.getAccessibleContext().setAccessibleName("Fold " + plain(step.goal));
			name.setCursor(new Cursor(Cursor.HAND_CURSOR));
			name.setContentAreaFilled(false);
			name.setFocusPainted(false);
			name.setBorder(new EmptyBorder(0, 0, 0, 0));
			name.addActionListener(e -> fold(item.key(), false));
			titleRow.add(name, BorderLayout.CENTER);
		}
		else
		{
			titleRow.add(goal, BorderLayout.CENTER);
		}
		titleRow.add(target(step.key(), focused), BorderLayout.EAST);
		box.add(titleRow, BorderLayout.NORTH);
		JPanel middle = new JPanel(new DynamicGridLayout(0, 1, 0, 3));
		middle.setOpaque(false);
		if (item.open != null && item.open.size() > 1)
		{
			middle.add(arrows(item));
		}
		boolean notStarted = step.bar == null && step.detail != null && step.detail.toLowerCase(Locale.ROOT).contains("not started");
		middle.add(wrapped((step.step == null ? "" : step.step) + (notStarted ? " · not started" : ""), ColorScheme.LIGHT_GRAY_COLOR));
		FocusView v = FocusView.ofStep(step, liveXp, holdings);
		if (!v.left.isEmpty())
		{
			ProgressBar bar = new ProgressBar();
			bar.setMaximumValue(1000);
			bar.setValue(v.permille);
			bar.setLeftLabel(v.left);
			bar.setRightLabel(v.right);
			bar.setCenterLabel("");
			bar.setToolTipText(step.bar == null || step.bar.text == null ? null : plain(step.bar.text));
			bar.setForeground(new Color(92, 74, 30));
			bar.setBackground(ColorScheme.MEDIUM_GRAY_COLOR);
			middle.add(bar);
		}
		if (!v.actions.isEmpty())
		{
			middle.add(wrappedSmall(v.actions));             // a line of stages can be longer than the panel is wide
		}
		for (FocusView.Need n : v.needs)
		{
			if (n.id != null && !bankHinted && holdings != null && !holdings.bankSeen())
			{
				middle.add(muted("Open your bank to count it"));
				bankHinted = true;
			}
			middle.add(needRow(n));
		}
		box.add(middle, BorderLayout.CENTER);
		return box;
	}

	/** "< 2 of 11 you could do now >": flips the goal through the steps the player could do now; the one showing is followed. */
	private JComponent arrows(PanelData.Step item)
	{
		String key = item.key();
		int n = item.open.size();
		int at = PanelData.index(item, picks.get(key));
		JPanel row = new JPanel(new BorderLayout(4, 0));
		row.setOpaque(false);
		row.add(arrow("<", "Previous step", () -> flip(item, (at - 1 + n) % n)), BorderLayout.WEST);
		JLabel where = muted((at + 1) + " of " + n + " you could do now");
		where.setHorizontalAlignment(SwingConstants.CENTER);
		row.add(where, BorderLayout.CENTER);
		row.add(arrow(">", "Next step", () -> flip(item, (at + 1) % n)), BorderLayout.EAST);
		return row;
	}

	private JButton arrow(String text, String tip, Runnable action)
	{
		JButton b = new JButton(text);
		b.setFont(FontManager.getRunescapeSmallFont());
		b.setForeground(ColorScheme.LIGHT_GRAY_COLOR);
		b.setToolTipText(tip);
		b.getAccessibleContext().setAccessibleName(tip);
		b.setCursor(new Cursor(Cursor.HAND_CURSOR));
		b.setBorder(new EmptyBorder(2, 8, 2, 8));
		b.setContentAreaFilled(false);
		b.setFocusPainted(false);
		b.addActionListener(e -> action.run());
		return b;
	}

	private void flip(PanelData.Step item, int to)
	{
		String key = item.key();
		String step = to == 0 || item.open.get(to) == null ? null : item.open.get(to).step;
		if (step == null)
		{
			picks.remove(key);                                // back on the app's own step
		}
		else
		{
			picks.put(key, step);
		}
		goalsBox.removeAll();
		drawGoals();
		finish();
		onPick.accept(key, step);
	}

	private JComponent feedLine(PanelData.Line line, Instant now)
	{
		JPanel row = new JPanel(new BorderLayout(4, 1));
		row.setOpaque(false);
		JPanel top = new JPanel(new BorderLayout(4, 0));
		top.setOpaque(false);
		JPanel name = new JPanel(new BorderLayout(4, 0));
		name.setOpaque(false);
		JLabel who = new JLabel(plain(line.who));
		who.setFont(FontManager.getRunescapeFont());           // same size as the text: white, not bold
		who.setForeground(Color.WHITE);
		name.add(who, BorderLayout.WEST);
		if (line.claude)
		{
			JLabel tag = new JLabel("· bot");
			tag.setFont(FontManager.getRunescapeSmallFont());
			tag.setForeground(MUTED);
			name.add(tag, BorderLayout.CENTER);
		}
		top.add(name, BorderLayout.WEST);
		JLabel when = new JLabel(PanelData.ago(line.at, now));
		when.setFont(FontManager.getRunescapeSmallFont());
		when.setForeground(MUTED);
		top.add(when, BorderLayout.EAST);
		row.add(top, BorderLayout.NORTH);

		String text = progress(line);
		JPanel body = new JPanel(new BorderLayout(4, 0));
		body.setOpaque(false);
		BufferedImage icon = skillIcon(line);
		if (icon != null)
		{
			body.add(new JLabel(new ImageIcon(icon)), BorderLayout.WEST);
		}
		body.add(expandable(text != null ? text : line.text), BorderLayout.CENTER);
		row.add(body, BorderLayout.CENTER);

		if (line.replyTo != null)
		{
			row.setBorder(BorderFactory.createCompoundBorder(BorderFactory.createEmptyBorder(0, 8, 0, 0),
				BorderFactory.createCompoundBorder(BorderFactory.createMatteBorder(0, 2, 0, 0, ColorScheme.MEDIUM_GRAY_COLOR),
					new EmptyBorder(0, 6, 0, 0))));
		}
		JPanel wrap = new JPanel(new BorderLayout());
		wrap.setOpaque(false);
		wrap.setBorder(BorderFactory.createCompoundBorder(BorderFactory.createMatteBorder(0, 0, 1, 0, ColorScheme.DARKER_GRAY_COLOR),
			new EmptyBorder(3, 0, 5, 0)));
		wrap.add(row, BorderLayout.CENTER);
		return wrap;
	}

	/** A progress line in words: "reached Prayer 85", "got a Twisted bow", "finished Piety". */
	static String progress(PanelData.Line line)
	{
		if (!"pulse".equals(line.kind))
		{
			return null;
		}
		List<String> parts = new ArrayList<>();
		if (line.levels != null)
		{
			for (PanelData.Level l : line.levels)
			{
				if (l != null && l.skill != null)
				{
					parts.add("reached " + l.skill + " " + l.to);
				}
			}
		}
		if (line.drops != null)
		{
			for (PanelData.Drop d : line.drops)
			{
				if (d != null && d.name != null)
				{
					parts.add("got " + d.name);
				}
			}
		}
		if (line.goals != null)
		{
			for (String g : line.goals)
			{
				if (g != null)
				{
					parts.add("finished " + g);
				}
			}
		}
		return parts.isEmpty() ? null : String.join(" · ", parts);
	}

	private BufferedImage skillIcon(PanelData.Line line)
	{
		if (icons == null || line.levels == null || line.levels.isEmpty() || line.levels.get(0) == null
			|| line.levels.get(0).skill == null)
		{
			return null;
		}
		try
		{
			return icons.getSkillImage(Skill.valueOf(line.levels.get(0).skill.toUpperCase(Locale.ROOT)), true);
		}
		catch (IllegalArgumentException e)
		{
			return null;
		}
	}

	private static JLabel muted(String text)
	{
		JLabel l = new JLabel(text);
		l.setFont(FontManager.getRunescapeSmallFont());
		l.setForeground(MUTED);
		return l;
	}

	/** Plain wrapped text: never read as HTML, so a player's words show exactly as typed. */
	private static JTextArea wrappedSmall(String text)
	{
		JTextArea area = wrapped(text, MUTED);
		area.setFont(FontManager.getRunescapeSmallFont());
		return area;
	}

	private static JTextArea wrapped(String text, Color color)
	{
		JTextArea area = new JTextArea(text == null ? "" : text);
		area.setLineWrap(true);
		area.setWrapStyleWord(true);
		area.setEditable(false);
		area.setFocusable(false);
		area.setOpaque(false);
		area.setBorder(null);
		area.setFont(FontManager.getRunescapeFont());          // the regular size: the small one is hard to read
		area.setForeground(color);
		return area;
	}

	/** Two rows of a line; a click shows it all, another click folds it back. */
	private static JTextArea expandable(String text)
	{
		String whole = text == null ? "" : text;
		String shortened = PanelData.clamp(whole, CLAMP);
		JTextArea area = wrapped(shortened, ColorScheme.LIGHT_GRAY_COLOR);
		if (!shortened.equals(whole.trim()))
		{
			area.setToolTipText("Click to read all");
			area.setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
			area.addMouseListener(new MouseAdapter()
			{
				@Override
				public void mouseClicked(MouseEvent e)
				{
					boolean open = area.getText().equals(shortened);
					area.setText(open ? whole : shortened);
					area.setToolTipText(open ? "Click to fold" : "Click to read all");
					area.revalidate();
				}
			});
		}
		return area;
	}

	static final String SKILLS = "Skills";
	static final String QUESTS = "Quests";
	static final String OTHER = "Points and tasks";
	private static final String[] PARTS = {SKILLS, QUESTS, OTHER};
	private static final Color COVER = new Color(150, 120, 50);

	/** Which part of the Goals tab a step's kind belongs in; anything unknown goes under Points and tasks. */
	static String part(String kind)
	{
		if (kind == null)
		{
			return OTHER;
		}
		switch (kind)
		{
			case "skill":
			case "total":
			case "combat":
				return SKILLS;
			case "quest":
			case "qp":
			case "diary":
				return QUESTS;
			default:
				return OTHER;
		}
	}

	private static JLabel partHeading(String text)
	{
		JLabel h = new JLabel(text);
		h.setFont(FontManager.getRunescapeBoldFont());
		h.setForeground(ColorScheme.BRAND_ORANGE);
		h.setBorder(new EmptyBorder(6, 0, 0, 0));
		return h;
	}

	/** One item against what the player holds: its name, have / need, and a thin bar of how much is covered. */
	private static JComponent needRow(FocusView.Need n)
	{
		JPanel row = new JPanel(new BorderLayout(4, 1));
		row.setOpaque(false);
		JLabel name = new JLabel(plain(n.name));
		name.setFont(FontManager.getRunescapeSmallFont());
		name.setForeground(ColorScheme.LIGHT_GRAY_COLOR);
		row.add(name, BorderLayout.WEST);
		JLabel count = new JLabel(n.have < 0 ? String.format(Locale.US, "%,d", n.need)
			: String.format(Locale.US, "%,d / %,d", n.have, n.need));
		count.setFont(FontManager.getRunescapeSmallFont());
		count.setForeground(n.have >= n.need ? GOLD : MUTED);
		row.add(count, BorderLayout.EAST);
		if (n.have >= 0)
		{
			double covered = n.need <= 0 ? 1 : Math.min(1, n.have / (double) n.need);
			JPanel bar = new JPanel()
			{
				@Override
				protected void paintComponent(java.awt.Graphics g)
				{
					g.setColor(ColorScheme.MEDIUM_GRAY_COLOR);
					g.fillRect(0, 0, getWidth(), 3);
					g.setColor(COVER);
					g.fillRect(0, 0, (int) (getWidth() * covered), 3);
				}
			};
			bar.setOpaque(false);
			bar.setPreferredSize(new java.awt.Dimension(10, 3));
			row.add(bar, BorderLayout.SOUTH);
		}
		return row;
	}

	/** The focus target on a goal: grey outline when off, gold and filled when it is the one on screen. */
	private JButton target(String key, boolean focused)
	{
		BufferedImage img = new BufferedImage(14, 14, BufferedImage.TYPE_INT_ARGB);
		Graphics2D g = img.createGraphics();
		g.setRenderingHint(java.awt.RenderingHints.KEY_ANTIALIASING, java.awt.RenderingHints.VALUE_ANTIALIAS_ON);
		g.setStroke(new java.awt.BasicStroke(1.4f));
		g.setColor(focused ? GOLD : GREY);
		g.drawOval(1, 1, 12, 12);
		g.drawOval(4, 4, 6, 6);
		if (focused)
		{
			g.fillOval(5, 5, 4, 4);
		}
		g.dispose();
		JButton b = new JButton(new ImageIcon(img));
		b.setBorderPainted(false);
		b.setContentAreaFilled(false);
		b.setBorder(new EmptyBorder(0, 2, 0, 0));
		b.setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
		String tip = focused ? "Stop showing" : "Show on screen";
		b.setToolTipText(tip);
		b.getAccessibleContext().setAccessibleName(tip);
		// The top goal's target follows the top again (""), so dragging another goal up on the web moves the strip.
		b.addActionListener(e -> onFocus.accept(focused ? null : key.equals(PanelData.focusKey("", last)) ? "" : key));
		return b;
	}

	/** A round "again" arrow: a circle open at the top right, its head on the arc's end and pointing along it (clockwise).
	 * Drawn four times larger and scaled down, so the 14 px icon is smooth. */
	static BufferedImage refreshIcon(Color color, int size)
	{
		int k = 4;
		int big = size * k;
		BufferedImage hi = new BufferedImage(big, big, BufferedImage.TYPE_INT_ARGB);
		Graphics2D g = hi.createGraphics();
		g.setRenderingHint(java.awt.RenderingHints.KEY_ANTIALIASING, java.awt.RenderingHints.VALUE_ANTIALIAS_ON);
		g.setRenderingHint(java.awt.RenderingHints.KEY_STROKE_CONTROL, java.awt.RenderingHints.VALUE_STROKE_PURE);
		g.setColor(color);
		double c = big / 2.0;
		double r = big * 0.30;
		double start = 0;                                    // degrees, counterclockwise from three o'clock
		double sweep = -270;                                  // clockwise, leaving the gap at the top right
		g.setStroke(new java.awt.BasicStroke(big * 0.10f, java.awt.BasicStroke.CAP_BUTT, java.awt.BasicStroke.JOIN_ROUND));
		g.draw(new java.awt.geom.Arc2D.Double(c - r, c - r, 2 * r, 2 * r, start, sweep, java.awt.geom.Arc2D.OPEN));
		double end = Math.toRadians(start + sweep);
		double ex = c + r * Math.cos(end);
		double ey = c - r * Math.sin(end);
		double tx = Math.sin(end);                            // clockwise along the circle, on screen
		double ty = Math.cos(end);
		double nx = Math.cos(end);                            // outward from the centre, on screen
		double ny = -Math.sin(end);
		double head = big * 0.22;
		double half = big * 0.17;
		java.awt.geom.Path2D.Double tri = new java.awt.geom.Path2D.Double();
		tri.moveTo(ex + tx * head, ey + ty * head);
		tri.lineTo(ex + nx * half, ey + ny * half);
		tri.lineTo(ex - nx * half, ey - ny * half);
		tri.closePath();
		g.fill(tri);
		g.dispose();
		BufferedImage img = new BufferedImage(size, size, BufferedImage.TYPE_INT_ARGB);
		Graphics2D s = img.createGraphics();
		s.drawImage(hi.getScaledInstance(size, size, java.awt.Image.SCALE_AREA_AVERAGING), 0, 0, null);
		s.dispose();
		return img;
	}

	/** The small button in the title row that sends the account and reads the board now. */
	private JButton updateIcon()
	{
		JButton b = new JButton(UPDATE_ICON);
		b.setBorderPainted(false);
		b.setContentAreaFilled(false);
		b.setBorder(new EmptyBorder(2, 2, 2, 2));
		b.setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
		b.setToolTipText("Send your account and read your board now");
		b.getAccessibleContext().setAccessibleName("Send your account and read your board now");
		b.addActionListener(e -> onUpdate.run());
		return b;
	}

	/** The small button in the title row that opens the board in the browser. */
	private static JButton openIcon()
	{
		BufferedImage img = new BufferedImage(14, 14, BufferedImage.TYPE_INT_ARGB);
		Graphics2D g = img.createGraphics();
		g.setColor(ColorScheme.LIGHT_GRAY_COLOR);
		g.drawRect(1, 4, 8, 8);
		g.setColor(ColorScheme.DARK_GRAY_COLOR);
		g.fillRect(6, 1, 7, 7);
		g.setColor(ColorScheme.LIGHT_GRAY_COLOR);
		g.drawLine(6, 7, 12, 1);
		g.drawLine(8, 1, 12, 1);
		g.drawLine(12, 1, 12, 5);
		g.dispose();
		JButton b = new JButton(new ImageIcon(img));
		b.setBorderPainted(false);
		b.setContentAreaFilled(false);
		b.setFocusPainted(true);
		b.setBorder(new EmptyBorder(2, 2, 2, 2));
		b.setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
		b.setToolTipText("Open the app");
		b.getAccessibleContext().setAccessibleName("Open the app");
		b.addActionListener(e -> LinkBrowser.browse(APP));
		return b;
	}

	/** A name for a JLabel, never read as HTML. */
	static String plain(String text)
	{
		String s = text == null ? "" : text;
		return s.regionMatches(true, 0, "<html", 0, 5) ? " " + s : s;
	}

	private static JButton openApp()
	{
		JButton b = new JButton("Open the app");
		b.setFont(FontManager.getRunescapeSmallFont());
		b.setForeground(ColorScheme.LIGHT_GRAY_COLOR);
		b.setBorderPainted(false);
		b.setContentAreaFilled(false);
		b.setHorizontalAlignment(JButton.LEFT);
		b.setBorder(new EmptyBorder(8, 0, 0, 0));
		b.setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
		b.setToolTipText("Your board in the browser");
		b.addActionListener(e -> LinkBrowser.browse(APP));
		return b;
	}
}
