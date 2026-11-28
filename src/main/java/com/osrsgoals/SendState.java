package com.osrsgoals;

/** What became of a send, read from the app's reply as the contract says. */
enum SendState
{
	OK,             // 204: kept (or a non-main profile, dropped by the app)
	WRONG_ACCOUNT,  // 401: the name isn't the link's account; stop for this link
	CANCELLED,      // 404: the link was cancelled; stop for this link
	TOO_BIG,        // 413: drop that send
	TOO_FAST,       // 429: hold every send for a minute
	UNREADABLE,     // 400: drop that send
	FAILED,         // no reply, or another code: keep it and try again at its next turn
	HELD            // not posted: no link, a stopped link, or holding after "too fast"
}
