package com.osrsgoals;

import com.google.gson.Gson;
import java.awt.Color;
import java.awt.Component;
import java.awt.Container;
import java.awt.Graphics2D;
import java.awt.GradientPaint;
import java.awt.RenderingHints;
import java.awt.image.BufferedImage;
import java.io.File;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Instant;
import javax.imageio.ImageIO;
import net.runelite.client.game.SkillIconManager;

/** Draws the panel and a burst to PNGs from a saved panel reply, for looking at outside the game (never shipped). */
public class PanelPreview
{
	public static void main(String[] args) throws Exception
	{
		System.setProperty("java.awt.headless", "true");
		javax.swing.UIManager.setLookAndFeel(new net.runelite.client.ui.laf.RuneLiteLAF());   // as the client draws it
		PanelData data = new Gson().fromJson(Files.readString(Path.of(args[0])), PanelData.class);
		Instant now = Instant.parse(data.at);
		OsrsGoalsPanel panel = new OsrsGoalsPanel(new SkillIconManager(), k -> {}, new Holdings());
		panel.load(data, now);
		if (args.length > 6 && !args[6].isEmpty())
		{
			panel.setFocus(args[6]);                                   // e.g. "name:Barrows Gloves": the focused look
		}
		if (args.length > 5 && "feed".equals(args[5]))
		{
			for (Component c : findTabs(panel))
			{
				if ("Feed".equals(((javax.swing.JLabel) c).getText()))
				{
					OsrsGoalsPanelTest.click(c);
				}
			}
		}
		int w = 225;
		panel.setSize(w, 4000);
		layout(panel);
		int h = Math.min(panel.getPreferredSize().height, Integer.parseInt(args[3]));
		panel.setSize(w, h);
		layout(panel);
		BufferedImage img = new BufferedImage(w, h, BufferedImage.TYPE_INT_RGB);
		Graphics2D g = img.createGraphics();
		g.setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING, RenderingHints.VALUE_TEXT_ANTIALIAS_ON);
		panel.paint(g);
		labelsOnTop(panel, panel, g);
		g.dispose();
		ImageIO.write(img, "png", new File(args[1]));

		FireworksOverlay overlay = new FireworksOverlay();
		overlay.show(args[4], System.currentTimeMillis());
		BufferedImage game = new BufferedImage(520, 300, BufferedImage.TYPE_INT_RGB);
		Graphics2D gg = game.createGraphics();
		gg.setPaint(new GradientPaint(0, 0, new Color(34, 40, 28), 0, 300, new Color(58, 70, 44)));
		gg.fillRect(0, 0, 520, 300);
		gg.setColor(new Color(72, 62, 44));
		gg.fillRect(8, 214, 504, 78);
		gg.setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING, RenderingHints.VALUE_TEXT_ANTIALIAS_ON);
		Graphics2D probe = new BufferedImage(1, 1, BufferedImage.TYPE_INT_ARGB).createGraphics();
		java.awt.Dimension d = overlay.draw(probe, 600);
		probe.dispose();
		BufferedImage banner = new BufferedImage(d.width, d.height, BufferedImage.TYPE_INT_ARGB);
		Graphics2D bg = banner.createGraphics();
		bg.setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING, RenderingHints.VALUE_TEXT_ANTIALIAS_ON);
		overlay.draw(bg, 600);
		bg.dispose();
		gg.drawImage(banner, (520 - d.width) / 2, 8, null);
		gg.setFont(net.runelite.client.ui.FontManager.getRunescapeFont());
		gg.setColor(new Color(0, 0, 255));
		gg.drawString("OSRS Goals: ", 16, 236);
		gg.setColor(Color.BLACK);
		gg.drawString(args[4], 16 + gg.getFontMetrics().stringWidth("OSRS Goals: "), 236);
		gg.dispose();
		BufferedImage big = new BufferedImage(1040, 600, BufferedImage.TYPE_INT_RGB);
		Graphics2D b2 = big.createGraphics();
		b2.drawImage(game, 0, 0, 1040, 600, null);
		b2.dispose();
		ImageIO.write(big, "png", new File(args[2]));
	}

	/** RuneLite paints a bar's labels again over its fill once it is on screen; a headless preview has to do it. */
	private static void labelsOnTop(Component root, Component c, Graphics2D g)
	{
		if (c instanceof net.runelite.client.ui.components.ProgressBar)
		{
			for (Component label : ((Container) c).getComponents())
			{
				java.awt.Point at = javax.swing.SwingUtilities.convertPoint(label, 0, 0, root);
				Graphics2D lg = (Graphics2D) g.create(at.x, at.y, label.getWidth(), label.getHeight());
				label.paint(lg);
				lg.dispose();
			}
			return;
		}
		if (c instanceof Container)
		{
			for (Component child : ((Container) c).getComponents())
			{
				labelsOnTop(root, child, g);
			}
		}
	}

	private static java.util.List<Component> findTabs(Component c)
	{
		java.util.List<Component> out = new java.util.ArrayList<>();
		if (c instanceof net.runelite.client.ui.components.materialtabs.MaterialTab)
		{
			out.add(c);
		}
		if (c instanceof Container)
		{
			for (Component child : ((Container) c).getComponents())
			{
				out.addAll(findTabs(child));
			}
		}
		return out;
	}

	private static void layout(Component c)
	{
		c.doLayout();
		if (c instanceof Container)
		{
			for (Component child : ((Container) c).getComponents())
			{
				layout(child);
			}
		}
	}
}
