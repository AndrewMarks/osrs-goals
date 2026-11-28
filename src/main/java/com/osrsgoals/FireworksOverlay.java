package com.osrsgoals;

import java.awt.AlphaComposite;
import java.awt.Color;
import java.awt.Composite;
import java.awt.Dimension;
import java.awt.FontMetrics;
import java.awt.Graphics2D;
import javax.inject.Inject;
import net.runelite.client.ui.ColorScheme;
import net.runelite.client.ui.FontManager;
import net.runelite.client.ui.overlay.Overlay;
import net.runelite.client.ui.overlay.OverlayLayer;
import net.runelite.client.ui.overlay.OverlayPosition;

/** A banner-sized burst at the top of the game view for three seconds: never the whole screen. */
class FireworksOverlay extends Overlay
{
	static final long LENGTH = 3000;
	private static final int HEIGHT = 40;
	private static final int SPARKS = 14;
	private static final Color GOLD = new Color(255, 214, 102);
	private static final Color SHADE = new Color(0, 0, 0, 170);
	private static final int MOST_CHARS = 60;
	private static final Color[] COLORS = {
		new Color(255, 214, 102), new Color(255, 138, 101), new Color(129, 212, 250),
		new Color(174, 213, 129), new Color(244, 143, 177), new Color(255, 255, 255)};

	private volatile String text;
	private volatile long started;

	@Inject
	FireworksOverlay()
	{
		setPosition(OverlayPosition.TOP_CENTER);
		setLayer(OverlayLayer.ABOVE_WIDGETS);
	}

	/** Starts a burst at {@code now}, the same clock the gap between bursts counts from. */
	void show(String banner, long now)
	{
		started = now;
		text = banner;
	}

	@Override
	public Dimension render(Graphics2D g)
	{
		return draw(g, System.currentTimeMillis() - started);
	}

	Dimension draw(Graphics2D g, long age)
	{
		String t = text;
		if (t == null || age < 0 || age > LENGTH)
		{
			return null;
		}
		if (t.length() > MOST_CHARS)
		{
			t = PanelData.clamp(t, MOST_CHARS);
		}
		g.setFont(FontManager.getRunescapeBoldFont());
		FontMetrics fm = g.getFontMetrics();
		int width = fm.stringWidth(t) + 72;
		float alpha = age > LENGTH - 500 ? (LENGTH - age) / 500f : 1f;
		g.setComposite(AlphaComposite.getInstance(AlphaComposite.SRC_OVER, Math.max(0f, alpha)));

		g.setColor(SHADE);
		g.fillRect(0, 0, width, HEIGHT);
		g.setColor(ColorScheme.BRAND_ORANGE);
		g.drawRect(0, 0, width - 1, HEIGHT - 1);

		// Two small bursts at the banner's ends, inside it: each spark flies its own distance, falls a little, trails and
		// fades on its own clock, so they scatter rather than settle into a ring.
		Composite whole = g.getComposite();
		for (int burst = 0; burst < 2; burst++)
		{
			int cx = burst == 0 ? 18 : width - 18;
			int cy = HEIGHT / 2;
			for (int i = 0; i < SPARKS; i++)
			{
				int seed = i * 7 + burst * 3;
				long life = 900 + (seed * 37) % 700;                   // 0.9 to 1.6 seconds
				long delay = burst * 250L + (seed % 3) * 120L;
				long since = age - delay;
				if (since < 0 || since > life)
				{
					continue;
				}
				double p = since / (double) life;
				double reach = 8 + (seed * 13) % 8;                     // 8 to 15 px
				double angle = (i + burst * 0.5) * 2 * Math.PI / SPARKS + (seed % 5) * 0.07;
				double r = reach * Math.sqrt(p);
				int x = (int) Math.round(cx + Math.cos(angle) * r);
				int y = (int) Math.round(cy + Math.sin(angle) * r + 5 * p * p);
				double back = reach * Math.sqrt(Math.max(0, p - 0.12));
				int bx = (int) Math.round(cx + Math.cos(angle) * back);
				int by = (int) Math.round(cy + Math.sin(angle) * back + 5 * Math.max(0, p - 0.12) * Math.max(0, p - 0.12));
				if (y < 1 || y > HEIGHT - 4)
				{
					continue;
				}
				g.setComposite(AlphaComposite.getInstance(AlphaComposite.SRC_OVER, Math.max(0f, alpha * (float) (1 - p * p))));
				g.setColor(COLORS[seed % COLORS.length]);
				g.drawLine(bx, by, x, y);
				g.fillRect(x - 1, y - 1, 2, 2);
			}
		}
		g.setComposite(whole);

		int tx = (width - fm.stringWidth(t)) / 2;
		int ty = (HEIGHT - fm.getHeight()) / 2 + fm.getAscent();
		g.setColor(Color.BLACK);
		g.drawString(t, tx + 1, ty + 1);
		g.setColor(GOLD);
		g.drawString(t, tx, ty);
		g.setComposite(AlphaComposite.SrcOver);
		return new Dimension(width, HEIGHT);
	}
}
