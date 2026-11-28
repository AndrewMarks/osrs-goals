package com.osrsgoals;

/** When the plugin may send, and with which link: pure rules, so they're tested where they decide. */
final class SendGate
{
	static final long UPDATE_EVERY = 60_000;

	private SendGate()
	{
	}

	/** The link a send may use: the one the last read was for, still the one in the settings, with the account logged in
	 * its own. Null otherwise, so a link pasted but not yet read, or another account's, never gets a send. */
	static String linkToSend(PanelData last, String lastLink, String configLink, String player)
	{
		if (last == null || lastLink == null || player == null || !lastLink.equals(PanelData.link(configLink)))
		{
			return null;
		}
		return PanelData.sameAccount(player, last.rsn) ? lastLink : null;
	}

	static final long HOUR = 3_600_000L;

	/** The hourly send, counted from the last time the cadence ran, whether or not anything went then (a switch off
	 * must not turn the hour into every tick). */
	static boolean hourly(long now, long lastCadence)
	{
		return now - lastCadence >= HOUR;
	}

	static final long READ_EVERY = 10_000L;

	/** The Update button also reads the board again, at most every ten seconds (the app allows twelve a minute). */
	static boolean mayRead(long now, long lastRead)
	{
		return now - lastRead >= READ_EVERY;
	}

	/** The Update button sends at most once a minute. */
	static boolean mayUpdate(long now, long lastUpdate)
	{
		return now - lastUpdate >= UPDATE_EVERY;
	}

	/** Whether this settings change is the player clearing their link while logged in, which unlinks that account (not
	 * RuneLite's own per-account write, which carries a profile, and not at the login screen). */
	static boolean unlinks(String profile, String key, String newValue, String player)
	{
		return profile == null && "link".equals(key) && (newValue == null || newValue.trim().isEmpty()) && player != null;
	}
}
