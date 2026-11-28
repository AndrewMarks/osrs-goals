package com.osrsgoals;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNull;

import com.google.gson.Gson;
import java.util.List;
import java.util.stream.Collectors;
import org.junit.Test;

public class TopThreeTest
{
	static String goal(String id, String name, Boolean starred)
	{
		return "{\"goal_id\":\"" + id + "\",\"goal\":\"" + name + "\",\"step\":\"Step of " + name + "\""
			+ (starred == null ? "" : ",\"starred\":" + starred) + "}";
	}

	static PanelData board(String... goals)
	{
		return FocusViewTest.reply(goals);
	}

	static List<String> names(List<PanelData.Step> steps)
	{
		return steps.stream().map(s -> s.goal).collect(Collectors.toList());
	}

	@Test
	public void theTopIsWhatTheAppStarred()
	{
		PanelData d = board(goal("1", "A", true), goal("2", "B", false), goal("3", "C", true), goal("4", "D", false));
		assertEquals(List.of("A", "C"), names(PanelData.top(d)));
	}

	@Test
	public void withoutStarsTheTopIsTheFirstThree()
	{
		PanelData d = board(goal("1", "A", null), goal("2", "B", null), goal("3", "C", null), goal("4", "D", null));
		assertEquals(List.of("A", "B", "C"), names(PanelData.top(d)));
	}

	@Test
	public void onScreenIsTheFirstStarredUnlessHePickedAnother()
	{
		PanelData d = board(goal("1", "A", false), goal("2", "B", true), goal("3", "C", true));
		assertEquals("id:2", PanelData.focusKey("", d));
		assertEquals("id:2", PanelData.focusKey(null, d));
		assertEquals("id:3", PanelData.focusKey("id:3", d));
		assertEquals("id:2", PanelData.focusKey("id:99", d));                  // a goal no longer on the board
		assertNull(PanelData.focusKey("none", d));
		assertNull(PanelData.focusKey("", board()));
		assertEquals("id:1", PanelData.focusKey("", board(goal("1", "A", false), goal("2", "B", false))));
	}

	@Test
	public void aRowSaysHowFarAlongInAFewCharacters()
	{
		Gson gson = new Gson();
		assertEquals("53 to 70", PanelData.progress(gson.fromJson(FocusViewTest.COOKING, PanelData.Step.class)));
		assertEquals("117 / 150", PanelData.progress(gson.fromJson(
			"{\"step\":\"s\",\"bar\":{\"value\":117,\"max\":150,\"fill\":0.78}}", PanelData.Step.class)));
		assertEquals("0 / 3.2m", PanelData.progress(gson.fromJson(
			"{\"step\":\"s\",\"bar\":{\"value\":0,\"max\":3200000,\"fill\":0}}", PanelData.Step.class)));
		assertEquals("12,500 / 320k", PanelData.progress(gson.fromJson(
			"{\"step\":\"s\",\"bar\":{\"value\":12500,\"max\":320000,\"fill\":0.04}}", PanelData.Step.class)));
		assertEquals("Not started", PanelData.progress(gson.fromJson(FocusViewTest.PIETY, PanelData.Step.class)));
		assertEquals("", PanelData.progress(gson.fromJson(
			"{\"step\":\"s\",\"detail\":\"Cast each god spell 100 times\"}", PanelData.Step.class)));
	}
}
