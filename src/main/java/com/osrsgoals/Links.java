package com.osrsgoals;

/** Which plugin link applies: each game account keeps its own, so an alt never sends to the main's board. */
final class Links
{
	private Links()
	{
	}

	/** Whether a link the app says is {@code replyRsn}'s should be kept as the logged-in {@code player}'s own. */
	static boolean adopt(String link, String replyRsn, String player)
	{
		return !blank(link) && PanelData.sameAccount(replyRsn, player);
	}

	private static boolean blank(String s)
	{
		return s == null || s.trim().isEmpty();
	}
}
